package com.moaz.cashier.util

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Last-crash recorder (v1.10.14).
 *
 * The owner reported the app closing by itself twice with no error
 * message. Without a stack trace that is impossible to diagnose from
 * screenshots, so an uncaught-exception handler now writes the crash
 * (time, app version, thread, exception + stack) to an internal file
 * BEFORE delegating to the previous handler — the app still closes
 * exactly as before (no fake recovery), but Settings -> About shows
 * «آخر خطأ» with copy/share so the owner can send the report.
 *
 * Note: a process killed by the system (low memory / battery
 * management) runs no handler, so an empty log after a silent close
 * is itself diagnostic: it points at a system kill, not a crash.
 */
object CrashLog {

    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_CHARS = 12000

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                write(appContext, thread, throwable)
            } catch (t: Throwable) {
                // Recording must never mask the original crash.
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                // No previous handler: keep the platform behaviour of
                // terminating the process after an uncaught exception.
                android.os.Process.killProcess(android.os.Process.myPid())
                System.exit(10)
            }
        }
    }

    private fun write(context: Context, thread: Thread, throwable: Throwable) {
        val version = try {
            context.packageManager
                .getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (t: Throwable) {
            "?"
        }
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            .format(Date())
        val stack = StringWriter().also { writer ->
            throwable.printStackTrace(PrintWriter(writer))
        }.toString().take(MAX_CHARS)
            // Security: redact emails/URIs/paths before sharing.
            .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+"), "<email>")
            .replace(Regex("(content|file)://\\S+"), "<uri>")
            .replace(Regex("/(data|storage|sdcard)/\\S+"), "<path>")
        val report = buildString {
            appendLine("CASHIER crash report")
            appendLine("Time: $stamp")
            appendLine("Version: $version")
            appendLine("Thread: ${thread.name}")
            appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message}")
            appendLine()
            append(stack)
        }.take(MAX_CHARS)
        File(context.filesDir, FILE_NAME).writeText(report)
    }

    /** Records a non-crash failure (e.g. PDF save/share) as last error. */
    fun record(context: Context, label: String, detail: String) {
        try {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            // Never overwrite a real crash report with a soft error.
            if (file.exists() &&
                file.readText().contains("CASHIER crash report")) return
            file.writeText(
                "CASHIER last error\nTime: $stamp\n$label: $detail\n"
            )
        } catch (t: Throwable) { }
    }

    /** The recorded crash report, or null when none was recorded. */
    fun read(context: Context): String? {
        return try {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            if (file.exists() && file.length() > 0L) {
                file.readText().take(64_000).takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (t: Throwable) {
            null
        }
    }

    fun clear(context: Context) {
        try {
            File(context.applicationContext.filesDir, FILE_NAME).delete()
        } catch (t: Throwable) {
            // Best effort only.
        }
    }
}
