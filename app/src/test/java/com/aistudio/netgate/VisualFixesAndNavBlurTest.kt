package com.aistudio.netgate

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HapticFeedbackStrength
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.components.AnimatedAppBackground
import com.aistudio.netgate.ui.components.AppearanceSettingsAccordionBody
import com.aistudio.netgate.ui.components.BackgroundAnimationSheet
import com.aistudio.netgate.ui.components.BottomNavConfigManager
import com.aistudio.netgate.ui.components.FirewallSettingsSheet
import com.aistudio.netgate.ui.components.FrostedBackdrop
import com.aistudio.netgate.ui.components.FrostedSheetContainer
import com.aistudio.netgate.ui.components.LocalBottomNavConfig
import com.aistudio.netgate.ui.haptics.NetGateHapticConfig
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.haptics.NetGateHapticsController
import com.aistudio.netgate.ui.theme.BlurEngineConfig
import com.aistudio.netgate.ui.theme.GlassBlurStyle
import com.aistudio.netgate.ui.theme.LocalBlurEngineConfig
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.theme.ObsidianMercuryDarkColorScheme
import com.aistudio.netgate.ui.theme.useBlurStyle
import com.aistudio.netgate.ui.theme.wcagContrastRatio
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentLayer
import com.aistudio.netgate.ui.visual.engine.NativeBackdropBlurHolder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class VisualFixesAndNavBlurTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `BottomNavConfigManager persists and resets blurStyleOverride independently`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        assertNull(BottomNavConfigManager.configFlow.value.blurStyleOverride)

        BottomNavConfigManager.setBlurStyleOverride(context, BlurEngineStyle.ULTRA_FROST)
        assertEquals(BlurEngineStyle.ULTRA_FROST, BottomNavConfigManager.configFlow.value.blurStyleOverride)

        // Survives re-init from SharedPreferences.
        BottomNavConfigManager.reinitForTesting(context)
        assertEquals(BlurEngineStyle.ULTRA_FROST, BottomNavConfigManager.configFlow.value.blurStyleOverride)

        BottomNavConfigManager.setBlurStyleOverride(context, null)
        assertNull(BottomNavConfigManager.configFlow.value.blurStyleOverride)

        BottomNavConfigManager.setBlurStyleOverride(context, BlurEngineStyle.LIQUID_GLASS)
        BottomNavConfigManager.resetToDefaults(context)
        assertNull(BottomNavConfigManager.configFlow.value.blurStyleOverride)
    }

    @Test
    fun `useBlurStyle honors nav styleOverride even when global app blur is OFF`() {
        var effectiveBlurOn by mutableStateOf(false)
        var effectiveStyle by mutableStateOf(BlurEngineStyle.OFF)
        var useLiquid by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                CompositionLocalProvider(
                    LocalBlurEngineConfig provides BlurEngineConfig(
                        style = BlurEngineStyle.OFF,
                        intensity = 1f,
                        animateMotion = true,
                        performancePriority = VisualPerformancePriority.BALANCED
                    )
                ) {
                    val resolved = useBlurStyle(
                        useOverlayLiquid = true,
                        styleOverride = BlurEngineStyle.ULTRA_FROST
                    )
                    effectiveBlurOn = resolved.isBlurActive
                    effectiveStyle = resolved.blurStyle
                    useLiquid = resolved.useFletchLiquid
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(effectiveBlurOn)
        assertEquals(BlurEngineStyle.ULTRA_FROST, effectiveStyle)
        assertFalse(useLiquid)
    }

    @Test
    fun `AppearanceSettingsAccordionBody displays Navigation Bar Blur selector and persists selection`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            NetGateTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        AppearanceSettingsAccordionBody(
                            preferences = FirewallPreferencesState(),
                            onThemeModeChange = {},
                            onThemeStyleChange = {},
                            onToggleDynamicColor = {},
                            onBlurStyleChange = {},
                            onBlurIntensityChange = {},
                            onToggleBlurAnimation = {},
                            onAppIconChange = {},
                            onOpenBackgroundAnimation = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_bottom_nav_header").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_blur_active_label")
            .performScrollTo()
            .assertTextEquals("Match App (${BlurEngineStyle.ACRYLIC_PRO.title})")
        composeRule.onNodeWithTag("nav_blur_match_app").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nav_blur_ultra_frost").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(BlurEngineStyle.ULTRA_FROST, BottomNavConfigManager.configFlow.value.blurStyleOverride)
        composeRule.onNodeWithTag("nav_blur_active_label")
            .performScrollTo()
            .assertTextEquals(BlurEngineStyle.ULTRA_FROST.title)

        composeRule.onNodeWithTag("nav_blur_match_app").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNull(BottomNavConfigManager.configFlow.value.blurStyleOverride)

        BottomNavConfigManager.resetToDefaults(context)
    }

    @Test
    fun `FrostedSheetContainer clears cross-window native backdrop composition locals to prevent blur artifacts`() {
        var checkedSheetLocals = false
        var holderInsideSheet: NativeBackdropBlurHolder? = null
        var backdropLayerInsideSheet: Any? = Any()
        var contentLayerInsideSheet: Any? = Any()

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                CompositionLocalProvider(
                    LocalBlurEngineConfig provides BlurEngineConfig(
                        style = BlurEngineStyle.SOFT_GLASS,
                        intensity = 1f,
                        animateMotion = true,
                        performancePriority = VisualPerformancePriority.BALANCED
                    )
                ) {
                    FrostedBackdrop(isFirewallActive = true) {
                        assertNotNull(LocalNativeBackdropBlurHolder.current)
                        FrostedSheetContainer {
                            holderInsideSheet = LocalNativeBackdropBlurHolder.current
                            backdropLayerInsideSheet = LocalNativeBackdropLayer.current
                            contentLayerInsideSheet = LocalNativeContentLayer.current
                            checkedSheetLocals = true
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(checkedSheetLocals)
        assertNull(holderInsideSheet)
        assertNull(backdropLayerInsideSheet)
        assertNull(contentLayerInsideSheet)
    }

    @Test
    fun `BackgroundAnimationSheet renders speed controls, live preview, and updates speed on preset tap`() {
        var speed by mutableFloatStateOf(1.0f)
        var style by mutableStateOf(BackgroundAnimationStyle.LAVA_LAMP)

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                BackgroundAnimationSheet(
                    preferences = FirewallPreferencesState(
                        backgroundAnimation = style,
                        backgroundAnimationSpeed = speed
                    ),
                    onSelectAnimation = { style = it },
                    onAnimationSpeedChange = { speed = it },
                    onToggleParallax = {},
                    onToggleSeasonal = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("background_animation_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("background_speed_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("background_speed_label").assertTextEquals("1.0x")

        composeRule.onNodeWithTag("background_speed_preset_2_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(2.0f, speed, 0.01f)
        composeRule.onNodeWithTag("background_speed_label").assertTextEquals("2.0x")

        composeRule.onNodeWithTag("background_speed_preset_0_5").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0.5f, speed, 0.01f)
        composeRule.onNodeWithTag("background_speed_label").assertTextEquals("0.5x")
    }

    @Test
    fun `AnimatedAppBackground renders every background animation style cleanly across speeds`() {
        var activeStyle by mutableStateOf(BackgroundAnimationStyle.CIRCLES)
        var speed by mutableFloatStateOf(1.0f)

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedAppBackground(
                        style = activeStyle,
                        parallaxEnabled = false,
                        seasonalEnabled = true,
                        speedMultiplier = speed,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        BackgroundAnimationStyle.entries.forEach { preset ->
            activeStyle = preset
            speed = if (preset.ordinal % 2 == 0) 0.5f else 2.0f
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `Cyber Slate dark mode uses dark obsidian with emerald green, emerald dark, and red hues`() {
        assertNotEquals(Color(0xFFE2E8F0), ObsidianMercuryDarkColorScheme.secondary)
        assertEquals(Color(0xFF34D399), ObsidianMercuryDarkColorScheme.primary)
        assertEquals(Color(0xFF065F46), ObsidianMercuryDarkColorScheme.secondary)
        assertEquals(Color(0xFFF87171), ObsidianMercuryDarkColorScheme.tertiary)

        var resolvedBg = Color.White
        var resolvedPrimary = Color.White
        var resolvedSecondary = Color.White
        var resolvedTertiary = Color.White
        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
                dynamicColor = false,
                blurAnimationEnabled = false
            ) {
                resolvedBg = MaterialTheme.colorScheme.background
                resolvedPrimary = MaterialTheme.colorScheme.primary
                resolvedSecondary = MaterialTheme.colorScheme.secondary
                resolvedTertiary = MaterialTheme.colorScheme.tertiary
            }
        }
        composeRule.waitForIdle()

        assertTrue("Dark Cyber Slate background should remain obsidian-dark", resolvedBg.red < 0.08f && resolvedBg.green < 0.08f && resolvedBg.blue < 0.1f)
        assertEquals(Color(0xFF34D399), resolvedPrimary)
        assertEquals(Color(0xFF065F46), resolvedSecondary)
        assertEquals(Color(0xFFF87171), resolvedTertiary)
    }

    @Test
    fun `Bottom nav overlay blur styles produce distinct optical parameters and maintain WCAG contrast`() {
        var activeStyle by mutableStateOf(BlurEngineStyle.OFF)
        var captured: GlassBlurStyle? = null
        var bgColor = Color.Black

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
                dynamicColor = false,
                blurEngineStyle = activeStyle,
                blurAnimationEnabled = false
            ) {
                bgColor = MaterialTheme.colorScheme.background
                captured = useBlurStyle(
                    useOverlayLiquid = true,
                    styleOverride = activeStyle
                )
            }
        }

        val navBlurValues = mutableMapOf<BlurEngineStyle, Float>()
        val alphaValues = mutableMapOf<BlurEngineStyle, Float>()

        BlurEngineStyle.entries.forEach { style ->
            activeStyle = style
            composeRule.waitForIdle()
            val glass = captured!!
            navBlurValues[style] = glass.navBlurDp.value
            alphaValues[style] = glass.containerColor.alpha

            val effectiveContainer = glass.containerColor.compositeOver(bgColor)
            val effectiveIndicator = glass.indicatorColor.compositeOver(effectiveContainer)
            val activeContrast = wcagContrastRatio(glass.activeContentColor, effectiveIndicator)
            val inactiveContrast = wcagContrastRatio(glass.inactiveContentColor, effectiveContainer)
            assertTrue("Active contrast failed for $style: $activeContrast", activeContrast >= 4.5f)
            assertTrue("Inactive contrast failed for $style: $inactiveContrast", inactiveContrast >= 4.5f)
        }

        assertEquals(0f, navBlurValues[BlurEngineStyle.OFF] ?: -1f, 0.01f)
        assertTrue(
            "Ultra Frost nav blur (${navBlurValues[BlurEngineStyle.ULTRA_FROST]}) should be distinct from Soft Glass (${navBlurValues[BlurEngineStyle.SOFT_GLASS]})",
            navBlurValues[BlurEngineStyle.ULTRA_FROST]!! > navBlurValues[BlurEngineStyle.SOFT_GLASS]!!
        )
        assertTrue(
            "Acrylic container alpha (${alphaValues[BlurEngineStyle.ACRYLIC_PRO]}) should be lighter than Ultra Frost (${alphaValues[BlurEngineStyle.ULTRA_FROST]})",
            alphaValues[BlurEngineStyle.ACRYLIC_PRO]!! < alphaValues[BlurEngineStyle.ULTRA_FROST]!!
        )
    }

    @Test
    fun `Bottom nav blur override stays independent under Liquid Glass and Material You Lite themes`() {
        var activeTheme by mutableStateOf(NetGateThemeStyle.LIQUID_GLASS)
        var navOverride by mutableStateOf<BlurEngineStyle?>(BlurEngineStyle.ULTRA_FROST)
        var resolvedNav: GlassBlurStyle? = null

        composeRule.setContent {
            CompositionLocalProvider(
                LocalBottomNavConfig provides com.aistudio.netgate.ui.components.BottomNavConfig(
                    blurStyleOverride = navOverride
                )
            ) {
                NetGateTheme(
                    themeMode = ThemeMode.DARK,
                    themeStyle = activeTheme,
                    dynamicColor = false,
                    blurEngineStyle = BlurEngineStyle.ACRYLIC_PRO,
                    blurAnimationEnabled = false
                ) {
                    FrostedBackdrop(isFirewallActive = true) {
                        resolvedNav = useBlurStyle(
                            useOverlayLiquid = true,
                            styleOverride = navOverride
                        )
                    }
                }
            }
        }

        // Under LIQUID_GLASS theme, explicit ULTRA_FROST nav override must NOT be forced to Fletch Liquid
        composeRule.waitForIdle()
        assertTrue(resolvedNav!!.isBlurActive)
        assertEquals(BlurEngineStyle.ULTRA_FROST, resolvedNav!!.blurStyle)
        assertFalse(resolvedNav!!.useFletchLiquid)

        // Under LIQUID_GLASS theme, explicit OFF nav override must disable nav blur cleanly
        navOverride = BlurEngineStyle.OFF
        composeRule.waitForIdle()
        assertFalse(resolvedNav!!.isBlurActive)
        assertFalse(resolvedNav!!.useFletchLiquid)

        // Under MATERIAL_YOU_LITE theme, explicit SOFT_GLASS nav override must stay active
        activeTheme = NetGateThemeStyle.MATERIAL_YOU_LITE
        navOverride = BlurEngineStyle.SOFT_GLASS
        composeRule.waitForIdle()
        assertTrue(resolvedNav!!.isBlurActive)
        assertEquals(BlurEngineStyle.SOFT_GLASS, resolvedNav!!.blurStyle)
        assertFalse(resolvedNav!!.useFletchLiquid)

        // Under MATERIAL_YOU_LITE theme, explicit LIQUID_GLASS nav override enables Fletch Liquid on nav
        navOverride = BlurEngineStyle.LIQUID_GLASS
        composeRule.waitForIdle()
        assertTrue(resolvedNav!!.isBlurActive)
        assertTrue(resolvedNav!!.useFletchLiquid)
    }

    @Test
    fun `Liquid Glass dark theme uses Dark Obsidian Liquid Glass tokens and dock tint`() {
        var bg = Color.White
        var primary = Color.White
        var secondary = Color.White
        var onSurface = Color.Black
        var onSurfaceVariant = Color.Black
        var dockContainerColor = Color.Transparent

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                bg = MaterialTheme.colorScheme.background
                primary = MaterialTheme.colorScheme.primary
                secondary = MaterialTheme.colorScheme.secondary
                onSurface = MaterialTheme.colorScheme.onSurface
                onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
                dockContainerColor = useBlurStyle(useOverlayLiquid = true, styleOverride = null).containerColor
            }
        }

        composeRule.waitForIdle()
        assertEquals(Color(0xFF020204), bg)
        assertEquals(Color(0xFF38BDF8), primary)
        assertEquals(Color(0xFF7DD3FC), secondary)
        assertEquals(Color(0xFFF8FAFC), onSurface)
        assertEquals(Color(0xFF94A3B8), onSurfaceVariant)
        assertEquals(Color(0xFF030508).copy(alpha = 0.72f), dockContainerColor)
    }

    @Test
    fun `FirewallPreferences persists advanced haptic feedback settings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = FirewallPreferences(context)

        prefs.setHapticFeedbackEnabled(false)
        prefs.setHapticFeedbackStrength(HapticFeedbackStrength.DYNAMIC)
        prefs.setHapticNavEnabled(false)
        prefs.setHapticControlsEnabled(true)
        prefs.setHapticAlertsEnabled(false)

        val stored = prefs.preferencesFlow.first()
        assertFalse(stored.hapticFeedbackEnabled)
        assertEquals(HapticFeedbackStrength.DYNAMIC, stored.hapticFeedbackStrength)
        assertFalse(stored.hapticNavEnabled)
        assertTrue(stored.hapticControlsEnabled)
        assertFalse(stored.hapticAlertsEnabled)

        // Restore defaults cleanly
        prefs.setHapticFeedbackEnabled(true)
        prefs.setHapticFeedbackStrength(HapticFeedbackStrength.CRISP)
        prefs.setHapticNavEnabled(true)
        prefs.setHapticAlertsEnabled(true)
    }

    @Test
    fun `NetGateHapticsController enforces categories, master mute, amplitude scaling, and slider throttling`() {
        val dispatched = mutableListOf<Pair<NetGateHapticCue, HapticFeedbackStrength>>()
        var config = NetGateHapticConfig(
            enabled = true,
            strength = HapticFeedbackStrength.CRISP,
            navEnabled = true,
            controlsEnabled = true,
            alertsEnabled = true
        )
        var clockMs = 1000L

        val controller = NetGateHapticsController(
            configProvider = { config },
            dispatchCue = { cue, strength -> dispatched.add(cue to strength) },
            nowMillis = { clockMs }
        )

        assertTrue(controller.perform(NetGateHapticCue.NAV_TAB))
        assertTrue(controller.perform(NetGateHapticCue.SLIDER_STEP))
        clockMs += 10L
        assertFalse(controller.perform(NetGateHapticCue.SLIDER_STEP))
        clockMs += 25L
        assertTrue(controller.perform(NetGateHapticCue.SLIDER_STEP))

        config = config.copy(navEnabled = false)
        assertFalse(controller.perform(NetGateHapticCue.NAV_TAB))
        assertTrue(controller.perform(NetGateHapticCue.TOGGLE_ON))

        config = config.copy(enabled = false)
        assertFalse(controller.perform(NetGateHapticCue.FIREWALL_POWER))

        config = config.copy(enabled = true, strength = HapticFeedbackStrength.OFF)
        assertFalse(controller.perform(NetGateHapticCue.FIREWALL_POWER))

        val subtleWave = NetGateHapticsController.resolveWaveformSpec(NetGateHapticCue.FIREWALL_POWER, HapticFeedbackStrength.SUBTLE)
        val dynamicWave = NetGateHapticsController.resolveWaveformSpec(NetGateHapticCue.FIREWALL_POWER, HapticFeedbackStrength.DYNAMIC)
        assertTrue(dynamicWave.amplitudes.max() > subtleWave.amplitudes.max())
        assertEquals(4, dispatched.size)
    }

    @Test
    fun `FirewallSettingsSheet displays Haptic Feedback section and updates preferences`() {
        var enabled by mutableStateOf(true)
        var strength by mutableStateOf(HapticFeedbackStrength.CRISP)
        var navEnabled by mutableStateOf(true)
        var controlsEnabled by mutableStateOf(true)
        var alertsEnabled by mutableStateOf(true)

        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                FirewallSettingsSheet(
                    preferences = FirewallPreferencesState(
                        hapticFeedbackEnabled = enabled,
                        hapticFeedbackStrength = strength,
                        hapticNavEnabled = navEnabled,
                        hapticControlsEnabled = controlsEnabled,
                        hapticAlertsEnabled = alertsEnabled
                    ),
                    onThemeModeChange = {},
                    onToggleDynamicColor = {},
                    onBlurStyleChange = {},
                    onToggleBlurAnimation = {},
                    onToggleHapticsEnabled = { enabled = it },
                    onHapticStrengthChange = { strength = it },
                    onToggleNavHaptics = { navEnabled = it },
                    onToggleControlsHaptics = { controlsEnabled = it },
                    onToggleAlertsHaptics = { alertsEnabled = it },
                    onToggleShowSystemApps = {},
                    onToggleShowOfflineApps = {},
                    onToggleStatusBarSpeed = {},
                    onToggleDeepMonitor = {},
                    onClearAllRules = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_open_haptics").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_haptics_test_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("haptic_strength_dynamic").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(HapticFeedbackStrength.DYNAMIC, strength)
        composeRule.onNodeWithTag("haptic_strength_active_label").assertTextEquals("Dynamic")

        composeRule.onNodeWithTag("settings_haptics_nav_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(navEnabled)

        composeRule.onNodeWithTag("settings_haptics_controls_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(controlsEnabled)

        composeRule.onNodeWithTag("settings_haptics_alerts_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(alertsEnabled)

        composeRule.onNodeWithTag("settings_haptics_enabled_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(enabled)
        composeRule.onNodeWithTag("haptic_strength_active_label").assertTextEquals("Muted")
    }
}
