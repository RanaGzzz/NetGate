package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.TlsSniFlowKey
import com.aistudio.netgate.service.TlsSniInspection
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
class Phase83TargetedAcceptanceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearState() {
        AdBlockDiagnosticsHub.clear()
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `parent exception does not override blocked child`() {
        val result = TlsSniInspector.matchHost(
            "ads.example.test",
            blockedDomains = setOf("ads.example.test"),
            exceptionDomains = setOf("example.test")
        )
        assertTrue(result.isBlocked)
    }

    @Test
    fun `child exception overrides parent block`() {
        val result = TlsSniInspector.matchHost(
            "ads.example.test",
            blockedDomains = setOf("example.test"),
            exceptionDomains = setOf("ads.example.test")
        )
        assertFalse(result.isBlocked)
    }

    @Test
    fun `global custom allow overrides global block`() {
        val snapshot = snapshotFor(listOf(globalBlockRule("allow-block.example.test"), globalAllowRule("allow-block.example.test")))
        assertFalse(TlsSniInspector.isBlockedHost("allow-block.example.test", snapshot = snapshot))
    }

    @Test
    fun `custom block is enforced through an sni decision`() {
        val snapshot = snapshotFor(listOf(globalBlockRule("custom-block.example.test")))
        val result = TlsSniInspector.inspectPacket(tlsPacket("custom-block.example.test"), tlsPacket("custom-block.example.test").size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdRuleSource.CUSTOM_RULE, result.provenance.source)
        assertEquals("custom-block.example.test", result.provenance.matchedRuleDomain)
        assertEquals("Custom AdBlock Rule", result.filterListName)
    }

    @Test
    fun `core block preserves provenance through an sni decision`() {
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            domainBudget = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size
        )
        val result = TlsSniInspector.inspectPacket(tlsPacket("ads.google.com"), tlsPacket("ads.google.com").size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdRuleSource.BUILTIN_CORE, result.provenance.source)
        assertEquals("ads.google.com", result.provenance.matchedRuleDomain)
        assertEquals("NetGate Core Ad Shield", result.filterListName)
    }

    @Test
    fun `missing sni remains fail open`() {
        val packet = tlsPacket("ads.example.test", includeSni = false)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, result.status)
    }

    @Test
    fun `shared infrastructure host remains unblocked`() {
        val result = TlsSniInspector.matchHost("d111111abcdef8.cloudfront.net", blockedDomains = setOf("ads.example.test"))
        assertFalse(result.isBlocked)
    }

    @Test
    fun `meaningful later outcome is not suppressed`() {
        TlsSniInspector.clearFlowStates()
        val first = TlsSniInspection("first.example.test", TlsSniInspectionStatus.BLOCKED)
        val second = TlsSniInspection("second.example.test", TlsSniInspectionStatus.BLOCKED)
        val key = TlsSniFlowKey("10.0.0.1", "93.184.216.34", 44300, 443)
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, first))
        assertTrue(TlsSniInspector.tryEmitDiagnostic(key, second))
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

    private fun globalBlockRule(domain: String): AdCustomRuleEntity {
        return AdCustomRuleValidator.validate("BLOCK", domain, null, "BALANCED").getOrThrow()
    }

    private fun globalAllowRule(domain: String): AdCustomRuleEntity {
        return AdCustomRuleValidator.validate("ALLOW", domain, null, "BALANCED").getOrThrow()
    }

    private fun tlsPacket(host: String, includeSni: Boolean = true): ByteArray {
        val hello = buildClientHello(host, includeSni)
        return buildIpv4TcpPacket(hello, 443)
    }

    private fun buildClientHello(host: String, includeSni: Boolean = true): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val sniExtData = if (includeSni) {
            val sniEntryLen = 1 + 2 + hostBytes.size
            java.io.ByteArrayOutputStream().apply {
                write((sniEntryLen shr 8) and 0xFF)
                write(sniEntryLen and 0xFF)
                write(0x00)
                write((hostBytes.size shr 8) and 0xFF)
                write(hostBytes.size and 0xFF)
                write(hostBytes)
            }.toByteArray()
        } else {
            ByteArray(0)
        }
        val extensions = if (includeSni) {
            java.io.ByteArrayOutputStream().apply {
                write(0x00); write(0x00)
                write((sniExtData.size shr 8) and 0xFF)
                write(sniExtData.size and 0xFF)
                write(sniExtData)
            }.toByteArray()
        } else {
            ByteArray(0)
        }
        val body = java.io.ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            if (includeSni) {
                write((extensions.size shr 8) and 0xFF)
                write(extensions.size and 0xFF)
                write(extensions)
            } else {
                write(0x00); write(0x00)
            }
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
        packet[ip + 12] = 0x50.toByte(); packet[ip + 13] = 0x02.toByte()
        System.arraycopy(payload, 0, packet, ip + 20, payload.size)
        return packet
    }
}
