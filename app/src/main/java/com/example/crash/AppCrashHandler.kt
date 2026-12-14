package com.example.crash

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import com.example.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Global uncaught exception black box installed at the earliest possible moment in the main
 * process (`Application.onCreate()` and `MainActivity.onCreate()` before `super.onCreate()`).
 *
 * When any uncaught [Throwable] hits the main process:
 * 1. Persists the full diagnostic header + `Log.getStackTraceString(throwable)` synchronously
 *    to [SharedPreferences] (`commit()`) AND a private crash file so cross-process reads never miss.
 * 2. Launches [CrashReportActivity] in the isolated `:crash_report` process with
 *    `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TASK` to display the raw stack trace directly
 *    on the device screen without Jetpack Compose or any drawable resources.
 */
object AppCrashHandler {

    const val PREFS_NAME: String = "cay_tri_thuc_crash_box"
    const val KEY_LAST_STACK_TRACE: String = "last_stack_trace"
    const val KEY_LAST_CRASH_TIME_MS: String = "last_crash_time_ms"
    const val EXTRA_STACK_TRACE: String = "extra_stack_trace"
    const val CRASH_FILE_NAME: String = "last_crash_trace.txt"
    private const val CRASH_PROCESS_SUFFIX: String = ":crash_report"
    private const val MAX_INTENT_EXTRA_CHARS: Int = 180_000
    private const val TAG: String = "AppCrashHandler"

    private val installed = AtomicBoolean(false)
    private val handlingCrash = AtomicBoolean(false)

    fun install(context: Context) {
        val appContext = context.applicationContext ?: context
        if (isCrashReportProcess(appContext)) return
        if (!installed.compareAndSet(false, true)) return

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            handleUncaughtException(
                appContext = appContext,
                thread = thread,
                throwable = throwable,
                previousHandler = previousHandler,
            )
        }
    }

    fun isCrashReportProcess(context: Context): Boolean {
        val processName = currentProcessName(context)
        return processName != null && processName.endsWith(CRASH_PROCESS_SUFFIX)
    }

    fun formatCrashReport(thread: Thread, throwable: Throwable, timestampMs: Long = System.currentTimeMillis()): String {
        val timeText = runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(timestampMs))
        }.getOrDefault(timestampMs.toString())
        val abis = runCatching { Build.SUPPORTED_ABIS?.joinToString(", ") ?: "unknown" }
            .getOrDefault("unknown")
        val stackTrace = runCatching { Log.getStackTraceString(throwable) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: runCatching { throwable.stackTraceToString() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "${throwable::class.java.name}: ${throwable.message}"

        return buildString {
            appendLine("=== CÂY TRI THỨC — CRASH BLACK BOX ===")
            appendLine("Time: $timeText")
            appendLine("App: ${BuildConfig.APPLICATION_ID} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.BRAND} / ${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: $abis")
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine("Exception: ${throwable::class.java.name}: ${throwable.message}")
            appendLine("----------------------------------------")
            append(stackTrace)
        }
    }

    fun readLastCrashReport(context: Context, intentExtra: String?): String {
        if (!intentExtra.isNullOrBlank()) return intentExtra
        val fromFile = runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.readText() else null
        }.getOrNull()
        if (!fromFile.isNullOrBlank()) return fromFile

        val fromPrefs = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_STACK_TRACE, null)
        }.getOrNull()
        if (!fromPrefs.isNullOrBlank()) return fromPrefs

        return "Không tìm thấy stack trace đã lưu."
    }

    private fun handleUncaughtException(
        appContext: Context,
        thread: Thread,
        throwable: Throwable,
        previousHandler: Thread.UncaughtExceptionHandler?,
    ) {
        if (!handlingCrash.compareAndSet(false, true)) {
            previousHandler?.uncaughtException(thread, throwable)
            return
        }

        val nowMs = System.currentTimeMillis()
        val report = formatCrashReport(thread, throwable, nowMs)

        runCatching { Log.e(TAG, report) }

        // 1. Synchronous SharedPreferences commit()
        runCatching {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_STACK_TRACE, report)
                .putLong(KEY_LAST_CRASH_TIME_MS, nowMs)
                .commit()
        }

        // 2. Backup synchronous file write for reliable cross-process reads on all OEMs
        runCatching {
            File(appContext.filesDir, CRASH_FILE_NAME).writeText(report)
        }

        // 3. Launch isolated :crash_report Activity directly with NEW_TASK | CLEAR_TASK
        val launched = runCatching {
            val intent = Intent(appContext, CrashReportActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                )
                putExtra(EXTRA_STACK_TRACE, report.take(MAX_INTENT_EXTRA_CHARS))
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)

        if (launched) {
            runCatching { Thread.sleep(250L) }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        } else {
            previousHandler?.uncaughtException(thread, throwable)
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    private fun currentProcessName(context: Context): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val name = runCatching { Application.getProcessName() }.getOrNull()
            if (!name.isNullOrBlank()) return name
        }
        val fromProc = runCatching {
            File("/proc/self/cmdline").readText().trim { it <= ' ' || it == '\u0000' }
        }.getOrNull()
        if (!fromProc.isNullOrBlank()) return fromProc

        return runCatching {
            val pid = Process.myPid()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
        }.getOrNull()
    }
}
