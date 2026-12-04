package com.aistudio.netgate.service

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ServiceEventLogTest {

    @Before
    fun setUp() {
        ServiceEventLog.clear()
    }

    @After
    fun tearDown() {
        ServiceEventLog.clear()
    }

    @Test
    fun `records events in order with timestamps`() {
        ServiceEventLog.record(LiveServiceId.VPN_SERVICE, ServiceEventKind.STARTED, "started", 1_000L)
        ServiceEventLog.record(LiveServiceId.VPN_SERVICE, ServiceEventKind.STOPPED, "stopped", 2_000L)

        val events = ServiceEventLog.recent()

        assertEquals(2, events.size)
        assertEquals(ServiceEventKind.STARTED, events[0].kind)
        assertEquals(1_000L, events[0].timestampMs)
        assertEquals(ServiceEventKind.STOPPED, events[1].kind)
    }

    @Test
    fun `buffer is capped and drops the oldest events`() {
        repeat(ServiceEventLog.MAX_EVENTS + 25) { index ->
            ServiceEventLog.record(LiveServiceId.HOTSPOT, ServiceEventKind.INFO, "event $index", index.toLong())
        }

        val events = ServiceEventLog.recent()

        assertEquals(ServiceEventLog.MAX_EVENTS, events.size)
        assertEquals(25L, events.first().timestampMs)
        assertEquals((ServiceEventLog.MAX_EVENTS + 24).toLong(), events.last().timestampMs)
    }

    @Test
    fun `recent filters by service and honours a limit`() {
        ServiceEventLog.record(LiveServiceId.VPN_SERVICE, ServiceEventKind.ERROR, "vpn error", 1L)
        ServiceEventLog.record(LiveServiceId.HOTSPOT, ServiceEventKind.STARTED, "hotspot up", 2L)
        ServiceEventLog.record(LiveServiceId.HOTSPOT, ServiceEventKind.STOPPED, "hotspot down", 3L)

        val hotspot = ServiceEventLog.recent(LiveServiceId.HOTSPOT)
        assertEquals(2, hotspot.size)
        assertEquals("hotspot up", hotspot.first().message)

        val limited = ServiceEventLog.recent(LiveServiceId.HOTSPOT, limit = 1)
        assertEquals(1, limited.size)
        assertEquals("hotspot down", limited.single().message)
    }

    @Test
    fun `counters only count counted events`() {
        ServiceEventLog.record(
            LiveServiceId.VPN_GUARD,
            ServiceEventKind.RECOVERY,
            "recovered",
            1L,
            ServiceEventCounter.RECOVERY
        )
        ServiceEventLog.record(
            LiveServiceId.VPN_SERVICE,
            ServiceEventKind.ERROR,
            "tunnel failed",
            2L,
            ServiceEventCounter.TUNNEL_ERROR
        )
        ServiceEventLog.record(
            LiveServiceId.VPN_SERVICE,
            ServiceEventKind.ERROR,
            "revoked",
            3L,
            ServiceEventCounter.PERMISSION_REVOKED
        )
        ServiceEventLog.record(LiveServiceId.HOTSPOT, ServiceEventKind.STARTED, "started", 4L)

        val counters = ServiceEventLog.counters.value
        assertEquals(1, counters.recoveries)
        assertEquals(1, counters.tunnelErrors)
        assertEquals(1, counters.permissionRevocations)
    }

    @Test
    fun `messages are truncated and clear empties the buffer`() {
        ServiceEventLog.record(LiveServiceId.AUTOMATION, ServiceEventKind.INFO, "x".repeat(500), 1L)

        assertTrue(ServiceEventLog.recent().single().message.length <= 160)

        ServiceEventLog.clear()
        assertTrue(ServiceEventLog.recent().isEmpty())
    }
}
