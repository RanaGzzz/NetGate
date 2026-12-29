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

enum class AdBlockerTab(val label: String) {
    DASHBOARD("Dashboard"),
    ADVANCED("Advanced"),
    ANALYTICS("Analytics"),
    TEST_CENTER("Protection Test Center")
}

enum class AdvancedDestination { HOME, PER_APP, FILTER_LISTS }

@Suppress("UNUSED_PARAMETER")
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
                        if (isWide) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("ad_blocker_dashboard_list"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp)
                                ) {
                                    item(key = "ad_blocker_card") {
                                        AdBlockerHeroCard(
                                            state = state,
                                            isFirewallActive = isFirewallActive,
                                            onToggleAdBlocker = onToggleAdBlocker,
                                            onSyncFilterLists = onSyncAdFilterLists,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onRequestEnableFirewall = onRequestEnableFirewall,
                                            showUpstreamAndPassthroughInHero = false
                                        )
                                    }
                                    item(key = "ad_blocker_kpi_bento") {
                                        DashboardKpiBentoStrip(
                                            blockedTimestamps = state.analytics.blockedTimestamps,
                                            enabledLists = state.adFilterLists.count { it.isEnabled },
                                            totalLists = state.adFilterLists.size
                                        )
                                    }
                                    item(key = "family_protection_summary_card") {
                                        FamilyProtectionSummaryCard(
                                            familyState = familyProtectionState,
                                            modifier = Modifier.testTag("family_protection_summary_card")
                                        )
                                    }
                                    item(key = "ad_upstream_passthrough_card") {
                                        AdUpstreamAndPassthroughCard(
                                            upstreamTitle = state.selectedUpstreamDns.title,
                                            useDohUpstream = state.useDohUpstream,
                                            isEssentialPassthroughEnabled = state.isEssentialPassthroughEnabled,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough
                                        )
                                    }
                                    item(key = "dashboard_filter_lists_toggle") {
                                        FilterListsToggleCard(
                                            expanded = filterListsExpanded,
                                            enabledCount = state.adFilterLists.count { it.isEnabled },
                                            totalCount = state.adFilterLists.size,
                                            onToggle = { filterListsExpanded = !filterListsExpanded }
                                        )
                                    }
                                    if (filterListsExpanded) {
                                        item(key = "dashboard_ad_lists_header") {
                                            AdListsHeaderRow(
                                                enabledCount = state.adFilterLists.count { it.isEnabled },
                                                onSyncAll = onSyncAdFilterLists
                                            )
                                        }
                                        adFilterSectionItems(
                                            adFilterLists = state.adFilterLists,
                                            onToggleAdFilterList = onToggleAdFilterList,
                                            onOpenAddCustomFilterDialog = { isAddFilterDialogOpen = true },
                                            onDeleteCustomAdFilterList = onDeleteCustomAdFilterList
                                        )
                                    }
                                }
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp)
                                ) {
                                    item(key = "smart_protection_profile_card") {
                                        SmartProtectionProfileCard(
                                            currentProfile = state.smartProtectionProfile,
                                            onSelectProfile = onSelectSmartProtectionProfile
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 680.dp)
                                        .align(Alignment.TopCenter)
                                        .testTag("ad_blocker_dashboard_list"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 8.dp,
                                        bottom = listBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "ad_blocker_card") {
                                        AdBlockerHeroCard(
                                            state = state,
                                            isFirewallActive = isFirewallActive,
                                            onToggleAdBlocker = onToggleAdBlocker,
                                            onSyncFilterLists = onSyncAdFilterLists,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onRequestEnableFirewall = onRequestEnableFirewall,
                                            showUpstreamAndPassthroughInHero = false
                                        )
                                    }
                                    item(key = "ad_blocker_kpi_bento") {
                                        DashboardKpiBentoStrip(
                                            blockedTimestamps = state.analytics.blockedTimestamps,
                                            enabledLists = state.adFilterLists.count { it.isEnabled },
                                            totalLists = state.adFilterLists.size
                                        )
                                    }
                                    item(key = "family_protection_summary_card") {
                                        FamilyProtectionSummaryCard(
                                            familyState = familyProtectionState,
                                            modifier = Modifier.testTag("family_protection_summary_card")
                                        )
                                    }
                                    item(key = "ad_upstream_passthrough_card") {
                                        AdUpstreamAndPassthroughCard(
                                            upstreamTitle = state.selectedUpstreamDns.title,
                                            useDohUpstream = state.useDohUpstream,
                                            isEssentialPassthroughEnabled = state.isEssentialPassthroughEnabled,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough
                                        )
                                    }
                                    item(key = "smart_protection_profile_card") {
                                        SmartProtectionProfileCard(
                                            currentProfile = state.smartProtectionProfile,
                                            onSelectProfile = onSelectSmartProtectionProfile
                                        )
                                    }
                                    item(key = "dashboard_filter_lists_toggle") {
                                        FilterListsToggleCard(
                                            expanded = filterListsExpanded,
                                            enabledCount = state.adFilterLists.count { it.isEnabled },
                                            totalCount = state.adFilterLists.size,
                                            onToggle = { filterListsExpanded = !filterListsExpanded }
                                        )
                                    }
                                    if (filterListsExpanded) {
                                        item(key = "dashboard_ad_lists_header") {
                                            AdListsHeaderRow(
                                                enabledCount = state.adFilterLists.count { it.isEnabled },
                                                onSyncAll = onSyncAdFilterLists
                                            )
                                        }
                                        adFilterSectionItems(
                                            adFilterLists = state.adFilterLists,
                                            onToggleAdFilterList = onToggleAdFilterList,
                                            onOpenAddCustomFilterDialog = { isAddFilterDialogOpen = true },
                                            onDeleteCustomAdFilterList = onDeleteCustomAdFilterList
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AdBlockerTab.ADVANCED -> {
                        if (advancedDestination == AdvancedDestination.PER_APP) {
                            PerAppAdBlockContent(
                                installedApps = allManagedApps,
                                customAdRules = customAdRules,
                                loadIcon = loadIcon,
                                onAddCustomAdRule = onAddCustomAdRule,
                                onUpdateCustomAdRule = onUpdateCustomAdRule,
                                onToggleCustomAdRule = onToggleCustomAdRule,
                                onDeleteCustomAdRule = onDeleteCustomAdRule,
                                onClearCustomAdRuleOperation = onClearCustomAdRuleOperation,
                                customAdRuleOperation = customAdRuleOperation,
                                onBack = { advancedDestination = AdvancedDestination.HOME },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (advancedDestination == AdvancedDestination.FILTER_LISTS) {
                            FilterListManagementContent(
                                state = state,
                                onToggleAdFilterList = onToggleAdFilterList,
                                onSyncAdFilterLists = onSyncAdFilterLists,
                                onAddCustomAdFilterList = onAddCustomAdFilterList,
                                onDeleteCustomAdFilterList = onDeleteCustomAdFilterList,
                                onBack = { advancedDestination = AdvancedDestination.HOME },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                        val hasUnsavedFamilyPolicy = familyProtectionState.draftPolicy != null
                        val isDark = LocalIsDarkTheme.current
                        val barAccent = if (isDark) WifiAccent else WifiAccentDeep
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp)
                                    .align(Alignment.TopCenter)
                                    .testTag("ad_blocker_advanced_list"),
                                contentPadding = PaddingValues(
                                    start = sidePadding,
                                    end = sidePadding,
                                    top = 8.dp,
                                    bottom = listBottomPadding + if (hasUnsavedFamilyPolicy) 76.dp else 0.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isWide) {
                                    item(key = "advanced_top_bento") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(modifier = Modifier.weight(1.1f)) {
                                                ProtectionCoverageMatrixCard(
                                                    familyState = familyProtectionState,
                                                    isFirewallActive = isFirewallActive,
                                                    isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                                    enabledCustomRuleCount = customAdRules.count { it.isEnabled }
                                                )
                                            }
                                            Box(modifier = Modifier.weight(0.9f)) {
                                                FrostedSurface(
                                                    shape = RoundedCornerShape(20.dp),
                                                    borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "Filter Lists",
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = if (state.isSyncingAdLists) {
                                                                "Refreshing filter lists..."
                                                            } else if (state.adFilterSyncError != null) {
                                                                state.adFilterSyncError
                                                            } else if (state.adFilterLists.isEmpty()) {
                                                                "No filter lists available."
                                                            } else if (!isFirewallActive) {
                                                                "Configured only. Firewall is inactive."
                                                            } else {
                                                                "${state.adFilterLists.count { it.isEnabled }} of ${state.adFilterLists.size} enabled"
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = if (state.adFilterSyncError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        if (state.skippedFilterListCount > 0) {
                                                            Text(
                                                                text = "${state.skippedFilterListCount} list(s) skipped due to memory limits.",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        OutlinedButton(
                                                            onClick = { advancedDestination = AdvancedDestination.FILTER_LISTS },
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text("Manage Filter Lists")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    item(key = "protection_coverage_matrix_card") {
                                        ProtectionCoverageMatrixCard(
                                            familyState = familyProtectionState,
                                            isFirewallActive = isFirewallActive,
                                            isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                            enabledCustomRuleCount = customAdRules.count { it.isEnabled }
                                        )
                                    }
                                    item(key = "advanced_filter_lists_entry") {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            OutlinedButton(
                                                onClick = { advancedDestination = AdvancedDestination.FILTER_LISTS },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Manage Filter Lists")
                                            }
                                            Text(
                                                text = if (state.isSyncingAdLists) {
                                                    "Refreshing filter lists..."
                                                } else if (state.adFilterSyncError != null) {
                                                    state.adFilterSyncError
                                                } else if (state.adFilterLists.isEmpty()) {
                                                    "No filter lists available."
                                                } else if (!isFirewallActive) {
                                                    "Configured only. Firewall is inactive."
                                                } else {
                                                    "${state.adFilterLists.count { it.isEnabled }} of ${state.adFilterLists.size} enabled"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (state.adFilterSyncError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (state.skippedFilterListCount > 0) {
                                                Text(
                                                    text = "${state.skippedFilterListCount} list(s) skipped due to memory limits.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                item(key = "search_protection_card") {
                                    SearchProtectionCard(
                                        familyState = familyProtectionState,
                                        adultLists = state.adFilterLists.filter { it.category == "Adult" },
                                        isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                        onSetSafeSearchMode = onSetFamilySafeSearchMode,
                                        onSetYoutubeMode = onSetFamilyYoutubeRestrictionMode,
                                        onSetAdultConfig = onSetFamilyAdultContentFiltering,
                                        onToggleProvider = { id, enabled ->
                                            val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                            val ids = current?.enabledProviderIds ?: emptySet()
                                            onSetFamilyEnabledProviders(if (enabled) ids + id else ids - id)
                                        },
                                        onToggleExcludedProvider = { id, excluded ->
                                            val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                            val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                            val next = if (excluded) currentExceptions.excludedProviderIds + id else currentExceptions.excludedProviderIds - id
                                            onSetFamilyPolicyExceptions(currentExceptions.copy(excludedProviderIds = next))
                                        },
                                        onSetExceptionDomains = { domains ->
                                            val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                            val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                            onSetFamilyPolicyExceptions(currentExceptions.copy(allowedDomains = domains))
                                        },
                                        onToggleYoutubeAdBlock = onToggleYoutubeAdBlock,
                                        onSyncAdFilterLists = onSyncAdFilterLists,
                                        onSave = onSaveFamilyPolicy,
                                        onDiscard = onDiscardFamilyPolicyDraft,
                                        showInlineSaveBar = false
                                    )
                                }
                                item(key = "content_protection_card") {
                                    ContentProtectionCard(
                                        familyState = familyProtectionState,
                                        adultLists = state.adFilterLists.filter { it.category == "Adult" },
                                        isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                        onSetSafeSearchMode = onSetFamilySafeSearchMode,
                                        onSetYoutubeMode = onSetFamilyYoutubeRestrictionMode,
                                        onSetAdultConfig = onSetFamilyAdultContentFiltering,
                                        onToggleProvider = { id, enabled ->
                                            val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                            val ids = current?.enabledProviderIds ?: emptySet()
                                            onSetFamilyEnabledProviders(if (enabled) ids + id else ids - id)
                                        },
                                        onToggleExcludedProvider = { id, excluded ->
                                            val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                            val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                            val next = if (excluded) currentExceptions.excludedProviderIds + id else currentExceptions.excludedProviderIds - id
                                            onSetFamilyPolicyExceptions(currentExceptions.copy(excludedProviderIds = next))
                                        },
                                        onSetExceptionDomains = { domains ->
                                            val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                            val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                            onSetFamilyPolicyExceptions(currentExceptions.copy(allowedDomains = domains))
                                        },
                                        onToggleYoutubeAdBlock = onToggleYoutubeAdBlock,
                                        onSyncAdFilterLists = onSyncAdFilterLists,
                                        onSave = onSaveFamilyPolicy,
                                        onDiscard = onDiscardFamilyPolicyDraft,
                                        showInlineSaveBar = false
                                    )
                                }
                                item(key = "per_app_adblock_entry") {
                                    OutlinedButton(
                                        onClick = { advancedDestination = AdvancedDestination.PER_APP },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Manage Per-App AdBlocking")
                                    }
                                }
                                item(key = "custom_ad_rules_card") {
                                    CustomAdRulesCard(
                                        rules = customAdRules,
                                        installedApps = allManagedApps.map {
                                            com.aistudio.netgate.data.model.InstalledAppInfo(
                                                packageName = it.packageName,
                                                appName = it.appName,
                                                isSystemApp = it.isSystemApp,
                                                hasInternetPermission = it.hasInternetPermission
                                            )
                                        },
                                        activeProfileId = familyProtectionState.activeProfileId,
                                        operation = customAdRuleOperation,
                                        onAdd = { ruleType, domain, appPackage ->
                                            onAddCustomAdRule(ruleType, domain, appPackage)
                                        },
                                        onUpdate = onUpdateCustomAdRule,
                                        onToggle = onToggleCustomAdRule,
                                        onDelete = onDeleteCustomAdRule,
                                        onClearOperation = onClearCustomAdRuleOperation
                                    )
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = hasUnsavedFamilyPolicy,
                                enter = fadeIn() + slideInVertically { it / 2 },
                                exit = fadeOut() + slideOutVertically { it / 2 },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .widthIn(max = 760.dp)
                                    .padding(
                                        start = sidePadding,
                                        end = sidePadding,
                                        bottom = (listBottomPadding - 8.dp).coerceAtLeast(12.dp)
                                    )
                            ) {
                                UnsavedPolicyBarContent(
                                    accent = barAccent,
                                    isDark = isDark,
                                    onDiscard = onDiscardFamilyPolicyDraft,
                                    onSave = onSaveFamilyPolicy,
                                    isSaving = familyProtectionState.isSaving,
                                    modifier = Modifier.testTag("floating_unsaved_policy_bar")
                                )
                            }
                        }
                        } // close else (HOME)
                    }
                    AdBlockerTab.ANALYTICS -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp)
                                    .align(Alignment.TopCenter)
                                    .testTag("ad_blocker_analytics_list"),
                                contentPadding = PaddingValues(
                                    start = sidePadding,
                                    end = sidePadding,
                                    top = 8.dp,
                                    bottom = listBottomPadding
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!isBlockedActivityInspectorOpen) {
                                    item(key = "protection_insights_dashboard") {
                                        com.aistudio.netgate.ui.components.ProtectionInsightsDashboard(
                                            analytics = state.analytics,
                                            isThreatShieldActive = isFirewallActive && state.isAdBlockerEnabled,
                                            loadIcon = loadIcon,
                                            vpnRuntimeState = vpnRuntimeState,
                                            onOpenBlockedActivity = { isBlockedActivityInspectorOpen = true }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    AdBlockerTab.TEST_CENTER -> {
                        val runningId = testCenterRunningId
                        val testCenterState = buildProtectionTestCenterState(
                            state = state,
                            isFirewallActive = isFirewallActive,
                            vpnRuntimeState = vpnRuntimeState,
                            familyProtectionState = familyProtectionState,
                            customAdRules = customAdRules,
                            runStates = testCenterRunStates,
                            isRunning = runningId != null,
                            runningScenarioId = runningId,
                            progressLabel = if (runningId != null) "Running synthetic check (no live traffic)..." else null
                        )
                        ProtectionTestCenterContent(
                            state = testCenterState,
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

@Composable
private fun AdBlockerTopPillTabs(
    selectedTab: AdBlockerTab,
    onSelectTab: (AdBlockerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = AdBlockerTab.entries
    val tabItems = tabs.map { tab ->
        val (activeIcon, inactiveIcon) = when (tab) {
            AdBlockerTab.DASHBOARD -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor)
            AdBlockerTab.ADVANCED -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting)
            AdBlockerTab.ANALYTICS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            AdBlockerTab.TEST_CENTER -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
        }
        GlassTabItem(
            label = tab.label,
            testTag = "ad_blocker_tab_${tab.name.lowercase()}",
            activeIcon = activeIcon,
            inactiveIcon = inactiveIcon
        )
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        GlassTabs(
            items = tabItems,
            selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
            onSelect = { index -> onSelectTab(tabs[index]) },
            variant = GlassTabVariant.TOP_SEGMENTED,
            forceEqualWidth = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("ad_blocker_tab_bar")
        )
    }
}

@Composable
private fun AddCustomFilterButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("open_add_custom_filter_button")
    ) {
        IconsaxTwoToneIcon(
            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_add),
            contentDescription = null,
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            iconSize = 18.dp,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Add Custom Hosts / Filter URL",
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AdListsHeaderRow(
    enabledCount: Int,
    onSyncAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Filter Lists ($enabledCount active)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        TextButton(
            onClick = onSyncAll,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("sync_current_ad_section_button")
        ) {
            Text("Sync All")
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.adFilterSectionItems(
    adFilterLists: List<AdFilterListItem>,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onOpenAddCustomFilterDialog: () -> Unit,
    onDeleteCustomAdFilterList: (String) -> Unit
) {
    item(key = "add_custom_filter_cta") {
        AddCustomFilterButton(onClick = onOpenAddCustomFilterDialog)
    }
    if (adFilterLists.isEmpty()) {
        item(key = "empty_ad_filters") {
            EmptyWebsiteRulesCard(
                title = "Loading ad filter lists…",
                subtitle = "Built-in ad & tracker protection core is active whenever Ad Blocker is turned on.",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_filter)
            )
        }
    } else {
        items(items = adFilterLists, key = { "adlist_${it.id}" }) { item ->
            AdFilterListRow(
                item = item,
                onToggleEnabled = { enabled -> onToggleAdFilterList(item.id, enabled) },
                onDeleteCustomList = if (item.id.startsWith("custom_")) {
                    { onDeleteCustomAdFilterList(item.id) }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
fun AddCustomFilterListDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, url: String, category: String) -> Unit
) {
    var titleInput by rememberSaveable { mutableStateOf("") }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var categoryInput by rememberSaveable { mutableStateOf("Custom") }

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Filter List") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Supports Hosts (0.0.0.0), Adblock (||domain^), and OISD wildcard (*.domain) lists over HTTPS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("List Name") },
                    placeholder = { Text("e.g. HaGeZi Light") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_filter_title_input")
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("HTTPS Filter URL") },
                    placeholder = { Text("https://example.com/hosts.txt") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_filter_url_input")
                )
                OutlinedTextField(
                    value = categoryInput,
                    onValueChange = { categoryInput = it },
                    label = { Text("Category Tag") },
                    placeholder = { Text("Ads & Trackers") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_filter_category_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(titleInput, urlInput, categoryInput) },
                enabled = urlInput.trim().startsWith("https://", ignoreCase = true),
                modifier = Modifier.testTag("confirm_add_custom_filter_button")
            ) {
                Text("Add List")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun DashboardKpiBentoStrip(
    blockedTimestamps: List<Long>,
    enabledLists: Int,
    totalLists: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val sparkPrimary = if (isDark) WifiAccent else WifiAccentDeep
    val sparkSecondary = MaterialTheme.colorScheme.tertiary
    val sparklineValues = remember(blockedTimestamps) {
        buildSparklineSeries(blockedTimestamps = blockedTimestamps, barCount = 14)
    }
    val healthRatio = if (totalLists > 0) (enabledLists.toFloat() / totalLists.toFloat()).coerceIn(0f, 1f) else 0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_blocker_kpi_bento_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FrostedSurface(
            shape = RoundedCornerShape(18.dp),
            borderAccent = sparkPrimary.copy(alpha = 0.28f),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Blocked Activity",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                MiniBarSparkline(
                    values = sparklineValues,
                    primaryColor = sparkPrimary,
                    secondaryColor = sparkSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                )
            }
        }

        FrostedSurface(
            shape = RoundedCornerShape(18.dp),
            borderAccent = EmeraldPrimary.copy(alpha = 0.28f),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Health",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$enabledLists/$totalLists",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (enabledLists > 0) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                ProportionalMeterBar(
                    fraction = healthRatio,
                    startColor = EmeraldPrimary,
                    endColor = sparkPrimary,
                    height = 6.dp
                )
                Text(
                    text = if (totalLists > 0) "$enabledLists active lists" else "No lists loaded",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FilterListsToggleCard(
    expanded: Boolean,
    enabledCount: Int,
    totalCount: Int,
    onToggle: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        borderAccent = if (expanded) accent.copy(alpha = 0.36f) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Filter Lists",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$enabledCount/$totalCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Icon(
                imageVector = ImageVector.vectorResource(
                    id = if (expanded) IconsaxR.drawable.twotone_arrow_up else IconsaxR.drawable.twotone_arrow_down
                ),
                contentDescription = if (expanded) "Collapse filter lists" else "Expand filter lists",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProtectionCoverageMatrixCard(
    familyState: FamilyProtectionUiState,
    isFirewallActive: Boolean,
    isYoutubeAdBlockEnabled: Boolean,
    enabledCustomRuleCount: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val safeSearchActive = (policy?.safeSearchMode ?: com.aistudio.netgate.data.model.SafeSearchMode.OFF) !=
        com.aistudio.netgate.data.model.SafeSearchMode.OFF
    val youtubeActive = (policy?.youtubeRestrictionMode ?: YouTubeRestrictedMode.OFF) != YouTubeRestrictedMode.OFF ||
        isYoutubeAdBlockEnabled
    val adultActive = policy?.adultContentFiltering?.isEnabled == true
    val customActive = enabledCustomRuleCount > 0

    val layers = listOf(
        CoverageLayer("safe_search", "Safe Search", safeSearchActive, if (isDark) WifiAccent else WifiAccentDeep),
        CoverageLayer("youtube", "YouTube", youtubeActive, MaterialTheme.colorScheme.tertiary),
        CoverageLayer("adult", "Adult Lists", adultActive, BlockedRed),
        CoverageLayer("custom", "Custom", customActive, EmeraldPrimary)
    )
    val configuredCount = layers.count { it.active }
    val enforcedCount = if (isFirewallActive) configuredCount else 0

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("protection_coverage_matrix_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Protection Status",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.48f else 0.72f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f))
                ) {
                    Text(
                        text = "Profile: ${familyState.activeProfileId}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            StackedCoverageBar(layers = layers)
                            Text(
                    text = "$enforcedCount of ${layers.size} layers enforced",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = if (enforcedCount > 0) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isFirewallActive) {
                Text(
                    text = if (configuredCount > 0) {
                        "Configured only. Firewall is inactive, so enforcement is unavailable."
                    } else {
                        "Firewall is inactive. Configure layers above; enforcement starts when the firewall runs."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

