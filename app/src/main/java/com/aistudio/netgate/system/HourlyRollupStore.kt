package com.aistudio.netgate.system

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class HourlyRollup(
    val hourStartMs: Long,
    val avgCpuMs: Float? = null,
    val peakCpuMs: Float? = null,
    val lastMemoryBytes: Long = 0L,
    val rxBytes: Long? = null,
    val txBytes: Long? = null,
    val restarts: Int = 0,
    val avgBatteryPercent: Float? = null,
    val avgTempC: Float? = null
)

class HourlyRollupStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun append(rollup: HourlyRollup) {
        val array = JSONArray(prefs.getString(KEY_ROLLUPS, "[]"))
        val next = JSONArray()
        val start = if (array.length() >= CAP) 1 else 0
        for (index in start until array.length()) {
            next.put(array.optJSONObject(index))
        }
        next.put(
            JSONObject()
                .put("hourStartMs", rollup.hourStartMs)
                .put("avgCpuMs", rollup.avgCpuMs ?: JSONObject.NULL)
                .put("peakCpuMs", rollup.peakCpuMs ?: JSONObject.NULL)
                .put("lastMemoryBytes", rollup.lastMemoryBytes)
                .put("rxBytes", rollup.rxBytes ?: JSONObject.NULL)
                .put("txBytes", rollup.txBytes ?: JSONObject.NULL)
                .put("restarts", rollup.restarts)
                .put("avgBatteryPercent", rollup.avgBatteryPercent ?: JSONObject.NULL)
                .put("avgTempC", rollup.avgTempC ?: JSONObject.NULL)
        )
        prefs.edit().putString(KEY_ROLLUPS, next.toString()).apply()
    }

    fun read(): List<HourlyRollup> {
        val array = JSONArray(prefs.getString(KEY_ROLLUPS, "[]"))
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    HourlyRollup(
                        hourStartMs = item.optLong("hourStartMs"),
                        avgCpuMs = if (item.isNull("avgCpuMs")) null else item.optDouble("avgCpuMs").toFloat(),
                        peakCpuMs = if (item.isNull("peakCpuMs")) null else item.optDouble("peakCpuMs").toFloat(),
                        lastMemoryBytes = item.optLong("lastMemoryBytes"),
                        rxBytes = if (item.isNull("rxBytes")) null else item.optLong("rxBytes"),
                        txBytes = if (item.isNull("txBytes")) null else item.optLong("txBytes"),
                        restarts = item.optInt("restarts"),
                        avgBatteryPercent = if (item.isNull("avgBatteryPercent")) null else item.optDouble("avgBatteryPercent").toFloat(),
                        avgTempC = if (item.isNull("avgTempC")) null else item.optDouble("avgTempC").toFloat()
                    )
                )
            }
        }
    }

    fun clear() {
        prefs.edit().remove(KEY_ROLLUPS).apply()
    }

    companion object {
        private const val PREFS_NAME = "netgate_hourly_rollups"
        private const val KEY_ROLLUPS = "rollups_v1"
        private const val CAP = 168
    }
}