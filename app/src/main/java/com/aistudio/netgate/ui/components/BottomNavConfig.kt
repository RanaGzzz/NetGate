package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BottomNavTabId(
    val title: String,
    val testTag: String
) {
    FIREWALL("Firewall", "nav_tab_firewall"),
    AD_BLOCKER("Ad Block", "nav_tab_websites"),
    SNI_DPI("DPI Bypass", "nav_tab_sni_dpi"),
    VPN("VPN", "floating_nav_vpn_guard"),
    DNS("DNS", "floating_nav_dns"),
    HOTSPOT("Hotspot", "floating_nav_hotspot"),
    USAGE("Usage", "nav_tab_data_usage"),
    WIFI("Wi-Fi", "nav_tab_wifi"),
    SPEED_TEST("Speed Test", "nav_tab_speed_test"),
    SYSTEM_PERF("System & Performance", "nav_tab_system_performance"),
    TOOLS("Tools", "nav_tab_tools");

    @Composable
    fun resolveIcon(): ImageVector {
        if (LocalRawThemeStyle.current.isAuroraBubble) {
            return IconsaxTwoTone.bottomNavIcon(this)
        }
        return when (this) {
            FIREWALL -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield)
            AD_BLOCKER -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
            SNI_DPI -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash)
            VPN -> ImageVector.vectorResource(id = R.drawable.ic_vpn_tunnel_shield)
            DNS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
            HOTSPOT -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square)
            USAGE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            WIFI -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
            SPEED_TEST -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer)
            SYSTEM_PERF -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor)
            TOOLS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting)
        }
    }
}

/**
 * Default bar order. Tools sits inside the first [DEFAULT_NAV_VISIBLE_COUNT] tabs so it is reachable
 * without swiping the bar, rather than being appended after every existing tab.
 */
val DEFAULT_TAB_ORDER: List<BottomNavTabId> = listOf(
    BottomNavTabId.FIREWALL,
    BottomNavTabId.AD_BLOCKER,
    BottomNavTabId.SNI_DPI,
    BottomNavTabId.VPN,
    BottomNavTabId.TOOLS,
    BottomNavTabId.DNS,
    BottomNavTabId.HOTSPOT,
    BottomNavTabId.USAGE,
    BottomNavTabId.WIFI,
    BottomNavTabId.SPEED_TEST,
    BottomNavTabId.SYSTEM_PERF
)

enum class BottomNavHeightOption(val label: String, val heightDp: Dp) {
    COMPACT("Compact (48dp)", 48.dp),
    STANDARD("Standard (54dp)", 54.dp),
    SPACIOUS("Spacious (62dp)", 62.dp)
}

enum class BottomNavWidthOption(val label: String, val maxDp: Dp) {
    COMPACT("Compact (480dp)", 480.dp),
    STANDARD("Standard (580dp)", 580.dp),
    EXPANDED("Full (680dp)", 680.dp)
}

enum class BottomNavIconScale(
    val label: String,
    val iconSize: Dp,
    val fontSize: TextUnit,
    val minTabWidth: Dp
) {
    SMALL("Small", 18.dp, 8.5.sp, 44.dp),
    STANDARD("Standard", 20.dp, 9.5.sp, 48.dp),
    LARGE("Large", 22.dp, 10.5.sp, 54.dp)
}

enum class BottomNavStyle(
    val title: String,
    val subtitle: String
) {
    FLOATING_PILL("Floating Pill", "Frosted capsule with glow"),
    EDGE_DOCK("Edge Dock", "Full-width bottom glass dock"),
    EXPANDING_GLOW("Expanding Glow", "Active tab expands with label"),
    SPLIT_ACTION("Split Action", "Nav pill + detached VPN orb"),
    VERTICAL_RAIL("Vertical Rail", "Floating side glass rail (L / R)")
}

enum class VerticalRailSide(val label: String) {
    LEFT("Left"),
    RIGHT("Right")
}

/** Default number of tabs fully visible at once; remaining tabs are reached by swiping the bar. */
const val DEFAULT_NAV_VISIBLE_COUNT = 5

/** How many times the one-time "swipe me" nudge animation may play before it stops for good. */
const val MAX_NAV_SWIPE_NUDGES = 3

data class BottomNavConfig(
    val heightOption: BottomNavHeightOption = BottomNavHeightOption.STANDARD,
    val widthOption: BottomNavWidthOption = BottomNavWidthOption.STANDARD,
    val iconScale: BottomNavIconScale = BottomNavIconScale.STANDARD,
    val orderedTabIds: List<BottomNavTabId> = DEFAULT_TAB_ORDER,
    val visibleTabIds: Set<BottomNavTabId> = BottomNavTabId.entries.toSet(),
    val visibleCount: Int = DEFAULT_NAV_VISIBLE_COUNT,
    val blurStyleOverride: BlurEngineStyle? = null,
    val navStyle: BottomNavStyle = BottomNavStyle.FLOATING_PILL,
    val railSide: VerticalRailSide = VerticalRailSide.LEFT,
    val railShowLabels: Boolean = true,
    val railCollapsed: Boolean = false,
    val railAutoHide: Boolean = true
) {
    val activeOrderedTabs: List<BottomNavTabId>
        get() = orderedTabIds.filter { it in visibleTabIds }
}

object BottomNavConfigManager {
    private const val PREFS_NAME = "netgate_bottom_nav_customization"
    private const val KEY_HEIGHT = "key_nav_height"
    private const val KEY_WIDTH = "key_nav_width"
    private const val KEY_SCALE = "key_nav_scale"
    private const val KEY_ORDER = "key_nav_order"
    private const val KEY_VISIBLE = "key_nav_visible_v2"
    private const val KEY_KNOWN_TABS = "key_nav_known_tabs"
    private const val KEY_VISIBLE_COUNT = "key_nav_visible_count"
    private const val KEY_NUDGE_COUNT = "key_nav_nudge_count"
    private const val KEY_BLUR_STYLE = "key_nav_blur_style"
    private const val KEY_NAV_STYLE = "key_nav_style"
    private const val KEY_RAIL_SIDE = "key_nav_rail_side"
    private const val KEY_RAIL_SHOW_LABELS = "key_nav_rail_show_labels"
    private const val KEY_RAIL_COLLAPSED = "key_nav_rail_collapsed"
    private const val KEY_RAIL_AUTO_HIDE = "key_nav_rail_auto_hide"

    private val _configFlow = MutableStateFlow(BottomNavConfig())
    val configFlow: StateFlow<BottomNavConfig> = _configFlow.asStateFlow()

    @Volatile
    private var isInitialized = false

    internal fun reinitForTesting(context: Context) {
        synchronized(this) {
            isInitialized = false
        }
        init(context)
    }

    fun init(context: Context) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            isInitialized = true
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val height = runCatching {
            BottomNavHeightOption.valueOf(prefs.getString(KEY_HEIGHT, BottomNavHeightOption.STANDARD.name)!!)
        }.getOrDefault(BottomNavHeightOption.STANDARD)

        val width = runCatching {
            BottomNavWidthOption.valueOf(prefs.getString(KEY_WIDTH, BottomNavWidthOption.STANDARD.name)!!)
        }.getOrDefault(BottomNavWidthOption.STANDARD)

        val scale = runCatching {
            BottomNavIconScale.valueOf(prefs.getString(KEY_SCALE, BottomNavIconScale.STANDARD.name)!!)
        }.getOrDefault(BottomNavIconScale.STANDARD)

        val orderRaw = prefs.getString(KEY_ORDER, null)
        val loadedOrder = if (!orderRaw.isNullOrBlank()) {
            orderRaw.split(",").mapNotNull { name ->
                runCatching { BottomNavTabId.valueOf(name) }.getOrNull()
            }.distinct()
        } else {
            emptyList()
        }
        val visibleCount = prefs.getInt(KEY_VISIBLE_COUNT, DEFAULT_NAV_VISIBLE_COUNT)
            .coerceIn(1, BottomNavTabId.entries.size)

        val orderedList = if (loadedOrder.isNotEmpty()) {
            val missing = BottomNavTabId.entries.filter { it !in loadedOrder }.toSet()
            pinNewTabsToVisibleWindow(
                order = mergeTabsIntoSavedOrder(loadedOrder),
                newTabs = missing,
                visibleCount = visibleCount
            )
        } else {
            DEFAULT_TAB_ORDER
        }

        val visibleRaw = prefs.getString(KEY_VISIBLE, null)
        val loadedVisible = if (!visibleRaw.isNullOrBlank()) {
            visibleRaw.split(",").mapNotNull { name ->
                runCatching { BottomNavTabId.valueOf(name) }.getOrNull()
            }.toSet()
        } else {
            emptySet()
        }

        val knownRaw = prefs.getString(KEY_KNOWN_TABS, null)
        val knownTabs = when {
            !knownRaw.isNullOrBlank() -> knownRaw.split(",").mapNotNull { name ->
                runCatching { BottomNavTabId.valueOf(name) }.getOrNull()
            }.toSet()
            loadedOrder.isNotEmpty() -> loadedOrder.toSet()
            loadedVisible.isNotEmpty() -> loadedVisible
            else -> BottomNavTabId.entries.toSet()
        }
        val newlyAddedTabs = BottomNavTabId.entries.filter { it !in knownTabs }.toSet()

        val visibleSet = if (!visibleRaw.isNullOrBlank() && loadedVisible.isNotEmpty()) {
            loadedVisible + newlyAddedTabs
        } else {
            BottomNavTabId.entries.toSet()
        }

        val blurStyleOverride = prefs.getString(KEY_BLUR_STYLE, null)
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { BlurEngineStyle.valueOf(raw) }.getOrNull() }
            // Retired custom materials fall back to Match App (Liquid Glass); Off remains valid.
            ?.takeIf { it == BlurEngineStyle.LIQUID_GLASS || it == BlurEngineStyle.OFF }

        val navStyle = runCatching {
            BottomNavStyle.valueOf(prefs.getString(KEY_NAV_STYLE, BottomNavStyle.FLOATING_PILL.name)!!)
        }.getOrDefault(BottomNavStyle.FLOATING_PILL)

        val railSide = runCatching {
            VerticalRailSide.valueOf(prefs.getString(KEY_RAIL_SIDE, VerticalRailSide.LEFT.name)!!)
        }.getOrDefault(VerticalRailSide.LEFT)

        val railShowLabels = prefs.getBoolean(KEY_RAIL_SHOW_LABELS, true)
        val railCollapsed = prefs.getBoolean(KEY_RAIL_COLLAPSED, false)
        val railAutoHide = prefs.getBoolean(KEY_RAIL_AUTO_HIDE, true)

        val config = BottomNavConfig(
            heightOption = height,
            widthOption = width,
            iconScale = scale,
            orderedTabIds = orderedList,
            visibleTabIds = visibleSet,
            visibleCount = visibleCount,
            blurStyleOverride = blurStyleOverride,
            navStyle = navStyle,
            railSide = railSide,
            railShowLabels = railShowLabels,
            railCollapsed = railCollapsed,
            railAutoHide = railAutoHide
        )
        _configFlow.value = config

        if (newlyAddedTabs.isNotEmpty() || (knownRaw.isNullOrBlank() && (!orderRaw.isNullOrBlank() || !visibleRaw.isNullOrBlank()))) {
            persist(context, config)
        }
    }

    /**
     * Merges tabs missing from a saved order at their default position instead of appending them,
     * so an upgrade does not push a new destination to the far end of the bar.
     */
    private fun mergeTabsIntoSavedOrder(saved: List<BottomNavTabId>): List<BottomNavTabId> {
        val merged = saved.toMutableList()
        DEFAULT_TAB_ORDER.forEachIndexed { preferredIndex, tab ->
            if (tab in merged) return@forEachIndexed
            var insertAt = 0
            for (i in preferredIndex - 1 downTo 0) {
                val anchor = merged.indexOf(DEFAULT_TAB_ORDER[i])
                if (anchor >= 0) {
                    insertAt = anchor + 1
                    break
                }
            }
            if (insertAt == 0) {
                // No earlier neighbour survived the user's custom order: sit before the next one.
                val later = DEFAULT_TAB_ORDER.drop(preferredIndex + 1)
                    .map { merged.indexOf(it) }
                    .filter { it >= 0 }
                    .minOrNull()
                if (later != null) insertAt = later
            }
            merged.add(insertAt.coerceIn(0, merged.size), tab)
        }
        return merged
    }

    /**
     * Keeps tabs introduced by an upgrade inside the visible window, even when the saved order put
     * their default neighbours past the swipe boundary.
     */
    private fun pinNewTabsToVisibleWindow(
        order: List<BottomNavTabId>,
        newTabs: Set<BottomNavTabId>,
        visibleCount: Int
    ): List<BottomNavTabId> {
        if (newTabs.isEmpty() || order.size <= visibleCount) return order
        val result = order.toMutableList()
        newTabs.forEach { tab ->
            val index = result.indexOf(tab)
            if (index >= visibleCount) {
                result.removeAt(index)
                result.add((visibleCount - 1).coerceIn(0, result.size), tab)
            }
        }
        return result
    }

    /** Sets how many tabs are fully visible at once (1..all). The rest are reached by swiping. */
    fun setVisibleCount(context: Context, count: Int) {
        val clamped = count.coerceIn(1, BottomNavTabId.entries.size)
        if (clamped == _configFlow.value.visibleCount) return
        val updated = _configFlow.value.copy(visibleCount = clamped)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun getNudgeCount(context: Context): Int =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_NUDGE_COUNT, 0)

    fun incrementNudge(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(
            KEY_NUDGE_COUNT,
            (prefs.getInt(KEY_NUDGE_COUNT, 0) + 1).coerceAtMost(MAX_NAV_SWIPE_NUDGES)
        ).apply()
    }

    /** Called once the user has swiped the bar themselves, so the hint never plays again. */
    fun markNudgeDone(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_NUDGE_COUNT, MAX_NAV_SWIPE_NUDGES).apply()
    }

    fun setHeightOption(context: Context, option: BottomNavHeightOption) {
        val updated = _configFlow.value.copy(heightOption = option)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun setWidthOption(context: Context, option: BottomNavWidthOption) {
        val updated = _configFlow.value.copy(widthOption = option)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun setIconScale(context: Context, scale: BottomNavIconScale) {
        val updated = _configFlow.value.copy(iconScale = scale)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun setBlurStyleOverride(context: Context, style: BlurEngineStyle?) {
        val sanitized = style?.takeIf {
            it == BlurEngineStyle.LIQUID_GLASS || it == BlurEngineStyle.OFF
        }
        if (sanitized == _configFlow.value.blurStyleOverride) return
        val updated = _configFlow.value.copy(blurStyleOverride = sanitized)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun setNavStyle(context: Context, style: BottomNavStyle) {
        if (style == _configFlow.value.navStyle) return
        val updated = _configFlow.value.copy(navStyle = style)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun setRailSide(context: Context, side: VerticalRailSide) {
        if (side == _configFlow.value.railSide) return
        val updated = _configFlow.value.copy(railSide = side)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun setRailShowLabels(context: Context, showLabels: Boolean) {
        if (showLabels == _configFlow.value.railShowLabels) return
        val updated = _configFlow.value.copy(railShowLabels = showLabels)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun setRailCollapsed(context: Context, collapsed: Boolean) {
        if (collapsed == _configFlow.value.railCollapsed) return
        val updated = _configFlow.value.copy(railCollapsed = collapsed)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun toggleRailCollapsed(context: Context) {
        setRailCollapsed(context, !_configFlow.value.railCollapsed)
    }

    fun setRailAutoHide(context: Context, autoHide: Boolean) {
        if (autoHide == _configFlow.value.railAutoHide) return
        val updated = _configFlow.value.copy(railAutoHide = autoHide)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun toggleTabVisibility(context: Context, tabId: BottomNavTabId): Boolean {
        val currentVisible = _configFlow.value.visibleTabIds
        return if (tabId in currentVisible) {
            if (currentVisible.size <= 1) {
                false
            } else {
                val updated = _configFlow.value.copy(visibleTabIds = currentVisible - tabId)
                _configFlow.value = updated
                persist(context, updated)
                true
            }
        } else {
            val updated = _configFlow.value.copy(visibleTabIds = currentVisible + tabId)
            _configFlow.value = updated
            persist(context, updated)
            true
        }
    }

    fun moveTab(context: Context, fromIndex: Int, toIndex: Int) {
        val current = _configFlow.value.orderedTabIds.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        val updated = _configFlow.value.copy(orderedTabIds = current)
        _configFlow.value = updated
        persist(context, updated)
    }

    fun moveTabUp(context: Context, tabId: BottomNavTabId) {
        val current = _configFlow.value.orderedTabIds.toMutableList()
        val index = current.indexOf(tabId)
        if (index > 0) {
            current[index] = current[index - 1]
            current[index - 1] = tabId
            val updated = _configFlow.value.copy(orderedTabIds = current)
            _configFlow.value = updated
            persist(context, updated)
        }
    }

    fun moveTabDown(context: Context, tabId: BottomNavTabId) {
        val current = _configFlow.value.orderedTabIds.toMutableList()
        val index = current.indexOf(tabId)
        if (index in 0 until current.lastIndex) {
            current[index] = current[index + 1]
            current[index + 1] = tabId
            val updated = _configFlow.value.copy(orderedTabIds = current)
            _configFlow.value = updated
            persist(context, updated)
        }
    }

    fun resetToDefaults(context: Context) {
        val default = BottomNavConfig()
        _configFlow.value = default
        persist(context, default)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_NUDGE_COUNT, 0).apply()
    }

    private fun persist(context: Context, config: BottomNavConfig) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_HEIGHT, config.heightOption.name)
            .putString(KEY_WIDTH, config.widthOption.name)
            .putString(KEY_SCALE, config.iconScale.name)
            .putString(KEY_ORDER, config.orderedTabIds.joinToString(",") { it.name })
            .putString(KEY_VISIBLE, config.visibleTabIds.joinToString(",") { it.name })
            .putString(KEY_KNOWN_TABS, BottomNavTabId.entries.joinToString(",") { it.name })
            .putInt(KEY_VISIBLE_COUNT, config.visibleCount)
            .putString(KEY_BLUR_STYLE, config.blurStyleOverride?.name ?: "")
            .putString(KEY_NAV_STYLE, config.navStyle.name)
            .putString(KEY_RAIL_SIDE, config.railSide.name)
            .putBoolean(KEY_RAIL_SHOW_LABELS, config.railShowLabels)
            .putBoolean(KEY_RAIL_COLLAPSED, config.railCollapsed)
            .putBoolean(KEY_RAIL_AUTO_HIDE, config.railAutoHide)
            .apply()
    }
}

val LocalBottomNavConfig = compositionLocalOf { BottomNavConfig() }
