package com.aistudio.netgate.diagnostics

/**
 * Independent source health states. Unknown stays null/unknown.
 */
data class DiagnosticSourceStatus(
    val source: DiagnosticEvidenceSource,
    val configured: Boolean? = null,
    val active: Boolean? = null,
    val operational: Boolean? = null,
    val observing: Boolean? = null,
    val enforcing: Boolean? = null
)