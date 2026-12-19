package moe.shizuku.manager.model

import android.app.Application
import android.os.Binder
import android.os.Bundle
import moe.shizuku.manager.BuildConfig
import moe.shizuku.server.IShizukuApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuApiConstants.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ServiceVersionTest {
    private fun bind(version: String?) {
        val callback = Shizuku::class.java.getDeclaredField("SHIZUKU_APPLICATION").apply {
            isAccessible = true
        }.get(null) as IShizukuApplication
        callback.bindApplication(Bundle().apply {
            putInt(BIND_APPLICATION_SERVER_VERSION, SERVER_VERSION)
            putInt(BIND_APPLICATION_SERVER_PATCH_VERSION, SERVER_PATCH_VERSION)
            if (version != null) putString(BIND_APPLICATION_SERVER_VERSION_NAME, version)
        })
    }

    private fun status() = ServiceStatus(
        apiVersion = Shizuku.getVersion(),
        patchVersion = Shizuku.getServerPatchVersion(),
        versionName = Shizuku.getServerVersionName()
    )

    @Test fun currentServiceDisplaysCompleteInstalledAppVersion() {
        bind(SERVER_VERSION_NAME)
        assertEquals(BuildConfig.VERSION_NAME, status().displayVersion)
    }

    @Test fun olderServiceKeepsItsOwnReleaseVersion() {
        bind("14.6.4")
        assertEquals("14.6.4", status().displayVersion)
        assertNotEquals(BuildConfig.VERSION_NAME, status().displayVersion)
    }

    @Test fun legacyServiceDoesNotInheritNewerReleaseName() {
        bind(SERVER_VERSION_NAME)
        bind(null)
        assertNull(Shizuku.getServerVersionName())
        assertEquals("$SERVER_VERSION.$SERVER_PATCH_VERSION", status().displayVersion)
    }

    @Test fun disconnectedServiceClearsReleaseName() {
        Shizuku::class.java.getDeclaredField("binder").apply {
            isAccessible = true
        }.set(null, Binder())
        bind(SERVER_VERSION_NAME)
        Shizuku.onBinderReceived(null, null)
        assertNull(Shizuku.getServerVersionName())
        assertEquals(-1, Shizuku.getServerPatchVersion())
    }
}
