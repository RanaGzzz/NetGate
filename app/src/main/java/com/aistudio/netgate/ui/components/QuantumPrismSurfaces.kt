package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.EmeraldDeep
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.QuantumPrismNotificationSeverity
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import com.aistudio.netgate.ui.theme.resolveQuantumPrismNotificationColors
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors
import io.eyram.iconsax.R as IconsaxR

/**
 * Reusable Quantum Prism card surface wrapping [FrostedSurface] at [QuantumPrismSurfaceLevel.CARD].
 * Provides translucent midnight glass, subtle cyan edge illumination, restrained violet reflection,
 * clear visual hierarchy (title, metadata, body, actions), and accessible disabled/interactive states.
 */
@Composable
fun QuantumPrismCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    metadata: String? = null,
    leadingIcon: ImageVector? = null,
    leadingContentDescription: String? = null,
    accent: Color? = null,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(22.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reduceTransparency by rememberReduceTransparencyState()
    val colors = resolveQuantumPrismSurfaceColors(
        level = QuantumPrismSurfaceLevel.CARD,
        isDark = isDark,
        accent = accent,
        emphasized = emphasized && enabled,
        enabled = enabled,
        batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
        reduceTransparency = reduceTransparency
    )

    val cardModifier = modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) {
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .clickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick
                    )
                    .semantics {
                        if (!enabled) disabled()
                    }
            } else if (!enabled) {
                Modifier.semantics { disabled() }
            } else {
                Modifier
            }
        )

    FrostedSurface(
        modifier = cardModifier,
        shape = shape,
        surfaceLevel = QuantumPrismSurfaceLevel.CARD,
        tintColor = if (!enabled) colors.fillTop else null,
        borderAccent = if (enabled) accent else accent?.copy(alpha = 0.28f),
        glowAccent = if (emphasized && enabled) (accent ?: colors.edgeGlowColor) else null,
        elevation = if (emphasized && enabled) 3.dp else 0.dp,
        pressFeedback = onClick != null && enabled
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (title != null || subtitle != null || metadata != null || leadingIcon != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        val iconTint = (accent ?: colors.actionColor).let {
                            if (enabled) it else it.copy(alpha = 0.42f)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(iconTint.copy(alpha = if (isDark) 0.14f else 0.11f))
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = leadingIcon,
                                contentDescription = leadingContentDescription,
                                primaryColor = iconTint,
                                secondaryColor = iconTint.copy(alpha = 0.50f),
                                iconSize = 20.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.titleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.bodyColor,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!metadata.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = metadata,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            content()

            if (actions != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

/**
 * Theme-adaptive NetGate card wrapper that delegates to [QuantumPrismCard] only when
 * `QUANTUM_PRISM` is active and preserves standard [FrostedSurface] rendering otherwise.
 */
@Composable
fun NetGateCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    metadata: String? = null,
    leadingIcon: ImageVector? = null,
    leadingContentDescription: String? = null,
    accent: Color? = null,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(22.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismCard(
            modifier = modifier,
            title = title,
            subtitle = subtitle,
            metadata = metadata,
            leadingIcon = leadingIcon,
            leadingContentDescription = leadingContentDescription,
            accent = accent,
            emphasized = emphasized,
            enabled = enabled,
            shape = shape,
            contentPadding = contentPadding,
            onClick = onClick,
            actions = actions,
            content = content
        )
        return
    }

    val titleColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    }
    val bodyColor = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    }
    val effectiveModifier = modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) {
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .semantics { if (!enabled) disabled() }
            } else if (!enabled) {
                Modifier.semantics { disabled() }
            } else {
                Modifier
            }
        )

    FrostedSurface(
        modifier = effectiveModifier,
        shape = shape,
        borderAccent = accent?.copy(alpha = if (enabled) 0.32f else 0.14f),
        glowAccent = if (emphasized && enabled) accent else null,
        elevation = if (emphasized && enabled) 2.dp else 0.dp,
        pressFeedback = onClick != null && enabled
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (title != null || subtitle != null || metadata != null || leadingIcon != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        val iconColor = (accent ?: MaterialTheme.colorScheme.primary).let {
                            if (enabled) it else it.copy(alpha = 0.42f)
                        }
                        IconsaxTwoToneIcon(
                            imageVector = leadingIcon,
                            contentDescription = leadingContentDescription,
                            primaryColor = iconColor,
                            secondaryColor = iconColor.copy(alpha = 0.50f),
                            iconSize = 22.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = titleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = bodyColor,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!metadata.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = metadata,
                            style = MaterialTheme.typography.labelSmall,
                            color = bodyColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            content()
            if (actions != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

/**
 * Quiet integrated Quantum Prism panel container for grouped controls and metadata sections.
 */
@Composable
fun QuantumPrismPanel(
    modifier: Modifier = Modifier,
    header: String? = null,
    trailingHeaderBadge: String? = null,
    accent: Color? = null,
    shape: Shape = RoundedCornerShape(20.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reduceTransparency by rememberReduceTransparencyState()
    val panelColors = resolveQuantumPrismSurfaceColors(
        level = QuantumPrismSurfaceLevel.PANEL,
        isDark = isDark,
        accent = accent,
        batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
        reduceTransparency = reduceTransparency
    )

    FrostedSurface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        surfaceLevel = QuantumPrismSurfaceLevel.PANEL,
        borderAccent = accent,
        elevation = 0.dp,
        pressFeedback = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (header != null || trailingHeaderBadge != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (header != null) {
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = panelColors.actionColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!trailingHeaderBadge.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = panelColors.actionColor.copy(alpha = if (isDark) 0.14f else 0.10f),
                            border = BorderStroke(0.8.dp, panelColors.borderTop)
                        ) {
                            Text(
                                text = trailingHeaderBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = panelColors.actionColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                QuantumPrismPanelDivider()
            }
            content()
        }
    }
}

/**
 * Theme-adaptive panel wrapper delegating to [QuantumPrismPanel] only under Quantum Prism.
 */
@Composable
fun NetGatePanel(
    modifier: Modifier = Modifier,
    header: String? = null,
    trailingHeaderBadge: String? = null,
    accent: Color? = null,
    shape: Shape = RoundedCornerShape(20.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismPanel(
            modifier = modifier,
            header = header,
            trailingHeaderBadge = trailingHeaderBadge,
            accent = accent,
            shape = shape,
            contentPadding = contentPadding,
            content = content
        )
        return
    }

    FrostedSurface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        borderAccent = accent?.copy(alpha = 0.25f),
        elevation = 0.dp,
        pressFeedback = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (header != null || trailingHeaderBadge != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (header != null) {
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!trailingHeaderBadge.isNullOrBlank()) {
                        Text(
                            text = trailingHeaderBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f))
            }
            content()
        }
    }
}

@Composable
fun QuantumPrismPanelDivider(
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val color = if (isQuantumPrism) {
        resolveQuantumPrismSurfaceColors(
            level = QuantumPrismSurfaceLevel.PANEL,
            isDark = isDark
        ).dividerColor
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
    }
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        color = color
    )
}

/**
 * Deeper Quantum Prism glass container for modal bottom sheets, wrapping [FrostedSheetContainer]
 * with consistent header hierarchy, optional drag handle, and accessible close action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuantumPrismBottomSheetContainer(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    sheetState: SheetState? = null,
    showDragHandle: Boolean = true,
    onCloseClick: (() -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val surfaceColors = resolveQuantumPrismSurfaceColors(
        level = QuantumPrismSurfaceLevel.ELEVATED_OVERLAY,
        isDark = isDark,
        accent = accentColor
    )
    FrostedSheetContainer(
        modifier = modifier,
        accentColor = accentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showDragHandle) {
                FrostedSheetDragHandle(sheetState = sheetState)
            }
            if (title != null || subtitle != null || onCloseClick != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = surfaceColors.titleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceColors.bodyColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onCloseClick != null) {
                        IconButton(
                            onClick = onCloseClick,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                contentDescription = stringResource(id = R.string.cd_dismiss_notification),
                                primaryColor = surfaceColors.metaColor,
                                secondaryColor = surfaceColors.metaColor.copy(alpha = 0.45f),
                                iconSize = 22.dp
                            )
                        }
                    }
                }
            }
            content()
        }
    }
}

/**
 * Deeper Quantum Prism glass alert/confirmation dialog wrapping [FrostedAlertDialog].
 */
@Composable
fun QuantumPrismDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    dismissLabel: String? = null,
    onDismissButtonClick: (() -> Unit)? = null,
    destructiveConfirm: Boolean = false,
    confirmEnabled: Boolean = true,
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    properties: DialogProperties = DialogProperties(),
    content: (@Composable () -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val overlayColors = resolveQuantumPrismSurfaceColors(
        level = QuantumPrismSurfaceLevel.ELEVATED_OVERLAY,
        isDark = isDark,
        accent = accentColor
    )

    FrostedAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        accentColor = accentColor,
        titleContentColor = if (isQuantumPrism) overlayColors.titleColor else MaterialTheme.colorScheme.onSurface,
        textContentColor = if (isQuantumPrism) overlayColors.bodyColor else MaterialTheme.colorScheme.onSurfaceVariant,
        properties = properties,
        icon = if (icon != null) {
            {
                val iconTint = if (isQuantumPrism) {
                    accentColor
                } else {
                    MaterialTheme.colorScheme.primary
                }
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                    primaryColor = iconTint,
                    secondaryColor = iconTint.copy(alpha = 0.48f),
                    iconSize = 28.dp
                )
            }
        } else {
            null
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = if (body != null || content != null) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (body != null) {
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (content != null) {
                        content()
                    }
                }
            }
        } else {
            null
        },
        dismissButton = if (dismissLabel != null) {
            {
                if (isQuantumPrism) {
                    QuantumPrismButton(
                        onClick = onDismissButtonClick ?: onDismissRequest,
                        variant = QuantumPrismButtonVariant.TERTIARY,
                        text = dismissLabel
                    )
                } else {
                    TextButton(onClick = onDismissButtonClick ?: onDismissRequest) {
                        Text(dismissLabel)
                    }
                }
            }
        } else {
            null
        },
        confirmButton = {
            if (isQuantumPrism) {
                QuantumPrismButton(
                    onClick = onConfirm,
                    variant = if (destructiveConfirm) {
                        QuantumPrismButtonVariant.DESTRUCTIVE
                    } else {
                        QuantumPrismButtonVariant.PRIMARY
                    },
                    enabled = confirmEnabled,
                    text = confirmLabel
                )
            } else {
                TextButton(
                    onClick = onConfirm,
                    enabled = confirmEnabled
                ) {
                    Text(confirmLabel)
                }
            }
        }
    )
}

/**
 * Distinct, accessible Quantum Prism notification banner supporting [SUCCESS], [WARNING], [ERROR],
 * and [INFO] semantic states with readable labels and optional action/dismiss controls.
 */
@Composable
fun QuantumPrismNotificationBanner(
    severity: QuantumPrismNotificationSeverity,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val reduceTransparency by rememberReduceTransparencyState()
    val colors = resolveQuantumPrismNotificationColors(
        severity = severity,
        isDark = isDark,
        reduceTransparency = reduceTransparency
    )
    val (iconResId, defaultIconCd) = when (severity) {
        QuantumPrismNotificationSeverity.SUCCESS -> IconsaxR.drawable.twotone_tick_circle to "Success status"
        QuantumPrismNotificationSeverity.WARNING -> IconsaxR.drawable.twotone_warning_2 to "Warning status"
        QuantumPrismNotificationSeverity.ERROR -> IconsaxR.drawable.twotone_danger to "Error status"
        QuantumPrismNotificationSeverity.INFO -> IconsaxR.drawable.twotone_info_circle to "Information status"
    }
    val shape = RoundedCornerShape(18.dp)

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = shape,
        surfaceLevel = QuantumPrismSurfaceLevel.CARD,
        tintColor = colors.containerFillTop,
        borderAccent = colors.accent,
        glowAccent = null,
        elevation = 1.dp,
        pressFeedback = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = if (onDismiss != null) 4.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.badgeFill)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = iconResId),
                    contentDescription = defaultIconCd,
                    primaryColor = colors.indicatorColor,
                    secondaryColor = colors.indicatorColor.copy(alpha = 0.45f),
                    iconSize = 20.dp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.bodyColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onActionClick)
                        .padding(horizontal = 4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.badgeFill,
                        border = BorderStroke(1.dp, colors.borderTop)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.badgeTextColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                        contentDescription = stringResource(id = R.string.cd_dismiss_notification),
                        primaryColor = colors.bodyColor,
                        secondaryColor = colors.bodyColor.copy(alpha = 0.45f),
                        iconSize = 19.dp
                    )
                }
            }
        }
    }
}

/**
 * Theme-adaptive notification banner delegating to [QuantumPrismNotificationBanner] when
 * Quantum Prism is selected and using standard theme colors on existing themes.
 */
@Composable
fun NetGateNotificationBanner(
    severity: QuantumPrismNotificationSeverity,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismNotificationBanner(
            severity = severity,
            title = title,
            message = message,
            modifier = modifier,
            actionLabel = actionLabel,
            onActionClick = onActionClick,
            onDismiss = onDismiss
        )
        return
    }

    val isDark = LocalIsDarkTheme.current
    val (accent, iconResId) = when (severity) {
        QuantumPrismNotificationSeverity.SUCCESS ->
            (if (isDark) EmeraldPrimary else EmeraldDeep) to IconsaxR.drawable.twotone_tick_circle
        QuantumPrismNotificationSeverity.WARNING ->
            WarningAmber to IconsaxR.drawable.twotone_warning_2
        QuantumPrismNotificationSeverity.ERROR ->
            (if (isDark) BlockedRedBright else BlockedRed) to IconsaxR.drawable.twotone_danger
        QuantumPrismNotificationSeverity.INFO ->
            (if (isDark) WifiAccent else WifiAccentDeep) to IconsaxR.drawable.twotone_info_circle
    }

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(18.dp),
        borderAccent = accent.copy(alpha = 0.35f),
        pressFeedback = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = if (onDismiss != null) 4.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = iconResId),
                contentDescription = null,
                primaryColor = accent,
                secondaryColor = accent.copy(alpha = 0.48f),
                iconSize = 22.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                TextButton(
                    onClick = onActionClick,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(actionLabel, color = accent)
                }
            }
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                        contentDescription = stringResource(id = R.string.cd_dismiss_notification),
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        iconSize = 19.dp
                    )
                }
            }
        }
    }
}
