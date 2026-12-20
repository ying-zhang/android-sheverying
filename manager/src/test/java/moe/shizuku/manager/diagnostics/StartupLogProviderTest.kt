package moe.shizuku.manager.diagnostics

import android.app.Application
import android.content.pm.ProviderInfo
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBinder

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [30], application = Application::class)
class StartupLogProviderTest {
    private lateinit var provider: StartupLogProvider
    private val uri = Uri.parse("content://cn.ying.sherverying.diagnostics/startup.log")

    @Before fun prepare() {
        val app = RuntimeEnvironment.getApplication()
        provider = StartupLogProvider()
        provider.attachInfo(app, ProviderInfo().apply { authority = "cn.ying.sherverying.diagnostics" })
        val directory = File(app.createDeviceProtectedStorageContext().filesDir, "startup-logs")
        directory.mkdirs()
        File(directory, "startup.log").writeText("startup record\n")
    }

    @Test fun shellCanReadInternalJournal() {
        ShadowBinder.setCallingUid(2000)
        val text = ParcelFileDescriptor.AutoCloseInputStream(provider.openFile(uri, "r")).bufferedReader().use { it.readText() }
        assertEquals("startup record\n", text)
    }

    @Test(expected = SecurityException::class) fun anotherAppCannotRead() {
        ShadowBinder.setCallingUid(12345)
        provider.openFile(uri, "r")
    }

    @Test(expected = java.io.FileNotFoundException::class) fun shellCannotReadOtherFiles() {
        ShadowBinder.setCallingUid(2000)
        provider.openFile(Uri.parse("content://cn.ying.sherverying.diagnostics/../shared_prefs/settings.xml"), "r")
    }

    @Test(expected = java.io.FileNotFoundException::class) fun shellCannotWrite() {
        ShadowBinder.setCallingUid(2000)
        provider.openFile(uri, "rw")
    }
}
