package com.aistudio.netgate.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.AdFilterListStatus
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.SmartProtectionProfile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AdultContentFilterDisabledStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val adultList = AdFilterListItem(
        id = "adult-strict",
        title = "NetAPI Adult Strict",
        description = "",
        sourceUrl = "",
        category = "Adult",
        isEnabled = false,
        domainCount = 1000,
        lastSyncedAt = 0L,
        status = AdFilterListStatus.UNAVAILABLE
    )

    @Test
    fun `adult filter selector and sync remain accessible while disabled`() {
        var captured: AdultContentFilteringConfig? = null
        val initialPolicy = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.BALANCED.name,
            adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = false,
                mode = AdultContentFilterMode.OFF
            )
        )
        composeRule.setContent {
            MaterialTheme {
                var familyState by remember {
                    mutableStateOf(FamilyProtectionUiState(draftPolicy = initialPolicy))
                }
                AdultContentFilterCard(
                    state = WebsiteBlockerUiState(adFilterLists = listOf(adultList)),
                    familyState = familyState,
                    onSetConfig = { cfg ->
                        captured = cfg
                        val current = familyState.draftPolicy ?: initialPolicy
                        familyState = familyState.copy(
                            draftPolicy = current.copy(adultContentFiltering = cfg)
                        )
                    },
                    onToggleAdFilterList = { _, _ -> },
                    onSyncAdFilterLists = {},
                    onSaveFamilyPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("NetAPI Adult Strict").assertIsDisplayed()
        composeRule.onNodeWithText("Select").assertIsDisplayed()
        composeRule.onNodeWithText("Sync / Download Lists").assertIsDisplayed()
        composeRule.onNodeWithText("Sync / Download Lists").assertIsEnabled()

        composeRule.onNodeWithText(
            "Status: Inactive. Selecting a list saves the choice; it does not enforce until enabled.",
            substring = true
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Select").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Selected").assertIsDisplayed()

        org.junit.Assert.assertNotNull(captured)
        org.junit.Assert.assertTrue(captured!!.filterListIds.contains("adult-strict"))
        org.junit.Assert.assertFalse(captured!!.isEnabled)
        org.junit.Assert.assertEquals(AdultContentFilterMode.OFF, captured!!.mode)

        org.junit.Assert.assertTrue(
            runCatching {
                composeRule.onNodeWithText("Status: Active selection", substring = true).assertIsDisplayed()
            }.isFailure
        )
    }
}
