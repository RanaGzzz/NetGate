package com.aistudio.netgate.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.filterNotifications
import com.aistudio.netgate.data.model.groupNotificationsByDay
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.BlurEngine.expressiveLiquidTouch
import com.aistudio.netgate.ui.theme.EmeraldDeep
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.QuantumPrismAmbientBackdrop
import com.aistudio.netgate.ui.theme.QuantumPrismNotificationSeverity
import com.aistudio.netgate.ui.theme.QuantumPrismSection
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.resolveQuantumPrismNotificationColors
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.aistudio.netgate.data.model.NotificationCenterPrefs
import com.aistudio.netgate.data.model.NotificationTimelineEntry
import com.aistudio.netgate.data.model.NotificationZenState
import com.aistudio.netgate.data.model.build24HourPulseBuckets
import com.aistudio.netgate.data.model.buildAwayDigest
import com.aistudio.netgate.data.model.buildNotificationTimelineEntries
import com.aistudio.netgate.data.model.exportNotificationsAsText
import kotlinx.coroutines.delay
import io.eyram.iconsax.R as IconsaxR

internal data class NotificationSeverityColors(
    val accent: Color,
    val container: Color,
    val iconResId: Int
)

@Composable
internal fun resolveSeverityColors(
    severity: AppNotificationSeverity,
    isDark: Boolean
): NotificationSeverityColors {
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    if (isQuantumPrism) {
        val qpSeverity = when (severity) {
            AppNotificationSeverity.CRITICAL -> QuantumPrismNotificationSeverity.ERROR
            AppNotificationSeverity.WARNING -> QuantumPrismNotificationSeverity.WARNING
            AppNotificationSeverity.INFO -> QuantumPrismNotificationSeverity.INFO
            AppNotificationSeverity.SUCCESS -> QuantumPrismNotificationSeverity.SUCCESS
        }
        val qpColors = resolveQuantumPrismNotificationColors(
            severity = qpSeverity,
            isDark = isDark
        )
        val iconResId = when (severity) {
            AppNotificationSeverity.CRITICAL -> IconsaxR.drawable.twotone_danger
            AppNotificationSeverity.WARNING -> IconsaxR.drawable.twotone_warning_2
            AppNotificationSeverity.INFO -> IconsaxR.drawable.twotone_info_circle
            AppNotificationSeverity.SUCCESS -> IconsaxR.drawable.twotone_tick_circle
        }
        return NotificationSeverityColors(
            accent = qpColors.accent,
            container = qpColors.badgeFill,
            iconResId = iconResId
        )
    }

    return when (severity) {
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
}

/**
 * Full-screen Signal Timeline Notification Center page (Concept 1).
 * Renders seamlessly over NetGate's live animated Aurora Bubble FrostedBackdrop
 * with zero nested dialog windows or backdrop blur lag.
 */
@Composable
fun NotificationCenterPage(
    notifications: List<AppNotification>,
    unreadCount: Int,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onNavigateAction: (AppNotification) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    networkSnapshot: String = ""
) {
    BackHandler(onBack = onDismiss)
    val isDark = LocalIsDarkTheme.current
    val baseBackground = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primary
    val accentGlow = if (isDark) WifiAccent else WifiAccentDeep

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBackground)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        if (LocalRawThemeStyle.current.isQuantumPrism) {
            QuantumPrismAmbientBackdrop(
                darkTheme = isDark,
                section = QuantumPrismSection.SECURITY
            )
        } else {
            // Subtle theme-aware Option 1 ambient aurora corner glow over 100% opaque base
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentGlow.copy(alpha = if (isDark) 0.14f else 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.08f),
                        radius = size.maxDimension * 0.48f
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.92f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = if (isDark) 0.14f else 0.11f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.06f, size.height * 0.88f),
                        radius = size.maxDimension * 0.50f
                    ),
                    radius = size.maxDimension * 0.50f,
                    center = Offset(size.width * 0.06f, size.height * 0.88f)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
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
                onDismiss = onDismiss,
                isFullPage = true,
                networkSnapshot = networkSnapshot
            )
        }
    }
}

/**
 * Bottom sheet wrapper preserved for compatibility with sheet tests.
 */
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
    onDismiss: () -> Unit,
    networkSnapshot: String = ""
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val sheetAccent = if (unreadCount > 0) WifiAccent else MaterialTheme.colorScheme.primary
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer(accentColor = sheetAccent) {
            Column(modifier = Modifier.fillMaxWidth()) {
                FrostedSheetDragHandle(sheetState = sheetState)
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
                    onDismiss = onDismiss,
                    isFullPage = false,
                    networkSnapshot = networkSnapshot
                )
            }
        }
    }
}

/**
 * Reusable Notification Center Signal Timeline body (hosted inside [NotificationCenterPage],
 * [NotificationCenterSheet], and directly testable under Robolectric Compose tests).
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
    isFullPage: Boolean = false,
    nowMillis: Long = System.currentTimeMillis(),
    networkSnapshot: String = ""
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current

    var selectedCategory by remember { mutableStateOf<AppNotificationCategory?>(null) }
    var selectedSeverity by remember { mutableStateOf<AppNotificationSeverity?>(null) }
    var selectedHourIndex by remember { mutableStateOf<Int?>(null) }
    var unreadOnly by remember { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isZenDialogOpen by remember { mutableStateOf(false) }
    var isDinoGameOpen by remember { mutableStateOf(false) }
    var selectedDetail by remember { mutableStateOf<AppNotification?>(null) }

    var zenState by remember {
        mutableStateOf(
            runCatching { NotificationCenterPrefs.load(context, nowMillis) }
                .getOrDefault(NotificationZenState())
        )
    }
    fun updateZen(next: NotificationZenState) {
        zenState = next
        runCatching { NotificationCenterPrefs.save(context, next) }
    }

    // Undo toast queue for soft deletes and snoozes
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var undoPreviousZen by remember { mutableStateOf<NotificationZenState?>(null) }
    var undoMessage by remember { mutableStateOf<String?>(null) }

    fun flushPendingDelete() {
        val target = pendingDeleteId
        pendingDeleteId = null
        if (target != null) {
            onDeleteNotification(target)
        }
    }

    fun requestSoftDelete(item: AppNotification) {
        flushPendingDelete()
        undoPreviousZen = null
        pendingDeleteId = item.id
        undoMessage = "Deleted \"${item.title.take(24)}\""
    }

    fun requestSnooze(item: AppNotification, durationMs: Long) {
        flushPendingDelete()
        undoPreviousZen = zenState
        val next = zenState.copy(
            snoozedUntilById = zenState.snoozedUntilById + (item.id to (nowMillis + durationMs))
        )
        updateZen(next)
        undoMessage = "Snoozed 1h"
    }

    LaunchedEffect(undoMessage) {
        if (undoMessage != null) {
            delay(4000L)
            flushPendingDelete()
            undoPreviousZen = null
            undoMessage = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            flushPendingDelete()
            runCatching { NotificationCenterPrefs.markOpened(context, System.currentTimeMillis()) }
        }
    }

    // Exclude pending-delete, snoozed, and Zen-muted items cleanly
    val visibleBase = remember(notifications, pendingDeleteId, zenState, nowMillis) {
        notifications.filter { item ->
            item.id != pendingDeleteId &&
                !zenState.isSnoozed(item.id, nowMillis) &&
                !zenState.isMutedByZen(item, nowMillis) &&
                (!zenState.autoDigestLowSeverity ||
                    item.severity.priority >= AppNotificationSeverity.WARNING.priority ||
                    item.id in zenState.pinnedIds)
        }
    }

    val pulseBuckets = remember(visibleBase, nowMillis) {
        build24HourPulseBuckets(visibleBase, nowMillis)
    }
    val awayDigest = remember(visibleBase, zenState.lastOpenedAtMillis, zenState.digestDismissedUntilMillis, nowMillis) {
        buildAwayDigest(
            notifications = visibleBase,
            lastOpenedAtMillis = zenState.lastOpenedAtMillis,
            nowMillis = nowMillis,
            digestDismissedUntilMillis = zenState.digestDismissedUntilMillis
        )
    }
    val activeIncidents = remember(visibleBase, zenState.pinnedIds) {
        if (visibleBase.size <= 1 && zenState.pinnedIds.isEmpty()) {
            emptyList()
        } else {
            visibleBase.filter {
                it.id in zenState.pinnedIds ||
                    (!it.isRead && it.severity == AppNotificationSeverity.CRITICAL)
            }.take(3)
        }
    }

    val criticalCount = remember(visibleBase) {
        visibleBase.count { it.severity == AppNotificationSeverity.CRITICAL }
    }
    val warningCount = remember(visibleBase) {
        visibleBase.count { it.severity == AppNotificationSeverity.WARNING }
    }
    val infoCount = remember(visibleBase) {
        visibleBase.count {
            it.severity == AppNotificationSeverity.INFO || it.severity == AppNotificationSeverity.SUCCESS
        }
    }

    val selectedBucket = selectedHourIndex?.let { pulseBuckets.getOrNull(it) }
    val filtered = remember(visibleBase, selectedCategory, unreadOnly, selectedSeverity, selectedBucket, searchQuery) {
        val base = filterNotifications(visibleBase, selectedCategory, unreadOnly)
        val bySeverity = when (selectedSeverity) {
            null -> base
            AppNotificationSeverity.INFO -> base.filter {
                it.severity == AppNotificationSeverity.INFO || it.severity == AppNotificationSeverity.SUCCESS
            }
            else -> base.filter { it.severity == selectedSeverity }
        }
        val byHour = if (selectedBucket != null) {
            bySeverity.filter { it.displayTimestamp in selectedBucket.startMillis until selectedBucket.endMillis }
        } else {
            bySeverity
        }
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            byHour.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true) ||
                    it.category.label.contains(q, ignoreCase = true)
            }
        } else {
            byHour
        }
    }

    val sections = remember(filtered, nowMillis) {
        groupNotificationsByDay(filtered, nowMillis = nowMillis)
    }
    val readCount = remember(visibleBase) { visibleBase.count { it.isRead } }
    val hasActiveFilter = selectedCategory != null ||
        unreadOnly ||
        selectedSeverity != null ||
        selectedHourIndex != null ||
        searchQuery.isNotBlank()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isFullPage) Modifier.fillMaxSize() else Modifier.fillMaxHeight(0.92f).navigationBarsPadding()
            )
            .testTag("notification_center_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Header Row: Back Orb (full-page) / Bell Orb (sheet) + Title + Unread Pill + Action Cluster
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isFullPage) 10.dp else 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isFullPage) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .expressiveLiquidTouch()
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .testTag("close_notifications_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.72f),
                            border = BorderStroke(
                                1.dp,
                                if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f)
                            ),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                                    contentDescription = stringResource(R.string.cd_close_notifications),
                                    primaryColor = MaterialTheme.colorScheme.onSurface,
                                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    iconSize = 18.dp,
                                    modifier = Modifier.graphicsLayer { scaleX = -1f }
                                )
                            }
                        }
                    }
                } else {
                    LiquidGlassIconOrb(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_notification_status),
                        contentDescription = null,
                        accent = WifiAccent,
                        size = 40.dp,
                        iconSize = 19.dp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.notifications_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 15.sp,
                            maxFontSize = 21.sp,
                            stepSize = 0.5.sp
                        )
                    )
                    if (unreadCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = WifiAccent.copy(alpha = if (isDark) 0.24f else 0.16f),
                            border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("notification_header_unread_pill")
                        ) {
                            Text(
                                text = stringResource(R.string.notifications_unread_count, unreadCount),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isDark) WifiAccent else WifiAccentDeep,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                LiquidGlassIconCluster {
                    LiquidGlassClusterIconButton(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                        contentDescription = "Search notifications",
                        accent = if (isSearchOpen) WifiAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            isSearchOpen = !isSearchOpen
                            if (!isSearchOpen) searchQuery = ""
                        },
                        modifier = Modifier.testTag("notifications_search_toggle")
                    )
                    LiquidGlassClusterIconButton(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_square),
                        contentDescription = stringResource(R.string.notifications_mark_all_read),
                        enabled = unreadCount > 0,
                        accent = EmeraldPrimary,
                        onClick = onMarkAllRead,
                        modifier = Modifier.testTag("mark_all_notifications_read")
                    )
                    LiquidGlassClusterIconButton(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                        contentDescription = stringResource(R.string.notifications_clear_read),
                        enabled = readCount > 0,
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onClearRead,
                        modifier = Modifier.testTag("clear_read_notifications")
                    )
                    if (!isFullPage) {
                        LiquidGlassClusterIconButton(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                            contentDescription = stringResource(R.string.cd_close_notifications),
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_notifications_button")
                        )
                    }
                }
            }

            // Expandable Search Bar
            AnimatedVisibility(
                visible = isSearchOpen,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                NotificationSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onClose = {
                        searchQuery = ""
                        isSearchOpen = false
                    },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // 3-Chip Severity Summary Strip
            NotificationSeverityStrip(
                criticalCount = criticalCount,
                warningCount = warningCount,
                infoCount = infoCount,
                selectedSeverity = selectedSeverity,
                onToggleSeverity = { sev ->
                    selectedSeverity = if (selectedSeverity == sev) null else sev
                },
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Single-Row Filter Pill Dock (includes Zen Rules + Export Timeline)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item(key = "cat_all") {
                    NotificationFilterChip(
                        label = stringResource(R.string.notifications_filter_all),
                        selected = !hasActiveFilter,
                        onClick = {
                            selectedCategory = null
                            selectedSeverity = null
                            selectedHourIndex = null
                            unreadOnly = false
                            searchQuery = ""
                        },
                        modifier = Modifier.testTag("notifications_filter_all")
                    )
                }
                item(key = "unread_toggle") {
                    NotificationFilterChip(
                        label = stringResource(R.string.notifications_filter_unread),
                        selected = unreadOnly,
                        onClick = { unreadOnly = !unreadOnly },
                        modifier = Modifier.testTag("notifications_filter_unread")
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
                item(key = "zen_rules") {
                    NotificationFilterChip(
                        label = if (zenState.hasActiveRules) "Zen • On" else "Zen Rules",
                        selected = zenState.hasActiveRules,
                        onClick = { isZenDialogOpen = true },
                        modifier = Modifier.testTag("notifications_zen_button")
                    )
                }
                item(key = "export_timeline") {
                    NotificationFilterChip(
                        label = "Export",
                        selected = false,
                        onClick = {
                            val text = exportNotificationsAsText(filtered, networkSnapshot)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "NetGate Signal Timeline")
                                putExtra(Intent.EXTRA_TEXT, text)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(sendIntent, "Export Signal Timeline")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.testTag("notifications_export_button")
                    )
                }
            }

            if (sections.isEmpty()) {
                NotificationEmptyState(
                    isFiltered = hasActiveFilter,
                    onResetFilters = {
                        selectedCategory = null
                        selectedSeverity = null
                        selectedHourIndex = null
                        unreadOnly = false
                        searchQuery = ""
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
                    contentPadding = PaddingValues(top = 4.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // While You Were Away briefing card
                    if (awayDigest != null && !hasActiveFilter) {
                        item(key = "away_digest_card") {
                            NotificationAwayDigestCard(
                                digest = awayDigest,
                                onDismiss = {
                                    updateZen(zenState.copy(digestDismissedUntilMillis = nowMillis + 8L * 3_600_000L))
                                },
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    // 24h Time-Machine Pulse Strip (only when >=2 events or scrubbed so single-alert viewport stays clean)
                    if (visibleBase.size >= 2 || selectedHourIndex != null) {
                        item(key = "pulse_strip") {
                            NotificationPulseStrip(
                                buckets = pulseBuckets,
                                selectedHourIndex = selectedHourIndex,
                                onSelectHour = { selectedHourIndex = it },
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    // Active Now pinned shelf
                    if (activeIncidents.isNotEmpty() && !hasActiveFilter) {
                        item(key = "active_now_shelf") {
                            NotificationActiveShelf(
                                items = activeIncidents,
                                onOpenItem = { item ->
                                    if (!item.isRead) onMarkRead(item.id)
                                    selectedDetail = item.copy(isRead = true)
                                },
                                onQuickAction = { item ->
                                    if (!item.isRead) onMarkRead(item.id)
                                    onNavigateAction(item)
                                },
                                onUnpinOrAck = { item ->
                                    if (item.id in zenState.pinnedIds) {
                                        updateZen(zenState.copy(pinnedIds = zenState.pinnedIds - item.id))
                                    }
                                    if (!item.isRead) onMarkRead(item.id)
                                },
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                    }

                    sections.forEach { section ->
                        item(key = "header_${section.group.name}") {
                            Text(
                                text = section.group.label.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(start = 52.dp, top = 6.dp, bottom = 6.dp)
                                    .testTag("notifications_group_${section.group.name.lowercase()}")
                            )
                        }

                        val entries = buildNotificationTimelineEntries(section.items)
                        itemsIndexed(
                            items = entries,
                            key = { _, entry -> entry.key }
                        ) { index, entry ->
                            when (entry) {
                                is NotificationTimelineEntry.Single -> {
                                    val item = entry.notification
                                    val isPinned = item.id in zenState.pinnedIds
                                    NotificationTimelineItemRow(
                                        notification = item,
                                        nowMillis = nowMillis,
                                        isFirstInSection = index == 0,
                                        isLastInSection = index == entries.lastIndex,
                                        reducedMotion = reducedMotion,
                                        isPinned = isPinned,
                                        onTogglePin = {
                                            val nextPins = if (isPinned) {
                                                zenState.pinnedIds - item.id
                                            } else {
                                                zenState.pinnedIds + item.id
                                            }
                                            updateZen(zenState.copy(pinnedIds = nextPins))
                                        },
                                        onSnooze = { duration -> requestSnooze(item, duration) },
                                        onClick = {
                                            if (!item.isRead) onMarkRead(item.id)
                                            selectedDetail = item.copy(isRead = true)
                                        },
                                        onQuickAction = {
                                            if (!item.isRead) onMarkRead(item.id)
                                            onNavigateAction(item)
                                        },
                                        onMarkRead = { onMarkRead(item.id) },
                                        onDelete = { requestSoftDelete(item) },
                                        modifier = Modifier.then(
                                            if (reducedMotion) Modifier else Modifier.animateItem()
                                        )
                                    )
                                }
                                is NotificationTimelineEntry.Thread -> {
                                    NotificationThreadTimelineRow(
                                        thread = entry,
                                        nowMillis = nowMillis,
                                        isFirstInSection = index == 0,
                                        isLastInSection = index == entries.lastIndex,
                                        onOpenItem = { step ->
                                            if (!step.isRead) onMarkRead(step.id)
                                            selectedDetail = step.copy(isRead = true)
                                        },
                                        onMarkAllInThreadRead = {
                                            entry.items.filterNot { it.isRead }.forEach { onMarkRead(it.id) }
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
            }
        }

        // Bottom Undo Toast Pill (takes priority over swipe hint)
        NotificationUndoToastPill(
            message = undoMessage,
            showUndoAction = pendingDeleteId != null || undoPreviousZen != null,
            onUndo = {
                if (pendingDeleteId != null) {
                    pendingDeleteId = null
                } else {
                    undoPreviousZen?.let { updateZen(it) }
                }
                undoPreviousZen = null
                undoMessage = null
            },
            onDismiss = {
                flushPendingDelete()
                undoPreviousZen = null
                undoMessage = null
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        )

        // Subtle swipe hint when no undo pill is visible
        if (undoMessage == null && sections.isNotEmpty()) {
            Surface(
                shape = CircleShape,
                color = if (isDark) Color(0xFF141B23).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.90f),
                border = BorderStroke(
                    1.dp,
                    if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 56.dp, bottom = 10.dp)
            ) {
                Text(
                    text = "Swipe right to read • Swipe left to delete",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Discreet hidden Shield Dino Easter egg launcher icon
        if (undoMessage == null) {
            NotificationDinoLauncherButton(
                onClick = { isDinoGameOpen = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 2.dp)
            )
        }
    }

    selectedDetail?.let { detail ->
        val isPinned = detail.id in zenState.pinnedIds
        NotificationDetailDialog(
            notification = detail,
            networkSnapshot = networkSnapshot,
            isPinned = isPinned,
            onTogglePin = {
                val nextPins = if (isPinned) zenState.pinnedIds - detail.id else zenState.pinnedIds + detail.id
                updateZen(zenState.copy(pinnedIds = nextPins))
            },
            onSnooze = { duration ->
                selectedDetail = null
                requestSnooze(detail, duration)
            },
            onCopiedReport = {
                undoPreviousZen = null
                undoMessage = "Incident report copied"
            },
            onNavigate = {
                selectedDetail = null
                onNavigateAction(detail)
            },
            onDelete = {
                selectedDetail = null
                requestSoftDelete(detail)
            },
            onDismiss = { selectedDetail = null }
        )
    }

    if (isZenDialogOpen) {
        NotificationZenSettingsDialog(
            zenState = zenState,
            onUpdateZenState = ::updateZen,
            onDismiss = { isZenDialogOpen = false }
        )
    }

    if (isDinoGameOpen) {
        ShieldDinoGameDialog(
            onDismiss = { isDinoGameOpen = false }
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
    LiquidGlassFilterChip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier
    )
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
        LiquidGlassIconOrb(
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_notification_status),
            contentDescription = null,
            accent = WifiAccent,
            size = 68.dp,
            iconSize = 30.dp
        )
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
            LiquidGlassPillButton(
                text = stringResource(R.string.notifications_show_all),
                accent = WifiAccent,
                isPrimary = false,
                onClick = onResetFilters
            )
        }
    }
}
