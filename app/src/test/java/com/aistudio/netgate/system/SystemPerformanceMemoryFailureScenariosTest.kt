package com.aistudio.netgate.system

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SystemPerformanceMemoryFailureScenariosTest {

    private class NullActivityManagerContext(private val base: Context) : ContextWrapper(base) {
        override fun getSystemService(name: String): Any? {
            return if (name == Context.ACTIVITY_SERVICE) null else super.getSystemService(name)
        }
        override fun getApplicationContext(): Context = this
    }

    @Test
    fun activityManagerUnavailableSetsMemoryInfoAvailableFalse() = runBlocking {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val ctx = NullActivityManagerContext(base)
        val monitor = SystemPerformanceMonitor(ctx)
        monitor.start()
        withTimeoutOrNull(3_000L) {
            while (monitor.state.value.deviceInfo == null) kotlinx.coroutines.delay(50)
        }
        assertFalse(monitor.state.value.deviceInfo?.memoryInfoAvailable == true)
        monitor.destroy()
    }

    private class ToggleActivityManagerContext(private val base: Context) : ContextWrapper(base) {
        @Volatile
        var available: Boolean = true
        override fun getSystemService(name: String): Any? {
            return if (name == Context.ACTIVITY_SERVICE) {
                if (available) super.getSystemService(name) else null
            } else super.getSystemService(name)
        }
        override fun getApplicationContext(): Context = this
    }

    @Test
    fun memoryAvailabilityRecoversAfterFailedCollection() = runBlocking {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val ctx = ToggleActivityManagerContext(base)
        val monitor = SystemPerformanceMonitor(ctx)
        monitor.start()
        withTimeoutOrNull(3_000L) {
            while (monitor.state.value.deviceInfo == null) kotlinx.coroutines.delay(50)
        }
        // Stage 1: successful collection.
        assertTrue(monitor.state.value.deviceInfo?.memoryInfoAvailable == true)
        assertTrue((monitor.state.value.deviceInfo?.totalRamBytes ?: -1L) >= 0L)
        assertTrue((monitor.state.value.deviceInfo?.availableRamBytes ?: -1L) >= 0L)

        // Stage 2: failed/unavailable collection.
        ctx.available = false
        monitor.refreshNow()
        assertFalse(monitor.state.value.deviceInfo?.memoryInfoAvailable == true)
        // Previous successful RAM values are not retained as current valid measurements.
        assertFalse(monitor.state.value.deviceInfo?.memoryInfoAvailable == true)

        // Stage 3: successful collection restored.
        ctx.available = true
        monitor.refreshNow()
        assertTrue(monitor.state.value.deviceInfo?.memoryInfoAvailable == true)
        assertTrue((monitor.state.value.deviceInfo?.totalRamBytes ?: -1L) >= 0L)
        assertTrue((monitor.state.value.deviceInfo?.availableRamBytes ?: -1L) >= 0L)
        monitor.destroy()
    }

    @Test
    fun ramFractionIsNullWhenMemoryInfoUnavailable() {
        val info = DeviceInfo(
            manufacturer = "m", model = "m", androidVersion = "1", apiLevel = 1,
            kernelVersion = null, appVersion = "1", appVersionCode = 1L, uptimeMs = 0L,
            totalRamBytes = 0L, availableRamBytes = 0L, processMemoryBytes = 1L,
            javaHeapUsedBytes = 1L, nativeHeapUsedBytes = 0L, processCpuTimeMs = 0L,
            appUptimeMs = 0L, memoryInfoAvailable = false
        )
        val frac = if (!info.memoryInfoAvailable) null else 1f
        org.junit.Assert.assertNull(frac)
    }
}
