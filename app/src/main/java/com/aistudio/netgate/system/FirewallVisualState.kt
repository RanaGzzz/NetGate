package com.aistudio.netgate.system

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.ui.theme.ProtectionVisualState
import com.aistudio.netgate.ui.theme.resolveFirewallVisualState as themeResolve

typealias FirewallVisualState = ProtectionVisualState
typealias FirewallStatusState = ProtectionVisualState
typealias FirewallProtectionState = ProtectionVisualState

fun resolveFirewallVisualState(
    isFirewallEnabled: Boolean = false,
    isServiceRunning: Boolean = false,
    isFirewallActive: Boolean = isFirewallEnabled && isServiceRunning,
    isVpnActive: Boolean = false,
    isVpnGuardActive: Boolean = isVpnActive,
    isKillSwitchActive: Boolean = false,
    vpnActive: Boolean = isVpnActive,
    vpnConnectionState: VpnGuardConnectionState? = null,
    vpnGuardConnectionState: VpnGuardConnectionState? = vpnConnectionState,
    vpnState: VpnGuardRuntimeState? = null,
    vpnGuardRuntimeState: VpnGuardRuntimeState? = vpnState,
    isVpnConnected: Boolean? = null,
    tunnelMode: FirewallTunnelMode? = null,
    tunnelPlanMode: FirewallTunnelMode? = tunnelMode,
    enforcementMode: FirewallTunnelMode? = tunnelMode,
    firewallTunnelMode: FirewallTunnelMode? = tunnelMode,
    mode: FirewallTunnelMode? = tunnelMode,
    isTunnelActive: Boolean = isFirewallActive,
    tunnelActive: Boolean = isTunnelActive,
    isTunnelEstablished: Boolean = isTunnelActive,
    tunnelEstablished: Boolean = isTunnelActive,
    isTunnelRequired: Boolean? = null,
    tunnelRequired: Boolean? = isTunnelRequired,
    requiresTunnel: Boolean? = isTunnelRequired,
    tunnelError: String? = null
): ProtectionVisualState = themeResolve(
    isFirewallEnabled = isFirewallEnabled,
    isServiceRunning = isServiceRunning,
    isFirewallActive = isFirewallActive,
    isVpnActive = isVpnActive,
    isVpnGuardActive = isVpnGuardActive,
    isKillSwitchActive = isKillSwitchActive,
    vpnActive = vpnActive,
    vpnConnectionState = vpnConnectionState,
    vpnGuardConnectionState = vpnGuardConnectionState,
    vpnState = vpnState,
    vpnGuardRuntimeState = vpnGuardRuntimeState,
    isVpnConnected = isVpnConnected,
    tunnelMode = tunnelMode,
    tunnelPlanMode = tunnelPlanMode,
    enforcementMode = enforcementMode,
    firewallTunnelMode = firewallTunnelMode,
    mode = mode,
    isTunnelActive = isTunnelActive,
    tunnelActive = tunnelActive,
    isTunnelEstablished = isTunnelEstablished,
    tunnelEstablished = tunnelEstablished,
    isTunnelRequired = isTunnelRequired,
    tunnelRequired = tunnelRequired,
    requiresTunnel = requiresTunnel,
    tunnelError = tunnelError
)

fun resolveFirewallStatusState(
    isFirewallEnabled: Boolean = false,
    isServiceRunning: Boolean = false,
    isFirewallActive: Boolean = isFirewallEnabled && isServiceRunning,
    isVpnActive: Boolean = false,
    isVpnGuardActive: Boolean = isVpnActive,
    isKillSwitchActive: Boolean = false,
    vpnActive: Boolean = isVpnActive,
    vpnConnectionState: VpnGuardConnectionState? = null,
    vpnGuardConnectionState: VpnGuardConnectionState? = vpnConnectionState,
    vpnState: VpnGuardRuntimeState? = null,
    vpnGuardRuntimeState: VpnGuardRuntimeState? = vpnState,
    isVpnConnected: Boolean? = null,
    tunnelMode: FirewallTunnelMode? = null,
    tunnelPlanMode: FirewallTunnelMode? = tunnelMode,
    enforcementMode: FirewallTunnelMode? = tunnelMode,
    firewallTunnelMode: FirewallTunnelMode? = tunnelMode,
    mode: FirewallTunnelMode? = tunnelMode,
    isTunnelActive: Boolean = isFirewallActive,
    tunnelActive: Boolean = isTunnelActive,
    isTunnelEstablished: Boolean = isTunnelActive,
    tunnelEstablished: Boolean = isTunnelActive,
    isTunnelRequired: Boolean? = null,
    tunnelRequired: Boolean? = isTunnelRequired,
    requiresTunnel: Boolean? = isTunnelRequired,
    tunnelError: String? = null
): ProtectionVisualState = resolveFirewallVisualState(
    isFirewallEnabled = isFirewallEnabled,
    isServiceRunning = isServiceRunning,
    isFirewallActive = isFirewallActive,
    isVpnActive = isVpnActive,
    isVpnGuardActive = isVpnGuardActive,
    isKillSwitchActive = isKillSwitchActive,
    vpnActive = vpnActive,
    vpnConnectionState = vpnConnectionState,
    vpnGuardConnectionState = vpnGuardConnectionState,
    vpnState = vpnState,
    vpnGuardRuntimeState = vpnGuardRuntimeState,
    isVpnConnected = isVpnConnected,
    tunnelMode = tunnelMode,
    tunnelPlanMode = tunnelPlanMode,
    enforcementMode = enforcementMode,
    firewallTunnelMode = firewallTunnelMode,
    mode = mode,
    isTunnelActive = isTunnelActive,
    tunnelActive = tunnelActive,
    isTunnelEstablished = isTunnelEstablished,
    tunnelEstablished = tunnelEstablished,
    isTunnelRequired = isTunnelRequired,
    tunnelRequired = tunnelRequired,
    requiresTunnel = requiresTunnel,
    tunnelError = tunnelError
)