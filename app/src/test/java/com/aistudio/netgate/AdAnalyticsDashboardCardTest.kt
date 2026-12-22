package com.aistudio.netgate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.ui.components.AdAnalyticsDashboardCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AdAnalyticsDashboardCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `empty analytics renders standby shield and helpful empty message`() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                AdAnalyticsDashboardCard(
                    analytics = AdAnalyticsSummary(),
                    isThreatShieldActive = false
                )
            }
        }

        composeRule.onNodeWithTag("ad_analytics_dashboard_card").assertIsDisplayed()
        composeRule.onNodeWithTag("blocked_activity_shield_pill").assertIsDisplayed()
        composeRule.onNodeWithText("THREAT SHIELD: STANDBY").assertIsDisplayed()
        composeRule.onNodeWithText("Blocked Activity").assertIsDisplayed()
        composeRule.onNodeWithText(
            "No blocked requests recorded yet. Browse with the firewall active to fill this in."
        ).assertIsDisplayed()
    }

    @Test
    fun `populated analytics renders domains hits apps request bars and active shield`() {
        val sample = AdAnalyticsSummary(
            totalRequests = 6500L,
            totalBlockedRequests = 5880L,
            adsBlocked = 4100L,
            trackersBlocked = 1400L,
            telemetryBlocked = 380L,
            topBlockedDomains = listOf(
                TopDomainStat("mdp-appconf-sg.heytapdl.com", 4295L, AdBlockReason.ADS, "OISD"),
                TopDomainStat("graph.facebook.com", 331L, AdBlockReason.TRACKER, "EasyPrivacy"),
                TopDomainStat("o33249.ingest.sentry.io", 268L, AdBlockReason.TELEMETRY, "OISD"),
                TopDomainStat("www.google-analytics.com", 205L, AdBlockReason.TRACKER, "EasyPrivacy"),
                TopDomainStat("analytics.google.com", 157L, AdBlockReason.TRACKER, "EasyPrivacy")
            ),
            topApps = listOf(
                TopAppStat("com.oplus.bds", "Basic Data Services", 4449L, 4270L),
                TopAppStat("com.android.chrome", "Chrome", 1470L, 830L),
                TopAppStat("com.openai.chatgpt", "ChatGPT", 716L, 377L),
                TopAppStat("com.whatsapp", "WhatsApp", 646L, 0L)
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.LIGHT, themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AdAnalyticsDashboardCard(
                        analytics = sample,
                        isThreatShieldActive = true
                    )
                }
            }
        }

        composeRule.onNodeWithTag("ad_analytics_dashboard_card").assertIsDisplayed()
        composeRule.onNodeWithText("THREAT SHIELD: ACTIVE").assertIsDisplayed()
        composeRule.onNodeWithText("5,880").assertIsDisplayed()
        composeRule.onNodeWithText("TOP BLOCKED DOMAINS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("mdp-appconf-sg.heytapdl.com").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("4,295 hits").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("TOP APPS GENERATING REQUESTS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Basic Data Services").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("96% blocked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("0 blocked").performScrollTo().assertIsDisplayed()
    }
}
