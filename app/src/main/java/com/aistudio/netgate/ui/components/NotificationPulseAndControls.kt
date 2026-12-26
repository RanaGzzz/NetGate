package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.NotificationAwayDigest
import com.aistudio.netgate.data.model.NotificationPulseBucket
import com.aistudio.netgate.data.model.NotificationZenState
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.BlurEngine.expressiveLiquidTouch
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalBackdropLiquidState
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalOverlayLiquidState
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentOrigin
import io.eyram.iconsax.R as IconsaxR
import kotlin.math.sin

/**
 * Interactive 24-hour Time-Machine Pulse Strip.
 * Tap or drag horizontally across bars to filter the timeline to that exact hour.
 */
@Composable
internal fun NotificationPulseStrip(
    buckets: List<NotificationPulseBucket>,
    selectedHourIndex: Int?,
    onSelectHour: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (buckets.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val maxTotal = remember(buckets) { buckets.maxOf { it.totalCount }.coerceAtLeast(1) }
    val selectedBucket = selectedHourIndex?.let { idx -> buckets.getOrNull(idx) }
    val critColor = if (isDark) BlockedRedBright else MaterialTheme.colorScheme.error
    val warnColor = WarningAmber
    val infoColor = if (isDark) WifiAccent else WifiAccentDeep
    val idleBarColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = if (selectedBucket != null) infoColor.copy(alpha = 0.34f) else null,
        enableBackdropBlur = true,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = modifier
            .fillMaxWidth()
            .testTag("notifications_pulse_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
                        contentDescription = null,
                        primaryColor = infoColor,
                        secondaryColor = infoColor.copy(alpha = 0.45f),
                        iconSize = 14.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (selectedBucket != null) {
                            "${selectedBucket.hourLabel} • ${selectedBucket.totalCount} event${if (selectedBucket.totalCount == 1) "" else "s"}"
                        } else {
                            "24h Signal Pulse"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selectedBucket != null) infoColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (selectedBucket != null) {
                    Surface(
                        shape = CircleShape,
                        color = infoColor.copy(alpha = if (isDark) 0.16f else 0.12f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onSelectHour(null) }
                            .testTag("notifications_pulse_clear")
                    ) {
                        Text(
                            text = "All 24h",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = infoColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Drag to scrub",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                        maxLines = 1
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .pointerInput(buckets.size, selectedHourIndex) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width) * buckets.size)
                                .toInt()
                                .coerceIn(0, buckets.lastIndex)
                            onSelectHour(if (selectedHourIndex == idx) null else idx)
                        }
                    }
                    .pointerInput(buckets.size) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val idx = ((change.position.x / size.width) * buckets.size)
                                .toInt()
                                .coerceIn(0, buckets.lastIndex)
                            onSelectHour(idx)
                        }
                    }
            ) {
                val count = buckets.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * 0.56f).coerceAtLeast(3.dp.toPx())
                val minBarHeight = 3.dp.toPx()
                val usableHeight = size.height - 2.dp.toPx()

                buckets.forEachIndexed { idx, bucket ->
                    val xCenter = slotWidth * (idx + 0.5f)
                    val left = xCenter - barWidth / 2f
                    val isSelected = selectedHourIndex == idx
                    val dimmed = selectedHourIndex != null && !isSelected
                    val alphaScale = if (dimmed) 0.30f else 1f

                    if (isSelected) {
                        drawRoundRect(
                            color = infoColor.copy(alpha = if (isDark) 0.16f else 0.14f),
                            topLeft = Offset(slotWidth * idx + 1f, 0f),
                            size = Size(slotWidth - 2f, size.height),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }

                    if (bucket.totalCount == 0) {
                        drawRoundRect(
                            color = idleBarColor.copy(alpha = idleBarColor.alpha * alphaScale),
                            topLeft = Offset(left, size.height - minBarHeight),
                            size = Size(barWidth, minBarHeight),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    } else {
                        val totalHeight = (usableHeight * (bucket.totalCount.toFloat() / maxTotal.toFloat()))
                            .coerceAtLeast(minBarHeight * 2f)
                        var currentBottom = size.height
                        val segments = listOf(
                            bucket.infoCount to infoColor,
                            bucket.warningCount to warnColor,
                            bucket.criticalCount to critColor
                        ).filter { it.first > 0 }

                        segments.forEach { (segCount, segColor) ->
                            val segHeight = (totalHeight * (segCount.toFloat() / bucket.totalCount.toFloat()))
                                .coerceAtLeast(2.dp.toPx())
                            drawRoundRect(
                                color = segColor.copy(alpha = (if (isSelected) 1f else 0.85f) * alphaScale),
                                topLeft = Offset(left, (currentBottom - segHeight).coerceAtLeast(0f)),
                                size = Size(barWidth, segHeight.coerceAtMost(currentBottom)),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                            currentBottom -= segHeight
                        }
                    }
                }
            }

            // Minimal axis markers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buckets.first().hourLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                Text(
                    text = buckets[buckets.size / 2].hourLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                Text(
                    text = "Now",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                )
            }
        }
    }
}

/**
 * "While You Were Away" calm Liquid Glass briefing card with health aura ring.
 */
@Composable
internal fun NotificationAwayDigestCard(
    digest: NotificationAwayDigest,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = when (digest.worstSeverity) {
        AppNotificationSeverity.CRITICAL -> if (isDark) BlockedRedBright else MaterialTheme.colorScheme.error
        AppNotificationSeverity.WARNING -> WarningAmber
        else -> EmeraldPrimary
    }
    val shieldIcon = when (digest.worstSeverity) {
        AppNotificationSeverity.CRITICAL -> IconsaxR.drawable.twotone_shield_slash
        AppNotificationSeverity.WARNING -> IconsaxR.drawable.twotone_shield
        else -> IconsaxR.drawable.twotone_shield_tick
    }

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = accent.copy(alpha = 0.28f),
        enableBackdropBlur = true,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = modifier
            .fillMaxWidth()
            .testTag("notifications_away_digest_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassIconOrb(
                icon = ImageVector.vectorResource(id = shieldIcon),
                contentDescription = null,
                accent = accent,
                size = 38.dp,
                iconSize = 18.dp,
                glowEnabled = false
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WHILE YOU WERE AWAY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    ),
                    color = accent
                )
                Text(
                    text = digest.headline,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = digest.summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("notifications_digest_dismiss")
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                    contentDescription = "Dismiss digest",
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    iconSize = 18.dp
                )
            }
        }
    }
}

/**
 * Pinned "Active Now" shelf for unresolved critical alerts or user-pinned items.
 */
@Composable
internal fun NotificationActiveShelf(
    items: List<AppNotification>,
    onOpenItem: (AppNotification) -> Unit,
    onQuickAction: (AppNotification) -> Unit,
    onUnpinOrAck: (AppNotification) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val policy = LocalAnimationPolicy.current
    val reducedMotion = LocalReducedMotion.current || !policy.canAnimate
    val pulseProgress = rememberLifecycleMotionProgress(
        active = !reducedMotion && policy.infiniteAnimationsEnabled,
        durationMillis = 2200,
        label = "active_incident_pulse"
    ).value

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notifications_active_shelf"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "ACTIVE NOW (${items.size})",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = if (isDark) BlockedRedBright else MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(start = 6.dp)
        )

        items.take(3).forEach { item ->
            val colors = resolveSeverityColors(item.severity, isDark)
            FrostedSurface(
                shape = RoundedCornerShape(16.dp),
                borderAccent = colors.accent.copy(alpha = 0.40f),
                enableBackdropBlur = true,
                publishDiagnostics = false,
                pressFeedback = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenItem(item) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(16.dp)) {
                        Canvas(modifier = Modifier.size(16.dp)) {
                            val ringWave = if (reducedMotion) 0.5f else (0.5f + 0.5f * sin(pulseProgress * 2f * Math.PI).toFloat())
                            drawCircle(
                                color = colors.accent.copy(alpha = 0.25f + 0.20f * ringWave),
                                radius = size.minDimension * (0.38f + 0.12f * ringWave),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            drawCircle(
                                color = colors.accent,
                                radius = 3.2.dp.toPx()
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.hasAction) {
                        Surface(
                            shape = CircleShape,
                            color = colors.accent.copy(alpha = if (isDark) 0.20f else 0.14f),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { onQuickAction(item) }
                        ) {
                            Text(
                                text = "Fix",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onUnpinOrAck(item) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                            contentDescription = "Acknowledge incident",
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            secondaryColor = colors.accent.copy(alpha = 0.45f),
                            iconSize = 18.dp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Sleek Tactical Minimalist Liquid Glass search bar for filtering by app, domain, or keyword.
 */
@Composable
internal fun NotificationSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.78f),
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("notifications_search_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                contentDescription = null,
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                secondaryColor = WifiAccent.copy(alpha = 0.45f),
                iconSize = 18.dp
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search alerts, domains, or apps…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notifications_search_input")
                )
            }
            IconButton(
                onClick = {
                    if (query.isNotEmpty()) onQueryChange("") else onClose()
                },
                modifier = Modifier.size(48.dp)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                    contentDescription = if (query.isNotEmpty()) "Clear search" else "Close search",
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    iconSize = 18.dp
                )
            }
        }
    }
}

/**
 * Floating tactile Liquid Glass Undo pill displayed after deletes or snoozes.
 */
@Composable
internal fun NotificationUndoToastPill(
    message: String?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showUndoAction: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDark) Color(0xFF141C25).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f),
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.28f else 0.90f),
                        WifiAccent.copy(alpha = 0.48f)
                    )
                )
            ),
            shadowElevation = 6.dp,
            modifier = Modifier.testTag("notifications_undo_toast")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showUndoAction) {
                    Surface(
                        shape = CircleShape,
                        color = WifiAccent.copy(alpha = if (isDark) 0.22f else 0.14f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .expressiveLiquidTouch()
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onUndo)
                            .testTag("notifications_undo_button")
                    ) {
                        Text(
                            text = "Undo",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isDark) WifiAccent else WifiAccentDeep,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                        contentDescription = "Dismiss",
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        iconSize = 16.dp
                    )
                }
            }
        }
    }
}

/**
 * "Zen Firewall" Quiet Hours, Auto-Digest, and per-category mute settings dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotificationZenSettingsDialog(
    zenState: NotificationZenState,
    onUpdateZenState: (NotificationZenState) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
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
                borderAccent = WifiAccent.copy(alpha = 0.40f),
                pressFeedback = false,
                diagnosticsSurfaceType = VisualBlurSurfaceType.DIALOG,
                elevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("notifications_zen_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassIconOrb(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting),
                            contentDescription = null,
                            accent = WifiAccent,
                            size = 42.dp,
                            iconSize = 20.dp,
                            glowEnabled = false
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Zen Firewall Rules",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Silence noise while critical threats always break through.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Quiet Hours Toggle + Hour window steppers
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f),
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Quiet Hours",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Hide routine info updates during sleep",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                NetGateSwitch(
                                    checked = zenState.quietHoursEnabled,
                                    onCheckedChange = {
                                        onUpdateZenState(zenState.copy(quietHoursEnabled = it))
                                    },
                                    compact = true
                                )
                            }
                            if (zenState.quietHoursEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HourStepperPill(
                                        label = "Start",
                                        hour = zenState.quietStartHour,
                                        onStep = { delta ->
                                            val next = (zenState.quietStartHour + delta + 24) % 24
                                            onUpdateZenState(zenState.copy(quietStartHour = next))
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    HourStepperPill(
                                        label = "End",
                                        hour = zenState.quietEndHour,
                                        onStep = { delta ->
                                            val next = (zenState.quietEndHour + delta + 24) % 24
                                            onUpdateZenState(zenState.copy(quietEndHour = next))
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Auto-Digest toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Digest Info Events",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Show only Warning & Critical alerts unless toggled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        NetGateSwitch(
                            checked = zenState.autoDigestLowSeverity,
                            onCheckedChange = {
                                onUpdateZenState(zenState.copy(autoDigestLowSeverity = it))
                            },
                            compact = true
                        )
                    }

                    // Mute categories
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Mute Categories",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AppNotificationCategory.entries.forEach { category ->
                                val muted = category in zenState.mutedCategories
                                val bg by animateColorAsState(
                                    targetValue = if (muted) {
                                        BlockedRed.copy(alpha = if (isDark) 0.22f else 0.14f)
                                    } else {
                                        if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)
                                    },
                                    label = "zen_cat_bg"
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = bg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (muted) BlockedRed.copy(alpha = 0.48f) else {
                                            if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.07f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            val next = if (muted) {
                                                zenState.mutedCategories - category
                                            } else {
                                                zenState.mutedCategories + category
                                            }
                                            onUpdateZenState(zenState.copy(mutedCategories = next))
                                        }
                                ) {
                                    Text(
                                        text = if (muted) "${category.label} (Muted)" else category.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (muted) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (muted) {
                                            if (isDark) BlockedRedBright else MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassPillButton(
                            text = "Reset",
                            isPrimary = false,
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                onUpdateZenState(
                                    zenState.copy(
                                        quietHoursEnabled = false,
                                        autoDigestLowSeverity = false,
                                        mutedCategories = emptySet()
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassPillButton(
                            text = "Done",
                            isPrimary = true,
                            accent = WifiAccent,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourStepperPill(
    label: String,
    hour: Int,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val formatted = when {
        hour == 0 -> "12 AM"
        hour < 12 -> "$hour AM"
        hour == 12 -> "12 PM"
        else -> "${hour - 12} PM"
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { onStep(-1) }, modifier = Modifier.size(48.dp)) {
                Text("-", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = { onStep(1) }, modifier = Modifier.size(48.dp)) {
                Text("+", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
