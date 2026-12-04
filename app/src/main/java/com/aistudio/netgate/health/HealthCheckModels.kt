package com.aistudio.netgate.health

/** Outcome of one health check. */
enum class HealthSeverity(val label: String) {
    HEALTHY("Healthy"),
    WARNING("Warning"),
    CRITICAL("Critical"),
    NOT_CHECKED("Not checked"),
    NOT_SUPPORTED("Not supported");

    val isProblem: Boolean get() = this == CRITICAL || this == WARNING
}

/** Safe action the user can take from a health item; the UI decides how to route it. */
enum class HealthActionKind {
    ENABLE_FIREWALL,
    NOTIFICATIONS,
    BATTERY_OPTIMIZATION,
    USAGE_ACCESS,
    DNS_SETTINGS,
    DPI_SETTINGS,
    VPN_GUARD,
    SELF_TEST
}

data class HealthAction(val kind: HealthActionKind, val label: String, val target: String? = null)

/**
 * One evaluated check.
 *
 * [explanation] always says what was actually observed, so a preference flag can never be read as
 * proof that a component works.
 */
data class HealthCheckItem(
    val id: String,
    val title: String,
    val severity: HealthSeverity,
    val explanation: String,
    val action: HealthAction? = null
)

data class HealthReport(
    val overall: HealthSeverity,
    val items: List<HealthCheckItem>,
    val checkedAtMs: Long
) {
    fun count(severity: HealthSeverity): Int = items.count { it.severity == severity }

    val actionRequiredCount: Int get() = items.count { it.severity.isProblem }

    /**
     * Healthy only when every applicable check has a positive result. A check that could not run
     * ("not supported") means the assessment cannot claim health, so it downgrades the verdict.
     */
    companion object {
        fun of(items: List<HealthCheckItem>, checkedAtMs: Long): HealthReport {
            val overall = when {
                items.any { it.severity == HealthSeverity.CRITICAL } -> HealthSeverity.CRITICAL
                items.any { it.severity == HealthSeverity.WARNING } -> HealthSeverity.WARNING
                items.any { it.severity == HealthSeverity.NOT_SUPPORTED } -> HealthSeverity.WARNING
                else -> HealthSeverity.HEALTHY
            }
            return HealthReport(overall = overall, items = items, checkedAtMs = checkedAtMs)
        }
    }
}

/**
 * Read-only evidence for the health policy.
 *
 * Every field is either a value NetGate measured at runtime (service/tunnel state, engine counters)
 * or a platform answer (permission, consent, database read). Nothing here is inferred from a
 * preference being switched on.
 */
data class HealthSnapshot(
    val vpnConsentGranted: Boolean,
    val serviceRunning: Boolean,
    val tunnelActive: Boolean,
    val tunnelError: String?,
    val notificationsEnabled: Boolean,
    val batteryOptimizationExempt: Boolean?,
    val usageAccessGranted: Boolean?,
    val deepMonitorEnabled: Boolean,
    val firewallEnabled: Boolean,
    val killSwitchEnabled: Boolean,
    val killSwitchEngaged: Boolean,
    val vpnGuardConnected: Boolean,
    val vpnGuardPausedFirewall: Boolean,
    val vpnGuardError: String?,
    val websiteFilterEnabled: Boolean,
    val adBlockerEnabled: Boolean,
    val loadedAdDomains: Int,
    val dnsQueriesObserved: Long,
    val dohEnabled: Boolean,
    val strictPrivateDns: Boolean,
    val dpiModeActive: Boolean,
    val httpsProxyActive: Boolean,
    val hotspotEnabled: Boolean,
    val hotspotRunning: Boolean,
    val hotspotError: String?,
    val databaseReadable: Boolean?,
    val activeWifiTimerExpiresAtMs: Long,
    val globalWifiLocked: Boolean,
    val profileLockSsid: String,
    val configuredBlockingSsids: Set<String>,
    val automationEnabled: Boolean,
    val automationOwnsLock: Boolean,
    val nowMs: Long = System.currentTimeMillis()
)
