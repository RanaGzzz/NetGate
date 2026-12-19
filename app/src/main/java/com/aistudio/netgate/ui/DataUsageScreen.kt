package com.aistudio.netgate.ui
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.ui.components.SpeedTestContent
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import com.aistudio.netgate.ui.components.WifiAnalysisContent
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.R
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
import com.aistudio.netgate.ui.components.BlockedVsAllowedBarChart
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding
import com.aistudio.netgate.ui.components.HistoricalTrafficChartCard
import com.aistudio.netgate.ui.components.SecurityAuditContent
import com.aistudio.netgate.ui.components.SentReceivedSummaryCard
import com.aistudio.netgate.ui.components.SitesAndRegionsContent
import com.aistudio.netgate.ui.components.SystemNetworkMonitorCard
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress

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
    val maxAppBytes = (state.appItems.maxOfOrNull { it.totalBytes } ?: 1L).coerceAtLeast(1L)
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
                    modifier = Modifier
                        .padding(horizontal = if (isWide) 20.dp else 16.dp, vertical = 4.dp)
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    item(key = "time_range") {
                        TimeRangeBar(
                            selectedRange = state.timeRange,
                            isSyncing = state.isSyncing,
                            hasUsageAccess = state.hasUsageAccess,
                            onSelectRange = onTimeRangeChange,
                            onRefresh = onRefreshUsage
                        )
                    }
                    usageErrorMessageItem(state.errorMessage)
                    if (!state.hasUsageAccess) {
                        item(key = "usage_access_card") {
                            UsageAccessPermissionCard(
                                onGrantClick = { openUsageAccessSettings(context) }
                            )
                        }
                    }
                    item(key = "data_usage_limit") {
                        DataUsageLimitCard(
                            limit = dataUsageLimit,
                            usedBytes = if (dataUsageLimit.period == DataUsageLimitPeriod.DAILY) {
                                liveTelemetry.todayTotalBytes
                            } else {
                                liveTelemetry.monthTotalBytes
                            },
                            onToggle = onToggleDataUsageLimit,
                            onPeriodChange = onSelectDataUsageLimitPeriod,
                            onSetLimitBytes = onSetDataUsageLimitBytes
                        )
                    }
                    item(key = "data_spike_alert") {
                        DataSpikeAlertCard(
                            settings = dataSpikeAlert,
                            onToggle = onToggleDataSpikeAlerts,
                            onThresholdChange = onSetDataSpikeThresholdMb
                        )
                    }
                    item(key = "sent_received_card") {
                        SentReceivedSummaryCard(
                            summary = state.summary,
                            periodLabel = state.timeRange.label
                        )
                    }
                    item(key = "historical_chart") {
                        HistoricalTrafficChartCard(
                            dailyHistory = state.dailyHistory,
                            historicalTotals = state.historicalTotals,
                            onClearHistory = onClearHistory
                        )
                    }
                    item(key = "bar_chart") {
                        BlockedVsAllowedBarChart(
                            summary = state.summary,
                            chartMode = state.chartMode,
                            selectedCategory = state.filterCategory,
                            periodLabel = state.timeRange.label,
                            onChartModeChange = onChartModeChange,
                            onSelectCategory = onFilterCategoryChange
                        )
                    }
                    item(key = "summary_cards") {
                        BlockedVsAllowedSummaryCards(
                            state = state,
                            onSelectCategory = onFilterCategoryChange
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    item(key = "breakdown_header") {
                        BreakdownHeaderRow(
                            selectedCategory = state.filterCategory,
                            itemCount = state.appItems.size,
                            onSelectCategory = onFilterCategoryChange
                        )
                    }
                    if (state.appItems.isEmpty()) {
                        item(key = "empty_breakdown") {
                            EmptyUsageListCard(hasUsageAccess = state.hasUsageAccess)
                        }
                    } else {
                        items(
                            items = state.appItems,
                            key = { it.packageName }
                        ) { item ->
                            AppUsageBreakdownRow(
                                item = item,
                                maxBytes = maxAppBytes,
                                loadIcon = loadIcon,
                                onClick = { onInspectApp(item.packageName) }
                            )
                        }
                    }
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    item(key = "time_range") {
                        TimeRangeBar(
                            selectedRange = state.timeRange,
                            isSyncing = state.isSyncing,
                            hasUsageAccess = state.hasUsageAccess,
                            onSelectRange = onTimeRangeChange,
                            onRefresh = onRefreshUsage
                        )
                    }

                    usageErrorMessageItem(state.errorMessage)

                    if (!state.hasUsageAccess) {
                        item(key = "usage_access_card") {
                            UsageAccessPermissionCard(
                                onGrantClick = { openUsageAccessSettings(context) }
                            )
                        }
                    }

                    item(key = "data_usage_limit") {
                        DataUsageLimitCard(
                            limit = dataUsageLimit,
                            usedBytes = if (dataUsageLimit.period == DataUsageLimitPeriod.DAILY) {
                                liveTelemetry.todayTotalBytes
                            } else {
                                liveTelemetry.monthTotalBytes
                            },
                            onToggle = onToggleDataUsageLimit,
                            onPeriodChange = onSelectDataUsageLimitPeriod,
                            onSetLimitBytes = onSetDataUsageLimitBytes
                        )
                    }
                    item(key = "data_spike_alert") {
                        DataSpikeAlertCard(
                            settings = dataSpikeAlert,
                            onToggle = onToggleDataSpikeAlerts,
                            onThresholdChange = onSetDataSpikeThresholdMb
                        )
                    }
                    item(key = "sent_received_card") {
                        SentReceivedSummaryCard(
                            summary = state.summary,
                            periodLabel = state.timeRange.label
                        )
                    }

                    item(key = "historical_chart") {
                        HistoricalTrafficChartCard(
                            dailyHistory = state.dailyHistory,
                            historicalTotals = state.historicalTotals,
                            onClearHistory = onClearHistory
                        )
                    }

                    item(key = "bar_chart") {
                        BlockedVsAllowedBarChart(
                            summary = state.summary,
                            chartMode = state.chartMode,
                            selectedCategory = state.filterCategory,
                            periodLabel = state.timeRange.label,
                            onChartModeChange = onChartModeChange,
                            onSelectCategory = onFilterCategoryChange
                        )
                    }

                    item(key = "summary_cards") {
                        BlockedVsAllowedSummaryCards(
                            state = state,
                            onSelectCategory = onFilterCategoryChange
                        )
                    }

                    item(key = "breakdown_header") {
                        BreakdownHeaderRow(
                            selectedCategory = state.filterCategory,
                            itemCount = state.appItems.size,
                            onSelectCategory = onFilterCategoryChange
                        )
                    }

                    if (state.appItems.isEmpty()) {
                        item(key = "empty_breakdown") {
                            EmptyUsageListCard(hasUsageAccess = state.hasUsageAccess)
                        }
                    } else {
                        items(
                            items = state.appItems,
                            key = { it.packageName }
                        ) { item ->
                            AppUsageBreakdownRow(
                                item = item,
                                maxBytes = maxAppBytes,
                                loadIcon = loadIcon,
                                onClick = { onInspectApp(item.packageName) }
                            )
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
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
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val tabItems = USAGE_SUB_TABS.map { tab ->
        val (activeIcon, inactiveIcon) = when (tab) {
            DataUsageSubTab.OVERVIEW -> if (isAurora) {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            } else {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            }
            DataUsageSubTab.SITES_REGIONS -> if (isAurora) {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
            } else {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
            }
            DataUsageSubTab.SECURITY_AUDIT -> if (isAurora) {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
            } else {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
            }
            else -> if (isAurora) {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            } else {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            }
        }
        val badgeText = when (tab) {
            DataUsageSubTab.OVERVIEW -> null
            DataUsageSubTab.SITES_REGIONS -> if (sitesCount > 0) "$sitesCount" else null
            DataUsageSubTab.SECURITY_AUDIT -> if (flaggedCount > 0) "$flaggedCount!" else null
            else -> null
        }
        val badgeColor = if (tab == DataUsageSubTab.SECURITY_AUDIT && flaggedCount > 0) {
            BlockedRed
        } else {
            defaultBadgeColor
        }
        GlassTabItem(
            label = tab.label,
            testTag = "data_usage_subtab_${tab.name.lowercase()}",
            activeIcon = activeIcon,
            inactiveIcon = inactiveIcon,
            badgeText = badgeText,
            badgeColor = badgeColor
        )
    }

    GlassTabs(
        items = tabItems,
        selectedIndex = USAGE_SUB_TABS.indexOf(selectedSubTab).coerceAtLeast(0),
        onSelect = { index -> onSelectSubTab(USAGE_SUB_TABS[index]) },
        variant = GlassTabVariant.CHIP,
        minScrollableTabWidth = 108.dp,
        modifier = modifier
    )
}

@Composable
private fun TimeRangeBar(
    selectedRange: UsageTimeRange,
    isSyncing: Boolean,
    hasUsageAccess: Boolean,
    onSelectRange: (UsageTimeRange) -> Unit,
    onRefresh: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val rangeEntries = UsageTimeRange.entries
            GlassTabs(
                items = rangeEntries.map { range ->
                    GlassTabItem(
                        label = range.label,
                        testTag = "usage_range_${range.name.lowercase()}"
                    )
                },
                selectedIndex = rangeEntries.indexOf(selectedRange).coerceAtLeast(0),
                onSelect = { index -> onSelectRange(rangeEntries[index]) },
                variant = GlassTabVariant.CHIP,
                minScrollableTabWidth = 68.dp,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))

            // Same chip look and height as the range chips next to it.
            val syncAccent = MaterialTheme.colorScheme.primary
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = syncAccent.copy(alpha = if (isDark) 0.20f else 0.16f),
                border = BorderStroke(1.dp, syncAccent.copy(alpha = if (isSyncing) 0.35f else 0.65f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .semantics {
                        contentDescription = if (hasUsageAccess) "Sync data usage" else "Check usage access"
                    }
                    .clickable(enabled = !isSyncing, role = Role.Button, onClick = onRefresh)
                    .testTag("sync_usage_button")
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = null,
                iconSize = 16.dp,
                        primaryColor = syncAccent, secondaryColor = syncAccent.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasUsageAccess) "Sync" else "Check",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = syncAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (isSyncing) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
            )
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
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_data),
                    contentDescription = null,
                iconSize = 22.dp,
                    primaryColor = MaterialTheme.colorScheme.primary, secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Usage Access Required for Live Stats",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "To read real Wi-Fi and Mobile Data consumption per app from Android's NetworkStatsManager and compare Blocked vs. Allowed apps in Room, enable Usage Access for NetGate. No Accessibility permissions or root are needed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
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

@Composable
private fun BlockedVsAllowedSummaryCards(
    state: DataUsageUiState,
    onSelectCategory: (UsageFilterCategory) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CategorySummaryCard(
            title = "Blocked Apps",
            totalBytes = state.summary.blockedTotalBytes,
            wifiBytes = state.summary.blockedWifiBytes,
            mobileBytes = state.summary.blockedMobileBytes,
            appsCount = state.summary.blockedAppsCount,
            accent = BlockedRed,
            isSelected = state.filterCategory == UsageFilterCategory.BLOCKED,
            isBlocked = true,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden),
            onClick = {
                onSelectCategory(
                    if (state.filterCategory == UsageFilterCategory.BLOCKED) {
                        UsageFilterCategory.ALL
                    } else {
                        UsageFilterCategory.BLOCKED
                    }
                )
            },
            modifier = Modifier
                .weight(1f)
                .testTag("blocked_summary_card")
        )

        CategorySummaryCard(
            title = "Allowed Apps",
            totalBytes = state.summary.allowedTotalBytes,
            wifiBytes = state.summary.allowedWifiBytes,
            mobileBytes = state.summary.allowedMobileBytes,
            appsCount = state.summary.allowedAppsCount,
            accent = EmeraldPrimary,
            isSelected = state.filterCategory == UsageFilterCategory.ALLOWED,
            isBlocked = false,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
            onClick = {
                onSelectCategory(
                    if (state.filterCategory == UsageFilterCategory.ALLOWED) {
                        UsageFilterCategory.ALL
                    } else {
                        UsageFilterCategory.ALLOWED
                    }
                )
            },
            modifier = Modifier
                .weight(1f)
                .testTag("allowed_summary_card")
        )
    }
}

@Composable
private fun CategorySummaryCard(
    title: String,
    totalBytes: Long,
    wifiBytes: Long,
    mobileBytes: Long,
    appsCount: Int,
    accent: Color,
    isSelected: Boolean,
    isBlocked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summaryPolicy = LocalAnimationPolicy.current
    val summaryHasData = totalBytes > 0L
    val summaryProgress = rememberLifecycleMotionProgress(
        active = summaryPolicy.infiniteAnimationsEnabled,
        durationMillis = when {
            summaryHasData && isSelected -> 1300
            summaryHasData -> 2100
            else -> 3800
        },
        label = "blocked_allowed_summary_icon"
    ).value
    val summaryNeutral = MaterialTheme.colorScheme.onSurfaceVariant
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        tintColor = if (isSelected) accent.copy(alpha = 0.16f) else null,
        borderAccent = if (isSelected) accent else accent.copy(alpha = 0.35f),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = title
                this.selected = isSelected
            }
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                iconSize = 18.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                    modifier = Modifier
                        .size(18.dp)
                        .drawWithContent {
                            if (summaryHasData) {
                                // Blocked: a packet dot enters and stops at the icon. Allowed: it passes through.
                                val p = summaryProgress
                                val y = size.height * 0.5f
                                val startX = size.width * 1.15f
                                val endX = if (isBlocked) size.width * 0.55f else size.width * (-0.20f)
                                val x = startX + (endX - startX) * p
                                drawCircle(
                                    color = accent.copy(alpha = (1f - p * 0.35f).coerceIn(0.25f, 0.95f)),
                                    radius = 1.5.dp.toPx(),
                                    center = Offset(x, y)
                                )
                            } else {
                                // No traffic in this bucket: neutral marker orbits the icon.
                                val angle = (summaryProgress * 2f * Math.PI).toFloat()
                                val r = size.minDimension * 0.64f
                                drawCircle(
                                    color = summaryNeutral.copy(alpha = 0.45f),
                                    radius = 1.25.dp.toPx(),
                                    center = Offset(
                                        size.width / 2f + r * kotlin.math.cos(angle),
                                        size.height / 2f + r * kotlin.math.sin(angle)
                                    )
                                )
                            }
                            drawContent()
                        }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formatDataBytes(totalBytes),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$appsCount app${if (appsCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Wi-Fi ${formatDataBytes(wifiBytes)} • Data ${formatDataBytes(mobileBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BreakdownHeaderRow(
    selectedCategory: UsageFilterCategory,
    itemCount: Int,
    onSelectCategory: (UsageFilterCategory) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Per-App Room Breakdown ($itemCount)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        val categories = remember { UsageFilterCategory.entries }
        val categoryTabItems = remember(categories) {
            categories.map { category ->
                GlassTabItem(
                    label = category.label,
                    testTag = "usage_filter_${category.name.lowercase()}"
                )
            }
        }
        GlassTabs(
            items = categoryTabItems,
            selectedIndex = categories.indexOf(selectedCategory).coerceAtLeast(0),
            onSelect = { index -> onSelectCategory(categories[index]) },
            variant = GlassTabVariant.CHIP,
            minScrollableTabWidth = 72.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AppUsageBreakdownRow(
    item: AppUsageBreakdownItem,
    maxBytes: Long,
    loadIcon: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit
) {
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = item.packageName) {
        value = loadIcon(item.packageName)
    }
    val accent = if (item.isBlocked) BlockedRed else EmeraldPrimary
    val progress = (item.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = if (item.isBlocked) BlockedRed.copy(alpha = 0.45f) else null,
        enableBackdropBlur = false,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("usage_app_row_${item.packageName}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap!!,
                                contentDescription = item.appName,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1),
                                contentDescription = item.appName,
                iconSize = 20.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.appName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = when {
                                    item.blockWifi && item.blockMobileData -> "Blocked"
                                    item.blockWifi -> "Wi-Fi Off"
                                    item.blockMobileData -> "Data Off"
                                    else -> "Allowed"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Wi-Fi ${formatDataBytes(item.wifiBytes)} • Data ${formatDataBytes(item.mobileBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "↓ ${formatDataBytes(item.totalRxBytes)} received • ↑ ${formatDataBytes(item.totalTxBytes)} sent",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = formatDataBytes(item.totalBytes),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }

            if (item.totalBytes > 0L) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    val wifiFraction = (item.wifiBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                    ) {
                        if (wifiFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(wifiFraction.coerceAtLeast(0.01f))
                                    .fillMaxHeight()
                                    .background(if (item.isBlocked) BlockedRed else WifiAccent)
                            )
                        }
                        val mobileFraction = (1f - wifiFraction).coerceAtLeast(0f)
                        if (mobileFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(mobileFraction.coerceAtLeast(0.01f))
                                    .fillMaxHeight()
                                    .background(if (item.isBlocked) BlockedRed.copy(alpha = 0.65f) else DataAccent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyUsageListCard(hasUsageAccess: Boolean) {
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_data),
                contentDescription = null,
                iconSize = 38.dp,
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (hasUsageAccess) "No matching app usage yet" else "Grant Usage Access above",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (hasUsageAccess) {
                    "Switch filter or time window, or tap Sync to refresh."
                } else {
                    "Once enabled, NetGate syncs real per-app usage into the Room database."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun openSafeSettings(context: Context, action: String) {
    val candidates = listOf(
        Intent(action),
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

@Composable
private fun DataUsageLimitCard(
    limit: DataUsageLimitState,
    usedBytes: Long,
    onToggle: (Boolean) -> Unit,
    onPeriodChange: (DataUsageLimitPeriod) -> Unit,
    onSetLimitBytes: (Long) -> Unit
) {
    var mbText by remember(limit.limitBytes) {
        mutableStateOf(
            if (limit.limitBytes <= 0L) "" else (limit.limitBytes / (1024L * 1024L)).toString()
        )
    }
    val limitSwitchLabel = stringResource(R.string.cd_data_usage_limit_switch)
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("data_usage_limit_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val limitPolicy = LocalAnimationPolicy.current
                    val limitConfigured = limit.isEnabled && limit.limitBytes > 0L
                    val limitFraction = if (limitConfigured) {
                        (usedBytes.toFloat() / limit.limitBytes.toFloat()).coerceIn(0f, 1f)
                    } else null
                    val limitProgress = rememberLifecycleMotionProgress(
                        active = limitPolicy.infiniteAnimationsEnabled,
                        durationMillis = if (limitConfigured) 1800 else 3600,
                        label = "data_usage_limit_icon"
                    ).value
                    val limitNeutral = MaterialTheme.colorScheme.onSurfaceVariant
                    val limitPrimary = MaterialTheme.colorScheme.primary
                    val limitSecondary = MaterialTheme.colorScheme.secondary
                    val limitPrimaryTarget = if (limit.isEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val limitSecondaryTarget = if (limit.isEnabled) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    }
                    val limitPrimaryColor by animateColorAsState(
                        targetValue = limitPrimaryTarget,
                        animationSpec = tween(durationMillis = 260),
                        label = "data_usage_limit_primary_color"
                    )
                    val limitSecondaryColor by animateColorAsState(
                        targetValue = limitSecondaryTarget,
                        animationSpec = tween(durationMillis = 260),
                        label = "data_usage_limit_secondary_color"
                    )
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_data),
                        contentDescription = null,
                iconSize = 20.dp,
                        primaryColor = limitPrimaryColor, secondaryColor = limitSecondaryColor,
                        modifier = Modifier
                            .size(20.dp)
                            .drawWithContent {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension * 0.62f
                                if (limitFraction != null) {
                                    // Configured limit: the usage arc fills and a tick moves along the filled share.
                                    drawArc(
                                        color = limitPrimary.copy(alpha = 0.35f),
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                                        style = Stroke(width = 1.4.dp.toPx())
                                    )
                                    val sweep = 360f * limitFraction
                                    drawArc(
                                        color = limitPrimary.copy(alpha = 0.92f),
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                    val angle = Math.toRadians((-90f + sweep * limitProgress).toDouble())
                                    drawCircle(
                                        color = limitPrimary,
                                        radius = 1.7.dp.toPx(),
                                        center = Offset(
                                            center.x + radius * kotlin.math.cos(angle).toFloat(),
                                            center.y + radius * kotlin.math.sin(angle).toFloat()
                                        )
                                    )
                                } else {
                                    // Limit inactive: neutral marker drifts around the icon.
                                    val angle = (limitProgress * 2f * Math.PI).toFloat()
                                    drawCircle(
                                        color = limitNeutral.copy(alpha = 0.45f),
                                        radius = 1.3.dp.toPx(),
                                        center = Offset(
                                            center.x + radius * kotlin.math.cos(angle),
                                            center.y + radius * kotlin.math.sin(angle)
                                        )
                                    )
                                }
                                drawContent()
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Data usage limit",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "One alert per period when the cap is reached",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                NetGateSwitch(
                    checked = limit.isEnabled,
                    onCheckedChange = onToggle,
                    compact = true,
                    modifier = Modifier
                        .semantics { contentDescription = limitSwitchLabel }
                        .testTag("data_usage_limit_switch")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DataUsageLimitPeriod.entries.forEach { period ->
                    val selected = limit.period == period
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .semantics(mergeDescendants = true) {
                                contentDescription = period.label
                                this.selected = selected
                            }
                            .clickable { onPeriodChange(period) }
                            .testTag("data_usage_limit_period_${period.name.lowercase()}")
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = mbText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(7)
                    mbText = digits
                    onSetLimitBytes(digits.toLongOrNull()?.times(1024L * 1024L) ?: 0L)
                },
                label = { Text("Limit (MB)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("data_usage_limit_field")
            )

            if (limit.limitBytes > 0L) {
                val fraction = (usedBytes.toFloat() / limit.limitBytes.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
                Text(
                    text = "${formatDataBytes(usedBytes)} of ${formatDataBytes(limit.limitBytes)} used this ${if (limit.period == DataUsageLimitPeriod.DAILY) "day" else "month"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun LazyListScope.usageErrorMessageItem(errorMessage: String?) {
    errorMessage?.let { err ->
        item(key = "usage_error") {
            UsageErrorMessageCard(err)
        }
    }
}

@Composable
private fun UsageErrorMessageCard(errorMessage: String) {
    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        borderAccent = BlockedRed,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = BlockedRed,
            modifier = Modifier.padding(10.dp)
        )
    }
}

@Composable
private fun DataSpikeAlertCard(
    settings: DataSpikeAlertState,
    onToggle: (Boolean) -> Unit,
    onThresholdChange: (Int) -> Unit
) {
    var thresholdText by remember(settings.thresholdMb) {
        mutableStateOf(settings.thresholdMb.toString())
    }
    val spikeSwitchLabel = stringResource(R.string.cd_data_spike_switch)
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("data_spike_alert_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val spikePolicy = LocalAnimationPolicy.current
                    val spikeProgress = rememberLifecycleMotionProgress(
                        active = spikePolicy.infiniteAnimationsEnabled,
                        durationMillis = if (settings.isEnabled) 1600 else 3800,
                        label = "data_spike_alert_icon"
                    ).value
                    val spikePrimaryTarget = if (settings.isEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val spikeSecondaryTarget = if (settings.isEnabled) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    }
                    val spikePrimary by animateColorAsState(
                        targetValue = spikePrimaryTarget,
                        animationSpec = tween(durationMillis = 260),
                        label = "data_spike_primary_color"
                    )
                    val spikeSecondary by animateColorAsState(
                        targetValue = spikeSecondaryTarget,
                        animationSpec = tween(durationMillis = 260),
                        label = "data_spike_secondary_color"
                    )
                    val spikeTint = spikePrimary
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                        contentDescription = null,
                iconSize = 20.dp,
                        primaryColor = spikePrimary, secondaryColor = spikeSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .drawWithContent {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                if (settings.isEnabled) {
                                    // Enabled: a bright burst dot climbs a moving spike and drops back to baseline.
                                    val p = spikeProgress
                                    val peak = kotlin.math.sin(p * Math.PI.toFloat()).coerceIn(0f, 1f)
                                    val baseY = size.height * 0.78f
                                    val peakY = baseY - size.height * 0.55f * peak
                                    drawLine(
                                        color = spikeTint.copy(alpha = 0.55f),
                                        start = Offset(size.width * 0.18f, baseY),
                                        end = Offset(center.x, peakY),
                                        strokeWidth = 1.2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = spikeTint.copy(alpha = 0.55f),
                                        start = Offset(center.x, peakY),
                                        end = Offset(size.width * 0.82f, baseY),
                                        strokeWidth = 1.2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    drawCircle(
                                        color = spikeTint.copy(alpha = 0.95f),
                                        radius = 1.7.dp.toPx(),
                                        center = Offset(center.x, peakY)
                                    )
                                } else {
                                    // Disabled: flat baseline with a neutral marker drifting slowly.
                                    val baseY = size.height * 0.78f
                                    drawLine(
                                        color = spikeTint.copy(alpha = 0.45f),
                                        start = Offset(size.width * 0.18f, baseY),
                                        end = Offset(size.width * 0.82f, baseY),
                                        strokeWidth = 1.2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    val x = size.width * (0.20f + 0.60f * ((spikeProgress * 2f) % 1f))
                                    drawCircle(
                                        color = spikeTint.copy(alpha = 0.55f),
                                        radius = 1.3.dp.toPx(),
                                        center = Offset(x, baseY)
                                    )
                                }
                                drawContent()
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Data spike alerts",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Alerts when traffic bursts inside one minute",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                NetGateSwitch(
                    checked = settings.isEnabled,
                    onCheckedChange = onToggle,
                    compact = true,
                    modifier = Modifier
                        .semantics { contentDescription = spikeSwitchLabel }
                        .testTag("data_spike_alert_switch")
                )
            }
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(6)
                    thresholdText = digits
                    digits.toIntOrNull()?.let(onThresholdChange)
                },
                label = { Text("Spike threshold (MB per minute)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("data_spike_threshold_field")
            )
        }
    }
}
