package com.aistudio.netgate.testcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkDnsSniCorrelationReportingTest {

    private fun dns(
        id: String,
        host: String = "ads.example.test",
        attempt: String? = null,
        run: String = "run-1",
        app: String? = "com.example.browser",
        uid: Int? = 10001,
        ip: String? = "198.51.100.10",
        family: DnsSniIpFamily = DnsSniIpFamily.IPV4,
        time: Long? = 1_000L,
        unsupported: Boolean = false
    ) = BenchmarkDnsSniCorrelationEvidence(
        observationId = id,
        runId = run,
        engine = "DNS",
        hostname = host,
        attemptId = attempt,
        appPackage = app,
        appUid = uid,
        destinationIp = ip,
        ipFamily = family,
        timestampMs = time,
        unsupported = unsupported
    )

    private fun sni(
        id: String,
        host: String = "ads.example.test",
        attempt: String? = null,
        run: String = "run-1",
        app: String? = "com.example.browser",
        uid: Int? = 10001,
        ip: String? = "198.51.100.10",
        family: DnsSniIpFamily = DnsSniIpFamily.IPV4,
        time: Long? = 1_200L,
        unsupported: Boolean = false
    ) = BenchmarkDnsSniCorrelationEvidence(
        observationId = id,
        runId = run,
        engine = "SNI",
        hostname = host,
        attemptId = attempt,
        appPackage = app,
        appUid = uid,
        destinationIp = ip,
        ipFamily = family,
        timestampMs = time,
        unsupported = unsupported
    )

    @Test
    fun `dns only evidence is uncorrelated`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            runId = "run-1",
            evidence = listOf(dns("d1"))
        )
        assertEquals(listOf("d1"), report.dnsObservationIds)
        assertTrue(report.sniObservationIds.isEmpty())
        assertTrue(report.groups.isEmpty())
        assertEquals(listOf("d1"), report.uncorrelatedDnsObservationIds)
    }

    @Test
    fun `sni only evidence is uncorrelated`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            runId = "run-1",
            evidence = listOf(sni("s1"))
        )
        assertTrue(report.dnsObservationIds.isEmpty())
        assertEquals(listOf("s1"), report.sniObservationIds)
        assertTrue(report.groups.isEmpty())
        assertEquals(listOf("s1"), report.uncorrelatedSniObservationIds)
    }

    @Test
    fun `exact shared attempt identity is preserved`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1", attempt = "attempt-1"), sni("s1", attempt = "attempt-1"))
        )
        assertEquals(DnsSniCorrelationConfidence.EXACT, report.groups.single().confidence)
    }

    @Test
    fun `run id without attempt identity is not exact`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1", run = "same-run"), sni("s1", run = "same-run"))
        )
        val group = report.groups.single()
        assertTrue(group.confidence != DnsSniCorrelationConfidence.EXACT)
    }

    @Test
    fun `same hostname with unrelated connections is not exact`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1"), sni("s1")),
            timeWindowMillis = 10_000L
        )
        val group = report.groups.single()
        assertTrue(group.confidence != DnsSniCorrelationConfidence.EXACT)
    }

    @Test
    fun `dns block before sni observation is uncorrelated when sni missing`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1"))
        )
        assertEquals(listOf("d1"), report.uncorrelatedDnsObservationIds)
        assertTrue(report.uncorrelatedSniObservationIds.isEmpty())
    }

    @Test
    fun `dns allow followed by sni block remains separate evidence`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1", host = "example.test"), sni("s1", host = "ads.example.test"))
        )
        assertTrue(report.groups.isEmpty())
        assertEquals(listOf("d1"), report.uncorrelatedDnsObservationIds)
        assertEquals(listOf("s1"), report.uncorrelatedSniObservationIds)
    }

    @Test
    fun `multiple apps using one hostname do not correlate strongly`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(
                dns("d1", app = "com.example.one", uid = 1),
                sni("s1", app = "com.example.two", uid = 2)
            )
        )
        assertTrue(report.groups.isEmpty())
        assertTrue("d1" in report.uncorrelatedDnsObservationIds)
    }

    @Test
    fun `missing app attribution stays weak`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(
                dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN),
                sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)
            )
        )
        assertEquals(DnsSniCorrelationConfidence.WEAK, report.groups.single().confidence)
    }

    @Test
    fun `missing timestamp prevents evaluation`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1", time = null), sni("s1"))
        )
        assertEquals(listOf("d1"), report.unevaluatedObservationIds)
        assertEquals(listOf("s1"), report.uncorrelatedSniObservationIds)
    }

    @Test
    fun `missing destination ip can still be weak`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(
                dns("d1", ip = null, family = DnsSniIpFamily.UNKNOWN),
                sni("s1", ip = null, family = DnsSniIpFamily.UNKNOWN)
            )
        )
        assertEquals(DnsSniCorrelationConfidence.WEAK, report.groups.single().confidence)
    }

    @Test
    fun `multiple simultaneous candidates become ambiguous`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(
                dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN),
                dns("d2", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN),
                sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)
            )
        )
        assertEquals(DnsSniCorrelationConfidence.AMBIGUOUS, report.groups.single().confidence)
    }

    @Test
    fun `ambiguous matching is deterministic`() {
        val evidence = listOf(
            dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN),
            sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN),
            sni("s2", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)
        )
        val first = BenchmarkDnsSniCorrelationReporter.build(evidence = evidence)
        val second = BenchmarkDnsSniCorrelationReporter.build(evidence = evidence.reversed())
        assertEquals(first, second)
    }

    @Test
    fun `unsupported observations are not evaluated`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1", unsupported = true), sni("s1"))
        )
        assertEquals(listOf("d1"), report.unevaluatedObservationIds)
        assertEquals(listOf("s1"), report.uncorrelatedSniObservationIds)
    }

    @Test
    fun `missing independent connection evidence does not create prevention`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1", attempt = "attempt-1"), sni("s1", attempt = "attempt-1"))
        )
        assertEquals(DnsSniCorrelationConfidence.EXACT, report.groups.single().confidence)
        assertTrue(report.limitations.any { it.contains("does not prove") })
    }

    @Test
    fun `original metrics remain unchanged`() {
        val records = listOf(
            BenchmarkScenarioEvidenceRecord(
                runId = "run-1",
                scenarioId = "dns-only",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
                externalResult = BenchmarkExternalResult.UNDETERMINED,
                classification = BenchmarkClassification.INCONCLUSIVE,
                evidence = BenchmarkEvidence(),
                traceIds = listOf("dns-only")
            )
        )
        val report = BenchmarkRunEvidenceReport("run-1", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        val aggregateBefore = BenchmarkEvidenceAggregator.aggregate(report)
        val correlation = BenchmarkDnsSniCorrelationReporter.build(
            runId = "run-1",
            evidence = listOf(dns("d1"))
        )
        val aggregateAfter = BenchmarkEvidenceAggregator.aggregate(report)
        assertEquals(aggregateBefore, aggregateAfter)
        assertTrue(correlation.groups.isEmpty())
    }

    @Test
    fun `report output is immutable`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(dns("d1"), sni("s1"))
        )
        var thrown = false
        try {
            (report.groups as MutableList<DnsSniCorrelationGroup>).add(
                DnsSniCorrelationGroup(emptyList(), emptyList(), DnsSniCorrelationConfidence.WEAK)
            )
        } catch (_: Exception) {
            thrown = true
        }
        assertTrue(thrown)
    }

    @Test
    fun `repeated report generation is deterministic`() {
        val evidence = listOf(dns("d1"), sni("s1"))
        val first = BenchmarkDnsSniCorrelationReporter.build(runId = "run-1", evidence = evidence)
        val second = BenchmarkDnsSniCorrelationReporter.build(runId = "run-1", evidence = evidence.reversed())
        assertEquals(first, second)
    }

    @Test
    fun `empty evidence input produces empty report`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(runId = "empty-run", evidence = emptyList())
        assertTrue(report.dnsObservationIds.isEmpty())
        assertTrue(report.sniObservationIds.isEmpty())
        assertTrue(report.groups.isEmpty())
        assertTrue(report.unevaluatedObservationIds.isEmpty())
    }

    @Test
    fun `evidence that cannot be mapped safely is unevaluated`() {
        val report = BenchmarkDnsSniCorrelationReporter.build(
            evidence = listOf(
                BenchmarkDnsSniCorrelationEvidence(
                    observationId = "bad-engine",
                    engine = "PROXY",
                    hostname = "ads.example.test",
                    timestampMs = 1_000L
                )
            )
        )
        assertEquals(listOf("bad-engine"), report.unevaluatedObservationIds)
        assertTrue(report.groups.isEmpty())
    }
}
