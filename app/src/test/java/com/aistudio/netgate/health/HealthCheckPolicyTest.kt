package com.aistudio.netgate.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthCheckPolicyTest {

    private fun snapshot(
        consent: Boolean = true,
        serviceRunning: Boolean = true,
        tunnelActive: Boolean = true,
        tunnelError: String? = null,
        notifications: Boolean = true,
        batteryExempt: Boolean? = true,
        usageAccess: Boolean? = true,
        deepMonitor: Boolean = true,
        firewall: Boolean = true,
        killSwitch: Boolean = true,
        killSwitchEngaged: Boolean = false,
        guardConnected: Boolean = false,
        guardPaused: Boolean = false,
        guardError: String? = null,
        websiteFilter: Boolean = false,
        adBlock: Boolean = false,
        adDomains: Int = 0,
        dnsQueries: Long = 0L,
        doh: Boolean = false,
        strictPrivateDns: Boolean = false,
        dpi: Boolean = false,
        httpsProxy: Boolean = false,
        hotspotEnabled: Boolean = false,
        hotspotRunning: Boolean = false,
        hotspotError: String? = null,
        database: Boolean? = true,
        timerExpiresAt: Long = 0L,
        locked: Boolean = false,
        profileLockSsid: String = "",
        blockingSsids: Set<String> = emptySet(),
        automation: Boolean = false,
        automationOwnsLock: Boolean = false,
        nowMs: Long = 1_000_000L
    ) = HealthSnapshot(
        vpnConsentGranted = consent,
        serviceRunning = serviceRunning,
        tunnelActive = tunnelActive,
        tunnelError = tunnelError,
        notificationsEnabled = notifications,
        batteryOptimizationExempt = batteryExempt,
        usageAccessGranted = usageAccess,
        deepMonitorEnabled = deepMonitor,
        firewallEnabled = firewall,
        killSwitchEnabled = killSwitch,
        killSwitchEngaged = killSwitchEngaged,
        vpnGuardConnected = guardConnected,
        vpnGuardPausedFirewall = guardPaused,
        vpnGuardError = guardError,
        websiteFilterEnabled = websiteFilter,
        adBlockerEnabled = adBlock,
        loadedAdDomains = adDomains,
        dnsQueriesObserved = dnsQueries,
        dohEnabled = doh,
        strictPrivateDns = strictPrivateDns,
        dpiModeActive = dpi,
        httpsProxyActive = httpsProxy,
        hotspotEnabled = hotspotEnabled,
        hotspotRunning = hotspotRunning,
        hotspotError = hotspotError,
        databaseReadable = database,
        activeWifiTimerExpiresAtMs = timerExpiresAt,
        globalWifiLocked = locked,
        profileLockSsid = profileLockSsid,
        configuredBlockingSsids = blockingSsids,
        automationEnabled = automation,
        automationOwnsLock = automationOwnsLock,
        nowMs = nowMs
    )

    private fun report(snapshot: HealthSnapshot) = HealthCheckPolicy.evaluate(snapshot)

    private fun item(report: HealthReport, id: String) =
        report.items.firstOrNull { it.id == id } ?: error("missing item $id")

    @Test
    fun `all positive runtime signals produce a healthy report`() {
        val result = report(snapshot())

        assertEquals(HealthSeverity.HEALTHY, result.overall)
        assertEquals(HealthSeverity.HEALTHY, item(result, "vpn-consent").severity)
        assertEquals(HealthSeverity.HEALTHY, item(result, "tunnel").severity)
        assertEquals(HealthSeverity.HEALTHY, item(result, "database").severity)
        assertEquals(0, result.actionRequiredCount)
    }

    @Test
    fun `enabled firewall without a running service is critical not healthy`() {
        val result = report(snapshot(firewall = true, serviceRunning = false, tunnelActive = false))

        assertEquals(HealthSeverity.CRITICAL, result.overall)
        assertEquals(HealthSeverity.CRITICAL, item(result, "tunnel").severity)
        assertTrue(item(result, "tunnel").explanation.contains("not running"))
        assertTrue(item(result, "tunnel").action != null)
    }

    @Test
    fun `running service without an active tunnel is a warning`() {
        val result = report(snapshot(serviceRunning = true, tunnelActive = false))

        assertEquals(HealthSeverity.WARNING, item(result, "tunnel").severity)
        assertTrue(item(result, "tunnel").explanation.contains("without an active tunnel"))
    }

    @Test
    fun `tunnel error is critical`() {
        val result = report(snapshot(tunnelError = "tun open failed"))

        assertEquals(HealthSeverity.CRITICAL, item(result, "tunnel").severity)
        assertTrue(item(result, "tunnel").explanation.contains("tun open failed"))
    }

    @Test
    fun `firewall off is not claimed as healthy or broken`() {
        val result = report(snapshot(firewall = false, serviceRunning = false, tunnelActive = false))

        assertEquals(HealthSeverity.NOT_CHECKED, item(result, "tunnel").severity)
    }

    @Test
    fun `missing vpn consent is critical with a safe action`() {
        val result = report(snapshot(consent = false, serviceRunning = false, tunnelActive = false))

        val consent = item(result, "vpn-consent")
        assertEquals(HealthSeverity.CRITICAL, consent.severity)
        assertEquals(HealthActionKind.ENABLE_FIREWALL, consent.action?.kind)
        assertEquals(HealthSeverity.CRITICAL, result.overall)
    }

    @Test
    fun `blocked notifications warn but do not block health`() {
        val result = report(snapshot(notifications = false))

        assertEquals(HealthSeverity.WARNING, item(result, "notifications").severity)
        assertEquals(HealthActionKind.NOTIFICATIONS, item(result, "notifications").action?.kind)
        assertEquals(HealthSeverity.WARNING, result.overall)
    }

    @Test
    fun `unknown battery optimization state is not supported and downgrades overall`() {
        val result = report(snapshot(batteryExempt = null))

        assertEquals(HealthSeverity.NOT_SUPPORTED, item(result, "battery").severity)
        assertEquals(HealthSeverity.WARNING, result.overall)
    }

    @Test
    fun `usage access only warns while deep monitor needs it`() {
        assertEquals(
            HealthSeverity.WARNING,
            item(report(snapshot(usageAccess = false, deepMonitor = true)), "usage-access").severity
        )
        assertEquals(
            HealthSeverity.NOT_CHECKED,
            item(report(snapshot(usageAccess = false, deepMonitor = false)), "usage-access").severity
        )
        assertEquals(
            HealthSeverity.NOT_SUPPORTED,
            item(report(snapshot(usageAccess = null, deepMonitor = true)), "usage-access").severity
        )
    }

    @Test
    fun `enabled filtering with a down tunnel is critical`() {
        val result = report(
            snapshot(adBlock = true, tunnelActive = false, serviceRunning = false, firewall = false)
        )

        assertEquals(HealthSeverity.CRITICAL, item(result, "dns-filtering").severity)
        assertEquals(HealthSeverity.CRITICAL, item(result, "ad-filtering").severity)
    }

    @Test
    fun `filtering with a live tunnel but no queries is unconfirmed`() {
        val result = report(snapshot(websiteFilter = true, dnsQueries = 0L))

        assertEquals(HealthSeverity.WARNING, item(result, "dns-filtering").severity)
        assertTrue(item(result, "dns-filtering").explanation.contains("not yet confirmed"))
    }

    @Test
    fun `filtering with observed queries is healthy`() {
        val result = report(snapshot(websiteFilter = true, dnsQueries = 12L))

        assertEquals(HealthSeverity.HEALTHY, item(result, "dns-filtering").severity)
        assertTrue(item(result, "dns-filtering").explanation.contains("12 DNS queries"))
    }

    @Test
    fun `strict private dns warns even with a live tunnel`() {
        val result = report(snapshot(doh = true, dnsQueries = 5L, strictPrivateDns = true))

        assertEquals(HealthSeverity.WARNING, item(result, "dns-filtering").severity)
        assertEquals(HealthActionKind.DNS_SETTINGS, item(result, "dns-filtering").action?.kind)
    }

    @Test
    fun `ad filtering enabled without a loaded list is a warning`() {
        val result = report(snapshot(adBlock = true, adDomains = 0))

        assertEquals(HealthSeverity.WARNING, item(result, "ad-filtering").severity)

        val loaded = report(snapshot(adBlock = true, adDomains = 5_000))
        assertEquals(HealthSeverity.HEALTHY, item(loaded, "ad-filtering").severity)
    }

    @Test
    fun `dpi needs a live tunnel and a listening proxy`() {
        assertEquals(
            HealthSeverity.CRITICAL,
            item(report(snapshot(dpi = true, tunnelActive = false, serviceRunning = false)), "dpi").severity
        )
        assertEquals(
            HealthSeverity.WARNING,
            item(report(snapshot(dpi = true, httpsProxy = false)), "dpi").severity
        )
        assertEquals(
            HealthSeverity.HEALTHY,
            item(report(snapshot(dpi = true, httpsProxy = true)), "dpi").severity
        )
        assertEquals(
            HealthSeverity.NOT_CHECKED,
            item(report(snapshot(dpi = false)), "dpi").severity
        )
    }

    @Test
    fun `hotspot needs the proxy to actually listen`() {
        assertEquals(
            HealthSeverity.WARNING,
            item(report(snapshot(hotspotEnabled = true, hotspotRunning = false)), "hotspot").severity
        )
        assertEquals(
            HealthSeverity.HEALTHY,
            item(report(snapshot(hotspotEnabled = true, hotspotRunning = true)), "hotspot").severity
        )
        assertEquals(
            HealthSeverity.WARNING,
            item(
                report(snapshot(hotspotEnabled = true, hotspotRunning = true, hotspotError = "port busy")),
                "hotspot"
            ).severity
        )
    }

    @Test
    fun `vpn guard holding the slot warns that the firewall is paused`() {
        val result = report(snapshot(guardConnected = true, guardPaused = true))

        assertEquals(HealthSeverity.WARNING, item(result, "vpn-guard").severity)
        assertEquals(HealthActionKind.VPN_GUARD, item(result, "vpn-guard").action?.kind)
    }

    @Test
    fun `kill switch without a firewall or tunnel warns`() {
        assertEquals(
            HealthSeverity.WARNING,
            item(report(snapshot(killSwitch = true, firewall = false, serviceRunning = false)), "kill-switch").severity
        )
        assertEquals(
            HealthSeverity.WARNING,
            item(report(snapshot(killSwitch = true, killSwitchEngaged = true)), "kill-switch").severity
        )
        assertEquals(
            HealthSeverity.HEALTHY,
            item(report(snapshot(killSwitch = true)), "kill-switch").severity
        )
    }

    @Test
    fun `unreadable database is critical and unverified is not supported`() {
        assertEquals(
            HealthSeverity.CRITICAL,
            item(report(snapshot(database = false, serviceRunning = false, tunnelActive = false, firewall = false)), "database").severity
        )
        assertEquals(
            HealthSeverity.NOT_SUPPORTED,
            item(report(snapshot(database = null)), "database").severity
        )
    }

    @Test
    fun `stale automation state is reported`() {
        val expired = report(snapshot(timerExpiresAt = 1_000L, nowMs = 10_000_000L))
        assertEquals(HealthSeverity.WARNING, item(expired, "automation").severity)

        val staleMarker = report(snapshot(profileLockSsid = "Cafe", locked = false, blockingSsids = setOf("cafe")))
        assertEquals(HealthSeverity.WARNING, item(staleMarker, "automation").severity)

        val unknownProfile = report(snapshot(profileLockSsid = "Gone", locked = true, blockingSsids = setOf("home")))
        assertEquals(HealthSeverity.WARNING, item(unknownProfile, "automation").severity)

        val orphanAutomation = report(snapshot(automation = true, automationOwnsLock = true, locked = false))
        assertEquals(HealthSeverity.WARNING, item(orphanAutomation, "automation").severity)

        val armed = report(snapshot(timerExpiresAt = 11_000_000L, nowMs = 10_000_000L))
        assertEquals(HealthSeverity.HEALTHY, item(armed, "automation").severity)

        val configured = report(snapshot(automation = true, automationOwnsLock = false))
        assertEquals(HealthSeverity.HEALTHY, item(configured, "automation").severity)
    }

    @Test
    fun `nothing configured is not checked rather than healthy`() {
        val result = report(snapshot())

        assertEquals(HealthSeverity.NOT_CHECKED, item(result, "automation").severity)
        assertEquals(HealthSeverity.NOT_CHECKED, item(result, "dpi").severity)
        assertEquals(HealthSeverity.NOT_CHECKED, item(result, "hotspot").severity)
        assertEquals(HealthSeverity.NOT_CHECKED, item(result, "dns-filtering").severity)
    }

    @Test
    fun `critical outranks warning and unsupported`() {
        val result = report(snapshot(consent = false, notifications = false, batteryExempt = null))

        assertEquals(HealthSeverity.CRITICAL, result.overall)
        assertEquals(1, result.count(HealthSeverity.CRITICAL))
        assertEquals(1, result.count(HealthSeverity.WARNING))
        assertEquals(1, result.count(HealthSeverity.NOT_SUPPORTED))
    }
}
