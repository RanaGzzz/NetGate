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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.ui.components.AppearanceSettingsAccordionBody
import com.aistudio.netgate.ui.components.BottomNavConfigManager
import com.aistudio.netgate.ui.components.BottomNavStyle
import com.aistudio.netgate.ui.components.FloatingFrostedNavBar
import com.aistudio.netgate.ui.components.FloatingVerticalGlassRailBar
import com.aistudio.netgate.ui.components.LocalBottomNavConfig
import com.aistudio.netgate.ui.components.VerticalRailSide
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class NavBarStylesAndVerticalRailTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `BottomNavConfigManager persists and resets navStyle and vertical rail preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        val initial = BottomNavConfigManager.configFlow.value
        assertEquals(BottomNavStyle.FLOATING_PILL, initial.navStyle)
        assertEquals(VerticalRailSide.LEFT, initial.railSide)
        assertTrue(initial.railShowLabels)
        assertFalse(initial.railCollapsed)
        assertTrue(initial.railAutoHide)

        BottomNavConfigManager.setNavStyle(context, BottomNavStyle.VERTICAL_RAIL)
        BottomNavConfigManager.setRailSide(context, VerticalRailSide.RIGHT)
        BottomNavConfigManager.setRailShowLabels(context, false)
        BottomNavConfigManager.setRailCollapsed(context, true)
        BottomNavConfigManager.setRailAutoHide(context, false)

        BottomNavConfigManager.reinitForTesting(context)
        val persisted = BottomNavConfigManager.configFlow.value
        assertEquals(BottomNavStyle.VERTICAL_RAIL, persisted.navStyle)
        assertEquals(VerticalRailSide.RIGHT, persisted.railSide)
        assertFalse(persisted.railShowLabels)
        assertTrue(persisted.railCollapsed)
        assertFalse(persisted.railAutoHide)

        BottomNavConfigManager.resetToDefaults(context)
        val reset = BottomNavConfigManager.configFlow.value
        assertEquals(BottomNavStyle.FLOATING_PILL, reset.navStyle)
        assertEquals(VerticalRailSide.LEFT, reset.railSide)
        assertTrue(reset.railShowLabels)
        assertFalse(reset.railCollapsed)
        assertTrue(reset.railAutoHide)
    }

    @Test
    fun `all four horizontal nav styles render and switch destinations cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        var selected by mutableStateOf(AppDestination.FIREWALL)

        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.AURORA_BUBBLE,
                dynamicColor = false,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        FloatingFrostedNavBar(
                            currentDestination = selected,
                            isConnectionInfoOpen = false,
                            onSelectFirewall = { selected = AppDestination.FIREWALL },
                            onSelectWebsites = { selected = AppDestination.WEBSITES },
                            onSelectDnsProtection = { selected = AppDestination.DNS },
                            onSelectVpnGuard = { selected = AppDestination.VPN_GUARD },
                            onSelectTools = { selected = AppDestination.TOOLS },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }

        val horizontalStyles = listOf(
            BottomNavStyle.FLOATING_PILL,
            BottomNavStyle.EDGE_DOCK,
            BottomNavStyle.EXPANDING_GLOW,
            BottomNavStyle.SPLIT_ACTION
        )

        horizontalStyles.forEach { style ->
            selected = AppDestination.FIREWALL
            BottomNavConfigManager.setNavStyle(context, style)
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("floating_frosted_nav_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("nav_tab_firewall").assertIsSelected()

            if (style == BottomNavStyle.SPLIT_ACTION) {
                composeRule.onNodeWithTag("split_action_orb_container").assertIsDisplayed()
                composeRule.onNodeWithTag("floating_nav_vpn_guard").assertIsDisplayed().performClick()
            } else {
                composeRule.onNodeWithTag("floating_nav_vpn_guard").performScrollTo().performClick()
            }
            composeRule.waitForIdle()
            assertEquals("VPN selection failed in $style", AppDestination.VPN_GUARD, selected)
            composeRule.onNodeWithTag("floating_nav_vpn_guard").assertIsSelected()

            composeRule.onNodeWithTag("nav_tab_websites").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("Websites selection failed in $style", AppDestination.WEBSITES, selected)

            composeRule.onNodeWithTag("nav_tab_tools").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("Tools selection failed in $style", AppDestination.TOOLS, selected)
        }

        BottomNavConfigManager.resetToDefaults(context)
    }

    @Test
    fun `FloatingVerticalGlassRailBar supports collapse expand labels and destination switching`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)
        BottomNavConfigManager.setNavStyle(context, BottomNavStyle.VERTICAL_RAIL)

        var selected by mutableStateOf(AppDestination.FIREWALL)

        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.AURORA_BUBBLE,
                dynamicColor = false,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                    FloatingVerticalGlassRailBar(
                        currentDestination = selected,
                        isConnectionInfoOpen = false,
                        onSelectFirewall = { selected = AppDestination.FIREWALL },
                        onSelectWebsites = { selected = AppDestination.WEBSITES },
                        onSelectDnsProtection = { selected = AppDestination.DNS },
                        onSelectVpnGuard = { selected = AppDestination.VPN_GUARD },
                        onSelectTools = { selected = AppDestination.TOOLS }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_vertical_nav_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_firewall").assertIsSelected()

        composeRule.onNodeWithTag("nav_tab_tools").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppDestination.TOOLS, selected)
        composeRule.onNodeWithTag("nav_tab_tools").assertIsSelected()

        // Collapse rail via rail toggle button
        composeRule.onNodeWithTag("vertical_rail_collapse_button").performClick()
        composeRule.waitForIdle()
        assertTrue(BottomNavConfigManager.configFlow.value.railCollapsed)
        composeRule.onNodeWithTag("floating_vertical_nav_rail_collapsed").assertIsDisplayed()

        // Expand back
        composeRule.onNodeWithTag("vertical_rail_expand_button").performClick()
        composeRule.waitForIdle()
        assertFalse(BottomNavConfigManager.configFlow.value.railCollapsed)
        composeRule.onNodeWithTag("floating_vertical_nav_rail").assertIsDisplayed()

        BottomNavConfigManager.resetToDefaults(context)
    }

    @Test
    fun `FloatingVerticalGlassRailBar auto-hide tucks into glowing edge handle and reveals on tap`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)
        BottomNavConfigManager.setNavStyle(context, BottomNavStyle.VERTICAL_RAIL)

        var selected by mutableStateOf(AppDestination.FIREWALL)
        var autoHideVisible by mutableStateOf(true)

        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            NetGateTheme(
                themeMode = ThemeMode.DARK,
                themeStyle = NetGateThemeStyle.AURORA_BUBBLE,
                dynamicColor = false,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                    FloatingVerticalGlassRailBar(
                        currentDestination = selected,
                        isConnectionInfoOpen = false,
                        onSelectFirewall = { selected = AppDestination.FIREWALL },
                        onSelectWebsites = { selected = AppDestination.WEBSITES },
                        onSelectDnsProtection = { selected = AppDestination.DNS },
                        onSelectVpnGuard = { selected = AppDestination.VPN_GUARD },
                        isAutoHideMode = true,
                        autoHideVisible = autoHideVisible,
                        onRevealAutoHide = { autoHideVisible = true },
                        onHideAutoHide = { autoHideVisible = false }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_vertical_nav_rail").assertIsDisplayed()

        // Tuck away via rail hide chevron -> displays glowing edge handle
        composeRule.onNodeWithTag("vertical_rail_collapse_button").performClick()
        composeRule.waitForIdle()
        assertFalse(autoHideVisible)
        composeRule.onNodeWithTag("vertical_rail_glow_handle").assertIsDisplayed()

        // Tap glowing edge handle -> reveals rail cleanly
        composeRule.onNodeWithTag("vertical_rail_glow_handle").performClick()
        composeRule.waitForIdle()
        assertTrue(autoHideVisible)
        composeRule.onNodeWithTag("floating_vertical_nav_rail").assertIsDisplayed()

        BottomNavConfigManager.resetToDefaults(context)
    }

    @Test
    fun `rememberBottomNavClearancePadding adapts to Floating Pill Edge Dock and Vertical Rail`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        var clearance = 0.dp
        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                clearance = rememberBottomNavClearancePadding()
            }
        }

        BottomNavConfigManager.setNavStyle(context, BottomNavStyle.FLOATING_PILL)
        composeRule.waitForIdle()
        val pillClearance = clearance

        BottomNavConfigManager.setNavStyle(context, BottomNavStyle.EDGE_DOCK)
        composeRule.waitForIdle()
        val dockClearance = clearance

        BottomNavConfigManager.setNavStyle(context, BottomNavStyle.VERTICAL_RAIL)
        composeRule.waitForIdle()
        val railClearance = clearance

        assertTrue("Dock clearance ($dockClearance) should be smaller than floating pill ($pillClearance)", dockClearance < pillClearance)
        assertTrue("Vertical rail clearance ($railClearance) should be smaller than dock ($dockClearance)", railClearance < dockClearance)

        BottomNavConfigManager.resetToDefaults(context)
    }

    @Test
    fun `AppearanceSettingsAccordionBody exposes Navigation Style picker and Vertical Rail controls`() {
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

        BottomNavStyle.entries.forEach { style ->
            composeRule.onNodeWithTag("nav_style_${style.name.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        composeRule.onNodeWithTag("nav_style_expanding_glow").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(BottomNavStyle.EXPANDING_GLOW, BottomNavConfigManager.configFlow.value.navStyle)
        composeRule.onNodeWithTag("nav_style_active_label")
            .performScrollTo()
            .assertTextEquals(BottomNavStyle.EXPANDING_GLOW.title)

        composeRule.onNodeWithTag("nav_style_vertical_rail").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(BottomNavStyle.VERTICAL_RAIL, BottomNavConfigManager.configFlow.value.navStyle)

        composeRule.onNodeWithTag("nav_vertical_rail_options").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nav_rail_side_right").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(VerticalRailSide.RIGHT, BottomNavConfigManager.configFlow.value.railSide)

        composeRule.onNodeWithTag("nav_rail_show_labels_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(BottomNavConfigManager.configFlow.value.railShowLabels)

        // Disable Auto-Hide -> reveals manual Collapse Side Rail switch
        composeRule.onNodeWithTag("nav_rail_auto_hide_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(BottomNavConfigManager.configFlow.value.railAutoHide)

        composeRule.onNodeWithTag("nav_rail_collapsed_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(BottomNavConfigManager.configFlow.value.railCollapsed)

        composeRule.onNodeWithTag("nav_reset_defaults_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(BottomNavStyle.FLOATING_PILL, BottomNavConfigManager.configFlow.value.navStyle)
        assertEquals(VerticalRailSide.LEFT, BottomNavConfigManager.configFlow.value.railSide)
        assertTrue(BottomNavConfigManager.configFlow.value.railShowLabels)
        assertFalse(BottomNavConfigManager.configFlow.value.railCollapsed)
        assertTrue(BottomNavConfigManager.configFlow.value.railAutoHide)
    }
}
