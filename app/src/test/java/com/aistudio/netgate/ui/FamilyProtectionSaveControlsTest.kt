package com.aistudio.netgate.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.SmartProtectionProfile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FamilyProtectionSaveControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `floating save control is enabled and shows label when not saving`() {
        composeRule.setContent {
            MaterialTheme {
                UnsavedPolicyBarContent(
                    accent = androidx.compose.ui.graphics.Color.Red,
                    isDark = false,
                    onDiscard = {},
                    onSave = {},
                    isSaving = false
                )
            }
        }
        composeRule.onNodeWithTag("family_policy_save_button").assertIsEnabled()
        composeRule.onNodeWithText("Save Policy").assertIsDisplayed()
        // no progress indicator
        org.junit.Assert.assertTrue(
            runCatching { composeRule.onNodeWithTag("family_policy_save_progress").assertIsDisplayed() }.isFailure
        )
    }

    @Test
    fun `floating save control is disabled and shows progress while saving`() {
        composeRule.setContent {
            MaterialTheme {
                UnsavedPolicyBarContent(
                    accent = androidx.compose.ui.graphics.Color.Red,
                    isDark = false,
                    onDiscard = {},
                    onSave = {},
                    isSaving = true
                )
            }
        }
        composeRule.onNodeWithTag("family_policy_save_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("family_policy_save_progress").assertIsDisplayed()
        org.junit.Assert.assertTrue(
            runCatching { composeRule.onNodeWithText("Save Policy").assertIsDisplayed() }.isFailure
        )
    }

    @Test
    fun `adult content filter save button is enabled when not saving`() {
        composeRule.setContent {
            MaterialTheme {
                AdultContentFilterCard(
                    state = WebsiteBlockerUiState(),
                    familyState = FamilyProtectionUiState(isSaving = false, draftPolicy = FamilyProtectionPolicy(profileId = SmartProtectionProfile.BALANCED.name)),
                    onSetConfig = {},
                    onToggleAdFilterList = { _, _ -> },
                    onSyncAdFilterLists = {},
                    onSaveFamilyPolicy = {}
                )
            }
        }
        composeRule.onNodeWithTag("adult_content_filter_save_button").assertIsEnabled()
        composeRule.onNodeWithText("Save Changes").assertIsDisplayed()
    }

    @Test
    fun `adult content filter save button is disabled and shows progress while saving`() {
        composeRule.setContent {
            MaterialTheme {
                AdultContentFilterCard(
                    state = WebsiteBlockerUiState(),
                    familyState = FamilyProtectionUiState(isSaving = true, draftPolicy = FamilyProtectionPolicy(profileId = SmartProtectionProfile.BALANCED.name)),
                    onSetConfig = {},
                    onToggleAdFilterList = { _, _ -> },
                    onSyncAdFilterLists = {},
                    onSaveFamilyPolicy = {}
                )
            }
        }
        composeRule.onNodeWithTag("adult_content_filter_save_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("adult_content_filter_save_progress").assertIsDisplayed()
        org.junit.Assert.assertTrue(
            runCatching { composeRule.onNodeWithText("Save Changes").assertIsDisplayed() }.isFailure
        )
    }
}
