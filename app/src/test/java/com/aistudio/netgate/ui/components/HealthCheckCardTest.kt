package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.health.HealthAction
import com.aistudio.netgate.health.HealthActionKind
import com.aistudio.netgate.health.HealthCheckItem
import com.aistudio.netgate.health.HealthReport
import com.aistudio.netgate.health.HealthSeverity
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthCheckCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val report = HealthReport.of(
        items = listOf(
            HealthCheckItem(
                id = "tunnel",
                title = "Firewall & tunnel",
                severity = HealthSeverity.CRITICAL,
                explanation = "Firewall is enabled, but the NetGate service is not running.",
                action = HealthAction(HealthActionKind.ENABLE_FIREWALL, "Start firewall")
            ),
            HealthCheckItem(
                id = "dns-filtering",
                title = "DNS & filtering",
                severity = HealthSeverity.WARNING,
                explanation = "The tunnel is up, but no DNS queries have been observed, so the resolver path is not yet confirmed."
            ),
            HealthCheckItem(
                id = "database",
                title = "Database & configuration",
                severity = HealthSeverity.HEALTHY,
                explanation = "The rule database opened and its schema version was readable."
            )
        ),
        checkedAtMs = 1_000L
    )

    @Test
    fun `health card renders verdict items and fires the recommended action`() {
        var clicked: HealthAction? = null
        var rechecked = false

        composeRule.setContent {
            NetGateTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HealthCheckCard(
                        report = report,
                        onRecheck = { rechecked = true },
                        onAction = { clicked = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sysperf_health_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_health_item_tunnel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_health_item_dns-filtering").assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_health_item_database").assertIsDisplayed()

        composeRule.onNodeWithTag("sysperf_health_action_tunnel").performScrollTo().performClick()
        assertEquals(HealthActionKind.ENABLE_FIREWALL, clicked?.kind)

        composeRule.onNodeWithTag("sysperf_health_recheck").performScrollTo().performClick()
        assertTrue(rechecked)
    }
}
