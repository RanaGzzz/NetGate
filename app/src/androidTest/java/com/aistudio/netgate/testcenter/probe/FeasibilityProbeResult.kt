package com.aistudio.netgate.testcenter.probe

enum class VpnConsentState {
    CONSENT_ALREADY_AVAILABLE,
    CONSENT_REQUIRED,
    CONSENT_STATE_UNAVAILABLE,
    PROBE_ERROR
}

enum class ServiceReadinessState {
    SERVICE_NOT_RUNNING,
    SERVICE_READY,
    TUN_ACTIVE,
    STATE_UNAVAILABLE,
    PROBE_ERROR
}

data class FeasibilityProbeResult(
    val vpnConsentState: VpnConsentState,
    val serviceReadinessState: ServiceReadinessState,
    val tunActive: Boolean,
    val httpReachable: Boolean,
    val httpsReachable: Boolean,
    val httpServerReceiptFound: Boolean,
    val httpsServerReceiptFound: Boolean,
    val cleanupCompleted: Boolean
)
