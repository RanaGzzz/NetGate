package com.aistudio.netgate.system

object SystemPerformanceParsers {
    fun batteryLevelPercent(level: Int, scale: Int): Int? =
        if (level >= 0 && scale > 0) (level * 100 / scale) else null

    fun batteryTemperatureCelsius(raw: Int): Float? =
        if (raw == Int.MIN_VALUE || raw < 0) null else raw / 10f

    fun thermalStatusLabel(status: Int, powerManagerConstants: Map<Int, String> = emptyMap()): String {
        if (status < 0) return "Unavailable"
        powerManagerConstants[status]?.let { return it }
        return when (status) {
            0 -> "None"
            1 -> "Light"
            2 -> "Moderate"
            3 -> "Severe"
            4 -> "Critical"
            5 -> "Emergency"
            6 -> "Shutdown"
            else -> "Unknown ($status)"
        }
    }
}
