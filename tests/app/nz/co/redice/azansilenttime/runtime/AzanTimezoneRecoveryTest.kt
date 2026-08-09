package nz.co.redice.azansilenttime.runtime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.modekit.runtime.EffectDrainReason
import dev.modekit.runtime.RoomRuntimeStore
import dev.modekit.runtime.RuntimeReconcileReason
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import nz.co.redice.azansilenttime.configuration.AzanConfigurationDatabase
import nz.co.redice.azansilenttime.configuration.AzanConfigurationDraft
import nz.co.redice.azansilenttime.configuration.LocationMode
import nz.co.redice.azansilenttime.configuration.RoomAzanConfigurationRepository
import nz.co.redice.azansilenttime.prayer.Coordinates
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationInput
import nz.co.redice.azansilenttime.prayer.PrayerCalculationMethod
import nz.co.redice.azansilenttime.prayer.PrayerDay
import nz.co.redice.azansilenttime.prayer.PrayerMadhab
import nz.co.redice.azansilenttime.prayer.PrayerOccurrence
import nz.co.redice.azansilenttime.prayer.PrayerTimeCalculator
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AzanTimezoneRecoveryTest {
    @Test
    fun `timezone recovery updates current-device configuration before prayer reconciliation`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val configurationDatabase = AzanConfigurationDatabase.inMemory(context)
        val repository = RoomAzanConfigurationRepository(configurationDatabase)
        val runtimeStore = RoomRuntimeStore.inMemory(context)
        try {
            repository.save(
                AzanConfigurationDraft(
                    locationMode = LocationMode.CURRENT_DEVICE,
                    coordinates = Coordinates(-36.8485, 174.7633),
                    zoneId = ZoneOffset.UTC,
                    locationNeedsConfirmation = false,
                    method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
                    madhab = PrayerMadhab.SHAFI,
                    enabledPrayers = Prayer.entries.toSet(),
                    silentDuration = Duration.ofMinutes(15),
                    locationLabel = "Auckland",
                ),
                NOW.minusSeconds(60),
            )
            val calculator = TimezoneRecordingCalculator()
            val coordinator = AzanCoordinator(
                configurationRepository = repository,
                calculator = calculator,
                runtimeStore = runtimeStore,
                effectDrainer = NoOpDrainer,
                clock = CLOCK,
            )
            val backgroundRuntime = CoordinatorAzanBackgroundRuntime(
                coordinator = coordinator,
                configurationRepository = repository,
                clock = CLOCK,
                currentSystemZoneProvider = CurrentSystemZoneProvider { CHATHAM },
            )

            backgroundRuntime.recover(RuntimeReconcileReason.TIMEZONE_CHANGED)

            val stored = requireNotNull(repository.get())
            assertEquals(CHATHAM, stored.zoneId)
            assertTrue(stored.locationNeedsConfirmation)
            assertTrue(calculator.inputs.all { it.zoneId == CHATHAM })
            assertEquals(5, runtimeStore.snapshot().rules.size)
        } finally {
            runtimeStore.close()
            configurationDatabase.close()
        }
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-08-10T04:00:00Z")
        val CLOCK: Clock = Clock.fixed(NOW, ZoneOffset.UTC)
        val CHATHAM: ZoneId = ZoneId.of("Pacific/Chatham")
    }
}

private class TimezoneRecordingCalculator : PrayerTimeCalculator {
    val inputs = mutableListOf<PrayerCalculationInput>()

    override fun calculate(input: PrayerCalculationInput): PrayerDay {
        inputs += input
        val times = listOf(LocalTime.of(5, 0), LocalTime.NOON, LocalTime.of(15, 0), LocalTime.of(18, 0), LocalTime.of(20, 0))
        return PrayerDay(
            date = input.date,
            occurrences = Prayer.entries.mapIndexed { index, prayer ->
                val at = input.date.atTime(times[index]).atZone(input.zoneId).toInstant()
                PrayerOccurrence(prayer, at, at.plus(input.silentDuration))
            },
            calculationFingerprint = "timezone:${input.zoneId}:${input.date}",
        )
    }
}

private object NoOpDrainer : AzanEffectDrainer {
    override suspend fun drain(reason: EffectDrainReason) = Unit
}
