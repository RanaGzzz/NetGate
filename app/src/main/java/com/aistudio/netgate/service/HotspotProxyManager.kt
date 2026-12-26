package com.aistudio.netgate.service

import com.aistudio.netgate.service.AppLogCollector

import com.aistudio.netgate.data.network.LocalNetworkPermission

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HotspotClientInfo
import com.aistudio.netgate.data.model.HotspotFilterProfile
import com.aistudio.netgate.data.model.HotspotKidsGuard
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import com.aistudio.netgate.service.proxy.ProxyConfiguration
import com.aistudio.netgate.service.proxy.ProxyCoordinator
import com.aistudio.netgate.service.proxy.ProxyRole
import com.aistudio.netgate.service.proxy.ProxyStartResult
import com.aistudio.netgate.service.hotspot.HotspotPacFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object HotspotPolicyEvaluator {

    fun evaluateClientBlockReason(
        clientIp: String,
        blockedIps: Set<String>,
        clientCaps: Map<String, Long>,
        bytesSent: Long,
        bytesReceived: Long
    ): String? {
        return com.aistudio.netgate.service.policy.NetworkPolicyEngine.evaluateHotspotClientBlock(
            clientIp = clientIp,
            bytesSent = bytesSent,
            bytesReceived = bytesReceived,
            policy = com.aistudio.netgate.service.policy.NetworkPolicy(
                hotspotBlockedClientIps = blockedIps,
                hotspotClientCaps = clientCaps
            )
        )
    }

    fun isHotspotInterfaceName(rawName: String?): Boolean {
        val name = rawName?.trim()?.lowercase().orEmpty()
        if (name.isEmpty()) return false
        return name.startsWith("ap") ||
            name.startsWith("softap") ||
            name.startsWith("swlan") ||
            name.startsWith("tether") ||
            name.startsWith("rndis") ||
            name.startsWith("usb") ||
            name == "wlan1" ||
            name == "wlan2"
    }
}

/**
 * Whether the remembered OS tethering total may be reused at [nowElapsedMs].
 *
 * Pure so the reuse window can be pinned by a test: the network-stats query is the expensive part of a
 * hotspot refresh (two historical 24 h `NetworkStatsManager` scans), and it only feeds a day total on a
 * card, so a bounded reuse costs no accuracy that matters.
 */
internal fun isOsTetheringCacheFresh(
    cachedAtElapsedMs: Long,
    nowElapsedMs: Long,
    windowMs: Long = HotspotProxyManager.OS_TETHERING_CACHE_MS
): Boolean = cachedAtElapsedMs != 0L && nowElapsedMs - cachedAtElapsedMs in 0 until windowMs

object HotspotProxyManager {

    @Volatile
    private var loggedMissingNetstats = false

    private data class MutableClientStats(
        val clientIp: String,
        val bytesSent: AtomicLong = AtomicLong(0L),
        val bytesReceived: AtomicLong = AtomicLong(0L),
        var requestCount: Int = 0,
        var blockedCount: Int = 0,
        var lastHost: String = "",
        val firstSeenAt: Long = System.currentTimeMillis(),
        var lastSeenAt: Long = System.currentTimeMillis()
    )

    private data class HotspotPolicyBundle(
        val prefs: FirewallPreferencesState = FirewallPreferencesState(),
        val websiteRules: List<WebsiteRuleEntity> = emptyList(),
        val adMatcher: AdBlockMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
        val familyPolicy: ResolvedFamilyPolicy? = null,
        val policy: com.aistudio.netgate.service.policy.NetworkPolicy = com.aistudio.netgate.service.policy.NetworkPolicy.EMPTY
    )

    private val lock = Any()
    private val policyLock = Any()

    private val clientStatsMap = ConcurrentHashMap<String, MutableClientStats>()
    private val totalSentCounter = AtomicLong(0L)
    private val totalRecvCounter = AtomicLong(0L)

    private val policyBundle = java.util.concurrent.atomic.AtomicReference(HotspotPolicyBundle())

    /**
     * How long the OS tethering counter is reused.
     *
     * [queryOsTetheringBytesToday] runs two `NetworkStatsManager` queries (mobile and Wi-Fi) over the
     * last 24 h for the tethering UID, and the service's refresh loop asked for it every 3 s. It is a
     * cumulative day total for a display card, so a bounded reuse costs no accuracy that matters and
     * removes ~2 400 binder queries an hour.
     */
    internal const val OS_TETHERING_CACHE_MS = 30_000L

    @Volatile
    private var osTetheringCachedAtMs = 0L

    @Volatile
    private var osTetheringCachedBytes = -1L

    @Volatile
    private var hotspotNeighborsCachedAtMs = 0L

    @Volatile
    private var hotspotNeighborsCachedMap: Map<String, String> = emptyMap()

    private const val HOTSPOT_NEIGHBORS_CACHE_MS = 3_500L

    private val alertJob = SupervisorJob()
    private val alertScope = CoroutineScope(alertJob + Dispatchers.IO)
    private val alertedPendingIps = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    @Volatile
    private var advancedState: AdvancedPreferencesState = AdvancedPreferencesState()

    fun updateAdvancedPreferences(state: AdvancedPreferencesState) {
        advancedState = state
        publishSnapshot()
    }

    private val _runtimeState = MutableStateFlow(HotspotProxyRuntimeState())
    val runtimeState: StateFlow<HotspotProxyRuntimeState> = _runtimeState.asStateFlow()

    fun updateFilterPolicies(
        prefs: FirewallPreferencesState,
        websiteRules: List<WebsiteRuleEntity>,
        adMatcher: AdBlockMatcherSnapshot,
        familyPolicy: ResolvedFamilyPolicy? = null
    ) {
        synchronized(policyLock) {
            policyBundle.set(
                HotspotPolicyBundle(
                    prefs = prefs,
                    websiteRules = websiteRules,
                    adMatcher = adMatcher,
                    familyPolicy = familyPolicy,
                    policy = com.aistudio.netgate.service.policy.NetworkPolicy.fromPreferencesAndRules(
                        prefs = prefs,
                        websiteRules = websiteRules,
                        adMatcher = adMatcher,
                        familyPolicy = familyPolicy
                    )
                )
            )
        }
        publishSnapshot()
    }

    fun updatePreferencesOnly(prefs: FirewallPreferencesState) {
        synchronized(policyLock) {
            val prev = policyBundle.get()
            policyBundle.set(
                HotspotPolicyBundle(
                    prefs = prefs,
                    websiteRules = prev.websiteRules,
                    adMatcher = prev.adMatcher,
                    familyPolicy = prev.familyPolicy,
                    policy = com.aistudio.netgate.service.policy.NetworkPolicy.fromPreferencesAndRules(
                        prefs = prefs,
                        websiteRules = prev.websiteRules,
                        adMatcher = prev.adMatcher,
                        familyPolicy = prev.familyPolicy
                    )
                )
            )
        }
        publishSnapshot()
    }

    fun startOrUpdate(context: Context, prefs: FirewallPreferencesState): Boolean {
        // Android 17+ needs an explicit grant before anything may reach LAN clients.
        if (!LocalNetworkPermission.isGranted(context)) {
            _runtimeState.value = _runtimeState.value.copy(
                isProxyRunning = false,
                errorMessage = LocalNetworkPermission.DENIED_MESSAGE
            )
            updatePreferencesOnly(prefs)
            return false
        }
        updatePreferencesOnly(prefs)
        val configuration = ProxyConfiguration.hotspot(
            port = prefs.hotspotProxyPort,
            stripTrackingParams = prefs.isProxyStripTrackingParams
        )
        synchronized(lock) {
            val result = ProxyCoordinator.instance.start(configuration) { bindPort, config ->
                LocalFilteringProxyServer(
                    port = bindPort,
                    bindHost = config.bindHost,
                    stripTrackingParams = config.stripTrackingParams,
                    protectSocket = { true },
                    clientBlockReason = { clientIp -> evaluateClientBlock(clientIp, context) },
                    evaluateRequest = { host, path -> evaluateRequestForHotspot("", host, path) },
                    evaluateRequestForClient = { clientIp, host, path ->
                        evaluateRequestForHotspot(clientIp, host, path)
                    },
                    clientThrottleBytesPerSec = { clientIp ->
                        advancedState.hotspotClientSpeedLimits[clientIp.trim()] ?: 0L
                    },
                    pacFileProvider = { localIp ->
                        val port = ProxyCoordinator.instance.boundPort(ProxyRole.HOTSPOT)
                            ?: prefs.hotspotProxyPort
                        HotspotPacFile.build(localIp, port)
                    },
                    resolveTargetHost = ::resolveTargetHostForHotspot,
                    upstreamProxyProvider = ::provideUpstreamProxy,
                    onRequestLogged = { _, _ -> },
                    onBlockResponseWritten = { host, decision, writeAccepted ->
                        val outcome = if (writeAccepted) {
                            com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_ACCEPTED
                        } else {
                            com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_FAILED
                        }
                        val blockReason = if (decision.blockReason != com.aistudio.netgate.data.model.AdBlockReason.NONE) {
                            decision.blockReason
                        } else if (decision.isAdBlock) {
                            com.aistudio.netgate.data.model.AdBlockReason.ADS
                        } else {
                            com.aistudio.netgate.data.model.AdBlockReason.CUSTOM_RULE
                        }
                        com.aistudio.netgate.service.AdBlockDiagnosticsHub.recordEvent(
                            com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
                                id = 0L,
                                timestampMs = System.currentTimeMillis(),
                                origin = com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.HOTSPOT_PROXY,
                                domain = host,
                                decision = com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.BLOCKED,
                                blockReason = blockReason,
                                provenance = decision.provenance,
                                appPackage = decision.appPackage,
                                appName = decision.appName,
                                filterListName = decision.filterListName.ifBlank { "Hotspot Proxy" },
                                latencyMicros = decision.latencyMicros,
                                enforcementOutcome = outcome
                            )
                        )
                    },
                    onClientTraffic = { clientIp, host, bytesSent, bytesReceived, allowed ->
                        recordClientActivity(clientIp, host, bytesSent, bytesReceived, allowed)
                    }
                )
            }
            if (!result.isRunning) {
                val message = when (result) {
                    is ProxyStartResult.PortConflict ->
                        "Port ${result.port} is already used by the ${result.owner.label} proxy. " +
                            "Try another port (e.g. 8890 or 8080)."
                    else ->
                        "Could not bind Hotspot Proxy on port ${configuration.validatedPort}. " +
                            "Try another port (e.g. 8890 or 8080)."
                }
                _runtimeState.value = _runtimeState.value.copy(
                    isProxyRunning = false,
                    errorMessage = message
                )
                return false
            }
        }
        refreshEnvironment(context)
        return true
    }

    fun stop(context: Context? = null) {
        synchronized(lock) {
            stopLocked()
        }
        if (context != null) {
            refreshEnvironment(context)
        } else {
            publishSnapshot(errorMessage = null)
        }
    }

    private fun stopLocked() {
        ProxyCoordinator.instance.stop(ProxyRole.HOTSPOT)
        alertJob.children.forEach { it.cancel() }
    }

    fun resetClientStats(clientIp: String) {
        val clean = clientIp.trim()
        clientStatsMap.remove(clean)
        publishSnapshot()
    }

    fun clearAllClientStats() {
        clientStatsMap.clear()
        totalSentCounter.set(0L)
        totalRecvCounter.set(0L)
        publishSnapshot()
    }

    fun refreshEnvironment(context: Context) {
        val detected = detectHotspotInterface()
        val isExternalVpn = isExternalVpnConnected(context)
        val osTetheringBytes = cachedOsTetheringBytes(context)
        val isNetGateVpn = NetGateVpnService.runtimeState.value.isServiceRunning
        val isRunning = ProxyCoordinator.instance.isActive(ProxyRole.HOTSPOT)

        val snapshot = policyBundle.get()
        if (detected != null) {
            refreshHotspotNeighborsIfNeeded(
                hotspotInterface = detected.first,
                hotspotIp = detected.second
            )
        } else {
            hotspotNeighborsCachedMap = emptyMap()
        }
        val clients = buildClientsList(snapshot.prefs)
        _runtimeState.value = HotspotProxyRuntimeState(
            isProxyRunning = isRunning,
            isHotspotInterfaceActive = detected != null,
            detectedHotspotIp = detected?.second,
            detectedHotspotInterface = detected?.first,
            isExternalVpnActive = isExternalVpn,
            isNetGateVpnActive = isNetGateVpn,
            activePort = if (isRunning) {
                ProxyCoordinator.instance.boundPort(ProxyRole.HOTSPOT) ?: snapshot.prefs.hotspotProxyPort
            } else {
                snapshot.prefs.hotspotProxyPort
            },
            totalRelayedSentBytes = totalSentCounter.get(),
            totalRelayedRecvBytes = totalRecvCounter.get(),
            osTetheringBytes = osTetheringBytes,
            shareTunnelThroughNetGate = advancedState.hotspotShareActiveTunnel,
            requireClientApproval = advancedState.hotspotRequireApproval,
            clients = clients,
            errorMessage = if (isRunning) null else _runtimeState.value.errorMessage
        )
    }

    private fun evaluateClientBlock(clientIp: String, context: Context? = null): String? {
        val cleanIp = clientIp.trim()
        if (cleanIp.isEmpty()) return null

        if (advancedState.hotspotRequireApproval &&
            cleanIp !in advancedState.hotspotApprovedClientIps
        ) {
            if (context != null && alertedPendingIps.add(cleanIp)) {
                val lastHost = clientStatsMap[cleanIp]?.lastHost.orEmpty()
                HotspotApprovalNotifier.notifyNewClient(context, cleanIp, lastHost)
                alertScope.launch {
                    runCatching { AdvancedPreferences(context).markHotspotClientPending(cleanIp) }
                }
            }
            return "Waiting for approval on NetGate"
        }

        val stats = clientStatsMap[cleanIp]
        val sent = stats?.bytesSent?.get() ?: 0L
        val recv = stats?.bytesReceived?.get() ?: 0L
        return com.aistudio.netgate.service.policy.NetworkPolicyEngine.evaluateHotspotClientBlock(
            clientIp = cleanIp,
            bytesSent = sent,
            bytesReceived = recv,
            policy = policyBundle.get().policy
        )
    }

    private fun evaluateRequestForHotspot(
        clientIp: String,
        host: String,
        pathAndQuery: String?
    ): ProxyFilterDecision {
        val bundle = policyBundle.get()
        val context = com.aistudio.netgate.service.policy.PolicyContext.forHotspot(
            clientIp = clientIp,
            pathAndQuery = pathAndQuery
        )
        val base = com.aistudio.netgate.service.policy.NetworkPolicyEngine.evaluate(
            rawDomain = host,
            context = context,
            policy = bundle.policy
        ).toProxyFilterDecision()

        val profile = advancedState.hotspotClientProfiles[clientIp.trim()]
            ?: HotspotFilterProfile.STANDARD
        return when (profile) {
            HotspotFilterProfile.STANDARD -> base
            HotspotFilterProfile.KIDS ->
                if (base.allow && HotspotKidsGuard.isBlocked(host)) {
                    ProxyFilterDecision(
                        allow = false,
                        reason = "Kids profile: adult, gambling or tracker domain blocked",
                        isAdBlock = true
                    )
                } else {
                    base
                }
            HotspotFilterProfile.STRICT ->
                if (base.allow && !bundle.policy.isExplicitlyWhitelisted(host)) {
                    ProxyFilterDecision(
                        allow = false,
                        reason = "Strict profile: domain is not on the allowlist"
                    )
                } else {
                    base
                }
        }
    }

    private fun resolveTargetHostForHotspot(host: String): String {
        val context = com.aistudio.netgate.service.policy.PolicyContext.forHotspot(clientIp = "")
        val policy = policyBundle.get().policy
        return when (val evaluation = com.aistudio.netgate.service.policy.NetworkPolicyEngine.evaluateSafeRewrite(
            rawHost = host,
            context = context,
            policy = policy
        )) {
            is com.aistudio.netgate.service.policy.NetworkPolicyEngine.SafeRewriteEvaluation.Selected -> {
                val result = evaluation.result
                FamilyRewriteDiagnosticsHub.record(
                    providerId = result.providerId.ifBlank { null },
                    providerName = result.providerName.ifBlank { null },
                    selectedMode = result.selectedMode.ifBlank { "OFF" },
                    sourceHostname = result.sourceHostname.ifBlank { host },
                    aliasDomain = result.aliasDomain,
                    state = FamilyRewriteDiagnosticState.POLICY_SELECTED,
                    reason = result.decisionReason.ifBlank { "Policy selected rewrite alias" },
                    path = "HOTSPOT_PROXY"
                )
                FamilyRewriteDiagnosticsHub.record(
                    providerId = result.providerId.ifBlank { null },
                    providerName = result.providerName.ifBlank { null },
                    selectedMode = result.selectedMode.ifBlank { "OFF" },
                    sourceHostname = result.sourceHostname.ifBlank { host },
                    aliasDomain = result.aliasDomain,
                    state = FamilyRewriteDiagnosticState.REWRITE_ATTEMPTED,
                    reason = "Hotspot proxy elected alias target host",
                    path = "HOTSPOT_PROXY"
                )
                result.aliasDomain
            }
            is com.aistudio.netgate.service.policy.NetworkPolicyEngine.SafeRewriteEvaluation.Skipped -> {
                val skipped = evaluation.resolution
                if (skipped.state != null) {
                    FamilyRewriteDiagnosticsHub.record(
                        providerId = skipped.providerId,
                        providerName = skipped.providerName,
                        selectedMode = skipped.selectedMode,
                        sourceHostname = skipped.sourceHostname,
                        aliasDomain = null,
                        state = skipped.state,
                        reason = skipped.reason,
                        path = "HOTSPOT_PROXY"
                    )
                }
                host
            }
            com.aistudio.netgate.service.policy.NetworkPolicyEngine.SafeRewriteEvaluation.None -> host
        }
    }

    private fun provideUpstreamProxy(): Pair<String, Int>? {
        val prefs = policyBundle.get().prefs
        if (!prefs.hotspotApplyNetGateFilters) return null
        return prefs.resolvedUpstreamSniProxy()
    }

    private fun recordClientActivity(
        clientIp: String,
        host: String,
        bytesSent: Long,
        bytesReceived: Long,
        allowed: Boolean
    ) {
        val cleanIp = clientIp.trim()
        if (cleanIp.isEmpty() || cleanIp == "127.0.0.1" || cleanIp == "::1") return
        val now = System.currentTimeMillis()
        val entry = clientStatsMap.computeIfAbsent(cleanIp) {
            MutableClientStats(clientIp = cleanIp, firstSeenAt = now, lastSeenAt = now)
        }
        synchronized(entry) {
            entry.lastSeenAt = now
            if (host.isNotBlank()) entry.lastHost = host
            if (allowed) {
                entry.requestCount += 1
            } else {
                entry.blockedCount += 1
            }
        }
        if (bytesSent > 0L) {
            entry.bytesSent.addAndGet(bytesSent)
            totalSentCounter.addAndGet(bytesSent)
        }
        if (bytesReceived > 0L) {
            entry.bytesReceived.addAndGet(bytesReceived)
            totalRecvCounter.addAndGet(bytesReceived)
        }
        publishSnapshot()
    }

    private fun buildClientsList(
        prefs: FirewallPreferencesState = policyBundle.get().prefs
    ): List<HotspotClientInfo> {
        val neighbors = hotspotNeighborsCachedMap
        val allIps = (clientStatsMap.keys +
            neighbors.keys +
            prefs.hotspotBlockedClientIps +
            prefs.hotspotClientCaps.keys +
            prefs.hotspotClientLabels.keys +
            advancedState.hotspotClientProfiles.keys +
            advancedState.hotspotClientSpeedLimits.keys).distinct()

        return allIps.map { ip ->
            val stats = clientStatsMap[ip]
            val mac = neighbors[ip].orEmpty()
            var reqCount = 0
            var blkCount = 0
            var host = ""
            var firstSeen = 0L
            var lastSeen = 0L
            if (stats != null) {
                synchronized(stats) {
                    reqCount = stats.requestCount
                    blkCount = stats.blockedCount
                    host = stats.lastHost
                    firstSeen = stats.firstSeenAt
                    lastSeen = stats.lastSeenAt
                }
            }
            HotspotClientInfo(
                clientIp = ip,
                label = prefs.hotspotClientLabels[ip].orEmpty(),
                isManuallyBlocked = ip in prefs.hotspotBlockedClientIps,
                dataCapBytes = prefs.hotspotClientCaps[ip] ?: 0L,
                bytesSent = stats?.bytesSent?.get() ?: 0L,
                bytesReceived = stats?.bytesReceived?.get() ?: 0L,
                requestCount = reqCount,
                blockedCount = blkCount,
                lastHost = host,
                firstSeenAt = firstSeen,
                lastSeenAt = lastSeen,
                profile = advancedState.hotspotClientProfiles[ip]
                    ?: HotspotFilterProfile.STANDARD,
                speedLimitBytesPerSec = advancedState.hotspotClientSpeedLimits[ip] ?: 0L,
                isPendingApproval = advancedState.hotspotRequireApproval &&
                    ip !in advancedState.hotspotApprovedClientIps,
                isHotspotConnected = ip in neighbors || stats != null,
                macAddress = mac
            )
        }.sortedWith(
            compareByDescending<HotspotClientInfo> { it.totalBytes }
                .thenByDescending { it.isHotspotConnected }
                .thenByDescending { it.lastSeenAt }
                .thenBy { it.clientIp }
        )
    }

    private fun refreshHotspotNeighborsIfNeeded(
        hotspotInterface: String,
        hotspotIp: String
    ) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (hotspotNeighborsCachedAtMs != 0L && now - hotspotNeighborsCachedAtMs in 0 until HOTSPOT_NEIGHBORS_CACHE_MS) {
            return
        }
        hotspotNeighborsCachedAtMs = now
        val parsed = runCatching {
            val ipNeighOutput = runQuickNeighborCommand("ip", "neigh", "show", "dev", hotspotInterface)
                .ifBlank { runQuickNeighborCommand("ip", "neigh", "show") }
            val fromIpNeigh = parseHotspotNeighbors(
                output = ipNeighOutput,
                hotspotInterface = hotspotInterface,
                hotspotIp = hotspotIp
            )
            if (fromIpNeigh.isNotEmpty()) {
                fromIpNeigh
            } else {
                val procArp = runQuickNeighborCommand("cat", "/proc/net/arp")
                parseHotspotNeighbors(
                    output = procArp,
                    hotspotInterface = hotspotInterface,
                    hotspotIp = hotspotIp
                )
            }
        }.getOrDefault(emptyMap())
        hotspotNeighborsCachedMap = parsed
    }

    private fun runQuickNeighborCommand(vararg command: String): String {
        return runCatching {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val text = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            text
        }.getOrDefault("")
    }

    internal fun parseHotspotNeighbors(
        output: String,
        hotspotInterface: String?,
        hotspotIp: String?
    ): Map<String, String> {
        if (output.isBlank()) return emptyMap()
        val macRegex = Regex("^([0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}$")
        val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        val hotspotPrefix = hotspotIp?.substringBeforeLast('.', missingDelimiterValue = "")
            ?.takeIf { it.count { ch -> ch == '.' } == 2 }
        val result = LinkedHashMap<String, String>()

        output.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("IP address", ignoreCase = true)) return@forEach
            val tokens = line.split(Regex("\\s+"))
            val ip = tokens.firstOrNull()?.takeIf { ipv4Regex.matches(it) } ?: return@forEach
            if (ip == hotspotIp || ip == "0.0.0.0" || ip.startsWith("127.")) return@forEach

            val devIdx = tokens.indexOf("dev")
            val ifaceFromIpNeigh = if (devIdx >= 0) tokens.getOrNull(devIdx + 1) else null
            val ifaceFromProcArp = if (tokens.size >= 6 && tokens[2].startsWith("0x")) tokens.getOrNull(5) else null
            val rowIface = ifaceFromIpNeigh ?: ifaceFromProcArp
            val stateUpper = tokens.lastOrNull()?.uppercase().orEmpty()
            if (stateUpper == "FAILED" || stateUpper == "INCOMPLETE") return@forEach

            if (tokens.size >= 6 && tokens[2].startsWith("0x")) {
                val flags = tokens[2].removePrefix("0x").removePrefix("0X").toIntOrNull(16) ?: return@forEach
                if (flags and 0x2 == 0) return@forEach
            }

            val matchesIface = !hotspotInterface.isNullOrBlank() &&
                rowIface.equals(hotspotInterface, ignoreCase = true)
            val matchesSubnet = hotspotPrefix != null && ip.startsWith("$hotspotPrefix.")
            if (!matchesIface && !matchesSubnet) return@forEach

            val lladdrIdx = tokens.indexOf("lladdr")
            val mac = when {
                lladdrIdx >= 0 -> tokens.getOrNull(lladdrIdx + 1)
                tokens.size >= 4 && macRegex.matches(tokens[3]) -> tokens[3]
                else -> null
            }?.takeIf { macRegex.matches(it) }?.lowercase().orEmpty()

            result[ip] = mac
        }
        return result
    }

    private fun publishSnapshot(errorMessage: String? = _runtimeState.value.errorMessage) {
        val snapshot = policyBundle.get()
        val current = _runtimeState.value
        val isRunning = ProxyCoordinator.instance.isActive(ProxyRole.HOTSPOT)
        _runtimeState.value = current.copy(
            isProxyRunning = isRunning,
            activePort = if (isRunning) {
                ProxyCoordinator.instance.boundPort(ProxyRole.HOTSPOT) ?: snapshot.prefs.hotspotProxyPort
            } else {
                snapshot.prefs.hotspotProxyPort
            },
            totalRelayedSentBytes = totalSentCounter.get(),
            totalRelayedRecvBytes = totalRecvCounter.get(),
            clients = buildClientsList(snapshot.prefs),
            errorMessage = errorMessage
        )
    }

    private fun detectHotspotInterface(): Pair<String, String>? {
        val interfaces = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
        }.getOrNull() ?: return null

        var subnetFallback: Pair<String, String>? = null
        for (iface in interfaces) {
            val isUp = runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false)
            if (!isUp) continue
            val ipv4 = iface.inetAddresses.toList()
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                ?.hostAddress ?: continue

            if (HotspotPolicyEvaluator.isHotspotInterfaceName(iface.name)) {
                return iface.name to ipv4
            }
            if (ipv4.startsWith("192.168.43.") || ipv4.startsWith("192.168.137.")) {
                subnetFallback = iface.name to ipv4
            }
        }
        return subnetFallback
    }

    @Suppress("DEPRECATION")
    private fun isExternalVpnConnected(context: Context): Boolean {
        if (NetGateVpnService.runtimeState.value.isServiceRunning) return false
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return runCatching {
            cm.allNetworks.any { net ->
                val caps = cm.getNetworkCapabilities(net)
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)
    }

    /** Reuses the last tethering total for [OS_TETHERING_CACHE_MS]; see the constant. */
    private fun cachedOsTetheringBytes(context: Context): Long {
        val now = android.os.SystemClock.elapsedRealtime()
        if (isOsTetheringCacheFresh(osTetheringCachedAtMs, now)) return osTetheringCachedBytes
        val fresh = queryOsTetheringBytesToday(context)
        osTetheringCachedAtMs = now
        osTetheringCachedBytes = fresh
        return fresh
    }

    @Suppress("DEPRECATION")
    private fun queryOsTetheringBytesToday(context: Context): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return -1L
        val nsm = runCatching {
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
        }.getOrNull()
        if (nsm == null) {
            if (!loggedMissingNetstats) {
                loggedMissingNetstats = true
                AppLogCollector.warn(
                    tag = "HotspotProxyManager",
                    title = "OS tethering stats unavailable",
                    message = "NetworkStatsManager service missing"
                )
            }
            return 0L
        }
        val endMs = System.currentTimeMillis()
        val startMs = endMs - 24L * 60L * 60L * 1000L
        return runCatching {
            var total = 0L
            for (transport in listOf(ConnectivityManager.TYPE_MOBILE, ConnectivityManager.TYPE_WIFI)) {
                val stats = nsm.queryDetailsForUid(
                    transport,
                    null,
                    startMs,
                    endMs,
                    NetworkStats.Bucket.UID_TETHERING
                )
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    total += bucket.rxBytes + bucket.txBytes
                }
                stats.close()
            }
            total
        }.getOrElse { e ->
            if (e is SecurityException) {
                if (!loggedMissingNetstats) {
                    loggedMissingNetstats = true
                    AppLogCollector.warn(
                        tag = "HotspotProxyManager",
                        title = "OS tethering stats unavailable",
                        message = "SecurityException"
                    )
                }
            }
            0L
        }
    }
}
