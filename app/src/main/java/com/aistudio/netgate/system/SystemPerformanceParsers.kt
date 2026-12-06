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

    /**
     * Produces a concise display label for additional sysfs thermal zones outside CPU, GPU,
     * surface/skin, and battery (for example PMIC, modem, charger IC, camera, or memory).
     */
    fun otherThermalZoneLabel(type: String): String? {
        val raw = type.trim()
        if (raw.isEmpty()) return null
        if (thermalZoneKind(raw) != null) return null
        val normalized = raw.lowercase()
        if (normalized.contains("batt") || normalized.contains("bms")) return null
        return when {
            normalized.contains("pmic") || normalized.contains("pm8") || normalized.contains("pmk") -> "PMIC"
            normalized.contains("modem") || normalized.contains("mdm") || normalized.contains("qtm") || normalized.contains("pa") -> "Modem / RF"
            normalized.contains("chg") || normalized.contains("charger") || normalized.contains("smb") || normalized.contains("usb") -> "Charger IC"
            normalized.contains("npu") || normalized.contains("nsp") || normalized.contains("cdsp") || normalized.contains("aie") -> "NPU / DSP"
            normalized.contains("ddr") || normalized.contains("mem") || normalized.contains("dram") -> "Memory"
            normalized.contains("cam") || normalized.contains("isp") || normalized.contains("tof") -> "Camera / ISP"
            normalized.contains("wlan") || normalized.contains("wifi") -> "Wi-Fi"
            normalized.contains("disp") || normalized.contains("panel") || normalized.contains("oled") -> "Display"
            normalized.contains("xo") || normalized.contains("quiet") || normalized.contains("case") -> "Chassis"
            else -> raw.replace('_', ' ').replace('-', ' ').trim()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .take(2)
                .joinToString(" ") { part ->
                    part.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
                }
                .takeIf { it.isNotEmpty() }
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
