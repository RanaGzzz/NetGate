package com.aistudio.netgate.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.aistudio.netgate.AppLog
import com.aistudio.netgate.MainActivity
import com.aistudio.netgate.R
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.FamilyPolicyEntity
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.SniProxyPreset
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.data.network.NetworkSnapshotProvider
import com.aistudio.netgate.service.dns.DnsEngine
import com.aistudio.netgate.service.dns.CnameObservation
import com.aistudio.netgate.service.dns.DnsOutcome
import com.aistudio.netgate.service.dns.DnsResolutionContext
import com.aistudio.netgate.service.dns.DnsResolutionContextCache
import com.aistudio.netgate.service.dns.DnsResponseCache
import com.aistudio.netgate.service.dns.DnsSingleFlightStats
import com.aistudio.netgate.service.dns.DnsSocketPolicy
import com.aistudio.netgate.service.policy.AdultContentFilterEvaluator
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import com.aistudio.netgate.service.policy.PolicyDecisionEvidence
import com.aistudio.netgate.service.proxy.ProxyConfiguration
import com.aistudio.netgate.service.proxy.ProxyCoordinator
import com.aistudio.netgate.service.proxy.ProxyRole
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.service.session.VpnSlotOwner
import com.aistudio.netgate.service.vpn.TunnelWatchdog
import com.aistudio.netgate.system.CpuDiagnosticEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import java.util.UUID
import com.aistudio.netgate.service.backup.RecoveryAuthorization
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import com.aistudio.netgate.service.recovery.RecoveryGovernor
import com.aistudio.netgate.service.recovery.RecoveryGovernorStore

/**
 * Signature of the AdBlock matcher inputs. The matcher is OFF whenever AdBlock is off, even if
 * YouTube AdBlock is on. Turning AdBlock on later therefore always changes the signature and
 * triggers a rebuild.
 */
internal fun computeAdMatcherSignature(
    isAdBlockerEnabled: Boolean,
    adFilterLists: List<AdFilterListEntity>,
    smartProtectionProfile: SmartProtectionProfile = SmartProtectionProfile.BALANCED,
    customRules: List<AdCustomRuleEntity> = emptyList()
): String {
    if (!isAdBlockerEnabled) return "OFF"
    val lists = adFilterLists
        .filter { it.isEnabled }
        .sortedBy { it.id }
        .joinToString("|") { "${it.id}:${it.lastSyncedAt}:${it.domainCount}" }
    val rules = customRules
        .filter { it.profileId == smartProtectionProfile.name }
        .sortedBy { it.id }
        .joinToString("|") {
            "${it.id}:${it.ruleType}:${it.domain.orEmpty()}:${it.appPackage.orEmpty()}:${it.isEnabled}:${it.updatedAt}"
        }
    return "ON|profile=${smartProtectionProfile.name}|lists=$lists|rules=$rules"
}

data class VpnRuntimeState(
    val isServiceRunning: Boolean = false,
    val isTunnelActive: Boolean = false,
    val isKillSwitchActive: Boolean = false,
    val activeNetworkType: ActiveNetworkType = ActiveNetworkType.NONE,
    val blockedActivePackagesCount: Int = 0,
    val websiteFilterMode: WebsiteFilterMode = WebsiteFilterMode.OFF,
    val isAdBlockerEnabled: Boolean = false,
    val isHttpsProxyActive: Boolean = false,
    val httpsProxyPort: Int = 8899,
    val blockedProxyRequestsCount: Long = 0L,
    val allowedProxyRequestsCount: Long = 0L,
    val activeUpstreamDnsTitle: String = UpstreamDnsServer.CLOUDFLARE_STANDARD.title,
    val blockedDnsQueriesCount: Long = 0L,
    val allowedDnsQueriesCount: Long = 0L,
    val blockedAdsCount: Long = 0L,
    val blockedPacketsCount: Long = 0L,
    val loadedAdDomainsCount: Int = 0,
    val isSafeSearchActive: Boolean = false,
    val youtubeRestrictedMode: YouTubeRestrictedMode = YouTubeRestrictedMode.OFF,
    val isYoutubeAdBlockActive: Boolean = false,
    val activeSniProxyPreset: SniProxyPreset = SniProxyPreset.STANDARD_DIRECT,
    val safeRewriteCount: Long = 0L,
    val isGlobalWifiBlocked: Boolean = false,
    val dpiBypassMode: DpiBypassMode = DpiBypassMode.OFF,
    val dpiBypassedConnectionsCount: Long = 0L,
    val dpiAutopilotLearnedCount: Int = 0,
    val dnsTransportMode: DnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK,
    val antiDnsPoisonBlockedCount: Long = 0L,
    val quicStrippedCount: Long = 0L,
    val recentBlockedDomains: List<String> = emptyList(),
    val recentDnsLogs: List<DnsQueryLogEntry> = emptyList(),
    /** Short, user-safe reason when a tunnel failed to establish; null once it is up. */
    val tunnelError: String? = null,
    /** Planned tunnel/enforcement mode for the current runtime state. */
    val tunnelMode: FirewallTunnelMode? = null
)

/**
 * Bounded backoff for a tunnel that fails to establish: three retries after 1s, 3s and 10s. When
 * the budget is spent the failure stays visible in the firewall header until the next rebuild.
 */
internal object TunnelRetryPolicy {
    private val delaysMs = longArrayOf(1_000L, 3_000L, 10_000L)

    /** Delay before retry number [retriesSoFar] + 1, or null once every retry has been used. */
    fun delayBeforeRetry(retriesSoFar: Int): Long? = delaysMs.getOrNull(retriesSoFar)
}

/** Shared activation gate for direct TLS SNI filtering in both packet loops. */
internal fun shouldInspectDirectTlsSni(
    isAdBlockerEnabled: Boolean,
    policy: NetworkPolicy
): Boolean =
    isAdBlockerEnabled ||
        policy.isYoutubeAdBlockEnabled ||
        AdultContentFilterEvaluator.isActive(policy) ||
        policy.requiresWebsiteSniInspection()

class NetGateVpnService : VpnService() {

    /**
     * Explicit outcome of a tunnel rebuild attempt. A rebuild is only considered to have served the
     * VPN lifecycle when it reports [TUNNEL_STARTED] or [TUNNEL_NOT_REQUIRED].
     */
    enum class TunnelRebuildOutcome {
        TUNNEL_STARTED,
        TUNNEL_NOT_REQUIRED,
        REBUILD_BLOCKED,
        REBUILD_FAILED,
        REBUILD_CANCELLED;

        companion object {
            val STARTED: TunnelRebuildOutcome = TUNNEL_STARTED
            val NOT_REQUIRED: TunnelRebuildOutcome = TUNNEL_NOT_REQUIRED
            val BLOCKED: TunnelRebuildOutcome = REBUILD_BLOCKED
            val FAILED: TunnelRebuildOutcome = REBUILD_FAILED
            val CANCELLED: TunnelRebuildOutcome = REBUILD_CANCELLED
        }
    }

    // Top-level-ish aliases reachable as NetGateVpnService.<Alias> are not possible for nested types,
    // but companion fields on the service provide convenient access to the outcome type name.

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** Lifecycle-independent scope for best-effort persistence in onDestroy. */
    private val lifetimeCounterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var lifetimeCounterCoordinator: LifetimeCounterFlushCoordinator
    private var lifetimeCounterScheduledFlushJob: Job? = null
    private val tunnelMutex = Mutex()

    /** Monotonic generation for network/rebuild transitions. Incremented on every recompute. */
    private val networkRebuildGeneration = java.util.concurrent.atomic.AtomicInteger(0)

    /**
     * Short-lived lock that serializes network-generation changes against generation validation
     * and publication of runtime state, notifications, and underlying networks. Never held across
     * suspension points or tunnel operations.
     */
    private val networkPublicationLock = Any()

    internal enum class PublicationKind {
        RUNTIME_STATE,
        NOTIFICATION,
        UNDERLYING_NETWORKS
    }

    /** Test-only gate invoked after a generation validation and before an attempted publication. */
    internal var publicationAttemptGate: ((PublicationKind) -> Unit)? = null

    /** Active rebuild coroutine; superseded by newer transition requests. */
    private val activeRebuildJob = java.util.concurrent.atomic.AtomicReference<kotlinx.coroutines.Job?>(null)

    /** Per-network capability signatures for meaningful change detection. */
    private val capabilitySignatures = java.util.concurrent.ConcurrentHashMap<android.net.Network, Int>()

    /** Per-network link-property signatures for meaningful change detection. */
    private val linkPropertySignatures = java.util.concurrent.ConcurrentHashMap<android.net.Network, Int>()

    private var vpnInterface: ParcelFileDescriptor? = null
    private var drainJob: Job? = null
    private var rulesJob: Job? = null
    private var timerJob: Job? = null
    private var wifiAutomationJob: Job? = null

    /**
     * Conflated "re-evaluate Wi-Fi automation now" signal: preferences, rules or the throughput
     * sampler changed. Conflated so a change that lands while the loop is busy is not lost, and a
     * burst of changes collapses into one extra pass instead of a queue.
     */
    private val automationWake = Channel<Unit>(Channel.CONFLATED)

    /** Pending self-healing retry; cancelled by a new rebuild, ACTION_STOP and onDestroy. */
    private var tunnelRetryJob: Job? = null

    @Volatile
    private var tunnelEstablishAttempts: Int = 0

    @Volatile
    private var latestTunnelError: String? = null

    @Volatile
    private var latestTunnelMode: FirewallTunnelMode? = null

    /** Last tunnel error already recorded as a lifecycle event, so one failure is counted once. */
    private var lastRecordedTunnelError: String? = null

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallbackRegistered = false
    private val wifiNetworks = mutableSetOf<Network>()
    private val cellularNetworks = mutableSetOf<Network>()
    private val otherNetworks = mutableSetOf<Network>()

    @Volatile
    private var latestRules: List<AppNetworkRuleEntity> = emptyList()

    @Volatile
    private var latestWebsiteRules: List<WebsiteRuleEntity> = emptyList()

    @Volatile
    private var latestWebsiteFilterMode: WebsiteFilterMode = WebsiteFilterMode.OFF

    @Volatile
    private var latestIsAdBlockerEnabled: Boolean = false

    @Volatile
    private var latestIsEssentialPassthroughEnabled: Boolean = true

    @Volatile
    private var latestUseDohUpstream: Boolean = true

    @Volatile
    private var latestUpstreamDnsTitle: String = UpstreamDnsServer.CLOUDFLARE_STANDARD.title

    @Volatile
    private var latestDohUrl: String = UpstreamDnsServer.CLOUDFLARE_STANDARD.dohUrl

    @Volatile
    private var latestUdpDnsServers: List<String> = UPSTREAM_DNS_SERVERS

    @Volatile
    private var latestIsHttpsProxyEnabled: Boolean = false

    @Volatile
    private var latestHttpsProxyPort: Int = 8899

    @Volatile
    private var latestStripTrackingParams: Boolean = true

    @Volatile
    private var latestIsSafeSearchEnabled: Boolean = false

    @Volatile
    private var latestYoutubeRestrictedMode: YouTubeRestrictedMode = YouTubeRestrictedMode.OFF

    @Volatile
    private var latestIsYoutubeAdBlockEnabled: Boolean = false

    @Volatile
    private var latestSniProxyPreset: SniProxyPreset = SniProxyPreset.STANDARD_DIRECT

    @Volatile
    private var latestCustomSniProxyHost: String = ""

    @Volatile
    private var latestCustomSniProxyPort: Int = 8080

    @Volatile
    private var latestIsDeepMonitorEnabled: Boolean = true

    @Volatile
    private var latestAdMatcherSnapshot: AdBlockMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY

    @Volatile
    private var latestLoadedAdDomainsCount: Int = 0

    @Volatile
    private var latestBypassPackages: Set<String> = emptySet()

    @Volatile
    private var latestBlockedPackages: Set<String> = emptySet()

    @Volatile
    private var latestBlockedUids: Set<Int> = emptySet()

    @Volatile
    private var latestGlobalWifiBlocked: Boolean = false

    @Volatile
    private var latestFullPreferences: FirewallPreferencesState = FirewallPreferencesState()

    @Volatile
    private var latestDpiBypassMode: DpiBypassMode = DpiBypassMode.OFF

    @Volatile
    private var latestDpiFragmentChunkSize: Int = 4

    @Volatile
    private var latestDpiFragmentDelayMs: Int = 1

    @Volatile
    private var latestDpiIdleKeepAliveEnabled: Boolean = true

    @Volatile
    private var latestBlockQuicForDpiBypass: Boolean = true

    @Volatile
    private var latestAntiDnsPoisonEnabled: Boolean = true

    @Volatile
    private var latestDnsTransportMode: DnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK

    @Volatile
    private var latestDnsCacheEnabled: Boolean = false

    /** Fail-closed kill switch: while true, every packet on the TUN is dropped. */
    @Volatile
    private var killSwitchLockdown: Boolean = false

    private var advancedPrefsJob: Job? = null

    @Volatile
    private var currentNetworkType: ActiveNetworkType = ActiveNetworkType.NONE

    @Volatile
    private var isSelfDisallowedOnTunnel: Boolean = false

    private val policyLock = Any()
    private val policyRef = java.util.concurrent.atomic.AtomicReference(NetworkPolicy.EMPTY)
    private val dnsEngine = DnsEngine()

    private var activeTunnelSignature: TunnelConfigSignature? = null
    private var lastAdMatcherSignature: String? = null

    /** Inputs that can invalidate a remembered DNS answer; a change clears the cache. */
    private var lastDnsCacheSignature: String? = null

    /** Last rules snapshot processed by [observeRules]; identical state skips a redundant rebuild. */
    @Volatile
    private var lastRulesStateSnapshot: RulesSnapshot? = null

    private val blockedDnsCount = AtomicLong(0L)
    private val allowedDnsCount = AtomicLong(0L)
    private val blockedAdsCount = AtomicLong(0L)
    private val blockedPacketsCount = AtomicLong(0L)
    private val blockedProxyCount = AtomicLong(0L)
    private val allowedProxyCount = AtomicLong(0L)
    private val safeRewriteCount = AtomicLong(0L)
    private val dpiBypassedCount = AtomicLong(0L)
    private val antiDnsPoisonCount = AtomicLong(0L)
    private val quicStrippedCount = AtomicLong(0L)
    private val dnsLogSeq = AtomicLong(1L)
    @Volatile private var stoppingState = false
    @Volatile private var cleanShutdownRequested = false
    @Volatile private var stoppingGeneration = 0
    @Volatile private var selfTestRestartInProgress = false
    private val stopping: Boolean
        get() = synchronized(lifecycleLock) {
            stoppingState && stoppingGeneration == startGeneration.get()
        }

    /**
     * Monotonic id of the newest start request delivered to this instance.
     *
     * A stop command runs its teardown on [serviceScope] while the platform may already have queued
     * a newer start for the same instance. Teardown therefore demotes and stops only while its own
     * generation is still the newest, so a stop that was already in flight can never demote or
     * destroy the service a later start has taken over. That race used to leave a
     * `startForegroundService()` request unanswered, which Android reports as
     * `RemoteServiceException$ForegroundServiceDidNotStartInTimeException`.
     */
    private val startGeneration = AtomicInteger(0)

    /** Recovery Governor: deterministic crash-loop protection. */
    private lateinit var recoveryGovernor: RecoveryGovernor
    private lateinit var recoveryGovernorStore: RecoveryGovernorStore
    private val recoveryGovernorLock = java.util.concurrent.locks.ReentrantLock()
    @Volatile private var currentRecoveryAttemptId: java.util.UUID? = null
    @Volatile private var currentSessionId: java.util.UUID = java.util.UUID.randomUUID()
    @Volatile private var previousSessionId: java.util.UUID? = null
    @Volatile private var previousCleanStopSessionId: java.util.UUID? = null

    /**
     * Platform start id of the newest start request, paired with [startGeneration]. Used to make
     * [stopSelf] stale-start-safe: a teardown that was already in flight cannot stop a service
     * instance that has since received a newer start.
     */
    private val currentStartId = AtomicInteger(0)

    /**
     * Guards generation reads, pending registration counts and stopping-state ownership transitions.
     * It is never held across suspension points or tunnel work.
     *
     * Lock order: tunnelMutex -> lifecycleLock (teardown checks), firewallEnabledMutex ->
     * lifecycleLock (registration and persistence checks), lifecycleLock -> policyLock
     * (successful finalization). No path acquires these in reverse, and no JVM monitor is held
     * across suspension. firewallEnabledMutex is a coroutine Mutex; its holder can suspend on a
     * DataStore write, but the main thread never waits for it.
     */
    private val lifecycleLock = Any()

    /**
     * Serializes persisted firewall-enabled writes and generation registration. A generation is
     * registered only while this mutex is held, so a newer start cannot be registered until any
     * older in-flight DataStore write has finished. Persisted writes run off the main thread.
     */
    private val firewallEnabledMutex = Mutex()

    /**
     * Explicit FIFO queue for command generation registration. The single consumer below registers
     * commands in send order. It is never held across branch work: each command's tunnel, teardown,
     * or persistence work runs on [serviceScope] after registration.
     */
    private val generationRegistrationQueue = Channel<GenerationRegistrationRequest>(Channel.UNLIMITED)
    private var generationRegistrationWorker: Job? = null

    /**
     * Number of commands whose generation has been reserved by [beginGenerationRegistration] but not
     * yet registered. While this is above zero, an older teardown or finalization must not run.
     */
    private val pendingGenerationRegistrations = AtomicInteger(0)

    /** Test-only gates; null in production. */
    internal var stopTeardownGate: (suspend () -> Unit)? = null
    internal var stopFinalizeGate: (() -> Unit)? = null
    internal var stopBeforeTunnelMutexObserver: ((generation: Int) -> Unit)? = null
    internal var stopTeardownObserver: ((generation: Int) -> Unit)? = null
    internal var lifetimeShutdownFlushObserver: ((generation: Int) -> Unit)? = null
    internal var firewallPersistenceAttemptGate: (suspend (generation: Int, enabled: Boolean) -> Unit)? = null
    internal var firewallPersistenceCommitGate: (suspend (generation: Int, enabled: Boolean) -> Unit)? = null
    internal var firewallPersistenceObserver: ((generation: Int, enabled: Boolean, committed: Boolean) -> Unit)? = null
    internal var generationRegistrationAttemptObserver: (() -> Unit)? = null
    internal var generationRegistrationObserver: ((generation: Int) -> Unit)? = null

    /** Test-only snapshots for waiting on the serialized generation registration. */
    internal val currentStartGeneration: Int
        get() = startGeneration.get()
    internal val pendingStartGenerationRegistrations: Int
        get() = pendingGenerationRegistrations.get()
    internal val isStopping: Boolean
        get() = stopping
    internal val stoppingOwnerGeneration: Int
        get() = synchronized(lifecycleLock) {
            if (stoppingState) stoppingGeneration else 0
        }

    /**
     * In-memory acknowledgement that durable recovery blocking has been observed by this service
     * instance. The durable marker remains authoritative across process death.
     */
    @Volatile
    private var recoveryBlockAcknowledged = false

    /**
     * A user start or reload request that arrived while recovery was blocked. It stays set until a
     * tunnel rebuild succeeds, so a request is not silently dropped. It is never retried on a timer.
     */
    private val deferredTunnelRequest = java.util.concurrent.atomic.AtomicBoolean(false)

    private val deferredTunnelReplayCount = java.util.concurrent.atomic.AtomicInteger(0)

    @Volatile
    internal var tunnelRebuildOutcome: TunnelRebuildOutcome? = null
        private set

    internal val lastTunnelOutcome: TunnelRebuildOutcome?
        get() = tunnelRebuildOutcome
    internal val lastRebuildOutcome: TunnelRebuildOutcome?
        get() = tunnelRebuildOutcome
    internal val rebuildOutcome: TunnelRebuildOutcome?
        get() = tunnelRebuildOutcome
    internal val lastTunnelRebuildResult: TunnelRebuildOutcome?
        get() = tunnelRebuildOutcome

    internal val deferredReplayCount: Int
        get() = deferredTunnelReplayCount.get()
    internal val deferredTunnelReplayCountValue: Int
        get() = deferredTunnelReplayCount.get()
    internal val tunnelDeferredReplayCount: Int
        get() = deferredTunnelReplayCount.get()

    @Volatile
    private var pendingRecoveryAuthorization: RecoveryAuthorization? = null

    @Volatile
    private var pendingRecoveryAuthorizationConsumed: Boolean = false

    /**
     * Request IDs that have already been consumed, with their authorization expiry time.
     * Expired entries may be evicted; unexpired entries are retained for replay protection.
     */
    private val consumedRecoveryAuthorizationIds = mutableMapOf<UUID, Long>()

    /**
     * Test-only gate used to pause rebuild work deterministically after acquiring [tunnelMutex]
     * and before authoritative checks or TUN work. It is null in production.
     */
    internal var tunnelWorkGate: (suspend () -> Unit)? = null

    /**
     * Test-only gate for an authorized recovery rebuild only; runs at the same point as
     * [tunnelWorkGate] but is never reached by an ordinary rebuild. It is null in production.
     */
    internal var recoveryWorkGate: (suspend () -> Unit)? = null

    private val recentBlockedLock = Any()
    private val recentBlockedQueue = ArrayDeque<String>()
    private val dnsStatsPublisher = CoalescingPublisher(
        minIntervalMs = DNS_STATS_MIN_PUBLISH_INTERVAL_MS,
        clock = { SystemClock.elapsedRealtime() },
        scope = serviceScope,
        publish = { publishDnsStatsNow() },
        canPublish = { !stopping }
    )
    private val packetLogThrottleMap = HashMap<String, Long>()
    private val appLabelCache = ConcurrentHashMap<String, String>(64)

    /**
     * Memoises `getConnectionOwnerUid` per 4-tuple for packet attribution, DNS owner lookup, and
     * SNI diagnostics. Each lookup is a binder round trip to netd; the owner of a live socket never
     * changes, so repeating it per packet or per DNS query only stalls the TUN read loop. Bounded
     * (128 entries, 10 s) and cleared on teardown.
     */
    private val flowOwnerCache = BoundedFlowCache<PacketOwner>()
    /** Bounded, short-TTL cache for definitive owner-lookup misses (uid <= 0). */
    private val negativeFlowOwnerCache = BoundedFlowCache<Unit>(maxEntries = 128, ttlMs = 2_500L)
    private val flowOwnerCacheLock = Any()

    private lateinit var preferences: FirewallPreferences

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // The shared capture is now reused for a few seconds; a connectivity event is the one
            // moment it must not be, so drop it here instead of shortening the TTL again.
            NetworkSnapshotProvider.shared.invalidate()
            if (stopping) return
            val caps = connectivityManager?.getNetworkCapabilities(network) ?: return
            val membershipChanged = updateNetworkSet(network, caps, available = true)
            val capabilityChanged = meaningfulCapabilityChange(network, caps)
            if (membershipChanged || capabilityChanged) onNetworkChanged()
            if (membershipChanged || capabilityChanged) recomputeNetworkAndRebuild()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            NetworkSnapshotProvider.shared.invalidate()
            if (stopping) return
            val membershipChanged = updateNetworkSet(network, networkCapabilities, available = true)
            val capabilityChanged = meaningfulCapabilityChange(network, networkCapabilities)
            if (capabilityChanged) onNetworkChanged()
            if (membershipChanged || capabilityChanged) recomputeNetworkAndRebuild()
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
            NetworkSnapshotProvider.shared.invalidate()
            if (stopping) return
            val linkChanged = meaningfulLinkPropertyChange(network, linkProperties)
            if (!linkChanged) return
            onNetworkChanged()
            recomputeNetworkAndRebuild()
        }

        override fun onLost(network: Network) {
            NetworkSnapshotProvider.shared.invalidate()
            onNetworkChanged()
            if (stopping) return
            synchronized(this@NetGateVpnService) {
                wifiNetworks.remove(network)
                cellularNetworks.remove(network)
                otherNetworks.remove(network)
            }
            capabilitySignatures.remove(network)
            linkPropertySignatures.remove(network)
            recomputeNetworkAndRebuild()
        }
    }

    /**
     * A different underlying network means both remembered answers and pooled DoH connections were
     * produced for the old route. Blocked answers are never cached, so this only affects stale
     * addresses; the pool drain avoids a failed request on a connection bound to a dead interface.
     * Kept off [ConnectivityManager.NetworkCallback.onCapabilitiesChanged], which fires far more
     * often than the network actually changes.
     */
    private fun onNetworkChanged() {
        // A new underlying network invalidates every remembered answer and pooled connection, on
        // both the DNS and the proxy/DoH paths: keeping any of them would serve stale addresses or
        // a dead-interface connection. Autopilot DPI strategy is likewise network-dependent.
        DnsResponseCache.clear()
        proxyAddressCache.clear()
        DpiBypassEngine.clearAutopilotCache()
        AdBlockFilterEngine.closeDohConnections()
        TlsSniInspector.clearFlowStates()
    }

    override fun onCreate() {
        super.onCreate()
        AppLogCollector.onServiceStarted("NetGateVpnService")
        startGenerationRegistrationWorker()
        preferences = FirewallPreferences(applicationContext)
        lifetimeCounterCoordinator = LifetimeCounterFlushCoordinator(
            LifetimeCounterFlushCoordinator.FirewallPreferencesLifetimeCounterPersistence(preferences)
        )
        serviceScope.launch { runCatching { lifetimeCounterCoordinator.ensureSeeded() } }
        lifetimeCounterScheduledFlushJob = serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(1500L)
                runCatching { lifetimeCounterCoordinator.flush() }
            }
        }
        recoveryGovernorStore = RecoveryGovernorStore.createDefault(applicationContext)
        recoveryGovernor = RecoveryGovernor()
        val loadResult = recoveryGovernorStore.loadWithResult()
        val govFile = java.io.File(applicationContext.noBackupFilesDir, "recovery_governor.json")
        val backupFile = java.io.File(applicationContext.noBackupFilesDir, "recovery_governor.v1.bak")
        val dir = applicationContext.noBackupFilesDir
        val govReadable = dir.exists() && dir.isDirectory && dir.canRead() && (!govFile.exists() || govFile.canRead())
        val govReadSucceeded = when (loadResult.outcome) {
            com.aistudio.netgate.service.recovery.StoreLoadOutcome.CORRUPT -> false
            com.aistudio.netgate.service.recovery.StoreLoadOutcome.MISSING -> true
            else -> true
        }
        val backupReadable = dir.exists() && dir.isDirectory && dir.canRead() && (!backupFile.exists() || backupFile.canRead())
        val installationState = com.aistudio.netgate.service.recovery.InstallationStateDetector.detect(
            listOf(
                com.aistudio.netgate.service.recovery.StateSignal("recovery_governor", govFile.exists(), govReadable, govReadSucceeded),
                com.aistudio.netgate.service.recovery.StateSignal("recovery_governor_backup", backupFile.exists(), backupReadable, backupReadable)
            )
        )
        val startupDecision = com.aistudio.netgate.service.recovery.RecoveryStartupCoordinator.decide(
            loadResult.outcome,
            installationState
        )
        if (startupDecision.activateRecoveryBlock) {
            RecoveryBlockStore.getInstance(applicationContext).activate()
            recoveryBlockAcknowledged = true
        }
        val loadedSnap = if (startupDecision.allowSnapshotRestore) loadResult.snapshot else null
        // Capture persisted pair BEFORE replacing
        val persistedPrevSession = loadedSnap?.previousSessionId
        val persistedCleanStop = loadedSnap?.previousCleanStopSessionId
        val persistedAttemptInProgress = loadedSnap?.attemptInProgress ?: false
        val persistedAttemptId = loadedSnap?.currentAttemptId
        val persistedFinalized = loadedSnap?.finalizedAttemptIds ?: emptySet()
        loadedSnap?.let { snap ->
            recoveryGovernor.restore(snap)
            previousSessionId = snap.previousSessionId
            previousCleanStopSessionId = snap.previousCleanStopSessionId
            // Interrupted attempt detection: previous session did not stop cleanly
            // Compare persisted pair from previous process; do not use new session ID
            val unexpectedTermination = persistedPrevSession != null &&
                persistedPrevSession != persistedCleanStop
            if (unexpectedTermination &&
                persistedAttemptInProgress && persistedAttemptId != null &&
                persistedAttemptId !in persistedFinalized) {
                // Finalize the interrupted attempt exactly once
                recoveryGovernorLock.lock()
                try {
                    recoveryGovernor.recordFailure(persistedAttemptId, "INTERRUPTED_ATTEMPT_DETECTED")
                    recoveryGovernor.setAttemptInProgress(false)
                    recoveryGovernor.setCurrentAttemptId(null)
                    recoveryGovernor.setAttemptStartedMillis(null)
                    recoveryGovernorStore.save(recoveryGovernor.snapshot())
                } finally {
                    recoveryGovernorLock.unlock()
                }
            }
        }
        // Generate new session ID
        currentSessionId = java.util.UUID.randomUUID()
        // Persist new session identity only when the coordinator allows it.
        if (startupDecision.allowSessionPersistence) {
            recoveryGovernorLock.lock()
            try {
                recoveryGovernor.setPreviousSessionId(currentSessionId)
                recoveryGovernor.setPreviousCleanStopSessionId(null)
                recoveryGovernor.setAttemptInProgress(false)
                recoveryGovernor.setCurrentAttemptId(null)
                recoveryGovernor.setAttemptStartedMillis(null)
                recoveryGovernorStore.save(recoveryGovernor.snapshot())
            } finally {
                recoveryGovernorLock.unlock()
            }
        }
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        createNotificationChannel()
        registerPhysicalNetworkCallback()
        observeRules()
        observeTimers()
        observeWifiAutomation()
        observeAdvancedSettings()
    }

    private fun observeAdvancedSettings() {
        advancedPrefsJob?.cancel()
        advancedPrefsJob = serviceScope.launch {
            AdvancedPreferences(applicationContext).flow.collect { advanced ->
                killSwitchLockdown = advanced.killSwitchEngaged
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Reserve a registration slot before promoting so a newer command invalidates any old
        // teardown immediately. The generation itself is registered under firewallEnabledMutex in
        // delivery order on serviceScope, so onStartCommand never waits for a DataStore write.
        beginGenerationRegistration(startId)
        var registrationQueued = false
        var result = START_NOT_STICKY
        try {
            // The self-test holds SettingsWriteLock and manages the firewall state itself; its
            // commands must not write preferences from a different coroutine and block on that lock.
            val selfTestRestart = intent?.getBooleanExtra(EXTRA_SELF_TEST_RESTART, false) == true
            selfTestRestartInProgress = selfTestRestart

            // Answer the start request first: consent checks, the VPN slot claim, rule observers and
            // tunnel setup all run after this. Promoting here also covers the stop and reload commands,
            // which can be delivered while a foreground-service start is pending and must never return
            // without a startForeground() call.
            promoteToForeground()

            result = when (intent?.action) {
                ACTION_STOP -> {
                    cleanShutdownRequested = true
                    val preserveFirewallEnabled = intent?.getBooleanExtra(EXTRA_PRESERVE_FIREWALL_ENABLED, false) == true
                    AppLogCollector.info("Service", "Firewall VPN service stopping", "Received ACTION_STOP command")
                    registrationQueued = launchAfterGenerationRegistration { generation ->
                        if (!isGenerationActive(generation)) return@launchAfterGenerationRegistration
                        if (!selfTestRestart && !preserveFirewallEnabled &&
                            !setFirewallEnabledForGeneration(generation, false)
                        ) return@launchAfterGenerationRegistration
                        stopFirewall(generation)
                    }
                    START_NOT_STICKY
                }
                ACTION_RELOAD_RULES -> {
                    if (prepare(this) != null) {
                        AppLogCollector.warn("Service", "Firewall reload aborted", "Missing VpnService consent")
                        registrationQueued = launchAfterGenerationRegistration { generation ->
                            if (!isGenerationActive(generation)) return@launchAfterGenerationRegistration
                            if (!setFirewallEnabledForGeneration(generation, false)) return@launchAfterGenerationRegistration
                            stopFirewall(generation)
                        }
                        START_NOT_STICKY
                    } else if (!VpnSessionCoordinator.instance.claimLocalFirewall()) {
                        // Android allows a single VpnService per profile: if the VPN Guard tunnel owns the
                        // slot (or a transition is in flight) this service must not establish a second one.
                        AppLogCollector.warn("Service", "Firewall reload skipped", "VPN Guard currently holds the system VPN slot")
                        registrationQueued = launchAfterGenerationRegistration { generation ->
                            if (!isGenerationActive(generation)) return@launchAfterGenerationRegistration
                            if (!setFirewallEnabledForGeneration(generation, false)) return@launchAfterGenerationRegistration
                            stopFirewall(generation)
                        }
                        START_NOT_STICKY
                    } else {
                        AppLogCollector.info("Service", "Reloading firewall rules", "Rebuilding NetGate VPN tunnel")
                        registrationQueued = launchAfterGenerationRegistration(Dispatchers.IO) { generation ->
                            if (!isGenerationActive(generation)) return@launchAfterGenerationRegistration
                            val store = RecoveryBlockStore.getInstance(applicationContext)
                            if (store.isBlocked() || recoveryBlockAcknowledged) {
                                deferTunnelRequest("Reload requested while a recovery block is active")
                                return@launchAfterGenerationRegistration
                            }
                            refreshKillSwitchLockdown()
                            rebuildTunnel(forceRebuild = true, expectedGeneration = generation)
                        }
                        START_STICKY
                    }
                }
                ACTION_RECOVER_SETTINGS -> {
                    promoteToForeground()
                    val requestIdString = intent?.getStringExtra(EXTRA_RECOVERY_REQUEST_ID)
                    val requestId = runCatching { java.util.UUID.fromString(requestIdString) }.getOrNull()
                    AppLogCollector.info("Service", "Recovery rebuild requested", "Authorized recovery command received")
                    registrationQueued = launchAfterGenerationRegistration(Dispatchers.IO) { generation ->
                        val lookup = RecoveryServiceBridge.lookup(requestId)
                        if (lookup == null) {
                            RecoveryServiceBridge.complete(
                                requestId ?: java.util.UUID.randomUUID(),
                                Result.failure(IllegalStateException("Unknown recovery request"))
                            )
                            return@launchAfterGenerationRegistration
                        }
                        val (authorization, deferred) = lookup
                        var result: Result<Unit>? = null
                        try {
                            registerRecoveryAuthorization(authorization)
                            result = runAuthorizedRecoveryRebuild(authorization)
                        } catch (throwable: Throwable) {
                            result = Result.failure(throwable)
                        } finally {
                            withContext(NonCancellable) {
                                clearPendingRecoveryAuthorization(authorization)
                            }
                            RecoveryServiceBridge.complete(
                                authorization.requestId,
                                result ?: Result.failure(IllegalStateException("Recovery did not complete"))
                            )
                        }
                    }
                    START_STICKY
                }
                else -> {
                    // A fresh start clears stale DPI telemetry and then enables recording for the last
                    // known mode. Sharing policyLock with the preference observer keeps a stale OFF
                    // read from disabling telemetry after a newer ON transition. The observer updates
                    // the mode again as soon as fresh preferences arrive.
                    synchronized(policyLock) {
                        DpiTelemetry.onServiceStarted(latestDpiBypassMode)
                    }
                    if (prepare(this) != null) {
                        AppLogCollector.warn("Service", "Firewall start aborted", "Missing VpnService consent")
                        registrationQueued = launchAfterGenerationRegistration { generation ->
                            if (!isGenerationActive(generation)) return@launchAfterGenerationRegistration
                            if (!selfTestRestart && !setFirewallEnabledForGeneration(generation, false)) {
                                return@launchAfterGenerationRegistration
                            }
                            stopFirewall(generation)
                        }
                        START_NOT_STICKY
                    } else if (!VpnSessionCoordinator.instance.claimLocalFirewall()) {
                        AppLogCollector.warn("Service", "Firewall start deferred", "VPN Guard holds the VPN slot")
                        registrationQueued = launchAfterGenerationRegistration { generation ->
                            if (!isGenerationActive(generation)) return@launchAfterGenerationRegistration
                            if (!selfTestRestart && !setFirewallEnabledForGeneration(generation, false)) {
                                return@launchAfterGenerationRegistration
                            }
                            stopFirewall(generation)
                        }
                        START_NOT_STICKY
                    } else {
                        AppLogCollector.info("Service", "Firewall VPN service started", "Initializing tunnel and rule engine")
                        ServiceEventLog.record(
                            LiveServiceId.VPN_SERVICE,
                            ServiceEventKind.STARTED,
                            "Firewall service started"
                        )
                        registrationQueued = launchAfterGenerationRegistration(Dispatchers.IO) { generation ->
                            if (!isGenerationActive(generation)) return@launchAfterGenerationRegistration
                            val store = RecoveryBlockStore.getInstance(applicationContext)
                            if (store.isBlocked() || recoveryBlockAcknowledged) {
                                // Keep the request. The startup recovery rebuild, or the next reload after
                                // the marker clears, serves it; the durable firewall-enabled preference
                                // also keeps the user's intent across this process life.
                                deferTunnelRequest("Start requested while a recovery block is active")
                                if (!_runtimeState.value.isServiceRunning) {
                                    stopSelfResult(startId)
                                }
                                return@launchAfterGenerationRegistration
                            }
                            if (!selfTestRestart && !setFirewallEnabledForGeneration(generation, true)) {
                                return@launchAfterGenerationRegistration
                            }
                            // The kill switch has to be known before the TUN is planned: a per-app or hybrid
                            // plan would leave most apps outside the tunnel and leak while it is engaged.
                            refreshKillSwitchLockdown()
                            recomputeNetworkAndRebuild(generation)
                        }
                        START_STICKY
                    }
                }
            }
        } catch (throwable: Throwable) {
            // No queue entry was created, so release the reservation instead of leaving it pending.
            if (!registrationQueued) {
                cancelPendingGenerationRegistrationReservation()
            }
            throw throwable
        }
        return result
    }

    /**
     * Reserves the delivery order of a command synchronously. This runs on the main thread and
     * never waits for persistence; it only updates the start id and the pending count under the
     * short [lifecycleLock].
     */
    private fun beginGenerationRegistration(startId: Int) {
        synchronized(lifecycleLock) {
            currentStartId.set(startId)
            pendingGenerationRegistrations.incrementAndGet()
            // Every newly delivered command supersedes any stopping state owned by an older stop.
            stoppingState = false
            stoppingGeneration = 0
        }
    }

    private fun cancelPendingGenerationRegistrationReservation() {
        synchronized(lifecycleLock) {
            pendingGenerationRegistrations.decrementAndGet()
        }
    }

    private fun isGenerationActiveLocked(generation: Int): Boolean =
        pendingGenerationRegistrations.get() == 0 && startGeneration.get() == generation

    internal fun beginStopping(generation: Int): Boolean =
        synchronized(lifecycleLock) {
            if (!isGenerationActiveLocked(generation)) return false
            if (stoppingState && stoppingGeneration == generation) return false
            stoppingState = true
            stoppingGeneration = generation
            true
        }

    internal fun clearStoppingIfOwned(generation: Int) {
        synchronized(lifecycleLock) {
            if (stoppingState && stoppingGeneration == generation) {
                stoppingState = false
                stoppingGeneration = 0
            }
        }
    }

    /**
     * Registers a new generation in command delivery order, then runs [block] with that generation
     * on [serviceScope]. The generation increment is serialized with persisted writes by
     * [firewallEnabledMutex]. [block] runs outside the registration lock so tunnel work, teardown
     * and DataStore writes cannot block the next command registration.
     */
    private data class GenerationRegistrationRequest(
        val context: CoroutineContext,
        val block: suspend (generation: Int) -> Unit
    )

    /** Single consumer that registers queued commands in FIFO delivery order. */
    private fun startGenerationRegistrationWorker() {
        generationRegistrationWorker?.cancel()
        generationRegistrationWorker = serviceScope.launch {
            try {
                for (request in generationRegistrationQueue) {
                    var reservationReleased = false
                    try {
                        generationRegistrationAttemptObserver?.invoke()
                        val generation = firewallEnabledMutex.withLock {
                            synchronized(lifecycleLock) {
                                startGeneration.incrementAndGet()
                            }
                        }
                        synchronized(lifecycleLock) {
                            pendingGenerationRegistrations.decrementAndGet()
                        }
                        reservationReleased = true
                        generationRegistrationObserver?.invoke(generation)
                        serviceScope.launch(request.context) {
                            request.block(generation)
                        }
                    } catch (throwable: Throwable) {
                        if (!reservationReleased) {
                            synchronized(lifecycleLock) {
                                pendingGenerationRegistrations.decrementAndGet()
                            }
                        }
                        throw throwable
                    }
                }
            } finally {
                // Closing the queue makes later trySend calls fail so their reservations are
                // released by the sender. Drain already-queued requests so cancellation or a
                // worker failure cannot strand them with pendingGenerationRegistrations > 0.
                generationRegistrationQueue.close()
                while (true) {
                    generationRegistrationQueue.tryReceive().getOrNull() ?: break
                    synchronized(lifecycleLock) {
                        pendingGenerationRegistrations.decrementAndGet()
                    }
                }
            }
        }
    }

    /**
     * Enqueues a command registration in delivery order, then runs its branch work on
     * [serviceScope]. The channel send never blocks the main thread, and the queue consumer is the
     * only place that increments [startGeneration].
     */
    private fun launchAfterGenerationRegistration(
        context: CoroutineContext = EmptyCoroutineContext,
        block: suspend (generation: Int) -> Unit
    ): Boolean {
        val result = generationRegistrationQueue.trySend(
            GenerationRegistrationRequest(context, block)
        )
        if (result.isFailure) {
            cancelPendingGenerationRegistrationReservation()
            return false
        }
        return true
    }

    /**
     * Answers a start request by promoting this service to the foreground immediately.
     *
     * The platform allows only a few seconds between `startForegroundService()` and
     * `startForeground()`, and a missed promotion kills the process whatever made startup slow, so
     * this runs before the consent check, the VPN slot claim, database observers and tunnel setup.
     * Notification construction is the one fallible step here; if it throws, a minimal notification
     * still answers the platform requirement and the failure is logged, instead of turning into a
     * foreground-service timeout crash.
     */
    internal fun promoteToForeground(
        notificationFactory: () -> Notification = {
            buildNotification(0, currentNetworkType, latestWebsiteFilterMode)
        }
    ) {
        val notification = runCatching(notificationFactory).getOrElse { error ->
            AppLogCollector.warn(
                "Service",
                "Foreground notification build failed",
                error::class.simpleName ?: "error"
            )
            minimalForegroundNotification()
        }
        try {
            startForegroundCompat(notification)
            recoveryGovernorLock.lock()
            try {
                recoveryGovernor.setForegroundPromotionBlocked(false)
                recoveryGovernorStore.save(recoveryGovernor.snapshot())
            } finally {
                recoveryGovernorLock.unlock()
            }
        } catch (e: Throwable) {
            AppLogCollector.warn("Service", "Foreground promotion failed", e::class.simpleName ?: "error")
            recoveryGovernorLock.lock()
            try {
                recoveryGovernor.setForegroundPromotionBlocked(true)
                recoveryGovernorStore.save(recoveryGovernor.snapshot())
            } finally {
                recoveryGovernorLock.unlock()
            }
            throw e
        }
    }

    private fun minimalForegroundNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(getString(R.string.firewall_notification_title))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

    /**
     * Completes a teardown only while [generation] is still the newest start request.
     *
     * Returns false, leaving foreground promotion and runtime state untouched, when a later start has
     * superseded this stop; [stopping] is cleared because that newer start wants the service running.
     */
    internal fun finalizeStopIfCurrent(generation: Int): Boolean {
        if (!isGenerationActive(generation)) {
            clearStoppingIfOwned(generation)
            return false
        }
        stopFinalizeGate?.invoke()
        return synchronized(lifecycleLock) {
            if (!isGenerationActiveLocked(generation)) {
                if (stoppingState && stoppingGeneration == generation) {
                    stoppingState = false
                    stoppingGeneration = 0
                }
                return@synchronized false
            }
            stoppingState = true
            stoppingGeneration = generation
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            synchronized(policyLock) {
                DpiTelemetry.onServiceStopped()
            }
            AdBlockAnalyticsHub.flushSnapshot()
            _runtimeState.value = VpnRuntimeState()
            val stopStartId = currentStartId.get()
            if (stopStartId > 0) {
                stopSelf(stopStartId)
            } else {
                stopSelf()
            }
            true
        }
    }

    /**
     * True when [generation] is still the newest registered generation and no newer command is
     * waiting to register. Teardown and finalization must stop when a newer command is pending,
     * even before that command has acquired [firewallEnabledMutex].
     */
    internal fun isGenerationActive(generation: Int): Boolean =
        synchronized(lifecycleLock) {
            isGenerationActiveLocked(generation)
        }

    private suspend fun setFirewallEnabledForGeneration(generation: Int, enabled: Boolean): Boolean {
        // Quick stale check before the gate and mutex. The authoritative check is repeated inside
        // firewallEnabledMutex, which is the same mutex used to register a newer generation. The
        // check also rejects a newer command that is waiting to register, not only one already
        // registered.
        if (!isGenerationActive(generation)) return false
        firewallPersistenceAttemptGate?.invoke(generation, enabled)
        return firewallEnabledMutex.withLock {
            if (!isGenerationActive(generation)) {
                firewallPersistenceObserver?.invoke(generation, enabled, false)
                return@withLock false
            }
            // Once this generation has passed the authoritative check while holding the mutex,
            // newer registration must wait for this write to finish before it can register.
            firewallPersistenceCommitGate?.invoke(generation, enabled)
            preferences.setFirewallEnabled(enabled)
            firewallPersistenceObserver?.invoke(generation, enabled, true)
            true
        }
    }

    override fun onRevoke() {
        AppLogCollector.warn("Service", "VPN permission revoked", "Android system or another VPN app revoked NetGate TUN")
        ServiceEventLog.record(
            LiveServiceId.VPN_SERVICE,
            ServiceEventKind.ERROR,
            "VPN permission revoked by the system",
            counter = ServiceEventCounter.PERMISSION_REVOKED
        )
        beginGenerationRegistration(currentStartId.get())
        launchAfterGenerationRegistration { generation ->
            if (setFirewallEnabledForGeneration(generation, false)) {
                stopFirewall(generation)
            }
        }
        VpnSessionCoordinator.instance.releaseLocalFirewall()
        super.onRevoke()
    }

    override fun onDestroy() {
        synchronized(lifecycleLock) {
            stoppingState = true
            stoppingGeneration = startGeneration.get()
        }
        // Record clean stop only for genuinely clean shutdowns
        if (cleanShutdownRequested) {
            runCatching {
                recoveryGovernorLock.lock()
                try {
                    recoveryGovernor.setPreviousCleanStopSessionId(currentSessionId)
                    recoveryGovernorStore.save(recoveryGovernor.snapshot())
                } finally {
                    recoveryGovernorLock.unlock()
                }
            }
        }
        AppLogCollector.onServiceStopped("NetGateVpnService")
        AppLogCollector.info("Service", "NetGateVpnService destroyed", "Released wakelock and closed TUN interface")
        ServiceEventLog.record(
            LiveServiceId.VPN_SERVICE,
            ServiceEventKind.STOPPED,
            "Firewall service stopped"
        )
        unregisterPhysicalNetworkCallback()
        activeRebuildJob.get()?.cancel()
        activeRebuildJob.set(null)
        synchronized(networkPublicationLock) {
            networkRebuildGeneration.incrementAndGet()
        }
        capabilitySignatures.clear()
        linkPropertySignatures.clear()
        rulesJob?.cancel()
        timerJob?.cancel()
        wifiAutomationJob?.cancel()
        advancedPrefsJob?.cancel()
        closeDnsAdmission()
        drainJob?.cancel()
        runCatching<Unit> { runBlocking { withTimeoutOrNull(2000L) { drainJob?.join() } } }
        runCatching<Unit> { runBlocking { withTimeoutOrNull(2000L) { awaitDnsDrain(2000L) } } }
        drainJob = null
        tunnelRetryJob?.cancel()
        tunnelRetryJob = null
        lifetimeCounterScheduledFlushJob?.cancel()
        runCatching<Unit> { runBlocking { withTimeoutOrNull(2000L) { lifetimeCounterScheduledFlushJob?.join() } } }
        lifetimeCounterScheduledFlushJob = null
        // Releases an operation lock that a tunnel rebuild may still be holding when we are torn down.
        BackgroundPowerHelper.releaseServiceWakeLock(TUNNEL_WAKE_LOCK_TAG)
        serviceScope.cancel()
        stopProxyServerLocked()
        synchronized(policyLock) {
            DpiTelemetry.onServiceStopped()
        }
        closeVpnInterface()
        // Best-effort durable flush using a lifecycle-independent scope; not guaranteed.
        // Do not run if normal shutdown already failed quiescence: a later success must not
        // conceal the earlier failure.
        if (!shutdownQuiescenceFailed.get()) {
            runCatching<Unit> {
                runBlocking {
                    withTimeoutOrNull(2000L) { lifetimeCounterCoordinator.shutdownFlush() }
                }
            }
        }
        lifetimeCounterScope.cancel()
        // SNI flow state belongs to this TUN session; clear it after packet processing stopped.
        TlsSniInspector.clearFlowStates()
        // Socket ownership belongs to this session; nothing may survive a restart.
        synchronized(flowOwnerCacheLock) {
            flowOwnerCache.clear()
            negativeFlowOwnerCache.clear()
        }
        clientSocketOwnerMemo.set(null)
        // Pooled DoH connections and in-flight lookups belong to the interface that just went away.
        AdBlockFilterEngine.closeDohConnections()
        AdBlockAnalyticsHub.flushSnapshot()
        AdBlockDiagnosticsHub.clear()
        _runtimeState.value = VpnRuntimeState()
        VpnSessionCoordinator.instance.releaseLocalFirewall()
        super.onDestroy()
    }

    /**
     * Reads the persisted kill-switch state before a tunnel is planned.
     *
     * The preference collector updates the same flag continuously, but it is asynchronous; on the
     * path that matters most (VPN Guard dropped, watchdog restarts the firewall) the first emission
     * can arrive after the TUN is already carrying traffic.
     */
    private suspend fun refreshKillSwitchLockdown() {
        killSwitchLockdown = runCatching {
            AdvancedPreferences(applicationContext).flow.first().killSwitchEngaged
        }.getOrDefault(killSwitchLockdown)
    }

    private fun observeTimers() {
        val db = NetGateDatabase.getInstance(applicationContext)
        timerJob = serviceScope.launch {
            AppTimerScheduler.processDueTimers(applicationContext)
            db.appTimerDao().observeAllTimers().collectLatest { timers ->
                if (timers.isEmpty()) return@collectLatest
                val nextExpiry = timers.minOf { it.expiresAtMillis }
                val waitMs = (nextExpiry - System.currentTimeMillis()).coerceAtLeast(25L)
                delay(waitMs)
                AppTimerScheduler.processDueTimers(applicationContext)
            }
        }
    }

    /**
     * Deadline-driven Wi-Fi automation.
     *
     * This loop used to wake every 2 s for the whole session — 1,800 wakeups an hour even with every
     * automation feature off. It now sleeps until the next real deadline (the global Wi-Fi timer or
     * the earliest expiring website rule) and is resumed immediately by [automationWake] when
     * preferences, rules or the throughput sampler change, so enforcement still reacts at once. Idle
     * auto-block is the only consumer that needs continuous throughput, so it keeps a fixed sample
     * interval — and only while it is enabled and nothing else is already sampling.
     */
    private fun observeWifiAutomation() {
        wifiAutomationJob = serviceScope.launch {
            coroutineScope {
                launch {
                    // Starting or stopping the speed monitor changes who samples throughput for idle.
                    SystemNetworkMonitor.serviceActiveFlow
                        .drop(1)
                        .collect { automationWake.trySend(Unit) }
                }
                while (isActive) {
                    val prefs: FirewallPreferencesState
                    val rules: List<WebsiteRuleEntity>
                    synchronized(policyLock) {
                        prefs = latestFullPreferences
                        rules = latestWebsiteRules
                    }
                    val nowMs = System.currentTimeMillis()

                    if (prefs.globalWifiTimerExpiresAtMillis > 0L &&
                        nowMs >= prefs.globalWifiTimerExpiresAtMillis
                    ) {
                        WifiAutomationManager.processDueWifiTimer(applicationContext)
                    }

                    val idleSampling = prefs.autoBlockWifiOnIdleEnabled &&
                        !SystemNetworkMonitor.isServiceActive
                    if (idleSampling) {
                        CpuDiagnosticEngine.recordInvocation(CpuDiagnosticEngine.Component.WIFI_AUTOMATION_SAMPLING)
                        val wifiSampleStart = System.nanoTime()
                        val telemetry = SystemNetworkMonitor.sampleNow(applicationContext)
                        CpuDiagnosticEngine.recordTiming(CpuDiagnosticEngine.Component.WIFI_AUTOMATION_SAMPLING, System.nanoTime() - wifiSampleStart)
                        WifiAutomationManager.evaluateIdleSample(
                            context = applicationContext,
                            activeNetworkType = telemetry.activeNetworkType,
                            totalBytesPerSec = telemetry.totalBytesPerSec,
                            prefs = prefs
                        )
                    }

                    if (rules.any { it.isEnabled && it.expiresAtMillis in 1..nowMs }) {
                        runCatching {
                            NetGateDatabase.getInstance(applicationContext)
                                .websiteRuleDao()
                                .deleteExpiredRules(nowMs)
                        }
                    }

                    val earliestRuleExpiryAtMs = rules.asSequence()
                        .filter { it.isEnabled && it.expiresAtMillis > 0L }
                        .minOfOrNull { it.expiresAtMillis } ?: 0L
                    awaitAutomationWork(
                        WifiAutomationScheduler.nextDelayMs(
                            nowMs = nowMs,
                            globalWifiTimerExpiresAtMs = prefs.globalWifiTimerExpiresAtMillis,
                            earliestRuleExpiryAtMs = earliestRuleExpiryAtMs,
                            idleSamplingActive = idleSampling
                        )
                    )
                }
            }
        }
    }

    /**
     * Suspends until [delayMs] has elapsed, or indefinitely (until a state change) when it is null.
     * [automationWake] is conflated, so a change that arrives while work is running already wakes the
     * next wait instead of being lost.
     */
    private suspend fun awaitAutomationWork(delayMs: Long?) {
        if (delayMs == null) {
            automationWake.receive()
        } else {
            withTimeoutOrNull(delayMs) { automationWake.receive() }
        }
    }

    private fun observeRules() {
        val db = NetGateDatabase.getInstance(applicationContext)
        rulesJob = serviceScope.launch {
            withContext(Dispatchers.IO) {
                db.websiteRuleDao().deleteExpiredRules(System.currentTimeMillis())
                val adDao = db.adFilterListDao()
                adDao.deleteFilterListsByIds(AdBlockFilterEngine.LEGACY_REMOVED_LIST_IDS.toList())
                adDao.insertMissingFilterLists(AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS)
                if (preferences.markBalancedDefaultsV2AppliedIfUnset()) {
                    adDao.getAllFilterListsOnce()
                        .filter { !it.id.startsWith("custom_") }
                        .forEach { entity ->
                            val shouldEnable = entity.id in AdBlockFilterEngine.BALANCED_DEFAULT_LIST_IDS
                            if (entity.isEnabled != shouldEnable) {
                                adDao.setListEnabled(entity.id, shouldEnable)
                            }
                        }
                }
            }
            val baseSnapshotFlow = combine(
                db.appNetworkRuleDao().observeAllRules(),
                db.websiteRuleDao().observeAllRules(),
                db.adFilterListDao().observeAllFilterLists(),
                preferences.preferencesFlow,
                db.adCustomRuleDao().observeAllRules()
            ) { appRules, websiteRules, adFilterLists, prefs, customRules ->
                RulesSnapshot(appRules, websiteRules, adFilterLists, prefs, customRules, emptyList())
            }
            combine(
                baseSnapshotFlow,
                db.familyPolicyDao().observeAllPolicies()
            ) { base, familyPolicies ->
                base.copy(familyPolicies = familyPolicies)
            }.collectLatest { snapshot ->
                // Skip redundant processing (and the tunnel rebuild below) when the rule/preference
                // state is identical to the last emission. Structural equality on the data class
                // makes this exact, so a genuinely unchanged DB re-emission costs nothing.
                if (snapshot == lastRulesStateSnapshot) return@collectLatest

                val prefs = snapshot.prefs
                val resolvedFamilyPolicy = resolveFamilyPolicyForActiveProfile(
                    prefs.smartProtectionProfile,
                    snapshot.familyPolicies
                )
                val adultFilterActive = resolvedFamilyPolicy?.adultContentFiltering?.let { config ->
                    config.isEnabled &&
                        config.mode == AdultContentFilterMode.FILTER &&
                        config.filterListIds.isNotEmpty()
                } == true
                val desiredAdSig = computeAdMatcherSignature(
                    isAdBlockerEnabled = prefs.isAdBlockerEnabled || adultFilterActive,
                    adFilterLists = snapshot.adFilterLists,
                    smartProtectionProfile = prefs.smartProtectionProfile,
                    customRules = snapshot.customRules
                )

                var rebuiltAdMatcher: AdBlockMatcherSnapshot? = null
                var rebuiltAdCount = 0
                val adMatcherChanged = desiredAdSig != lastAdMatcherSignature
                if (adMatcherChanged) {
                    if (!prefs.isAdBlockerEnabled && !adultFilterActive) {
                        rebuiltAdMatcher = AdBlockMatcherSnapshot.EMPTY
                        rebuiltAdCount = 0
                    } else {
                        val built = withContext(Dispatchers.IO) {
                            AdBlockFilterEngine.buildMatcherSnapshot(
                                applicationContext,
                                snapshot.adFilterLists,
                                customRules = snapshot.customRules,
                                activeProfileId = prefs.smartProtectionProfile.name
                            )
                        }
                        rebuiltAdMatcher = built
                        rebuiltAdCount = built.totalBlockedCount
                    }
                }

                synchronized(policyLock) {
                    latestFullPreferences = prefs
                    latestRules = snapshot.appRules
                    latestWebsiteRules = snapshot.websiteRules
                    latestWebsiteFilterMode = prefs.websiteFilterMode
                    latestBypassPackages = prefs.websiteBypassPackages
                    latestIsAdBlockerEnabled = prefs.isAdBlockerEnabled
                    latestIsEssentialPassthroughEnabled = prefs.isEssentialPassthroughEnabled
                    latestUseDohUpstream = prefs.useDohUpstream
                    latestUpstreamDnsTitle = prefs.selectedUpstreamDns.title
                    latestDohUrl = prefs.resolvedDohUrl()
                    latestUdpDnsServers = prefs.resolvedUdpDnsServers()
                    latestIsHttpsProxyEnabled = prefs.isHttpsProxyEnabled
                    latestHttpsProxyPort = prefs.httpsProxyPort.coerceIn(1024, 65535)
                    latestStripTrackingParams = prefs.isProxyStripTrackingParams
                    latestIsSafeSearchEnabled = resolvedFamilyPolicy?.safeSearchMode == SafeSearchMode.STRICT
                    latestYoutubeRestrictedMode = resolvedFamilyPolicy?.youtubeRestrictionMode
                        ?: YouTubeRestrictedMode.OFF
                    latestIsYoutubeAdBlockEnabled = prefs.isYoutubeAdBlockEnabled
                    latestSniProxyPreset = prefs.sniProxyPreset
                    latestCustomSniProxyHost = prefs.customSniProxyHost.trim()
                    latestCustomSniProxyPort = prefs.customSniProxyPort.coerceIn(1, 65535)
                    latestIsDeepMonitorEnabled = prefs.isDeepMonitorEnabled
                    latestGlobalWifiBlocked = prefs.globalWifiBlocked
                    // Update the shared mode and telemetry together under policyLock so a
                    // concurrent service start cannot apply an older mode after this one.
                    latestDpiBypassMode = prefs.dpiBypassMode
                    // DPI OFF clears telemetry; repeated ON updates and DNS reloads keep it.
                    DpiTelemetry.onDpiModeChanged(prefs.dpiBypassMode)
                    latestDpiFragmentChunkSize = prefs.dpiFragmentChunkSize
                    latestDpiFragmentDelayMs = prefs.dpiFragmentDelayMs
                    latestDpiIdleKeepAliveEnabled = prefs.dpiIdleKeepAliveEnabled
                    latestBlockQuicForDpiBypass = prefs.blockQuicForDpiBypass
                    latestAntiDnsPoisonEnabled = prefs.antiDnsPoisonEnabled
                    latestDnsTransportMode = prefs.dnsTransportMode
                    latestDnsCacheEnabled = prefs.dnsResponseCacheEnabled

                    // Rules, lists, upstreams and DPI/anti-poison settings all change what a
                    // remembered answer means, so any change drops the cache.
                    val dnsCacheSignature = listOf(
                        prefs.websiteFilterMode.name,
                        prefs.isAdBlockerEnabled.toString(),
                        prefs.selectedUpstreamDns.name,
                        prefs.customDohUrl,
                        prefs.customUdpDnsIp,
                        prefs.useDohUpstream.toString(),
                        prefs.dnsTransportMode.name,
                        prefs.dpiBypassMode.name,
                        prefs.blockQuicForDpiBypass.toString(),
                        prefs.antiDnsPoisonEnabled.toString(),
                        snapshot.appRules.size.toString(),
                        snapshot.websiteRules.joinToString(",") { "${it.domain}:${it.ruleType}:${it.isEnabled}" },
                        snapshot.adFilterLists.joinToString(",") { "${it.id}:${it.isEnabled}:${it.lastSyncedAt}" },
                        resolvedFamilyPolicy?.let {
                            "${it.profileId}:${it.safeSearchMode}:${it.youtubeRestrictionMode}:" +
                                "${it.activeProviderIds.sorted()}:${it.allowedExceptionDomains.sorted()}:" +
                                "${it.adultContentFiltering.mode}:${it.adultContentFiltering.isEnabled}:" +
                                "${it.adultContentFiltering.filterListIds.sorted()}"
                        } ?: "none"
                    ).joinToString("|")
                    if (lastDnsCacheSignature != null && lastDnsCacheSignature != dnsCacheSignature) {
                        DnsResponseCache.clear()
                    }
                    lastDnsCacheSignature = dnsCacheSignature
                    // Upstream, transport and anti-poison settings all feed the transport context.
                    dnsResolutionContextCache.invalidate()

                    if (adMatcherChanged && rebuiltAdMatcher != null) {
                        lastAdMatcherSignature = desiredAdSig
                        latestAdMatcherSnapshot = rebuiltAdMatcher
                        latestLoadedAdDomainsCount = rebuiltAdCount
                    }

                    policyRef.set(
                        NetworkPolicy.fromPreferencesAndRules(
                            prefs = prefs,
                            websiteRules = snapshot.websiteRules,
                            adMatcher = latestAdMatcherSnapshot,
                            blockedUids = latestBlockedUids,
                            blockedPackages = latestBlockedPackages,
                            familyPolicy = resolvedFamilyPolicy,
                            nowMillis = System.currentTimeMillis()
                        )
                    )
                }

                // Timers, idle thresholds and temporary-rule expiries just changed: wake the
                // automation loop instead of letting it poll for them.
                automationWake.trySend(Unit)

                rebuildTunnel(forceRebuild = false, expectedGeneration = startGeneration.get())

                // Record the snapshot only after processing (including the rebuild) completes, so a
                // cancelled or failed run is retried on the next emission instead of being skipped.
                lastRulesStateSnapshot = snapshot
            }
        }
    }

    private data class RulesSnapshot(
        val appRules: List<AppNetworkRuleEntity>,
        val websiteRules: List<WebsiteRuleEntity>,
        val adFilterLists: List<AdFilterListEntity>,
        val prefs: FirewallPreferencesState,
        val customRules: List<AdCustomRuleEntity>,
        val familyPolicies: List<FamilyPolicyEntity>
    )

    private fun resolveFamilyPolicyForActiveProfile(
        profile: SmartProtectionProfile,
        policies: List<FamilyPolicyEntity>
    ): ResolvedFamilyPolicy? {
        val profileId = profile.name
        val stored = policies
            .firstOrNull { it.profileId == profileId }
            ?.let { FamilyPolicyMapper.fromEntity(it).getOrNull() }
        return FamilyPolicyResolver.resolveForProfile(profileId, stored).getOrElse {
            FamilyPolicyResolver.resolveForProfile(profileId, null).getOrNull()
        }
    }

    private fun registerPhysicalNetworkCallback() {
        if (networkCallbackRegistered) return
        val cm = connectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        }
        seedInitialNetworks(cm)
    }

    private fun unregisterPhysicalNetworkCallback() {
        if (!networkCallbackRegistered) return
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
        networkCallbackRegistered = false
    }

    private fun seedInitialNetworks(cm: ConnectivityManager) {
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeNetwork != null && caps != null &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        ) {
            val changed = updateNetworkSet(activeNetwork, caps, available = true)
            if (changed) recomputeNetworkAndRebuild()
        } else {
            currentNetworkType = detectPhysicalNetworkFallback(cm)
            synchronized(networkPublicationLock) {
                _runtimeState.value = _runtimeState.value.copy(
                    isServiceRunning = true,
                    activeNetworkType = currentNetworkType
                )
            }
        }
    }

    private fun detectPhysicalNetworkFallback(cm: ConnectivityManager): ActiveNetworkType {
        @Suppress("DEPRECATION")
        val all = cm.allNetworks
        var hasWifi = false
        var hasCell = false
        var hasOther = false
        for (net in all) {
            val caps = cm.getNetworkCapabilities(net) ?: continue
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) continue
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> hasWifi = true
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> hasCell = true
                else -> hasOther = true
            }
        }
        return when {
            hasWifi -> ActiveNetworkType.WIFI
            hasCell -> ActiveNetworkType.MOBILE_DATA
            hasOther -> ActiveNetworkType.OTHER
            else -> ActiveNetworkType.NONE
        }
    }

    private fun updateNetworkSet(
        network: Network,
        caps: NetworkCapabilities,
        available: Boolean
    ): Boolean {
        if (stopping) return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        // Track whether any underlying-network set actually changed; capability callbacks can fire
        // repeatedly for the same network without altering membership, in which case a full recompute
        // (and tunnel rebuild) would only waste CPU. Legitimate transitions still set this true.
        var changed = false
        synchronized(this) {
            val isWifi = available && hasInternet && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val isCell = available && hasInternet && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            val isOther = available && hasInternet && !isWifi && !isCell

            if (isWifi) changed = changed || wifiNetworks.add(network) else changed = changed || wifiNetworks.remove(network)
            if (isCell) changed = changed || cellularNetworks.add(network) else changed = changed || cellularNetworks.remove(network)
            if (isOther) changed = changed || otherNetworks.add(network) else changed = changed || otherNetworks.remove(network)
        }
        return changed
    }

    private fun meaningfulCapabilityChange(network: Network, caps: NetworkCapabilities): Boolean {
        val signature = 31 * (if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) 1 else 0) +
            37 * (if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) 1 else 0) +
            41 * (if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) 1 else 0) +
            43 * (if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) 1 else 0) +
            47 * (if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) 1 else 0) +
            53 * caps.linkDownstreamBandwidthKbps +
            59 * caps.linkUpstreamBandwidthKbps +
            61 * (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) (caps.transportInfo?.hashCode() ?: 0) else 0)
        val previous = capabilitySignatures.put(network, signature)
        return previous == null || previous != signature
    }

    private fun meaningfulLinkPropertyChange(network: Network, linkProperties: android.net.LinkProperties): Boolean {
        val signature = linkProperties.interfaceName.hashCode() * 31 +
            linkProperties.dnsServers.hashCode() * 37 +
            linkProperties.routes.hashCode() * 41 +
            (linkProperties.domains?.hashCode() ?: 0) * 43 +
            (linkProperties.httpProxy?.hashCode() ?: 0) * 47 +
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) linkProperties.mtu else 0) * 53
        val previous = linkPropertySignatures.put(network, signature)
        return previous == null || previous != signature
    }

    internal fun recomputeNetworkAndRebuildForTesting(serviceGeneration: Int = startGeneration.get()) =
        recomputeNetworkAndRebuild(serviceGeneration)

    /** Test seam: launch [stopFirewall] on [serviceScope] and return its job for deterministic joining. */
    internal fun launchStopFirewallForTesting(generation: Int): kotlinx.coroutines.Job =
        serviceScope.launch { stopFirewall(generation) }

    internal val networkRebuildGenerationForTesting: Int
        get() = networkRebuildGeneration.get()

    internal fun activeRebuildJobForTesting(): kotlinx.coroutines.Job? = activeRebuildJob.get()

    internal fun triggerCapabilitiesChangedForTesting(
        network: Network,
        caps: NetworkCapabilities
    ) {
        networkCallback.onCapabilitiesChanged(network, caps)
    }

    internal fun triggerLinkPropertiesChangedForTesting(
        network: Network,
        linkProperties: android.net.LinkProperties
    ) {
        networkCallback.onLinkPropertiesChanged(network, linkProperties)
    }

    internal fun triggerAvailableForTesting(network: Network, caps: NetworkCapabilities) {
        networkCallback.onAvailable(network)
    }

    internal fun triggerLostForTesting(network: Network) {
        networkCallback.onLost(network)
    }

    private fun recomputeNetworkAndRebuild(serviceGeneration: Int = startGeneration.get()) {
        if (stopping || startGeneration.get() != serviceGeneration) return
        val nextType = synchronized(this) {
            when {
                wifiNetworks.isNotEmpty() -> ActiveNetworkType.WIFI
                cellularNetworks.isNotEmpty() -> ActiveNetworkType.MOBILE_DATA
                otherNetworks.isNotEmpty() -> ActiveNetworkType.OTHER
                else -> ActiveNetworkType.NONE
            }
        }
        // Monotonic network/rebuild generation. Serialize the increment, selected network type,
        // and underlying-network publication so an older request cannot overwrite newer state.
        val requestGeneration = synchronized(networkPublicationLock) {
            if (stopping || startGeneration.get() != serviceGeneration) return
            val generation = networkRebuildGeneration.incrementAndGet()
            currentNetworkType = nextType
            applyUnderlyingNetworksLocked(nextType)
            generation
        }
        serviceScope.launch {
            // Saved Wi-Fi profiles and the network-aware automation follow the network, not the
            // other way round: each only ever adds or releases its own lock, so manual locks,
            // profiles and timers stay untouched. Profiles run first because they own the lock.
            if (networkRebuildGeneration.get() != requestGeneration || stopping) return@launch
            WifiAutomationManager.applyWifiProfileForNetwork(applicationContext, nextType)
            WifiAutomationManager.applyNetworkAutomationForNetwork(applicationContext, nextType)
        }
        // Coalesce: supersede any in-flight rebuild request.
        activeRebuildJob.get()?.cancel()
        val job = serviceScope.launch {
            if (startGeneration.get() != serviceGeneration || stopping) return@launch
            if (networkRebuildGeneration.get() != requestGeneration) return@launch
            rebuildTunnel(forceRebuild = false, expectedGeneration = serviceGeneration, networkGeneration = requestGeneration)
        }
        activeRebuildJob.set(job)
    }

    private fun isNetworkGenerationCurrent(expectedGeneration: Int): Boolean =
        synchronized(networkPublicationLock) {
            networkRebuildGeneration.get() == expectedGeneration
        }

    private fun awaitPublicationAttempt(kind: PublicationKind) {
        publicationAttemptGate?.invoke(kind)
    }

    private fun applyUnderlyingNetworksLocked(networkType: ActiveNetworkType) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP_MR1) return
        val underlying: Array<Network>? = synchronized(this) {
            when (networkType) {
                ActiveNetworkType.WIFI -> wifiNetworks.toTypedArray().takeIf { it.isNotEmpty() }
                ActiveNetworkType.MOBILE_DATA -> cellularNetworks.toTypedArray().takeIf { it.isNotEmpty() }
                ActiveNetworkType.OTHER -> otherNetworks.toTypedArray()
                    .ifEmpty { (wifiNetworks + cellularNetworks).toTypedArray() }
                    .takeIf { it.isNotEmpty() }
                ActiveNetworkType.NONE -> emptyArray()
            }
        }
        runCatching { setUnderlyingNetworks(underlying) }
    }

    private fun syncUnderlyingNetworks(
        networkType: ActiveNetworkType,
        expectedGeneration: Int = networkRebuildGeneration.get()
    ): Boolean {
        if (!isNetworkGenerationCurrent(expectedGeneration)) return false
        awaitPublicationAttempt(PublicationKind.UNDERLYING_NETWORKS)
        return synchronized(networkPublicationLock) {
            if (networkRebuildGeneration.get() != expectedGeneration) return@synchronized false
            applyUnderlyingNetworksLocked(networkType)
            true
        }
    }

    private fun publishRuntimeStateIfCurrent(
        networkGeneration: Int,
        isTunnelActive: Boolean,
        netType: ActiveNetworkType,
        blockedCount: Int,
        websiteMode: WebsiteFilterMode,
        adBlockEnabled: Boolean,
        tunnelMode: FirewallTunnelMode? = latestTunnelMode
    ): Boolean {
        if (!isNetworkGenerationCurrent(networkGeneration)) return false
        awaitPublicationAttempt(PublicationKind.RUNTIME_STATE)
        return synchronized(networkPublicationLock) {
            if (networkRebuildGeneration.get() != networkGeneration) return@synchronized false
            publishRuntimeState(
                isTunnelActive = isTunnelActive,
                netType = netType,
                blockedCount = blockedCount,
                websiteMode = websiteMode,
                adBlockEnabled = adBlockEnabled,
                tunnelMode = tunnelMode
            )
            true
        }
    }

    private fun updateNotificationIfCurrent(
        networkGeneration: Int,
        blockedCount: Int,
        networkType: ActiveNetworkType,
        websiteMode: WebsiteFilterMode,
        adBlockEnabled: Boolean
    ): Boolean {
        if (!isNetworkGenerationCurrent(networkGeneration)) return false
        awaitPublicationAttempt(PublicationKind.NOTIFICATION)
        return synchronized(networkPublicationLock) {
            if (networkRebuildGeneration.get() != networkGeneration) return@synchronized false
            updateNotification(blockedCount, networkType, websiteMode, adBlockEnabled)
            true
        }
    }

    private fun resolvePackageUid(pkg: String): Int? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L)).uid
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(pkg, 0).uid
        }
    }.getOrNull()

    private fun isPackageInstalled(pkg: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(pkg, 0)
        }
        true
    }.getOrDefault(false)

    private suspend fun rebuildTunnel(
        forceRebuild: Boolean,
        expectedGeneration: Int = startGeneration.get(),
        networkGeneration: Int = networkRebuildGeneration.get()
    ) =
        // A bounded wake lock, not a session-long one: this is the one tunnel path that is not driven
        // by packets arriving, so the CPU must not doze off between establish() and the drain job
        // starting. It ends with the block (or the 20 s safety timeout) instead of with the service.
        BackgroundPowerHelper.withServiceWakeLock(
            context = applicationContext,
            tag = TUNNEL_WAKE_LOCK_TAG,
            timeoutMs = BackgroundPowerHelper.OPERATION_WAKE_LOCK_TIMEOUT_MS
        ) {
            if (startGeneration.get() != expectedGeneration) return@withServiceWakeLock
            if (networkRebuildGeneration.get() != networkGeneration) return@withServiceWakeLock
            tunnelMutex.withLock {
                if (startGeneration.get() != expectedGeneration) return@withLock
                // Mark attempt in progress for interrupted-detection
                if (currentRecoveryAttemptId == null) {
                    currentRecoveryAttemptId = java.util.UUID.randomUUID()
                    recoveryGovernorLock.lock()
                    try {
                        recoveryGovernor.setAttemptInProgress(true)
                        recoveryGovernor.setCurrentAttemptId(currentRecoveryAttemptId)
                        recoveryGovernor.setAttemptStartedMillis(System.currentTimeMillis())
                        recoveryGovernorStore.save(recoveryGovernor.snapshot())
                    } finally {
                        recoveryGovernorLock.unlock()
                    }
                }
                if (networkRebuildGeneration.get() != networkGeneration) return@withLock
                val outcome = rebuildTunnelLocked(forceRebuild, expectedGeneration, networkGeneration = networkGeneration)
                tunnelRebuildOutcome = outcome
                if (outcome == TunnelRebuildOutcome.TUNNEL_STARTED) {
                    recordGovernorSuccess()
                }
                // A deferred request is served only by a rebuild that actually completed the VPN
                // lifecycle; a mere function return is not enough.
                if ((outcome == TunnelRebuildOutcome.TUNNEL_STARTED ||
                            outcome == TunnelRebuildOutcome.TUNNEL_NOT_REQUIRED) &&
                    deferredTunnelRequest.get()
                ) {
                    deferredTunnelRequest.set(false)
                }
            }
        }

    /** Body of [rebuildTunnel]; runs under [tunnelMutex] and a bounded wake lock. */
    private suspend fun rebuildTunnelLocked(
        forceRebuild: Boolean,
        rebuildGeneration: Int,
        recoveryAuthorization: RecoveryAuthorization? = null,
        networkGeneration: Int = networkRebuildGeneration.get()
    ): TunnelRebuildOutcome {
        if (recoveryAuthorization != null) {
            recoveryWorkGate?.invoke()
        } else {
            tunnelWorkGate?.invoke()
        }
        if (stopping) return TunnelRebuildOutcome.REBUILD_CANCELLED
        if (startGeneration.get() != rebuildGeneration) return TunnelRebuildOutcome.REBUILD_CANCELLED
        dnsAdmissionClosed.set(false)
        dnsDrainDeferred.set(null)
        shutdownQuiescenceFailed.set(false)
        if (networkRebuildGeneration.get() != networkGeneration) return TunnelRebuildOutcome.REBUILD_CANCELLED
        val recoveryStore = RecoveryBlockStore.getInstance(applicationContext)
        val blocked = recoveryStore.isBlocked() || recoveryBlockAcknowledged
        if (blocked && recoveryAuthorization == null) return TunnelRebuildOutcome.REBUILD_BLOCKED
        // A new rebuild supersedes any retry that was waiting for its backoff to elapse.
        tunnelRetryJob?.cancel()
        tunnelRetryJob = null
        val prefs: FirewallPreferencesState
        val rulesSnapshot: List<AppNetworkRuleEntity>
        val websiteMode: WebsiteFilterMode
        val adBlockEnabled: Boolean
        synchronized(policyLock) {
            prefs = latestFullPreferences
            rulesSnapshot = latestRules
            websiteMode = latestWebsiteFilterMode
            adBlockEnabled = latestIsAdBlockerEnabled
        }
        val netType = currentNetworkType

        val plan = PerAppFirewallEngine.buildTunnelPlan(
            networkType = netType,
            rules = rulesSnapshot,
            preferences = prefs,
            selfPackageName = packageName,
            isPackageInstalled = ::isPackageInstalled,
            resolvePackageUid = ::resolvePackageUid,
            killSwitch = killSwitchLockdown
        )
        latestTunnelMode = plan.mode

        synchronized(policyLock) {
            latestBlockedPackages = plan.blockedPackages.toSet()
            latestBlockedUids = plan.blockedUids
            policyRef.set(
                policyRef.get().copy(
                    blockedUids = latestBlockedUids,
                    blockedPackages = latestBlockedPackages
                )
            )
        }

        // If TUN configuration hasn't changed (e.g. only upstream DNS, rule lists, or UID blocks in hybrid mode),
        // keep existing TUN running seamlessly and refresh state + notification.
        if (!forceRebuild && vpnInterface != null && activeTunnelSignature == plan.signature) {
            if (!publishRuntimeStateIfCurrent(networkGeneration,
                    isTunnelActive = true,
                    netType = netType,
                    blockedCount = plan.blockedPackages.size,
                    websiteMode = websiteMode,
                    adBlockEnabled = adBlockEnabled,
                    tunnelMode = plan.mode
            )) return TunnelRebuildOutcome.REBUILD_CANCELLED
            if (!updateNotificationIfCurrent(networkGeneration, plan.blockedPackages.size, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
            return TunnelRebuildOutcome.TUNNEL_STARTED
        }

        drainJob?.cancel()
        drainJob = null
        closeVpnInterface()
        activeTunnelSignature = null

        if (!plan.shouldRunTunnel) {
            stopProxyServerLocked()
            if (!publishRuntimeStateIfCurrent(networkGeneration,
                    isTunnelActive = false,
                    netType = netType,
                    blockedCount = 0,
                    websiteMode = websiteMode,
                    adBlockEnabled = adBlockEnabled,
                    tunnelMode = plan.mode
            )) return TunnelRebuildOutcome.REBUILD_CANCELLED
            if (!updateNotificationIfCurrent(networkGeneration, 0, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
            return TunnelRebuildOutcome.TUNNEL_NOT_REQUIRED
        }

        when (plan.mode) {
            FirewallTunnelMode.DISABLED -> {
                stopProxyServerLocked()
                if (!publishRuntimeStateIfCurrent(networkGeneration,
                            isTunnelActive = false,
                            netType = netType,
                            blockedCount = 0,
                            websiteMode = websiteMode,
                            adBlockEnabled = adBlockEnabled
                )) return TunnelRebuildOutcome.REBUILD_CANCELLED
                if (!updateNotificationIfCurrent(networkGeneration, 0, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
            }

            FirewallTunnelMode.KILL_SWITCH,
            FirewallTunnelMode.GLOBAL_WIFI_LOCK -> {
                // Both modes route every app except NetGate into one catch-all TUN:
                // the Wi-Fi lock pauses traffic, the kill switch drops it while VPN Guard is down.
                val killSwitch = plan.mode == FirewallTunnelMode.KILL_SWITCH
                val reportedBlocked = if (killSwitch) 0 else plan.blockedPackages.size
                stopProxyServerLocked()
                val established = establishCatchAllWithRetry()
                if (established == null) {
                    AppLog.warn(
                        "Tunnel",
                        if (killSwitch) "kill switch interface establish failed"
                        else "global Wi-Fi lock interface establish failed"
                    )
                    scheduleTunnelRetry(
                        if (killSwitch) "Kill switch tunnel could not start"
                        else "Global Wi-Fi lock tunnel could not start"
                    )
                    if (!publishRuntimeStateIfCurrent(networkGeneration,
                                    isTunnelActive = false,
                                    netType = netType,
                                    blockedCount = 0,
                                    websiteMode = websiteMode,
                                    adBlockEnabled = adBlockEnabled
                    )) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    if (!updateNotificationIfCurrent(networkGeneration, 0, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    recordGovernorFailure((currentRecoveryAttemptId ?: java.util.UUID.randomUUID().also { currentRecoveryAttemptId = it }), "TUNNEL_ESTABLISHMENT_FAILED")
                    return TunnelRebuildOutcome.REBUILD_FAILED
                }
                if (stopping) {
                    closeIfUnowned(established)
                    return TunnelRebuildOutcome.REBUILD_CANCELLED
                }
                try {
                    vpnInterface = established
                    activeTunnelSignature = plan.signature
                    if (!syncUnderlyingNetworks(netType, networkGeneration)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    drainJob = serviceScope.launch(Dispatchers.IO) {
                        drainPackets(established, emptyList())
                    }
                    if (!publishRuntimeStateIfCurrent(networkGeneration,
                                    isTunnelActive = true,
                                    netType = netType,
                                    blockedCount = reportedBlocked,
                                    websiteMode = websiteMode,
                                    adBlockEnabled = adBlockEnabled
                    )) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    if (!updateNotificationIfCurrent(networkGeneration, reportedBlocked, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                } catch (t: Throwable) {
                    detachFailedTunnel(
                        established = established,
                        rebuildGeneration = rebuildGeneration,
                        networkGeneration = networkGeneration,
                        failedSignature = plan.signature,
                        netType = netType,
                        websiteMode = websiteMode,
                        adBlockEnabled = adBlockEnabled
                    )
                    throw t
                }
            }

            FirewallTunnelMode.PER_APP_SINKHOLE -> {
                stopProxyServerLocked()
                val (established, addedCount) = buildPerAppSinkholeInterface(plan.blockedPackages, netType)
                if (established == null || addedCount == 0) {
                    closeIfUnowned(established)
                    AppLog.warn("Tunnel", "per-app sinkhole interface establish failed")
                    scheduleTunnelRetry("Per-app firewall tunnel could not start")
                    if (!publishRuntimeStateIfCurrent(networkGeneration,
                                    isTunnelActive = false,
                                    netType = netType,
                                    blockedCount = 0,
                                    websiteMode = websiteMode,
                                    adBlockEnabled = adBlockEnabled
                    )) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    if (!updateNotificationIfCurrent(networkGeneration, 0, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    recordGovernorFailure((currentRecoveryAttemptId ?: java.util.UUID.randomUUID().also { currentRecoveryAttemptId = it }), "TUNNEL_ESTABLISHMENT_FAILED")
                    return TunnelRebuildOutcome.REBUILD_FAILED
                }
                if (stopping) {
                    closeIfUnowned(established)
                    return TunnelRebuildOutcome.REBUILD_CANCELLED
                }
                try {
                    vpnInterface = established
                    activeTunnelSignature = plan.signature
                    if (!syncUnderlyingNetworks(netType, networkGeneration)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    drainJob = serviceScope.launch(Dispatchers.IO) {
                        drainPackets(established, plan.blockedPackages)
                    }
                    if (!publishRuntimeStateIfCurrent(networkGeneration,
                                    isTunnelActive = true,
                                    netType = netType,
                                    blockedCount = addedCount,
                                    websiteMode = websiteMode,
                                    adBlockEnabled = adBlockEnabled
                    )) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    if (!updateNotificationIfCurrent(networkGeneration, addedCount, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                } catch (t: Throwable) {
                    detachFailedTunnel(
                        established = established,
                        rebuildGeneration = rebuildGeneration,
                        networkGeneration = networkGeneration,
                        failedSignature = plan.signature,
                        netType = netType,
                        websiteMode = websiteMode,
                        adBlockEnabled = adBlockEnabled
                    )
                    throw t
                }
            }

            FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER -> {
                val proxyActiveNow = if (plan.isHttpsProxyEnabled) {
                    ensureProxyServerStartedLocked(plan.httpsProxyPort, plan.stripTrackingParams)
                } else {
                    stopProxyServerLocked()
                    false
                }
                val activeProxyPort = if (proxyActiveNow) {
                    ProxyCoordinator.instance.boundPort(ProxyRole.LOCAL_FIREWALL)
                        ?.takeIf { it in ProxyConfiguration.MIN_PORT..ProxyConfiguration.MAX_PORT }
                        ?: plan.httpsProxyPort
                } else {
                    null
                }
                val established = buildHybridDnsProxyInterface(
                    bypassPackages = plan.bypassPackages,
                    netType = netType,
                    proxyPort = activeProxyPort
                )
                if (established == null) {
                    AppLog.warn("Tunnel", "hybrid DNS proxy interface establish failed")
                    scheduleTunnelRetry("DNS proxy tunnel could not start")
                    stopProxyServerLocked()
                    if (!publishRuntimeStateIfCurrent(networkGeneration,
                                    isTunnelActive = false,
                                    netType = netType,
                                    blockedCount = 0,
                                    websiteMode = websiteMode,
                                    adBlockEnabled = adBlockEnabled
                    )) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    if (!updateNotificationIfCurrent(networkGeneration, 0, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    recordGovernorFailure((currentRecoveryAttemptId ?: java.util.UUID.randomUUID().also { currentRecoveryAttemptId = it }), "TUNNEL_ESTABLISHMENT_FAILED")
                    return TunnelRebuildOutcome.REBUILD_FAILED
                }
                if (stopping) {
                    closeIfUnowned(established)
                    return TunnelRebuildOutcome.REBUILD_CANCELLED
                }
                try {
                    vpnInterface = established
                    activeTunnelSignature = plan.signature
                    if (!syncUnderlyingNetworks(netType, networkGeneration)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    drainJob = serviceScope.launch(Dispatchers.IO) {
                        runDnsProxyLoop(established)
                    }
                    if (!publishRuntimeStateIfCurrent(networkGeneration,
                                    isTunnelActive = true,
                                    netType = netType,
                                    blockedCount = plan.blockedPackages.size,
                                    websiteMode = websiteMode,
                                    adBlockEnabled = adBlockEnabled
                    )) return TunnelRebuildOutcome.REBUILD_CANCELLED
                    if (!updateNotificationIfCurrent(networkGeneration, plan.blockedPackages.size, netType, websiteMode, adBlockEnabled)) return TunnelRebuildOutcome.REBUILD_CANCELLED
                } catch (t: Throwable) {
                    detachFailedTunnel(
                        established = established,
                        rebuildGeneration = rebuildGeneration,
                        networkGeneration = networkGeneration,
                        failedSignature = plan.signature,
                        netType = netType,
                        websiteMode = websiteMode,
                        adBlockEnabled = adBlockEnabled
                    )
                                         throw t
                }
            }
        }
        return TunnelRebuildOutcome.TUNNEL_STARTED
    }

    /** Catch-all interface: routes every app except NetGate into the TUN (Wi-Fi lock, kill switch). */
    /**
     * Tries [buildCatchAllInterface] once and, on failure, retries exactly once before giving up.
     * The retry is bounded (no loop, no delay) and never clears [killSwitchLockdown].
     */
    internal suspend fun establishCatchAllWithRetry(
        establish: () -> ParcelFileDescriptor? = { buildCatchAllInterface() }
    ): ParcelFileDescriptor? {
        return establish() ?: establish()
    }

    private fun buildCatchAllInterface(): ParcelFileDescriptor? {
        val builder = Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(1500)
            .addAddress("10.1.10.1", 32)
            .addRoute("0.0.0.0", 0)
            .addAddress(VIRTUAL_IPV6_ADDR, 128)
            .addRoute("::", 0)
        runCatching { builder.addDisallowedApplication(packageName) }
        return runCatching { builder.establish() }.getOrNull()
    }

    private fun buildPerAppSinkholeInterface(
        blockedPackages: List<String>,
        netType: ActiveNetworkType
    ): Pair<ParcelFileDescriptor?, Int> {
        val builder = Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(1500)
            .addAddress("10.1.10.1", 32)
            .addRoute("0.0.0.0", 0)
            .addAddress(VIRTUAL_IPV6_ADDR, 128)
            .addRoute("::", 0)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(netType == ActiveNetworkType.MOBILE_DATA)
        }

        var addedCount = 0
        for (pkg in blockedPackages) {
            if (runCatching { builder.addAllowedApplication(pkg) }.isSuccess) {
                addedCount++
            }
        }
        // CRITICAL: Never call establish() with an empty allowed-list, as Android routes ALL apps when empty.
        if (addedCount == 0) return null to 0

        return runCatching { builder.establish() }.getOrNull() to addedCount
    }

    private fun buildHybridDnsProxyInterface(
        bypassPackages: Set<String>,
        netType: ActiveNetworkType,
        proxyPort: Int?
    ): ParcelFileDescriptor? {
        val builder = Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(1500)
            .addAddress("10.1.10.1", 32)
            .addDnsServer(VIRTUAL_DNS_SERVER)
            .addRoute(VIRTUAL_DNS_SERVER, 32)
            .addAddress(VIRTUAL_IPV6_ADDR, 128)
            .addDnsServer(VIRTUAL_IPV6_DNS_SERVER)
            .addRoute(VIRTUAL_IPV6_DNS_SERVER, 128)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(netType == ActiveNetworkType.MOBILE_DATA)
            if (proxyPort != null) {
                runCatching {
                    builder.setHttpProxy(
                        ProxyInfo.buildDirectProxy("127.0.0.1", proxyPort, PROXY_BYPASS_HOSTS)
                    )
                }.onFailure {
                    runCatching {
                        builder.setHttpProxy(ProxyInfo.buildDirectProxy("127.0.0.1", proxyPort))
                    }
                }
            }
        }

        for ((cidrIp, prefixLen) in DOH_SINKHOLE_ROUTES) {
            runCatching { builder.addRoute(cidrIp, prefixLen) }
        }

        isSelfDisallowedOnTunnel = runCatching {
            builder.addDisallowedApplication(packageName)
            true
        }.getOrDefault(false)
        // The DNS socket policy embeds this flag, so a rebuilt tunnel must not reuse the old one.
        dnsResolutionContextCache.invalidate()
        for (bypassPkg in bypassPackages) {
            runCatching { builder.addDisallowedApplication(bypassPkg) }
        }

        return runCatching { builder.establish() }.getOrNull()
    }

    private fun ensureProxyServerStartedLocked(port: Int, stripTracking: Boolean): Boolean {
        val configuration = ProxyConfiguration.localFirewall(
            port = port,
            stripTrackingParams = stripTracking
        )
        val result = ProxyCoordinator.instance.start(configuration) { bindPort, config ->
            LocalFilteringProxyServer(
                port = bindPort,
                bindHost = config.bindHost,
                stripTrackingParams = config.stripTrackingParams,
                protectSocket = { socket -> protect(socket) || isSelfDisallowedOnTunnel },
                isClientBlocked = ::isProxyClientSocketBlocked,
                evaluateRequest = ::evaluateProxyRequest,
                evaluateRequestForAttribution = ::evaluateProxyRequestForAttribution,
                resolveTargetHost = ::resolveProxyTargetHost,
                resolveTargetAddresses = ::resolveProxyTargetAddresses,
                upstreamProxyProvider = ::provideUpstreamSniProxy,
                dpiBypassConfigProvider = {
                    DpiBypassConfig(
                        mode = latestDpiBypassMode,
                        chunkSize = latestDpiFragmentChunkSize,
                        fragmentDelayMs = latestDpiFragmentDelayMs,
                        idleKeepAliveEnabled = latestDpiIdleKeepAliveEnabled
                    )
                },
                onDpiBypassApplied = { _, _ ->
                    dpiBypassedCount.incrementAndGet()
                    publishDnsStatsOnly()
                },
                // Passive write telemetry; it is separate from the session counters above.
                dpiTelemetry = DpiTelemetry,
                onRequestLogged = ::handleProxyLogged,
                onBlockResponseWritten = ::handleProxyBlockResponseWritten,
                onTrafficRelayed = { host, targetPort, protocol, remoteIp, bytesSent, bytesReceived, decision ->
                    if (latestIsDeepMonitorEnabled) {
                        ConnectionMonitorHub.recordConnection(
                            context = applicationContext,
                            domain = host,
                            remoteIp = remoteIp.orEmpty(),
                            remotePort = targetPort,
                            protocol = protocol,
                            bytesSent = bytesSent,
                            bytesReceived = bytesReceived,
                            actionStatus = if (decision.allow) "ALLOWED" else "BLOCKED",
                            isAdBlocked = decision.isAdBlock,
                            dpiBypassed = decision.allow && latestDpiBypassMode != DpiBypassMode.OFF
                        )
                    }
                },
                resolveClientApp = ::resolveProxyClientApp,
                resolveClientAttribution = ::resolveProxyClientAttribution
            )
        }
        return result.isRunning
    }

    private fun resolveProxyTargetHost(host: String): String {
        val context = PolicyContext.forFirewall(protocol = "HTTPS")
        return when (val evaluation = NetworkPolicyEngine.evaluateSafeRewrite(
            rawHost = host,
            context = context,
            policy = policyRef.get()
        )) {
            is NetworkPolicyEngine.SafeRewriteEvaluation.Selected -> {
                val result = evaluation.result
                FamilyRewriteDiagnosticsHub.record(
                    providerId = result.providerId.ifBlank { null },
                    providerName = result.providerName.ifBlank { null },
                    selectedMode = result.selectedMode.ifBlank { "OFF" },
                    sourceHostname = result.sourceHostname.ifBlank { host },
                    aliasDomain = result.aliasDomain,
                    state = FamilyRewriteDiagnosticState.POLICY_SELECTED,
                    reason = result.decisionReason.ifBlank { "Policy selected rewrite alias" },
                    path = "PROXY"
                )
                FamilyRewriteDiagnosticsHub.record(
                    providerId = result.providerId.ifBlank { null },
                    providerName = result.providerName.ifBlank { null },
                    selectedMode = result.selectedMode.ifBlank { "OFF" },
                    sourceHostname = result.sourceHostname.ifBlank { host },
                    aliasDomain = result.aliasDomain,
                    state = FamilyRewriteDiagnosticState.REWRITE_ATTEMPTED,
                    reason = "Proxy elected alias target host; remote content is not confirmed",
                    path = "PROXY"
                )
                result.aliasDomain
            }
            is NetworkPolicyEngine.SafeRewriteEvaluation.Skipped -> {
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
                        path = "PROXY"
                    )
                }
                host
            }
            NetworkPolicyEngine.SafeRewriteEvaluation.None -> host
        }
    }

    private fun resolveProxyTargetAddresses(host: String): List<InetAddress> {
        val cleanHost = host.trim().trimEnd('.').removeSurrounding("[", "]")
        if (cleanHost.isEmpty()) return emptyList()

        val now = System.currentTimeMillis()
        proxyAddressCache[cleanHost.lowercase()]?.let { cached ->
            if (now < cached.expiresAtMs && cached.addresses.isNotEmpty()) {
                return cached.addresses
            }
        }

        val antiPoison = latestAntiDnsPoisonEnabled

        // Query A (IPv4) first through NetGate's DoH / DoTCP / Anti-Poisoned DNS so blocked or
        // poisoned domains still resolve cleanly and never stall on unreachable IPv6 routes.
        val resolved = dnsEngine.resolveAddresses(
            domain = cleanHost,
            resolutionContext = dnsResolutionContext(),
            isPoisoned = { ips ->
                antiPoison && DpiBypassEngine.isLikelyForgedDnsResponse(cleanHost, ips)
            }
        ).toMutableList()

        if (resolved.isEmpty()) {
            val osAddrs = LocalFilteringProxyServer.defaultResolveAddressesIpv4First(cleanHost)
            resolved.addAll(osAddrs)
        }

        val ordered = LocalFilteringProxyServer.sortIpv4First(resolved)
        if (ordered.isNotEmpty()) {
            if (proxyAddressCache.size > 512) {
                proxyAddressCache.clear()
            }
            proxyAddressCache[cleanHost.lowercase()] = CachedHostAddresses(
                addresses = ordered,
                expiresAtMs = now + PROXY_DNS_CACHE_TTL_MS
            )
        }
        return ordered
    }

    private fun provideUpstreamSniProxy(): Pair<String, Int>? {
        if (latestSniProxyPreset != SniProxyPreset.CUSTOM_UPSTREAM_SNI) return null
        val host = latestCustomSniProxyHost.trim()
        if (host.isEmpty()) return null
        return host to latestCustomSniProxyPort.coerceIn(1, 65535)
    }

    private fun stopProxyServerLocked(): Boolean {
        return ProxyCoordinator.instance.stop(ProxyRole.LOCAL_FIREWALL)
    }

    private fun evaluateProxyRequest(host: String, pathAndQuery: String?): ProxyFilterDecision =
        evaluateProxyRequest(host, pathAndQuery, null)

    private fun evaluateProxyRequestForAttribution(
        appAttribution: AppAttribution?,
        host: String,
        pathAndQuery: String?
    ): ProxyFilterDecision = evaluateProxyRequest(host, pathAndQuery, appAttribution)

    private fun evaluateProxyRequest(
        host: String,
        pathAndQuery: String?,
        appAttribution: AppAttribution?
    ): ProxyFilterDecision {
        // App-specific rules require verified EXACT socket ownership. Non-EXACT attribution keeps
        // the package empty so only global rules apply.
        val exactPackage = appAttribution
            ?.takeIf { it.type == AppAttributionType.EXACT }
            ?.primaryPackage
            ?.takeIf { it.isNotBlank() }
        // Policy evaluation remains authoritative. Passive DNS endpoint evidence is retained for
        // diagnostics, but it cannot authorize blocking or override allowlists/exceptions.
        return NetworkPolicyEngine.evaluate(
            rawDomain = host,
            context = PolicyContext.forFirewall(
                appPackage = exactPackage,
                appUid = if (exactPackage != null) appAttribution.uid else null,
                pathAndQuery = pathAndQuery,
                protocol = "HTTPS"
            ),
            policy = policyRef.get()
        ).toProxyFilterDecision()
    }

    private fun isIpLiteral(host: String): Boolean {
        if (host.isBlank()) return false
        if (':' in host) {
            return runCatching { java.net.InetAddress.getByName(host); true }.getOrDefault(false)
        }
        val parts = host.split('.')
        return parts.size == 4 && parts.all { part ->
            val value = part.toIntOrNull()
            value != null && value in 0..255
        }
    }

    private fun handleProxyLogged(host: String, decision: ProxyFilterDecision) {
        if (StreamingDiagnostics.enabled) {
            StreamingDiagnostics.observeProxy(
                host = host,
                appPackage = decision.appPackage,
                appName = decision.appName,
                appAttribution = decision.appAttribution
            )
        }
        if (!decision.allow) {
            blockedProxyCount.incrementAndGet()
            if (decision.isAdBlock) {
                blockedAdsCount.incrementAndGet()
                lifetimeCounterCoordinator.increment()
            }
            recordBlockedDomain(host)
            // The confirmed diagnostic is recorded by handleProxyBlockResponseWritten after the
            // block response has actually been written, so a decision alone never claims
            // enforcement. Counters above still reflect the policy decision.
        } else {
            allowedProxyCount.incrementAndGet()
            if (decision.fullUrl.isNotBlank()) {
                recordDnsLog(
                    domain = host,
                    status = DnsQueryStatus.ALLOWED,
                    reason = decision.reason,
                    fullUrl = decision.fullUrl,
                    appName = decision.appName,
                    appPackage = decision.appPackage,
                    filterListName = "HTTPS Proxy",
                    blockReason = AdBlockReason.NONE,
                    latencyMicros = decision.latencyMicros,
                    diagnosticOrigin = AdBlockDiagnosticOrigin.HTTPS_PROXY,
                    appAttribution = decision.appAttribution
                )
            }
        }
        publishDnsStatsOnly()
    }

    private fun handleProxyBlockResponseWritten(
        host: String,
        decision: ProxyFilterDecision,
        writeAccepted: Boolean
    ) {
        val outcome = if (writeAccepted) {
            EnforcementOutcome.WRITE_ACCEPTED
        } else {
            EnforcementOutcome.WRITE_FAILED
        }
        val blockReason = if (decision.blockReason != AdBlockReason.NONE) {
            decision.blockReason
        } else if (decision.isAdBlock) {
            AdBlockReason.ADS
        } else {
            AdBlockReason.CUSTOM_RULE
        }
        recordDnsLog(
            domain = host,
            status = DnsQueryStatus.BLOCKED_HTTPS,
            reason = decision.reason,
            fullUrl = decision.fullUrl,
            appName = decision.appName,
            appPackage = decision.appPackage,
            filterListName = decision.filterListName.ifBlank { "HTTPS Proxy Filter" },
            blockReason = blockReason,
            latencyMicros = decision.latencyMicros,
            provenance = decision.provenance,
            diagnosticOrigin = AdBlockDiagnosticOrigin.HTTPS_PROXY,
            enforcementOutcome = outcome,
            appAttribution = decision.appAttribution
        )
    }

    private fun drainPackets(
        pfd: ParcelFileDescriptor,
        blockedPackages: List<String>
    ) {
        val buffer = ByteArray(32767)
        // Reused across packets: the loop only needs the protocol and ports to classify, so it never
        // builds a ParsedIpPacket (address copies + formatted strings) for packets it drops.
        val header = IpHeaderView()
        val output = TunOutput(FileOutputStream(pfd.fileDescriptor))
        try {
            FileInputStream(pfd.fileDescriptor).use { input ->
                while (serviceScope.isActive) {
                    val bytesRead = input.read(buffer)
                    if (bytesRead < 0) break
                    if (bytesRead == 0) {
                        // A zero-length read on a blocking TUN descriptor is unexpected (it would
                        // otherwise busy-spin and pin a CPU core). Pause briefly and re-check
                        // cancellation instead of looping, without affecting normal blocking reads.
                        if (!serviceScope.isActive) break
                        try {
                            Thread.sleep(1L)
                        } catch (_: InterruptedException) {
                            break
                        }
                        continue
                    }

                    CpuDiagnosticEngine.recordInvocation(CpuDiagnosticEngine.Component.TUN_PACKET_PROCESSING)
                    blockedPacketsCount.incrementAndGet()
                    if (!TunPacketInspector.parseIpHeader(buffer, bytesRead, header)) continue

                    // Kill switch: the tunnel died, stay fail-closed until it comes back.
                    if (killSwitchLockdown) continue

                    // Direct TLS SNI filtering for captured TCP traffic. Blocked hostnames are reset
                    // immediately; all other inspection results fall through to normal handling.
                    val currentPolicy = policyRef.get()
                    val inspectDirectTlsSni = header.protocol == TunPacketInspector.IPPROTO_TCP &&
                        shouldInspectDirectTlsSni(latestIsAdBlockerEnabled, currentPolicy)
                    if (inspectDirectTlsSni) {
                        val snapshot = AdBlockFilterEngine.currentMatcherSnapshot()
                        val baseInspection = TlsSniInspector.parseSniPacket(buffer, bytesRead)
                        val extractedHost = baseInspection.host
                        val owner = if (StreamingDiagnostics.enabled || !extractedHost.isNullOrBlank()) {
                            val srcIp = buffer.copyOfRange(header.srcIpOffset, header.srcIpOffset + header.ipAddressLength)
                            val dstIp = buffer.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength)
                            resolvePacketOwner(header.protocol, srcIp, header.srcPort, dstIp, header.dstPort)
                        } else {
                            null
                        }
                        val appPackage = if (extractedHost != null && owner?.attribution?.type == AppAttributionType.EXACT) {
                            owner.primaryPackage
                        } else {
                            null
                        }
                        val sniInspection = TlsSniInspector.completeInspection(
                            parsed = baseInspection,
                            snapshot = snapshot,
                            appPackage = appPackage,
                            isEssentialPassthroughEnabled = latestIsEssentialPassthroughEnabled,
                            policy = currentPolicy
                        )
                        if (StreamingDiagnostics.enabled) {
                            StreamingDiagnostics.observeTlsSni(
                                host = sniInspection.host,
                                status = sniInspection.status,
                                appPackage = owner?.primaryPackage.orEmpty(),
                                appAttribution = owner?.attribution
                            )
                        }
                        val flowKey = TlsSniInspector.flowKey(buffer, bytesRead, header)
                        val shouldRecordDiagnostic = flowKey == null ||
                            TlsSniInspector.tryEmitSniDiagnostic(flowKey, sniInspection)
                        val sniBlocked = sniInspection.status == TlsSniInspectionStatus.BLOCKED &&
                            !sniInspection.host.isNullOrBlank()
                        if (!sniBlocked && shouldRecordDiagnostic && shouldRecordSniDiagnostic(sniInspection)) {
                            recordSniDiagnostic(sniInspection, owner, EnforcementOutcome.NOT_APPLICABLE)
                        }
                        if (sniBlocked) {
                            var sniEnforcementOutcome = EnforcementOutcome.DECISION_ONLY
                            val shouldRecord = flowKey == null || TlsSniInspector.tryEmitDiagnostic(flowKey, sniInspection)
                            if (shouldRecord) {
                                recordInterceptedAppPacket(
                                    header = header,
                                    packet = buffer,
                                    blockedPackages = blockedPackages,
                                    domainOrHost = sniInspection.host,
                                    resolveOwner = true
                                )
                                val rstPacket = DnsPacketFilter.buildTcpResetPacket(buffer, bytesRead)
                                val writeAccepted = if (rstPacket != null) {
                                    output.write(rstPacket)
                                } else {
                                    false
                                }
                                sniEnforcementOutcome = if (writeAccepted) {
                                    EnforcementOutcome.WRITE_ACCEPTED
                                } else {
                                    EnforcementOutcome.WRITE_FAILED
                                }
                            }
                            if (shouldRecordDiagnostic && shouldRecordSniDiagnostic(sniInspection)) {
                                recordSniDiagnostic(sniInspection, owner, sniEnforcementOutcome)
                            }
                            continue
                        }
                        // Subsequent packets (for example TCP ACKs) of a confirmed blocked flow
                        // are dropped silently so they do not generate more resets or records.
                        if (flowKey != null && TlsSniInspector.isConfirmedBlockedFlow(flowKey)) continue
                    }

                    val action = PerAppFirewallEngine.classifySinkholePacket(header.protocol, header.dstPort)
                    when (action) {
                        BlockedPacketAction.REJECT_DNS_NXDOMAIN -> {
                            val dnsQuery = DnsPacketFilter.parseUdpDnsQuery(buffer, bytesRead)
                            if (dnsQuery != null) {
                                output.write(dnsEngine.buildBlockedResponse(dnsQuery))
                                recordInterceptedAppPacket(
                                    header = header,
                                    packet = buffer,
                                    blockedPackages = blockedPackages,
                                    domainOrHost = dnsQuery.domain,
                                    resolveOwner = true
                                )
                                continue
                            }
                            val icmpPacket = DnsPacketFilter.buildIcmpUnreachablePacket(buffer, bytesRead)
                            if (icmpPacket != null) {
                                output.write(icmpPacket)
                            }
                        }

                        BlockedPacketAction.REJECT_TCP_RST -> {
                            // Reset both new SYN handshakes and already-open sockets immediately.
                            val rstPacket = DnsPacketFilter.buildTcpResetPacket(buffer, bytesRead)
                            if (rstPacket != null) {
                                output.write(rstPacket)
                            }
                        }

                        BlockedPacketAction.REJECT_ICMP_UNREACHABLE -> {
                            val icmpPacket = DnsPacketFilter.buildIcmpUnreachablePacket(buffer, bytesRead)
                            if (icmpPacket != null) {
                                output.write(icmpPacket)
                            }
                        }

                        BlockedPacketAction.DROP_SILENTLY -> Unit
                    }

                    // Build the value object only when bookkeeping can actually emit a record.
                    recordInterceptedAppPacket(
                        header = header,
                        packet = buffer,
                        blockedPackages = blockedPackages,
                        domainOrHost = null,
                        resolveOwner = true
                    )
                }
            }
        } catch (_: IOException) {
            // Expected when interface is closed during rebuild or shutdown
        } finally {
            runCatching { output.close() }
        }
    }

    private val dnsQueryDispatcher = Dispatchers.IO.limitedParallelism(DNS_QUERY_CONCURRENCY)

    /**
     * Second, explicit ceiling on DNS work. A permit is acquired inside the launched coroutine, so
     * the TUN read loop keeps draining packets and never waits for a resolver slot.
     */
    private val dnsQuerySemaphore = Semaphore(MAX_IN_FLIGHT_DNS_QUERIES)
    private val dnsInFlight = AtomicInteger(0)
    private val dnsAdmissionClosed = AtomicBoolean(false)
    private val shutdownQuiescenceFailed = AtomicBoolean(false)
    private val dnsDrainDeferred = AtomicReference<CompletableDeferred<Unit>?>(null)
    private val droppedDnsQueries = AtomicLong(0L)

    /** Last single-flight snapshot written to the log; see [logDnsSingleFlightStats]. */
    @Volatile
    private var lastLoggedSingleFlightStats: DnsSingleFlightStats? = null

    private fun recordInterceptedAppPacket(
        parsed: ParsedIpPacket,
        domainOrHost: String,
        blockedPackages: List<String>
    ) {
        val target = domainOrHost.ifBlank { parsed.dstIpText }.ifBlank { return }
        val ownerAttribution = resolveInterceptedPacketAttribution(parsed, blockedPackages)
        val ownerPkg = ownerAttribution.primaryPackage.orEmpty()
        val throttleKey = "$ownerPkg|${parsed.dstIpText}|${parsed.dstPort}"
        val now = System.currentTimeMillis()
        val shouldRecord = synchronized(packetLogThrottleMap) {
            val prev = packetLogThrottleMap[throttleKey] ?: 0L
            if (now - prev >= 2500L) {
                if (packetLogThrottleMap.size > 256) {
                    packetLogThrottleMap.clear()
                }
                packetLogThrottleMap[throttleKey] = now
                true
            } else {
                false
            }
        }
        if (!shouldRecord) return

        emitInterceptedRecord(parsed, ownerPkg, target, ownerAttribution)
    }

    /**
     * Header-based entry point used by the TUN read loop. It performs throttle checks before
     * allocating a [ParsedIpPacket], and avoids owner resolution for silently dropped packets.
     */
    private fun recordInterceptedAppPacket(
        header: IpHeaderView,
        packet: ByteArray,
        blockedPackages: List<String>,
        domainOrHost: String? = null,
        resolveOwner: Boolean = true
    ) {
        val ownerAttribution = if (resolveOwner) {
            resolveInterceptedPacketAttribution(header, packet, blockedPackages)
        } else {
            null
        }
        val ownerPkg = ownerAttribution?.primaryPackage.orEmpty()
        val dstIpBytes = runCatching {
            packet.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength)
        }.getOrNull()
        val dstIpText = dstIpBytes?.let { bytes ->
            runCatching { InetAddress.getByAddress(bytes).hostAddress }.getOrNull()
        }.orEmpty()
        val target = domainOrHost?.takeIf { it.isNotBlank() } ?: dstIpText
        if (target.isBlank()) return

        val throttleKey = "$ownerPkg|$dstIpText|${header.dstPort}"
        val now = System.currentTimeMillis()
        val alreadyThrottled = synchronized(packetLogThrottleMap) {
            now - (packetLogThrottleMap[throttleKey] ?: 0L) < 2500L
        }
        if (alreadyThrottled) return

        val parsed = try {
            TunPacketInspector.toParsedIpPacket(packet, header)
        } catch (_: Exception) {
            return
        }
        val shouldRecord = synchronized(packetLogThrottleMap) {
            val prev = packetLogThrottleMap[throttleKey] ?: 0L
            if (now - prev >= 2500L) {
                if (packetLogThrottleMap.size > 256) {
                    packetLogThrottleMap.clear()
                }
                packetLogThrottleMap[throttleKey] = now
                true
            } else {
                false
            }
        }
        if (!shouldRecord) return

        emitInterceptedRecord(parsed, ownerPkg, target, ownerAttribution)
    }

    private fun emitInterceptedRecord(
        parsed: ParsedIpPacket,
        ownerPkg: String,
        target: String,
        appAttribution: AppAttribution? = null
    ) {
        recordBlockedDomain(target)
        recordDnsLog(
            domain = target,
            status = DnsQueryStatus.BLOCKED_APP,
            reason = "App Firewall (${parsed.protocolName})",
            appName = resolveAppLabel(ownerPkg),
            appPackage = ownerPkg,
            appAttribution = appAttribution,
            filterListName = "App Firewall",
            blockReason = AdBlockReason.CUSTOM_RULE
        )
        if (latestIsDeepMonitorEnabled) {
            ConnectionMonitorHub.recordConnection(
                context = applicationContext,
                domain = target,
                remoteIp = parsed.dstIpText,
                remotePort = parsed.dstPort,
                protocol = parsed.protocolName,
                appPackage = ownerPkg,
                bytesSent = parsed.totalLength.toLong(),
                bytesReceived = 0L,
                actionStatus = "BLOCKED"
            )
        }
        publishDnsStatsOnly()
    }

    @Suppress("UNUSED_PARAMETER")
    private fun resolveInterceptedPacketAttribution(
        header: IpHeaderView,
        packet: ByteArray,
        blockedPackages: List<String>
    ): AppAttribution {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return unresolvedAttribution()
        if (header.protocol != TunPacketInspector.IPPROTO_TCP &&
            header.protocol != TunPacketInspector.IPPROTO_UDP
        ) {
            return unresolvedAttribution()
        }
        if (header.srcPort <= 0 || header.dstPort <= 0) return unresolvedAttribution()
        val srcIp = runCatching {
            packet.copyOfRange(header.srcIpOffset, header.srcIpOffset + header.ipAddressLength)
        }.getOrNull() ?: return unresolvedAttribution()
        val dstIp = runCatching {
            packet.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength)
        }.getOrNull() ?: return unresolvedAttribution()
        return resolvePacketAttributionForFlow(header.protocol, srcIp, header.srcPort, dstIp, header.dstPort)
    }

    @Suppress("UNUSED_PARAMETER")
    private fun resolveInterceptedPacketAttribution(
        parsed: ParsedIpPacket,
        blockedPackages: List<String>
    ): AppAttribution {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return unresolvedAttribution()
        if (parsed.protocol != TunPacketInspector.IPPROTO_TCP &&
            parsed.protocol != TunPacketInspector.IPPROTO_UDP
        ) {
            return unresolvedAttribution()
        }
        if (parsed.srcPort <= 0 || parsed.dstPort <= 0) return unresolvedAttribution()
        return resolvePacketAttributionForFlow(parsed.protocol, parsed.srcIp, parsed.srcPort, parsed.dstIp, parsed.dstPort)
    }

    private fun resolvePacketAttributionForFlow(
        protocol: Int,
        srcIp: ByteArray,
        srcPort: Int,
        dstIp: ByteArray,
        dstPort: Int
    ): AppAttribution {
        val attribution = resolvePacketOwner(protocol, srcIp, srcPort, dstIp, dstPort)?.attribution
        return attribution ?: unresolvedAttribution()
    }

    private fun unresolvedAttribution(): AppAttribution =
        AppAttribution(uid = 0, type = AppAttributionType.UNRESOLVED, resolved = false)

    /**
     * Single memoised implementation of the "which app owns this socket" lookup shared by the
     * blocked-packet logger and the DNS resolver. [flowOwnerCache] removes the binder round trip for
     * every packet of a flow that was already attributed.
     */
    private fun resolvePacketOwner(
        protocol: Int,
        srcIp: ByteArray,
        srcPort: Int,
        dstIp: ByteArray,
        dstPort: Int
    ): PacketOwner? {
        // Socket-to-UID attribution only exists from Android 10; older releases return null, and
        // callers must not turn a missing lookup into an exact package attribution.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        synchronized(flowOwnerCacheLock) {
            flowOwnerCache.get(protocol, srcIp, srcPort, dstIp, dstPort)
        }?.let {
            CpuDiagnosticEngine.recordOwnerCacheHit()
            return it
        }
        synchronized(flowOwnerCacheLock) {
            negativeFlowOwnerCache.get(protocol, srcIp, srcPort, dstIp, dstPort)
        }?.let {
            CpuDiagnosticEngine.recordOwnerCacheHit()
            return null
        }
        CpuDiagnosticEngine.recordOwnerCacheMiss()

        val cm = connectivityManager ?: return null
        val srcAddr = DnsPacketFilter.ipBytesToInetAddress(srcIp) ?: return null
        val dstAddr = DnsPacketFilter.ipBytesToInetAddress(dstIp) ?: return null
        return runCatching {
            val ownerLookupStart = System.nanoTime()
            val uid = cm.getConnectionOwnerUid(
                protocol,
                InetSocketAddress(srcAddr, srcPort),
                InetSocketAddress(dstAddr, dstPort)
            )
            CpuDiagnosticEngine.recordTiming(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID, System.nanoTime() - ownerLookupStart)
            if (uid <= 0) {
                CpuDiagnosticEngine.recordNegativeOwnerLookup()
                synchronized(flowOwnerCacheLock) {
                    negativeFlowOwnerCache.put(protocol, srcIp, srcPort, dstIp, dstPort, Unit)
                }
                return null
            }
            val packages = packageManager.getPackagesForUid(uid) ?: emptyArray()
            val attribution = AppAttributionResolver.resolve(uid, packages)
            val owner = PacketOwner(
                uid = uid,
                primaryPackage = attribution.primaryPackage.orEmpty(),
                packages = packages,
                attribution = attribution
            )
            if (owner.primaryPackage.isNotBlank()) {
                synchronized(flowOwnerCacheLock) {
                    flowOwnerCache.put(protocol, srcIp, srcPort, dstIp, dstPort, owner)
                }
            }
            owner
        }.getOrNull()
    }

    private fun isProxyClientSocketBlocked(client: java.net.Socket): Boolean {
        val policy = policyRef.get()
        if ((policy.blockedUids.isEmpty() && policy.blockedPackages.isEmpty()) ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        ) {
            return false
        }
        val owner = resolveClientSocketOwner(client) ?: return false
        return NetworkPolicyEngine.isAppBlocked(policy, owner.uid, owner.packages.asList())
    }

    /** Owner of a proxied client socket, resolved once and reused by the block check and logging. */
    private class ClientSocketOwner(
        val socket: java.net.Socket,
        val uid: Int,
        val packages: Array<String>
    )

    /**
     * The block check and the DNS log attribution both ask the OS which app owns the same accepted
     * socket, which is a `getConnectionOwnerUid` binder round trip each. One slot memoises the last
     * answer for the connection currently being served; the socket identity check makes a mismatch a
     * plain miss, so a new connection can never inherit another app's identity.
     */
    private val clientSocketOwnerMemo =
        java.util.concurrent.atomic.AtomicReference<ClientSocketOwner?>(null)

    private fun resolveClientSocketOwner(client: java.net.Socket): ClientSocketOwner? {
        clientSocketOwnerMemo.get()?.let { cached ->
            if (cached.socket === client) return cached
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val cm = connectivityManager ?: return null
        val clientLocal = client.remoteSocketAddress as? InetSocketAddress ?: return null
        val proxyRemote = client.localSocketAddress as? InetSocketAddress ?: return null
        val uid = runCatching {
            cm.getConnectionOwnerUid(TunPacketInspector.IPPROTO_TCP, clientLocal, proxyRemote)
        }.getOrDefault(-1)
        if (uid <= 0) return null
        val packages = runCatching { packageManager.getPackagesForUid(uid) }
            .getOrNull()
            ?: emptyArray()
        val owner = ClientSocketOwner(client, uid, packages)
        clientSocketOwnerMemo.set(owner)
        return owner
    }

    private fun runDnsProxyLoop(pfd: ParcelFileDescriptor) {
        val buffer = ByteArray(32767)
        val header = IpHeaderView()
        val output = TunOutput(FileOutputStream(pfd.fileDescriptor))
        try {
            FileInputStream(pfd.fileDescriptor).use { input ->
                while (serviceScope.isActive) {
                    val bytesRead = input.read(buffer)
                    if (bytesRead < 0) break
                    if (bytesRead == 0) {
                        // See drainPackets(): guard against a tight busy-spin on an unexpected
                        // zero-length read while keeping normal blocking-read throughput.
                        if (!serviceScope.isActive) break
                        try {
                            Thread.sleep(1L)
                        } catch (_: InterruptedException) {
                            break
                        }
                        continue
                    }

                    // No defensive copy of the read buffer: parseUdpDnsQuery copies the payload it
                    // keeps (and the resets it builds are fresh arrays), so nothing outlives the loop.
                    val query = DnsPacketFilter.parseUdpDnsQuery(buffer, bytesRead)
                    if (query != null) {
                        dispatchDnsQuery(query, output)
                    } else if (
                        TunPacketInspector.parseIpHeader(buffer, bytesRead, header) &&
                        header.protocol == TunPacketInspector.IPPROTO_TCP
                    ) {
                        val currentPolicy = policyRef.get()
                        if (shouldInspectDirectTlsSni(latestIsAdBlockerEnabled, currentPolicy)) {
                            val snapshot = AdBlockFilterEngine.currentMatcherSnapshot()
                            val baseInspection = TlsSniInspector.parseSniPacket(buffer, bytesRead)
                            val extractedHost = baseInspection.host
                            val owner = if (StreamingDiagnostics.enabled || !extractedHost.isNullOrBlank()) {
                                val srcIp = buffer.copyOfRange(header.srcIpOffset, header.srcIpOffset + header.ipAddressLength)
                                val dstIp = buffer.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength)
                                resolvePacketOwner(header.protocol, srcIp, header.srcPort, dstIp, header.dstPort)
                            } else {
                                null
                            }
                            val appPackage = if (extractedHost != null && owner?.attribution?.type == AppAttributionType.EXACT) {
                                owner.primaryPackage
                            } else {
                                null
                            }
                            val sniInspection = TlsSniInspector.completeInspection(
                                parsed = baseInspection,
                                snapshot = snapshot,
                                appPackage = appPackage,
                                isEssentialPassthroughEnabled = latestIsEssentialPassthroughEnabled,
                                policy = currentPolicy
                            )
                            if (StreamingDiagnostics.enabled) {
                                StreamingDiagnostics.observeTlsSni(
                                    host = sniInspection.host,
                                    status = sniInspection.status,
                                    appPackage = owner?.primaryPackage.orEmpty(),
                                    appAttribution = owner?.attribution
                                )
                            }
                            val flowKey = TlsSniInspector.flowKey(buffer, bytesRead, header)
                            val shouldRecordDiagnostic = flowKey == null ||
                                TlsSniInspector.tryEmitSniDiagnostic(flowKey, sniInspection)
                            if (shouldRecordDiagnostic && shouldRecordSniDiagnostic(sniInspection)) {
                                recordSniDiagnostic(sniInspection, owner)
                            }
                            if (sniInspection.status == TlsSniInspectionStatus.BLOCKED && !sniInspection.host.isNullOrBlank()) {
                                val shouldRecord = flowKey == null || TlsSniInspector.tryEmitDiagnostic(flowKey, sniInspection)
                                if (shouldRecord) {
                                    recordInterceptedAppPacket(
                                        header = header,
                                        packet = buffer,
                                        blockedPackages = emptyList(),
                                        domainOrHost = sniInspection.host,
                                        resolveOwner = false
                                    )
                                    val rstPacket = DnsPacketFilter.buildTcpResetPacket(buffer, bytesRead)
                                    if (rstPacket != null) {
                                        output.write(rstPacket)
                                    }
                                }
                                continue
                            }
                            // Subsequent packets (for example TCP ACKs) of a confirmed blocked flow
                            // are dropped silently so they do not generate more resets.
                            if (flowKey != null && TlsSniInspector.isConfirmedBlockedFlow(flowKey)) continue
                        }
                        // Send immediate TCP RST to DoH (443) / DoT (853) connections on routed resolver IPs
                        // so Chrome & Firefox instantly fall back to NetGate's filtered DNS.
                        val tcpReset = DnsPacketFilter.buildTcpResetPacket(buffer, bytesRead)
                        if (tcpReset != null) {
                            output.write(tcpReset)
                        }
                    }
                }
            }
        } catch (_: IOException) {
            // Expected when interface is closed during rebuild or shutdown
        } finally {
            runCatching { output.close() }
        }
    }

    /**
     * Bounds how many DNS lookups can be resolving at once. Every packet used to get its own
     * unbounded `Dispatchers.IO` coroutine, so a stalled upstream could spawn hundreds of them and
     * exhaust the shared IO pool used by the rest of the app.
     */
    private fun dispatchDnsQuery(query: ParsedDnsQuery, output: TunOutput) {
        if (dnsAdmissionClosed.get()) {
            droppedDnsQueries.incrementAndGet()
            return
        }
        while (true) {
            if (dnsAdmissionClosed.get()) {
                droppedDnsQueries.incrementAndGet()
                return
            }
            val current = dnsInFlight.get()
            if (current >= MAX_IN_FLIGHT_DNS_QUERIES) {
                droppedDnsQueries.incrementAndGet()
                return
            }
            if (dnsInFlight.compareAndSet(current, current + 1)) break
        }
        if (dnsAdmissionClosed.get()) {
            val remaining = dnsInFlight.decrementAndGet()
            maybeCompleteDnsDrain(remaining)
            droppedDnsQueries.incrementAndGet()
            return
        }
        serviceScope.launch(dnsQueryDispatcher) {
            try {
                dnsQuerySemaphore.withPermit {
                    if (output.isUsable) handleDnsQuery(query, output)
                }
            } finally {
                val remaining = dnsInFlight.decrementAndGet()
                maybeCompleteDnsDrain(remaining)
            }
        }
    }

    private fun maybeCompleteDnsDrain(remaining: Int) {
        if (dnsAdmissionClosed.get() && remaining == 0) {
            dnsDrainDeferred.get()?.complete(Unit)
        }
    }

    private fun closeDnsAdmission() {
        dnsAdmissionClosed.set(true)
        val deferred = CompletableDeferred<Unit>()
        dnsDrainDeferred.set(deferred)
        if (dnsInFlight.get() == 0) {
            deferred.complete(Unit)
        }
    }

    private suspend fun awaitDnsDrain(timeoutMs: Long): Boolean {
        val deferred = dnsDrainDeferred.get() ?: return true
        return withTimeoutOrNull(timeoutMs) { deferred.await() } != null
    }

    private fun handleDnsQuery(query: ParsedDnsQuery, output: TunOutput) {
        val policy = policyRef.get()
        val isCanary = DnsPacketFilter.isInternalBypassCanary(query.domain)
        val owner = if (!isCanary) resolveDnsQueryOwner(query) else null
        val ownerPackage = owner?.primaryPackage.orEmpty()
        val ownerAttribution = owner?.attribution
        val ownerAppName = resolveAppLabel(ownerPackage)
        if (StreamingDiagnostics.enabled) {
            StreamingDiagnostics.observeDns(
                domain = query.domain,
                appPackage = ownerPackage,
                appName = ownerAppName,
                appAttribution = ownerAttribution
            )
        }
        val policyContext = PolicyContext.forFirewall(
            appPackage = ownerPackage.takeIf { it.isNotEmpty() },
            appUid = owner?.uid,
            protocol = "DNS"
        )

        val outcome = dnsEngine.process(
            query = query,
            policy = policy,
            policyContext = policyContext,
            resolutionContext = dnsResolutionContext(),
            quicDowngradeEnabled = latestDpiBypassMode != DpiBypassMode.OFF &&
                latestBlockQuicForDpiBypass,
            dnsCacheEnabled = latestDnsCacheEnabled
        )

        val poisonTrips = outcomeAntiPoisonTrips(outcome)
        if (poisonTrips > 0) {
            antiDnsPoisonCount.addAndGet(poisonTrips.toLong())
        }

        // Evidence-based endpoint association for IP fallback. DNS answers teach which IPs were
        // observed for a domain; blocked queries mark that domain as blocked for any prior IP
        // evidence. Fail-open rules live in EndpointDomainAssociationCache.
        when (outcome) {
            is DnsOutcome.Answered -> {
                val ttlAssociations = DnsPacketFilter.extractResolvedIpTtls(outcome.upstreamPayload)
                for ((ip, ttlSeconds) in ttlAssociations) {
                    EndpointDomainAssociationCache.record(
                        domain = query.domain,
                        ipAddress = ip,
                        disposition = DomainDisposition.ALLOWED,
                        ttlMs = ttlSeconds * 1000L
                    )
                }
            }
            is DnsOutcome.Blocked -> {
                EndpointDomainAssociationCache.markDomainBlocked(query.domain)
            }
            else -> Unit
        }

        when (outcome) {
            is DnsOutcome.Blocked -> {
                val dnsWriteAccepted = writeToTun(outcome.responsePacket, output)
                when (outcome.category) {
                    PolicyDecision.BlockCategory.APP_FIREWALL -> {
                        if (!isCanary) {
                            blockedDnsCount.incrementAndGet()
                            recordBlockedDomain(query.domain)
                            recordDnsLog(
                                domain = query.domain,
                                status = DnsQueryStatus.BLOCKED_APP,
                                reason = outcome.reason,
                                appName = ownerAppName,
                                appPackage = ownerPackage,
appAttribution = ownerAttribution,
                                filterListName = "App Firewall",
                                blockReason = AdBlockReason.CUSTOM_RULE,
                                latencyMicros = outcome.latencyMicros,
                                enforcementOutcome = if (dnsWriteAccepted) EnforcementOutcome.WRITE_ACCEPTED else EnforcementOutcome.WRITE_FAILED,
                                evidence = outcome.evidence
                            )
                            if (latestIsDeepMonitorEnabled) {
                                ConnectionMonitorHub.recordConnection(
                                    context = applicationContext,
                                    domain = query.domain,
                                    remoteIp = "",
                                    remotePort = 53,
                                    protocol = "DNS",
                                    appPackage = ownerPackage,
                                    bytesSent = query.dnsPayload.size.toLong(),
                                    bytesReceived = 0L,
                                    actionStatus = "BLOCKED"
                                )
                            }
                            publishDnsStatsOnly()
                        }
                    }
                    PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST,
                    PolicyDecision.BlockCategory.WHITELIST_LOCKDOWN -> {
                        if (!isCanary) {
                            blockedDnsCount.incrementAndGet()
                            recordBlockedDomain(query.domain)
                            recordDnsLog(
                                domain = query.domain,
                                status = DnsQueryStatus.BLOCKED_WEBSITE,
                                reason = outcome.reason,
                                appName = ownerAppName,
                                appPackage = ownerPackage,
appAttribution = ownerAttribution,
                                filterListName = outcome.filterListName.ifBlank { "Custom Website Rule" },
                                blockReason = AdBlockReason.CUSTOM_RULE,
                                latencyMicros = outcome.latencyMicros,
                                provenance = outcome.provenance,
                                enforcementOutcome = if (dnsWriteAccepted) EnforcementOutcome.WRITE_ACCEPTED else EnforcementOutcome.WRITE_FAILED,
                                evidence = outcome.evidence
                            )
                            if (latestIsDeepMonitorEnabled) {
                                ConnectionMonitorHub.recordConnection(
                                    context = applicationContext,
                                    domain = query.domain,
                                    remoteIp = "",
                                    remotePort = 53,
                                    protocol = "DNS",
                                    appPackage = ownerPackage,
                                    bytesSent = query.dnsPayload.size.toLong(),
                                    bytesReceived = 0L,
                                    actionStatus = "BLOCKED"
                                )
                            }
                            publishDnsStatsOnly()
                        }
                    }
                    PolicyDecision.BlockCategory.DOH_BYPASS_CANARY -> {
                        // Internal bypass canary dropped silently
                    }
                    PolicyDecision.BlockCategory.YOUTUBE_AD,
                    PolicyDecision.BlockCategory.AD_TRACKER,
                    PolicyDecision.BlockCategory.ADULT_CONTENT -> {
                        blockedDnsCount.incrementAndGet()
                        blockedAdsCount.incrementAndGet()
                        lifetimeCounterCoordinator.increment()
                        recordBlockedDomain(query.domain)
                        recordDnsLog(
                            domain = query.domain,
                            status = DnsQueryStatus.BLOCKED_AD,
                            reason = outcome.reason,
                            appName = ownerAppName,
                            appPackage = ownerPackage,
appAttribution = ownerAttribution,
                            filterListName = outcome.filterListName.ifBlank { "NetGate Core Ad Shield" },
                            blockReason = if (outcome.blockReason != AdBlockReason.NONE) {
                                outcome.blockReason
                            } else {
                                AdBlockReason.ADS
                            },
                            latencyMicros = outcome.latencyMicros,
                            provenance = outcome.provenance,
                            enforcementOutcome = if (dnsWriteAccepted) EnforcementOutcome.WRITE_ACCEPTED else EnforcementOutcome.WRITE_FAILED,
                            evidence = outcome.evidence
                        )
                        if (latestIsDeepMonitorEnabled) {
                            ConnectionMonitorHub.recordConnection(
                                context = applicationContext,
                                domain = query.domain,
                                remoteIp = "",
                                remotePort = 53,
                                protocol = "DNS",
                                appPackage = ownerPackage,
                                bytesSent = query.dnsPayload.size.toLong(),
                                bytesReceived = 0L,
                                actionStatus = "BLOCKED",
                                isAdBlocked = true
                            )
                        }
                        publishDnsStatsOnly()
                    }
                    else -> {
                        blockedDnsCount.incrementAndGet()
                        publishDnsStatsOnly()
                    }
                }
            }

            is DnsOutcome.QuicDowngraded -> {
                writeToTun(outcome.responsePacket, output)
                quicStrippedCount.incrementAndGet()
                recordDnsLog(
                    domain = query.domain,
                    status = DnsQueryStatus.PASSTHROUGH,
                    reason = "QUIC Downgrade (DPI Bypass)",
                    appName = ownerAppName,
                    appPackage = ownerPackage,
appAttribution = ownerAttribution,
                    filterListName = "DPI Bypass Engine",
                    evidence = outcome.evidence
                )
                publishDnsStatsOnly()
            }

            is DnsOutcome.SafeRewrite -> {
                writeToTun(outcome.responsePacket, output)
                safeRewriteCount.incrementAndGet()
                allowedDnsCount.incrementAndGet()
                recordDnsLog(
                    domain = query.domain,
                    status = DnsQueryStatus.SAFE_REWRITE,
                    reason = buildString {
                        append("${outcome.label} (${outcome.aliasDomain})")
                        if (outcome.providerName.isNotBlank()) append(" • provider=${outcome.providerName}")
                        if (outcome.selectedMode.isNotBlank()) append(" • mode=${outcome.selectedMode}")
                        if (outcome.decisionReason.isNotBlank()) append(" • ${outcome.decisionReason}")
                    },
                    appName = ownerAppName,
                    appPackage = ownerPackage,
appAttribution = ownerAttribution,
                    filterListName = "SafeSearch Rewrite",
                    latencyMicros = outcome.latencyMicros,
                    evidence = outcome.evidence
                )
                publishDnsStatsOnly()
            }

            is DnsOutcome.Answered -> {
                writeToTun(outcome.responsePacket, output)
                allowedDnsCount.incrementAndGet()
                val status = if (outcome.isPassthrough) DnsQueryStatus.PASSTHROUGH else DnsQueryStatus.ALLOWED
                val reason = if (outcome.isPassthrough) {
                    "Essential Passthrough (${outcome.transportLabel})"
                } else {
                    outcome.transportLabel
                }
                recordDnsLog(
                    domain = query.domain,
                    status = status,
                    reason = reason,
                    appName = ownerAppName,
                    appPackage = ownerPackage,
appAttribution = ownerAttribution,
                    filterListName = if (outcome.isPassthrough) "Essential Passthrough" else outcome.transportLabel,
                    latencyMicros = outcome.latencyMicros,
                    cnameObservation = outcome.cnameObservation,
                    evidence = outcome.evidence
                )
                if (latestIsDeepMonitorEnabled && !isCanary) {
                    val resolvedIps = DnsPacketFilter.extractResolvedIpsFromDnsResponse(outcome.upstreamPayload)
                    val primaryIp = resolvedIps.firstOrNull().orEmpty()
                    ConnectionMonitorHub.recordConnection(
                        context = applicationContext,
                        domain = query.domain,
                        remoteIp = primaryIp,
                        remotePort = if (latestIsHttpsProxyEnabled || latestDpiBypassMode != DpiBypassMode.OFF) {
                            latestHttpsProxyPort
                        } else {
                            443
                        },
                        protocol = "DNS",
                        appPackage = ownerPackage,
                        bytesSent = query.dnsPayload.size.toLong(),
                        bytesReceived = outcome.upstreamPayload.size.toLong(),
                        actionStatus = "ALLOWED"
                    )
                }
                publishDnsStatsOnly()
            }

            DnsOutcome.Dropped -> Unit
        }
    }

    private fun outcomeAntiPoisonTrips(outcome: DnsOutcome): Int {
        return when (outcome) {
            is DnsOutcome.SafeRewrite -> outcome.antiPoisonTrips
            is DnsOutcome.Answered -> outcome.antiPoisonTrips
            else -> 0
        }
    }

    /**
     * Cached per-session transport context; rebuilt only when its inputs change (see [observeRules]
     * and the tunnel's self-exclusion setup). Every DNS query and proxy lookup used to rebuild it.
     */
    private val dnsResolutionContextCache =
        DnsResolutionContextCache { buildDnsResolutionContext() }

    private fun dnsResolutionContext(): DnsResolutionContext = dnsResolutionContextCache.current()

    private fun buildDnsResolutionContext(): DnsResolutionContext {
        return DnsResolutionContext(
            transportMode = latestDnsTransportMode,
            useDohUpstream = latestUseDohUpstream,
            dohUrl = latestDohUrl,
            upstreamTitle = latestUpstreamDnsTitle,
            udpDnsServers = latestUdpDnsServers,
            antiDnsPoisonEnabled = latestAntiDnsPoisonEnabled,
            socketPolicy = DnsSocketPolicy(
                protectSocket = { socket -> protect(socket) },
                protectDatagramSocket = { socket -> protect(socket) },
                selfDisallowedOnTunnel = isSelfDisallowedOnTunnel
            )
        )
    }

    private fun writeToTun(packet: ByteArray, output: TunOutput): Boolean {
        return output.write(packet)
    }

    /**
     * Write side of the TUN descriptor with a closed latch.
     *
     * Interface rebuilds close the old [ParcelFileDescriptor] while DNS coroutines may still be
     * resolving, and every write used to rely on a swallowed exception instead of stopping. The
     * latch makes those writes no-ops and lets in-flight work bail out instead of logging forever.
     */
    private class TunOutput(private val stream: FileOutputStream) {
        @Volatile
        private var closed = false

        val isUsable: Boolean get() = !closed

        fun write(packet: ByteArray): Boolean {
            synchronized(this) {
                if (closed) return false
                return try {
                    stream.write(packet)
                    true
                } catch (_: IOException) {
                    false
                }
            }
        }

        fun close() {
            synchronized(this) {
                if (closed) return
                closed = true
                runCatching { stream.close() }
            }
        }
    }

    private data class PacketOwner(
        val uid: Int,
        val primaryPackage: String,
        val packages: Array<String>,
        val attribution: AppAttribution
    )

    private fun resolveDnsQueryOwner(query: ParsedDnsQuery): PacketOwner? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return resolvePacketOwner(
            protocol = TunPacketInspector.IPPROTO_UDP,
            srcIp = query.srcIp,
            srcPort = query.srcPort,
            dstIp = query.dstIp,
            dstPort = query.dstPort
        )
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg.isBlank()) return ""
        appLabelCache[pkg]?.let { return it }
        val resolved = runCatching {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString().ifBlank { pkg }
        }.getOrDefault(pkg)
        if (appLabelCache.size > 256) {
            appLabelCache.clear()
        }
        appLabelCache[pkg] = resolved
        return resolved
    }

    private fun resolveProxyClientAttribution(client: java.net.Socket): AppAttribution? {
        val owner = resolveClientSocketOwner(client) ?: return null
        // Preserve the verified OS attribution for diagnostics. Policy evaluation filters this to
        // EXACT attribution separately, so non-EXACT values never authorize app-specific rules.
        return AppAttributionResolver.resolve(owner.uid, owner.packages)
    }

    private fun resolveProxyClientApp(client: java.net.Socket): Pair<String, String>? {
        val attribution = resolveProxyClientAttribution(client) ?: return null
        val pkg = attribution.primaryPackage ?: return null
        return pkg to resolveAppLabel(pkg)
    }

    private fun recordBlockedDomain(domain: String) {
        synchronized(recentBlockedLock) {
            recentBlockedQueue.remove(domain)
            recentBlockedQueue.addFirst(domain)
            while (recentBlockedQueue.size > MAX_RECENT_BLOCKED_DOMAINS) {
                recentBlockedQueue.removeLast()
            }
        }
    }

    private fun shouldRecordSniDiagnostic(inspection: TlsSniInspection): Boolean {
        return when (inspection.status) {
            TlsSniInspectionStatus.NOT_TLS -> false
            else -> true
        }
    }

    private fun recordSniDiagnostic(
        inspection: TlsSniInspection,
        owner: PacketOwner?,
        enforcementOutcome: EnforcementOutcome = EnforcementOutcome.DECISION_ONLY
    ) {
        val host = inspection.host?.trim()?.trimEnd('.')?.lowercase().orEmpty()
        val exactPackage = if (owner?.attribution?.type == AppAttributionType.EXACT) {
            owner.primaryPackage.orEmpty()
        } else {
            ""
        }
        val appName = if (exactPackage.isNotBlank()) {
            AppAttributionResolver.resolveLabel(applicationContext, exactPackage)
        } else {
            ""
        }
        val explicitAllow = inspection.allowReason.isNotBlank() &&
            inspection.allowReason != "No matching rule"
        val decision = when {
            inspection.status == TlsSniInspectionStatus.BLOCKED -> AdBlockDiagnosticDecision.BLOCKED
            explicitAllow -> AdBlockDiagnosticDecision.ALLOWED
            else -> AdBlockDiagnosticDecision.PASSTHROUGH
        }
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = host,
                decision = decision,
                appName = appName,
                blockReason = inspection.blockReason,
                provenance = inspection.provenance,
                appPackage = exactPackage,
                appAttribution = owner?.attribution,
                filterListName = inspection.filterListName,
                latencyMicros = inspection.latencyMicros,
                tlsSniStatus = inspection.status,
                enforcementOutcome = enforcementOutcome
            )
        )
    }

    private fun recordDnsLog(
        domain: String,
        status: DnsQueryStatus,
        reason: String,
        fullUrl: String = "",
        appName: String = "",
        appPackage: String = "",
        filterListName: String = "",
        blockReason: AdBlockReason = AdBlockReason.NONE,
        latencyMicros: Long = 0L,
        provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
        diagnosticOrigin: AdBlockDiagnosticOrigin = AdBlockDiagnosticOrigin.DNS,
        cnameObservation: CnameObservation = CnameObservation.unavailable(""),
        appAttribution: AppAttribution? = null,
        enforcementOutcome: EnforcementOutcome = EnforcementOutcome.NOT_APPLICABLE
    ) {
        recordDnsLog(
            domain = domain,
            status = status,
            reason = reason,
            fullUrl = fullUrl,
            appName = appName,
            appPackage = appPackage,
            filterListName = filterListName,
            blockReason = blockReason,
            latencyMicros = latencyMicros,
            provenance = provenance,
            diagnosticOrigin = diagnosticOrigin,
            cnameObservation = cnameObservation,
            appAttribution = appAttribution,
            enforcementOutcome = enforcementOutcome,
            evidence = null
        )
    }

    private fun recordDnsLog(
        domain: String,
        status: DnsQueryStatus,
        reason: String,
        fullUrl: String = "",
        appName: String = "",
        appPackage: String = "",
        filterListName: String = "",
        blockReason: AdBlockReason = AdBlockReason.NONE,
        latencyMicros: Long = 0L,
        provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
        diagnosticOrigin: AdBlockDiagnosticOrigin = AdBlockDiagnosticOrigin.DNS,
        cnameObservation: CnameObservation = CnameObservation.unavailable(""),
        appAttribution: AppAttribution? = null,
        enforcementOutcome: EnforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
        evidence: PolicyDecisionEvidence?
    ) {
        val timestampMs = System.currentTimeMillis()
        val hitCount = AdBlockAnalyticsHub.recordEvent(
            domain = domain,
            status = status,
            blockReason = blockReason,
            filterListName = filterListName,
            appPackage = appPackage,
            appName = appName,
            provenance = provenance
        )
        val entry = DnsQueryLogEntry(
            id = dnsLogSeq.getAndIncrement(),
            domain = domain,
            status = status,
            reason = reason,
            timestampMs = timestampMs,
            fullUrl = fullUrl,
            appName = appName,
            appPackage = appPackage,
            appAttribution = appAttribution,
            filterListName = filterListName,
            blockReason = blockReason,
            hitCount = hitCount,
            latencyMicros = latencyMicros,
            provenance = provenance,
            cnameObservation = cnameObservation
        )
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = entry.id,
                timestampMs = timestampMs,
                origin = diagnosticOrigin,
                domain = domain.trim().trimEnd('.').lowercase(),
                decision = when (status) {
                    DnsQueryStatus.BLOCKED_AD,
                    DnsQueryStatus.BLOCKED_WEBSITE,
                    DnsQueryStatus.BLOCKED_HTTPS,
                    DnsQueryStatus.BLOCKED_APP -> AdBlockDiagnosticDecision.BLOCKED
                    DnsQueryStatus.ALLOWED -> AdBlockDiagnosticDecision.ALLOWED
                    DnsQueryStatus.SAFE_REWRITE -> AdBlockDiagnosticDecision.REWRITTEN
                    DnsQueryStatus.PASSTHROUGH -> AdBlockDiagnosticDecision.PASSTHROUGH
                },
                blockReason = blockReason,
                provenance = provenance,
                appPackage = appPackage,
                appName = appName,
                appAttribution = appAttribution,
                filterListName = filterListName,
                latencyMicros = latencyMicros,
                cnameObservation = cnameObservation,
                enforcementOutcome = enforcementOutcome,
                evidence = evidence
            )
        )
        synchronized(dnsLogLock) {
            dnsLogQueue.addFirst(entry)
            while (dnsLogQueue.size > MAX_DNS_LOGS) {
                dnsLogQueue.removeLast()
            }
        }
    }

    /**
     * Coalesced publish of the DNS/proxy counters and activity log.
     *
     * Every logged request used to republish the whole runtime state immediately — two list copies
     * (up to 120 log entries) plus a ~39-field state object per packet — so a busy page produced dozens
     * of identical snapshots per second. The first event of a burst still publishes immediately, further
     * events within [DNS_STATS_MIN_PUBLISH_INTERVAL_MS] fold into one trailing publish, and the counters
     * themselves are read at publish time so nothing is lost.
     */
    /**
     * Diagnostic only. Records how often a duplicate DNS query had to wait on an in-flight leader and
     * how long it waited, so the synchronous follower wait can be judged on evidence. Writes one line
     * per change on the existing stats-publish cadence; the text is fixed and carries no hostnames.
     *
     * The change test deliberately ignores [DnsSingleFlightStats.inFlight]: it moves on almost every
     * publish, so comparing whole snapshots would log continuously instead of only on new evidence.
     */
    private fun logDnsSingleFlightStats() {
        val stats = dnsEngine.singleFlightStats()
        val previous = lastLoggedSingleFlightStats
        if (previous != null &&
            previous.followerWaits == stats.followerWaits &&
            previous.followerSlowWaits == stats.followerSlowWaits &&
            previous.followerTimeouts == stats.followerTimeouts &&
            previous.followerWaitTotalMs == stats.followerWaitTotalMs &&
            previous.followerWaitMaxMs == stats.followerWaitMaxMs
        ) {
            return
        }
        lastLoggedSingleFlightStats = stats
        AppLog.info(
            "Dns",
            "single-flight followers=${stats.followerWaits} slow=${stats.followerSlowWaits} " +
                "timeouts=${stats.followerTimeouts} avgMs=${stats.followerWaitAverageMs} " +
                "maxMs=${stats.followerWaitMaxMs} inFlight=${stats.inFlight}"
        )
    }

    private fun publishDnsStatsOnly() {
        dnsStatsPublisher.request()
    }

    private fun publishDnsStatsNow() {
        if (stopping) return
        logDnsSingleFlightStats()
        val current = _runtimeState.value
        val recentSnapshot = synchronized(recentBlockedLock) { recentBlockedQueue.toList() }
        val logSnapshot = synchronized(dnsLogLock) { dnsLogQueue.toList() }
        _runtimeState.value = current.copy(
            isAdBlockerEnabled = latestIsAdBlockerEnabled,
            isHttpsProxyActive = ProxyCoordinator.instance.isActive(ProxyRole.LOCAL_FIREWALL),
            httpsProxyPort = latestHttpsProxyPort,
            blockedProxyRequestsCount = blockedProxyCount.get(),
            allowedProxyRequestsCount = allowedProxyCount.get(),
            activeUpstreamDnsTitle = latestUpstreamDnsTitle,
            blockedDnsQueriesCount = blockedDnsCount.get(),
            allowedDnsQueriesCount = allowedDnsCount.get(),
            blockedAdsCount = blockedAdsCount.get(),
            blockedPacketsCount = blockedPacketsCount.get(),
            loadedAdDomainsCount = latestLoadedAdDomainsCount,
            isSafeSearchActive = latestIsSafeSearchEnabled,
            youtubeRestrictedMode = latestYoutubeRestrictedMode,
            isYoutubeAdBlockActive = latestIsYoutubeAdBlockEnabled,
            activeSniProxyPreset = latestSniProxyPreset,
            safeRewriteCount = safeRewriteCount.get(),
            dpiBypassMode = latestDpiBypassMode,
            dpiBypassedConnectionsCount = dpiBypassedCount.get(),
            dpiAutopilotLearnedCount = DpiBypassEngine.getAutopilotLearnedCount(),
            dnsTransportMode = latestDnsTransportMode,
            antiDnsPoisonBlockedCount = antiDnsPoisonCount.get(),
            quicStrippedCount = quicStrippedCount.get(),
            recentBlockedDomains = recentSnapshot,
            recentDnsLogs = logSnapshot
        )
    }

    /**
     * Records a short reason for a failed establish and schedules one bounded retry. Never retries
     * while VPN Guard owns the VPN slot, since establishing would fight that handshake.
     */
    private suspend fun recordGovernorFailure(attemptId: java.util.UUID, reason: String) {
        recoveryGovernorLock.lock()
        try {
            val counted = recoveryGovernor.recordFailure(attemptId, reason)
            if (counted) {
                recoveryGovernor.setAttemptInProgress(false)
                recoveryGovernor.setCurrentAttemptId(null)
                recoveryGovernor.setAttemptStartedMillis(null)
                recoveryGovernorStore.save(recoveryGovernor.snapshot())
                currentRecoveryAttemptId = null
            }
        } finally {
            recoveryGovernorLock.unlock()
        }
    }

    private suspend fun recordGovernorSuccess() {
        recoveryGovernorLock.lock()
        try {
            recoveryGovernor.recordSuccess()
            recoveryGovernor.setAttemptInProgress(false)
            recoveryGovernor.setCurrentAttemptId(null)
            recoveryGovernor.setAttemptStartedMillis(null)
            recoveryGovernorStore.save(recoveryGovernor.snapshot())
            currentRecoveryAttemptId = null
        } finally {
            recoveryGovernorLock.unlock()
        }
    }

    private fun scheduleTunnelRetry(reason: String) {
        // Governor gating: do not schedule retries during cooldown, manual-pending, recovery hold,
        // foreground blocking, or storage failure.
        recoveryGovernorLock.lock()
        val governorState = recoveryGovernor.state()
        val fgBlocked = recoveryGovernor.isForegroundPromotionBlocked()
        val recoveryBlocked = RecoveryBlockStore.getInstance(applicationContext).isBlocked()
        recoveryGovernorLock.unlock()
        if (governorState == RecoveryGovernor.State.COOLDOWN ||
            governorState == RecoveryGovernor.State.MANUAL_RETRY_PENDING ||
            governorState == RecoveryGovernor.State.RECOVERY_HOLD ||
            fgBlocked || recoveryBlocked) {
            latestTunnelError = "$reason — recovery not eligible"
            return
        }
        if (VpnSessionCoordinator.instance.state.value.owner == VpnSlotOwner.TUNNEL) {
            latestTunnelError = "$reason — VPN Guard holds the VPN slot"
            return
        }
        val delayMs = TunnelRetryPolicy.delayBeforeRetry(tunnelEstablishAttempts)
            ?: run {
                latestTunnelError = "$reason — retries exhausted"
                return
            }
        latestTunnelError = "$reason — retrying"
        tunnelEstablishAttempts += 1
        val retryGeneration = startGeneration.get()
        tunnelRetryJob?.cancel()
        tunnelRetryJob = serviceScope.launch {
            delay(delayMs)
            if (!isActive) return@launch
            if (stopping) return@launch
            if (startGeneration.get() != retryGeneration) return@launch
            if (VpnSessionCoordinator.instance.state.value.owner == VpnSlotOwner.TUNNEL) return@launch
            // Re-check Governor eligibility immediately before execution
            recoveryGovernorLock.lock()
            val govState = recoveryGovernor.state()
            val fgBlocked2 = recoveryGovernor.isForegroundPromotionBlocked()
            val recoveryBlocked2 = RecoveryBlockStore.getInstance(applicationContext).isBlocked()
            recoveryGovernorLock.unlock()
            if (govState == RecoveryGovernor.State.COOLDOWN ||
                govState == RecoveryGovernor.State.MANUAL_RETRY_PENDING ||
                govState == RecoveryGovernor.State.RECOVERY_HOLD ||
                fgBlocked2 || recoveryBlocked2) {
                // Defer: reschedule after a short delay
                latestTunnelError = "$reason — recovery not eligible, deferring"
                scheduleTunnelRetry(reason)
                return@launch
            }
            // The retry now runs; drop the handle so the rebuild below cannot cancel itself.
            tunnelRetryJob = null
            rebuildTunnel(forceRebuild = true, expectedGeneration = retryGeneration)
        }
    }

    private fun publishRuntimeState(
        isTunnelActive: Boolean,
        netType: ActiveNetworkType,
        blockedCount: Int,
        websiteMode: WebsiteFilterMode,
        adBlockEnabled: Boolean,
        tunnelMode: FirewallTunnelMode? = latestTunnelMode
    ) {
        if (stopping) return
        if (isTunnelActive) {
            // A live tunnel clears both the retry budget and the visible error.
            tunnelEstablishAttempts = 0
            latestTunnelError = null
        }
        val tunnelError = latestTunnelError
        if (tunnelError != lastRecordedTunnelError) {
            lastRecordedTunnelError = tunnelError
            if (tunnelError != null) {
                ServiceEventLog.record(
                    LiveServiceId.VPN_SERVICE,
                    ServiceEventKind.ERROR,
                    "Tunnel error: ${tunnelError.take(120)}",
                    counter = ServiceEventCounter.TUNNEL_ERROR
                )
            }
        }
        val recentSnapshot = synchronized(recentBlockedLock) { recentBlockedQueue.toList() }
        val logSnapshot = synchronized(dnsLogLock) { dnsLogQueue.toList() }
        _runtimeState.value = VpnRuntimeState(
            isServiceRunning = true,
            isTunnelActive = isTunnelActive,
            isKillSwitchActive = killSwitchLockdown,
            activeNetworkType = netType,
            blockedActivePackagesCount = blockedCount,
            websiteFilterMode = websiteMode,
            isAdBlockerEnabled = adBlockEnabled,
            isHttpsProxyActive = ProxyCoordinator.instance.isActive(ProxyRole.LOCAL_FIREWALL),
            httpsProxyPort = latestHttpsProxyPort,
            blockedProxyRequestsCount = blockedProxyCount.get(),
            allowedProxyRequestsCount = allowedProxyCount.get(),
            activeUpstreamDnsTitle = latestUpstreamDnsTitle,
            blockedDnsQueriesCount = blockedDnsCount.get(),
            allowedDnsQueriesCount = allowedDnsCount.get(),
            blockedAdsCount = blockedAdsCount.get(),
            blockedPacketsCount = blockedPacketsCount.get(),
            loadedAdDomainsCount = latestLoadedAdDomainsCount,
            isSafeSearchActive = latestIsSafeSearchEnabled,
            youtubeRestrictedMode = latestYoutubeRestrictedMode,
            isYoutubeAdBlockActive = latestIsYoutubeAdBlockEnabled,
            activeSniProxyPreset = latestSniProxyPreset,
            safeRewriteCount = safeRewriteCount.get(),
            isGlobalWifiBlocked = (netType == ActiveNetworkType.WIFI && latestGlobalWifiBlocked),
            dpiBypassMode = latestDpiBypassMode,
            dpiBypassedConnectionsCount = dpiBypassedCount.get(),
            dpiAutopilotLearnedCount = DpiBypassEngine.getAutopilotLearnedCount(),
            dnsTransportMode = latestDnsTransportMode,
            antiDnsPoisonBlockedCount = antiDnsPoisonCount.get(),
            quicStrippedCount = quicStrippedCount.get(),
            recentBlockedDomains = recentSnapshot,
            recentDnsLogs = logSnapshot,
            tunnelError = latestTunnelError,
            tunnelMode = tunnelMode
        )
    }

    /**
     * Records that a start or reload request arrived while recovery blocked the tunnel.
     * The request is only cleared by a successful rebuild, never by a timer.
     */
    private fun deferTunnelRequest(reason: String) {
        deferredTunnelRequest.set(true)
        AppLogCollector.info("Service", "Tunnel request deferred", reason)
    }

    internal fun hasDeferredTunnelRequest(): Boolean = deferredTunnelRequest.get()

    internal suspend fun acknowledgeRecoveryBlock() {
        tunnelMutex.withLock {
            recoveryBlockAcknowledged = true
        }
    }

    internal suspend fun clearRecoveryBlockState() {
        tunnelMutex.withLock {
            recoveryBlockAcknowledged = false
        }
    }

    internal suspend fun registerRecoveryAuthorization(
        authorization: RecoveryAuthorization,
        nowElapsedRealtimeMillis: Long = SystemClock.elapsedRealtime()
    ) {
        tunnelMutex.withLock {
            consumedRecoveryAuthorizationIds.entries.removeAll { it.value < nowElapsedRealtimeMillis }
            if (consumedRecoveryAuthorizationIds.containsKey(authorization.requestId)) {
                throw IllegalStateException("Recovery authorization already consumed")
            }
            val current = pendingRecoveryAuthorization
            if (current != null && !pendingRecoveryAuthorizationConsumed &&
                current.requestId != authorization.requestId
            ) {
                throw IllegalStateException("A different recovery authorization is already pending")
            }
            if (current?.requestId == authorization.requestId && pendingRecoveryAuthorizationConsumed) {
                throw IllegalStateException("Recovery authorization already consumed")
            }
            if (current?.requestId != authorization.requestId) {
                pendingRecoveryAuthorization = authorization
                pendingRecoveryAuthorizationConsumed = false
            }
        }
    }

    internal suspend fun clearPendingRecoveryAuthorization(authorization: RecoveryAuthorization) {
        withContext(NonCancellable) {
            tunnelMutex.withLock {
                if (pendingRecoveryAuthorization?.requestId == authorization.requestId) {
                    pendingRecoveryAuthorization = null
                    pendingRecoveryAuthorizationConsumed = false
                }
            }
        }
    }

    internal suspend fun runAuthorizedRecoveryRebuild(
        authorization: RecoveryAuthorization,
        expectedGeneration: Int = startGeneration.get()
    ): Result<Unit> {
        val result = runCatching {
            BackgroundPowerHelper.withServiceWakeLock(
                context = applicationContext,
                tag = TUNNEL_WAKE_LOCK_TAG,
                timeoutMs = BackgroundPowerHelper.OPERATION_WAKE_LOCK_TIMEOUT_MS
            ) {
                if (stopping) throw IllegalStateException("Service is stopping")
                if (startGeneration.get() != expectedGeneration) {
                    throw IllegalStateException("Stale service generation")
                }
                tunnelMutex.withLock {
                    if (stopping) throw IllegalStateException("Service is stopping")
                    if (startGeneration.get() != expectedGeneration) {
                        throw IllegalStateException("Stale service generation")
                    }
                    if (pendingRecoveryAuthorization?.requestId != authorization.requestId) {
                        throw IllegalStateException("Unknown recovery authorization")
                    }
                    if (pendingRecoveryAuthorizationConsumed) {
                        throw IllegalStateException("Recovery authorization already consumed")
                    }
                    if (SystemClock.elapsedRealtime() > authorization.expiresAtMillis) {
                        throw IllegalStateException("Expired recovery authorization")
                    }
                    pendingRecoveryAuthorizationConsumed = true
                    consumedRecoveryAuthorizationIds[authorization.requestId] = authorization.expiresAtMillis

                    // Restored preferences must be applied before the final recovery rebuild.
                    val restoredPrefs = runCatching {
                        FirewallPreferences(applicationContext).preferencesFlow.first()
                    }.getOrNull()
                    if (restoredPrefs != null) {
                        synchronized(policyLock) {
                            latestFullPreferences = restoredPrefs
                        }
                    }

                    val outcome = rebuildTunnelLocked(
                        forceRebuild = true,
                        rebuildGeneration = expectedGeneration,
                        recoveryAuthorization = authorization
                    )
                    tunnelRebuildOutcome = outcome
                    if (outcome != TunnelRebuildOutcome.TUNNEL_STARTED &&
                        outcome != TunnelRebuildOutcome.TUNNEL_NOT_REQUIRED
                    ) {
                        throw IllegalStateException("Recovery rebuild did not complete successfully")
                    }

                    // Bounded, exactly-once replay of a deferred start/reload request: clear and
                    // count the deferred flag at most once for this successful rebuild.
                    if (deferredTunnelRequest.getAndSet(false)) {
                        deferredTunnelReplayCount.incrementAndGet()
                    }
                }
            }
        }
        if (result.isFailure) {
            withContext(NonCancellable) {
                clearPendingRecoveryAuthorization(authorization)
            }
            val failure = result.exceptionOrNull()
            if (failure is CancellationException) throw failure
        }
        return result
    }

    private fun closeVpnInterface() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
    }

    /**
     * Closes [pfd] only when it is not already owned by [vpnInterface]. This prevents a cleanup
     * path from closing a descriptor that a newer generation has taken over.
     */
    private fun closeIfUnowned(pfd: ParcelFileDescriptor?) {
        if (pfd != null && vpnInterface !== pfd) {
            runCatching { pfd.close() }
        }
    }

    /**
     * Detaches a tunnel that failed after (or before) ownership transfer, but only when the failing
     * rebuild still owns the current generation. A newer generation is never touched.
     */
    private fun detachFailedTunnel(
        established: ParcelFileDescriptor?,
        rebuildGeneration: Int,
        networkGeneration: Int,
        failedSignature: TunnelConfigSignature?,
        netType: ActiveNetworkType,
        websiteMode: WebsiteFilterMode,
        adBlockEnabled: Boolean
    ) {
        if (established == null) return
        if (startGeneration.get() != rebuildGeneration) return
        if (vpnInterface !== established) {
            closeIfUnowned(established)
            return
        }
        runCatching { established.close() }
        vpnInterface = null
        drainJob?.cancel()
        drainJob = null
        if (failedSignature != null && activeTunnelSignature == failedSignature) {
            activeTunnelSignature = null
        }
        if (publishRuntimeStateIfCurrent(
                networkGeneration = networkGeneration,
                isTunnelActive = false,
                netType = netType,
                blockedCount = 0,
                websiteMode = websiteMode,
                adBlockEnabled = adBlockEnabled
            )
        ) {
            updateNotificationIfCurrent(
                networkGeneration = networkGeneration,
                blockedCount = 0,
                networkType = netType,
                websiteMode = websiteMode,
                adBlockEnabled = adBlockEnabled
            )
        }
    }

    private suspend fun stopFirewall(expectedGeneration: Int) {
        // Only the newest active generation may own stopping state. A newer command already
        // pending or registered rejects this stop without touching the newer state.
        if (!beginStopping(expectedGeneration)) return
        var finalized = false
        try {
            stopBeforeTunnelMutexObserver?.invoke(expectedGeneration)
            AppLogCollector.info("Service", "Firewall tunnel stopped", "Torn down local VPN TUN and proxy")
            var teardownStarted = false
            // 1. Close admission for new packet/DNS work.
            closeDnsAdmission()
            // 2-4. Define the four barrier operations (executed in order by the orchestrator).
            val packetBarrier: suspend () -> Boolean = {
                val dj = drainJob
                drainJob = null
                dj?.cancel()
                val packetJoinResult = runCatching { withTimeoutOrNull(2000L) { dj?.join() } }
                (dj == null) || barrierJoinSucceeded(packetJoinResult)
            }
            val dnsBarrier: suspend () -> Boolean = { awaitDnsDrain(2000L) }
            val scheduledFlushBarrier: suspend () -> Boolean = {
                lifetimeCounterScheduledFlushJob?.cancel()
                val job = lifetimeCounterScheduledFlushJob
                lifetimeCounterScheduledFlushJob = null
                val scheduledFlushJoinResult = runCatching { withTimeoutOrNull(2000L) { job?.join() } }
                (job == null) || barrierJoinSucceeded(scheduledFlushJoinResult)
            }
            val proxyBarrier: suspend () -> Boolean = {
                tunnelMutex.withLock {
                    if (!isGenerationActive(expectedGeneration)) return@withLock false
                    stopTeardownGate?.invoke()
                    if (!isGenerationActive(expectedGeneration)) return@withLock false
                    val ok = stopProxyServerLocked()
                    closeVpnInterface()
                    TlsSniInspector.clearFlowStates()
                    activeTunnelSignature = null
                    teardownStarted = true
                    ok
                }
            }
            // 5. Orchestrate barriers, quiescence state, and the final-flush gate.
            val flushResult = runShutdownQuiescenceOrchestration(
                packetBarrier = packetBarrier,
                dnsBarrier = dnsBarrier,
                proxyBarrier = proxyBarrier,
                scheduledFlushBarrier = scheduledFlushBarrier,
                onQuiescenceFailed = { p, d, pr, s ->
                    shutdownQuiescenceFailed.set(true)
                    AppLogCollector.warn("Service", "Lifetime counter quiescence incomplete", "packetJoin=$p dnsDrain=$d proxyDrain=$pr scheduledFlush=$s remainingDns=${dnsInFlight.get()}")
                    AppLogCollector.warn("Service", "Skipping final lifetime flush: quiescence failed", "remainingDns=${dnsInFlight.get()}")
                },
                onQuiescenceSucceeded = { shutdownQuiescenceFailed.set(false) },
                flush = {
                    if (isGenerationActive(expectedGeneration)) {
                        lifetimeShutdownFlushObserver?.invoke(expectedGeneration)
                        lifetimeCounterCoordinator.shutdownFlush()
                    } else {
                        Result.success(Unit)
                    }
                }
            )
            if (flushResult.isFailure) {
                AppLogCollector.warn("Service", "Lifetime counter final flush failed", flushResult.exceptionOrNull()?.message ?: "unknown")
            }
            if (!teardownStarted) return
            if (!isGenerationActive(expectedGeneration)) return
            tunnelRetryJob?.cancel()
            tunnelRetryJob = null
            tunnelEstablishAttempts = 0
            latestTunnelError = null
            killSwitchLockdown = false
            TunnelWatchdog.releaseKillSwitch(applicationContext)
            if (!isGenerationActive(expectedGeneration)) return
            VpnSessionCoordinator.instance.releaseLocalFirewall()
            // Publish "stopped" and demote only once the teardown has actually finished. Callers restart
            // the service as soon as runtimeState reports it stopped, and a restart that landed inside
            // this teardown used to lose its foreground notification and get stopped again.
            finalized = finalizeStopIfCurrent(expectedGeneration)
        } finally {
            // A stale exit releases only its own stopping ownership; a newer stop keeps its state.
            if (!finalized) clearStoppingIfOwned(expectedGeneration)
            stopTeardownObserver?.invoke(expectedGeneration)
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.firewall_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.firewall_channel_description)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(
        blockedCount: Int,
        networkType: ActiveNetworkType,
        websiteMode: WebsiteFilterMode,
        adBlockEnabled: Boolean
    ) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(blockedCount, networkType, websiteMode, adBlockEnabled))
    }

    private fun buildNotification(
        blockedCount: Int,
        networkType: ActiveNetworkType,
        websiteMode: WebsiteFilterMode = WebsiteFilterMode.OFF,
        adBlockEnabled: Boolean = latestIsAdBlockerEnabled
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, NetGateVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val netLabel = when (networkType) {
            ActiveNetworkType.WIFI -> "Wi-Fi"
            ActiveNetworkType.MOBILE_DATA -> "Mobile Data"
            ActiveNetworkType.OTHER -> "Network"
            ActiveNetworkType.NONE -> "Offline"
        }

        val proxyActive = ProxyCoordinator.instance.isActive(ProxyRole.LOCAL_FIREWALL)
        val adSuffix = buildString {
            if (adBlockEnabled) append(" + Ad Blocker")
            if (latestIsYoutubeAdBlockEnabled) append(" + YT Ads")
            if (latestIsSafeSearchEnabled) append(" + SafeSearch")
            if (latestYoutubeRestrictedMode != YouTubeRestrictedMode.OFF) append(" + YT Kids")
            if (latestDpiBypassMode != DpiBypassMode.OFF) append(" + DPI ${latestDpiBypassMode.title}")
            if (proxyActive) append(" + SNI Proxy")
        }
        val contentText = when {
            networkType == ActiveNetworkType.WIFI && latestGlobalWifiBlocked ->
                "Wi-Fi Global Lock Active • All app Wi-Fi traffic paused"
            websiteMode == WebsiteFilterMode.WHITELIST_ONLY ->
                "$netLabel • Strict Whitelist Lockdown$adSuffix"
            websiteMode == WebsiteFilterMode.BLOCKLIST ->
                "$netLabel • Website Blocklist$adSuffix${if (blockedCount > 0) " + $blockedCount blocked app(s)" else ""}"
            else -> when {
                proxyActive && blockedCount > 0 ->
                    "$netLabel • SNI Proxy$adSuffix + $blockedCount blocked app${if (blockedCount == 1) "" else "s"}"
                proxyActive ->
                    "$netLabel • SNI Proxy (${latestSniProxyPreset.title}) on 127.0.0.1:$latestHttpsProxyPort"
                (adBlockEnabled || latestIsSafeSearchEnabled || latestYoutubeRestrictedMode != YouTubeRestrictedMode.OFF) && blockedCount > 0 ->
                    "$netLabel • Filter active$adSuffix + $blockedCount blocked app${if (blockedCount == 1) "" else "s"}"
                adBlockEnabled || latestIsSafeSearchEnabled || latestYoutubeRestrictedMode != YouTubeRestrictedMode.OFF ->
                    "$netLabel • NetGate Guard$adSuffix"
                blockedCount > 0 ->
                    "$netLabel active • Blocking $blockedCount app${if (blockedCount == 1) "" else "s"}"
                else ->
                    "$netLabel active • Standby (0 apps blocked)"
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(getString(R.string.firewall_notification_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.firewall_notification_stop), stopIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        const val ACTION_START = "com.aistudio.netgate.service.ACTION_START"
        const val ACTION_STOP = "com.aistudio.netgate.service.ACTION_STOP"
        const val ACTION_RELOAD_RULES = "com.aistudio.netgate.service.ACTION_RELOAD_RULES"
        const val ACTION_RECOVER_SETTINGS = "com.aistudio.netgate.service.ACTION_RECOVER_SETTINGS"
        const val EXTRA_RECOVERY_REQUEST_ID = "com.aistudio.netgate.service.EXTRA_RECOVERY_REQUEST_ID"
        internal const val EXTRA_SELF_TEST_RESTART = "com.aistudio.netgate.service.EXTRA_SELF_TEST_RESTART"
        internal const val EXTRA_PRESERVE_FIREWALL_ENABLED = "com.aistudio.netgate.service.EXTRA_PRESERVE_FIREWALL_ENABLED"

        private const val VIRTUAL_DNS_SERVER = "10.1.10.2"

        private const val TUNNEL_WAKE_LOCK_TAG = "firewall-tunnel"

        private const val VIRTUAL_IPV6_ADDR = "fd00:1:fd00:1:fd00:1:fd00:1"
        private const val VIRTUAL_IPV6_DNS_SERVER = "fd00:1:fd00:1:fd00:1:fd00:2"
        private const val PROXY_DNS_CACHE_TTL_MS = 45_000L
        private val UPSTREAM_DNS_SERVERS = listOf("1.1.1.1", "8.8.8.8", "9.9.9.9")
        private val PROXY_BYPASS_HOSTS = listOf(
            "localhost",
            "127.0.0.1",
            "10.*",
            "172.16.*", "172.17.*", "172.18.*", "172.19.*",
            "172.20.*", "172.21.*", "172.22.*", "172.23.*",
            "172.24.*", "172.25.*", "172.26.*", "172.27.*",
            "172.28.*", "172.29.*", "172.30.*", "172.31.*",
            "169.254.*",
            "100.64.*",
            "192.168.*",
            "*.local",
            "fc*", "fd*", "fe80*"
        )

        private data class CachedHostAddresses(
            val addresses: List<InetAddress>,
            val expiresAtMs: Long
        )

        private val proxyAddressCache = ConcurrentHashMap<String, CachedHostAddresses>()

        // Route major public DNS / DoH / DoT resolver IPs through local TUN in Website Filter mode.
        // TCP 443/853 packets hitting these IPs receive an immediate TCP RST so Chrome/Firefox fall back to UDP/53.
        private val DOH_SINKHOLE_ROUTES: List<Pair<String, Int>> = listOf(
            // Cloudflare & Mozilla DoH
            "1.1.1.1" to 32,
            "1.0.0.1" to 32,
            "1.1.1.2" to 32,
            "1.0.0.2" to 32,
            "1.1.1.3" to 32,
            "1.0.0.3" to 32,
            "104.16.248.249" to 32,
            "104.16.249.249" to 32,
            "104.16.132.229" to 32,
            "104.16.133.229" to 32,
            // Google Public DNS / DoH
            "8.8.8.8" to 32,
            "8.8.4.4" to 32,
            // Quad9
            "9.9.9.9" to 32,
            "9.9.9.10" to 32,
            "9.9.9.11" to 32,
            "149.112.112.112" to 32,
            // OpenDNS
            "208.67.222.222" to 32,
            "208.67.220.220" to 32,
            // AdGuard DNS
            "94.140.14.14" to 32,
            "94.140.15.15" to 32,
            // NextDNS
            "45.90.28.0" to 24,
            "45.90.30.0" to 24,
            // CleanBrowsing
            "185.228.168.0" to 24,
            "185.228.169.0" to 24,
            // IPv6 equivalents
            "2606:4700:4700::1111" to 128,
            "2606:4700:4700::1001" to 128,
            "2606:4700:4700::64" to 128,
            "2001:4860:4860::8888" to 128,
            "2001:4860:4860::8844" to 128,
            "2620:fe::fe" to 128,
            "2620:fe::9" to 128,
            "2a10:50c0::ad1:ff" to 128,
            "2a10:50c0::ad2:ff" to 128
        )
        private const val MAX_RECENT_BLOCKED_DOMAINS = 8
        private const val MAX_DNS_LOGS = 120

        /** UI-visible refresh window for the DNS/proxy feed; see [publishDnsStatsOnly]. */
        private const val DNS_STATS_MIN_PUBLISH_INTERVAL_MS = 250L
        private const val MAX_IN_FLIGHT_DNS_QUERIES = 64
        private const val DNS_QUERY_CONCURRENCY = 16

        internal fun barrierJoinSucceeded(joinResult: Result<Unit?>): Boolean =
            joinResult.isSuccess && joinResult.getOrNull() != null

        internal fun quiescenceSucceeded(
            packetJoinOk: Boolean,
            dnsDrainOk: Boolean,
            proxyDrainOk: Boolean,
            scheduledFlushJoinOk: Boolean
        ): Boolean = packetJoinOk && dnsDrainOk && proxyDrainOk && scheduledFlushJoinOk

        internal suspend fun runLifetimeShutdownFlush(
            quiescenceOk: Boolean,
            flush: suspend () -> Result<Unit>
        ): Result<Unit> =
            if (quiescenceOk) flush() else Result.failure(IllegalStateException("quiescence failed"))

        internal suspend fun runShutdownQuiescenceOrchestration(
            packetBarrier: suspend () -> Boolean,
            dnsBarrier: suspend () -> Boolean,
            proxyBarrier: suspend () -> Boolean,
            scheduledFlushBarrier: suspend () -> Boolean,
            onQuiescenceFailed: (Boolean, Boolean, Boolean, Boolean) -> Unit,
            onQuiescenceSucceeded: () -> Unit,
            flush: suspend () -> Result<Unit>
        ): Result<Unit> {
            val p = runCatching { packetBarrier() }.getOrDefault(false)
            val d = runCatching { dnsBarrier() }.getOrDefault(false)
            val pr = runCatching { proxyBarrier() }.getOrDefault(false)
            val s = runCatching { scheduledFlushBarrier() }.getOrDefault(false)
            val ok = quiescenceSucceeded(p, d, pr, s)
            if (!ok) {
                onQuiescenceFailed(p, d, pr, s)
                return Result.failure(IllegalStateException("quiescence failed"))
            }
            onQuiescenceSucceeded()
            return runLifetimeShutdownFlush(true, flush)
        }

        private const val CHANNEL_ID = "netgate_firewall_channel"
        private const val NOTIFICATION_ID = 4041

        private val dnsLogLock = Any()
        private val dnsLogQueue = ArrayDeque<DnsQueryLogEntry>()

        private val _runtimeState = MutableStateFlow(VpnRuntimeState())
        val runtimeState: StateFlow<VpnRuntimeState> = _runtimeState.asStateFlow()

        fun clearRecentDnsLogs() {
            synchronized(dnsLogLock) {
                dnsLogQueue.clear()
            }
            AdBlockAnalyticsHub.clear()
            AdBlockDiagnosticsHub.clear()
            _runtimeState.value = _runtimeState.value.copy(recentDnsLogs = emptyList())
        }

        fun startOrReload(context: Context) {
            val intent = Intent(context, NetGateVpnService::class.java).apply {
                action = ACTION_START
            }
            // On Android 12+ a background start can be refused with
            // ForegroundServiceStartNotAllowedException. Swallow it (and any other start failure)
            // without touching state: the caller stays alive and the user can retry from the UI.
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                // ForegroundServiceStartNotAllowedException (API 31+), IllegalStateException,
                // SecurityException: the service simply does not start this time.
            }
        }

        /**
         * Like [startOrReload], but reports whether the platform accepted the start request. A `true`
         * result is a request acceptance only, not proof that the service reached the running state;
         * callers must still observe [runtimeState] for the actual outcome.
         */
        fun startOrReloadChecked(context: Context): Boolean {
            val intent = Intent(context, NetGateVpnService::class.java).apply {
                action = ACTION_START
            }
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stop(context: Context, preserveEnabled: Boolean = false) {
            stopInternal(context, selfTestRestart = false, preserveEnabled = preserveEnabled)
        }

        /** Stops the service for the self-test without writing the firewall-enabled preference. */
        internal fun stopForSelfTest(context: Context) {
            stopInternal(context, selfTestRestart = true)
        }

        private fun stopInternal(context: Context, selfTestRestart: Boolean, preserveEnabled: Boolean = false) {
            val intent = Intent(context, NetGateVpnService::class.java).apply {
                action = ACTION_STOP
                if (selfTestRestart) putExtra(EXTRA_SELF_TEST_RESTART, true)
                if (preserveEnabled) putExtra(EXTRA_PRESERVE_FIREWALL_ENABLED, true)
            }
            val started = runCatching {
                context.startService(intent)
                true
            }.getOrDefault(false)
            if (!started) {
                runCatching {
                    context.stopService(Intent(context, NetGateVpnService::class.java))
                }
            }
        }

        fun flushDnsAndAutopilotCache(context: Context) {
            // DPI telemetry is intentionally untouched here. Only service stop/restart or DPI OFF
            // clears the telemetry ring.
            DpiBypassEngine.clearAutopilotCache()
            DnsResponseCache.clear()
            proxyAddressCache.clear()
            if (_runtimeState.value.isServiceRunning) {
                val intent = Intent(context, NetGateVpnService::class.java).apply {
                    action = ACTION_RELOAD_RULES
                }
                // A refused background start (ForegroundServiceStartNotAllowedException on API 31+)
                // must not propagate: runtime state stays exactly as it was before the request.
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                } catch (_: Exception) {
                    // Reload skipped; the running service keeps its current rules.
                }
            } else {
                _runtimeState.value = _runtimeState.value.copy(dpiAutopilotLearnedCount = 0)
            }
        }
    }
}

// Package-level aliases for the tunnel rebuild outcome type.
typealias TunnelRebuildResult = NetGateVpnService.TunnelRebuildOutcome
typealias TunnelOutcome = NetGateVpnService.TunnelRebuildOutcome
typealias RebuildOutcome = NetGateVpnService.TunnelRebuildOutcome
typealias TunnelResult = NetGateVpnService.TunnelRebuildOutcome
