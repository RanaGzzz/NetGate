package com.aistudio.netgate.system

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * One low-frequency sample persisted across sessions for long-term trend charts.
 *
 * Traffic bytes are NetGate-attributed via [android.net.TrafficStats.getUidRxBytes] when the
 * platform supports it; otherwise they stay null and the UI shows "Not available".
 */
data class TrendSample(
    val timestampMs: Long,
    val processMemoryBytes: Long,
    val processCpuTimeMs: Long,
    val trafficRxBytes: Long?,
    val trafficTxBytes: Long?,
    val restartCount: Int = 0,
    val batteryPercent: Int? = null,
    val batteryTempC: Float? = null
)

/**
 * Capped persistent store for trend samples. Keeps at most [CAP] entries (oldest dropped) so the
 * store stays small and bounded regardless of how long the app runs.
 */
class TrendStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun append(sample: TrendSample) {
        val array = JSONArray(prefs.getString(KEY_SAMPLES, "[]"))
        val next = JSONArray()
        // Drop the oldest entries once we reach the cap.
        val start = if (array.length() >= CAP) 1 else 0
        for (index in start until array.length()) {
            next.put(array.optJSONObject(index))
        }
        next.put(
            JSONObject()
                .put("timestampMs", sample.timestampMs)
                .put("processMemoryBytes", sample.processMemoryBytes)
                .put("processCpuTimeMs", sample.processCpuTimeMs)
                .put("trafficRxBytes", sample.trafficRxBytes ?: JSONObject.NULL)
                .put("trafficTxBytes", sample.trafficTxBytes ?: JSONObject.NULL)
                .put("restartCount", sample.restartCount)
                .put("batteryPercent", sample.batteryPercent ?: JSONObject.NULL)
                .put("batteryTempC", sample.batteryTempC ?: JSONObject.NULL)
        )
        prefs.edit().putString(KEY_SAMPLES, next.toString()).apply()
    }

    fun read(): List<TrendSample> {
        val array = JSONArray(prefs.getString(KEY_SAMPLES, "[]"))
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    TrendSample(
                        timestampMs = item.optLong("timestampMs"),
                        processMemoryBytes = item.optLong("processMemoryBytes"),
                        processCpuTimeMs = item.optLong("processCpuTimeMs"),
                        trafficRxBytes = if (item.isNull("trafficRxBytes")) null else item.optLong("trafficRxBytes"),
                        trafficTxBytes = if (item.isNull("trafficTxBytes")) null else item.optLong("trafficTxBytes"),
                        restartCount = item.optInt("restartCount"),
                        batteryPercent = if (item.isNull("batteryPercent")) null else item.optInt("batteryPercent"),
                        batteryTempC = if (item.isNull("batteryTempC")) null else item.optDouble("batteryTempC").toFloat()
                    )
                )
            }
        }
    }

    fun clear() {
        prefs.edit().remove(KEY_SAMPLES).apply()
    }

    companion object {
        private const val PREFS_NAME = "netgate_trend_samples"
        private const val KEY_SAMPLES = "samples_v1"
        private const val CAP = 1440 // ~1 day at one sample per minute
    }
}
