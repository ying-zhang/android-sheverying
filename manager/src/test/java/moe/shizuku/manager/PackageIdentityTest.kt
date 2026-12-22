package moe.shizuku.manager

import android.app.Application
import android.content.Intent
import com.hamondev.shevery.tasker.PluginContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import rikka.shizuku.server.ServerConstants

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PackageIdentityTest {
    @Test fun managerServerAndAutomationUseInstalledPackage() {
        val app = RuntimeEnvironment.getApplication()
        assertEquals("cn.ying.sheverying", app.packageName)
        assertEquals(app.packageName, PluginContract.MANAGER_PACKAGE)
        assertEquals(app.packageName, ServerConstants.MANAGER_APPLICATION_ID)
        assertNotNull(app.packageManager.resolveContentProvider("${app.packageName}.shizuku", 0))
        assertNotNull(app.packageManager.resolveContentProvider("${app.packageName}.diagnostics", 0))
    }

    @Test fun directControlActionsResolveToExportedPluginReceiver() {
        val app = RuntimeEnvironment.getApplication()
        for (action in listOf(
            PluginContract.ACTION_DIRECT_START,
            PluginContract.ACTION_DIRECT_STOP,
            PluginContract.ACTION_DIRECT_RESTART,
            PluginContract.ACTION_DIRECT_TOGGLE,
        )) {
            val intent = Intent(action).setPackage(app.packageName)
            val receivers = app.packageManager.queryBroadcastReceivers(intent, 0)
            assertTrue("No exported receiver for $action", receivers.any {
                it.activityInfo.name == PluginContract.PLUGIN_RECEIVER &&
                    it.activityInfo.packageName == app.packageName && it.activityInfo.exported
            })
        }
    }
}
