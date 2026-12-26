package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import com.aistudio.netgate.service.AdBlockFilterEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase82SniIntegrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AdBlockDiagnosticsHub.clear()
        TlsSniInspector.clearFlowStates()
    }

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `exact app-specific block applies only to exact attribution`() {
        val snapshot = snapshotFor(appBlockRule("com.example.app"))
        val packet = tlsPacket("app-block.example.test")

        val exact = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot, appPackage = "com.example.app")
        val global = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
        val other = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot, appPackage = "com.other.app")

        assertEquals(TlsSniInspectionStatus.BLOCKED, exact.status)
        assertEquals(AdBlockReason.CUSTOM_RULE, exact.blockReason)
        assertEquals(TlsSniInspectionStatus.ALLOWED, global.status)
        assertEquals(TlsSniInspectionStatus.ALLOWED, other.status)
    }

    @Test
    fun `exact app-specific allow overrides global block`() {
        val rules = listOf(
            globalBlockRule("override.example.test"),
            appAllowRule("com.example.app", "override.example.test")
        )
        val snapshot = snapshotFor(rules)
        val packet = tlsPacket("override.example.test")

        val exact = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot, appPackage = "com.example.app")
        val global = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)

        assertEquals(TlsSniInspectionStatus.ALLOWED, exact.status)
        assertEquals(TlsSniInspectionStatus.BLOCKED, global.status)
    }

    @Test
    fun `uncertain attribution uses global rules only`() {
        val snapshot = snapshotFor(appBlockRule("com.example.app"))
        val packet = tlsPacket("app-block.example.test")

        listOf(null, "com.shared.app").forEach { appPackage ->
            val result = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot, appPackage = appPackage)
            assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        }
    }

    @Test
    fun `essential passthrough remains allowed`() {
        val snapshot = snapshotFor(emptyList())
        val packet = tlsPacket("connectivitycheck.gstatic.com")
        val result = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
    }

    @Test
    fun `unsupported and incomplete traffic fails open`() {
        val packet = tlsPacket("blocked.example.test").copyOf(20)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example.test"))
        assertTrue("actual=${result.status}", result.status == TlsSniInspectionStatus.INCOMPLETE || result.status == TlsSniInspectionStatus.NOT_TLS || result.status == TlsSniInspectionStatus.UNSUPPORTED)
    }

    @Test
    fun `no sni fails open`() {
        val packet = tlsPacket("blocked.example.test", includeSni = false)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example.test"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, result.status)
    }

    @Test
    fun `fragmented ipv4 packet is unsupported`() {
        val packet = tlsPacket("blocked.example.test")
        packet[6] = (packet[6].toInt() or 0x20).toByte()
        packet[7] = 0x08
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example.test"))
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `sni diagnostics are recorded independently of streaming`() {
        com.aistudio.netgate.service.StreamingDiagnostics.enabled = false
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "sni.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED,
                blockReason = AdBlockReason.ADS,
                provenance = AdBlockProvenance(source = AdRuleSource.FILTER_LIST, matchedRuleDomain = "sni.example.test"),
                filterListName = "EasyList",
                tlsSniStatus = TlsSniInspectionStatus.BLOCKED
            )
        )
        assertEquals(1, AdBlockDiagnosticsHub.snapshot().count { it.origin == AdBlockDiagnosticOrigin.TLS_SNI })
    }

    @Test
    fun `flow deduplication prevents repeated diagnostic emission`() {
        TlsSniInspector.clearFlowStates()
        val packet = tlsPacket("dedup.example.test")
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("dedup.example.test"))
        val key = TlsSniInspector.flowKey(packet, packet.size)!!
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, inspection))
        assertFalse(TlsSniInspector.tryEmitSniDiagnostic(key, inspection))
    }

    private fun snapshotFor(rules: List<AdCustomRuleEntity>): com.aistudio.netgate.service.AdBlockMatcherSnapshot {
        return AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = rules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )
    }

    private fun globalBlockRule(domain: String): AdCustomRuleEntity {
        val validated = com.aistudio.netgate.data.local.AdCustomRuleValidator.validate("BLOCK", domain, null, "BALANCED").getOrThrow()
        return validated
    }

    private fun appBlockRule(appPackage: String): List<AdCustomRuleEntity> {
        val validated = com.aistudio.netgate.data.local.AdCustomRuleValidator.validate("BLOCK", "app-block.example.test", null, "BALANCED").getOrThrow()
        return listOf(validated.copy(appPackage = appPackage, id = "app-block-rule"))
    }

    private fun appAllowRule(appPackage: String, domain: String): AdCustomRuleEntity {
        val validated = com.aistudio.netgate.data.local.AdCustomRuleValidator.validate("ALLOW", domain, null, "BALANCED").getOrThrow()
        return validated.copy(appPackage = appPackage, id = "app-allow-rule")
    }

    private fun tlsPacket(host: String, includeSni: Boolean = true): ByteArray {
        val hello = buildClientHello(host, includeSni)
        return buildIpv4TcpPacket(hello, 443)
    }

    private fun buildClientHello(host: String, includeSni: Boolean = true): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val extensions = ByteArrayOutputStream().apply {
            if (includeSni) {
                val sniEntryLen = 1 + 2 + hostBytes.size
                val sniExtData = ByteArrayOutputStream().apply {
                    write((sniEntryLen shr 8) and 0xFF)
                    write(sniEntryLen and 0xFF)
                    write(0x00)
                    write((hostBytes.size shr 8) and 0xFF)
                    write(hostBytes.size and 0xFF)
                    write(hostBytes)
                }.toByteArray()
                write(0x00); write(0x00)
                write((sniExtData.size shr 8) and 0xFF)
                write(sniExtData.size and 0xFF)
                write(sniExtData)
            } else {
                write(0x00); write(0x00); write(0x00); write(0x00)
            }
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
        packet[2] = (total ushr 8).toByte(); packet[3] = total.toByte()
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
