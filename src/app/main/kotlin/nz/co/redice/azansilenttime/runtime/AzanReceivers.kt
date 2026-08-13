package nz.co.redice.azansilenttime.runtime

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.modekit.core.Transition
import dev.modekit.runtime.RuntimeReconcileReason
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nz.co.redice.azansilenttime.BuildConfig
import nz.co.redice.azansilenttime.configuration.AzanConfigurationRepository

interface AzanBackgroundRuntime {
    suspend fun deliver(transition: Transition)
    suspend fun recover(reason: RuntimeReconcileReason)
}

fun interface CurrentSystemZoneProvider {
    fun current(): ZoneId
}

class CoordinatorAzanBackgroundRuntime(
    private val coordinator: AzanCoordinator,
    private val configurationRepository: AzanConfigurationRepository,
    private val clock: Clock,
    private val currentSystemZoneProvider: CurrentSystemZoneProvider,
) : AzanBackgroundRuntime {
    override suspend fun deliver(transition: Transition) {
        coordinator.deliver(transition)
    }

    override suspend fun recover(reason: RuntimeReconcileReason) {
        if (reason == RuntimeReconcileReason.TIMEZONE_CHANGED) {
            configurationRepository.onSystemTimezoneChanged(
                zoneId = currentSystemZoneProvider.current(),
                now = Instant.now(clock),
            )
        }
        try {
            coordinator.recover(reason)
        } catch (error: AzanCoordinatorException) {
            if (error.code != AzanCoordinatorFailureCode.CONFIGURATION_MISSING) throw error
        }
    }
}

object AzanRuntimeLocator {
    private val runtime = AtomicReference<AzanBackgroundRuntime?>()

    fun install(value: AzanBackgroundRuntime) {
        runtime.set(value)
    }

    internal fun current(): AzanBackgroundRuntime? = runtime.get()

    internal fun clearForTest() {
        runtime.set(null)
    }
}

class BoundedReceiverDispatcher(
    private val timeoutMillis: Long = DEFAULT_RECEIVER_TIMEOUT_MILLIS,
) {
    init {
        require(timeoutMillis in 1 until ANDROID_BROADCAST_DEADLINE_MILLIS)
    }

    suspend fun run(block: suspend () -> Unit): Boolean =
        withTimeoutOrNull(timeoutMillis) {
            block()
            true
        } ?: false

    private companion object {
        const val DEFAULT_RECEIVER_TIMEOUT_MILLIS: Long = 9_000
        const val ANDROID_BROADCAST_DEADLINE_MILLIS: Long = 10_000
    }
}

object RecoveryActionMapper {
    fun reason(action: String?): RuntimeReconcileReason? = when (action) {
        Intent.ACTION_BOOT_COMPLETED -> RuntimeReconcileReason.BOOT
        Intent.ACTION_TIME_CHANGED -> RuntimeReconcileReason.TIME_CHANGED
        Intent.ACTION_TIMEZONE_CHANGED -> RuntimeReconcileReason.TIMEZONE_CHANGED
        Intent.ACTION_MY_PACKAGE_REPLACED -> RuntimeReconcileReason.PACKAGE_REPLACED
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
            RuntimeReconcileReason.CAPABILITY_CHANGED
        else -> null
    }
}

class AzanTransitionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val decoded = TransitionIntentDecoder.decode(intent, Instant.now()) ?: return
        val transition = if (
            BuildConfig.DEBUG && intent.getBooleanExtra(DEBUG_OBSERVED_AT_EFFECTIVE, false)
        ) {
            decoded.copy(observedAt = decoded.effectiveAt)
        } else {
            decoded
        }
        val runtime = AzanRuntimeLocator.current() ?: return
        val pending = goAsync()
        RECEIVER_SCOPE.launch {
            try {
                RECEIVER_DISPATCHER.run { runtime.deliver(transition) }
            } finally {
                pending?.finish()
            }
        }
    }
}

abstract class BoundedAzanRecoveryReceiver : BroadcastReceiver() {
    final override fun onReceive(context: Context, intent: Intent) {
        val reason = RecoveryActionMapper.reason(intent.action) ?: return
        val runtime = AzanRuntimeLocator.current() ?: return
        val pending = goAsync()
        RECEIVER_SCOPE.launch {
            try {
                RECEIVER_DISPATCHER.run { runtime.recover(reason) }
            } finally {
                pending?.finish()
            }
        }
    }
}

class AzanRecoveryReceiver : BoundedAzanRecoveryReceiver()

class AzanExactAlarmCapabilityReceiver : BoundedAzanRecoveryReceiver()

private const val DEBUG_OBSERVED_AT_EFFECTIVE =
    "nz.co.redice.azansilenttime.debug.OBSERVED_AT_EFFECTIVE"
private val RECEIVER_SCOPE = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val RECEIVER_DISPATCHER = BoundedReceiverDispatcher()
