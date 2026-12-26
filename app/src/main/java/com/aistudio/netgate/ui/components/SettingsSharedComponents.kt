package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.auroraSheenBorder
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors
import java.util.Locale

private val SettingsCardCorner = 18.dp

@Composable
internal fun SettingsSectionHeader(
    title: String,
    icon: ImageVector
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .padding(bottom = 8.dp)
    ) {
        IconsaxTwoToneIcon(
            imageVector = icon,
            contentDescription = null,
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            iconSize = 16.dp,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
internal fun SettingsIconBadge(
    icon: ImageVector,
    accent: Color
) {
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(accent.copy(alpha = if (isAurora) 0.18f else 0.14f))
            .then(
                if (isAurora) {
                    Modifier.auroraSheenBorder(
                        shape = RoundedCornerShape(9.dp),
                        strokeWidth = 0.85.dp,
                        accentTint = accent
                    )
                } else {
                    Modifier
                }
            )
    ) {
        IconsaxTwoToneIcon(
            imageVector = icon,
            contentDescription = null,
            primaryColor = accent,
            secondaryColor = accent.copy(alpha = 0.5f),
            iconSize = 17.dp,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
internal fun SettingsStatusPill(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = modifier
            .widthIn(max = 112.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            ),
            color = accent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun SettingsCardDivider() {
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val isDark = LocalIsDarkTheme.current
    val dividerColor = if (isQuantumPrism) {
        resolveQuantumPrismSurfaceColors(
            level = QuantumPrismSurfaceLevel.PANEL,
            isDark = isDark
        ).dividerColor
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
    }
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = dividerColor
    )
}

@Composable
internal fun SettingsNavigationCard(
    title: String,
    summary: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconAccent: Color = MaterialTheme.colorScheme.primary,
    statusLabel: String? = null,
    statusAccent: Color = iconAccent
) {
    val haptics = LocalNetGateHaptics.current
    FrostedSurface(
        shape = RoundedCornerShape(SettingsCardCorner),
        surfaceLevel = QuantumPrismSurfaceLevel.CARD,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = {
                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                    onClick()
                })
                .heightIn(min = 60.dp)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                SettingsIconBadge(icon = icon, accent = iconAccent)
                Spacer(modifier = Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (!statusLabel.isNullOrBlank()) {
                    SettingsStatusPill(label = statusLabel, accent = statusAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                    contentDescription = "Open $title",
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    iconSize = 20.dp,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun SettingsAccordionCard(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    headerModifier: Modifier = Modifier,
    iconAccent: Color = MaterialTheme.colorScheme.primary,
    tintColor: Color? = null,
    borderAccent: Color? = null,
    statusLabel: String? = null,
    statusAccent: Color = iconAccent,
    statusModifier: Modifier = Modifier,
    summaryModifier: Modifier = Modifier,
    expandContentDescription: String = if (expanded) "Collapse $title" else "Expand $title",
    content: @Composable ColumnScope.() -> Unit
) {
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalNetGateHaptics.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = 0.85f,
            stiffness = Spring.StiffnessMedium,
            isReducedMotion = reducedMotion
        ),
        label = "accordionChevron_$title"
    )

    FrostedSurface(
        shape = RoundedCornerShape(SettingsCardCorner),
        surfaceLevel = QuantumPrismSurfaceLevel.PANEL,
        tintColor = tintColor,
        borderAccent = borderAccent,
        glowAccent = borderAccent,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = headerModifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onToggleExpand()
                    }
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    SettingsIconBadge(icon = icon, accent = iconAccent)
                    Spacer(modifier = Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                lineHeight = 18.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = summaryModifier
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    if (!statusLabel.isNullOrBlank()) {
                        SettingsStatusPill(
                            label = statusLabel,
                            accent = statusAccent,
                            modifier = statusModifier
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                        contentDescription = expandContentDescription,
                iconSize = 20.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = MotionTokens.cleanTween(200, effectivePriority, reducedMotion)
                ) + fadeIn(
                    animationSpec = MotionTokens.cleanTween(180, effectivePriority, reducedMotion)
                ),
                exit = shrinkVertically(
                    animationSpec = MotionTokens.cleanTween(180, effectivePriority, reducedMotion)
                ) + fadeOut(
                    animationSpec = MotionTokens.cleanTween(140, effectivePriority, reducedMotion)
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCardDivider()
                    content()
                }
            }
        }
    }
}

@Composable
internal fun CompactSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: ImageVector? = null,
    expandedDescription: String? = null
) {
    var infoExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (icon != null) {
                    SettingsIconBadge(
                        icon = icon,
                        accent = if (checked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (expandedDescription != null) {
                IconButton(
                    onClick = { infoExpanded = !infoExpanded },
                    modifier = Modifier.size(48.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                        contentDescription = if (infoExpanded) "Hide $title info" else "Show $title info",
                iconSize = 17.dp,
                        primaryColor = if (infoExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        },
                        secondaryColor = (if (infoExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        }).copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(10.dp))
            }
            val switchHaptics = LocalNetGateHaptics.current
            NetGateSwitch(
                checked = checked,
                onCheckedChange = { next ->
                    switchHaptics.performToggle(next)
                    onCheckedChange(next)
                },
                compact = true,
                modifier = Modifier.testTag(testTag)
            )
        }

        val effectivePriority = LocalEffectivePerformancePriority.current
        val reducedMotion = LocalReducedMotion.current
        if (expandedDescription != null) {
            AnimatedVisibility(
                visible = infoExpanded,
                enter = expandVertically(MotionTokens.cleanTween<IntSize>(180, effectivePriority, reducedMotion)) +
                    fadeIn(MotionTokens.cleanTween(160, effectivePriority, reducedMotion)),
                exit = shrinkVertically(MotionTokens.cleanTween<IntSize>(150, effectivePriority, reducedMotion)) +
                    fadeOut(MotionTokens.cleanTween(130, effectivePriority, reducedMotion))
            ) {
                Text(
                    text = expandedDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                )
            }
        }
    }
}
