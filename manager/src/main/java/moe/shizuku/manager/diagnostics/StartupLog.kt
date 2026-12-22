package moe.shizuku.manager.diagnostics

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log as AndroidLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Observational only: bounded, asynchronous journal, independent of verbose-log settings. */
object StartupLog {
    private val writer = ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(256), { task -> Thread(task, "startup-journal").apply { isDaemon = true } },
        ThreadPoolExecutor.DiscardPolicy())
    private val timer = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "startup-snapshot").apply { isDaemon = true }
    }
    @Volatile private var app: Context? = null
    private val journal = RollingStartupJournal()

    fun init(context: Context) {
        if (app != null) return
        app = context
        record("I", "Journal", "process started journal=1 version=${moe.shizuku.manager.BuildConfig.VERSION_NAME} " +
            "code=${moe.shizuku.manager.BuildConfig.VERSION_CODE} pid=${android.os.Process.myPid()} " +
            "boot=${runCatching { File("/proc/sys/kernel/random/boot_id").readText().trim() }.getOrDefault("unknown")}")
        writer.execute {
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    recordProcessExits(context)
                }
            }
        }
        timer.scheduleWithFixedDelay({ snapshot("heartbeat") }, 1, 15, TimeUnit.MINUTES)
    }

    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.R)
    private fun recordProcessExits(context: Context) {
        context.getSystemService(android.app.ActivityManager::class.java)
            ?.getHistoricalProcessExitReasons(context.packageName, 0, 3)?.forEach {
                record("I", "ProcessExit", "time=${it.timestamp} process=${it.processName} " +
                    "reason=${it.reason} status=${it.status} importance=${it.importance} description=${it.description}")
            }
    }

    fun snapshot(reason: String) {
        val context = app ?: return
        runCatching { writer.execute { runCatching {
            val cr = context.contentResolver
            record("I", "Snapshot", "$reason unlocked=${context.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked} " +
                "locked=${context.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked} " +
                "adb=${Settings.Global.getString(cr, "adb_enabled")} wifiAdb=${Settings.Global.getString(cr, "adb_wifi_enabled")} " +
                "wifi=${Settings.Global.getString(cr, "wifi_on")} binder=${rikka.shizuku.Shizuku.pingBinder()} " +
                "mode=${moe.shizuku.manager.ShizukuSettings.getLastLaunchMode()} " +
                "bootAdb=${moe.shizuku.manager.ShizukuSettings.getStartOnBootAdb()} " +
                "tcp=${moe.shizuku.manager.ShizukuSettings.isTcpMode()} " +
                "arm=${moe.shizuku.manager.adb.AdbArm.canArm(context)} " +
                "userStop=${moe.shizuku.manager.service.WatchdogManager.isUserStopRequested()}")
        }.onFailure { record("W", "Snapshot", reason, it) } } }
    }

    fun record(level: String, tag: String, message: String, error: Throwable? = null) {
        if (app == null) return
        val wall = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val thread = Thread.currentThread().name
        // Bound individual records as well as the queue and files. Never log ADB keys/preferences.
        val detail = (message + (error?.let { "\n" + AndroidLog.getStackTraceString(it) } ?: "")).take(16384)
        runCatching { writer.execute {
            runCatching {
                val context = app ?: return@execute
                val directory = File(context.createDeviceProtectedStorageContext().filesDir, "startup-logs")
                directory.mkdirs()
                val stamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).format(Date(wall))
                val line = "$stamp elapsed=$elapsed $level/$tag [$thread] $detail\n"
                journal.append(directory, line)
            }.onFailure { AndroidLog.w("StartupJournal", "journal write failed", it) }
        } }
    }

    fun d(tag: String, message: String, error: Throwable? = null): Int { record("D", tag, message, error); return AndroidLog.d(tag, message, error) }
    fun i(tag: String, message: String, error: Throwable? = null): Int { record("I", tag, message, error); return AndroidLog.i(tag, message, error) }
    fun w(tag: String, message: String, error: Throwable? = null): Int { record("W", tag, message, error); return AndroidLog.w(tag, message, error) }
    fun e(tag: String, message: String, error: Throwable? = null): Int { record("E", tag, message, error); return AndroidLog.e(tag, message, error) }
    fun v(tag: String, message: String, error: Throwable? = null): Int { record("V", tag, message, error); return AndroidLog.v(tag, message, error) }
}
