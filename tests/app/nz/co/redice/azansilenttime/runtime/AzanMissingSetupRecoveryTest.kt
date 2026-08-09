package nz.co.redice.azansilenttime.runtime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.modekit.runtime.DurableRuntimeSnapshot
import dev.modekit.runtime.EffectDrainReason
import dev.modekit.runtime.RoomRuntimeStore
import dev.modekit.runtime.RuntimeReconcileReason
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import nz.co.redice.azansilenttime.configuration.AzanConfigurationDatabase
import nz.co.redice.azansilenttime.configuration.RoomAzanConfigurationRepository
import nz.co.redice.azansilenttime.prayer.PrayerCalculationInput
import nz.co.redice.azansilenttime.prayer.PrayerDay
import nz.co.redice.azansilenttime.prayer.PrayerTimeCalculator
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AzanMissingSetupRecoveryTest {
    @Test
    fun `background recovery treats missing setup as a safe no-op`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val configurationDatabase = AzanConfigurationDatabase.inMemory(context)
        val repository = RoomAzanConfigurationRepository(configurationDatabase)
        val runtimeStore = RoomRuntimeStore.inMemory(context)
        try {
            val coordinator = AzanCoordinator(
                configurationRepository = repository,
                calculator = UnexpectedCalculator,
                runtimeStore = runtimeStore,
                effectDrainer = MissingSetupNoOpDrainer,
                clock = CLOCK,
            )
            val backgroundRuntime = CoordinatorAzanBackgroundRuntime(
                coordinator = coordinator,
                configurationRepository = repository,
                clock = CLOCK,
                currentSystemZoneProvider = CurrentSystemZoneProvider { ZoneOffset.UTC },
            )

            backgroundRuntime.recover(RuntimeReconcileReason.BOOT)

            assertEquals(DurableRuntimeSnapshot.EMPTY, runtimeStore.snapshot())
        } finally {
            runtimeStore.close()
            configurationDatabase.close()
        }
    }

    private companion object {
        val CLOCK: Clock = Clock.fixed(Instant.parse("2026-08-09T08:00:00Z"), ZoneOffset.UTC)
    }
}

private object UnexpectedCalculator : PrayerTimeCalculator {
    override fun calculate(input: PrayerCalculationInput): PrayerDay =
        error("Prayer calculation must not run before setup")
}

private object MissingSetupNoOpDrainer : AzanEffectDrainer {
    override suspend fun drain(reason: EffectDrainReason) = Unit
}
