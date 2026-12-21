package com.aistudio.netgate.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.health.HealthAction
import com.aistudio.netgate.system.SystemPerformanceMonitor
import com.aistudio.netgate.ui.components.AllVitalsTabContent
import com.aistudio.netgate.ui.components.AppAndRamTabContent
import com.aistudio.netgate.service.ServiceEventLog
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.NetworkStatsTabContent
import com.aistudio.netgate.health.HealthCheckCollector
import com.aistudio.netgate.health.HealthReport
import com.aistudio.netgate.health.HealthSummaryHolder
import com.aistudio.netgate.ui.components.ServicesTabContent
import com.aistudio.netgate.ui.components.ThermalsTabContent
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens

enum class SystemPerfTab(
    val label: String,
    val testTag: String
) {
    ALL_VITALS("All Vitals", "sysperf_tab_all_vitals"),
    APP_AND_RAM("CPU & RAM", "sysperf_tab_app_ram"),
    SERVICES("Services", "sysperf_tab_services"),
    THERMALS("Thermals", "sysperf_tab_thermals"),
    NETWORK("Network", "sysperf_tab_network")
}

@Composable
fun SystemPerformanceContent(
    uiState: FirewallUiState,
    onOpenSelfTest: () -> Unit = {},
    onRequestEnableFirewall: () -> Unit = {},
    onDisableFirewall: () -> Unit = {},
    onOpenDnsProtection: () -> Unit = {},
    onOpenVpnHub: () -> Unit = {},
    onOpenSniDpi: () -> Unit = {},
    onToggleLowPowerMode: (Boolean) -> Unit = {},
    onToggleDeepMonitor: (Boolean) -> Unit = {},
    onResetNetworkStats: () -> Unit = {},
    advancedPreferences: AdvancedPreferencesState = AdvancedPreferencesState(),
    onHealthAction: (HealthAction) -> Unit = {},
    monitorFactory: (Context) -> SystemPerformanceMonitor = { SystemPerformanceMonitor(it) },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val monitor = remember { monitorFactory(context) }
    val perfState by monitor.state.collectAsStateWithLifecycle()
    val trendSamples by monitor.trendSamples.collectAsStateWithLifecycle()
    val hourlyRollups by monitor.hourlyRollups.collectAsStateWithLifecycle()
    val serviceEvents by ServiceEventLog.events.collectAsStateWithLifecycle()
    val portraitBottomPadding = rememberBottomNavClearancePadding(extraPadding = 16.dp)
    var selectedTab by rememberSaveable { mutableStateOf(SystemPerfTab.ALL_VITALS) }
    var healthRecheckTick by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        healthRecheckTick++
    }
    val healthVpn = uiState.vpnRuntimeState
    val healthGuard = uiState.vpnGuardState.runtimeState
    val healthHotspot = uiState.hotspotProxyState
    val healthPrefs = uiState.preferences
    val dnsObserved = healthVpn.allowedDnsQueriesCount + healthVpn.blockedDnsQueriesCount > 0L
    val healthReport by produceState<HealthReport?>(
        initialValue = null,
        healthRecheckTick,
        healthVpn.isServiceRunning,
        healthVpn.isTunnelActive,
        healthVpn.tunnelError,
        healthVpn.loadedAdDomainsCount,
        healthVpn.isHttpsProxyActive,
        dnsObserved,
        healthGuard.connectionState,
        healthGuard.pausedLocalFirewallForVpn,
        healthGuard.errorMessage,
        healthHotspot.isProxyRunning,
        healthHotspot.errorMessage,
        healthPrefs.isFirewallEnabled,
        healthPrefs.websiteFilterMode,
        healthPrefs.isAdBlockerEnabled,
        healthPrefs.useDohUpstream,
        healthPrefs.dpiBypassMode,
        healthPrefs.hotspotProxyEnabled,
        healthPrefs.globalWifiTimerExpiresAtMillis,
        healthPrefs.globalWifiBlocked,
        healthPrefs.wifiProfileLockSsid,
        healthPrefs.wifiProfiles,
        healthPrefs.autoBlockWifiOnWifiEnabled,
        healthPrefs.wifiAutomationLockActive,
        healthPrefs.isDeepMonitorEnabled,
        advancedPreferences.killSwitchEnabled,
        advancedPreferences.killSwitchEngaged
    ) {
        value = HealthCheckCollector(context).collect(uiState, advancedPreferences)
    }
    androidx.compose.runtime.LaunchedEffect(healthReport) { HealthSummaryHolder.update(healthReport) }

    DisposableEffect(monitor) {
        monitor.start()
        onDispose { monitor.destroy() }
    }
    LaunchedEffect(uiState.preferences.lowPowerMode) {
        monitor.setUserLowPowerMode(uiState.preferences.lowPowerMode)
    }

    BackHandler(enabled = selectedTab != SystemPerfTab.ALL_VITALS) {
        selectedTab = SystemPerfTab.ALL_VITALS
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("system_performance_screen")
    ) {
        val isWide = maxWidth >= 800.dp
        val horizontalPadding = if (isWide) 20.dp else 16.dp
        val bottomClearance = if (isWide) 24.dp else portraitBottomPadding

        Column(modifier = Modifier.fillMaxSize()) {
            val tabItems = remember {
                SystemPerfTab.entries.map { tab ->
                    GlassTabItem(
                        label = tab.label,
                        testTag = tab.testTag,
                        showSelectedCheckmark = false
                    )
                }
            }
            GlassTabs(
                items = tabItems,
                selectedIndex = selectedTab.ordinal,
                onSelect = { index ->
                    SystemPerfTab.entries.getOrNull(index)?.let { selectedTab = it }
                },
                variant = GlassTabVariant.CHIP,
                minScrollableTabWidth = 86.dp,
                modifier = Modifier
                    .padding(horizontal = horizontalPadding, vertical = 4.dp)
                    .testTag("sysperf_pill_tabs")
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val scrollState = rememberScrollState()
                val contentModifier = if (selectedTab == SystemPerfTab.ALL_VITALS) {
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = horizontalPadding)
                        .padding(top = 8.dp, bottom = bottomClearance)
                } else {
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = horizontalPadding)
                        .padding(top = 8.dp, bottom = bottomClearance)
                }
                Column(
                    modifier = contentModifier,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 820.dp)
                    ) {
                        val effectivePriority = LocalEffectivePerformancePriority.current
                        val reducedMotion = LocalReducedMotion.current
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                if (reducedMotion) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val enterDuration = MotionTokens.stateDurationMillis(effectivePriority, reducedMotion)
                                    val exitDuration = (enterDuration * 0.67f).toInt().coerceAtLeast(60)
                                    fadeIn(tween(enterDuration, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(exitDuration, easing = FastOutSlowInEasing))
                                }
                            },
                            label = "sysperf_tab_transition"
                        ) { tab ->
                            when (tab) {
                                SystemPerfTab.ALL_VITALS -> AllVitalsTabContent(
                                    perfState = perfState,
                                    uiState = uiState,
                                    onSelectTab = { selectedTab = it },
                                    onOpenSelfTest = onOpenSelfTest
                                )

                                SystemPerfTab.APP_AND_RAM -> AppAndRamTabContent(
                                    perfState = perfState,
                                    trendSamples = trendSamples,
                                    hourlyRollups = hourlyRollups,
                                    events = serviceEvents,
                                    onClearHistory = { monitor.clearHistory(); monitor.clearTrends() },
                                    onOpenSelfTest = onOpenSelfTest
                                )

                                SystemPerfTab.SERVICES -> ServicesTabContent(
                                    uiState = uiState,
                                    healthReport = healthReport,
                                    onHealthRecheck = { healthRecheckTick++ },
                                    onRequestEnableFirewall = onRequestEnableFirewall,
                                    onDisableFirewall = onDisableFirewall,
                                    onOpenDnsProtection = onOpenDnsProtection,
                                    onOpenVpnHub = onOpenVpnHub,
                                    onOpenSniDpi = onOpenSniDpi,
                                    onToggleLowPowerMode = onToggleLowPowerMode,
                                    onToggleDeepMonitor = onToggleDeepMonitor,
                                    onClearHistory = { monitor.clearHistory() },
                                    onOpenSelfTest = onOpenSelfTest,
                                    advancedPreferences = advancedPreferences,
                                    onHealthAction = onHealthAction,
                                    perfState = perfState
                                )

                                SystemPerfTab.THERMALS -> ThermalsTabContent(
                                    perfState = perfState,
                                    onClearHistory = { monitor.clearHistory() },
                                    onOpenSelfTest = onOpenSelfTest
                                )

                                SystemPerfTab.NETWORK -> NetworkStatsTabContent(
                                    uiState = uiState,
                                    onOpenSelfTest = onOpenSelfTest,
                                    onResetNetworkStats = onResetNetworkStats
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
