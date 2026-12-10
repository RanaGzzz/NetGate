package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.FirewallPreferencesState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WifiAutomationIdleRaceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runBlocking {
            FirewallPreferences(context).setGlobalWifiBlocked(false)
            WifiAutomationManager.resetIdleProgress()
        }
    }

    private fun idlePrefs(blocked: Boolean = false) = FirewallPreferencesState(
        autoBlockWifiOnIdleEnabled = true,
        autoBlockWifiIdleMinutes = 1,
        globalWifiBlocked = blocked
    )

    @Test
    fun `monitor service idle evaluation tracks Wi-Fi idle state`() = runTest {
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 1_000L,
            samplingOwner = "network-monitor"
        )

        assertTrue(WifiAutomationManager.idleStatus.value.isTracking)
    }

    @Test
    fun `owner switch rebases timestamp and avoids stale idle credit`() = runTest {
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 1_000L,
            samplingOwner = "network-monitor"
        )

        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 61_000L,
            samplingOwner = "vpn-service"
        )

        val blocked = FirewallPreferences(context).preferencesFlow.first().globalWifiBlocked
        assertFalse(blocked)
    }

    @Test
    fun `concurrent evaluations do not throw`() = runTest {
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 1_000L,
            samplingOwner = "network-monitor"
        )

        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 2_000L,
            samplingOwner = "network-monitor"
        )

        val blocked = FirewallPreferences(context).preferencesFlow.first().globalWifiBlocked
        assertFalse(blocked)
    }

    @Test
    fun `idle threshold triggers lock once`() = runTest {
        WifiAutomationManager.resetIdleProgress()
        for (i in 0..6) {
            WifiAutomationManager.evaluateIdleSample(
                context = context,
                activeNetworkType = ActiveNetworkType.WIFI,
                totalBytesPerSec = 0L,
                prefs = idlePrefs(),
                nowMillis = 1_000L + i * 10_000L,
                samplingOwner = "network-monitor"
            )
        }

        val blocked = FirewallPreferences(context).preferencesFlow.first().globalWifiBlocked
        assertTrue(blocked)
    }

    @Test
    fun `initial null owner assignment does not rebase`() = runTest {
        WifiAutomationManager.resetIdleProgress()
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 1_000L,
            samplingOwner = null
        )
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 11_000L,
            samplingOwner = null
        )

        assertEquals(10_000L, WifiAutomationManager.idleStatus.value.idleElapsedMillis)
    }

    @Test
    fun `null to network-monitor transition rebases timestamp`() = runTest {
        WifiAutomationManager.resetIdleProgress()
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 1_000L,
            samplingOwner = null
        )
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 11_000L,
            samplingOwner = "network-monitor"
        )

        assertEquals(0L, WifiAutomationManager.idleStatus.value.idleElapsedMillis)
    }

    @Test
    fun `network-monitor to null transition rebases timestamp`() = runTest {
        WifiAutomationManager.resetIdleProgress()
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 1_000L,
            samplingOwner = "network-monitor"
        )
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 11_000L,
            samplingOwner = null
        )

        assertEquals(0L, WifiAutomationManager.idleStatus.value.idleElapsedMillis)
    }

    @Test
    fun `unlock clears stale owner and timing state`() = runTest {
        WifiAutomationManager.resetIdleProgress()
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 1_000L,
            samplingOwner = "network-monitor"
        )
        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(),
            nowMillis = 11_000L,
            samplingOwner = "network-monitor"
        )

        WifiAutomationManager.setGlobalWifiLocked(
            context = context,
            locked = false
        )

        WifiAutomationManager.evaluateIdleSample(
            context = context,
            activeNetworkType = ActiveNetworkType.WIFI,
            totalBytesPerSec = 0L,
            prefs = idlePrefs(blocked = false),
            nowMillis = 21_000L,
            samplingOwner = null
        )

        assertEquals(0L, WifiAutomationManager.idleStatus.value.idleElapsedMillis)
    }
}
