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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens

internal val ToolsNeonCyan = Color(0xFF18E2FF)
internal val ToolsNeonEmerald = Color(0xFF22E58B)
internal val ToolsDarkPillFill = Color(0xFF0B131E)
internal val ToolsDarkButtonText = Color(0xFF04131B)

internal fun toolsBorderGradient(
    accent: Color,
    isActive: Boolean,
    hasError: Boolean
): Brush {
    val alpha = if (isActive) 0.88f else 0.62f
    return if (hasError) {
        Brush.linearGradient(listOf(BlockedRed.copy(alpha = 0.85f), accent.copy(alpha = 0.70f)))
    } else {
        Brush.linearGradient(
            listOf(
                ToolsNeonCyan.copy(alpha = alpha),
                ToolsNeonEmerald.copy(alpha = alpha * 0.90f)
            )
        )
    }
}

/**
 * Clean Cyber Slate mockup card shell matching the approved Option 1 screenshot:
 * - Thin cyan-to-emerald glowing perimeter border
 * - Crisp title + concise 1-line subtitle (no bulky left icon circle or Ready clutter)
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
    headerTrailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val borderBrush = toolsBorderGradient(accent = accent, isActive = isActive, hasError = hasError)

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        tintColor = Color(0xFF0D1520).copy(alpha = 0.78f),
        borderAccent = if (hasError) BlockedRed.copy(alpha = 0.72f) else accent.copy(alpha = 0.62f),
        borderBrushOverride = borderBrush,
        glowAccent = if (isActive) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                ),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
 * Compact 38dp dark rounded pill text input matching the mockup (`[ Host  1.1.1.1 ]`).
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
        color = ToolsDarkPillFill.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (prefix.isNotEmpty()) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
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
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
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
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                )
            }
        }
    }
}

/**
 * Compact segmented pill capsule matching `[ Auto | IPv4 | IPv6 ]` in the mockup.
 */
@Composable
internal fun <T> ToolsCompactSegmentedCapsule(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    testTagFor: (T) -> String,
    accent: Color,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
        modifier = modifier.height(38.dp)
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
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) accent.copy(alpha = 0.22f) else Color.Transparent
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 8.dp)
                        .testTag(testTagFor(option))
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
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
 * Vivid glowing cyan or emerald pill button with crisp dark text matching the mockup.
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

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = ToolsDarkButtonText,
            disabledContainerColor = accent.copy(alpha = 0.45f),
            disabledContentColor = ToolsDarkButtonText.copy(alpha = 0.72f)
        ),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 0.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .height(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.5.sp, maxFontSize = 12.5.sp, stepSize = 0.5.sp)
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
            .semantics(mergeDescendants = true) {}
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
