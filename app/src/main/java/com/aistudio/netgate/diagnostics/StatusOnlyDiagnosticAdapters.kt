package com.aistudio.netgate.diagnostics

/**
 * Sources without structured diagnostic evidence in this foundation.
 * They report honest limitations: no collected events.
 */
class DnsDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source = DiagnosticEvidenceSource.DNS
    override fun collect(): List<DiagnosticEvidenceEvent> = emptyList()
    override fun status() = DiagnosticSourceStatus(source = source, configured = null, active = null, operational = null, observing = null, enforcing = null)
}

class FirewallDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source = DiagnosticEvidenceSource.FIREWALL
    override fun collect(): List<DiagnosticEvidenceEvent> = emptyList()
    override fun status() = DiagnosticSourceStatus(source = source, configured = null, active = null, operational = null, observing = null, enforcing = null)
}

class VpnDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source = DiagnosticEvidenceSource.VPN
    override fun collect(): List<DiagnosticEvidenceEvent> = emptyList()
    override fun status() = DiagnosticSourceStatus(source = source, configured = null, active = null, operational = null, observing = null, enforcing = null)
}

class DpiDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source = DiagnosticEvidenceSource.DPI
    override fun collect(): List<DiagnosticEvidenceEvent> = emptyList()
    override fun status() = DiagnosticSourceStatus(source = source, configured = null, active = null, operational = null, observing = null, enforcing = null)
}

class HotspotDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source = DiagnosticEvidenceSource.HOTSPOT
    override fun collect(): List<DiagnosticEvidenceEvent> = emptyList()
    override fun status() = DiagnosticSourceStatus(source = source, configured = null, active = null, operational = null, observing = null, enforcing = null)
}