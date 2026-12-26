package com.aistudio.netgate.diagnostics

enum class DiagnosticDecision {
    ALLOWED,
    BLOCKED,
    PASSTHROUGH,
    REWRITTEN,
    UNKNOWN,
    UNAVAILABLE
}