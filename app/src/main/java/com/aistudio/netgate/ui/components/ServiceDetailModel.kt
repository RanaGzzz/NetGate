package com.aistudio.netgate.ui.components

import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.service.NetGateTraffic
import com.aistudio.netgate.service.ServiceEvent
import com.aistudio.netgate.service.ServiceEventCounters
import com.aistudio.netgate.system.NetGateResourceSnapshot
import com.aistudio.netgate.ui.FirewallUiState

data class ServiceDetailRow(val label: String, val value: String)

data class ServiceDetailModel(
    val service: LiveServiceId,
    val title: String,
    val status: String,
    val running: Boolean,
    val rows: List<ServiceDetailRow>,
    val traffic: NetGateTraffic,
    val wakeLocks: List<BackgroundPowerHelper.WakeLockInfo>,
    val events: List<ServiceEvent>,
    val counters: ServiceEventCounters = ServiceEventCounters(),
    val resources: NetGateResourceSnapshot? = null,
    val notes: List<String>
)

/**
 * Builds the Live Monitor detail for one service from state NetGate already holds.
 *
 * No new sampling: every row is an existing runtime value. Metrics Android does not report appear
 * as "Not available" rather than zero, and the notes say what the number is based on.
 */
fun buildServiceDetail(
    service: LiveServiceId,
    uiState: FirewallUiState,
    advanced: AdvancedPreferencesState,
    traffic: NetGateTraffic,
    wakeLocks: List<BackgroundPowerHelper.WakeLockInfo>,
    events: List<ServiceEvent>,
    counters: ServiceEventCounters = ServiceEventCounters(),
    resources: NetGateResourceSnapshot? = null,
    nowMs: Long = System.currentTimeMillis()
): ServiceDetailModel {
    val vpn = uiState.vpnRuntimeState
    val hotspot = uiState.hotspotProxyState
    val guard = uiState.vpnGuardState.runtimeState
    val prefs = uiState.preferences
    val telemetry = uiState.liveTelemetry

    val rows = mutableListOf<ServiceDetailRow>()
    val notes = mutableListOf<String>()

    val (title, status, running) = when (service) {
        LiveServiceId.VPN_SERVICE -> {
            rows += ServiceDetailRow("Service state", if (vpn.isServiceRunning) "Running" else "Stopped")
            rows += ServiceDetailRow("TUN interface", if (vpn.isTunnelActive) "Active" else "Not active")
            rows += ServiceDetailRow("Active network", vpn.activeNetworkType.name)
            rows += ServiceDetailRow("Blocked apps", vpn.blockedActivePackagesCount.toString())
            rows += ServiceDetailRow("Blocked packets", vpn.blockedPacketsCount.toString())
            vpn.tunnelError?.let { rows += ServiceDetailRow("Tunnel error", it) }
            rows += ServiceDetailRow("VPN Guard", guard.connectionState.name.lowercase().replace('_', ' '))
            rows += ServiceDetailRow("Watchdog recoveries", counters.recoveries.toString())
            rows += ServiceDetailRow("Permission revocations", counters.permissionRevocations.toString())
            rows += ServiceDetailRow("Tunnel errors", counters.tunnelErrors.toString())
            Triple(
                "VPN service",
                if (vpn.isServiceRunning && vpn.isTunnelActive) "Running" else if (vpn.isServiceRunning) "Starting" else "Stopped",
                vpn.isServiceRunning && vpn.isTunnelActive
            )
        }

        LiveServiceId.FIREWALL -> {
            rows += ServiceDetailRow("Firewall preference", if (prefs.isFirewallEnabled) "Enabled" else "Off")
            rows += ServiceDetailRow(
                "Per-app rules enforced",
                if (vpn.isTunnelActive) "${vpn.blockedActivePackagesCount} app(s)" else "Not enforced"
            )
            rows += ServiceDetailRow("Website filter", prefs.websiteFilterMode.label())
            rows += ServiceDetailRow("Kill switch", if (advanced.killSwitchEnabled) "Enabled" else "Off")
            notes += "Rules are enforced by the VPN tunnel. With the service stopped, no app traffic is filtered."
            Triple(
                "Firewall & rules",
                if (prefs.isFirewallEnabled && vpn.isTunnelActive) "Enforcing" else if (prefs.isFirewallEnabled) "Not enforcing" else "Off",
                prefs.isFirewallEnabled && vpn.isTunnelActive
            )
        }

        LiveServiceId.NETWORK_MONITOR -> {
            rows += ServiceDetailRow("Monitor service", if (telemetry.isMonitorServiceRunning) "Running" else "Stopped")
            rows += ServiceDetailRow(
                "Traffic statistics",
                if (telemetry.isTrafficStatsSupported) "Supported" else "Not supported"
            )
            rows += ServiceDetailRow("Session RX", formatBytes(telemetry.sessionRxBytes))
            rows += ServiceDetailRow("Session TX", formatBytes(telemetry.sessionTxBytes))
            notes += "Traffic is measured device-wide from the OS network counters; per-app figures depend on usage access."
            Triple(
                "Network monitoring",
                if (telemetry.isMonitorServiceRunning) "Running" else "Stopped",
                telemetry.isMonitorServiceRunning
            )
        }

        LiveServiceId.HOTSPOT -> {
            rows += ServiceDetailRow("Proxy", if (hotspot.isProxyRunning) "Listening" else "Stopped")
            rows += ServiceDetailRow("Port", hotspot.activePort.toString())
            rows += ServiceDetailRow("Hotspot interface", hotspot.detectedHotspotInterface ?: "Not detected")
            rows += ServiceDetailRow("Connected clients", hotspot.clients.size.toString())
            rows += ServiceDetailRow("Relayed", formatBytes(hotspot.totalRelayedBytes))
            hotspot.errorMessage?.let { rows += ServiceDetailRow("Last error", it) }
            notes += "Relayed bytes count only traffic that goes through NetGate's proxy."
            Triple(
                "Hotspot proxy",
                if (hotspot.isProxyRunning) "Running" else "Stopped",
                hotspot.isProxyRunning
            )
        }

        LiveServiceId.DNS -> {
            rows += ServiceDetailRow("Transport", prefs.dnsTransportMode.name.lowercase().replace('_', ' '))
            rows += ServiceDetailRow("DoH upstream", if (prefs.useDohUpstream) "Enabled" else "Off")
            rows += ServiceDetailRow("Active upstream", vpn.activeUpstreamDnsTitle)
            rows += ServiceDetailRow("Allowed queries", vpn.allowedDnsQueriesCount.toString())
            rows += ServiceDetailRow("Blocked queries", vpn.blockedDnsQueriesCount.toString())
            rows += ServiceDetailRow("Buffered query logs", vpn.recentDnsLogs.size.toString())
            notes += "The resolver runs inside the tunnel; a stopped tunnel means DNS bypasses NetGate."
            Triple(
                "DNS & filtering",
                if (vpn.isTunnelActive) "Active in tunnel" else "Not running",
                vpn.isTunnelActive
            )
        }

        LiveServiceId.DPI -> {
            rows += ServiceDetailRow("Mode", prefs.dpiBypassMode.name.lowercase().replace('_', ' '))
            rows += ServiceDetailRow("HTTPS proxy", if (vpn.isHttpsProxyActive) "Listening :${vpn.httpsProxyPort}" else "Not listening")
            rows += ServiceDetailRow("Bypassed connections", vpn.dpiBypassedConnectionsCount.toString())
            rows += ServiceDetailRow("Autopilot learned", vpn.dpiAutopilotLearnedCount.toString())
            rows += ServiceDetailRow("QUIC stripped", vpn.quicStrippedCount.toString())
            rows += ServiceDetailRow("Anti-DNS-poison blocked", vpn.antiDnsPoisonBlockedCount.toString())
            notes += "DPI needs the tunnel plus its local HTTPS proxy; both are runtime states, not preferences."
            Triple(
                "DPI bypass",
                if (prefs.dpiBypassMode != DpiBypassMode.OFF && vpn.isTunnelActive) "Running" else if (prefs.dpiBypassMode != DpiBypassMode.OFF) "Not running" else "Off",
                prefs.dpiBypassMode != DpiBypassMode.OFF && vpn.isTunnelActive
            )
        }

        LiveServiceId.VPN_GUARD -> {
            rows += ServiceDetailRow("Connection", guard.connectionState.name.lowercase().replace('_', ' '))
            rows += ServiceDetailRow("Protocol", guard.protocol.name.lowercase())
            rows += ServiceDetailRow("Paused local firewall", if (guard.pausedLocalFirewallForVpn) "Yes" else "No")
            rows += ServiceDetailRow("Download", "${formatBytes(guard.rxSpeedBytesPerSec)}/s")
            rows += ServiceDetailRow("Upload", "${formatBytes(guard.txSpeedBytesPerSec)}/s")
            guard.errorMessage?.let { rows += ServiceDetailRow("Last error", it) }
            rows += ServiceDetailRow("Watchdog recoveries", counters.recoveries.toString())
            notes += "VPN Guard and the firewall share Android's single VPN slot, so only one can route at a time."
            Triple(
                "VPN Guard",
                when (guard.connectionState.name) {
                    "CONNECTED" -> "Connected"
                    "CONNECTING" -> "Connecting"
                    else -> "Disconnected"
                },
                guard.isConnectedOrConnecting
            )
        }

        LiveServiceId.AUTOMATION -> {
            val timerRemaining = (prefs.globalWifiTimerExpiresAtMillis - nowMs).coerceAtLeast(0L)
            rows += ServiceDetailRow(
                "Wi-Fi timer",
                if (prefs.globalWifiTimerExpiresAtMillis > nowMs) "${timerRemaining / 60_000L} min left" else "Not armed"
            )
            rows += ServiceDetailRow("Wi-Fi lock", if (prefs.globalWifiBlocked) "On" else "Off")
            rows += ServiceDetailRow(
                "Profile-owned lock",
                prefs.wifiProfileLockSsid.ifBlank { "None" }
            )
            rows += ServiceDetailRow(
                "Auto-block on Wi-Fi",
                if (prefs.autoBlockWifiOnWifiEnabled) "Enabled" else "Off"
            )
            rows += ServiceDetailRow("Saved profiles", prefs.wifiProfiles.size.toString())
            notes += "Locks are owned by whoever applied them; the monitor shows that ownership instead of guessing."
            val armed = prefs.globalWifiTimerExpiresAtMillis > nowMs ||
                prefs.globalWifiBlocked ||
                prefs.autoBlockWifiOnWifiEnabled
            Triple("Timers & automation", if (armed) "Armed" else "Idle", armed)
        }
    }

    return ServiceDetailModel(
        service = service,
        title = title,
        status = status,
        running = running,
        rows = rows,
        traffic = traffic,
        wakeLocks = wakeLocks,
        events = events.filter { it.service == service }.takeLast(EVENT_LIMIT).reversed(),
        counters = counters,
        resources = resources,
        notes = notes
    )
}

private const val EVENT_LIMIT = 8

private fun WebsiteFilterMode.label(): String = when (this) {
    WebsiteFilterMode.OFF -> "Off"
    WebsiteFilterMode.BLOCKLIST -> "Blocklist"
    WebsiteFilterMode.WHITELIST_ONLY -> "Whitelist only"
}
