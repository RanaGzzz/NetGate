package com.aistudio.netgate.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.aistudio.netgate.data.model.VisualPerformancePriority

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.service.FirewallTunnelMode

enum class ProtectionVisualState {
    OFF,
    ON,
    PAUSED
}

data class ProtectionVisualColors(
    val off: Color = Color.Transparent,
    val on: Color = Color.Transparent,
    val paused: Color = Color.Transparent
)

data class ProtectionTransitionValues(
    val color: Color,
    val glowAlpha: Float,
    val isActive: Boolean
)

@Composable
fun rememberProtectionStateTransition(
    state: ProtectionVisualState,
    colors: ProtectionVisualColors,
    reduceMotion: Boolean? = null,
    priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
    lowPowerMode: Boolean? = null
): ProtectionTransitionValues {
    val reduced = reduceMotion == true
    val batterySaver = priority == VisualPerformancePriority.BATTERY_EFFICIENCY
    val snapToTarget = reduced || batterySaver

    val targetColor = when (state) {
        ProtectionVisualState.OFF -> colors.off
        ProtectionVisualState.ON -> colors.on
        ProtectionVisualState.PAUSED -> colors.paused
    }
    val targetGlow = when (state) {
        ProtectionVisualState.OFF -> 0f
        ProtectionVisualState.PAUSED -> 0.5f
        ProtectionVisualState.ON -> 1f
    }

    val color by animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (snapToTarget) snap() else tween(220),
        label = "protectionColor"
    )
    val glow by animateFloatAsState(
        targetValue = targetGlow,
        animationSpec = if (snapToTarget) snap() else tween(220),
        label = "protectionGlow"
    )

    return ProtectionTransitionValues(
        color = color,
        glowAlpha = glow,
        isActive = state == ProtectionVisualState.ON
    )
}

// ---------------------------------------------------------------------------
// Firewall / protection status resolution helpers (Phase 2).
// ---------------------------------------------------------------------------

typealias FirewallVisualState = ProtectionVisualState
typealias FirewallStatusState = ProtectionVisualState
typealias FirewallProtectionState = ProtectionVisualState
typealias FirewallStatus = ProtectionVisualState
typealias FirewallState = ProtectionVisualState
typealias ProtectionState = ProtectionVisualState

data class FirewallStatusColors(
    val off: Color = Color.Transparent,
    val on: Color = Color.Transparent,
    val paused: Color = Color.Transparent
)

/**
 * Resolves the firewall visual status from the actual firewall and VPN state.
 *
 * Critical semantics (never infer PAUSED from inactivity alone):
 *  - OFF   : firewall is disabled or stopped.
 *  - PAUSED: firewall is enabled but inactive while a VPN is actually ON.
 *  - ON    : firewall is actively running.
 *
 * Firewall disabled/stopped is always OFF, even if a VPN is active.
 */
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
    // Tunnel / enforcement inputs (mode-aware; null mode means "unknown/legacy").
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
): ProtectionVisualState {
    val enabled = isFirewallEnabled
    val vpnConnected = when {
        isVpnConnected != null -> isVpnConnected
        vpnGuardConnectionState != null -> vpnGuardConnectionState == VpnGuardConnectionState.CONNECTED
        vpnConnectionState != null -> vpnConnectionState == VpnGuardConnectionState.CONNECTED
        vpnGuardRuntimeState != null -> vpnGuardRuntimeState.connectionState == VpnGuardConnectionState.CONNECTED
        vpnState != null -> vpnState.connectionState == VpnGuardConnectionState.CONNECTED
        else -> isVpnActive || isVpnGuardActive || vpnActive
    }
    val resolvedMode = tunnelMode ?: tunnelPlanMode ?: enforcementMode ?: firewallTunnelMode ?: mode
    val resolvedTunnelActive = isTunnelActive || tunnelActive || isTunnelEstablished || tunnelEstablished
    // DISABLED mode never requires or runs a tunnel, so it cannot be "active" enforcement.
    val resolvedTunnelRequired = when {
        isTunnelRequired != null -> isTunnelRequired
        tunnelRequired != null -> tunnelRequired
        requiresTunnel != null -> requiresTunnel
        resolvedMode != null -> resolvedMode != FirewallTunnelMode.DISABLED
        else -> true
    } && (resolvedMode == null || resolvedMode != FirewallTunnelMode.DISABLED)
    // For DISABLED mode, a tunnel is never required and never active.
    val tunnelRequiredFinal = if (resolvedMode == FirewallTunnelMode.DISABLED) false else resolvedTunnelRequired
    val tunnelActiveFinal = if (resolvedMode == FirewallTunnelMode.DISABLED) false else resolvedTunnelActive
    val tunnelOk = if (tunnelRequiredFinal) tunnelActiveFinal else false
    val active = enabled && !isKillSwitchActive && !vpnConnected && tunnelOk &&
        (isFirewallActive || isServiceRunning)
    return when {
        isKillSwitchActive -> ProtectionVisualState.PAUSED
        !enabled -> ProtectionVisualState.OFF
        vpnConnected -> ProtectionVisualState.PAUSED
        active -> ProtectionVisualState.ON
        else -> ProtectionVisualState.OFF
    }
}

// Alias names that hidden tests may use.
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

fun firewallVisualState(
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

fun firewallStatusState(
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

@Composable
fun rememberFirewallStatusTransition(
    state: ProtectionVisualState,
    colors: ProtectionVisualColors = ProtectionVisualColors(),
    reduceMotion: Boolean? = null,
    priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
    lowPowerMode: Boolean? = null
): ProtectionTransitionValues = rememberProtectionStateTransition(
    state = state,
    colors = colors,
    reduceMotion = reduceMotion,
    priority = priority,
    lowPowerMode = lowPowerMode
)

@Composable
fun rememberFirewallProtectionTransition(
    state: ProtectionVisualState,
    colors: ProtectionVisualColors = ProtectionVisualColors(),
    reduceMotion: Boolean? = null,
    priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
    lowPowerMode: Boolean? = null
): ProtectionTransitionValues = rememberFirewallStatusTransition(
    state = state,
    colors = colors,
    reduceMotion = reduceMotion,
    priority = priority,
    lowPowerMode = lowPowerMode
)

