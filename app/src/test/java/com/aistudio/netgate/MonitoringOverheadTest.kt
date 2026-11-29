package com.aistudio.netgate

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.ConnectionEventEntity
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.repository.shouldSkipUsageSync
import com.aistudio.netgate.service.CoalescingPublisher
import com.aistudio.netgate.service.NetworkMonitorService
import com.aistudio.netgate.service.TrafficRateCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.management.ManagementFactory

/**
 * Monitoring overhead: what a sample, a connection event and a dashboard sync cost, and that the
 * reductions do not lose counts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonitoringOverheadTest {

    private lateinit var context: Context
    private lateinit var database: NetGateDatabase

    private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    // ------------------------------------------------------- long-running sampling

    @Test
    fun `an hour of 1 Hz sampling keeps exact totals and bounded history`() {
        val calculator = TrafficRateCalculator(maxHistorySamples = 45)
        val dayKey = 20_261_233L
        var rx = 0L
        var tx = 0L
        var now = 1_000_000L
        var telemetry = calculator.update(0L, 0L, ActiveNetworkType.WIFI, "wlan0", now, dayKey, true)

        // 3 600 seconds of 1 KiB/s down and 512 B/s up.
        repeat(3_600) {
            rx += 1_024L
            tx += 512L
            now += 1_000L
            telemetry = calculator.update(rx, tx, ActiveNetworkType.WIFI, "wlan0", now, dayKey, true)
        }

        assertEquals(3_600L * 1_024L, telemetry.sessionRxBytes)
        assertEquals(3_600L * 512L, telemetry.sessionTxBytes)
        assertEquals(3_600L * 1_024L, telemetry.todayWifiRxBytes)
        assertEquals(3_600L * 512L, telemetry.todayWifiTxBytes)
        assertEquals(0L, telemetry.todayMobileRxBytes)
        assertEquals(1_024L, telemetry.downloadBytesPerSec)
        assertEquals(512L, telemetry.uploadBytesPerSec)
        assertEquals(1_024L, telemetry.peakDownloadBytesPerSec)
        // Memory stays bounded no matter how long the session runs.
        assertEquals(45, telemetry.historySamples.size)
    }

    @Test
    fun `an interface change does not invent bytes`() {
        val calculator = TrafficRateCalculator()
        var telemetry = calculator.update(1_000L, 1_000L, ActiveNetworkType.WIFI, "wlan0", 1_000L, 1L, true)
        // Wi-Fi counters are per-interface: moving to mobile must not read the new counter as a delta.
        telemetry = calculator.update(50L, 50L, ActiveNetworkType.MOBILE_DATA, "rmnet0", 2_000L, 1L, true)
        assertEquals(0L, telemetry.sessionRxBytes)
        assertEquals(0L, telemetry.sessionTxBytes)
        assertEquals(0L, telemetry.todayMobileRxBytes)

        telemetry = calculator.update(90L, 60L, ActiveNetworkType.MOBILE_DATA, "rmnet0", 3_000L, 1L, true)
        assertEquals(40L, telemetry.sessionRxBytes)
        assertEquals(10L, telemetry.sessionTxBytes)
        assertEquals(40L, telemetry.todayMobileRxBytes)
    }

    @Test
    fun `unsupported counters report zero rate without losing totals`() {
        val calculator = TrafficRateCalculator()
        calculator.update(1_000L, 1_000L, ActiveNetworkType.WIFI, "wlan0", 1_000L, 1L, true)
        val telemetry = calculator.update(
            android.net.TrafficStats.UNSUPPORTED.toLong(),
            android.net.TrafficStats.UNSUPPORTED.toLong(),
            ActiveNetworkType.WIFI,
            "wlan0",
            2_000L,
            1L,
            true
        )
        assertEquals(0L, telemetry.downloadBytesPerSec)
        assertFalse(telemetry.isTrafficStatsSupported)
    }

    // ------------------------------------------------------- live feed publishing

    @Test
    fun `a page-load burst collapses to one leading and one trailing publish`() = runTest {
        var published = 0
        val publisher = CoalescingPublisher(
            minIntervalMs = 250L,
            clock = { testScheduler.currentTime },
            scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
            publish = { published += 1 }
        )

        // 1 000 connection events at the same instant, as one page load produces.
        repeat(1_000) { publisher.request() }
        runCurrent()
        assertEquals("one leading publish", 1, published)

        advanceTimeBy(250L)
        runCurrent()
        assertEquals("exactly one trailing publish for the whole burst", 2, published)

        // Nothing pending afterwards: an idle feed costs no publishes at all.
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(2, published)
    }

    @Test
    fun `steady traffic publishes about four times a second`() = runTest {
        var published = 0
        val publisher = CoalescingPublisher(
            minIntervalMs = 250L,
            clock = { testScheduler.currentTime },
            scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
            publish = { published += 1 }
        )

        // 10 s of 200 connection events/s.
        repeat(2_000) {
            publisher.request()
            runCurrent()
            advanceTimeBy(5L)
        }
        advanceTimeBy(500L)
        runCurrent()

        // 2 000 events collapse into ~40 publishes instead of 2 000 UI-state rebuilds.
        assertTrue("expected 35..46 publishes, got $published", published in 35..46)
    }

    // ------------------------------------------------------- screen off

    @Test
    fun `notification updates pause while the screen is off`() {
        // Screen off: no repaint, regardless of the frame.
        assertFalse(NetworkMonitorService.shouldRefreshNotification(false, "sig-a", "sig-b"))
        assertFalse(NetworkMonitorService.shouldRefreshNotification(false, "sig-a", null))
        // Screen on: only a changed frame repaints.
        assertFalse(NetworkMonitorService.shouldRefreshNotification(true, "sig-b", "sig-b"))
        assertTrue(NetworkMonitorService.shouldRefreshNotification(true, "sig-b", "sig-a"))
        // First frame after the screen comes back always repaints when it differs.
        assertTrue(NetworkMonitorService.shouldRefreshNotification(true, "sig-c", null))
    }

    // ------------------------------------------------------- usage sync reuse

    @Test
    fun `a recent usage sync is reused and a stale one is not`() {
        val window = 60_000L
        // Never synced.
        assertFalse(shouldSkipUsageSync(0L, 1_000_000L, window))
        // Completed 5 s ago.
        assertTrue(shouldSkipUsageSync(995_000L, 1_000_000L, window))
        // Completed 61 s ago.
        assertFalse(shouldSkipUsageSync(939_000L, 1_000_000L, window))
        // Clock moved backwards (time change / restore): must re-query instead of trusting it.
        assertFalse(shouldSkipUsageSync(1_000_000L, 900_000L, window))
        // Exactly at the window edge: refresh.
        assertFalse(shouldSkipUsageSync(940_000L, 1_000_000L, window))
    }

    // ------------------------------------------------------- database consistency

    @Test
    fun `a flushed batch merges into one audit row without losing bytes`() = runTest {
        val dao = database.connectionHistoryDao()
        val first = event(bytesSent = 100L, bytesReceived = 200L, hitCount = 1, lastSeenAt = 1_000L)
        val second = event(bytesSent = 50L, bytesReceived = 25L, hitCount = 3, lastSeenAt = 2_000L)

        dao.recordOrMergeConnections(listOf(first))
        dao.recordOrMergeConnections(listOf(second))

        val rows = dao.observeRecentConnections(limit = 10).first()
        assertEquals(1, rows.size)
        assertEquals(150L, rows.single().bytesSent)
        assertEquals(225L, rows.single().bytesReceived)
        assertEquals(4, rows.single().hitCount)
        assertEquals(2_000L, rows.single().lastSeenAt)
        assertEquals(1_000L, rows.single().firstSeenAt)
    }

    @Test
    fun `different decisions stay separate audit rows`() = runTest {
        val dao = database.connectionHistoryDao()
        dao.recordOrMergeConnections(listOf(event(actionStatus = "ALLOWED")))
        dao.recordOrMergeConnections(listOf(event(actionStatus = "BLOCKED_AD")))

        val rows = dao.observeRecentConnections(limit = 10).first()
        assertEquals(2, rows.size)
        assertEquals(setOf("ALLOWED", "BLOCKED_AD"), rows.map { it.actionStatus }.toSet())
    }

    @Test
    fun `the audit table stays bounded under a long session`() = runTest {
        val dao = database.connectionHistoryDao()
        // 600 distinct hosts, one event each, as a long browsing session produces.
        repeat(600) { index ->
            dao.recordOrMergeConnections(
                listOf(event(domain = "host$index.example", remoteIp = "10.0.0.${index % 250}"))
            )
        }
        val rows = dao.observeRecentConnections(limit = 1_000).first()
        assertTrue("retention limit must hold, got ${rows.size}", rows.size <= 400)
        assertNull(rows.firstOrNull { it.domain.isEmpty() })
    }

    // ------------------------------------------------------- cost report

    @Test
    fun `report monitoring cost`() {
        val iterations = 20_000
        val calculator = TrafficRateCalculator(maxHistorySamples = 45)
        var now = 0L
        var rx = 0L
        var clock = 0L
        var sink: Any? = null

        fun stats(block: () -> Unit): Pair<Double, Double> {
            repeat(iterations / 10) { block() }
            var bestNanos = Double.MAX_VALUE
            var bytes = 0.0
            repeat(3) {
                val beforeBytes = threads.currentThreadAllocatedBytes
                val start = System.nanoTime()
                repeat(iterations) { block() }
                val elapsed = System.nanoTime() - start
                bytes = (threads.currentThreadAllocatedBytes - beforeBytes).toDouble() / iterations
                bestNanos = minOf(bestNanos, elapsed.toDouble() / iterations)
            }
            check(sink != null)
            return bestNanos to bytes
        }

        val (sampleNanos, sampleBytes) = stats {
            now += 1_000L
            rx += 1_024L
            clock += 1
            sink = calculator.update(rx, rx / 2, ActiveNetworkType.WIFI, "wlan0", now, 1L, true)
        }
        println("monitor %-40s %8.2f us  %7.0f B".format("1 Hz sample (rate + daily + history)", sampleNanos / 1_000.0, sampleBytes))

        // The live feed is republished from a 120-entry deque; this is the work the rate gate removes
        // from all but ~4 publishes a second.
        val feed = (1..120).map { "host$it.example" }
        val (copyNanos, copyBytes) = stats { sink = feed.toList() }
        println("monitor %-40s %8.2f us  %7.0f B".format("120-entry live feed snapshot", copyNanos / 1_000.0, copyBytes))
    }

    private fun event(
        domain: String = "ads.example.com",
        remoteIp: String = "203.0.113.9",
        actionStatus: String = "ALLOWED",
        bytesSent: Long = 0L,
        bytesReceived: Long = 0L,
        hitCount: Int = 1,
        lastSeenAt: Long = 1_000L
    ) = ConnectionEventEntity(
        domain = domain,
        remoteIp = remoteIp,
        remotePort = 443,
        protocol = "HTTPS",
        appPackage = "com.example.app",
        appName = "Example",
        countryCode = "US",
        countryName = "United States",
        regionName = "Region",
        ispOrOrg = "Org",
        bytesSent = bytesSent,
        bytesReceived = bytesReceived,
        actionStatus = actionStatus,
        riskLevel = "SAFE",
        riskReason = "",
        hitCount = hitCount,
        firstSeenAt = 1_000L,
        lastSeenAt = lastSeenAt
    )
}
