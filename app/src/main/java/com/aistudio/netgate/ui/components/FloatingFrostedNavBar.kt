package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.DataUsageSubTab

private fun BottomNavTabId.contentDescriptionText(): String = when (this) {
    BottomNavTabId.FIREWALL -> "Firewall"
    BottomNavTabId.AD_BLOCKER -> "Ad Block"
    BottomNavTabId.SNI_DPI -> "DPI Bypass"
    BottomNavTabId.VPN -> "VPN (WireGuard, OpenVPN & WARP)"
    BottomNavTabId.DNS -> "DNS"
    BottomNavTabId.HOTSPOT -> "Hotspot Share"
    BottomNavTabId.USAGE -> "Network Monitor"
    BottomNavTabId.WIFI -> "Wi-Fi"
    BottomNavTabId.SPEED_TEST -> "Speed Test"
    BottomNavTabId.SYSTEM_PERF -> "System & Performance"
    BottomNavTabId.TOOLS -> "Tools"
}

@Composable
private fun rememberResolvedNavBarItemsAndSelection(
    currentDestination: AppDestination,
    isSniDpiSelected: Boolean,
    currentDataUsageSubTab: DataUsageSubTab?,
    onSelectFirewall: () -> Unit,
    onSelectWebsites: () -> Unit,
    onSelectDataUsage: () -> Unit,
    onSelectDnsProtection: () -> Unit,
    onSelectHotspot: () -> Unit,
    onSelectVpnGuard: () -> Unit,
    onSelectSniDpi: () -> Unit,
    onSelectWifi: () -> Unit,
    onSelectSpeedTest: () -> Unit,
    onSelectSystemPerformance: () -> Unit,
    onSelectTools: () -> Unit
): Pair<List<GlassTabItem>, Int> {
    val config = LocalBottomNavConfig.current
    val visibleTabs = config.activeOrderedTabs

    val activeTabId: BottomNavTabId = when {
        isSniDpiSelected -> BottomNavTabId.SNI_DPI
        currentDestination == AppDestination.FIREWALL -> BottomNavTabId.FIREWALL
        currentDestination == AppDestination.WEBSITES -> BottomNavTabId.AD_BLOCKER
        currentDestination == AppDestination.VPN_GUARD -> BottomNavTabId.VPN
        currentDestination == AppDestination.DNS -> BottomNavTabId.DNS
        currentDestination == AppDestination.HOTSPOT -> BottomNavTabId.HOTSPOT
        currentDestination == AppDestination.DATA_USAGE -> {
            when (currentDataUsageSubTab) {
                DataUsageSubTab.WIFI -> BottomNavTabId.WIFI
                DataUsageSubTab.SPEED_TEST -> BottomNavTabId.SPEED_TEST
                else -> BottomNavTabId.USAGE
            }
        }
        currentDestination == AppDestination.SYSTEM_PERFORMANCE -> BottomNavTabId.SYSTEM_PERF
        currentDestination == AppDestination.TOOLS -> BottomNavTabId.TOOLS
        else -> BottomNavTabId.FIREWALL
    }

    val tabIcons = visibleTabs.map { tabId -> IconsaxTwoTone.bottomNavIcon(tabId) }
    val items = remember(
        visibleTabs,
        tabIcons,
        onSelectFirewall,
        onSelectWebsites,
        onSelectDataUsage,
        onSelectDnsProtection,
        onSelectHotspot,
        onSelectVpnGuard,
        onSelectSniDpi,
        onSelectWifi,
        onSelectSpeedTest,
        onSelectSystemPerformance,
        onSelectTools
    ) {
        visibleTabs.mapIndexed { idx, tabId ->
            GlassTabItem(
                activeIcon = tabIcons[idx],
                inactiveIcon = tabIcons[idx],
                label = tabId.title,
                contentDescription = tabId.contentDescriptionText(),
                testTag = tabId.testTag,
                // Null lets GlassTabs use the active theme's primary accent.
                accentColor = null,
                auroraTabId = tabId,
                onClick = when (tabId) {
                    BottomNavTabId.FIREWALL -> onSelectFirewall
                    BottomNavTabId.AD_BLOCKER -> onSelectWebsites
                    BottomNavTabId.SNI_DPI -> onSelectSniDpi
                    BottomNavTabId.VPN -> onSelectVpnGuard
                    BottomNavTabId.DNS -> onSelectDnsProtection
                    BottomNavTabId.HOTSPOT -> onSelectHotspot
                    BottomNavTabId.USAGE -> onSelectDataUsage
                    BottomNavTabId.WIFI -> onSelectWifi
                    BottomNavTabId.SPEED_TEST -> onSelectSpeedTest
                    BottomNavTabId.SYSTEM_PERF -> onSelectSystemPerformance
                    BottomNavTabId.TOOLS -> onSelectTools
                }
            )
        }
    }

    val selectedIndex = visibleTabs.indexOf(activeTabId)
    return items to selectedIndex
}

@Composable
fun FloatingFrostedNavBar(
    currentDestination: AppDestination,
    isConnectionInfoOpen: Boolean,
    onSelectFirewall: () -> Unit,
    onSelectWebsites: () -> Unit,
    onSelectDataUsage: () -> Unit = {},
    onSelectDnsProtection: () -> Unit,
    onSelectHotspot: () -> Unit = {},
    onSelectVpnGuard: () -> Unit = {},
    isSniDpiSelected: Boolean = false,
    onSelectSniDpi: () -> Unit = {},
    currentDataUsageSubTab: DataUsageSubTab? = null,
    onSelectWifi: () -> Unit = {},
    onSelectSpeedTest: () -> Unit = {},
    onSelectSystemPerformance: () -> Unit = {},
    onSelectTools: () -> Unit = {},
    // Retained for source compatibility. Group 1 draws the bottom navigation icons and
    // active indicator from the active theme accent, not from status/provider colors.
    @Suppress("UNUSED_PARAMETER") accentColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") vpnAccentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val (items, selectedIndex) = rememberResolvedNavBarItemsAndSelection(
        currentDestination = currentDestination,
        isSniDpiSelected = isSniDpiSelected,
        currentDataUsageSubTab = currentDataUsageSubTab,
        onSelectFirewall = onSelectFirewall,
        onSelectWebsites = onSelectWebsites,
        onSelectDataUsage = onSelectDataUsage,
        onSelectDnsProtection = onSelectDnsProtection,
        onSelectHotspot = onSelectHotspot,
        onSelectVpnGuard = onSelectVpnGuard,
        onSelectSniDpi = onSelectSniDpi,
        onSelectWifi = onSelectWifi,
        onSelectSpeedTest = onSelectSpeedTest,
        onSelectSystemPerformance = onSelectSystemPerformance,
        onSelectTools = onSelectTools
    )

    GlassTabs(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = {},
        variant = GlassTabVariant.BOTTOM_NAV,
        isDimmed = isConnectionInfoOpen,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun FloatingVerticalGlassRailBar(
    currentDestination: AppDestination,
    isConnectionInfoOpen: Boolean,
    onSelectFirewall: () -> Unit,
    onSelectWebsites: () -> Unit,
    onSelectDataUsage: () -> Unit = {},
    onSelectDnsProtection: () -> Unit,
    onSelectHotspot: () -> Unit = {},
    onSelectVpnGuard: () -> Unit = {},
    isSniDpiSelected: Boolean = false,
    onSelectSniDpi: () -> Unit = {},
    currentDataUsageSubTab: DataUsageSubTab? = null,
    onSelectWifi: () -> Unit = {},
    onSelectSpeedTest: () -> Unit = {},
    onSelectSystemPerformance: () -> Unit = {},
    onSelectTools: () -> Unit = {},
    isAutoHideMode: Boolean = false,
    autoHideVisible: Boolean = true,
    onRevealAutoHide: () -> Unit = {},
    onHideAutoHide: () -> Unit = {},
    onTabInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val config = LocalBottomNavConfig.current
    val context = LocalContext.current
    val (items, selectedIndex) = rememberResolvedNavBarItemsAndSelection(
        currentDestination = currentDestination,
        isSniDpiSelected = isSniDpiSelected,
        currentDataUsageSubTab = currentDataUsageSubTab,
        onSelectFirewall = onSelectFirewall,
        onSelectWebsites = onSelectWebsites,
        onSelectDataUsage = onSelectDataUsage,
        onSelectDnsProtection = onSelectDnsProtection,
        onSelectHotspot = onSelectHotspot,
        onSelectVpnGuard = onSelectVpnGuard,
        onSelectSniDpi = onSelectSniDpi,
        onSelectWifi = onSelectWifi,
        onSelectSpeedTest = onSelectSpeedTest,
        onSelectSystemPerformance = onSelectSystemPerformance,
        onSelectTools = onSelectTools
    )

    FloatingVerticalGlassRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = { onTabInteraction() },
        railSide = config.railSide,
        showLabels = config.railShowLabels,
        collapsed = config.railCollapsed,
        onToggleCollapse = { BottomNavConfigManager.toggleRailCollapsed(context) },
        isDimmed = isConnectionInfoOpen,
        isAutoHideMode = isAutoHideMode,
        autoHideVisible = autoHideVisible,
        onRevealAutoHide = onRevealAutoHide,
        onHideAutoHide = onHideAutoHide,
        modifier = modifier
    )
}
