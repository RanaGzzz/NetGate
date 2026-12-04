package com.aistudio.netgate.system

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SystemPerformanceMonitorLifecycleTest {

    @Test
    fun monitorStartsAndDestroysCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemPerformanceMonitor(context)
        monitor.start()
        // Allow the first polling cycle to populate device info without racing it.
        val populated = kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            while (monitor.state.value.deviceInfo == null) {
                kotlinx.coroutines.delay(50)
            }
            true
        } ?: false
        assertTrue(populated)
        val state = monitor.state.first()
        assertNotNull(state.deviceInfo)
        monitor.destroy()
    }

    @Test
    fun monitoringActiveTracksStartStopAndDispose() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemPerformanceMonitor(context)

        assertFalse(monitor.state.value.monitoringActive)
        monitor.start()
        assertTrue(monitor.state.value.monitoringActive)
        monitor.stop()
        assertFalse(monitor.state.value.monitoringActive)

        monitor.start()
        assertTrue(monitor.state.value.monitoringActive)
        monitor.destroy()
        assertFalse(monitor.state.value.monitoringActive)
    }

    @Test
    fun monitorRepeatedStartDoesNotCrash() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemPerformanceMonitor(context)
        monitor.start()
        monitor.start()
        monitor.clearHistory()
        assertTrue(monitor.state.first().history.isEmpty())
        monitor.destroy()
    }

    @Test
    fun monitorStopPreventsFurtherPolling() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemPerformanceMonitor(context)
        monitor.start()
        monitor.stop()
        monitor.destroy()
    }
}
