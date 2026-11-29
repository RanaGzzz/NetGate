package com.aistudio.netgate.service

import android.content.Context
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPowerManager

/**
 * Phase 2 (wake lock and wakeup budget) regression tests.
 *
 * The battery cost of NetGate is dominated by how often it wakes the CPU and how long it holds a
 * partial wake lock, so these tests pin the decisions that bound both: when the Wi-Fi automation loop
 * may sleep, when daily totals need a write, when a notification is worth rebuilding, and that no
 * service keeps a wake lock for its whole lifetime.
 */
class WifiAutomationSchedulerTest {

    @Test
    fun `nothing scheduled means the loop waits for a state change`() {
        assertNull(
            "an automation loop with no deadline must not poll: it waits for the change signal",
            WifiAutomationScheduler.nextDelayMs(
                nowMs = 1_000L,
                globalWifiTimerExpiresAtMs = 0L,
                earliestRuleExpiryAtMs = 0L,
                idleSamplingActive = false
            )
        )
    }

    @Test
    fun `global wifi timer drives the next wakeup`() {
        val now = 1_000_000L
        val delay = WifiAutomationScheduler.nextDelayMs(
            nowMs = now,
            globalWifiTimerExpiresAtMs = now + 600_000L,
            earliestRuleExpiryAtMs = 0L,
            idleSamplingActive = false
        )
        assertEquals(600_000L, delay)
    }

    @Test
    fun `the earliest temporary rule expiry wins over the timer`() {
        val now = 1_000_000L
        val delay = WifiAutomationScheduler.nextDelayMs(
            nowMs = now,
            globalWifiTimerExpiresAtMs = now + 600_000L,
            earliestRuleExpiryAtMs = now + 30_000L,
            idleSamplingActive = false
        )
        assertEquals(30_000L, delay)
    }

    @Test
    fun `a later rule expiry does not delay the timer`() {
        val now = 1_000_000L
        val delay = WifiAutomationScheduler.nextDelayMs(
            nowMs = now,
            globalWifiTimerExpiresAtMs = now + 60_000L,
            earliestRuleExpiryAtMs = now + 600_000L,
            idleSamplingActive = false
        )
        assertEquals(60_000L, delay)
    }

    @Test
    fun `a due deadline re-checks quickly instead of spinning`() {
        val now = 1_000_000L
        val delay = WifiAutomationScheduler.nextDelayMs(
            nowMs = now,
            globalWifiTimerExpiresAtMs = now - 5_000L,
            earliestRuleExpiryAtMs = 0L,
            idleSamplingActive = false
        )
        assertEquals(WifiAutomationScheduler.MIN_RECHECK_DELAY_MS, delay)
    }

    @Test
    fun `a far deadline never sleeps longer than the safety revalidation window`() {
        val now = 1_000_000L
        val delay = WifiAutomationScheduler.nextDelayMs(
            nowMs = now,
            globalWifiTimerExpiresAtMs = now + 5 * 60 * 60 * 1000L,
            earliestRuleExpiryAtMs = 0L,
            idleSamplingActive = false
        )
        assertEquals(WifiAutomationScheduler.MAX_SLEEP_MS, delay)
        assertTrue(
            "the old loop woke every 2 s; a far deadline must cost far fewer wakeups",
            delay!! > 2_000L
        )
    }

    @Test
    fun `idle auto-block keeps its steady sample cadence`() {
        val delay = WifiAutomationScheduler.nextDelayMs(
            nowMs = 1_000_000L,
            globalWifiTimerExpiresAtMs = 0L,
            earliestRuleExpiryAtMs = 0L,
            idleSamplingActive = true
        )
        assertEquals(WifiAutomationScheduler.IDLE_SAMPLE_INTERVAL_MS, delay)
    }

    @Test
    fun `idle sampling takes precedence over a distant deadline`() {
        val now = 1_000_000L
        val delay = WifiAutomationScheduler.nextDelayMs(
            nowMs = now,
            globalWifiTimerExpiresAtMs = now + 600_000L,
            earliestRuleExpiryAtMs = now + 300_000L,
            idleSamplingActive = true
        )
        assertEquals(WifiAutomationScheduler.IDLE_SAMPLE_INTERVAL_MS, delay)
    }
}

class DailyTotalsPersistenceTest {

    private fun snapshot(
        dayKey: Long = 7L,
        wifiRx: Long = 10L,
        wifiTx: Long = 20L,
        mobileRx: Long = 30L,
        mobileTx: Long = 40L
    ) = DailyTrafficSnapshot(dayKey, wifiRx, wifiTx, mobileRx, mobileTx)

    @Test
    fun `the first sample is always written`() {
        assertTrue(shouldPersistDailyTotals(lastPersisted = null, next = snapshot()))
    }

    @Test
    fun `unchanged totals are not written again`() {
        assertFalse(shouldPersistDailyTotals(lastPersisted = snapshot(), next = snapshot()))
    }

    @Test
    fun `any counter movement is written`() {
        assertTrue(shouldPersistDailyTotals(snapshot(), snapshot(wifiRx = 11L)))
        assertTrue(shouldPersistDailyTotals(snapshot(), snapshot(wifiTx = 21L)))
        assertTrue(shouldPersistDailyTotals(snapshot(), snapshot(mobileRx = 31L)))
        assertTrue(shouldPersistDailyTotals(snapshot(), snapshot(mobileTx = 41L)))
    }

    @Test
    fun `a new day is written even when the totals are identical`() {
        assertTrue(shouldPersistDailyTotals(snapshot(dayKey = 7L), snapshot(dayKey = 8L)))
    }

    @Test
    fun `the snapshot mirrors the telemetry totals`() {
        val telemetry = LiveNetworkTelemetry(
            todayWifiRxBytes = 1L,
            todayWifiTxBytes = 2L,
            todayMobileRxBytes = 3L,
            todayMobileTxBytes = 4L
        )
        assertEquals(
            DailyTrafficSnapshot(9L, 1L, 2L, 3L, 4L),
            DailyTrafficSnapshot.from(9L, telemetry)
        )
    }
}

class StatusBarNotificationSignatureTest {

    private val base = LiveNetworkTelemetry(
        downloadBytesPerSec = 1024L,
        uploadBytesPerSec = 512L,
        todayWifiRxBytes = 10_000L,
        todayWifiTxBytes = 5_000L,
        sessionRxBytes = 1_000L,
        sessionTxBytes = 500L,
        activeNetworkType = ActiveNetworkType.WIFI
    )

    private fun signature(
        telemetry: LiveNetworkTelemetry = base,
        style: StatusBarSpeedStyle = StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
        showDailyUsage: Boolean = true
    ) = NetworkMonitorService.notificationSignature(telemetry, style, showDailyUsage)

    @Test
    fun `an identical frame produces an identical signature`() {
        assertEquals(signature(), signature(telemetry = base.copy()))
    }

    @Test
    fun `a speed change produces a new signature`() {
        assertNotEquals(signature(), signature(telemetry = base.copy(downloadBytesPerSec = 2048L)))
    }

    @Test
    fun `a network change produces a new signature`() {
        assertNotEquals(
            signature(),
            signature(telemetry = base.copy(activeNetworkType = ActiveNetworkType.MOBILE_DATA))
        )
    }

    @Test
    fun `switching from today to session totals produces a new signature`() {
        assertNotEquals(signature(), signature(showDailyUsage = false))
    }

    @Test
    fun `a style change produces a new signature`() {
        val other = StatusBarSpeedStyle.entries.first { it != StatusBarSpeedStyle.DOWNLOAD_UPLOAD }
        assertNotEquals(signature(), signature(style = other))
    }

    @Test
    fun `idle frames keep one signature`() {
        val idle = LiveNetworkTelemetry(activeNetworkType = ActiveNetworkType.WIFI)
        assertEquals(signature(telemetry = idle), signature(telemetry = idle.copy()))
    }
}

/**
 * End-to-end proof that an idle device no longer rewrites the persisted daily totals, plus the
 * service-active signal the sampling loops are gated on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SystemNetworkMonitorPersistenceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SystemNetworkMonitor.flushToDisk(context)
    }

    @After
    fun tearDown() {
        SystemNetworkMonitor.markServiceRunning(false)
    }

    @Test
    fun `daily totals exist after a flush`() {
        val prefs = context.getSharedPreferences("netgate_live_usage_prefs", Context.MODE_PRIVATE)
        assertTrue("flushToDisk must persist the daily totals", prefs.all.isNotEmpty())
    }

    @Test
    fun `an unchanged sample does not rewrite shared preferences`() {
        val prefs = context.getSharedPreferences("netgate_live_usage_prefs", Context.MODE_PRIVATE)
        // Let the seamless persistence floor (2 s) pass, so only the change check can hold the write
        // back: without it this sample would rewrite five keys exactly as before.
        Thread.sleep(2_100L)
        val before = prefs.all.toMap()
        SystemNetworkMonitor.sampleNow(context)
        assertEquals("no counter moved, so nothing may be rewritten", before, prefs.all.toMap())
    }

    @Test
    fun `the service active flag is observable as a flow`() {
        assertFalse(SystemNetworkMonitor.serviceActiveFlow.value)
        SystemNetworkMonitor.markServiceRunning(true)
        assertTrue(SystemNetworkMonitor.serviceActiveFlow.value)
        assertTrue(SystemNetworkMonitor.isServiceActive)
        SystemNetworkMonitor.markServiceRunning(false)
        assertFalse(SystemNetworkMonitor.serviceActiveFlow.value)
    }
}

/**
 * Wake-lock budget: locks are held for an operation, never for a service's lifetime.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ServiceWakeLockBudgetTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ShadowPowerManager.clearWakeLocks()
    }

    /** `WakeLock.getTag()` is hidden from the compile SDK but present at runtime. */
    private fun PowerManager.WakeLock.tagOrNull(): String? =
        runCatching { javaClass.getMethod("getTag").invoke(this) as? String }.getOrNull()

    @Test
    fun `the operation lock is held only while the operation runs`() {
        var heldInsideBlock = false
        BackgroundPowerHelper.withServiceWakeLock(context, "unit-operation") {
            val lock = ShadowPowerManager.getLatestWakeLock()
            heldInsideBlock = lock?.isHeld == true && lock.tagOrNull() == "NetGate:unit-operation"
        }
        assertTrue("the operation must not be cut off by the CPU sleeping", heldInsideBlock)
        assertFalse(
            "the lock must not survive the operation",
            ShadowPowerManager.getLatestWakeLock()?.isHeld == true
        )
    }

    @Test
    fun `the operation lock is released when the operation fails`() {
        val thrown = runCatching {
            BackgroundPowerHelper.withServiceWakeLock<Unit>(context, "unit-operation-fail") {
                throw IllegalStateException("establish failed")
            }
        }
        assertTrue(thrown.isFailure)
        assertFalse(
            "a failed operation must not keep the CPU awake",
            ShadowPowerManager.getLatestWakeLock()?.isHeld == true
        )
    }

    @Test
    fun `the speed monitor does not hold a wake lock for its lifetime`() {
        val controller = Robolectric.buildService(NetworkMonitorService::class.java).create()
        try {
            assertNotEquals(
                "the speed monitor is woken by its own sampling cadence, not by a held lock",
                "NetGate:speed-monitor",
                ShadowPowerManager.getLatestWakeLock()?.tagOrNull()
            )
        } finally {
            controller.destroy()
        }
    }
}
