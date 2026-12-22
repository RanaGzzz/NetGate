package com.aistudio.netgate

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.ui.components.StartupSplashOverlay
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class StartupSplashTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `startup splash overlay displays NetGate branding and dismisses on skip`() {
        var dismissed = false
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            NetGateTheme {
                StartupSplashOverlay(
                    isFirewallActive = true,
                    onDismissed = { dismissed = true }
                )
            }
        }

        // Advance past entrance delay so emblem, title, and telemetry card are visible
        composeRule.mainClock.advanceTimeBy(700L)

        composeRule.onNodeWithTag("startup_splash_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("startup_version_badge").assertIsDisplayed()
        composeRule.onNodeWithText("NetGate").assertIsDisplayed()
        composeRule.onNodeWithText("Per-App Firewall • DNS & Ad Shield").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("NetGate animated security shield emblem").assertIsDisplayed()

        composeRule.onNodeWithTag("startup_telemetry_card").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Rules").assertIsDisplayed()
        composeRule.onNodeWithText("DNS Resolver").assertIsDisplayed()
        composeRule.onNodeWithText("Traffic Monitor").assertIsDisplayed()

        composeRule.onNodeWithTag("startup_skip_button").performClick()
        composeRule.mainClock.autoAdvance = true
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()

        assertTrue(dismissed)
    }

    @Test
    fun `startup splash advances boot stages over extended duration before auto dismiss`() {
        var dismissed = false
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
                dynamicColor = false,
                blurAnimationEnabled = true
            ) {
                StartupSplashOverlay(
                    isFirewallActive = true,
                    onDismissed = { dismissed = true }
                )
            }
        }

        // Initial stage 0: Firewall Rules arming, others queued
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithTag("startup_check_status_firewall").assertTextEquals("ARMING")
        composeRule.onNodeWithTag("startup_check_status_dns").assertTextEquals("QUEUED")
        composeRule.onNodeWithTag("startup_check_status_monitor").assertTextEquals("QUEUED")
        assertFalse(dismissed)

        // Around 1.35s: still visible (longer than previous 1.18s hold), DNS & Monitor progressing
        composeRule.mainClock.advanceTimeBy(1250L)
        assertFalse(dismissed)
        composeRule.onNodeWithTag("startup_check_status_firewall").assertTextEquals("READY")
        composeRule.onNodeWithTag("startup_check_status_dns").assertTextEquals("READY")
        composeRule.onNodeWithTag("startup_check_status_monitor").assertTextEquals("ARMING")

        // Stage 3 ready state before exit (~2.0s < 2.22s hold)
        composeRule.mainClock.advanceTimeBy(650L)
        assertFalse(dismissed)
        composeRule.onNodeWithTag("startup_check_status_monitor").assertTextEquals("READY")
        composeRule.onNodeWithText("NetGate Shield Active").assertIsDisplayed()

        // Complete hold + exit animation
        composeRule.mainClock.autoAdvance = true
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun `startup splash adapts cleanly to custom Material You light and dark color schemes`() {
        val dynamicLightScheme = lightColorScheme(
            primary = Color(0xFF6750A4),
            secondary = Color(0xFF625B71),
            tertiary = Color(0xFF7D5260)
        )
        val dynamicDarkScheme = darkColorScheme(
            primary = Color(0xFFD0BCFF),
            secondary = Color(0xFFCCC2DC),
            tertiary = Color(0xFFEFB8C8)
        )
        val useDarkState = mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            val scheme = if (useDarkState.value) dynamicDarkScheme else dynamicLightScheme
            MaterialTheme(colorScheme = scheme) {
                StartupSplashOverlay(
                    isFirewallActive = useDarkState.value,
                    onDismissed = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(700L)
        composeRule.onNodeWithTag("startup_splash_overlay").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Rules").assertIsDisplayed()

        useDarkState.value = true
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithTag("startup_telemetry_card").assertIsDisplayed()
        composeRule.onNodeWithText("Traffic Monitor").assertIsDisplayed()
    }
}
