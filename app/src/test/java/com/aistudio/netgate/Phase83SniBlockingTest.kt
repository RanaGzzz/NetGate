package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Phase83SniBlockingTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearDiagnostics() {
        AdBlockDiagnosticsHub.clear()
    }

    @Test
    fun `exact sni hostname match blocks`() {
        val result = TlsSniInspector.matchHost("ads.example.test", blockedDomains = setOf("ads.example.test"))
        assertTrue(result.isBlocked)
        assertEquals("ads.example.test", result.matchedRuleDomain)
    }

    @Test
    fun `subdomain sni match blocks`() {
        val result = TlsSniInspector.matchHost("tracker.ads.example.test", blockedDomains = setOf("ads.example.test"))
        assertTrue(result.isBlocked)
    }

    @Test
    fun `shared cdn host is not blocked`() {
        val result = TlsSniInspector.matchHost("d111111abcdef8.cloudfront.net", blockedDomains = setOf("ads.example.test"))
        assertFalse(result.isBlocked)
    }

    @Test
    fun `filter exception allows blocked sni host`() {
        val result = TlsSniInspector.matchHost("ads.example.test", blockedDomains = setOf("ads.example.test"), exceptionDomains = setOf("ads.example.test"))
        assertFalse(result.isBlocked)
    }

    @Test
    fun `essential service passthrough allows`() {
        val snapshot = snapshotFor(emptyList())
        val result = TlsSniInspector.matchHost("connectivitycheck.gstatic.com", snapshot = snapshot)
        assertFalse(result.isBlocked)
    }

    @Test
    fun `app-specific block applies only with exact attribution`() {
        val rules = appBlockRule("com.example.app")
        val snapshot = snapshotFor(rules)
        assertTrue(TlsSniInspector.isBlockedHost("app-block.example.test", snapshot = snapshot, appPackage = "com.example.app"))
        assertFalse(TlsSniInspector.isBlockedHost("app-block.example.test", snapshot = snapshot, appPackage = "com.other.app"))
        assertFalse(TlsSniInspector.isBlockedHost("app-block.example.test", snapshot = snapshot, appPackage = null))
    }

    @Test
    fun `uncertain attribution uses global rules only`() {
        val rules = appBlockRule("com.example.app")
        val snapshot = snapshotFor(rules)
        assertFalse(TlsSniInspector.isBlockedHost("app-block.example.test", snapshot = snapshot, appPackage = null))
    }

    @Test
    fun `dns-independent sni matching blocks`() {
        val result = TlsSniInspector.inspectPacket(tlsPacket("ads.example.test"), tlsPacket("ads.example.test").size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
    }

    @Test
    fun `unsupported traffic fails open`() {
        val packet = tlsPacket("ads.example.test").copyOf(20)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertTrue(result.status == TlsSniInspectionStatus.INCOMPLETE || result.status == TlsSniInspectionStatus.UNSUPPORTED || result.status == TlsSniInspectionStatus.NOT_TLS)
    }

    @Test
    fun `duplicate flow diagnostic is suppressed`() {
        TlsSniInspector.clearFlowStates()
        val packet = tlsPacket("dedup.example.test")
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("dedup.example.test"))
        val key = TlsSniInspector.flowKey(packet, packet.size)!!
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, inspection))
        assertFalse(TlsSniInspector.tryEmitDiagnostic(key, inspection))
    }

    @Test
    fun `sni diagnostic preserves provenance`() {
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "ads.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED,
                blockReason = AdBlockReason.ADS,
                provenance = AdBlockProvenance(source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST, matchedRuleDomain = "ads.example.test"),
                filterListName = "NetGate Core Ad Shield",
                tlsSniStatus = TlsSniInspectionStatus.BLOCKED
            )
        )
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals("ads.example.test", event.provenance.matchedRuleDomain)
    }

    private fun snapshotFor(rules: List<AdCustomRuleEntity>): AdBlockMatcherSnapshot {
        return AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = rules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )
    }

    private fun appBlockRule(appPackage: String): List<AdCustomRuleEntity> {
        val validated = AdCustomRuleValidator.validate("BLOCK", "app-block.example.test", null, "BALANCED").getOrThrow()
        return listOf(validated.copy(appPackage = appPackage, id = "app-block-rule"))
    }

    private fun tlsPacket(host: String): ByteArray {
        val hello = buildClientHello(host)
        return buildIpv4TcpPacket(hello, 443)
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

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val total = 20 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
      
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 6.toByte()
        packet[12] = 10.toByte(); packet[13] = 0.toByte(); packet[14] = 0.toByte(); packet[15] = 1.toByte()
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val ip = 20
        packet[ip] = 10.toByte(); packet[ip + 1] = 0.toByte()
        packet[ip + 2] = (40000 shr 8).toByte(); packet[ip + 3] = 40000.toByte()
        packet[ip + 4] = (dstPort shr 8).toByte(); packet[ip + 5] = dstPort.toByte()
        packet[ip + 12] = 0x50; packet[ip + 13] = 0x02
        System.arraycopy(payload, 0, packet, ip + 20, payload.size)
        return packet
    }
}
