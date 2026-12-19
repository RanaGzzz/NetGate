package com.aistudio.netgate

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.ui.components.BottomNavConfigManager
import com.aistudio.netgate.ui.components.BottomNavTabId
import com.aistudio.netgate.ui.components.FloatingFrostedNavBar
import com.aistudio.netgate.ui.components.IconsaxTwoTone
import com.aistudio.netgate.ui.components.LocalBottomNavConfig
import com.aistudio.netgate.ui.components.twoToneNavSecondaryColor
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class IconsaxBottomNavTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `every bottom nav destination resolves to a distinct authentic two tone icon`() {
        val icons = mutableMapOf<BottomNavTabId, ImageVector>()

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                BottomNavTabId.entries.forEach { tab ->
                    icons[tab] = IconsaxTwoTone.bottomNavIcon(tab)
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(BottomNavTabId.entries.toSet(), icons.keys)
        val signatures = mutableSetOf<String>()
        icons.forEach { (tab, icon) ->
            val paths = icon.root.flatMap { node ->
                when (node) {
                    is VectorPath -> listOf(node)
                    is androidx.compose.ui.graphics.vector.VectorGroup -> node.flatMap { child ->
                        if (child is VectorPath) listOf(child) else emptyList()
                    }
                }
            }
            assertTrue("$tab must have primary layers", paths.any { it.strokeAlpha >= 0.99f || it.fillAlpha >= 0.99f })
            assertTrue("$tab must have secondary layers", paths.any { it.strokeAlpha in 0.01f..0.98f || it.fillAlpha in 0.01f..0.98f })
            @Suppress("UNCHECKED_CAST")
            val rawPaths = paths as List<Any?>
            val signature = rawPaths.map { path ->
                val vector = path as VectorPath
                vector.pathData.joinToString(separator = ";") { it.toString() } +
                    ":${vector.strokeAlpha}:${vector.fillAlpha}"
            }.joinToString(separator = "|")
            assertTrue("$tab icon must be distinct", signatures.add(signature))
        }
    }

    @Test
    fun `two tone secondary layer follows the active theme colors`() {
        val dark = Color(0xFF0B1220)
        val light = Color(0xFFF8FAFC)
        val secondaryA = Color(0xFF0EA5E9)
        val secondaryB = Color(0xFF8B5CF6)
        val activeContent = Color(0xFFFFFFFF)
        val inactiveContent = Color(0xFF94A3B8)

        val onSurface = Color(0xFFF8FAFC)
        val selectedA = twoToneNavSecondaryColor(secondaryA, onSurface, inactiveContent, true)
        val selectedB = twoToneNavSecondaryColor(secondaryB, onSurface, inactiveContent, true)
        val unselected = twoToneNavSecondaryColor(secondaryA, onSurface, inactiveContent, false)

        assertNotEquals(selectedA, selectedB)
        assertNotEquals(selectedA, unselected)
        assertEquals(inactiveContent.copy(alpha = 0.48f), unselected)
        assertNotEquals(dark, selectedA)
        assertNotEquals(light, selectedA)
    }

    @Test
    fun `bottom navigation keeps all destinations available across themes and reduced motion`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        BottomNavConfigManager.init(context)
        BottomNavConfigManager.resetToDefaults(context)

        var themeStyle by mutableStateOf(NetGateThemeStyle.NETGATE_DEFAULT)
        var themeMode by mutableStateOf(ThemeMode.DARK)
        var dynamicColor by mutableStateOf(false)
        var selected by mutableStateOf(AppDestination.FIREWALL)

        composeRule.setContent {
            val navConfig by BottomNavConfigManager.configFlow.collectAsState()
            NetGateTheme(
                themeMode = themeMode,
                themeStyle = themeStyle,
                dynamicColor = dynamicColor,
                blurAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalBottomNavConfig provides navConfig) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        FloatingFrostedNavBar(
                            currentDestination = selected,
                            isConnectionInfoOpen = false,
                            onSelectFirewall = { selected = AppDestination.FIREWALL },
                            onSelectWebsites = { selected = AppDestination.WEBSITES },
                            onSelectDataUsage = { selected = AppDestination.DATA_USAGE },
                            onSelectDnsProtection = { selected = AppDestination.DNS },
                            onSelectHotspot = { selected = AppDestination.HOTSPOT },
                            onSelectVpnGuard = { selected = AppDestination.VPN_GUARD },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_firewall").assertIsDisplayed().assertIsSelected()

        composeRule.onNodeWithTag("nav_tab_websites").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_websites").assertIsSelected()

        // Light theme with Dynamic Color off.
        themeMode = ThemeMode.LIGHT
        dynamicColor = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_websites").assertIsDisplayed().assertIsSelected()

        // Dark theme with Dynamic Color on (SDK 35).
        themeMode = ThemeMode.DARK
        dynamicColor = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_websites").assertIsDisplayed().assertIsSelected()

        // Every destination remains reachable through the scrolling bar.
        listOf(
            "nav_tab_firewall",
            "floating_nav_vpn_guard",
            "floating_nav_dns",
            "floating_nav_hotspot",
            "nav_tab_data_usage",
            "nav_tab_wifi",
            "nav_tab_speed_test",
            "nav_tab_system_performance",
            "nav_tab_tools"
        ).forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
    }
}
