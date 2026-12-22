package moe.shizuku.manager.compat

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.service.SheveryNotificationManager
import moe.shizuku.manager.service.StartupNotificationManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25, 27], application = Application::class)
class Android7CompatibilityTest {
    @Test fun `older Android never tries to enable a nonexistent wireless debugging service`() {
        val context = RuntimeEnvironment.getApplication()
        android.provider.Settings.Global.putInt(context.contentResolver, "adb_wifi_enabled", 0)
        assertFalse(moe.shizuku.manager.adb.AdbArm.armWifiEnabled(context))
        assertFalse(moe.shizuku.manager.adb.AdbArm.disarmWifiEnabled(context))
        assertEquals(0, android.provider.Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled"))
    }
    @Test fun `settings and startup notifications do not require notification channels`() {
        val context = RuntimeEnvironment.getApplication()
        ShizukuSettings.initialize(context)
        StartupNotificationManager.setup(context)
        StartupNotificationManager.showProgress(context, "Android 7 compatibility test")
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(manager).allNotifications.any {
            it.extras.getString(android.app.Notification.EXTRA_TEXT) == "Android 7 compatibility test"
        })
        StartupNotificationManager.dismiss(context)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test fun `stopped server status notification works before Android 8`() {
        val context = RuntimeEnvironment.getApplication()
        ShizukuSettings.initialize(context)
        SheveryNotificationManager.setup(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertTrue(shadowOf(manager).allNotifications.isNotEmpty())
    }
}
