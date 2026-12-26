package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.ObsidianGlassTokens
import com.aistudio.netgate.ui.theme.QuantumPrismDarkOutlineVariant
import com.aistudio.netgate.ui.theme.QuantumPrismLightOutlineVariant
import com.aistudio.netgate.ui.theme.glassGlow
import com.aistudio.netgate.ui.theme.rememberObsidianGlassTokens
import kotlin.math.roundToInt

/**
 * Reusable Option 3 "Obsidian Liquid Glass + Theme-Aware Adaptive Glow" primary segmented tab bar.
 *
 * Features:
 * - Single recessed dark obsidian capsule track (~38% dark alpha) with subtle 1.dp hairline border
 * - Smooth animated sliding liquid-glass active pill (position + width transition)
 * - Vertical dark-glass fill gradient, top inner specular light catch, subtle ambient glow, and
 *   crisp 1.15.dp adaptive accent rim (dynamic when Material You is ON, core theme accent when OFF)
 * - Auto-switches to horizontally scrollable mode when labels exceed equal-width slots so text
 *   never truncates unexpectedly
 */
@Composable
fun LiquidGlassSegmentedTabs(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minScrollableTabWidth: Dp = 72.dp,
    forceEqualWidth: Boolean = false,
    compact: Boolean = false,
    fillMaxWidth: Boolean = true,
    accentOverride: Color? = null
) {
    if (items.isEmpty()) return

    val hasSelection = selectedIndex in items.indices
    val clampedSelected = if (hasSelection) selectedIndex else 0
    val selectedItemAccent = accentOverride ?: items.getOrNull(clampedSelected)?.accentColor
    val tokens = rememberObsidianGlassTokens(overrideAccent = selectedItemAccent)
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalNetGateHaptics.current
    val density = LocalDensity.current
    val trackShape = CircleShape
    val trackPadding = 3.dp
    val gap = 2.dp
    val tabMinHeight = if (compact) 34.dp else 42.dp

    val springSpec = if (reducedMotion) {
        snap<Dp>()
    } else {
        spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
    }

    if (!fillMaxWidth) {
        val itemLeftsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }
        val itemWidthsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }
        val selectedLeftDp = with(density) { itemLeftsPx.getOrElse(clampedSelected) { 0f }.toDp() }
        val selectedWidthDp = with(density) { itemWidthsPx.getOrElse(clampedSelected) { 0f }.toDp() }
        val indicatorOffsetX by animateDpAsState(selectedLeftDp, springSpec, label = "lgTabWrapSlideX")
        val indicatorWidth by animateDpAsState(selectedWidthDp, springSpec, label = "lgTabWrapSlideW")

        Box(
            modifier = modifier
                .clip(trackShape)
                .background(tokens.trackFill, trackShape)
                .border(1.dp, tokens.trackBorder, trackShape)
                .padding(trackPadding)
        ) {
            Box {
                if (hasSelection && indicatorWidth > 0.dp) {
                    SlidingLiquidGlassPill(
                        tokens = tokens,
                        offsetX = indicatorOffsetX,
                        width = indicatorWidth,
                        height = tabMinHeight
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        LiquidGlassTabSlot(
                            item = item,
                            selected = hasSelection && index == clampedSelected,
                            tokens = tokens,
                            compact = compact,
                            minHeight = tabMinHeight,
                            onClick = {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                item.onClick?.invoke()
                                onSelect(index)
                            },
                            modifier = Modifier
                                .defaultMinSize(minWidth = minScrollableTabWidth)
                                .onGloballyPositioned { coords ->
                                    if (index < itemLeftsPx.size) {
                                        val left = coords.positionInParent().x
                                        val w = coords.size.width.toFloat()
                                        if (itemLeftsPx[index] != left) itemLeftsPx[index] = left
                                        if (itemWidthsPx[index] != w) itemWidthsPx[index] = w
                                    }
                                }
                        )
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(tokens.trackFill, trackShape)
            .border(1.dp, tokens.trackBorder, trackShape)
            .padding(trackPadding)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val measurer = rememberTextMeasurer()
            val labelStyle = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium)
                .copy(fontWeight = FontWeight.SemiBold)
            val badgeStyle = MaterialTheme.typography.labelSmall
            val widestLabelDp = remember(items, labelStyle, badgeStyle) {
                items.maxOfOrNull { item ->
                    val textPx = measurer.measure(item.label, labelStyle).size.width
                    val badgePx = item.badgeText?.let { measurer.measure(it, badgeStyle).size.width } ?: 0
                    val iconExtra = if (item.activeIcon != null || item.inactiveIcon != null) 20f else 0f
                    with(density) { (textPx + badgePx).toDp() + iconExtra.dp }
                } ?: 0.dp
            }
            val neededTabWidth = widestLabelDp + if (compact) 22.dp else 28.dp
            val slotWidth = (maxWidth - gap * (items.size - 1)) / items.size
            val minRequiredForEqual = minScrollableTabWidth * items.size + gap * (items.size - 1)
            val labelsTruncate = neededTabWidth > slotWidth
            val useScrollable = labelsTruncate || (!forceEqualWidth && maxWidth < minRequiredForEqual)

            val itemLeftsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }
            val itemWidthsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }

            if (!useScrollable) {
                val targetSlotWidth = ((maxWidth - gap * (items.size - 1)) / items.size).coerceAtLeast(0.dp)
                val targetOffsetX = (targetSlotWidth + gap) * clampedSelected
                val indicatorOffsetX by animateDpAsState(targetOffsetX, springSpec, label = "lgTabSlideX")
                val indicatorWidth by animateDpAsState(targetSlotWidth, springSpec, label = "lgTabSlideW")

                Box(modifier = Modifier.fillMaxWidth()) {
                    if (hasSelection && indicatorWidth > 0.dp) {
                        SlidingLiquidGlassPill(
                            tokens = tokens,
                            offsetX = indicatorOffsetX,
                            width = indicatorWidth,
                            height = tabMinHeight
                        )
                    }

                    val isQuantumPrismSeg = LocalRawThemeStyle.current.isQuantumPrism
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, item ->
                            val showLeadingDivider = isQuantumPrismSeg &&
                                index > 0 &&
                                clampedSelected != index &&
                                clampedSelected != index - 1
                            if (showLeadingDivider) {
                                Box(
                                    modifier = Modifier
                                        .width(0.75.dp)
                                        .height(if (compact) 16.dp else 20.dp)
                                        .background(
                                            (if (tokens.isDark) QuantumPrismDarkOutlineVariant else QuantumPrismLightOutlineVariant)
                                                .copy(alpha = 0.65f)
                                        )
                                )
                            }
                            LiquidGlassTabSlot(
                                item = item,
                                selected = hasSelection && index == clampedSelected,
                                tokens = tokens,
                                compact = compact,
                                minHeight = tabMinHeight,
                                onClick = {
                                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                    item.onClick?.invoke()
                                    onSelect(index)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                val scrollState = rememberScrollState()
                val selectedLeftPx = itemLeftsPx.getOrElse(clampedSelected) { 0f }
                val selectedWidthPx = itemWidthsPx.getOrElse(clampedSelected) { 0f }
                val selectedLeftDp = with(density) { selectedLeftPx.toDp() }
                val selectedWidthDp = with(density) { selectedWidthPx.toDp() }

                val indicatorOffsetX by animateDpAsState(selectedLeftDp, springSpec, label = "lgTabScrollSlideX")
                val indicatorWidth by animateDpAsState(selectedWidthDp, springSpec, label = "lgTabScrollSlideW")

                LaunchedEffect(clampedSelected, hasSelection, items.size, selectedLeftPx, selectedWidthPx) {
                    if (hasSelection && scrollState.maxValue > 0 && selectedWidthPx > 0f) {
                        val centerPx = selectedLeftPx + selectedWidthPx / 2f
                        val viewportPx = with(density) { maxWidth.toPx() }
                        val target = (centerPx - viewportPx / 2f).roundToInt().coerceIn(0, scrollState.maxValue)
                        scrollState.animateScrollTo(target)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState)
                ) {
                    if (hasSelection && indicatorWidth > 0.dp) {
                        SlidingLiquidGlassPill(
                            tokens = tokens,
                            offsetX = indicatorOffsetX,
                            width = indicatorWidth,
                            height = tabMinHeight
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, item ->
                            LiquidGlassTabSlot(
                                item = item,
                                selected = hasSelection && index == clampedSelected,
                                tokens = tokens,
                                compact = compact,
                                minHeight = tabMinHeight,
                                onClick = {
                                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                    item.onClick?.invoke()
                                    onSelect(index)
                                },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = minScrollableTabWidth)
                                    .onGloballyPositioned { coords ->
                                        if (index < itemLeftsPx.size) {
                                            val left = coords.positionInParent().x
                                            val w = coords.size.width.toFloat()
                                            if (itemLeftsPx[index] != left) itemLeftsPx[index] = left
                                            if (itemWidthsPx[index] != w) itemWidthsPx[index] = w
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Convenience alias matching the unified design system API. */
@Composable
fun LiquidGlassTabRow(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minScrollableTabWidth: Dp = 72.dp,
    forceEqualWidth: Boolean = false,
    compact: Boolean = false,
    fillMaxWidth: Boolean = true,
    accentOverride: Color? = null
) = LiquidGlassSegmentedTabs(
    items = items,
    selectedIndex = selectedIndex,
    onSelect = onSelect,
    modifier = modifier,
    minScrollableTabWidth = minScrollableTabWidth,
    forceEqualWidth = forceEqualWidth,
    compact = compact,
    fillMaxWidth = fillMaxWidth,
    accentOverride = accentOverride
)

@Composable
private fun SlidingLiquidGlassPill(
    tokens: ObsidianGlassTokens,
    offsetX: Dp,
    width: Dp,
    height: Dp
) {
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val glowEnabled = !isQuantumPrism ||
        (!reducedMotion && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY)
    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToPx(), 0) }
            .width(width)
            .height(height)
            .then(
                if (glowEnabled) {
                    Modifier.glassGlow(
                        color = tokens.activePillGlowColor,
                        intensity = if (isQuantumPrism) {
                            if (tokens.isDark) 0.24f else 0.14f
                        } else {
                            if (tokens.isDark) 0.72f else 0.42f
                        },
                        blurRadius = if (isQuantumPrism) 6.dp else 10.dp,
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(brush = tokens.activePillFillBrush, shape = CircleShape)
            .drawBehind {
                // Soft inner light bloom for refractive liquid-glass depth
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = if (tokens.isDark) (if (isQuantumPrism) 0.10f else 0.16f) else 0.08f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.65f
                    ),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
                // Crisp top inner specular edge catch
                val insetX = size.width * 0.14f
                val strokeY = 1.dp.toPx()
                drawLine(
                    brush = tokens.activePillSpecularBrush,
                    start = Offset(insetX, strokeY),
                    end = Offset(size.width - insetX, strokeY),
                    strokeWidth = if (isQuantumPrism) 0.9.dp.toPx() else 1.15.dp.toPx()
                )
            }
            .border(
                width = if (isQuantumPrism) 0.9.dp else 1.15.dp,
                brush = tokens.activePillRimBrush,
                shape = CircleShape
            )
    )
}

@Composable
private fun LiquidGlassTabSlot(
    item: GlassTabItem,
    selected: Boolean,
    tokens: ObsidianGlassTokens,
    compact: Boolean,
    minHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val fgColor by animateColorAsState(
        targetValue = if (selected) tokens.activeContentColor else tokens.inactiveContentColor,
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "lgTabFg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) tokens.accent else tokens.inactiveContentColor,
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "lgTabIcon"
    )
    val displayIcon = if (selected) item.activeIcon else (item.inactiveIcon ?: item.activeIcon)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = minHeight)
            .alpha(if (item.enabled) 1f else 0.5f)
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                contentDescription = item.contentDescription
                this.selected = selected
            }
            .clickable(
                enabled = item.enabled,
                role = Role.Tab,
                onClick = onClick
            )
            .then(if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 13.dp,
                vertical = if (compact) 6.dp else 8.dp
            ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (displayIcon != null) {
                if (item.twoTone) {
                    IconsaxTwoToneIcon(
                        imageVector = displayIcon,
                        contentDescription = null,
                        primaryColor = iconColor,
                        secondaryColor = iconColor.copy(alpha = 0.50f),
                        iconSize = if (compact) 14.dp else 16.dp
                    )
                } else {
                    Icon(
                        imageVector = displayIcon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(if (compact) 5.dp else 6.dp))
            }
            Text(
                text = item.label,
                style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.badgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(5.dp))
                Surface(
                    shape = CircleShape,
                    color = if (selected) tokens.activeBadgeFill else tokens.inactiveBadgeFill
                ) {
                    Text(
                        text = item.badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) fgColor else (item.badgeColor ?: tokens.inactiveContentColor),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

/**
 * Reusable Option 3 subordinate frosted filter chip row with auto-scroll centering.
 */
@Composable
fun LiquidGlassFilterChipRow(
    items: List<GlassTabItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 7.dp
) {
    if (items.isEmpty()) return
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val itemLeftsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }
    val itemWidthsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }
    val hasSelection = selectedIndex != null && selectedIndex in items.indices
    val activeIdx = if (hasSelection) selectedIndex!! else 0

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val selectedLeft = itemLeftsPx.getOrElse(activeIdx) { 0f }
        val selectedWidth = itemWidthsPx.getOrElse(activeIdx) { 0f }

        LaunchedEffect(activeIdx, hasSelection, items.size, selectedLeft, selectedWidth) {
            if (hasSelection && scrollState.maxValue > 0 && selectedWidth > 0f) {
                val centerPx = selectedLeft + selectedWidth / 2f
                val viewportPx = with(density) { maxWidth.toPx() }
                val target = (centerPx - viewportPx / 2f).roundToInt().coerceIn(0, scrollState.maxValue)
                scrollState.animateScrollTo(target)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                LiquidGlassFilterChip(
                    label = item.label,
                    selected = hasSelection && index == activeIdx,
                    onClick = {
                        item.onClick?.invoke()
                        onSelect(index)
                    },
                    icon = if (hasSelection && index == activeIdx) item.activeIcon else (item.inactiveIcon ?: item.activeIcon),
                    twoTone = item.twoTone,
                    badgeText = item.badgeText,
                    badgeColor = item.badgeColor,
                    accentOverride = item.accentColor,
                    showSelectedDot = item.showSelectedCheckmark,
                    enabled = item.enabled,
                    contentDescription = item.contentDescription,
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            if (index < itemLeftsPx.size) {
                                val left = coords.positionInParent().x
                                val w = coords.size.width.toFloat()
                                if (itemLeftsPx[index] != left) itemLeftsPx[index] = left
                                if (itemWidthsPx[index] != w) itemWidthsPx[index] = w
                            }
                        }
                        .then(if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier)
                )
            }
        }
    }
}

/**
 * Single subordinate Option 3 frosted glass filter chip:
 * - Inactive: low-alpha smoked obsidian glass with faint hairline border
 * - Active: frosted adaptive glass fill with crisp 1.dp gradient rim & subtle glow
 * - Zero raw `primaryContainer` / `secondaryContainer` fills
 */
@Composable
fun LiquidGlassFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    twoTone: Boolean = false,
    badgeText: String? = null,
    badgeColor: Color? = null,
    accentOverride: Color? = null,
    showSelectedDot: Boolean = false,
    enabled: Boolean = true,
    contentDescription: String = label
) {
    val tokens = rememberObsidianGlassTokens(overrideAccent = accentOverride)
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalNetGateHaptics.current
    val fgColor by animateColorAsState(
        targetValue = if (selected) tokens.chipActiveContentColor else tokens.chipInactiveContentColor,
        animationSpec = if (reducedMotion) snap() else tween(170),
        label = "lgChipFg"
    )

    val isQuantumPrismChip = LocalRawThemeStyle.current.isQuantumPrism
    val effectivePriority = LocalEffectivePerformancePriority.current
    val chipGlowEnabled = selected && (!isQuantumPrismChip ||
        (!reducedMotion && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY))
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                this.selected = selected
            }
            .clickable(
                enabled = enabled,
                role = Role.Tab,
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onClick()
                }
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .then(
                    if (chipGlowEnabled) {
                        Modifier.glassGlow(
                            color = tokens.chipActiveGlowColor,
                            intensity = if (isQuantumPrismChip) {
                                if (tokens.isDark) 0.20f else 0.12f
                            } else {
                                if (tokens.isDark) 0.55f else 0.30f
                            },
                            blurRadius = if (isQuantumPrismChip) 6.dp else 8.dp,
                            shape = CircleShape
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier
                            .background(brush = tokens.chipActiveFillBrush, shape = CircleShape)
                            .drawBehind {
                                val insetX = size.width * 0.16f
                                drawLine(
                                    brush = tokens.activePillSpecularBrush,
                                    start = Offset(insetX, 0.9.dp.toPx()),
                                    end = Offset(size.width - insetX, 0.9.dp.toPx()),
                                    strokeWidth = 0.85.dp.toPx()
                                )
                            }
                            .border(
                                width = if (isQuantumPrismChip) 0.9.dp else 1.dp,
                                brush = tokens.chipActiveRimBrush,
                                shape = CircleShape
                            )
                    } else {
                        Modifier
                            .background(color = tokens.chipInactiveFill, shape = CircleShape)
                            .border(width = 0.85.dp, color = tokens.chipInactiveBorder, shape = CircleShape)
                    }
                )
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    val iconTint = when {
                        selected -> tokens.accent
                        isQuantumPrismChip && accentOverride != null ->
                            accentOverride.copy(alpha = if (tokens.isDark) 0.92f else 0.86f)
                        else -> fgColor
                    }
                    if (twoTone) {
                        IconsaxTwoToneIcon(
                            imageVector = icon,
                            contentDescription = null,
                            primaryColor = iconTint,
                            secondaryColor = iconTint.copy(alpha = 0.50f),
                            iconSize = 14.dp
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                } else if (selected && showSelectedDot) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(tokens.accent)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = fgColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (selected) tokens.activeBadgeFill else tokens.inactiveBadgeFill
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) fgColor else (badgeColor ?: tokens.chipInactiveContentColor),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}
