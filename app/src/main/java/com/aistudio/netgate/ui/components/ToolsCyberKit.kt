package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.auroraSheenBorder

internal val ToolsNeonCyan = Color(0xFF18E2FF)
internal val ToolsNeonEmerald = Color(0xFF22E58B)
internal val ToolsDarkButtonText = Color(0xFF04131B)

@Composable
internal fun toolsPillSurfaceColor(): Color {
    val isDark = LocalIsDarkTheme.current
    return MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.50f else 0.72f)
}

@Composable
internal fun toolsBorderGradient(
    accent: Color,
    isActive: Boolean,
    hasError: Boolean
): Brush {
    val alpha = if (isActive) 0.88f else 0.62f
    val secondary = MaterialTheme.colorScheme.secondary
    return if (hasError) {
        Brush.linearGradient(listOf(BlockedRed.copy(alpha = 0.85f), accent.copy(alpha = 0.70f)))
    } else {
        Brush.linearGradient(
            listOf(
                accent.copy(alpha = alpha),
                secondary.copy(alpha = alpha * 0.90f)
            )
        )
    }
}

/**
 * Clean Tools card shell matching the NetGate theme glass surface with thin cyan-to-emerald
 * perimeter border, circular icon badge, and optional trailing header control.
 */
@Composable
internal fun ToolsMockupCardShell(
    title: String,
    description: String,
    accent: Color,
    isActive: Boolean,
    hasError: Boolean,
    cardTestTag: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconSlot: (@Composable () -> Unit)? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalIsDarkTheme.current
    val borderBrush = toolsBorderGradient(accent = accent, isActive = isActive, hasError = hasError)

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val cardShape = RoundedCornerShape(18.dp)

    FrostedSurface(
        shape = cardShape,
        tintColor = null,
        borderAccent = if (hasError) BlockedRed.copy(alpha = 0.72f) else accent.copy(alpha = 0.62f),
        borderBrushOverride = if (isAurora) null else borderBrush,
        glowAccent = if (isActive) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraSheenBorder(
                        shape = cardShape,
                        accentTint = accent
                    )
                } else {
                    Modifier
                }
            )
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (iconSlot != null) {
                        iconSlot()
                        Spacer(modifier = Modifier.width(10.dp))
                    } else if (icon != null) {
                        if (isAurora) {
                            AuroraBubbleOrb(
                                diameter = 44.dp,
                                isActive = isActive,
                                accentGlow = accent
                            ) {
                                AuroraAnimatedIcon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = accent,
                                    animate = isActive,
                                    pulseHalo = isActive,
                                    size = 20.dp
                                )
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    IconsaxTwoToneIcon(
                                        imageVector = icon,
                                        contentDescription = null,
                iconSize = 20.dp,
                                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (headerTrailing != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    headerTrailing()
                }
            }
            content()
        }
    }
}

/**
 * Roomy 44dp rounded pill text input matching the NetGate glass UI (`[ Host  1.1.1.1 ]`).
 */
@Composable
internal fun ToolsCompactInputPill(
    value: String,
    onValueChange: (String) -> Unit,
    prefix: String,
    placeholder: String,
    accent: Color,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor = when {
        isError -> BlockedRed.copy(alpha = 0.85f)
        focused -> accent.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Surface(
        shape = CircleShape,
        color = toolsPillSurfaceColor(),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (prefix.isNotEmpty()) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.84f),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = if (prefix.isNotEmpty()) "$prefix: $placeholder" else placeholder }
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                )
            }
        }
    }
}

/**
 * Segmented pill capsule matching `[ Auto | IPv4 | IPv6 ]`.
 */
@Composable
internal fun <T> ToolsCompactSegmentedCapsule(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    testTagFor: (T) -> String,
    accent: Color,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    equalWidthItems: Boolean = false
) {
    Surface(
        shape = CircleShape,
        color = toolsPillSurfaceColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
        modifier = modifier.height(42.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .then(if (equalWidthItems) Modifier.weight(1f) else Modifier)
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) accent.copy(alpha = 0.22f) else Color.Transparent
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = labelFor(option)
                            this.selected = isSelected
                        }
                        .clickable(role = Role.Tab) { onSelect(option) }
                        .padding(horizontal = 9.dp)
                        .testTag(testTagFor(option))
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

/**
 * Vivid glowing cyan or emerald pill button with crisp dark text.
 */
@Composable
internal fun ToolsVibrantActionPill(
    label: String,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "toolsVibrantPress"
    )

    val contentColor = if (accent.luminance() > 0.5f) ToolsDarkButtonText else Color.White

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = contentColor,
            disabledContainerColor = accent.copy(alpha = 0.45f),
            disabledContentColor = contentColor.copy(alpha = 0.72f)
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .height(44.dp)
            .semantics { contentDescription = label }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.5.sp, maxFontSize = 13.sp, stepSize = 0.5.sp)
        )
    }
}

@Composable
internal fun ToolsMockupStatusChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    Surface(
        shape = CircleShape,
        color = if (filled) accent.copy(alpha = 0.24f) else accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
            .height(32.dp)
            .semantics(mergeDescendants = true) { contentDescription = label }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
