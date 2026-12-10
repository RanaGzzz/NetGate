package com.aistudio.netgate.service

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.selftest.SelfTestReport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class AppLogLevel(val label: String, val shortCode: String) {
    INFO("Info", "INFO"),
    WARN("Warn", "WARN"),
    ERROR("Error", "ERROR"),
    CRASH("Crash", "CRASH")
}

data class AppLogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: AppLogLevel,
    val tag: String,
    val title: String,
    val message: String,
    val stackTrace: String? = null
)

/**
 * Bounded in-memory runtime log collector that captures NetGate's own process diagnostics
 * (VPN connect/disconnect, firewall rules, DNS/DPI filtering, crashes, and app-scoped logcat).
 *
 * Excludes noisy ART GC cycles and external system processes to keep idle heap memory lean (<35MB)
 * and sanitizes all user browsing hostnames prior to diagnostics export or sharing.
 */
object AppLogCollector {

    const val MAX_ENTRIES = 500
    private const val PUBLISH_INTERVAL_MS = 250L

    private val ALLOWED_TAGS = setOf(
        "AdBlockFilterEngine",
        "AndroidRuntime",
        "FirewallViewModel",
        "KeystoreSecretBox",
        "NetworkMonitorService",
        "WifiConnector"
    )
    private val EXCLUDED_TAGS = setOf(
        "IJankManager",
        "OplusBracketLog",
        "AssetManager2",
        "WindowOnBackDispatcher"
    )
    private val LOGCAT_TAGS = (ALLOWED_TAGS + "AndroidRuntime").toTypedArray()

    private val nextId = AtomicLong(1L)
    private val initialized = AtomicBoolean(false)
    private val lifecycleRegistered = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val collectionLock = Any()
    private var startedActivityCount = 0
    private val runningServices = mutableSetOf<String>()

    private val logcatLock = Any()
    private var logcatRunning = false
    private var logcatGeneration = 0L
    @Volatile
    private var logcatProcess: java.lang.Process? = null

    private val lock = Any()
    private val buffer = ArrayDeque<AppLogEntry>(MAX_ENTRIES)
    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries.asStateFlow()
    // Lightweight count for badge consumers that must not recompose the whole screen on every log append.
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()
    internal val entriesPublishCount = AtomicLong(0L)
    private var entriesPublishScheduled = false
    private var lastEntriesPublishAtMs = 0L

    fun init(context: Context) {
        val appContext = context.applicationContext
        if (initialized.compareAndSet(false, true)) {
            info(
                tag = "App",
                title = "NetGate process initialized",
                message = deviceAndAppMetadata()
            )
            seedStoredCrashes(appContext)
        }
        if (lifecycleRegistered.compareAndSet(false, true)) {
            registerActivityLifecycleCallbacks(appContext)
        }
        refreshLogcatCollection()
    }

    private fun seedStoredCrashes(context: Context) {
        scope.launch {
            val reports = CrashLogRecorder.reports(context)
            if (reports.isEmpty()) return@launch
            reports.asReversed().forEach { report ->
                val duplicate = synchronized(lock) {
                    buffer.any {
                        it.level == AppLogLevel.CRASH &&
                            it.timestampMs == report.timestampMs &&
                            it.title.contains(report.headline)
                    }
                }
                if (!duplicate) {
                    crash(
                        tag = "Crash",
                        title = "App crash: ${report.headline}",
                        message = report.headline,
                        stackTrace = report.detail,
                        timestampMs = report.timestampMs
                    )
                }
            }
        }
    }

    /**
     * Keeps the logcat child alive only while the UI is visible or a NetGate service is running.
     */
    private fun registerActivityLifecycleCallbacks(context: Context) {
        val app = context.applicationContext as? Application ?: return
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) {
                synchronized(collectionLock) { startedActivityCount++ }
                refreshLogcatCollection()
            }
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) {
                synchronized(collectionLock) {
                    if (startedActivityCount > 0) startedActivityCount--
                }
                refreshLogcatCollection()
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    fun onServiceStarted(serviceName: String) {
        synchronized(collectionLock) { runningServices.add(serviceName) }
        refreshLogcatCollection()
    }

    fun onServiceStopped(serviceName: String) {
        synchronized(collectionLock) { runningServices.remove(serviceName) }
        refreshLogcatCollection()
    }

    private fun shouldCollectLogcat(): Boolean = synchronized(collectionLock) {
        startedActivityCount > 0 || runningServices.isNotEmpty()
    }

    private fun refreshLogcatCollection() {
        if (shouldCollectLogcat()) {
            startLogcatCollectorIfSupported()
        } else {
            stopLogcatCollector()
        }
    }

    private fun startLogcatCollectorIfSupported() {
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (isRobolectric || !shouldCollectLogcat()) return
        val generation = synchronized(logcatLock) {
            if (logcatRunning) return
            logcatRunning = true
            ++logcatGeneration
        }
        scope.launch { runLogcatCollector(generation) }
    }

    private fun stopLogcatCollector() {
        val process = synchronized(logcatLock) {
            if (!logcatRunning && logcatProcess == null) return
            logcatRunning = false
            ++logcatGeneration
            logcatProcess.also { logcatProcess = null }
        }
        process?.let { runCatching { it.destroy() } }
    }

    private suspend fun runLogcatCollector(generation: Long) {
        var process: java.lang.Process? = null
        try {
            if (!shouldCollectLogcat()) return
            val pid = Process.myPid().toString()
            process = ProcessBuilder(
                "logcat",
                "-v",
                "threadtime",
                "--pid=$pid",
                "-T",
                "80",
                "-s",
                *LOGCAT_TAGS
            ).redirectErrorStream(true).start()
            synchronized(logcatLock) {
                if (generation != logcatGeneration || !logcatRunning) {
                    runCatching { process?.destroy() }
                    return
                }
                logcatProcess = process
            }

            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                while (shouldCollectLogcat()) {
                    val line = reader.readLine() ?: break
                    parseThreadtimeLine(line, targetPid = pid)?.let { (level, tag, msg) ->
                        if (tag in ALLOWED_TAGS && tag !in EXCLUDED_TAGS) {
                            append(
                                level = level,
                                tag = tag.ifBlank { "Logcat" },
                                title = tag.ifBlank { "System Log" },
                                message = msg,
                                stackTrace = null,
                                timestampMs = System.currentTimeMillis()
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // logcat can be unavailable or die when the process is torn down; no retry loop here.
        } finally {
            synchronized(logcatLock) {
                if (generation == logcatGeneration) {
                    logcatRunning = false
                    logcatProcess = null
                }
            }
            process?.let { runCatching { it.destroy() } }
        }
    }

    internal fun parseThreadtimeLine(line: String, targetPid: String? = null): Triple<AppLogLevel, String, String>? {
        // threadtime format: MM-DD HH:MM:SS.mmm PID TID LEVEL TAG: message
        val match = THREADTIME_REGEX.matchEntire(line.trim()) ?: return null
        val linePid = match.groupValues[1]

        // Strictly verify line belongs to NetGate's own process
        if (targetPid != null && linePid != targetPid) {
            return null
        }

        val levelChar = match.groupValues[3]
        val tag = match.groupValues[4].trim()
        val message = match.groupValues[5].trim()
        if (message.isEmpty()) return null

        // Prevent ART GC feedback loop which previously caused idle heap climb to 95MB
        if (message.contains("concurrent mark compact GC", ignoreCase = true) ||
            message.contains("AllocSpace bytes", ignoreCase = true) ||
            message.contains("freed", ignoreCase = true) && message.contains("LOS objects", ignoreCase = true) ||
            message.contains("art: ", ignoreCase = true)
        ) {
            return null
        }

        // Drop system window dispatcher warnings
        if (tag.contains("WindowOnBackDispatcher", ignoreCase = true)) {
            return null
        }

        val level = when (levelChar) {
            "W" -> AppLogLevel.WARN
            "E", "A", "F" -> AppLogLevel.ERROR
            else -> AppLogLevel.INFO
        }
        return Triple(level, tag, message)
    }

    fun info(tag: String, title: String, message: String = title, timestampMs: Long = System.currentTimeMillis()) {
        append(
            level = AppLogLevel.INFO,
            tag = tag,
            title = title,
            message = message,
            stackTrace = null,
            timestampMs = timestampMs
        )
    }

    fun warn(tag: String, title: String, message: String = title, timestampMs: Long = System.currentTimeMillis()) {
        append(
            level = AppLogLevel.WARN,
            tag = tag,
            title = title,
            message = message,
            stackTrace = null,
            timestampMs = timestampMs
        )
    }

    fun error(
        tag: String,
        title: String,
        message: String = title,
        throwable: Throwable? = null,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        append(
            level = AppLogLevel.ERROR,
            tag = tag,
            title = title,
            message = message,
            stackTrace = throwable?.let { CrashLogRecorder.sanitizedStackTrace(it).take(6_000) },
            timestampMs = timestampMs
        )
    }

    fun crash(
        tag: String = "Crash",
        title: String,
        message: String,
        stackTrace: String? = null,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        append(
            level = AppLogLevel.CRASH,
            tag = tag,
            title = title,
            message = message,
            stackTrace = stackTrace,
            timestampMs = timestampMs
        )
    }

    private fun append(
        level: AppLogLevel,
        tag: String,
        title: String,
        message: String,
        stackTrace: String?,
        timestampMs: Long
    ) {
        val entry = AppLogEntry(
            id = nextId.getAndIncrement(),
            timestampMs = timestampMs,
            level = level,
            tag = tag.trim().ifBlank { "App" },
            title = title.trim(),
            message = message.trim(),
            stackTrace = stackTrace?.trim()?.takeIf { it.isNotEmpty() }
        )
        val count = synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
            buffer.size
        }
        _count.value = count
        scheduleEntriesPublish()
    }

    private fun scheduleEntriesPublish() {
        val delayMs = synchronized(lock) {
            if (entriesPublishScheduled) return
            entriesPublishScheduled = true
            val elapsed = SystemClock.elapsedRealtime() - lastEntriesPublishAtMs
            (PUBLISH_INTERVAL_MS - elapsed).coerceAtLeast(0L)
        }
        scope.launch {
            delay(delayMs)
            val snapshot = synchronized(lock) {
                entriesPublishScheduled = false
                lastEntriesPublishAtMs = SystemClock.elapsedRealtime()
                buffer.toList()
            }
            _entries.value = snapshot
            entriesPublishCount.incrementAndGet()
        }
    }

    fun clear(context: Context? = null) {
        synchronized(lock) {
            buffer.clear()
        }
        _entries.value = emptyList()
        _count.value = 0
        if (context != null) {
            CrashLogRecorder.clear(context)
        }
    }

    fun trimToLast(maxEntries: Int) {
        val keep = maxEntries.coerceAtLeast(0)
        val snapshot = synchronized(lock) {
            while (buffer.size > keep) buffer.removeFirst()
            lastEntriesPublishAtMs = SystemClock.elapsedRealtime()
            buffer.toList()
        }
        _entries.value = snapshot
        _count.value = snapshot.size
    }

    fun deviceAndAppMetadata(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceName = listOf(manufacturer, model).filter { it.isNotEmpty() }.joinToString(" ").ifBlank { "Android Device" }
        return "NetGate v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • $deviceName • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }

    /**
     * Sanitizes domain names and browsing hostnames so user browsing history is never leaked in diagnostics exports.
     */
    fun sanitizeBrowsingHostnames(text: String): String {
        if (text.isEmpty()) return text
        return DOMAIN_REGEX.replace(text) { matchResult ->
            val domain = matchResult.value
            if (domain.startsWith("com.aistudio.") || domain.startsWith("android.") || domain.startsWith("androidx.")) {
                domain
            } else {
                val tld = domain.substringAfterLast('.', "")
                if (tld.isNotEmpty()) "[protected-domain].$tld" else "[protected-domain]"
            }
        }
    }

    fun formatForExport(list: List<AppLogEntry> = entries.value): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        return buildString {
            appendLine("=== NetGate Diagnostics & Live App Log ===")
            appendLine(deviceAndAppMetadata())
            appendLine("Exported: ${fmt.format(Date())} • Entries: ${list.size}")
            appendLine("Note: Real user browsing hostnames have been anonymized for privacy.")
            appendLine("==========================================")
            if (list.isEmpty()) {
                appendLine("(No log entries recorded)")
            } else {
                list.forEach { entry ->
                    val ts = fmt.format(Date(entry.timestampMs))
                    val safeTitle = sanitizeBrowsingHostnames(SelfTestReport.redact(entry.title))
                    val safeMsg = sanitizeBrowsingHostnames(SelfTestReport.redact(entry.message))
                    appendLine("[$ts] [${entry.level.shortCode}] [${entry.tag}] $safeTitle — $safeMsg")
                    if (!entry.stackTrace.isNullOrBlank()) {
                        appendLine(sanitizeBrowsingHostnames(SelfTestReport.redact(entry.stackTrace)))
                    }
                }
            }
        }
    }

    fun exportToCacheFile(context: Context, content: String): File? {
        return runCatching {
            val dir = File(context.cacheDir, "logs").apply { if (!exists()) mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val file = File(dir, "netgate-logs-$stamp.txt")
            file.writeText(content)
            // Keep cache directory tidy (latest 5 exports)
            dir.listFiles()
                ?.filter { it.isFile && it.name.startsWith("netgate-logs-") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(5)
                ?.forEach { runCatching { it.delete() } }
            file
        }.getOrNull()
    }

    fun exportDiagnosticsToCacheFile(context: Context, content: String): File? {
        return runCatching {
            val dir = File(context.cacheDir, "diagnostics").apply { if (!exists()) mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val file = File(dir, "netgate-diagnostics-$stamp.txt")
            file.writeText(content)
            // Keep cache directory tidy (latest 5 exports)
            dir.listFiles()
                ?.filter { it.isFile && it.name.startsWith("netgate-diagnostics-") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(5)
                ?.forEach { runCatching { it.delete() } }
            file
        }.getOrNull()
    }

    private val DOMAIN_REGEX = Regex(
        """(?<![a-zA-Z0-9_.])(?!(?:com\.aistudio|android|androidx|kotlinx|java|javax)\b)([a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+(?:com|org|net|io|edu|gov|co|app|dev|me|info|biz|uk|de|jp|fr|ru|br|it|nl|ca|in|xyz|top|live|site|online|tech|store|news|club|space|pro|tv|cc|ly|to|ai|is|gg|[a-z]{2})(?![a-zA-Z0-9_])""",
        RegexOption.IGNORE_CASE
    )

    private val THREADTIME_REGEX =
        Regex("""^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3}\s+(\d+)\s+(\d+)\s+([VDIWEAF])\s+([^:]+):\s*(.*)$""")
}
