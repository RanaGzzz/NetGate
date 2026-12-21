package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.filterNotifications
import com.aistudio.netgate.data.model.formatRelativeNotificationTime
import com.aistudio.netgate.data.model.groupNotificationsByDay
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.BlurEngine.expressiveLiquidTouch
import com.aistudio.netgate.ui.theme.EmeraldDeep
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalBackdropLiquidState
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalOverlayLiquidState
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentOrigin
import io.eyram.iconsax.R as IconsaxR
import java.text.DateFormat
import java.util.Date

internal data class NotificationSeverityColors(
    val accent: Color,
    val container: Color,
    val iconResId: Int
)

@Composable
internal fun resolveSeverityColors(
    severity: AppNotificationSeverity,
    isDark: Boolean
): NotificationSeverityColors = when (severity) {
    AppNotificationSeverity.CRITICAL -> NotificationSeverityColors(
        accent = if (isDark) BlockedRedBright else MaterialTheme.colorScheme.error,
        container = (if (isDark) BlockedRed else MaterialTheme.colorScheme.error).copy(
            alpha = if (isDark) 0.16f else 0.12f
        ),
        iconResId = IconsaxR.drawable.twotone_danger
    )
    AppNotificationSeverity.WARNING -> NotificationSeverityColors(
        accent = if (isDark) WarningAmber else androidx.compose.ui.graphics.lerp(
            WarningAmber,
            MaterialTheme.colorScheme.onSurface,
            0.32f
        ),
        container = WarningAmber.copy(alpha = if (isDark) 0.16f else 0.14f),
        iconResId = IconsaxR.drawable.twotone_warning_2
    )
    AppNotificationSeverity.INFO -> NotificationSeverityColors(
        accent = if (isDark) WifiAccent else WifiAccentDeep,
        container = (if (isDark) WifiAccent else WifiAccentDeep).copy(
            alpha = if (isDark) 0.15f else 0.12f
        ),
        iconResId = IconsaxR.drawable.twotone_info_circle
    )
    AppNotificationSeverity.SUCCESS -> NotificationSeverityColors(
        accent = if (isDark) EmeraldPrimary else EmeraldDeep,
        container = EmeraldPrimary.copy(alpha = if (isDark) 0.16f else 0.12f),
        iconResId = IconsaxR.drawable.twotone_tick_circle
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterSheet(
    notifications: List<AppNotification>,
    unreadCount: Int,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onNavigateAction: (AppNotification) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 12.dp, bottom = 6.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
                NotificationCenterContent(
                    notifications = notifications,
                    unreadCount = unreadCount,
                    onMarkRead = onMarkRead,
                    onMarkAllRead = onMarkAllRead,
                    onClearRead = onClearRead,
                    onDeleteNotification = onDeleteNotification,
                    onNavigateAction = { item ->
                        onDismiss()
                        onNavigateAction(item)
                    },
                    onDismiss = onDismiss
                )
            }
        }
    }
}

/**
 * Reusable Notification Center screen body (hosted inside [NotificationCenterSheet] and
 * directly testable under Robolectric Compose tests).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NotificationCenterContent(
    notifications: List<AppNotification>,
    unreadCount: Int,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onNavigateAction: (AppNotification) -> Unit,
    onDismiss: () -> Unit,
    nowMillis: Long = System.currentTimeMillis()
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    var selectedCategory by remember { mutableStateOf<AppNotificationCategory?>(null) }
    var unreadOnly by remember { mutableStateOf(false) }
    var selectedDetail by remember { mutableStateOf<AppNotification?>(null) }

    val filtered = remember(notifications, selectedCategory, unreadOnly) {
        filterNotifications(notifications, selectedCategory, unreadOnly)
    }
    val sections = remember(filtered, nowMillis) {
        groupNotificationsByDay(filtered, nowMillis = nowMillis)
    }
    val readCount = remember(notifications) { notifications.count { it.isRead } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .testTag("notification_center_screen")
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.notifications_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("notification_header_unread_pill")
                        ) {
                            Text(
                                text = stringResource(R.string.notifications_unread_count, unreadCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("close_notifications_button")
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                    contentDescription = stringResource(R.string.cd_close_notifications),
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    iconSize = 22.dp
                )
            }
        }

        // Bulk actions row
        AnimatedVisibility(visible = unreadCount > 0 || readCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onMarkAllRead,
                    enabled = unreadCount > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mark_all_notifications_read")
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_square),
                        contentDescription = null,
                        primaryColor = if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        secondaryColor = (if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.4f),
                        iconSize = 16.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.notifications_mark_all_read),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onClearRead,
                    enabled = readCount > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("clear_read_notifications")
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                        contentDescription = null,
                        primaryColor = if (readCount > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        iconSize = 16.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.notifications_clear_read),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (readCount > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }

        // Category + Unread-only filter row
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item(key = "unread_toggle") {
                NotificationFilterChip(
                    label = stringResource(R.string.notifications_filter_unread),
                    selected = unreadOnly,
                    onClick = { unreadOnly = !unreadOnly },
                    modifier = Modifier.testTag("notifications_filter_unread")
                )
            }
            item(key = "cat_all") {
                NotificationFilterChip(
                    label = stringResource(R.string.notifications_filter_all),
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    modifier = Modifier.testTag("notifications_filter_all")
                )
            }
            items(AppNotificationCategory.entries, key = { it.name }) { category ->
                NotificationFilterChip(
                    label = category.label,
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = if (selectedCategory == category) null else category },
                    modifier = Modifier.testTag("notifications_filter_${category.name.lowercase()}")
                )
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            thickness = 1.dp
        )

        if (sections.isEmpty()) {
            NotificationEmptyState(
                isFiltered = selectedCategory != null || unreadOnly,
                onResetFilters = {
                    selectedCategory = null
                    unreadOnly = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("notifications_list"),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                sections.forEach { section ->
                    item(key = "header_${section.group.name}") {
                        Text(
                            text = section.group.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                                .testTag("notifications_group_${section.group.name.lowercase()}")
                        )
                    }
                    items(section.items, key = { it.id }) { item ->
                        NotificationItemCard(
                            notification = item,
                            nowMillis = nowMillis,
                            reducedMotion = reducedMotion,
                            onClick = {
                                if (!item.isRead) onMarkRead(item.id)
                                selectedDetail = item.copy(isRead = true)
                            },
                            modifier = Modifier.then(
                                if (reducedMotion) Modifier else Modifier.animateItem()
                            )
                        )
                    }
                }
            }
        }
    }

    selectedDetail?.let { detail ->
        NotificationDetailDialog(
            notification = detail,
            onNavigate = {
                selectedDetail = null
                onNavigateAction(detail)
            },
            onDelete = {
                selectedDetail = null
                onDeleteNotification(detail.id)
            },
            onDismiss = { selectedDetail = null }
        )
    }
}

@Composable
private fun NotificationFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.72f)
        },
        animationSpec = tween(180),
        label = "notif_chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
        animationSpec = tween(180),
        label = "notif_chip_border"
    )
    val textColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    FrostedSurface(
        shape = RoundedCornerShape(999.dp),
        tintColor = bgColor,
        borderAccent = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f) else borderColor,
        elevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .expressiveLiquidTouch()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun NotificationItemCard(
    notification: AppNotification,
    nowMillis: Long,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colors = resolveSeverityColors(notification.severity, isDark)
    val borderAccent by animateColorAsState(
        targetValue = if (!notification.isRead) {
            colors.accent.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        },
        animationSpec = tween(if (reducedMotion) 0 else 200),
        label = "notif_card_border"
    )

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = borderAccent,
        glowAccent = if (!notification.isRead) colors.accent else null,
        elevation = if (!notification.isRead) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("notification_item_${notification.id}")
            .semantics {
                contentDescription = "${notification.severity.label}, ${notification.title}, " +
                    if (notification.isRead) "Read" else "Unread"
            }
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Severity icon container
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.container)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = colors.iconResId),
                    contentDescription = notification.severity.label,
                    primaryColor = colors.accent,
                    secondaryColor = colors.accent.copy(alpha = 0.45f),
                    iconSize = 20.dp
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (notification.isRead) 0.78f else 1f
                        ),
                        fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("notification_unread_dot_${notification.id}")
                        )
                    }
                    Text(
                        text = formatRelativeNotificationTime(notification.displayTimestamp, nowMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Category pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.8f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = notification.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Severity badge (distinct from read/unread dot)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.container)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = notification.severity.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (notification.occurrenceCount > 1) {
                        Text(
                            text = "×${notification.occurrenceCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    if (notification.hasAction) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = notification.actionType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                                contentDescription = null,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                iconSize = 13.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationEmptyState(
    isFiltered: Boolean,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .testTag("notifications_empty_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_notification_status),
                contentDescription = null,
                primaryColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                iconSize = 32.dp
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.notifications_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isFiltered) {
                stringResource(R.string.notifications_empty_filtered_subtitle)
            } else {
                stringResource(R.string.notifications_empty_subtitle)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (isFiltered) {
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onResetFilters,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.notifications_show_all))
            }
        }
    }
}

@Composable
private fun NotificationDetailDialog(
    notification: AppNotification,
    onNavigate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val colors = resolveSeverityColors(notification.severity, isDark)
    val formattedTimestamp = remember(notification.displayTimestamp) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(notification.displayTimestamp))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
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
                shape = RoundedCornerShape(24.dp),
                borderAccent = colors.accent.copy(alpha = 0.5f),
                glowAccent = colors.accent,
                pressFeedback = false,
                diagnosticsSurfaceType = VisualBlurSurfaceType.DIALOG,
                elevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("notification_detail_dialog")
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.container)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = colors.iconResId),
                            contentDescription = notification.severity.label,
                            primaryColor = colors.accent,
                            secondaryColor = colors.accent.copy(alpha = 0.45f),
                            iconSize = 22.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = notification.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formattedTimestamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.container)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = notification.severity.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = notification.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (notification.occurrenceCount > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.notifications_occurrence_count,
                                    notification.occurrenceCount
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = notification.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(18.dp))

                if (notification.hasAction) {
                    Button(
                        onClick = onNavigate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("notification_detail_action_button")
                    ) {
                        Text(text = notification.actionType.label)
                        Spacer(Modifier.width(6.dp))
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                            contentDescription = null,
                            primaryColor = MaterialTheme.colorScheme.onPrimary,
                            secondaryColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f),
                            iconSize = 16.dp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("notification_detail_delete_button")
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_delete),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("notification_detail_close_button")
                    ) {
                        Text(stringResource(R.string.notifications_close))
                    }
                }
            }
        }
        }
    }
}
