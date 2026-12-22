package com.aistudio.netgate.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.security.SecurityEventLog
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class SecurityAuditSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        val ctx = RuntimeEnvironment.getApplication()
        SecurityEventLog.init(ctx)
        SecurityEventLog.clear()
        SecurityEventLog.record(
            type = "BIOMETRIC_AVAILABILITY_CHANGED",
            detail = "available=true",
            timestampMs = 1797202623589L
        )
    }

    @After
    fun tearDown() {
        SecurityEventLog.clear()
    }

    @Test
    fun securityAuditSheetRendersHumanReadableEventsGuideAndAllActionButtons() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SecurityAuditSheet(onDismiss = {})
            }
        }

        composeRule.onNodeWithTag("security_audit_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("security_audit_guide_card").assertIsDisplayed()
        composeRule.onNodeWithText("What This Log & Each Setting Does").assertIsDisplayed()

        composeRule.onNodeWithTag("security_audit_keep_100").assertIsDisplayed()
        composeRule.onNodeWithTag("security_audit_clear").assertIsDisplayed()
        composeRule.onNodeWithTag("security_audit_export").assertIsDisplayed()

        composeRule.onNodeWithText("Biometric Availability Changed").assertIsDisplayed()
        composeRule.onNodeWithText("Biometric unlock hardware is now available on this device.").assertIsDisplayed()

        composeRule.onNodeWithTag("security_audit_clear").performClick()
        composeRule.onNodeWithText("No security audit events recorded yet").assertIsDisplayed()
    }
}
