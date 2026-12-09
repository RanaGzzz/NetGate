package com.aistudio.netgate.selftest

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.health.HealthSummaryHolder
import com.aistudio.netgate.service.AppLogCollector
import com.aistudio.netgate.system.TrendStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/** One persisted run in the capped history. */
data class SelfTestRunSummary(
    val startedAtMs: Long,
    val pass: Int,
    val fail: Int,
    val warn: Int,
    val skip: Int,
    val notSupported: Int
)

/**
 * Owns one self-test run and its report. It never touches the firewall's ViewModel, so the suite
 * cannot interfere with the screen state of the main app.
 */
class SelfTestViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs: SharedPreferences =
        application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _results = MutableStateFlow<List<TestResult>>(emptyList())
    val results: StateFlow<List<TestResult>> = _results.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _includeActive = MutableStateFlow(false)
    val includeActive: StateFlow<Boolean> = _includeActive.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _runHistory = MutableStateFlow<List<SelfTestRunSummary>>(emptyList())
    val runHistory: StateFlow<List<SelfTestRunSummary>> = _runHistory.asStateFlow()

    private var runJob: Job? = null

    init {
        restoreLastRun()
    }

    fun setIncludeActive(enabled: Boolean) {
        if (_isRunning.value) return
        _includeActive.value = enabled
    }

    /** Runs every check (active ones only when opted in). */
    fun runAll(speedTestInProgress: Boolean) {
        val context = getApplication<Application>()
        val checks = SelfTestChecks.all(context)
            .filter { _includeActive.value || !it.active }
        runChecks(checks, speedTestInProgress, "all")
    }

    /** Runs a single group. Active checks are still filtered by the include-active toggle. */
    fun runGroup(group: String, speedTestInProgress: Boolean) {
        val context = getApplication<Application>()
        val checks = SelfTestChecks.all(context)
            .filter { it.group == group && (_includeActive.value || !it.active) }
        runChecks(checks, speedTestInProgress, "group:$group")
    }

    /** Runs a single check by id. */
    fun runTest(id: String, speedTestInProgress: Boolean) {
        val context = getApplication<Application>()
        val checks = SelfTestChecks.all(context).filter { it.id == id }
        runChecks(checks, speedTestInProgress, "test:$id")
    }

    /** Aggregate entry point used by the Health Check screen ("run complete application health test"). */
    fun runCompleteHealthTest(speedTestInProgress: Boolean) = runAll(speedTestInProgress)

    /**
     * Runs the suite. Refuses while another run or a speed test is in progress, because both
     * would fight over the same network path. A process-wide guard prevents two entry points
     * from starting overlapping runs even across ViewModels.
     */
    private fun runChecks(checks: List<SelfTestCheck>, speedTestInProgress: Boolean, label: String) {
        if (_isRunning.value) return
        if (speedTestInProgress) {
            _statusMessage.value = "Wait for the speed test to finish before running the self-test"
            return
        }
        if (!globalRunning.compareAndSet(false, true)) {
            _statusMessage.value = "A self-test is already running"
            return
        }
        val context = getApplication<Application>()
        _statusMessage.value = null
        _results.value = emptyList()
        val startedAt = System.currentTimeMillis()
        runJob = viewModelScope.launch {
            _isRunning.value = true
            try {
                SelfTestRunner().run(checks).collect { result ->
                    _results.update { it + result }
                }
                _statusMessage.value = "Self-test finished"
                persistRun(startedAt, _results.value)
            } finally {
                _isRunning.value = false
                globalRunning.set(false)
            }
        }
    }

    fun cancel() {
        runJob?.cancel()
        runJob = null
    }

    fun summary(): TestSummary = TestSummary.of(_results.value)

    fun failuresOnlyText(): String = SelfTestReport.failuresOnly(_results.value)

    fun buildMarkdownReport(): String = SelfTestReport.markdown(
        metadata = SelfTestReportMetadata.current(context = getApplication()),
        results = _results.value,
        logLines = recentLogLines(),
        liveMonitorSnapshot = trendSnapshot(),
        healthSummary = HealthSummaryHolder.summaryText()
    )

    fun buildJsonReport(): String = SelfTestReport.json(
        metadata = SelfTestReportMetadata.current(context = getApplication()),
        results = _results.value,
        logLines = recentLogLines(),
        liveMonitorSnapshot = trendSnapshot(),
        healthSummary = HealthSummaryHolder.summaryText()
    )

    private fun trendSnapshot(): String {
        val samples = TrendStore(getApplication()).read()
        if (samples.isEmpty()) return "No persisted trend samples yet."
        val latest = samples.last()
        return "samples=${samples.size}; latestRAM=${latest.processMemoryBytes}; " +
            "latestCPU=${latest.processCpuTimeMs}ms; rx=${latest.trafficRxBytes ?: "n/a"}; " +
            "tx=${latest.trafficTxBytes ?: "n/a"}"
    }

    /** Writes both report formats into `cacheDir/selftest` and returns the Markdown file. */
    fun writeReportToCache(): File? = runCatching {
        val context = getApplication<Application>()
        val directory = File(context.cacheDir, "selftest").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val markdown = File(directory, "netgate-selftest-$stamp.md")
        val json = File(directory, "netgate-selftest-$stamp.json")
        markdown.writeText(buildMarkdownReport())
        json.writeText(buildJsonReport())
        // Keep cache directory tidy (latest 5 exports)
        directory.listFiles()
            ?.filter { it.isFile && it.name.startsWith("netgate-selftest-") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)
            ?.forEach { runCatching { it.delete() } }
        markdown
    }.getOrNull()

    private fun restoreLastRun() {
        runCatching {
            val raw = prefs.getString(KEY_LAST_RUN, null) ?: return
            val array = JSONArray(raw)
            val restored = buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        TestResult(
                            id = item.optString("id"),
                            group = item.optString("group"),
                            name = item.optString("name"),
                            status = TestStatus.entries.firstOrNull { it.name == item.optString("status") }
                                ?: TestStatus.SKIP,
                            durationMs = item.optLong("durationMs"),
                            startedAtMs = item.optLong("startedAtMs"),
                            message = item.optString("message"),
                            detail = item.optString("detail").takeIf { it.isNotBlank() },
                            description = item.optString("description").takeIf { it.isNotBlank() },
                            recommendation = item.optString("recommendation").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            _results.value = restored
        }
        runCatching {
            val raw = prefs.getString(KEY_HISTORY, null) ?: return
            val array = JSONArray(raw)
            val restored = buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        SelfTestRunSummary(
                            startedAtMs = item.optLong("startedAtMs"),
                            pass = item.optInt("pass"),
                            fail = item.optInt("fail"),
                            warn = item.optInt("warn"),
                            skip = item.optInt("skip"),
                            notSupported = item.optInt("notSupported")
                        )
                    )
                }
            }
            _runHistory.value = restored
        }
    }

    private fun persistRun(startedAtMs: Long, results: List<TestResult>) {
        persistRun(getApplication(), startedAtMs, results)
        val summary = TestSummary.of(results)
        _runHistory.value = buildList {
            add(
                SelfTestRunSummary(
                    startedAtMs = startedAtMs,
                    pass = summary.pass,
                    fail = summary.fail,
                    warn = summary.warn,
                    skip = summary.skip,
                    notSupported = summary.notSupported
                )
            )
            addAll(_runHistory.value.take(HISTORY_CAP - 1))
        }
    }

    private fun recentLogLines(): List<String> {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.US)
        return AppLogCollector.entries.value
            .takeLast(MAX_LOG_LINES)
            .map { entry ->
                val time = formatter.format(Date(entry.timestampMs))
                "[$time] ${entry.level.name} ${entry.tag}: ${entry.title} — ${entry.message}"
            }
    }

    companion object {
        private const val PREFS_NAME = "netgate_selftest_runs"
        private const val KEY_LAST_RUN = "last_run_v1"
        private const val KEY_HISTORY = "run_history_v1"
        private const val HISTORY_CAP = 10
        private const val MAX_LOG_LINES = 80

        private val globalRunning = AtomicBoolean(false)

        fun isRunning(): Boolean = globalRunning.get()

        fun persistRun(context: Context, startedAtMs: Long, results: List<TestResult>) {
            runCatching {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val array = JSONArray()
                results.forEach { result ->
                    array.put(
                        JSONObject()
                            .put("id", result.id)
                            .put("group", result.group)
                            .put("name", result.name)
                            .put("status", result.status.name)
                            .put("durationMs", result.durationMs)
                            .put("startedAtMs", result.startedAtMs)
                            .put("message", result.message)
                            .put("detail", result.detail ?: "")
                            .put("description", result.description ?: "")
                            .put("recommendation", result.recommendation ?: "")
                    )
                }
                prefs.edit().putString(KEY_LAST_RUN, array.toString()).apply()

                val summary = TestSummary.of(results)
                val historyEntry = JSONObject()
                    .put("startedAtMs", startedAtMs)
                    .put("pass", summary.pass)
                    .put("fail", summary.fail)
                    .put("warn", summary.warn)
                    .put("skip", summary.skip)
                    .put("notSupported", summary.notSupported)
                val historyArray = JSONArray(prefs.getString(KEY_HISTORY, "[]"))
                val next = JSONArray()
                next.put(historyEntry)
                for (index in 0 until minOf(historyArray.length(), HISTORY_CAP - 1)) {
                    next.put(historyArray.optJSONObject(index))
                }
                prefs.edit().putString(KEY_HISTORY, next.toString()).apply()
            }
        }
    }
}
