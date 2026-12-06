package com.aistudio.netgate.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SystemPerformanceParsersTest {

    @Test
    fun batteryTemperatureConvertsTenthsOfDegree() {
        assertEquals(36.5f, SystemPerformanceParsers.batteryTemperatureCelsius(365)!!, 0.001f)
    }

    @Test
    fun batteryTemperatureMissingReturnsNull() {
        assertNull(SystemPerformanceParsers.batteryTemperatureCelsius(Int.MIN_VALUE))
        assertNull(SystemPerformanceParsers.batteryTemperatureCelsius(-1))
    }

    @Test
    fun batteryLevelPercentComputes() {
        assertEquals(50, SystemPerformanceParsers.batteryLevelPercent(5, 10))
        assertNull(SystemPerformanceParsers.batteryLevelPercent(-1, 100))
        assertNull(SystemPerformanceParsers.batteryLevelPercent(5, 0))
    }

    @Test
    fun thermalZoneKindsSeparateBatteryFromSkin() {
        assertEquals(ThermalZoneKind.CPU, SystemPerformanceParsers.thermalZoneKind("cpu-0"))
        assertEquals(ThermalZoneKind.CPU, SystemPerformanceParsers.thermalZoneKind("soc_thermal"))
        assertEquals(ThermalZoneKind.GPU, SystemPerformanceParsers.thermalZoneKind("gpu"))
        assertEquals(ThermalZoneKind.SKIN, SystemPerformanceParsers.thermalZoneKind("skin"))
        assertNull(SystemPerformanceParsers.thermalZoneKind("battery"))
        assertNull(SystemPerformanceParsers.thermalZoneKind("battery_temp"))
    }

    @Test
    fun thermalStatusLabels() {
        assertEquals("None", SystemPerformanceParsers.thermalStatusLabel(0))
        assertEquals("Light", SystemPerformanceParsers.thermalStatusLabel(1))
        assertEquals("Moderate", SystemPerformanceParsers.thermalStatusLabel(2))
        assertEquals("Severe", SystemPerformanceParsers.thermalStatusLabel(3))
        assertEquals("Critical", SystemPerformanceParsers.thermalStatusLabel(4))
        assertEquals("Emergency", SystemPerformanceParsers.thermalStatusLabel(5))
        assertEquals("Shutdown", SystemPerformanceParsers.thermalStatusLabel(6))
        assertEquals("Unavailable", SystemPerformanceParsers.thermalStatusLabel(-1))
    }

    @Test
    fun otherThermalZoneLabelsCategorizeExtraSensorsAndExcludeCoreZones() {
        assertNull(SystemPerformanceParsers.otherThermalZoneLabel("cpu-0"))
        assertNull(SystemPerformanceParsers.otherThermalZoneLabel("gpu"))
        assertNull(SystemPerformanceParsers.otherThermalZoneLabel("skin"))
        assertNull(SystemPerformanceParsers.otherThermalZoneLabel("battery"))
        assertEquals("PMIC", SystemPerformanceParsers.otherThermalZoneLabel("pm8350_tz"))
        assertEquals("Modem / RF", SystemPerformanceParsers.otherThermalZoneLabel("modem_pa0"))
        assertEquals("Charger IC", SystemPerformanceParsers.otherThermalZoneLabel("smb1396_chg"))
        assertEquals("Wi-Fi", SystemPerformanceParsers.otherThermalZoneLabel("wlan_therm"))
    }
}
