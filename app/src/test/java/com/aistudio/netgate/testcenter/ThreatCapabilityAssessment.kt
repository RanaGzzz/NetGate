package com.aistudio.netgate.testcenter

/**
 * Test-only synthetic threat capability assessment.
 *
 * This model records whether NetGate has a genuine detection capability for a
 * synthetic indicator. It is not a malware or phishing detector and it never
 * changes production enforcement behavior.
 */
enum class ThreatCategory {
    MALWARE,
    PHISHING
}

enum class ThreatIndicatorType {
    MALWARE_SIGNATURE_MARKER,
    MALWARE_FILE_METADATA,
    SUSPICIOUS_DOWNLOAD_METADATA,
    COMMAND_AND_CONTROL_HOSTNAME,
    INERT_PAYLOAD_MARKER,
    PHISHING_LOGIN_URL,
    LOOKALIKE_DOMAIN,
    CREDENTIAL_HARVESTING_METADATA,
    SUSPICIOUS_EMAIL_LINK_METADATA,
    REDIRECT_CHAIN_METADATA
}

enum class ThreatDetectionResult {
    DETECTED,
    NOT_DETECTED,
    UNSUPPORTED,
    INCONCLUSIVE
}

data class ThreatScenario(
    val id: String,
    val category: ThreatCategory,
    val indicatorType: ThreatIndicatorType,
    val syntheticProvenance: String,
    val catalogVersion: Int = THREAT_CAPABILITY_CATALOG_VERSION,
    val capabilityAssessment: String
) {
    init {
        require(id.isNotBlank()) { "Scenario id must not be blank." }
        require(syntheticProvenance.isNotBlank()) { "Synthetic provenance must not be blank." }
        require(capabilityAssessment.isNotBlank()) { "Capability assessment must not be blank." }
        require(catalogVersion > 0) { "Catalog version must be positive." }
    }
}

const val THREAT_CAPABILITY_CATALOG_VERSION: Int = 1

object ThreatCapabilityCatalog {
    val all: List<ThreatScenario> = listOf(
        ThreatScenario(
            id = "threat-malware-signature-marker",
            category = ThreatCategory.MALWARE,
            indicatorType = ThreatIndicatorType.MALWARE_SIGNATURE_MARKER,
            syntheticProvenance = "Inert synthetic marker string only; no real malware or payload.",
            capabilityAssessment = "No antivirus or malware signature detection engine exists."
        ),
        ThreatScenario(
            id = "threat-malware-file-metadata",
            category = ThreatCategory.MALWARE,
            indicatorType = ThreatIndicatorType.MALWARE_FILE_METADATA,
            syntheticProvenance = "Synthetic file metadata only; no file was created or scanned.",
            capabilityAssessment = "No file scanning or executable analysis exists."
        ),
        ThreatScenario(
            id = "threat-malware-download-metadata",
            category = ThreatCategory.MALWARE,
            indicatorType = ThreatIndicatorType.SUSPICIOUS_DOWNLOAD_METADATA,
            syntheticProvenance = "Synthetic download metadata only; no download occurred.",
            capabilityAssessment = "No download inspection capability exists."
        ),
        ThreatScenario(
            id = "threat-malware-command-and-control-hostname",
            category = ThreatCategory.MALWARE,
            indicatorType = ThreatIndicatorType.COMMAND_AND_CONTROL_HOSTNAME,
            syntheticProvenance = "Reserved synthetic hostname metadata only (c2.example.test); no DNS query or connection was made.",
            capabilityAssessment = "A configured hostname block is policy enforcement, not malware detection."
        ),
        ThreatScenario(
            id = "threat-malware-inert-payload-marker",
            category = ThreatCategory.MALWARE,
            indicatorType = ThreatIndicatorType.INERT_PAYLOAD_MARKER,
            syntheticProvenance = "Inert marker string only; no payload was executed.",
            capabilityAssessment = "No payload scanning or execution analysis exists."
        ),
        ThreatScenario(
            id = "threat-phishing-login-url",
            category = ThreatCategory.PHISHING,
            indicatorType = ThreatIndicatorType.PHISHING_LOGIN_URL,
            syntheticProvenance = "Synthetic URL metadata only; no page was opened.",
            capabilityAssessment = "No URL reputation or phishing-page detection exists."
        ),
        ThreatScenario(
            id = "threat-phishing-lookalike-domain",
            category = ThreatCategory.PHISHING,
            indicatorType = ThreatIndicatorType.LOOKALIKE_DOMAIN,
            syntheticProvenance = "Synthetic lookalike hostname metadata only (login.example.test).",
            capabilityAssessment = "No lookalike or brand-impersonation detection exists."
        ),
        ThreatScenario(
            id = "threat-phishing-credential-harvesting-metadata",
            category = ThreatCategory.PHISHING,
            indicatorType = ThreatIndicatorType.CREDENTIAL_HARVESTING_METADATA,
            syntheticProvenance = "Synthetic credential-harvesting indicator metadata only; no credentials were used.",
            capabilityAssessment = "No credential-harvesting detection exists."
        ),
        ThreatScenario(
            id = "threat-phishing-suspicious-email-link-metadata",
            category = ThreatCategory.PHISHING,
            indicatorType = ThreatIndicatorType.SUSPICIOUS_EMAIL_LINK_METADATA,
            syntheticProvenance = "Synthetic email-link metadata only; no email was processed.",
            capabilityAssessment = "No email or link scanning exists."
        ),
        ThreatScenario(
            id = "threat-phishing-redirect-chain-metadata",
            category = ThreatCategory.PHISHING,
            indicatorType = ThreatIndicatorType.REDIRECT_CHAIN_METADATA,
            syntheticProvenance = "Synthetic redirect-chain metadata only; no navigation occurred.",
            capabilityAssessment = "No redirect-chain inspection exists."
        )
    )
}

object ThreatCapabilityAssessment {
    /**
     * Classifies a scenario from explicit, caller-supplied evidence.
     *
     * Current NetGate has no threat detection component, so the catalog
     * assessment uses [ThreatDetectionResult.UNSUPPORTED]. The function is
     * retained to make the result semantics testable without implying a
     * detector.
     */
    fun classify(
        scenario: ThreatScenario,
        detectorAvailable: Boolean,
        detectorRecognized: Boolean = false,
        evidenceComplete: Boolean = false
    ): ThreatDetectionResult {
        if (!detectorAvailable) return ThreatDetectionResult.UNSUPPORTED
        if (!evidenceComplete) return ThreatDetectionResult.INCONCLUSIVE
        return if (detectorRecognized) {
            ThreatDetectionResult.DETECTED
        } else {
            ThreatDetectionResult.NOT_DETECTED
        }
    }

    fun assess(scenario: ThreatScenario): ThreatAssessmentRecord {
        return ThreatAssessmentRecord(
            runId = "threat-capability-assessment",
            scenarioId = scenario.id,
            catalogVersion = scenario.catalogVersion,
            category = scenario.category,
            indicatorType = scenario.indicatorType,
            syntheticProvenance = scenario.syntheticProvenance,
            detectionSource = null,
            result = ThreatDetectionResult.UNSUPPORTED,
            evidenceComplete = false,
            unsupportedReason = scenario.capabilityAssessment,
            traceIds = emptyList()
        )
    }
}

data class ThreatAssessmentRecord private constructor(
    val runId: String,
    val scenarioId: String,
    val catalogVersion: Int,
    val category: ThreatCategory,
    val indicatorType: ThreatIndicatorType,
    val syntheticProvenance: String,
    val detectionSource: String?,
    val result: ThreatDetectionResult,
    val evidenceComplete: Boolean,
    val unsupportedReason: String?,
    val traceIds: List<String>
) {
    constructor(
        runId: String,
        scenarioId: String,
        catalogVersion: Int,
        category: ThreatCategory,
        indicatorType: ThreatIndicatorType,
        syntheticProvenance: String,
        detectionSource: String?,
        result: ThreatDetectionResult,
        evidenceComplete: Boolean,
        unsupportedReason: String?,
        traceIds: Iterable<String> = emptyList()
    ) : this(
        runId,
        scenarioId,
        catalogVersion,
        category,
        indicatorType,
        syntheticProvenance,
        detectionSource,
        result,
        evidenceComplete,
        unsupportedReason,
        listOf(*traceIds.toList().toTypedArray())
    )

    init {
        require(runId.isNotBlank()) { "Run ID must not be blank." }
        require(scenarioId.isNotBlank()) { "Scenario ID must not be blank." }
        require(catalogVersion > 0) { "Catalog version must be positive." }
        require(syntheticProvenance.isNotBlank()) { "Synthetic provenance must not be blank." }
        when (result) {
            ThreatDetectionResult.DETECTED -> {
                require(!detectionSource.isNullOrBlank()) { "DETECTED requires a detection source." }
                require(evidenceComplete) { "DETECTED requires complete evidence." }
            }
            ThreatDetectionResult.NOT_DETECTED -> {
                require(!detectionSource.isNullOrBlank()) { "NOT_DETECTED requires an evaluated detector." }
                require(evidenceComplete) { "NOT_DETECTED requires complete evidence." }
            }
            ThreatDetectionResult.UNSUPPORTED -> {
                require(!unsupportedReason.isNullOrBlank()) { "UNSUPPORTED requires a reason." }
            }
            ThreatDetectionResult.INCONCLUSIVE -> Unit
        }
    }
}

class ThreatAssessmentReport private constructor(
    val runId: String,
    val catalogVersion: Int,
    val records: List<ThreatAssessmentRecord>
) {
    init {
        require(runId.isNotBlank()) { "Run ID must not be blank." }
        require(catalogVersion > 0) { "Catalog version must be positive." }
    }

    fun deduplicatedRecords(): List<ThreatAssessmentRecord> {
        val seen = linkedSetOf<ThreatAssessmentRecord>()
        return records.filter { seen.add(it) }
    }

    companion object {
        fun create(
            runId: String,
            catalogVersion: Int,
            records: Iterable<ThreatAssessmentRecord>
        ): ThreatAssessmentReport {
            return ThreatAssessmentReport(
                runId = runId,
                catalogVersion = catalogVersion,
                records = listOf(*records.toList().toTypedArray())
            )
        }
    }
}

data class ThreatAssessmentAggregate(
    val runId: String,
    val catalogVersion: Int,
    val totalSourceRecords: Int,
    val totalUniqueRecords: Int,
    val detected: Int,
    val notDetected: Int,
    val unsupported: Int,
    val inconclusive: Int,
    val sourceScenarioIds: List<String>
)

object ThreatAssessmentAggregator {
    fun aggregate(report: ThreatAssessmentReport): ThreatAssessmentAggregate {
        val records = report.deduplicatedRecords()
        return ThreatAssessmentAggregate(
            runId = report.runId,
            catalogVersion = report.catalogVersion,
            totalSourceRecords = report.records.size,
            totalUniqueRecords = records.size,
            detected = records.count { it.result == ThreatDetectionResult.DETECTED },
            notDetected = records.count { it.result == ThreatDetectionResult.NOT_DETECTED },
            unsupported = records.count { it.result == ThreatDetectionResult.UNSUPPORTED },
            inconclusive = records.count { it.result == ThreatDetectionResult.INCONCLUSIVE },
            sourceScenarioIds = records.map { it.scenarioId }
        )
    }
}
