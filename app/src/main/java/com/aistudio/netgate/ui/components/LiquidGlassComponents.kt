package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.BlurEngine.expressiveLiquidTouch
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.QuantumPrismCoolIce
import com.aistudio.netgate.ui.theme.QuantumPrismDeepIndigo
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightViolet
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.QuantumPrismViolet
import com.aistudio.netgate.ui.theme.glassGlow
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors

/**
 * Computes a smoked dark obsidian base tone for Liquid Glass sheets and dialogs that
 * keeps a faint harmony with the active theme while eliminating muddy surface tinting.
 */
@Composable
internal fun rememberLiquidGlassPanelBaseColor(
    isDialog: Boolean = false
): Color {
    val isDark = LocalIsDarkTheme.current
    val themeSurface = MaterialTheme.colorScheme.surfaceContainerLow
    return if (isDark) {
        val obsidianAnchor = if (isDialog) Color(0xFF0A1019) else Color(0xFF090E16)
        lerp(obsidianAnchor, themeSurface, if (isDialog) 0.14f else 0.18f)
    } else {
        val porcelainAnchor = if (isDialog) Color(0xFFF8FBFF) else Color(0xFFF4F8FD)
        lerp(porcelainAnchor, themeSurface, if (isDialog) 0.18f else 0.22f)
    }
}

/**
 * Glowing circular translucent glass orb medallion used in sheet headers, popup titles,
 * and severity-coded alert cards.
 */
@Composable
fun LiquidGlassIconOrb(
    icon: ImageVector,
    contentDescription: String?,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    glowEnabled: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    val fillBrush = Brush.radialGradient(
        colors = listOf(
            accent.copy(alpha = if (isDark) 0.30f else 0.22f),
            accent.copy(alpha = if (isDark) 0.10f else 0.08f)
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.55f else 0.90f),
            accent.copy(alpha = if (isDark) 0.65f else 0.50f),
            accent.copy(alpha = 0.22f)
        )
    )
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, borderBrush),
        modifier = modifier
            .size(size)
            .then(
                if (glowEnabled) {
                    Modifier.glassGlow(color = accent, shape = CircleShape, intensity = 0.72f, blurRadius = 10.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(fillBrush)
        ) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                primaryColor = accent,
                secondaryColor = accent.copy(alpha = 0.45f),
                iconSize = iconSize
            )
        }
    }
}

/**
 * Circular frosted glass icon action button preserving a full 48.dp touch target
 * with zero label truncation collisions in sheet headers.
 */
@Composable
fun LiquidGlassCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    activeTint: Color? = null
) {
    val isDark = LocalIsDarkTheme.current
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val effectiveTint = if (isQuantumPrism) {
        if (enabled) {
            if (isDark) QuantumPrismMidnightInk.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.88f)
        } else {
            if (isDark) QuantumPrismMidnightInk.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.40f)
        }
    } else if (enabled) {
        activeTint ?: if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
    } else {
        if (isDark) Color.White.copy(alpha = 0.025f) else Color.Black.copy(alpha = 0.025f)
    }
    val effectiveBorderColor = if (isQuantumPrism) {
        val qpCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
        if (enabled) qpCyan.copy(alpha = 0.40f) else qpCyan.copy(alpha = 0.15f)
    } else if (enabled) {
        if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f)
    } else {
        if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f)
    }
    val iconColor = if (isQuantumPrism && enabled) {
        if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    } else if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)

    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(48.dp)
            .expressiveLiquidTouch(enabled = enabled)
    ) {
        Surface(
            shape = CircleShape,
            color = effectiveTint,
            border = BorderStroke(1.dp, effectiveBorderColor),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    primaryColor = iconColor,
                    secondaryColor = iconColor.copy(alpha = 0.45f),
                    iconSize = 18.dp
                )
            }
        }
    }
}

/**
 * Tactical Minimalist shared smoked-glass pill capsule grouping borderless toolbar icon actions.
 */
@Composable
fun LiquidGlassIconCluster(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = CircleShape,
        color = if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.045f),
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
        ),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 2.dp),
            content = content
        )
    }
}

/**
 * Minimalist borderless icon action designed for use inside [LiquidGlassIconCluster].
 */
@Composable
fun LiquidGlassClusterIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.onSurface
) {
    val iconColor = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(48.dp)
            .expressiveLiquidTouch(enabled = enabled)
    ) {
        IconsaxTwoToneIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            primaryColor = iconColor,
            secondaryColor = iconColor.copy(alpha = 0.45f),
            iconSize = 19.dp
        )
    }
}

/**
 * Recessed Liquid Glass Bento metric sub-tile used in 2-column grids inside sheets and dialogs.
 */
@Composable
fun LiquidGlassBentoTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    emphasized: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reduceTransparency by rememberReduceTransparencyState()
    val qpPanelColors = if (isQuantumPrism) {
        resolveQuantumPrismSurfaceColors(
            level = QuantumPrismSurfaceLevel.PANEL,
            isDark = isDark,
            accent = accent,
            emphasized = emphasized,
            batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
            reduceTransparency = reduceTransparency
        )
    } else {
        null
    }
    val baseFill = if (isDark) {
        lerp(Color(0xFF0E1522), MaterialTheme.colorScheme.surfaceContainer, 0.22f)
            .copy(alpha = if (emphasized) 0.72f else 0.58f)
    } else {
        lerp(Color(0xFFF3F7FC), MaterialTheme.colorScheme.surface, 0.45f)
            .copy(alpha = if (emphasized) 0.90f else 0.78f)
    }
    val washFill = if (emphasized) {
        accent.copy(alpha = if (isDark) 0.16f else 0.10f)
    } else {
        accent.copy(alpha = if (isDark) 0.05f else 0.03f)
    }
    val borderBrush = if (qpPanelColors != null) {
        Brush.verticalGradient(colors = listOf(qpPanelColors.borderTop, qpPanelColors.borderBottom))
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.24f else 0.85f),
                accent.copy(alpha = if (emphasized) 0.55f else 0.24f),
                Color.White.copy(alpha = if (isDark) 0.06f else 0.30f)
            )
        )
    }
    val shape = RoundedCornerShape(16.dp)

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderBrush),
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .heightIn(min = 48.dp)
                        .minimumInteractiveComponentSize()
                        .expressiveLiquidTouch()
                        .clip(shape)
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier.clip(shape)
                }
            )
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.heightIn(min = 48.dp)
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (qpPanelColors != null) {
                        Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(qpPanelColors.fillTop, qpPanelColors.fillBottom)
                            )
                        )
                    } else {
                        Modifier
                            .background(baseFill)
                            .background(washFill)
                    }
                )
                .drawBehind {
                    if (qpPanelColors != null) {
                        if (!reduceTransparency && qpPanelColors.innerSheenTop.alpha > 0f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(qpPanelColors.innerSheenTop, qpPanelColors.innerSheenBottom),
                                    startY = 0f,
                                    endY = (size.height * 0.32f).coerceAtMost(32.dp.toPx())
                                )
                            )
                        }
                    } else {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (emphasized) 0.16f else 0.07f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.15f, 0f),
                                radius = size.maxDimension * 0.9f
                            )
                        )
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (emphasized) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailing()
                }
            }
        }
    }
}

internal data class QuantumPrismPillColors(
    val fillColors: List<Color>,
    val borderColors: List<Color>,
    val contentColor: Color,
    val leadingIconColor: Color,
    val secondaryViolet: Color
)

internal fun resolveQuantumPrismPillColors(
    isDark: Boolean,
    isPrimary: Boolean,
    enabled: Boolean,
    disabledContentColor: Color
): QuantumPrismPillColors {
    val qpCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val qpBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val qpViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val fillColors = if (isPrimary) {
        listOf(
            qpCyan.copy(alpha = if (enabled) (if (isDark) 0.95f else 0.88f) else 0.22f),
            qpBlue.copy(alpha = if (enabled) (if (isDark) 0.92f else 0.85f) else 0.16f)
        )
    } else {
        listOf(
            (if (isDark) QuantumPrismMidnightInk else Color.White).copy(alpha = if (enabled) 0.80f else 0.30f),
            (if (isDark) QuantumPrismDeepIndigo else QuantumPrismCoolIce).copy(alpha = if (enabled) 0.88f else 0.35f)
        )
    }
    val borderColors = if (isPrimary) {
        listOf(
            Color.White.copy(alpha = if (enabled) 0.55f else 0.15f),
            qpCyan.copy(alpha = if (enabled) 0.75f else 0.25f)
        )
    } else {
        listOf(
            qpCyan.copy(alpha = if (enabled) 0.45f else 0.18f),
            qpViolet.copy(alpha = if (enabled) 0.25f else 0.10f)
        )
    }
    val contentColor = when {
        !enabled -> disabledContentColor
        isPrimary -> if (isDark) QuantumPrismMidnightInk else Color.White
        else -> if (isDark) QuantumPrismCoolIce else QuantumPrismMidnightInk
    }
    return QuantumPrismPillColors(
        fillColors = fillColors,
        borderColors = borderColors,
        contentColor = contentColor,
        leadingIconColor = contentColor,
        secondaryViolet = qpViolet
    )
}

/**
 * Capsule-shaped frosted Liquid Glass CTA button (>= 48.dp touch target).
 */
@Composable
fun LiquidGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val isDark = LocalIsDarkTheme.current
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val shape = CircleShape
    val disabledFallbackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val qpColors = if (isQuantumPrism) {
        resolveQuantumPrismPillColors(
            isDark = isDark,
            isPrimary = isPrimary,
            enabled = enabled,
            disabledContentColor = disabledFallbackColor
        )
    } else {
        null
    }
    // Tactical Minimalist: calm tonal glass capsules with subtle top specular sheen, zero harsh neon rings
    val fillBrush = if (qpColors != null) {
        Brush.verticalGradient(colors = qpColors.fillColors)
    } else if (isPrimary) {
        Brush.verticalGradient(
            colors = listOf(
                accent.copy(alpha = if (enabled) (if (isDark) 0.30f else 0.22f) else 0.10f),
                accent.copy(alpha = if (enabled) (if (isDark) 0.18f else 0.14f) else 0.06f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                if (isDark) Color.White.copy(alpha = 0.085f) else Color.White.copy(alpha = 0.86f),
                if (isDark) Color.White.copy(alpha = 0.045f) else Color(0xFFEAF0F7).copy(alpha = 0.78f)
            )
        )
    }
    val borderBrush = if (qpColors != null) {
        Brush.verticalGradient(colors = qpColors.borderColors)
    } else if (isPrimary) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.28f else 0.85f),
                accent.copy(alpha = if (enabled) (if (isDark) 0.46f else 0.50f) else 0.18f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.16f else 0.88f),
                if (isDark) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
            )
        )
    }
    val contentColor = when {
        qpColors != null -> qpColors.contentColor
        !enabled -> disabledFallbackColor
        isPrimary -> if (isDark) Color(0xFFF3F6FA) else MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderBrush),
        modifier = modifier
            .heightIn(min = 48.dp)
            .expressiveLiquidTouch(enabled = enabled)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .background(fillBrush)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            if (icon != null) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                    primaryColor = qpColors?.leadingIconColor ?: if (isPrimary && enabled) accent else contentColor,
                    secondaryColor = contentColor.copy(alpha = 0.52f),
                    iconSize = 17.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Modular Liquid Glass card container with subtle top specular reflection and optional
 * vertical left glow bar (used on Notification cards, Log rows, and Info banners).
 */
@Composable
fun LiquidGlassAccentCard(
    accent: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    showLeftGlowBar: Boolean = true,
    emphasized: Boolean = false,
    enableBackdropBlur: Boolean = true,
    publishDiagnostics: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    FrostedSurface(
        shape = shape,
        surfaceLevel = QuantumPrismSurfaceLevel.CARD,
        borderAccent = if (emphasized) accent.copy(alpha = 0.52f) else accent.copy(alpha = 0.28f),
        glowAccent = if (emphasized) accent else null,
        elevation = if (emphasized) 2.dp else 0.dp,
        pressFeedback = onClick != null,
        enableBackdropBlur = enableBackdropBlur,
        publishDiagnostics = publishDiagnostics,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(shape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (showLeftGlowBar) {
                        Modifier.drawBehind {
                            val barWidth = 3.5.dp.toPx()
                            val insetY = 12.dp.toPx()
                            val barX = 4.dp.toPx()
                            if (size.height > insetY * 2f) {
                                drawLine(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            accent.copy(alpha = if (isDark) 0.35f else 0.30f),
                                            accent.copy(alpha = if (isDark) 0.95f else 0.85f),
                                            accent.copy(alpha = if (isDark) 0.35f else 0.30f)
                                        ),
                                        startY = insetY,
                                        endY = size.height - insetY
                                    ),
                                    start = Offset(barX, insetY),
                                    end = Offset(barX, size.height - insetY),
                                    strokeWidth = barWidth,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}
