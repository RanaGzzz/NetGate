package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.NotificationTimelineEntry
import com.aistudio.netgate.data.model.formatBurstDuration
import com.aistudio.netgate.data.model.formatRelativeNotificationTime
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WifiAccent
import io.eyram.iconsax.R as IconsaxR

/**
 * Expandable Smart Incident Thread card folding related bursts into one glowing story bubble.
 * Unfolds smoothly into a mini step-by-step sub-timeline with vertical connector dots.
 */
@Composable
internal fun NotificationThreadTimelineRow(
    thread: NotificationTimelineEntry.Thread,
    nowMillis: Long,
    isFirstInSection: Boolean,
    isLastInSection: Boolean,
    onOpenItem: (AppNotification) -> Unit,
    onMarkAllInThreadRead: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colors = resolveSeverityColors(thread.highestSeverity, isDark)
    var expanded by remember(thread.key) { mutableStateOf(false) }
    val hasUnread = thread.unreadCount > 0

    val railStrokeColor = colors.accent.copy(alpha = if (isDark) 0.44f else 0.52f)
    val railBaseColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
    val notchFill = if (isDark) Color(0xFF1A222B).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f)
    val notchBorder = colors.accent.copy(alpha = if (hasUnread) 0.55f else 0.28f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        // Left timeline rail + stacked orb badge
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

            Box(modifier = Modifier.padding(top = 10.dp)) {
                LiquidGlassIconOrb(
                    icon = ImageVector.vectorResource(id = colors.iconResId),
                    contentDescription = "${thread.items.size} grouped alerts",
                    accent = colors.accent,
                    size = 36.dp,
                    iconSize = 17.dp,
                    glowEnabled = hasUnread
                )
                Surface(
                    shape = CircleShape,
                    color = colors.accent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${thread.items.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.Black
                        )
                    }
                }
            }
        }

        // Pointer notch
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

        // Expandable thread card
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            LiquidGlassAccentCard(
                accent = colors.accent,
                shape = RoundedCornerShape(20.dp),
                showLeftGlowBar = false,
                emphasized = hasUnread,
                enableBackdropBlur = true,
                publishDiagnostics = false,
                onClick = { expanded = !expanded },
                modifier = Modifier.testTag("notification_thread_${thread.key}")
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
                            text = thread.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatRelativeNotificationTime(thread.latestTimestamp, nowMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                            contentDescription = if (expanded) "Collapse thread" else "Expand thread",
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            secondaryColor = colors.accent.copy(alpha = 0.5f),
                            iconSize = 16.dp,
                            modifier = Modifier.graphicsLayer { rotationZ = if (expanded) 180f else 0f }
                        )
                    }

                    Spacer(Modifier.height(3.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                            border = BorderStroke(0.75.dp, colors.accent.copy(alpha = 0.34f))
                        ) {
                            Text(
                                text = "${thread.items.size} events • ${formatBurstDuration(thread.durationMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (hasUnread) {
                            Surface(
                                shape = CircleShape,
                                color = WifiAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onMarkAllInThreadRead() }
                            ) {
                                Text(
                                    text = "Mark ${thread.unreadCount} read",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = WifiAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(170)) + fadeOut(tween(140))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            thread.items.forEachIndexed { idx, step ->
                                val stepColors = resolveSeverityColors(step.severity, isDark)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f)
                                        )
                                        .clickable { onOpenItem(step) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("notification_item_${step.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(stepColors.accent)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = step.title,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (step.isRead) FontWeight.Medium else FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = step.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${idx + 1}/${thread.items.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
