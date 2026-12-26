package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationActionType
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.formatIncidentReport
import com.aistudio.netgate.data.model.formatRelativeNotificationTime
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalBackdropLiquidState
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalOverlayLiquidState
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import kotlin.math.sin
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentOrigin
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Compact 3-chip severity counter strip (Critical, Warnings, Info) acting as quick toggles.
 */
@Composable
internal fun NotificationSeverityStrip(
    criticalCount: Int,
    warningCount: Int,
    infoCount: Int,
    selectedSeverity: AppNotificationSeverity?,
    onToggleSeverity: (AppNotificationSeverity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SeverityCounterPill(
            label = "Critical",
            count = criticalCount,
            accent = if (isDark) BlockedRedBright else MaterialTheme.colorScheme.error,
            selected = selectedSeverity == AppNotificationSeverity.CRITICAL,
            onClick = { onToggleSeverity(AppNotificationSeverity.CRITICAL) },
            modifier = Modifier
                .weight(1f)
                .testTag("notifications_severity_critical")
        )
        SeverityCounterPill(
            label = "Warnings",
            count = warningCount,
            accent = WarningAmber,
            selected = selectedSeverity == AppNotificationSeverity.WARNING,
            onClick = { onToggleSeverity(AppNotificationSeverity.WARNING) },
            modifier = Modifier
                .weight(1f)
                .testTag("notifications_severity_warning")
        )
        SeverityCounterPill(
            label = "Info",
            count = infoCount,
            accent = if (isDark) WifiAccent else WifiAccentDeep,
            selected = selectedSeverity == AppNotificationSeverity.INFO,
            onClick = { onToggleSeverity(AppNotificationSeverity.INFO) },
            modifier = Modifier
                .weight(1f)
                .testTag("notifications_severity_info")
        )
    }
}

@Composable
private fun SeverityCounterPill(
    label: String,
    count: Int,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            accent.copy(alpha = if (isDark) 0.18f else 0.14f)
        } else if (isDark) {
            accent.copy(alpha = 0.08f)
        } else {
            Color.White.copy(alpha = 0.72f)
        },
        animationSpec = tween(180),
        label = "severity_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            accent.copy(alpha = 0.52f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "severity_pill_border"
    )

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(5.dp))
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = if (selected) 0.30f else 0.18f)
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * Signal Timeline row with glowing vertical rail, colored node orb, pointer notch,
 * swipe-right to mark read, swipe-left to delete, and inline quick-action pills.
 */
@Composable
internal fun NotificationTimelineItemRow(
    notification: AppNotification,
    nowMillis: Long,
    isFirstInSection: Boolean,
    isLastInSection: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onQuickAction: () -> Unit,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onSnooze: ((Long) -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val policy = LocalAnimationPolicy.current
    val colors = resolveSeverityColors(notification.severity, isDark)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(notification.id) { Animatable(0f) }
    val swipeThresholdPx = with(density) { 84.dp.toPx() }
    val maxSwipePx = with(density) { 128.dp.toPx() }
    val shouldBreathe = !reducedMotion &&
        policy.infiniteAnimationsEnabled &&
        !notification.isRead &&
        notification.severity == AppNotificationSeverity.CRITICAL
    val breatheProgress = rememberLifecycleMotionProgress(
        active = shouldBreathe,
        durationMillis = 2400,
        label = "critical_orb_breathe"
    ).value

    val compactActionLabel = when (notification.actionType) {
        AppNotificationActionType.OPEN_VPN -> "Reconnect VPN"
        AppNotificationActionType.OPEN_FIREWALL -> "Firewall"
        AppNotificationActionType.OPEN_DNS -> "DNS"
        AppNotificationActionType.OPEN_WEBSITES -> "Blocklist"
        AppNotificationActionType.OPEN_DPI_BYPASS -> "DPI Bypass"
        AppNotificationActionType.OPEN_SYSTEM_PERFORMANCE -> "System"
        AppNotificationActionType.OPEN_HOTSPOT -> "Hotspot"
        AppNotificationActionType.OPEN_DATA_USAGE -> "Inspect"
        AppNotificationActionType.OPEN_WIFI -> "Wi-Fi"
        AppNotificationActionType.OPEN_SPEED_TEST -> "Speed Test"
        AppNotificationActionType.OPEN_DIAGNOSTICS -> "Logs"
        AppNotificationActionType.OPEN_SETTINGS -> "Settings"
        AppNotificationActionType.OPEN_PERMISSION_SETTINGS -> "Permissions"
        else -> notification.actionType.label
    }

    val railStrokeColor = if (isDark) {
        colors.accent.copy(alpha = 0.42f)
    } else {
        colors.accent.copy(alpha = 0.50f)
    }
    val railBaseColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.12f)
    }
    val notchFill = if (isDark) {
        Color(0xFF1A222B).copy(alpha = 0.90f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }
    val notchBorder = if (!notification.isRead) {
        colors.accent.copy(alpha = 0.55f)
    } else {
        colors.accent.copy(alpha = 0.28f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        // Left timeline rail + glowing severity node orb
        Box(
            modifier = Modifier
                .width(42.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val cx = size.width / 2f
                val orbCenterY = 28.dp.toPx()
                val orbRadius = 18.dp.toPx()
                if (!isFirstInSection) {
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(railBaseColor, railStrokeColor),
                            startY = 0f,
                            endY = (orbCenterY - orbRadius).coerceAtLeast(0f)
                        ),
                        start = Offset(cx, 0f),
                        end = Offset(cx, (orbCenterY - orbRadius).coerceAtLeast(0f)),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
                if (!isLastInSection) {
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(railStrokeColor, railBaseColor),
                            startY = orbCenterY + orbRadius,
                            endY = size.height
                        ),
                        start = Offset(cx, orbCenterY + orbRadius),
                        end = Offset(cx, size.height),
                        strokeWidth = 1.6.dp.toPx()
                    )
                }
            }

            Box(modifier = Modifier.padding(top = 10.dp), contentAlignment = Alignment.Center) {
                if (shouldBreathe) {
                    Canvas(modifier = Modifier.size(44.dp)) {
                        val wave = 0.5f + 0.5f * sin(breatheProgress * 2f * Math.PI).toFloat()
                        drawCircle(
                            color = colors.accent.copy(alpha = 0.16f + 0.20f * wave),
                            radius = size.minDimension * (0.40f + 0.10f * wave),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }
                LiquidGlassIconOrb(
                    icon = ImageVector.vectorResource(id = colors.iconResId),
                    contentDescription = notification.severity.label,
                    accent = colors.accent,
                    size = 36.dp,
                    iconSize = 17.dp,
                    glowEnabled = !notification.isRead
                )
            }
        }

        // Tiny speech-bubble pointer notch bridging the orb to the frosted card
        Canvas(
            modifier = Modifier
                .width(10.dp)
                .height(56.dp)
        ) {
            val midY = 28.dp.toPx()
            val halfH = 6.dp.toPx()
            val path = Path().apply {
                moveTo(size.width, midY - halfH)
                lineTo(2.dp.toPx(), midY)
                lineTo(size.width, midY + halfH)
                close()
            }
            drawPath(path, color = notchFill, style = Fill)
            val edge = Path().apply {
                moveTo(size.width, midY - halfH)
                lineTo(2.dp.toPx(), midY)
                lineTo(size.width, midY + halfH)
            }
            drawPath(edge, color = notchBorder, style = Stroke(width = 1.dp.toPx()))
        }

        // Swipeable timeline event card
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            val dragX = offsetX.value
            if (abs(dragX) > 4f) {
                val isSwipeRead = dragX > 0f
                val bg = if (isSwipeRead) {
                    EmeraldPrimary.copy(alpha = 0.24f)
                } else {
                    BlockedRed.copy(alpha = 0.24f)
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(bg, RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp),
                    contentAlignment = if (isSwipeRead) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(
                                id = if (isSwipeRead) IconsaxR.drawable.twotone_tick_circle else IconsaxR.drawable.twotone_trash
                            ),
                            contentDescription = null,
                            primaryColor = if (isSwipeRead) EmeraldPrimary else BlockedRedBright,
                            secondaryColor = if (isSwipeRead) EmeraldPrimary.copy(alpha = 0.55f) else BlockedRed.copy(alpha = 0.55f),
                            iconSize = 18.dp
                        )
                        Text(
                            text = if (isSwipeRead) "Read" else "Delete",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSwipeRead) EmeraldPrimary else BlockedRedBright
                        )
                    }
                }
            }

            val draggableModifier = Modifier.draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    scope.launch {
                        val next = (offsetX.value + delta).coerceIn(-maxSwipePx, maxSwipePx)
                        offsetX.snapTo(next)
                    }
                },
                onDragStopped = {
                    val settled = offsetX.value
                    when {
                        settled >= swipeThresholdPx -> {
                            if (!notification.isRead) onMarkRead()
                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                        }
                        settled <= -swipeThresholdPx -> {
                            onDelete()
                            offsetX.snapTo(0f)
                        }
                        else -> {
                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                        }
                    }
                }
            )

            LiquidGlassAccentCard(
                accent = colors.accent,
                shape = RoundedCornerShape(20.dp),
                showLeftGlowBar = false,
                emphasized = !notification.isRead,
                enableBackdropBlur = true,
                publishDiagnostics = false,
                onClick = onClick,
                modifier = Modifier
                    .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                    .then(if (reducedMotion) Modifier else draggableModifier)
                    .testTag("notification_item_${notification.id}")
                    .semantics {
                        contentDescription = "${notification.severity.label}, ${notification.title}, " +
                            if (notification.isRead) "Read" else "Unread"
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = notification.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(
                                alpha = if (notification.isRead) 0.80f else 1f
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatRelativeNotificationTime(notification.displayTimestamp, nowMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        if (!notification.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (notification.severity == AppNotificationSeverity.CRITICAL) {
                                            colors.accent
                                        } else {
                                            WifiAccent
                                        }
                                    )
                                    .testTag("notification_unread_dot_${notification.id}")
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = notification.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (notification.isRead) 0.78f else 0.96f
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (notification.hasAction) {
                            Surface(
                                shape = CircleShape,
                                color = colors.accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.42f)),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = onQuickAction)
                                    .semantics { contentDescription = notification.actionType.label }
                            ) {
                                Text(
                                    text = compactActionLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.70f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.14f else 0.75f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onClick)
                        ) {
                            Text(
                                text = "Details",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        if (onSnooze != null) {
                            Surface(
                                shape = CircleShape,
                                color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f),
                                border = BorderStroke(
                                    0.75.dp,
                                    if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { onSnooze(3_600_000L) }
                            ) {
                                Text(
                                    text = "1h",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (onTogglePin != null && isPinned) {
                            Text(
                                text = "Pinned",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = WifiAccent
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        if (notification.occurrenceCount > 1) {
                            Text(
                                text = "×${notification.occurrenceCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NotificationDetailDialog(
    notification: AppNotification,
    onNavigate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    networkSnapshot: String = "",
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onSnooze: ((Long) -> Unit)? = null,
    onCopiedReport: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val context = LocalContext.current
    val colors = resolveSeverityColors(notification.severity, isDark)
    val dateFmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val firstSeenText = remember(notification.createdAt) { dateFmt.format(Date(notification.createdAt)) }
    val lastSeenText = remember(notification.displayTimestamp) { dateFmt.format(Date(notification.displayTimestamp)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ApplyLiquidGlassDialogBackdropBlur()
        val dialogFill = rememberLiquidGlassPanelBaseColor(isDialog = true)
            .copy(alpha = if (isDark) 0.94f else 0.97f)
        val clearedBackdropOrigin = remember { mutableStateOf(Offset.Unspecified) }
        val clearedContentOrigin = remember { mutableStateOf(Offset.Unspecified) }
        CompositionLocalProvider(
            LocalBackdropLiquidState provides null,
            LocalOverlayLiquidState provides null,
            LocalNativeBackdropBlurHolder provides null,
            LocalNativeBackdropLayer provides null,
            LocalNativeContentLayer provides null,
            LocalNativeBackdropOrigin provides clearedBackdropOrigin,
            LocalNativeContentOrigin provides clearedContentOrigin
        ) {
            FrostedSurface(
                shape = RoundedCornerShape(28.dp),
                tintColor = dialogFill,
                borderAccent = colors.accent.copy(alpha = 0.52f),
                glowAccent = colors.accent,
                pressFeedback = false,
                diagnosticsSurfaceType = VisualBlurSurfaceType.DIALOG,
                elevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("notification_detail_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassIconOrb(
                            icon = ImageVector.vectorResource(id = colors.iconResId),
                            contentDescription = notification.severity.label,
                            accent = colors.accent,
                            size = 46.dp,
                            iconSize = 22.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = notification.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = lastSeenText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = colors.container,
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = notification.severity.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.14f else 0.80f))
                        ) {
                            Text(
                                text = notification.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (notification.occurrenceCount > 1) {
                            Surface(
                                shape = CircleShape,
                                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.notifications_occurrence_count,
                                        notification.occurrenceCount
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Forensic Evidence Snapshot Bento row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassBentoTile(
                            label = "First Seen",
                            value = firstSeenText,
                            accent = colors.accent,
                            modifier = Modifier.weight(1f)
                        )
                        if (networkSnapshot.isNotBlank()) {
                            LiquidGlassBentoTile(
                                label = "State",
                                value = networkSnapshot,
                                accent = WifiAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.60f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.10f else 0.70f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = notification.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Pin / Snooze / Copy Forensic Report action strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onTogglePin != null) {
                            LiquidGlassPillButton(
                                text = if (isPinned) "Unpin" else "Pin",
                                onClick = onTogglePin,
                                accent = WifiAccent,
                                isPrimary = isPinned,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (onSnooze != null) {
                            LiquidGlassPillButton(
                                text = "Snooze 1h",
                                onClick = { onSnooze(3_600_000L) },
                                accent = WarningAmber,
                                isPrimary = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        LiquidGlassPillButton(
                            text = "Copy",
                            onClick = {
                                val report = formatIncidentReport(notification, networkSnapshot)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("NetGate Incident", report))
                                onCopiedReport?.invoke()
                            },
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            isPrimary = false,
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notification_copy_report_button")
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    if (notification.hasAction) {
                        LiquidGlassPillButton(
                            text = notification.actionType.label,
                            onClick = onNavigate,
                            accent = colors.accent,
                            isPrimary = true,
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notification_detail_action_button")
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassPillButton(
                            text = stringResource(R.string.notifications_delete),
                            onClick = onDelete,
                            accent = BlockedRed,
                            isPrimary = false,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notification_detail_delete_button")
                        )
                        LiquidGlassPillButton(
                            text = stringResource(R.string.notifications_close),
                            onClick = onDismiss,
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            isPrimary = false,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notification_detail_close_button")
                        )
                    }
                }
            }
        }
    }
}
