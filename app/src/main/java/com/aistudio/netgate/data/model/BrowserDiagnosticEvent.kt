package com.aistudio.netgate.data.model

/**
 * Browser diagnostic event types.
 */
enum class BrowserDiagnosticEventType {
    BLOCKED,
    ALLOWED,
    UNSUPPORTED,
    ERROR
}

/**
 * Where browser diagnostic evidence came from.
 */
enum class BrowserDiagnosticEvidenceSource {
    RULE_MATCH,
    EXCEPTION,
    ESSENTIAL_SERVICE,
    COMPILATION,
    ADAPTER,
    UNKNOWN
}

/**
 * Versioned, privacy-conscious diagnostic record for an optional browser
 * integration. It stores normalized hostnames only and never stores URLs,
 * query strings, headers, bodies, cookies, or authentication data.
 */
data class BrowserDiagnosticEvent(
    val schemaVersion: Int = SCHEMA_VERSION,
    val id: Long,
    val timestampMs: Long,
    val browser: BrowserTarget? = null,
    val adapterVersion: Int = 0,
    val type: BrowserDiagnosticEventType,
    val hostname: String = "",
    val resourceType: BrowserResourceType = BrowserResourceType.ANY,
    val reason: String = "",
    val matchedRuleId: String = "",
    val filterListId: String = "",
    val filterListTitle: String = "",
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
    val evidenceSource: BrowserDiagnosticEvidenceSource = BrowserDiagnosticEvidenceSource.UNKNOWN,
    val unsupportedReason: String = "",
    val errorReason: String = ""
) {
    /** Compatibility alias for callers that use event-type naming. */
    val eventType: BrowserDiagnosticEventType get() = type

    /** Compatibility alias for callers that use browser-id naming. */
    val browserId: String get() = browser?.name.orEmpty()

    /** Compatibility alias for callers that use host naming. */
    val host: String get() = hostname

    companion object {
        const val SCHEMA_VERSION = 1
    }
}