package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.AdRuleMatchMeta
import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import com.aistudio.netgate.service.BoundedFlowCache
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.dns.CnameObservation
import com.aistudio.netgate.service.dns.DnsDohClient
import com.aistudio.netgate.service.dns.DnsEngine
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.service.dns.DnsResponseCache
import com.aistudio.netgate.service.dns.DnsSocketPolicy
import com.aistudio.netgate.service.dns.DnsTcpQueryClient
import com.aistudio.netgate.service.dns.DnsTransportConfig
import com.aistudio.netgate.service.dns.DnsTransportManager
import com.aistudio.netgate.service.dns.DnsUdpQueryClient
import com.aistudio.netgate.service.dns.DnsUpstreamResolver
import com.aistudio.netgate.service.dns.ParsedDnsQuery
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.PolicyDecisionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionKind
import com.aistudio.netgate.service.policy.PolicyStage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.android.controller.ServiceController
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DnsPolicyEvidencePropagationTest {

    private var controller: ServiceController<NetGateVpnService>? = null
    private var tunOutput: Any? = null
    private var outputStream: FileOutputStream? = null
    private var tempFile: File? = null

    @After
    fun tearDown() {
        tunOutput?.let { output ->
            runCatching { output.javaClass.getDeclaredMethod("close").invoke(output) }
        }
        runCatching { outputStream?.close() }
        tempFile?.delete()
        controller?.destroy()
        tunOutput = null
        outputStream = null
        tempFile = null
        controller = null
        AdBlockDiagnosticsHub.clear()
        DnsResponseCache.clear()
        FamilyRewriteDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = true
    }

    @Test
    fun `dns logging propagates policy evidence and keeps legacy signature`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val legacyMethod = NetGateVpnService::class.java.getDeclaredMethod(
            "recordDnsLog",
            String::class.java,
            DnsQueryStatus::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            AdBlockReason::class.java,
            Long::class.javaPrimitiveType,
            AdBlockProvenance::class.java,
            AdBlockDiagnosticOrigin::class.java,
            CnameObservation::class.java,
            AppAttribution::class.java,
            EnforcementOutcome::class.java
        )
        assertNotNull(legacyMethod)

        val evidence = PolicyDecisionEvidence(
            stage = PolicyStage.ADULT_CONTENT,
            exceptions = listOf(
                PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "safe.example.com"),
                PolicyExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, "safe.example.com")
            )
        )
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "recordDnsLog",
            String::class.java,
            DnsQueryStatus::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            AdBlockReason::class.java,
            Long::class.javaPrimitiveType,
            AdBlockProvenance::class.java,
            AdBlockDiagnosticOrigin::class.java,
            CnameObservation::class.java,
            AppAttribution::class.java,
            EnforcementOutcome::class.java,
            PolicyDecisionEvidence::class.java
        )
        method.isAccessible = true
        method.invoke(
            service,
            "safe.example.com",
            DnsQueryStatus.ALLOWED,
            "allowed",
            "",
            "",
            "",
            "Test",
            AdBlockReason.NONE,
            0L,
            AdBlockProvenance.UNKNOWN,
            AdBlockDiagnosticOrigin.DNS,
            CnameObservation.unavailable(""),
            null,
            EnforcementOutcome.NOT_APPLICABLE,
            evidence
        )

        val stored = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(evidence, stored.evidence)

        val event = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals("POLICY_STAGE_ADULT_CONTENT", event.precedence)
        assertEquals(
            listOf(
                DiagnosticExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "safe.example.com"),
                DiagnosticExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, "safe.example.com")
            ),
            event.exceptions
        )
    }

    @Test
    fun `legacy recordDnsLog overload leaves stored evidence absent`() {
        val service = newService()
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "recordDnsLog",
            String::class.java,
            DnsQueryStatus::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            AdBlockReason::class.java,
            Long::class.javaPrimitiveType,
            AdBlockProvenance::class.java,
            AdBlockDiagnosticOrigin::class.java,
            CnameObservation::class.java,
            AppAttribution::class.java,
            EnforcementOutcome::class.java
        ).apply { isAccessible = true }
        method.invoke(
            service,
            "legacy.example.test",
            DnsQueryStatus.ALLOWED,
            "allowed",
            "",
            "",
            "",
            "Test",
            AdBlockReason.NONE,
            0L,
            AdBlockProvenance.UNKNOWN,
            AdBlockDiagnosticOrigin.DNS,
            CnameObservation.unavailable(""),
            null,
            EnforcementOutcome.NOT_APPLICABLE
        )

        val stored = singleStoredEvent()
        assertNull(stored.evidence)
        val event = DnsDiagnosticSourceAdapter().collect().single()
        assertNull(event.precedence)
        assertTrue(event.exceptions.isEmpty())
    }

    @Test
    fun `app firewall block logging preserves evidence and attribution into diagnostic event`() {
        val service = newService()
        val query = parsedQuery("firewall-block.example.com")
        val uid = 10456
        val pkg = "com.example.app"
        seedOwner(service, query, uid, pkg)
        val policy = NetworkPolicy(blockedPackages = setOf(pkg))
        val output = newTunOutput(service)
        prepareService(service, policy, answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.BLOCKED, stored.decision)
        assertEquals(AdBlockDiagnosticOrigin.DNS, stored.origin)
        assertEquals("firewall-block.example.com", stored.domain)
        assertEquals(pkg, stored.appPackage)
        assertEquals(pkg, stored.appName)
        val expectedAttribution = AppAttribution(
            uid = uid,
            type = AppAttributionType.EXACT,
            packages = listOf(pkg),
            primaryPackage = pkg,
            resolved = true
        )
        assertEquals(expectedAttribution, stored.appAttribution)
        assertEquals(AdBlockReason.CUSTOM_RULE, stored.blockReason)
        assertEquals("App Firewall", stored.filterListName)
        assertEquals(EnforcementOutcome.WRITE_ACCEPTED, stored.enforcementOutcome)
        assertEquals(PolicyStage.APP_FIREWALL, stored.evidence?.stage)
        assertTrue(stored.evidence?.exceptions?.isEmpty() == true)

        val entry = dnsLogEntries().single { it.domain == "firewall-block.example.com" }
        assertEquals(DnsQueryStatus.BLOCKED_APP, entry.status)
        assertEquals(stored.id, entry.id)
        assertEquals(stored.timestampMs, entry.timestampMs)
        assertEquals(pkg, entry.appPackage)
        assertEquals(expectedAttribution, entry.appAttribution)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticEvidenceSource.DNS, diagnostic.source)
        assertEquals(DiagnosticDecision.BLOCKED, diagnostic.decision)
        assertEquals("POLICY_STAGE_APP_FIREWALL", diagnostic.precedence)
        assertTrue(diagnostic.exceptions.isEmpty())
        assertEquals(expectedAttribution, diagnostic.appAttribution)
        assertEquals(stored.provenance, diagnostic.provenance)
        assertEquals(stored.provenance.source.name, diagnostic.decisionSource)
        assertEquals(DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED, diagnostic.enforcementOutcome)
        assertEquals("firewall-block.example.com", diagnostic.domain)
        assertEquals("App Firewall", diagnostic.ruleListIdentity)
        assertNull(diagnostic.matchedRule)
    }

    @Test
    fun `website rule block logging preserves provenance evidence and adapter mapping`() {
        val service = newService()
        val query = parsedQuery("website-block.example.com")
        val policy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            blockedDomains = setOf("website-block.example.com")
        )
        val output = newTunOutput(service)
        prepareService(service, policy, answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.BLOCKED, stored.decision)
        assertEquals("Custom Website Rule", stored.filterListName)
        assertEquals(AdBlockReason.CUSTOM_RULE, stored.blockReason)
        assertEquals(EnforcementOutcome.WRITE_ACCEPTED, stored.enforcementOutcome)
        assertEquals("website-block.example.com", stored.provenance.matchedRuleDomain)
        assertEquals(PolicyStage.WEBSITE_RULE, stored.evidence?.stage)
        assertTrue(stored.evidence?.exceptions?.isEmpty() == true)

        val entry = dnsLogEntries().single { it.domain == "website-block.example.com" }
        assertEquals(DnsQueryStatus.BLOCKED_WEBSITE, entry.status)
        assertEquals(stored.id, entry.id)
        assertEquals(stored.timestampMs, entry.timestampMs)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticEvidenceSource.DNS, diagnostic.source)
        assertEquals(DiagnosticDecision.BLOCKED, diagnostic.decision)
        assertEquals("POLICY_STAGE_WEBSITE_RULE", diagnostic.precedence)
        assertEquals("website-block.example.com", diagnostic.matchedRule)
        assertEquals("Custom Website Rule", diagnostic.ruleListIdentity)
        assertEquals(stored.provenance, diagnostic.provenance)
        assertEquals(stored.provenance.source.name, diagnostic.decisionSource)
        assertEquals(DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED, diagnostic.enforcementOutcome)
        assertTrue(diagnostic.exceptions.isEmpty())
    }

    @Test
    fun `adult policy block logging preserves earlier ad exception evidence`() {
        val service = newService()
        val query = parsedQuery("adult-block.example.com")
        val policy = NetworkPolicy(
            adMatcherSnapshot = adSnapshot(
                exceptionDomains = setOf("example.com"),
                adultDomains = setOf("adult-block.example.com")
            ),
            isAdBlockerEnabled = true,
            familyPolicy = adultExceptionFamilyPolicy("other.example.com")
        )
        val output = newTunOutput(service)
        prepareService(service, policy, answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.BLOCKED, stored.decision)
        assertEquals(EnforcementOutcome.WRITE_ACCEPTED, stored.enforcementOutcome)
        assertEquals(PolicyStage.ADULT_CONTENT, stored.evidence?.stage)
        assertEquals(
            listOf(PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "example.com")),
            stored.evidence?.exceptions
        )
        val entry = dnsLogEntries().single { it.domain == "adult-block.example.com" }
        assertEquals(DnsQueryStatus.BLOCKED_AD, entry.status)
        assertEquals(stored.id, entry.id)
        assertEquals(stored.timestampMs, entry.timestampMs)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticDecision.BLOCKED, diagnostic.decision)
        assertEquals("POLICY_STAGE_ADULT_CONTENT", diagnostic.precedence)
        assertEquals(
            listOf(DiagnosticExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "example.com")),
            diagnostic.exceptions
        )
        assertEquals(DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED, diagnostic.enforcementOutcome)
    }

    @Test
    fun `answered logging preserves multiple exception kinds in evaluation order`() {
        val service = newService()
        val domain = "combined-allow.example.com"
        val query = parsedQuery(domain)
        val policy = NetworkPolicy(
            adMatcherSnapshot = adSnapshot(
                exceptionDomains = setOf(domain),
                adultDomains = setOf(domain)
            ),
            isAdBlockerEnabled = true,
            familyPolicy = adultExceptionFamilyPolicy(domain)
        )
        val output = newTunOutput(service)
        prepareService(service, policy, answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.ALLOWED, stored.decision)
        assertEquals(EnforcementOutcome.NOT_APPLICABLE, stored.enforcementOutcome)
        assertEquals(PolicyStage.ADULT_CONTENT, stored.evidence?.stage)
        assertEquals(
            listOf(
                PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, domain),
                PolicyExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, domain)
            ),
            stored.evidence?.exceptions
        )
        val entry = dnsLogEntries().single { it.domain == domain }
        assertEquals(DnsQueryStatus.ALLOWED, entry.status)
        assertEquals(stored.id, entry.id)
        assertEquals(stored.timestampMs, entry.timestampMs)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticDecision.ALLOWED, diagnostic.decision)
        assertEquals("POLICY_STAGE_ADULT_CONTENT", diagnostic.precedence)
        assertEquals(
            listOf(
                DiagnosticExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, domain),
                DiagnosticExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, domain)
            ),
            diagnostic.exceptions
        )
        assertEquals(DiagnosticEnforcementOutcome.RULE_MATCHED, diagnostic.enforcementOutcome)
    }

    @Test
    fun `quic downgrade logging preserves allow decision evidence`() {
        val service = newService()
        val query = parsedQuery("quic.example.com", DnsRecordType.SVCB_HTTPS)
        val policy = NetworkPolicy(
            adMatcherSnapshot = adSnapshot(exceptionDomains = setOf("quic.example.com")),
            isAdBlockerEnabled = true
        )
        setDpiBypassMode(service, DpiBypassMode.SNI_SPLIT)
        val output = newTunOutput(service)
        prepareService(service, policy, answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.PASSTHROUGH, stored.decision)
        assertEquals("DPI Bypass Engine", stored.filterListName)
        assertEquals(EnforcementOutcome.NOT_APPLICABLE, stored.enforcementOutcome)
        assertEquals(PolicyStage.AD_TRACKER, stored.evidence?.stage)
        assertEquals(
            listOf(PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "quic.example.com")),
            stored.evidence?.exceptions
        )
        val entry = dnsLogEntries().single { it.domain == "quic.example.com" }
        assertEquals(DnsQueryStatus.PASSTHROUGH, entry.status)
        assertEquals(stored.id, entry.id)
        assertEquals(stored.timestampMs, entry.timestampMs)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticDecision.PASSTHROUGH, diagnostic.decision)
        assertEquals("POLICY_STAGE_AD_TRACKER", diagnostic.precedence)
        assertEquals(
            listOf(DiagnosticExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "quic.example.com")),
            diagnostic.exceptions
        )
        assertEquals(DiagnosticEnforcementOutcome.RULE_MATCHED, diagnostic.enforcementOutcome)
    }

    @Test
    fun `safe rewrite logging preserves allow decision evidence`() {
        FamilyRewriteDiagnosticsHub.clear()
        val service = newService()
        val query = parsedQuery("www.google.com")
        val output = newTunOutput(service)
        prepareService(service, familySafePolicy(), answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.REWRITTEN, stored.decision)
        assertEquals("SafeSearch Rewrite", stored.filterListName)
        assertEquals(EnforcementOutcome.NOT_APPLICABLE, stored.enforcementOutcome)
        assertEquals(PolicyStage.DEFAULT_ALLOW, stored.evidence?.stage)
        assertTrue(stored.evidence?.exceptions?.isEmpty() == true)
        val entry = dnsLogEntries().single { it.domain == "www.google.com" }
        assertEquals(DnsQueryStatus.SAFE_REWRITE, entry.status)
        assertEquals(stored.id, entry.id)
        assertEquals(stored.timestampMs, entry.timestampMs)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticDecision.REWRITTEN, diagnostic.decision)
        assertEquals("POLICY_STAGE_DEFAULT_ALLOW", diagnostic.precedence)
        assertTrue(diagnostic.exceptions.isEmpty())
        assertEquals(DiagnosticEnforcementOutcome.RULE_MATCHED, diagnostic.enforcementOutcome)
    }

    @Test
    fun `ordinary answered logging preserves default allow evidence`() {
        val service = newService()
        val query = parsedQuery("answered.example.com")
        val output = newTunOutput(service)
        prepareService(service, NetworkPolicy(), answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.ALLOWED, stored.decision)
        assertEquals(EnforcementOutcome.NOT_APPLICABLE, stored.enforcementOutcome)
        assertEquals(PolicyStage.DEFAULT_ALLOW, stored.evidence?.stage)
        assertTrue(stored.evidence?.exceptions?.isEmpty() == true)
        val entry = dnsLogEntries().single { it.domain == "answered.example.com" }
        assertEquals(DnsQueryStatus.ALLOWED, entry.status)
        assertEquals(stored.id, entry.id)
        assertEquals(stored.timestampMs, entry.timestampMs)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticEvidenceSource.DNS, diagnostic.source)
        assertEquals(DiagnosticDecision.ALLOWED, diagnostic.decision)
        assertEquals("POLICY_STAGE_DEFAULT_ALLOW", diagnostic.precedence)
        assertTrue(diagnostic.exceptions.isEmpty())
        assertEquals(DiagnosticEnforcementOutcome.RULE_MATCHED, diagnostic.enforcementOutcome)
        assertNull(diagnostic.matchedRule)
    }

    @Test
    fun `dns log entries and diagnostic events share identity timestamp and order`() {
        val service = newService()
        val blockedDomain = "order-block.example.com"
        val allowedDomain = "order-allow.example.com"
        val policy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            blockedDomains = setOf(blockedDomain)
        )
        val output = newTunOutput(service)
        prepareService(service, policy, answeringEngine())
        invokeHandleDnsQuery(service, parsedQuery(blockedDomain), output)
        invokeHandleDnsQuery(service, parsedQuery(allowedDomain), output)

        val events = AdBlockDiagnosticsHub.snapshot()
            .filter { it.domain == blockedDomain || it.domain == allowedDomain }
        assertEquals(listOf(blockedDomain, allowedDomain), events.map { it.domain })
        assertEquals(PolicyStage.WEBSITE_RULE, events[0].evidence?.stage)
        assertEquals(PolicyStage.DEFAULT_ALLOW, events[1].evidence?.stage)

        val entries = dnsLogEntries()
        val blockedEntry = entries.single { it.domain == blockedDomain }
        val allowedEntry = entries.single { it.domain == allowedDomain }
        assertTrue(entries.indexOf(allowedEntry) < entries.indexOf(blockedEntry))
        assertEquals(blockedEntry.id, events[0].id)
        assertEquals(blockedEntry.timestampMs, events[0].timestampMs)
        assertEquals(allowedEntry.id, events[1].id)
        assertEquals(allowedEntry.timestampMs, events[1].timestampMs)
        assertEquals(blockedEntry.id + 1L, allowedEntry.id)
        assertTrue(blockedEntry.timestampMs <= allowedEntry.timestampMs)
    }

    @Test
    fun `answered outcome without policy evidence keeps stored and adapter evidence absent`() {
        val service = newService()
        val query = parsedQuery("")
        val output = newTunOutput(service)
        prepareService(service, NetworkPolicy(), answeringEngine())
        invokeHandleDnsQuery(service, query, output)

        val stored = singleStoredEvent()
        assertEquals(AdBlockDiagnosticDecision.ALLOWED, stored.decision)
        assertEquals("", stored.domain)
        assertNull(stored.evidence)
        val entry = dnsLogEntries().single { it.id == stored.id && it.domain == "" }
        assertEquals(DnsQueryStatus.ALLOWED, entry.status)

        val diagnostic = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(DiagnosticEvidenceSource.DNS, diagnostic.source)
        assertEquals(DiagnosticDecision.ALLOWED, diagnostic.decision)
        assertNull(diagnostic.precedence)
        assertTrue(diagnostic.exceptions.isEmpty())
        assertNull(diagnostic.domain)
    }

    @Test
    fun `doh bypass canary block does not create dns log or diagnostic event`() {
        val service = newService()
        val canary = "use-application-dns.net"
        val output = newTunOutput(service)
        prepareService(service, NetworkPolicy(), answeringEngine())
        invokeHandleDnsQuery(service, parsedQuery(canary), output)

        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())
        assertTrue(dnsLogEntries().none { it.domain == canary })
        assertTrue(DnsDiagnosticSourceAdapter().collect().isEmpty())
    }

    @Test
    fun `dropped dns outcome does not create dns log or diagnostic event`() {
        val service = newService()
        val domain = "dropped.example.com"
        val output = newTunOutput(service)
        prepareService(service, NetworkPolicy(), droppingEngine())
        invokeHandleDnsQuery(service, parsedQuery(domain), output)

        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())
        assertTrue(dnsLogEntries().none { it.domain == domain })
        assertTrue(DnsDiagnosticSourceAdapter().collect().isEmpty())
    }

    // ---- Fixtures and service seams -------------------------------------------------------

    private fun newService(): NetGateVpnService {
        val created = Robolectric.buildService(NetGateVpnService::class.java).create()
        controller = created
        return created.get()
    }

    private fun prepareService(service: NetGateVpnService, policy: NetworkPolicy, engine: DnsEngine) {
        field("policyRef").let { refField ->
            @Suppress("UNCHECKED_CAST")
            val ref = refField.get(service) as java.util.concurrent.atomic.AtomicReference<NetworkPolicy>
            ref.set(policy)
        }
        field("dnsEngine").set(service, engine)
    }

    private fun setDpiBypassMode(service: NetGateVpnService, mode: DpiBypassMode) {
        field("latestDpiBypassMode").set(service, mode)
    }

    private fun newTunOutput(service: NetGateVpnService): Any {
        val file = File.createTempFile("netgate-dns-test", ".bin")
        tempFile = file
        val stream = FileOutputStream(file)
        outputStream = stream
        val clazz = Class.forName("com.aistudio.netgate.service.NetGateVpnService\$TunOutput")
        val ctor = clazz.getDeclaredConstructor(FileOutputStream::class.java)
        ctor.isAccessible = true
        val output = requireNotNull(ctor.newInstance(stream))
        tunOutput = output
        return output
    }

    private fun invokeHandleDnsQuery(service: NetGateVpnService, query: ParsedDnsQuery, output: Any) {
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "handleDnsQuery",
            ParsedDnsQuery::class.java,
            output.javaClass
        ).apply { isAccessible = true }
        method.invoke(service, query, output)
    }

    private fun field(name: String): java.lang.reflect.Field =
        NetGateVpnService::class.java.getDeclaredField(name).apply { isAccessible = true }

    private fun seedOwner(service: NetGateVpnService, query: ParsedDnsQuery, uid: Int, pkg: String) {
        @Suppress("UNCHECKED_CAST")
        val cache = field("flowOwnerCache").get(service) as BoundedFlowCache<Any>
        val ownerClass = Class.forName("com.aistudio.netgate.service.NetGateVpnService\$PacketOwner")
        val ctor = ownerClass.getDeclaredConstructor(
            Int::class.javaPrimitiveType,
            String::class.java,
            Array<String>::class.java,
            AppAttribution::class.java
        ).apply { isAccessible = true }
        val attribution = AppAttribution(
            uid = uid,
            type = AppAttributionType.EXACT,
            packages = listOf(pkg),
            primaryPackage = pkg,
            resolved = true
        )
        val owner: Any = ctor.newInstance(uid, pkg, arrayOf(pkg), attribution) as Any
        cache.put(17, query.srcIp, query.srcPort, query.dstIp, query.dstPort, owner)
    }

    @Suppress("UNCHECKED_CAST")
    private fun dnsLogEntries(): List<DnsQueryLogEntry> {
        val lockField = NetGateVpnService::class.java.getDeclaredField("dnsLogLock").apply { isAccessible = true }
        val queueField = NetGateVpnService::class.java.getDeclaredField("dnsLogQueue").apply { isAccessible = true }
        val lock = requireNotNull(lockField.get(null))
        return synchronized(lock) {
            (queueField.get(null) as kotlin.collections.ArrayDeque<DnsQueryLogEntry>).toList()
        }
    }

    private fun singleStoredEvent(): AdBlockDiagnosticEvent = AdBlockDiagnosticsHub.snapshot().single()

    private fun parsedQuery(domain: String, qType: Int = DnsRecordType.A): ParsedDnsQuery {
        val dns = ByteArrayOutputStream()
        dns.write(0x12); dns.write(0x34)
        dns.write(0x01); dns.write(0x00) // RD
        dns.write(0x00); dns.write(0x01) // QDCOUNT
        dns.write(ByteArray(6))
        for (label in domain.split('.').filter { it.isNotEmpty() }) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            dns.write(bytes.size)
            dns.write(bytes)
        }
        dns.write(0x00)
        dns.write((qType ushr 8) and 0xFF); dns.write(qType and 0xFF)
        dns.write(0x00); dns.write(0x01) // IN
        val payload = dns.toByteArray()
        return ParsedDnsQuery(
            domain = domain,
            isIpv6 = false,
            srcIp = byteArrayOf(192.toByte(), 168.toByte(), 1, 50),
            dstIp = byteArrayOf(10, 1, 10, 2),
            srcPort = 53535,
            dstPort = 53,
            dnsPayload = payload,
            questionEndOffset = payload.size
        )
    }

    private fun answerFor(queryPayload: ByteArray, ipBytes: ByteArray, ttl: Int = 60): ByteArray {
        val qType = ((queryPayload[queryPayload.size - 4].toInt() and 0xFF) shl 8) or
            (queryPayload[queryPayload.size - 3].toInt() and 0xFF)
        val out = queryPayload.copyOf()
        val rdBit = queryPayload[2].toInt() and 0x01
        out[2] = (0x80 or rdBit).toByte()
        out[3] = 0x80.toByte()
        out[6] = 0; out[7] = 1
        out[8] = 0; out[9] = 0; out[10] = 0; out[11] = 0
        val rr = ByteArrayOutputStream()
        rr.write(0xC0); rr.write(0x0C)
        rr.write((qType ushr 8) and 0xFF); rr.write(qType and 0xFF)
        rr.write(0x00); rr.write(0x01)
        rr.write((ttl ushr 24) and 0xFF); rr.write((ttl ushr 16) and 0xFF)
        rr.write((ttl ushr 8) and 0xFF); rr.write(ttl and 0xFF)
        rr.write((ipBytes.size ushr 8) and 0xFF); rr.write(ipBytes.size and 0xFF)
        rr.write(ipBytes)
        return out + rr.toByteArray()
    }

    private val aRecord = byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)

    private class FakeDohClient : DnsDohClient {
        var responder: (ByteArray, String) -> ByteArray? = { _, _ -> null }
        override fun forward(payload: ByteArray, endpointUrl: String): ByteArray? =
            responder(payload, endpointUrl)
    }

    private class SilentTcpClient : DnsTcpQueryClient {
        override fun query(
            payload: ByteArray,
            serverIp: String,
            policy: DnsSocketPolicy,
            config: DnsTransportConfig
        ): ByteArray? = null
    }

    private class SilentUdpClient : DnsUdpQueryClient {
        override fun query(
            payload: ByteArray,
            serverIp: String,
            policy: DnsSocketPolicy,
            config: DnsTransportConfig
        ): ByteArray? = null
    }

    private fun answeringEngine(): DnsEngine {
        val doh = FakeDohClient().apply { responder = { payload, _ -> answerFor(payload, aRecord) } }
        return DnsEngine(
            DnsTransportManager(DnsUpstreamResolver(doh, SilentTcpClient(), SilentUdpClient()))
        )
    }

    private fun droppingEngine(): DnsEngine {
        val doh = FakeDohClient()
        return DnsEngine(
            DnsTransportManager(DnsUpstreamResolver(doh, SilentTcpClient(), SilentUdpClient()))
        )
    }

    private fun adSnapshot(
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        adultDomains: Set<String> = emptySet()
    ): AdBlockMatcherSnapshot = AdBlockMatcherSnapshot(
        blockedDomains = blockedDomains,
        exceptionDomains = exceptionDomains,
        adultBlockedDomains = adultDomains,
        adultOwnerListIndex = adultDomains.mapIndexed { index, domain -> domain to index.toByte() }.toMap(),
        adultOwnerListMeta = if (adultDomains.isEmpty()) emptyList() else listOf(
            AdRuleMatchMeta("netapi_adult_strict", "Adult List", AdBlockReason.ADS)
        ),
        adultLoadComplete = true,
        adultComplete = true
    )

    private fun adultExceptionFamilyPolicy(domain: String) =
        FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                exceptions = FamilyPolicyExceptions(allowedDomains = setOf(domain))
            )
        ).getOrThrow()

    private fun familySafePolicy(): NetworkPolicy = NetworkPolicy(
        familyPolicy = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.FAMILY_SAFE.name,
            storedPolicy = null
        ).getOrThrow()
    )
}
