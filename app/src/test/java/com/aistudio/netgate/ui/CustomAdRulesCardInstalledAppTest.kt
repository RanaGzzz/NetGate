package com.aistudio.netgate.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.model.InstalledAppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CustomAdRulesCardInstalledAppTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val installedApps = listOf(
        InstalledAppInfo("com.example.first", "First App", false, true),
        InstalledAppInfo("com.example.second", "Second App", false, true)
    )

    @Test
    fun selectingInstalledAppDisplaysLabelAndStoresPackage() {
        val added = mutableListOf<Triple<String, String?, String?>>()
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = emptyList(),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { type, domain, appPackage -> added.add(Triple(type, domain, appPackage)) },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithText("+ Add Rule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Global (no app)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("First App (com.example.first)").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("First App").assertIsDisplayed()
        composeRule.onNodeWithText("com.example.first").assertIsDisplayed()

        composeRule.onNodeWithText("Domain").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Domain").performTextInput("ads.example.com")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertTrue(added.isNotEmpty())
        assertEquals("ads.example.com", added.first().second)
        assertEquals("com.example.first", added.first().third)
    }

    @Test
    fun changingSelectedAppUpdatesPackage() {
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = emptyList(),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithText("+ Add Rule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Global (no app)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("First App (com.example.first)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("First App").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Second App (com.example.second)").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Second App").assertIsDisplayed()
        composeRule.onNodeWithText("com.example.second").assertIsDisplayed()
    }

    @Test
    fun globalScopeStoresNullPackage() {
        val added = mutableListOf<Triple<String, String?, String?>>()
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = emptyList(),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { type, domain, appPackage -> added.add(Triple(type, domain, appPackage)) },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithText("+ Add Rule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Domain").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Domain").performTextInput("safe.example.com")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertTrue(added.isNotEmpty())
        assertEquals("safe.example.com", added.first().second)
        assertEquals(null, added.first().third)
    }

    @Test
    fun switchingFromAppToGlobalClearsPackage() {
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = emptyList(),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithText("+ Add Rule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Global (no app)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("First App (com.example.first)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("First App").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Global (no app)").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Global (no app)").assertIsDisplayed()
        assertTrue(
            runCatching { composeRule.onNodeWithText("com.example.first").assertIsDisplayed() }.isFailure
        )
    }

    @Test
    fun existingAppSpecificRuleInitializesPackage() {
        val existing = AdCustomRuleEntity(
            id = "existing-app",
            ruleType = AdCustomRuleType.BLOCK,
            domain = "ads.example.com",
            appPackage = "com.example.first",
            isEnabled = true,
            profileId = "BALANCED"
        )
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = listOf(existing),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit ads.example.com").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("First App").assertIsDisplayed()
        composeRule.onNodeWithText("com.example.first").assertIsDisplayed()
    }

    @Test
    fun existingGlobalRuleRemainsGlobal() {
        val existing = AdCustomRuleEntity(
            id = "existing-global",
            ruleType = AdCustomRuleType.BLOCK,
            domain = "ads.example.com",
            appPackage = null,
            isEnabled = true,
            profileId = "BALANCED"
        )
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = listOf(existing),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit ads.example.com").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Global (no app)").assertIsDisplayed()
    }

    @Test
    fun editingDomainDoesNotChangeScope() {
        val existing = AdCustomRuleEntity(
            id = "existing-app",
            ruleType = AdCustomRuleType.BLOCK,
            domain = "ads.example.com",
            appPackage = "com.example.first",
            isEnabled = true,
            profileId = "BALANCED"
        )
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = listOf(existing),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit ads.example.com").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Domain").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Domain").performTextInput(".extra")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("com.example.first").assertIsDisplayed()
    }

    @Test
    fun missingPackageDisplaysSafelyAndIsPreserved() {
        val existing = AdCustomRuleEntity(
            id = "missing-app",
            ruleType = AdCustomRuleType.BLOCK,
            domain = "ads.example.com",
            appPackage = "com.missing.app",
            isEnabled = true,
            profileId = "BALANCED"
        )
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = listOf(existing),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit ads.example.com").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Unavailable app: com.missing.app").assertIsDisplayed()
        composeRule.onNodeWithText("com.missing.app").assertIsDisplayed()
    }

    @Test
    fun editingMissingPackageIsNotSilentlyGlobal() {
        val existing = AdCustomRuleEntity(
            id = "missing-app",
            ruleType = AdCustomRuleType.BLOCK,
            domain = "ads.example.com",
            appPackage = "com.missing.app",
            isEnabled = true,
            profileId = "BALANCED"
        )
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = listOf(existing),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit ads.example.com").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("com.missing.app").assertIsDisplayed()
        assertTrue(
            runCatching { composeRule.onNodeWithText("Global (no app)").assertIsDisplayed() }.isFailure
        )
    }

    @Test
    fun domainValidationRemainsEnforced() {
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = emptyList(),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = {},
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithText("+ Add Rule").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun editingExistingRulePreservesScopeOnSave() {
        val existing = AdCustomRuleEntity(
            id = "existing-app",
            ruleType = AdCustomRuleType.BLOCK,
            domain = "ads.example.com",
            appPackage = "com.example.first",
            isEnabled = true,
            profileId = "BALANCED"
        )
        val updated = mutableListOf<AdCustomRuleEntity>()
        composeRule.setContent {
            MaterialTheme {
                CustomAdRulesCard(
                    rules = listOf(existing),
                    installedApps = installedApps,
                    activeProfileId = "BALANCED",
                    onAdd = { _, _, _ -> },
                    onUpdate = { updated.add(it) },
                    onToggle = { _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit ads.example.com").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Domain").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Domain").performTextInput(".extra")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertTrue(updated.isNotEmpty())
        assertEquals("com.example.first", updated.first().appPackage)
    }
}