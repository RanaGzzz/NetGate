package com.aistudio.netgate.testcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreatCapabilityAssessmentTest {

    private val catalog = ThreatCapabilityCatalog.all

    @Test
    fun `catalog has a positive version and stable unique IDs`() {
        assertTrue(THREAT_CAPABILITY_CATALOG_VERSION > 0)
        assertEquals(10, catalog.size)
        val ids = catalog.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(catalog.all { it.catalogVersion == THREAT_CAPABILITY_CATALOG_VERSION })
    }

    @Test
    fun `catalog covers both threat categories with five scenarios each`() {
        assertEquals(5, catalog.count { it.category == ThreatCategory.MALWARE })
        assertEquals(5, catalog.count { it.category == ThreatCategory.PHISHING })
        assertEquals(10, catalog.map { it.indicatorType }.toSet().size)
    }

    @Test
    fun `all ten scenarios are classified UNSUPPORTED with a meaningful reason`() {
        val records = catalog.map { ThreatCapabilityAssessment.assess(it) }
        assertEquals(10, records.size)
        for (record in records) {
            assertEquals(ThreatDetectionResult.UNSUPPORTED, record.result)
            assertNotNull(record.unsupportedReason)
            assertTrue(record.unsupportedReason!!.isNotBlank())
            assertFalse(record.evidenceComplete)
            assertNull(record.detectionSource)
        }
    }

    @Test
    fun `NOT_DETECTED is not used for unsupported capabilities`() {
        val records = catalog.map { ThreatCapabilityAssessment.assess(it) }
        assertTrue(records.none { it.result == ThreatDetectionResult.NOT_DETECTED })
        assertEquals(
            ThreatDetectionResult.UNSUPPORTED,
            ThreatCapabilityAssessment.classify(catalog.first(), detectorAvailable = false)
        )
    }

    @Test
    fun `no synthetic scenario produces DETECTED`() {
        val records = catalog.map { ThreatCapabilityAssessment.assess(it) }
        assertTrue(records.none { it.result == ThreatDetectionResult.DETECTED })
    }

    @Test
    fun `classification requires a genuine detector and complete evidence`() {
        val scenario = catalog.first()
        assertEquals(
            ThreatDetectionResult.UNSUPPORTED,
            ThreatCapabilityAssessment.classify(scenario, detectorAvailable = false)
        )
        assertEquals(
            ThreatDetectionResult.INCONCLUSIVE,
            ThreatCapabilityAssessment.classify(
                scenario,
                detectorAvailable = true,
                detectorRecognized = false,
                evidenceComplete = false
            )
        )
        assertEquals(
            ThreatDetectionResult.NOT_DETECTED,
            ThreatCapabilityAssessment.classify(
                scenario,
                detectorAvailable = true,
                detectorRecognized = false,
                evidenceComplete = true
            )
        )
        assertEquals(
            ThreatDetectionResult.DETECTED,
            ThreatCapabilityAssessment.classify(
                scenario,
                detectorAvailable = true,
                detectorRecognized = true,
                evidenceComplete = true
            )
        )
    }

    @Test
    fun `record rejects fabricated detector attribution`() {
        val scenario = catalog.first()
        val record = ThreatCapabilityAssessment.assess(scenario)
        assertNull(record.detectionSource)
        var rejected = false
        try {
            record.copy(result = ThreatDetectionResult.DETECTED, detectionSource = null)
        } catch (expected: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun `report keeps a defensive copy of supplied records`() {
        val source = catalog.map { ThreatCapabilityAssessment.assess(it) }.toMutableList()
        val report = ThreatAssessmentReport.create(
            runId = "run-1",
            catalogVersion = THREAT_CAPABILITY_CATALOG_VERSION,
            records = source
        )
        source.clear()
        assertEquals(10, report.records.size)
        assertEquals(10, report.deduplicatedRecords().size)
    }

    @Test
    fun `aggregation deduplicates records and keeps threat metrics separate`() {
        val records = catalog.map { ThreatCapabilityAssessment.assess(it) }
        val report = ThreatAssessmentReport.create(
            runId = "run-2",
            catalogVersion = THREAT_CAPABILITY_CATALOG_VERSION,
            records = records + records.first()
        )
        val aggregate = ThreatAssessmentAggregator.aggregate(report)
        assertEquals(11, aggregate.totalSourceRecords)
        assertEquals(10, aggregate.totalUniqueRecords)
        assertEquals(10, aggregate.unsupported)
        assertEquals(0, aggregate.detected)
        assertEquals(0, aggregate.notDetected)
        assertEquals(0, aggregate.inconclusive)
        assertEquals(10, aggregate.sourceScenarioIds.toSet().size)
    }

    @Test
    fun `trace ids are defensively copied`() {
        val ids = mutableListOf("one")
        val record = ThreatAssessmentRecord(
            runId = "run-trace",
            scenarioId = "scenario-trace",
            catalogVersion = THREAT_CAPABILITY_CATALOG_VERSION,
            category = ThreatCategory.MALWARE,
            indicatorType = ThreatIndicatorType.MALWARE_SIGNATURE_MARKER,
            syntheticProvenance = "Inert synthetic marker string only.",
            detectionSource = null,
            result = ThreatDetectionResult.UNSUPPORTED,
            evidenceComplete = false,
            unsupportedReason = "No detector exists.",
            traceIds = ids
        )
        ids.add("two")
        assertEquals(listOf("one"), record.traceIds)
        var thrown = false
        try {
            (record.traceIds as MutableList<String>).add("three")
        } catch (e: Exception) {
            thrown = true
        }
        assertTrue(thrown)
        assertEquals(listOf("one"), record.traceIds)
    }

    @Test
    fun `invalid record constructors throw`() {
        val scenario = catalog.first()
        var thrown: Boolean

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "",
                scenarioId = scenario.id,
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = null,
                result = ThreatDetectionResult.UNSUPPORTED,
                evidenceComplete = false,
                unsupportedReason = scenario.capabilityAssessment
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = "",
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = null,
                result = ThreatDetectionResult.UNSUPPORTED,
                evidenceComplete = false,
                unsupportedReason = scenario.capabilityAssessment
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = scenario.id,
                catalogVersion = 0,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = null,
                result = ThreatDetectionResult.UNSUPPORTED,
                evidenceComplete = false,
                unsupportedReason = scenario.capabilityAssessment
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = scenario.id,
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = "",
                detectionSource = null,
                result = ThreatDetectionResult.UNSUPPORTED,
                evidenceComplete = false,
                unsupportedReason = scenario.capabilityAssessment
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = scenario.id,
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = null,
                result = ThreatDetectionResult.UNSUPPORTED,
                evidenceComplete = false,
                unsupportedReason = " "
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = scenario.id,
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = null,
                result = ThreatDetectionResult.NOT_DETECTED,
                evidenceComplete = true,
                unsupportedReason = null
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = scenario.id,
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = "detector",
                result = ThreatDetectionResult.NOT_DETECTED,
                evidenceComplete = false,
                unsupportedReason = null
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = scenario.id,
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = null,
                result = ThreatDetectionResult.DETECTED,
                evidenceComplete = true,
                unsupportedReason = null
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)

        thrown = false
        try {
            ThreatAssessmentRecord(
                runId = "run",
                scenarioId = scenario.id,
                catalogVersion = scenario.catalogVersion,
                category = scenario.category,
                indicatorType = scenario.indicatorType,
                syntheticProvenance = scenario.syntheticProvenance,
                detectionSource = "detector",
                result = ThreatDetectionResult.DETECTED,
                evidenceComplete = false,
                unsupportedReason = null
            )
        } catch (e: IllegalArgumentException) { thrown = true }
        assertTrue(thrown)
    }

    @Test
    fun `threat and adblock aggregates remain separate`() {
        val threatRecords = catalog.map { ThreatCapabilityAssessment.assess(it) }
        val threatReport = ThreatAssessmentReport.create(
            runId = "threat-run",
            catalogVersion = THREAT_CAPABILITY_CATALOG_VERSION,
            records = threatRecords
        )
        val threatAggregate = ThreatAssessmentAggregator.aggregate(threatReport)

        val adblockRecord = com.aistudio.netgate.testcenter.BenchmarkScenarioEvidenceRecord(
            runId = "adblock-run",
            scenarioId = "adblock-scenario",
            catalogVersion = com.aistudio.netgate.testcenter.AD_TRACKER_SCENARIO_CATALOG_VERSION,
            observation = com.aistudio.netgate.testcenter.BenchmarkObservation.DETECTED,
            policyDecision = com.aistudio.netgate.testcenter.BenchmarkPolicyResult.BLOCKED,
            localDeliveryOutcome = com.aistudio.netgate.testcenter.BenchmarkExternalResult.UNDETERMINED,
            externalResult = com.aistudio.netgate.testcenter.BenchmarkExternalResult.UNDETERMINED,
            classification = com.aistudio.netgate.testcenter.BenchmarkClassification.UNSUPPORTED,
            evidence = com.aistudio.netgate.testcenter.BenchmarkEvidence(),
            traceIds = listOf("adblock-scenario")
        )
        val adblockReport = com.aistudio.netgate.testcenter.BenchmarkRunEvidenceReport(
            "adblock-run",
            com.aistudio.netgate.testcenter.AD_TRACKER_SCENARIO_CATALOG_VERSION,
            listOf(adblockRecord)
        )
        val adblockAggregate = com.aistudio.netgate.testcenter.BenchmarkEvidenceAggregator.aggregate(adblockReport)

        assertEquals(10, threatAggregate.totalUniqueRecords)
        assertEquals(1, adblockAggregate.totalUniqueRecords)
        assertEquals(10, threatAggregate.unsupported)
        assertEquals(1, adblockAggregate.unsupported)
        assertEquals(0, threatAggregate.detected)
        assertEquals(0, adblockAggregate.successfulBlocks)
        assertEquals(listOf("threat-malware-signature-marker"), threatAggregate.sourceScenarioIds.take(1))
        assertEquals(listOf("adblock-scenario"), adblockAggregate.sourceScenarioIds)
    }
}
