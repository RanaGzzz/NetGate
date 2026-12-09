package com.aistudio.netgate.system

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SystemPerformanceMonitorThermalCacheTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun zone(root: java.io.File, name: String, type: String, tempMilli: String?): java.io.File {
        val dir = java.io.File(root, name).apply { mkdirs() }
        java.io.File(dir, "type").writeText(type)
        if (tempMilli != null) java.io.File(dir, "temp").writeText(tempMilli)
        return dir
    }

    private fun monitorFor(root: java.io.File, dispatcher: kotlinx.coroutines.CoroutineDispatcher) =
        SystemPerformanceMonitor(
            ApplicationProvider.getApplicationContext<Application>(),
            dispatcher,
            root
        )

    @Test
    fun discoversThermalZonesOnceAndReusesCachedMetadata() = runTest {
        val root = folder.newFolder("thermal")
        val cpu = zone(root, "thermal_zone0", "cpu-0-0", "50000")
        zone(root, "thermal_zone1", "skin-msm", "38000")
        val monitor = monitorFor(root, StandardTestDispatcher(testScheduler))
        monitor.start()
        runCurrent()

        val first = monitor.state.value.thermal
        assertEquals(50f, first.cpuTemperatureCelsius!!, 0.001f)
        assertEquals("cpu-0-0", first.cpuZoneName)
        assertEquals(38f, first.skinTemperatureCelsius!!, 0.001f)

        // Change the temperature, the type metadata, and add a new zone after discovery.
        java.io.File(cpu, "temp").writeText("60000")
        java.io.File(cpu, "type").writeText("gpu")
        java.io.File(java.io.File(root, "thermal_zone1"), "temp").writeText("40000")
        zone(root, "thermal_zone2", "gpu", "47000")

        monitor.refreshNow()
        val second = monitor.state.value.thermal
        assertEquals("temperature files must be reread", 60f, second.cpuTemperatureCelsius!!, 0.001f)
        assertEquals("cached type metadata must be reused", "cpu-0-0", second.cpuZoneName)
        assertNull("a zone added after discovery must not appear", second.gpuTemperatureCelsius)
        assertEquals(40f, second.skinTemperatureCelsius!!, 0.001f)

        monitor.destroy()
    }

    @Test
    fun repeatedSamplesRereadTemperatureFiles() = runTest {
        val root = folder.newFolder("thermal")
        val cpu = zone(root, "thermal_zone0", "cpu-0", "50000")
        val monitor = monitorFor(root, StandardTestDispatcher(testScheduler))
        monitor.start()
        runCurrent()
        assertEquals(50f, monitor.state.value.thermal.cpuTemperatureCelsius!!, 0.001f)

        java.io.File(cpu, "temp").writeText("55000")
        monitor.refreshNow()
        assertEquals(55f, monitor.state.value.thermal.cpuTemperatureCelsius!!, 0.001f)

        java.io.File(cpu, "temp").writeText("60000")
        monitor.refreshNow()
        assertEquals(60f, monitor.state.value.thermal.cpuTemperatureCelsius!!, 0.001f)

        monitor.destroy()
    }

    @Test
    fun stopAndRestartKeepsTheExistingCacheLifecycle() = runTest {
        val root = folder.newFolder("thermal")
        val cpu = zone(root, "thermal_zone0", "cpu-0-0", "50000")
        val monitor = monitorFor(root, StandardTestDispatcher(testScheduler))
        monitor.start()
        runCurrent()
        assertEquals("cpu-0-0", monitor.state.value.thermal.cpuZoneName)

        // A rediscovery would classify this zone as GPU.
        java.io.File(cpu, "type").writeText("gpu")
        monitor.stop()
        monitor.start()
        runCurrent()

        assertEquals("restart must reuse the cached metadata", "cpu-0-0", monitor.state.value.thermal.cpuZoneName)
        monitor.destroy()
    }

    @Test
    fun missingThermalDirectoryIsHandledSafely() = runTest {
        val root = java.io.File(folder.newFolder("thermal"), "missing")
        val monitor = monitorFor(root, StandardTestDispatcher(testScheduler))
        monitor.start()
        runCurrent()

        val thermal = monitor.state.value.thermal
        assertNull(thermal.cpuTemperatureCelsius)
        assertNull(thermal.gpuTemperatureCelsius)
        assertNull(thermal.skinTemperatureCelsius)
        assertTrue(thermal.otherZones.isEmpty())
        monitor.destroy()
    }

    @Test
    fun malformedAndMissingSensorsDoNotBlockOtherReadings() = runTest {
        val root = folder.newFolder("thermal")
        zone(root, "thermal_zone0", "cpu-0", "not-a-number")
        zone(root, "thermal_zone1", "gpu", "45000")
        zone(root, "thermal_zone2", "skin-msm", null)
        zone(root, "thermal_zone3", "pm8350_tz", "39000")

        val monitor = monitorFor(root, StandardTestDispatcher(testScheduler))
        monitor.start()
        runCurrent()

        val thermal = monitor.state.value.thermal
        assertNull("a malformed sensor must be skipped", thermal.cpuTemperatureCelsius)
        assertEquals("another sensor must still read", 45f, thermal.gpuTemperatureCelsius!!, 0.001f)
        assertNull("a missing temp file must be skipped", thermal.skinTemperatureCelsius)
        assertTrue(
            "other zones must still classify",
            thermal.otherZones.any { it.category == "PMIC" && it.tempCelsius == 39f }
        )
        monitor.destroy()
    }
}
