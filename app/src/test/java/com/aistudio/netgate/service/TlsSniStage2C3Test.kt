package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class TlsSniStage2C3Test {

    @Test
    fun `ipv4 fragmented packet is not inspected`() {
        val hello = buildHello("ads.tracker.example")
        val packet = buildIpv4TcpPacket(hello, dstPort = 443)
        // Set More Fragments and a non-zero fragment offset.
        packet[6] = (packet[6].toInt() or 0x20).toByte()
        packet[7] = 0x08
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.tracker.example"))
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `concurrent flow registration respects cap`() {
        TlsSniInspector.clearFlowStates()
        val threads = 16
        val perThread = 80
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)
        val done = CountDownLatch(threads)
        repeat(threads) { t ->
            pool.submit {
                start.await()
                repeat(perThread) { i ->
                    val key = TlsSniFlowKey("10.0.0.1", "93.184.216.34", 40000 + t * 1000 + i, 443)
                    val inspection = TlsSniInspection("host$i.example", TlsSniInspectionStatus.ALLOWED)
                    TlsSniInspector.recordFlow(key, inspection, nowMillis = 1000L)
                }
                done.countDown()
            }
        }
        start.countDown()
        assertTrue(done.await(30, TimeUnit.SECONDS))
        pool.shutdown()
        assertTrue(TlsSniInspector.flowStateCount() <= TlsSniInspector.MAX_FLOW_STATES)
    }

    @Test
    fun `concurrent duplicate diagnostics are suppressed`() {
        TlsSniInspector.clearFlowStates()
        val key = TlsSniFlowKey("10.0.0.1", "93.184.216.34", 44300, 443)
        val inspection = TlsSniInspection("ads.tracker.example", TlsSniInspectionStatus.BLOCKED)
        val emitted = AtomicInteger(0)
        val threads = 32
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)
        val done = CountDownLatch(threads)
        repeat(threads) {
            pool.submit {
                start.await()
                if (TlsSniInspector.tryEmitDiagnostic(key, inspection, nowMillis = 2000L)) {
                    emitted.incrementAndGet()
                }
                done.countDown()
            }
        }
        start.countDown()
        assertTrue(done.await(30, TimeUnit.SECONDS))
        pool.shutdown()
        assertEquals(1, emitted.get())
    }

    private fun buildHello(host: String): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val sniEntryLen = 1 + 2 + hostBytes.size
        val sniExtData = java.io.ByteArrayOutputStream().apply {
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

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val total = 20 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte(); packet[3] = total.toByte()
        packet[6] = 0x40; packet[8] = 64; packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        val tcp = 20
        packet[tcp] = 0x12; packet[tcp + 1] = 0x34
        packet[tcp + 2] = (dstPort ushr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50; packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + 20, payload.size)
        return packet
    }
}
