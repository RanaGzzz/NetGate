package com.aistudio.netgate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.ui.components.BlockedActivityInspectorView
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.NetGateThemeStyle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class BlockedActivityInspectorSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `empty inspector explains no matching session activity`() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                BlockedActivityInspectorView(
                    analytics = AdAnalyticsSummary(),
                    isThreatShieldActive = false,
                    loadIcon = null,
                    onCollapse = {}
                )
            }
        }

        composeRule.onNodeWithTag("blocked_activity_inspector").assertIsDisplayed()
        composeRule.onNodeWithTag("blocked_inspector_scope").assertIsDisplayed()
        composeRule.onNodeWithTag("blocked_inspector_empty_filter").assertIsDisplayed()
    }

    @Test
    fun `populated inspector shows partial top lists and unknown attribution`() {
        val analytics = AdAnalyticsSummary(
            totalRequests = 10L,
            totalBlockedRequests = 3L,
            topBlockedDomains = listOf(
                TopDomainStat(
                    domain = "ads.example.test",
                    hits = 3L,
                    blockReason = AdBlockReason.ADS,
                    filterListName = "",
                    provenance = AdBlockProvenance.UNKNOWN
                )
            ),
            topApps = listOf(
                TopAppStat(
                    appPackage = "com.example.unknown",
                    appName = "",
                    totalRequests = 5L,
                    blockedRequests = 2L
                )
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                BlockedActivityInspectorView(
                    analytics = analytics,
                    isThreatShieldActive = true,
                    loadIcon = null,
                    onCollapse = {}
                )
            }
        }

        composeRule.onNodeWithTag("blocked_activity_inspector").assertIsDisplayed()
        composeRule.onNodeWithText("MATCHED BLOCKED DOMAINS (TOP 1)").assertIsDisplayed()
        composeRule.onNodeWithText("TOP APPS BY REQUESTS (TOP 1)").assertIsDisplayed()
        composeRule.onNodeWithText("Unknown").assertIsDisplayed()
        composeRule.onNodeWithText("com.example.unknown (attribution unavailable)").assertIsDisplayed()
    }


    @Test
    fun `inspector shows filter list metadata when provenance is missing`() {
        val analytics = AdAnalyticsSummary(
            topBlockedDomains = listOf(
                TopDomainStat(
                    domain = "ads.example.test",
                    hits = 3L,
                    blockReason = AdBlockReason.ADS,
                    filterListName = "EasyList",
                    provenance = AdBlockProvenance.UNKNOWN
                )
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                BlockedActivityInspectorView(
                    analytics = analytics,
                    isThreatShieldActive = true,
                    loadIcon = null,
                    onCollapse = {}
                )
            }
        }

        composeRule.onNodeWithText("EasyList").assertIsDisplayed()
    }

    @Test
    fun `inspector keeps total and blocked app counts distinct`() {
        val analytics = AdAnalyticsSummary(
            topApps = listOf(
                TopAppStat(
                    appPackage = "com.example.app",
                    appName = "Example",
                    totalRequests = 10L,
                    blockedRequests = 4L
                )
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                BlockedActivityInspectorView(
                    analytics = analytics,
                    isThreatShieldActive = true,
                    loadIcon = null,
                    onCollapse = {}
                )
            }
        }

        composeRule.onNodeWithText("Example").assertIsDisplayed()
        composeRule.onNodeWithText("40% blocked").assertIsDisplayed()
    }

    @Test
    fun `inspector renders no app rows when app list is empty`() {
        val analytics = AdAnalyticsSummary(
            topBlockedDomains = listOf(
                TopDomainStat(
                    domain = "ads.example.test",
                    hits = 3L,
                    blockReason = AdBlockReason.ADS
                )
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                BlockedActivityInspectorView(
                    analytics = analytics,
                    isThreatShieldActive = true,
                    loadIcon = null,
                    onCollapse = {}
                )
            }
        }

        composeRule.onNodeWithText("TOP APPS BY REQUESTS (TOP 0)").assertDoesNotExist()
    }
}
