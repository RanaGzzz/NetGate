package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.DnsPacketFilter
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
class Phase84CompatibilityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearState() {
        AdBlockDiagnosticsHub.clear()
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `youtube playback host is compatible`() {
        assertFalse(TlsSniInspector.isBlockedHost("www.youtube.com"))
        assertFalse(TlsSniInspector.isBlockedHost("m.youtube.com"))
    }

    @Test
    fun `youtube thumbnail host is compatible`() {
        assertFalse(TlsSniInspector.isBlockedHost("i.ytimg.com"))
        assertFalse(TlsSniInspector.isBlockedHost("i9.ytimg.com"))
    }

    @Test
    fun `youtube api host is compatible`() {
        assertFalse(TlsSniInspector.isBlockedHost("youtubei.googleapis.com"))
        assertFalse(TlsSniInspector.isBlockedHost("www.googleapis.com"))
    }

    @Test
    fun `youtube authentication host is compatible`() {
        assertFalse(TlsSniInspector.isBlockedHost("accounts.google.com"))
        assertFalse(TlsSniInspector.isBlockedHost("oauth2.googleapis.com"))
    }

    @Test
    fun `google essential services pass through`() {
        val snapshot = coreSnapshot()
        assertFalse(TlsSniInspector.isBlockedHost("accounts.google.com", snapshot = snapshot))
        assertFalse(TlsSniInspector.isBlockedHost("play.googleapis.com", snapshot = snapshot))
        assertFalse(TlsSniInspector.isBlockedHost("fcm.googleapis.com", snapshot = snapshot))
        assertFalse(TlsSniInspector.isBlockedHost("mtalk.google.com", snapshot = snapshot))
        assertFalse(TlsSniInspector.isBlockedHost("connectivitycheck.gstatic.com", snapshot = snapshot))
    }

    @Test
    fun `essential passthrough records an allow reason`() {
        val snapshot = coreSnapshot()
        val result = TlsSniInspector.matchHost("accounts.google.com", snapshot = snapshot)
        assertFalse(result.isBlocked)
        assertEquals("Essential passthrough", result.allowReason)
    }

    @Test
    fun `dedicated ad tracker host is blocked`() {
        val snapshot = coreSnapshot()
        assertTrue(TlsSniInspector.isBlockedHost("ads.google.com", snapshot = snapshot))
        assertTrue(TlsSniInspector.isBlockedHost("pagead2.googlesyndication.com", snapshot = snapshot))
    }

    @Test
    fun `shared cloudfront host is not blocked`() {
        assertFalse(TlsSniInspector.isBlockedHost("d111111abcdef8.cloudfront.net", blockedDomains = setOf("ads.example.test")))
    }

    @Test
    fun `shared google infrastructure host is not broadly blocked`() {
        assertFalse(TlsSniInspector.isBlockedHost("www.google.com", blockedDomains = setOf("ads.example.test")))
        assertFalse(TlsSniInspector.isBlockedHost("www.gstatic.com", blockedDomains = setOf("ads.example.test")))
    }

    @Test
    fun `parent domain is not blocked by child block`() {
        assertFalse(TlsSniInspector.isBlockedHost("example.test", blockedDomains = setOf("ads.example.test")))
    }

    @Test
    fun `child host is blocked by parent block`() {
        assertTrue(TlsSniInspector.isBlockedHost("ads.example.test", blockedDomains = setOf("example.test")))
    }

    @Test
    fun `filter exception allows blocked sni host`() {
        assertFalse(
            TlsSniInspector.isBlockedHost(
                "ads.example.test",
                blockedDomains = setOf("ads.example.test"),
                exceptionDomains = setOf("ads.example.test")
            )
        )
    }

    @Test
    fun `custom allow overrides custom block`() {
        val snapshot = snapshotFor(listOf(globalBlockRule("allow-block.example.test"), globalAllowRule("allow-block.example.test")))
        assertFalse(TlsSniInspector.isBlockedHost("allow-block.example.test", snapshot = snapshot))
    }

    @Test
    fun `custom block is enforced through sni inspection`() {
        val snapshot = snapshotFor(listOf(globalBlockRule("custom-block.example.test")))
        val packet = tlsPacket("custom-block.example.test")
        val result = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdRuleSource.CUSTOM_RULE, result.provenance.source)
    }

    @Test
    fun `essential service overrides ad list`() {
        val snapshot = coreSnapshot()
        assertFalse(TlsSniInspector.isBlockedHost("accounts.google.com", snapshot = snapshot))
    }

    @Test
    fun `exact app attribution applies app rule`() {
        val snapshot = snapshotFor(listOf(appBlockRule("com.example.app")))
        assertTrue(TlsSniInspector.isBlockedHost("app-block.example.test", snapshot = snapshot, appPackage = "com.example.app"))
    }

    @Test
    fun `uncertain app attribution does not apply app rule`() {
        val snapshot = snapshotFor(listOf(appBlockRule("com.example.app")))
        assertFalse(TlsSniInspector.isBlockedHost("app-block.example.test", snapshot = snapshot, appPackage = null))
        assertFalse(TlsSniInspector.isBlockedHost("app-block.example.test", snapshot = snapshot, appPackage = "com.other.app"))
    }

    @Test
    fun `missing sni fails open`() {
        val packet = tlsPacket("ads.example.test", includeSni = false)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, result.status)
    }

    @Test
    fun `ech-like clienthello without sni fails open`() {
        val packet = tlsPacketWithEch("ads.example.test")
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, result.status)
    }

    @Test
    fun `quic traffic fails open`() {
        val packet = udpPacket(byteArrayOf(0x16, 0x03, 0x01))
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `ipv4 fragment fails open`() {
        val packet = fragmentedPacket()
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `incomplete clienthello fails open`() {
        val packet = tlsPacket("ads.example.test").copyOf(20)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertTrue(
            result.status == TlsSniInspectionStatus.INCOMPLETE ||
                result.status == TlsSniInspectionStatus.UNSUPPORTED ||
                result.status == TlsSniInspectionStatus.NOT_TLS
        )
    }

    @Test
    fun `non tls packet does not create diagnostic event`() {
        val before = AdBlockDiagnosticsHub.snapshot().size
        val packet = udpPacket(byteArrayOf(0x00, 0x01, 0x02))
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
       

        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, result.status)
        assertEquals(before, AdBlockDiagnosticsHub.snapshot().size)
    }

    @Test
    fun `combined sni diagnostic then enforcement emits one blocked event and later outcomes record`() {
        val snapshot = coreSnapshot()
        val packet = tlsPacket("ads.google.com")
        val key = TlsSniInspector.flowKey(packet, packet.size)!!
        val blocked = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot, exceptionDomains = emptySet())
        assertEquals(TlsSniInspectionStatus.BLOCKED, blocked.status)

        fun process(inspection: TlsSniInspection) {
            val shouldRecordDiagnostic = TlsSniInspector.tryEmitSniDiagnostic(key, inspection)
            if (shouldRecordDiagnostic && inspection.status != TlsSniInspectionStatus.NOT_TLS) {
                AdBlockDiagnosticsHub.recordEvent(
                    AdBlockDiagnosticEvent(
                        id = 0L,
                        timestampMs = System.currentTimeMillis(),
                        origin = AdBlockDiagnosticOrigin.TLS_SNI,
                        domain = inspection.host.orEmpty(),
                        decision = if (inspection.status == TlsSniInspectionStatus.BLOCKED) {
                            AdBlockDiagnosticDecision.BLOCKED
                        } else {
                            AdBlockDiagnosticDecision.PASSTHROUGH
                        },
                        blockReason = inspection.blockReason,
                        provenance = inspection.provenance,
                        filterListName = inspection.filterListName,
                        tlsSniStatus = inspection.status
                    )
                )
            }
            if (inspection.status == TlsSniInspectionStatus.BLOCKED && !inspection.host.isNullOrBlank()) {
                TlsSniInspector.tryEmitDiagnostic(key, inspection)
            }
        }

        // Actual VPN sequence: SNI diagnostic, then enforcement, then a repeated packet.
        process(blocked)
        process(blocked)

        val blockedEvents = AdBlockDiagnosticsHub.snapshot().filter {
            it.origin == AdBlockDiagnosticOrigin.TLS_SNI &&
                it.decision == AdBlockDiagnosticDecision.BLOCKED &&
                it.domain == "ads.google.com"
        }
        assertEquals(1, blockedEvents.size)

        // A meaningful outcome change on the same flow must still be recorded.
        val allowedSameHost = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            exceptionDomains = setOf("ads.google.com")
        )
        assertEquals(TlsSniInspectionStatus.ALLOWED, allowedSameHost.status)
        assertTrue(TlsSniInspector.tryEmitSniDiagnostic(key, allowedSameHost))
        assertFalse(TlsSniInspector.tryEmitDiagnostic(key, allowedSameHost))
        process(allowedSameHost)

        // A meaningful hostname change on the same flow must still enforce and record.
        val otherPacket = tlsPacket("doubleclick.net")
        val otherBlocked = TlsSniInspector.inspectPacket(otherPacket, otherPacket.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.BLOCKED, otherBlocked.status)
        assertEquals(key, TlsSniInspector.flowKey(otherPacket, otherPacket.size))
        process(otherBlocked)
        assertFalse(TlsSniInspector.tryEmitDiagnostic(key, otherBlocked))
        val blockedAfterChange = AdBlockDiagnosticsHub.snapshot().filter {
            it.origin == AdBlockDiagnosticOrigin.TLS_SNI &&
                it.decision == AdBlockDiagnosticDecision.BLOCKED
        }
        assertEquals(2, blockedAfterChange.size)
        assertEquals(1, blockedEvents.size)
        assertEquals(1, blockedAfterChange.count { it.domain == "ads.google.com" })
    }

    @Test
    fun `legacy sni packet api keeps essential passthrough over legacy blocked domains`() {
        val packet = tlsPacket("accounts.google.com")
        listOf("accounts.google.com", "google.com").forEach { blockedDomain ->
            val result = DnsPacketFilter.inspectTlsSniPacket(
                packet,
                packet.size,
                blockedDomains = setOf(blockedDomain)
            )
            assertEquals("blockedDomain=$blockedDomain", TlsSniInspectionStatus.ALLOWED, result.status)
            assertEquals("Essential passthrough", result.allowReason)
        }
    }

    @Test
    fun `blocked sni inspection carries diagnostic metadata`() {
        val snapshot = coreSnapshot()
        val packet = tlsPacket("ads.google.com")
        val result = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdRuleSource.BUILTIN_CORE, result.provenance.source)
        assertEquals("ads.google.com", result.matchedRuleDomain)
        assertEquals("NetGate Core Ad Shield", result.filterListName)
    }

    private fun coreSnapshot(): AdBlockMatcherSnapshot {
        return AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            domainBudget = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size
        )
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

    private fun appBlockRule(appPackage: String): AdCustomRuleEntity {
        return AdCustomRuleValidator.validate("BLOCK", "app-block.example.test", appPackage, "BALANCED").getOrThrow()
    }

    private fun tlsPacket(host: String, includeSni: Boolean = true): ByteArray {
        val hello = buildClientHello(host, includeSni)
        return buildIpv4TcpPacket(hello, 443)
    }

    private fun tlsPacketWithEch(host: String): ByteArray {
        val hello = buildClientHelloWithEch(host)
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

    private fun buildClientHelloWithEch(host: String): ByteArray {
        val echExtData = byteArrayOf(0x00, 0x01, 0x02, 0x03)
        val extensionBytes = java.io.ByteArrayOutputStream().apply {
            write(0xfe); write(0x0d)
            write((echExtData.size shr 8) and 0xFF)
            write(echExtData.size and 0xFF)
            write(echExtData)
        }.toByteArray()
        val extensions = java.io.ByteArrayOutputStream().apply {
            write(extensionBytes)
        }.toByteArray()
        val extensionsBlock = java.io.ByteArrayOutputStream().apply {
            write((extensions.size shr 8) and 0xFF)
            write(extensions.size and 0xFF)
            write(extensions)
        }.toByteArray()
        val body = java.io.ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            write(extensionsBlock)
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

    private fun udpPacket(payload: ByteArray): ByteArray {
        val total = 20 + 8 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 17.toByte()
        packet[12] = 10.toByte(); packet[13] = 0.toByte(); packet[14] = 0.toByte(); packet[15] = 1.toByte()
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val ip = 20
        packet[ip] = 0x00; packet[ip + 1] = 0x35
        packet[ip + 2] = 0x00; packet[ip + 3] = 0x35
        packet[ip + 4] = ((8 + payload.size) shr 8).toByte()
        packet[ip + 5] = (8 + payload.size).toByte()
        System.arraycopy(payload, 0, packet, ip + 8, payload.size)
        return packet
    }

    private fun fragmentedPacket(): ByteArray {
        val packet = buildIpv4TcpPacket(ByteArray(0), 443)
        packet[6] = 0x20.toByte()
        packet[7] = 0x00.toByte()
        return packet
    }
}
