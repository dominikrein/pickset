package app.twinpic

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Keeps the last crash in a local file so the user can share it on the next start.
 * Nothing is sent automatically: the app has no internet permission, the report leaves the
 * device only through the share sheet (mail, messenger), and the user sees it first.
 */
object CrashReporter {

    private const val FILE = "last_crash.txt"
    private const val TAG = "CrashReporter"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                file(app).writeText(report(app, thread, error))
            } catch (e: Exception) {
                Log.w(TAG, "Could not write crash report", e)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun pending(context: Context): String? = file(context).takeIf { it.exists() }?.readText()

    fun discard(context: Context) {
        file(context).delete()
    }

    /** Share sheet with the report as plain text; the user picks the app and the recipient. */
    fun shareIntent(context: Context, report: String): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.crash_subject))
            putExtra(Intent.EXTRA_TEXT, report)
        },
        context.getString(R.string.crash_chooser),
    )

    private fun file(context: Context) = File(context.filesDir, FILE)

    private fun report(context: Context, thread: Thread, error: Throwable): String {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val version = context.packageManager.getPackageInfo(context.packageName, 0).let {
            "${it.versionName} (${it.longVersionCode})"
        }
        return buildString {
            appendLine("Twinpic $version")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Time: ${ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}")
            appendLine("Thread: ${thread.name}")
            appendLine()
            // Keep it short enough for any messenger.
            append(trace.take(12_000))
        }
    }
}
