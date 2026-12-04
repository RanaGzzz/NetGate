package com.aistudio.netgate.system

enum class ThermalZoneKind { CPU, GPU, SKIN }

object SystemPerformanceParsers {
    fun batteryLevelPercent(level: Int, scale: Int): Int? =
        if (level >= 0 && scale > 0) (level * 100 / scale) else null

    fun batteryTemperatureCelsius(raw: Int): Float? =
        if (raw == Int.MIN_VALUE || raw < 0) null else raw / 10f

    /**
     * Maps a sysfs thermal-zone type to the temperature it actually measures.
     * Battery zones are deliberately excluded: battery temperature is reported
     * separately by [BatteryMetrics] and must never be shown as skin/surface temperature.
     */
    fun thermalZoneKind(type: String): ThermalZoneKind? {
        val normalized = type.lowercase()
        return when {
            normalized.contains("cpu") || normalized.contains("soc") -> ThermalZoneKind.CPU
            normalized.contains("gpu") -> ThermalZoneKind.GPU
            normalized.contains("skin") -> ThermalZoneKind.SKIN
            else -> null
        }
    }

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
