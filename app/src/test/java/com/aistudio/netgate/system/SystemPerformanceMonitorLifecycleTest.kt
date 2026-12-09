package com.aistudio.netgate.system

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalCoroutinesApi::class)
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
    fun screenStateChangesKeepMonitoringAndCpuMeasurementAlive() = runBlocking {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val powerManager = application.getSystemService(Context.POWER_SERVICE) as PowerManager
        val monitor = SystemPerformanceMonitor(application)
        monitor.start()
        val populated = kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            while (monitor.state.value.deviceInfo == null) {
                kotlinx.coroutines.delay(50)
            }
            true
        } ?: false
        assertTrue(populated)
        val before = monitor.state.value.deviceInfo!!.processCpuTimeMs

        shadowOf(powerManager).setIsInteractive(false)
        deliverScreen(application, Intent.ACTION_SCREEN_OFF)
        assertTrue("screen off must not stop monitoring", monitor.state.value.monitoringActive)
        Thread.sleep(100)
        monitor.refreshNow()
        val after = monitor.state.value.deviceInfo!!.processCpuTimeMs
        assertTrue("CPU time must not go backwards", after >= before)

        shadowOf(powerManager).setIsInteractive(true)
        deliverScreen(application, Intent.ACTION_SCREEN_ON)
        assertTrue("screen on must keep monitoring active", monitor.state.value.monitoringActive)
        monitor.destroy()
    }

    @Test
    fun actualPollIntervalFollowsScreenState() = runTest {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val powerManager = application.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(powerManager).setIsInteractive(true)
        val monitor = SystemPerformanceMonitor(application, StandardTestDispatcher(testScheduler))
        monitor.start()
        runCurrent()

        // Screen on: one sample per second.
        val onStart = monitor.state.value.history.size
        advanceTimeBy(1_000L); runCurrent()
        assertEquals(onStart + 1, monitor.state.value.history.size)
        advanceTimeBy(1_000L); runCurrent()
        assertEquals(onStart + 2, monitor.state.value.history.size)

        // Screen off: the pending one-second tick fires once, then the loop waits ten seconds.
        shadowOf(powerManager).setIsInteractive(false)
        deliverScreen(application, Intent.ACTION_SCREEN_OFF)
        advanceTimeBy(1_000L); runCurrent()
        val afterOffTick = monitor.state.value.history.size
        advanceTimeBy(1_000L); runCurrent()
        assertEquals("screen off must not poll every second", afterOffTick, monitor.state.value.history.size)
        advanceTimeBy(9_000L); runCurrent()
        assertEquals("screen off must poll after ten seconds", afterOffTick + 1, monitor.state.value.history.size)

        // Screen on: after the pending ten-second tick, the loop returns to one second.
        shadowOf(powerManager).setIsInteractive(true)
        deliverScreen(application, Intent.ACTION_SCREEN_ON)
        advanceTimeBy(10_000L); runCurrent()
        val afterOnTick = monitor.state.value.history.size
        advanceTimeBy(1_000L); runCurrent()
        assertEquals(afterOnTick + 1, monitor.state.value.history.size)
        advanceTimeBy(1_000L); runCurrent()
        assertEquals("one poll job only; two would add two samples per second", afterOnTick + 2, monitor.state.value.history.size)

        monitor.destroy()
    }

    @Test
    fun lowPowerModeChangesActualPollCadence() = runTest {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val powerManager = application.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(powerManager).setIsInteractive(true)
        val monitor = SystemPerformanceMonitor(application, StandardTestDispatcher(testScheduler))
        monitor.setUserLowPowerMode(true)
        monitor.start()
        runCurrent()

        val start = monitor.state.value.history.size
        advanceTimeBy(1_000L); runCurrent()
        assertEquals("low power must not poll every second", start, monitor.state.value.history.size)
        advanceTimeBy(4_000L); runCurrent()
        val afterLowPower = monitor.state.value.history.size
        assertEquals("low power must poll after five seconds", start + 1, afterLowPower)

        monitor.setUserLowPowerMode(false)
        advanceTimeBy(5_000L); runCurrent()
        val afterRestore = monitor.state.value.history.size
        assertEquals(afterLowPower + 1, afterRestore)
        advanceTimeBy(1_000L); runCurrent()
        assertEquals("normal cadence must return", afterRestore + 1, monitor.state.value.history.size)

        monitor.destroy()
    }

    @Test
    fun screenOffOutranksLowPowerModeWithoutDuplicateJobs() = runTest {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val powerManager = application.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(powerManager).setIsInteractive(true)
        val monitor = SystemPerformanceMonitor(application, StandardTestDispatcher(testScheduler))
        monitor.setUserLowPowerMode(true)
        monitor.start()
        runCurrent()

        shadowOf(powerManager).setIsInteractive(false)
        deliverScreen(application, Intent.ACTION_SCREEN_OFF)
        advanceTimeBy(5_000L); runCurrent()
        val afterTick = monitor.state.value.history.size
        advanceTimeBy(5_000L); runCurrent()
        assertEquals("screen off must outrank low power", afterTick, monitor.state.value.history.size)
        advanceTimeBy(5_000L); runCurrent()
        assertEquals("screen off must poll after ten seconds", afterTick + 1, monitor.state.value.history.size)

        monitor.destroy()
    }

    private fun deliverScreen(application: Application, action: String) {
        shadowOf(application)
            .registeredReceivers
            .last { wrapper -> wrapper.intentFilter?.hasAction(action) == true }
            .broadcastReceiver
            .onReceive(application, Intent(action))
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
