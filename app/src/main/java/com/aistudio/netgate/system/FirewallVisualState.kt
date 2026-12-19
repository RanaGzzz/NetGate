package com.aistudio.netgate.system

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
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
    isVpnConnected: Boolean? = null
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
    isVpnConnected = isVpnConnected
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
    isVpnConnected: Boolean? = null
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
    isVpnConnected = isVpnConnected
)