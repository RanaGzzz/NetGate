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
    fun `observation identity trace ids are defensively copied`() {
        val ids = mutableListOf("one")
        val identity = BenchmarkObservationIdentity(
            runId = "id-run",
            scenarioId = "id",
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
        assertEquals(listOf("one"), identity.traceIds)
    }

    @Test
    fun `deduplicated output cannot be mutated`() {
        val records = listOf(record("dup", BenchmarkClassification.MISSED_BLOCK), record("dup", BenchmarkClassification.MISSED_BLOCK))
        val report = BenchmarkRunEvidenceReport("immutable-output-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        val deduped = report.deduplicatedRecords()
        var thrown = false
        try {
            (deduped as MutableList<BenchmarkScenarioEvidenceRecord>).add(record("extra", BenchmarkClassification.MISSED_BLOCK))
        } catch (e: Exception) {
            thrown = true
        }
        assertTrue(thrown)
        assertEquals(1, deduped.size)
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
    fun `near duplicate records differing in trace metadata remain distinct`() {
        val records = listOf(
            BenchmarkScenarioEvidenceRecord(
                runId = "near-run",
                scenarioId = "near",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
                externalResult = BenchmarkExternalResult.UNDETERMINED,
                classification = BenchmarkClassification.MISSED_BLOCK,
                evidence = BenchmarkEvidence(),
                traceIds = listOf("one")
            ),
            BenchmarkScenarioEvidenceRecord(
                runId = "near-run",
                scenarioId = "near",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
                externalResult = BenchmarkExternalResult.UNDETERMINED,
                classification = BenchmarkClassification.MISSED_BLOCK,
                evidence = BenchmarkEvidence(),
                traceIds = listOf("two")
            )
        )
        val report = BenchmarkRunEvidenceReport("near-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        assertEquals(2, report.deduplicatedRecords().size)
    }

    @Test
    fun `near duplicate records differing in evidence remain distinct`() {
        val records = listOf(
            BenchmarkScenarioEvidenceRecord(
                runId = "evidence-near-run",
                scenarioId = "evidence-near",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
                externalResult = BenchmarkExternalResult.UNDETERMINED,
                classification = BenchmarkClassification.MISSED_BLOCK,
                evidence = BenchmarkEvidence(hasClientEvidence = true),
                traceIds = listOf("same")
            ),
            BenchmarkScenarioEvidenceRecord(
                runId = "evidence-near-run",
                scenarioId = "evidence-near",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
                externalResult = BenchmarkExternalResult.UNDETERMINED,
                classification = BenchmarkClassification.MISSED_BLOCK,
                evidence = BenchmarkEvidence(hasServerRecord = true),
                traceIds = listOf("same")
            )
        )
        val report = BenchmarkRunEvidenceReport("evidence-near-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        assertEquals(2, report.deduplicatedRecords().size)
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

    @Test
    fun `aggregation counts every classification`() {
        val records = listOf(
            record("s", BenchmarkClassification.SUCCESSFUL_BLOCK),
            record("m", BenchmarkClassification.MISSED_BLOCK),
            record("f", BenchmarkClassification.FALSE_POSITIVE),
            record("a", BenchmarkClassification.EXPECTED_ALLOW),
            record("u", BenchmarkClassification.UNSUPPORTED),
            record("i", BenchmarkClassification.INCONCLUSIVE)
        )
        val report = BenchmarkRunEvidenceReport("agg-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        val aggregate = BenchmarkEvidenceAggregator.aggregate(report)
        assertEquals(6, aggregate.totalSourceRecords)
        assertEquals(6, aggregate.totalUniqueRecords)
        assertEquals(1, aggregate.successfulBlocks)
        assertEquals(1, aggregate.missedBlocks)
        assertEquals(1, aggregate.falsePositives)
        assertEquals(1, aggregate.expectedAllows)
        assertEquals(1, aggregate.unsupported)
        assertEquals(1, aggregate.inconclusive)
        assertEquals(2, aggregate.successfulBlockDenominator)
        assertEquals(2, aggregate.falsePositiveDenominator)
    }

    @Test
    fun `empty aggregation is safe`() {
        val report = BenchmarkRunEvidenceReport("empty-agg-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, emptyList())
        val aggregate = BenchmarkEvidenceAggregator.aggregate(report)
        assertEquals(0, aggregate.totalSourceRecords)
        assertEquals(0, aggregate.totalUniqueRecords)
        assertEquals(0, aggregate.successfulBlockDenominator)
        assertEquals(0, aggregate.falsePositiveDenominator)
    }

    @Test
    fun `aggregation removes duplicate records`() {
        val records = listOf(
            record("dup", BenchmarkClassification.MISSED_BLOCK),
            record("dup", BenchmarkClassification.MISSED_BLOCK)
        )
        val report = BenchmarkRunEvidenceReport("dedup-agg-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records)
        val aggregate = BenchmarkEvidenceAggregator.aggregate(report)
        assertEquals(2, aggregate.totalSourceRecords)
        assertEquals(1, aggregate.totalUniqueRecords)
        assertEquals(1, aggregate.missedBlocks)
    }

    @Test
    fun `aggregation is deterministic for reordered records`() {
        val records = listOf(
            record("b", BenchmarkClassification.MISSED_BLOCK),
            record("a", BenchmarkClassification.SUCCESSFUL_BLOCK)
        )
        val reversed = records.reversed()
        val first = BenchmarkEvidenceAggregator.aggregate(BenchmarkRunEvidenceReport("order-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records))
        val second = BenchmarkEvidenceAggregator.aggregate(BenchmarkRunEvidenceReport("order-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, reversed))
        assertEquals(first.successfulBlocks, second.successfulBlocks)
        assertEquals(first.missedBlocks, second.missedBlocks)
        assertEquals(first.totalUniqueRecords, second.totalUniqueRecords)
    }

    @Test
    fun `aggregation traceability includes source scenario ids`() {
        val records = listOf(record("trace-a", BenchmarkClassification.EXPECTED_ALLOW), record("trace-b", BenchmarkClassification.MISSED_BLOCK))
        val aggregate = BenchmarkEvidenceAggregator.aggregate(BenchmarkRunEvidenceReport("trace-agg-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records))
        assertEquals(listOf("trace-a", "trace-b"), aggregate.sourceScenarioIds)
    }

    @Test
    fun `false positive is excluded from successful ad block count`() {
        val records = listOf(record("fp", BenchmarkClassification.FALSE_POSITIVE))
        val aggregate = BenchmarkEvidenceAggregator.aggregate(BenchmarkRunEvidenceReport("fp-agg-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records))
        assertEquals(0, aggregate.successfulBlocks)
        assertEquals(1, aggregate.falsePositives)
    }

    @Test
    fun `blocked and write accepted without external evidence do not count as successful`() {
        val records = listOf(
            BenchmarkScenarioEvidenceRecord(
                runId = "unconfirmed-agg-run",
                scenarioId = "unconfirmed",
                catalogVersion = AD_TRACKER_SCENARIO_CATALOG_VERSION,
                observation = BenchmarkObservation.DETECTED,
                policyDecision = BenchmarkPolicyResult.BLOCKED,
                localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
                externalResult = BenchmarkExternalResult.UNDETERMINED,
                classification = BenchmarkClassification.INCONCLUSIVE,
                evidence = BenchmarkEvidence(),
                traceIds = listOf("unconfirmed")
            )
        )
        val aggregate = BenchmarkEvidenceAggregator.aggregate(BenchmarkRunEvidenceReport("unconfirmed-agg-run", AD_TRACKER_SCENARIO_CATALOG_VERSION, records))
        assertEquals(0, aggregate.successfulBlocks)
        assertEquals(1, aggregate.inconclusive)
    }
}
