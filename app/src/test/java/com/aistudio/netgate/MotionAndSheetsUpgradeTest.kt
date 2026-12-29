package com.aistudio.netgate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.ui.WebsiteBlockerContent
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.components.AppDetailBottomSheet
import com.aistudio.netgate.ui.components.ConnectionInfoSheet
import com.aistudio.netgate.ui.components.NotificationCenterSheet
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class MotionAndSheetsUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `multi-detent ConnectionInfoSheet shows interactive drag handle and handles rapid taps`() {
        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.CYBER_SLATE,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS
            ) {
                ConnectionInfoSheet(
                    details = ConnectionDetails(
                        activeNetworkType = ActiveNetworkType.WIFI,
                        wifiSsid = "Home-5G"
                    ),
                    onRefresh = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("connection_info_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("frosted_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHasClickAction()

        // Rapid double-tap on drag handle toggles Peek <-> Expanded without queueing/crashing
        composeRule.onNodeWithTag("frosted_sheet_drag_handle").performClick()
        composeRule.onNodeWithTag("frosted_sheet_drag_handle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("connection_info_sheet").assertIsDisplayed()
    }

    @Test
    fun `multi-detent AppDetailBottomSheet and NotificationCenterSheet render interactive drag handle`() {
        var showNotifications by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK) {
                if (!showNotifications) {
                    AppDetailBottomSheet(
                        app = ManagedApp(
                            packageName = "com.example.chat",
                            appName = "ChatApp",
                            isSystemApp = false,
                            hasInternetPermission = true,
                            blockWifi = false,
                            blockMobileData = true
                        ),
                        activeNetworkType = ActiveNetworkType.WIFI,
                        isFirewallActive = true,
                        nowMillis = 1_750_000_000_000L,
                        loadIcon = { null },
                        onUpdateRule = { _, _ -> },
                        onScheduleTimer = { _, _ -> },
                        onCancelTimer = {},
                        onDismiss = {}
                    )
                } else {
                    NotificationCenterSheet(
                        notifications = emptyList(),
                        unreadCount = 0,
                        onMarkRead = {},
                        onMarkAllRead = {},
                        onClearRead = {},
                        onDeleteNotification = {},
                        onNavigateAction = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("frosted_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHasClickAction()

        showNotifications = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notification_center_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("frosted_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHasClickAction()
    }

    @Test
    fun `WebsiteBlockerContent expands Blocked Activity inspector filters domains and collapses cleanly`() {
        val sampleAnalytics = AdAnalyticsSummary(
            totalRequests = 9200L,
            totalBlockedRequests = 6400L,
            adsBlocked = 4100L,
            trackersBlocked = 1900L,
            telemetryBlocked = 400L,
            topBlockedDomains = listOf(
                TopDomainStat("ads.example.com", 2400L, AdBlockReason.ADS, "OISD"),
                TopDomainStat("doubleclick.net", 1700L, AdBlockReason.ADS, "AdGuard"),
                TopDomainStat("graph.facebook.com", 1100L, AdBlockReason.TRACKER, "EasyPrivacy"),
                TopDomainStat("pixel.facebook.com", 800L, AdBlockReason.TRACKER, "EasyPrivacy"),
                TopDomainStat("metrics.telemetry.io", 400L, AdBlockReason.TELEMETRY, "OISD"),
                TopDomainStat("sixth-hidden-tracker.net", 210L, AdBlockReason.TRACKER, "EasyPrivacy")
            ),
            topApps = listOf(
                TopAppStat("com.android.chrome", "Chrome", 5400L, 4200L),
                TopAppStat("com.social.app", "SocialApp", 2200L, 1400L)
            )
        )

        var reducedMotion by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.CYBER_SLATE) {
                CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                    Box(modifier = Modifier.size(width = 410.dp, height = 840.dp)) {
                        WebsiteBlockerContent(
                            state = WebsiteBlockerUiState(
                                isAdBlockerEnabled = true,
                                analytics = sampleAnalytics
                            ),
                            allManagedApps = emptyList(),
                            isFirewallActive = true,
                            connectionDetails = ConnectionDetails(),
                            loadIcon = { null },
                            onSelectFilterMode = {},
                            onAddWebsiteRule = { _, _ -> },
                            onToggleWebsiteRuleEnabled = { _, _ -> },
                            onDeleteWebsiteRule = {},
                            onClearWebsiteRules = {},
                            onToggleBypassApp = {},
                            onClearBypassApps = {},
                            onToggleAdBlocker = {},
                            onToggleAdFilterList = { _, _ -> },
                            onSyncAdFilterLists = {},
                            onToggleEssentialPassthrough = {},
                            onToggleUseDohUpstream = {},
                            onToggleHttpsProxy = {},
                            onSelectProxyPort = {},
                            onToggleProxyStripTracking = {},
                            onToggleSafeSearch = {},
                            onSelectYoutubeMode = {},
                            onToggleYoutubeAdBlock = {},
                            onSelectSniPreset = {},
                            onSaveCustomSniProxy = { _, _ -> },
                            onSelectDpiMode = {},
                            onSelectDpiChunkSize = {},
                            onToggleDpiIdleKeepAlive = {},
                            onToggleBlockQuic = {},
                            onToggleAntiDnsPoison = {},
                            onSelectDnsTransportMode = {},
                            onFlushDpiCache = {},
                            onAddCustomAdFilterList = { _, _, _ -> },
                            onDeleteCustomAdFilterList = {},
                            onCopiedProxyEndpoint = {},
                            onClearDnsLogs = {},
                            onRequestEnableFirewall = {},
                            onOpenDnsProtection = {}
                        )
                    }
                }
            }
        }

        // Open the Analytics tab where the Blocked Activity card lives
        composeRule.onNodeWithText("Analytics").performClick()
        composeRule.waitForIdle()

        // Scroll to Blocked Activity card & tap to expand inspector
        composeRule.onNodeWithTag("ad_blocker_analytics_list")
            .performScrollToNode(hasTestTag("ad_analytics_dashboard_card"))
        composeRule.onNodeWithText("Analytics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_analytics_dashboard_card").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Inspector opens with 6th hidden domain visible (scroll inside LazyColumn on 470dp Robolectric viewport) and filter chips interactive
        composeRule.onNodeWithTag("blocked_activity_inspector").assertIsDisplayed()
        composeRule.onNodeWithTag("blocked_inspector_list")
            .performScrollToNode(hasText("sixth-hidden-tracker.net"))
        composeRule.onNodeWithText("sixth-hidden-tracker.net").assertIsDisplayed()

        // Filter to Trackers -> hides Ads domain, retains Tracker domains
        composeRule.onNodeWithTag("blocked_inspector_filter_trackers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocked_inspector_list")
            .performScrollToNode(hasText("graph.facebook.com"))
        composeRule.onNodeWithText("graph.facebook.com").assertIsDisplayed()
        composeRule.onNodeWithTag("blocked_inspector_list")
            .performScrollToNode(hasText("sixth-hidden-tracker.net"))
        composeRule.onNodeWithText("sixth-hidden-tracker.net").assertIsDisplayed()
        composeRule.onNodeWithText("ads.example.com").assertDoesNotExist()

        // Filter to Custom -> scroll horizontal filter row & show empty filter state
        composeRule.onNodeWithTag("blocked_inspector_filter_row")
            .performScrollToNode(hasTestTag("blocked_inspector_filter_custom"))
        composeRule.onNodeWithTag("blocked_inspector_filter_custom").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocked_inspector_empty_filter").assertIsDisplayed()

        // Close button collapses back to dashboard
        composeRule.onNodeWithTag("blocked_activity_inspector_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_blocker_analytics_list").assertIsDisplayed()

        // Verify Reduced Motion path expands and collapses cleanly
        reducedMotion = true
        composeRule.onNodeWithTag("ad_blocker_analytics_list")
            .performScrollToNode(hasTestTag("ad_analytics_dashboard_card"))
        composeRule.onNodeWithTag("ad_analytics_dashboard_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocked_activity_inspector").assertIsDisplayed()
        composeRule.onNodeWithTag("blocked_activity_inspector_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_blocker_analytics_list").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1024dp-h768dp")
    fun `WebsiteBlockerContent expands and collapses Blocked Activity inspector cleanly on wide layout`() {
        val sampleAnalytics = AdAnalyticsSummary(
            totalRequests = 1200L,
            totalBlockedRequests = 900L,
            adsBlocked = 900L,
            topBlockedDomains = listOf(
                TopDomainStat("ads.wide-tablet.com", 900L, AdBlockReason.ADS, "OISD")
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.size(width = 960.dp, height = 720.dp)) {
                    WebsiteBlockerContent(
                        state = WebsiteBlockerUiState(
                            isAdBlockerEnabled = true,
                            analytics = sampleAnalytics
                        ),
                        allManagedApps = emptyList(),
                        isFirewallActive = true,
                        connectionDetails = ConnectionDetails(),
                        loadIcon = { null },
                        onSelectFilterMode = {},
                        onAddWebsiteRule = { _, _ -> },
                        onToggleWebsiteRuleEnabled = { _, _ -> },
                        onDeleteWebsiteRule = {},
                        onClearWebsiteRules = {},
                        onToggleBypassApp = {},
                        onClearBypassApps = {},
                        onToggleAdBlocker = {},
                        onToggleAdFilterList = { _, _ -> },
                        onSyncAdFilterLists = {},
                        onToggleEssentialPassthrough = {},
                        onToggleUseDohUpstream = {},
                        onToggleHttpsProxy = {},
                        onSelectProxyPort = {},
                        onToggleProxyStripTracking = {},
                        onToggleSafeSearch = {},
                        onSelectYoutubeMode = {},
                        onToggleYoutubeAdBlock = {},
                        onSelectSniPreset = {},
                        onSaveCustomSniProxy = { _, _ -> },
                        onSelectDpiMode = {},
                        onSelectDpiChunkSize = {},
                        onToggleDpiIdleKeepAlive = {},
                        onToggleBlockQuic = {},
                        onToggleAntiDnsPoison = {},
                        onSelectDnsTransportMode = {},
                        onFlushDpiCache = {},
                        onAddCustomAdFilterList = { _, _, _ -> },
                        onDeleteCustomAdFilterList = {},
                        onCopiedProxyEndpoint = {},
                        onClearDnsLogs = {},
                        onRequestEnableFirewall = {},
                        onOpenDnsProtection = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Analytics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_blocker_analytics_list")
            .performScrollToNode(hasTestTag("ad_analytics_dashboard_card"))
        composeRule.onNodeWithTag("ad_analytics_dashboard_card").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocked_activity_inspector").assertIsDisplayed()
        composeRule.onNodeWithText("ads.wide-tablet.com").assertIsDisplayed()
        composeRule.onNodeWithTag("blocked_activity_inspector_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_blocker_analytics_list")
            .performScrollToNode(hasTestTag("ad_analytics_dashboard_card"))
        composeRule.onNodeWithTag("ad_analytics_dashboard_card").assertIsDisplayed()
    }
}
