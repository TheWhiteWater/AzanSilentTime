package nz.co.redice.azansilenttime.runtime

import dev.modekit.core.Transition
import dev.modekit.runtime.DurableRuntimeSnapshot
import dev.modekit.runtime.EffectDrainReason
import dev.modekit.runtime.RoomRuntimeStore
import dev.modekit.runtime.RuntimePendingEffectExecutor
import dev.modekit.runtime.RuntimeReconcileReason
import dev.modekit.runtime.RuntimeReconcileRequest
import dev.modekit.schedule.runtime.DefaultRuntimeRegistrationPlanner
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nz.co.redice.azansilenttime.configuration.AzanConfiguration
import nz.co.redice.azansilenttime.configuration.AzanConfigurationRepository
import nz.co.redice.azansilenttime.prayer.AzanRuleProjector
import nz.co.redice.azansilenttime.prayer.Prayer
import nz.co.redice.azansilenttime.prayer.PrayerCalculationInput
import nz.co.redice.azansilenttime.prayer.PrayerDay
import nz.co.redice.azansilenttime.prayer.PrayerTimeCalculator

enum class AzanCoordinatorFailureCode {
    CONFIGURATION_MISSING,
}

class AzanCoordinatorException(
    val code: AzanCoordinatorFailureCode,
    message: String,
) : IllegalStateException(message)

fun interface AzanEffectDrainer {
    suspend fun drain(reason: EffectDrainReason)
}

class ModeKitEffectDrainer(
    private val executor: RuntimePendingEffectExecutor,
) : AzanEffectDrainer {
    override suspend fun drain(reason: EffectDrainReason) {
        executor.drain(reason)
    }
}

data class AzanCoordinatorResult(
    val prayerDays: List<PrayerDay>,
    val snapshot: DurableRuntimeSnapshot,
)

class AzanCoordinator(
    private val configurationRepository: AzanConfigurationRepository,
    private val calculator: PrayerTimeCalculator,
    private val runtimeStore: RoomRuntimeStore,
    private val effectDrainer: AzanEffectDrainer,
    private val clock: Clock = Clock.systemUTC(),
    private val projector: AzanRuleProjector = AzanRuleProjector(),
) {
    private val mutex = Mutex()
    private val registrationPlanner = DefaultRuntimeRegistrationPlanner(limit = TRANSITION_HORIZON)

    suspend fun recover(reason: RuntimeReconcileReason): AzanCoordinatorResult = mutex.withLock {
        val now = Instant.now(clock)
        reconcileAndDrain(
            reason = reason,
            now = now,
            requestId = recoveryRequestId(reason, now),
        )
    }

    suspend fun deliver(transition: Transition): AzanCoordinatorResult = mutex.withLock {
        runtimeStore.ingestTransition(transition)
        reconcileAndDrain(
            reason = RuntimeReconcileReason.RULE_MUTATED,
            now = transition.observedAt,
            requestId = "delivery:${transition.id.value}",
        )
    }

    private suspend fun reconcileAndDrain(
        reason: RuntimeReconcileReason,
        now: Instant,
        requestId: String,
    ): AzanCoordinatorResult {
        val configuration = configurationRepository.get()
            ?: throw AzanCoordinatorException(
                AzanCoordinatorFailureCode.CONFIGURATION_MISSING,
                "Azan configuration must be saved before runtime recovery",
            )
        val prayerDays = calculatePrayerDays(configuration, now)
        val existing = runtimeStore.snapshot()
        val rules = projector.project(
            existingRules = existing.rules,
            prayerDays = prayerDays,
            enabledPrayers = if (configuration.automationEnabled) Prayer.entries.toSet() else emptySet(),
            now = now,
        )
        runtimeStore.reconcile(
            RuntimeReconcileRequest(
                id = requestId,
                reason = reason,
                rules = rules,
                now = now,
                zoneId = configuration.zoneId,
            ),
            registrationPlanner,
        )
        effectDrainer.drain(reason.toDrainReason())
        val finalSnapshot = runtimeStore.snapshot()
        val finalRulesById = finalSnapshot.rules.associateBy { it.id }
        return AzanCoordinatorResult(
            prayerDays = prayerDays,
            snapshot = finalSnapshot.copy(
                rules = rules.map { projected -> finalRulesById.getValue(projected.id) },
            ),
        )
    }

    private fun calculatePrayerDays(
        configuration: AzanConfiguration,
        now: Instant,
    ): List<PrayerDay> {
        val currentDate = now.atZone(configuration.zoneId).toLocalDate()
        return listOf(
            currentDate.minusDays(1),
            currentDate,
            currentDate.plusDays(1),
        ).map { date -> calculator.calculate(configuration.calculationInput(date)) }
    }

    private fun AzanConfiguration.calculationInput(date: LocalDate): PrayerCalculationInput =
        PrayerCalculationInput(
            date = date,
            coordinates = coordinates,
            zoneId = zoneId,
            method = method,
            madhab = madhab,
            silentDuration = silentDuration,
        )

    private fun RuntimeReconcileReason.toDrainReason(): EffectDrainReason =
        if (this == RuntimeReconcileReason.CAPABILITY_CHANGED) {
            EffectDrainReason.CAPABILITY_CHANGED
        } else {
            EffectDrainReason.NORMAL
        }

    private fun recoveryRequestId(
        reason: RuntimeReconcileReason,
        now: Instant,
    ): String = "${reason.name.lowercase()}:${now.epochSecond}:${now.nano}"

    private companion object {
        const val TRANSITION_HORIZON: Int = 8
    }
}
