package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AppIconStyle
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WifiAccent
import io.eyram.iconsax.R as IconsaxR
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class SettingsCategoryTab(
    val label: String,
    val testTag: String
) {
    VISUAL("Visual", "settings_tab_visual"),
    ENGINE("Engine", "settings_tab_engine"),
    PRIVACY("Privacy", "settings_tab_privacy"),
    SYSTEM("System", "settings_tab_system")
}

/**
 * Tactical Minimalist segmented frosted pill tab bar for the Settings Hub categories.
 */
@Composable
internal fun SettingsCategoryTabBar(
    selectedTab: SettingsCategoryTab,
    onSelectTab: (SettingsCategoryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = SettingsCategoryTab.entries
    val items = remember {
        tabs.map { tab ->
            GlassTabItem(
                label = tab.label,
                testTag = tab.testTag,
                showSelectedCheckmark = false
            )
        }
    }
    LiquidGlassSegmentedTabs(
        items = items,
        selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
        onSelect = { index -> onSelectTab(tabs[index]) },
        forceEqualWidth = true,
        compact = false,
        modifier = modifier.testTag("settings_category_tab_bar")
    )
}

@Composable
private fun GallerySectionLabel(
    title: String,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    trailingTestTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.05.sp,
                fontSize = 11.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!trailingActionLabel.isNullOrBlank() && onTrailingAction != null) {
            Text(
                text = trailingActionLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = EmeraldPrimary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onTrailingAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .then(if (trailingTestTag != null) Modifier.testTag(trailingTestTag) else Modifier)
            )
        }
    }
}

/**
 * Horizontal live miniature gallery for NetGate's 5 real Bottom Navigation Bar styles.
 */
@Composable
internal fun BottomNavVisualGallery(
    selectedStyle: BottomNavStyle,
    onSelectStyle: (BottomNavStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_bottom_nav_gallery"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GallerySectionLabel(title = "Bottom Navigation")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BottomNavStyle.entries.forEach { style ->
                val isSelected = selectedStyle == style
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                    label = "navPreviewScale_${style.name}"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) EmeraldPrimary.copy(alpha = 0.85f)
                    else if (isDark) Color.White.copy(alpha = 0.14f)
                    else Color.Black.copy(alpha = 0.10f),
                    label = "navPreviewBorder_${style.name}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(126.dp)
                        .scale(scale)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.RadioButton,
                            onClick = {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                onSelectStyle(style)
                            }
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = "${style.title} navigation style"
                        }
                        .testTag("settings_nav_preview_${style.name.lowercase()}")
                ) {
                    // Miniature dark glass phone-bottom silhouette
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isDark) {
                                        listOf(Color(0xFF0E161C), Color(0xFF080D11))
                                    } else {
                                        listOf(Color(0xFF1A252E), Color(0xFF10181F))
                                    }
                                )
                            )
                            .border(
                                width = if (isSelected) 1.4.dp else 0.85.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        MiniNavBarReplica(style = style, active = isSelected)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = style.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniNavBarReplica(style: BottomNavStyle, active: Boolean) {
    val activePill = if (active) Color(0xFFB8F27C) else EmeraldPrimary.copy(alpha = 0.72f)
    val iconTint = if (active) Color(0xFF0C1510) else Color.White.copy(alpha = 0.82f)
    val barBg = Color.White.copy(alpha = 0.14f)
    val barRim = Color.White.copy(alpha = 0.24f)

    Box(modifier = Modifier.fillMaxSize()) {
        when (style) {
            BottomNavStyle.FLOATING_PILL -> {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(if (active) activePill.copy(alpha = 0.88f) else barBg)
                        .border(0.75.dp, barRim, CircleShape)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniNavIcon(IconsaxR.drawable.twotone_shield, iconTint)
                    MiniNavIcon(IconsaxR.drawable.twotone_global_search, iconTint.copy(alpha = 0.72f))
                    MiniNavIcon(IconsaxR.drawable.twotone_flash, iconTint.copy(alpha = 0.72f))
                    MiniNavIcon(IconsaxR.drawable.twotone_setting, iconTint.copy(alpha = 0.72f))
                }
            }
            BottomNavStyle.EDGE_DOCK -> {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(barBg)
                        .border(0.75.dp, barRim, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniNavIcon(IconsaxR.drawable.twotone_shield, if (active) activePill else Color.White.copy(alpha = 0.75f))
                    MiniNavIcon(IconsaxR.drawable.twotone_global_search, Color.White.copy(alpha = 0.6f))
                    MiniNavIcon(IconsaxR.drawable.twotone_flash, Color.White.copy(alpha = 0.6f))
                    MiniNavIcon(IconsaxR.drawable.twotone_setting, Color.White.copy(alpha = 0.6f))
                }
            }
            BottomNavStyle.EXPANDING_GLOW -> {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(barBg)
                        .border(0.75.dp, barRim, CircleShape)
                        .padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(activePill.copy(alpha = 0.9f))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        MiniNavIcon(IconsaxR.drawable.twotone_shield, Color(0xFF0C1510), 11.dp)
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0C1510).copy(alpha = 0.75f))
                        )
                    }
                    MiniNavIcon(IconsaxR.drawable.twotone_global_search, Color.White.copy(alpha = 0.68f))
                    MiniNavIcon(IconsaxR.drawable.twotone_flash, Color.White.copy(alpha = 0.68f))
                }
            }
            BottomNavStyle.SPLIT_ACTION -> {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(CircleShape)
                            .background(barBg)
                            .border(0.75.dp, barRim, CircleShape)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniNavIcon(IconsaxR.drawable.twotone_shield, if (active) activePill else Color.White.copy(alpha = 0.78f))
                        MiniNavIcon(IconsaxR.drawable.twotone_global_search, Color.White.copy(alpha = 0.62f))
                        MiniNavIcon(IconsaxR.drawable.twotone_setting, Color.White.copy(alpha = 0.62f))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(activePill)
                    ) {
                        MiniNavIcon(IconsaxR.drawable.twotone_flash, Color(0xFF0C1510), 12.dp)
                    }
                }
            }
            BottomNavStyle.VERTICAL_RAIL -> {
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        modifier = Modifier
                            .width(20.dp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(barBg)
                            .border(0.75.dp, barRim, CircleShape)
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniNavIcon(IconsaxR.drawable.twotone_shield, if (active) activePill else Color.White.copy(alpha = 0.78f), 10.dp)
                        MiniNavIcon(IconsaxR.drawable.twotone_global_search, Color.White.copy(alpha = 0.6f), 10.dp)
                        MiniNavIcon(IconsaxR.drawable.twotone_flash, Color.White.copy(alpha = 0.6f), 10.dp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniNavIcon(drawableId: Int, tint: Color, sizeDp: androidx.compose.ui.unit.Dp = 12.dp) {
    Icon(
        imageVector = ImageVector.vectorResource(id = drawableId),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(sizeDp)
    )
}

/**
 * Horizontal live miniature animated canvas gallery for NetGate's Background Animation styles.
 */
@Composable
internal fun BackgroundAnimationVisualGallery(
    selectedStyle: BackgroundAnimationStyle,
    onSelectStyle: (BackgroundAnimationStyle) -> Unit,
    onOpenFullEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    val reducedMotion = LocalReducedMotion.current

    val phase: Float
    if (reducedMotion) {
        phase = 0.25f
    } else {
        val transition = rememberInfiniteTransition(label = "bgThumbAnim")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bgThumbPhase"
        )
        phase = p
    }

    val orderedStyles = remember {
        listOf(
            BackgroundAnimationStyle.MESH,
            BackgroundAnimationStyle.RINGS,
            BackgroundAnimationStyle.PARTICLES,
            BackgroundAnimationStyle.GRID,
            BackgroundAnimationStyle.CIRCLES,
            BackgroundAnimationStyle.LAVA_LAMP,
            BackgroundAnimationStyle.SPACE,
            BackgroundAnimationStyle.SNOW,
            BackgroundAnimationStyle.SHAPES,
            BackgroundAnimationStyle.RANDOM,
            BackgroundAnimationStyle.NONE
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_bg_animation_gallery"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GallerySectionLabel(
            title = "Background Animation",
            trailingActionLabel = "Tune ›",
            onTrailingAction = onOpenFullEditor,
            trailingTestTag = "settings_bg_animation_tune_button"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            orderedStyles.forEach { style ->
                val isSelected = selectedStyle == style
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) EmeraldPrimary.copy(alpha = 0.9f)
                    else if (isDark) Color.White.copy(alpha = 0.14f)
                    else Color.Black.copy(alpha = 0.10f),
                    label = "bgThumbBorder_${style.name}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(78.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            role = Role.RadioButton,
                            onClick = {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                onSelectStyle(style)
                            }
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = "${style.title} background animation"
                        }
                        .testTag("settings_bg_thumb_${style.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0A1116))
                            .border(if (isSelected) 1.5.dp else 0.85.dp, borderColor, RoundedCornerShape(16.dp))
                    ) {
                        MiniBackgroundCanvas(style = style, phase = phase)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = style.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniBackgroundCanvas(style: BackgroundAnimationStyle, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val angle = (phase * 2.0 * PI)
        val accent = EmeraldPrimary
        val cyan = Color(0xFF67E8F9)

        when (style) {
            BackgroundAnimationStyle.MESH -> {
                val p1 = Offset(w * 0.2f + (sin(angle) * 4f).toFloat(), h * 0.25f)
                val p2 = Offset(w * 0.78f, h * 0.22f + (cos(angle) * 4f).toFloat())
                val p3 = Offset(w * 0.52f + (cos(angle) * 3f).toFloat(), h * 0.56f)
                val p4 = Offset(w * 0.18f, h * 0.80f + (sin(angle) * 3f).toFloat())
                val p5 = Offset(w * 0.84f, h * 0.78f)
                val pts = listOf(p1, p2, p3, p4, p5)
                listOf(p1 to p2, p1 to p3, p2 to p3, p3 to p4, p3 to p5, p2 to p5).forEach { (a, b) ->
                    drawLine(cyan.copy(alpha = 0.42f), a, b, strokeWidth = 1.dp.toPx())
                }
                pts.forEach { drawCircle(cyan.copy(alpha = 0.9f), 2.2.dp.toPx(), it) }
            }
            BackgroundAnimationStyle.RINGS -> {
                val c = Offset(w / 2f, h / 2f)
                for (i in 0..2) {
                    val r = ((phase + i * 0.33f) % 1f) * w * 0.52f
                    val a = (1f - ((phase + i * 0.33f) % 1f)).coerceIn(0.1f, 0.75f)
                    drawCircle(accent.copy(alpha = a), r, c, style = Stroke(width = 1.6.dp.toPx()))
                }
            }
            BackgroundAnimationStyle.PARTICLES, BackgroundAnimationStyle.SNOW -> {
                val tint = if (style == BackgroundAnimationStyle.SNOW) Color.White else cyan
                val seeds = listOf(0.15f to 0.2f, 0.42f to 0.35f, 0.75f to 0.18f, 0.28f to 0.72f, 0.65f to 0.64f, 0.86f to 0.52f, 0.52f to 0.84f)
                seeds.forEachIndexed { idx, (sx, sy) ->
                    val y = ((sy + phase * (0.4f + (idx % 3) * 0.2f)) % 1f) * h
                    drawCircle(tint.copy(alpha = if (idx % 2 == 0) 0.8f else 0.42f), (1.5f + (idx % 3) * 0.7f).dp.toPx(), Offset(sx * w, y))
                }
            }
            BackgroundAnimationStyle.GRID -> {
                val horizon = h * 0.28f
                for (i in 0..5) {
                    val t = i / 5f
                    val bx = w * (-0.1f + t * 1.2f)
                    drawLine(accent.copy(alpha = 0.38f), Offset(w * 0.5f, horizon), Offset(bx, h), strokeWidth = 0.9.dp.toPx())
                }
                for (i in 0..4) {
                    val p = (i / 4f + phase * 0.25f) % 1f
                    val y = horizon + p * p * (h - horizon)
                    drawLine(accent.copy(alpha = 0.2f + p * 0.45f), Offset(0f, y), Offset(w, y), strokeWidth = 0.9.dp.toPx())
                }
            }
            BackgroundAnimationStyle.CIRCLES, BackgroundAnimationStyle.LAVA_LAMP -> {
                val drift = (sin(angle) * 6f).toFloat()
                drawCircle(
                    brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.62f), Color.Transparent)),
                    radius = w * 0.40f,
                    center = Offset(w * 0.32f + drift, h * 0.36f)
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(cyan.copy(alpha = 0.52f), Color.Transparent)),
                    radius = w * 0.36f,
                    center = Offset(w * 0.70f - drift, h * 0.68f)
                )
            }
            BackgroundAnimationStyle.SPACE -> {
                val c = Offset(w / 2f, h / 2f)
                listOf(0.18f to 0.3f, 0.78f to 0.24f, 0.35f to 0.78f, 0.82f to 0.72f, 0.55f to 0.16f).forEachIndexed { idx, (sx, sy) ->
                    val tw = 0.4f + 0.6f * sin(angle + idx).toFloat().coerceAtLeast(0f)
                    drawCircle(Color.White.copy(alpha = tw), 1.4.dp.toPx(), Offset(sx * w, sy * h))
                }
                drawCircle(cyan.copy(alpha = 0.35f), w * 0.22f, c, style = Stroke(width = 1.dp.toPx()))
            }
            BackgroundAnimationStyle.SHAPES -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.2f)
                    lineTo(w * 0.8f, h * 0.72f)
                    lineTo(w * 0.2f, h * 0.72f)
                    close()
                }
                drawPath(path, accent.copy(alpha = 0.42f), style = Stroke(width = 1.6.dp.toPx()))
                drawCircle(cyan.copy(alpha = 0.38f), w * 0.18f, Offset(w * 0.35f, h * 0.36f), style = Stroke(width = 1.4.dp.toPx()))
            }
            BackgroundAnimationStyle.RANDOM -> {
                drawCircle(accent.copy(alpha = 0.6f), w * 0.24f, Offset(w * 0.34f, h * 0.34f))
                drawCircle(Color(0xFFD6ACFF).copy(alpha = 0.55f), w * 0.20f, Offset(w * 0.68f, h * 0.64f))
                drawCircle(cyan.copy(alpha = 0.7f), 2.5.dp.toPx(), Offset(w * 0.72f, h * 0.28f))
            }
            BackgroundAnimationStyle.NONE -> {
                drawLine(Color.White.copy(alpha = 0.16f), Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), strokeWidth = 1.5.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.16f), Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), strokeWidth = 1.5.dp.toPx())
            }
        }
    }
}

/**
 * 4-column visual launcher icon picker using NetGate's real app icon drawables and names.
 */
@Composable
internal fun AppIconVisualGallery(
    selectedIcon: AppIconStyle,
    onSelectIcon: (AppIconStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_app_icon_gallery"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GallerySectionLabel(title = "App Icon")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconStyle.entries.forEach { style ->
                val isSelected = selectedIcon == style
                val accent = when (style) {
                    AppIconStyle.EMERALD -> Color(0xFFD9E533)
                    AppIconStyle.NEON -> Color(0xFF22D3EE)
                    AppIconStyle.VIOLET -> Color(0xFF60A5FA)
                    AppIconStyle.AMBER -> Color(0xFFFBBF24)
                }
                val bgColor = when (style) {
                    AppIconStyle.EMERALD -> Color(0xFF0D1225)
                    AppIconStyle.NEON -> Color(0xFF061626)
                    AppIconStyle.VIOLET -> Color(0xFF0E142C)
                    AppIconStyle.AMBER -> Color(0xFF0D181A)
                }
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) accent.copy(alpha = 0.90f)
                    else if (isDark) Color.White.copy(alpha = 0.14f)
                    else Color.Black.copy(alpha = 0.10f),
                    label = "appIconBorder_${style.name}"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            role = Role.RadioButton,
                            onClick = {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                onSelectIcon(style)
                            }
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = "${style.title} app icon"
                        }
                        .testTag("settings_visual_app_icon_${style.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(bgColor)
                            .border(if (isSelected) 1.5.dp else 0.85.dp, borderColor, RoundedCornerShape(16.dp))
                    ) {
                        when (style) {
                            AppIconStyle.EMERALD -> IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify),
                                contentDescription = style.title,
                                primaryColor = Color(0xFFD9E533),
                                secondaryColor = Color(0xFFD9E533).copy(alpha = 0.5f),
                                iconSize = 28.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            AppIconStyle.NEON -> Image(
                                painter = painterResource(id = R.drawable.ic_launcher_gate_img),
                                contentDescription = style.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(38.dp)
                            )
                            AppIconStyle.VIOLET -> Image(
                                painter = painterResource(id = R.drawable.ic_launcher_tunnel_img),
                                contentDescription = style.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(38.dp)
                            )
                            AppIconStyle.AMBER -> Image(
                                painter = painterResource(id = R.drawable.ic_launcher_bastion_img),
                                contentDescription = style.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = style.title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.5.sp
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Interactive visual flow diagram card for Blocking Priority (Engine tab).
 */
@Composable
internal fun BlockingPriorityFlowCard(
    blocksFirst: Boolean,
    onToggleBlocksFirst: (Boolean) -> Unit,
    isTunnelActive: Boolean = false,
    tunnelMode: FirewallTunnelMode? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalNetGateHaptics.current

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (blocksFirst) EmeraldPrimary.copy(alpha = 0.34f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_blocking_priority_visual_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "BLOCKING PRIORITY",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.05.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (blocksFirst) "Blocks First" else "Filters First",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    NetGateSwitch(
                        checked = blocksFirst,
                        onCheckedChange = { next ->
                            haptics.performToggle(next)
                            onToggleBlocksFirst(next)
                        },
                        compact = true,
                        modifier = Modifier.testTag("settings_firewall_priority_switch")
                    )
                }
            }

            AnimatedContent(
                targetState = blocksFirst,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "priorityFlowOrder"
            ) { appRulesFirst ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PriorityFlowNode(
                        label = if (appRulesFirst) "App Rules" else "Ad Filters",
                        highlighted = true,
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "→",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    PriorityFlowNode(
                        label = if (appRulesFirst) "Ad Filters" else "App Rules",
                        highlighted = false,
                        accent = WifiAccent,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "→",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    PriorityFlowNode(
                        label = "Internet",
                        highlighted = false,
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
            Text(
                text = if (blocksFirst) {
                    stringResource(R.string.firewall_priority_tradeoff_blocks_first)
                } else {
                    stringResource(R.string.firewall_priority_tradeoff_filters_first)
                },
                modifier = Modifier.testTag("firewall_priority_tradeoff"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.firewall_priority_configured_vs_applied),
                modifier = Modifier.testTag("firewall_priority_configured_vs_applied"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.hybrid_mode_limitation_warning),
                modifier = Modifier.testTag("hybrid_mode_limitation_explanation"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (isTunnelActive && tunnelMode == FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER) {
                Text(
                    text = "${stringResource(R.string.applied_firewall_mode_label)}: ${stringResource(R.string.applied_firewall_mode_hybrid)}",
                    modifier = Modifier.testTag("applied_tunnel_mode"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PriorityFlowNode(
    label: String,
    highlighted: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = CircleShape,
        color = if (highlighted) accent.copy(alpha = if (isDark) 0.22f else 0.16f)
        else if (isDark) Color.White.copy(alpha = 0.06f)
        else Color.Black.copy(alpha = 0.04f),
        border = BorderStroke(
            width = if (highlighted) 1.2.dp else 0.85.dp,
            color = if (highlighted) accent.copy(alpha = 0.72f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = if (highlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
        )
    }
}

/**
 * Miniature simulated Status Bar Speed preview card with style selector chips (Engine tab).
 */
@Composable
internal fun StatusBarSpeedPreviewCard(
    enabled: Boolean,
    style: StatusBarSpeedStyle,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectStyle: (StatusBarSpeedStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalNetGateHaptics.current
    val previewText = when (style) {
        StatusBarSpeedStyle.DOWNLOAD_UPLOAD -> "↓ 2.4M   ↑ 420K"
        StatusBarSpeedStyle.COMBINED -> "⇅ 2.8M/s"
        StatusBarSpeedStyle.DOWNLOAD_ONLY -> "↓ 2.4M/s"
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (enabled) EmeraldPrimary.copy(alpha = 0.30f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_status_bar_preview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "STATUS BAR SPEED",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.05.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NetGateSwitch(
                    checked = enabled,
                    onCheckedChange = { next ->
                        haptics.performToggle(next)
                        onToggleEnabled(next)
                    },
                    compact = true,
                    modifier = Modifier.testTag("settings_status_bar_quick_switch")
                )
            }

            // Miniature simulated status bar readout
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A1116))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = if (enabled) previewText else "Hidden in status bar",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = if (enabled) EmeraldPrimary else Color.White.copy(alpha = 0.45f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBarSpeedStyle.entries.forEach { option ->
                    val isSelected = style == option
                    val chipLabel = when (option) {
                        StatusBarSpeedStyle.DOWNLOAD_UPLOAD -> "DL + UL"
                        StatusBarSpeedStyle.COMBINED -> "Total"
                        StatusBarSpeedStyle.DOWNLOAD_ONLY -> "DL Only"
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) EmeraldPrimary.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .border(
                                width = if (isSelected) 1.dp else 0.75.dp,
                                color = if (isSelected) EmeraldPrimary.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable(
                                role = Role.RadioButton,
                                onClick = {
                                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                    onSelectStyle(option)
                                }
                            )
                            .semantics { selected = isSelected }
                            .testTag("settings_status_preview_style_${option.name.lowercase()}")
                    ) {
                        Text(
                            text = chipLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
