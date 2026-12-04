package com.aistudio.netgate.system

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SystemPerformanceMemoryAvailabilityTest {

    @Test
    fun deviceInfoDefaultsMemoryInfoAvailableToFalse() {
        val info = DeviceInfo(
            manufacturer = "m",
            model = "m",
            androidVersion = "1",
            apiLevel = 1,
            kernelVersion = null,
            appVersion = "1",
            appVersionCode = 1L,
            uptimeMs = 0L,
            totalRamBytes = 0L,
            availableRamBytes = 0L,
            processMemoryBytes = 0L,
            javaHeapUsedBytes = 0L,
            nativeHeapUsedBytes = 0L,
            processCpuTimeMs = 0L,
            appUptimeMs = 0L
        )
        org.junit.Assert.assertFalse(info.memoryInfoAvailable)
    }

    @Test
    fun successfulCollectionSetsMemoryInfoAvailable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemPerformanceMonitor(context)
        monitor.start()
        val populated = kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            while (monitor.state.value.deviceInfo == null) {
                kotlinx.coroutines.delay(50)
            }
            true
        } ?: false
        assertTrue(populated)
        assertTrue(monitor.state.value.deviceInfo?.memoryInfoAvailable == true)
        monitor.destroy()
    }

    @Test
    fun refreshNowKeepsMemoryInfoAvailable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemPerformanceMonitor(context)
        monitor.start()
        kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            while (monitor.state.value.deviceInfo == null) kotlinx.coroutines.delay(50)
        }
        monitor.refreshNow()
        assertTrue(monitor.state.value.deviceInfo?.memoryInfoAvailable == true)
        monitor.destroy()
    }
}
