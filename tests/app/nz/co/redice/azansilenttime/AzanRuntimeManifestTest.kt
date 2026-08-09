package nz.co.redice.azansilenttime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import dev.modekit.dnd.android.ModeKitZenConditionProviderService
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import nz.co.redice.azansilenttime.runtime.AzanExactAlarmCapabilityReceiver
import nz.co.redice.azansilenttime.runtime.AzanRecoveryReceiver
import nz.co.redice.azansilenttime.runtime.AzanTransitionReceiver
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AzanRuntimeManifestTest {
    @Test
    fun `manifest owns exact alarm DND and recovery capabilities without privileged or background scope`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES,
        )
        val permissions = info.requestedPermissions.orEmpty().toSet()

        assertTrue(Manifest.permission.SCHEDULE_EXACT_ALARM in permissions)
        assertTrue(Manifest.permission.ACCESS_NOTIFICATION_POLICY in permissions)
        assertTrue(Manifest.permission.RECEIVE_BOOT_COMPLETED in permissions)
        assertFalse("android.permission.USE_EXACT_ALARM" in permissions)
        assertFalse(Manifest.permission.ACCESS_BACKGROUND_LOCATION in permissions)
        assertFalse(Manifest.permission.INTERNET in permissions)

        val receivers = checkNotNull(info.receivers)
        assertFalse(receivers.single { it.name == AzanTransitionReceiver::class.java.name }.exported)
        assertTrue(receivers.single { it.name == AzanRecoveryReceiver::class.java.name }.exported)
        assertFalse(receivers.single { it.name == AzanExactAlarmCapabilityReceiver::class.java.name }.exported)

        val conditionProvider = checkNotNull(info.services).single {
            it.name == ModeKitZenConditionProviderService::class.java.name
        }
        assertTrue(conditionProvider.exported)
        assertEquals(Manifest.permission.BIND_CONDITION_PROVIDER_SERVICE, conditionProvider.permission)
    }
}
