package com.aistudio.netgate

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.components.AppearanceSettingsAccordionBody
import com.aistudio.netgate.ui.theme.GlassBlurStyle
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.theme.assessDeviceVisualPerformancePriority
import com.aistudio.netgate.ui.theme.resolveEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.useBlurStyle
import com.aistudio.netgate.ui.theme.wcagContrastRatio
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VisualExperienceUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `VisualPerformancePriority defaults to BALANCED and round-trips in DataStore preferences`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = FirewallPreferences(context)

        val initial = prefs.preferencesFlow.first()
        assertEquals(VisualPerformancePriority.BALANCED, initial.visualPerformancePriority)

        prefs.setVisualPerformancePriority(VisualPerformancePriority.VISUAL_QUALITY)
        assertEquals(VisualPerformancePriority.VISUAL_QUALITY, prefs.preferencesFlow.first().visualPerformancePriority)

        prefs.setVisualPerformancePriority(VisualPerformancePriority.BATTERY_EFFICIENCY)
        assertEquals(VisualPerformancePriority.BATTERY_EFFICIENCY, prefs.preferencesFlow.first().visualPerformancePriority)

        prefs.setVisualPerformancePriority(VisualPerformancePriority.BALANCED)
        assertEquals(VisualPerformancePriority.BALANCED, prefs.preferencesFlow.first().visualPerformancePriority)
    }

    @Test
    fun `VisualPerformancePriority is independent of BlurEngineStyle blurIntensity and animateMotion`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = FirewallPreferences(context)

        prefs.setBlurEngineStyle(BlurEngineStyle.LIQUID_GLASS)
        prefs.setBlurIntensity(0.75f)
        prefs.setBlurAnimationEnabled(true)
        prefs.setVisualPerformancePriority(VisualPerformancePriority.BATTERY_EFFICIENCY)

        val state = prefs.preferencesFlow.first()
        assertEquals(BlurEngineStyle.LIQUID_GLASS, state.blurEngineStyle)
        assertEquals(0.75f, state.blurIntensity, 0.001f)
        assertTrue(state.isBlurAnimationEnabled)
        assertEquals(VisualPerformancePriority.BATTERY_EFFICIENCY, state.visualPerformancePriority)

        prefs.setVisualPerformancePriority(VisualPerformancePriority.VISUAL_QUALITY)
        val updated = prefs.preferencesFlow.first()
        assertEquals(BlurEngineStyle.LIQUID_GLASS, updated.blurEngineStyle)
        assertEquals(0.75f, updated.blurIntensity, 0.001f)
        assertTrue(updated.isBlurAnimationEnabled)
        assertEquals(VisualPerformancePriority.VISUAL_QUALITY, updated.visualPerformancePriority)
    }

    @Test
    fun `resolveEffectivePerformancePriority gracefully handles Low Power Mode Reduce Transparency and pre-Android 12`() {
        // Normal modern device
        assertEquals(
            VisualPerformancePriority.VISUAL_QUALITY,
                            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.VISUAL_QUALITY,
                reduceTransparency = false,
                blurSupported = true
            )
        )
        assertEquals(
            VisualPerformancePriority.BALANCED,
                            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.BALANCED,
                reduceTransparency = false,
                blurSupported = true
            )
        )
        assertEquals(
            VisualPerformancePriority.BATTERY_EFFICIENCY,
                            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.BATTERY_EFFICIENCY,
                reduceTransparency = false,
                blurSupported = true
            )
        )

        // Low Power Mode no longer forces visual priority (telemetry only)
        assertEquals(
            VisualPerformancePriority.VISUAL_QUALITY,
            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.VISUAL_QUALITY,
                reduceTransparency = false,
                blurSupported = true
            )
        )
        assertEquals(
            VisualPerformancePriority.BALANCED,
            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.BALANCED,
                reduceTransparency = false,
                blurSupported = true
            )
        )

        // Reduce transparency step-down
        assertEquals(
            VisualPerformancePriority.BATTERY_EFFICIENCY,
                            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.VISUAL_QUALITY,
                reduceTransparency = true,
                blurSupported = true
            )
        )

        // Pre-Android S (no RenderEffect) steps VISUAL_QUALITY down to BALANCED
        assertEquals(
            VisualPerformancePriority.BALANCED,
                            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.VISUAL_QUALITY,
                reduceTransparency = false,
                blurSupported = false
            )
        )
        // Pre-Android S keeps BALANCED and BATTERY_EFFICIENCY intact
        assertEquals(
            VisualPerformancePriority.BALANCED,
                            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.BALANCED,
                reduceTransparency = false,
                blurSupported = false
            )
        )
        assertEquals(
            VisualPerformancePriority.BATTERY_EFFICIENCY,
                            resolveEffectivePerformancePriority(
                savedPriority = VisualPerformancePriority.BATTERY_EFFICIENCY,
                reduceTransparency = false,
                blurSupported = false
            )
        )
    }

    @Test
    fun `all 6 BlurEngineStyle presets have distinct optical parameters`() {
        val styles = BlurEngineStyle.entries
        assertEquals(7, styles.size)

        // OFF has zero blur
        assertEquals(0f, BlurEngineStyle.OFF.modalBlurDp, 0.001f)
        assertEquals(0f, BlurEngineStyle.OFF.grainStrength, 0.001f)

        // SOFT_GLASS vs ACRYLIC_PRO vs ULTRA_FROST vs MORPH vs LIQUID_GLASS differentiation
        assertTrue(BlurEngineStyle.SOFT_GLASS.modalBlurDp < BlurEngineStyle.ACRYLIC_PRO.modalBlurDp)
        assertTrue(BlurEngineStyle.ACRYLIC_PRO.modalBlurDp < BlurEngineStyle.ULTRA_FROST.modalBlurDp)
        assertTrue(BlurEngineStyle.ULTRA_FROST.frostVeilStrength > BlurEngineStyle.ACRYLIC_PRO.frostVeilStrength)
        assertTrue(BlurEngineStyle.ULTRA_FROST.grainStrength > BlurEngineStyle.SOFT_GLASS.grainStrength)

        // Refractive styles
        assertTrue(BlurEngineStyle.LIQUID_GLASS.refractionFactor > 0.8f)
        assertTrue(BlurEngineStyle.LIQUID_GLASS.dispersionFactor > 0.8f)
        assertTrue(BlurEngineStyle.MORPH.saturationBoost > 1.15f)

        // Every style must have unique configuration signature
        val distinctSignatures = styles.map {
            "${it.modalBlurDp}_${it.frostVeilStrength}_${it.refractionFactor}_${it.dispersionFactor}_${it.highlightStrength}_${it.tintAlphaDark}"
        }.toSet()
        assertEquals(7, distinctSignatures.size)
    }

    @Test
    fun `useBlurStyle satisfies WCAG 4_5 contrast ratio under all 3 priorities in Light and Dark`() {
        var priority by mutableStateOf(VisualPerformancePriority.BALANCED)
        var themeMode by mutableStateOf(ThemeMode.DARK)
        var capturedStyle: GlassBlurStyle? = null

        composeRule.setContent {
            NetGateTheme(
                themeMode = themeMode,
                visualPerformancePriority = priority,
                dynamicColor = false
            ) {
                capturedStyle = useBlurStyle()
                Box(modifier = Modifier.fillMaxSize()) {
                    Text(text = "WCAG Check")
                }
            }
        }

        VisualPerformancePriority.entries.forEach { p ->
            listOf(ThemeMode.DARK, ThemeMode.LIGHT).forEach { mode ->
                priority = p
                themeMode = mode
                composeRule.waitForIdle()

                val glass = capturedStyle
                assertNotNull("Captured GlassBlurStyle should not be null", glass)
                val activeRatio = wcagContrastRatio(glass!!.activeContentColor, glass.indicatorColor)
                val inactiveRatio = wcagContrastRatio(glass.inactiveContentColor, glass.containerColor)
                assertTrue("Active text contrast $activeRatio < 4.5 for $p / $mode", activeRatio >= 4.5f)
                assertTrue("Inactive text contrast $inactiveRatio < 4.5 for $p / $mode", inactiveRatio >= 4.5f)
            }
        }
    }

    @Test
    fun `AppearanceSettings accordion allows selecting Visual Performance Priority options`() {
        var selectedPriority by mutableStateOf(VisualPerformancePriority.BALANCED)
        var selectedIntensity by mutableStateOf(1.0f)

        composeRule.setContent {
            NetGateTheme(
                visualPerformancePriority = selectedPriority,
                dynamicColor = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    AppearanceSettingsAccordionBody(
                        preferences = FirewallPreferencesState(
                            visualPerformancePriority = selectedPriority,
                            blurIntensity = selectedIntensity
                        ),
                        onThemeModeChange = {},
                        onThemeStyleChange = {},
                        onToggleDynamicColor = {},
                        onBlurStyleChange = {},
                        onBlurIntensityChange = { selectedIntensity = it },
                        onToggleBlurAnimation = {},
                        onVisualPerformancePriorityChange = { selectedPriority = it },
                        onOpenBackgroundAnimation = {},
                        onAppIconChange = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("performance_priority_settings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("performance_priority_preview_pill").assertIsDisplayed()

        // Expand the accordion
        composeRule.onNodeWithTag("performance_priority_accordion_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Select Visual Quality
        composeRule.onNodeWithTag("performance_priority_visual_quality").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(VisualPerformancePriority.VISUAL_QUALITY, selectedPriority)

        // Select Battery Efficiency
        composeRule.onNodeWithTag("performance_priority_battery_efficiency").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(VisualPerformancePriority.BATTERY_EFFICIENCY, selectedPriority)

        // Select Balanced (Default)
        composeRule.onNodeWithTag("performance_priority_balanced").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(VisualPerformancePriority.BALANCED, selectedPriority)
    }

    @Test
    fun `toggling Low Power Mode does not change effective visual performance priority`() {
        var savedPriority by mutableStateOf(VisualPerformancePriority.BALANCED)
        var lowPower by mutableStateOf(false)
        var captured: VisualPerformancePriority? = null
        composeRule.setContent {
            NetGateTheme(
                visualPerformancePriority = savedPriority,
                lowPowerMode = lowPower,
                dynamicColor = false
            ) {
                captured = LocalEffectivePerformancePriority.current
                Box(modifier = Modifier.fillMaxSize())
            }
        }

        VisualPerformancePriority.entries.forEach { saved ->
            savedPriority = saved
            lowPower = false
            composeRule.waitForIdle()
            val withoutLowPower = captured

            lowPower = true
            composeRule.waitForIdle()
            val withLowPower = captured

            if (saved != VisualPerformancePriority.AUTO) {
                assertEquals(saved, withoutLowPower)
            }
            assertEquals(
                "effective priority changed when Low Power Mode toggled for saved=$saved",
                withoutLowPower,
                withLowPower
            )
        }
    }

    @Test
    fun `Auto selects device recommended profile and ignores Low Power Mode`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val recommended = assessDeviceVisualPerformancePriority(context)
        var lowPower by mutableStateOf(false)
        var captured: VisualPerformancePriority? = null
        composeRule.setContent {
            NetGateTheme(
                visualPerformancePriority = VisualPerformancePriority.AUTO,
                lowPowerMode = lowPower,
                dynamicColor = false
            ) {
                captured = LocalEffectivePerformancePriority.current
                Box(modifier = Modifier.fillMaxSize())
            }
        }
        composeRule.waitForIdle()
        assertEquals(recommended, captured)

        lowPower = true
        composeRule.waitForIdle()
        assertEquals(recommended, captured)
    }
}
