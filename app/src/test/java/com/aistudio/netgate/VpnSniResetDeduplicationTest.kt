package com.aistudio.netgate

import android.os.ParcelFileDescriptor
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.TlsSniInspector
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VpnSniResetDeduplicationTest {

    @After
    fun tearDown() {
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `drainPackets silently skips follow up ack of confirmed blocked flow`() {
        val result = runPath("drainPackets", listOf(packet(40000), ackPacket(40000)))
        assertEquals(1, result.resets)
        assertEquals(1, result.appFirewallRecords)
    }

    @Test
    fun `runDnsProxyLoop silently skips follow up ack of confirmed blocked flow`() {
        val result = runPath("runDnsProxyLoop", listOf(packet(40000), ackPacket(40000)))
        assertEquals(1, result.resets)
        assertEquals(1, result.appFirewallRecords)
    }

    @Test
    fun `confirmed blocked flow helper expires and keeps other flows separate`() {
        val blockedPacket = packet(40000)
        val key = TlsSniInspector.flowKey(blockedPacket, blockedPacket.size)!!
        val blocked = TlsSniInspector.inspectPacket(
            blockedPacket,
            blockedPacket.size,
            blockedDomains = setOf("blocked.example.test")
        )
        assertEquals(com.aistudio.netgate.service.TlsSniInspectionStatus.BLOCKED, blocked.status)
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, blocked, nowMillis = 1_000L))
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = 1_000L))

        // A non-ClientHello packet of the same flow keeps the confirmation.
        val ack = ackPacket(40000)
        val notTls = TlsSniInspector.inspectPacket(
            ack,
            ack.size,
            blockedDomains = setOf("blocked.example.test")
        )
        assertEquals(com.aistudio.netgate.service.TlsSniInspectionStatus.NOT_TLS, notTls.status)
        TlsSniInspector.tryEmitSniDiagnostic(key, notTls, nowMillis = 1_100L)
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = 1_100L))

        // A different flow is never suppressed.
        val otherPacket = packet(40001)
        val otherKey = TlsSniInspector.flowKey(otherPacket, otherPacket.size)!!
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(otherKey, nowMillis = 1_100L))

        // The active blocked flow is refreshed by lookups, then expires after inactivity.
        val nearExpiry = 1_100L + TlsSniInspector.FLOW_EXPIRY_MILLIS
        assertTrue(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = nearExpiry))
        assertFalse(TlsSniInspector.isConfirmedBlockedFlow(key, nowMillis = nearExpiry + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1L))
    }

    @Test
    fun `drainPackets emits one reset for repeated blocked SNI flow`() {
        val result = runPath("drainPackets", listOf(packet(40000), packet(40000)))
        assertEquals(1, result.resets)
    }

    @Test
    fun `drainPackets emits resets for distinct blocked SNI flows`() {
        val result = runPath("drainPackets", listOf(packet(40000), packet(40001)))
        assertEquals(2, result.resets)
    }

    @Test
    fun `runDnsProxyLoop emits one reset for repeated blocked SNI flow`() {
        val result = runPath("runDnsProxyLoop", listOf(packet(40000), packet(40000)))
        assertEquals(1, result.resets)
    }

    @Test
    fun `runDnsProxyLoop emits resets for distinct blocked SNI flows`() {
        val result = runPath("runDnsProxyLoop", listOf(packet(40000), packet(40001)))
        assertEquals(2, result.resets)
    }

    private data class PathResult(val resets: Int, val appFirewallRecords: Int)

    private fun runPath(methodName: String, packets: List<ByteArray>): PathResult {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        // onCreate starts a rule/preferences observer that rewrites latestIsAdBlockerEnabled from
        // persisted preferences. Keep the stored preference enabled so that observer and the
        // explicit field setup below agree, regardless of how the coroutines are scheduled.
        runBlocking { FirewallPreferences(context).setAdBlockerEnabled(true) }
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val enabledField = NetGateVpnService::class.java.getDeclaredField("latestIsAdBlockerEnabled")
        enabledField.isAccessible = true
        enabledField.setBoolean(service, true)

        val rule = AdCustomRuleValidator.validate("BLOCK", "blocked.example.test", null, "BALANCED").getOrThrow()
        // Another component can hold the matcher build lock (for example a warm-up build from an
        // earlier test). buildMatcherSnapshot() then returns the previous snapshot without our
        // custom rule; both packets would fall through to the generic DoH reset path. Install the
        // snapshot first, then hold the build lock while the packets run so no concurrent build
        // can replace it with a ruleset that does not block the test host.
        var lockHeld = false
        while (!lockHeld) {
            AdBlockFilterEngine.buildMatcherSnapshot(
                context = context,
                enabledLists = emptyList(),
                customRules = listOf(rule),
                activeProfileId = "BALANCED",
                domainBudget = 10_000
            )
            AdBlockFilterEngine.buildLock.lock()
            val active = AdBlockFilterEngine.currentMatcherSnapshot()
            if (active?.matchBlockedRule("blocked.example.test")?.isBlocked == true) {
                lockHeld = true
            } else {
                AdBlockFilterEngine.buildLock.unlock()
            }
        }
        try {
            TlsSniInspector.clearFlowStates()

            val method = if (methodName == "drainPackets") {
                NetGateVpnService::class.java.getDeclaredMethod(methodName, ParcelFileDescriptor::class.java, List::class.java)
            } else {
                NetGateVpnService::class.java.getDeclaredMethod(methodName, ParcelFileDescriptor::class.java)
            }
            method.isAccessible = true

            AdBlockDiagnosticsHub.clear()
            val throttleField = NetGateVpnService::class.java.getDeclaredField("packetLogThrottleMap")
            throttleField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val throttleMap = throttleField.get(service) as MutableMap<String, Long>

            var totalResets = 0
            packets.forEach { pkt ->
                // Clear throttling so record suppression is tested by flow state, not by the throttle window.
                synchronized(throttleMap) { throttleMap.clear() }
                val tempFile = java.io.File.createTempFile("vpn-sni", ".bin")
                tempFile.writeBytes(pkt)
                val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_WRITE)
                val thread = Thread {
                    runCatching {
                        if (methodName == "drainPackets") method.invoke(service, pfd, emptyList<String>()) else method.invoke(service, pfd)
                    }
                }
                thread.start()
                thread.join(30000)
                runCatching { pfd.close() }
                val outBytes = tempFile.readBytes()
                totalResets += countResets(outBytes)
                tempFile.delete()
            }

            val appFirewallRecords = AdBlockDiagnosticsHub.snapshot().count {
                it.filterListName == "App Firewall" &&
                    (it.domain == "blocked.example.test" || it.domain == "93.184.216.34")
            }
            return PathResult(totalResets, appFirewallRecords)
        } finally {
            AdBlockFilterEngine.buildLock.unlock()
        }
    }

    private fun packet(srcPort: Int): ByteArray {
        val host = "blocked.example.test"
        val hello = buildClientHello(host)
        return buildIpv4TcpPacket(hello, 443, srcPort)
    }

    private fun ackPacket(srcPort: Int): ByteArray {
        return buildIpv4TcpPacket(ByteArray(0), 443, srcPort, flags = 0x10)
    }

    private fun countResets(output: ByteArray): Int {
        var count = 0
        var i = 0
        while (i <= output.size - 40) {
            if (output[i] == 0x45.toByte() && output[i + 3].toInt() and 0xFF == 40) {
                val flags = output[i + 33].toInt() and 0xFF
                if ((flags and 0x04) != 0) {
                    count++
                    i += 40
                    continue
                }
            }
            i++
        }
        return count
    }

    private fun buildClientHello(host: String): ByteArray {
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

    private fun buildIpv4TcpPacket(
        payload: ByteArray,
        dstPort: Int,
        srcPort: Int,
        flags: Int = 0x02
    ): ByteArray {
        val total = 20 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 6.toByte()
        packet[12] = 10.toByte(); packet[13] = 0.toByte(); packet[14] = 0.toByte(); packet[15] = 1.toByte()
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val ip = 20
        packet[ip] = (srcPort shr 8).toByte(); packet[ip + 1] = srcPort.toByte()
        packet[ip + 2] = (dstPort shr 8).toByte(); packet[ip + 3] = dstPort.toByte()
        packet[ip + 12] = 0x50.toByte(); packet[ip + 13] = flags.toByte()
        System.arraycopy(payload, 0, packet, ip + 20, payload.size)
        return packet
    }
}
