package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.TlsSniInspection
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase854DiagnosticFlowStateTest {

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = true
        TlsSniInspector.clearFlowStates()
    }

    // ---------------------------------------------------------------- diagnostic volume / retention

    @Test
    fun `more than 200 diagnostic events keeps bounded capacity and evicts oldest`() {
        AdBlockDiagnosticsHub.clear()
        val total = AdBlockDiagnosticsHub.MAX_EVENTS + 25
        repeat(total) { i ->
            AdBlockDiagnosticsHub.recordEvent(
                AdBlockDiagnosticEvent(
                    id = 0L,
                    timestampMs = System.currentTimeMillis(),
                    origin = AdBlockDiagnosticOrigin.TLS_SNI,
                    domain = "host$i.example.test",
                    decision = AdBlockDiagnosticDecision.BLOCKED
                )
            )
        }
        val snapshot = AdBlockDiagnosticsHub.snapshot()
        assertEquals(AdBlockDiagnosticsHub.MAX_EVENTS, snapshot.size)
        // Oldest 25 evicted; newest retained.
        assertEquals("host25.example.test", snapshot.first().domain)
        assertEquals("host${total - 1}.example.test", snapshot.last().domain)
    }

    @Test
    fun `events older than 24 hours expire and valid events remain`() {
        AdBlockDiagnosticsHub.clear()
        val now = System.currentTimeMillis()
        // Old event.
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = now - AdBlockDiagnosticsHub.MAX_AGE_MS - 1_000L,
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "old.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        // Valid event.
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = now,
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "fresh.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        val snapshot = AdBlockDiagnosticsHub.snapshot()
        assertEquals(1, snapshot.size)
        assertEquals("fresh.example.test", snapshot.first().domain)
    }

    @Test
    fun `concurrent recording reading and clearing is safe`() {
        AdBlockDiagnosticsHub.clear()
        val threads = 8
        val perThread = 50
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val pool = Executors.newFixedThreadPool(threads)
        val failures = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        try {
            repeat(threads) { t ->
                pool.submit {
                    runCatching {
                        start.await()
                        repeat(perThread) { i ->
                            AdBlockDiagnosticsHub.recordEvent(
                                AdBlockDiagnosticEvent(
                                    id = 0L,
                                    timestampMs = System.currentTimeMillis(),
                                    origin = AdBlockDiagnosticOrigin.TLS_SNI,
                                    domain = "t$t-$i.example.test",
                                    decision = AdBlockDiagnosticDecision.BLOCKED
                                )
                            )
                            AdBlockDiagnosticsHub.snapshot()
                        }
                    }.onFailure { failures.set(it) }
                    done.countDown()
                }
            }
            start.countDown()
            assertTrue(done.await(30, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        assertNullSafe(failures.get())
        // Clear and verify empty.
        AdBlockDiagnosticsHub.clear()
        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())
    }

    private fun assertNullSafe(value: Throwable?) {
        org.junit.Assert.assertNull(value)
    }

    @Test
    fun `diagnostics disabled does not store events but enforcement stays unchanged`() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = false
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "disabled.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())

        // Enforcement result unaffected by diagnostics enabled flag.
        AdBlockDiagnosticsHub.enabled = true
        val snap = AdBlockDiagnosticsHub.snapshot()
        // inspectPacket does not consult AdBlockDiagnosticsHub.
        val packet = buildIpv4TlsPacket("blocked.example.test")
        val r1 = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example.test"))
        AdBlockDiagnosticsHub.enabled = false
        val r2 = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example.test"))
        assertEquals(r1.status, r2.status)
    }

    // ---------------------------------------------------------------- SNI dedup / meaningful changes

    @Test
    fun `repeated identical sni outcomes do not create duplicate diagnostic events`() {
        val now = 1_000_000L
        TlsSniInspector.clearFlowStates()
        val packet = buildIpv4TlsPacket("ads.example.test")
        val key = TlsSniInspector.flowKey(packet, packet.size)!!
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))

        AdBlockDiagnosticsHub.clear()
        fun process(insp: TlsSniInspection) {
            val shouldRecord = TlsSniInspector.tryEmitSniDiagnostic(key, insp, nowMillis = now)
            if (shouldRecord && insp.status != TlsSniInspectionStatus.NOT_TLS) {
                AdBlockDiagnosticsHub.recordEvent(
                    AdBlockDiagnosticEvent(
                        id = 0L,
                        timestampMs = System.currentTimeMillis(),
                        origin = AdBlockDiagnosticOrigin.TLS_SNI,
                        domain = insp.host.orEmpty(),
                        decision = if (insp.status == TlsSniInspectionStatus.BLOCKED) AdBlockDiagnosticDecision.BLOCKED else AdBlockDiagnosticDecision.PASSTHROUGH
                    )
                )
            }
            if (insp.status == TlsSniInspectionStatus.BLOCKED && !insp.host.isNullOrBlank()) {
                TlsSniInspector.tryEmitDiagnostic(key, insp, nowMillis = now)
            }
        }
        process(inspection)
        process(inspection)
        val blockedEvents = AdBlockDiagnosticsHub.snapshot().filter {
            it.origin == AdBlockDiagnosticOrigin.TLS_SNI && it.decision == AdBlockDiagnosticDecision.BLOCKED
        }
        assertEquals(1, blockedEvents.size)
    }

    @Test
    fun `meaningful hostname change creates a new diagnostic event`() {
        val now = 2_000_000L
        TlsSniInspector.clearFlowStates()
        AdBlockDiagnosticsHub.clear()
        val packetA = buildIpv4TlsPacket("ads.example.test")
        val packetB = buildIpv4TlsPacket("doubleclick.net")
        val keyA = TlsSniInspector.flowKey(packetA, packetA.size)!!
        val keyB = TlsSniInspector.flowKey(packetB, packetB.size)!!
        // Same flow key requires same 4-tuple; use same src port by rebuilding packetB with same src port.
        // Instead, use the same key by reusing packetA's key for both (flow identity same src port 40000).
        // Build packetB with srcPort 40000.
        val packetB2 = buildIpv4TlsPacket("doubleclick.net", srcPort = 40000)
        val key = TlsSniInspector.flowKey(packetA, packetA.size)!!
        assertEquals(key, TlsSniInspector.flowKey(packetB2, packetB2.size))

        val inspA = TlsSniInspector.inspectPacket(packetA, packetA.size, blockedDomains = setOf("ads.example.test", "doubleclick.net"))
        val inspB = TlsSniInspector.inspectPacket(packetB2, packetB2.size, blockedDomains = setOf("ads.example.test", "doubleclick.net"))

        fun process(key: com.aistudio.netgate.service.TlsSniFlowKey, insp: TlsSniInspection) {
            val shouldRecord = TlsSniInspector.tryEmitSniDiagnostic(key, insp, nowMillis = now)
            if (shouldRecord && insp.status != TlsSniInspectionStatus.NOT_TLS) {
                AdBlockDiagnosticsHub.recordEvent(
                    AdBlockDiagnosticEvent(
                        id = 0L,
                        timestampMs = System.currentTimeMillis(),
                        origin = AdBlockDiagnosticOrigin.TLS_SNI,
                        domain = insp.host.orEmpty(),
                        decision = if (insp.status == TlsSniInspectionStatus.BLOCKED) AdBlockDiagnosticDecision.BLOCKED else AdBlockDiagnosticDecision.PASSTHROUGH
                    )
                )
            }
        }
        process(key, inspA)
        process(key, inspB)
        val blocked = AdBlockDiagnosticsHub.snapshot().filter {
            it.origin == AdBlockDiagnosticOrigin.TLS_SNI && it.decision == AdBlockDiagnosticDecision.BLOCKED
        }
        assertEquals(2, blocked.size)
    }

    @Test
    fun `confirmed blocked flow suppresses ack fin and retransmission without duplicate enforcement`() {
        val now = 3_000_000L
        TlsSniInspector.clearFlowStates()
        val packet = buildIpv4TlsPacket("blocked.example.test", srcPort = 40004)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example.test"))
        val key = TlsSniInspector.flowKey(packet, packet.size)!!
        assertEquals(TlsSniInspectionStatus.BLOCKED, inspection.status)
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, inspection, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = now))

        val ack = buildIpv4TcpPacketWithFlags(ByteArray(0), srcPort = 40004, flags = 0x10)
        val fin = buildIpv4TcpPacketWithFlags(ByteArray(0), srcPort = 40004, flags = 0x11)
        for (p in listOf(ack, fin, packet)) {
            val insp = TlsSniInspector.inspectPacket(p, p.size, blockedDomains = setOf("blocked.example.test"))
            TlsSniInspector.tryEmitSniDiagnostic(key, insp, nowMillis = now + 1L)
            if (insp.status == TlsSniInspectionStatus.BLOCKED) {
                assertFalse(TlsSniInspector.tryEmitDiagnostic(key, insp, nowMillis = now + 1L))
            } else {
                assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now + 1L))
            }
        }
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now + 2L))
    }

    // ---------------------------------------------------------------- flow-state stress

    @Test
    fun `flow state capacity never exceeds 1024`() {
        val now = 4_000_000L
        TlsSniInspector.clearFlowStates()
        // Use blocked flows via tryEmitDiagnostic to fill.
        for (i in 0 until 1_100) {
            val insp = TlsSniInspection(host = "blocked$i.example.test", status = TlsSniInspectionStatus.BLOCKED)
            TlsSniInspector.tryEmitDiagnostic(
                com.aistudio.netgate.service.TlsSniFlowKey("10.0.0.1", "93.184.216.34", 41000 + (i % 1024), 443),
                insp,
                nowMillis = now
            )
        }
        assertTrue(TlsSniInspector.flowStateCount() <= TlsSniInspector.MAX_FLOW_STATES)
    }

    @Test
    fun `oldest eligible flow is evicted deterministically`() {
        val now = 5_000_000L
        TlsSniInspector.clearFlowStates()
        fillBlocked(now, stepMillis = 1L)
        assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())
        val newKey = com.aistudio.netgate.service.TlsSniFlowKey("10.0.0.1", "93.184.216.34", 60000, 443)
        val allowedInspection = TlsSniInspector.inspectPacket(buildIpv4TlsPacket("allowed.example.test"), 0, blockedDomains = emptySet())
        TlsSniInspector.tryEmitSniDiagnostic(newKey, allowedInspection, nowMillis = now + 1_024L)
        assertEquals(TlsSniInspector.MAX_FLOW_STATES, TlsSniInspector.flowStateCount())
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(keyFor(0), nowMillis = now + 1_024L))
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(keyFor(1023), nowMillis = now + 1_024L))
    }

    @Test
    fun `expired flows are removed correctly`() {
        val now = 6_000_000L
        TlsSniInspector.clearFlowStates()
        val pkt = buildIpv4TlsPacket("blocked.example.test")
        val insp = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        val key = TlsSniInspector.flowKey(pkt, pkt.size)!!
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, insp, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, insp, nowMillis = now))
        val afterExpiry = now + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1L
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = afterExpiry))
        // Re-enforce possible.
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, insp, nowMillis = afterExpiry))
    }

    @Test
    fun `concurrent flow state access is safe`() {
        TlsSniInspector.clearFlowStates()
        val now = 7_000_000L
        val pkt = buildIpv4TlsPacket("blocked.example.test")
        val insp = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        val sharedKey = com.aistudio.netgate.service.TlsSniFlowKey("10.20.0.1", "93.184.216.34", 44300, 443)
        val threads = 8
        val start = CountDownLatch(1)
        val sharedDone = CountDownLatch(threads)
        val done = CountDownLatch(threads)
        val pool = Executors.newFixedThreadPool(threads)
        val emitted = AtomicInteger(0)
        val failures = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        try {
            repeat(threads) { t ->
                pool.submit {
                    runCatching {
                        start.await()
                        if (TlsSniInspector.tryEmitSniDiagnostic(sharedKey, insp, nowMillis = now)) {
                            emitted.incrementAndGet()
                        }
                        sharedDone.countDown()
                        if (!sharedDone.await(10, TimeUnit.SECONDS)) throw IllegalStateException("timeout")
                        repeat(100) { i ->
                            val key = com.aistudio.netgate.service.TlsSniFlowKey("10.20.0.$t", "93.184.216.34", 45000 + i, 443)
                            TlsSniInspector.tryEmitDiagnostic(key, insp, nowMillis = now)
                            TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now)
                        }
                    }.onFailure { failures.set(it) }
                    done.countDown()
                }
            }
            start.countDown()
            assertTrue(done.await(30, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        org.junit.Assert.assertNull(failures.get())
        assertEquals(1, emitted.get())
        assertTrue(TlsSniInspector.flowStateCount() <= TlsSniInspector.MAX_FLOW_STATES)
    }

    @Test
    fun `confirmed blocked flow suppression survives non-sni packets until expiry`() {
        val now = 8_000_000L
        TlsSniInspector.clearFlowStates()
        val pkt = buildIpv4TlsPacket("blocked.example.test", srcPort = 40004)
        val insp = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        val key = TlsSniInspector.flowKey(pkt, pkt.size)!!
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, insp, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, insp, nowMillis = now))

        val ack = buildIpv4TcpPacketWithFlags(ByteArray(0), srcPort = 40004, flags = 0x10)
        val ackInsp = TlsSniInspector.inspectPacket(ack, ack.size, blockedDomains = setOf("blocked.example.test"))
        assertEquals(TlsSniInspectionStatus.NOT_TLS, ackInsp.status)
        TlsSniInspector.tryEmitSniDiagnostic(key, ackInsp, nowMillis = now + 1L)
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now + 1L))

        // Different flow not suppressed.
        val otherKey = com.aistudio.netgate.service.TlsSniFlowKey("10.0.0.2", "93.184.216.34", 40004, 443)
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(otherKey, nowMillis = now + 1L))
    }

    @Test
    fun `different flow is never incorrectly suppressed`() {
        val now = 9_000_000L
        TlsSniInspector.clearFlowStates()
        val pkt = buildIpv4TlsPacket("blocked.example.test", srcPort = 40004)
        val insp = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        val key = TlsSniInspector.flowKey(pkt, pkt.size)!!
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, insp, nowMillis = now))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, insp, nowMillis = now))

        val otherKey = com.aistudio.netgate.service.TlsSniFlowKey("10.0.0.2", "93.184.216.34", 99999, 443)
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(otherKey, nowMillis = now))
        // Inserting other flow does not suppress original.
        val otherInsp = TlsSniInspection(host = "other.example.test", status = TlsSniInspectionStatus.ALLOWED)
        TlsSniInspector.tryEmitSniDiagnostic(otherKey, otherInsp, nowMillis = now)
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = now))
    }

    @Test
    fun `enforcement isolation diagnostics toggle does not change sni result`() {
        val pkt = buildIpv4TlsPacket("blocked.example.test")
        AdBlockDiagnosticsHub.enabled = true
        AdBlockDiagnosticsHub.clear()
        // Fill diagnostics.
        repeat(210) { i ->
            AdBlockDiagnosticsHub.recordEvent(
                AdBlockDiagnosticEvent(
                    id = 0L,
                    timestampMs = System.currentTimeMillis(),
                    origin = AdBlockDiagnosticOrigin.TLS_SNI,
                    domain = "fill$i.example.test",
                    decision = AdBlockDiagnosticDecision.BLOCKED
                )
            )
        }
        val rEnabled = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = false
        val rDisabled = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        AdBlockDiagnosticsHub.enabled = true
        assertEquals(rEnabled.status, rDisabled.status)
        assertEquals(TlsSniInspectionStatus.BLOCKED, rEnabled.status)
    }

    @Test
    fun `expiry of flow states does not change inspection result`() {
        val now = 10_000_000L
        TlsSniInspector.clearFlowStates()
        val pkt = buildIpv4TlsPacket("blocked.example.test")
        val insp1 = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        TlsSniInspector.expireFlows(now + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1L)
        val insp2 = TlsSniInspector.inspectPacket(pkt, pkt.size, blockedDomains = setOf("blocked.example.test"))
        assertEquals(insp1.status, insp2.status)
    }

    // ---------------------------------------------------------------- helpers

    private fun fillBlocked(now: Long, count: Int = TlsSniInspector.MAX_FLOW_STATES, stepMillis: Long = 0L) {
        TlsSniInspector.clearFlowStates()
        for (i in 0 until count) {
            val insp = TlsSniInspection(host = "blocked$i.example.test", status = TlsSniInspectionStatus.BLOCKED)
            TlsSniInspector.tryEmitDiagnostic(keyFor(i), insp, nowMillis = now + i * stepMillis)
        }
    }

    private fun keyFor(index: Int): com.aistudio.netgate.service.TlsSniFlowKey =
        com.aistudio.netgate.service.TlsSniFlowKey("10.0.0.1", "93.184.216.34", 41000 + index, 443)

    private fun buildIpv4TlsPacket(host: String, srcPort: Int = 40000): ByteArray {
        val hello = buildClientHello(host)
        return buildIpv4TcpPacket(hello, 443, srcPort)
    }

    private fun buildClientHello(host: String): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val sniExtData = java.io.ByteArrayOutputStream().apply {
            val sniEntryLen = 1 + 2 + hostBytes.size
            write((sniEntryLen shr 8) and 0xFF)
            write(sniEntryLen and 0xFF)
            write(0x00)
            write((hostBytes.size shr 8) and 0xFF)
            write(hostBytes.size and 0xFF)
            write(hostBytes)
        }.toByteArray()
        val extensions = java.io.ByteArrayOutputStream().apply {
            write(0x00); write(0x00)
            write((sniExtData.size shr 8) and 0xFF)
            write(sniExtData.size and 0xFF)
            write(sniExtData)
        }.toByteArray()
        val body = java.io.ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            write((extensions.size shr 8) and 0xFF)
            write(extensions.size and 0xFF)
            write(extensions)
        }.toByteArray()
        val handshake = java.io.ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return java.io.ByteArrayOutputStream().apply {
            write(0x16); write(0x03); write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildIpv4TcpPacketWithFlags(payload: ByteArray, srcPort: Int, flags: Int, dstPort: Int = 443): ByteArray {
        val total = 20 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 6.toByte()
        packet[12] = 10.toByte(); packet[13] = 0.toByte(); packet[14] = 0.toByte(); packet[15] = 1.toByte()
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val ip = 20
        packet[ip] = (srcPort shr 8).toByte(); packet[ip + 1] = (srcPort and 0xFF).toByte()
        packet[ip + 2] = (dstPort shr 8).toByte(); packet[ip + 3] = (dstPort and 0xFF).toByte()
        packet[ip + 12] = 0x50.toByte(); packet[ip + 13] = flags.toByte()
        System.arraycopy(payload, 0, packet, ip + 20, payload.size)
        return packet
    }

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int, srcPort: Int): ByteArray {
        val total = 20 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 6.toByte()
        packet[12] = 10.toByte(); packet[13] = 0.toByte(); packet[14] = 0.toByte(); packet[15] = 1.toByte()
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val ip = 20
        packet[ip] = (srcPort shr 8).toByte(); packet[ip + 1] = (srcPort and 0xFF).toByte()
        packet[ip + 2] = (dstPort shr 8).toByte(); packet[ip + 3] = (dstPort and 0xFF).toByte()
        packet[ip + 12] = 0x50.toByte(); packet[ip + 13] = 0x02.toByte()
        System.arraycopy(payload, 0, packet, ip + 20, payload.size)
        return packet
    }
}
