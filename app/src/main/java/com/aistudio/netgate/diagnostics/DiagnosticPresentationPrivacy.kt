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
    private const val REDACTED = "[redacted]"

    fun redact(value: String?, privacy: DiagnosticPresentationPrivacy): String {
        if (value.isNullOrBlank()) return "unavailable"
        return if (privacy == DiagnosticPresentationPrivacy.DETAILED) value else REDACTED
    }

    fun domain(value: String?, privacy: DiagnosticPresentationPrivacy): String =
        redact(value, privacy)

    fun matchedRule(value: String?, privacy: DiagnosticPresentationPrivacy): String =
        redact(value, privacy)

    fun ruleIdentity(value: String?, privacy: DiagnosticPresentationPrivacy): String =
        redact(value, privacy)

    fun attributedApp(value: String?, privacy: DiagnosticPresentationPrivacy): String =
        redact(value, privacy)

    fun exception(value: String?, privacy: DiagnosticPresentationPrivacy): String =
        redact(value, privacy)

    fun rationale(value: String?, privacy: DiagnosticPresentationPrivacy): String =
        redact(value, privacy)

    fun timelineDetail(value: String?, privacy: DiagnosticPresentationPrivacy): String =
        redact(value, privacy)
}
