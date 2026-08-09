package nz.co.redice.azansilenttime.runtime

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import dev.modekit.core.Transition
import dev.modekit.core.TransitionKind
import dev.modekit.runtime.RuntimeReconcileReason
import dev.modekit.schedule.android.TransitionAlarmContract
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AzanReceiversTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun resetLocator() {
        AzanRuntimeLocator.clearForTest()
    }

    @Test
    fun `bounded dispatcher completes normal work and times out below broadcast deadline`() = runBlocking {
        assertTrue(BoundedReceiverDispatcher(timeoutMillis = 100).run { Unit })
        assertFalse(BoundedReceiverDispatcher(timeoutMillis = 25).run { delay(250) })
    }

    @Test
    fun `recovery mapper allowlists every supported action and rejects unknown`() {
        assertEquals(RuntimeReconcileReason.BOOT, RecoveryActionMapper.reason(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(RuntimeReconcileReason.TIME_CHANGED, RecoveryActionMapper.reason(Intent.ACTION_TIME_CHANGED))
        assertEquals(RuntimeReconcileReason.TIMEZONE_CHANGED, RecoveryActionMapper.reason(Intent.ACTION_TIMEZONE_CHANGED))
        assertEquals(RuntimeReconcileReason.PACKAGE_REPLACED, RecoveryActionMapper.reason(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertEquals(
            RuntimeReconcileReason.CAPABILITY_CHANGED,
            RecoveryActionMapper.reason(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED),
        )
        assertEquals(null, RecoveryActionMapper.reason("foreign.action"))
        assertEquals(null, RecoveryActionMapper.reason(null))
    }

    @Test
    fun `transition receiver delegates only a valid strict payload`() {
        val runtime = RecordingRuntime()
        AzanRuntimeLocator.install(runtime)

        AzanTransitionReceiver().onReceive(context, validTransitionIntent())

        assertTrue(runtime.latch.await(2, TimeUnit.SECONDS))
        assertEquals("transition-1", runtime.transition?.id?.value)
        assertEquals(TransitionKind.EXIT, runtime.transition?.kind)

        val malformedRuntime = RecordingRuntime()
        AzanRuntimeLocator.install(malformedRuntime)
        AzanTransitionReceiver().onReceive(context, Intent("bad"))
        assertFalse(malformedRuntime.latch.await(200, TimeUnit.MILLISECONDS))
    }

    @Test
    fun `split recovery receivers delegate boot and capability reasons`() {
        val bootRuntime = RecordingRuntime()
        AzanRuntimeLocator.install(bootRuntime)
        AzanRecoveryReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(bootRuntime.latch.await(2, TimeUnit.SECONDS))
        assertEquals(RuntimeReconcileReason.BOOT, bootRuntime.reason)

        val capabilityRuntime = RecordingRuntime()
        AzanRuntimeLocator.install(capabilityRuntime)
        AzanExactAlarmCapabilityReceiver().onReceive(
            context,
            Intent(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED),
        )
        assertTrue(capabilityRuntime.latch.await(2, TimeUnit.SECONDS))
        assertEquals(RuntimeReconcileReason.CAPABILITY_CHANGED, capabilityRuntime.reason)
    }

    private fun validTransitionIntent(): Intent = Intent(TransitionAlarmContract.ACTION)
        .putExtra(TransitionAlarmContract.EXTRA_SCHEMA_VERSION, TransitionAlarmContract.SCHEMA_VERSION)
        .putExtra(TransitionAlarmContract.EXTRA_TRANSITION_ID, "transition-1")
        .putExtra(TransitionAlarmContract.EXTRA_RULE_ID, "azan:fajr")
        .putExtra(TransitionAlarmContract.EXTRA_RULE_REVISION, 1L)
        .putExtra(TransitionAlarmContract.EXTRA_KIND, TransitionKind.EXIT.name)
        .putExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_EPOCH_SECOND, 1_786_200_000L)
        .putExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_NANO, 0)
}

private class RecordingRuntime : AzanBackgroundRuntime {
    val latch = CountDownLatch(1)
    var transition: Transition? = null
    var reason: RuntimeReconcileReason? = null

    override suspend fun deliver(transition: Transition) {
        this.transition = transition
        latch.countDown()
    }

    override suspend fun recover(reason: RuntimeReconcileReason) {
        this.reason = reason
        latch.countDown()
    }
}
