package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import com.aistudio.netgate.R
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.LaunchedEffect
import com.aistudio.netgate.data.model.AppIconStyle
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.isSystemRemoveAnimationsEnabled
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import com.aistudio.netgate.ui.theme.resolveEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.visualPerformanceRecommendationReason
import kotlin.math.roundToInt

/**
 * Glass appearances exposed in settings: Fletch Liquid Glass and Off. The custom native material
 * choices were retired, so legacy selections are migrated to Liquid Glass rather than shown here.
 */
private val SelectableGlassStyles: List<BlurEngineStyle> = listOf(
    BlurEngineStyle.LIQUID_GLASS,
    BlurEngineStyle.OFF
)

/**
 * Inline Appearance controls rendered directly inside the Appearance [SettingsAccordionCard]
 * on the main Settings list (no separate full-page drill-down).
 */
@Composable
fun AppearanceSettingsAccordionBody(
    preferences: FirewallPreferencesState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onThemeStyleChange: (NetGateThemeStyle) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onBlurStyleChange: (BlurEngineStyle) -> Unit,
    onBlurIntensityChange: (Float) -> Unit = {},
    onToggleBlurAnimation: (Boolean) -> Unit,
    onVisualPerformancePriorityChange: (VisualPerformancePriority) -> Unit = {},
    onOpenBackgroundAnimation: () -> Unit,
    onAppIconChange: (AppIconStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    var themeModeExpanded by rememberSaveable { mutableStateOf(false) }
    var themeStyleExpanded by rememberSaveable { mutableStateOf(false) }
    var blurSectionExpanded by rememberSaveable { mutableStateOf(false) }
    var perfPriorityExpanded by rememberSaveable { mutableStateOf(false) }
    var backgroundAnimExpanded by rememberSaveable { mutableStateOf(false) }
    var appIconExpanded by rememberSaveable { mutableStateOf(false) }
    var accessibilityExpanded by rememberSaveable { mutableStateOf(false) }
    var bottomNavExpanded by rememberSaveable { mutableStateOf(false) }

    val navConfig = LocalBottomNavConfig.current
    val context = LocalContext.current
    val haptics = LocalNetGateHaptics.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("appearance_settings_view"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val themeModeIcon = when (preferences.themeMode) {
            ThemeMode.SYSTEM -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_autobrightness)
            ThemeMode.LIGHT -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sun)
            ThemeMode.DARK -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_moon)
        }
        val themeModeSummary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "Mode: ${preferences.themeMode.label} • Dynamic ${if (preferences.useDynamicColor) "On" else "Off"}"
        } else {
            "System default, Light or Dark appearance"
        }

        SettingsAccordionCard(
            title = "Theme Mode & Colors",
            summary = themeModeSummary,
            icon = themeModeIcon,
            statusLabel = preferences.themeMode.label,
            expanded = themeModeExpanded,
            onToggleExpand = { themeModeExpanded = !themeModeExpanded },
            modifier = Modifier.testTag("theme_mode_settings_card"),
            headerModifier = Modifier.testTag("theme_mode_accordion_toggle")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val themeModes = ThemeMode.entries
                GlassTabs(
                    items = themeModes.map { mode ->
                        val icon = when (mode) {
                            ThemeMode.SYSTEM -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_autobrightness)
                            ThemeMode.LIGHT -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sun)
                            ThemeMode.DARK -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_moon)
                        }
                        GlassTabItem(
                            label = mode.label,
                            activeIcon = icon,
                            inactiveIcon = icon,
                            testTag = "theme_mode_${mode.name.lowercase()}"
                        )
                    },
                    selectedIndex = themeModes.indexOf(preferences.themeMode).coerceAtLeast(0),
                    onSelect = { index -> onThemeModeChange(themeModes[index]) },
                    variant = GlassTabVariant.CHIP,
                    forceEqualWidth = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsCardDivider()
                    CompactSwitchRow(
                        title = "Material You Dynamic Color",
                        summary = "Match your device wallpaper palette",
                        checked = preferences.useDynamicColor,
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_color_swatch),
                        onCheckedChange = onToggleDynamicColor,
                        testTag = "settings_material_you_switch"
                    )
                }
            }
        }

        SettingsAccordionCard(
            title = "Theme Style & Motion",
            summary = preferences.themeStyle.subtitle,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_layer),
            statusLabel = preferences.themeStyle.badgeLabel,
            statusModifier = Modifier.testTag("theme_style_preview_pill"),
            expanded = themeStyleExpanded,
            onToggleExpand = { themeStyleExpanded = !themeStyleExpanded },
            modifier = Modifier.testTag("theme_style_settings_card"),
            headerModifier = Modifier.testTag("theme_style_accordion_toggle")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GlassGroupTrack(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NetGateThemeStyle.entries.chunked(2).forEach { rowStyles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                rowStyles.forEach { style ->
                                    GlassChipPill(
                                        item = GlassTabItem(
                                            label = style.title,
                                            testTag = "theme_style_${style.name.lowercase()}"
                                        ),
                                        selected = preferences.themeStyle == style,
                                        onClick = { onThemeStyleChange(style) },
                                        fillWidth = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowStyles.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        SettingsAccordionCard(
            title = "Blur Engine Effect",
            summary = preferences.blurEngineStyle.subtitle,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_blur),
            statusLabel = preferences.blurEngineStyle.title,
            statusModifier = Modifier.testTag("blur_engine_preview_pill"),
            expanded = blurSectionExpanded,
            onToggleExpand = { blurSectionExpanded = !blurSectionExpanded },
            modifier = Modifier.testTag("blur_engine_settings_card"),
            headerModifier = Modifier.testTag("blur_engine_accordion_toggle")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GlassGroupTrack(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SelectableGlassStyles.chunked(2).forEach { rowStyles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    rowStyles.forEach { style ->
                                        GlassChipPill(
                                            item = GlassTabItem(
                                                label = style.title,
                                                testTag = "blur_style_${style.name.lowercase()}"
                                            ),
                                            selected = preferences.blurEngineStyle == style,
                                            onClick = { onBlurStyleChange(style) },
                                            fillWidth = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowStyles.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    navConfig.blurStyleOverride?.let { activeNavOverride ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("blur_engine_nav_override_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Bottom nav is pinned to ${activeNavOverride.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                            BottomNavConfigManager.setBlurStyleOverride(context, null)
                                        }
                                        .testTag("blur_engine_reset_nav_match_app")
                                ) {
                                    Text(
                                        text = "Match App",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (preferences.blurEngineStyle != BlurEngineStyle.OFF) {
                        Spacer(modifier = Modifier.height(4.dp))
                        var sliderIntensityDraft by remember {
                            mutableFloatStateOf(preferences.blurIntensity.coerceIn(0.4f, 1.5f))
                        }
                        LaunchedEffect(preferences.blurIntensity) {
                            sliderIntensityDraft = preferences.blurIntensity.coerceIn(0.4f, 1.5f)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Blur Intensity & Depth",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(sliderIntensityDraft * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val blurSliderHaptics = LocalNetGateHaptics.current
                        Slider(
                            value = sliderIntensityDraft,
                            onValueChange = { next ->
                                val clamped = next.coerceIn(0.4f, 1.5f)
                                if (kotlin.math.abs(clamped - sliderIntensityDraft) >= 0.03f) {
                                    blurSliderHaptics.perform(NetGateHapticCue.SLIDER_STEP)
                                }
                                sliderIntensityDraft = clamped
                                onBlurIntensityChange(clamped)
                            },
                            valueRange = 0.4f..1.5f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("blur_intensity_slider")
                        )
                    }
                }

                SettingsCardDivider()

                CompactSwitchRow(
                    title = "Ambient Motion & Depth Blur",
                    summary = "Spring backdrop drift & modal blur depth",
                    checked = preferences.isBlurAnimationEnabled,
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_magic_star),
                    onCheckedChange = onToggleBlurAnimation,
                    testTag = "settings_blur_animation_switch"
                )
            }
        }

        val reduceTransparency by rememberReduceTransparencyState()
        val effectivePriority = LocalEffectivePerformancePriority.current
        val savedPriority = preferences.visualPerformancePriority
        val computedRuntimePriority = resolveEffectivePerformancePriority(
            savedPriority = savedPriority,
            reduceTransparency = reduceTransparency
        )
        val runtimeOverrideReason = when {
            reduceTransparency && savedPriority != VisualPerformancePriority.BATTERY_EFFICIENCY ->
                "System Reduce Transparency / High Contrast is stepping transparency down to ${computedRuntimePriority.title}."
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S && savedPriority == VisualPerformancePriority.VISUAL_QUALITY ->
                "Android 11 and earlier steps RenderEffect blur to ${computedRuntimePriority.title} fallback."
            effectivePriority != savedPriority ->
                "Active runtime priority: ${effectivePriority.title} (saved preference: ${savedPriority.title})."
            else -> null
        }
        val autoRecommendationReason = if (savedPriority == VisualPerformancePriority.AUTO) {
            "Auto recommends ${effectivePriority.title} for this device: ${visualPerformanceRecommendationReason(LocalContext.current)}"
        } else {
            null
        }

        SettingsAccordionCard(
            title = "Visual Performance Priority",
            summary = savedPriority.subtitle,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
            statusLabel = savedPriority.badgeLabel,
            statusModifier = Modifier.testTag("performance_priority_preview_pill"),
            expanded = perfPriorityExpanded,
            onToggleExpand = { perfPriorityExpanded = !perfPriorityExpanded },
            modifier = Modifier.testTag("performance_priority_settings_card"),
            headerModifier = Modifier.testTag("performance_priority_accordion_toggle")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val selectionHaptics = LocalNetGateHaptics.current
                VisualPerformancePriority.entries.forEach { priority ->
                    val selected = savedPriority == priority
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectionHaptics.perform(NetGateHapticCue.CARD_TOUCH); onVisualPerformancePriorityChange(priority) }
                            .testTag("performance_priority_${priority.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                Text(
                                    text = priority.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = priority.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                Text(
                                    text = priority.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                if (runtimeOverrideReason != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("performance_priority_runtime_override_note")
                    ) {
                        Text(
                            text = runtimeOverrideReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (autoRecommendationReason != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("performance_priority_auto_recommendation")
                    ) {
                        Text(
                            text = autoRecommendationReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        SettingsAccordionCard(
            title = "Background Animation",
            summary = "Live backdrop rendered behind every screen",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_gallery),
            statusLabel = preferences.backgroundAnimation.title,
            expanded = backgroundAnimExpanded,
            onToggleExpand = { backgroundAnimExpanded = !backgroundAnimExpanded },
            modifier = Modifier.testTag("settings_background_animation_card"),
            headerModifier = Modifier.testTag("settings_background_animation_header")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Active preset: ${preferences.backgroundAnimation.title}. Preview and switch live shaders behind all screens.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onOpenBackgroundAnimation,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_open_background_animation")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_gallery),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Choose Background Animation",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        SettingsAccordionCard(
            title = "App Icon",
            summary = "Adaptive launcher icon style",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
            statusLabel = preferences.appIconStyle.title,
            expanded = appIconExpanded,
            onToggleExpand = { appIconExpanded = !appIconExpanded },
            modifier = Modifier.testTag("settings_app_icon_card"),
            headerModifier = Modifier.testTag("settings_app_icon_header")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val selectionHaptics = LocalNetGateHaptics.current
                AppIconStyle.entries.forEach { style ->
                    val selected = preferences.appIconStyle == style
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = iconPreviewColor(style).copy(alpha = if (selected) 0.24f else 0.10f),
                        border = BorderStroke(
                            if (selected) 1.75.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp)
                            .clickable { selectionHaptics.perform(NetGateHapticCue.CARD_TOUCH); onAppIconChange(style) }
                            .testTag("app_icon_${style.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            AppIconTilePreview(style = style)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = style.title,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        SettingsAccordionCard(
            title = "Accessibility",
            summary = if (preferences.isBlurAnimationEnabled) "Motion enabled" else "Reduced motion",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_people),
            statusLabel = if (preferences.isBlurAnimationEnabled) "On" else "Reduced",
            expanded = accessibilityExpanded,
            onToggleExpand = { accessibilityExpanded = !accessibilityExpanded },
            modifier = Modifier.testTag("accessibility_settings_card"),
            headerModifier = Modifier.testTag("accessibility_accordion_toggle")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompactSwitchRow(
                    title = "Reduce Motion",
                    summary = "Limits nonessential animations and transitions",
                    checked = !preferences.isBlurAnimationEnabled,
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_people),
                    onCheckedChange = { enabled -> onToggleBlurAnimation(!enabled) },
                    testTag = "settings_reduce_motion_switch"
                )
                val systemReduced = isSystemRemoveAnimationsEnabled(LocalContext.current)
                Text(
                    text = if (systemReduced) {
                        "System: animations are disabled"
                    } else {
                        "System: animations enabled"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("accessibility_system_status")
                )
            }
        }

        SettingsAccordionCard(
            title = "Bottom Navigation Bar",
            summary = "Visible count, tab visibility & drag order",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_map),
            statusLabel = "${navConfig.visibleCount} icons • ${navConfig.activeOrderedTabs.size}/${BottomNavTabId.entries.size}",
            expanded = bottomNavExpanded,
            onToggleExpand = { bottomNavExpanded = !bottomNavExpanded },
            modifier = Modifier.testTag("settings_bottom_nav_card"),
            headerModifier = Modifier.testTag("settings_bottom_nav_header")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Section: Icons shown at once
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    val maxVisibleCount = BottomNavTabId.entries.size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Icons Shown at Once",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when (navConfig.visibleCount) {
                                1 -> "1 icon"
                                maxVisibleCount -> "All $maxVisibleCount icons"
                                else -> "${navConfig.visibleCount} icons"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("nav_visible_count_label")
                        )
                    }
                    Slider(
                        value = navConfig.visibleCount.toFloat(),
                        onValueChange = { next ->
                            val rounded = next.roundToInt()
                            if (rounded != navConfig.visibleCount) {
                                haptics.perform(NetGateHapticCue.SLIDER_STEP)
                            }
                            BottomNavConfigManager.setVisibleCount(context, rounded)
                        },
                        valueRange = 1f..maxVisibleCount.toFloat(),
                        steps = maxVisibleCount - 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nav_visible_count_slider")
                    )
                    Text(
                        text = "Swipe the bar to reach the rest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Section: Bottom Navigation Bar Blur Effect
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val activeNavBlurLabel = navConfig.blurStyleOverride?.title
                        ?: "Match App (${preferences.blurEngineStyle.title})"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Navigation Bar Blur",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = activeNavBlurLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("nav_blur_active_label")
                        )
                    }
                    val blurChoices: List<BlurEngineStyle?> = listOf(null) + SelectableGlassStyles
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        blurChoices.chunked(2).forEach { rowChoices ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                rowChoices.forEach { style ->
                                    val label = style?.title ?: "Match App"
                                    val tag = "nav_blur_${style?.name?.lowercase() ?: "match_app"}"
                                    GlassChipPill(
                                        item = GlassTabItem(
                                            label = label,
                                            testTag = tag
                                        ),
                                        selected = navConfig.blurStyleOverride == style,
                                        onClick = { BottomNavConfigManager.setBlurStyleOverride(context, style) },
                                        fillWidth = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowChoices.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Section: Visible Tabs & Ordering (drag to reorder)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Visible Tabs & Order",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${navConfig.activeOrderedTabs.size} / ${BottomNavTabId.entries.size} visible",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    var draggedTabId by remember { mutableStateOf<BottomNavTabId?>(null) }
                    var dragOffsetY by remember { mutableFloatStateOf(0f) }
                    val rowHeightsPx = remember { mutableStateMapOf<BottomNavTabId, Int>() }
                    val latestOrderedTabs by rememberUpdatedState(navConfig.orderedTabIds)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(vertical = 4.dp)
                    ) {
                        navConfig.orderedTabIds.forEachIndexed { index, tabId ->
                            key(tabId) {
                                val isVisible = tabId in navConfig.activeOrderedTabs
                                val isDragging = draggedTabId == tabId
                                val isFirst = index == 0
                                val isLast = index == navConfig.orderedTabIds.lastIndex

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .onSizeChanged { rowHeightsPx[tabId] = it.height }
                                        .graphicsLayer {
                                            translationY = if (isDragging) dragOffsetY else 0f
                                            scaleX = if (isDragging) 1.02f else 1f
                                            scaleY = if (isDragging) 1.02f else 1f
                                        }
                                        .then(
                                            if (isDragging) {
                                                Modifier
                                                    .padding(horizontal = 4.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                    .border(
                                                        width = 1.dp,
                                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .semantics {
                                            customActions = buildList {
                                                if (!isFirst) {
                                                    add(
                                                        CustomAccessibilityAction("Move ${tabId.title} up") {
                                                            BottomNavConfigManager.moveTabUp(context, tabId)
                                                            true
                                                        }
                                                    )
                                                }
                                                if (!isLast) {
                                                    add(
                                                        CustomAccessibilityAction("Move ${tabId.title} down") {
                                                            BottomNavConfigManager.moveTabDown(context, tabId)
                                                            true
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        .testTag("nav_order_row_${tabId.name.lowercase()}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconsaxTwoToneIcon(
                                            imageVector = tabId.resolveIcon(),
                                            contentDescription = null,
                iconSize = 18.dp,
                                            primaryColor = if (isVisible) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            },
                                            secondaryColor = (if (isVisible) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            }).copy(alpha = 0.5f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = tabId.title,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (isVisible) FontWeight.Medium else FontWeight.Normal
                                            ),
                                            color = if (isVisible) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(width = 40.dp, height = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isDragging) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    } else {
                                                        Color.Transparent
                                                    }
                                                )
                                                .pointerInput(tabId) {
                                                    detectVerticalDragGestures(
                                                        onDragStart = {
                                                            draggedTabId = tabId
                                                            dragOffsetY = 0f
                                                            haptics.perform(NetGateHapticCue.REORDER_STEP)
                                                        },
                                                        onVerticalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetY += dragAmount
                                                            var currentIdx = latestOrderedTabs.indexOf(tabId)
                                                            val selfHeight = (rowHeightsPx[tabId] ?: 110)
                                                                .toFloat()
                                                                .coerceAtLeast(48f)
                                                            while (currentIdx in 0 until latestOrderedTabs.lastIndex &&
                                                                dragOffsetY > selfHeight * 0.55f
                                                            ) {
                                                                val nextIdx = currentIdx + 1
                                                                val neighborHeight = (rowHeightsPx[latestOrderedTabs[nextIdx]] ?: selfHeight.toInt())
                                                                    .toFloat()
                                                                    .coerceAtLeast(48f)
                                                                BottomNavConfigManager.moveTab(context, currentIdx, nextIdx)
                                                                dragOffsetY -= neighborHeight
                                                                currentIdx = nextIdx
                                                                haptics.perform(NetGateHapticCue.REORDER_STEP)
                                                            }
                                                            while (currentIdx > 0 && dragOffsetY < -selfHeight * 0.55f) {
                                                                val prevIdx = currentIdx - 1
                                                                val neighborHeight = (rowHeightsPx[latestOrderedTabs[prevIdx]] ?: selfHeight.toInt())
                                                                    .toFloat()
                                                                    .coerceAtLeast(48f)
                                                                BottomNavConfigManager.moveTab(context, currentIdx, prevIdx)
                                                                dragOffsetY += neighborHeight
                                                                currentIdx = prevIdx
                                                                haptics.perform(NetGateHapticCue.REORDER_STEP)
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            draggedTabId = null
                                                            dragOffsetY = 0f
                                                        },
                                                        onDragCancel = {
                                                            draggedTabId = null
                                                            dragOffsetY = 0f
                                                        }
                                                    )
                                                }
                                                .testTag("nav_drag_handle_${tabId.name.lowercase()}")
                                        ) {
                                            IconsaxTwoToneIcon(
                                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_more),
                                                contentDescription = "Drag to reorder ${tabId.title}",
                iconSize = 20.dp,
                                                primaryColor = if (isDragging) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                                },
                                                secondaryColor = (if (isDragging) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                                }).copy(alpha = 0.5f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        NetGateSwitch(
                                            checked = isVisible,
                                            onCheckedChange = {
                                                val changed = BottomNavConfigManager.toggleTabVisibility(context, tabId)
                                                if (changed) {
                                                    haptics.performToggle(!isVisible)
                                                } else {
                                                    haptics.perform(NetGateHapticCue.WARNING_REJECT)
                                                }
                                                if (!changed && isVisible) {
                                                    Toast.makeText(
                                                        context,
                                                        "At least one navigation tab must stay visible.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            compact = true,
                                            modifier = Modifier.testTag("nav_toggle_${tabId.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Reset Button
                FilledTonalButton(
                    onClick = { BottomNavConfigManager.resetToDefaults(context) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("nav_reset_defaults_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reset Navigation to Default",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIconTilePreview(style: AppIconStyle) {
    val bgColor = when (style) {
        AppIconStyle.EMERALD -> Color(0xFF0D1225)
        AppIconStyle.NEON -> Color(0xFF061626)
        AppIconStyle.VIOLET -> Color(0xFF0E142C)
        AppIconStyle.AMBER -> Color(0xFF0D181A)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
    ) {
        when (style) {
            AppIconStyle.EMERALD -> IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify),
                contentDescription = style.title,
                iconSize = 21.dp,
                primaryColor = Color(0xFFD9E533), secondaryColor = Color(0xFFD9E533).copy(alpha = 0.5f),
                modifier = Modifier.size(21.dp)
            )
            AppIconStyle.NEON -> Image(
                painter = painterResource(id = R.drawable.ic_launcher_gate_img),
                contentDescription = style.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(26.dp)
                    .padding(0.dp)
            )
            AppIconStyle.VIOLET -> Image(
                painter = painterResource(id = R.drawable.ic_launcher_tunnel_img),
                contentDescription = style.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(26.dp)
                    .padding(0.dp)
            )
            AppIconStyle.AMBER -> Image(
                painter = painterResource(id = R.drawable.ic_launcher_bastion_img),
                contentDescription = style.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(26.dp)
                    .padding(0.dp)
            )
        }
    }
}

private fun iconPreviewColor(style: AppIconStyle): Color = when (style) {
    AppIconStyle.EMERALD -> Color(0xFFD9E533)
    AppIconStyle.NEON -> Color(0xFF22D3EE)
    AppIconStyle.VIOLET -> Color(0xFF60A5FA)
    AppIconStyle.AMBER -> Color(0xFF34D399)
}
