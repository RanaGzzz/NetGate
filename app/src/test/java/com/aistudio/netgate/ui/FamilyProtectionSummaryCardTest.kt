package com.aistudio.netgate.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FamilyProtectionSummaryCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `summary card shows policy values and no unsaved indicator`() {
        val profile = SmartProtectionProfile.BALANCED.name
        val policy = FamilyProtectionPolicy(
            profileId = profile,
            safeSearchMode = SafeSearchMode.STRICT,
            youtubeRestrictionMode = YouTubeRestrictedMode.MODERATE
        )
        val resolved = FamilyPolicyResolver.resolveForProfile(profile, policy).getOrThrow()
        val state = FamilyProtectionUiState(
            activeProfileId = profile,
            resolvedPolicy = resolved,
            draftPolicy = policy // dirty, but indicator must be absent
        )
        composeRule.setContent {
            MaterialTheme {
                FamilyProtectionSummaryCard(familyState = state)
            }
        }
        composeRule.onNodeWithText("Family Protection").assertIsDisplayed()
        composeRule.onNodeWithText(profile).assertIsDisplayed()
        org.junit.Assert.assertTrue(
            runCatching { composeRule.onNodeWithText("Unsaved changes").assertIsDisplayed() }.isFailure
        )
    }
}
