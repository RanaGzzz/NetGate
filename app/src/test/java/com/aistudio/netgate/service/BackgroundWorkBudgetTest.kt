package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase B1: rate/burst limiting helpers for the two per-event hotspots.
 *
 * The DNS/proxy counters used to republish the entire runtime snapshot (two list copies plus a
 * state object) once per logged request, and the VPN Guard notification was rebuilt and re-posted once
 * a second even when nothing it renders had changed. Both are pinned here without Android.
 */
class PublishRateGateTest {

    private var now = 0L
    private lateinit var gate: PublishRateGate

    private fun gate(minIntervalMs: Long = 250L) = PublishRateGate(minIntervalMs) { now }.also { gate = it }

    @Test
    fun `the first request always publishes`() {
        gate()
        assertEquals(PublishRateGate.Decision.RUN_NOW, gate.request())
    }

    @Test
    fun `a burst collapses into one trailing publish`() {
        gate()
        assertEquals(PublishRateGate.Decision.RUN_NOW, gate.request())

        repeat(50) {
            now += 1L
            val decision = gate.request()
            if (it == 0) {
                assertEquals(
                    "the second event of a burst schedules the trailing publish",
                    PublishRateGate.Decision.SCHEDULE_TRAILING,
                    decision
                )
            } else {
                assertEquals(
                    "the rest of the burst is covered by that trailing publish",
                    PublishRateGate.Decision.SKIP,
                    decision
                )
            }
        }
    }

    @Test
    fun `a hundred requests inside one window publish twice instead of a hundred times`() {
        gate()
        var publishes = 0
        // 100 logged requests in 100 ms: one immediate publish plus one trailing publish.
        repeat(100) {
            when (gate.request()) {
                PublishRateGate.Decision.RUN_NOW -> publishes += 1
                PublishRateGate.Decision.SCHEDULE_TRAILING -> publishes += 1 // the trailing one
                PublishRateGate.Decision.SKIP -> Unit
            }
            now += 1L
        }
        assertEquals(2, publishes)
    }

    @Test
    fun `the window reopens after the trailing publish`() {
        gate()
        assertEquals(PublishRateGate.Decision.RUN_NOW, gate.request())
        now += 10L
        assertEquals(PublishRateGate.Decision.SCHEDULE_TRAILING, gate.request())

        // The trailing publish runs one interval later and reopens the window.
        now += 250L
        gate.onTrailingRun()
        now += 250L
        assertEquals(
            "an event after the trailing publish window must publish immediately",
            PublishRateGate.Decision.RUN_NOW,
            gate.request()
        )
    }

    @Test
    fun `events spaced wider than the window publish every time`() {
        gate()
        assertEquals(PublishRateGate.Decision.RUN_NOW, gate.request())
        now += 251L
        assertEquals(PublishRateGate.Decision.RUN_NOW, gate.request())
        now += 400L
        assertEquals(PublishRateGate.Decision.RUN_NOW, gate.request())
    }

    @Test
    fun `a skipped burst still publishes its final state through the trailing run`() {
        gate()
        assertEquals(PublishRateGate.Decision.RUN_NOW, gate.request())
        now += 5L
        assertEquals(PublishRateGate.Decision.SCHEDULE_TRAILING, gate.request())
        now += 5L
        assertEquals(PublishRateGate.Decision.SKIP, gate.request())
        // The owner publishes once after the interval: one call carries every event of the burst.
        assertTrue(gate.request() != PublishRateGate.Decision.RUN_NOW)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CoalescingPublisherTest {

    @Test
    fun `a burst publishes immediately and then once more when it ends`() = runTest {
        var publishes = 0
        val publisher = CoalescingPublisher(
            minIntervalMs = 250L,
            clock = { testScheduler.currentTime },
            scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
            publish = { publishes += 1 }
        )

        repeat(50) { publisher.request() }
        runCurrent()
        assertEquals("the first event of the burst publishes at once", 1, publishes)

        advanceTimeBy(250L)
        runCurrent()
        assertEquals("the whole burst collapses into one trailing publish", 2, publishes)
    }

    @Test
    fun `a cancelled scope drops the trailing publish`() = runTest {
        var publishes = 0
        val ownerJob = Job()
        val publisher = CoalescingPublisher(
            minIntervalMs = 250L,
            clock = { testScheduler.currentTime },
            scope = CoroutineScope(StandardTestDispatcher(testScheduler) + ownerJob),
            publish = { publishes += 1 }
        )

        publisher.request()
        publisher.request()
        runCurrent()
        assertEquals(1, publishes)

        // Service teardown: the pending trailing publish must die with the scope instead of
        // republishing a snapshot that was captured before the stop.
        ownerJob.cancel()
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(1, publishes)
    }

    @Test
    fun `a stopping owner is never published`() = runTest {
        var publishes = 0
        var stopping = false
        val publisher = CoalescingPublisher(
            minIntervalMs = 250L,
            clock = { testScheduler.currentTime },
            scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
            publish = { publishes += 1 },
            canPublish = { !stopping }
        )

        publisher.request()
        publisher.request()
        stopping = true
        advanceTimeBy(250L)
        runCurrent()
        assertEquals("only the publish that ran before the stop is allowed", 1, publishes)
    }
}

class VpnGuardNotificationSignatureTest {

    private val connected = VpnGuardRuntimeState(
        connectionState = VpnGuardConnectionState.CONNECTED,
        activeProfileName = "Proton NL",
        endpoint = "nl.example.org:51820",
        routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        rxBytes = 1_500_000L,
        txBytes = 20_000L
    )

    @Test
    fun `an idle tunnel keeps one signature`() {
        assertEquals(
            vpnGuardNotificationSignature(connected),
            vpnGuardNotificationSignature(connected.copy())
        )
    }

    @Test
    fun `counters inside the same formatted bucket keep one signature`() {
        // 1.4 MB renders as "1.4 MB"; a few hundred more bytes do not change what is displayed.
        assertEquals(
            vpnGuardNotificationSignature(connected),
            vpnGuardNotificationSignature(connected.copy(rxBytes = 1_500_100L, txBytes = 20_100L))
        )
    }

    @Test
    fun `crossing a unit boundary produces a new signature`() {
        assertNotEquals(
            vpnGuardNotificationSignature(connected),
            vpnGuardNotificationSignature(connected.copy(rxBytes = 2_500_000L))
        )
    }

    @Test
    fun `a profile, routing or state change produces a new signature`() {
        assertNotEquals(
            vpnGuardNotificationSignature(connected),
            vpnGuardNotificationSignature(connected.copy(activeProfileName = "WARP"))
        )
        assertNotEquals(
            vpnGuardNotificationSignature(connected),
            vpnGuardNotificationSignature(
                connected.copy(
                    routingMode = VpnGuardRoutingMode.SELECTED_APPS,
                    routedPackagesCount = 3
                )
            )
        )
        assertNotEquals(
            vpnGuardNotificationSignature(connected),
            vpnGuardNotificationSignature(
                connected.copy(connectionState = VpnGuardConnectionState.CONNECTING)
            )
        )
    }

    @Test
    fun `the rendered text reports scope and totals exactly as before`() {
        assertEquals("VPN Guard • Proton NL", vpnGuardNotificationTitle(connected))
        assertEquals("Whole System • ↓ 1.4 MB • ↑ 20 KB", vpnGuardNotificationText(connected))
    }
}
