package com.aistudio.netgate.service.vpn

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.network.NetworkSnapshotProvider
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.service.session.VpnSlotOwner
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Watches the VPN Guard tunnel and keeps the connection honest:
 *
 *  * **Kill switch** — if the tunnel drops unexpectedly while the kill switch is enabled, the local
 *    firewall is brought back with a fail-closed lockdown so no app traffic leaks outside the tunnel.
 *  * **Auto-reconnect** — retries the last profile with a bounded backoff (3s, 8s, 20s, 45s, 90s).
 *  * **Network switch** — re-establishes the tunnel when the active transport moves between Wi-Fi and
 *    mobile data, because the old socket no longer routes.
 *  * **Trusted Wi-Fi** — connects on unknown SSIDs (when enabled) and pauses on trusted networks.
 */
object TunnelWatchdog {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var started = false

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var prefs = AdvancedPreferencesState()

    private var reconnectJob: Job? = null
    private var recoveryJob: Job? = null
    private val recoveryPending = AtomicBoolean(false)
    private val _recoveryPendingFlow = MutableStateFlow(false)
    val recoveryPendingFlow: StateFlow<Boolean> = _recoveryPendingFlow.asStateFlow()
    private val recoveryGeneration = java.util.concurrent.atomic.AtomicLong(0)

    private fun updateRecoveryPending(value: Boolean) {
        recoveryPending.set(value)
        _recoveryPendingFlow.value = value
    }
    private var monitoredWifiJob: Job? = null
    private var transportChangeJob: Job? = null

    @Volatile
    private var autoConnectedProfileId: String? = null

    @Volatile
    private var lastTransport: String = ""

    @Volatile
    private var lastSsid: String = ""

    fun ensureStarted(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (started) return
        synchronized(this) {
            if (started) return
            started = true

            val advanced = AdvancedPreferences(ctx)
            scope.launch {
                advanced.flow.collect { snapshot -> prefs = snapshot }
            }
            scope.launch {
                VpnGuardManager.runtimeState.collect { state ->
                    if (state.connectionState == VpnGuardConnectionState.CONNECTED) {
                        cancelReconnect()
                        if (prefs.killSwitchEngaged) {
                            advanced.setKillSwitchEngaged(false)
                        }
                    }
                }
            }
            registerNetworkCallback(ctx)
        }
    }

    /** Called by [VpnGuardManager] when a tunnel dies without a user request. */
    fun onUnexpectedDrop(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        ensureStarted(ctx)
        com.aistudio.netgate.service.ServiceEventLog.record(
            com.aistudio.netgate.service.LiveServiceId.VPN_GUARD,
            com.aistudio.netgate.service.ServiceEventKind.RECOVERY,
            "VPN Guard dropped; watchdog is recovering",
            counter = com.aistudio.netgate.service.ServiceEventCounter.RECOVERY
        )
        val generation = recoveryGeneration.incrementAndGet()
        recoveryJob?.cancel()
        recoveryJob = scope.launch {
            updateRecoveryPending(true)
            if (prefs.killSwitchEnabled) {
                AdvancedPreferences(ctx).setKillSwitchEngaged(true)
            }
            try {
                val restored = recoverFirewallWhenOwnershipAvailable(
                    ownerProvider = { VpnSessionCoordinator.instance.state.value.owner },
                    awaitRelease = {
                        VpnSessionCoordinator.instance.state.first { it.owner != VpnSlotOwner.TUNNEL }
                    },
                    startFirewall = {
                        if (prefs.killSwitchEnabled) {
                            AdvancedPreferences(ctx).setKillSwitchEngaged(true)
                        }
                        runCatching { NetGateVpnService.startOrReload(ctx) }
                        var attempts = 0
                        while (attempts < 50 &&
                            !NetGateVpnService.runtimeState.value.isServiceRunning
                        ) {
                            delay(50)
                            attempts++
                        }
                        NetGateVpnService.runtimeState.value.isServiceRunning
                    },
                    onKillSwitchEngaged = {
                        if (prefs.killSwitchEnabled) {
                            AdvancedPreferences(ctx).setKillSwitchEngaged(true)
                        }
                    },
                    maxStartupAttempts = 2
                )
                val firewallRunning = restored ||
                    NetGateVpnService.runtimeState.value.isServiceRunning
                if (firewallRunning && prefs.autoReconnectEnabled) {
                    scheduleReconnect(ctx, reason = "unexpected drop")
                }
            } finally {
                if (recoveryGeneration.get() == generation) {
                    updateRecoveryPending(false)
                    recoveryJob = null
                }
            }
        }
    }

    /**
     * Waits for VPN ownership to be released, then starts the firewall once. Returns true on success.
     */
    val isRecoveryPending: Boolean
        get() = recoveryPending.get()

    internal fun isRecoveryPendingForTesting(): Boolean = isRecoveryPending

    internal fun setRecoveryPendingForTesting(value: Boolean) {
        updateRecoveryPending(value)
    }

    internal val transportChangeJobForTesting: Job?
        get() = transportChangeJob

    internal fun cancelPendingJobsForTesting() {
        transportChangeJob?.cancel()
        transportChangeJob = null
        monitoredWifiJob?.cancel()
        monitoredWifiJob = null
    }

    internal fun resetLastTransportForTesting() {
        lastTransport = ""
        lastSsid = ""
    }

    internal suspend fun recoverFirewallWhenOwnershipAvailable(
        ownerProvider: () -> VpnSlotOwner,
        awaitRelease: suspend () -> Unit,
        startFirewall: suspend () -> Boolean,
        onKillSwitchEngaged: suspend () -> Unit,
        maxStartupAttempts: Int = 1,
        ownershipTimeoutMs: Long = 5_000L
    ): Boolean {
        onKillSwitchEngaged()
        val deadline = System.currentTimeMillis() + ownershipTimeoutMs
        var attempts = 0
        while (attempts < maxStartupAttempts && System.currentTimeMillis() < deadline) {
            if (ownerProvider() == VpnSlotOwner.TUNNEL) {
                val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(0L)
                if (remaining == 0L) {
                    return false
                }
                val released = withTimeoutOrNull(remaining) {
                    while (ownerProvider() == VpnSlotOwner.TUNNEL) {
                        awaitRelease()
                    }
                    true
                } ?: false
                if (!released) {
                    return false
                }
            }
            // Re-check immediately before starting; never start over an active VPN.
            if (ownerProvider() == VpnSlotOwner.TUNNEL) {
                continue
            }
            attempts++
            if (startFirewall()) {
                return true
            }
        }
        return false
    }

    /** Called by [VpnGuardManager] when the user disconnects on purpose. */
    fun onIntentionalDisconnect(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        autoConnectedProfileId = null
        cancelReconnect()
        recoveryJob?.cancel()
        recoveryJob = null
        updateRecoveryPending(false)
        // Cancel any pending network-change and Wi-Fi-automation jobs so they cannot
        // trigger a spurious reconnect or automation after an intentional disconnect.
        // Do not null the references here: a concurrent callback handler may be assigning
        // a new job at the same time, and nulling would lose that reference.
        transportChangeJob?.cancel()
        monitoredWifiJob?.cancel()
        scope.launch { AdvancedPreferences(ctx).setKillSwitchEngaged(false) }
    }

    /** Releases the fail-closed lockdown (e.g. after the user turns the firewall off). */
    fun releaseKillSwitch(context: Context) {
        val ctx = context.applicationContext
        scope.launch { AdvancedPreferences(ctx).setKillSwitchEngaged(false) }
    }

    private fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
    }

    /**
     * Bounded firewall recovery used after an unexpected VPN drop. Retries while the slot is busy,
     * never clears killSwitchEngaged, and stops after [maxAttempts].
     */
    internal suspend fun runFirewallRecovery(
        maxAttempts: Int,
        delayMs: (Int) -> Long,
        ownerProvider: () -> VpnSlotOwner,
        startFirewall: suspend () -> Boolean,
        onKillSwitchEngaged: suspend () -> Unit
    ): Boolean {
        onKillSwitchEngaged()
        repeat(maxAttempts) { attempt ->
            if (attempt > 0) {
                delay(delayMs(attempt))
            }
            if (ownerProvider() == VpnSlotOwner.TUNNEL) {
                return@repeat
            }
            if (startFirewall()) {
                return true
            }
        }
        return false
    }

    private fun scheduleReconnect(context: Context, reason: String) {
        val profile = VpnGuardManager.lastProfile ?: return
        if (!prefs.autoReconnectEnabled) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val delays = longArrayOf(3_000L, 8_000L, 20_000L, 45_000L, 90_000L)
            for (delayMs in delays) {
                delay(delayMs)
                if (VpnGuardManager.runtimeState.value.connectionState == VpnGuardConnectionState.CONNECTED) {
                    return@launch
                }
                val result = VpnGuardManager.connect(context, profile)
                if (result.isSuccess) {
                    AdvancedPreferences(context).setKillSwitchEngaged(false)
                    VpnGuardManager.clearDpiBypassSnapshot()
                    return@launch
                }
            }
            // Exhausted retries: keep the kill switch engaged (when enabled) and stay fail-closed,
            // and always try to bring the firewall back so traffic is not left unprotected.
            if (prefs.killSwitchEnabled) {
                AdvancedPreferences(context).setKillSwitchEngaged(true)
            }
            runCatching { NetGateVpnService.startOrReload(context) }
            VpnGuardManager.clearDpiBypassSnapshot()
        }
    }

    private fun registerNetworkCallback(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                NetworkSnapshotProvider.shared.invalidate()
                VpnGuardManager.onUnderlyingNetworkRestored(context)
                handleNetworkChange(context)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                NetworkSnapshotProvider.shared.invalidate()
                if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    lastWifiCapabilities = networkCapabilities
                }
                val transport = transportLabel(networkCapabilities)
                handleTransportChange(context, transport, networkCapabilities)
            }

            override fun onLost(network: Network) {
                NetworkSnapshotProvider.shared.invalidate()
                VpnGuardManager.onUnderlyingNetworkLost(context)
                handleNetworkChange(context)
            }
        }
        runCatching { cm.registerNetworkCallback(request, callback) }
    }

    private fun transportLabel(caps: NetworkCapabilities): String = when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cell"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
        else -> "other"
    }

    internal fun handleTransportChange(
        context: Context,
        transport: String,
        caps: NetworkCapabilities
    ) {
        val previous = lastTransport
        lastTransport = transport

        // Use a separate job so handleNetworkChange (called on onLost/onAvailable) cannot
        // cancel a pending reconnect that was scheduled by this transport change.
        transportChangeJob?.cancel()
        transportChangeJob = scope.launch {
            delay(1_200L)
            if (transport == "wifi") {
                handleWifiAutomation(context)
            }
            val connected = VpnGuardManager.runtimeState.value.connectionState ==
                VpnGuardConnectionState.CONNECTED
            val switchedBetweenWifiAndCellular =
                (previous == "wifi" && transport == "cell") ||
                    (previous == "cell" && transport == "wifi")
            if (connected &&
                switchedBetweenWifiAndCellular &&
                prefs.autoReconnectEnabled &&
                VpnGuardManager.lastProfile != null
            ) {
                reconnectAfterNetworkSwitch(context)
            }
        }
    }

    internal fun handleNetworkChange(context: Context) {
        NetworkSnapshotProvider.shared.invalidate()
        // Only cancel the Wi-Fi automation job, not transportChangeJob — the latter may
        // contain a pending reconnectAfterNetworkSwitch that must survive onLost/onAvailable.
        monitoredWifiJob?.cancel()
        monitoredWifiJob = scope.launch {
            delay(1_500L)
            handleWifiAutomation(context)
        }
    }

    internal suspend fun reconnectAfterNetworkSwitch(context: Context) {
        if (recoveryPending.get()) return
        val profile = VpnGuardManager.lastProfile ?: return
        // A user-initiated switch (WARP <-> OpenVPN) already owns the VPN slot; tearing it down from
        // here as well used to race with that switch and could leave no tunnel (or two).
        if (com.aistudio.netgate.service.session.VpnSessionCoordinator.instance
                .state.value.transitionInFlight
        ) {
            return
        }
        if (recoveryPending.get()) return
        VpnGuardManager.disconnect(context, restoreFirewallIfPaused = false)
        delay(1_000L)
        if (recoveryPending.get()) return
        VpnGuardManager.connect(context, profile)
    }

    internal suspend fun handleWifiAutomation(context: Context) {
        if (recoveryPending.get()) return
        val ssid = currentSsid(context)
        if (ssid.isNullOrBlank()) {
            lastSsid = ""
            return
        }
        if (ssid == lastSsid) return
        lastSsid = ssid

        val connected = VpnGuardManager.runtimeState.value.connectionState ==
            VpnGuardConnectionState.CONNECTED
        val isTrusted = prefs.trustedWifiSsids.any { it.equals(ssid, ignoreCase = true) }

        if (!isTrusted && prefs.autoVpnOnUnknownWifi && !connected) {
            val advanced = AdvancedPreferences(context)
            val profile = prefs.lastAutoVpnProfileId
                ?.let { VpnGuardManager.profileById(context, it) }
                ?: VpnGuardManager.lastProfile
            if (profile != null) {
                if (recoveryPending.get()) return
                autoConnectedProfileId = profile.id
                val result = VpnGuardManager.connect(context, profile)
                if (result.isSuccess) {
                    advanced.setLastAutoVpnProfileId(profile.id)
                }
            }
        } else if (isTrusted && connected && autoConnectedProfileId != null) {
            if (recoveryPending.get()) return
            autoConnectedProfileId = null
            VpnGuardManager.disconnect(context, restoreFirewallIfPaused = true)
        }
    }

    @Volatile
    private var lastWifiCapabilities: NetworkCapabilities? = null

    internal fun hasLocationPermission(context: Context): Boolean =
        context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    internal fun cleanSsid(raw: String?): String? {
        val clean = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"") ?: return null
        if (clean.isEmpty() || clean.equals("<unknown ssid>", ignoreCase = true)) return null
        return clean
    }

    internal fun ssidFromCapabilities(caps: NetworkCapabilities?): String? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return null
        if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
        val info = caps.transportInfo as? android.net.wifi.WifiInfo ?: return null
        return cleanSsid(info.ssid)
    }

    @Suppress("DEPRECATION")
    private fun ssidFromWifiManager(context: Context): String? {
        if (!hasLocationPermission(context)) return null
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        return cleanSsid(runCatching { wifiManager.connectionInfo?.ssid }.getOrNull())
    }

    @Suppress("DEPRECATION")
    internal fun currentSsid(context: Context): String? {
        if (!hasLocationPermission(context)) return null
        val modern = ssidFromCapabilities(lastWifiCapabilities)
        if (modern != null) return modern
        return ssidFromWifiManager(context)
    }
}
