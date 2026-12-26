package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp as lerpOffset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.QuantumPrismCoolIce
import com.aistudio.netgate.ui.theme.QuantumPrismDeepIndigo
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightBg
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightViolet
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.QuantumPrismTypography
import com.aistudio.netgate.ui.theme.QuantumPrismViolet
import io.eyram.iconsax.R as IconsaxR
import kotlin.math.abs
import kotlin.math.roundToInt

// =============================================================================
// 1. BUTTONS: Primary, Secondary, Tertiary, Destructive & Icon
// =============================================================================

enum class QuantumPrismButtonVariant {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    DESTRUCTIVE
}

/**
 * Quantum Prism branded button adhering to Material Design 3, >= 48.dp touch targets,
 * high-contrast typography, accessible focus border, and smooth pressed feedback.
 */
@Composable
fun QuantumPrismButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: QuantumPrismButtonVariant = QuantumPrismButtonVariant.PRIMARY,
    enabled: Boolean = true,
    text: String? = null,
    icon: ImageVector? = null,
    content: @Composable (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = if (reducedMotion || effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) {
            snap()
        } else {
            spring(dampingRatio = 0.70f, stiffness = 550f)
        },
        label = "qpButtonPressScale"
    )

    val shape = CircleShape

    // Base colors resolved for dark and light palettes
    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val glacierBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val destructiveCoral = if (isDark) Color(0xFFFF4D6D) else Color(0xFFC9184A)

    val (fillBrush, borderBrush, contentColor) = when (variant) {
        QuantumPrismButtonVariant.PRIMARY -> {
            val fill = Brush.verticalGradient(
                colors = listOf(
                    primaryCyan.copy(alpha = if (enabled) (if (isDark) 0.95f else 0.88f) else 0.22f),
                    glacierBlue.copy(alpha = if (enabled) (if (isDark) 0.92f else 0.85f) else 0.16f)
                )
            )
            val border = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (enabled) 0.55f else 0.15f),
                    primaryCyan.copy(alpha = if (enabled) 0.75f else 0.25f)
                )
            )
            val fg = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                isDark -> QuantumPrismMidnightInk
                else -> Color.White
            }
            Triple(fill, border, fg)
        }
        QuantumPrismButtonVariant.SECONDARY -> {
            val fill = Brush.verticalGradient(
                colors = listOf(
                    (if (isDark) QuantumPrismMidnightInk else Color.White).copy(alpha = if (enabled) 0.80f else 0.30f),
                    (if (isDark) QuantumPrismDeepIndigo else QuantumPrismCoolIce).copy(alpha = if (enabled) 0.88f else 0.35f)
                )
            )
            val border = Brush.verticalGradient(
                colors = listOf(
                    primaryCyan.copy(alpha = if (enabled) 0.45f else 0.18f),
                    secondaryViolet.copy(alpha = if (enabled) 0.25f else 0.10f)
                )
            )
            val fg = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                isDark -> QuantumPrismCoolIce
                else -> QuantumPrismMidnightInk
            }
            Triple(fill, border, fg)
        }
        QuantumPrismButtonVariant.TERTIARY -> {
            val fill = Brush.verticalGradient(
                colors = listOf(
                    primaryCyan.copy(alpha = if (isPressed && enabled) 0.14f else 0.04f),
                    secondaryViolet.copy(alpha = if (isPressed && enabled) 0.10f else 0.02f)
                )
            )
            val border = Brush.verticalGradient(
                colors = listOf(
                    primaryCyan.copy(alpha = if (enabled) 0.22f else 0.08f),
                    secondaryViolet.copy(alpha = if (enabled) 0.14f else 0.05f)
                )
            )
            val fg = if (enabled) primaryCyan else primaryCyan.copy(alpha = 0.40f)
            Triple(fill, border, fg)
        }
        QuantumPrismButtonVariant.DESTRUCTIVE -> {
            val fill = Brush.verticalGradient(
                colors = listOf(
                    destructiveCoral.copy(alpha = if (enabled) (if (isDark) 0.26f else 0.16f) else 0.08f),
                    secondaryViolet.copy(alpha = if (enabled) (if (isDark) 0.18f else 0.10f) else 0.05f)
                )
            )
            val border = Brush.verticalGradient(
                colors = listOf(
                    destructiveCoral.copy(alpha = if (enabled) 0.65f else 0.22f),
                    secondaryViolet.copy(alpha = if (enabled) 0.38f else 0.12f)
                )
            )
            val fg = when {
                !enabled -> destructiveCoral.copy(alpha = 0.40f)
                isDark -> Color(0xFFFFB3C1)
                else -> destructiveCoral
            }
            Triple(fill, border, fg)
        }
    }

    val focusBorder = if (isFocused) {
        BorderStroke(2.dp, primaryCyan)
    } else {
        BorderStroke(1.2.dp, borderBrush)
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = focusBorder,
        modifier = modifier
            .scale(pressScale)
            .heightIn(min = 48.dp)
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = primaryCyan),
                role = Role.Button,
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onClick()
                }
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .background(fillBrush)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            if (content != null) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    content()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        IconsaxTwoToneIcon(
                            imageVector = icon,
                            contentDescription = null,
                            primaryColor = contentColor,
                            secondaryColor = contentColor.copy(alpha = 0.55f),
                            iconSize = 18.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    if (text != null) {
                        Text(
                            text = text,
                            style = QuantumPrismTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Drop-in Quantum Prism circular Icon Button with >= 48.dp touch target and focus indicator.
 */
@Composable
fun QuantumPrismIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color? = null,
    testTag: String? = null
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = if (reducedMotion || effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) {
            snap()
        } else {
            spring(dampingRatio = 0.70f, stiffness = 550f)
        },
        label = "qpIconBtnScale"
    )
    val resolvedAccent = accent ?: if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val iconColor = if (enabled) resolvedAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)

    IconButton(
        onClick = {
            haptics.perform(NetGateHapticCue.CHIP_SELECT)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .size(48.dp)
            .minimumInteractiveComponentSize()
            .scale(pressScale)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDark) QuantumPrismMidnightInk.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.88f),
            border = if (isFocused) {
                BorderStroke(2.dp, resolvedAccent)
            } else {
                BorderStroke(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(
                            resolvedAccent.copy(alpha = if (enabled) 0.40f else 0.15f),
                            secondaryViolet.copy(alpha = if (enabled) 0.20f else 0.08f)
                        )
                    )
                )
            },
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    primaryColor = iconColor,
                    secondaryColor = iconColor.copy(alpha = 0.48f),
                    iconSize = 18.dp
                )
            }
        }
    }
}

/**
 * Theme-aware button wrapper: applies Quantum Prism styling only when Quantum Prism is active,
 * preserving Material 3 defaults for other themes.
 */
@Composable
fun NetGateButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: QuantumPrismButtonVariant = QuantumPrismButtonVariant.PRIMARY,
    enabled: Boolean = true,
    text: String? = null,
    icon: ImageVector? = null,
    content: @Composable (() -> Unit)? = null
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismButton(
            onClick = onClick,
            modifier = modifier,
            variant = variant,
            enabled = enabled,
            text = text,
            icon = icon,
            content = content
        )
    } else {
        val innerContent: @Composable () -> Unit = {
            if (content != null) {
                content()
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        IconsaxTwoToneIcon(
                            imageVector = icon,
                            contentDescription = null,
                            primaryColor = LocalContentColor.current,
                            secondaryColor = LocalContentColor.current.copy(alpha = 0.55f),
                            iconSize = 18.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    if (text != null) {
                        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        when (variant) {
            QuantumPrismButtonVariant.PRIMARY -> Button(
                onClick = onClick,
                enabled = enabled,
                modifier = modifier.heightIn(min = 48.dp)
            ) { innerContent() }
            QuantumPrismButtonVariant.SECONDARY -> OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                modifier = modifier.heightIn(min = 48.dp)
            ) { innerContent() }
            QuantumPrismButtonVariant.TERTIARY -> TextButton(
                onClick = onClick,
                enabled = enabled,
                modifier = modifier.heightIn(min = 48.dp)
            ) { innerContent() }
            QuantumPrismButtonVariant.DESTRUCTIVE -> Button(
                onClick = onClick,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = modifier.heightIn(min = 48.dp)
            ) { innerContent() }
        }
    }
}

@Composable
fun NetGateIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color? = null,
    testTag: String? = null
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismIconButton(
            onClick = onClick,
            icon = icon,
            contentDescription = contentDescription,
            modifier = modifier,
            enabled = enabled,
            accent = accent,
            testTag = testTag
        )
    } else {
        LiquidGlassCircleActionButton(
            icon = icon,
            contentDescription = contentDescription ?: "",
            onClick = onClick,
            modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            enabled = enabled,
            accent = accent ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

// =============================================================================
// 2. SWITCHES & TOGGLES
// =============================================================================

/**
 * Quantum Prism custom switch component with midnight-glass track, glacial-cyan thumb,
 * spectral sheen, spring physics, accessible focus border, and 48.dp touch bounds.
 * Honors optional semantic [colors] when provided by feature rows.
 */
@Composable
fun QuantumPrismSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    colors: SwitchColors? = null
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val capsuleWidth = if (compact) 46.dp else 52.dp
    val capsuleHeight = if (compact) 26.dp else 30.dp
    val trackPadding = if (compact) 3.dp else 3.5.dp

    val target = if (checked) 1f else 0f
    val positionSpec = when {
        reducedMotion -> snap<Float>()
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY ->
            MotionTokens.cleanTween(100, effectivePriority, reducedMotion)
        else -> spring(dampingRatio = 0.72f, stiffness = 420f)
    }

    val position by animateFloatAsState(
        targetValue = target,
        animationSpec = positionSpec,
        label = "qpSwitchPosition"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = if (reducedMotion || effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) {
            snap()
        } else {
            spring(dampingRatio = 0.65f, stiffness = 520f)
        },
        label = "qpSwitchPress"
    )

    val customOnTrack = colors?.checkedTrackColor?.takeIf { it != Color.Unspecified && it.alpha > 0.05f }
    val customOffTrack = colors?.uncheckedTrackColor?.takeIf { it != Color.Unspecified && it.alpha > 0.05f }
    val customOffThumb = colors?.uncheckedThumbColor?.takeIf { it != Color.Unspecified && it.alpha > 0.1f }
    val hasSemanticOff = customOffThumb != null && abs(customOffThumb.red - customOffThumb.green) > 0.15f

    val activeCyan = customOnTrack?.copy(alpha = 1f)
        ?: if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val activeViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val glacierBlue = customOnTrack?.copy(alpha = 0.85f)
        ?: if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val disabledAlpha = if (enabled) 1f else 0.42f

    val trackFillTarget = if (checked) {
        activeCyan
    } else {
        when {
            customOffTrack != null && hasSemanticOff -> customOffTrack.copy(alpha = if (isDark) 0.30f else 0.22f)
            isDark -> Color(0xFF1A2438).copy(alpha = 0.90f)
            else -> Color(0xFFD7E2F0).copy(alpha = 0.95f)
        }
    }
    val animatedTrackFill by animateColorAsState(
        targetValue = trackFillTarget,
        animationSpec = MotionTokens.cleanTween(200, effectivePriority, reducedMotion),
        label = "qpSwitchTrackFill"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .toggleable(
                            value = checked,
                            enabled = enabled,
                            role = Role.Switch,
                            interactionSource = interactionSource,
                            indication = ripple(bounded = false, radius = 24.dp),
                            onValueChange = { newVal ->
                                haptics.perform(if (newVal) NetGateHapticCue.TOGGLE_ON else NetGateHapticCue.TOGGLE_OFF)
                                onCheckedChange(newVal)
                            }
                        )
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(
            modifier = Modifier
                .width(capsuleWidth)
                .height(capsuleHeight)
        ) {
            val w = size.width
            val h = size.height
            val pad = trackPadding.toPx()
            val radius = h * 0.5f
            val corner = CornerRadius(radius, radius)

            // 1. Subtle ambient glow on active (suppressed in BATTERY_EFFICIENCY / reduced motion)
            if (position > 0.05f && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY && !reducedMotion) {
                val glowExpand = 1.6.dp.toPx() * position
                drawRoundRect(
                    color = activeCyan.copy(alpha = 0.16f * position * disabledAlpha),
                    topLeft = Offset(-glowExpand, -glowExpand),
                    size = Size(w + glowExpand * 2f, h + glowExpand * 2f),
                    cornerRadius = CornerRadius(radius + glowExpand, radius + glowExpand)
                )
            }

            // 2. Track background (filled cyan->blue when ON, calm slate-indigo when OFF)
            val activeTrackBrush = if (position > 0.05f) {
                Brush.horizontalGradient(
                    colors = listOf(
                        androidx.compose.ui.graphics.lerp(
                            if (isDark) Color(0xFF1A2438) else Color(0xFFD7E2F0),
                            activeCyan,
                            position.coerceIn(0f, 1f)
                        ).copy(alpha = disabledAlpha),
                        androidx.compose.ui.graphics.lerp(
                            if (isDark) Color(0xFF151C2C) else Color(0xFFCAD6E6),
                            glacierBlue,
                            position.coerceIn(0f, 1f)
                        ).copy(alpha = disabledAlpha)
                    )
                )
            } else {
                SolidColor(animatedTrackFill.copy(alpha = animatedTrackFill.alpha * disabledAlpha))
            }
            drawRoundRect(
                brush = activeTrackBrush,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = corner
            )

            // 3. Track border (subtle glacial catch when active, muted slate when off, cyan focus ring)
            val borderBrush = when {
                isFocused -> SolidColor(activeCyan)
                position > 0.05f -> Brush.horizontalGradient(
                    colors = listOf(
                        QuantumPrismCoolIce.copy(alpha = 0.40f * position * disabledAlpha),
                        activeCyan.copy(alpha = 0.45f * position * disabledAlpha)
                    )
                )
                customOffThumb != null && hasSemanticOff -> SolidColor(customOffThumb.copy(alpha = 0.46f * disabledAlpha))
                else -> SolidColor(
                    (if (isDark) Color(0xFF3E5B80) else Color(0xFF94ABC6)).copy(alpha = (if (isDark) 0.48f else 0.55f) * disabledAlpha)
                )
            }
            drawRoundRect(
                brush = borderBrush,
                topLeft = Offset(0.5f, 0.5f),
                size = Size(w - 1f, h - 1f),
                cornerRadius = corner,
                style = Stroke(width = if (isFocused) 2.dp.toPx() else 0.9.dp.toPx())
            )

            // 4. Crisp white/Cool Ice thumb orb
            val thumbDiam = h - pad * 2f
            val thumbRadius = thumbDiam * 0.5f
            val travel = w - pad * 2f - thumbDiam
            val thumbLeft = pad + travel * position

            val stretchX = 2.5.dp.toPx() * pressProgress
            val thumbX = thumbLeft - stretchX * (1f - position)
            val thumbW = thumbDiam + stretchX
            val thumbCorner = CornerRadius(thumbRadius, thumbRadius)

            val thumbBrush = when {
                position > 0.1f -> Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = disabledAlpha),
                        QuantumPrismCoolIce.copy(alpha = disabledAlpha)
                    ),
                    startY = pad,
                    endY = h - pad
                )
                customOffThumb != null && hasSemanticOff -> SolidColor(customOffThumb.copy(alpha = disabledAlpha))
                else -> Brush.verticalGradient(
                    colors = listOf(
                        (if (isDark) Color(0xFFEAF2FC) else Color.White).copy(alpha = disabledAlpha),
                        (if (isDark) Color(0xFFB7C8DF) else Color(0xFFE2EAF4)).copy(alpha = disabledAlpha)
                    ),
                    startY = pad,
                    endY = h - pad
                )
            }

            drawRoundRect(
                brush = thumbBrush,
                topLeft = Offset(thumbX, pad),
                size = Size(thumbW, thumbDiam),
                cornerRadius = thumbCorner
            )
        }
    }
}

// =============================================================================
// 3. CHECKBOXES & RADIO BUTTONS
// =============================================================================

/**
 * Quantum Prism branded Checkbox with dark glass housing, glacial cyan checked gradient,
 * animated checkmark, focus ring, and 48.dp touch target.
 */
@Composable
fun QuantumPrismCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val checkFraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else MotionTokens.cleanTween(200, effectivePriority, reducedMotion),
        label = "qpCheckboxCheck"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = if (reducedMotion || effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) {
            snap()
        } else {
            spring(dampingRatio = 0.70f, stiffness = 550f)
        },
        label = "qpCheckboxPress"
    )

    val activeCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val glacierBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val disabledAlpha = if (enabled) 1f else 0.40f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .scale(pressScale)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Checkbox,
                        interactionSource = interactionSource,
                        indication = ripple(color = activeCyan, radius = 22.dp),
                        onValueChange = { newVal ->
                            haptics.perform(if (newVal) NetGateHapticCue.TOGGLE_ON else NetGateHapticCue.TOGGLE_OFF)
                            onCheckedChange(newVal)
                        }
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val boxSize = size.width
            val corner = CornerRadius(5.5.dp.toPx(), 5.5.dp.toPx())

            if (checkFraction > 0.05f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            activeCyan.copy(alpha = checkFraction * disabledAlpha),
                            glacierBlue.copy(alpha = checkFraction * disabledAlpha)
                        )
                    ),
                    topLeft = Offset.Zero,
                    size = Size(boxSize, boxSize),
                    cornerRadius = corner
                )
            } else {
                drawRoundRect(
                    color = (if (isDark) QuantumPrismMidnightInk else Color.White).copy(alpha = 0.85f * disabledAlpha),
                    topLeft = Offset.Zero,
                    size = Size(boxSize, boxSize),
                    cornerRadius = corner
                )
            }

            val borderBrush = when {
                isFocused -> SolidColor(activeCyan)
                checkFraction > 0.05f -> Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.60f * checkFraction * disabledAlpha),
                        activeCyan.copy(alpha = checkFraction * disabledAlpha)
                    )
                )
                else -> Brush.verticalGradient(
                    listOf(
                        activeCyan.copy(alpha = 0.40f * disabledAlpha),
                        secondaryViolet.copy(alpha = 0.22f * disabledAlpha)
                    )
                )
            }
            drawRoundRect(
                brush = borderBrush,
                topLeft = Offset(0.5f, 0.5f),
                size = Size(boxSize - 1f, boxSize - 1f),
                cornerRadius = corner,
                style = Stroke(width = if (isFocused) 2.dp.toPx() else 1.3.dp.toPx())
            )

            if (checkFraction > 0.05f) {
                val path = Path()
                val p1 = Offset(boxSize * 0.24f, boxSize * 0.50f)
                val p2 = Offset(boxSize * 0.44f, boxSize * 0.70f)
                val p3 = Offset(boxSize * 0.76f, boxSize * 0.32f)

                path.moveTo(p1.x, p1.y)
                if (checkFraction <= 0.5f) {
                    val subFrac = checkFraction / 0.5f
                    val mid = lerpOffset(p1, p2, subFrac)
                    path.lineTo(mid.x, mid.y)
                } else {
                    path.lineTo(p2.x, p2.y)
                    val subFrac = (checkFraction - 0.5f) / 0.5f
                    val end = lerpOffset(p2, p3, subFrac)
                    path.lineTo(end.x, end.y)
                }

                drawPath(
                    path = path,
                    color = (if (isDark) QuantumPrismMidnightInk else Color.White).copy(alpha = disabledAlpha),
                    style = Stroke(
                        width = 2.3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

/**
 * Quantum Prism branded Radio Button with luminous cyan rim, focus ring, and animated center dot.
 */
@Composable
fun QuantumPrismRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val dotRadiusFrac by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = 0.65f,
            stiffness = 550f,
            isReducedMotion = reducedMotion
        ),
        label = "qpRadioDot"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = if (reducedMotion || effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) {
            snap()
        } else {
            spring(dampingRatio = 0.70f, stiffness = 550f)
        },
        label = "qpRadioPress"
    )

    val activeCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val glacierBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val disabledAlpha = if (enabled) 1f else 0.40f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .scale(pressScale)
            .clip(CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        interactionSource = interactionSource,
                        indication = ripple(color = activeCyan, radius = 22.dp),
                        onClick = {
                            haptics.perform(NetGateHapticCue.CHIP_SELECT)
                            onClick()
                        }
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerRadius = size.width * 0.5f - 1.dp.toPx()

            val borderBrush = when {
                isFocused -> SolidColor(activeCyan)
                selected -> Brush.sweepGradient(
                    colors = listOf(activeCyan, glacierBlue, secondaryViolet, activeCyan),
                    center = center
                )
                else -> Brush.verticalGradient(
                    listOf(
                        activeCyan.copy(alpha = 0.38f * disabledAlpha),
                        secondaryViolet.copy(alpha = 0.20f * disabledAlpha)
                    )
                )
            }
            drawCircle(
                brush = borderBrush,
                radius = outerRadius,
                center = center,
                style = Stroke(width = if (isFocused) 2.dp.toPx() else if (selected) 1.6.dp.toPx() else 1.3.dp.toPx())
            )

            if (dotRadiusFrac > 0.05f) {
                val dotRadius = outerRadius * 0.55f * dotRadiusFrac
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeCyan.copy(alpha = disabledAlpha),
                            glacierBlue.copy(alpha = disabledAlpha)
                        ),
                        center = center,
                        radius = dotRadius
                    ),
                    radius = dotRadius,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.70f * dotRadiusFrac * disabledAlpha),
                    radius = dotRadius * 0.35f,
                    center = Offset(center.x - dotRadius * 0.25f, center.y - dotRadius * 0.25f)
                )
            }
        }
    }
}

@Composable
fun NetGateCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled
        )
    } else {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier.minimumInteractiveComponentSize(),
            enabled = enabled
        )
    }
}

@Composable
fun NetGateRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismRadioButton(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled
        )
    } else {
        RadioButton(
            selected = selected,
            onClick = onClick,
            modifier = modifier.minimumInteractiveComponentSize(),
            enabled = enabled
        )
    }
}

// =============================================================================
// 4. TEXT FIELDS & SEARCH FIELDS
// =============================================================================

/**
 * Quantum Prism styled Text Field with translucent midnight-glass container,
 * spectral focused border, and Plus Jakarta Sans typography.
 */
@Composable
fun QuantumPrismTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyleOverride: TextStyle? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    testTag: String? = null
) {
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val glacierBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val errorColor = if (isDark) Color(0xFFFF4D6D) else Color(0xFFC9184A)

    val shape = RoundedCornerShape(16.dp)

    val disabledBorderScale = if (enabled) 1f else 0.42f
    val borderBrush = when {
        isError -> Brush.horizontalGradient(
            listOf(
                errorColor.copy(alpha = disabledBorderScale),
                secondaryViolet.copy(alpha = disabledBorderScale)
            )
        )
        isFocused && enabled -> Brush.horizontalGradient(listOf(primaryCyan, glacierBlue, secondaryViolet))
        else -> Brush.verticalGradient(
            listOf(
                primaryCyan.copy(alpha = (if (isDark) 0.32f else 0.40f) * disabledBorderScale),
                secondaryViolet.copy(alpha = (if (isDark) 0.16f else 0.22f) * disabledBorderScale)
            )
        )
    }

    val borderWidth = if ((isFocused && enabled) || isError) 1.5.dp else 1.dp
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        isDark -> QuantumPrismCoolIce
        else -> QuantumPrismMidnightInk
    }
    val placeholderColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)
        isDark -> QuantumPrismCoolIce.copy(alpha = 0.48f)
        else -> QuantumPrismMidnightInk.copy(alpha = 0.48f)
    }
    val labelColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        isError -> errorColor
        isFocused -> primaryCyan
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val defaultErrorText = stringResource(R.string.qp_text_field_error_default)
    val resolvedErrorText = errorMessage?.takeIf { it.isNotBlank() } ?: defaultErrorText

    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label,
                style = QuantumPrismTypography.labelMedium,
                color = labelColor,
                modifier = Modifier.padding(bottom = 6.dp, start = 4.dp)
            )
        }

        Surface(
            shape = shape,
            color = if (isDark) {
                QuantumPrismMidnightInk.copy(alpha = if (enabled) 0.75f else 0.45f)
            } else {
                Color.White.copy(alpha = if (enabled) 0.90f else 0.55f)
            },
            border = BorderStroke(borderWidth, borderBrush),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(10.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp)
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = textStyleOverride ?: QuantumPrismTypography.bodyLarge,
                            color = placeholderColor,
                            maxLines = maxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        readOnly = readOnly,
                        singleLine = singleLine,
                        minLines = minLines,
                        maxLines = maxLines,
                        visualTransformation = visualTransformation,
                        textStyle = (textStyleOverride ?: QuantumPrismTypography.bodyLarge).copy(color = textColor),
                        cursorBrush = SolidColor(primaryCyan),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        interactionSource = interactionSource,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                if (!label.isNullOrBlank()) {
                                    contentDescription = label
                                }
                                if (isError) {
                                    error(resolvedErrorText)
                                }
                            }
                            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    )
                }

                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    trailingIcon()
                }
            }
        }

        if (isError && errorMessage != null) {
            Text(
                text = errorMessage,
                style = QuantumPrismTypography.labelSmall,
                color = if (enabled) errorColor else errorColor.copy(alpha = 0.45f),
                modifier = Modifier.padding(top = 4.dp, start = 6.dp)
            )
        }
    }
}

/**
 * Quantum Prism Search Field with integrated search icon and >= 48.dp clear button.
 */
@Composable
fun QuantumPrismSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.search_apps_hint),
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null,
    testTag: String = "qp_search_input",
    clearButtonTestTag: String = "clear_search_button"
) {
    val isDark = LocalIsDarkTheme.current
    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val leadingColor = if (enabled) primaryCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)

    QuantumPrismTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = placeholder,
        enabled = enabled,
        singleLine = true,
        leadingIcon = {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                contentDescription = null,
                primaryColor = leadingColor,
                secondaryColor = leadingColor.copy(alpha = 0.50f),
                iconSize = 20.dp
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                val clearTint = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                }
                IconButton(
                    onClick = {
                        if (onClear != null) onClear() else onQueryChange("")
                    },
                    enabled = enabled,
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag(clearButtonTestTag)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                        contentDescription = stringResource(R.string.firewall_screen_cd_clear_search),
                        primaryColor = clearTint,
                        secondaryColor = clearTint.copy(alpha = 0.50f),
                        iconSize = 18.dp
                    )
                }
            }
        },
        testTag = testTag,
        modifier = modifier
    )
}

@Composable
fun NetGateTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyleOverride: TextStyle? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    testTag: String? = null
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            readOnly = readOnly,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            isError = isError,
            errorMessage = errorMessage,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            visualTransformation = visualTransformation,
            textStyleOverride = textStyleOverride,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            testTag = testTag
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            label = label?.let { { Text(it) } },
            placeholder = placeholder?.let { { Text(it) } },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            isError = isError,
            supportingText = if (isError && errorMessage != null) { { Text(errorMessage) } } else null,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            visualTransformation = visualTransformation,
            textStyle = textStyleOverride ?: androidx.compose.material3.LocalTextStyle.current,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
    }
}

@Composable
fun NetGateSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.search_apps_hint),
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null,
    testTag: String = "netgate_search_input"
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismSearchField(
            query = query,
            onQueryChange = onQueryChange,
            modifier = modifier,
            placeholder = placeholder,
            enabled = enabled,
            onClear = onClear,
            testTag = testTag
        )
    } else {
        NetGateTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = placeholder,
            enabled = enabled,
            singleLine = true,
            leadingIcon = {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                    contentDescription = null,
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f),
                    iconSize = 20.dp
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    val clearTint = if (enabled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                    }
                    IconButton(
                        onClick = { if (onClear != null) onClear() else onQueryChange("") },
                        enabled = enabled,
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("clear_search_button")
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                            contentDescription = stringResource(R.string.firewall_screen_cd_clear_search),
                            primaryColor = clearTint,
                            secondaryColor = clearTint.copy(alpha = 0.50f),
                            iconSize = 18.dp
                        )
                    }
                }
            },
            testTag = testTag,
            modifier = modifier
        )
    }
}

// =============================================================================
// 5. DROPDOWNS & SELECTORS
// =============================================================================

/**
 * Quantum Prism Dropdown Menu with midnight glass container, cyan/violet border, and depth.
 */
@Composable
fun QuantumPrismDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val isDark = LocalIsDarkTheme.current
    val menuShape = RoundedCornerShape(18.dp)
    val density = LocalDensity.current
    val yOffsetPx = with(density) { 6.dp.roundToPx() }

    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, yOffsetPx),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = menuShape,
            color = (if (isDark) QuantumPrismMidnightInk else Color.White).copy(alpha = 0.94f),
            border = BorderStroke(
                1.2.dp,
                Brush.verticalGradient(
                    listOf(
                        primaryCyan.copy(alpha = 0.45f),
                        secondaryViolet.copy(alpha = 0.22f)
                    )
                )
            ),
            modifier = modifier
                .widthIn(min = 180.dp, max = 280.dp)
        ) {
            Column(
                modifier = Modifier.padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content
            )
        }
    }
}

/**
 * Dropdown Menu Item with >= 48.dp touch target, smooth hover/selection state, and haptics.
 */
@Composable
fun QuantumPrismDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val itemShape = RoundedCornerShape(12.dp)
    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan

    val itemBg = when {
        selected -> primaryCyan.copy(alpha = if (isDark) 0.18f else 0.12f)
        isFocused && enabled -> primaryCyan.copy(alpha = if (isDark) 0.10f else 0.08f)
        else -> Color.Transparent
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        selected -> primaryCyan
        isDark -> QuantumPrismCoolIce
        else -> QuantumPrismMidnightInk
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(itemShape)
            .background(itemBg)
            .then(
                if (isFocused && enabled) {
                    Modifier.border(2.dp, primaryCyan, itemShape)
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                semanticsSelected = selected
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = primaryCyan),
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            val iconTint = leadingIconTint ?: contentColor
            IconsaxTwoToneIcon(
                imageVector = leadingIcon,
                contentDescription = null,
                primaryColor = iconTint,
                secondaryColor = iconTint.copy(alpha = 0.50f),
                iconSize = 18.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        Text(
            text = text,
            style = QuantumPrismTypography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                contentDescription = null,
                primaryColor = primaryCyan,
                secondaryColor = primaryCyan.copy(alpha = 0.50f),
                iconSize = 16.dp
            )
        }
    }
}

@Composable
fun NetGateDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            content = content
        )
    } else {
        GlassDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            content = content
        )
    }
}

@Composable
fun NetGateDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismDropdownMenuItem(
            text = text,
            onClick = onClick,
            modifier = modifier,
            leadingIcon = leadingIcon,
            leadingIconTint = leadingIconTint,
            selected = selected,
            enabled = enabled
        )
    } else {
        GlassDropdownMenuItem(
            text = text,
            onClick = onClick,
            modifier = modifier,
            leadingIcon = leadingIcon,
            leadingIconTint = leadingIconTint,
            selected = selected,
            enabled = enabled
        )
    }
}

// =============================================================================
// 6. PROGRESS INDICATORS & LOADING STATES
// =============================================================================

/**
 * Quantum Prism Circular Progress Indicator with spectral sweep gradient (Cyan -> Blue -> Violet).
 * Respects [LocalReducedMotion] and [VisualPerformancePriority.BATTERY_EFFICIENCY].
 */
@Composable
fun QuantumPrismCircularProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null, // null for indeterminate
    strokeWidth: Dp = 3.5.dp,
    size: Dp = 36.dp
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val staticMode = reducedMotion || effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY

    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val glacierBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet

    val rotation = if (progress == null && !staticMode) {
        val infiniteTransition = rememberInfiniteTransition(label = "qpCircularProgress")
        val animRotation by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "qpCircularRotation"
        )
        animRotation
    } else {
        45f
    }

    val clampedProgress = progress?.coerceIn(0f, 1f)
    val loadingDescription = if (clampedProgress != null) {
        stringResource(R.string.cd_progress_percent, (clampedProgress * 100f).roundToInt())
    } else {
        stringResource(R.string.cd_loading)
    }

    Canvas(
        modifier = modifier
            .size(size)
            .then(
                if (clampedProgress != null) {
                    Modifier.progressSemantics(clampedProgress)
                } else {
                    Modifier.progressSemantics()
                }
            )
            .semantics { contentDescription = loadingDescription }
    ) {
        val strokePx = strokeWidth.toPx()
        val arcRadius = (this.size.minDimension - strokePx) * 0.5f
        val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)

        // 1. Faint dark glass track
        drawCircle(
            color = (if (isDark) QuantumPrismMidnightInk else Color(0xFFD4E2F4)).copy(alpha = 0.50f),
            radius = arcRadius,
            center = center,
            style = Stroke(width = strokePx)
        )

        // 2. Spectral sweep
        val sweepBrush = Brush.sweepGradient(
            colors = listOf(
                primaryCyan,
                glacierBlue,
                secondaryViolet,
                primaryCyan.copy(alpha = 0.15f)
            ),
            center = center
        )

        if (progress != null) {
            val sweepAngle = (progress.coerceIn(0f, 1f) * 360f)
            drawArc(
                brush = sweepBrush,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        } else {
            val sweepAngle = 270f
            drawArc(
                brush = sweepBrush,
                startAngle = rotation,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Quantum Prism Linear Progress Indicator with glass slot and spectral progress gradient.
 * Respects [LocalReducedMotion] and [VisualPerformancePriority.BATTERY_EFFICIENCY].
 */
@Composable
fun QuantumPrismLinearProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null, // null for indeterminate
    height: Dp = 6.dp
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val staticMode = reducedMotion || effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY

    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val glacierBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet

    val waveOffset = if (progress == null && !staticMode) {
        val infiniteTransition = rememberInfiniteTransition(label = "qpLinearProgress")
        val animOffset by infiniteTransition.animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "qpLinearOffset"
        )
        animOffset
    } else {
        0.25f
    }

    val clampedProgress = progress?.coerceIn(0f, 1f)
    val progressDescription = if (clampedProgress != null) {
        stringResource(R.string.cd_progress_percent, (clampedProgress * 100f).roundToInt())
    } else {
        stringResource(R.string.cd_progress)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height * 0.5f))
            .then(
                if (clampedProgress != null) {
                    Modifier.progressSemantics(clampedProgress)
                } else {
                    Modifier.progressSemantics()
                }
            )
            .semantics { contentDescription = progressDescription }
    ) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(h * 0.5f, h * 0.5f)

        // 1. Dark glass track
        drawRoundRect(
            color = (if (isDark) QuantumPrismMidnightInk else Color(0xFFD4E2F4)).copy(alpha = 0.65f),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = corner
        )

        // 2. Track border
        drawRoundRect(
            color = primaryCyan.copy(alpha = 0.20f),
            topLeft = Offset(0.5f, 0.5f),
            size = Size(w - 1f, h - 1f),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx())
        )

        val progressBrush = Brush.horizontalGradient(
            colors = listOf(primaryCyan, glacierBlue, secondaryViolet)
        )

        if (progress != null) {
            val barW = (w * progress.coerceIn(0f, 1f))
            if (barW > 0f) {
                drawRoundRect(
                    brush = progressBrush,
                    topLeft = Offset.Zero,
                    size = Size(barW, h),
                    cornerRadius = corner
                )
            }
        } else if (staticMode) {
            drawRoundRect(
                brush = progressBrush,
                topLeft = Offset.Zero,
                size = Size(w * 0.5f, h),
                cornerRadius = corner
            )
        } else {
            val beamW = w * 0.40f
            val beamStart = (w * waveOffset).coerceIn(-beamW, w)
            drawRoundRect(
                brush = progressBrush,
                topLeft = Offset(beamStart, 0f),
                size = Size(beamW, h),
                cornerRadius = corner
            )
        }
    }
}

@Composable
fun NetGateCircularProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    strokeWidth: Dp = 3.5.dp,
    size: Dp = 36.dp
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismCircularProgressIndicator(
            modifier = modifier,
            progress = progress,
            strokeWidth = strokeWidth,
            size = size
        )
    } else if (progress != null) {
        CircularProgressIndicator(
            progress = { progress },
            modifier = modifier.size(size),
            strokeWidth = strokeWidth
        )
    } else {
        CircularProgressIndicator(
            modifier = modifier.size(size),
            strokeWidth = strokeWidth
        )
    }
}

@Composable
fun NetGateLinearProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    height: Dp = 6.dp
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismLinearProgressIndicator(
            modifier = modifier,
            progress = progress,
            height = height
        )
    } else if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = modifier
                .fillMaxWidth()
                .height(height)
        )
    } else {
        LinearProgressIndicator(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
        )
    }
}
