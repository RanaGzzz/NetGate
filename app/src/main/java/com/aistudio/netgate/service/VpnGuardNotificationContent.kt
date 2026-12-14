package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.data.model.formatDataBytes

/**
 * Text of the VPN Guard foreground notification, plus the signature used to skip rebuilds.
 *
 * The stats loop rewrites the runtime state once a second while a tunnel is up. Re-posting a
 * `Notification` is a binder round-trip plus a layout pass in SystemUI, and the counter text only
 * changes once the byte totals cross a [formatDataBytes] unit, so identical text is dropped instead of
 * redrawn. Pure Kotlin so the dedupe is unit-tested without the Android framework.
 */
internal fun vpnGuardNotificationTitle(state: VpnGuardRuntimeState): String = when (state.connectionState) {
    VpnGuardConnectionState.CONNECTED -> "VPN Connected"
    VpnGuardConnectionState.CONNECTING ->
        if (state.errorMessage == "Network lost - reconnecting") "VPN Paused — Wi-Fi disconnected"
        else "VPN Guard Connecting…"
    else -> "NetGate VPN Guard"
}

internal fun vpnGuardNotificationText(state: VpnGuardRuntimeState): String {
    if (state.connectionState == VpnGuardConnectionState.CONNECTING &&
        state.errorMessage == "Network lost - reconnecting") {
        return "VPN Paused — Wi-Fi disconnected"
    }
    val scopeText = when (state.routingMode) {
        VpnGuardRoutingMode.WHOLE_SYSTEM -> "Whole System"
        VpnGuardRoutingMode.SELECTED_APPS -> "${state.routedPackagesCount} Selected App(s)"
        VpnGuardRoutingMode.EXCLUDE_APPS -> "All Except ${state.routedPackagesCount} App(s)"
    }
    return if (state.connectionState == VpnGuardConnectionState.CONNECTED) {
        "$scopeText • ↓ ${formatDataBytes(state.rxBytes)} • ↑ ${formatDataBytes(state.txBytes)}"
    } else {
        "$scopeText • ${state.endpoint}"
    }
}

/** Everything the notification renders, plus the active profile identity that must trigger a rebuild on switch. */
internal fun vpnGuardNotificationSignature(state: VpnGuardRuntimeState): String =
    vpnGuardNotificationTitle(state) + "\u0000" + vpnGuardNotificationText(state) + "\u0000" + state.activeProfileName
