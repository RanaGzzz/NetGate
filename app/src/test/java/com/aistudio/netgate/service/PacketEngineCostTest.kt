package com.aistudio.netgate.service

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Cost measurement for the per-packet work of the TUN read loops, plus a regression guard.
 *
 * There is no device in this environment, so throughput on a real tunnel cannot be measured here.
 * What *can* be measured on the JVM is the per-packet work the loops do for every single packet,
 * which is what the optimization changed: the old path built a [ParsedIpPacket] (two address copies,
 * two `InetAddress` objects, two formatted strings) even when it only needed `protocol` + `dstPort`.
 *
 * The numbers are printed so a run leaves a record of them; the assertions only cover the part that
 * must hold on any machine — the hot path must allocate nothing at all.
 */
class PacketEngineCostTest {

    private val allocationBean: ThreadMXBean? =
        (ManagementFactory.getThreadMXBean() as? ThreadMXBean)

    private fun allocatedBytes(): Long =
        allocationBean?.getCurrentThreadAllocatedBytes() ?: -1L

    @Test
    fun `hot path header parse allocates nothing per packet`() {
        assumeTrue("Allocation counters unavailable on this VM", allocationBean != null)
        val packets = listOf(
            buildIpv4TcpPacket(),
            buildIpv4UdpPacket(dstPort = 53),
            buildIpv6UdpPacket()
        )
        val header = IpHeaderView()

        // Warm up both paths so class loading and JIT do not land inside the measured window.
        repeat(WARMUP_ITERATIONS) { index ->
            val packet = packets[index % packets.size]
            TunPacketInspector.parseIpHeader(packet, packet.size, header)
            TunPacketInspector.parseIpPacket(packet, packet.size)
        }

        var sink = 0
        var before = allocatedBytes()
        repeat(MEASURED_ITERATIONS) { index ->
            val packet = packets[index % packets.size]
            if (TunPacketInspector.parseIpHeader(packet, packet.size, header)) {
                sink += PerAppFirewallEngine.classifySinkholePacket(header.protocol, header.dstPort).ordinal
            }
        }
        val headerBytes = allocatedBytes() - before
        assertTrue(sink >= 0)

        before = allocatedBytes()
        repeat(MEASURED_ITERATIONS) { index ->
            val packet = packets[index % packets.size]
            val parsed = TunPacketInspector.parseIpPacket(packet, packet.size)
            if (parsed != null) {
                sink += PerAppFirewallEngine.classifySinkholePacket(parsed).ordinal
            }
        }
        val valueObjectBytes = allocatedBytes() - before
        assertTrue(sink >= 0)

        val headerPerPacket = headerBytes.toDouble() / MEASURED_ITERATIONS
        val valueObjectPerPacket = valueObjectBytes.toDouble() / MEASURED_ITERATIONS
        println(
            "packet-header cost: fast-path=%.1f B/packet, value-object=%.1f B/packet over %d packets"
                .format(headerPerPacket, valueObjectPerPacket, MEASURED_ITERATIONS)
        )

        // A fixed ~KB of measurement noise is possible; anything per-packet would be hundreds of bytes.
        assertEquals("the reused header view must not allocate per packet", 0.0, headerPerPacket, 0.05)
        assertTrue(
            "the replaced path really did allocate per packet (measured $valueObjectPerPacket B)",
            valueObjectPerPacket > 100.0
        )
    }

    @Test
    fun `header parse throughput`() {
        val packet = buildIpv4TcpPacket()
        val header = IpHeaderView()
        repeat(WARMUP_ITERATIONS) {
            TunPacketInspector.parseIpHeader(packet, packet.size, header)
            TunPacketInspector.parseIpPacket(packet, packet.size)
        }

        fun measure(block: (ByteArray) -> Unit): Long {
            val startedAt = System.nanoTime()
            repeat(MEASURED_ITERATIONS) { block(packet) }
            return System.nanoTime() - startedAt
        }

        val headerNanos = measure { TunPacketInspector.parseIpHeader(it, it.size, header) }
        val valueNanos = measure { TunPacketInspector.parseIpPacket(it, it.size) }
        val headerNs = headerNanos.toDouble() / MEASURED_ITERATIONS
        val valueNs = valueNanos.toDouble() / MEASURED_ITERATIONS
        println(
            "packet-header throughput: fast-path=%.1f ns/packet (%.1f Mpps), value-object=%.1f ns/packet (%.1f Mpps), speedup=%.1fx"
                .format(headerNs, 1_000.0 / headerNs, valueNs, 1_000.0 / valueNs, valueNs / headerNs)
        )
        assertTrue("header parse must complete", headerNanos > 0L)
    }

    private fun buildIpv4TcpPacket(): ByteArray {
        val size = 40
        val packet = ByteArray(size)
        packet[0] = 0x45
        packet[2] = (size ushr 8).toByte()
        packet[3] = size.toByte()
        packet[8] = 64
        packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        packet[12] = 10; packet[13] = 1; packet[14] = 10; packet[15] = 1
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34
        packet[20] = 0xAC.toByte(); packet[21] = 0x44
        packet[22] = 0x01; packet[23] = 0xBB.toByte()
        packet[32] = 0x50
        packet[33] = 0x18
        return packet
    }

    private fun buildIpv4UdpPacket(dstPort: Int): ByteArray {
        val size = 28
        val packet = ByteArray(size)
        packet[0] = 0x45
        packet[2] = 0
        packet[3] = size.toByte()
        packet[8] = 64
        packet[9] = TunPacketInspector.IPPROTO_UDP.toByte()
        packet[12] = 10; packet[13] = 1; packet[14] = 10; packet[15] = 1
        packet[16] = 1; packet[17] = 1; packet[18] = 1; packet[19] = 1
        packet[20] = 0xC0.toByte(); packet[21] = 0x0A.toByte()
        packet[22] = (dstPort ushr 8).toByte()
        packet[23] = dstPort.toByte()
        packet[25] = 8
        return packet
    }

    private fun buildIpv6UdpPacket(): ByteArray {
        val size = 68
        val packet = ByteArray(size)
        packet[0] = 0x60
        packet[4] = 0
        packet[5] = 28
        packet[6] = TunPacketInspector.IPPROTO_UDP.toByte()
        packet[7] = 64
        packet[8] = 0xFD.toByte(); packet[23] = 1
        packet[24] = 0x20; packet[25] = 0x01; packet[39] = 0x88.toByte()
        packet[40] = 0x12; packet[41] = 0x34
        packet[42] = 0x01; packet[43] = 0xBB.toByte()
        packet[45] = 28
        return packet
    }

    private companion object {
        const val WARMUP_ITERATIONS = 50_000
        const val MEASURED_ITERATIONS = 500_000
    }
}
