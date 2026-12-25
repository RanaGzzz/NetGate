package com.aistudio.netgate.diagnostics

object DiagnosticSourceAdapters {
    fun all(): List<DiagnosticSourceAdapter> = listOf(
        AdBlockDiagnosticSourceAdapter(),
        SniDiagnosticSourceAdapter(),
        DnsDiagnosticSourceAdapter(),
        FirewallDiagnosticSourceAdapter(),
        VpnDiagnosticSourceAdapter(),
        DpiDiagnosticSourceAdapter(),
        HotspotDiagnosticSourceAdapter()
    )
}