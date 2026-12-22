package com.aistudio.netgate.data.network

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class SpeedTestHistoryEntry(
    val id: String,
    val timestampMs: Long,
    val networkLabel: String,
    val countryLabel: String,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Int?,
    val loadedPingMs: Int?,
    val jitterMs: Int?,
    val packetLossPercent: Double?,
    val bufferbloatGrade: String?
)

data class SpeedTestHistorySummary(
    val avgDownloadMbps: Double,
    val avgUploadMbps: Double,
    val bestPingMs: Int?,
    val deltaPercentVsPrevious: Int?
)

/**
 * Lightweight on-device history store for Speed Test runs (persisted in SharedPreferences as JSON).
 */
object SpeedTestHistoryStore {
    private const val PREFS_NAME = "netgate_speed_test_history"
    private const val KEY_ENTRIES = "entries_json"
    private const val MAX_ENTRIES = 40

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _historyFlow = MutableStateFlow<List<SpeedTestHistoryEntry>>(emptyList())
    val historyFlow: StateFlow<List<SpeedTestHistoryEntry>> = _historyFlow.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        if (_historyFlow.value.isEmpty()) {
            _historyFlow.value = loadFromPrefs(sp)
        }
    }

    fun record(entry: SpeedTestHistoryEntry) {
        val updated = (listOf(entry) + _historyFlow.value)
            .distinctBy { it.id }
            .take(MAX_ENTRIES)
        _historyFlow.value = updated
        persist(updated)
    }

    fun clear() {
        _historyFlow.value = emptyList()
        prefs?.edit()?.remove(KEY_ENTRIES)?.apply()
    }

    fun replaceAllForTest(entries: List<SpeedTestHistoryEntry>) {
        _historyFlow.value = entries.take(MAX_ENTRIES)
    }

    fun summarize(entries: List<SpeedTestHistoryEntry>): SpeedTestHistorySummary {
        if (entries.isEmpty()) {
            return SpeedTestHistorySummary(
                avgDownloadMbps = 0.0,
                avgUploadMbps = 0.0,
                bestPingMs = null,
                deltaPercentVsPrevious = null
            )
        }
        val avgDl = entries.map { it.downloadMbps }.average()
        val avgUl = entries.map { it.uploadMbps }.average()
        val bestPing = entries.mapNotNull { it.pingMs }.minOrNull()
        val delta = if (entries.size >= 2 && entries[1].downloadMbps > 0.05) {
            (((entries[0].downloadMbps - entries[1].downloadMbps) / entries[1].downloadMbps) * 100.0)
                .roundToInt()
        } else {
            null
        }
        return SpeedTestHistorySummary(
            avgDownloadMbps = avgDl,
            avgUploadMbps = avgUl,
            bestPingMs = bestPing,
            deltaPercentVsPrevious = delta
        )
    }

    private fun persist(entries: List<SpeedTestHistoryEntry>) {
        val sp = prefs ?: return
        val array = JSONArray()
        entries.forEach { e ->
            array.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("timestampMs", e.timestampMs)
                    put("networkLabel", e.networkLabel)
                    put("countryLabel", e.countryLabel)
                    put("downloadMbps", e.downloadMbps)
                    put("uploadMbps", e.uploadMbps)
                    if (e.pingMs != null) put("pingMs", e.pingMs)
                    if (e.loadedPingMs != null) put("loadedPingMs", e.loadedPingMs)
                    if (e.jitterMs != null) put("jitterMs", e.jitterMs)
                    if (e.packetLossPercent != null) put("packetLossPercent", e.packetLossPercent)
                    if (e.bufferbloatGrade != null) put("bufferbloatGrade", e.bufferbloatGrade)
                }
            )
        }
        sp.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    private fun loadFromPrefs(sp: SharedPreferences): List<SpeedTestHistoryEntry> {
        val raw = sp.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        SpeedTestHistoryEntry(
                            id = obj.optString("id", "run_$i"),
                            timestampMs = obj.optLong("timestampMs", 0L),
                            networkLabel = obj.optString("networkLabel", "Wi-Fi"),
                            countryLabel = obj.optString("countryLabel", ""),
                            downloadMbps = obj.optDouble("downloadMbps", 0.0),
                            uploadMbps = obj.optDouble("uploadMbps", 0.0),
                            pingMs = if (obj.has("pingMs")) obj.optInt("pingMs") else null,
                            loadedPingMs = if (obj.has("loadedPingMs")) obj.optInt("loadedPingMs") else null,
                            jitterMs = if (obj.has("jitterMs")) obj.optInt("jitterMs") else null,
                            packetLossPercent = if (obj.has("packetLossPercent")) obj.optDouble("packetLossPercent") else null,
                            bufferbloatGrade = obj.optString("bufferbloatGrade").ifBlank { null }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
