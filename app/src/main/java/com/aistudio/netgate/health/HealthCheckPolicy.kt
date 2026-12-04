package com.aistudio.netgate.health

/**
 * Pure health policy: [HealthSnapshot] in, [HealthReport] out.
 *
 * Two rules hold for every item:
 * 1. A component is only healthy on a positive runtime signal (tunnel active, engine counters moved,
 *    proxy listening, database read succeeded). A preference being on, or a service object
 *    existing, is never enough.
 * 2. Anything the platform cannot expose is reported as NOT_SUPPORTED and never as healthy.
 *
 * No check performs I/O or changes state; the collector gathers the snapshot, this decides.
 */
object HealthCheckPolicy {

    private const val TIMER_GRACE_MS = 60_000L

    fun evaluate(snapshot: HealthSnapshot): HealthReport {
        val items = listOf(
            vpnConsent(snapshot),
            tunnel(snapshot),
            notifications(snapshot),
            batteryOptimization(snapshot),
            usageAccess(snapshot),
            dnsAndFiltering(snapshot),
            adFiltering(snapshot),
            dpi(snapshot),
            hotspot(snapshot),
            vpnGuard(snapshot),
            killSwitch(snapshot),
            database(snapshot),
            automation(snapshot)
        )
        return HealthReport.of(items, checkedAtMs = snapshot.nowMs)
    }

    private fun vpnConsent(snapshot: HealthSnapshot): HealthCheckItem = HealthCheckItem(
        id = "vpn-consent",
        title = "VPN authorization",
        severity = if (snapshot.vpnConsentGranted) HealthSeverity.HEALTHY else HealthSeverity.CRITICAL,
        explanation = if (snapshot.vpnConsentGranted) {
            "Android has granted NetGate the VPN permission."
        } else {
            "Android has not granted the VPN permission, so no tunnel can start."
        },
        action = if (snapshot.vpnConsentGranted) null
        else HealthAction(HealthActionKind.ENABLE_FIREWALL, "Grant consent")
    )

    private fun tunnel(snapshot: HealthSnapshot): HealthCheckItem {
        val (severity, explanation, action) = when {
            snapshot.tunnelError != null -> Triple(
                HealthSeverity.CRITICAL,
                "The last tunnel attempt failed: ${snapshot.tunnelError}",
                HealthAction(HealthActionKind.ENABLE_FIREWALL, "Retry tunnel")
            )
            // A preference saying "enabled" is not a tunnel: require the service to actually run.
            snapshot.firewallEnabled && !snapshot.serviceRunning -> Triple(
                HealthSeverity.CRITICAL,
                "Firewall is enabled, but the NetGate service is not running. Rules are not being enforced.",
                HealthAction(HealthActionKind.ENABLE_FIREWALL, "Start firewall")
            )
            snapshot.serviceRunning && !snapshot.tunnelActive -> Triple(
                HealthSeverity.WARNING,
                "The service is running without an active tunnel. It may still be establishing; if this persists, traffic is not filtered.",
                null
            )
            snapshot.serviceRunning && snapshot.tunnelActive -> Triple(
                HealthSeverity.HEALTHY,
                "The service is running and the TUN interface is active.",
                null
            )
            else -> Triple(
                HealthSeverity.NOT_CHECKED,
                "Firewall is off, so there is no tunnel to verify.",
                null
            )
        }
        return HealthCheckItem("tunnel", "Firewall & tunnel", severity, explanation, action)
    }

    private fun notifications(snapshot: HealthSnapshot): HealthCheckItem = HealthCheckItem(
        id = "notifications",
        title = "Notification readiness",
        severity = if (snapshot.notificationsEnabled) HealthSeverity.HEALTHY else HealthSeverity.WARNING,
        explanation = if (snapshot.notificationsEnabled) {
            "Notifications are allowed, so the foreground-service notice and alerts can appear."
        } else {
            "Notifications are blocked. The foreground-service notice and protection alerts cannot be shown."
        },
        action = if (snapshot.notificationsEnabled) null
        else HealthAction(HealthActionKind.NOTIFICATIONS, "Open settings")
    )

    private fun batteryOptimization(snapshot: HealthSnapshot): HealthCheckItem {
        val severity = when (snapshot.batteryOptimizationExempt) {
            true -> HealthSeverity.HEALTHY
            false -> HealthSeverity.WARNING
            null -> HealthSeverity.NOT_SUPPORTED
        }
        val explanation = when (snapshot.batteryOptimizationExempt) {
            true -> "NetGate is exempt from battery optimization, so Android is less likely to stop it."
            false -> "Battery optimization can pause the firewall or monitor when the screen is off."
            null -> "This Android build does not report battery-optimization state to apps."
        }
        return HealthCheckItem(
            id = "battery",
            title = "Background service readiness",
            severity = severity,
            explanation = explanation,
            action = if (snapshot.batteryOptimizationExempt == false) {
                HealthAction(HealthActionKind.BATTERY_OPTIMIZATION, "Request exemption")
            } else {
                null
            }
        )
    }

    private fun usageAccess(snapshot: HealthSnapshot): HealthCheckItem {
        val severity = when {
            snapshot.usageAccessGranted == null -> HealthSeverity.NOT_SUPPORTED
            snapshot.usageAccessGranted -> HealthSeverity.HEALTHY
            snapshot.deepMonitorEnabled -> HealthSeverity.WARNING
            else -> HealthSeverity.NOT_CHECKED
        }
        val explanation = when {
            snapshot.usageAccessGranted == null ->
                "Android did not expose the usage-access app-op on this device."
            snapshot.usageAccessGranted ->
                "Usage access is granted, so per-app usage and connection monitoring work."
            snapshot.deepMonitorEnabled ->
                "Deep monitor is on but usage access is missing, so per-app usage and sites stay empty."
            else -> "Deep monitor is off and usage access is not granted; per-app detail will be limited."
        }
        return HealthCheckItem(
            id = "usage-access",
            title = "Usage access",
            severity = severity,
            explanation = explanation,
            action = if (snapshot.usageAccessGranted == false) {
                HealthAction(HealthActionKind.USAGE_ACCESS, "Grant access")
            } else {
                null
            }
        )
    }

    private fun dnsAndFiltering(snapshot: HealthSnapshot): HealthCheckItem {
        val filteringEnabled = snapshot.websiteFilterEnabled || snapshot.adBlockerEnabled || snapshot.dohEnabled
        val (severity, explanation, action) = when {
            !filteringEnabled -> Triple(
                HealthSeverity.NOT_CHECKED,
                "DNS filtering and DoH are off, so there is no resolver path to verify.",
                null
            )
            !snapshot.tunnelActive -> Triple(
                HealthSeverity.CRITICAL,
                "Filtering is enabled, but the tunnel is down. DNS requests bypass NetGate.",
                HealthAction(HealthActionKind.ENABLE_FIREWALL, "Start firewall")
            )
            snapshot.strictPrivateDns -> Triple(
                HealthSeverity.WARNING,
                "System Private DNS has a hostname configured, which can resolve names outside NetGate's filter.",
                HealthAction(HealthActionKind.DNS_SETTINGS, "Review DNS")
            )
            snapshot.dnsQueriesObserved <= 0L -> Triple(
                HealthSeverity.WARNING,
                "The tunnel is up, but no DNS queries have been observed, so the resolver path is not yet confirmed.",
                null
            )
            else -> Triple(
                HealthSeverity.HEALTHY,
                "The tunnel is up and ${snapshot.dnsQueriesObserved} DNS queries were handled by the resolver.",
                null
            )
        }
        return HealthCheckItem("dns-filtering", "DNS & filtering", severity, explanation, action)
    }

    private fun adFiltering(snapshot: HealthSnapshot): HealthCheckItem {
        val (severity, explanation) = when {
            !snapshot.adBlockerEnabled -> HealthSeverity.NOT_CHECKED to
                "Ad filtering is off."
            !snapshot.tunnelActive -> HealthSeverity.CRITICAL to
                "Ad filtering is enabled, but the tunnel is down, so nothing is filtered."
            snapshot.loadedAdDomains <= 0 -> HealthSeverity.WARNING to
                "Ad filtering is enabled, but no filter list is loaded yet. Ads are not being blocked."
            else -> HealthSeverity.HEALTHY to
                "Filter lists are loaded (${snapshot.loadedAdDomains} domains) and the tunnel enforces them."
        }
        return HealthCheckItem(
            id = "ad-filtering",
            title = "Ad & tracker filtering",
            severity = severity,
            explanation = explanation,
            action = if (severity.isProblem) HealthAction(HealthActionKind.SELF_TEST, "Run tests", "Ad lists") else null
        )
    }

    private fun dpi(snapshot: HealthSnapshot): HealthCheckItem {
        val (severity, explanation) = when {
            !snapshot.dpiModeActive -> HealthSeverity.NOT_CHECKED to
                "DPI bypass is off."
            !snapshot.tunnelActive -> HealthSeverity.CRITICAL to
                "DPI bypass is enabled, but the tunnel is down, so the engine is not running."
            !snapshot.httpsProxyActive -> HealthSeverity.WARNING to
                "DPI bypass is enabled, but the local HTTPS proxy is not listening. TLS rewriting cannot work."
            else -> HealthSeverity.HEALTHY to
                "The DPI engine is active inside an established tunnel with its HTTPS proxy listening."
        }
        return HealthCheckItem(
            id = "dpi",
            title = "DPI bypass",
            severity = severity,
            explanation = explanation,
            action = if (severity.isProblem) HealthAction(HealthActionKind.DPI_SETTINGS, "Configure") else null
        )
    }

    private fun hotspot(snapshot: HealthSnapshot): HealthCheckItem {
        val (severity, explanation) = when {
            !snapshot.hotspotEnabled -> HealthSeverity.NOT_CHECKED to
                "Hotspot proxy sharing is off."
            snapshot.hotspotError != null -> HealthSeverity.WARNING to
                "Hotspot proxy reported: ${snapshot.hotspotError}"
            snapshot.hotspotRunning -> HealthSeverity.HEALTHY to
                "The hotspot proxy is listening and relaying shared traffic."
            else -> HealthSeverity.WARNING to
                "Hotspot sharing is enabled, but the proxy is not running. Connected clients are not being filtered."
        }
        return HealthCheckItem("hotspot", "Hotspot proxy", severity, explanation)
    }

    private fun vpnGuard(snapshot: HealthSnapshot): HealthCheckItem {
        val (severity, explanation, action) = when {
            snapshot.vpnGuardError != null -> Triple(
                HealthSeverity.WARNING,
                "VPN Guard reported: ${snapshot.vpnGuardError}",
                HealthAction(HealthActionKind.VPN_GUARD, "Open VPN")
            )
            snapshot.vpnGuardPausedFirewall -> Triple(
                HealthSeverity.WARNING,
                "VPN Guard holds the system VPN slot, so NetGate's own firewall is paused. Only one VPN can route traffic.",
                HealthAction(HealthActionKind.VPN_GUARD, "Manage VPN")
            )
            snapshot.vpnGuardConnected -> Triple(
                HealthSeverity.HEALTHY,
                "VPN Guard is connected and reports an active tunnel.",
                null
            )
            else -> Triple(
                HealthSeverity.NOT_CHECKED,
                "No VPN Guard tunnel is connected.",
                null
            )
        }
        return HealthCheckItem("vpn-guard", "VPN Guard & VPN slot", severity, explanation, action)
    }

    private fun killSwitch(snapshot: HealthSnapshot): HealthCheckItem {
        val (severity, explanation, action) = when {
            !snapshot.killSwitchEnabled -> Triple(
                HealthSeverity.NOT_CHECKED,
                "The kill switch is off.",
                null
            )
            snapshot.killSwitchEngaged -> Triple(
                HealthSeverity.WARNING,
                "The kill switch is engaged, so all traffic is blocked until protection is restored.",
                HealthAction(HealthActionKind.ENABLE_FIREWALL, "Restore protection")
            )
            !snapshot.firewallEnabled -> Triple(
                HealthSeverity.WARNING,
                "The kill switch is enabled but the firewall is off, so a tunnel drop will not be contained.",
                HealthAction(HealthActionKind.ENABLE_FIREWALL, "Start firewall")
            )
            snapshot.tunnelActive -> Triple(
                HealthSeverity.HEALTHY,
                "The kill switch is enabled and the tunnel is up.",
                null
            )
            else -> Triple(
                HealthSeverity.WARNING,
                "The kill switch is enabled but no tunnel is active.",
                null
            )
        }
        return HealthCheckItem("kill-switch", "Kill switch & configuration", severity, explanation, action)
    }

    private fun database(snapshot: HealthSnapshot): HealthCheckItem {
        val severity = when (snapshot.databaseReadable) {
            true -> HealthSeverity.HEALTHY
            false -> HealthSeverity.CRITICAL
            null -> HealthSeverity.NOT_SUPPORTED
        }
        val explanation = when (snapshot.databaseReadable) {
            true -> "The rule database opened and its schema version was readable."
            false -> "The rule database could not be opened. Rules and timers may not be enforced."
            null -> "The database could not be verified on this device state."
        }
        return HealthCheckItem(
            id = "database",
            title = "Database & configuration",
            severity = severity,
            explanation = explanation,
            action = if (snapshot.databaseReadable == false) {
                HealthAction(HealthActionKind.SELF_TEST, "Run tests", "Database")
            } else {
                null
            }
        )
    }

    private fun automation(snapshot: HealthSnapshot): HealthCheckItem {
        val timerArmed = snapshot.activeWifiTimerExpiresAtMs > snapshot.nowMs
        val timerExpired = snapshot.activeWifiTimerExpiresAtMs in 1..(snapshot.nowMs - TIMER_GRACE_MS)
        val marker = snapshot.profileLockSsid.trim()
        val markerIsKnown = marker.isNotEmpty() &&
            snapshot.configuredBlockingSsids.any { it.equals(marker, ignoreCase = true) }
        val (severity, explanation, action) = when {
            timerExpired -> Triple(
                HealthSeverity.WARNING,
                "A Wi-Fi lock timer expired but was not cleared, so the lock may stay on.",
                HealthAction(HealthActionKind.SELF_TEST, "Run tests")
            )
            marker.isNotEmpty() && !snapshot.globalWifiLocked -> Triple(
                HealthSeverity.WARNING,
                "A saved-network profile is recorded as owning the Wi-Fi lock, but the lock is off.",
                null
            )
            marker.isNotEmpty() && !markerIsKnown -> Triple(
                HealthSeverity.WARNING,
                "The Wi-Fi lock is owned by a profile that no longer exists.",
                null
            )
            snapshot.automationOwnsLock && !snapshot.globalWifiLocked -> Triple(
                HealthSeverity.WARNING,
                "Wi-Fi automation believes it holds the lock, but the lock is off.",
                null
            )
            timerArmed -> Triple(
                HealthSeverity.HEALTHY,
                "A Wi-Fi lock timer is armed and will fire in " +
                    "${((snapshot.activeWifiTimerExpiresAtMs - snapshot.nowMs) / 60_000L).coerceAtLeast(1L)} min.",
                null
            )
            snapshot.automationEnabled -> Triple(
                HealthSeverity.HEALTHY,
                "The Wi-Fi automation rule is enabled and reports a consistent state.",
                null
            )
            marker.isNotEmpty() -> Triple(
                HealthSeverity.HEALTHY,
                "A saved-network profile currently owns the Wi-Fi lock, and the lock is active.",
                null
            )
            else -> Triple(
                HealthSeverity.NOT_CHECKED,
                "No Wi-Fi timer, profile lock or automation rule is configured.",
                null
            )
        }
        return HealthCheckItem("automation", "Timers & automation", severity, explanation, action)
    }
}
