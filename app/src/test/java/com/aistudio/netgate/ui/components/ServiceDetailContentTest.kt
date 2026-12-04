package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.service.NetGateTraffic
import com.aistudio.netgate.service.ServiceEvent
import com.aistudio.netgate.service.ServiceEventKind
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ServiceDetailContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val model = ServiceDetailModel(
        service = LiveServiceId.VPN_SERVICE,
        title = "VPN service",
        status = "Running",
        running = true,
        rows = listOf(
            ServiceDetailRow("Service state", "Running"),
            ServiceDetailRow("TUN interface", "Active")
        ),
        traffic = NetGateTraffic.Unavailable,
        wakeLocks = emptyList(),
        events = listOf(
            ServiceEvent(
                service = LiveServiceId.VPN_SERVICE,
                kind = ServiceEventKind.STARTED,
                message = "Firewall service started",
                timestampMs = 1_000L
            )
        ),
        notes = listOf("Rules are enforced by the VPN tunnel.")
    )

    @Test
    fun `content shows rows unavailable traffic wake locks and events`() {
        composeRule.setContent {
            NetGateTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ServiceDetailContent(model)
                }
            }
        }

        composeRule.onNodeWithText("VPN service").assertIsDisplayed()
        // The status pill and the "Service state" row both say Running.
        composeRule.onAllNodesWithText("Running").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("TUN interface").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Not available").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Android did not report per-UID traffic counters", substring = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wake locks held").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Firewall service started", substring = true)
            .performScrollTo().assertIsDisplayed()
    }
}
