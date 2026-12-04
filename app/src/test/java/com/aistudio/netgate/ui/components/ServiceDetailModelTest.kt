package com.aistudio.netgate.ui.components

import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.data.model.VpnGuardUiState
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.service.NetGateTraffic
import com.aistudio.netgate.service.ServiceEvent
import com.aistudio.netgate.service.ServiceEventCounters
import com.aistudio.netgate.service.ServiceEventKind
import com.aistudio.netgate.system.NetGateResourceSnapshot
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.ui.FirewallUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceDetailModelTest {

    private fun uiState(
        preferences: FirewallPreferencesState = FirewallPreferencesState(),
        vpn: VpnRuntimeState = VpnRuntimeState(),
        telemetry: LiveNetworkTelemetry = LiveNetworkTelemetry(),
        hotspot: HotspotProxyRuntimeState = HotspotProxyRuntimeState(),
        guard: VpnGuardRuntimeState = VpnGuardRuntimeState()
    ) = FirewallUiState(
        preferences = preferences,
        vpnRuntimeState = vpn,
        liveTelemetry = telemetry,
        hotspotProxyState = hotspot,
        vpnGuardState = VpnGuardUiState(runtimeState = guard)
    )

    private val events = listOf(
        ServiceEvent(LiveServiceId.VPN_SERVICE, ServiceEventKind.STARTED, "Firewall service started", 1_000L),
        ServiceEvent(LiveServiceId.HOTSPOT, ServiceEventKind.STARTED, "Hotspot proxy service started", 2_000L),
        ServiceEvent(LiveServiceId.VPN_SERVICE, ServiceEventKind.STOPPED, "Firewall service stopped", 3_000L)
    )

    private fun build(
        service: LiveServiceId,
        uiState: FirewallUiState = uiState(),
        advanced: AdvancedPreferencesState = AdvancedPreferencesState(),
        traffic: NetGateTraffic = NetGateTraffic.Unavailable,
        nowMs: Long = 1_000_000L
    ) = buildServiceDetail(
        service = service,
        uiState = uiState,
        advanced = advanced,
        traffic = traffic,
        wakeLocks = emptyList(),
        events = events,
        nowMs = nowMs
    )

    @Test
    fun `vpn detail reflects the tunnel and only its own events`() {
        val model = build(
            LiveServiceId.VPN_SERVICE,
            uiState(vpn = VpnRuntimeState(isServiceRunning = true, isTunnelActive = true, blockedPacketsCount = 12L))
        )

        assertEquals("Running", model.status)
        assertTrue(model.running)
        assertTrue(model.rows.any { it.label == "TUN interface" && it.value == "Active" })
        assertTrue(model.rows.any { it.label == "Blocked packets" && it.value == "12" })
        assertEquals(2, model.events.size)
        assertTrue(model.events.all { it.service == LiveServiceId.VPN_SERVICE })
        assertEquals("Firewall service stopped", model.events.first().message)
    }

    @Test
    fun `enabled firewall without a tunnel is not reported as enforcing`() {
        val model = build(
            LiveServiceId.FIREWALL,
            uiState(preferences = FirewallPreferencesState(isFirewallEnabled = true))
        )

        assertEquals("Not enforcing", model.status)
        assertFalse(model.running)
    }

    @Test
    fun `unavailable traffic is carried to the model`() {
        val model = build(LiveServiceId.VPN_SERVICE)
        assertEquals(NetGateTraffic.Unavailable, model.traffic)

        val measured = build(
            LiveServiceId.VPN_SERVICE,
            traffic = NetGateTraffic.Available(rxBytes = 1_024L, txBytes = 512L)
        )
        assertEquals(NetGateTraffic.Available(rxBytes = 1_024L, txBytes = 512L), measured.traffic)
    }

    @Test
    fun `hotspot detail shows a stopped proxy and its error`() {
        val model = build(
            LiveServiceId.HOTSPOT,
            uiState(hotspot = HotspotProxyRuntimeState(isProxyRunning = false, errorMessage = "port busy"))
        )

        assertEquals("Stopped", model.status)
        assertTrue(model.rows.any { it.label == "Last error" && it.value == "port busy" })
    }

    @Test
    fun `dns is only active inside a tunnel`() {
        val down = build(
            LiveServiceId.DNS,
            uiState(preferences = FirewallPreferencesState(websiteFilterMode = WebsiteFilterMode.BLOCKLIST))
        )
        assertEquals("Not running", down.status)
        assertFalse(down.running)

        val up = build(
            LiveServiceId.DNS,
            uiState(
                preferences = FirewallPreferencesState(websiteFilterMode = WebsiteFilterMode.BLOCKLIST),
                vpn = VpnRuntimeState(isServiceRunning = true, isTunnelActive = true, allowedDnsQueriesCount = 9L)
            )
        )
        assertEquals("Active in tunnel", up.status)
        assertTrue(up.rows.any { it.label == "Allowed queries" && it.value == "9" })
    }

    @Test
    fun `dpi needs both the mode and the tunnel`() {
        val off = build(LiveServiceId.DPI, uiState(preferences = FirewallPreferencesState(dpiBypassMode = DpiBypassMode.OFF)))
        assertEquals("Off", off.status)

        val configuredButDown = build(
            LiveServiceId.DPI,
            uiState(preferences = FirewallPreferencesState(dpiBypassMode = DpiBypassMode.AUTOPILOT))
        )
        assertEquals("Not running", configuredButDown.status)

        val running = build(
            LiveServiceId.DPI,
            uiState(
                preferences = FirewallPreferencesState(dpiBypassMode = DpiBypassMode.AUTOPILOT),
                vpn = VpnRuntimeState(isServiceRunning = true, isTunnelActive = true, isHttpsProxyActive = true)
            )
        )
        assertEquals("Running", running.status)
        assertTrue(running.rows.any { it.label == "HTTPS proxy" && it.value.startsWith("Listening") })
    }

    @Test
    fun `automation shows an armed timer in minutes`() {
        val model = build(
            LiveServiceId.AUTOMATION,
            uiState(
                preferences = FirewallPreferencesState(
                    globalWifiTimerExpiresAtMillis = 1_000_000L + 300_000L
                )
            ),
            nowMs = 1_000_000L
        )

        assertEquals("Armed", model.status)
        assertTrue(model.rows.any { it.label == "Wi-Fi timer" && it.value == "5 min left" })
    }

    @Test
    fun `failure counters appear on the vpn detail`() {
        val model = buildServiceDetail(
            service = LiveServiceId.VPN_SERVICE,
            uiState = uiState(),
            advanced = AdvancedPreferencesState(),
            traffic = NetGateTraffic.Unavailable,
            wakeLocks = emptyList(),
            events = emptyList(),
            counters = ServiceEventCounters(
                recoveries = 3,
                permissionRevocations = 1,
                tunnelErrors = 2
            )
        )

        assertTrue(model.rows.any { it.label == "Watchdog recoveries" && it.value == "3" })
        assertTrue(model.rows.any { it.label == "Permission revocations" && it.value == "1" })
        assertTrue(model.rows.any { it.label == "Tunnel errors" && it.value == "2" })
    }

    @Test
    fun `resources are exposed for the sheet and absent when unknown`() {
        val without = build(LiveServiceId.FIREWALL)
        assertNull(without.resources)

        val snapshot = NetGateResourceSnapshot(
            processMemoryBytes = 128L * 1024L * 1024L,
            cpuEstimatePercent = 12f,
            cpuWindowMs = 2_000L,
            threadCount = 42,
            openFileDescriptorCount = 90
        )
        val withResources = buildServiceDetail(
            service = LiveServiceId.FIREWALL,
            uiState = uiState(),
            advanced = AdvancedPreferencesState(),
            traffic = NetGateTraffic.Unavailable,
            wakeLocks = emptyList(),
            events = emptyList(),
            resources = snapshot
        )

        assertEquals(snapshot, withResources.resources)
    }

    @Test
    fun `wake locks are passed through to the sheet`() {
        val model = buildServiceDetail(
            service = LiveServiceId.NETWORK_MONITOR,
            uiState = uiState(telemetry = LiveNetworkTelemetry(isMonitorServiceRunning = true)),
            advanced = AdvancedPreferencesState(),
            traffic = NetGateTraffic.Unavailable,
            wakeLocks = listOf(
                com.aistudio.netgate.service.BackgroundPowerHelper.WakeLockInfo(
                    tag = "speed-monitor",
                    heldSinceMs = 1L,
                    timeoutMs = 20_000L
                )
            ),
            events = emptyList()
        )

        assertEquals("Running", model.status)
        assertEquals(1, model.wakeLocks.size)
        assertEquals("speed-monitor", model.wakeLocks.single().tag)
    }
}
