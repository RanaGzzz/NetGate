package com.aistudio.netgate

import android.content.Context
import com.aistudio.netgate.service.ProcessTerminator
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local-only, append-only diagnostics log (`filesDir/logs/netgate.log`, rotated at ~512 KB into a
 * single `netgate.log.1` backup, so at most two files exist) plus the default uncaught-exception
 * handler that feeds it.
 *
 * Nothing is ever uploaded. Only fixed, self-authored text is written: exception classes and stack
 * frames are recorded, exception *messages* are deliberately not, and callers must never pass
 * domains, IPs, package names, config text or keys.
 */
object AppLog {

    /**
     * Injectable file operations used by log rotation. Tests can replace this with a deterministic
     * implementation; production uses [RealAppLogFileOperations].
     */
    internal interface AppLogFileOperations {
        fun rename(source: File, target: File): Boolean
        fun copy(source: File, target: File, overwrite: Boolean): Boolean
        fun truncate(file: File): Boolean
        fun delete(file: File): Boolean
    }

    internal object RealAppLogFileOperations : AppLogFileOperations {
        override fun rename(source: File, target: File): Boolean = source.renameTo(target)
        override fun copy(source: File, target: File, overwrite: Boolean): Boolean =
            try {
                source.copyTo(target, overwrite = overwrite)
                true
            } catch (e: Exception) {
                false
            }
        override fun truncate(file: File): Boolean =
            try {
                java.io.RandomAccessFile(file, "rw").use { it.setLength(0L) }
                true
            } catch (e: Exception) {
                false
            }
        override fun delete(file: File): Boolean = file.delete()
    }

    internal var fileOperations: AppLogFileOperations = RealAppLogFileOperations

    private const val DIR_NAME = "logs"
    private const val FILE_NAME = "netgate.log"
    private const val ROTATED_NAME = "$FILE_NAME.1"
    private const val MAX_BYTES = 512L * 1024L
    private const val MAX_FRAMES = 20

    private val lock = Any()

    @Volatile
    private var logDir: File? = null

    /** The handler installed by the last [install]; used to avoid nesting handlers. */
    @Volatile
    private var installedHandler: Thread.UncaughtExceptionHandler? = null

    /**
     * Installs the crash handler and points the log at [context]'s private files directory.
     *
     * Installing again in the same process only repoints the log: wrapping an already-installed
     * handler would record one crash once per layer (and grow the chain without bound wherever the
     * application is recreated in a single JVM, which is what a Robolectric suite does per class).
     */
    fun install(context: Context) {
        logDir = File(context.applicationContext.filesDir, DIR_NAME)
        synchronized(lock) {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current != null && current === installedHandler) return
            val previous = current
            val handler = Thread.UncaughtExceptionHandler { thread, throwable ->
                runCatching { recordCrash(thread, throwable) }
                // Chain to the previous handler so crash behaviour is unchanged.
                if (previous != null) {
                    previous.uncaughtException(thread, throwable)
                } else {
                    // Last handler in the chain: end the process exactly as the platform would.
                    // The seam keeps a Robolectric run (tests) from ending the Gradle test executor.
                    ProcessTerminator.terminate()
                }
            }
            installedHandler = handler
            Thread.setDefaultUncaughtExceptionHandler(handler)
        }
    }

    fun info(tag: String, message: String) {
        append("I", tag, message)
    }

    fun warn(tag: String, message: String) {
        append("W", tag, message)
    }

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        append("E", tag, message)
        if (throwable != null) {
            append("E", tag, describe(throwable))
            throwable.cause?.let { append("E", tag, "caused by " + describe(it)) }
        }
    }

    /** The active log file, or null before [install]. */
    fun currentFile(): File? = logDir?.let { File(it, FILE_NAME) }

    private fun recordCrash(thread: Thread, throwable: Throwable) {
        append("F", "Crash", "uncaught exception on thread ${thread.name}")
        append("F", "Crash", describe(throwable))
        throwable.cause?.let { append("F", "Crash", "caused by " + describe(it)) }
    }

    /**
     * Class name plus stack frames only. The throwable message is skipped on purpose: messages can
     * carry hostnames, addresses or profile text, which must never reach the log file.
     */
    private fun describe(throwable: Throwable): String = buildString {
        append(throwable.javaClass.name)
        throwable.stackTrace.take(MAX_FRAMES).forEach { frame ->
            append("\n    at ").append(frame)
        }
    }

    private fun append(level: String, tag: String, message: String) {
        val dir = logDir ?: return
        val bytes = "${timestamp()} $level/$tag: $message\n".toByteArray(Charsets.UTF_8)
        val fs = fileOperations
        synchronized(lock) {
            runCatching {
                if (!dir.isDirectory) dir.mkdirs()
                val current = File(dir, FILE_NAME)
                val rotated = File(dir, ROTATED_NAME)
                val temp = File(dir, "$ROTATED_NAME.tmp")

                // Safely recover an interrupted rotation. A temp file only exists when a previous
                // rotation moved the old backup aside before completing. If the backup target is
                // missing, restore the temp into its place; if the backup already exists, the temp
                // is redundant and can be removed. Never touch the active log here.
                if (temp.exists()) {
                    if (!rotated.exists()) {
                        val restored = fs.rename(temp, rotated) || fs.copy(temp, rotated, true)
                        if (restored) {
                            fs.delete(temp)
                        }
                    } else {
                        fs.delete(temp)
                    }
                }

                if (current.exists() && current.length() + bytes.size > MAX_BYTES) {
                    var rotatedOk = false
                    val hadBackup = rotated.exists()
                    val movedAside = if (hadBackup) fs.rename(rotated, temp) else true
                    if (hadBackup && !movedAside) {
                        // Could not move the backup aside; remove it so the rename can proceed.
                        // The copy fallback below still protects the active log data.
                        fs.delete(rotated)
                    }
                    if (fs.rename(current, rotated)) {
                        rotatedOk = true
                        fs.delete(temp)
                    } else {
                        // Restore the moved backup if the rename failed, then fall back to a copy.
                        if (temp.exists() && !rotated.exists()) {
                            fs.rename(temp, rotated)
                        } else if (temp.exists() && rotated.exists()) {
                            fs.delete(temp)
                        }
                        if (fs.copy(current, rotated, true) && fs.truncate(current)) {
                            rotatedOk = true
                            fs.delete(temp)
                        }
                    }
                    if (temp.exists()) {
                        fs.delete(temp)
                    }
                    if (!rotatedOk) {
                        // Rotation failed: keep existing data and skip this write so the active
                        // log cannot grow past its cap because rotation silently failed.
                        return@runCatching
                    }
                }
                current.appendBytes(bytes)
            }
        }
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
}
