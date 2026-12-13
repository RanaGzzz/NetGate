package com.aistudio.netgate.service

import android.content.Context
import android.os.Build
import com.aistudio.netgate.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One recorded crash, already reduced to what the diagnostics screen shows.
 */
data class CrashReport(
    val timestampMs: Long,
    val headline: String,
    val detail: String
)

/**
 * Captures uncaught exceptions into plain text files so a crash can be read and copied out of the
 * app instead of only living in logcat. The handler always hands control back to the platform
 * handler, so crash behaviour (and Play Console reporting) is unchanged.
 */
object CrashLogRecorder {

    private const val DIR_NAME = "crash-logs"
    private const val FILE_PREFIX = "crash-"
    private const val MAX_REPORTS = 5
    private const val MAX_DETAIL_CHARS = 8_000
    private const val EXCEPTION_PREFIX = "exception: "
    private const val REDACTED_MESSAGE = "<redacted>"

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeCrashReport(appContext, thread, throwable) }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                // Last handler in the chain: same termination path as before, behind the seam
                // that keeps a Robolectric run from ending the Gradle test executor.
                ProcessTerminator.terminate()
            }
        }
    }

    /** Writes a report for [throwable] and keeps only the newest [MAX_REPORTS] files. */
    internal fun writeCrashReport(context: Context, thread: Thread, throwable: Throwable): File? {
        return runCatching {
            val dir = crashDir(context)
            val now = System.currentTimeMillis()
            val text = buildString {
                appendLine("NetGate crash report")
                appendLine("time: ${isoTimestamp(now)}")
                appendLine("version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                if (BuildConfig.GIT_COMMIT_SHA.isNotBlank()) {
                    appendLine("commit: ${BuildConfig.GIT_COMMIT_SHA}")
                }
                appendLine(
                    "device: ${Build.MANUFACTURER} ${Build.MODEL} • " +
                        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                )
                @Suppress("DEPRECATION")
                val threadId = thread.id
                appendLine("thread: ${thread.name} (id $threadId)")
                appendLine("$EXCEPTION_PREFIX${throwable.javaClass.name}: $REDACTED_MESSAGE")
                appendLine()
                appendLine(sanitizedStackTrace(throwable).take(MAX_DETAIL_CHARS))
                // Nested causes and suppressed exceptions are rendered by sanitizedStackTrace().
            }
            val file = File(dir, "$FILE_PREFIX$now.txt")
            file.writeText(text)
            trim(dir)
            AppLogCollector.crash(
                tag = "Crash",
                title = "App crash: ${throwable.javaClass.simpleName}",
                message = "${throwable.javaClass.name}: $REDACTED_MESSAGE on ${thread.name}",
                stackTrace = sanitizedStackTrace(throwable),
                timestampMs = now
            )
            file
        }.getOrNull()
    }

    /**
     * Renders a throwable without its exception messages, while preserving the exception type and
     * useful stack frames. Nested causes and suppressed exceptions are included without messages.
     */
    internal fun sanitizedStackTrace(throwable: Throwable): String {
        val builder = StringBuilder()
        renderThrowable(builder, throwable, "", "")
        return builder.toString().trimEnd()
    }

    private fun renderThrowable(
        out: StringBuilder,
        throwable: Throwable,
        indent: String,
        prefix: String
    ) {
        out.append(indent).append(prefix).append(throwable.javaClass.name).appendLine()
        for (frame in throwable.stackTrace) {
            out.append(indent).append("\tat ").append(frame.toString()).appendLine()
        }
        for (suppressed in throwable.suppressed) {
            renderThrowable(out, suppressed, "$indent  ", "Suppressed: ")
        }
        throwable.cause?.let { cause ->
            renderThrowable(out, cause, indent, "Caused by: ")
        }
    }

    /** Stored crashes, newest first. */
    fun reports(context: Context): List<CrashReport> {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.startsWith(FILE_PREFIX) }
            .sortedByDescending { it.name }
            .mapNotNull { file ->
                runCatching {
                    val text = file.readText()
                    CrashReport(
                        timestampMs = timestampOf(file),
                        // Keep only the exception type in the shared headline; never store or
                        // expose the original exception message, even for older crash files.
                        headline = text.lineSequence()
                            .firstOrNull { it.startsWith(EXCEPTION_PREFIX) }
                            ?.removePrefix(EXCEPTION_PREFIX)
                            ?.substringBefore(':')
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: "Unknown crash",
                        detail = text
                    )
                }.getOrNull()
            }
    }

    fun clear(context: Context) {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        dir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun crashDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun trim(dir: File) {
        dir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.startsWith(FILE_PREFIX) }
            .sortedByDescending { it.name }
            .drop(MAX_REPORTS)
            .forEach { runCatching { it.delete() } }
    }

    private fun timestampOf(file: File): Long {
        return file.name.removePrefix(FILE_PREFIX).removeSuffix(".txt").toLongOrNull()
            ?: file.lastModified()
    }

    private fun isoTimestamp(timestampMs: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMs))
    }
}
