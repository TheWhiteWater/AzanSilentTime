package nz.co.redice.azansilenttime.runtime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.modekit.core.AbsoluteWindowTrigger
import dev.modekit.core.RuleId
import dev.modekit.core.Transition
import dev.modekit.core.TransitionKind
import dev.modekit.core.TriggerSource
import dev.modekit.runtime.DurableRuntimeSnapshot
import dev.modekit.runtime.EffectDrainReason
import dev.modekit.runtime.EffectExecutionResult
import dev.modekit.runtime.PendingEffect
import dev.modekit.runtime.PendingEffectHandler
import dev.modekit.runtime.PendingEffectStatus
import dev.modekit.runtime.PendingEffectType
import dev.modekit.runtime.RegistrationEvidenceStatus
import dev.modekit.runtime.RoomRuntimeStore
import dev.modekit.runtime.RuntimePendingEffectExecutor
import dev.modekit.runtime.RuntimeReconcileReason
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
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
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AzanCoordinatorTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var configurationDatabase: AzanConfigurationDatabase
    private lateinit var configurationRepository: RoomAzanConfigurationRepository
    private lateinit var runtimeStore: RoomRuntimeStore

    @Before
    fun setUp() {
        configurationDatabase = AzanConfigurationDatabase.inMemory(context)
        configurationRepository = RoomAzanConfigurationRepository(configurationDatabase)
        runtimeStore = RoomRuntimeStore.inMemory(context)
    }

    @After
    fun tearDown() {
        runtimeStore.close()
        configurationDatabase.close()
    }

    @Test
    fun `recovery calculates three configured prayer days and commits five rules with horizon eight before drain`() = runBlocking {
        saveConfiguration()
        val calculator = RecordingCalculator()
        val drainer = recordingDrainer()
        val coordinator = coordinator(calculator, drainer)

        val result = coordinator.recover(RuntimeReconcileReason.PROCESS_START)

        assertEquals(listOf(LocalDate.of(2026, 8, 9), LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 11)), calculator.inputs.map { it.date })
        calculator.inputs.forEach { input ->
            assertEquals(Coordinates(-36.8485, 174.7633), input.coordinates)
            assertEquals(ZoneOffset.UTC, input.zoneId)
            assertEquals(PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE, input.method)
            assertEquals(PrayerMadhab.SHAFI, input.madhab)
            assertEquals(Duration.ofMinutes(15), input.silentDuration)
        }
        assertEquals(3, result.prayerDays.size)
        assertEquals(listOf("azan:fajr", "azan:dhuhr", "azan:asr", "azan:maghrib", "azan:isha"), result.snapshot.rules.map { it.id.value })
        assertEquals(8, activeHorizon(result.snapshot))
        assertEquals(1, drainer.calls)
        assertTrue(drainer.beforeDrain.single().effects.any { it.status == PendingEffectStatus.PENDING })
        assertTrue(runtimeStore.snapshot().effects.all { it.status == PendingEffectStatus.APPLIED })
    }

    @Test
    fun `legacy partial prayer selection is normalized to all five automatic rules`() = runBlocking {
        configurationRepository.save(
            AzanConfigurationDraft(
                locationMode = LocationMode.CURRENT_DEVICE,
                coordinates = Coordinates(-36.8485, 174.7633),
                zoneId = ZoneOffset.UTC,
                locationNeedsConfirmation = false,
                method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
                madhab = PrayerMadhab.SHAFI,
                enabledPrayers = setOf(Prayer.FAJR),
                silentDuration = Duration.ofMinutes(15),
                locationLabel = "Test location",
            ),
            NOW.minusSeconds(60),
        )

        val result = coordinator(RecordingCalculator(), recordingDrainer())
            .recover(RuntimeReconcileReason.PROCESS_START)

        assertTrue(result.snapshot.rules.all { it.enabled })
        assertEquals(Prayer.entries.toSet(), requireNotNull(configurationRepository.get()).enabledPrayers)
    }

    @Test
    fun `missing configuration fails before calculation runtime mutation or drain`() = runBlocking {
        val calculator = RecordingCalculator()
        val drainer = recordingDrainer()
        val coordinator = coordinator(calculator, drainer)

        val failure = assertFailsWith<AzanCoordinatorException> {
            coordinator.recover(RuntimeReconcileReason.PROCESS_START)
        }

        assertEquals(AzanCoordinatorFailureCode.CONFIGURATION_MISSING, failure.code)
        assertTrue(calculator.inputs.isEmpty())
        assertEquals(DurableRuntimeSnapshot.EMPTY, runtimeStore.snapshot())
        assertEquals(0, drainer.calls)
    }

    @Test
    fun `drain failure leaves reconciled rules and pending effects durable`() = runBlocking {
        saveConfiguration()
        val coordinator = coordinator(RecordingCalculator(), ThrowingDrainer)

        assertFailsWith<ExpectedDrainFailure> {
            coordinator.recover(RuntimeReconcileReason.PROCESS_START)
        }

        val durable = runtimeStore.snapshot()
        assertEquals(5, durable.rules.size)
        assertEquals(8, activeHorizon(durable))
        assertTrue(durable.effects.any { it.status == PendingEffectStatus.PENDING })
    }

    @Test
    fun `ENTER retains current rule and EXIT advances only that prayer while replenishing horizon`() = runBlocking {
        saveConfiguration()
        val drainer = recordingDrainer()
        val coordinator = coordinator(RecordingCalculator(), drainer)
        val initial = coordinator.recover(RuntimeReconcileReason.PROCESS_START).snapshot
        val initialFajr = initial.rules.single { it.id == RuleId("azan:fajr") }
        val enterEvidence = initial.registrations.single {
            it.ruleId == initialFajr.id && it.ruleRevision == initialFajr.revision && it.kind == TransitionKind.ENTER
        }

        val afterEnter = coordinator.deliver(enterEvidence.toTransition()).snapshot
        val retainedFajr = afterEnter.rules.single { it.id == initialFajr.id }

        assertEquals(initialFajr, retainedFajr)
        assertEquals(8, activeHorizon(afterEnter))
        val exitEvidence = afterEnter.registrations.single {
            it.ruleId == retainedFajr.id && it.ruleRevision == retainedFajr.revision && it.kind == TransitionKind.EXIT
        }

        val afterExit = coordinator.deliver(exitEvidence.toTransition()).snapshot
        val advancedFajr = afterExit.rules.single { it.id == initialFajr.id }

        assertEquals(2, advancedFajr.revision)
        assertEquals(LocalDate.of(2026, 8, 11), (advancedFajr.trigger as AbsoluteWindowTrigger).startAt.atZone(ZoneOffset.UTC).toLocalDate())
        assertEquals(initial.rules.filterNot { it.id == initialFajr.id }, afterExit.rules.filterNot { it.id == initialFajr.id })
        assertEquals(8, activeHorizon(afterExit))
        assertEquals(2, afterExit.transitionReceipts.size)
        assertEquals(3, drainer.calls)
    }

    @Test
    fun `concurrent recovery requests are serialized`() = runBlocking {
        saveConfiguration()
        val calculator = BlockingCalculator()
        val coordinator = coordinator(calculator, recordingDrainer())

        withContext(Dispatchers.Default) {
            val first = async { coordinator.recover(RuntimeReconcileReason.PROCESS_START) }
            assertTrue(calculator.firstCallEntered.await(5, TimeUnit.SECONDS))
            val second = async { coordinator.recover(RuntimeReconcileReason.TIME_CHANGED) }
            calculator.releaseFirstCall.countDown()
            awaitAll(first, second)
        }

        assertEquals(1, calculator.maxConcurrentCalls.get())
        assertEquals(6, calculator.inputs.size)
    }

    private suspend fun saveConfiguration() {
        configurationRepository.save(
            AzanConfigurationDraft(
                locationMode = LocationMode.CURRENT_DEVICE,
                coordinates = Coordinates(-36.8485, 174.7633),
                zoneId = ZoneOffset.UTC,
                locationNeedsConfirmation = false,
                method = PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
                madhab = PrayerMadhab.SHAFI,
                enabledPrayers = Prayer.entries.toSet(),
                silentDuration = Duration.ofMinutes(15),
                locationLabel = "Test location",
            ),
            NOW.minusSeconds(60),
        )
    }

    private fun coordinator(
        calculator: PrayerTimeCalculator,
        drainer: AzanEffectDrainer,
    ) = AzanCoordinator(
        configurationRepository = configurationRepository,
        calculator = calculator,
        runtimeStore = runtimeStore,
        effectDrainer = drainer,
        clock = CLOCK,
    )

    private fun recordingDrainer(): RecordingDrainer = RecordingDrainer(
        runtimeStore,
        RuntimePendingEffectExecutor(runtimeStore, listOf(ApplyAllEffects()), CLOCK),
    )

    private fun activeHorizon(snapshot: DurableRuntimeSnapshot): Int = snapshot.registrations.count {
        it.status == RegistrationEvidenceStatus.DESIRED ||
            it.status == RegistrationEvidenceStatus.REGISTERED ||
            it.status == RegistrationEvidenceStatus.BLOCKED
    }

    private fun dev.modekit.runtime.ScheduleRegistrationEvidence.toTransition(): Transition = Transition(
        id = transitionId,
        ruleId = ruleId,
        ruleRevision = ruleRevision,
        kind = kind,
        effectiveAt = triggerAt,
        observedAt = triggerAt,
        source = TriggerSource.SCHEDULE,
    )

    private companion object {
        val NOW: Instant = Instant.parse("2026-08-10T04:00:00Z")
        val CLOCK: Clock = Clock.fixed(NOW, ZoneOffset.UTC)
    }
}

private open class RecordingCalculator : PrayerTimeCalculator {
    val inputs = mutableListOf<PrayerCalculationInput>()

    override fun calculate(input: PrayerCalculationInput): PrayerDay {
        inputs += input
        val localTimes = listOf(LocalTime.of(5, 0), LocalTime.NOON, LocalTime.of(15, 0), LocalTime.of(18, 0), LocalTime.of(20, 0))
        return PrayerDay(
            date = input.date,
            occurrences = Prayer.entries.mapIndexed { index, prayer ->
                val at = input.date.atTime(localTimes[index]).atZone(input.zoneId).toInstant()
                PrayerOccurrence(prayer, at, at.plus(input.silentDuration))
            },
            calculationFingerprint = "fixture:${input.date}",
        )
    }
}

private class BlockingCalculator : RecordingCalculator() {
    val firstCallEntered = CountDownLatch(1)
    val releaseFirstCall = CountDownLatch(1)
    val maxConcurrentCalls = AtomicInteger(0)
    private val concurrentCalls = AtomicInteger(0)
    private val callCount = AtomicInteger(0)

    override fun calculate(input: PrayerCalculationInput): PrayerDay {
        val concurrent = concurrentCalls.incrementAndGet()
        maxConcurrentCalls.updateAndGet { current -> maxOf(current, concurrent) }
        try {
            if (callCount.getAndIncrement() == 0) {
                firstCallEntered.countDown()
                check(releaseFirstCall.await(5, TimeUnit.SECONDS))
            }
            return super.calculate(input)
        } finally {
            concurrentCalls.decrementAndGet()
        }
    }
}

private class RecordingDrainer(
    private val store: RoomRuntimeStore,
    private val executor: RuntimePendingEffectExecutor,
) : AzanEffectDrainer {
    var calls: Int = 0
    val beforeDrain = mutableListOf<DurableRuntimeSnapshot>()

    override suspend fun drain(reason: EffectDrainReason) {
        calls += 1
        beforeDrain += store.snapshot()
        executor.drain(reason)
    }
}

private object ThrowingDrainer : AzanEffectDrainer {
    override suspend fun drain(reason: EffectDrainReason): Unit = throw ExpectedDrainFailure()
}

private class ExpectedDrainFailure : RuntimeException()

private class ApplyAllEffects : PendingEffectHandler {
    override val supportedTypes: Set<PendingEffectType> = PendingEffectType.entries.toSet()
    override fun execute(effect: PendingEffect): EffectExecutionResult = EffectExecutionResult.Applied
}
