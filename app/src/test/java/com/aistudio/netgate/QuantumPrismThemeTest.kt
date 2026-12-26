package com.aistudio.netgate

import android.content.Context
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import io.eyram.iconsax.R as IconsaxR
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.behavior
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.data.model.isFuturisticPalette
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.SearchAndFiltersBlock
import com.aistudio.netgate.ui.components.AppRuleRow
import com.aistudio.netgate.ui.components.FirewallSettingsSheet
import com.aistudio.netgate.ui.components.FrostedAlertDialog
import com.aistudio.netgate.ui.components.FrostedBackdrop
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.GlassDropdownMenu
import com.aistudio.netgate.ui.components.GlassDropdownMenuItem
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassToast
import com.aistudio.netgate.ui.components.GlassToastHost
import com.aistudio.netgate.ui.components.GlassToastSeverity
import com.aistudio.netgate.ui.components.LiquidGlassAccentCard
import com.aistudio.netgate.ui.components.LiquidGlassBentoTile
import com.aistudio.netgate.ui.components.LiquidGlassCircleActionButton
import com.aistudio.netgate.ui.components.LiquidGlassFilterChip
import com.aistudio.netgate.ui.components.LiquidGlassFilterChipRow
import com.aistudio.netgate.ui.components.LiquidGlassPillButton
import com.aistudio.netgate.ui.components.LiquidGlassSegmentedTabs
import com.aistudio.netgate.ui.components.NetGateButton
import com.aistudio.netgate.ui.components.NetGateCard
import com.aistudio.netgate.ui.components.NetGateCheckbox
import com.aistudio.netgate.ui.components.NetGateCircularProgressIndicator
import com.aistudio.netgate.ui.components.NetGateLinearProgressIndicator
import com.aistudio.netgate.ui.components.NetGateNotificationBanner
import com.aistudio.netgate.ui.components.NetGatePanel
import com.aistudio.netgate.ui.components.NetGateRadioButton
import com.aistudio.netgate.ui.components.NetGateSearchField
import com.aistudio.netgate.ui.components.QuantumPrismBottomSheetContainer
import com.aistudio.netgate.ui.components.QuantumPrismButton
import com.aistudio.netgate.ui.components.QuantumPrismButtonVariant
import com.aistudio.netgate.ui.components.QuantumPrismCard
import com.aistudio.netgate.ui.components.QuantumPrismCheckbox
import com.aistudio.netgate.ui.components.QuantumPrismCircularProgressIndicator
import com.aistudio.netgate.ui.components.QuantumPrismDialog
import com.aistudio.netgate.ui.components.QuantumPrismDropdownMenu
import com.aistudio.netgate.ui.components.QuantumPrismDropdownMenuItem
import com.aistudio.netgate.ui.components.QuantumPrismIconButton
import com.aistudio.netgate.ui.components.QuantumPrismLinearProgressIndicator
import com.aistudio.netgate.ui.components.QuantumPrismNotificationBanner
import com.aistudio.netgate.ui.components.QuantumPrismPanel
import com.aistudio.netgate.ui.components.QuantumPrismPanelDivider
import com.aistudio.netgate.ui.components.QuantumPrismRadioButton
import com.aistudio.netgate.ui.components.QuantumPrismSearchField
import com.aistudio.netgate.ui.components.QuantumPrismSwitch
import com.aistudio.netgate.ui.components.QuantumPrismTextField
import com.aistudio.netgate.ui.components.SettingsAccordionCard
import com.aistudio.netgate.ui.components.SettingsGroupedCard
import com.aistudio.netgate.ui.components.SettingsGroupedDivider
import com.aistudio.netgate.ui.components.SettingsGroupedRow
import com.aistudio.netgate.ui.components.SettingsInlineDrawer
import com.aistudio.netgate.ui.components.frostedSheetScrimColor
import android.app.Application
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationActionType
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsProbeState
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.model.WebsiteTabSection
import com.aistudio.netgate.data.model.WifiIdleStatus
import com.aistudio.netgate.selftest.SelfTestViewModel
import com.aistudio.netgate.ui.DnsLookupViewModel
import com.aistudio.netgate.ui.FirewallViewModel
import com.aistudio.netgate.ui.LanScannerViewModel
import com.aistudio.netgate.ui.WakeOnLanViewModel
import com.aistudio.netgate.ui.AppLockOverlay
import com.aistudio.netgate.ui.components.DnsLookupCard
import com.aistudio.netgate.ui.components.DnsResolverComparisonCard
import com.aistudio.netgate.ui.components.HotspotAndWifiContent
import com.aistudio.netgate.ui.components.ImportRulesDialog
import com.aistudio.netgate.ui.components.LanScannerCard
import com.aistudio.netgate.ui.components.ManualDomainEntryCard
import com.aistudio.netgate.ui.components.NetGateTextField
import com.aistudio.netgate.ui.components.NotificationCenterPage
import com.aistudio.netgate.ui.components.SecurityAuditSheet
import com.aistudio.netgate.ui.components.SelfTestSheet
import com.aistudio.netgate.ui.components.SettingsLocalProfile
import com.aistudio.netgate.ui.components.SettingsProfileEditorDialog
import com.aistudio.netgate.ui.components.SettingsThemePreviewStrip
import com.aistudio.netgate.ui.components.BottomNavConfigManager
import com.aistudio.netgate.ui.components.BottomNavStyle
import com.aistudio.netgate.ui.components.FloatingFrostedNavBar
import com.aistudio.netgate.ui.components.FloatingVerticalGlassRailBar
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.LocalBottomNavConfig
import com.aistudio.netgate.ui.components.WakeOnLanCard
import com.aistudio.netgate.ui.components.glassCard
import com.aistudio.netgate.ui.components.resolveQuantumPrismPillColors
import com.aistudio.netgate.ui.components.resolveSeverityColors
import com.aistudio.netgate.ui.components.toolsPillSurfaceColor
import com.aistudio.netgate.ui.resolveSearchAccentsForQuantumPrism
import com.aistudio.netgate.ui.theme.AppTypography
import com.aistudio.netgate.ui.theme.AuroraBubbleTypography
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.LocalBlurEngineConfig
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalQuantumPrismSection
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalThemeStyle
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.theme.PlusJakartaSansFontFamily
import com.aistudio.netgate.ui.theme.QuantumPrismAmbientBackdrop
import com.aistudio.netgate.ui.theme.QuantumPrismDarkBg
import com.aistudio.netgate.ui.theme.QuantumPrismDarkSurface
import com.aistudio.netgate.ui.theme.QuantumPrismDeepIndigo
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismIntensity
import com.aistudio.netgate.ui.theme.QuantumPrismLightBg
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightViolet
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.QuantumPrismNotificationSeverity
import com.aistudio.netgate.ui.theme.QuantumPrismSection
import com.aistudio.netgate.ui.theme.QuantumPrismStatusErrorDark
import com.aistudio.netgate.ui.theme.QuantumPrismStatusErrorLight
import com.aistudio.netgate.ui.theme.QuantumPrismStatusInfoDark
import com.aistudio.netgate.ui.theme.QuantumPrismStatusInfoLight
import com.aistudio.netgate.ui.theme.QuantumPrismStatusSuccessDark
import com.aistudio.netgate.ui.theme.QuantumPrismStatusSuccessLight
import com.aistudio.netgate.ui.theme.QuantumPrismStatusWarningDark
import com.aistudio.netgate.ui.theme.QuantumPrismStatusWarningLight
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.QuantumPrismTypography
import com.aistudio.netgate.ui.theme.QuantumPrismViolet
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.resolveQuantumPrismIntensity
import com.aistudio.netgate.ui.theme.resolveQuantumPrismNotificationColors
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSection
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors
import com.aistudio.netgate.ui.theme.SpaceGroteskFontFamily
import com.aistudio.netgate.ui.theme.coreBrandAccentFor
import com.aistudio.netgate.ui.theme.glassTokensFor
import com.aistudio.netgate.ui.theme.rememberObsidianGlassTokens
import com.aistudio.netgate.ui.theme.resolveGlassAccentColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class QuantumPrismThemeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = maxOf(foreground.luminance(), background.luminance())
        val l2 = minOf(foreground.luminance(), background.luminance())
        return (l1 + 0.05f) / (l2 + 0.05f)
    }

    @Test
    fun `quantum prism registration helpers and isolated glass tokens are correct`() {
        val style = NetGateThemeStyle.QUANTUM_PRISM
        assertEquals("Quantum Prism", style.title)
        assertEquals(NetGateThemeStyle.CYBER_SLATE, style.behavior)
        assertTrue(style.isFuturisticPalette)
        assertTrue(style.isFuturisticGlass)
        assertTrue(style.isQuantumPrism)
        assertFalse(style.isAuroraBubble)

        // Ensure Aurora Bubble remains completely unchanged
        assertTrue(NetGateThemeStyle.AURORA_BUBBLE.isAuroraBubble)
        assertFalse(NetGateThemeStyle.AURORA_BUBBLE.isQuantumPrism)
        assertEquals(NetGateThemeStyle.CYBER_SLATE, NetGateThemeStyle.AURORA_BUBBLE.behavior)

        // Core brand accents for liquid glass controls
        assertEquals(QuantumPrismGlacialCyan, coreBrandAccentFor(style, isDark = true))
        assertEquals(QuantumPrismLightCyan, coreBrandAccentFor(style, isDark = false))

        // Glass material tokens (dark & light)
        val darkTokens = glassTokensFor(style, dark = true)
        assertTrue(darkTokens.isGlassTheme)
        assertEquals(QuantumPrismMidnightInk.copy(alpha = 0.72f), darkTokens.glassFillTop)
        assertEquals(QuantumPrismDeepIndigo.copy(alpha = 0.88f), darkTokens.glassFillBottom)
        assertEquals(listOf(QuantumPrismGlacialCyan, QuantumPrismGlacierBlue), darkTokens.ctaGradient)

        val lightTokens = glassTokensFor(style, dark = false)
        assertTrue(lightTokens.isGlassTheme)
        assertEquals(listOf(QuantumPrismLightCyan, QuantumPrismLightGlacierBlue), lightTokens.ctaGradient)
    }

    @Test
    fun `quantum prism typography uses Plus Jakarta Sans everywhere with required weights`() {
        val slots = listOf(
            QuantumPrismTypography.displaySmall,
            QuantumPrismTypography.headlineMedium,
            QuantumPrismTypography.headlineSmall,
            QuantumPrismTypography.titleLarge,
            QuantumPrismTypography.titleMedium,
            QuantumPrismTypography.titleSmall,
            QuantumPrismTypography.bodyLarge,
            QuantumPrismTypography.bodyMedium,
            QuantumPrismTypography.bodySmall,
            QuantumPrismTypography.labelLarge,
            QuantumPrismTypography.labelMedium,
            QuantumPrismTypography.labelSmall
        )
        slots.forEach { style ->
            assertEquals(PlusJakartaSansFontFamily, style.fontFamily)
        }
        assertEquals(FontWeight.Bold, QuantumPrismTypography.displaySmall.fontWeight)
        assertEquals(FontWeight.Bold, QuantumPrismTypography.headlineMedium.fontWeight)
        assertEquals(FontWeight.Bold, QuantumPrismTypography.headlineSmall.fontWeight)
        assertEquals(FontWeight.SemiBold, QuantumPrismTypography.titleLarge.fontWeight)
        assertEquals(FontWeight.SemiBold, QuantumPrismTypography.titleMedium.fontWeight)
        assertEquals(FontWeight.Medium, QuantumPrismTypography.titleSmall.fontWeight)
        assertEquals(FontWeight.Medium, QuantumPrismTypography.labelLarge.fontWeight)
        assertEquals(FontWeight.Medium, QuantumPrismTypography.labelMedium.fontWeight)
        assertEquals(FontWeight.Medium, QuantumPrismTypography.labelSmall.fontWeight)
        assertEquals(FontWeight.Normal, QuantumPrismTypography.bodyLarge.fontWeight)
        assertEquals(FontWeight.Normal, QuantumPrismTypography.bodyMedium.fontWeight)
        assertEquals(FontWeight.Normal, QuantumPrismTypography.bodySmall.fontWeight)

        // Existing typographies untouched
        assertEquals(SpaceGroteskFontFamily, AppTypography.headlineMedium.fontFamily)
        assertEquals(SpaceGroteskFontFamily, AuroraBubbleTypography.headlineMedium.fontFamily)
    }

    @Test
    fun `dark and light quantum prism disable dynamic recoloring and preserve WCAG contrast and tabs`() {
        var themeMode by mutableStateOf(ThemeMode.DARK)
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)
        var selectedTab by mutableStateOf(0)
        var selectedChip by mutableStateOf(0)

        var capturedRaw = NetGateThemeStyle.NETGATE_DEFAULT
        var capturedBehavior = NetGateThemeStyle.NETGATE_DEFAULT
        var capturedUseDynamic = true
        var capturedPrimary = Color.Unspecified
        var capturedSecondary = Color.Unspecified
        var capturedBg = Color.Unspecified
        var capturedSurface = Color.Unspecified
        var capturedOnSurface = Color.Unspecified
        var capturedOnPrimary = Color.Unspecified
        var capturedHeadingFont: FontFamily? = null
        var capturedBodyFont: FontFamily? = null
        var capturedGlassAccent = Color.Unspecified
        var capturedTrackFill = Color.Unspecified

        composeRule.setContent {
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = themeStyle,
                dynamicColor = true,
                blurAnimationEnabled = false
            ) {
                capturedRaw = LocalRawThemeStyle.current
                capturedBehavior = LocalThemeStyle.current
                capturedUseDynamic = LocalBlurEngineConfig.current.useDynamicColor
                capturedPrimary = MaterialTheme.colorScheme.primary
                capturedSecondary = MaterialTheme.colorScheme.secondary
                capturedBg = MaterialTheme.colorScheme.background
                capturedSurface = MaterialTheme.colorScheme.surface
                capturedOnSurface = MaterialTheme.colorScheme.onSurface
                capturedOnPrimary = MaterialTheme.colorScheme.onPrimary
                capturedHeadingFont = MaterialTheme.typography.headlineMedium.fontFamily
                capturedBodyFont = MaterialTheme.typography.bodyMedium.fontFamily
                capturedGlassAccent = resolveGlassAccentColor()
                capturedTrackFill = rememberObsidianGlassTokens().trackFill

                FrostedBackdrop(isFirewallActive = true) {
                    Column {
                        LiquidGlassSegmentedTabs(
                            items = listOf(
                                GlassTabItem(label = "All Apps", testTag = "qp_tab_all"),
                                GlassTabItem(label = "Websites", testTag = "qp_tab_web")
                            ),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                            forceEqualWidth = true
                        )
                        LiquidGlassFilterChipRow(
                            items = listOf(
                                GlassTabItem(label = "All", testTag = "qp_chip_all"),
                                GlassTabItem(label = "Blocked", testTag = "qp_chip_blocked")
                            ),
                            selectedIndex = selectedChip,
                            onSelect = { selectedChip = it }
                        )
                    }
                }
            }
        }

        // Dark mode assertions
        composeRule.waitForIdle()
        assertEquals(NetGateThemeStyle.QUANTUM_PRISM, capturedRaw)
        assertEquals(NetGateThemeStyle.CYBER_SLATE, capturedBehavior)
        assertFalse(capturedUseDynamic)
        assertEquals(QuantumPrismGlacialCyan, capturedPrimary)
        assertEquals(QuantumPrismViolet, capturedSecondary)
        assertEquals(QuantumPrismDarkBg, capturedBg)
        assertEquals(QuantumPrismDarkSurface, capturedSurface)
        assertEquals(PlusJakartaSansFontFamily, capturedHeadingFont)
        assertEquals(PlusJakartaSansFontFamily, capturedBodyFont)
        assertTrue(contrastRatio(capturedOnSurface, capturedSurface) >= 7.0f)
        assertTrue(contrastRatio(capturedOnPrimary, capturedPrimary) >= 4.5f)
        assertNotEquals(Color.Transparent, capturedGlassAccent)
        assertNotEquals(Color.Transparent, capturedTrackFill)

        // Interact with unified liquid glass tabs & chips
        composeRule.onNodeWithTag("qp_tab_web").performClick()
        composeRule.onNodeWithTag("qp_chip_blocked").performClick()
        composeRule.waitForIdle()
        assertEquals(1, selectedTab)
        assertEquals(1, selectedChip)

        // Light mode assertions
        themeMode = ThemeMode.LIGHT
        composeRule.waitForIdle()
        assertEquals(QuantumPrismLightCyan, capturedPrimary)
        assertEquals(QuantumPrismLightViolet, capturedSecondary)
        assertTrue(contrastRatio(capturedOnSurface, capturedSurface) >= 7.0f)
        assertTrue(contrastRatio(capturedOnPrimary, capturedPrimary) >= 4.5f)

        // Aurora Bubble regression sanity check
        themeMode = ThemeMode.DARK
        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        composeRule.waitForIdle()
        assertEquals(NetGateThemeStyle.AURORA_BUBBLE, capturedRaw)
        assertEquals(AuroraTealAccent, capturedPrimary)
        assertEquals(SpaceGroteskFontFamily, capturedHeadingFont)
    }

    @Test
    fun `quantum prism persists through FirewallPreferences and is selectable in Appearance sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = FirewallPreferences(context)
        runBlocking {
            val previous = prefs.preferencesFlow.first().themeStyle
            try {
                prefs.setThemeStyle(NetGateThemeStyle.QUANTUM_PRISM)
                val saved = prefs.preferencesFlow.first()
                assertEquals(NetGateThemeStyle.QUANTUM_PRISM, saved.themeStyle)
            } finally {
                prefs.setThemeStyle(previous)
            }
        }

        var currentPrefs by mutableStateOf(FirewallPreferencesState(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT))
        composeRule.setContent {
            NetGateTheme(
                themeMode = currentPrefs.themeMode,
                themeStyle = currentPrefs.themeStyle,
                dynamicColor = currentPrefs.useDynamicColor
            ) {
                FirewallSettingsSheet(
                    preferences = currentPrefs,
                    onThemeModeChange = { currentPrefs = currentPrefs.copy(themeMode = it) },
                    onThemeStyleChange = { currentPrefs = currentPrefs.copy(themeStyle = it) },
                    onToggleDynamicColor = {},
                    onBlurStyleChange = {},
                    onToggleBlurAnimation = {},
                    onToggleShowSystemApps = {},
                    onToggleShowOfflineApps = {},
                    onToggleStatusBarSpeed = {},
                    onToggleDeepMonitor = {},
                    onClearAllRules = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_open_appearance").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_style_accordion_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_style_quantum_prism").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(NetGateThemeStyle.QUANTUM_PRISM, currentPrefs.themeStyle)
    }

    @Test
    fun `resolveQuantumPrismSection maps destinations and dialogs to expected personalities`() {
        // Settings / sheets take precedence
        assertEquals(
            QuantumPrismSection.SETTINGS,
            resolveQuantumPrismSection(destination = AppDestination.FIREWALL, isSettingsOpen = true)
        )
        // SNI / DPI sub-mode maps to SECURITY
        assertEquals(
            QuantumPrismSection.SECURITY,
            resolveQuantumPrismSection(destination = AppDestination.FIREWALL, isSniDpiSelected = true)
        )
        // Primary firewall
        assertEquals(
            QuantumPrismSection.FIREWALL,
            resolveQuantumPrismSection(destination = AppDestination.FIREWALL)
        )
        // Websites / domain rules map to SECURITY
        assertEquals(
            QuantumPrismSection.SECURITY,
            resolveQuantumPrismSection(destination = AppDestination.WEBSITES)
        )
        // Network / connectivity destinations map to CONNECTIONS
        assertEquals(
            QuantumPrismSection.CONNECTIONS,
            resolveQuantumPrismSection(destination = AppDestination.VPN_GUARD)
        )
        assertEquals(
            QuantumPrismSection.CONNECTIONS,
            resolveQuantumPrismSection(destination = AppDestination.DNS)
        )
        assertEquals(
            QuantumPrismSection.CONNECTIONS,
            resolveQuantumPrismSection(destination = AppDestination.HOTSPOT)
        )
        // Telemetry destinations map to STATISTICS
        assertEquals(
            QuantumPrismSection.STATISTICS,
            resolveQuantumPrismSection(destination = AppDestination.DATA_USAGE)
        )
        assertEquals(
            QuantumPrismSection.STATISTICS,
            resolveQuantumPrismSection(destination = AppDestination.SYSTEM_PERFORMANCE)
        )
        assertEquals(
            QuantumPrismSection.STATISTICS,
            resolveQuantumPrismSection(destination = AppDestination.TOOLS)
        )
        // Fallback / undefined destination maps to NEUTRAL
        assertEquals(
            QuantumPrismSection.NEUTRAL,
            resolveQuantumPrismSection(destination = null)
        )
    }

    @Test
    fun `resolveQuantumPrismIntensity respects reducedMotion, performancePriority and blur config`() {
        composeRule.setContent {
            // 1. Reduced motion -> STATIC
            val reducedStatic = resolveQuantumPrismIntensity(
                priority = VisualPerformancePriority.VISUAL_QUALITY,
                reducedMotion = true,
                animateMotion = true
            )
            assertEquals(QuantumPrismIntensity.STATIC, reducedStatic)

            // 2. Animate motion off -> STATIC
            val motionOffStatic = resolveQuantumPrismIntensity(
                priority = VisualPerformancePriority.VISUAL_QUALITY,
                reducedMotion = false,
                animateMotion = false
            )
            assertEquals(QuantumPrismIntensity.STATIC, motionOffStatic)

            // 3. Battery efficiency priority -> STATIC
            val batteryStatic = resolveQuantumPrismIntensity(
                priority = VisualPerformancePriority.BATTERY_EFFICIENCY,
                reducedMotion = false,
                animateMotion = true
            )
            assertEquals(QuantumPrismIntensity.STATIC, batteryStatic)

            // 4. Visual quality priority -> DYNAMIC
            val dynamicLevel = resolveQuantumPrismIntensity(
                priority = VisualPerformancePriority.VISUAL_QUALITY,
                reducedMotion = false,
                animateMotion = true
            )
            assertEquals(QuantumPrismIntensity.DYNAMIC, dynamicLevel)

            // 5. Balanced / Auto priority -> SUBTLE
            val subtleBalanced = resolveQuantumPrismIntensity(
                priority = VisualPerformancePriority.BALANCED,
                reducedMotion = false,
                animateMotion = true
            )
            assertEquals(QuantumPrismIntensity.SUBTLE, subtleBalanced)

            // 6. Manual override
            val manualOverridden = resolveQuantumPrismIntensity(
                priority = VisualPerformancePriority.BALANCED,
                reducedMotion = false,
                animateMotion = true,
                manualIntensity = QuantumPrismIntensity.DYNAMIC
            )
            assertEquals(QuantumPrismIntensity.DYNAMIC, manualOverridden)
        }
    }

    @Test
    fun `quantum prism ambient backdrop renders across sections, themes, and user overlays without regressions`() {
        var currentSection by mutableStateOf(QuantumPrismSection.FIREWALL)
        var darkTheme by mutableStateOf(true)
        var userAnimation by mutableStateOf(BackgroundAnimationStyle.NONE)
        var capturedSection = QuantumPrismSection.NEUTRAL

        composeRule.setContent {
            NetGateTheme(
                themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(
                    isFirewallActive = true,
                    backgroundAnimation = userAnimation,
                    quantumPrismSectionOverride = currentSection
                ) {
                    capturedSection = LocalQuantumPrismSection.current
                    QuantumPrismAmbientBackdrop(
                        darkTheme = darkTheme,
                        section = currentSection,
                        animate = false,
                        userAnimation = userAnimation
                    )
                }
            }
        }

        // Test each section personality in dark mode
        QuantumPrismSection.values().forEach { sec ->
            currentSection = sec
            composeRule.waitForIdle()
            assertEquals(sec, capturedSection)
        }

        // Test light mode
        darkTheme = false
        currentSection = QuantumPrismSection.SETTINGS
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.SETTINGS, capturedSection)

        // Test with active user background animation overlay (snow / circles)
        userAnimation = BackgroundAnimationStyle.SNOW
        currentSection = QuantumPrismSection.CONNECTIONS
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.CONNECTIONS, capturedSection)
    }

    @Test
    fun `frosted backdrop provides LocalQuantumPrismSection matching currentDestination`() {
        var destination by mutableStateOf<AppDestination?>(AppDestination.FIREWALL)
        var isSettingsOpen by mutableStateOf(false)
        var isSniDpiSelected by mutableStateOf(false)
        var capturedSection = QuantumPrismSection.NEUTRAL

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                FrostedBackdrop(
                    isFirewallActive = true,
                    currentDestination = destination,
                    isSettingsOpen = isSettingsOpen,
                    isSniDpiSelected = isSniDpiSelected
                ) {
                    capturedSection = LocalQuantumPrismSection.current
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.FIREWALL, capturedSection)

        destination = AppDestination.DATA_USAGE
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.STATISTICS, capturedSection)

        destination = AppDestination.VPN_GUARD
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.CONNECTIONS, capturedSection)

        isSettingsOpen = true
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.SETTINGS, capturedSection)

        isSettingsOpen = false
        destination = AppDestination.FIREWALL
        isSniDpiSelected = true
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.SECURITY, capturedSection)
    }

    @Test
    fun `quantum prism buttons render all variants, touch targets, light mode, and disabled state`() {
        var primaryClicked = false
        var secondaryClicked = false
        var tertiaryClicked = false
        var destructiveClicked = false
        var iconClicked = false
        var disabledClicked = false
        var themeMode by mutableStateOf(ThemeMode.DARK)

        composeRule.setContent {
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                Column {
                    QuantumPrismButton(
                        onClick = { primaryClicked = true },
                        variant = QuantumPrismButtonVariant.PRIMARY,
                        text = "Primary CTA",
                        modifier = androidx.compose.ui.Modifier.testTag("qp_btn_primary")
                    )
                    QuantumPrismButton(
                        onClick = { secondaryClicked = true },
                        variant = QuantumPrismButtonVariant.SECONDARY,
                        text = "Secondary Glass",
                        modifier = androidx.compose.ui.Modifier.testTag("qp_btn_secondary")
                    )
                    QuantumPrismButton(
                        onClick = { tertiaryClicked = true },
                        variant = QuantumPrismButtonVariant.TERTIARY,
                        text = "Tertiary Ghost",
                        modifier = androidx.compose.ui.Modifier.testTag("qp_btn_tertiary")
                    )
                    QuantumPrismButton(
                        onClick = { destructiveClicked = true },
                        variant = QuantumPrismButtonVariant.DESTRUCTIVE,
                        text = "Delete Rule",
                        modifier = androidx.compose.ui.Modifier.testTag("qp_btn_destructive")
                    )
                    QuantumPrismButton(
                        onClick = { disabledClicked = true },
                        variant = QuantumPrismButtonVariant.PRIMARY,
                        enabled = false,
                        text = "Disabled CTA",
                        modifier = androidx.compose.ui.Modifier.testTag("qp_btn_disabled")
                    )
                    QuantumPrismIconButton(
                        onClick = { iconClicked = true },
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                        contentDescription = "Settings",
                        testTag = "qp_btn_icon"
                    )
                }
            }
        }

        // Verify >= 48.dp touch targets and clicks in dark mode
        composeRule.onNodeWithTag("qp_btn_primary").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("qp_btn_secondary").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("qp_btn_tertiary").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("qp_btn_destructive").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("qp_btn_disabled").assertIsDisplayed().assertIsNotEnabled().performClick()
        composeRule.onNodeWithTag("qp_btn_icon").assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.waitForIdle()

        assertTrue(primaryClicked)
        assertTrue(secondaryClicked)
        assertTrue(tertiaryClicked)
        assertTrue(destructiveClicked)
        assertFalse(disabledClicked)
        assertTrue(iconClicked)

        // Verify light mode renders cleanly
        themeMode = ThemeMode.LIGHT
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_btn_primary").assertIsDisplayed()
        composeRule.onNodeWithTag("qp_btn_destructive").assertIsDisplayed()
    }

    @Test
    fun `netgate switch and quantum prism switch handle toggle states, touch targets, and reduced motion`() {
        var switchState1 by mutableStateOf(false)
        var switchState2 by mutableStateOf(true)
        var switchAurora by mutableStateOf(false)
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = themeStyle,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    Column {
                        NetGateSwitch(
                            checked = switchState1,
                            onCheckedChange = { switchState1 = it },
                            modifier = androidx.compose.ui.Modifier.testTag("qp_netgate_switch")
                        )
                        QuantumPrismSwitch(
                            checked = switchState2,
                            onCheckedChange = { switchState2 = it },
                            compact = true,
                            modifier = androidx.compose.ui.Modifier.testTag("qp_compact_switch")
                        )
                        NetGateSwitch(
                            checked = switchAurora,
                            onCheckedChange = { switchAurora = it },
                            modifier = androidx.compose.ui.Modifier.testTag("non_qp_switch")
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("qp_netgate_switch")
            .assertIsDisplayed()
            .assertIsOff()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("qp_compact_switch")
            .assertIsDisplayed()
            .assertIsOn()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertTrue(switchState1)
        assertFalse(switchState2)

        // Existing theme regression: Aurora Bubble & Cyber Slate preserve switches
        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("non_qp_switch").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(switchAurora)
    }

    @Test
    fun `quantum prism checkbox and radio button handle selection, touch targets, and semantics`() {
        var checked by mutableStateOf(false)
        var selectedRadio by mutableStateOf(1)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                Column {
                    QuantumPrismCheckbox(
                        checked = checked,
                        onCheckedChange = { checked = it },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_checkbox")
                    )
                    QuantumPrismRadioButton(
                        selected = selectedRadio == 1,
                        onClick = { selectedRadio = 1 },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_radio_1")
                    )
                    QuantumPrismRadioButton(
                        selected = selectedRadio == 2,
                        onClick = { selectedRadio = 2 },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_radio_2")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qp_checkbox")
            .assertIsDisplayed()
            .assertIsOff()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(checked)
        composeRule.onNodeWithTag("qp_checkbox").assertIsOn()

        composeRule.onNodeWithTag("qp_radio_1").assertIsSelected()
        composeRule.onNodeWithTag("qp_radio_2")
            .assertIsDisplayed()
            .assertIsNotSelected()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals(2, selectedRadio)
        composeRule.onNodeWithTag("qp_radio_2").assertIsSelected()
    }

    @Test
    fun `quantum prism text field and search field handle input, clear button, and light mode`() {
        var textValue by mutableStateOf("")
        var searchQuery by mutableStateOf("NetGate")
        var themeMode by mutableStateOf(ThemeMode.DARK)

        composeRule.setContent {
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                Column {
                    QuantumPrismTextField(
                        value = textValue,
                        onValueChange = { textValue = it },
                        label = "Firewall Rule Name",
                        placeholder = "Enter custom name",
                        testTag = "qp_text_field"
                    )
                    QuantumPrismSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        testTag = "qp_search_field"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qp_text_field").assertIsDisplayed().performTextInput("BlockAds")
        composeRule.onNodeWithTag("qp_search_field").assertIsDisplayed()
        composeRule.waitForIdle()
        assertEquals("BlockAds", textValue)
        assertEquals("NetGate", searchQuery)

        // Clear button triggers and meets 48.dp touch target
        composeRule.onNodeWithTag("clear_search_button", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("", searchQuery)

        themeMode = ThemeMode.LIGHT
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_text_field").assertIsDisplayed()
    }

    @Test
    fun `quantum prism and glass dropdown menus render items, touch targets, and trigger onSelect`() {
        var expanded by mutableStateOf(true)
        var selectedItem by mutableStateOf("Default")

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                GlassDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = androidx.compose.ui.Modifier.testTag("qp_dropdown_menu")
                ) {
                    GlassDropdownMenuItem(
                        text = "Option Alpha",
                        selected = selectedItem == "Alpha",
                        onClick = { selectedItem = "Alpha"; expanded = false },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_menu_item_alpha")
                    )
                    GlassDropdownMenuItem(
                        text = "Option Beta",
                        selected = selectedItem == "Beta",
                        onClick = { selectedItem = "Beta"; expanded = false },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_menu_item_beta")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qp_menu_item_alpha")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("Alpha", selectedItem)
        assertFalse(expanded)
    }

    @Test
    fun `quantum prism progress indicators render determinate, indeterminate, and reduced motion modes`() {
        var reducedMotion by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
                    Column {
                        QuantumPrismCircularProgressIndicator(
                            progress = null,
                            modifier = androidx.compose.ui.Modifier.testTag("qp_circ_indet")
                        )
                        QuantumPrismCircularProgressIndicator(
                            progress = 0.72f,
                            modifier = androidx.compose.ui.Modifier.testTag("qp_circ_det")
                        )
                        QuantumPrismLinearProgressIndicator(
                            progress = null,
                            modifier = androidx.compose.ui.Modifier.testTag("qp_lin_indet")
                        )
                        QuantumPrismLinearProgressIndicator(
                            progress = 0.45f,
                            modifier = androidx.compose.ui.Modifier.testTag("qp_lin_det")
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("qp_circ_indet").assertIsDisplayed()
        composeRule.onNodeWithTag("qp_circ_det").assertIsDisplayed()
        composeRule.onNodeWithTag("qp_lin_indet").assertIsDisplayed()
        composeRule.onNodeWithTag("qp_lin_det").assertIsDisplayed()

        reducedMotion = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_circ_indet").assertIsDisplayed()
        composeRule.onNodeWithTag("qp_lin_indet").assertIsDisplayed()
    }

    @Test
    fun `liquid glass pill button, circle action button, and theme-aware wrappers adapt cleanly`() {
        var pillClicked = false
        var actionClicked = false
        var netGateBtnClicked = false
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = themeStyle
            ) {
                Column {
                    LiquidGlassPillButton(
                        text = "Custom Action",
                        onClick = { pillClicked = true },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_pill_btn")
                    )
                    LiquidGlassCircleActionButton(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                        contentDescription = "Action",
                        onClick = { actionClicked = true },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_action_btn")
                    )
                    NetGateButton(
                        onClick = { netGateBtnClicked = true },
                        text = "Adaptive Button",
                        modifier = androidx.compose.ui.Modifier.testTag("adaptive_btn")
                    )
                    NetGateCheckbox(
                        checked = true,
                        onCheckedChange = {},
                        modifier = androidx.compose.ui.Modifier.testTag("adaptive_cb")
                    )
                    NetGateRadioButton(
                        selected = true,
                        onClick = {},
                        modifier = androidx.compose.ui.Modifier.testTag("adaptive_rb")
                    )
                    NetGateCircularProgressIndicator(
                        progress = 0.5f,
                        modifier = androidx.compose.ui.Modifier.testTag("adaptive_circ")
                    )
                    NetGateLinearProgressIndicator(
                        progress = 0.5f,
                        modifier = androidx.compose.ui.Modifier.testTag("adaptive_lin")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qp_pill_btn").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("qp_action_btn").assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("adaptive_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("adaptive_cb").assertIsDisplayed().assertIsOn()
        composeRule.onNodeWithTag("adaptive_rb").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithTag("adaptive_circ").assertIsDisplayed()
        composeRule.onNodeWithTag("adaptive_lin").assertIsDisplayed()
        composeRule.waitForIdle()

        assertTrue(pillClicked)
        assertTrue(actionClicked)
        assertTrue(netGateBtnClicked)

        // Verify non-Quantum Prism themes keep existing appearance/behavior without crashes
        themeStyle = NetGateThemeStyle.CYBER_SLATE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("adaptive_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("adaptive_cb").assertIsDisplayed()
        composeRule.onNodeWithTag("adaptive_rb").assertIsDisplayed()
    }

    @Test
    fun `liquid glass pill button primary leading icon preserves contrast and light violet border`() {
        val darkPrimary = resolveQuantumPrismPillColors(
            isDark = true,
            isPrimary = true,
            enabled = true,
            disabledContentColor = Color.Gray
        )
        assertEquals(QuantumPrismMidnightInk, darkPrimary.contentColor)
        assertEquals(darkPrimary.contentColor, darkPrimary.leadingIconColor)
        assertTrue(contrastRatio(darkPrimary.leadingIconColor, QuantumPrismGlacialCyan) >= 4.5f)
        assertTrue(contrastRatio(darkPrimary.leadingIconColor, QuantumPrismGlacierBlue) >= 4.5f)
        assertEquals(QuantumPrismViolet, darkPrimary.secondaryViolet)

        val lightPrimary = resolveQuantumPrismPillColors(
            isDark = false,
            isPrimary = true,
            enabled = true,
            disabledContentColor = Color.Gray
        )
        assertEquals(Color.White, lightPrimary.contentColor)
        assertEquals(lightPrimary.contentColor, lightPrimary.leadingIconColor)
        assertTrue(contrastRatio(lightPrimary.leadingIconColor, QuantumPrismLightCyan) >= 4.5f)
        assertTrue(contrastRatio(lightPrimary.leadingIconColor, QuantumPrismLightGlacierBlue) >= 4.5f)
        assertEquals(QuantumPrismLightViolet, lightPrimary.secondaryViolet)

        var themeMode by mutableStateOf(ThemeMode.DARK)
        var clicked = false
        composeRule.setContent {
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                LiquidGlassPillButton(
                    text = "Apply Rule",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                    isPrimary = true,
                    onClick = { clicked = true },
                    modifier = androidx.compose.ui.Modifier.testTag("qp_pill_with_icon")
                )
            }
        }
        composeRule.onNodeWithTag("qp_pill_with_icon").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(clicked)

        themeMode = ThemeMode.LIGHT
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_pill_with_icon").assertIsDisplayed()
    }

    @Test
    fun `firewall search block adapts light and dark quantum prism accents and enforces 48dp clear button`() {
        val (darkCyan, darkViolet) = resolveSearchAccentsForQuantumPrism(isDark = true)
        assertEquals(QuantumPrismGlacialCyan, darkCyan)
        assertEquals(QuantumPrismViolet, darkViolet)

        val (lightCyan, lightViolet) = resolveSearchAccentsForQuantumPrism(isDark = false)
        assertEquals(QuantumPrismLightCyan, lightCyan)
        assertEquals(QuantumPrismLightViolet, lightViolet)

        var uiState by mutableStateOf(FirewallUiState(searchQuery = "dns"))
        var themeMode by mutableStateOf(ThemeMode.DARK)
        composeRule.setContent {
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                SearchAndFiltersBlock(
                    uiState = uiState,
                    onSearchQueryChange = { uiState = uiState.copy(searchQuery = it) },
                    onFilterModeChange = { uiState = uiState.copy(filterMode = it) }
                )
            }
        }

        composeRule.onNodeWithTag("app_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_search_button", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("", uiState.searchQuery)

        // Verify light mode input & clear button render cleanly
        themeMode = ThemeMode.LIGHT
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_search_input").performTextInput("vpn")
        composeRule.waitForIdle()
        assertEquals("vpn", uiState.searchQuery)
        composeRule.onNodeWithTag("clear_search_button", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `app rule row integrates quantum prism checkbox and network rule toggles`() {
        var isSelectionMode by mutableStateOf(false)
        var isSelected by mutableStateOf(false)
        var blockWifi by mutableStateOf(false)
        var blockData by mutableStateOf(true)
        var themeMode by mutableStateOf(ThemeMode.DARK)

        composeRule.setContent {
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                AppRuleRow(
                    app = ManagedApp(
                        packageName = "com.example.quantum",
                        appName = "Quantum App",
                        isSystemApp = false,
                        hasInternetPermission = true,
                        blockWifi = blockWifi,
                        blockMobileData = blockData
                    ),
                    activeNetworkType = ActiveNetworkType.WIFI,
                    isFirewallActive = true,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected,
                    nowMillis = 1_750_000_000_000L,
                    loadIcon = { null },
                    onToggleWifi = { blockWifi = !blockWifi },
                    onToggleData = { blockData = !blockData },
                    onRowClick = { if (isSelectionMode) isSelected = !isSelected },
                    onRowLongClick = { isSelectionMode = true }
                )
            }
        }

        composeRule.onNodeWithTag("wifi_toggle_com.example.quantum").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("data_toggle_com.example.quantum").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(blockWifi)
        assertFalse(blockData)

        // Selection mode uses QuantumPrismCheckbox with >= 48.dp touch bounds
        isSelectionMode = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_select_checkbox_com.example.quantum")
            .assertIsDisplayed()
            .assertIsOff()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(isSelected)
        composeRule.onNodeWithTag("app_select_checkbox_com.example.quantum").assertIsOn()

        themeMode = ThemeMode.LIGHT
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_select_checkbox_com.example.quantum").assertIsDisplayed()
    }

    @Test
    fun `disabled search fields gate clear buttons and preserve 48dp touch targets across themes`() {
        var qpQuery by mutableStateOf("blocked")
        var fallbackQuery by mutableStateOf("tracker")
        var qpEnabled by mutableStateOf(false)
        var fallbackEnabled by mutableStateOf(false)

        composeRule.setContent {
            Column {
                NetGateTheme(
                    themeMode = ThemeMode.DARK,
                    themeStyle = NetGateThemeStyle.QUANTUM_PRISM
                ) {
                    QuantumPrismSearchField(
                        query = qpQuery,
                        onQueryChange = { qpQuery = it },
                        enabled = qpEnabled,
                        testTag = "qp_disabled_search",
                        clearButtonTestTag = "qp_disabled_clear"
                    )
                }
                NetGateTheme(
                    themeMode = ThemeMode.DARK,
                    themeStyle = NetGateThemeStyle.CYBER_SLATE
                ) {
                    NetGateSearchField(
                        query = fallbackQuery,
                        onQueryChange = { fallbackQuery = it },
                        enabled = fallbackEnabled,
                        testTag = "fallback_disabled_search"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qp_disabled_clear", useUnmergedTree = true)
            .assertIsNotEnabled()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("clear_search_button", useUnmergedTree = true)
            .assertIsNotEnabled()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("blocked", qpQuery)
        assertEquals("tracker", fallbackQuery)

        // Re-enable and verify clear action works
        qpEnabled = true
        fallbackEnabled = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_disabled_clear", useUnmergedTree = true).assertIsEnabled().performClick()
        composeRule.onNodeWithTag("clear_search_button", useUnmergedTree = true).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("", qpQuery)
        assertEquals("", fallbackQuery)
    }

    @Test
    fun `text field semantics dropdown semantics progress range semantics and keyboard focus work`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val buttonFocus = FocusRequester()
        val iconFocus = FocusRequester()
        val switchFocus = FocusRequester()
        val checkboxFocus = FocusRequester()
        val radioFocus = FocusRequester()
        val menuFocus = FocusRequester()
        var disabledMenuClicked = false

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM
            ) {
                Column {
                    QuantumPrismButton(
                        onClick = {},
                        text = "Focus Button",
                        modifier = androidx.compose.ui.Modifier
                            .focusRequester(buttonFocus)
                            .testTag("focus_qp_btn")
                    )
                    QuantumPrismIconButton(
                        onClick = {},
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                        contentDescription = "Focus Icon",
                        modifier = androidx.compose.ui.Modifier.focusRequester(iconFocus),
                        testTag = "focus_qp_icon"
                    )
                    QuantumPrismSwitch(
                        checked = false,
                        onCheckedChange = {},
                        modifier = androidx.compose.ui.Modifier
                            .focusRequester(switchFocus)
                            .testTag("focus_qp_switch")
                    )
                    QuantumPrismCheckbox(
                        checked = false,
                        onCheckedChange = {},
                        modifier = androidx.compose.ui.Modifier
                            .focusRequester(checkboxFocus)
                            .testTag("focus_qp_cb")
                    )
                    QuantumPrismRadioButton(
                        selected = false,
                        onClick = {},
                        modifier = androidx.compose.ui.Modifier
                            .focusRequester(radioFocus)
                            .testTag("focus_qp_rb")
                    )
                    QuantumPrismTextField(
                        value = "bad",
                        onValueChange = {},
                        label = "Rule Title",
                        isError = true,
                        errorMessage = "Rule name is invalid",
                        testTag = "error_tf"
                    )
                    QuantumPrismTextField(
                        value = "locked",
                        onValueChange = {},
                        enabled = false,
                        label = "Locked Field",
                        testTag = "disabled_tf"
                    )
                    QuantumPrismDropdownMenuItem(
                        text = "Active Item",
                        selected = true,
                        onClick = {},
                        modifier = androidx.compose.ui.Modifier
                            .focusRequester(menuFocus)
                            .testTag("menu_selected")
                    )
                    QuantumPrismDropdownMenuItem(
                        text = "Disabled Item",
                        selected = false,
                        enabled = false,
                        onClick = { disabledMenuClicked = true },
                        modifier = androidx.compose.ui.Modifier.testTag("menu_disabled")
                    )
                    QuantumPrismCircularProgressIndicator(
                        progress = null,
                        modifier = androidx.compose.ui.Modifier.testTag("circ_indet_sem")
                    )
                    QuantumPrismCircularProgressIndicator(
                        progress = 0.72f,
                        modifier = androidx.compose.ui.Modifier.testTag("circ_det_sem")
                    )
                    QuantumPrismLinearProgressIndicator(
                        progress = null,
                        modifier = androidx.compose.ui.Modifier.testTag("lin_indet_sem")
                    )
                    QuantumPrismLinearProgressIndicator(
                        progress = 0.45f,
                        modifier = androidx.compose.ui.Modifier.testTag("lin_det_sem")
                    )
                }
            }
        }

        // Text field label, error, and disabled semantics
        composeRule.onNodeWithTag("error_tf")
            .assertContentDescriptionEquals("Rule Title")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Rule name is invalid"))
        composeRule.onNodeWithTag("disabled_tf")
            .assertContentDescriptionEquals("Locked Field")
            .assertIsNotEnabled()

        // Dropdown selected, disabled, and Role.Button semantics
        composeRule.onNodeWithTag("menu_selected")
            .assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        composeRule.onNodeWithTag("menu_disabled")
            .assertIsNotSelected()
            .assertIsNotEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertFalse(disabledMenuClicked)

        // Localized progress descriptions & ProgressBarRangeInfo semantics
        composeRule.onNodeWithTag("circ_indet_sem")
            .assertContentDescriptionEquals(context.getString(R.string.cd_loading))
            .assertRangeInfoEquals(ProgressBarRangeInfo.Indeterminate)
        composeRule.onNodeWithTag("circ_det_sem")
            .assertContentDescriptionEquals(context.getString(R.string.cd_progress_percent, 72))
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.72f, 0f..1f))
        composeRule.onNodeWithTag("lin_indet_sem")
            .assertContentDescriptionEquals(context.getString(R.string.cd_progress))
            .assertRangeInfoEquals(ProgressBarRangeInfo.Indeterminate)
        composeRule.onNodeWithTag("lin_det_sem")
            .assertContentDescriptionEquals(context.getString(R.string.cd_progress_percent, 45))
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.45f, 0f..1f))

        // Keyboard focus assertions
        composeRule.runOnIdle { buttonFocus.requestFocus() }
        composeRule.onNodeWithTag("focus_qp_btn").assertIsFocused()

        composeRule.runOnIdle { iconFocus.requestFocus() }
        composeRule.onNodeWithTag("focus_qp_icon").assertIsFocused()

        composeRule.runOnIdle { switchFocus.requestFocus() }
        composeRule.onNodeWithTag("focus_qp_switch").assertIsFocused()

        composeRule.runOnIdle { checkboxFocus.requestFocus() }
        composeRule.onNodeWithTag("focus_qp_cb").assertIsFocused()

        composeRule.runOnIdle { radioFocus.requestFocus() }
        composeRule.onNodeWithTag("focus_qp_rb").assertIsFocused()

        composeRule.runOnIdle { menuFocus.requestFocus() }
        composeRule.onNodeWithTag("menu_selected").assertIsFocused()
    }

    @Test
    fun `battery efficiency priority governs switches progress indicators and interactive controls`() {
        var switchChecked by mutableStateOf(false)
        var checkboxChecked by mutableStateOf(false)
        var radioSelected by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                visualPerformancePriority = VisualPerformancePriority.BATTERY_EFFICIENCY,
                blurAnimationEnabled = true
            ) {
                Column {
                    QuantumPrismButton(
                        onClick = {},
                        text = "Battery Button",
                        modifier = androidx.compose.ui.Modifier.testTag("bat_btn")
                    )
                    QuantumPrismIconButton(
                        onClick = {},
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                        contentDescription = "Battery Icon",
                        testTag = "bat_icon"
                    )
                    QuantumPrismSwitch(
                        checked = switchChecked,
                        onCheckedChange = { switchChecked = it },
                        modifier = androidx.compose.ui.Modifier.testTag("bat_switch")
                    )
                    QuantumPrismCheckbox(
                        checked = checkboxChecked,
                        onCheckedChange = { checkboxChecked = it },
                        modifier = androidx.compose.ui.Modifier.testTag("bat_cb")
                    )
                    QuantumPrismRadioButton(
                        selected = radioSelected,
                        onClick = { radioSelected = true },
                        modifier = androidx.compose.ui.Modifier.testTag("bat_rb")
                    )
                    QuantumPrismCircularProgressIndicator(
                        progress = null,
                        modifier = androidx.compose.ui.Modifier.testTag("bat_circ")
                    )
                    QuantumPrismLinearProgressIndicator(
                        progress = null,
                        modifier = androidx.compose.ui.Modifier.testTag("bat_lin")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("bat_btn").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bat_icon").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bat_switch").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bat_cb").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bat_rb").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bat_circ").assertIsDisplayed()
        composeRule.onNodeWithTag("bat_lin").assertIsDisplayed()
        composeRule.waitForIdle()

        assertTrue(switchChecked)
        assertTrue(checkboxChecked)
        assertTrue(radioSelected)
    }

    @Test
    fun `quantum prism surface levels and notification severities preserve hierarchy and WCAG contrast in dark and light`() {
        listOf(true, false).forEach { isDark ->
            val panel = resolveQuantumPrismSurfaceColors(QuantumPrismSurfaceLevel.PANEL, isDark)
            val card = resolveQuantumPrismSurfaceColors(QuantumPrismSurfaceLevel.CARD, isDark)
            val overlay = resolveQuantumPrismSurfaceColors(QuantumPrismSurfaceLevel.ELEVATED_OVERLAY, isDark)

            // Context-sensitive depth: overlay is deeper than card, which is more defined than panel
            assertTrue(overlay.fillTop.alpha > card.fillTop.alpha)
            assertTrue(card.fillTop.alpha > panel.fillTop.alpha)
            assertTrue(overlay.borderTop.alpha > card.borderTop.alpha)
            assertTrue(card.borderTop.alpha > panel.borderTop.alpha)

            // Performance & reduced transparency modes adjust surfaces cleanly
            val batteryCard = resolveQuantumPrismSurfaceColors(
                level = QuantumPrismSurfaceLevel.CARD,
                isDark = isDark,
                batteryEfficiency = true
            )
            val opaqueCard = resolveQuantumPrismSurfaceColors(
                level = QuantumPrismSurfaceLevel.CARD,
                isDark = isDark,
                reduceTransparency = true
            )
            assertTrue(batteryCard.fillTop.alpha > card.fillTop.alpha)
            assertTrue(opaqueCard.fillTop.alpha >= 0.98f)
            assertEquals(0f, opaqueCard.innerSheenTop.alpha, 0.001f)

            val disabledCard = resolveQuantumPrismSurfaceColors(
                level = QuantumPrismSurfaceLevel.CARD,
                isDark = isDark,
                enabled = false
            )
            assertTrue(disabledCard.titleColor.alpha < card.titleColor.alpha)
            assertTrue(disabledCard.borderTop.alpha < card.borderTop.alpha)

            // Contrast verification over composited surface backgrounds (WCAG AA >= 4.5:1)
            val backdropBase = if (isDark) QuantumPrismDarkBg else QuantumPrismLightBg
            listOf(panel, card, overlay).forEach { colors ->
                val compositedTop = colors.fillTop.compositeOver(backdropBase)
                val compositedBottom = colors.fillBottom.compositeOver(backdropBase)
                assertTrue(
                    "Title contrast too low on dark=$isDark",
                    contrastRatio(colors.titleColor, compositedTop) >= 4.5f
                )
                assertTrue(
                    "Body contrast too low on dark=$isDark",
                    contrastRatio(colors.bodyColor, compositedBottom) >= 4.5f
                )
                assertTrue(
                    "Action contrast too low on dark=$isDark",
                    contrastRatio(colors.actionColor, compositedTop) >= 4.5f
                )
            }

            // Distinct accents & WCAG AA contrast for all 4 notification severities
            val severities = QuantumPrismNotificationSeverity.entries.map {
                resolveQuantumPrismNotificationColors(it, isDark)
            }
            assertEquals(4, severities.map { it.accent }.toSet().size)
            severities.forEach { notif ->
                val topBg = notif.containerFillTop.compositeOver(backdropBase)
                val bottomBg = notif.containerFillBottom.compositeOver(backdropBase)
                assertTrue(contrastRatio(notif.titleColor, topBg) >= 4.5f)
                assertTrue(contrastRatio(notif.bodyColor, bottomBg) >= 4.5f)
                assertTrue(contrastRatio(notif.accent, topBg) >= 4.5f)
            }
        }
    }

    @Test
    fun `quantum prism cards and NetGateCard support hierarchy disabled semantics and 48dp targets`() {
        var interactiveClicks = 0
        var disabledClicks = 0
        var bentoClicks = 0

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                Column {
                    QuantumPrismCard(
                        title = "Active Guard",
                        subtitle = "Packet inspection online",
                        metadata = "12 ms",
                        emphasized = true,
                        onClick = { interactiveClicks++ },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_card_interactive"),
                        actions = {
                            QuantumPrismButton(
                                onClick = { interactiveClicks++ },
                                variant = QuantumPrismButtonVariant.TERTIARY,
                                text = "Details",
                                modifier = androidx.compose.ui.Modifier.testTag("qp_card_action")
                            )
                        }
                    )
                    QuantumPrismCard(
                        title = "Suspended Guard",
                        subtitle = "Requires VPN profile",
                        enabled = false,
                        onClick = { disabledClicks++ },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_card_disabled")
                    )
                    NetGateCard(
                        title = "Adaptive Bridge Card",
                        subtitle = "Routes cleanly through Quantum Prism",
                        metadata = "TLS 1.3",
                        modifier = androidx.compose.ui.Modifier
                            .glassCard(showGlow = true)
                            .testTag("netgate_card_qp")
                    )
                    LiquidGlassAccentCard(
                        accent = QuantumPrismGlacialCyan,
                        emphasized = true,
                        modifier = androidx.compose.ui.Modifier.testTag("accent_card_qp")
                    ) {
                        Text("Accent Card Content")
                    }
                    LiquidGlassBentoTile(
                        label = "THROUGHPUT",
                        value = "1.4 Gbps",
                        emphasized = true,
                        onClick = { bentoClicks++ },
                        modifier = androidx.compose.ui.Modifier.testTag("bento_tile_qp")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qp_card_interactive")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        composeRule.onNodeWithText("Active Guard").assertIsDisplayed()
        composeRule.onNodeWithText("Packet inspection online").assertIsDisplayed()
        composeRule.onNodeWithText("12 ms").assertIsDisplayed()
        composeRule.onNodeWithTag("qp_card_action").assertHeightIsAtLeast(48.dp).performClick()

        composeRule.onNodeWithTag("qp_card_disabled")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()

        composeRule.onNodeWithTag("netgate_card_qp").assertIsDisplayed()
        composeRule.onNodeWithText("Adaptive Bridge Card").assertIsDisplayed()
        composeRule.onNodeWithTag("accent_card_qp").assertIsDisplayed()
        composeRule.onNodeWithTag("bento_tile_qp")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.waitForIdle()
        assertEquals(2, interactiveClicks)
        assertEquals(0, disabledClicks)
        assertEquals(1, bentoClicks)
    }

    @Test
    fun `quantum prism panels and theme isolation preserve aurora bubble and cyber slate`() {
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)
        var isDark by mutableStateOf(true)
        var scrimColor = Color.Unspecified
        var criticalAccent = Color.Unspecified
        var warningAccent = Color.Unspecified
        var infoAccent = Color.Unspecified
        var successAccent = Color.Unspecified

        composeRule.setContent {
            NetGateTheme(
                themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT,
                themeStyle = themeStyle,
                blurAnimationEnabled = false
            ) {
                scrimColor = frostedSheetScrimColor()
                criticalAccent = resolveSeverityColors(AppNotificationSeverity.CRITICAL, isDark).accent
                warningAccent = resolveSeverityColors(AppNotificationSeverity.WARNING, isDark).accent
                infoAccent = resolveSeverityColors(AppNotificationSeverity.INFO, isDark).accent
                successAccent = resolveSeverityColors(AppNotificationSeverity.SUCCESS, isDark).accent

                Column {
                    QuantumPrismPanel(
                        header = "TUNNEL ENGINE",
                        trailingHeaderBadge = "WIREGUARD",
                        modifier = androidx.compose.ui.Modifier.testTag("qp_panel")
                    ) {
                        Text("Zero-copy packet pipeline")
                        QuantumPrismPanelDivider()
                    }
                    NetGatePanel(
                        header = "ADAPTIVE PANEL",
                        modifier = androidx.compose.ui.Modifier.testTag("ng_panel")
                    ) {
                        Text("Isolated per theme")
                    }
                    SettingsGroupedCard(modifier = androidx.compose.ui.Modifier.testTag("grouped_panel")) {
                        SettingsGroupedRow(
                            title = "DNS Privacy",
                            trailingSummary = "DoH",
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_security),
                            onClick = {}
                        )
                        SettingsGroupedDivider()
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(QuantumPrismDeepIndigo.copy(alpha = 0.64f), scrimColor)
        assertEquals(QuantumPrismStatusErrorDark, criticalAccent)
        assertEquals(QuantumPrismStatusWarningDark, warningAccent)
        assertEquals(QuantumPrismStatusInfoDark, infoAccent)
        assertEquals(QuantumPrismStatusSuccessDark, successAccent)

        // Quantum Prism Light Mode
        isDark = false
        composeRule.waitForIdle()
        assertEquals(QuantumPrismStatusErrorLight, criticalAccent)
        assertEquals(QuantumPrismStatusWarningLight, warningAccent)
        assertEquals(QuantumPrismStatusInfoLight, infoAccent)
        assertEquals(QuantumPrismStatusSuccessLight, successAccent)

        // Switch to Aurora Bubble Dark — confirm Quantum Prism accents and scrim do NOT leak
        isDark = true
        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        composeRule.waitForIdle()
        assertNotEquals(QuantumPrismDeepIndigo.copy(alpha = 0.64f), scrimColor)
        assertEquals(BlockedRedBright, criticalAccent)
        assertEquals(WarningAmber, warningAccent)
        assertEquals(WifiAccent, infoAccent)
        assertEquals(EmeraldPrimary, successAccent)

        // Switch to Cyber Slate Dark — confirm non-Quantum-Prism themes keep standard visuals
        themeStyle = NetGateThemeStyle.CYBER_SLATE
        composeRule.waitForIdle()
        assertEquals(BlockedRedBright, criticalAccent)
        assertEquals(WifiAccent, infoAccent)
        composeRule.onNodeWithTag("ng_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("grouped_panel").assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `quantum prism dialogs and bottom sheet containers preserve dismissal actions and semantics`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dismissCd = context.getString(R.string.cd_dismiss_notification)
        var showQpDialog by mutableStateOf(true)
        var showFrostedDialog by mutableStateOf(false)
        var confirmedCount = 0
        var dismissedCount = 0
        var frostedConfirmed = false
        var sheetClosed = false

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
                Column {
                    QuantumPrismBottomSheetContainer(
                        title = "Packet Inspector",
                        subtitle = "Active TLS inspection session",
                        sheetState = sheetState,
                        onCloseClick = { sheetClosed = true },
                        modifier = androidx.compose.ui.Modifier.testTag("qp_sheet_container")
                    ) {
                        Text("Inspecting port 443")
                    }
                    if (showQpDialog) {
                        QuantumPrismDialog(
                            onDismissRequest = {
                                dismissedCount++
                                showQpDialog = false
                            },
                            title = "Reset Firewall Rules",
                            body = "Restore default blocking rules for all applications.",
                            confirmLabel = "Reset",
                            dismissLabel = "Cancel",
                            destructiveConfirm = true,
                            onConfirm = {
                                confirmedCount++
                                showQpDialog = false
                            }
                        )
                    }
                    if (showFrostedDialog) {
                        FrostedAlertDialog(
                            onDismissRequest = { showFrostedDialog = false },
                            title = { Text("Confirm Export") },
                            text = { Text("Export encrypted configuration snapshot.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    frostedConfirmed = true
                                    showFrostedDialog = false
                                }) {
                                    Text("Export")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showFrostedDialog = false }) {
                                    Text("Keep")
                                }
                            }
                        )
                    }
                }
            }
        }

        // Bottom sheet container & drag handle semantics + 48dp close action
        composeRule.onNodeWithTag("qp_sheet_container").assertIsDisplayed()
        composeRule.onNodeWithText("Packet Inspector").assertIsDisplayed()
        composeRule.onNodeWithTag("frosted_sheet_drag_handle")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertContentDescriptionEquals("Expand sheet to full height")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        composeRule.onNodeWithContentDescription(dismissCd)
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        // QuantumPrismDialog confirm & dismiss
        composeRule.onNodeWithText("Reset Firewall Rules").assertIsDisplayed()
        composeRule.onNodeWithText("Reset").performClick()
        composeRule.waitForIdle()
        assertTrue(sheetClosed)
        assertEquals(1, confirmedCount)
        composeRule.onNodeWithText("Reset Firewall Rules").assertDoesNotExist()

        // Re-open and test Cancel dismiss path, then test FrostedAlertDialog
        showQpDialog = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissedCount)

        showFrostedDialog = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Confirm Export").assertIsDisplayed()
        composeRule.onNodeWithText("Export").performClick()
        composeRule.waitForIdle()
        assertTrue(frostedConfirmed)
    }

    @Test
    fun `quantum prism notifications and glass toast support all four states 48dp targets and live region`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dismissCd = context.getString(R.string.cd_dismiss_notification)
        var dismissClicks = 0
        var actionClicks = 0

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                Column {
                    QuantumPrismNotificationBanner(
                        severity = QuantumPrismNotificationSeverity.SUCCESS,
                        title = "Rule Saved",
                        message = "HTTPS rule applied.",
                        actionLabel = "View",
                        onActionClick = { actionClicks++ },
                        onDismiss = { dismissClicks++ },
                        modifier = androidx.compose.ui.Modifier.testTag("notif_success")
                    )
                    QuantumPrismNotificationBanner(
                        severity = QuantumPrismNotificationSeverity.WARNING,
                        title = "DNS Fallback",
                        message = "Switched to backup resolver.",
                        modifier = androidx.compose.ui.Modifier.testTag("notif_warning")
                    )
                    QuantumPrismNotificationBanner(
                        severity = QuantumPrismNotificationSeverity.ERROR,
                        title = "Blocked Probe",
                        message = "Rejected suspicious handshake.",
                        modifier = androidx.compose.ui.Modifier.testTag("notif_error")
                    )
                    NetGateNotificationBanner(
                        severity = QuantumPrismNotificationSeverity.INFO,
                        title = "Mesh Synced",
                        message = "All policies synchronized.",
                        modifier = androidx.compose.ui.Modifier.testTag("notif_info")
                    )
                }
                GlassToastHost()
            }
        }

        val liveRegionMatcher = SemanticsMatcher.expectValue(
            SemanticsProperties.LiveRegion,
            LiveRegionMode.Polite
        )
        listOf("notif_success", "notif_warning", "notif_error", "notif_info").forEach { tag ->
            composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assert(liveRegionMatcher)
        }
        composeRule.onNodeWithText("Rule Saved").assertIsDisplayed()
        composeRule.onNodeWithText("DNS Fallback").assertIsDisplayed()
        composeRule.onNodeWithText("Blocked Probe").assertIsDisplayed()
        composeRule.onNodeWithText("Mesh Synced").assertIsDisplayed()

        composeRule.onNodeWithText("View")
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithContentDescription(dismissCd)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1, actionClicks)
        assertEquals(1, dismissClicks)

        // Trigger GlassToast with severity and verify live region, 48dp touch height, and tap dismissal
        composeRule.runOnUiThread {
            GlassToast.show("Firewall updated", GlassToastSeverity.ERROR)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("glass_toast_banner")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assert(liveRegionMatcher)
        composeRule.onNodeWithText("Firewall updated").assertIsDisplayed()
        composeRule.onNodeWithTag("glass_toast_banner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("glass_toast_banner").assertDoesNotExist()
    }

    @Test
    fun `battery efficiency and reduced motion govern accordion panels and drawers under quantum prism`() {
        var accordionExpanded by mutableStateOf(false)
        var drawerVisible by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                visualPerformancePriority = VisualPerformancePriority.BATTERY_EFFICIENCY,
                blurAnimationEnabled = true
            ) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    Column {
                        SettingsAccordionCard(
                            title = "Routing Engine",
                            summary = "Configure split-tunnel behavior",
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                            expanded = accordionExpanded,
                            onToggleExpand = { accordionExpanded = !accordionExpanded },
                            headerModifier = androidx.compose.ui.Modifier.testTag("bat_accordion_header")
                        ) {
                            Text(
                                text = "Accordion Body Content",
                                modifier = androidx.compose.ui.Modifier.testTag("bat_accordion_body")
                            )
                        }
                        SettingsInlineDrawer(visible = drawerVisible) {
                            Text(
                                text = "Inline Drawer Content",
                                modifier = androidx.compose.ui.Modifier.testTag("bat_drawer_body")
                            )
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("bat_accordion_body").assertDoesNotExist()
        composeRule.onNodeWithTag("bat_drawer_body").assertDoesNotExist()

        composeRule.onNodeWithTag("bat_accordion_header").performClick()
        drawerVisible = true
        composeRule.waitForIdle()

        assertTrue(accordionExpanded)
        composeRule.onNodeWithTag("bat_accordion_body").assertIsDisplayed()
        composeRule.onNodeWithTag("bat_drawer_body").assertIsDisplayed()
    }

    @Test
    fun `phase 5 destination ambient backdrop and firewall lock overlay integrate quantum prism across dark and light`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runCatching {
            androidx.work.WorkManager.initialize(
                app,
                androidx.work.Configuration.Builder().build()
            )
        }
        val firewallVm = FirewallViewModel(app)
        var currentDestination by mutableStateOf(AppDestination.FIREWALL)
        var isSettingsOpen by mutableStateOf(false)
        var isSniDpiSelected by mutableStateOf(false)
        var isDark by mutableStateOf(true)
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)
        var lockVisible by mutableStateOf(true)
        var observedSection: QuantumPrismSection? = null

        composeRule.setContent {
            NetGateTheme(
                themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT,
                themeStyle = themeStyle,
                blurAnimationEnabled = false
            ) {
                FrostedBackdrop(
                    isFirewallActive = true,
                    currentDestination = currentDestination,
                    isSettingsOpen = isSettingsOpen,
                    isSniDpiSelected = isSniDpiSelected
                ) {
                    observedSection = LocalQuantumPrismSection.current
                    Column {
                        Text(
                            text = "Backdrop Host ${observedSection.name}",
                            modifier = androidx.compose.ui.Modifier.testTag("phase5_backdrop_host")
                        )
                        AppLockOverlay(
                            isAppLocked = lockVisible,
                            context = app,
                            viewModel = firewallVm
                        )
                    }
                }
            }
        }

        // Firewall section -> FIREWALL + AppLockOverlay renders with SECURITY backdrop
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.FIREWALL, observedSection)
        composeRule.onNodeWithTag("qp_ambient_FIREWALL").assertExists().assertWidthIsAtLeast(100.dp).assertHeightIsAtLeast(100.dp)
        composeRule.onNodeWithTag("qp_ambient_SECURITY").assertExists().assertWidthIsAtLeast(100.dp).assertHeightIsAtLeast(100.dp)

        // Light mode Quantum Prism keeps AppLockOverlay & section wiring intact
        isDark = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_ambient_SECURITY").assertExists().assertWidthIsAtLeast(100.dp)

        // Switch destinations without AppLockOverlay and verify every section personality
        lockVisible = false
        isDark = true
        val expectedByDestination = listOf(
            AppDestination.FIREWALL to QuantumPrismSection.FIREWALL,
            AppDestination.VPN_GUARD to QuantumPrismSection.CONNECTIONS,
            AppDestination.DNS to QuantumPrismSection.CONNECTIONS,
            AppDestination.HOTSPOT to QuantumPrismSection.CONNECTIONS,
            AppDestination.WEBSITES to QuantumPrismSection.SECURITY,
            AppDestination.DATA_USAGE to QuantumPrismSection.STATISTICS,
            AppDestination.SYSTEM_PERFORMANCE to QuantumPrismSection.STATISTICS,
            AppDestination.TOOLS to QuantumPrismSection.STATISTICS
        )
        expectedByDestination.forEach { (dest, section) ->
            currentDestination = dest
            composeRule.waitForIdle()
            assertEquals(section, observedSection)
            composeRule.onNodeWithTag("qp_ambient_${section.name}").assertExists()
        }

        // SNI DPI overlay forces SECURITY even on Tools; Settings/SelfTest forces SETTINGS
        currentDestination = AppDestination.TOOLS
        isSniDpiSelected = true
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.SECURITY, observedSection)

        isSettingsOpen = true
        composeRule.waitForIdle()
        assertEquals(QuantumPrismSection.SETTINGS, observedSection)
        composeRule.onNodeWithTag("qp_ambient_SETTINGS").assertExists()

        // Theme isolation: switching back to AURORA_BUBBLE suppresses Quantum Prism ambient layers
        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_ambient_SETTINGS").assertDoesNotExist()
        composeRule.onNodeWithTag("phase5_backdrop_host").assertIsDisplayed()
    }

    @Test
    fun `phase 5 connections screens integrate dns lookup custom resolver inputs and hotspot bento cards`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dnsLookupVm = DnsLookupViewModel(app)
        var preferences by mutableStateOf(
            FirewallPreferencesState(
                selectedUpstreamDns = UpstreamDnsServer.CUSTOM_DNS,
                customDohUrl = "https://dns.example.com/dns-query",
                customUdpDnsIp = "9.9.9.9"
            )
        )
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)
        var isDark by mutableStateOf(true)
        var showDnsLookup by mutableStateOf(true)
        var showResolverCard by mutableStateOf(false)
        var showHotspot by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(
                themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT,
                themeStyle = themeStyle,
                blurAnimationEnabled = false
            ) {
                if (showDnsLookup) {
                    DnsLookupCard(
                        preferences = preferences,
                        viewModel = dnsLookupVm
                    )
                }
                if (showResolverCard) {
                    Column(modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                        DnsResolverComparisonCard(
                            preferences = preferences,
                            probeState = DnsProbeState(),
                            onSelectUpstreamDns = { selected ->
                                preferences = preferences.copy(selectedUpstreamDns = selected)
                            },
                            onSaveCustomDns = { doh, udp ->
                                preferences = preferences.copy(customDohUrl = doh, customUdpDnsIp = udp)
                            },
                            onTestCloudflareDoh = {}
                        )
                    }
                }
                if (showHotspot) {
                    HotspotAndWifiContent(
                        preferences = preferences,
                        hotspotState = HotspotProxyRuntimeState(),
                        connectionDetails = ConnectionDetails(activeNetworkType = ActiveNetworkType.WIFI),
                        idleStatus = WifiIdleStatus(),
                        nowMillis = 1_700_000_000_000L,
                        onToggleHotspotProxy = {},
                        onSelectHotspotPort = {},
                        onToggleApplyNetGateFilters = {},
                        onToggleClientBlocked = { _, _ -> },
                        onSetClientDataCap = { _, _ -> },
                        onSetClientLabel = { _, _ -> },
                        onResetClientStats = {},
                        onClearAllHotspotStats = {},
                        onRefreshHotspot = {},
                        onCopiedEndpoint = {},
                        onToggleGlobalWifiLock = {},
                        onScheduleWifiTimer = {},
                        onCancelWifiTimer = {},
                        onToggleAutoIdleLock = {},
                        onToggleAutoBlockOnWifi = {},
                        onSelectIdleMinutes = {},
                        onToggleOpenPanelNotify = {}
                    )
                }
            }
        }

        // 1. DnsLookupCard: input + 48dp clear button in Dark & Light Quantum Prism
        composeRule.onNodeWithTag("dns_lookup_card").assertIsDisplayed()
        composeRule.onNodeWithTag("dns_lookup_input").performTextInput("example.com")
        composeRule.onNodeWithContentDescription("Clear")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Clear").assertDoesNotExist()

        isDark = false
        composeRule.onNodeWithTag("dns_lookup_input").performTextInput("quad9.net")
        composeRule.onNodeWithContentDescription("Clear").assertIsDisplayed()

        // 2. DnsResolverComparisonCard: expand providers & verify custom DoH & UDP NetGateTextFields
        isDark = true
        showDnsLookup = false
        showResolverCard = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_upstream_providers").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_doh_url_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("custom_udp_ip_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Custom DoH Endpoint URL").assertIsDisplayed()
        composeRule.onNodeWithText("Fallback UDP DNS IP").assertIsDisplayed()

        // 3. HotspotAndWifiContent Bento cards render in Quantum Prism & Aurora Bubble
        showResolverCard = false
        showHotspot = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hotspot_wifi_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("wifi_timer_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wifi_network_automation_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wifi_idle_card").performScrollTo().assertIsDisplayed()

        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_timer_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `phase 5 security and tools screens enforce 48dp actions and quantum prism surface polarity`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val wolVm = WakeOnLanViewModel(app)
        wolVm.onNameChanged("Studio Workstation")
        wolVm.onMacChanged("aa:bb:cc:dd:ee:ff")
        assertTrue(wolVm.saveDraft())
        val savedDevice = wolVm.state.value.devices.first()
        val savedId = savedDevice.id

        val lanVm = LanScannerViewModel(app)
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)
        var isDark by mutableStateOf(true)
        var domainInput by mutableStateOf("tracker.example")
        var showAuditSheet by mutableStateOf(false)
        var pillColorDark = Color.Unspecified
        var pillColorLight = Color.Unspecified
        var pillColorAurora = Color.Unspecified

        composeRule.setContent {
            NetGateTheme(
                themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT,
                themeStyle = themeStyle,
                blurAnimationEnabled = false
            ) {
                val c = toolsPillSurfaceColor()
                if (themeStyle == NetGateThemeStyle.QUANTUM_PRISM && isDark) pillColorDark = c
                if (themeStyle == NetGateThemeStyle.QUANTUM_PRISM && !isDark) pillColorLight = c
                if (themeStyle == NetGateThemeStyle.AURORA_BUBBLE) pillColorAurora = c

                Column(modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                    ManualDomainEntryCard(
                        domainInput = domainInput,
                        selectedSection = WebsiteTabSection.BLOCKLIST,
                        onDomainInputChange = { domainInput = it },
                        onAddRule = {},
                        onQuickAddDomain = { _, _ -> }
                    )
                    WakeOnLanCard(viewModel = wolVm)
                    LanScannerCard(viewModel = lanVm)
                    if (showAuditSheet) {
                        SecurityAuditSheet(onDismiss = { showAuditSheet = false })
                    }
                }
            }
        }

        // Security ManualDomainEntryCard & Tools WakeOnLan 48dp targets
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add Website Manually").assertIsDisplayed()
        composeRule.onNodeWithTag("wake_on_lan_card").assertIsDisplayed()
        composeRule.onNodeWithTag("wol_edit_$savedId")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("wol_delete_$savedId")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        // Light mode Quantum Prism polarity check
        isDark = false
        composeRule.waitForIdle()
        assertNotEquals(pillColorDark, pillColorLight)

        // SecurityAuditSheet capsule search & 48dp clear button
        showAuditSheet = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("security_audit_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("security_audit_search_input").performTextInput("biometric")
        composeRule.onNodeWithContentDescription("Clear search")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Clear search").assertDoesNotExist()
        showAuditSheet = false

        // Non-Quantum-Prism regression: Aurora Bubble keeps non-Quantum-Prism pill surface color
        isDark = true
        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        composeRule.waitForIdle()
        assertNotEquals(pillColorDark, pillColorAurora)
        composeRule.onNodeWithTag("wake_on_lan_card").assertIsDisplayed()

        // Clean up persisted device from SharedPreferences
        wolVm.deleteDevice(savedDevice)
    }

    @Test
    fun `phase 5 notification center mounts quantum prism backdrop only for quantum prism`() {
        val sampleNotification = AppNotification(
            id = "n1",
            title = "VPN Guard Active",
            description = "Encrypted tunnel connected cleanly.",
            severity = AppNotificationSeverity.SUCCESS,
            category = AppNotificationCategory.VPN,
            createdAt = 1_700_000_000_000L,
            actionType = AppNotificationActionType.OPEN_VPN,
            isRead = false
        )
        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = themeStyle,
                blurAnimationEnabled = false
            ) {
                NotificationCenterPage(
                    notifications = listOf(sampleNotification),
                    unreadCount = 1,
                    onMarkRead = {},
                    onMarkAllRead = {},
                    onClearRead = {},
                    onDeleteNotification = {},
                    onNavigateAction = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_ambient_SECURITY", useUnmergedTree = true)
            .assertExists()
            .assertWidthIsAtLeast(100.dp)
            .assertHeightIsAtLeast(100.dp)
        composeRule.onNodeWithText("VPN Guard Active").assertIsDisplayed()

        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_ambient_SECURITY", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("VPN Guard Active").assertIsDisplayed()
    }

    @Test
    fun `phase 5 settings theme preview strip does not highlight liquid under quantum prism and profile dialog saves`() {
        var savedProfileName = ""
        var showDialog by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                Column {
                    SettingsThemePreviewStrip(
                        currentThemeMode = ThemeMode.DARK,
                        currentThemeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                        onSelectLiquid = {},
                        onSelectAurora = {},
                        onSelectObsidian = {},
                        onSelectLight = {}
                    )
                    if (showDialog) {
                        SettingsProfileEditorDialog(
                            profile = SettingsLocalProfile(displayName = "Operator", avatarIndex = 0),
                            onDismiss = { showDialog = false },
                            onSave = {
                                savedProfileName = it.displayName
                                showDialog = false
                            }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_theme_preview_liquid").assertIsNotSelected()
        composeRule.onNodeWithTag("settings_theme_preview_aurora").assertIsNotSelected()
        composeRule.onNodeWithTag("settings_theme_preview_obsidian").assertIsNotSelected()
        composeRule.onNodeWithTag("settings_theme_preview_light").assertIsNotSelected()

        showDialog = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_profile_name_input").performTextReplacement("Operator 01")
        composeRule.onNodeWithTag("settings_profile_save_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Operator 01", savedProfileName)
    }

    @Test
    fun `phase 5 import rules dialog and self test sheet align with quantum prism controls`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val selfTestVm = SelfTestViewModel(app)
        var importedText = ""
        var showSelfTest by mutableStateOf(false)

        composeRule.setContent {
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                blurAnimationEnabled = false
            ) {
                if (!showSelfTest) {
                    ImportRulesDialog(
                        onDismiss = {},
                        onImport = { raw, _ -> importedText = raw }
                    )
                } else {
                    SelfTestSheet(
                        viewModel = selfTestVm,
                        speedTestInProgress = false,
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_target_whitelist").performClick()
        composeRule.onNodeWithTag("import_rules_text_input").performTextInput("0.0.0.0 telemetry.example")
        composeRule.onNodeWithTag("import_rules_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals("0.0.0.0 telemetry.example", importedText)

        showSelfTest = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("self_test_include_active")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertIsOff()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("self_test_include_active").assertIsOn()
    }

    @Test
    fun `phase 6 floating nav bar and segmented tabs preserve selection and isolate aurora bubble`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        var themeStyle by mutableStateOf(NetGateThemeStyle.QUANTUM_PRISM)
        var themeMode by mutableStateOf(ThemeMode.DARK)
        var destination by mutableStateOf(AppDestination.FIREWALL)
        var selectedSegment by mutableStateOf(0)
        var priority by mutableStateOf(VisualPerformancePriority.BALANCED)
        var reducedMotion by mutableStateOf(false)

        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = themeStyle,
                dynamicColor = false,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(
                    LocalBottomNavConfig provides navConfig,
                    LocalEffectivePerformancePriority provides priority,
                    LocalReducedMotion provides reducedMotion
                ) {
                    Column {
                        GlassTabs(
                            items = listOf(
                                GlassTabItem(
                                    activeIcon = ImageVector.vectorResource(IconsaxR.drawable.twotone_setting_2),
                                    label = "Rules",
                                    testTag = "qp_seg_rules"
                                ),
                                GlassTabItem(
                                    activeIcon = ImageVector.vectorResource(IconsaxR.drawable.twotone_setting_2),
                                    label = "Metrics",
                                    testTag = "qp_seg_metrics"
                                )
                            ),
                            selectedIndex = selectedSegment,
                            onSelect = { selectedSegment = it },
                            variant = GlassTabVariant.TOP_SEGMENTED
                        )
                        FloatingFrostedNavBar(
                            currentDestination = destination,
                            isConnectionInfoOpen = false,
                            onSelectFirewall = { destination = AppDestination.FIREWALL },
                            onSelectWebsites = { destination = AppDestination.WEBSITES },
                            onSelectDnsProtection = { destination = AppDestination.DNS },
                            onSelectVpnGuard = { destination = AppDestination.VPN_GUARD },
                            onSelectTools = { destination = AppDestination.TOOLS }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_frosted_nav_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_firewall").assertIsSelected()
        composeRule.onNodeWithTag("qp_seg_rules").assertIsSelected()

        composeRule.onNodeWithTag("qp_seg_metrics").performClick()
        composeRule.onNodeWithTag("floating_nav_dns").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, selectedSegment)
        assertEquals(AppDestination.DNS, destination)
        composeRule.onNodeWithTag("qp_seg_metrics").assertIsSelected()
        composeRule.onNodeWithTag("floating_nav_dns").assertIsSelected()

        // Light mode + BATTERY_EFFICIENCY + reduced motion remain interactive and readable
        themeMode = ThemeMode.LIGHT
        priority = VisualPerformancePriority.BATTERY_EFFICIENCY
        reducedMotion = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_nav_vpn_guard").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppDestination.VPN_GUARD, destination)
        composeRule.onNodeWithTag("floating_nav_vpn_guard").assertIsSelected()

        // Aurora Bubble isolation check
        themeStyle = NetGateThemeStyle.AURORA_BUBBLE
        themeMode = ThemeMode.DARK
        priority = VisualPerformancePriority.BALANCED
        reducedMotion = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_frosted_nav_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_firewall").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppDestination.FIREWALL, destination)
    }

    @Test
    fun `phase 6 all horizontal nav styles and vertical rail render cleanly under quantum prism`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        var selected by mutableStateOf(AppDestination.FIREWALL)
        var themeMode by mutableStateOf(ThemeMode.DARK)
        var showVerticalRail by mutableStateOf(false)
        var autoHideVisible by mutableStateOf(false)

        try {
            composeRule.setContent {
                val navConfig by BottomNavConfigManager.configFlow.collectAsState()
                NetGateTheme(
                    themeMode = themeMode,
                    themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                    dynamicColor = false,
                    blurAnimationEnabled = false
                ) {
                    CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                        if (!showVerticalRail) {
                            FloatingFrostedNavBar(
                                currentDestination = selected,
                                isConnectionInfoOpen = false,
                                onSelectFirewall = { selected = AppDestination.FIREWALL },
                                onSelectWebsites = { selected = AppDestination.WEBSITES },
                                onSelectDnsProtection = { selected = AppDestination.DNS },
                                onSelectVpnGuard = { selected = AppDestination.VPN_GUARD },
                                onSelectTools = { selected = AppDestination.TOOLS }
                            )
                        } else {
                            FloatingVerticalGlassRailBar(
                                currentDestination = selected,
                                isConnectionInfoOpen = false,
                                onSelectFirewall = { selected = AppDestination.FIREWALL },
                                onSelectWebsites = { selected = AppDestination.WEBSITES },
                                onSelectDnsProtection = { selected = AppDestination.DNS },
                                onSelectVpnGuard = { selected = AppDestination.VPN_GUARD },
                                onSelectTools = { selected = AppDestination.TOOLS },
                                isAutoHideMode = true,
                                autoHideVisible = autoHideVisible,
                                onRevealAutoHide = { autoHideVisible = true },
                                onHideAutoHide = { autoHideVisible = false }
                            )
                        }
                    }
                }
            }

            listOf(
                BottomNavStyle.FLOATING_PILL,
                BottomNavStyle.EDGE_DOCK,
                BottomNavStyle.EXPANDING_GLOW,
                BottomNavStyle.SPLIT_ACTION
            ).forEach { style ->
                composeRule.runOnIdle { BottomNavConfigManager.setNavStyle(context, style) }
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("nav_tab_firewall").assertIsDisplayed()
                if (style == BottomNavStyle.SPLIT_ACTION) {
                    composeRule.onNodeWithTag("split_action_orb_container").assertIsDisplayed()
                }
            }

            // Light mode check on EDGE_DOCK
            themeMode = ThemeMode.LIGHT
            composeRule.runOnIdle { BottomNavConfigManager.setNavStyle(context, BottomNavStyle.EDGE_DOCK) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_tab_firewall").assertIsDisplayed()

            // Vertical rail collapsed handle -> reveal
            themeMode = ThemeMode.DARK
            showVerticalRail = true
            composeRule.runOnIdle { BottomNavConfigManager.setNavStyle(context, BottomNavStyle.VERTICAL_RAIL) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("vertical_rail_glow_handle")
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
                .performClick()
            composeRule.waitForIdle()
            assertTrue(autoHideVisible)
        } finally {
            BottomNavConfigManager.resetToDefaults(context)
        }
    }

    @Test
    fun `phase 6 ambient backdrop supports all sections static mode and smooth section transitions`() {
        var section by mutableStateOf(QuantumPrismSection.NEUTRAL)
        var darkTheme by mutableStateOf(true)
        var intensityOverride by mutableStateOf<QuantumPrismIntensity?>(null)
        var priority by mutableStateOf(VisualPerformancePriority.BALANCED)

        composeRule.setContent {
            NetGateTheme(
                themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
                themeStyle = NetGateThemeStyle.QUANTUM_PRISM,
                dynamicColor = false,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalEffectivePerformancePriority provides priority) {
                    QuantumPrismAmbientBackdrop(
                        darkTheme = darkTheme,
                        section = section,
                        intensityOverride = intensityOverride
                    ) {
                        Text("Section ${section.name}")
                    }
                }
            }
        }

        QuantumPrismSection.entries.forEach { target ->
            section = target
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("qp_ambient_${target.name}", useUnmergedTree = true)
                .assertExists()
                .assertWidthIsAtLeast(100.dp)
                .assertHeightIsAtLeast(100.dp)
            composeRule.onNodeWithText("Section ${target.name}").assertIsDisplayed()
        }

        // Static / BATTERY_EFFICIENCY light mode verification across STATISTICS & SETTINGS
        darkTheme = false
        priority = VisualPerformancePriority.BATTERY_EFFICIENCY
        intensityOverride = QuantumPrismIntensity.STATIC
        section = QuantumPrismSection.STATISTICS
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_ambient_STATISTICS", useUnmergedTree = true).assertExists()

        section = QuantumPrismSection.SETTINGS
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qp_ambient_SETTINGS", useUnmergedTree = true).assertExists()
    }
}
