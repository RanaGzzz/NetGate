package com.aistudio.netgate.testcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsSniCorrelationModelTest {

    private fun dns(
        id: String,
        host: String = "ads.example.test",
        attempt: String? = null,
        run: String = "run-1",
        app: String? = "com.example.browser",
        uid: Int? = 10001,
        ip: String? = "198.51.100.10",
        family: DnsSniIpFamily = DnsSniIpFamily.IPV4,
        time: Long = 1_000L
    ) = DnsObservationReference.of(
        observationId = id,
        runId = run,
        attemptId = attempt,
        hostname = host,
        appPackage = app,
        appUid = uid,
        destinationIp = ip,
        ipFamily = family,
        timestampMs = time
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
        time: Long = 1_200L
    ) = SniObservationReference.of(
        observationId = id,
        runId = run,
        attemptId = attempt,
        hostname = host,
        appPackage = app,
        appUid = uid,
        destinationIp = ip,
        ipFamily = family,
        timestampMs = time
    )

    private fun groupFor(
        result: DnsSniCorrelationResult,
        dnsId: String
    ): DnsSniCorrelationGroup? = result.groups.firstOrNull { dnsId in it.dnsObservationIds }

    @Test
    fun `exact requires shared attempt identity`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", attempt = "attempt-1")),
                sniObservations = listOf(sni("s1", attempt = "attempt-1"))
            )
        )
        assertEquals(DnsSniCorrelationConfidence.EXACT, groupFor(result, "d1")?.confidence)
        assertTrue(groupFor(result, "d1")!!.reasons.contains(DnsSniCorrelationReason.SHARED_ATTEMPT_ID))
    }

    @Test
    fun `run identity without attempt identity is not exact`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", run = "same-run")),
                sniObservations = listOf(sni("s1", run = "same-run"))
            )
        )
        val group = groupFor(result, "d1")!!
        assertTrue(group.confidence != DnsSniCorrelationConfidence.EXACT)
        assertFalse(group.reasons.contains(DnsSniCorrelationReason.SHARED_ATTEMPT_ID))
    }

    @Test
    fun `hostname only match is weak and never exact or strong`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)),
                sniObservations = listOf(sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN))
            )
        )
        val group = groupFor(result, "d1")!!
        assertEquals(DnsSniCorrelationConfidence.WEAK, group.confidence)
        assertTrue(group.confidence != DnsSniCorrelationConfidence.EXACT)
        assertTrue(group.confidence != DnsSniCorrelationConfidence.STRONG)
    }

    @Test
    fun `same hostname with different apps does not correlate`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = "com.example.one", uid = 1)),
                sniObservations = listOf(sni("s1", app = "com.example.two", uid = 2))
            )
        )
        assertTrue(groupFor(result, "d1") == null)
        assertTrue("d1" in result.uncorrelatedDnsObservationIds)
        assertTrue("s1" in result.uncorrelatedSniObservationIds)
    }

    @Test
    fun `missing app attribution stays weak`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)),
                sniObservations = listOf(sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN))
            )
        )
        assertEquals(DnsSniCorrelationConfidence.WEAK, groupFor(result, "d1")?.confidence)
    }

    @Test
    fun `conflicting app attribution is not strong match`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = "com.example.one", uid = 1)),
                sniObservations = listOf(sni("s1", app = "com.example.two", uid = 2))
            )
        )
        assertTrue(groupFor(result, "d1") == null)
        assertTrue("d1" in result.uncorrelatedDnsObservationIds)
    }

    @Test
    fun `same hostname within time window is weak`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN, time = 1_000L)),
                sniObservations = listOf(sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN, time = 1_500L)),
                timeWindowMillis = 2_000L
            )
        )
        assertEquals(DnsSniCorrelationConfidence.WEAK, groupFor(result, "d1")?.confidence)
    }

    @Test
    fun `same hostname outside time window without shared destination is uncorrelated`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = null, uid = null, ip = "198.51.100.10", family = DnsSniIpFamily.IPV4, time = 1_000L)),
                sniObservations = listOf(sni("s1", app = null, uid = null, ip = "198.51.100.20", family = DnsSniIpFamily.IPV4, time = 20_000L)),
                timeWindowMillis = 2_000L
            )
        )
        assertTrue(groupFor(result, "d1") == null)
        assertTrue("d1" in result.uncorrelatedDnsObservationIds)
    }

    @Test
    fun `shared destination ip is not exact identity`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = null, uid = null, ip = "203.0.113.7", family = DnsSniIpFamily.IPV4, time = 1_000L)),
                sniObservations = listOf(sni("s1", app = null, uid = null, ip = "203.0.113.7", family = DnsSniIpFamily.IPV4, time = 20_000L)),
                timeWindowMillis = 2_000L
            )
        )
        val group = groupFor(result, "d1")!!
        assertTrue(group.confidence != DnsSniCorrelationConfidence.EXACT)
        assertEquals(DnsSniCorrelationConfidence.WEAK, group.confidence)
    }

    @Test
    fun `different ip families are not strong match`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", ip = "198.51.100.10", family = DnsSniIpFamily.IPV4)),
                sniObservations = listOf(sni("s1", ip = "2001:db8::10", family = DnsSniIpFamily.IPV6))
            )
        )
        val group = groupFor(result, "d1")!!
        assertTrue(group.confidence != DnsSniCorrelationConfidence.STRONG)
        assertTrue(group.confidence != DnsSniCorrelationConfidence.EXACT)
    }

    @Test
    fun `multiple simultaneous dns candidates become ambiguous`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(
                    dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN),
                    dns("d2", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)
                ),
                sniObservations = listOf(sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN))
            )
        )
        val group = result.groups.first { "s1" in it.sniObservationIds }
        assertEquals(DnsSniCorrelationConfidence.AMBIGUOUS, group.confidence)
        assertTrue(DnsSniCorrelationReason.MULTIPLE_CANDIDATES in group.reasons)
        assertEquals(listOf("d1", "d2", "s1").toSet(), (group.dnsObservationIds + group.sniObservationIds).toSet())
    }

    @Test
    fun `multiple simultaneous sni candidates become ambiguous`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)),
                sniObservations = listOf(
                    sni("s1", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN),
                    sni("s2", app = null, uid = null, ip = null, family = DnsSniIpFamily.UNKNOWN)
                )
            )
        )
        val group = result.groups.first { "d1" in it.dnsObservationIds }
        assertEquals(DnsSniCorrelationConfidence.AMBIGUOUS, group.confidence)
        assertTrue(DnsSniCorrelationReason.MULTIPLE_CANDIDATES in group.reasons)
    }

    @Test
    fun `many to many matches are ambiguous`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1"), dns("d2")),
                sniObservations = listOf(sni("s1"), sni("s2"))
            )
        )
        assertEquals(1, result.groups.size)
        assertEquals(DnsSniCorrelationConfidence.AMBIGUOUS, result.groups.single().confidence)
        assertEquals(listOf("d1", "d2"), result.groups.single().dnsObservationIds)
        assertEquals(listOf("s1", "s2"), result.groups.single().sniObservationIds)
        assertTrue(result.uncorrelatedDnsObservationIds.isEmpty())
        assertTrue(result.uncorrelatedSniObservationIds.isEmpty())
    }

    @Test
    fun `missing dns observation leaves sni uncorrelated`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = emptyList(),
                sniObservations = listOf(sni("s1"))
            )
        )
        assertTrue(result.groups.isEmpty())
        assertEquals(listOf("s1"), result.uncorrelatedSniObservationIds)
    }

    @Test
    fun `missing sni observation leaves dns uncorrelated`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1")),
                sniObservations = emptyList()
            )
        )
        assertTrue(result.groups.isEmpty())
        assertEquals(listOf("d1"), result.uncorrelatedDnsObservationIds)
    }

    @Test
    fun `different hostnames are uncorrelated`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", host = "ads.example.test")),
                sniObservations = listOf(sni("s1", host = "cdn.example.test"))
            )
        )
        assertTrue(result.groups.isEmpty())
        assertEquals(listOf("d1"), result.uncorrelatedDnsObservationIds)
        assertEquals(listOf("s1"), result.uncorrelatedSniObservationIds)
    }

    @Test
    fun `strong requires app and uid or shared destination within window`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", uid = 10001)),
                sniObservations = listOf(sni("s1", uid = 10001))
            )
        )
        assertEquals(DnsSniCorrelationConfidence.STRONG, groupFor(result, "d1")?.confidence)
        assertTrue(groupFor(result, "d1")!!.reasons.contains(DnsSniCorrelationReason.APP_ATTRIBUTION_MATCH))
        assertTrue(groupFor(result, "d1")!!.reasons.contains(DnsSniCorrelationReason.WITHIN_TIME_WINDOW))
    }

    @Test
    fun `evaluation is deterministic for reordered input`() {
        val dnsList = listOf(dns("d1"), dns("d2", host = "other.example.test"))
        val sniList = listOf(sni("s1"), sni("s2", host = "other.example.test"))
        val first = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(dnsList, sniList, 5_000L)
        )
        val second = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(dnsList.reversed(), sniList.reversed(), 5_000L)
        )
        assertEquals(first, second)
    }

    @Test
    fun `input and output collections are defensively copied and immutable`() {
        val dnsInput = mutableListOf(dns("d1"))
        val sniInput = mutableListOf(sni("s1"))
        val input = DnsSniCorrelationInput(dnsInput, sniInput)
        dnsInput.add(dns("d2"))
        sniInput.add(sni("s2"))
        assertEquals(1, input.dnsObservations.size)
        assertEquals(1, input.sniObservations.size)

        val result = DnsSniCorrelationEvaluator.evaluate(input)
        var thrown = false
        try {
            (result.groups as MutableList<DnsSniCorrelationGroup>).add(
                DnsSniCorrelationGroup(emptyList(), emptyList(), DnsSniCorrelationConfidence.WEAK)
            )
        } catch (_: Exception) {
            thrown = true
        }
        assertTrue(thrown)
    }

    @Test
    fun `observations retain independent identities and are not merged`() {
        val result = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1")),
                sniObservations = listOf(sni("s1"))
            )
        )
        val group = result.groups.single()
        assertEquals(listOf("d1"), group.dnsObservationIds)
        assertEquals(listOf("s1"), group.sniObservationIds)
    }

    @Test
    fun `correlation does not promote inconclusive benchmark evidence`() {
        val correlation = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = listOf(dns("d1", attempt = "attempt-1")),
                sniObservations = listOf(sni("s1", attempt = "attempt-1"))
            )
        )
        assertEquals(DnsSniCorrelationConfidence.EXACT, correlation.groups.single().confidence)

        val testCase = BenchmarkTestCase(
            testId = "corr-test",
            runId = "run-1",
            scenarioCategory = "correlation",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "TLS",
            inspectionCapability = BenchmarkInspectionCapability.SNI,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            evidence = BenchmarkEvidence()
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(testCase))
    }
}