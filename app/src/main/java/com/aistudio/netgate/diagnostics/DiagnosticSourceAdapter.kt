package com.aistudio.netgate.diagnostics

interface DiagnosticSourceAdapter {
    val source: DiagnosticEvidenceSource
    fun collect(): List<DiagnosticEvidenceEvent>
    fun status(): DiagnosticSourceStatus
}