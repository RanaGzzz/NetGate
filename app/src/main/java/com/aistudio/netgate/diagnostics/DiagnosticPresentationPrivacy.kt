package com.aistudio.netgate.diagnostics

/**
 * On-screen privacy profile for diagnostic explanations.
 *
 * DEFAULT is mandatory and never persists across sessions.
 * DETAILED requires explicit user action.
 */
enum class DiagnosticPresentationPrivacy {
    DEFAULT,
    DETAILED
}

/**
 * Centralized redaction for identifying diagnostic values on screen.
 * Underlying evidence is never mutated.
 */
object DiagnosticPresentationRedactor {
    fun matchedRule(value: String?, privacy: DiagnosticPresentationPrivacy): String {
        if (value.isNullOrBlank()) return "unavailable"
        return if (privacy == DiagnosticPresentationPrivacy.DETAILED) value else "[redacted]"
    }

    fun app(value: String?, privacy: DiagnosticPresentationPrivacy): String {
        if (value.isNullOrBlank()) return "unknown"
        return if (privacy == DiagnosticPresentationPrivacy.DETAILED) value else "[redacted]"
    }
}
