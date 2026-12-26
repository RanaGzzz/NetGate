package com.aistudio.netgate.ui

import io.eyram.iconsax.R as IconsaxR
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AppUsageBreakdownItem
import com.aistudio.netgate.data.model.DataSpikeAlertState
import com.aistudio.netgate.data.model.DataUsageLimitPeriod
import com.aistudio.netgate.data.model.DataUsageLimitState
import com.aistudio.netgate.data.model.DataUsageSubTab
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.SecurityAuditAction
import com.aistudio.netgate.data.model.SiteTrafficFilter
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.data.model.UsageChartMode
import com.aistudio.netgate.data.model.UsageFilterCategory
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.WifiProfile
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.ui.components.FirewallTrafficCard
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import com.aistudio.netgate.ui.components.SecurityAuditContent
import com.aistudio.netgate.ui.components.SitesAndRegionsContent
import com.aistudio.netgate.ui.components.SpeedTestContent
import com.aistudio.netgate.ui.components.SystemNetworkMonitorCard
import com.aistudio.netgate.ui.components.TrafficInsightsCard
import com.aistudio.netgate.ui.components.UsageGuardsCard
import com.aistudio.netgate.ui.components.WifiAnalysisContent
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding
import com.aistudio.netgate.ui.theme.AuroraCoralBlocked
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldBright
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraSheenBorder
import com.aistudio.netgate.ui.theme.rememberIconAccent

@Composable
fun DataUsageContent(
    state: DataUsageUiState,
    liveTelemetry: LiveNetworkTelemetry,
    isFirewallActive: Boolean,
    isDeepMonitorEnabled: Boolean,
    isHttpsProxyActive: Boolean,
    isStatusBarSpeedEnabled: Boolean,
    statusBarSpeedStyle: StatusBarSpeedStyle,
    showStatusBarDailyUsage: Boolean,
    dataUsageLimit: DataUsageLimitState = DataUsageLimitState(),
    onToggleDataUsageLimit: (Boolean) -> Unit = {},
    onSelectDataUsageLimitPeriod: (DataUsageLimitPeriod) -> Unit = {},
    onSetDataUsageLimitBytes: (Long) -> Unit = {},
    dataSpikeAlert: DataSpikeAlertState = DataSpikeAlertState(),
    onToggleDataSpikeAlerts: (Boolean) -> Unit = {},
    onSetDataSpikeThresholdMb: (Int) -> Unit = {},
    wifiProfiles: List<WifiProfile> = emptyList(),
    onSetWifiProfile: (ssid: String, blockWifi: Boolean) -> Unit = { _, _ -> },
    loadIcon: suspend (String) -> ImageBitmap?,
    onSelectSubTab: (DataUsageSubTab) -> Unit,
    onTimeRangeChange: (UsageTimeRange) -> Unit,
    onChartModeChange: (UsageChartMode) -> Unit,
    onFilterCategoryChange: (UsageFilterCategory) -> Unit,
    onRefreshUsage: () -> Unit,
    onClearHistory: () -> Unit,
    onInspectApp: (String) -> Unit,
    onToggleStatusBarSpeed: (Boolean) -> Unit,
    onSelectStatusBarStyle: (StatusBarSpeedStyle) -> Unit,
    onToggleShowDailyUsage: (Boolean) -> Unit,
    onResetLiveSession: () -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onToggleDeepMonitor: (Boolean) -> Unit,
    onSetShowLiveSitesFeed: (Boolean) -> Unit,
    onSiteFilterChange: (SiteTrafficFilter) -> Unit,
    onSiteSearchQueryChange: (String) -> Unit,
    onToggleCountryFilter: (String) -> Unit,
    onClearConnectionHistory: () -> Unit,
    onQuickBlockSite: (String) -> Unit,
    onQuickAllowSite: (String) -> Unit,
    onQuickBlockApp: (String) -> Unit = {},
    onQuickAllowApp: (String) -> Unit = {},
    onRunSecurityAudit: () -> Unit,
    onOpenFlaggedSitesFromAudit: () -> Unit,
    speedTestState: SpeedTestState,
    activeNetworkLabel: String,
    onStartSpeedTest: () -> Unit,
    onStopSpeedTest: () -> Unit,
    onRunVideoTest: () -> Unit,
    onRefreshWifi: () -> Unit = {},
    onClearObservedWifi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val maxAppBytes = remember(state.appItems) {
        (state.appItems.maxOfOrNull { it.totalBytes } ?: 1L).coerceAtLeast(1L)
    }
    val portraitBottomPadding = rememberBottomNavClearancePadding()

    BackHandler(enabled = state.selectedSubTab != DataUsageSubTab.OVERVIEW) {
        onSelectSubTab(DataUsageSubTab.OVERVIEW)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("data_usage_screen")
    ) {
        val isWide = maxWidth >= 800.dp
        val isStandaloneTool = state.selectedSubTab == DataUsageSubTab.WIFI ||
            state.selectedSubTab == DataUsageSubTab.SPEED_TEST

        Column(modifier = Modifier.fillMaxSize()) {
            if (!isStandaloneTool) {
                DataUsageSubTabBar(
                    selectedSubTab = state.selectedSubTab,
                    sitesCount = state.liveConnections.size.coerceAtLeast(state.historicalConnections.size),
                    flaggedCount = state.flaggedSitesCount,
                    onSelectSubTab = onSelectSubTab,
                    modifier = Modifier.padding(horizontal = if (isWide) 20.dp else 16.dp, vertical = 4.dp)
                )
            }

            val effectivePriority = LocalEffectivePerformancePriority.current
            val reducedMotion = LocalReducedMotion.current
            AnimatedContent(
                targetState = state.selectedSubTab,
                transitionSpec = {
                    val subMs = MotionTokens.screenDurationMillis(effectivePriority, reducedMotion)
                    if (reducedMotion || subMs == 0) {
                        (fadeIn(tween(1)) togetherWith fadeOut(tween(1)))
                            .using(SizeTransform(clip = false))
                    } else if (effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) {
                        (fadeIn(MotionTokens.cleanTween(subMs, effectivePriority, reducedMotion)) togetherWith
                            fadeOut(MotionTokens.cleanTween((subMs * 0.7f).toInt(), effectivePriority, reducedMotion)))
                            .using(SizeTransform(clip = false))
                    } else {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enter = slideInHorizontally(
                            animationSpec = MotionTokens.cleanTween(subMs, effectivePriority, reducedMotion),
                            initialOffsetX = { w -> if (forward) w / 8 else -w / 8 }
                        ) + fadeIn(animationSpec = MotionTokens.cleanTween((subMs * 0.85f).toInt(), effectivePriority, reducedMotion))
                        val exit = slideOutHorizontally(
                            animationSpec = MotionTokens.cleanTween((subMs * 0.75f).toInt(), effectivePriority, reducedMotion),
                            targetOffsetX = { w -> if (forward) -w / 10 else w / 10 }
                        ) + fadeOut(animationSpec = MotionTokens.cleanTween((subMs * 0.6f).toInt(), effectivePriority, reducedMotion))
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    }
                },
                label = "data_usage_subtab",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { currentSubTab ->
                when (currentSubTab) {
                    DataUsageSubTab.WIFI -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            WifiAnalysisContent(
                                state = state.wifiDiagnostics,
                                onRefreshWifi = onRefreshWifi,
                                onClearObservedHistory = onClearObservedWifi,
                                wifiProfiles = wifiProfiles,
                                onSetWifiProfile = onSetWifiProfile,
                                bottomPadding = if (isWide) 24.dp else portraitBottomPadding,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    DataUsageSubTab.SPEED_TEST -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (isWide) 20.dp else 16.dp, vertical = 8.dp)
                        ) {
                            SpeedTestContent(
                                state = speedTestState,
                                activeNetworkLabel = activeNetworkLabel,
                                onStartTest = onStartSpeedTest,
                                onStopTest = onStopSpeedTest,
                                onRunVideoTest = onRunVideoTest,
                                bottomPadding = if (isWide) 24.dp else portraitBottomPadding
                            )
                        }
                    }

                    DataUsageSubTab.SITES_REGIONS -> {
                        SitesAndRegionsContent(
                            state = state,
                            isFirewallActive = isFirewallActive,
                            isDeepMonitorEnabled = isDeepMonitorEnabled,
                            isHttpsProxyActive = isHttpsProxyActive,
                            loadIcon = loadIcon,
                            onRequestEnableFirewall = onRequestEnableFirewall,
                            onToggleDeepMonitor = onToggleDeepMonitor,
                            onSetShowLiveFeed = onSetShowLiveSitesFeed,
                            onSiteFilterChange = onSiteFilterChange,
                            onSearchQueryChange = onSiteSearchQueryChange,
                            onToggleCountryFilter = onToggleCountryFilter,
                            onClearHistory = onClearConnectionHistory,
                            onQuickBlockSite = onQuickBlockSite,
                            onQuickAllowSite = onQuickAllowSite,
                            onQuickBlockApp = onQuickBlockApp,
                            onQuickAllowApp = onQuickAllowApp,
                            bottomPadding = if (isWide) 24.dp else portraitBottomPadding,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    DataUsageSubTab.SECURITY_AUDIT -> {
                        SecurityAuditContent(
                            report = state.securityAuditReport,
                            flaggedSitesCount = state.flaggedSitesCount,
                            onRunAudit = onRunSecurityAudit,
                            onSecurityAction = { action ->
                                when (action) {
                                    SecurityAuditAction.OPEN_ACCESSIBILITY_SETTINGS ->
                                        openSafeSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    SecurityAuditAction.OPEN_DEVICE_ADMIN_SETTINGS ->
                                        openSafeSettings(context, Settings.ACTION_SECURITY_SETTINGS)
                                    SecurityAuditAction.OPEN_DEVELOPER_SETTINGS ->
                                        openSafeSettings(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                    SecurityAuditAction.OPEN_USAGE_ACCESS ->
                                        openUsageAccessSettings(context)
                                    SecurityAuditAction.FILTER_FLAGGED_SITES ->
                                        onOpenFlaggedSitesFromAudit()
                                }
                            },
                            bottomPadding = if (isWide) 24.dp else portraitBottomPadding,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    DataUsageSubTab.OVERVIEW -> {
                        val usedBytesForLimit = if (dataUsageLimit.period == DataUsageLimitPeriod.DAILY) {
                            liveTelemetry.todayTotalBytes
                        } else {
                            liveTelemetry.monthTotalBytes
                        }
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
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp)
                                ) {
                                    item(key = "live_system_monitor") {
                                        SystemNetworkMonitorCard(
                                            telemetry = liveTelemetry,
                                            isStatusBarSpeedEnabled = isStatusBarSpeedEnabled,
                                            statusBarSpeedStyle = statusBarSpeedStyle,
                                            showStatusBarDailyUsage = showStatusBarDailyUsage,
                                            onToggleStatusBarSpeed = onToggleStatusBarSpeed,
                                            onSelectStatusBarStyle = onSelectStatusBarStyle,
                                            onToggleShowDailyUsage = onToggleShowDailyUsage,
                                            onResetSessionStats = onResetLiveSession,
                                            onOpenSitesAndSecurity = { onSelectSubTab(DataUsageSubTab.SITES_REGIONS) }
                                        )
                                    }
                                    usageErrorMessageItem(state.errorMessage)
                                    item(key = "traffic_insights") {
                                        TrafficInsightsCard(
                                            summary = state.summary,
                                            selectedRange = state.timeRange,
                                            isSyncing = state.isSyncing,
                                            hasUsageAccess = state.hasUsageAccess,
                                            dailyHistory = state.dailyHistory,
                                            historicalTotals = state.historicalTotals,
                                            onSelectRange = onTimeRangeChange,
                                            onRefresh = onRefreshUsage,
                                            onClearHistory = onClearHistory
                                        )
                                    }
                                    if (!state.hasUsageAccess) {
                                        item(key = "usage_access_card") {
                                            UsageAccessPermissionCard(
                                                onGrantClick = { openUsageAccessSettings(context) }
                                            )
                                        }
                                    }
                                    item(key = "firewall_traffic") {
                                        FirewallTrafficCard(
                                            summary = state.summary,
                                            chartMode = state.chartMode,
                                            selectedCategory = state.filterCategory,
                                            periodLabel = state.timeRange.label,
                                            onChartModeChange = onChartModeChange,
                                            onSelectCategory = onFilterCategoryChange
                                        )
                                    }
                                    item(key = "usage_guards") {
                                        UsageGuardsCard(
                                            limit = dataUsageLimit,
                                            usedBytes = usedBytesForLimit,
                                            spikeSettings = dataSpikeAlert,
                                            onToggleLimit = onToggleDataUsageLimit,
                                            onPeriodChange = onSelectDataUsageLimitPeriod,
                                            onSetLimitBytes = onSetDataUsageLimitBytes,
                                            onToggleSpikeAlerts = onToggleDataSpikeAlerts,
                                            onSpikeThresholdChange = onSetDataSpikeThresholdMb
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
                                    groupedAppUsageItems(
                                        appItems = state.appItems,
                                        selectedCategory = state.filterCategory,
                                        hasUsageAccess = state.hasUsageAccess,
                                        maxAppBytes = maxAppBytes,
                                        loadIcon = loadIcon,
                                        onSelectCategory = onFilterCategoryChange,
                                        onInspectApp = onInspectApp
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 680.dp)
                                        .align(Alignment.TopCenter),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 8.dp,
                                        bottom = portraitBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item(key = "live_system_monitor") {
                                        SystemNetworkMonitorCard(
                                            telemetry = liveTelemetry,
                                            isStatusBarSpeedEnabled = isStatusBarSpeedEnabled,
                                            statusBarSpeedStyle = statusBarSpeedStyle,
                                            showStatusBarDailyUsage = showStatusBarDailyUsage,
                                            onToggleStatusBarSpeed = onToggleStatusBarSpeed,
                                            onSelectStatusBarStyle = onSelectStatusBarStyle,
                                            onToggleShowDailyUsage = onToggleShowDailyUsage,
                                            onResetSessionStats = onResetLiveSession,
                                            onOpenSitesAndSecurity = { onSelectSubTab(DataUsageSubTab.SITES_REGIONS) }
                                        )
                                    }
                                    usageErrorMessageItem(state.errorMessage)
                                    item(key = "traffic_insights") {
                                        TrafficInsightsCard(
                                            summary = state.summary,
                                            selectedRange = state.timeRange,
                                            isSyncing = state.isSyncing,
                                            hasUsageAccess = state.hasUsageAccess,
                                            dailyHistory = state.dailyHistory,
                                            historicalTotals = state.historicalTotals,
                                            onSelectRange = onTimeRangeChange,
                                            onRefresh = onRefreshUsage,
                                            onClearHistory = onClearHistory
                                        )
                                    }
                                    if (!state.hasUsageAccess) {
                                        item(key = "usage_access_card") {
                                            UsageAccessPermissionCard(
                                                onGrantClick = { openUsageAccessSettings(context) }
                                            )
                                        }
                                    }
                                    item(key = "firewall_traffic") {
                                        FirewallTrafficCard(
                                            summary = state.summary,
                                            chartMode = state.chartMode,
                                            selectedCategory = state.filterCategory,
                                            periodLabel = state.timeRange.label,
                                            onChartModeChange = onChartModeChange,
                                            onSelectCategory = onFilterCategoryChange
                                        )
                                    }
                                    item(key = "usage_guards") {
                                        UsageGuardsCard(
                                            limit = dataUsageLimit,
                                            usedBytes = usedBytesForLimit,
                                            spikeSettings = dataSpikeAlert,
                                            onToggleLimit = onToggleDataUsageLimit,
                                            onPeriodChange = onSelectDataUsageLimitPeriod,
                                            onSetLimitBytes = onSetDataUsageLimitBytes,
                                            onToggleSpikeAlerts = onToggleDataSpikeAlerts,
                                            onSpikeThresholdChange = onSetDataSpikeThresholdMb
                                        )
                                    }

                                    // Grouped Card 5 (top header + contiguous rows with zero vertical gap inside)
                                    groupedAppUsageItems(
                                        appItems = state.appItems,
                                        selectedCategory = state.filterCategory,
                                        hasUsageAccess = state.hasUsageAccess,
                                        maxAppBytes = maxAppBytes,
                                        loadIcon = loadIcon,
                                        onSelectCategory = onFilterCategoryChange,
                                        onInspectApp = onInspectApp
                                    )

                                    item(key = "bottom_spacer") {
                                        Spacer(modifier = Modifier.height(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val USAGE_SUB_TABS: List<DataUsageSubTab> = listOf(
    DataUsageSubTab.OVERVIEW,
    DataUsageSubTab.SITES_REGIONS,
    DataUsageSubTab.SECURITY_AUDIT
)

@Composable
private fun DataUsageSubTabBar(
    selectedSubTab: DataUsageSubTab,
    sitesCount: Int,
    flaggedCount: Int,
    onSelectSubTab: (DataUsageSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultBadgeColor = MaterialTheme.colorScheme.primary
    val tabItems = USAGE_SUB_TABS.map { tab ->
        val icon = when (tab) {
            DataUsageSubTab.OVERVIEW -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            DataUsageSubTab.SITES_REGIONS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
            DataUsageSubTab.SECURITY_AUDIT -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
            else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
        }
        val badgeText = when (tab) {
            DataUsageSubTab.SITES_REGIONS -> if (sitesCount > 0) "$sitesCount" else null
            DataUsageSubTab.SECURITY_AUDIT -> if (flaggedCount > 0) "$flaggedCount!" else null
            else -> null
        }
        GlassTabItem(
            label = tab.label,
            testTag = "data_usage_subtab_${tab.name.lowercase()}",
            activeIcon = icon,
            inactiveIcon = icon,
            badgeText = badgeText,
            badgeColor = if (tab == DataUsageSubTab.SECURITY_AUDIT && flaggedCount > 0) BlockedRed else defaultBadgeColor
        )
    }

    GlassTabs(
        items = tabItems,
        selectedIndex = USAGE_SUB_TABS.indexOf(selectedSubTab).coerceAtLeast(0),
        onSelect = { index -> onSelectSubTab(USAGE_SUB_TABS[index]) },
        variant = GlassTabVariant.TOP_SEGMENTED,
        minScrollableTabWidth = 108.dp,
        modifier = modifier
    )
}

/**
 * Renders the Per-App Usage list using the same frosted glass card aesthetic,
 * Aurora conic/sheen rims, border accent gradients, and icon styling as Firewall AppRuleRow.
 */
private fun LazyListScope.groupedAppUsageItems(
    appItems: List<AppUsageBreakdownItem>,
    selectedCategory: UsageFilterCategory,
    hasUsageAccess: Boolean,
    maxAppBytes: Long,
    loadIcon: suspend (String) -> ImageBitmap?,
    onSelectCategory: (UsageFilterCategory) -> Unit,
    onInspectApp: (String) -> Unit
) {
    item(key = "breakdown_header") {
        UsageAppsGlassHeader(
            selectedCategory = selectedCategory,
            itemCount = appItems.size,
            onSelectCategory = onSelectCategory
        )
    }
    if (appItems.isEmpty()) {
        item(key = "empty_breakdown") {
            UsageAppsEmptyGlassCard(hasUsageAccess = hasUsageAccess)
        }
    } else {
        itemsIndexed(
            items = appItems,
            key = { _, item -> item.packageName },
            contentType = { _, _ -> "usage_app_glass_row" }
        ) { index, item ->
            UsageAppGlassRow(
                item = item,
                maxBytes = maxAppBytes,
                isFeatured = index == 0,
                loadIcon = loadIcon,
                onClick = { onInspectApp(item.packageName) }
            )
        }
    }
}

@Composable
private fun UsageAppsGlassHeader(
    selectedCategory: UsageFilterCategory,
    itemCount: Int,
    onSelectCategory: (UsageFilterCategory) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val borderColor = if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.08f)
    val pillBg = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)
    val headerShape = RoundedCornerShape(if (isAurora) 24.dp else 20.dp)

    FrostedSurface(
        shape = headerShape,
        enableBackdropBlur = true,
        publishDiagnostics = false,
        borderAccent = if (isAurora) null else borderColor,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraSheenBorder(shape = headerShape, strokeWidth = 1.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Apps ($itemCount)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            val glassTokens = com.aistudio.netgate.ui.theme.rememberObsidianGlassTokens()
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = glassTokens.trackFill,
                border = BorderStroke(1.dp, glassTokens.trackBorder)
            ) {
                Row(modifier = Modifier.padding(2.dp)) {
                    UsageFilterCategory.entries.forEach { category ->
                        val isSelected = selectedCategory == category
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .then(
                                    if (isSelected) {
                                        Modifier
                                            .background(glassTokens.activePillFillBrush, RoundedCornerShape(999.dp))
                                            .border(1.dp, glassTokens.activePillRimBrush, RoundedCornerShape(999.dp))
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(role = Role.Tab) { onSelectCategory(category) }
                                .semantics { this.selected = isSelected }
                                .testTag("usage_filter_${category.name.lowercase()}")
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) glassTokens.activeContentColor else glassTokens.inactiveContentColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageAppsEmptyGlassCard(hasUsageAccess: Boolean) {
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val cardShape = RoundedCornerShape(if (isAurora) 26.dp else 20.dp)

    FrostedSurface(
        shape = cardShape,
        enableBackdropBlur = true,
        publishDiagnostics = false,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraSheenBorder(shape = cardShape, strokeWidth = 1.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_data),
                contentDescription = null,
                iconSize = 32.dp,
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasUsageAccess) "No matching app usage yet" else "Grant Usage Access above",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (hasUsageAccess) {
                    "Switch filter or time range, or tap Sync to refresh."
                } else {
                    "Once enabled, NetGate syncs real per-app usage into Room."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UsageAppGlassRow(
    item: AppUsageBreakdownItem,
    maxBytes: Long,
    isFeatured: Boolean,
    loadIcon: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = item.packageName) {
        value = loadIcon(item.packageName)
    }

    val redAccent = BlockedRed
    val blockedTextAccent = if (isDark) AuroraCoralBlocked else BlockedRed
    val allowedTextAccent = if (isDark) EmeraldBright else EmeraldPrimary
    val statusAccent = if (item.isBlocked) blockedTextAccent else allowedTextAccent
    // Match Firewall AppRuleRow: dominant app icon accent for allowed rows.
    val greenAccent = rememberIconAccent(iconBitmap) ?: MaterialTheme.colorScheme.primary
    val progress = (item.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)

    val borderBrushOverride: Brush? = remember(
        isAurora,
        item.blockWifi,
        item.blockMobileData,
        greenAccent,
        isDark
    ) {
        when {
            isAurora -> null
            item.blockWifi && item.blockMobileData -> {
                Brush.horizontalGradient(
                    colors = listOf(
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.90f),
                        redAccent.copy(alpha = if (isDark) 0.30f else 0.35f),
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.90f)
                    )
                )
            }
            item.blockWifi -> {
                Brush.horizontalGradient(
                    colors = listOf(
                        redAccent.copy(alpha = if (isDark) 0.10f else 0.08f),
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.92f)
                    )
                )
            }
            item.blockMobileData -> {
                Brush.horizontalGradient(
                    colors = listOf(
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.92f),
                        redAccent.copy(alpha = if (isDark) 0.10f else 0.08f)
                    )
                )
            }
            else -> {
                Brush.horizontalGradient(
                    colors = listOf(
                        greenAccent.copy(alpha = if (isDark) 0.70f else 0.80f),
                        greenAccent.copy(alpha = if (isDark) 0.28f else 0.35f)
                    )
                )
            }
        }
    }

    val borderAccent = when {
        isAurora -> null
        item.blockWifi || item.blockMobileData -> redAccent
        else -> greenAccent
    }
    val glassTint = when {
        isAurora -> null
        item.blockWifi && item.blockMobileData -> redAccent.copy(alpha = if (isDark) 0.08f else 0.05f)
        item.isBlocked -> redAccent.copy(alpha = if (isDark) 0.05f else 0.03f)
        else -> greenAccent.copy(alpha = if (isDark) 0.05f else 0.03f)
    }

    val rowShape = RoundedCornerShape(if (isAurora) 26.dp else 20.dp)
    val rowInteraction = remember { MutableInteractionSource() }

    FrostedSurface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                when {
                    isAurora && isFeatured -> Modifier.auroraConicRim(
                        shape = rowShape,
                        variant = AuroraRimVariant.FEATURED_CARD,
                        strokeWidth = 1.5.dp
                    )
                    isAurora -> Modifier.auroraSheenBorder(
                        shape = rowShape,
                        strokeWidth = 1.dp
                    )
                    else -> Modifier
                }
            )
            .clip(rowShape)
            .clickable(
                interactionSource = rowInteraction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .testTag("usage_app_row_${item.packageName}"),
        shape = rowShape,
        tintColor = glassTint,
        borderAccent = borderAccent,
        borderBrushOverride = borderBrushOverride,
        pressFeedback = true,
        enableBackdropBlur = true,
        publishDiagnostics = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val iconShape = RoundedCornerShape(if (isAurora) 14.dp else 12.dp)
            Box(
                modifier = Modifier
                    .size(if (isAurora) 48.dp else 44.dp)
                    .clip(iconShape)
                    .then(
                        if (isAurora) {
                            Modifier
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = if (isDark) {
                                            listOf(Color(0xFF3A3D52), Color(0xFF1B1C28))
                                        } else {
                                            listOf(Color.White, Color(0xFFE6EAF5))
                                        }
                                    )
                                )
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = if (isDark) 0.20f else 0.85f),
                                    iconShape
                                )
                        } else {
                            Modifier.background(
                                if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.8f)
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!,
                        contentDescription = "${item.appName} icon",
                        modifier = Modifier.size(if (isAurora) 38.dp else 34.dp)
                    )
                } else {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_android),
                        contentDescription = "${item.appName} icon",
                        iconSize = 24.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = item.appName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusAccent.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, statusAccent.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = when {
                                    item.blockWifi && item.blockMobileData -> "Blocked"
                                    item.blockWifi -> "Wi-Fi Off"
                                    item.blockMobileData -> "Data Off"
                                    else -> "Allowed"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = statusAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = formatDataBytes(item.totalBytes),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (item.isBlocked) blockedTextAccent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (item.totalBytes > 0L) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f))
                    ) {
                        val wifiFraction = (item.wifiBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                        val mobileFraction = (1f - wifiFraction).coerceAtLeast(0f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(CircleShape),
                            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                        ) {
                            if (wifiFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(wifiFraction.coerceAtLeast(0.02f))
                                        .fillMaxHeight()
                                        .background(if (item.isBlocked) blockedTextAccent else WifiAccent)
                                )
                            }
                            if (mobileFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(mobileFraction.coerceAtLeast(0.02f))
                                        .fillMaxHeight()
                                        .background(if (item.isBlocked) blockedTextAccent.copy(alpha = 0.55f) else DataAccent)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Wi-Fi ${formatDataBytes(item.wifiBytes)} • Mobile ${formatDataBytes(item.mobileBytes)} • ↓${formatDataBytes(item.totalRxBytes)} ↑${formatDataBytes(item.totalTxBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UsageAccessPermissionCard(
    onGrantClick: () -> Unit
) {
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = MaterialTheme.colorScheme.primary,
        tintColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("usage_access_permission_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_data),
                    contentDescription = null,
                    iconSize = 20.dp,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Usage Access Required for Live Stats",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Enable Usage Access to read per-app Wi-Fi & Mobile usage from Android's NetworkStatsManager. No Accessibility or root needed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onGrantClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("grant_usage_access_button")
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Grant Usage Access")
            }
        }
    }
}

private fun LazyListScope.usageErrorMessageItem(errorMessage: String?) {
    errorMessage?.let { err ->
        item(key = "usage_error") {
            FrostedSurface(
                shape = RoundedCornerShape(16.dp),
                borderAccent = BlockedRed,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = BlockedRed,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

private fun openSafeSettings(context: Context, action: String) {
    val candidates = listOf(Intent(action), Intent(Settings.ACTION_SETTINGS))
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.startActivity(intent)
                return
            }
        }
    }
}

private fun openUsageAccessSettings(context: Context) {
    val pkgUri = Uri.fromParts("package", context.packageName, null)
    val candidates = listOf(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply { data = pkgUri },
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.startActivity(intent)
                return
            }
        }
    }
}
