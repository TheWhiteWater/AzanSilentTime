package nz.co.redice.azansilenttime

import android.app.Application
import android.os.SystemClock
import dagger.hilt.android.HiltAndroidApp
import dev.modekit.runtime.RuntimeReconcileReason
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nz.co.redice.azansilenttime.runtime.AzanBackgroundRuntime
import nz.co.redice.azansilenttime.runtime.AzanCoordinatorException
import nz.co.redice.azansilenttime.runtime.AzanCoordinatorFailureCode
import nz.co.redice.azansilenttime.runtime.AzanRuntimeLocator

@HiltAndroidApp
class AzanApplication : Application() {
    @Inject lateinit var backgroundRuntime: AzanBackgroundRuntime

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        AzanRuntimeLocator.install(backgroundRuntime)
        applicationScope.launch {
            delay(EarlyBootProcessStartDelayPolicy.delayMillis(SystemClock.elapsedRealtime()))
            try {
                backgroundRuntime.recover(RuntimeReconcileReason.PROCESS_START)
            } catch (error: AzanCoordinatorException) {
                if (error.code != AzanCoordinatorFailureCode.CONFIGURATION_MISSING) throw error
            }
        }
    }
}

object EarlyBootProcessStartDelayPolicy {
    private const val STABLE_BOOT_UPTIME_MILLIS: Long = 120_000

    fun delayMillis(elapsedRealtimeMillis: Long): Long =
        (STABLE_BOOT_UPTIME_MILLIS - elapsedRealtimeMillis).coerceAtLeast(0L)
}
