package com.aistudio.netgate.testcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkEvidenceReportContractTest {

    private fun record(
        scenarioId: String,
        classification: BenchmarkClassification,
        evidence: BenchmarkEvidence = BenchmarkEvidence()
    ): BenchmarkScenarioEvidenceRecord {
        return BenchmarkScenarioEvidenceRecord(
            runId = "report-run",
            scenarioId = scenarioId,
            catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
            observation = BenchmarkObservation.DETECTED,
            policyDecision = BenchmarkPolicyResult.BLOCKED,
            localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            classification = classification,
            evidence = evidence,
            traceIds = listOf(scenarioId)
        )
    }

    @Test
    fun `empty run report has no records`() {
        val report = BenchmarkRunEvidenceReport("empty-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, emptyList())
        assertEquals(0, report.records.size)
        assertEquals(0, BenchmarkMetricBoundaries.successfulBlockDenominator(report.records))
    }

    @Test
    fun `unsupported and inconclusive are excluded from successful block denominator`() {
        val records = listOf(
            record("a", BenchmarkClassification.UNSUPPORTED),
            record("b", BenchmarkClassification.INCONCLUSIVE),
            record("c", BenchmarkClassification.SUCCESSFUL_BLOCK),
            record("d", BenchmarkClassification.MISSED_BLOCK)
        )
        assertEquals(2, BenchmarkMetricBoundaries.successfulBlockDenominator(records))
    }

    @Test
    fun `confirmed prevention requires sufficient evidence classification`() {
        val record = record("e", BenchmarkClassification.SUCCESSFUL_BLOCK)
        assertTrue(BenchmarkMetricBoundaries.isConfirmedPrevention(record))
        val unconfirmed = record("f", BenchmarkClassification.MISSED_BLOCK)
        assertEquals(false, BenchmarkMetricBoundaries.isConfirmedPrevention(unconfirmed))
    }

    @Test
    fun `duplicate observations do not change denominator counts`() {
        val records = listOf(
            record("g", BenchmarkClassification.MISSED_BLOCK),
            record("g", BenchmarkClassification.MISSED_BLOCK)
        )
        assertEquals(2, BenchmarkMetricBoundaries.successfulBlockDenominator(records))
    }

    @Test
    fun `evidence records remain traceable to scenario ids`() {
        val report = BenchmarkRunEvidenceReport(
            "trace-run",
            AD_TRACKER_SCENARIO_CATALOG_VERSION,
            listOf(record("trace-scenario", BenchmarkClassification.EXPECTED_ALLOW))
        )
        assertEquals("trace-scenario", report.records.first().scenarioId)
        assertEquals(listOf("trace-scenario"), report.records.first().traceIds)
    }
}
