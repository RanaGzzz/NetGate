package com.aistudio.netgate.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.BackupUiState
import com.aistudio.netgate.data.model.HotspotFilterProfile
import com.aistudio.netgate.data.model.SplitTunnelPreset
import com.aistudio.netgate.data.model.SplitTunnelPresets
import com.aistudio.netgate.service.backup.EncryptedBackupManager
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.AppFilterMode
import com.aistudio.netgate.data.model.AppUsageToday

import com.aistudio.netgate.data.model.AppIconStyle
import com.aistudio.netgate.data.model.AppUsageBreakdownItem
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.BatchAction
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.ConnectionRiskLevel
import com.aistudio.netgate.data.model.CountryTrafficSummary
import com.aistudio.netgate.data.model.DailyTrafficHistoryPoint
import com.aistudio.netgate.data.model.DataUsageLimitPeriod
import com.aistudio.netgate.data.model.DataUsageSubTab
import com.aistudio.netgate.data.model.DataUsageSummary
import com.aistudio.netgate.data.model.DeviceSecurityAuditReport
import com.aistudio.netgate.data.model.DnsCheckProbeStatus
import com.aistudio.netgate.data.model.DnsCheckState
import com.aistudio.netgate.data.model.DnsLeakTestState
import com.aistudio.netgate.data.model.DnsProbeState
import com.aistudio.netgate.data.model.DnsResolverPingAllState
import com.aistudio.netgate.data.model.DnsResolverPingResult
import com.aistudio.netgate.data.model.DnsResolverPingStatus
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HistoricalUsageTotals
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.InstalledAppInfo
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.SiteConnectionRecord
import com.aistudio.netgate.data.model.SiteTrafficFilter
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.SniProxyPreset
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.data.model.TempAllowDuration
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.TimerTargetNetwork
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.model.UsageChartMode
import com.aistudio.netgate.data.model.UsageFilterCategory
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.VpnGateServer
import com.aistudio.netgate.data.model.VpnGateSortMode
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.data.model.VpnGuardSubTab
import com.aistudio.netgate.data.model.VpnGuardUiState
import com.aistudio.netgate.data.model.RemoteVpnServer
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.WebsiteRuleItem
import com.aistudio.netgate.data.model.WifiDiagnosticsUiState
import com.aistudio.netgate.data.model.WifiIdleStatus
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.data.network.DNS_BENCHMARK_PROVIDERS
import com.aistudio.netgate.data.network.DnsConnectionChecker
import com.aistudio.netgate.data.network.DnsResolverBenchmarker
import com.aistudio.netgate.data.network.selectFastestSuccessfulResolver
import com.aistudio.netgate.data.network.SpeedTestPhase
import com.aistudio.netgate.data.network.SpeedTestRunner
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.data.repository.FamilyPolicyRepository
import com.aistudio.netgate.data.repository.FirewallRepository
import com.aistudio.netgate.security.SecurityEventLog
import com.aistudio.netgate.security.SettingsImportValidator
import com.aistudio.netgate.service.AdBlockAnalyticsHub
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdEnginePerfStats
import com.aistudio.netgate.service.ConnectionMonitorHub
import com.aistudio.netgate.service.DpiTelemetry
import com.aistudio.netgate.service.DpiWaveModel
import com.aistudio.netgate.service.HotspotProxyManager
import com.aistudio.netgate.service.HotspotProxyService
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.NetworkMonitorService
import com.aistudio.netgate.service.OpenVpnConfigHelper
import com.aistudio.netgate.service.SystemNetworkMonitor
import com.aistudio.netgate.service.VpnGateClient
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.service.CommunityOvpnFeedClient
import com.aistudio.netgate.service.LeapVpnClient
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.service.WarpConfigGenerator
import com.aistudio.netgate.service.WifiAutomationManager
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.data.model.AppUpdateUiState
import com.aistudio.netgate.data.model.VpnDpiLogCategory
import com.aistudio.netgate.data.model.VpnDpiLogEntry
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.service.NotificationCenter
import com.aistudio.netgate.service.WireGuardConfigHelper
import com.aistudio.netgate.ui.AppIconManager
import com.aistudio.netgate.ui.components.DpiWaveChartData
import com.aistudio.netgate.ui.components.DpiWaveChartMapper
import com.aistudio.netgate.widget.NetGateWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import android.net.Uri
import com.aistudio.netgate.service.backup.SettingsTransferCodec
import com.aistudio.netgate.service.dns.DnsResponseCache

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class DataUsageUiState(
    val selectedSubTab: DataUsageSubTab = DataUsageSubTab.OVERVIEW,
    val hasUsageAccess: Boolean = false,
    val isSyncing: Boolean = false,
    val timeRange: UsageTimeRange = UsageTimeRange.LAST_7D,
    val chartMode: UsageChartMode = UsageChartMode.TOTAL,
    val filterCategory: UsageFilterCategory = UsageFilterCategory.ALL,
    val summary: DataUsageSummary = DataUsageSummary(),
    val appItems: List<AppUsageBreakdownItem> = emptyList(),
    val dailyHistory: List<DailyTrafficHistoryPoint> = emptyList(),
    val historicalTotals: HistoricalUsageTotals = HistoricalUsageTotals(),
    val errorMessage: String? = null,
    val liveConnections: List<SiteConnectionRecord> = emptyList(),
    val historicalConnections: List<SiteConnectionRecord> = emptyList(),
    val displayedConnections: List<SiteConnectionRecord> = emptyList(),
    val countrySummaries: List<CountryTrafficSummary> = emptyList(),
    val siteFilter: SiteTrafficFilter = SiteTrafficFilter.ALL,
    val siteSearchQuery: String = "",
    val selectedCountryFilter: String? = null,
    val showLiveSitesFeed: Boolean = true,
    val securityAuditReport: DeviceSecurityAuditReport = DeviceSecurityAuditReport(),
    val wifiDiagnostics: WifiDiagnosticsUiState = WifiDiagnosticsUiState()
) {
    val activeFeedTotalCount: Int
        get() = if (showLiveSitesFeed) liveConnections.size else historicalConnections.size

    val flaggedSitesCount: Int
        get() = (liveConnections + historicalConnections)
            .distinctBy { "${it.domain}|${it.remoteIp}|${it.actionStatus}" }
            .count {
                it.riskLevel == ConnectionRiskLevel.SUSPICIOUS ||
                    it.riskLevel == ConnectionRiskLevel.CRITICAL
            }
}

data class WebsiteBlockerUiState(
    val filterMode: WebsiteFilterMode = WebsiteFilterMode.OFF,
    val isAdBlockerEnabled: Boolean = false,
    val isEssentialPassthroughEnabled: Boolean = true,
    val useDohUpstream: Boolean = true,
    val selectedUpstreamDns: UpstreamDnsServer = UpstreamDnsServer.CLOUDFLARE_STANDARD,
    val isHttpsProxyEnabled: Boolean = false,
    val isHttpsProxyActive: Boolean = false,
    val httpsProxyPort: Int = 8899,
    val isProxyStripTrackingParams: Boolean = true,
    val blockedProxyRequestsCount: Long = 0L,
    val allowedProxyRequestsCount: Long = 0L,
    val adFilterLists: List<AdFilterListItem> = emptyList(),
    val loadedAdDomainsCount: Int = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size,
    val isSyncingAdLists: Boolean = false,
    val adFilterSyncError: String? = null,
    val blockedAdsCount: Long = 0L,
    val lifetimeAdsBlockedCount: Long = 0L,
    val dnsQueryLogs: List<DnsQueryLogEntry> = emptyList(),
    val blocklistRules: List<WebsiteRuleItem> = emptyList(),
    val whitelistRules: List<WebsiteRuleItem> = emptyList(),
    val bypassPackages: Set<String> = emptySet(),
    val blockedDnsCount: Long = 0L,
    val allowedDnsCount: Long = 0L,
    val recentBlockedDomains: List<String> = emptyList(),
    val isSafeSearchEnabled: Boolean = false,
    val youtubeRestrictedMode: YouTubeRestrictedMode = YouTubeRestrictedMode.OFF,
    val isYoutubeAdBlockEnabled: Boolean = false,
    val sniProxyPreset: SniProxyPreset = SniProxyPreset.STANDARD_DIRECT,
    val customSniProxyHost: String = "",
    val customSniProxyPort: Int = 8080,
    val safeRewriteCount: Long = 0L,
    val dpiBypassMode: DpiBypassMode = DpiBypassMode.OFF,
    val dpiFragmentChunkSize: Int = 4,
    val dpiIdleKeepAliveEnabled: Boolean = true,
    val blockQuicForDpiBypass: Boolean = true,
    val antiDnsPoisonEnabled: Boolean = true,
    val dnsTransportMode: DnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK,
    val dpiBypassedConnectionsCount: Long = 0L,
    val dpiAutopilotLearnedCount: Int = 0,
    val antiDnsPoisonBlockedCount: Long = 0L,
    val quicStrippedCount: Long = 0L,
    val dpiWaveChartData: DpiWaveChartData = DpiWaveChartData.EMPTY,
    val smartProtectionProfile: SmartProtectionProfile = SmartProtectionProfile.BALANCED,
    val analytics: AdAnalyticsSummary = AdAnalyticsSummary(),
    val duplicatesRemovedCount: Int = 0,
    val compressedCacheBytes: Long = 0L,
    val avgLookupLatencyMicros: Long = 0L,
    /** Lists skipped by the filter engine because the device memory budget was reached. */
    val skippedFilterListCount: Int = 0
)

data class FamilyProtectionUiState(
    val activeProfileId: String = SmartProtectionProfile.BALANCED.name,
    val resolvedPolicy: ResolvedFamilyPolicy? = null,
    val draftPolicy: FamilyProtectionPolicy? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

data class FirewallUiState(
    val currentDestination: AppDestination = AppDestination.FIREWALL,
    val isLoading: Boolean = true,
    val allManagedApps: List<ManagedApp> = emptyList(),
    val filteredApps: List<ManagedApp> = emptyList(),
    val searchQuery: String = "",
    val filterMode: AppFilterMode = AppFilterMode.ALL,
    val preferences: FirewallPreferencesState = FirewallPreferencesState(),
    val vpnRuntimeState: VpnRuntimeState = VpnRuntimeState(),
    val connectionDetails: ConnectionDetails = ConnectionDetails(),
    val isSelectionMode: Boolean = false,
    val selectedPackages: Set<String> = emptySet(),
    val inspectedAppPackage: String? = null,
    val isSettingsOpen: Boolean = false,
    val isConnectionInfoOpen: Boolean = false,
    val isDnsProtectionOpen: Boolean = false,
    val dnsProbeState: DnsProbeState = DnsProbeState(),
    val dnsPingAllState: DnsResolverPingAllState = DnsResolverPingAllState(),
    val dnsLeakTestState: DnsLeakTestState = DnsLeakTestState(),
    val dnsCheckState: DnsCheckState = DnsCheckState(),
    val isSpeedTestOpen: Boolean = false,
    val speedTestState: SpeedTestState = SpeedTestState(),
    val dataUsageState: DataUsageUiState = DataUsageUiState(),
    val websiteBlockerState: WebsiteBlockerUiState = WebsiteBlockerUiState(),
    val familyProtectionState: FamilyProtectionUiState = FamilyProtectionUiState(),
    val liveTelemetry: LiveNetworkTelemetry = LiveNetworkTelemetry(),
    val hotspotProxyState: HotspotProxyRuntimeState = HotspotProxyRuntimeState(),
    val wifiIdleStatus: WifiIdleStatus = WifiIdleStatus(),
    val vpnGuardState: VpnGuardUiState = VpnGuardUiState(),
    val appUpdateState: AppUpdateUiState = AppUpdateUiState(
        currentVersionName = BuildConfig.VERSION_NAME,
        currentVersionCode = BuildConfig.VERSION_CODE
    ),
    val isChangelogOpen: Boolean = false,
    val vpnDpiLogs: List<VpnDpiLogEntry> = emptyList(),
    val isVpnDpiLogsOpen: Boolean = false,
    val vpnDpiLogsInitialCategory: VpnDpiLogCategory = VpnDpiLogCategory.ALL,
    val nowMillis: Long = System.currentTimeMillis()
) {
    val effectiveNetworkType: ActiveNetworkType
        get() = if (vpnRuntimeState.isServiceRunning && vpnRuntimeState.activeNetworkType != ActiveNetworkType.NONE) {
            vpnRuntimeState.activeNetworkType
        } else {
            connectionDetails.activeNetworkType
        }

    val wifiBlockedCount: Int
        get() = allManagedApps.count { it.blockWifi }

    val dataBlockedCount: Int
        get() = allManagedApps.count { it.blockMobileData }

    val anyRestrictedCount: Int
        get() = allManagedApps.count { it.isAnyBlocked }

    val activeTimersCount: Int
        get() = allManagedApps.count { it.activeTimer != null }

    val inspectedApp: ManagedApp?
        get() = inspectedAppPackage?.let { pkg -> allManagedApps.find { it.packageName == pkg } }
}

class FirewallViewModel(application: Application) : AndroidViewModel(application) {


    private val appContext: Application get() = getApplication()

    private val database = NetGateDatabase.getInstance(application)
    private val preferences = FirewallPreferences(application)
    internal var familyPolicyRepository = FamilyPolicyRepository(database.familyPolicyDao())
    private val repository = FirewallRepository(
        context = application,
        ruleDao = database.appNetworkRuleDao(),
        trafficUsageDao = database.appTrafficUsageDao(),
        websiteRuleDao = database.websiteRuleDao(),
        appTimerDao = database.appTimerDao(),
        adFilterListDao = database.adFilterListDao(),
        connectionHistoryDao = database.connectionHistoryDao(),
        preferences = preferences
    )

    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())
    val clockMillisFlow: StateFlow<Long> = nowMillisFlow.asStateFlow()
    val liveTelemetryFlow: StateFlow<LiveNetworkTelemetry> = SystemNetworkMonitor.telemetryFlow
    val appPreferencesFlow: StateFlow<FirewallPreferencesState> = repository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FirewallPreferencesState()
    )
    val customAdRulesFlow: StateFlow<List<AdCustomRuleEntity>> = repository.adCustomRulesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    private val _customAdRuleOperation = MutableStateFlow<CustomAdRuleOperation?>(null)
    val customAdRuleOperation: StateFlow<CustomAdRuleOperation?> = _customAdRuleOperation.asStateFlow()
    fun clearCustomAdRuleOperation() { _customAdRuleOperation.value = null }
    private val familyPolicyStateFlow = MutableStateFlow(FamilyProtectionUiState())
    private val familyPolicySaveMutex = kotlinx.coroutines.sync.Mutex()
    val familyProtectionState: StateFlow<FamilyProtectionUiState> = familyPolicyStateFlow.asStateFlow()
    @Volatile
    private var activeFamilyProfileId: String = SmartProtectionProfile.BALANCED.name
    private var hasObservedFamilyProfile: Boolean = false
    private var previousFamilyProfileId: String? = null
    private var legacyCompatibilityApplied: Boolean = false
    val vpnServiceRunningFlow: StateFlow<Boolean> = NetGateVpnService.runtimeState
        .map { it.isServiceRunning }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    /**
     * Whether the UI can currently see live throughput. Starts true for the first frame and is
     * driven by the activity's lifecycle, so a backgrounded app stops sampling its own copy of the
     * numbers the speed-monitor service keeps fresh anyway.
     */
    private val liveTelemetryVisibleFlow = MutableStateFlow(true)

    private val currentDestinationFlow = MutableStateFlow(AppDestination.FIREWALL)
    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val isLoadingAppsFlow = MutableStateFlow(true)
    private val searchQueryFlow = MutableStateFlow("")
    private val filterModeFlow = MutableStateFlow(AppFilterMode.ALL)
    private val isSelectionModeFlow = MutableStateFlow(false)
    private val selectedPackagesFlow = MutableStateFlow<Set<String>>(emptySet())
    private val inspectedPackageFlow = MutableStateFlow<String?>(null)
    private val isSettingsOpenFlow = MutableStateFlow(false)
    private val isAppLockedFlow = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = isAppLockedFlow.asStateFlow()
    init {
        viewModelScope.launch(Dispatchers.IO) {
            val startupEnrollmentChanged =
                com.aistudio.netgate.security.BiometricEnrollmentChecker.hasEnrollmentChanged(application)
            com.aistudio.netgate.security.SecurityEventLog.init(application)
            val prefs = application.getSharedPreferences(
                "netgate_biometric",
                android.content.Context.MODE_PRIVATE
            )
            val wasAvailable = prefs.getBoolean("biometric_available", false)
            val nowAvailable =
                com.aistudio.netgate.security.BiometricLockController.isAvailable(application)
            if (wasAvailable != nowAvailable) {
                com.aistudio.netgate.security.SecurityEventLog.record(
                    "BIOMETRIC_AVAILABILITY_CHANGED",
                    "available=$nowAvailable"
                )
            }
            if (nowAvailable && startupEnrollmentChanged) {
                com.aistudio.netgate.security.SecurityEventLog.record(
                    "BIOMETRIC_ENROLLMENT_CHANGED",
                    "biometric enrollment changed"
                )
            }
            prefs.edit().putBoolean("biometric_available", nowAvailable).apply()
            if (com.aistudio.netgate.security.BiometricAreaSettings.isProtected(application, "app_lock")) {
                lockApp()
            }
        }
    }
    fun lockApp() { isAppLockedFlow.value = true }
    fun unlockApp() { isAppLockedFlow.value = false }
    private val isConnectionInfoOpenFlow = MutableStateFlow(false)
    private val isDnsProtectionOpenFlow = MutableStateFlow(false)
    private val dnsProbeStateFlow = MutableStateFlow(DnsProbeState())
    private val dnsPingAllStateFlow = MutableStateFlow(DnsResolverPingAllState())
    private var dnsPingAllJob: Job? = null
    private val dnsLeakTestStateFlow = MutableStateFlow(DnsLeakTestState())
    private val dnsCheckStateFlow = MutableStateFlow(DnsCheckState())
    private val isSpeedTestOpenFlow = MutableStateFlow(false)
    private val speedTestRunner = SpeedTestRunner()
    private val speedTestStateFlow = MutableStateFlow(SpeedTestState())
    private var speedTestJob: Job? = null
    private var publicWifiSafetyJob: Job? = null
    private val connectionDetailsFlow = MutableStateFlow(ConnectionDetails())

    private val dataUsageSubTabFlow = MutableStateFlow(DataUsageSubTab.OVERVIEW)
    private val hasUsageAccessFlow = MutableStateFlow(false)

    val appUsageToday: StateFlow<Map<String, AppUsageToday>> = combine(
        hasUsageAccessFlow,
        repository.appUsageTodayFlow()
    ) { hasAccess, usage ->
        FirewallRepository.gateUsage(hasAccess, usage)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap()
    )
    private val isSyncingUsageFlow = MutableStateFlow(false)
    private val usageTimeRangeFlow = MutableStateFlow(UsageTimeRange.LAST_7D)
    private val usageChartModeFlow = MutableStateFlow(UsageChartMode.TOTAL)
    private val usageFilterFlow = MutableStateFlow(UsageFilterCategory.ALL)
    private val usageErrorFlow = MutableStateFlow<String?>(null)
    private val siteFilterFlow = MutableStateFlow(SiteTrafficFilter.ALL)
    private val siteSearchQueryFlow = MutableStateFlow("")
    private val selectedCountryFilterFlow = MutableStateFlow<String?>(null)
    private val showLiveSitesFeedFlow = MutableStateFlow(true)
    private val securityAuditReportFlow = MutableStateFlow(DeviceSecurityAuditReport())
    private val wifiDiagnosticsStateFlow = MutableStateFlow(WifiDiagnosticsUiState())
    private val isSyncingAdListsFlow = MutableStateFlow(false)
    private val adFilterSyncErrorFlow = MutableStateFlow<String?>(null)

    private val vpnGuardSubTabFlow = MutableStateFlow(VpnGuardSubTab.PROFILES)
    private val selectedVpnGuardProfilePrefs by lazy {
        appContext.getSharedPreferences("netgate_vpn_guard", android.content.Context.MODE_PRIVATE)
    }
    private val selectedVpnGuardProfileIdFlow = MutableStateFlow<String?>(null)
    private val isGeneratingWarpFlow = MutableStateFlow(false)
    private val isFetchingRiseupFlow = MutableStateFlow(false)
    private val isFetchingProtonFlow = MutableStateFlow(false)
    private val isFetchingCommunityOvpnFlow = MutableStateFlow(false)
    private val warpErrorFlow = MutableStateFlow<String?>(null)
    private val riseupFetchErrorFlow = MutableStateFlow<String?>(null)
    private val protonFetchErrorFlow = MutableStateFlow<String?>(null)
    private val communityOvpnFetchErrorFlow = MutableStateFlow<String?>(null)
    private val vpnGateServersFlow = MutableStateFlow<List<VpnGateServer>>(emptyList())
    private val isLoadingVpnGateFlow = MutableStateFlow(false)
    private val vpnGateErrorFlow = MutableStateFlow<String?>(null)
    private val vpnGateLastFetchedAtFlow = MutableStateFlow(0L)
    private val vpnGateSearchQueryFlow = MutableStateFlow("")
    private val vpnGateSortModeFlow = MutableStateFlow(VpnGateSortMode.SCORE)
    private val riseupServersFlow = MutableStateFlow<List<RemoteVpnServer>>(emptyList())
    private val isLoadingRiseupFlow = MutableStateFlow(false)
    private val riseupErrorFlow = MutableStateFlow<String?>(null)
    private val riseupLastFetchedAtFlow = MutableStateFlow(0L)
    private val riseupSearchQueryFlow = MutableStateFlow("")
    private val publicOpenVpnServersFlow = MutableStateFlow<List<RemoteVpnServer>>(emptyList())
    private val isLoadingPublicOpenVpnFlow = MutableStateFlow(false)
    private val publicOpenVpnErrorFlow = MutableStateFlow<String?>(null)
    private val publicOpenVpnLastFetchedAtFlow = MutableStateFlow(0L)
    private val publicOpenVpnSearchQueryFlow = MutableStateFlow("")

    private val advancedPreferencesStore = AdvancedPreferences(application)
    private val updateController = com.aistudio.netgate.ui.update.AppUpdateController(
        appContext = appContext,
        scope = viewModelScope,
        sendSnackbar = { message -> _snackbarMessages.tryEmit(message) },
        readOtaManifestUrl = suspend { advancedPreferencesStore.snapshot().otaManifestUrl },
        readIncludeBeta = { preferences.preferencesFlow.first().includeBetaUpdates }
    )
        private val appUpdateStateFlow = updateController.state
    private val hotspotActionsController = com.aistudio.netgate.ui.hotspot.HotspotActionsController(
        appContext = appContext,
        scope = viewModelScope,
        advancedPreferencesStore = advancedPreferencesStore,
        readPreferences = { preferences },
        sendSnackbar = { message -> _snackbarMessages.tryEmit(message) }
    )

    val advancedPreferences: StateFlow<AdvancedPreferencesState> =
        advancedPreferencesStore.flow.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            AdvancedPreferencesState()
        )
    private val backupStateFlow = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = backupStateFlow

    private val isChangelogOpenFlow = MutableStateFlow(false)
    private val isVpnDpiLogsOpenFlow = MutableStateFlow(false)
    private val vpnDpiLogsInitialCategoryFlow = MutableStateFlow(VpnDpiLogCategory.ALL)
    private val vpnDpiLogMonitor = VpnDpiLogMonitor()

    private val _snackbarMessages = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 64)
    val snackbarMessages: Flow<String> = _snackbarMessages.asSharedFlow()

    private val notificationsRepoReady: Boolean = true
    val notifications: StateFlow<List<com.aistudio.netgate.data.model.AppNotification>> =
        NotificationCenter.notificationsFlow().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )
    val unreadNotificationCount: StateFlow<Int> =
        NotificationCenter.unreadCountFlow().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )
    val unreadCriticalNotificationCount: StateFlow<Int> =
        NotificationCenter.unreadCriticalCountFlow().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )
    private val isNotificationsOpenFlow = MutableStateFlow(false)
    val isNotificationsOpen: StateFlow<Boolean> = isNotificationsOpenFlow.asStateFlow()


    private val iconCache = LruCache<String, ImageBitmap>(120)

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshConnectionDetails()
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
            refreshConnectionDetails()
        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
            refreshConnectionDetails()
        override fun onLost(network: Network) = refreshConnectionDetails()
    }

    private val wifiStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshConnectionDetails()
        }
    }
    private var wifiReceiverRegistered = false

    /** Collapses bursts of connectivity callbacks into one background detection at a time. */
    private val connectionRefreshPending = java.util.concurrent.atomic.AtomicBoolean(false)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            NotificationCenter.install(appContext)
            registerNetworkMonitor()
            val savedProfileId = selectedVpnGuardProfilePrefs.getString("selected_profile_id", null)
            if (selectedVpnGuardProfileIdFlow.value == null && savedProfileId != null) {
                selectedVpnGuardProfileIdFlow.value = savedProfileId
            }
            selectedVpnGuardProfileIdFlow
                .drop(1)
                .collect { id ->
                    selectedVpnGuardProfilePrefs.edit().putString("selected_profile_id", id).apply()
                }
        }
        viewModelScope.launch {
            try {
                snackbarMessages.collect { message ->
                    runCatching { NotificationCenter.recordMessage(message, appContext) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not let notification bookkeeping destabilize snackbar delivery or tests.
            }
        }
        viewModelScope.launch {
            repository.ensureDefaultAdFilterListsSeeded()
            repository.purgeExpiredWebsiteRules()
            repository.warmAdBlockMatcherAsync()
        }
        refreshInstalledApps()
        observeActiveTimerTicker()
        observeFamilyProtection()
        observeTemporaryWebsiteRuleExpiry()
        initHotspotAndWifiObservers()
        viewModelScope.launch {
            val shouldCheckForUpdates = try {
                advancedPreferencesStore.snapshot().autoCheckUpdates
            } catch (error: IOException) {
                Log.e("FirewallViewModel", "Failed to read automatic update preference", error)
                return@launch
            }
            if (shouldCheckForUpdates) {
                checkForGitHubUpdates(userInitiated = false)
            }
        }
        vpnDpiLogMonitor.startObserving(
            scope = viewModelScope,
            vpnRuntimeFlow = NetGateVpnService.runtimeState,
            vpnGuardRuntimeFlow = VpnGuardManager.runtimeState,
            preferencesFlow = repository.preferencesFlow
        )
        seedStoredCrashReports()
        observeWidgetSync()
        viewModelScope.launch { migrateLegacyVpnGateProfiles().join() }
    }

    /**
     * Surfaces crashes captured by [com.aistudio.netgate.service.CrashLogRecorder] in the
     * diagnostics log sheet so they can be read and copied out for troubleshooting.
     */
    private fun seedStoredCrashReports() {
        // One seed per process: this runs on every ViewModel creation, and the log monitor caps its
        // buffer, so re-seeding re-added the same crash lines each time diagnostics were reopened.
        if (!crashSeeded.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            com.aistudio.netgate.service.CrashLogRecorder.reports(getApplication<android.app.Application>())
                .asReversed()
                .forEach { report ->
                    vpnDpiLogMonitor.record(
                        category = VpnDpiLogCategory.APP,
                        severity = com.aistudio.netgate.data.model.VpnDpiLogSeverity.ERROR,
                        title = "App crash: ${report.headline}",
                        detail = report.detail,
                        timestampMs = report.timestampMs,
                        mirrorToAppLog = false
                    )
                }
        }
    }

    private fun observeTemporaryWebsiteRuleExpiry() {
        viewModelScope.launch {
            repository.websiteRulesFlow.collectLatest { rules ->
                val tempRules = rules.filter { it.isEnabled && it.expiresAtMillis > 0L }
                if (tempRules.isEmpty()) return@collectLatest
                val nextExpiry = tempRules.minOf { it.expiresAtMillis }
                val waitMs = (nextExpiry - System.currentTimeMillis()).coerceAtLeast(200L)
                delay(waitMs)
                val removed = repository.purgeExpiredWebsiteRules(System.currentTimeMillis())
                if (removed > 0) {
                    _snackbarMessages.tryEmit("Temporary domain allow expired ($removed rule${if (removed == 1) "" else "s"})")
                }
            }
        }
    }

    @kotlin.OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeFamilyProtection() {
        viewModelScope.launch {
            repository.preferencesFlow
                .distinctUntilChanged { old, new ->
                    old.smartProtectionProfile == new.smartProtectionProfile
                }
                .onEach { prefs ->
                    previousFamilyProfileId = if (hasObservedFamilyProfile) activeFamilyProfileId else null
                    activeFamilyProfileId = prefs.smartProtectionProfile.name
                    hasObservedFamilyProfile = true
                }
                .flatMapLatest { prefs ->
                    val profile = prefs.smartProtectionProfile
                    familyPolicyRepository.observePolicy(profile.name)
                        .map { stored ->
                            val legacyActive = prefs.isSafeSearchEnabled ||
                                prefs.youtubeRestrictedMode != YouTubeRestrictedMode.OFF
                            val applyCompatibility = stored == null && !legacyCompatibilityApplied &&
                                (previousFamilyProfileId == null || previousFamilyProfileId == profile.name) &&
                                legacyActive
                            val overrides = if (applyCompatibility) {
                                legacyCompatibilityApplied = true
                                FamilyPolicyOverrides(
                                    safeSearchMode = if (prefs.isSafeSearchEnabled) SafeSearchMode.STRICT else null,
                                    youtubeRestrictionMode = if (prefs.youtubeRestrictedMode != YouTubeRestrictedMode.OFF) {
                                        prefs.youtubeRestrictedMode
                                    } else {
                                        null
                                    }
                                )
                            } else {
                                FamilyPolicyOverrides()
                            }
                            val resolved = FamilyPolicyResolver.resolveForProfile(profile.name, stored, overrides)
                            if (applyCompatibility && resolved.isSuccess) {
                                familyPolicyRepository.savePolicy(resolved.getOrThrow().effectivePolicy)
                                    .onSuccess {
                                        preferences.setSafeSearchEnabled(false)
                                        preferences.setYoutubeRestrictedMode(YouTubeRestrictedMode.OFF)
                                    }
                            }
                            profile.name to Result.success(stored to resolved)
                        }
                        .catch { error ->
                            if (error is CancellationException) throw error
                            emit(profile.name to Result.failure(error))
                        }
                }
                .collect { (profileId, result) ->
                    if (profileId != activeFamilyProfileId) return@collect
                    val current = familyPolicyStateFlow.value
                    result.onSuccess { pair ->
                        val (_, resolvedResult) = pair as Pair<FamilyProtectionPolicy?, Result<ResolvedFamilyPolicy>>
                        resolvedResult.onSuccess { resolved ->
                            val keepDraft = current.activeProfileId == profileId
                            familyPolicyStateFlow.value = current.copy(
                                activeProfileId = profileId,
                                resolvedPolicy = resolved,
                                draftPolicy = if (keepDraft) current.draftPolicy else null,
                                isLoading = false,
                                isSaving = false,
                                errorMessage = null
                            )
                        }
                        resolvedResult.onFailure { error ->
                            val fallback = FamilyPolicyResolver
                                .resolveForProfile(profileId, null)
                                .getOrNull()
                            familyPolicyStateFlow.value = FamilyProtectionUiState(
                                activeProfileId = profileId,
                                resolvedPolicy = fallback,
                                draftPolicy = null,
                                isLoading = false,
                                isSaving = false,
                                errorMessage = error.message ?: "Unable to resolve family policy"
                            )
                        }
                    }.onFailure { error ->
                        val fallback = FamilyPolicyResolver
                            .resolveForProfile(profileId, null)
                            .getOrNull()
                        familyPolicyStateFlow.value = FamilyProtectionUiState(
                            activeProfileId = profileId,
                            resolvedPolicy = fallback,
                            draftPolicy = null,
                            isLoading = false,
                            isSaving = false,
                            errorMessage = error.message ?: "Unable to load family policy"
                        )
                    }
                }
        }
    }

    private fun observeWidgetSync() {
        viewModelScope.launch {
            combine(
                repository.preferencesFlow.map { prefs ->
                    listOf(
                        prefs.isFirewallEnabled,
                        prefs.dpiBypassMode,
                        prefs.isAdBlockerEnabled,
                        prefs.hotspotProxyEnabled
                    )
                }.distinctUntilChanged(),
                NetGateVpnService.runtimeState.map { it.isServiceRunning }.distinctUntilChanged(),
                HotspotProxyManager.runtimeState.map { it.isProxyRunning }.distinctUntilChanged()
            ) { _, _, _ -> Unit }.collectLatest {
                NetGateWidgetProvider.requestUpdate(getApplication())
            }
        }
    }

    private fun initHotspotAndWifiObservers() {
        viewModelScope.launch(Dispatchers.IO) {
            HotspotProxyManager.refreshEnvironment(getApplication())
        }
        viewModelScope.launch {
            repository.preferencesFlow.collect { prefs ->
                HotspotProxyManager.updatePreferencesOnly(prefs)
            }
        }
    }

    /** Called from the activity's lifecycle; see [liveTelemetryVisibleFlow]. */
    fun setLiveTelemetryVisible(visible: Boolean) {
        liveTelemetryVisibleFlow.value = visible
        // Refreshes the clock once per foreground return, so countdown labels never render against a
        // timestamp from before the app was backgrounded.
        if (visible) nowMillisFlow.value = System.currentTimeMillis()
    }

    /**
     * Live throughput for the UI.
     *
     * It only samples while the UI is visible and the speed monitor is not already sampling — this
     * loop and the monitor service both ran at 1 Hz, so a foreground app paid two wakeups a second
     * for one number, and a backgrounded one kept paying them for a screen nobody was looking at.
     */
    private fun observeLiveNetworkTelemetry() {
        viewModelScope.launch(Dispatchers.Default) {
            combine(
                liveTelemetryVisibleFlow,
                SystemNetworkMonitor.serviceActiveFlow
            ) { visible, serviceActive -> visible && !serviceActive }
                .distinctUntilChanged()
                .collectLatest { shouldSample ->
                    if (!shouldSample) return@collectLatest
                    while (isActive) {
                        // UI telemetry sampling stays active; idle evaluation is owned by NetGateVpnService.
                        SystemNetworkMonitor.sampleNow(getApplication())
                        delay(1000L)
                    }
                }
        }
    }

    /**
     * Drives the countdown labels and the timer expiry for the whole screen.
     *
     * This used to be two independent 1 Hz loops — one for app timers, one for the global Wi-Fi timer —
     * that kept running while the app was in the background, and every tick published a new
     * [nowMillisFlow] value, which rebuilds the entire UI state (app list, filters, VPN snapshot) for a
     * screen nobody could see. Both loops are now one ticker that only wakes when there is work:
     *
     *  * UI visible → 1 s ticks so the countdown stays live (the pre-existing behavior).
     *  * UI hidden → sleeps straight to the nearest deadline, then processes the expiry.
     *  * No pending timer → no wakeups at all.
     *
     * The repository's expiry alarms stay the backstop if the process is killed, and every deadline is
     * recomputed from the focused flows, so scheduling or cancelling a timer restarts the wait at once.
     */
    private fun observeActiveTimerTicker() {
        viewModelScope.launch {
            runCatching { repository.processDueTimers() }
            combine(
                repository.appTimersFlow,
                repository.preferencesFlow
            ) { timers, prefs ->
                timers.map { it.expiresAtMillis } to prefs.globalWifiTimerExpiresAtMillis
            }.collectLatest { (timerExpiries, wifiExpiresAtMillis) ->
                val deadline = TimerCountdownScheduler.earliestDeadline(
                    timerExpiriesMillis = timerExpiries,
                    wifiExpiresAtMillis = wifiExpiresAtMillis
                ) ?: return@collectLatest

                while (isActive) {
                    val now = System.currentTimeMillis()
                    if (deadline <= now) {
                        runCatching { handleCountdownDeadline(now, wifiExpiresAtMillis) }
                        // Normally the expiry removes the timer row / clears the preference, which
                        // re-emits and cancels this block. One bounded retry covers a missed emission
                        // instead of falling back to the old 1 Hz poll.
                        delay(1_000L)
                        continue
                    }
                    val visible = liveTelemetryVisibleFlow.value
                    if (visible) nowMillisFlow.value = now
                    delay(TimerCountdownScheduler.wakeDelayMs(now, deadline, visible))
                }
            }
        }
    }

    private suspend fun handleCountdownDeadline(now: Long, wifiExpiresAtMillis: Long) {
        nowMillisFlow.value = now
        val expired = runCatching { repository.processDueTimers(now) }.getOrDefault(emptyList())
        if (expired.isNotEmpty()) {
            val count = expired.size
            _snackbarMessages.tryEmit(
                "Timer ended — auto-disabled network for $count app${if (count == 1) "" else "s"}"
            )
        }
        if (wifiExpiresAtMillis in 1..now) {
            val triggered = WifiAutomationManager.processDueWifiTimer(getApplication(), now)
            if (triggered) {
                _snackbarMessages.tryEmit("Wi-Fi Timer expired — Wi-Fi traffic locked")
            }
        }
    }

    private fun registerNetworkMonitor() {
        val cm = connectivityManager
        if (cm != null) {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            runCatching {
                cm.registerNetworkCallback(request, networkCallback)
            }
        }
        runCatching {
            val filter = IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION)
            getApplication<Application>().registerReceiver(wifiStateReceiver, filter)
            wifiReceiverRegistered = true
        }
    }

    override fun onCleared() {
        dnsPingAllJob?.cancel()
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
        if (wifiReceiverRegistered) {
            runCatching {
                getApplication<Application>().unregisterReceiver(wifiStateReceiver)
            }
            wifiReceiverRegistered = false
        }
        super.onCleared()
    }

    private val computedAppsFlow = combine(
        installedAppsFlow,
        repository.rulesFlow,
        repository.appTimersFlow,
        repository.preferencesFlow.map { it.showOfflineApps to it.showSystemApps }.distinctUntilChanged(),
        combine(searchQueryFlow, filterModeFlow) { query, filter -> query to filter }
    ) { installed, rules, timers, (showOffline, showSystem), (query, filter) ->
        val ruleMap = rules.associateBy { it.packageName }
        val timerMap = timers.associateBy { it.packageName }

        val visibleInstalled = installed.filter { app ->
            val passInternet = showOffline || app.hasInternetPermission
            val passSystem = showSystem || !app.isSystemApp
            passInternet && passSystem
        }

        val managedApps = visibleInstalled.map { app ->
            val rule = ruleMap[app.packageName]
            ManagedApp(
                packageName = app.packageName,
                appName = app.appName,
                isSystemApp = app.isSystemApp,
                hasInternetPermission = app.hasInternetPermission,
                blockWifi = rule?.blockWifi ?: false,
                blockMobileData = rule?.blockMobileData ?: false,
                activeTimer = timerMap[app.packageName]
            )
        }

        val queryTrimmed = query.trim().lowercase()
        val filtered = managedApps.filter { app ->
            val matchesQuery = queryTrimmed.isEmpty() ||
                app.appName.lowercase().contains(queryTrimmed) ||
                app.packageName.lowercase().contains(queryTrimmed)

            val matchesFilter = when (filter) {
                AppFilterMode.ALL -> true
                AppFilterMode.BLOCKED -> app.isAnyBlocked
                AppFilterMode.WIFI_BLOCKED -> app.blockWifi
                AppFilterMode.DATA_BLOCKED -> app.blockMobileData
                AppFilterMode.ALLOWED -> !app.isAnyBlocked
                AppFilterMode.TIMERS -> app.activeTimer != null
            }
            matchesQuery && matchesFilter
        }
        managedApps to filtered
    }.flowOn(Dispatchers.Default)

    private val baseDataFlow = combine(
        computedAppsFlow,
        isLoadingAppsFlow,
        repository.preferencesFlow,
        NetGateVpnService.runtimeState
    ) { (managedApps, filteredApps), loading, prefs, vpnState ->
        BaseSnapshot(managedApps, filteredApps, loading, prefs, vpnState)
    }

    private val uiInteractionFlow = combine(
        searchQueryFlow,
        filterModeFlow,
        isSelectionModeFlow,
        selectedPackagesFlow,
        inspectedPackageFlow
    ) { query, filter, selectionMode, selected, inspected ->
        InteractionSnapshot(query, filter, selectionMode, selected, inspected)
    }

    private val dnsUiFlow = combine(
        isDnsProtectionOpenFlow,
        dnsProbeStateFlow,
        dnsPingAllStateFlow,
        dnsLeakTestStateFlow,
        dnsCheckStateFlow
    ) { dnsOpen, dnsProbe, dnsPingAll, dnsLeak, dnsCheck ->
        DnsUiSnapshot(dnsOpen, dnsProbe, dnsPingAll, dnsLeak, dnsCheck)
    }

    private val diagnosticsOverlayFlow = combine(
        appUpdateStateFlow,
        isChangelogOpenFlow,
        vpnDpiLogMonitor.logs,
        isVpnDpiLogsOpenFlow,
        vpnDpiLogsInitialCategoryFlow
    ) { appUpdate, changelogOpen, logs, logsOpen, logsCategory ->
        DiagnosticsOverlaySnapshot(
            appUpdateState = appUpdate,
            isChangelogOpen = changelogOpen,
            vpnDpiLogs = logs,
            isVpnDpiLogsOpen = logsOpen,
            vpnDpiLogsInitialCategory = logsCategory
        )
    }

    private val sheetsFlow = combine(
        combine(isSettingsOpenFlow, isConnectionInfoOpenFlow) { s, c -> s to c },
        isSpeedTestOpenFlow,
        speedTestStateFlow,
        dnsUiFlow,
        diagnosticsOverlayFlow
    ) { (settingsOpen, connInfoOpen), speedTestOpen, speedTest, dnsUi, diag ->
        SheetsSnapshot(
            settingsOpen = settingsOpen,
            connInfoOpen = connInfoOpen,
            dnsOpen = dnsUi.dnsOpen,
            dnsProbeState = dnsUi.dnsProbeState,
            dnsPingAllState = dnsUi.dnsPingAllState,
            dnsLeakTestState = dnsUi.dnsLeakTestState,
            dnsCheckState = dnsUi.dnsCheckState,
            speedTestOpen = speedTestOpen,
            speedTestState = speedTest,
            diagnostics = diag
        )
    }

    private val usageControlsFlow = combine(
        hasUsageAccessFlow,
        isSyncingUsageFlow,
        usageTimeRangeFlow,
        usageChartModeFlow,
        usageFilterFlow
    ) { hasAccess, syncing, range, chartMode, filterCat ->
        UsageControlsSnapshot(hasAccess, syncing, range, chartMode, filterCat)
    }

    private val usageStatsRepoFlow = combine(
        repository.trafficSummaryFlow,
        repository.trafficUsageWithRulesFlow,
        repository.dailyTrafficHistoryFlow,
        repository.historicalTotalsFlow
    ) { summary, rawRows, dailyHistory, historicalTotals ->
        UsageRepoSnapshot(summary, rawRows, dailyHistory, historicalTotals)
    }

    private val siteControlsFlow = combine(
        dataUsageSubTabFlow,
        siteFilterFlow,
        siteSearchQueryFlow,
        selectedCountryFilterFlow,
        showLiveSitesFeedFlow
    ) { subTab, siteFilter, siteQuery, countryFilter, showLive ->
        SiteControlsSnapshot(subTab, siteFilter, siteQuery, countryFilter, showLive)
    }

    private val siteMonitorFlow = combine(
        ConnectionMonitorHub.liveConnectionsFlow,
        repository.connectionHistoryFlow,
        siteControlsFlow,
        securityAuditReportFlow,
        wifiDiagnosticsStateFlow
    ) { live, history, controls, auditReport, wifiDiagnostics ->
        SiteMonitorSnapshot(live, history, controls, auditReport, wifiDiagnostics)
    }

    private val usageStateFlow = combine(
        usageControlsFlow,
        usageStatsRepoFlow,
        installedAppsFlow,
        usageErrorFlow,
        siteMonitorFlow
    ) { controls, repoStats, installedApps, errMsg, siteMonitor ->
        val appMetaMap = installedApps.associateBy { it.packageName }
        val allItems = repoStats.rawRows.map { row ->
            val meta = appMetaMap[row.packageName]
            AppUsageBreakdownItem(
                packageName = row.packageName,
                appName = meta?.appName ?: row.packageName,
                isSystemApp = meta?.isSystemApp ?: false,
                wifiBytes = row.wifiBytes,
                mobileBytes = row.mobileBytes,
                wifiRxBytes = row.wifiRxBytes,
                wifiTxBytes = row.wifiTxBytes,
                mobileRxBytes = row.mobileRxBytes,
                mobileTxBytes = row.mobileTxBytes,
                blockWifi = row.blockWifi,
                blockMobileData = row.blockMobileData
            )
        }
        val filteredItems = when (controls.filterCategory) {
            UsageFilterCategory.ALL -> allItems
            UsageFilterCategory.BLOCKED -> allItems.filter { it.isBlocked }
            UsageFilterCategory.ALLOWED -> allItems.filter { !it.isBlocked }
        }

        val siteCtrls = siteMonitor.controls
        val activeSource = if (siteCtrls.showLive) siteMonitor.live else siteMonitor.history
        val countrySummaries = activeSource
            .groupBy { it.countryCode }
            .map { (code, list) ->
                val first = list.first()
                CountryTrafficSummary(
                    countryCode = code,
                    countryName = first.countryName.ifBlank { code },
                    regionSample = list.firstOrNull { it.regionName.isNotBlank() }?.regionName.orEmpty(),
                    bytesSent = list.sumOf { it.bytesSent },
                    bytesReceived = list.sumOf { it.bytesReceived },
                    sitesCount = list.distinctBy { it.domain }.size,
                    hitsCount = list.sumOf { it.hitCount },
                    suspiciousCount = list.count {
                        it.riskLevel == ConnectionRiskLevel.SUSPICIOUS ||
                            it.riskLevel == ConnectionRiskLevel.CRITICAL
                    }
                )
            }
            .sortedWith(
                compareByDescending<CountryTrafficSummary> { it.totalBytes }
                    .thenByDescending { it.hitsCount }
            )

        val q = siteCtrls.siteQuery.trim().lowercase()
        val filteredSites = activeSource.filter { item ->
            val matchesCountry = siteCtrls.countryFilter == null || item.countryCode == siteCtrls.countryFilter
            val matchesFilter = when (siteCtrls.siteFilter) {
                SiteTrafficFilter.ALL -> true
                SiteTrafficFilter.SENDING -> item.bytesSent > 0L
                SiteTrafficFilter.RECEIVING -> item.bytesReceived > 0L
                SiteTrafficFilter.BLOCKED -> item.actionStatus == "BLOCKED"
                SiteTrafficFilter.FLAGGED -> item.riskLevel == ConnectionRiskLevel.SUSPICIOUS ||
                    item.riskLevel == ConnectionRiskLevel.CRITICAL
            }
            val matchesQuery = q.isEmpty() ||
                item.domain.lowercase().contains(q) ||
                item.remoteIp.lowercase().contains(q) ||
                item.countryName.lowercase().contains(q) ||
                item.regionName.lowercase().contains(q) ||
                item.appName.lowercase().contains(q) ||
                item.ispOrOrg.lowercase().contains(q)
            matchesCountry && matchesFilter && matchesQuery
        }

        DataUsageUiState(
            selectedSubTab = siteCtrls.subTab,
            hasUsageAccess = controls.hasAccess,
            isSyncing = controls.syncing,
            timeRange = controls.timeRange,
            chartMode = controls.chartMode,
            filterCategory = controls.filterCategory,
            summary = repoStats.summary,
            appItems = filteredItems,
            dailyHistory = repoStats.dailyHistory,
            historicalTotals = repoStats.historicalTotals,
            errorMessage = errMsg,
            liveConnections = siteMonitor.live,
            historicalConnections = siteMonitor.history,
            displayedConnections = filteredSites,
            countrySummaries = countrySummaries,
            siteFilter = siteCtrls.siteFilter,
            siteSearchQuery = siteCtrls.siteQuery,
            selectedCountryFilter = siteCtrls.countryFilter,
            showLiveSitesFeed = siteCtrls.showLive,
            securityAuditReport = siteMonitor.auditReport,
            wifiDiagnostics = siteMonitor.wifiDiagnostics
        )
    }

    private val websiteAndAdRepoFlow = combine(
        repository.websiteRulesFlow,
        repository.adFilterListsFlow,
        isSyncingAdListsFlow,
        AdBlockAnalyticsHub.uiSummaryFlow,
        AdBlockFilterEngine.perfStatsFlow
    ) { websiteRules, adLists, isSyncingAds, analytics, perfStats ->
        WebAndAdSnapshot(websiteRules, adLists, isSyncingAds, analytics, perfStats)
    }

    private val hotspotAndIdleFlow = combine(
        HotspotProxyManager.runtimeState,
        WifiAutomationManager.idleStatus
    ) { hotspot, idle ->
        hotspot to idle
    }

    private val vpnGateControlFlow = combine(
        vpnGateServersFlow,
        isLoadingVpnGateFlow,
        vpnGateErrorFlow,
        vpnGateLastFetchedAtFlow,
        combine(vpnGateSearchQueryFlow, vpnGateSortModeFlow) { q, s -> q to s }
    ) { servers, loading, err, fetchedAt, (query, sort) ->
        VpnGateSnapshot(servers, loading, err, fetchedAt, query, sort)
    }

    private val riseupControlFlow = combine(
        riseupServersFlow,
        isLoadingRiseupFlow,
        riseupErrorFlow,
        riseupLastFetchedAtFlow,
        riseupSearchQueryFlow
    ) { servers, loading, err, fetchedAt, query ->
        RemoteServerListSnapshot(servers, loading, err, fetchedAt, query)
    }

    private val publicOpenVpnControlFlow = combine(
        publicOpenVpnServersFlow,
        isLoadingPublicOpenVpnFlow,
        publicOpenVpnErrorFlow,
        publicOpenVpnLastFetchedAtFlow,
        publicOpenVpnSearchQueryFlow
    ) { servers, loading, err, fetchedAt, query ->
        RemoteServerListSnapshot(servers, loading, err, fetchedAt, query)
    }

    private val vpnGuardRemoteFeedsFlow = combine(
        vpnGateControlFlow,
        riseupControlFlow,
        publicOpenVpnControlFlow,
        VpnGuardManager.runtimeState
    ) { gate, riseup, publicOvpn, runtime ->
        VpnGuardRemoteFeedsSnapshot(gate, riseup, publicOvpn, runtime)
    }

    private val providerFetchFlagsFlow = combine(
        combine(
            isGeneratingWarpFlow,
            isFetchingRiseupFlow,
            isFetchingProtonFlow,
            isFetchingCommunityOvpnFlow
        ) { warp, riseup, proton, community ->
            ProviderFetchFlags(warp, riseup, proton, community)
        },
        combine(
            warpErrorFlow,
            riseupFetchErrorFlow,
            protonFetchErrorFlow,
            communityOvpnFetchErrorFlow
        ) { warp, riseup, proton, community ->
            listOf(warp, riseup, proton, community)
        }
    ) { flags, errors ->
        flags.copy(
            warpError = errors[0],
            riseupFetchError = errors[1],
            protonFetchError = errors[2],
            communityOvpnFetchError = errors[3]
        )
    }

    private val vpnGuardUiFlow = combine(
        vpnGuardSubTabFlow,
        repository.vpnGuardProfilesFlow,
        selectedVpnGuardProfileIdFlow,
        providerFetchFlagsFlow,
        vpnGuardRemoteFeedsFlow
    ) { subTab, profiles, selectedId, fetchFlags, feeds ->
        val gate = feeds.vpnGate
        val riseup = feeds.riseup
        val publicOvpn = feeds.publicOpenVpn
        val runtime = feeds.runtime

        val resolvedSelectedId = selectedId?.takeIf { id -> profiles.any { it.id == id } }
            ?: profiles.firstOrNull()?.id

        val q = gate.searchQuery.trim().lowercase()
        val filteredServers = gate.servers
            .filter { server ->
                q.isEmpty() ||
                    server.countryLong.lowercase().contains(q) ||
                    server.countryShort.lowercase().contains(q) ||
                    server.hostName.lowercase().contains(q) ||
                    server.ip.lowercase().contains(q) ||
                    server.operatorName.lowercase().contains(q)
            }
            .let { list ->
                when (gate.sortMode) {
                    VpnGateSortMode.SCORE -> list.sortedByDescending { it.score }
                    VpnGateSortMode.SPEED -> list.sortedByDescending { it.speedBps }
                    VpnGateSortMode.PING -> list.sortedBy { if (it.pingMs <= 0) Int.MAX_VALUE else it.pingMs }
                    VpnGateSortMode.SESSIONS -> list.sortedBy { it.numVpnSessions }
                }
            }

        val riseupQuery = riseup.searchQuery.trim().lowercase()
        val filteredRiseup = filterRemoteServers(riseup.servers, riseupQuery)

        val publicQuery = publicOvpn.searchQuery.trim().lowercase()
        val filteredPublicOpenVpn = filterRemoteServers(publicOvpn.servers, publicQuery)

        VpnGuardUiState(
            selectedSubTab = subTab,
            profiles = profiles,
            selectedProfileId = resolvedSelectedId,
            isGeneratingWarp = fetchFlags.isGeneratingWarp,
            isFetchingRiseup = fetchFlags.isFetchingRiseup,
            isFetchingProton = fetchFlags.isFetchingProton,
            isFetchingCommunityOvpn = fetchFlags.isFetchingCommunityOvpn,
            warpError = fetchFlags.warpError,
            riseupFetchError = fetchFlags.riseupFetchError,
            protonFetchError = fetchFlags.protonFetchError,
            communityOvpnFetchError = fetchFlags.communityOvpnFetchError,
            vpnGateServers = filteredServers,
            isLoadingVpnGate = gate.isLoading,
            vpnGateError = gate.errorMessage,
            vpnGateLastFetchedAt = gate.lastFetchedAt,
            vpnGateSearchQuery = gate.searchQuery,
            vpnGateSortMode = gate.sortMode,
            riseupServers = filteredRiseup,
            isLoadingRiseup = riseup.isLoading,
            riseupError = riseup.errorMessage,
            riseupLastFetchedAt = riseup.lastFetchedAt,
            riseupSearchQuery = riseup.searchQuery,
            publicOpenVpnServers = filteredPublicOpenVpn,
            isLoadingPublicOpenVpn = publicOvpn.isLoading,
            publicOpenVpnError = publicOvpn.errorMessage,
            publicOpenVpnLastFetchedAt = publicOvpn.lastFetchedAt,
            publicOpenVpnSearchQuery = publicOvpn.searchQuery,
            runtimeState = runtime
        )
    }

    val uiState: StateFlow<FirewallUiState> = combine(
        baseDataFlow,
        uiInteractionFlow,
        connectionDetailsFlow,
        sheetsFlow,
        combine(
            currentDestinationFlow,
            usageStateFlow,
            websiteAndAdRepoFlow,
            combine(familyPolicyStateFlow, hotspotAndIdleFlow, vpnGuardUiFlow) { family, hi, vg ->
                Triple(family, hi, vg)
            }
        ) { dest, usage, webAndAd, (familyPolicy, hi, vpnGuard) ->
            TailSnapshot(
                destination = dest,
                dataUsage = usage,
                webAndAd = webAndAd,
                hotspotProxyState = hi.first,
                wifiIdleStatus = hi.second,
                vpnGuardState = vpnGuard,
                familyProtectionState = familyPolicy
            )
        }
    ) { base, interaction, connDetails, sheets, tail ->
        val destination = tail.destination
        val dataUsage = tail.dataUsage
        val webAndAd = tail.webAndAd
        val websiteRules = webAndAd.websiteRules
        val adLists = webAndAd.adLists
        val isSyncingAds = webAndAd.isSyncingAds
        val analytics = webAndAd.analytics
        val perfStats = webAndAd.perfStats
        val hotspotState = tail.hotspotProxyState
        val idleStatus = tail.wifiIdleStatus
        val vpnGuardState = tail.vpnGuardState
        val managedApps = base.managedApps
        val filtered = base.filteredApps

        val loadedDomainsCount = if (base.vpnState.loadedAdDomainsCount > 0) {
            base.vpnState.loadedAdDomainsCount
        } else if (perfStats.totalDomains > AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size) {
            perfStats.totalDomains
        } else {
            AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size +
                adLists.filter { it.isEnabled }.sumOf { it.domainCount }
        }

        val websiteState = WebsiteBlockerUiState(
            filterMode = base.prefs.websiteFilterMode,
            isAdBlockerEnabled = base.prefs.isAdBlockerEnabled,
            isEssentialPassthroughEnabled = base.prefs.isEssentialPassthroughEnabled,
            useDohUpstream = base.prefs.useDohUpstream,
            selectedUpstreamDns = base.prefs.selectedUpstreamDns,
            isHttpsProxyEnabled = base.prefs.isHttpsProxyEnabled,
            isHttpsProxyActive = base.vpnState.isHttpsProxyActive,
            httpsProxyPort = base.prefs.httpsProxyPort,
            isProxyStripTrackingParams = base.prefs.isProxyStripTrackingParams,
            blockedProxyRequestsCount = base.vpnState.blockedProxyRequestsCount,
            allowedProxyRequestsCount = base.vpnState.allowedProxyRequestsCount,
            adFilterLists = adLists,
            loadedAdDomainsCount = loadedDomainsCount,
            isSyncingAdLists = isSyncingAds,
            adFilterSyncError = adFilterSyncErrorFlow.value,
            blockedAdsCount = base.vpnState.blockedAdsCount,
            lifetimeAdsBlockedCount = base.prefs.lifetimeAdsBlockedCount,
            dnsQueryLogs = base.vpnState.recentDnsLogs,
            blocklistRules = websiteRules.filter { !it.isWhitelist },
            whitelistRules = websiteRules.filter { it.isWhitelist },
            bypassPackages = base.prefs.websiteBypassPackages,
            blockedDnsCount = base.vpnState.blockedDnsQueriesCount,
            allowedDnsCount = base.vpnState.allowedDnsQueriesCount,
            recentBlockedDomains = base.vpnState.recentBlockedDomains,
            isSafeSearchEnabled = base.prefs.isSafeSearchEnabled,
            youtubeRestrictedMode = base.prefs.youtubeRestrictedMode,
            isYoutubeAdBlockEnabled = base.prefs.isYoutubeAdBlockEnabled,
            sniProxyPreset = base.prefs.sniProxyPreset,
            customSniProxyHost = base.prefs.customSniProxyHost,
            customSniProxyPort = base.prefs.customSniProxyPort,
            safeRewriteCount = base.vpnState.safeRewriteCount,
            dpiBypassMode = base.prefs.dpiBypassMode,
            dpiFragmentChunkSize = base.prefs.dpiFragmentChunkSize,
            dpiIdleKeepAliveEnabled = base.prefs.dpiIdleKeepAliveEnabled,
            blockQuicForDpiBypass = base.prefs.blockQuicForDpiBypass,
            antiDnsPoisonEnabled = base.prefs.antiDnsPoisonEnabled,
            dnsTransportMode = base.prefs.dnsTransportMode,
            dpiBypassedConnectionsCount = base.vpnState.dpiBypassedConnectionsCount,
            dpiAutopilotLearnedCount = base.vpnState.dpiAutopilotLearnedCount,
            antiDnsPoisonBlockedCount = base.vpnState.antiDnsPoisonBlockedCount,
            quicStrippedCount = base.vpnState.quicStrippedCount,
            dpiWaveChartData = DpiWaveChartMapper.map(DpiWaveModel.fromSnapshot(DpiTelemetry.snapshot())),
            smartProtectionProfile = base.prefs.smartProtectionProfile,
            analytics = analytics,
            duplicatesRemovedCount = perfStats.duplicatesRemovedCount,
            compressedCacheBytes = perfStats.compressedCacheBytes,
            avgLookupLatencyMicros = perfStats.avgLookupLatencyMicros,
            skippedFilterListCount = perfStats.truncatedListCount
        )

        val effectiveDnsCheck = if (sheets.dnsCheckState.checkedAtMs == 0L && !sheets.dnsCheckState.isChecking) {
            DnsConnectionChecker.buildInstantSnapshot(
                prefs = base.prefs,
                vpnState = base.vpnState,
                connectionDetails = connDetails
            )
        } else {
            sheets.dnsCheckState
        }

        FirewallUiState(
            currentDestination = destination,
            isLoading = base.loading,
            allManagedApps = managedApps,
            filteredApps = filtered,
            searchQuery = interaction.query,
            filterMode = interaction.filter,
            preferences = base.prefs,
            vpnRuntimeState = base.vpnState,
            connectionDetails = connDetails,
            isSelectionMode = interaction.selectionMode,
            selectedPackages = interaction.selected,
            inspectedAppPackage = interaction.inspected,
            isSettingsOpen = sheets.settingsOpen,
            isConnectionInfoOpen = sheets.connInfoOpen,
            isDnsProtectionOpen = sheets.dnsOpen,
            dnsProbeState = sheets.dnsProbeState,
            dnsPingAllState = sheets.dnsPingAllState,
            dnsLeakTestState = sheets.dnsLeakTestState,
            dnsCheckState = effectiveDnsCheck,
            isSpeedTestOpen = sheets.speedTestOpen,
            speedTestState = sheets.speedTestState,
            dataUsageState = dataUsage,
            websiteBlockerState = websiteState,
            familyProtectionState = tail.familyProtectionState,
            hotspotProxyState = hotspotState,
            wifiIdleStatus = idleStatus,
            vpnGuardState = vpnGuardState,
            appUpdateState = sheets.diagnostics.appUpdateState,
            isChangelogOpen = sheets.diagnostics.isChangelogOpen,
            vpnDpiLogs = sheets.diagnostics.vpnDpiLogs,
            isVpnDpiLogsOpen = sheets.diagnostics.isVpnDpiLogsOpen,
            vpnDpiLogsInitialCategory = sheets.diagnostics.vpnDpiLogsInitialCategory
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FirewallUiState()
    )

    init {
        observeLiveNetworkTelemetry()
        viewModelScope.launch {
            val enabled = repository.preferences.preferencesFlow.first().selfTestScheduleEnabled
            if (enabled) {
                com.aistudio.netgate.selftest.SelfTestScheduler.enable(getApplication())
            } else {
                com.aistudio.netgate.selftest.SelfTestScheduler.disable(getApplication())
            }
        }
    }

    fun refreshConnectionDetails() {
        if (!connectionRefreshPending.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                connectionDetailsFlow.value = repository.detectConnectionDetails()
            } finally {
                connectionRefreshPending.set(false)
            }
        }
    }

    fun runPublicWifiSafetyCheck() {
        publicWifiSafetyJob?.cancel()
        publicWifiSafetyJob = viewModelScope.launch(Dispatchers.IO) {
            val details = connectionDetailsFlow.value
            runCatching {
                repository.analyzePublicWifiSafety(
                    securityType = details.wifiSecurityLabel,
                    openNetwork = details.wifiSecurityLabel == "Open",
                    captivePortal = details.wifiCaptivePortal
                )
            }
            refreshConnectionDetails()
        }
    }

    fun checkPublicWifiSafety() = runPublicWifiSafetyCheck()
    fun analyzePublicWifiSafety() = runPublicWifiSafetyCheck()
    fun runPublicWifiSafetyAnalysis() = runPublicWifiSafetyCheck()

    fun refreshInstalledApps() {
        viewModelScope.launch {
            isLoadingAppsFlow.value = true
            val apps = repository.getInstalledApps()
            installedAppsFlow.value = apps
            isLoadingAppsFlow.value = false
            refreshConnectionDetails()
            val hasUsage = withContext(Dispatchers.IO) {
                repository.hasUsageStatsPermission()
            }
            if (hasUsage) {
                hasUsageAccessFlow.value = true
                syncDataUsageInternal(apps)
            }
        }
    }

    fun selectDestination(destination: AppDestination) {
        if (currentDestinationFlow.value == AppDestination.DNS && destination != AppDestination.DNS) {
            cancelDnsPingAll()
        }
        currentDestinationFlow.value = destination
        if (destination != AppDestination.FIREWALL && isSelectionModeFlow.value) {
            exitSelectionMode()
        }
        when (destination) {
            AppDestination.DATA_USAGE -> {
                refreshDataUsage()
                if (dataUsageSubTabFlow.value == DataUsageSubTab.SECURITY_AUDIT &&
                    securityAuditReportFlow.value.lastScannedAt == 0L
                ) {
                    runDeviceSecurityAudit()
                } else if (dataUsageSubTabFlow.value == DataUsageSubTab.SPEED_TEST) {
                    refreshConnectionDetails()
                } else if (dataUsageSubTabFlow.value == DataUsageSubTab.WIFI) {
                    refreshWifiDiagnostics()
                }
            }
            AppDestination.DNS -> {
                refreshConnectionDetails()
                if (dnsCheckStateFlow.value.checkedAtMs == 0L) {
                    runDnsCheck()
                }
            }
            AppDestination.VPN_GUARD -> {
                when (vpnGuardSubTabFlow.value) {
                    VpnGuardSubTab.VPNGATE ->
                        if (vpnGateServersFlow.value.isEmpty()) refreshVpnGateServers()
                    VpnGuardSubTab.RISEUP ->
                        if (riseupServersFlow.value.isEmpty()) refreshRiseupServers()
                    VpnGuardSubTab.PUBLIC_OPENVPN ->
                        if (publicOpenVpnServersFlow.value.isEmpty()) refreshPublicOpenVpnServers()
                    else -> Unit
                }
            }
            else -> Unit
        }
    }

    fun selectDataUsageSubTab(tab: DataUsageSubTab) {
        dataUsageSubTabFlow.value = tab
        if (tab == DataUsageSubTab.SECURITY_AUDIT && securityAuditReportFlow.value.lastScannedAt == 0L) {
            runDeviceSecurityAudit()
        }
        if (tab == DataUsageSubTab.SPEED_TEST) {
            refreshConnectionDetails()
        }
        if (tab == DataUsageSubTab.WIFI) {
            refreshWifiDiagnostics()
        }
    }

    private val wifiDiagnosticsRefreshMutex = kotlinx.coroutines.sync.Mutex()

    fun refreshWifiDiagnostics() {
        viewModelScope.launch {
            wifiDiagnosticsRefreshMutex.withLock {
                wifiDiagnosticsStateFlow.value = wifiDiagnosticsStateFlow.value.copy(isRefreshing = true)
                try {
                    val observed = try {
                        preferences.observedWifiFlow.first()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList()
                    }

                    val diagnostics = try {
                        repository.inspectWifiDiagnostics(observed)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }

                    val details = try {
                        repository.detectConnectionDetails()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }

                    if (diagnostics != null && details != null) {
                        wifiDiagnosticsStateFlow.value = diagnostics
                        connectionDetailsFlow.value = details
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Preserve the last valid diagnostics and connection details.
                } finally {
                    wifiDiagnosticsStateFlow.value = wifiDiagnosticsStateFlow.value.copy(isRefreshing = false)
                }
            }
        }
    }

    fun clearObservedWifiHistory() {
        viewModelScope.launch {
            preferences.clearObservedWifi()
            refreshWifiDiagnostics()
            _snackbarMessages.tryEmit("Cleared observed device Wi-Fi history")
        }
    }

    fun setSiteTrafficFilter(filter: SiteTrafficFilter) {
        siteFilterFlow.value = filter
    }

    fun setSiteSearchQuery(query: String) {
        siteSearchQueryFlow.value = query
    }

    fun toggleCountryFilter(countryCode: String) {
        selectedCountryFilterFlow.value = if (selectedCountryFilterFlow.value == countryCode) {
            null
        } else {
            countryCode
        }
    }

    fun setShowLiveSitesFeed(showLive: Boolean) {
        showLiveSitesFeedFlow.value = showLive
    }

    fun clearConnectionHistory() {
        viewModelScope.launch {
            repository.clearConnectionHistory()
            _snackbarMessages.tryEmit("Cleared site & region connection history")
        }
    }

    fun runDeviceSecurityAudit() {
        if (securityAuditReportFlow.value.isScanning) return
        viewModelScope.launch {
            securityAuditReportFlow.value = securityAuditReportFlow.value.copy(isScanning = true)
            val recent = (ConnectionMonitorHub.liveConnectionsFlow.value + uiState.value.dataUsageState.historicalConnections)
                .distinctBy { "${it.domain}|${it.remoteIp}|${it.actionStatus}" }
            val report = repository.runDeviceSecurityAudit(recent)
            securityAuditReportFlow.value = report
        }
    }

    fun openFlaggedSitesFromAudit() {
        val current = uiState.value.dataUsageState
        val liveHasFlagged = current.liveConnections.any {
            it.riskLevel == ConnectionRiskLevel.SUSPICIOUS || it.riskLevel == ConnectionRiskLevel.CRITICAL
        }
        showLiveSitesFeedFlow.value = liveHasFlagged || current.historicalConnections.isEmpty()
        siteFilterFlow.value = SiteTrafficFilter.FLAGGED
        selectedCountryFilterFlow.value = null
        dataUsageSubTabFlow.value = DataUsageSubTab.SITES_REGIONS
    }

    fun quickBlockSiteFromMonitor(domain: String) {
        viewModelScope.launch {
            val result = repository.addWebsiteRule(domain, isWhitelist = false)
            result.onSuccess { normalized ->
                if (uiState.value.preferences.websiteFilterMode == WebsiteFilterMode.OFF) {
                    preferences.setWebsiteFilterMode(WebsiteFilterMode.BLOCKLIST)
                }
                val firewallOn = uiState.value.preferences.isFirewallEnabled
                _snackbarMessages.tryEmit(
                    if (firewallOn) {
                        "Blocked $normalized in Website Blocklist"
                    } else {
                        "Added $normalized to Blocklist — enable Firewall to enforce"
                    }
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to block $domain")
            }
        }
    }

    fun quickAllowSiteFromMonitor(domain: String) {
        viewModelScope.launch {
            val result = repository.addWebsiteRule(domain, isWhitelist = true)
            result.onSuccess { normalized ->
                _snackbarMessages.tryEmit("Added $normalized to Website Whitelist")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to whitelist $domain")
            }
        }
    }

    fun setDeepMonitorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDeepMonitorEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Deep Site & Region Monitor enabled" else "Deep Site & Region Monitor paused"
            )
        }
    }

    private companion object {
        val crashSeeded = java.util.concurrent.atomic.AtomicBoolean(false)
    }

    fun setFirewallPriority(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFirewallPriority(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) {
                    "Blocked apps are enforced by the VPN route"
                } else {
                    "DNS & ad filtering kept; app blocks enforced by DNS and proxy"
                }
            )
        }
    }

    /**
     * @param force re-queries NetworkStats even when the Room snapshot is fresh. Automatic callers
     *   (startup, returning to the screen) pass false; the explicit Sync action passes true.
     */
    fun refreshDataUsage(force: Boolean = false) {
        val granted = repository.hasUsageStatsPermission()
        hasUsageAccessFlow.value = granted
        if (!granted) {
            hasUsageAccessFlow.value = false
            if (force) {
                usageErrorFlow.value =
                    "Usage Access is required to sync app usage. Grant it in settings, then tap Check again."
            } else {
                usageErrorFlow.value = null
            }
            return
        }
        viewModelScope.launch {
            val apps = installedAppsFlow.value.ifEmpty {
                repository.getInstalledApps().also { installedAppsFlow.value = it }
            }
            syncDataUsageInternal(apps, force = force)
        }
    }

    fun setUsageTimeRange(range: UsageTimeRange) {
        if (usageTimeRangeFlow.value == range) return
        usageTimeRangeFlow.value = range
        // A different range is different data, so it must be queried.
        refreshDataUsage(force = true)
    }

    fun setUsageChartMode(mode: UsageChartMode) {
        usageChartModeFlow.value = mode
    }

    fun setUsageFilterCategory(category: UsageFilterCategory) {
        usageFilterFlow.value = category
    }

    fun clearTrafficHistory() {
        viewModelScope.launch {
            repository.clearTrafficHistory()
            _snackbarMessages.tryEmit("Cleared Room historical traffic records")
        }
    }

    fun setSelfTestScheduleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setSelfTestScheduleEnabled(enabled)
            if (enabled) {
                com.aistudio.netgate.selftest.SelfTestScheduler.enable(getApplication())
            } else {
                com.aistudio.netgate.selftest.SelfTestScheduler.disable(getApplication())
            }
        }
    }

    private suspend fun syncDataUsageInternal(apps: List<InstalledAppInfo>, force: Boolean = false) {
        if (isSyncingUsageFlow.value) return
        isSyncingUsageFlow.value = true
        usageErrorFlow.value = null
        val result = repository.syncNetworkTrafficUsageToRoom(
            installedApps = apps,
            periodDays = usageTimeRangeFlow.value.days,
            force = force
        )
        result.onFailure { err ->
            usageErrorFlow.value = err.message ?: "Unable to query Android network stats"
        }
        isSyncingUsageFlow.value = false
    }

    fun getCachedAppIconBitmap(packageName: String): ImageBitmap? = iconCache.get(packageName)

    suspend fun getAppIconBitmap(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        val drawable = repository.loadAppIcon(packageName) ?: return null
        val bitmap = withContext(Dispatchers.Default) {
            drawable.toSafeBitmap(96).asImageBitmap().also { bmp ->
                com.aistudio.netgate.ui.theme.computeAndCacheIconAccent(bmp)
            }
        }
        iconCache.put(packageName, bitmap)
        return bitmap
    }

    fun onSearchQueryChange(query: String) {
        searchQueryFlow.value = query
    }

    fun onFilterModeChange(mode: AppFilterMode) {
        filterModeFlow.value = mode
    }

    fun toggleWifiBlock(app: ManagedApp) {
        viewModelScope.launch {
            try {
                repository.toggleWifiBlock(app.packageName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to update app rule")
            }
        }
    }

    fun toggleDataBlock(app: ManagedApp) {
        viewModelScope.launch {
            try {
                repository.toggleDataBlock(app.packageName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to update app rule")
            }
        }
    }

    fun quickBlockAppFromMonitor(packageName: String) {
        viewModelScope.launch {
            try {
                repository.setAppRule(
                    packageName = packageName,
                    blockWifi = true,
                    blockMobileData = true
                )
                _snackbarMessages.tryEmit("Blocked app on Wi-Fi and mobile data")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to block app")
            }
        }
    }

    fun quickAllowAppFromMonitor(packageName: String) {
        viewModelScope.launch {
            try {
                repository.setAppRule(
                    packageName = packageName,
                    blockWifi = false,
                    blockMobileData = false
                )
                _snackbarMessages.tryEmit("App unblocked — rule removed")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to unblock app")
            }
        }
    }

    fun setAppRules(packageName: String, blockWifi: Boolean, blockMobileData: Boolean) {
        viewModelScope.launch {
            try {
                repository.setAppRule(
                    packageName = packageName,
                    blockWifi = blockWifi,
                    blockMobileData = blockMobileData
                )
                com.aistudio.netgate.service.AppLogCollector.info(
                    tag = "Firewall",
                    title = "App rule updated: $packageName",
                    message = "Wi-Fi=${if (blockWifi) "BLOCK" else "ALLOW"}, MobileData=${if (blockMobileData) "BLOCK" else "ALLOW"}"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to update app rule")
            }
        }
    }

    fun scheduleAppTimer(
        packageName: String,
        durationMinutes: Int,
        target: TimerTargetNetwork
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            nowMillisFlow.value = now
            repository.scheduleAppTimer(
                packageName = packageName,
                durationMinutes = durationMinutes,
                blockWifiOnExpire = target.blockWifi,
                blockMobileDataOnExpire = target.blockMobileData,
                nowMillis = now
            )
            _snackbarMessages.tryEmit(
                "Timer set (${durationMinutes}m) — ${target.label} will disable automatically"
            )
        }
    }

    fun cancelAppTimer(packageName: String) {
        viewModelScope.launch {
            try {
                repository.cancelAppTimer(packageName)
                _snackbarMessages.tryEmit("Countdown timer cancelled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to cancel countdown timer")
            }
        }
    }

    fun enterSelectionMode(initialPackage: String? = null) {
        isSelectionModeFlow.value = true
        if (initialPackage != null) {
            selectedPackagesFlow.value = selectedPackagesFlow.value + initialPackage
        }
    }

    fun exitSelectionMode() {
        isSelectionModeFlow.value = false
        selectedPackagesFlow.value = emptySet()
    }

    fun togglePackageSelected(packageName: String) {
        val current = selectedPackagesFlow.value
        selectedPackagesFlow.value = if (packageName in current) {
            current - packageName
        } else {
            current + packageName
        }
    }

    fun selectAllVisible() {
        val visible = uiState.value.filteredApps.map { it.packageName }.toSet()
        selectedPackagesFlow.value = visible
        if (visible.isNotEmpty()) {
            isSelectionModeFlow.value = true
        }
    }

    fun clearSelection() {
        selectedPackagesFlow.value = emptySet()
    }

    fun applyBatchAction(action: BatchAction) {
        val selected = selectedPackagesFlow.value
        if (selected.isEmpty()) return
        val count = selected.size
        viewModelScope.launch {
            repository.applyBatchAction(selected, action)
            val actionLabel = when (action) {
                BatchAction.BLOCK_WIFI -> "Blocked Wi-Fi for $count app${if (count == 1) "" else "s"}"
                BatchAction.BLOCK_DATA -> "Blocked Mobile Data for $count app${if (count == 1) "" else "s"}"
                BatchAction.BLOCK_BOTH -> "Blocked Wi-Fi & Data for $count app${if (count == 1) "" else "s"}"
                BatchAction.ALLOW_ALL -> "Restored full access for $count app${if (count == 1) "" else "s"}"
            }
            _snackbarMessages.tryEmit(actionLabel)
            com.aistudio.netgate.service.AppLogCollector.info(
                tag = "Firewall",
                title = "Batch rule change",
                message = actionLabel
            )
            exitSelectionMode()
        }
    }

    fun onFirewallPermissionGranted() {
        viewModelScope.launch {
            if (VpnGuardManager.runtimeState.value.isConnectedOrConnecting) {
                VpnGuardManager.disconnect(getApplication(), restoreFirewallIfPaused = false)
            }
            // The service owns the persisted firewall-enabled state: it writes true only after it
            // has actually promoted itself to the foreground and registered its generation. Writing
            // here would record "enabled" even when the start is refused or fails, desyncing the
            // persisted state from the running service.
            NetGateVpnService.startOrReload(getApplication())
            com.aistudio.netgate.service.AppLogCollector.info(
                tag = "Firewall",
                title = "Firewall enabled",
                message = "User initiated local NetGate VPN service"
            )
            _snackbarMessages.tryEmit("NetGate Firewall active")
        }
    }

    fun disableFirewall() {
        viewModelScope.launch {
            // The service owns the persisted firewall-enabled state: it writes false only after its
            // teardown has actually completed. Writing here would record "disabled" even when the stop
            // is refused or fails, desyncing the persisted state from the running service.
            NetGateVpnService.stop(getApplication())
            com.aistudio.netgate.service.AppLogCollector.info(
                tag = "Firewall",
                title = "Firewall paused",
                message = "User paused local NetGate VPN service"
            )
            _snackbarMessages.tryEmit("NetGate Firewall paused")
        }
    }

    fun onVpnPermissionDenied() {
        viewModelScope.launch {
            // Route the correction through the service so the persisted state is updated with the
            // same generation checks as a normal stop; a direct write could clobber a newer state.
            NetGateVpnService.stop(getApplication())
            _snackbarMessages.tryEmit("VPN permission is required to filter apps without root")
        }
    }

    fun openAppDetails(packageName: String) {
        inspectedPackageFlow.value = packageName
    }

    fun closeAppDetails() {
        inspectedPackageFlow.value = null
    }

    fun openSettings() {
        isSettingsOpenFlow.value = true
    }

    fun closeSettings() {
        isSettingsOpenFlow.value = false
    }

    fun checkForGitHubUpdates(userInitiated: Boolean = true) {
        updateController.checkForGitHubUpdates(userInitiated)
    }

    fun downloadAndInstallUpdate() {
        updateController.downloadAndInstallUpdate()
    }

    fun setKillSwitchEnabled(enabled: Boolean) {
        viewModelScope.launch { advancedPreferencesStore.setKillSwitchEnabled(enabled) }
    }

    fun setAutoReconnectEnabled(enabled: Boolean) {
        viewModelScope.launch { advancedPreferencesStore.setAutoReconnectEnabled(enabled) }
    }

    fun setAutoVpnOnUnknownWifi(enabled: Boolean) {
        viewModelScope.launch { advancedPreferencesStore.setAutoVpnOnUnknownWifi(enabled) }
    }

    fun setWifiTrusted(ssid: String, trusted: Boolean) {
        viewModelScope.launch { advancedPreferencesStore.setTrustedWifi(ssid, trusted) }
    }

        fun setHotspotShareActiveTunnel(enabled: Boolean) {
        hotspotActionsController.setHotspotShareActiveTunnel(enabled)
    }

    fun setHotspotRequireApproval(enabled: Boolean) {
        hotspotActionsController.setHotspotRequireApproval(enabled)
    }

    fun approveHotspotClient(clientIp: String) {
        hotspotActionsController.approveHotspotClient(clientIp)
    }

    fun blockHotspotClient(clientIp: String) {
        hotspotActionsController.blockHotspotClient(clientIp)
    }

    fun setHotspotClientProfile(clientIp: String, profile: HotspotFilterProfile) {
        hotspotActionsController.setHotspotClientProfile(clientIp, profile)
    }

    fun setHotspotClientSpeedLimit(clientIp: String, bytesPerSec: Long) {
        hotspotActionsController.setHotspotClientSpeedLimit(clientIp, bytesPerSec)
    }


    fun applySplitTunnelPreset(profileId: String, preset: SplitTunnelPreset) {
        viewModelScope.launch {
            val installed = runCatching {
                repository.getInstalledApps().map { it.packageName }.toSet()
            }.getOrDefault(emptySet())
            val (mode, packages) = SplitTunnelPresets.resolve(preset, installed)
            repository.updateVpnGuardRouting(profileId, mode, packages)
            _snackbarMessages.tryEmit("${preset.title}: ${packages.size} app(s) in scope")
        }
    }

    @Suppress("DEPRECATION")
    fun currentWifiSsid(): String? {
        val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return null
        val raw = runCatching { wifiManager.connectionInfo?.ssid }.getOrNull() ?: return null
        val clean = raw.trim().removePrefix("\"").removeSuffix("\"")
        if (clean.isEmpty() || clean.equals("<unknown ssid>", ignoreCase = true)) return null
        return clean
    }

    fun exportEncryptedBackup(password: String) {
        viewModelScope.launch {
            backupStateFlow.value = BackupUiState(isWorking = true)
            EncryptedBackupManager.export(appContext, password.toCharArray())
                .onSuccess { payload ->
                    backupStateFlow.value = BackupUiState(exportPayload = payload)
                }
                .onFailure { err ->
                    backupStateFlow.value = BackupUiState(
                        error = err.message ?: "Backup failed"
                    )
                }
        }
    }

    fun importEncryptedBackup(payload: String, password: String) {
        viewModelScope.launch {
            backupStateFlow.value = BackupUiState(isWorking = true)
            EncryptedBackupManager.import(appContext, payload, password.toCharArray())
                .onSuccess { summary ->
                    backupStateFlow.value = BackupUiState(
                        message = "Restored ${summary.appRules} app rules, ${summary.websiteRules} site rules, " +
                            "${summary.timers} timers, ${summary.vpnProfiles} VPN profiles and settings"
                    )
                    refreshInstalledApps()
                }
                .onFailure { err ->
                    backupStateFlow.value = BackupUiState(
                        error = err.message ?: "Restore failed"
                    )
                }
        }
    }

    fun clearBackupState() {
        backupStateFlow.value = BackupUiState()
    }

    fun setOtaManifestUrl(url: String) {
        viewModelScope.launch { advancedPreferencesStore.setOtaManifestUrl(url) }
    }

    fun requestBatteryOptimizationExemption() {
        BackgroundPowerHelper.requestIgnoreBatteryOptimizations(appContext)
        _snackbarMessages.tryEmit("Allow NetGate to run without battery restrictions")
    }

    fun openChangelog() {
        isChangelogOpenFlow.value = true
    }

    fun closeChangelog() {
        isChangelogOpenFlow.value = false
    }

    fun openNotifications() {
        isNotificationsOpenFlow.value = true
    }

    fun closeNotifications() {
        isNotificationsOpenFlow.value = false
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            NotificationCenter.install(getApplication())
            NotificationCenter.markRead(id)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch(Dispatchers.IO) {
            NotificationCenter.install(getApplication())
            NotificationCenter.markAllRead()
        }
    }

    fun clearReadNotifications() {
        viewModelScope.launch(Dispatchers.IO) {
            NotificationCenter.install(getApplication())
            NotificationCenter.clearRead()
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            NotificationCenter.install(getApplication())
            NotificationCenter.delete(id)
        }
    }

    fun openVpnDpiLogs(category: VpnDpiLogCategory = VpnDpiLogCategory.ALL) {
        vpnDpiLogsInitialCategoryFlow.value = category
        isVpnDpiLogsOpenFlow.value = true
    }

    fun closeVpnDpiLogs() {
        isVpnDpiLogsOpenFlow.value = false
    }

    fun clearVpnDpiLogs() {
        vpnDpiLogMonitor.clear()
        com.aistudio.netgate.service.AppLogCollector.clear(appContext)
        _snackbarMessages.tryEmit("Cleared diagnostics logs")
    }

    fun openConnectionInfo() {
        refreshConnectionDetails()
        isConnectionInfoOpenFlow.value = true
        refreshPublicIp()
    }

    fun refreshPublicIp() {
        viewModelScope.launch(Dispatchers.IO) {
            val ip = repository.fetchPublicIp()
            val current = connectionDetailsFlow.value
            connectionDetailsFlow.value = current.copy(publicIp = ip)
        }
    }

    fun closeConnectionInfo() {
        isConnectionInfoOpenFlow.value = false
    }

    fun openDnsProtection() {
        selectDestination(AppDestination.DNS)
    }

    fun closeDnsProtection() {
        cancelDnsPingAll()
        isDnsProtectionOpenFlow.value = false
        if (currentDestinationFlow.value == AppDestination.DNS) {
            selectDestination(AppDestination.FIREWALL)
        }
    }

    fun testCloudflareDoh() {
        if (dnsProbeStateFlow.value.isTesting) return
        val prefs = uiState.value.preferences
        val dohUrl = prefs.resolvedDohUrl()
        val label = prefs.selectedUpstreamDns.title
        viewModelScope.launch {
            dnsProbeStateFlow.value = DnsProbeState(isTesting = true)
            val result = repository.testCloudflareDohLatency(dohUrl)
            dnsProbeStateFlow.value = result.fold(
                onSuccess = { ms -> DnsProbeState(isTesting = false, latencyMs = ms) },
                onFailure = { err ->
                    DnsProbeState(
                        isTesting = false,
                        errorMessage = err.message ?: "$label DoH unreachable on current network"
                    )
                }
            )
        }
    }

    /**
     * User-initiated Ping All DNS session. Repeated taps while a session is active are ignored.
     * This function never changes the selected upstream provider or DNS preferences.
     */
    fun pingAllDnsResolvers() {
        if (dnsPingAllStateFlow.value.isRunning || dnsPingAllJob?.isActive == true) return
        dnsPingAllJob = viewModelScope.launch {
            val providers = DNS_BENCHMARK_PROVIDERS
            val results = LinkedHashMap<UpstreamDnsServer, DnsResolverPingResult>()
            providers.forEach { server -> results[server] = DnsResolverPingResult(server) }
            dnsPingAllStateFlow.value = DnsResolverPingAllState(
                isRunning = true,
                results = results.toMap(),
                fastestServer = null
            )
            val benchmarker = dnsResolverBenchmarkerForTesting ?: DnsResolverBenchmarker()
            try {
                for (server in providers) {
                    currentCoroutineContext().ensureActive()
                    results[server] = DnsResolverPingResult(
                        server = server,
                        status = DnsResolverPingStatus.TESTING
                    )
                    dnsPingAllStateFlow.value = dnsPingAllStateFlow.value.copy(
                        results = results.toMap(),
                        fastestServer = null
                    )
                    val result = try {
                        benchmarker.benchmarkProvider(server)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        DnsResolverPingResult(
                            server = server,
                            status = DnsResolverPingStatus.FAILED,
                            sampleCount = 0,
                            successfulSampleCount = 0,
                            errorMessage = error.message ?: error.javaClass.simpleName
                        )
                    }
                    currentCoroutineContext().ensureActive()
                    results[server] = result
                    dnsPingAllStateFlow.value = dnsPingAllStateFlow.value.copy(
                        results = results.toMap(),
                        fastestServer = null
                    )
                }
                dnsPingAllStateFlow.value = DnsResolverPingAllState(
                    isRunning = false,
                    results = results.toMap(),
                    fastestServer = selectFastestSuccessfulResolver(results.toMap())
                )
            } catch (cancelled: CancellationException) {
                val cancelledResults = results.mapValues { (_, result) ->
                    if (result.status == DnsResolverPingStatus.TESTING) {
                        result.copy(status = DnsResolverPingStatus.NOT_TESTED)
                    } else {
                        result
                    }
                }
                dnsPingAllStateFlow.value = DnsResolverPingAllState(
                    isRunning = false,
                    results = cancelledResults,
                    fastestServer = null
                )
                throw cancelled
            } finally {
                if (dnsResolverBenchmarkerForTesting == null) {
                    runCatching { benchmarker.close() }
                }
                dnsPingAllJob = null
            }
        }
    }

    fun cancelDnsPingAll() {
        dnsPingAllJob?.cancel()
    }

    fun selectUpstreamDns(server: UpstreamDnsServer) {
        viewModelScope.launch {
            preferences.setSelectedUpstreamDns(server)
            _snackbarMessages.tryEmit("VPN upstream DNS set to ${server.title}")
        }
    }

    fun saveCustomDnsEndpoints(dohUrl: String, udpIp: String) {
        viewModelScope.launch {
            preferences.setCustomDnsEndpoints(dohUrl, udpIp)
            preferences.setSelectedUpstreamDns(UpstreamDnsServer.CUSTOM_DNS)
            _snackbarMessages.tryEmit("Saved custom upstream DNS settings")
        }
    }

    fun runDnsLeakTest() {
        if (dnsLeakTestStateFlow.value.isRunning) return
        refreshConnectionDetails()
        viewModelScope.launch {
            dnsLeakTestStateFlow.value = dnsLeakTestStateFlow.value.copy(
                isRunning = true,
                errorMessage = null
            )
            val snapshot = uiState.value
            val result = repository.runDnsLeakTest(
                prefs = snapshot.preferences,
                vpnState = snapshot.vpnRuntimeState,
                connectionDetails = snapshot.connectionDetails
            )
            dnsLeakTestStateFlow.value = result
        }
    }

    fun runDnsCheck() {
        if (dnsCheckStateFlow.value.isChecking) return
        viewModelScope.launch {
            val currentSnapshot = uiState.value
            val prefs = currentSnapshot.preferences
            val vpnState = currentSnapshot.vpnRuntimeState
            // Use a fresh capture so a check never reports stale or missing interface DNS data.
            val details = try {
                withContext(Dispatchers.IO) { repository.detectConnectionDetails() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                currentSnapshot.connectionDetails
            }
            connectionDetailsFlow.value = details
            val instant = DnsConnectionChecker.buildInstantSnapshot(
                prefs = prefs,
                vpnState = vpnState,
                connectionDetails = details
            )
            dnsCheckStateFlow.value = instant.copy(
                isChecking = true,
                probeStatus = DnsCheckProbeStatus.CHECKING
            )
            val result = try {
                repository.runLiveDnsCheck(
                    prefs = prefs,
                    vpnState = vpnState,
                    connectionDetails = details
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val message = "Connected DNS check failed: " +
                    (error.message ?: error.javaClass.simpleName)
                instant.copy(
                    isChecking = false,
                    probeStatus = DnsCheckProbeStatus.FAILED,
                    checkedAtMs = System.currentTimeMillis(),
                    summary = message,
                    errorMessage = message
                )
            }
            dnsCheckStateFlow.value = result
        }
    }

    fun notifyCopiedDnsHostname(hostname: String) {
        _snackbarMessages.tryEmit("Copied $hostname to clipboard")
    }

    fun openSpeedTest() {
        selectDestination(AppDestination.DATA_USAGE)
        selectDataUsageSubTab(DataUsageSubTab.SPEED_TEST)
    }

    fun closeSpeedTest() {
        stopSpeedTest()
        isSpeedTestOpenFlow.value = false
        if (dataUsageSubTabFlow.value == DataUsageSubTab.SPEED_TEST) {
            selectDataUsageSubTab(DataUsageSubTab.OVERVIEW)
        }
    }

    fun startSpeedTest() {
        refreshConnectionDetails()
        val netType = repository.detectCurrentNetworkType()
        val netLabel = when (netType) {
            ActiveNetworkType.WIFI -> "Wi-Fi"
            ActiveNetworkType.MOBILE_DATA -> "Mobile Data"
            ActiveNetworkType.OTHER -> "Ethernet / Other"
            ActiveNetworkType.NONE -> "Offline"
        }

        if (netType == ActiveNetworkType.NONE) {
            speedTestStateFlow.value = SpeedTestState(
                phase = SpeedTestPhase.ERROR,
                testedNetworkLabel = netLabel,
                errorMessage = "No active internet connection. Turn on Wi-Fi or Mobile Data first."
            )
            return
        }

        speedTestJob?.cancel()
        com.aistudio.netgate.data.network.SpeedTestHistoryStore.init(getApplication())
        val countryLabel = resolveDeviceCountryLabel(getApplication())
        speedTestJob = viewModelScope.launch {
            speedTestRunner.runTest(netLabel).collect { state ->
                speedTestStateFlow.value = state
                if (state.phase == SpeedTestPhase.COMPLETED &&
                    state.downloadMbps != null &&
                    state.uploadMbps != null
                ) {
                    val now = System.currentTimeMillis()
                    com.aistudio.netgate.data.network.SpeedTestHistoryStore.record(
                        com.aistudio.netgate.data.network.SpeedTestHistoryEntry(
                            id = "run_$now",
                            timestampMs = now,
                            networkLabel = netLabel,
                            countryLabel = countryLabel,
                            downloadMbps = state.downloadMbps,
                            uploadMbps = state.uploadMbps,
                            pingMs = state.pingMs,
                            loadedPingMs = state.loadedPingMs,
                            jitterMs = state.jitterMs,
                            packetLossPercent = state.packetLossPercent,
                            bufferbloatGrade = state.bufferbloatGrade
                        )
                    )
                }
            }
        }
    }

    private fun resolveDeviceCountryLabel(app: Application): String {
        val telephony = runCatching {
            app.getSystemService(android.content.Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
        }.getOrNull()
        val isoCode = listOfNotNull(
            telephony?.networkCountryIso?.trim(),
            telephony?.simCountryIso?.trim(),
            java.util.Locale.getDefault().country.trim()
        ).firstOrNull { it.length == 2 && it.all { ch -> ch.isLetter() } }
        if (!isoCode.isNullOrBlank()) {
            val display = java.util.Locale.Builder()
                .setRegion(isoCode.uppercase(java.util.Locale.US))
                .build()
                .getDisplayCountry(java.util.Locale.getDefault())
            if (display.isNotBlank()) return display
        }
        return java.util.Locale.getDefault().displayCountry.ifBlank { "Current Region" }
    }

    fun startVideoPlaybackTest() {
        refreshConnectionDetails()
        val netType = repository.detectCurrentNetworkType()
        val netLabel = when (netType) {
            ActiveNetworkType.WIFI -> "Wi-Fi"
            ActiveNetworkType.MOBILE_DATA -> "Mobile Data"
            ActiveNetworkType.OTHER -> "Ethernet / Other"
            ActiveNetworkType.NONE -> "Offline"
        }

        if (netType == ActiveNetworkType.NONE) {
            speedTestStateFlow.value = speedTestStateFlow.value.copy(
                phase = SpeedTestPhase.ERROR,
                testedNetworkLabel = netLabel,
                errorMessage = "No active internet connection. Turn on Wi-Fi or Mobile Data first."
            )
            return
        }

        val snapshot = speedTestStateFlow.value
        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            speedTestRunner.runVideoPlaybackTest(netLabel, snapshot).collect { state ->
                speedTestStateFlow.value = state
            }
        }
    }

    fun stopSpeedTest() {
        speedTestJob?.cancel()
        speedTestJob = null
        val current = speedTestStateFlow.value
        if (current.isRunning) {
            speedTestStateFlow.value = current.copy(
                phase = SpeedTestPhase.IDLE,
                progress = 0f,
                liveSpeedMbps = 0.0
            )
        }
    }

    fun setShowOfflineApps(show: Boolean) {
        viewModelScope.launch { preferences.setShowOfflineApps(show) }
    }

    fun setShowSystemApps(show: Boolean) {
        viewModelScope.launch { preferences.setShowSystemApps(show) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setThemeStyle(style: NetGateThemeStyle) {
        viewModelScope.launch {
            preferences.setThemeStyle(style)
            _snackbarMessages.tryEmit("Theme style: ${style.title}")
        }
    }

    fun cycleThemeMode() {
        val current = uiState.value.preferences.themeMode
        val next = when (current) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
        _snackbarMessages.tryEmit("Theme: ${next.label}")
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setUseDynamicColor(enabled)
            NetGateWidgetProvider.requestUpdate(getApplication())
        }
    }

    fun setBlurEngineStyle(style: BlurEngineStyle) {
        viewModelScope.launch {
            preferences.setBlurEngineStyle(style)
            _snackbarMessages.tryEmit("Blur Engine effect: ${style.title}")
        }
    }

    fun setBlurIntensity(intensity: Float) {
        viewModelScope.launch {
            preferences.setBlurIntensity(intensity)
        }
    }

    fun setBlurAnimationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBlurAnimationEnabled(enabled)
        }
    }

    fun setVisualPerformancePriority(priority: VisualPerformancePriority) {
        viewModelScope.launch {
            preferences.setVisualPerformancePriority(priority)
            _snackbarMessages.tryEmit("Performance priority: ${priority.title}")
        }
    }

    fun setBackgroundAnimation(style: BackgroundAnimationStyle) {
        viewModelScope.launch {
            preferences.setBackgroundAnimation(style)
            _snackbarMessages.tryEmit("Background animation: ${style.title}")
        }
    }

    fun setBackgroundAnimationSpeed(speed: Float) {
        viewModelScope.launch {
            preferences.setBackgroundAnimationSpeed(speed)
        }
    }

    fun setBackgroundParallaxEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setBackgroundParallaxEnabled(enabled) }
    }

    fun setBackgroundSeasonalEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setBackgroundSeasonalEnabled(enabled) }
    }

    fun setAppIconStyle(style: AppIconStyle) {
        viewModelScope.launch {
            preferences.setAppIconStyle(style)
            AppIconManager.apply(getApplication(), style)
            _snackbarMessages.tryEmit("App icon: ${style.title}")
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticFeedbackEnabled(enabled) }
    }

    fun setHapticFeedbackStrength(strength: com.aistudio.netgate.data.model.HapticFeedbackStrength) {
        viewModelScope.launch {
            preferences.setHapticFeedbackStrength(strength)
            _snackbarMessages.tryEmit("Haptic strength: ${strength.title}")
        }
    }

    fun setHapticNavEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticNavEnabled(enabled) }
    }

    fun setHapticControlsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticControlsEnabled(enabled) }
    }

    fun setHapticAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticAlertsEnabled(enabled) }
    }

    fun setHapticCardTouchEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setHapticCardTouchEnabled(enabled) }
    }

    fun clearAllRules() {
        viewModelScope.launch {
            repository.clearAllRules()
            _snackbarMessages.tryEmit("Cleared all per-app network rules")
        }
    }

    fun setWebsiteFilterMode(mode: WebsiteFilterMode) {
        viewModelScope.launch {
            preferences.setWebsiteFilterMode(mode)
            val firewallOn = uiState.value.preferences.isFirewallEnabled
            val msg = when {
                mode == WebsiteFilterMode.OFF -> "Website blocker turned off"
                firewallOn -> "Website filter set to ${mode.title}"
                else -> "Website ${mode.title} selected — enable NetGate Firewall to apply"
            }
            _snackbarMessages.tryEmit(msg)
            com.aistudio.netgate.service.AppLogCollector.info(
                tag = "DNS",
                title = "Website Filter Mode: ${mode.title}",
                message = msg
            )
        }
    }

    fun addWebsiteRule(rawDomain: String, isWhitelist: Boolean) {
        viewModelScope.launch {
            val result = repository.addWebsiteRule(rawDomain, isWhitelist)
            result.onSuccess { domain ->
                val listName = if (isWhitelist) "Whitelist" else "Blocklist"
                _snackbarMessages.tryEmit("Added $domain to $listName")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Enter a valid domain like example.com")
            }
        }
    }

    fun toggleWebsiteRuleEnabled(domain: String, enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setWebsiteRuleEnabled(domain, enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to update website rule")
            }
        }
    }

    fun deleteWebsiteRule(domain: String) {
        viewModelScope.launch {
            try {
                repository.deleteWebsiteRule(domain)
                _snackbarMessages.tryEmit("Removed $domain")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessages.tryEmit(e.message ?: "Unable to remove website rule")
            }
        }
    }

    fun addCustomAdRule(
        ruleType: String,
        domain: String? = null,
        appPackage: String? = null,
        profileId: String? = null
    ) {
        viewModelScope.launch {
            repository.addCustomAdRule(ruleType, domain, appPackage, profileId)
                .onSuccess { rule ->
                    _customAdRuleOperation.value = CustomAdRuleOperation(
                        success = true,
                        message = "Added custom ${rule.ruleType.lowercase()} rule"
                    )
                }
                .onFailure { err ->
                    _customAdRuleOperation.value = CustomAdRuleOperation(
                        success = false,
                        message = err.message ?: "Enter a valid custom rule"
                    )
                }
        }
    }

    fun updateCustomAdRule(rule: AdCustomRuleEntity) {
        viewModelScope.launch {
            repository.updateCustomAdRule(rule)
                .onSuccess {
                    _customAdRuleOperation.value = CustomAdRuleOperation(
                        success = true,
                        message = "Updated custom rule"
                    )
                }
                .onFailure { err ->
                    _customAdRuleOperation.value = CustomAdRuleOperation(
                        success = false,
                        message = err.message ?: "Unable to update custom rule"
                    )
                }
        }
    }

    fun toggleCustomAdRuleEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setCustomAdRuleEnabled(id, enabled)
                .onFailure { err ->
                    _customAdRuleOperation.value = CustomAdRuleOperation(
                        success = false,
                        message = err.message ?: "Unable to update custom rule"
                    )
                }
        }
    }

    fun deleteCustomAdRule(id: String) {
        viewModelScope.launch {
            repository.deleteCustomAdRule(id)
                .onSuccess {
                    _customAdRuleOperation.value = CustomAdRuleOperation(
                        success = true,
                        message = "Removed custom rule"
                    )
                }
                .onFailure { err ->
                    _customAdRuleOperation.value = CustomAdRuleOperation(
                        success = false,
                        message = err.message ?: "Unable to remove custom rule"
                    )
                }
        }
    }

    fun clearWebsiteRules(isWhitelist: Boolean) {
        viewModelScope.launch {
            repository.clearWebsiteRules(isWhitelist)
            val listName = if (isWhitelist) "Whitelist" else "Blocklist"
            _snackbarMessages.tryEmit("Cleared all $listName domains")
        }
    }

    fun toggleWebsiteBypassApp(packageName: String) {
        viewModelScope.launch {
            preferences.toggleWebsiteBypassPackage(packageName)
        }
    }

    fun clearWebsiteBypassApps() {
        viewModelScope.launch {
            preferences.clearWebsiteBypassPackages()
            _snackbarMessages.tryEmit("Cleared selected allowed apps")
        }
    }

    fun setAdBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAdBlockerEnabled(enabled)
            val firewallOn = uiState.value.preferences.isFirewallEnabled
            val msg = when {
                !enabled -> "System-wide Ad Blocker turned off"
                firewallOn -> "System-wide Ad & Tracker Blocker active"
                else -> "Ad Blocker enabled — activate Firewall to filter ads"
            }
            _snackbarMessages.tryEmit(msg)
            com.aistudio.netgate.service.AppLogCollector.info(
                tag = "DNS",
                title = "Ad & Tracker Blocker ${if (enabled) "enabled" else "disabled"}",
                message = msg
            )
        }
    }

    fun toggleAdFilterList(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAdFilterList(id, enabled)
        }
    }

    fun syncAdFilterLists() {
        if (isSyncingAdListsFlow.value) return
        viewModelScope.launch {
            isSyncingAdListsFlow.value = true
            adFilterSyncErrorFlow.value = null
            val result = repository.syncEnabledAdFilterLists()
            isSyncingAdListsFlow.value = false
            result.onSuccess { totalDomains ->
                adFilterSyncErrorFlow.value = null
                _snackbarMessages.tryEmit("Synced ad filter lists (${formatCompactCount(totalDomains)} domains active)")
            }.onFailure { err ->
                adFilterSyncErrorFlow.value = err.message ?: "Unable to download ad filter lists"
                _snackbarMessages.tryEmit(err.message ?: "Unable to download ad filter lists")
            }
        }
    }

    fun setEssentialPassthroughEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setEssentialPassthroughEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Essential OS & push passthrough enabled" else "Essential passthrough disabled"
            )
        }
    }

    fun setUseDohUpstream(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setUseDohUpstream(enabled)
            val dnsName = uiState.value.preferences.selectedUpstreamDns.title
            _snackbarMessages.tryEmit(
                if (enabled) "Upstream DNS set to $dnsName DoH" else "Upstream DNS set to UDP/53"
            )
        }
    }

    fun setHttpsProxyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setHttpsProxyEnabled(enabled)
            val firewallOn = uiState.value.preferences.isFirewallEnabled
            val port = uiState.value.preferences.httpsProxyPort
            val msg = when {
                !enabled -> "HTTPS Filtering Proxy turned off"
                firewallOn -> "HTTPS Filtering Proxy active on 127.0.0.1:$port"
                else -> "HTTPS Proxy enabled — activate NetGate Firewall to start listening"
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    fun setHttpsProxyPort(port: Int) {
        val valid = port.coerceIn(1024, 65535)
        viewModelScope.launch {
            preferences.setHttpsProxyPort(valid)
            _snackbarMessages.tryEmit("HTTPS proxy port updated to $valid")
        }
    }

    fun setProxyStripTrackingParams(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setProxyStripTrackingParams(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "URL tracking parameter stripping enabled" else "URL tracking parameter stripping disabled"
            )
        }
    }

    fun setSafeSearchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSafeSearchEnabled(enabled)
            val firewallOn = uiState.value.preferences.isFirewallEnabled
            val msg = when {
                !enabled -> "SafeSearch enforcement turned off"
                firewallOn -> "SafeSearch active for Google, Bing & DuckDuckGo"
                else -> "SafeSearch enabled — activate NetGate Firewall to enforce"
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    fun setYoutubeRestrictedMode(mode: YouTubeRestrictedMode) {
        viewModelScope.launch {
            preferences.setYoutubeRestrictedMode(mode)
            val firewallOn = uiState.value.preferences.isFirewallEnabled
            val msg = when {
                mode == YouTubeRestrictedMode.OFF -> "YouTube Restricted Mode turned off"
                firewallOn -> "YouTube Kids Safety set to ${mode.title}"
                else -> "YouTube ${mode.title} selected — activate NetGate Firewall to apply"
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    fun setYoutubeAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setYoutubeAdBlockEnabled(enabled)
            val firewallOn = uiState.value.preferences.isFirewallEnabled
            val msg = when {
                !enabled -> "YouTube Ad Blocker turned off"
                firewallOn -> "YouTube Ad Blocker active"
                else -> "YouTube Ad Blocker ready — activate NetGate Firewall to filter"
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    fun selectSniProxyPreset(preset: SniProxyPreset) {
        viewModelScope.launch {
            preferences.applySniProxyPreset(preset)
            _snackbarMessages.tryEmit("SNI Proxy preset: ${preset.title}")
        }
    }

    fun saveCustomSniProxy(host: String, port: Int) {
        val cleanedHost = host.trim()
        if (cleanedHost.isEmpty()) {
            _snackbarMessages.tryEmit("Enter a valid upstream proxy host or IP")
            return
        }
        val validPort = port.coerceIn(1, 65535)
        viewModelScope.launch {
            preferences.setCustomSniProxy(cleanedHost, validPort)
            _snackbarMessages.tryEmit("Saved custom upstream SNI proxy $cleanedHost:$validPort")
        }
    }

    fun setDpiBypassMode(mode: DpiBypassMode) {
        viewModelScope.launch {
            val vpnActive = VpnGuardManager.runtimeState.value.connectionState ==
                VpnGuardConnectionState.CONNECTED
            preferences.setDpiBypassMode(mode)
            val firewallOn = uiState.value.preferences.isFirewallEnabled && !vpnActive
            val msg = when {
                vpnActive && mode != DpiBypassMode.OFF ->
                    "DPI Bypass saved (${mode.title}); it will apply after the VPN disconnects"
                mode == DpiBypassMode.OFF -> "DPI Bypass Shield turned off"
                firewallOn -> "DPI Bypass Shield active (${mode.title})"
                else -> "DPI ${mode.title} enabled — activate Firewall to apply"
            }
            _snackbarMessages.tryEmit(msg)
        }
    }

    fun setDpiFragmentChunkSize(size: Int) {
        val valid = size.coerceIn(1, 32)
        viewModelScope.launch {
            preferences.setDpiFragmentChunkSize(valid)
            _snackbarMessages.tryEmit("TLS fragment chunk size set to ${valid}B")
        }
    }

    fun setDataUsageLimitEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDataUsageLimitEnabled(enabled)
        }
    }

    fun setDataUsageLimitPeriod(period: DataUsageLimitPeriod) {
        viewModelScope.launch {
            preferences.setDataUsageLimitPeriod(period)
        }
    }

    fun setDataUsageLimitBytes(bytes: Long) {
        viewModelScope.launch {
            preferences.setDataUsageLimitBytes(bytes)
        }
    }

    fun setDataSpikeAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDataSpikeAlertsEnabled(enabled)
        }
    }

    fun setDataSpikeThresholdMb(thresholdMb: Int) {
        viewModelScope.launch {
            preferences.setDataSpikeThresholdMb(thresholdMb)
        }
    }

    fun setWifiProfile(ssid: String, blockWifi: Boolean) {
        viewModelScope.launch {
            preferences.setWifiProfile(ssid, blockWifi)
            // Turning a profile on is an explicit request, so it clears any earlier manual restore.
            if (blockWifi) preferences.setWifiProfileSuppressedSsid("")
            // Apply immediately when the toggled network is the one we are on right now.
            WifiAutomationManager.applyWifiProfileForNetwork(
                getApplication(),
                WifiAutomationManager.currentNetworkType(getApplication())
            )
        }
    }

    fun removeWifiProfile(ssid: String) {
        viewModelScope.launch {
            preferences.removeWifiProfile(ssid)
            WifiAutomationManager.applyWifiProfileForNetwork(
                getApplication(),
                WifiAutomationManager.currentNetworkType(getApplication())
            )
        }
    }

    fun setDpiIdleKeepAliveEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDpiIdleKeepAliveEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Messaging idle keep-alive enabled (SO_KEEPALIVE)"
                else "Messaging idle keep-alive disabled"
            )
        }
    }

    fun setBlockQuicForDpiBypass(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBlockQuicForDpiBypass(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "QUIC HTTP/3 downgrade active — forcing TCP TLS for DPI bypass"
                else "QUIC HTTP/3 downgrade disabled"
            )
        }
    }

    fun setAntiDnsPoisonEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAntiDnsPoisonEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Anti-DNS Poisoning Guard active"
                else "Anti-DNS Poisoning Guard disabled"
            )
        }
    }

    fun setDnsTransportMode(mode: DnsTransportMode) {
        viewModelScope.launch {
            preferences.setDnsTransportMode(mode)
            _snackbarMessages.tryEmit("DNS transport set to ${mode.title}")
        }
    }

    fun flushDnsAndAutopilotCache() {
        NetGateVpnService.flushDnsAndAutopilotCache(getApplication())
        _snackbarMessages.tryEmit("Flushed DNS responses & reset Autopilot strategy cache")
    }

    fun setDnsResponseCacheEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDnsResponseCacheEnabled(enabled)
            DnsResponseCache.clear()
            _snackbarMessages.tryEmit(
                if (enabled) "DNS response cache enabled (30s–10min TTL)"
                else "DNS response cache disabled"
            )
        }
    }

    /** True once a settings file was validated and waits for the user to confirm applying it. */
    private val _settingsImportPending = MutableStateFlow(false)
    val settingsImportPending: StateFlow<Boolean> = _settingsImportPending.asStateFlow()
    private var pendingSettingsJson: String? = null

    fun exportSettingsTo(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val payload = repository.exportSettingsJson()
                appContext.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                } ?: error("The selected file could not be opened for writing")
            }
            _snackbarMessages.tryEmit(
                result.fold(
                    onSuccess = { "Settings exported to the selected file" },
                    onFailure = { error -> error.message ?: "Settings export failed" }
                )
            )
        }
    }

    fun importSettingsFrom(uri: Uri) {
        viewModelScope.launch {
            val raw = runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(Charsets.UTF_8)
                }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                _snackbarMessages.tryEmit("The selected file could not be read")
                return@launch
            }
                        // Validate before anything is written: nothing changes until the user confirms.
            val policyCheck = SettingsImportValidator.validate(raw)
            if (policyCheck.isFailure) {
                SecurityEventLog.record("SETTINGS_IMPORT_REJECTED", "invalid payload")
                _snackbarMessages.tryEmit(policyCheck.exceptionOrNull()?.message ?: "Settings import failed")
                return@launch
            }
            val decoded = SettingsTransferCodec.decode(raw)
            if (decoded.isFailure) {
                SecurityEventLog.record("SETTINGS_IMPORT_REJECTED", "decode failed")
                _snackbarMessages.tryEmit(
                    decoded.exceptionOrNull()?.message ?: "Settings import failed"
                )
                return@launch
            }
            pendingSettingsJson = raw
            _settingsImportPending.value = true
            _snackbarMessages.tryEmit("Settings file validated — confirm to apply")
        }
    }

    /**
     * Applies the validated file: rules in one Room transaction, then preferences, and only then
     * reloads the VPN service because the user asked for it.
     */
    fun applyPendingSettingsImport() {
        val raw = pendingSettingsJson ?: return
        viewModelScope.launch {
            repository.importSettingsJson(raw)
                .onSuccess { summary ->
                    SecurityEventLog.record("SETTINGS_IMPORT_APPLIED", "app=${summary.appRules} web=${summary.websiteRules} filters=${summary.adFilterLists}")
                    pendingSettingsJson = null
                    _settingsImportPending.value = false
                    NetGateVpnService.flushDnsAndAutopilotCache(getApplication())
                    _snackbarMessages.tryEmit(
                        "Imported ${summary.appRules} app rules, ${summary.websiteRules} website rules and ${summary.adFilterLists} filter lists — filtering reloaded"
                    )
                }
                .onFailure { error ->
                    _snackbarMessages.tryEmit(error.message ?: "Settings import failed")
                }
        }
    }

    fun dismissSettingsImport() {
        pendingSettingsJson = null
        _settingsImportPending.value = false
    }

    fun addCustomAdFilterList(title: String, sourceUrl: String, category: String) {
        viewModelScope.launch {
            val res = repository.addCustomAdFilterList(title, sourceUrl, category)
            res.onSuccess { item ->
                _snackbarMessages.tryEmit("Added filter list \"${item.title}\" — tap Sync to download")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to add custom filter list")
            }
        }
    }

    fun deleteCustomAdFilterList(id: String) {
        viewModelScope.launch {
            repository.deleteCustomAdFilterList(id)
            _snackbarMessages.tryEmit("Removed custom filter list")
        }
    }

    fun clearDnsLogs() {
        NetGateVpnService.clearRecentDnsLogs()
        AdBlockAnalyticsHub.clear()
        AdBlockDiagnosticsHub.clear()
        _snackbarMessages.tryEmit("Cleared Filter Log & analytics")
    }

    fun applySmartProtectionProfile(profile: SmartProtectionProfile) {
        viewModelScope.launch {
            repository.applySmartProtectionProfile(profile)
            _snackbarMessages.tryEmit("Smart Protection profile: ${profile.title}")
        }
    }

    private fun updateFamilyPolicyDraft(
        transform: (FamilyProtectionPolicy) -> FamilyProtectionPolicy
    ) {
        val profileId = activeFamilyProfileId
        val current = familyPolicyStateFlow.value
        val draft = current.draftPolicy
        val resolved = current.resolvedPolicy
        val base = when {
            current.activeProfileId == profileId && draft != null -> draft
            current.activeProfileId == profileId && resolved != null -> resolved.effectivePolicy
            else -> FamilyPolicyValidator.defaultPolicy(profileId).getOrNull() ?: return
        }
        val updated = transform(base.copy(profileId = profileId))
        familyPolicyStateFlow.value = current.copy(
            activeProfileId = profileId,
            draftPolicy = updated,
            errorMessage = null
        )
    }

    private fun applyFamilyPolicyImmediate(
        transform: (FamilyProtectionPolicy) -> FamilyProtectionPolicy,
        successMessage: String? = null
    ) {
        val activeProfile = activeFamilyProfileId
        val current = familyPolicyStateFlow.value
        if (current.activeProfileId != activeProfile) return
        val resolvedBase = current.resolvedPolicy?.effectivePolicy
            ?: FamilyPolicyValidator.defaultPolicy(activeProfile).getOrNull()
            ?: run {
                _snackbarMessages.tryEmit("Unable to resolve family policy")
                return
            }
        val draftBase = current.draftPolicy
        val hadDraft = draftBase != null
        val updated = transform(resolvedBase.copy(profileId = activeProfile))
        if (updated.profileId != activeProfile) {
            familyPolicyStateFlow.value = current.copy(
                errorMessage = "Policy profile does not match the active profile"
            )
            _snackbarMessages.tryEmit("Family policy profile does not match the active profile")
            return
        }
        val previousResolved = current.resolvedPolicy
        val previousDraft = current.draftPolicy
        // Optimistically reflect the change in memory so subsequent edits see it.
        val optimisticResolved = FamilyPolicyResolver.resolveForProfile(activeProfile, updated).getOrNull()
            ?: current.resolvedPolicy
        val optimisticDraft = if (hadDraft) {
            transform(draftBase!!.copy(profileId = activeProfile))
        } else {
            null
        }
        familyPolicyStateFlow.value = current.copy(
            resolvedPolicy = optimisticResolved,
            draftPolicy = optimisticDraft,
            isSaving = true,
            errorMessage = null
        )

        viewModelScope.launch {
            familyPolicySaveMutex.lock()
            try {
                val outcome = try {
                    familyPolicyRepository.savePolicy(updated)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (activeFamilyProfileId != activeProfile) return@launch
                outcome.onSuccess { saved ->
                    val latest = familyPolicyStateFlow.value
                    if (latest.activeProfileId == activeProfile) {
                        // Reconcile normalized saved values without overwriting newer edits.
                        val normalizedResolved = FamilyPolicyResolver.resolveForProfile(activeProfile, saved).getOrNull()
                        val nextResolved = if (latest.resolvedPolicy == optimisticResolved) {
                            normalizedResolved ?: latest.resolvedPolicy
                        } else {
                            latest.resolvedPolicy
                        }
                        // Simple settings never mutate the pending draft; preserve newer draft edits.
                        val nextDraft = latest.draftPolicy
                        familyPolicyStateFlow.value = latest.copy(
                            resolvedPolicy = nextResolved,
                            draftPolicy = nextDraft,
                            isSaving = false,
                            errorMessage = null
                        )
                    }
                    _snackbarMessages.tryEmit(
                        successMessage ?: "Family policy saved for $activeProfile"
                    )
                }.onFailure { error ->
                    val latest = familyPolicyStateFlow.value
                    if (latest.activeProfileId == activeProfile) {
                        // Merge with the latest state instead of replacing it.
                        val nextResolved = if (latest.resolvedPolicy == optimisticResolved) {
                            previousResolved
                        } else {
                            latest.resolvedPolicy
                        }
                        val nextDraft = if (latest.draftPolicy == optimisticDraft) {
                            previousDraft
                        } else {
                            latest.draftPolicy
                        }
                        familyPolicyStateFlow.value = latest.copy(
                            resolvedPolicy = nextResolved,
                            draftPolicy = nextDraft,
                            isSaving = false,
                            errorMessage = error.message ?: "Unable to save family policy"
                        )
                    }
                    _snackbarMessages.tryEmit(
                        error.message ?: "Unable to save family policy"
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                val latest = familyPolicyStateFlow.value
                if (latest.activeProfileId == activeProfile) {
                    val nextResolved = if (latest.resolvedPolicy == optimisticResolved) {
                        previousResolved
                    } else {
                        latest.resolvedPolicy
                    }
                    val nextDraft = if (latest.draftPolicy == optimisticDraft) {
                        previousDraft
                    } else {
                        latest.draftPolicy
                    }
                    familyPolicyStateFlow.value = latest.copy(
                        resolvedPolicy = nextResolved,
                        draftPolicy = nextDraft,
                        isSaving = false,
                        errorMessage = null
                    )
                }
                throw e
            } finally {
                val latest = familyPolicyStateFlow.value
                if (latest.activeProfileId == activeProfile) {
                    familyPolicyStateFlow.value = latest.copy(isSaving = false)
                }
                familyPolicySaveMutex.unlock()
            }
        }
    }

    fun setFamilySafeSearchMode(mode: SafeSearchMode) {
        applyFamilyPolicyImmediate(
            transform = { policy ->
                policy.copy(
                    safeSearchEnabled = mode != SafeSearchMode.OFF,
                    safeSearchMode = mode
                )
            },
            successMessage = "Safe Search set to ${mode.name.lowercase().replaceFirstChar { it.uppercase() }}"
        )
    }

    fun setFamilyYoutubeRestrictionMode(mode: YouTubeRestrictedMode) {
        applyFamilyPolicyImmediate(
            transform = { policy -> policy.copy(youtubeRestrictionMode = mode) },
            successMessage = "YouTube Restricted Mode set to ${mode.name.lowercase().replaceFirstChar { it.uppercase() }}"
        )
    }

    fun setFamilyAdultContentFiltering(config: AdultContentFilteringConfig) {
        applyFamilyPolicyImmediate(
            transform = { policy ->
                policy.copy(
                    adultContentFiltering = config.copy(
                        isEnabled = config.mode != AdultContentFilterMode.OFF
                    )
                )
            },
            successMessage = if (config.mode != AdultContentFilterMode.OFF) {
                "Adult Content Filtering enabled"
            } else {
                "Adult Content Filtering disabled"
            }
        )
    }

    fun setFamilyEnabledProviders(providerIds: Set<String>) {
        updateFamilyPolicyDraft { it.copy(enabledProviderIds = providerIds.toSortedSet()) }
    }

    fun setFamilyPolicyExceptions(exceptions: FamilyPolicyExceptions) {
        updateFamilyPolicyDraft { it.copy(exceptions = exceptions) }
    }

    fun discardFamilyPolicyDraft() {
        val current = familyPolicyStateFlow.value
        familyPolicyStateFlow.value = current.copy(draftPolicy = null, errorMessage = null)
    }

    private fun migrateLegacyFamilyPolicy(
        profileId: String,
        prefs: FirewallPreferencesState
    ): FamilyProtectionPolicy? {
        val base = FamilyPolicyValidator.defaultPolicy(profileId).getOrNull() ?: return null
        return base.copy(
            safeSearchEnabled = if (prefs.isSafeSearchEnabled) true else base.safeSearchEnabled,
            safeSearchMode = if (prefs.isSafeSearchEnabled) SafeSearchMode.STRICT else base.safeSearchMode,
            youtubeRestrictionMode = if (prefs.youtubeRestrictedMode != YouTubeRestrictedMode.OFF) {
                prefs.youtubeRestrictedMode
            } else {
                base.youtubeRestrictionMode
            }
        )
    }

    fun saveFamilyPolicy() {
        val draft = familyPolicyStateFlow.value.draftPolicy
        if (draft == null) {
            _snackbarMessages.tryEmit("No family policy changes to save")
            return
        }
        saveFamilyPolicy(draft)
    }

    fun saveFamilyPolicy(policy: FamilyProtectionPolicy) {
        viewModelScope.launch {
            familyPolicySaveMutex.lock()
            val activeProfile = activeFamilyProfileId
            try {
            if (policy.profileId != activeProfile) {
                val latest = familyPolicyStateFlow.value
                if (latest.activeProfileId == activeProfile) {
                    familyPolicyStateFlow.value = latest.copy(
                        errorMessage = "Policy profile does not match the active profile"
                    )
                }
                _snackbarMessages.tryEmit("Family policy profile does not match the active profile")
                return@launch
            }
            val before = familyPolicyStateFlow.value
            if (before.activeProfileId == activeProfile) {
                familyPolicyStateFlow.value = before.copy(
                    isSaving = true,
                    errorMessage = null
                )
            }
            val outcome = try {
                familyPolicyRepository.savePolicy(policy)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (activeFamilyProfileId != activeProfile) return@launch
            outcome.onSuccess { saved ->
                val resolved = FamilyPolicyResolver
                    .resolveForProfile(activeProfile, saved)
                    .getOrNull()
                val latest = familyPolicyStateFlow.value
                if (latest.activeProfileId == activeProfile) {
                    familyPolicyStateFlow.value = latest.copy(
                        resolvedPolicy = resolved ?: latest.resolvedPolicy,
                        draftPolicy = null,
                        isSaving = false,
                        errorMessage = null
                    )
                }
                _snackbarMessages.tryEmit("Family policy saved for $activeProfile")
            }.onFailure { error ->
                val latest = familyPolicyStateFlow.value
                if (latest.activeProfileId == activeProfile) {
                    familyPolicyStateFlow.value = latest.copy(
                        isSaving = false,
                        errorMessage = error.message ?: "Unable to save family policy"
                    )
                }
                _snackbarMessages.tryEmit(error.message ?: "Unable to save family policy")
            }
            } finally {
                val latest = familyPolicyStateFlow.value
                if (latest.activeProfileId == activeProfile) {
                    familyPolicyStateFlow.value = latest.copy(isSaving = false)
                }
                familyPolicySaveMutex.unlock()
            }
        }
    }

    fun allowDomainTemporarily(rawDomain: String, duration: TempAllowDuration) {
        viewModelScope.launch {
            val expiresAt = System.currentTimeMillis() + duration.durationMillis
            val result = repository.addWebsiteRule(
                rawDomain = rawDomain,
                isWhitelist = true,
                expiresAtMillis = expiresAt
            )
            result.onSuccess { domain ->
                _snackbarMessages.tryEmit("Temporarily allowed $domain (${duration.label})")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Enter a valid domain like example.com")
            }
        }
    }

    fun allowDomainPermanently(rawDomain: String) {
        viewModelScope.launch {
            val result = repository.addWebsiteRule(
                rawDomain = rawDomain,
                isWhitelist = true,
                expiresAtMillis = 0L
            )
            result.onSuccess { domain ->
                _snackbarMessages.tryEmit("Permanently allowed $domain")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Enter a valid domain like example.com")
            }
        }
    }

    fun blockDomainPermanently(rawDomain: String) {
        viewModelScope.launch {
            val result = repository.addWebsiteRule(
                rawDomain = rawDomain,
                isWhitelist = false,
                expiresAtMillis = 0L
            )
            result.onSuccess { domain ->
                if (uiState.value.preferences.websiteFilterMode == WebsiteFilterMode.OFF) {
                    preferences.setWebsiteFilterMode(WebsiteFilterMode.BLOCKLIST)
                }
                _snackbarMessages.tryEmit("Permanently blocked $domain")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Enter a valid domain like example.com")
            }
        }
    }

    fun reportFalsePositive(domain: String) {
        viewModelScope.launch {
            val res = repository.addWebsiteRule(
                rawDomain = domain,
                isWhitelist = true,
                expiresAtMillis = 0L
            )
            res.onSuccess { normalized ->
                _snackbarMessages.tryEmit("Reported false positive & allowed $normalized")
            }.onFailure {
                _snackbarMessages.tryEmit("Recorded false positive feedback for $domain")
            }
        }
    }

    fun importWebsiteRules(rawText: String, defaultIsWhitelist: Boolean = false) {
        viewModelScope.launch {
            val result = repository.importWebsiteRules(rawText, defaultIsWhitelist)
            result.onSuccess { count ->
                _snackbarMessages.tryEmit("Imported $count domain rule${if (count == 1) "" else "s"}")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Failed to import rules")
            }
        }
    }

    suspend fun exportWebsiteRulesText(): String = repository.exportWebsiteRulesText()

    suspend fun exportAdBlockBackupJson(): String = repository.exportAdBlockBackupJson()

    fun restoreAdBlockBackupJson(rawJson: String) {
        viewModelScope.launch {
            val result = repository.restoreAdBlockBackupJson(rawJson)
            result.onSuccess { count ->
                _snackbarMessages.tryEmit("Restored backup ($count rules + filter profile)")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Invalid AdBlock backup file")
            }
        }
    }

    fun notifyFilterLogAction(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun setStatusBarSpeedEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setStatusBarSpeedEnabled(enabled)
            if (enabled) {
                NetworkMonitorService.start(getApplication())
                _snackbarMessages.tryEmit("Status bar live speed icon enabled")
            } else {
                NetworkMonitorService.stop(getApplication())
                _snackbarMessages.tryEmit("Status bar live speed icon turned off")
            }
        }
    }

    fun onStatusBarSpeedPermissionDenied() {
        viewModelScope.launch {
            preferences.setStatusBarSpeedEnabled(false)
            _snackbarMessages.tryEmit("Notification permission is required to show speed in the status bar")
        }
    }

    fun onFirewallNotificationPermissionDenied() {
        _snackbarMessages.tryEmit(
            "Notification permission denied: firewall notification visibility and foreground-service notice may be limited"
        )
    }

    fun setStatusBarSpeedStyle(style: StatusBarSpeedStyle) {
        viewModelScope.launch {
            preferences.setStatusBarSpeedStyle(style)
            _snackbarMessages.tryEmit("Status bar style: ${style.title}")
        }
    }

    fun setShowStatusBarDailyUsage(show: Boolean) {
        viewModelScope.launch {
            preferences.setShowStatusBarDailyUsage(show)
        }
    }

    fun setLowPowerMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLowPowerMode(enabled)
        }
    }

    fun setIncludeBetaUpdates(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setIncludeBetaUpdates(enabled)
        }
    }

    fun resetLiveSessionStats() {
        SystemNetworkMonitor.resetSession(getApplication())
        _snackbarMessages.tryEmit("Reset live session speed & byte counters")
    }

    fun setExcludeFromRecents(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setExcludeFromRecents(enabled)
            BackgroundPowerHelper.applyExcludeFromRecents(getApplication(), enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "NetGate hidden from Recent Apps"
                else "NetGate visible in Recent Apps"
            )
        }
    }

    fun setHotspotProxyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setHotspotProxyEnabled(enabled)
            if (enabled) {
                HotspotProxyService.start(getApplication())
                val prefs = uiState.value.preferences.copy(hotspotProxyEnabled = true)
                HotspotProxyManager.startOrUpdate(getApplication(), prefs)
                _snackbarMessages.tryEmit(
                    "Hotspot Proxy started on port ${prefs.hotspotProxyPort}"
                )
            } else {
                HotspotProxyService.stop(getApplication())
                HotspotProxyManager.stop(getApplication())
                _snackbarMessages.tryEmit("Hotspot Proxy stopped")
            }
        }
    }

    fun setHotspotProxyPort(port: Int) {
        val valid = port.coerceIn(1024, 65535)
        if (valid == uiState.value.preferences.httpsProxyPort && uiState.value.preferences.isHttpsProxyEnabled) {
            _snackbarMessages.tryEmit("Port $valid is used by local SNI proxy — pick another (e.g. 8890)")
            return
        }
        viewModelScope.launch {
            preferences.setHotspotProxyPort(valid)
            _snackbarMessages.tryEmit("Hotspot proxy port set to $valid")
        }
    }

        fun setHotspotApplyNetGateFilters(enabled: Boolean) {
        hotspotActionsController.setHotspotApplyNetGateFilters(enabled)
    }

    fun toggleHotspotClientBlocked(clientIp: String, blocked: Boolean) {
        hotspotActionsController.toggleHotspotClientBlocked(clientIp, blocked)
    }

    fun setHotspotClientDataCap(clientIp: String, capBytes: Long) {
        hotspotActionsController.setHotspotClientDataCap(clientIp, capBytes)
    }

    fun setHotspotClientLabel(clientIp: String, label: String) {
        hotspotActionsController.setHotspotClientLabel(clientIp, label)
    }

    fun resetHotspotClientStats(clientIp: String) {
        hotspotActionsController.resetHotspotClientStats(clientIp)
    }

    fun clearAllHotspotStats() {
        hotspotActionsController.clearAllHotspotStats()
    }

    fun refreshHotspotEnvironment() {
        hotspotActionsController.refreshHotspotEnvironment()
    }

    fun notifyCopiedHotspotEndpoint(endpoint: String) {
        hotspotActionsController.notifyCopiedHotspotEndpoint(endpoint)
    }


    fun setGlobalWifiBlocked(blocked: Boolean) {
        viewModelScope.launch {
            WifiAutomationManager.setGlobalWifiLocked(
                context = getApplication(),
                locked = blocked,
                triggerReasonTitle = if (blocked) "Global Wi-Fi Lock Active" else null,
                triggerReasonBody = if (blocked) "All app Wi-Fi traffic is paused by NetGate." else null
            )
            _snackbarMessages.tryEmit(
                if (blocked) "Wi-Fi traffic locked across all apps"
                else "Wi-Fi traffic restored"
            )
        }
    }

    fun scheduleGlobalWifiTimer(minutes: Int) {
        viewModelScope.launch {
            val validMin = minutes.coerceIn(1, 720)
            WifiAutomationManager.scheduleWifiTimer(getApplication(), validMin)
            _snackbarMessages.tryEmit("Wi-Fi traffic will auto-lock in $validMin min")
        }
    }

    fun cancelGlobalWifiTimer() {
        viewModelScope.launch {
            WifiAutomationManager.cancelWifiTimer(getApplication())
            _snackbarMessages.tryEmit("Cancelled Wi-Fi countdown timer")
        }
    }

    fun setAutoBlockWifiOnIdle(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoBlockWifiOnIdle(enabled)
            if (!enabled) {
                WifiAutomationManager.resetIdleProgress()
            }
            _snackbarMessages.tryEmit(
                if (enabled) "Auto-lock Wi-Fi when idle enabled"
                else "Auto-lock Wi-Fi when idle turned off"
            )
        }
    }

    fun setAutoBlockWifiOnWifi(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoBlockWifiOnWifi(enabled)
            // Apply or hand the lock back immediately for the network the device is on right now.
            val app = getApplication<android.app.Application>()
            WifiAutomationManager.applyNetworkAutomationForNetwork(
                app,
                WifiAutomationManager.currentNetworkType(app)
            )
            _snackbarMessages.tryEmit(
                if (enabled) "Wi-Fi automation enabled — app Wi-Fi traffic pauses on Wi-Fi networks"
                else "Wi-Fi automation turned off"
            )
        }
    }

    fun setAutoBlockWifiIdleMinutes(minutes: Int) {
        viewModelScope.launch {
            preferences.setAutoBlockWifiIdleMinutes(minutes)
        }
    }

    fun setAutoBlockWifiOpenPanelNotify(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoBlockWifiOpenPanelNotify(enabled)
        }
    }

    fun selectVpnGuardSubTab(tab: VpnGuardSubTab) {
        vpnGuardSubTabFlow.value = tab
        when (tab) {
            VpnGuardSubTab.VPNGATE ->
                if (vpnGateServersFlow.value.isEmpty() && !isLoadingVpnGateFlow.value) refreshVpnGateServers()
            VpnGuardSubTab.RISEUP ->
                if (riseupServersFlow.value.isEmpty() && !isLoadingRiseupFlow.value) refreshRiseupServers()
            VpnGuardSubTab.PUBLIC_OPENVPN ->
                if (publicOpenVpnServersFlow.value.isEmpty() && !isLoadingPublicOpenVpnFlow.value) refreshPublicOpenVpnServers()
            else -> Unit
        }
    }

    fun selectVpnGuardProfile(profileId: String) {
        selectedVpnGuardProfileIdFlow.value = profileId
    }

    fun importWireGuardConfig(
        rawText: String,
        nameHint: String = "",
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet()
    ) {
        viewModelScope.launch {
            val isOpenVpn = OpenVpnConfigHelper.looksLikeOpenVpnConfig(rawText) ||
                nameHint.trim().endsWith(".ovpn", ignoreCase = true)
            val modeOverride = if (routingMode != VpnGuardRoutingMode.WHOLE_SYSTEM || targetPackages.isNotEmpty()) {
                routingMode
            } else {
                null
            }
            val pkgsOverride = if (targetPackages.isNotEmpty()) targetPackages else null
            val res = if (isOpenVpn) {
                OpenVpnConfigHelper.parseToProfile(
                    rawConfig = rawText,
                    nameHint = nameHint,
                    routingModeOverride = modeOverride,
                    targetPackagesOverride = pkgsOverride
                )
            } else {
                WireGuardConfigHelper.parseToProfile(
                    rawConfig = rawText,
                    nameHint = nameHint,
                    routingModeOverride = modeOverride,
                    targetPackagesOverride = pkgsOverride
                )
            }
            res.onSuccess { profile ->
                repository.saveVpnGuardProfile(profile)
                selectedVpnGuardProfileIdFlow.value = profile.id
                _snackbarMessages.tryEmit(
                    "Imported ${profile.protocol.label} profile ${profile.name} (${profile.routingMode.title})"
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Invalid WireGuard .conf or OpenVPN .ovpn file")
            }
        }
    }

    fun connectVpnGateServerDirect(server: com.aistudio.netgate.data.model.VpnGateServer) {
        viewModelScope.launch {
            val baseProfile = OpenVpnConfigHelper.fromVpnGateServer(server)
            val existing = uiState.value.vpnGuardState.profiles.firstOrNull { it.id == baseProfile.id }
            val profile = if (existing != null) {
                OpenVpnConfigHelper.fromVpnGateServer(
                    server = server,
                    routingMode = existing.routingMode,
                    targetPackages = existing.targetPackages
                )
            } else {
                baseProfile
            }
            repository.saveVpnGuardProfile(profile)
            selectedVpnGuardProfileIdFlow.value = profile.id
            connectVpnGuardProfile(profile)
        }
    }

    fun saveVpnGateServerProfile(server: com.aistudio.netgate.data.model.VpnGateServer) {
        viewModelScope.launch {
            val baseProfile = OpenVpnConfigHelper.fromVpnGateServer(server)
            val existing = uiState.value.vpnGuardState.profiles.firstOrNull { it.id == baseProfile.id }
            val profile = if (existing != null) {
                OpenVpnConfigHelper.fromVpnGateServer(
                    server = server,
                    routingMode = existing.routingMode,
                    targetPackages = existing.targetPackages
                )
            } else {
                baseProfile
            }
            repository.saveVpnGuardProfile(profile)
            selectedVpnGuardProfileIdFlow.value = profile.id
            _snackbarMessages.tryEmit("Saved ${profile.name} to WireGuard & OpenVPN profiles")
        }
    }

    internal var dnsResolverBenchmarkerForTesting: DnsResolverBenchmarker? = null
    internal var warpProfileFetcherForTesting: (suspend (String, VpnGuardRoutingMode, Set<String>) -> Result<VpnGuardProfile>)? = null
    internal var riseupProfileFetcherForTesting: (suspend () -> Result<List<VpnGuardProfile>>)? = null
    internal var protonProfileFetcherForTesting: (suspend (String, String) -> Result<List<VpnGuardProfile>>)? = null
    internal var communityProfileFetcherForTesting: (suspend () -> Result<List<VpnGuardProfile>>)? = null

    fun generateWarpProfile(
        profileName: String = "Cloudflare WARP",
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet(),
        autoConnect: Boolean = false
    ) {
        if (isGeneratingWarpFlow.value) return
        viewModelScope.launch {
            isGeneratingWarpFlow.value = true
            warpErrorFlow.value = null
            val result = warpProfileFetcherForTesting?.invoke(
                profileName.ifBlank { "Cloudflare WARP" },
                routingMode,
                targetPackages
            ) ?: WarpConfigGenerator.generateLiveWarpProfile(
                profileName = profileName.ifBlank { "Cloudflare WARP" },
                routingMode = routingMode,
                targetPackages = targetPackages
            )
            isGeneratingWarpFlow.value = false
            result.onSuccess { profile ->
                repository.saveVpnGuardProfile(profile)
                selectedVpnGuardProfileIdFlow.value = profile.id
                if (autoConnect) {
                    connectVpnGuardProfile(profile)
                } else {
                    _snackbarMessages.tryEmit("Generated Cloudflare WARP WireGuard .conf — ready to Connect or Download")
                }
            }.onFailure { err ->
                val message = err.message ?: "Unable to generate WARP config right now"
                warpErrorFlow.value = message
                _snackbarMessages.tryEmit(message)
            }
        }
    }

    fun fetchRiseupVpnProfiles() {
        if (isFetchingRiseupFlow.value) return
        viewModelScope.launch {
            isFetchingRiseupFlow.value = true
            riseupFetchErrorFlow.value = null
            val result = riseupProfileFetcherForTesting?.invoke()
                ?: LeapVpnClient.fetchProfiles(LeapVpnClient.RISEUP_PRESET)
            isFetchingRiseupFlow.value = false
            result.onSuccess { fetched ->
                saveAutoFetchedProfiles(fetched, "RiseupVPN")
            }.onFailure { err ->
                val message = err.message ?: "Unable to auto-fetch RiseupVPN profiles right now"
                riseupFetchErrorFlow.value = message
                _snackbarMessages.tryEmit(message)
            }
        }
    }

    fun fetchProtonFreeProfiles(username: String = "", password: String = "") {
        if (isFetchingProtonFlow.value) return
        viewModelScope.launch {
            isFetchingProtonFlow.value = true
            protonFetchErrorFlow.value = null
            val result = protonProfileFetcherForTesting?.invoke(username, password)
                ?: CommunityOvpnFeedClient.fetchProtonFreeProfiles(
                    username = username,
                    password = password
                )
            isFetchingProtonFlow.value = false
            result.onSuccess { fetched ->
                saveAutoFetchedProfiles(fetched, "Proton Free")
            }.onFailure { err ->
                val message = err.message ?: "Unable to auto-fetch Proton Free .ovpn configs right now"
                protonFetchErrorFlow.value = message
                _snackbarMessages.tryEmit(message)
            }
        }
    }

    fun fetchCommunityFreeOvpnProfiles() {
        if (isFetchingCommunityOvpnFlow.value) return
        viewModelScope.launch {
            isFetchingCommunityOvpnFlow.value = true
            communityOvpnFetchErrorFlow.value = null
            val result = communityProfileFetcherForTesting?.invoke()
                ?: CommunityOvpnFeedClient.fetchCommunityFreeProfiles()
            isFetchingCommunityOvpnFlow.value = false
            result.onSuccess { fetched ->
                saveAutoFetchedProfiles(fetched, "Public OpenVPN")
            }.onFailure { err ->
                val message = err.message ?: "Unable to auto-fetch public .ovpn configs right now"
                communityOvpnFetchErrorFlow.value = message
                _snackbarMessages.tryEmit(message)
            }
        }
    }

    private suspend fun saveAutoFetchedProfiles(
        fetched: List<VpnGuardProfile>,
        providerLabel: String
    ) {
        if (fetched.isEmpty()) return
        val existingById = uiState.value.vpnGuardState.profiles.associateBy { it.id }
        fetched.forEach { incoming ->
            val existing = existingById[incoming.id]
            val merged = if (existing != null) {
                incoming.copy(
                    routingMode = existing.routingMode,
                    targetPackages = existing.targetPackages,
                    lastConnectedAt = existing.lastConnectedAt
                )
            } else {
                incoming
            }
            repository.saveVpnGuardProfile(merged)
        }
        if (selectedVpnGuardProfileIdFlow.value == null) {
            selectedVpnGuardProfileIdFlow.value = fetched.first().id
        }
        _snackbarMessages.tryEmit(
            "Fetched ${fetched.size} $providerLabel profile${if (fetched.size == 1) "" else "s"} — check Quick Connect"
        )
    }

    fun generateWireGuardKeypairTemplate(profileName: String = "Custom WireGuard") {
        viewModelScope.launch {
            val (confText, pubKey) = WireGuardConfigHelper.generateTemplateConfig()
            val parsed = WireGuardConfigHelper.parseToProfile(
                rawConfig = confText,
                nameHint = profileName,
                providerHint = VpnGuardProviderType.CUSTOM_WIREGUARD
            )
            parsed.onSuccess { profile ->
                repository.saveVpnGuardProfile(profile)
                selectedVpnGuardProfileIdFlow.value = profile.id
                _snackbarMessages.tryEmit("Created new keypair profile (PubKey: ${pubKey.take(10)}…)")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Failed to create WireGuard template")
            }
        }
    }

    fun updateVpnGuardProfileRouting(
        profileId: String,
        routingMode: VpnGuardRoutingMode,
        targetPackages: Set<String>
    ) {
        viewModelScope.launch {
            if (routingMode != VpnGuardRoutingMode.WHOLE_SYSTEM && targetPackages.isEmpty()) {
                _snackbarMessages.tryEmit("Pick at least one app for ${routingMode.title}")
                return@launch
            }
            repository.updateVpnGuardRouting(profileId, routingMode, targetPackages)
            val updated = uiState.value.vpnGuardState.profiles.firstOrNull { it.id == profileId }
                ?.copy(routingMode = routingMode, targetPackages = targetPackages)
            val runtime = VpnGuardManager.runtimeState.value
            if (updated != null && runtime.activeProfileId == profileId && runtime.isConnectedOrConnecting) {
                VpnGuardManager.connect(getApplication(), updated)
                _snackbarMessages.tryEmit("Reconnected VPN Guard with ${routingMode.title}")
            } else {
                _snackbarMessages.tryEmit("Routing updated to ${routingMode.title}")
            }
        }
    }

    fun updateVpnGuardProfileCredentials(
        profileId: String,
        username: String,
        password: String
    ) {
        viewModelScope.launch {
            val ok = repository.updateVpnGuardProfileCredentials(profileId, username, password)
            if (ok) {
                _snackbarMessages.tryEmit("Credentials updated")
            } else {
                _snackbarMessages.tryEmit("Profile not found")
            }
        }
    }

    fun updateVpnGuardProfileRawConfig(profileId: String, rawConfig: String) {
        viewModelScope.launch {
            val ok = repository.updateVpnGuardProfileRawConfig(profileId, rawConfig)
            if (ok) {
                _snackbarMessages.tryEmit("Profile configuration updated")
            } else {
                _snackbarMessages.tryEmit("Profile not found")
            }
        }
    }

    fun migrateLegacyVpnGateProfiles(): kotlinx.coroutines.Job {
        return viewModelScope.launch {
            // The StateFlow may not yet have been initialized from SharedPreferences by the
            // init coroutine. Fall back to the authoritative persisted value so migration does
            // not silently skip the selected profile.
            val persistedSelected = selectedVpnGuardProfilePrefs.getString("selected_profile_id", null)
            val current = selectedVpnGuardProfileIdFlow.value ?: persistedSelected
            val mapping = repository.migrateLegacyVpnGateProfiles()
            val migrated = mapping[current]
            if (migrated != null) {
                selectedVpnGuardProfileIdFlow.value = migrated
                // Persist immediately; the init collector runs on a separate coroutine and may
                // complete after this job reports completion.
                selectedVpnGuardProfilePrefs.edit().putString("selected_profile_id", migrated).apply()
            }
        }
    }

    fun deleteVpnGuardProfile(profileId: String) {
        viewModelScope.launch {
            val runtime = VpnGuardManager.runtimeState.value
            if (runtime.activeProfileId == profileId && runtime.isConnectedOrConnecting) {
                VpnGuardManager.disconnect(getApplication(), restoreFirewallIfPaused = false)
            }
            repository.deleteVpnGuardProfile(profileId)
            _snackbarMessages.tryEmit("Removed VPN Guard profile")
        }
    }

    fun connectVpnGuardProfile(profile: VpnGuardProfile) {
        viewModelScope.launch {
            if (profile.routingMode != VpnGuardRoutingMode.WHOLE_SYSTEM && profile.targetPackages.isEmpty()) {
                _snackbarMessages.tryEmit("Select at least 1 app before connecting in ${profile.routingMode.title} mode")
                return@launch
            }
            val wasFirewallEnabled = uiState.value.preferences.isFirewallEnabled
            val result = VpnGuardManager.connect(getApplication(), profile)
            result.onSuccess {
                repository.markVpnGuardConnected(profile.id)
                val scopeMsg = when (profile.routingMode) {
                    VpnGuardRoutingMode.WHOLE_SYSTEM -> "Whole System"
                    VpnGuardRoutingMode.SELECTED_APPS -> "${profile.targetPackages.size} selected app(s)"
                    VpnGuardRoutingMode.EXCLUDE_APPS -> "All except ${profile.targetPackages.size} app(s)"
                }
                _snackbarMessages.tryEmit("VPN Guard connected (${profile.name} • $scopeMsg)")
            }.onFailure { err ->
                if (wasFirewallEnabled && android.net.VpnService.prepare(getApplication()) == null) {
                    // The service owns the persisted state; it writes true once it has actually started.
                    NetGateVpnService.startOrReload(getApplication())
                }
                _snackbarMessages.tryEmit(err.message ?: "VPN Guard connection failed")
            }
        }
    }

    fun disconnectVpnGuard(restoreFirewall: Boolean = false) {
        viewModelScope.launch {
            val shouldRestore = restoreFirewall ||
                VpnSessionCoordinator.instance.state.value.firewallRestorePending
            VpnGuardManager.disconnect(getApplication(), restoreFirewallIfPaused = shouldRestore)
            if (shouldRestore) {
                // The service owns the persisted firewall-enabled state: it writes true once it has
                // actually started again, so a failed restoration cannot leave a stale claim.
                _snackbarMessages.tryEmit("VPN Guard disconnected — NetGate Firewall restored")
            } else {
                _snackbarMessages.tryEmit("VPN Guard disconnected")
            }
        }
    }

    fun refreshVpnGateServers(force: Boolean = false) {
        if (isLoadingVpnGateFlow.value) return
        if (!force && vpnGateServersFlow.value.isNotEmpty() &&
            System.currentTimeMillis() - vpnGateLastFetchedAtFlow.value < 60_000L
        ) {
            return
        }
        viewModelScope.launch {
            isLoadingVpnGateFlow.value = true
            vpnGateErrorFlow.value = null
            val res = VpnGateClient.fetchLiveServers()
            isLoadingVpnGateFlow.value = false
            res.onSuccess { servers ->
                vpnGateServersFlow.value = servers
                vpnGateLastFetchedAtFlow.value = System.currentTimeMillis()
                viewModelScope.launch {
                    val current = selectedVpnGuardProfileIdFlow.value
                    val mapping = repository.migrateLegacyVpnGateProfiles()
                    val migrated = mapping[current]
                    if (migrated != null) {
                        selectedVpnGuardProfileIdFlow.value = migrated
                        selectedVpnGuardProfilePrefs.edit().putString("selected_profile_id", migrated).apply()
                    }
                }
                _snackbarMessages.tryEmit("Loaded ${servers.size} live VPNGate servers")
            }.onFailure { err ->
                vpnGateErrorFlow.value = err.message ?: "Failed to fetch live VPNGate servers"
            }
        }
    }

    fun setVpnGateSearchQuery(query: String) {
        vpnGateSearchQueryFlow.value = query
    }

    fun setVpnGateSortMode(mode: VpnGateSortMode) {
        vpnGateSortModeFlow.value = mode
    }

    fun refreshRiseupServers(force: Boolean = false) {
        if (isLoadingRiseupFlow.value) return
        if (!force && riseupServersFlow.value.isNotEmpty() &&
            System.currentTimeMillis() - riseupLastFetchedAtFlow.value < 60_000L
        ) {
            return
        }
        viewModelScope.launch {
            isLoadingRiseupFlow.value = true
            riseupErrorFlow.value = null
            val res = LeapVpnClient.fetchLiveServers(LeapVpnClient.RISEUP_PRESET)
            isLoadingRiseupFlow.value = false
            res.onSuccess { servers ->
                riseupServersFlow.value = servers
                riseupLastFetchedAtFlow.value = System.currentTimeMillis()
                _snackbarMessages.tryEmit("Loaded ${servers.size} live RiseupVPN gateways")
            }.onFailure { err ->
                riseupErrorFlow.value = err.message ?: "Failed to fetch live RiseupVPN gateways"
            }
        }
    }

    fun setRiseupSearchQuery(query: String) {
        riseupSearchQueryFlow.value = query
    }

    fun connectRiseupServerDirect(server: RemoteVpnServer) {
        connectRemoteServerDirect(server) { s, mode, pkgs ->
            LeapVpnClient.toProfile(s, mode, pkgs)
        }
    }

    fun saveRiseupServerProfile(server: RemoteVpnServer) {
        saveRemoteServerProfile(server) { s, mode, pkgs ->
            LeapVpnClient.toProfile(s, mode, pkgs)
        }
    }

    fun refreshPublicOpenVpnServers(force: Boolean = false) {
        if (isLoadingPublicOpenVpnFlow.value) return
        if (!force && publicOpenVpnServersFlow.value.isNotEmpty() &&
            System.currentTimeMillis() - publicOpenVpnLastFetchedAtFlow.value < 60_000L
        ) {
            return
        }
        viewModelScope.launch {
            isLoadingPublicOpenVpnFlow.value = true
            publicOpenVpnErrorFlow.value = null
            val res = CommunityOvpnFeedClient.fetchCommunityLiveServers()
            isLoadingPublicOpenVpnFlow.value = false
            res.onSuccess { servers ->
                publicOpenVpnServersFlow.value = servers
                publicOpenVpnLastFetchedAtFlow.value = System.currentTimeMillis()
                _snackbarMessages.tryEmit("Loaded ${servers.size} live Public OpenVPN servers")
            }.onFailure { err ->
                publicOpenVpnErrorFlow.value = err.message ?: "Failed to fetch live Public OpenVPN servers"
            }
        }
    }

    fun setPublicOpenVpnSearchQuery(query: String) {
        publicOpenVpnSearchQueryFlow.value = query
    }

    fun connectPublicOpenVpnServerDirect(server: RemoteVpnServer) {
        connectRemoteServerDirect(server) { s, mode, pkgs ->
            CommunityOvpnFeedClient.toProfile(s, mode, pkgs)
        }
    }

    fun savePublicOpenVpnServerProfile(server: RemoteVpnServer) {
        saveRemoteServerProfile(server) { s, mode, pkgs ->
            CommunityOvpnFeedClient.toProfile(s, mode, pkgs)
        }
    }

    private fun connectRemoteServerDirect(
        server: RemoteVpnServer,
        converter: (RemoteVpnServer, VpnGuardRoutingMode, Set<String>) -> Result<VpnGuardProfile>
    ) {
        viewModelScope.launch {
            val existing = uiState.value.vpnGuardState.profiles.firstOrNull { it.id == server.id }
            val routingMode = existing?.routingMode ?: VpnGuardRoutingMode.WHOLE_SYSTEM
            val targetPackages = existing?.targetPackages ?: emptySet()
            converter(server, routingMode, targetPackages).onSuccess { profile ->
                repository.saveVpnGuardProfile(profile)
                selectedVpnGuardProfileIdFlow.value = profile.id
                connectVpnGuardProfile(profile)
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to parse ${server.title}")
            }
        }
    }

    private fun saveRemoteServerProfile(
        server: RemoteVpnServer,
        converter: (RemoteVpnServer, VpnGuardRoutingMode, Set<String>) -> Result<VpnGuardProfile>
    ) {
        viewModelScope.launch {
            val existing = uiState.value.vpnGuardState.profiles.firstOrNull { it.id == server.id }
            val routingMode = existing?.routingMode ?: VpnGuardRoutingMode.WHOLE_SYSTEM
            val targetPackages = existing?.targetPackages ?: emptySet()
            converter(server, routingMode, targetPackages).onSuccess { profile ->
                repository.saveVpnGuardProfile(profile)
                selectedVpnGuardProfileIdFlow.value = profile.id
                _snackbarMessages.tryEmit("Saved ${profile.name} to WireGuard & OpenVPN profiles")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Unable to save ${server.title}")
            }
        }
    }

    private fun filterRemoteServers(servers: List<RemoteVpnServer>, queryLower: String): List<RemoteVpnServer> {
        if (queryLower.isEmpty()) return servers
        return servers.filter { server ->
            server.title.lowercase().contains(queryLower) ||
                server.hostOrIp.lowercase().contains(queryLower) ||
                server.endpointSummary.lowercase().contains(queryLower) ||
                server.subtitle.lowercase().contains(queryLower) ||
                server.countryShort.lowercase().contains(queryLower)
        }
    }

    fun notifyVpnGuardMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private fun formatCompactCount(count: Int): String {
        return when {
            count >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", count / 1_000.0)
            else -> count.toString()
        }
    }

    private data class BaseSnapshot(
        val managedApps: List<ManagedApp>,
        val filteredApps: List<ManagedApp>,
        val loading: Boolean,
        val prefs: FirewallPreferencesState,
        val vpnState: VpnRuntimeState
    )

    private data class InteractionSnapshot(
        val query: String,
        val filter: AppFilterMode,
        val selectionMode: Boolean,
        val selected: Set<String>,
        val inspected: String?
    )

    private data class DnsUiSnapshot(
        val dnsOpen: Boolean,
        val dnsProbeState: DnsProbeState,
        val dnsPingAllState: DnsResolverPingAllState,
        val dnsLeakTestState: DnsLeakTestState,
        val dnsCheckState: DnsCheckState
    )

    private data class DiagnosticsOverlaySnapshot(
        val appUpdateState: AppUpdateUiState,
        val isChangelogOpen: Boolean,
        val vpnDpiLogs: List<VpnDpiLogEntry>,
        val isVpnDpiLogsOpen: Boolean,
        val vpnDpiLogsInitialCategory: VpnDpiLogCategory
    )

    private data class SheetsSnapshot(
        val settingsOpen: Boolean,
        val connInfoOpen: Boolean,
        val dnsOpen: Boolean,
        val dnsProbeState: DnsProbeState,
        val dnsPingAllState: DnsResolverPingAllState,
        val dnsLeakTestState: DnsLeakTestState,
        val dnsCheckState: DnsCheckState,
        val speedTestOpen: Boolean,
        val speedTestState: SpeedTestState,
        val diagnostics: DiagnosticsOverlaySnapshot
    )

    private data class UsageControlsSnapshot(
        val hasAccess: Boolean,
        val syncing: Boolean,
        val timeRange: UsageTimeRange,
        val chartMode: UsageChartMode,
        val filterCategory: UsageFilterCategory
    )

    private data class UsageRepoSnapshot(
        val summary: DataUsageSummary,
        val rawRows: List<com.aistudio.netgate.data.local.AppTrafficWithRuleTuple>,
        val dailyHistory: List<DailyTrafficHistoryPoint>,
        val historicalTotals: HistoricalUsageTotals
    )

    private data class ProviderFetchFlags(
        val isGeneratingWarp: Boolean,
        val isFetchingRiseup: Boolean,
        val isFetchingProton: Boolean,
        val isFetchingCommunityOvpn: Boolean,
        val warpError: String? = null,
        val riseupFetchError: String? = null,
        val protonFetchError: String? = null,
        val communityOvpnFetchError: String? = null
    )

    private data class VpnGateSnapshot(
        val servers: List<VpnGateServer>,
        val isLoading: Boolean,
        val errorMessage: String?,
        val lastFetchedAt: Long,
        val searchQuery: String,
        val sortMode: VpnGateSortMode
    )

    private data class RemoteServerListSnapshot(
        val servers: List<RemoteVpnServer>,
        val isLoading: Boolean,
        val errorMessage: String?,
        val lastFetchedAt: Long,
        val searchQuery: String
    )

    private data class VpnGuardRemoteFeedsSnapshot(
        val vpnGate: VpnGateSnapshot,
        val riseup: RemoteServerListSnapshot,
        val publicOpenVpn: RemoteServerListSnapshot,
        val runtime: VpnGuardRuntimeState
    )

    private data class WebAndAdSnapshot(
        val websiteRules: List<WebsiteRuleItem>,
        val adLists: List<AdFilterListItem>,
        val isSyncingAds: Boolean,
        val analytics: AdAnalyticsSummary,
        val perfStats: AdEnginePerfStats
    )

    private data class TailSnapshot(
        val destination: AppDestination,
        val dataUsage: DataUsageUiState,
        val webAndAd: WebAndAdSnapshot,
        val hotspotProxyState: HotspotProxyRuntimeState,
        val wifiIdleStatus: WifiIdleStatus,
        val vpnGuardState: VpnGuardUiState,
        val familyProtectionState: FamilyProtectionUiState
    )

    private data class SiteControlsSnapshot(
        val subTab: DataUsageSubTab,
        val siteFilter: SiteTrafficFilter,
        val siteQuery: String,
        val countryFilter: String?,
        val showLive: Boolean
    )

    private data class SiteMonitorSnapshot(
        val live: List<SiteConnectionRecord>,
        val history: List<SiteConnectionRecord>,
        val controls: SiteControlsSnapshot,
        val auditReport: DeviceSecurityAuditReport,
        val wifiDiagnostics: WifiDiagnosticsUiState
    )
}

private fun Drawable.toSafeBitmap(targetSizePx: Int): Bitmap {
    if (this is BitmapDrawable && bitmap != null) {
        return if (bitmap.width == targetSizePx && bitmap.height == targetSizePx) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, targetSizePx, targetSizePx, true)
        }
    }
    val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap
}
