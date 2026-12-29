package com.aistudio.netgate.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.SniProxyPreset
import com.aistudio.netgate.data.model.TempAllowDuration
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.ui.components.AdAnalyticsDashboardCard
import com.aistudio.netgate.ui.components.BlockedActivityInspectorView
import com.aistudio.netgate.ui.components.AdBlockDiagnosticOverviewCard
import com.aistudio.netgate.ui.components.AdBlockerHeroCard
import com.aistudio.netgate.ui.components.AdFilterListRow
import com.aistudio.netgate.ui.components.AdUpstreamAndPassthroughCard
import com.aistudio.netgate.ui.components.EmptyWebsiteRulesCard
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import com.aistudio.netgate.ui.components.FrostedAlertDialog
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.SafeSearchAndYoutubeCard
import com.aistudio.netgate.ui.components.SmartProtectionProfileCard
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor
import com.aistudio.netgate.testcenter.runtime.runProtectionTestScenario
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import com.aistudio.netgate.ui.components.CoverageLayer
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.MiniBarSparkline
import com.aistudio.netgate.ui.components.ProportionalMeterBar
import com.aistudio.netgate.ui.components.StackedCoverageBar
import com.aistudio.netgate.ui.components.buildSparklineSeries
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep

@Composable
fun WebsiteBlockerContent(
    state: WebsiteBlockerUiState,
    allManagedApps: List<ManagedApp>,
    isFirewallActive: Boolean,
    connectionDetails: ConnectionDetails,
    loadIcon: suspend (String) -> ImageBitmap?,
    onSelectFilterMode: (WebsiteFilterMode) -> Unit,
    onAddWebsiteRule: (String, Boolean) -> Unit,
    onToggleWebsiteRuleEnabled: (String, Boolean) -> Unit,
    onDeleteWebsiteRule: (String) -> Unit,
    onClearWebsiteRules: (Boolean) -> Unit,
    onToggleBypassApp: (String) -> Unit,
    onClearBypassApps: () -> Unit,
    onToggleAdBlocker: (Boolean) -> Unit,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onSyncAdFilterLists: () -> Unit,
    familyProtectionState: FamilyProtectionUiState = FamilyProtectionUiState(),
    vpnRuntimeState: com.aistudio.netgate.service.VpnRuntimeState? = null,
    customAdRules: List<com.aistudio.netgate.data.local.AdCustomRuleEntity> = emptyList(),
    customAdRuleOperation: CustomAdRuleOperation? = null,
    onAddCustomAdRule: (String, String?, String?) -> Unit = { _, _, _ -> },
    onUpdateCustomAdRule: (com.aistudio.netgate.data.local.AdCustomRuleEntity) -> Unit = {},
    onToggleCustomAdRule: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteCustomAdRule: (String) -> Unit = {},
    onClearCustomAdRuleOperation: () -> Unit = {},
    onSetFamilySafeSearchMode: (com.aistudio.netgate.data.model.SafeSearchMode) -> Unit = {},
    onSetFamilyYoutubeRestrictionMode: (YouTubeRestrictedMode) -> Unit = {},
    onSetFamilyAdultContentFiltering: (AdultContentFilteringConfig) -> Unit = {},
    onSetFamilyEnabledProviders: (Set<String>) -> Unit = {},
    onSetFamilyPolicyExceptions: (com.aistudio.netgate.data.model.FamilyPolicyExceptions) -> Unit = {},
    onDiscardFamilyPolicyDraft: () -> Unit = {},
    onSaveFamilyPolicy: () -> Unit = {},
    onToggleYoutubeAdBlock: (Boolean) -> Unit = {},
    onToggleEssentialPassthrough: (Boolean) -> Unit,
    onToggleUseDohUpstream: (Boolean) -> Unit,
    onToggleHttpsProxy: (Boolean) -> Unit,
    onSelectProxyPort: (Int) -> Unit,
    onToggleProxyStripTracking: (Boolean) -> Unit,
    onToggleSafeSearch: (Boolean) -> Unit,
    onSelectYoutubeMode: (YouTubeRestrictedMode) -> Unit,
    onSelectSniPreset: (SniProxyPreset) -> Unit,
    onSaveCustomSniProxy: (host: String, port: Int) -> Unit,
    onSelectDpiMode: (DpiBypassMode) -> Unit,
    onSelectDpiChunkSize: (Int) -> Unit,
    onToggleDpiIdleKeepAlive: (Boolean) -> Unit,
    onToggleBlockQuic: (Boolean) -> Unit,
    onToggleAntiDnsPoison: (Boolean) -> Unit,
    onSelectDnsTransportMode: (DnsTransportMode) -> Unit,
    onFlushDpiCache: () -> Unit,
    onAddCustomAdFilterList: (title: String, url: String, category: String) -> Unit,
    onDeleteCustomAdFilterList: (String) -> Unit,
    onCopiedProxyEndpoint: (String) -> Unit,
    onClearDnsLogs: () -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onOpenDnsProtection: () -> Unit,
    onOpenDpiLogs: () -> Unit = {},
    onSelectSmartProtectionProfile: (SmartProtectionProfile) -> Unit = {},
    onAllowDomainTemporarily: (domain: String, duration: TempAllowDuration) -> Unit = { _, _ -> },
    onAllowDomainPermanently: (domain: String) -> Unit = {},
    onBlockDomainPermanently: (domain: String) -> Unit = {},
    onReportFalsePositive: (domain: String) -> Unit = {},
    onImportWebsiteRules: (rawText: String, defaultIsWhitelist: Boolean) -> Unit = { _, _ -> },
    onExportWebsiteRules: suspend () -> String = { "" },
    onExportBackupJson: suspend () -> String = { "" },
    onRestoreBackupJson: (rawJson: String) -> Unit = {},
    onNotifyCopied: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(AdBlockerTab.DASHBOARD) }
    var advancedDestination by rememberSaveable { mutableStateOf(AdvancedDestination.HOME) }
    var isAddFilterDialogOpen by rememberSaveable { mutableStateOf(false) }
    var isBlockedActivityInspectorOpen by rememberSaveable { mutableStateOf(false) }
    var filterListsExpanded by rememberSaveable { mutableStateOf(false) }
    val testCenterScope = rememberCoroutineScope()
    var testCenterRunStates by remember { mutableStateOf<Map<String, ProtectionTestRunState>>(emptyMap()) }
    var testCenterRunningId by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = isBlockedActivityInspectorOpen || selectedTab != AdBlockerTab.DASHBOARD || advancedDestination != AdvancedDestination.HOME) {
        if (isBlockedActivityInspectorOpen) {
            isBlockedActivityInspectorOpen = false
        } else if (advancedDestination != AdvancedDestination.HOME) {
            advancedDestination = AdvancedDestination.HOME
        } else {
            selectedTab = AdBlockerTab.DASHBOARD
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("website_blocker_screen")
    ) {
        val isWide = maxWidth >= 800.dp
        val listBottomPadding = if (isWide) 24.dp else rememberBottomNavClearancePadding()
        val sidePadding = if (isWide) 20.dp else 16.dp

        Column(modifier = Modifier.fillMaxSize()) {
            AdBlockerTopPillTabs(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sidePadding, vertical = 6.dp)
            )

            val effectivePriority = LocalEffectivePerformancePriority.current
            val reducedMotion = LocalReducedMotion.current
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (reducedMotion) {
                        (EnterTransition.None togetherWith ExitTransition.None)
                            .using(SizeTransform(clip = false))
                    } else {
                        val forward = AdBlockerTab.entries.indexOf(targetState) >=
                            AdBlockerTab.entries.indexOf(initialState)
                        val enterDuration = MotionTokens.screenDurationMillis(effectivePriority, reducedMotion)
                        val fadeEnter = (enterDuration * 0.82f).toInt().coerceAtLeast(80)
                        val exitDuration = (enterDuration * 0.78f).toInt().coerceAtLeast(70)
                        val enter = slideInHorizontally(
                            animationSpec = tween(enterDuration, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> if (forward) fullWidth / 6 else -fullWidth / 6 }
                        ) + fadeIn(tween(fadeEnter, easing = FastOutSlowInEasing))
                        val exit = slideOutHorizontally(
                            animationSpec = tween(exitDuration, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> if (forward) -fullWidth / 8 else fullWidth / 8 }
                        ) + fadeOut(tween((exitDuration * 0.78f).toInt().coerceAtLeast(60), easing = FastOutSlowInEasing))
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    }
                },
                label = "ad_blocker_tab_transition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { currentTab ->
                when (currentTab) {
                    AdBlockerTab.DASHBOARD -> {
                        AdBlockerDashboardTab(
                            state = state,
                            isFirewallActive = isFirewallActive,
                            familyProtectionState = familyProtectionState,
                            filterListsExpanded = filterListsExpanded,
                            isWide = isWide,
                            sidePadding = sidePadding,
                            listBottomPadding = listBottomPadding,
                            onToggleAdBlocker = onToggleAdBlocker,
                            onSyncAdFilterLists = onSyncAdFilterLists,
                            onToggleEssentialPassthrough = onToggleEssentialPassthrough,
                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                            onRequestEnableFirewall = onRequestEnableFirewall,
                            onToggleAdFilterList = onToggleAdFilterList,
                            onOpenAddCustomFilterDialog = { isAddFilterDialogOpen = true },
                            onDeleteCustomAdFilterList = onDeleteCustomAdFilterList,
                            onSelectSmartProtectionProfile = onSelectSmartProtectionProfile,
                            onToggleFilterListsExpanded = { filterListsExpanded = !filterListsExpanded },
                            onOpenPerAppAdBlocking = { selectedTab = AdBlockerTab.ADVANCED; advancedDestination = AdvancedDestination.PER_APP },
                            onOpenAdvanced = { selectedTab = AdBlockerTab.ADVANCED; advancedDestination = AdvancedDestination.HOME },
                            onOpenAnalytics = { selectedTab = AdBlockerTab.ANALYTICS },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    AdBlockerTab.ADVANCED -> {
                        AdBlockerAdvancedTab(
                            state = state,
                            allManagedApps = allManagedApps,
                            isFirewallActive = isFirewallActive,
                            loadIcon = loadIcon,
                            familyProtectionState = familyProtectionState,
                            customAdRules = customAdRules,
                            customAdRuleOperation = customAdRuleOperation,
                            advancedDestination = advancedDestination,
                            onAdvancedDestinationChange = { advancedDestination = it },
                            isWide = isWide,
                            sidePadding = sidePadding,
                            listBottomPadding = listBottomPadding,
                            onOpenPerApp = { advancedDestination = AdvancedDestination.PER_APP },
                            onOpenFilterLists = { advancedDestination = AdvancedDestination.FILTER_LISTS },
                            onToggleAdBlocker = onToggleAdBlocker,
                            onToggleAdFilterList = onToggleAdFilterList,
                            onSyncAdFilterLists = onSyncAdFilterLists,
                            onAddCustomAdFilterList = onAddCustomAdFilterList,
                            onDeleteCustomAdFilterList = onDeleteCustomAdFilterList,
                            onAddCustomAdRule = onAddCustomAdRule,
                            onUpdateCustomAdRule = onUpdateCustomAdRule,
                            onToggleCustomAdRule = onToggleCustomAdRule,
                            onDeleteCustomAdRule = onDeleteCustomAdRule,
                            onClearCustomAdRuleOperation = onClearCustomAdRuleOperation,
                            onSetFamilySafeSearchMode = onSetFamilySafeSearchMode,
                            onSetFamilyYoutubeRestrictionMode = onSetFamilyYoutubeRestrictionMode,
                            onSetFamilyAdultContentFiltering = onSetFamilyAdultContentFiltering,
                            onSetFamilyEnabledProviders = onSetFamilyEnabledProviders,
                            onSetFamilyPolicyExceptions = onSetFamilyPolicyExceptions,
                            onDiscardFamilyPolicyDraft = onDiscardFamilyPolicyDraft,
                            onSaveFamilyPolicy = onSaveFamilyPolicy,
                            onToggleYoutubeAdBlock = onToggleYoutubeAdBlock,
                            onToggleEssentialPassthrough = onToggleEssentialPassthrough,
                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                            onToggleHttpsProxy = onToggleHttpsProxy,
                            onSelectProxyPort = onSelectProxyPort,
                            onToggleProxyStripTracking = onToggleProxyStripTracking,
                            onToggleSafeSearch = onToggleSafeSearch,
                            onSelectYoutubeMode = onSelectYoutubeMode,
                            onSelectSniPreset = onSelectSniPreset,
                            onSaveCustomSniProxy = onSaveCustomSniProxy,
                            onSelectDpiMode = onSelectDpiMode,
                            onSelectDpiChunkSize = onSelectDpiChunkSize,
                            onToggleDpiIdleKeepAlive = onToggleDpiIdleKeepAlive,
                            onToggleBlockQuic = onToggleBlockQuic,
                            onToggleAntiDnsPoison = onToggleAntiDnsPoison,
                            onSelectDnsTransportMode = onSelectDnsTransportMode,
                            onFlushDpiCache = onFlushDpiCache,
                            onClearDnsLogs = onClearDnsLogs,
                            onOpenDnsProtection = onOpenDnsProtection,
                            onOpenDpiLogs = onOpenDpiLogs,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    AdBlockerTab.ANALYTICS -> {
                        AdBlockerAnalyticsTab(
                            state = state,
                            isFirewallActive = isFirewallActive,
                            loadIcon = loadIcon,
                            vpnRuntimeState = vpnRuntimeState,
                            isBlockedActivityInspectorOpen = isBlockedActivityInspectorOpen,
                            sidePadding = sidePadding,
                            listBottomPadding = listBottomPadding,
                            onOpenBlockedActivity = { isBlockedActivityInspectorOpen = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    AdBlockerTab.TEST_CENTER -> {
                        AdBlockerTestCenterTab(
                            state = state,
                            isFirewallActive = isFirewallActive,
                            vpnRuntimeState = vpnRuntimeState,
                            familyProtectionState = familyProtectionState,
                            customAdRules = customAdRules,
                            testCenterRunStates = testCenterRunStates,
                            testCenterRunningId = testCenterRunningId,
                            onRunScenario = { scenarioId ->
                                if (ProtectionTestExecutor.isExecutable(scenarioId) && testCenterRunningId == null) {
                                    testCenterRunningId = scenarioId
                                    testCenterScope.launch {
                                        try {
                                            val outcome = runProtectionTestScenario(scenarioId, familyProtectionState)
                                            testCenterRunStates = testCenterRunStates + (scenarioId to outcome)
                                        } finally {
                                            if (testCenterRunningId == scenarioId) testCenterRunningId = null
                                        }
                                    }
                                }
                            },
                            onBack = { selectedTab = AdBlockerTab.DASHBOARD },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    if (isBlockedActivityInspectorOpen) {
        BlockedActivityInspectorView(
            analytics = state.analytics,
            isThreatShieldActive = isFirewallActive && state.isAdBlockerEnabled,
            loadIcon = loadIcon,
            onCollapse = { isBlockedActivityInspectorOpen = false }
        )
    }

    if (isAddFilterDialogOpen) {
        AddCustomFilterListDialog(
            onDismiss = { isAddFilterDialogOpen = false },
            onConfirm = { title, url, category ->
                onAddCustomAdFilterList(title, url, category)
                isAddFilterDialogOpen = false
            }
        )
    }
}

