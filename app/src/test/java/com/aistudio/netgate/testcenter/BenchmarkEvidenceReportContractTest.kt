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

    @Test
    fun `report records are defensively copied from input`() {
        val input = mutableListOf(record("input", BenchmarkClassification.MISSED_BLOCK))
        val report = BenchmarkRunEvidenceReport("copy-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, input)
        input.add(record("extra", BenchmarkClassification.MISSED_BLOCK))
        assertEquals(1, report.records.size)
    }

    @Test
    fun `report records cannot be mutated through exposed reference`() {
        val report = BenchmarkRunEvidenceReport("readonly-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, listOf(record("readonly", BenchmarkClassification.MISSED_BLOCK)))
        var thrown = false
        try {
            val mutable = report.records as MutableList<BenchmarkScenarioEvidenceRecord>
            mutable.add(record("extra", BenchmarkClassification.MISSED_BLOCK))
        } catch (e: Exception) {
            thrown = true
        }
        assertTrue(thrown)
        assertEquals(1, report.records.size)
    }

    @Test
    fun `trace ids are defensively copied`() {
        val ids = mutableListOf("one")
        val evidenceRecord = BenchmarkScenarioEvidenceRecord(
            runId = "trace-copy-run",
            scenarioId = "trace-copy",
            catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
            observation = BenchmarkObservation.DETECTED,
            policyDecision = BenchmarkPolicyResult.BLOCKED,
            localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            classification = BenchmarkClassification.MISSED_BLOCK,
            evidence = BenchmarkEvidence(),
            traceIds = ids
        )
        ids.add("two")
        assertEquals(listOf("one"), evidenceRecord.traceIds)
        var thrown = false
        try {
            val mutable = evidenceRecord.traceIds as MutableList<String>
            mutable.add("three")
        } catch (e: Exception) {
            thrown = true
        }
        assertTrue(thrown)
    }

    @Test
    fun `exact duplicate observations are deduplicated`() {
        val records = listOf(
            record("dup", BenchmarkClassification.MISSED_BLOCK),
            record("dup", BenchmarkClassification.MISSED_BLOCK)
        )
        val report = BenchmarkRunEvidenceReport("dedup-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        assertEquals(1, report.deduplicatedRecords().size)
        assertEquals(1, BenchmarkMetricBoundaries.deduplicatedSuccessfulBlockDenominator(records))
    }

    @Test
    fun `distinct attempts remain distinct`() {
        val records = listOf(
            record("attempt-a", BenchmarkClassification.MISSED_BLOCK),
            record("attempt-b", BenchmarkClassification.MISSED_BLOCK)
        )
        val report = BenchmarkRunEvidenceReport("distinct-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        assertEquals(2, report.deduplicatedRecords().size)
    }

    @Test
    fun `repeated scenario executions with differing outcomes remain distinct`() {
        val records = listOf(
            BenchmarkScenarioEvidenceRecord(
                runId = "repeat-run",
                scenarioId = "repeat",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                classification = BenchmarkClassification.MISSED_BLOCK,
                evidence = BenchmarkEvidence(),
                traceIds = listOf("repeat")
            ),
            BenchmarkScenarioEvidenceRecord(
                runId = "repeat-run",
                scenarioId = "repeat",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
                externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
                classification = BenchmarkClassification.SUCCESSFUL_BLOCK,
                evidence = BenchmarkEvidence(
                    hasUniqueRequestId = true,
                    hasServerRecord = true,
                    hasBaselineSuccess = true,
                    hasClientEvidence = true,
                    correlationMatched = true
                ),
                traceIds = listOf("repeat")
            )
        )
        assertEquals(2, BenchmarkRunEvidenceReport("repeat-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records).deduplicatedRecords().size)
    }

    @Test
    fun `false positive does not inflate successful ad block denominator`() {
        val records = listOf(
            record("fp", BenchmarkClassification.FALSE_POSITIVE),
            record("miss", BenchmarkClassification.MISSED_BLOCK)
        )
        assertEquals(1, BenchmarkMetricBoundaries.successfulBlockDenominator(records))
        assertEquals(false, BenchmarkMetricBoundaries.SUCCESSFUL_BLOCK_COUNTED_CLASSIFICATIONS.contains(BenchmarkClassification.FALSE_POSITIVE))
    }

    @Test
    fun `local delivery and external result can differ`() {
        val evidenceRecord = BenchmarkScenarioEvidenceRecord(
            runId = "diff-run",
            scenarioId = "diff",
            catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
            observation = BenchmarkObservation.DETECTED,
            policyDecision = BenchmarkPolicyResult.BLOCKED,
            localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
            externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
            classification = BenchmarkClassification.SUCCESSFUL_BLOCK,
            evidence = BenchmarkEvidence(),
            traceIds = listOf("diff")
        )
        assertEquals(BenchmarkExternalResult.REQUEST_COMPLETED, evidenceRecord.localDeliveryOutcome)
        assertEquals(BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED, evidenceRecord.externalResult)
    }

}
