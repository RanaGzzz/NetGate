package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.model.AdBlockReason
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Focused coverage for the direct TLS SNI essential-passthrough policy flag.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SniEssentialPassthroughTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `essential passthrough enabled overrides an ad rule on direct SNI`() {
        val snapshot = snapshotFor(
            listOf(customRule("BLOCK", "connectivitycheck.gstatic.com", id = "essential-block"))
        )
        val packet = tlsPacket("connectivitycheck.gstatic.com")

        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = true
        )

        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals("Essential passthrough", result.allowReason)
    }

    @Test
    fun `essential passthrough disabled blocks an essential domain on direct SNI`() {
        val snapshot = snapshotFor(
            listOf(customRule("BLOCK", "connectivitycheck.gstatic.com", id = "essential-block"))
        )
        val packet = tlsPacket("connectivitycheck.gstatic.com")

        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = false
        )

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdBlockReason.CUSTOM_RULE, result.blockReason)
    }

    @Test
    fun `essential passthrough enabled overrides legacy blocked domains`() {
        val result = TlsSniInspector.matchHost(
            "accounts.google.com",
            blockedDomains = setOf("accounts.google.com", "google.com"),
            isEssentialPassthroughEnabled = true
        )
        assertFalse(result.isBlocked)
        assertEquals("Essential passthrough", result.allowReason)
    }

    @Test
    fun `essential passthrough disabled respects legacy blocked domains`() {
        val result = TlsSniInspector.matchHost(
            "accounts.google.com",
            blockedDomains = setOf("accounts.google.com"),
            isEssentialPassthroughEnabled = false
        )
        assertTrue(result.isBlocked)
        assertEquals("Direct TLS SNI Rule", result.filterListTitle)
    }

    @Test
    fun `enabled essential passthrough does not change non-essential blocking`() {
        val snapshot = snapshotFor(
            listOf(customRule("BLOCK", "blocked.example.test", id = "blocked-rule"))
        )
        val packet = tlsPacket("blocked.example.test")

        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = true
        )

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdBlockReason.CUSTOM_RULE, result.blockReason)
    }

    @Test
    fun `matchHost default keeps essential passthrough enabled`() {
        val result = TlsSniInspector.matchHost(
            "accounts.google.com",
            blockedDomains = setOf("accounts.google.com")
        )
        assertFalse(result.isBlocked)
        assertEquals("Essential passthrough", result.allowReason)
    }

    private fun snapshotFor(rules: List<AdCustomRuleEntity>): AdBlockMatcherSnapshot =
        AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = rules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

    private fun customRule(type: String, domain: String, id: String): AdCustomRuleEntity {
        val validated = AdCustomRuleValidator.validate(
            ruleType = type,
            domainRaw = domain,
            profileId = "BALANCED"
        ).getOrThrow()
        return validated.copy(id = id)
    }

    private fun tlsPacket(host: String): ByteArray = buildIpv4TcpPacket(buildClientHello(host), 443)

    private fun buildClientHello(host: String): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val sniEntryLen = 1 + 2 + hostBytes.size
        val sniExtData = ByteArrayOutputStream().apply {
            write((sniEntryLen shr 8) and 0xFF)
            write(sniEntryLen and 0xFF)
            write(0x00)
            write((hostBytes.size shr 8) and 0xFF)
            write(hostBytes.size and 0xFF)
            write(hostBytes)
        }.toByteArray()
        val extensions = ByteArrayOutputStream().apply {
            write(0x00); write(0x00)
            write((sniExtData.size shr 8) and 0xFF)
            write(sniExtData.size and 0xFF)
            write(sniExtData)
        }.toByteArray()
        val body = ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            write((extensions.size shr 8) and 0xFF)
            write(extensions.size and 0xFF)
            write(extensions)
        }.toByteArray()
        val handshake = ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(0x16); write(0x03); write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 20
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte()
        packet[3] = total.toByte()
        packet[6] = 0x40; packet[8] = 64; packet[9] = 6
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        val tcp = ipHeaderLen
        packet[tcp] = 0x12; packet[tcp + 1] = 0x34
        packet[tcp + 2] = (dstPort ushr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50; packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }
}
