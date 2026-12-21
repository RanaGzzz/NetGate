package com.aistudio.netgate.service

import android.content.Context
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import com.aistudio.netgate.AppLog
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProtocol
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.service.session.VpnSessionPorts
import com.aistudio.netgate.service.session.VpnSlotOwner
import com.aistudio.netgate.service.session.VpnTransitionResult
import com.aistudio.netgate.service.vpn.TunnelWatchdog
import com.wireguard.android.backend.BackendException
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object VpnGuardManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Serializes whole connect/disconnect operations. The VPN slot itself is serialized by
     * [VpnSessionCoordinator]; this mutex additionally keeps the runtime state updates of concurrent
     * UI/notification requests in order.
     */
    private val stateMutex = RecoveryBlockStore.recoveryLock

    private val coordinator: VpnSessionCoordinator
        get() = VpnSessionCoordinator.instance

    private val _runtimeState = MutableStateFlow(VpnGuardRuntimeState())
    val runtimeState: StateFlow<VpnGuardRuntimeState> = _runtimeState.asStateFlow()

    /** Test-only hook so UI tests can drive the card's direct runtime-state collection. */
    internal fun setRuntimeStateForTesting(state: VpnGuardRuntimeState) {
        _runtimeState.value = state
    }

    internal fun networkLossReconnectingForTesting(): Boolean = networkLossReconnecting.get()

    @Volatile
    private var backend: GoBackend? = null
    private var statsJob: Job? = null
    private var statsScreenMonitor: ScreenStateMonitor? = null

    /** True while either the WireGuard or OpenVPN tunnel is up. */
    @Volatile
    private var tunnelUp: Boolean = false

    /** Set when the underlying network is lost while connected, so the UI can show reconnecting. */
    private val networkLossReconnecting = java.util.concurrent.atomic.AtomicBoolean(false)

    @Volatile
    private var activeProtocol: VpnGuardProtocol? = null

    /** Monotonic generation for OpenVPN sessions; stale callbacks carry an older generation. */
    private val openVpnSessionGeneration = java.util.concurrent.atomic.AtomicLong(0)

    internal fun openVpnSessionGenerationForTesting(): Long = openVpnSessionGeneration.get()

    internal fun isOpenVpnSessionGenerationCurrentForTesting(generation: Long): Boolean =
        openVpnSessionGeneration.get() == generation

    internal fun wireGuardSessionGenerationForTesting(): Long = wireGuardSessionGeneration.get()

    internal fun isWireGuardSessionGenerationCurrentForTesting(generation: Long): Boolean =
        wireGuardSessionGeneration.get() == generation

    internal fun incrementWireGuardSessionGenerationForTesting(): Long =
        wireGuardSessionGeneration.incrementAndGet()

    /** Set while a user/coordinator-initiated teardown is running, so DOWN is not "unexpected". */
    @Volatile
    private var intentionalDisconnect: Boolean = false

    @Volatile
    private var lastAppContext: Context? = null

    /** DPI Bypass mode captured before a VPN session so it can be restored afterwards. */
        @Volatile
    private var dpiBypassModeBeforeVpn: DpiBypassMode? = null

    /** Clears the captured DPI Bypass mode once a VPN session is fully established/restored. */
    fun clearDpiBypassSnapshot() {
        dpiBypassModeBeforeVpn = null
    }

    /**
     * Pure decision helper: should the local firewall be restored so DPI Bypass can apply?
     * Restoration is allowed only after the VPN is being torn down (never while active).
     */
    internal fun shouldRestoreFirewallForDpi(
        restoreFirewallIfPaused: Boolean,
        capturedDpiMode: DpiBypassMode?,
        currentDpiMode: DpiBypassMode?
    ): Boolean =
        restoreFirewallIfPaused ||
            (capturedDpiMode != null && capturedDpiMode != DpiBypassMode.OFF) ||
            (currentDpiMode != null && currentDpiMode != DpiBypassMode.OFF)

    /**
     * Best-effort firewall restoration used after a VPN connect/disconnect failure. Engages the
     * fail-closed kill switch when enabled, waits for the VPN slot to be released, and retries
     * starting the firewall until it reports itself running (or the attempt budget is spent).
     */
    private suspend fun restoreFirewallAfterVpnFailure(
        appContext: Context,
        wasFirewallActive: Boolean
    ) {
        val killSwitchEnabled = runCatching {
            AdvancedPreferences(appContext).flow.first().killSwitchEnabled
        }.getOrDefault(false)
        if (wasFirewallActive && killSwitchEnabled) {
            runCatching { AdvancedPreferences(appContext).setKillSwitchEngaged(true) }
        }
        runCatching {
            TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
                ownerProvider = { coordinator.state.value.owner },
                awaitRelease = {
                    runCatching {
                        coordinator.state.first { it.owner != VpnSlotOwner.TUNNEL }
                    }
                },
                startFirewall = {
                    if (wasFirewallActive && killSwitchEnabled) {
                        runCatching { AdvancedPreferences(appContext).setKillSwitchEngaged(true) }
                    }
                    runCatching { NetGateVpnService.startOrReload(appContext) }
                    // startOrReload is asynchronous; wait briefly for the service to report running.
                    var attempts = 0
                    while (attempts < 50 && !NetGateVpnService.runtimeState.value.isServiceRunning) {
                        kotlinx.coroutines.delay(50)
                        attempts++
                    }
                    NetGateVpnService.runtimeState.value.isServiceRunning
                },
                onKillSwitchEngaged = {
                    if (wasFirewallActive && killSwitchEnabled) {
                        runCatching { AdvancedPreferences(appContext).setKillSwitchEngaged(true) }
                    }
                },
                maxStartupAttempts = 3
            )
        }
        if (wasFirewallActive && killSwitchEnabled &&
            !NetGateVpnService.runtimeState.value.isServiceRunning
        ) {
            runCatching { AdvancedPreferences(appContext).setKillSwitchEngaged(true) }
        }
    }

    /** Last profile the user (or the automation) connected, used by auto-reconnect. */
    @Volatile
    var lastProfile: VpnGuardProfile? = null
        private set

    /**
     * Generation of the current WireGuard session. A backend callback is accepted only when it
     * carries this generation, so a late callback from an older session cannot affect the newer one.
     */
    private val wireGuardSessionGeneration = java.util.concurrent.atomic.AtomicLong(0)

    /**
     * Generation of the most recent intentionally disconnected WireGuard session. A late DOWN for
     * that generation is treated as the expected teardown result, not an unexpected drop.
     */
    private val intentionallyDisconnectedGeneration = java.util.concurrent.atomic.AtomicLong(-1)

    @Volatile
    private var activeTunnel: Tunnel = object : Tunnel {
        override fun getName(): String = "netgate_vpn_guard"

        override fun onStateChange(newState: Tunnel.State) =
            handleBackendStateChange(
                wireGuardSessionGeneration.get(),
                newState,
                intentionalDisconnect
            )
    }

    /** Exposes the real backend [Tunnel] so tests can drive its callback delegate itself. */
    internal val backendTunnelForTesting: Tunnel
        get() = activeTunnel

    /**
     * Entry point for unexpected-drop recovery. Production uses [TunnelWatchdog.onUnexpectedDrop];
     * tests replace it so they can prove the recovery path is reached exactly once.
     */
    internal var unexpectedDropRecovery: (Context) -> Unit = TunnelWatchdog::onUnexpectedDrop

    /**
     * Applies a WireGuard backend state change to the runtime state.
     *
     * [intentional] is the teardown guard; production always passes [intentionalDisconnect]. It is a
     * parameter so tests can exercise both branches of the real callback without making the field
     * writable.
     */
    internal fun handleBackendStateChange(
        newState: Tunnel.State,
        intentional: Boolean = intentionalDisconnect
    ): Unit = handleBackendStateChange(
        wireGuardSessionGeneration.get(),
        newState,
        intentional
    )

    internal fun handleBackendStateChange(
        sessionGeneration: Long,
        newState: Tunnel.State,
        intentional: Boolean = intentionalDisconnect
    ) {
        // Reject callbacks from any session other than the current one before touching shared state.
        if (sessionGeneration != wireGuardSessionGeneration.get()) {
            return
        }
        // While OpenVPN owns the VPN slot, WireGuard's backend still emits its own DOWN/TOGGLE
        // events (we push it DOWN before every switch). Those used to be applied to the shared
        // runtime state, marking a healthy OpenVPN session as DISCONNECTED and stopping its
        // status service, so the Wi-Fi/VPN indicators kept vanishing after switching endpoints.
        if (activeProtocol == VpnGuardProtocol.OPENVPN) {
            return
        }
        val mapped = when (newState) {
            Tunnel.State.UP -> VpnGuardConnectionState.CONNECTED
            Tunnel.State.DOWN -> VpnGuardConnectionState.DISCONNECTED
            Tunnel.State.TOGGLE -> VpnGuardConnectionState.CONNECTING
        }
        val previous = _runtimeState.value.connectionState
        val intentionalForThisSession = intentional ||
            sessionGeneration == intentionallyDisconnectedGeneration.get()
        if (newState == Tunnel.State.UP) {
            tunnelUp = true
            activeProtocol = VpnGuardProtocol.WIREGUARD
            intentionallyDisconnectedGeneration.set(-1)
        } else if (newState == Tunnel.State.DOWN) {
            if (activeProtocol == VpnGuardProtocol.WIREGUARD) {
                tunnelUp = false
                activeProtocol = null
            }
        }
        _runtimeState.value = _runtimeState.value.copy(connectionState = mapped)

        val wasConnected = previous == VpnGuardConnectionState.CONNECTED ||
            previous == VpnGuardConnectionState.DISCONNECTING
        if (newState == Tunnel.State.DOWN && wasConnected && !intentionalForThisSession) {
            // Requirement: unexpected disconnects release ownership, stop telemetry and the
            // foreground service, but never silently start another VPN endpoint.
            stopStatsPolling()
            lastAppContext?.let { VpnGuardService.stop(it) }
            scope.launch {
                coordinator.handleUnexpectedTunnelDisconnect(
                    "The WireGuard tunnel disconnected unexpectedly"
                )
                lastAppContext?.let { unexpectedDropRecovery(it) }
                // Unexpected drop: clear the stale snapshot; restoration is handled by the watchdog.
                dpiBypassModeBeforeVpn = null
                _runtimeState.value = _runtimeState.value.copy(
                    pausedLocalFirewallForVpn = coordinator.state.value.firewallRestorePending
                )
            }
        }
    }

    private fun getOrCreateBackend(context: Context): GoBackend {
        backend?.let { return it }
        return synchronized(this) {
            backend ?: GoBackend(context.applicationContext).also { backend = it }
        }
    }

    internal fun filterInstalledPackages(
        context: Context,
        packages: Set<String>
    ): Set<String> {
        if (packages.isEmpty()) return emptySet()
        val pm = context.packageManager
        return packages.filter { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
        }.toSet()
    }

    /**
     * Prevents overlapping connect requests (tapping WARP and then an OpenVPN profile). Requests used
     * to queue on [stateMutex], so each one tore the fresh tunnel back down and rebuilt it, which
     * looked like a crash/hang and made the system network icons flicker.
     */
    private val connectRequestGuard = java.util.concurrent.atomic.AtomicBoolean(false)

    suspend fun connect(
        context: Context,
        profile: VpnGuardProfile
    ): Result<Unit> {
        if (RecoveryBlockStore.getInstance(context).isBlocked()) {
            return Result.failure(
                IllegalStateException("VPN Guard is blocked during settings recovery")
            )
        }
        if (!connectRequestGuard.compareAndSet(false, true)) {
            return Result.failure(
                IllegalStateException("A VPN connection change is already running — please wait a moment")
            )
        }
        return try {
            connectInternal(context, profile).also { result ->
                result.exceptionOrNull()?.let { AppLog.error("VpnGuard", "connect failed", it) }
            }
        } catch (t: Throwable) {
            // Same fallback as before: the failure still reaches the caller unchanged.
            AppLog.error("VpnGuard", "connect failed", t)
            throw t
        } finally {
            connectRequestGuard.set(false)
        }
    }

    private suspend fun connectInternal(
        context: Context,
        profile: VpnGuardProfile
    ): Result<Unit> = withContext(Dispatchers.IO) {
        stateMutex.withLock {
            networkLossReconnecting.set(false)
            val appContext = context.applicationContext
            lastAppContext = appContext
            lastProfile = profile
            TunnelWatchdog.ensureStarted(appContext)

                        val wasFirewallActive = NetGateVpnService.runtimeState.value.isServiceRunning ||
                coordinator.state.value.firewallRestorePending

            // Capture the DPI Bypass preference before the VPN takes the slot so it can be restored
            // after shutdown. DPI runs inside the local firewall proxy, which stops for the VPN.
            dpiBypassModeBeforeVpn = runCatching {
                FirewallPreferences(appContext).preferencesFlow.first().dpiBypassMode
            }.getOrNull()


            val effectivePackages = when (profile.routingMode) {
                VpnGuardRoutingMode.WHOLE_SYSTEM -> emptySet()
                VpnGuardRoutingMode.SELECTED_APPS -> {
                    val installed = filterInstalledPackages(appContext, profile.targetPackages)
                    if (installed.isEmpty()) {
                        val err = IllegalStateException(
                            "None of the selected apps are installed on this device"
                        )
                        _runtimeState.value = VpnGuardRuntimeState(
                            connectionState = VpnGuardConnectionState.ERROR,
                            protocol = profile.protocol,
                            activeProfileId = profile.id,
                            activeProfileName = profile.name,
                            endpoint = profile.endpointHost,
                            activeServerIp = extractHostFromEndpoint(profile.endpointHost),
                            routingMode = profile.routingMode,
                            errorMessage = err.message,
                            pausedLocalFirewallForVpn = wasFirewallActive
                        )
                        return@withLock Result.failure(err)
                    }
                    installed
                }
                VpnGuardRoutingMode.EXCLUDE_APPS ->
                    filterInstalledPackages(appContext, profile.targetPackages)
            }

            // Seamlessly tear down any active WireGuard/OpenVPN tunnel before switching profiles,
            // preserving firewallRestorePending so "Switch to Firewall" stays available.
            if (tunnelUp || coordinator.state.value.owner == VpnSlotOwner.TUNNEL) {
                stopStatsPolling()
                intentionalDisconnect = true
                intentionallyDisconnectedGeneration.set(wireGuardSessionGeneration.get())
                try {
                    coordinator.disconnectTunnel(
                        ports = sessionPorts(appContext),
                        restoreFirewallRequested = false
                    )
                } finally {
                    intentionalDisconnect = false
                }
            }

            AppLogCollector.info(
                tag = "VPN Guard",
                title = "VPN Guard connecting",
                message = "VPN Guard connecting"
            )
            _runtimeState.value = _runtimeState.value.copy(
                connectionState = VpnGuardConnectionState.CONNECTING,
                protocol = profile.protocol,
                activeProfileId = profile.id,
                activeProfileName = profile.name,
                endpoint = profile.endpointHost,
                activeServerIp = extractHostFromEndpoint(profile.endpointHost),
                tunnelAddresses = profile.interfaceAddresses,
                routingMode = profile.routingMode,
                routedPackagesCount = if (profile.routingMode == VpnGuardRoutingMode.WHOLE_SYSTEM) 0 else effectivePackages.size,
                errorMessage = null,
                pausedLocalFirewallForVpn = wasFirewallActive
            )

            return@withLock runCatching {
                when (profile.protocol) {
                    VpnGuardProtocol.WIREGUARD -> connectWireGuardLocked(
                        appContext = appContext,
                        profile = profile,
                        effectivePackages = effectivePackages
                    )
                    VpnGuardProtocol.OPENVPN -> connectOpenVpnLocked(
                        appContext = appContext,
                        profile = profile,
                        effectivePackages = effectivePackages
                    )
                }
            }.onSuccess {
                AppLogCollector.info(
                    tag = "VPN Guard",
                    title = "VPN Guard connected",
                    message = "VPN Guard connected"
                )
            }.onFailure { err ->
                stopStatsPolling()
                VpnGuardService.stop(appContext)
                val friendlyMessage = formatTunnelError(err, profile.protocol)
                AppLogCollector.error(
                    tag = "VPN Guard",
                    title = "VPN Guard connect failed",
                    message = "VPN Guard connect failed",
                    throwable = err
                )
                _runtimeState.value = VpnGuardRuntimeState(
                    connectionState = VpnGuardConnectionState.ERROR,
                    protocol = profile.protocol,
                    activeProfileId = profile.id,
                    activeProfileName = profile.name,
                    endpoint = profile.endpointHost,
                    activeServerIp = extractHostFromEndpoint(profile.endpointHost),
                    routingMode = profile.routingMode,
                    errorMessage = friendlyMessage,
                    pausedLocalFirewallForVpn = coordinator.state.value.firewallRestorePending
                )
                // Terminal connect failure: do not keep a stale DPI snapshot for a later disconnect.
                dpiBypassModeBeforeVpn = null
                // If the local firewall had been paused for this attempt, make sure protection is
                // restored (or fail-closed) instead of leaving traffic unprotected.
                if (wasFirewallActive) {
                    scope.launch {
                        restoreFirewallAfterVpnFailure(appContext, wasFirewallActive = true)
                        _runtimeState.value = _runtimeState.value.copy(
                            pausedLocalFirewallForVpn =
                                coordinator.state.value.firewallRestorePending ||
                                    !NetGateVpnService.runtimeState.value.isServiceRunning
                        )
                    }
                }
            }
        }
    }

    private suspend fun connectWireGuardLocked(
        appContext: Context,
        profile: VpnGuardProfile,
        effectivePackages: Set<String>
    ) {
        val endpointHostOnly = extractHostFromEndpoint(profile.endpointHost)
        val resolvedFallbackIp = WarpConfigGenerator.resolveHostForWireGuard(endpointHostOnly)
        val runtimeRawConfig = if (resolvedFallbackIp != null) {
            WireGuardConfigHelper.replaceEndpointHost(profile.rawConfig, resolvedFallbackIp)
        } else {
            profile.rawConfig
        }
        val runtimeProfile = profile.copy(
            rawConfig = runtimeRawConfig,
            targetPackages = effectivePackages
        )
        val wgConfig = WireGuardConfigHelper.buildWireGuardConfig(runtimeProfile).getOrThrow()

        val sessionGeneration = wireGuardSessionGeneration.incrementAndGet()
                    intentionallyDisconnectedGeneration.set(-1L)
        val sessionTunnel = object : Tunnel {
            override fun getName(): String = "netgate_vpn_guard"

            override fun onStateChange(newState: Tunnel.State) =
                handleBackendStateChange(sessionGeneration, newState, intentionalDisconnect)
        }

        val transition = withTimeoutOrNull(TRANSITION_TIMEOUT_MS) {
            coordinator.connectTunnel(
            ports = sessionPorts(
                appContext = appContext,
                activateTunnel = {
                    runCatching { NetGateOpenVpnService.disconnect() }
                    val goBackend = getOrCreateBackend(appContext)
                    runCatching {
                        goBackend.setState(activeTunnel, Tunnel.State.DOWN, null)
                    }
                    activeTunnel = sessionTunnel
                    goBackend.setState(activeTunnel, Tunnel.State.UP, wgConfig)
                    activeProtocol = VpnGuardProtocol.WIREGUARD
                    tunnelUp = true

                    val now = System.currentTimeMillis()
                    _runtimeState.value = _runtimeState.value.copy(
                        connectionState = VpnGuardConnectionState.CONNECTED,
                        protocol = VpnGuardProtocol.WIREGUARD,
                        connectedSinceMs = now,
                        rxBytes = 0L,
                        txBytes = 0L,
                        rxSpeedBytesPerSec = 0L,
                        txSpeedBytesPerSec = 0L,
                        errorMessage = null
                    )
                    // Start foreground status service only AFTER the tunnel is active to
                    // avoid FGS timing crashes on error.
                    VpnGuardService.start(appContext)
                    startStatsPolling(appContext) {
                        val stats = runCatching { goBackend.getStatistics(activeTunnel) }.getOrNull()
                        if (stats != null) stats.totalRx() to stats.totalTx() else null
                    }
                }
            ),
            permissionGranted = VpnService.prepare(appContext) == null
            )
        } ?: throw IllegalStateException(
            "Switching to WireGuard timed out after ${TRANSITION_TIMEOUT_MS} ms — the previous VPN endpoint did not release the slot"
        )

        when (transition) {
            is VpnTransitionResult.Success -> Unit
            is VpnTransitionResult.Rejected ->
                throw IllegalStateException(transition.message)
            is VpnTransitionResult.Failed ->
                throw transition.cause ?: IllegalStateException(transition.message)
            else -> throw IllegalStateException(transition.describe())
        }
    }

    internal fun handleOpenVpnDisconnected(sessionGeneration: Long, reason: String?) {
        if (intentionalDisconnect) return
        // Ignore stale callbacks from previous OpenVPN sessions.
        if (openVpnSessionGeneration.get() != sessionGeneration) return
        networkLossReconnecting.set(false)
        tunnelUp = false
        if (activeProtocol == VpnGuardProtocol.OPENVPN) {
            activeProtocol = null
        }
        stopStatsPolling()
        lastAppContext?.let { VpnGuardService.stop(it) }
        scope.launch {
            val msg = reason?.takeIf { it.isNotBlank() }
                ?: "The OpenVPN tunnel disconnected unexpectedly"
            coordinator.handleUnexpectedTunnelDisconnect(msg)
            lastAppContext?.let { unexpectedDropRecovery(it) }
            _runtimeState.value = _runtimeState.value.copy(
                connectionState = VpnGuardConnectionState.DISCONNECTED,
                errorMessage = reason,
                pausedLocalFirewallForVpn = coordinator.state.value.firewallRestorePending
            )
        }
    }

    /** Called by TunnelWatchdog when the underlying network is lost while a VPN is connected. */
    fun onUnderlyingNetworkLost(context: Context? = null) {
        while (true) {
            val current = _runtimeState.value
            if (current.connectionState != VpnGuardConnectionState.CONNECTED) return
            val next = current.copy(
                connectionState = VpnGuardConnectionState.CONNECTING,
                errorMessage = "Network lost - reconnecting"
            )
            if (_runtimeState.compareAndSet(current, next)) break
        }
        networkLossReconnecting.set(true)
        val ctx = context ?: lastAppContext
        ctx?.let { VpnGuardService.updateNotification(it, _runtimeState.value) }
    }

    /** Called by TunnelWatchdog when the underlying network returns. */
    fun onUnderlyingNetworkRestored(context: Context? = null) {
        if (!networkLossReconnecting.compareAndSet(true, false)) return
        if (tunnelUp) {
            while (true) {
                val current = _runtimeState.value
                if (current.connectionState != VpnGuardConnectionState.CONNECTING) return
                val next = current.copy(
                    connectionState = VpnGuardConnectionState.CONNECTED,
                    errorMessage = null
                )
                if (_runtimeState.compareAndSet(current, next)) break
            }
            val ctx = context ?: lastAppContext
            ctx?.let { VpnGuardService.updateNotification(it, _runtimeState.value) }
        }
    }

    private suspend fun connectOpenVpnLocked(
        appContext: Context,
        profile: VpnGuardProfile,
        effectivePackages: Set<String>
    ) {
        val runtimeProfile = profile.copy(targetPackages = effectivePackages)
        val sessionGeneration = openVpnSessionGeneration.incrementAndGet()
        val ovpnListener = object : NetGateOpenVpnService.Listener {
            override fun onStatusChanged(stageMessage: String) {
                // Keep CONNECTING state clean while handshake completes
            }

            override fun onDisconnected(reason: String?) {
                handleOpenVpnDisconnected(sessionGeneration, reason)
            }
        }

        val transition = withTimeoutOrNull(TRANSITION_TIMEOUT_MS) {
            coordinator.connectTunnel(
            ports = sessionPorts(
                appContext = appContext,
                activateTunnel = {
                    runCatching { backend?.setState(activeTunnel, Tunnel.State.DOWN, null) }
                    val info = NetGateOpenVpnService.connectProfile(
                        context = appContext,
                        profile = runtimeProfile,
                        listener = ovpnListener
                    ).getOrThrow()

                    activeProtocol = VpnGuardProtocol.OPENVPN
                    tunnelUp = true

                    val effectiveEndpoint = info.endpoint.ifBlank { profile.endpointHost }
                    val now = System.currentTimeMillis()
                    _runtimeState.value = _runtimeState.value.copy(
                        connectionState = VpnGuardConnectionState.CONNECTED,
                        protocol = VpnGuardProtocol.OPENVPN,
                        endpoint = effectiveEndpoint,
                        activeServerIp = extractHostFromEndpoint(effectiveEndpoint),
                        tunnelAddresses = info.tunnelAddresses.ifBlank { "Assigned" },
                        connectedSinceMs = now,
                        rxBytes = 0L,
                        txBytes = 0L,
                        rxSpeedBytesPerSec = 0L,
                        txSpeedBytesPerSec = 0L,
                        errorMessage = null
                    )
                    VpnGuardService.start(appContext)
                    startStatsPolling(appContext) {
                        NetGateOpenVpnService.readTransportStats()
                    }
                }
            ),
            permissionGranted = VpnService.prepare(appContext) == null
            )
        } ?: throw IllegalStateException(
            "Switching to OpenVPN timed out after ${TRANSITION_TIMEOUT_MS} ms — the previous VPN endpoint did not release the slot"
        )

        when (transition) {
            is VpnTransitionResult.Success -> Unit
            is VpnTransitionResult.Rejected ->
                throw IllegalStateException(transition.message)
            is VpnTransitionResult.Failed ->
                throw transition.cause ?: IllegalStateException(transition.message)
            else -> throw IllegalStateException(transition.describe())
        }
    }

    suspend fun disconnect(
        context: Context,
        restoreFirewallIfPaused: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        stateMutex.withLock {
            networkLossReconnecting.set(false)
            val appContext = context.applicationContext
            lastAppContext = appContext
            _runtimeState.value = _runtimeState.value.copy(
                connectionState = VpnGuardConnectionState.DISCONNECTING
            )
            stopStatsPolling()
            TunnelWatchdog.onIntentionalDisconnect(appContext)

                        intentionalDisconnect = true
            intentionallyDisconnectedGeneration.set(wireGuardSessionGeneration.get())
            // Restore the firewall (and with it DPI Bypass) automatically when DPI was enabled before
            // the VPN session, or when it was enabled while the VPN was active, even if the caller did
            // not explicitly request restoration. The saved preference is never changed here.
            val firewallWasActiveBeforeVpn = coordinator.state.value.firewallRestorePending
            val currentDpiMode = runCatching {
                FirewallPreferences(appContext).preferencesFlow.first().dpiBypassMode
            }.getOrNull()
            val restoreFirewall = restoreFirewallIfPaused || firewallWasActiveBeforeVpn || shouldRestoreFirewallForDpi(
                restoreFirewallIfPaused = restoreFirewallIfPaused,
                capturedDpiMode = dpiBypassModeBeforeVpn,
                currentDpiMode = currentDpiMode
            )
            val transition = try {
                withTimeoutOrNull(DISCONNECT_TIMEOUT_MS) {
                    coordinator.disconnectTunnel(
                        ports = sessionPorts(appContext),
                        restoreFirewallRequested = restoreFirewall
                    )
                } ?: VpnTransitionResult.Failed(
                    stage = VpnTransitionResult.Stage.TUNNEL_STOP,
                    message = "The VPN tunnel did not stop within $DISCONNECT_TIMEOUT_MS ms",
                    timedOut = true
                )
                        } finally {
                intentionalDisconnect = false
                dpiBypassModeBeforeVpn = null
            }
            VpnGuardService.stop(appContext)

            val session = coordinator.state.value
            when (transition) {
                is VpnTransitionResult.Failed -> {
                    AppLogCollector.error(
                        tag = "VPN Guard",
                        title = "VPN Guard disconnect failed",
                        message = "VPN Guard disconnect failed",
                        throwable = transition.cause
                    )
                    _runtimeState.value = VpnGuardRuntimeState(
                        connectionState = VpnGuardConnectionState.ERROR,
                        protocol = _runtimeState.value.protocol,
                        activeProfileId = _runtimeState.value.activeProfileId,
                        activeProfileName = _runtimeState.value.activeProfileName,
                        endpoint = _runtimeState.value.endpoint,
                        activeServerIp = _runtimeState.value.activeServerIp,
                        routingMode = _runtimeState.value.routingMode,
                        errorMessage = transition.message,
                        pausedLocalFirewallForVpn = session.firewallRestorePending
                    )
                    if (session.firewallRestorePending) {
                        scope.launch {
                            runCatching {
                                val killSwitchEnabled =
                                    AdvancedPreferences(appContext).flow.first().killSwitchEnabled
                                if (killSwitchEnabled) {
                                    AdvancedPreferences(appContext).setKillSwitchEngaged(true)
                                }
                            }
                            runCatching { NetGateVpnService.startOrReload(appContext) }
                        }
                    }
                    Result.failure(IllegalStateException(transition.message, transition.cause))
                }
                else -> {
                    AppLogCollector.info(
                        tag = "VPN Guard",
                        title = "VPN Guard disconnected",
                        message = if (session.firewallRestorePending) "Restoring NetGate Firewall TUN" else "Tunnel stopped cleanly"
                    )
                    _runtimeState.value = VpnGuardRuntimeState(
                        connectionState = VpnGuardConnectionState.DISCONNECTED,
                        pausedLocalFirewallForVpn = session.firewallRestorePending
                    )
                    if (session.firewallRestorePending) {
                        scope.launch {
                            restoreFirewallAfterVpnFailure(appContext, wasFirewallActive = true)
                            _runtimeState.value = _runtimeState.value.copy(
                                pausedLocalFirewallForVpn =
                                    coordinator.state.value.firewallRestorePending ||
                                        !NetGateVpnService.runtimeState.value.isServiceRunning
                            )
                        }
                    }
                    Result.success(Unit)
                }
            }
        }
    }

    fun disconnectAsync(
        context: Context,
        restoreFirewallIfPaused: Boolean = false
    ) {
        val appContext = context.applicationContext
        scope.launch {
            disconnect(appContext, restoreFirewallIfPaused)
        }
    }

    /**
     * Endpoints handed to [VpnSessionCoordinator]. Production wiring for the real firewall service
     * and both the WireGuard and OpenVPN3 backends.
     */
    private fun sessionPorts(
        appContext: Context,
        activateTunnel: suspend () -> Unit = {}
    ): VpnSessionPorts = VpnSessionPorts(
        firewallRunning = { NetGateVpnService.runtimeState.value.isServiceRunning },
                 stopFirewall = { NetGateVpnService.stop(appContext, preserveEnabled = true) },
        startFirewall = { NetGateVpnService.startOrReload(appContext) },
        tunnelRunning = { tunnelUp },
        activateTunnel = activateTunnel,
        deactivateTunnel = {
            runCatching {
                backend?.setState(activeTunnel, Tunnel.State.DOWN, null)
            }
            runCatching {
                NetGateOpenVpnService.disconnect()
            }
            activeProtocol = null
            tunnelUp = false
            stopStatsPolling()
            VpnGuardService.stop(appContext)
        }
    )

    /** Loads a saved profile for network automation / auto-reconnect. */
    suspend fun profileById(context: Context, profileId: String): VpnGuardProfile? =
        withContext(Dispatchers.IO) {
            runCatching {
                NetGateDatabase.getInstance(context.applicationContext)
                    .vpnGuardProfileDao()
                    .getProfileById(profileId)
                    ?.toModel()
            }.getOrNull()
        }

    private fun extractHostFromEndpoint(endpoint: String): String {
        val clean = endpoint.trim().substringBefore(' ')
        if (clean.isEmpty()) return ""
        return if (clean.startsWith("[")) {
            clean.substringAfter("[").substringBefore("]")
        } else {
            clean.substringBeforeLast(':', clean)
        }
    }

    private fun formatTunnelError(err: Throwable, protocol: VpnGuardProtocol): String {
        if (err is BackendException) {
            return when (err.reason) {
                BackendException.Reason.VPN_NOT_AUTHORIZED -> "Android VPN permission is required before connecting"
                BackendException.Reason.DNS_RESOLUTION_FAILURE -> "Could not resolve VPN server address — check your internet connection"
                BackendException.Reason.TUN_CREATION_ERROR -> "Could not create VPN tunnel interface — close other VPN apps and retry"
                BackendException.Reason.GO_ACTIVATION_ERROR_CODE -> "WireGuard tunnel activation failed (code ${err.format?.contentToString() ?: "error"})"
                else -> err.message ?: "Failed to bring up WireGuard tunnel"
            }
        }
        val linkErr = (err as? UnsatisfiedLinkError) ?: (err.cause as? UnsatisfiedLinkError)
        if (linkErr != null) {
            return "${protocol.label} native library could not be loaded on this device ABI (${linkErr.message ?: "incompatible native lib"}). You can still export the .${protocol.fileExtension} file."
        }
        return err.message?.takeIf { it.isNotBlank() } ?: "Failed to bring up ${protocol.label} tunnel"
    }

    /**
     * Live tunnel speed for the guard notification and the VPN Guard card.
     *
     * Only the visible surface consumes it, so while the screen is off the loop suspends on
     * [ScreenStateMonitor] instead of waking once a second for an invisible readout. It resumes on the
     * screen-on broadcast, and the first sample after the gap is used as a baseline rather than
     * reported as a one-second delta (the totals are absolute, so no byte is lost).
     */
    private fun startStatsPolling(
        context: Context,
        readStats: () -> Pair<Long, Long>?
    ) {
        stopStatsPolling()
        val screenMonitor = ScreenStateMonitor(context.applicationContext).also { it.start() }
        statsScreenMonitor = screenMonitor
        statsJob = scope.launch {
            var prevRx = 0L
            var prevTx = 0L
            var firstSample = true
            while (isActive) {
                if (!screenMonitor.isInteractive) {
                    screenMonitor.awaitInteractive()
                    firstSample = true
                }
                delay(1000L)
                val current = _runtimeState.value
                if (current.connectionState != VpnGuardConnectionState.CONNECTED) {
                    break
                }
                val stats = runCatching { readStats() }.getOrNull()
                if (stats != null) {
                    val (rx, tx) = stats
                    val rxRate = if (firstSample) 0L else (rx - prevRx).coerceAtLeast(0L)
                    val txRate = if (firstSample) 0L else (tx - prevTx).coerceAtLeast(0L)
                    prevRx = rx
                    prevTx = tx
                    firstSample = false
                    // An idle tunnel returns identical totals every second; re-publishing the state
                    // rebuilt the whole runtime object (and every collector of it) for no change.
                    val latest = _runtimeState.value
                    if (latest.rxBytes != rx || latest.txBytes != tx ||
                        latest.rxSpeedBytesPerSec != rxRate || latest.txSpeedBytesPerSec != txRate
                    ) {
                        _runtimeState.value = latest.copy(
                            rxBytes = rx,
                            txBytes = tx,
                            rxSpeedBytesPerSec = rxRate,
                            txSpeedBytesPerSec = txRate
                        )
                        VpnGuardService.updateNotification(context, _runtimeState.value)
                    }
                }
            }
        }
    }

    private fun stopStatsPolling() {
        statsJob?.cancel()
        statsJob = null
        statsScreenMonitor?.stop()
        statsScreenMonitor = null
    }

    private const val TRANSITION_TIMEOUT_MS = 45_000L
    private const val DISCONNECT_TIMEOUT_MS = 20_000L
}
