package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    // Status accent for the bar's glass orb and dots (green when the firewall is on, red when off).
    // Null keeps the theme's primary colour.
    accentColor: Color? = null,
    // Provider colour of the current VPN profile; tints the VPN tab's glass orb when it is selected.
    vpnAccentColor: Color? = null,
    modifier: Modifier = Modifier
) {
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

    val isAurora = com.aistudio.netgate.ui.theme.LocalRawThemeStyle.current.let {
        it == com.aistudio.netgate.data.model.NetGateThemeStyle.AURORA_BUBBLE
    }
    val tabIcons = ArrayList<ImageVector>()
    for (tab in visibleTabs) {
        tabIcons.add(tab.resolveIcon())
    }
    val activeTabIcons = ArrayList<ImageVector>()
    for (tabId in visibleTabs) {
        activeTabIcons.add(if (isAurora) AuroraBubbleIcons.forTabActive(tabId) else tabId.resolveIcon())
    }
    val items = remember(
        visibleTabs,
        tabIcons,
        activeTabIcons,
        accentColor,
        vpnAccentColor,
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
                activeIcon = activeTabIcons[idx],
                inactiveIcon = tabIcons[idx],
                label = tabId.title,
                contentDescription = tabId.contentDescriptionText(),
                testTag = tabId.testTag,
                accentColor = if (tabId == BottomNavTabId.VPN && vpnAccentColor != null) vpnAccentColor else accentColor,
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

    GlassTabs(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = {},
        variant = GlassTabVariant.BOTTOM_NAV,
        isDimmed = isConnectionInfoOpen,
        modifier = modifier.fillMaxWidth()
    )
}
