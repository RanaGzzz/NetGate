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
}
