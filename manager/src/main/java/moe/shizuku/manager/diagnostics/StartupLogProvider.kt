package moe.shizuku.manager.diagnostics

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.ParcelFileDescriptor
import android.os.Process
import java.io.File
import java.io.FileNotFoundException

/** USB export on ROMs where shell cannot access Android/data. No write operations. */
class StartupLogProvider : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val uid = Binder.getCallingUid()
        if (uid != 2000 && uid != 0 && uid != Process.myUid()) {
            throw SecurityException("Diagnostic logs are available only to ADB shell")
        }
        if (mode != "r" || uri.pathSegments.size != 1 ||
            !uri.pathSegments[0].matches(Regex("startup\\.log(?:\\.[1-4])?"))) {
            throw FileNotFoundException("Unknown diagnostic log")
        }
        val app = context ?: throw FileNotFoundException("Provider unavailable")
        val directory = File(app.createDeviceProtectedStorageContext().filesDir, "startup-logs")
        return ParcelFileDescriptor.open(File(directory, uri.pathSegments[0]), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri) = "text/plain"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
}
