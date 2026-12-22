package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val SPEED_PRESETS = listOf(
    0.5f to "Slow",
    1.0f to "Normal",
    1.5f to "Fast",
    2.0f to "Turbo"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundAnimationSheet(
    preferences: FirewallPreferencesState,
    onSelectAnimation: (BackgroundAnimationStyle) -> Unit,
    onAnimationSpeedChange: (Float) -> Unit = {},
    onToggleParallax: (Boolean) -> Unit,
    onToggleSeasonal: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var presetsExpanded by rememberSaveable { mutableStateOf(true) }
    var effectsExpanded by rememberSaveable { mutableStateOf(true) }
    val clampedSpeed = preferences.backgroundAnimationSpeed.coerceIn(0.25f, 2.5f)
    val speedLabel = String.format(Locale.US, "%.2fx", (clampedSpeed * 4f).roundToInt() / 4f)
        .replace(".00x", ".0x")
        .replace(".50x", ".5x")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("background_animation_sheet")
            ) {
                FrostedSheetDragHandle()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Background Animation",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Live backdrop rendered behind every screen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SettingsStatusPill(
                        label = preferences.backgroundAnimation.title,
                        accent = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Compact live backdrop preview so users can see each style & speed immediately.
                FrostedSurface(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .testTag("background_animation_preview")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.background,
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                )
                            )
                    ) {
                        AnimatedAppBackground(
                            style = preferences.backgroundAnimation,
                            parallaxEnabled = preferences.backgroundParallaxEnabled,
                            seasonalEnabled = preferences.backgroundSeasonalEnabled,
                            speedMultiplier = clampedSpeed,
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsStatusPill(
                                label = if (preferences.backgroundAnimation == BackgroundAnimationStyle.NONE) {
                                    "Static Backdrop"
                                } else {
                                    "Live Preview • ${preferences.backgroundAnimation.title}"
                                },
                                accent = MaterialTheme.colorScheme.primary
                            )
                            SettingsStatusPill(
                                label = speedLabel,
                                accent = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SettingsSectionHeader(
                    title = "Animation Style",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_gallery)
                )

                SettingsAccordionCard(
                    title = "Backdrop Presets",
                    summary = "Active: ${preferences.backgroundAnimation.title}",
                    icon = preferences.backgroundAnimation.icon(),
                    statusLabel = preferences.backgroundAnimation.title,
                    expanded = presetsExpanded,
                    onToggleExpand = { presetsExpanded = !presetsExpanded },
                    modifier = Modifier.testTag("background_presets_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BackgroundAnimationStyle.entries.chunked(3).forEach { rowStyles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowStyles.forEach { style ->
                                    BackgroundAnimationTile(
                                        style = style,
                                        selected = preferences.backgroundAnimation == style,
                                        onClick = { onSelectAnimation(style) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowStyles.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                SettingsSectionHeader(
                    title = "Motion & Tint",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_magic_star)
                )

                val activeEffects = listOf(
                    preferences.backgroundParallaxEnabled,
                    preferences.backgroundSeasonalEnabled
                ).count { it }
                SettingsAccordionCard(
                    title = "Motion, Speed & Seasonal Effects",
                    summary = "Speed $speedLabel • Parallax & seasonal tint",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_blur),
                    statusLabel = "$speedLabel • $activeEffects/2",
                    expanded = effectsExpanded,
                    onToggleExpand = { effectsExpanded = !effectsExpanded },
                    modifier = Modifier.testTag("background_effects_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    SettingsIconBadge(
                                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                                        accent = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = "Animation Speed",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Adjust cadence from gentle 0.25x to brisk 2.5x",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = speedLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("background_speed_label")
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val haptics = LocalNetGateHaptics.current
                            Slider(
                                value = clampedSpeed,
                                onValueChange = { raw ->
                                    val snapped = ((raw * 4f).roundToInt() / 4f).coerceIn(0.25f, 2.5f)
                                    if (abs(snapped - clampedSpeed) >= 0.05f) {
                                        haptics.perform(NetGateHapticCue.SLIDER_STEP)
                                    }
                                    onAnimationSpeedChange(snapped)
                                },
                                valueRange = 0.25f..2.5f,
                                steps = 8,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("background_speed_slider")
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SPEED_PRESETS.forEach { (presetSpeed, presetTitle) ->
                                    val tagSuffix = presetSpeed.toString().replace('.', '_')
                                    val isPresetSelected = abs(clampedSpeed - presetSpeed) < 0.05f
                                    GlassChipPill(
                                        item = GlassTabItem(
                                            label = presetTitle,
                                            testTag = "background_speed_preset_$tagSuffix"
                                        ),
                                        selected = isPresetSelected,
                                        onClick = { onAnimationSpeedChange(presetSpeed) },
                                        fillWidth = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        SettingsCardDivider()
                        CompactSwitchRow(
                            title = "Parallax Effect",
                            summary = "Smooth background shifting when tilting the device",
                            checked = preferences.backgroundParallaxEnabled,
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_blur),
                            onCheckedChange = onToggleParallax,
                            testTag = "background_parallax_switch"
                        )
                        SettingsCardDivider()
                        CompactSwitchRow(
                            title = "Seasonal Themes",
                            summary = "Festive tint on the animation for the current season",
                            checked = preferences.backgroundSeasonalEnabled,
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_magic_star),
                            onCheckedChange = onToggleSeasonal,
                            testTag = "background_seasonal_switch"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                FilledTonalButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("background_animation_close")
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun BackgroundAnimationTile(
    style: BackgroundAnimationStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val haptics = LocalNetGateHaptics.current
    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        tintColor = if (selected) accent.copy(alpha = 0.18f) else null,
        borderAccent = if (selected) accent else null,
        modifier = modifier
            .heightIn(min = 84.dp)
            .clickable {
                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                onClick()
            }
            .testTag("background_animation_${style.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SettingsIconBadge(
                icon = style.icon(),
                accent = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = style.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BackgroundAnimationStyle.icon(): ImageVector = when (this) {
    BackgroundAnimationStyle.CIRCLES -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_record_circle)
    BackgroundAnimationStyle.RINGS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
    BackgroundAnimationStyle.MESH -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_blur)
    BackgroundAnimationStyle.SPACE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_magic_star)
    BackgroundAnimationStyle.SHAPES -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_category)
    BackgroundAnimationStyle.SNOW -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cloud_snow)
    BackgroundAnimationStyle.GRID -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1)
    BackgroundAnimationStyle.PARTICLES -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1)
    BackgroundAnimationStyle.LAVA_LAMP -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_drop)
    BackgroundAnimationStyle.NONE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
    BackgroundAnimationStyle.RANDOM -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shuffle)
}
