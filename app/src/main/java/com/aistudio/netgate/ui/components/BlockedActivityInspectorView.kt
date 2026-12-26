package com.aistudio.netgate.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraCoralBlocked
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import io.eyram.iconsax.R as IconsaxR
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class BlockedActivityCategoryFilter(
    val key: String,
    val label: String
) {
    ALL("all", "All"),
    ADS("ads", "Ads"),
    TRACKERS("trackers", "Trackers"),
    TELEMETRY("telemetry", "Telemetry"),
    MALWARE("malware", "Malware"),
    PHISHING("phishing", "Phishing"),
    CUSTOM("custom", "Custom")
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BlockedActivityInspectorView(
    analytics: AdAnalyticsSummary,
    isThreatShieldActive: Boolean,
    loadIcon: (suspend (String) -> ImageBitmap?)?,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    cachedIcon: (String) -> ImageBitmap? = { null },
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    bottomClearance: Dp = 24.dp
) {
    BackHandler(enabled = true, onBack = onCollapse)

    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val accent = if (isAurora) AuroraCoralBlocked else BlockedRed
    val reqAccent = if (isDark) WifiAccent else WifiAccentDeep
    val shieldGreen = if (isAurora) AuroraTealAccent else EmeraldPrimary

    var selectedFilter by rememberSaveable { mutableStateOf(BlockedActivityCategoryFilter.ALL) }
    var hasEntered by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(reducedMotion) {
        hasEntered = true
    }

    val analyticsPolicy = LocalAnimationPolicy.current
    val hasBlockedActivity = analytics.totalBlockedRequests > 0L ||
        analytics.topBlockedDomains.isNotEmpty() ||
        analytics.topApps.isNotEmpty()
    val analyticsProgress = rememberLifecycleMotionProgress(
        active = analyticsPolicy.infiniteAnimationsEnabled,
        durationMillis = if (hasBlockedActivity) 1800 else 3600,
        label = "inspector_blocked_activity_icon"
    ).value

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 108.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }
    val dragScope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun finishSwipe(velocityY: Float = 0f) {
        if (dragOffsetY.value >= dismissThresholdPx || velocityY > 900f) {
            onCollapse()
        } else {
            settleJob?.cancel()
            settleJob = dragScope.launch {
                dragOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = MotionTokens.emphasisSpring(
                        priority = effectivePriority,
                        isReducedMotion = reducedMotion
                    )
                )
            }
        }
    }

    val nestedScrollConnection = remember(listState, reducedMotion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (reducedMotion || source != NestedScrollSource.UserInput) return Offset.Zero
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (!atTop && dragOffsetY.value <= 0f) return Offset.Zero

                val dy = available.y
                if (dragOffsetY.value > 0f && dy < 0f) {
                    val consumed = dy.coerceAtLeast(-dragOffsetY.value)
                    settleJob?.cancel()
                    dragScope.launch {
                        dragOffsetY.snapTo((dragOffsetY.value + consumed).coerceAtLeast(0f))
                    }
                    return Offset(0f, consumed)
                }
                if (atTop && dy > 0f) {
                    val damped = dy * 0.65f
                    settleJob?.cancel()
                    dragScope.launch {
                        dragOffsetY.snapTo((dragOffsetY.value + damped).coerceIn(0f, 360f))
                    }
                    return Offset(0f, dy)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetY.value > 0f) {
                    finishSwipe(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val useSharedTransition = !reducedMotion &&
        sharedTransitionScope != null &&
        animatedVisibilityScope != null

    val sharedBoundsModifier = if (useSharedTransition) {
        with(sharedTransitionScope!!) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "blocked_activity_card_bounds"),
                animatedVisibilityScope = animatedVisibilityScope!!
            )
        }
    } else {
        Modifier
    }

    val sharedIconModifier = if (useSharedTransition) {
        with(sharedTransitionScope!!) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "blocked_activity_icon_badge"),
                animatedVisibilityScope = animatedVisibilityScope!!
            )
        }
    } else {
        Modifier
    }

    val sharedTitleModifier = if (useSharedTransition) {
        with(sharedTransitionScope!!) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "blocked_activity_title"),
                animatedVisibilityScope = animatedVisibilityScope!!
            )
        }
    } else {
        Modifier
    }

    val filteredDomains = remember(analytics.topBlockedDomains, selectedFilter) {
        when (selectedFilter) {
            BlockedActivityCategoryFilter.ALL -> analytics.topBlockedDomains
            BlockedActivityCategoryFilter.ADS -> analytics.topBlockedDomains.filter {
                it.blockReason == AdBlockReason.ADS || it.blockReason == AdBlockReason.NONE
            }
            BlockedActivityCategoryFilter.TRACKERS -> analytics.topBlockedDomains.filter {
                it.blockReason == AdBlockReason.TRACKER
            }
            BlockedActivityCategoryFilter.TELEMETRY -> analytics.topBlockedDomains.filter {
                it.blockReason == AdBlockReason.TELEMETRY
            }
            BlockedActivityCategoryFilter.MALWARE -> analytics.topBlockedDomains.filter {
                it.blockReason == AdBlockReason.MALWARE
            }
            BlockedActivityCategoryFilter.PHISHING -> analytics.topBlockedDomains.filter {
                it.blockReason == AdBlockReason.PHISHING
            }
            BlockedActivityCategoryFilter.CUSTOM -> analytics.topBlockedDomains.filter {
                it.blockReason == AdBlockReason.CUSTOM_RULE
            }
        }
    }

    val blockRatio = if (analytics.totalRequests > 0L) {
        (analytics.totalBlockedRequests.toFloat() / analytics.totalRequests.toFloat()).coerceIn(0f, 1f)
    } else if (analytics.totalBlockedRequests > 0L) {
        1f
    } else {
        0f
    }
    val animatedRingSweep by animateFloatAsState(
        targetValue = if (analytics.totalBlockedRequests > 0L) blockRatio.coerceAtLeast(0.18f) else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "inspector_ring_sweep"
    )
    val shieldColor = if (isThreatShieldActive) shieldGreen else MaterialTheme.colorScheme.onSurfaceVariant
    val shieldLabel = if (isThreatShieldActive) "THREAT SHIELD: ACTIVE" else "THREAT SHIELD: STANDBY"

    val inspectorDragScale = if (reducedMotion) 1f else {
        1f - (dragOffsetY.value / 1600f).coerceIn(0f, 0.08f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(sharedBoundsModifier)
            .graphicsLayer {
                translationY = dragOffsetY.value
                scaleX = inspectorDragScale
                scaleY = inspectorDragScale
            }
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
            .nestedScroll(nestedScrollConnection)
            .testTag("blocked_activity_inspector")
    ) {
        // Top soft gradient wash fading into screen background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.24f else 0.14f),
                            accent.copy(alpha = if (isDark) 0.08f else 0.05f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .align(Alignment.TopCenter)
        ) {
            // Draggable top header container so pulling downward near the header shrinks smoothly
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .draggable(
                        orientation = Orientation.Vertical,
                        enabled = !reducedMotion,
                        state = rememberDraggableState { delta ->
                            settleJob?.cancel()
                            dragScope.launch {
                                val next = (dragOffsetY.value + delta * 0.75f).coerceIn(0f, 360f)
                                dragOffsetY.snapTo(next)
                            }
                        },
                        onDragStopped = { velocity -> finishSwipe(velocity) }
                    )
                    .padding(horizontal = 16.dp)
            ) {
                // Top bar: drag pill & close button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(width = 40.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    )
                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .testTag("blocked_activity_inspector_close")
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                            contentDescription = "Collapse blocked activity inspector",
                            iconSize = 24.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurface,
                            secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Centered Hero Identity (shared element anchor)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BlockedActivityHeroIconBadge(
                        accent = accent,
                        hasBlockedActivity = hasBlockedActivity,
                        analyticsProgress = analyticsProgress,
                        neutralColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = sharedIconModifier
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Blocked Activity",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = sharedTitleModifier
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Current session analytics: matched blocked decisions and request sources. Swipe down to collapse.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Top lists are partial top-10 rankings. Blocked counts are matched decisions, not confirmed prevention.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("blocked_inspector_scope")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThreatShieldPill(
                            label = shieldLabel,
                            isActive = isThreatShieldActive,
                            shieldColor = shieldColor,
                            isDark = isDark
                        )
                        TotalBlocksRingMetric(
                            totalBlocked = analytics.totalBlockedRequests,
                            sweepFraction = animatedRingSweep,
                            accent = accent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Category filter chips
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blocked_inspector_filter_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = BlockedActivityCategoryFilter.entries,
                        key = { it.key }
                    ) { filter ->
                        val count = when (filter) {
                            BlockedActivityCategoryFilter.ALL -> analytics.topBlockedDomains.size
                            BlockedActivityCategoryFilter.ADS -> analytics.adsBlocked.toInt()
                            BlockedActivityCategoryFilter.TRACKERS -> analytics.trackersBlocked.toInt()
                            BlockedActivityCategoryFilter.TELEMETRY -> analytics.telemetryBlocked.toInt()
                            BlockedActivityCategoryFilter.MALWARE -> analytics.malwareBlocked.toInt()
                            BlockedActivityCategoryFilter.PHISHING -> analytics.phishingBlocked.toInt()
                            BlockedActivityCategoryFilter.CUSTOM -> analytics.customRuleBlocked.toInt()
                        }
                        InspectorCategoryFilterChip(
                            filter = filter,
                            count = count,
                            selected = selectedFilter == filter,
                            accent = accent,
                            isDark = isDark,
                            onClick = { selectedFilter = filter }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            }

            // Full staggered domain & app list
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("blocked_inspector_list"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomClearance
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "inspector_domains_header") {
                    val series = if (filteredDomains.isNotEmpty()) {
                        val maxHits = filteredDomains.maxOf { it.hits }.coerceAtLeast(1L).toFloat()
                        filteredDomains.take(8).reversed().map { (it.hits / maxHits).coerceIn(0.08f, 1f) }
                    } else {
                        emptyList()
                    }
                    SectionHeaderWithMiniTrend(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_radar),
                        title = if (selectedFilter == BlockedActivityCategoryFilter.ALL) {
                            "MATCHED BLOCKED DOMAINS (TOP ${filteredDomains.size})"
                        } else {
                            "${selectedFilter.label.uppercase()} MATCHED DOMAINS (TOP ${filteredDomains.size})"
                        },
                        accent = accent,
                        isSparkline = true,
                        normalizedPoints = series
                    )
                }

                if (filteredDomains.isEmpty()) {
                    item(key = "inspector_domains_empty") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.22f else 0.38f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("blocked_inspector_empty_filter")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                                    contentDescription = null,
                                    iconSize = 18.dp,
                                    primaryColor = shieldGreen,
                                    secondaryColor = shieldGreen.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (selectedFilter == BlockedActivityCategoryFilter.ALL) {
                                        "No blocked domains recorded in this session yet."
                                    } else {
                                        "No ${selectedFilter.label.lowercase()} domains blocked in this session."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    val maxDomainHits = filteredDomains.maxOf { it.hits }.coerceAtLeast(1L)
                    itemsIndexed(
                        items = filteredDomains,
                        key = { _, stat -> "domain_${stat.domain}" }
                    ) { index, stat ->
                        StaggeredRevealItem(
                            index = index,
                            visible = hasEntered,
                            reducedMotion = reducedMotion
                        ) {
                            TopBlockedDomainBarRow(
                                stat = stat,
                                rank = index,
                                maxHits = maxDomainHits,
                                accent = accent,
                                reqAccent = reqAccent,
                                isDark = isDark
                            )
                        }
                    }
                }

                if (analytics.topApps.isNotEmpty() && selectedFilter == BlockedActivityCategoryFilter.ALL) {
                    item(key = "inspector_apps_divider") {
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    }
                    item(key = "inspector_apps_header") {
                        val maxAppReqs = analytics.topApps.maxOf { it.totalRequests }.coerceAtLeast(1L).toFloat()
                        val appSeries = analytics.topApps.take(8).reversed()
                            .map { (it.totalRequests / maxAppReqs).coerceIn(0.10f, 1f) }
                        SectionHeaderWithMiniTrend(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cpu),
                            title = "TOP APPS BY REQUESTS (TOP ${analytics.topApps.size})",
                            accent = reqAccent,
                            isSparkline = false,
                            normalizedPoints = appSeries
                        )
                    }
                    val maxAppRequests = analytics.topApps.maxOf { it.totalRequests }.coerceAtLeast(1L)
                    itemsIndexed(
                        items = analytics.topApps,
                        key = { _, app -> "app_${app.appPackage}" }
                    ) { index, appStat ->
                        StaggeredRevealItem(
                            index = index + 2,
                            visible = hasEntered,
                            reducedMotion = reducedMotion
                        ) {
                            TopAppRequestRow(
                                stat = appStat,
                                maxRequests = maxAppRequests,
                                reqAccent = reqAccent,
                                blockedAccent = accent,
                                safeGreen = shieldGreen,
                                primaryColor = primaryColor,
                                isDark = isDark,
                                loadIcon = loadIcon,
                                cachedIcon = cachedIcon,
                                testTag = "blocked_inspector_app_row_$index"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorCategoryFilterChip(
    filter: BlockedActivityCategoryFilter,
    count: Int,
    selected: Boolean,
    accent: Color,
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    onClick: () -> Unit
) {
    LiquidGlassFilterChip(
        label = filter.label,
        selected = selected,
        onClick = onClick,
        badgeText = if (count > 0 && filter != BlockedActivityCategoryFilter.ALL) {
            formatWithCommas(count.toLong())
        } else {
            null
        },
        accentOverride = if (filter == BlockedActivityCategoryFilter.ALL) null else accent,
        modifier = Modifier.testTag("blocked_inspector_filter_${filter.key}")
    )
}

@Composable
private fun StaggeredRevealItem(
    index: Int,
    visible: Boolean,
    reducedMotion: Boolean,
    content: @Composable () -> Unit
) {
    if (reducedMotion) {
        content()
        return
    }
    val delayMs = (index.coerceAtMost(8) * 28)
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 220, delayMillis = delayMs, easing = FastOutSlowInEasing),
        label = "inspector_stagger_alpha_$index"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = tween(durationMillis = 240, delayMillis = delayMs, easing = FastOutSlowInEasing),
        label = "inspector_stagger_offset_$index"
    )
    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offsetY
        }
    ) {
        content()
    }
}
