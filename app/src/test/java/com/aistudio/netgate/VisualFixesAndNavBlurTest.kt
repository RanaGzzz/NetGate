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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.aistudio.netgate.ui.components.FrostedAlertDialog
import com.aistudio.netgate.ui.components.FrostedBackdrop
import com.aistudio.netgate.ui.components.FrostedSheetContainer
import com.aistudio.netgate.ui.components.GlassContainerSurface
import com.aistudio.netgate.ui.components.GlassGroupTrack
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.nativeCardTintAlpha
import com.aistudio.netgate.ui.components.glassContainerBlurRadiusDp
import com.aistudio.netgate.ui.components.glassContainerDiagnosticsSurfaceType
import com.aistudio.netgate.ui.components.usesNavigationLiquidOverlay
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
import com.aistudio.netgate.ui.theme.LocalBackdropLiquidState
import com.aistudio.netgate.ui.theme.useBlurStyle
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurBackend
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnosticsRegistry
import com.aistudio.netgate.ui.visual.diagnostics.visualBlurFallbackReason
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.rememberBackdropCapture
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentLayer
import com.aistudio.netgate.ui.visual.engine.NativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.resolver.GlassMaterialResolver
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

        // Under MATERIAL_YOU_LITE theme, explicit LIQUID_GLASS nav override must not enable Fletch Liquid
        navOverride = BlurEngineStyle.LIQUID_GLASS
        composeRule.waitForIdle()
        assertFalse(resolvedNav!!.isBlurActive)
        assertFalse(resolvedNav!!.useFletchLiquid)
    }

    @Test
    fun `Material You Lite blocks Liquid for ordinary surfaces and navigation`() {
        var ordinaryLiquid: GlassBlurStyle? = null
        var ordinaryLiquidNoOverride: GlassBlurStyle? = null
        var navigationLiquid: GlassBlurStyle? = null

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.MATERIAL_YOU_LITE,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    ordinaryLiquid = useBlurStyle(
                        useOverlayLiquid = false,
                        styleOverride = BlurEngineStyle.LIQUID_GLASS
                    )
                    ordinaryLiquidNoOverride = useBlurStyle(
                        useOverlayLiquid = false,
                        styleOverride = null
                    )
                    navigationLiquid = useBlurStyle(
                        useOverlayLiquid = true,
                        styleOverride = BlurEngineStyle.LIQUID_GLASS
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertFalse(ordinaryLiquid!!.isBlurActive)
        assertFalse(ordinaryLiquid!!.useFletchLiquid)
        assertFalse(ordinaryLiquidNoOverride!!.isBlurActive)
        assertFalse(ordinaryLiquidNoOverride!!.useFletchLiquid)
        assertFalse(navigationLiquid!!.isBlurActive)
        assertFalse(navigationLiquid!!.useFletchLiquid)
    }

    @Test
    fun `Material You Lite keeps Morph Frosted and Acrylic native without Fletch`() {
        var activeStyle by mutableStateOf(BlurEngineStyle.MORPH)
        val ordinary = mutableMapOf<BlurEngineStyle, GlassBlurStyle>()
        val navigationOverride = mutableMapOf<BlurEngineStyle, GlassBlurStyle>()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.MATERIAL_YOU_LITE,
                dynamicColor = false,
                blurEngineStyle = activeStyle,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    ordinary[activeStyle] = useBlurStyle(useOverlayLiquid = false)
                    navigationOverride[activeStyle] = useBlurStyle(
                        useOverlayLiquid = true,
                        styleOverride = activeStyle
                    )
                }
            }
        }

        listOf(
            BlurEngineStyle.MORPH,
            BlurEngineStyle.FROSTED_GLASS,
            BlurEngineStyle.ACRYLIC_PRO
        ).forEach { style ->
            activeStyle = style
            composeRule.waitForIdle()

            val ordinaryStyle = ordinary.getValue(style)
            assertFalse("$style ordinary container must stay unblurred in Material You Lite", ordinaryStyle.isBlurActive)
            assertFalse(ordinaryStyle.useFletchLiquid)

            val navStyle = navigationOverride.getValue(style)
            assertTrue("$style explicit navigation override should remain native", navStyle.isBlurActive)
            assertFalse(navStyle.useFletchLiquid)
        }
    }

    @Test
    fun `Material You Lite does not capture a native backdrop for a Liquid navigation override`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            CompositionLocalProvider(
                LocalBottomNavConfig provides com.aistudio.netgate.ui.components.BottomNavConfig(
                    blurStyleOverride = BlurEngineStyle.LIQUID_GLASS
                )
            ) {
                NetGateTheme(
                    themeMode = ThemeMode.DARK,
                    themeStyle = NetGateThemeStyle.MATERIAL_YOU_LITE,
                    dynamicColor = false,
                    blurEngineStyle = BlurEngineStyle.ACRYLIC_PRO,
                    blurAnimationEnabled = false
                ) {
                    FrostedBackdrop(isFirewallActive = true) {
                        Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.latest(VisualBlurSurfaceType.BACKGROUND)
        assertNotNull(diagnostics)
        val background = diagnostics!!
        assertFalse(background.fletchLiquidActive)
        assertFalse(background.nativeBackdropBlurActive)
        assertFalse(background.blurActive)
    }

    @Test
    fun `Bottom nav Match App follows app blur style cleanly and separates Morph from Liquid Glass`() {
        var activeTheme by mutableStateOf(NetGateThemeStyle.LIQUID_GLASS)
        var appBlur by mutableStateOf(BlurEngineStyle.LIQUID_GLASS)
        var navOverride by mutableStateOf<BlurEngineStyle?>(null)
        var resolvedNav: GlassBlurStyle? = null
        var resolvedApp: GlassBlurStyle? = null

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
                    blurEngineStyle = appBlur,
                    blurAnimationEnabled = false
                ) {
                    FrostedBackdrop(isFirewallActive = true) {
                        resolvedApp = useBlurStyle(useOverlayLiquid = false, styleOverride = null)
                        resolvedNav = useBlurStyle(useOverlayLiquid = true, styleOverride = navOverride)
                    }
                }
            }
        }

        // Match App on LIQUID_GLASS -> nav uses LIQUID_GLASS
        composeRule.waitForIdle()
        assertEquals(BlurEngineStyle.LIQUID_GLASS, resolvedNav!!.blurStyle)
        assertTrue(resolvedNav!!.useFletchLiquid)

        // Match App when user switches app blur to MORPH -> nav follows MORPH without Fletch Liquid
        appBlur = BlurEngineStyle.MORPH
        composeRule.waitForIdle()
        assertEquals(BlurEngineStyle.MORPH, resolvedNav!!.blurStyle)
        assertFalse(resolvedNav!!.useFletchLiquid)
        assertEquals(BlurEngineStyle.MORPH, resolvedApp!!.blurStyle)
        assertFalse(resolvedApp!!.useFletchLiquid)

        // Match App when user switches app blur to OFF -> nav disables blur
        appBlur = BlurEngineStyle.OFF
        composeRule.waitForIdle()
        assertEquals(BlurEngineStyle.OFF, resolvedNav!!.blurStyle)
        assertFalse(resolvedNav!!.isBlurActive)

        // Explicit nav override stays separate from app blur in both directions
        activeTheme = NetGateThemeStyle.MIDNIGHT_GLASS
        appBlur = BlurEngineStyle.LIQUID_GLASS
        navOverride = BlurEngineStyle.MORPH
        composeRule.waitForIdle()
        assertEquals(BlurEngineStyle.LIQUID_GLASS, resolvedApp!!.blurStyle)
        assertTrue(resolvedApp!!.useFletchLiquid)
        assertEquals(BlurEngineStyle.MORPH, resolvedNav!!.blurStyle)
        assertFalse(resolvedNav!!.useFletchLiquid)

        // App on MORPH, nav explicitly set to LIQUID_GLASS -> only nav uses Fletch Liquid
        appBlur = BlurEngineStyle.MORPH
        navOverride = BlurEngineStyle.LIQUID_GLASS
        composeRule.waitForIdle()
        assertEquals(BlurEngineStyle.MORPH, resolvedApp!!.blurStyle)
        assertFalse(resolvedApp!!.useFletchLiquid)
        assertEquals(BlurEngineStyle.LIQUID_GLASS, resolvedNav!!.blurStyle)
        assertTrue(resolvedNav!!.useFletchLiquid)
    }

    @Test
    fun `Blur Engine section shows pinned nav override notice and one-tap Match App reset`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)
        BottomNavConfigManager.setBlurStyleOverride(context, BlurEngineStyle.LIQUID_GLASS)

        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            NetGateTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        AppearanceSettingsAccordionBody(
                            preferences = FirewallPreferencesState(blurEngineStyle = BlurEngineStyle.MORPH),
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
        composeRule.onNodeWithTag("blur_engine_accordion_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("blur_engine_nav_override_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("blur_engine_reset_nav_match_app").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertNull(BottomNavConfigManager.configFlow.value.blurStyleOverride)
        composeRule.onNodeWithTag("blur_engine_nav_override_banner").assertDoesNotExist()

        BottomNavConfigManager.resetToDefaults(context)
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

    @Test
    fun `Liquid Glass uses Fletch Liquid only when capture state is available`() {
        var withState: Boolean? = null
        var withoutState: Boolean? = null

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                val state = rememberBackdropCapture(true)
                CompositionLocalProvider(LocalBackdropLiquidState provides state) {
                    withState = useBlurStyle().useFletchLiquid
                }
                CompositionLocalProvider(LocalBackdropLiquidState provides null) {
                    withoutState = useBlurStyle().useFletchLiquid
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(withState == true)
        assertFalse(withoutState == true)
    }

    @Test
    fun `Liquid Glass disables Fletch Liquid under battery efficiency`() {
        var useLiquid: Boolean? = null

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                visualPerformancePriority = VisualPerformancePriority.BATTERY_EFFICIENCY,
                blurAnimationEnabled = false
            ) {
                val state = rememberBackdropCapture(true)
                CompositionLocalProvider(LocalBackdropLiquidState provides state) {
                    useLiquid = useBlurStyle().useFletchLiquid
                }
            }
        }

        composeRule.waitForIdle()
        assertFalse(useLiquid == true)
    }

    @Test
    fun `Visual blur diagnostics report Liquid Glass Fletch rendering`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_liquid"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.FLETCH_LIQUID, diagnostics.backend)
        assertTrue(diagnostics.fletchLiquidActive)
        assertFalse(diagnostics.fallbackActive)
        assertEquals(BlurEngineStyle.LIQUID_GLASS, diagnostics.requestedStyle)
    }

    @Test
    fun `Visual blur diagnostics report Liquid Glass native fallback`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    CompositionLocalProvider(LocalBackdropLiquidState provides null) {
                        FrostedSurface(
                            modifier = Modifier.testTag("diag_fallback"),
                            diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                        ) {
                            androidx.compose.material3.Text("content")
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.NATIVE_BACKDROP_BLUR, diagnostics.backend)
        assertFalse(diagnostics.fletchLiquidActive)
        assertTrue(diagnostics.fallbackActive)
                assertEquals("Liquid capture state unavailable", diagnostics.fallbackReason)
    }

    @Test
    fun `Visual blur diagnostics report performance mode restriction`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false,
                lowPowerMode = true
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_performance"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.TINT_ONLY, diagnostics.backend)
        assertFalse(diagnostics.blurActive)
        assertTrue(diagnostics.performanceMode)
        assertTrue(diagnostics.fallbackActive)
        assertEquals("Performance mode disables blur", diagnostics.fallbackReason)
    }

    @Test
    fun `Visual blur diagnostics report battery efficiency restriction`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false,
                visualPerformancePriority = VisualPerformancePriority.BATTERY_EFFICIENCY
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_battery"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.TINT_ONLY, diagnostics.backend)
        assertFalse(diagnostics.blurActive)
        assertTrue(diagnostics.batteryEfficiency)
        assertTrue(diagnostics.fallbackActive)
        assertEquals("Battery efficiency disables blur", diagnostics.fallbackReason)
    }

    @Test
    fun `Visual blur diagnostics report reduced transparency restriction`() {
        assertEquals(
            "Reduced transparency disables blur",
            visualBlurFallbackReason(
                requestedStyle = BlurEngineStyle.LIQUID_GLASS,
                backend = VisualBlurBackend.TINT_ONLY,
                blurActive = false,
                fletchLiquidActive = false,
                captureStateAvailable = false,
                performanceMode = false,
                batteryEfficiency = false,
                reduceTransparency = true,
                allowRefraction = true
            )
        )
    }

    @Test
    fun `Visual blur diagnostics report sheet Liquid Glass rendering`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSheetContainer(
                        modifier = Modifier.testTag("diag_sheet")
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.SHEET
        }
        assertEquals(VisualBlurBackend.MESH_TINT, diagnostics.backend)
        assertTrue(diagnostics.fletchLiquidActive)
        assertTrue(diagnostics.captureStateAvailable ?: false)
        assertFalse(diagnostics.nativeBackdropBlurActive)
        assertFalse(diagnostics.blurActive)
        assertFalse(diagnostics.fallbackActive)
    }

    @Test
    fun `Visual blur diagnostics report background capture`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    androidx.compose.material3.Text("content")
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.BACKGROUND
        }
        assertEquals(VisualBlurBackend.CAPTURE_ROOT, diagnostics.backend)
        assertTrue(diagnostics.fletchLiquidActive)
        assertFalse(diagnostics.fallbackActive)
    }

    @Test
    fun `Visual blur diagnostics distinguish Liquid native fallback from tint fallback`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    CompositionLocalProvider(LocalBackdropLiquidState provides null) {
                        FrostedSurface(
                            modifier = Modifier.testTag("diag_native_fallback"),
                            diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                        ) {
                            androidx.compose.material3.Text("content")
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.NATIVE_BACKDROP_BLUR, diagnostics.backend)
        assertTrue(diagnostics.fallbackActive)
        assertFalse(diagnostics.fletchLiquidActive)
        assertEquals("Liquid capture state unavailable", diagnostics.fallbackReason)
    }

    @Test
    fun `Visual blur diagnostics report tint only when no native holder`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalNativeBackdropBlurHolder provides null) {
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_tint_fallback"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.TINT_ONLY, diagnostics.backend)
        assertTrue(diagnostics.fallbackActive)
    }

    @Test
    fun `Visual blur diagnostics refraction restriction does not imply blur disabled`() {
        assertEquals(
            "Refraction not allowed",
            com.aistudio.netgate.ui.visual.diagnostics.visualBlurFallbackReason(
                requestedStyle = BlurEngineStyle.LIQUID_GLASS,
                backend = VisualBlurBackend.NATIVE_BACKDROP_BLUR,
                blurActive = true,
                fletchLiquidActive = false,
                captureStateAvailable = true,
                performanceMode = false,
                batteryEfficiency = false,
                reduceTransparency = false,
                allowRefraction = false
            )
        )
    }

    @Test
    fun `Visual blur diagnostics fallback reason precedence is deterministic`() {
        assertEquals(
            "Performance mode disables blur",
            com.aistudio.netgate.ui.visual.diagnostics.visualBlurFallbackReason(
                requestedStyle = BlurEngineStyle.LIQUID_GLASS,
                backend = VisualBlurBackend.TINT_ONLY,
                blurActive = false,
                fletchLiquidActive = false,
                captureStateAvailable = false,
                performanceMode = true,
                batteryEfficiency = true,
                reduceTransparency = true,
                allowRefraction = true
            )
        )
    }

    @Test
    fun `Visual blur diagnostics OFF state is consistent across surface types`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.OFF,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_off_card"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                    FrostedSheetContainer(
                        modifier = Modifier.testTag("diag_off_sheet")
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val card = VisualBlurDiagnosticsRegistry.snapshot().values.first { it.surfaceType == VisualBlurSurfaceType.CARD }
        val sheet = VisualBlurDiagnosticsRegistry.snapshot().values.first { it.surfaceType == VisualBlurSurfaceType.SHEET }
        val background = VisualBlurDiagnosticsRegistry.snapshot().values.first { it.surfaceType == VisualBlurSurfaceType.BACKGROUND }
        assertEquals(VisualBlurBackend.NONE, card.backend)
        assertEquals(VisualBlurBackend.NONE, sheet.backend)
        assertEquals(VisualBlurBackend.NONE, background.backend)
        assertFalse(card.blurActive)
        assertFalse(sheet.blurActive)
        assertFalse(background.blurActive)
        assertFalse(card.fallbackActive)
        assertFalse(sheet.fallbackActive)
        assertFalse(background.fallbackActive)
    }

    @Test
    fun `Visual blur diagnostics background distinguishes backdrop from overlay capture`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    androidx.compose.material3.Text("content")
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.BACKGROUND
        }
        assertTrue(diagnostics.captureStateAvailable == diagnostics.fletchLiquidActive)
    }

    @Test
    fun `Visual blur diagnostics dialog reports tint only`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedAlertDialog(
                    onDismissRequest = {},
                    confirmButton = { androidx.compose.material3.Text("OK") }
                )
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.DIALOG
        }
        assertEquals(VisualBlurBackend.TINT_ONLY, diagnostics.backend)
        assertFalse(diagnostics.fletchLiquidActive)
        assertFalse(diagnostics.nativeBackdropBlurActive)
        assertFalse(diagnostics.captureStateAvailable ?: true)
        assertFalse(diagnostics.fallbackActive)
    }

    @Test
    fun `Visual blur diagnostics bottom navigation reports backend`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    val blur = useBlurStyle()
                    GlassContainerSurface(
                        blur = blur,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        isNavigationBar = true
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.BOTTOM_NAVIGATION
        }
        assertEquals(VisualBlurBackend.FLETCH_LIQUID, diagnostics.backend)
        assertTrue(diagnostics.fletchLiquidActive)
    }

    @Test
    fun `bottom navigation uses navigation radius while tray uses container radius`() {
        var navigationRadius: Dp? = null
        var trayRadius: Dp? = null
        var expectedNavigationRadius: Dp? = null
        var expectedContainerRadius: Dp? = null

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.FROSTED_GLASS,
                blurAnimationEnabled = false
            ) {
                val blur = useBlurStyle()
                expectedNavigationRadius = blur.navBlurDp
                expectedContainerRadius = blur.containerBlurDp
                navigationRadius = glassContainerBlurRadiusDp(blur, isNavigationSurface = true)
                trayRadius = glassContainerBlurRadiusDp(blur, isNavigationSurface = false)
            }
        }

        composeRule.waitForIdle()
        assertEquals(expectedNavigationRadius, navigationRadius)
        assertEquals(expectedContainerRadius, trayRadius)
        assertNotEquals(navigationRadius, trayRadius)
    }

    @Test
    fun `navigation Liquid overlay is isolated from container Liquid overlay`() {
        assertTrue(usesNavigationLiquidOverlay(isNavigationSurface = true))
        assertFalse(usesNavigationLiquidOverlay(isNavigationSurface = false))
    }

    @Test
    fun `Visual blur diagnostics classify trays and menus separately`() {
        assertEquals(
            VisualBlurSurfaceType.BOTTOM_NAVIGATION,
            glassContainerDiagnosticsSurfaceType(isNavigationSurface = true, isMenu = false)
        )
        assertEquals(
            VisualBlurSurfaceType.TRAY,
            glassContainerDiagnosticsSurfaceType(isNavigationSurface = false, isMenu = false)
        )
        assertEquals(
            VisualBlurSurfaceType.MENU,
            glassContainerDiagnosticsSurfaceType(isNavigationSurface = false, isMenu = true)
        )
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    GlassContainerSurface(
                        blur = useBlurStyle(),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("diag_tray")
                    ) {
                        androidx.compose.material3.Text("tray")
                    }
                    GlassContainerSurface(
                        blur = useBlurStyle(),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        isMenu = true,
                        modifier = Modifier.testTag("diag_menu")
                    ) {
                        androidx.compose.material3.Text("menu")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val surfaceTypes = VisualBlurDiagnosticsRegistry.snapshot().values
            .map { it.surfaceType }
            .toSet()
        assertTrue(surfaceTypes.contains(VisualBlurSurfaceType.TRAY))
        assertTrue(surfaceTypes.contains(VisualBlurSurfaceType.MENU))
        assertFalse(surfaceTypes.contains(VisualBlurSurfaceType.BOTTOM_NAVIGATION))
    }

    @Test
    fun `Morph Frosted and Acrylic remain independent materials`() {
        val morph = GlassMaterialResolver.resolve(BlurEngineStyle.MORPH)
        val frosted = GlassMaterialResolver.resolve(BlurEngineStyle.FROSTED_GLASS)
        val acrylic = GlassMaterialResolver.resolve(BlurEngineStyle.ACRYLIC_PRO)

        assertEquals(GlassMaterialKind.MORPH, morph.kind)
        assertEquals(GlassMaterialKind.FROSTED, frosted.kind)
        assertEquals(GlassMaterialKind.ACRYLIC, acrylic.kind)
        assertNotEquals(morph::class, frosted::class)
        assertNotEquals(frosted::class, acrylic::class)
        assertNotEquals(morph::class, acrylic::class)
    }

    @Test
    fun `Visual blur diagnostics multiple surfaces are independent`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_multi_card"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_multi_wifi"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.WIFI_CARD
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val snapshot = VisualBlurDiagnosticsRegistry.snapshot()
        assertTrue(snapshot.size >= 3)
        assertNotNull(snapshot.values.firstOrNull { it.surfaceType == VisualBlurSurfaceType.CARD })
        assertNotNull(snapshot.values.firstOrNull { it.surfaceType == VisualBlurSurfaceType.WIFI_CARD })
        assertNotNull(snapshot.values.firstOrNull { it.surfaceType == VisualBlurSurfaceType.BACKGROUND })
    }

    @Test
    fun `Visual blur diagnostics disposal clears entries`() {
        VisualBlurDiagnosticsRegistry.clearAll()
        var show by mutableStateOf(true)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    if (show) {
                        FrostedSurface(
                            modifier = Modifier.testTag("diag_disposable"),
                            diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                        ) {
                            androidx.compose.material3.Text("content")
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(VisualBlurDiagnosticsRegistry.snapshot().values.any { it.surfaceType == VisualBlurSurfaceType.CARD })
        show = false
        composeRule.waitForIdle()
        assertFalse(VisualBlurDiagnosticsRegistry.snapshot().values.any { it.surfaceType == VisualBlurSurfaceType.CARD })
    }

    @Test
    fun `Visual blur diagnostics latest returns most recently published`() {
        VisualBlurDiagnosticsRegistry.clearAll()
        val first = com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnostics(
            surfaceId = "first",
            surfaceType = VisualBlurSurfaceType.CARD,
            requestedStyle = BlurEngineStyle.LIQUID_GLASS,
            material = "Test",
            backend = VisualBlurBackend.TINT_ONLY,
            fletchLiquidActive = false,
            nativeBackdropBlurActive = false,
            captureStateAvailable = null,
            fallbackActive = false,
            fallbackReason = null,
            blurActive = false,
            performanceMode = false,
            batteryEfficiency = false,
            reduceTransparency = false,
            allowRefraction = true
        )
        val second = first.copy(surfaceId = "second")
        VisualBlurDiagnosticsRegistry.publish(first)
        VisualBlurDiagnosticsRegistry.publish(second)
        assertEquals("second", VisualBlurDiagnosticsRegistry.latest(VisualBlurSurfaceType.CARD)?.surfaceId)
    }

    @Test
    fun `Visual blur diagnostics unchanged publish does not add duplicate`() {
        VisualBlurDiagnosticsRegistry.clearAll()
        val diagnostics = com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnostics(
            surfaceId = "unchanged",
            surfaceType = VisualBlurSurfaceType.CARD,
            requestedStyle = BlurEngineStyle.LIQUID_GLASS,
            material = "Test",
            backend = VisualBlurBackend.TINT_ONLY,
            fletchLiquidActive = false,
            nativeBackdropBlurActive = false,
            captureStateAvailable = null,
            fallbackActive = false,
            fallbackReason = null,
            blurActive = false,
            performanceMode = false,
            batteryEfficiency = false,
            reduceTransparency = false,
            allowRefraction = true
        )
        VisualBlurDiagnosticsRegistry.publish(diagnostics)
        VisualBlurDiagnosticsRegistry.publish(diagnostics)
        assertEquals(1, VisualBlurDiagnosticsRegistry.snapshot().size)
    }

    @Test
    fun `Visual blur diagnostics clear does not remove other entries`() {
        VisualBlurDiagnosticsRegistry.clearAll()
        val first = com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnostics(
            surfaceId = "keep",
            surfaceType = VisualBlurSurfaceType.CARD,
            requestedStyle = BlurEngineStyle.LIQUID_GLASS,
            material = "Test",
            backend = VisualBlurBackend.TINT_ONLY,
            fletchLiquidActive = false,
            nativeBackdropBlurActive = false,
            captureStateAvailable = null,
            fallbackActive = false,
            fallbackReason = null,
            blurActive = false,
            performanceMode = false,
            batteryEfficiency = false,
            reduceTransparency = false,
            allowRefraction = true
        )
        val second = first.copy(surfaceId = "remove")
        VisualBlurDiagnosticsRegistry.publish(first)
        VisualBlurDiagnosticsRegistry.publish(second)
        VisualBlurDiagnosticsRegistry.clear("remove")
        assertEquals(1, VisualBlurDiagnosticsRegistry.snapshot().size)
        assertEquals("keep", VisualBlurDiagnosticsRegistry.snapshot().keys.single())
    }

    @Test
    fun `Sheet diagnostics remain mesh tint when capture is unavailable`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false,
                lowPowerMode = true
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSheetContainer(
                        modifier = Modifier.testTag("diag_sheet_unavailable")
                    ) {
                        androidx.compose.material3.Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.SHEET
        }
        assertEquals(VisualBlurBackend.MESH_TINT, diagnostics.backend)
        assertFalse(diagnostics.fletchLiquidActive)
        assertFalse(diagnostics.captureStateAvailable ?: true)
        assertFalse(diagnostics.fallbackActive)
    }

    @Test
    fun `Nested card uses Fletch when sheet capture is available`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSheetContainer(
                        modifier = Modifier.testTag("diag_sheet_nested")
                    ) {
                        FrostedSurface(
                            modifier = Modifier.testTag("diag_nested_card"),
                            diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                        ) {
                            androidx.compose.material3.Text("content")
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.FLETCH_LIQUID, diagnostics.backend)
        assertTrue(diagnostics.fletchLiquidActive)
    }

    @Test
    fun `Nested card uses tint when sheet capture is unavailable`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
                blurAnimationEnabled = false,
                lowPowerMode = true
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSheetContainer(
                        modifier = Modifier.testTag("diag_sheet_nested_unavailable")
                    ) {
                        FrostedSurface(
                            modifier = Modifier.testTag("diag_nested_card_unavailable"),
                            diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                        ) {
                            androidx.compose.material3.Text("content")
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.TINT_ONLY, diagnostics.backend)
        assertFalse(diagnostics.fletchLiquidActive)
    }

    @Test
    fun `native card tints are translucent and preserve distinct material levels`() {
        val morph = nativeCardTintAlpha(BlurEngineStyle.MORPH, isDark = true)
        val frosted = nativeCardTintAlpha(BlurEngineStyle.FROSTED_GLASS, isDark = true)
        val acrylic = nativeCardTintAlpha(BlurEngineStyle.ACRYLIC_PRO, isDark = true)

        assertTrue("Morph card tint must not hide the native blur", morph < 0.45f)
        assertTrue("Frosted card tint must not hide the native blur", frosted < 0.45f)
        assertTrue("Acrylic card tint must not hide the native blur", acrylic < 0.45f)
        assertNotEquals(morph, frosted)
        assertNotEquals(frosted, acrylic)
        assertEquals(
            BlurEngineStyle.OFF.tintAlphaDark,
            nativeCardTintAlpha(BlurEngineStyle.OFF, isDark = true),
            0.0001f
        )
    }

    @Test
    fun `native card diagnostics report native only after holder and origins are ready`() {
        VisualBlurDiagnosticsRegistry.clearAll()

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
                dynamicColor = false,
                blurEngineStyle = BlurEngineStyle.MORPH,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    FrostedSurface(
                        modifier = Modifier.testTag("diag_native_morph"),
                        diagnosticsSurfaceType = VisualBlurSurfaceType.CARD
                    ) {
                        Text("content")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val diagnostics = VisualBlurDiagnosticsRegistry.snapshot().values.first {
            it.surfaceType == VisualBlurSurfaceType.CARD
        }
        assertEquals(VisualBlurBackend.NATIVE_BACKDROP_BLUR, diagnostics.backend)
        assertTrue(diagnostics.nativeBackdropBlurActive)
        assertTrue(diagnostics.blurActive)
        assertFalse(diagnostics.fletchLiquidActive)
    }

    @Test
    fun `all blur styles render across navigation cards and settings trays`() {
        val styles = listOf(
            BlurEngineStyle.LIQUID_GLASS,
            BlurEngineStyle.MORPH,
            BlurEngineStyle.FROSTED_GLASS,
            BlurEngineStyle.ACRYLIC_PRO
        )
        var style by mutableStateOf(styles.first())
        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.LIQUID_GLASS,
                dynamicColor = false,
                blurEngineStyle = style,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(isFirewallActive = true) {
                    Column {
                        GlassTabs(
                            items = listOf(
                                GlassTabItem(
                                    label = "Home",
                                    activeIcon = Icons.Filled.Home,
                                    testTag = "isolation_nav_home"
                                ),
                                GlassTabItem(
                                    label = "Settings",
                                    activeIcon = Icons.Filled.Settings,
                                    testTag = "isolation_nav_settings"
                                )
                            ),
                            selectedIndex = 0,
                            onSelect = {},
                            variant = GlassTabVariant.BOTTOM_NAV
                        )
                        FrostedSurface(modifier = Modifier.testTag("isolation_card")) {
                            Text("card")
                        }
                        GlassGroupTrack(modifier = Modifier.testTag("isolation_tray")) {
                            Text("tray")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        styles.forEach { candidate ->
            style = candidate
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("floating_frosted_nav_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("isolation_card").assertIsDisplayed()
            composeRule.onNodeWithTag("isolation_tray").assertIsDisplayed()
        }
    }
}

