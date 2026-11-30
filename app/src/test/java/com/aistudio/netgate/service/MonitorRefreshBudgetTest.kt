package com.aistudio.netgate.service

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.power.AdaptiveLoadPolicy
import com.aistudio.netgate.service.power.DeviceResourceState
import com.aistudio.netgate.service.power.ThermalPressure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Screen-off cadence for the speed monitor.
 *
 * The 1 Hz loop fed a status-bar icon nobody could see, while still being the only sampler for the
 * Wi-Fi idle auto-block timer and the persisted daily totals. These tests pin the interval that keeps
 * both exact while waking a tenth as often.
 */
class ScreenOffSamplingPolicyTest {

    @Test
    fun `a dark screen slows sampling to ten seconds`() {
        assertEquals(
            AdaptiveLoadPolicy.SCREEN_OFF_SAMPLE_INTERVAL_MS,
            AdaptiveLoadPolicy.sampleIntervalMs(
                userLowPowerMode = false,
                state = DeviceResourceState(),
                isScreenInteractive = false
            )
        )
    }

    @Test
    fun `a dark screen outranks low power mode and pressure`() {
        val pressured = DeviceResourceState(powerSave = true, deviceIdle = true, thermal = ThermalPressure.CRITICAL)
        assertEquals(
            AdaptiveLoadPolicy.SCREEN_OFF_SAMPLE_INTERVAL_MS,
            AdaptiveLoadPolicy.sampleIntervalMs(
                userLowPowerMode = true,
                state = pressured,
                isScreenInteractive = false
            )
        )
    }

    @Test
    fun `the screen coming back restores the visible cadence`() {
        assertEquals(
            AdaptiveLoadPolicy.NORMAL_SAMPLE_INTERVAL_MS,
            AdaptiveLoadPolicy.sampleIntervalMs(
                userLowPowerMode = false,
                state = DeviceResourceState(),
                isScreenInteractive = true
            )
        )
    }

    @Test
    fun `screen-off stays inside the idle-accounting and rate windows`() {
        // WifiAutomationManager.evaluateIdleSample accumulates at most 10 s of idle time per tick, and
        // TrafficRateCalculator derives a rate only for gaps up to 15 s. A coarser screen-off interval
        // would silently under-count idle time and turn every resume into a zero-rate sample.
        assertEquals(10_000L, AdaptiveLoadPolicy.SCREEN_OFF_SAMPLE_INTERVAL_MS)
        assertTrue(AdaptiveLoadPolicy.SCREEN_OFF_SAMPLE_INTERVAL_MS > AdaptiveLoadPolicy.NORMAL_SAMPLE_INTERVAL_MS)
        assertTrue(AdaptiveLoadPolicy.SCREEN_OFF_SAMPLE_INTERVAL_MS <= AdaptiveLoadPolicy.MAX_SAMPLE_INTERVAL_MS)
        assertTrue(AdaptiveLoadPolicy.SCREEN_OFF_SAMPLE_INTERVAL_MS >= AdaptiveLoadPolicy.PRESSURE_SAMPLE_INTERVAL_MS)
    }
}

/**
 * Hotspot refresh reuse: the historical tethering total is only re-queried when the window expires.
 */
class HotspotTetheringRefreshBudgetTest {

    @Test
    fun `a total queried less than the window ago is reused`() {
        val window = HotspotProxyManager.OS_TETHERING_CACHE_MS
        assertTrue(isOsTetheringCacheFresh(cachedAtElapsedMs = 10_000L, nowElapsedMs = 10_001L))
        assertTrue(isOsTetheringCacheFresh(cachedAtElapsedMs = 10_000L, nowElapsedMs = 10_000L + window - 1))
        assertEquals(30_000L, window)
    }

    @Test
    fun `a stale or missing total is queried again`() {
        val window = HotspotProxyManager.OS_TETHERING_CACHE_MS
        assertFalse(
            "the window edge must refresh",
            isOsTetheringCacheFresh(cachedAtElapsedMs = 10_000L, nowElapsedMs = 10_000L + window)
        )
        assertFalse(
            "nothing has been queried yet",
            isOsTetheringCacheFresh(cachedAtElapsedMs = 0L, nowElapsedMs = 10_000L)
        )
    }

    @Test
    fun `a clock that moved backwards forces a fresh query`() {
        assertFalse(
            "a reboot resets elapsed realtime; the old stamp must not be trusted",
            isOsTetheringCacheFresh(cachedAtElapsedMs = 10_000L, nowElapsedMs = 1_000L)
        )
    }
}

/**
 * Service lifecycle: repeated starts must not register a second receiver, and destruction must release
 * every platform registration the speed monitor took.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetworkMonitorServiceLifecycleTest {

    private lateinit var application: Application
    private lateinit var powerManager: PowerManager

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        powerManager = application.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(powerManager).setIsInteractive(true)
        SystemNetworkMonitor.markServiceRunning(false)
    }

    @Test
    fun `repeated starts register one screen receiver and destruction releases it`() {
        val before = shadowOf(application).registeredReceivers.size
        val controller = Robolectric.buildService(NetworkMonitorService::class.java)

        controller.create()
        controller.startCommand(0, 0)
        controller.startCommand(0, 0)

        assertEquals(
            "screen-state and battery/thermal receivers must be registered exactly once",
            before + 2,
            shadowOf(application).registeredReceivers.size
        )

        controller.destroy()

        assertEquals(
            "destruction must unregister every receiver the service registered",
            before,
            shadowOf(application).registeredReceivers.size
        )
        assertTrue(
            "the thermal listener must not outlive the service",
            shadowOf(powerManager).thermalStatusListeners.isEmpty()
        )
        assertFalse(
            "destroying the sampler must clear the service-active signal",
            SystemNetworkMonitor.isServiceActive
        )
    }

    @Test
    fun `destroy is safe twice`() {
        val controller = Robolectric.buildService(NetworkMonitorService::class.java)
        controller.create()
        controller.destroy()
        controller.destroy()
        assertFalse(SystemNetworkMonitor.isServiceActive)
    }
}
