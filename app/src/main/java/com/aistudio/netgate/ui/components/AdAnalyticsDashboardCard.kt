package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.service.AdBlockAnalyticsHub
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraCoralBlocked
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import io.eyram.iconsax.R as IconsaxR
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AdAnalyticsDashboardCard(
    analytics: AdAnalyticsSummary,
    modifier: Modifier = Modifier,
    isThreatShieldActive: Boolean = false,
    loadIcon: (suspend (String) -> ImageBitmap?)? = null,
    cachedIcon: (String) -> ImageBitmap? = { null },
    onExpandInspector: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    // Blocked activity is about what was stopped, so the card carries NetGate's blocked red accent
    // while adapting surfaces, borders, and text to the active NetGate theme.
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val reducedMotion = LocalReducedMotion.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val accent = if (isAurora) AuroraCoralBlocked else BlockedRed
    val reqAccent = if (isDark) WifiAccent else WifiAccentDeep
    val shieldGreen = if (isAurora) AuroraTealAccent else EmeraldPrimary

    val analyticsPolicy = LocalAnimationPolicy.current
    val hasBlockedActivity = analytics.totalBlockedRequests > 0L ||
        analytics.topBlockedDomains.isNotEmpty() ||
        analytics.topApps.isNotEmpty()
    val analyticsProgress = rememberLifecycleMotionProgress(
        active = analyticsPolicy.infiniteAnimationsEnabled,
        durationMillis = if (hasBlockedActivity) 1800 else 3600,
        label = "ad_analytics_icon"
    ).value
    val analyticsNeutral = MaterialTheme.colorScheme.onSurfaceVariant

    val cardShape = RoundedCornerShape(if (isAurora) 24.dp else 20.dp)
    val useSharedTransition = !reducedMotion &&
        sharedTransitionScope != null &&
        animatedVisibilityScope != null

    val sharedCardBoundsModifier = if (useSharedTransition && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "blocked_activity_card_bounds"),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    } else {
        Modifier
    }

    val sharedIconModifier = if (useSharedTransition && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "blocked_activity_icon_badge"),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    } else {
        Modifier
    }

    val sharedTitleModifier = if (useSharedTransition && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "blocked_activity_title"),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    } else {
        Modifier
    }

    val outerModifier = modifier
        .fillMaxWidth()
        .then(sharedCardBoundsModifier)
        .then(
            if (onExpandInspector != null) {
                Modifier
                    .clip(cardShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Inspect all blocked domains and apps",
                        onClick = onExpandInspector
                    )
            } else {
                Modifier
            }
        )
        .testTag("ad_analytics_dashboard_card")

    BoxWithConstraints(modifier = outerModifier) {
        val isCompactHeader = maxWidth < 370.dp
        val isWideAnalytics = maxWidth >= 520.dp

        var selectedRange by rememberSaveable { mutableStateOf(UsageTimeRange.LAST_24H) }
        var selectedBucket by rememberSaveable { mutableStateOf<Int?>(null) }
        var selectedSliceId by rememberSaveable { mutableStateOf<String?>(null) }
        val bucketSizeMs = when (selectedRange) {
            UsageTimeRange.LAST_24H -> 3_600_000L
            UsageTimeRange.LAST_7D -> 86_400_000L
            UsageTimeRange.LAST_30D -> 86_400_000L
        }
        val bucketNowMs = (System.currentTimeMillis() / bucketSizeMs) * bucketSizeMs
        val buckets = remember(
            analytics.requestTimestamps,
            analytics.blockedTimestamps,
            selectedRange,
            bucketNowMs
        ) {
            bucketAnalyticsTimestamps(
                requestTimestamps = analytics.requestTimestamps,
                blockedTimestamps = analytics.blockedTimestamps,
                range = selectedRange,
                nowMs = bucketNowMs
            )
        }
        val rangeLabel = selectedRange.label
        val hasTimeSeries = remember(buckets) {
            buckets.buckets.any { it.requestCount > 0L || it.blockedCount > 0L }
        }

        val threatSlices = remember(
            analytics.adsBlocked,
            analytics.trackersBlocked,
            analytics.malwareBlocked,
            analytics.phishingBlocked,
            analytics.telemetryBlocked,
            analytics.customRuleBlocked
        ) {
            buildThreatCategorySlices(analytics)
        }
        val hasCategoryBreakdown = remember(threatSlices) {
            threatSlices.any { it.count > 0L }
        }
        val blockRatePct = remember(analytics.totalRequests, analytics.totalBlockedRequests) {
            computeBlockRatePercent(analytics.totalRequests, analytics.totalBlockedRequests)
        }

        val topDomains = remember(analytics.topBlockedDomains) {
            analytics.topBlockedDomains.take(5)
        }
        val topApps = remember(analytics.topApps) {
            analytics.topApps.take(4)
        }
        val isCompactDiagnosticLayout = !hasTimeSeries && !hasCategoryBreakdown &&
            (topDomains.isNotEmpty() || topApps.isNotEmpty())

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact status header strip preserving shield pill, total blocks ring, and empty state
            FrostedSurface(
                shape = cardShape,
                borderAccent = if (isThreatShieldActive) shieldGreen.copy(alpha = 0.28f) else accent.copy(alpha = 0.24f),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isAurora) {
                            Modifier.auroraConicRim(
                                shape = cardShape,
                                variant = AuroraRimVariant.FEATURED_CARD,
                                primaryOverride = accent
                            )
                        } else {
                            Modifier
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            BlockedActivityHeroIconBadge(
                                accent = accent,
                                hasBlockedActivity = hasBlockedActivity,
                                analyticsProgress = analyticsProgress,
                                neutralColor = analyticsNeutral,
                                modifier = sharedIconModifier
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Blocked Activity",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = sharedTitleModifier
                                )
                                if (!isCompactHeader) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    ThreatShieldPill(
                                        label = if (isThreatShieldActive) "THREAT SHIELD: ACTIVE" else "THREAT SHIELD: STANDBY",
                                        isActive = isThreatShieldActive,
                                        shieldColor = if (isThreatShieldActive) shieldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        isDark = isDark
                                    )
                                }
                            }
                        }

                        if (!isCompactHeader) {
                            Spacer(modifier = Modifier.width(8.dp))
                            val blockRatio = if (analytics.totalRequests > 0L) {
                                (analytics.totalBlockedRequests.toFloat() / analytics.totalRequests.toFloat()).coerceIn(0f, 1f)
                            } else if (analytics.totalBlockedRequests > 0L) 1f else 0f
                            val disableMotion = shouldDisableAdChartMotion()
                            val sweep by animateFloatAsState(
                                targetValue = if (analytics.totalBlockedRequests > 0L) blockRatio.coerceAtLeast(0.18f) else 0f,
                                animationSpec = if (disableMotion) snap() else tween(durationMillis = 450),
                                label = "blocked_activity_ring_sweep_inline"
                            )
                            TotalBlocksRingMetric(
                                totalBlocked = analytics.totalBlockedRequests,
                                sweepFraction = sweep,
                                accent = accent
                            )
                        }
                    }

                    if (isCompactHeader) {
                        HeaderStatusAndBlocksCluster(
                            analytics = analytics,
                            isThreatShieldActive = isThreatShieldActive,
                            accent = accent,
                            shieldGreen = shieldGreen,
                            isDark = isDark,
                            horizontalEndAligned = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (analytics.topBlockedDomains.isEmpty() && analytics.topApps.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                                contentDescription = null,
                                iconSize = 15.dp,
                                primaryColor = shieldGreen,
                                secondaryColor = shieldGreen.copy(alpha = 0.45f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "No blocked requests recorded yet. Browse with the firewall active to fill this in.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "Current session: ${analytics.totalRequests} requests, ${analytics.totalBlockedRequests} matched blocked decisions (${formatBlockRatePercent(blockRatePct)} block rate).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("ad_analytics_compact_summary")
                    )

                    if (onExpandInspector != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.36f)),
                                modifier = Modifier.testTag("blocked_activity_inspect_cue")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Inspect all activity",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = accent
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                                        contentDescription = null,
                                        iconSize = 12.dp,
                                        primaryColor = accent,
                                        secondaryColor = accent.copy(alpha = 0.5f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sleek right-aligned capsule timeframe selector right above Traffic vs Blocked (matches mockup)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SegmentedPillSelector(
                    options = UsageTimeRange.entries.map { "Up to ${it.label.lowercase()} (session)" },
                    selectedIndex = UsageTimeRange.entries.indexOf(selectedRange).coerceAtLeast(0),
                    onSelect = { index ->
                        selectedRange = UsageTimeRange.entries[index]
                        selectedBucket = null
                    },
                    activeColor = reqAccent,
                    equalWidth = false,
                    horizontalItemPadding = 11.dp
                )
            }

            // Card 2: Traffic vs Blocked Dual-Spline Area Chart
            FrostedSurface(
                shape = cardShape,
                borderAccent = reqAccent.copy(alpha = 0.28f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Traffic vs Blocked",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnalyticsHeaderLegendDot(color = reqAccent, label = "Requests")
                            AnalyticsHeaderLegendDot(color = accent, label = "Blocked")
                        }
                    }

                    Text(
                        text = "Current session analytics only; no persistent history is stored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("ad_analytics_session_scope")
                    )

                    if (hasTimeSeries && buckets.availableDays < selectedRange.days) {
                        Text(
                            text = "Available session span: ${buckets.availableDays} of ${selectedRange.days} days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (analytics.requestTimestamps.size >= AdBlockAnalyticsHub.MAX_TIMESTAMPS ||
                        analytics.blockedTimestamps.size >= AdBlockAnalyticsHub.MAX_TIMESTAMPS
                    ) {
                        Text(
                            text = "Chart history is truncated at ${AdBlockAnalyticsHub.MAX_TIMESTAMPS} retained events; totals may be larger.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("ad_analytics_chart_truncation")
                        )
                    }

                    if (!hasTimeSeries) {
                        val emptyGridHeight = if (isCompactDiagnosticLayout) 44.dp else 94.dp
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(emptyGridHeight)
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                val gridColor = reqAccent.copy(alpha = if (isDark) 0.16f else 0.20f)
                                val lines = if (isCompactDiagnosticLayout) 2 else 3
                                for (step in 0..lines) {
                                    val y = 6.dp.toPx() + ((size.height - 12.dp.toPx()) * step / lines.toFloat())
                                    drawLine(
                                        color = if (step == lines) accent.copy(alpha = 0.48f) else gridColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = if (step == lines) 1.8.dp.toPx() else 0.9.dp.toPx(),
                                        pathEffect = if (step == lines) null else dash,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.88f else 0.94f),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f))
                            ) {
                                Text(
                                    text = "No ${rangeLabel.lowercase()} activity recorded yet.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    } else {
                        DualSplineAreaChart(
                            buckets = buckets.buckets,
                            rangeDays = selectedRange.days,
                            selectedBucket = selectedBucket,
                            onSelectBucket = { selectedBucket = it },
                            requestsColor = reqAccent,
                            blockedColor = accent,
                            showInlineLegend = false,
                            chartHeight = 112.dp
                        )
                    }
                }
            }

            // Card 3: Threat Category Breakdown Donut Ring
            if (!isCompactDiagnosticLayout) {
                FrostedSurface(
                    shape = cardShape,
                    borderAccent = accent.copy(alpha = 0.22f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Threat Categories (matched)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = CircleShape,
                                color = (if (hasCategoryBreakdown) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                                    .copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (hasCategoryBreakdown) formatBlockRatePercent(blockRatePct) else "0%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (hasCategoryBreakdown) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        ThreatCategoryDonutChart(
                            slices = threatSlices,
                            blockRatePercent = blockRatePct,
                            selectedSliceId = selectedSliceId,
                            onSelectSlice = { selectedSliceId = it }
                        )
                    }
                }
            }

            // Cards 4 & 5: Flat-row Top Blocked Domains & Top Apps (2-col Bento at 520dp+)
            val domainsCard: @Composable (Modifier) -> Unit = { cardMod ->
                FrostedSurface(
                    shape = cardShape,
                    borderAccent = accent.copy(alpha = 0.24f),
                    modifier = cardMod
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "TOP BLOCKED DOMAINS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Top 10 matched blocked domains. Counts are session-only.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val maxDomainHits = topDomains.maxOf { it.hits }.coerceAtLeast(1L)
                        Column {
                            topDomains.forEachIndexed { index, domainStat ->
                                TopBlockedDomainBarRow(
                                    stat = domainStat,
                                    rank = index,
                                    maxHits = maxDomainHits,
                                    accent = accent,
                                    reqAccent = reqAccent,
                                    isDark = isDark
                                )
                                if (index < topDomains.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.16f),
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val appsCard: @Composable (Modifier) -> Unit = { cardMod ->
                FrostedSurface(
                    shape = cardShape,
                    borderAccent = reqAccent.copy(alpha = 0.24f),
                    modifier = cardMod
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "TOP APPS GENERATING REQUESTS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Top 10 apps by session requests. Attribution is best-effort.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val maxAppRequests = topApps.maxOf { it.totalRequests }.coerceAtLeast(1L)
                        Column {
                            topApps.forEachIndexed { index, appStat ->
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
                                    testTag = "blocked_activity_app_row_$index"
                                )
                                if (index < topApps.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.16f),
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (topDomains.isNotEmpty() || topApps.isNotEmpty()) {
                if (isWideAnalytics && topDomains.isNotEmpty() && topApps.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        domainsCard(Modifier.weight(1f))
                        appsCard(Modifier.weight(1f))
                    }
                } else {
                    if (topDomains.isNotEmpty()) {
                        domainsCard(Modifier.fillMaxWidth())
                    }
                    if (topApps.isNotEmpty()) {
                        appsCard(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
internal fun BlockedActivityHeroIconBadge(
    accent: Color,
    hasBlockedActivity: Boolean,
    analyticsProgress: Float,
    neutralColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.36f)),
        modifier = modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent,
                secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(20.dp)
                    .drawWithContent {
                        if (hasBlockedActivity) {
                            // Existing NetGate animation: incoming request dot approaches from the right
                            // and is deflected away from the blocked-activity chart icon.
                            val p = analyticsProgress
                            if (p < 0.72f) {
                                val approach = p / 0.72f
                                drawCircle(
                                    color = WifiAccent.copy(alpha = 0.88f),
                                    radius = 1.7.dp.toPx(),
                                    center = Offset(
                                        size.width * (1.18f - 0.42f * approach),
                                        size.height * 0.5f
                                    )
                                )
                            } else {
                                val d = (p - 0.72f) / 0.28f
                                drawCircle(
                                    color = accent.copy(alpha = (1f - d).coerceIn(0f, 1f)),
                                    radius = 2.1.dp.toPx(),
                                    center = Offset(
                                        size.width * (0.80f + 0.28f * d),
                                        size.height * (0.50f - 0.30f * d)
                                    )
                                )
                            }
                        } else {
                            // No blocked activity recorded yet: neutral marker orbits slowly.
                            val angle = (analyticsProgress * 2f * Math.PI).toFloat()
                            val r = size.minDimension * 0.64f
                            drawCircle(
                                color = neutralColor.copy(alpha = 0.50f),
                                radius = 1.3.dp.toPx(),
                                center = Offset(
                                    size.width / 2f + r * kotlin.math.cos(angle),
                                    size.height / 2f + r * kotlin.math.sin(angle)
                                )
                            )
                        }
                        drawContent()
                    }
            )
        }
    }
}

@Composable
private fun HeaderStatusAndBlocksCluster(
    analytics: AdAnalyticsSummary,
    isThreatShieldActive: Boolean,
    accent: Color,
    shieldGreen: Color,
    isDark: Boolean,
    horizontalEndAligned: Boolean,
    modifier: Modifier = Modifier
) {
    val shieldColor = if (isThreatShieldActive) shieldGreen else MaterialTheme.colorScheme.onSurfaceVariant
    val shieldLabel = if (isThreatShieldActive) "THREAT SHIELD: ACTIVE" else "THREAT SHIELD: STANDBY"
    val blockRatio = if (analytics.totalRequests > 0L) {
        (analytics.totalBlockedRequests.toFloat() / analytics.totalRequests.toFloat()).coerceIn(0f, 1f)
    } else if (analytics.totalBlockedRequests > 0L) {
        1f
    } else {
        0f
    }
    val disableMotion = shouldDisableAdChartMotion()
    val animatedRingSweep by animateFloatAsState(
        targetValue = if (analytics.totalBlockedRequests > 0L) blockRatio.coerceAtLeast(0.18f) else 0f,
        animationSpec = if (disableMotion) snap() else tween(durationMillis = 450),
        label = "blocked_activity_ring_sweep"
    )

    if (horizontalEndAligned) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.End
        ) {
            ThreatShieldPill(
                label = shieldLabel,
                isActive = isThreatShieldActive,
                shieldColor = shieldColor,
                isDark = isDark
            )
            Spacer(modifier = Modifier.height(6.dp))
            TotalBlocksRingMetric(
                totalBlocked = analytics.totalBlockedRequests,
                sweepFraction = animatedRingSweep,
                accent = accent
            )
        }
    } else {
        Row(
            modifier = modifier,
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
}

@Composable
internal fun ThreatShieldPill(
    label: String,
    isActive: Boolean,
    shieldColor: Color,
    isDark: Boolean
) {
    Surface(
        shape = CircleShape,
        color = shieldColor.copy(alpha = if (isDark) 0.14f else 0.10f),
        border = BorderStroke(1.dp, shieldColor.copy(alpha = if (isActive) 0.45f else 0.28f)),
        modifier = Modifier.testTag("blocked_activity_shield_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(
                    id = if (isActive) IconsaxR.drawable.twotone_radio else IconsaxR.drawable.twotone_shield_slash
                ),
                contentDescription = null,
                iconSize = 12.dp,
                primaryColor = shieldColor,
                secondaryColor = shieldColor.copy(alpha = 0.5f),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                ),
                color = shieldColor,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun TotalBlocksRingMetric(
    totalBlocked: Long,
    sweepFraction: Float,
    accent: Color
) {
    val ringColor = if (totalBlocked > 0L) accent else MaterialTheme.colorScheme.onSurfaceVariant
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("blocked_activity_total_blocks")
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "Total Blocks:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatWithCommas(totalBlocked),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(34.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val strokePx = 3.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                if (sweepFraction > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * sweepFraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                // Mini upward trend trace inside ring
                val w = size.width
                val h = size.height
                val spark = Path().apply {
                    moveTo(w * 0.28f, h * 0.62f)
                    lineTo(w * 0.44f, h * 0.48f)
                    lineTo(w * 0.56f, h * 0.56f)
                    lineTo(w * 0.72f, h * 0.36f)
                }
                drawPath(
                    path = spark,
                    color = ringColor.copy(alpha = 0.90f),
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
internal fun SectionHeaderWithMiniTrend(
    icon: ImageVector,
    title: String,
    accent: Color,
    isSparkline: Boolean,
    normalizedPoints: List<Float>
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                    iconSize = 15.dp,
                    primaryColor = accent,
                    secondaryColor = accent.copy(alpha = 0.5f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(accent, accent.copy(alpha = 0.15f), Color.Transparent)
                        )
                    )
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        MiniActivitySparkGraphic(
            points = normalizedPoints,
            accent = accent,
            isSparkline = isSparkline,
            modifier = Modifier.size(width = 56.dp, height = 18.dp)
        )
    }
}

@Composable
private fun MiniActivitySparkGraphic(
    points: List<Float>,
    accent: Color,
    isSparkline: Boolean,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height

        drawLine(
            color = gridColor,
            start = Offset(0f, h - 1.dp.toPx()),
            end = Offset(w, h - 1.dp.toPx()),
            strokeWidth = 0.8.dp.toPx()
        )

        if (isSparkline) {
            val count = points.size.coerceAtLeast(2)
            val linePath = Path()
            val fillPath = Path()
            val pts = if (points.size == 1) listOf(points[0] * 0.6f, points[0]) else points
            pts.forEachIndexed { i, v ->
                val x = (i.toFloat() / (pts.size - 1).coerceAtLeast(1)) * (w - 4.dp.toPx()) + 2.dp.toPx()
                val y = h - 2.dp.toPx() - v.coerceIn(0f, 1f) * (h - 5.dp.toPx())
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h - 1.dp.toPx())
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            val lastX = (w - 2.dp.toPx())
            val lastY = h - 2.dp.toPx() - pts.last().coerceIn(0f, 1f) * (h - 5.dp.toPx())
            fillPath.lineTo(lastX, h - 1.dp.toPx())
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = accent,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(
                color = accent,
                radius = 2.dp.toPx(),
                center = Offset(lastX, lastY)
            )
        } else {
            val barCount = 8
            val slotW = w / barCount
            val barW = (slotW * 0.52f).coerceAtLeast(2.dp.toPx())
            for (i in 0 until barCount) {
                val sampleIdx = ((i.toFloat() / barCount) * points.size).toInt().coerceIn(0, points.lastIndex)
                val v = points[sampleIdx]
                val barH = (v * (h - 2.dp.toPx())).coerceAtLeast(2.5.dp.toPx())
                val x = i * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = accent.copy(alpha = 0.35f + 0.55f * v),
                    topLeft = Offset(x, h - barH - 1.dp.toPx()),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun AnalyticsHeaderLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
internal fun TopBlockedDomainBarRow(
    stat: TopDomainStat,
    rank: Int,
    maxHits: Long,
    accent: Color,
    reqAccent: Color,
    isDark: Boolean
) {
    val targetFraction = (stat.hits.toFloat() / maxHits.toFloat()).coerceIn(0.08f, 1f)
    val reasonAccent = when (stat.blockReason) {
        AdBlockReason.TRACKER -> reqAccent
        AdBlockReason.MALWARE -> WarningAmber
        AdBlockReason.TELEMETRY -> DataAccent
        AdBlockReason.ADS, AdBlockReason.PHISHING, AdBlockReason.CUSTOM_RULE -> accent
        AdBlockReason.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocked_activity_domain_row_$rank"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${rank + 1}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stat.domain,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (rank == 0) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (stat.provenance == AdBlockProvenance.UNKNOWN && stat.filterListName.isNotBlank()) {
                        stat.filterListName
                    } else {
                        dashboardProvenanceLabel(stat.provenance)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("blocked_activity_domain_provenance_$rank")
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${formatWithCommas(stat.hits)} hits",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        ProportionalMeterBar(
            fraction = targetFraction,
            startColor = reqAccent,
            endColor = if (rank == 0) accent else reasonAccent,
            height = 5.dp,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

@Composable
private fun DomainHitEqualizer(
    intensity: Float,
    accent: Color,
    muted: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 7
        val w = size.width
        val h = size.height
        val slotW = w / barCount
        val barW = (slotW * 0.56f).coerceAtLeast(1.5.dp.toPx())
        for (i in 0 until barCount) {
            val pos = (i + 1f) / barCount.toFloat()
            val heightRatio = (0.20f + pos * 0.80f * intensity.coerceAtLeast(0.28f)).coerceIn(0.18f, 1f)
            val barH = h * heightRatio
            val isHighlighted = pos >= (1f - intensity.coerceIn(0.18f, 1f))
            drawRoundRect(
                color = if (isHighlighted) accent.copy(alpha = 0.55f + 0.40f * pos) else muted,
                topLeft = Offset(i * slotW + (slotW - barW) / 2f, h - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}

@Composable
internal fun TopAppRequestRow(
    stat: TopAppStat,
    maxRequests: Long,
    reqAccent: Color,
    blockedAccent: Color,
    safeGreen: Color,
    primaryColor: Color,
    isDark: Boolean,
    loadIcon: (suspend (String) -> ImageBitmap?)?,
    cachedIcon: (String) -> ImageBitmap?,
    testTag: String
) {
    val initialCached = remember(stat.appPackage) { cachedIcon(stat.appPackage) }
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = initialCached,
        key1 = stat.appPackage,
        key2 = loadIcon
    ) {
        if (value == null && loadIcon != null && stat.appPackage.isNotBlank() && stat.appPackage != "system") {
            value = runCatching { loadIcon(stat.appPackage) }.getOrNull()
        }
    }

    val totalReqs = stat.totalRequests.coerceAtLeast(0L)
    val blockedReqs = stat.blockedRequests.coerceAtLeast(0L)
    val disableMotion = shouldDisableAdChartMotion()
    val reqFraction by animateFloatAsState(
        targetValue = (totalReqs.toFloat() / maxRequests.toFloat()).coerceIn(0.08f, 1f),
        animationSpec = if (disableMotion) snap() else tween(durationMillis = 360),
        label = "app_req_bar"
    )
    val blockedFractionTarget = if (totalReqs > 0L && blockedReqs > 0L) {
        (blockedReqs.toFloat() / totalReqs.toFloat()).coerceIn(0.08f, 1f)
    } else {
        0f
    }
    val blockedFraction by animateFloatAsState(
        targetValue = blockedFractionTarget,
        animationSpec = if (disableMotion) snap() else tween(durationMillis = 360),
        label = "app_blocked_bar"
    )
    val blockedPct = if (totalReqs > 0L && blockedReqs > 0L) {
        ((blockedReqs * 100.0) / totalReqs.toDouble()).roundToInt().coerceIn(1, 100)
    } else {
        0
    }

    val isZeroBlocked = blockedReqs == 0L
    val badgeAccent = if (isZeroBlocked) safeGreen else blockedAccent
    val badgeText = if (isZeroBlocked) "0 blocked" else "$blockedPct% blocked"
    val badgeIcon = when {
        isZeroBlocked -> IconsaxR.drawable.twotone_verify
        blockedPct >= 75 -> IconsaxR.drawable.twotone_danger
        else -> IconsaxR.drawable.twotone_shield_tick
    }

    val appTitle = stat.appName.ifBlank {
        if (stat.appPackage.isBlank()) "Unknown app" else "${stat.appPackage} (attribution unavailable)"
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag(testTag)
    ) {
        val isWideRow = maxWidth >= 460.dp

        if (isWideRow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppSmallIconBadge(iconBitmap = iconBitmap, appTitle = appTitle, primaryColor = primaryColor, isDark = isDark)
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = appTitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.95f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                SplitRequestBlockedBars(
                    totalReqs = totalReqs,
                    blockedReqs = blockedReqs,
                    reqFraction = reqFraction,
                    blockedFraction = blockedFraction,
                    reqAccent = reqAccent,
                    blockedAccent = blockedAccent,
                    isDark = isDark,
                    modifier = Modifier.weight(1.35f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppBlockedPercentBadge(
                    badgeText = badgeText,
                    badgeIcon = ImageVector.vectorResource(id = badgeIcon),
                    badgeAccent = badgeAccent,
                    isDark = isDark
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppSmallIconBadge(iconBitmap = iconBitmap, appTitle = appTitle, primaryColor = primaryColor, isDark = isDark)
                    Spacer(modifier = Modifier.width(9.dp))
                    Text(
                        text = appTitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AppBlockedPercentBadge(
                        badgeText = badgeText,
                        badgeIcon = ImageVector.vectorResource(id = badgeIcon),
                        badgeAccent = badgeAccent,
                        isDark = isDark
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                SplitRequestBlockedBars(
                    totalReqs = totalReqs,
                    blockedReqs = blockedReqs,
                    reqFraction = reqFraction,
                    blockedFraction = blockedFraction,
                    reqAccent = reqAccent,
                    blockedAccent = blockedAccent,
                    isDark = isDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 35.dp)
                )
            }
        }
    }
}

@Composable
private fun AppSmallIconBadge(
    iconBitmap: ImageBitmap?,
    appTitle: String,
    primaryColor: Color,
    isDark: Boolean
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.size(26.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = "$appTitle icon",
                    modifier = Modifier.size(22.dp)
                )
            } else {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_android),
                    contentDescription = "$appTitle icon",
                    iconSize = 15.dp,
                    primaryColor = primaryColor,
                    secondaryColor = primaryColor.copy(alpha = 0.5f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun SplitRequestBlockedBars(
    totalReqs: Long,
    blockedReqs: Long,
    reqFraction: Float,
    blockedFraction: Float,
    reqAccent: Color,
    blockedAccent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.16f else 0.14f)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Total requests bar
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = formatWithCommas(totalReqs),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = reqAccent,
                    maxLines = 1
                )
                Text(
                    text = "req",
                    style = MaterialTheme.typography.labelSmall,
                    color = reqAccent.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(reqFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(reqAccent.copy(alpha = 0.72f), reqAccent)
                            )
                        )
                )
            }
        }

        // Blocked count bar
        val hasBlocked = blockedReqs > 0L
        val blockedTextColor = if (hasBlocked) blockedAccent else MaterialTheme.colorScheme.onSurfaceVariant
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = formatWithCommas(blockedReqs),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = blockedTextColor,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "blocked",
                    style = MaterialTheme.typography.labelSmall,
                    color = blockedTextColor.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                if (blockedFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(blockedFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(blockedAccent, blockedAccent.copy(alpha = 0.75f))
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun AppBlockedPercentBadge(
    badgeText: String,
    badgeIcon: ImageVector,
    badgeAccent: Color,
    isDark: Boolean
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = badgeAccent.copy(alpha = if (isDark) 0.16f else 0.11f),
        border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxTwoToneIcon(
                imageVector = badgeIcon,
                contentDescription = null,
                iconSize = 12.dp,
                primaryColor = badgeAccent,
                secondaryColor = badgeAccent.copy(alpha = 0.5f),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = badgeAccent,
                maxLines = 1
            )
        }
    }
}

internal fun formatWithCommas(value: Long): String {
    return NumberFormat.getIntegerInstance(Locale.US).format(value)
}

private fun dashboardProvenanceLabel(provenance: AdBlockProvenance): String =
    when (provenance.source) {
        AdRuleSource.BUILTIN_CORE -> "Core"
        AdRuleSource.FILTER_LIST -> provenance.sourceListTitle.ifBlank { "Filter list" }
        AdRuleSource.CUSTOM_RULE -> "Custom rule"
        AdRuleSource.URL_PATH -> "URL path"
        AdRuleSource.YOUTUBE_RULE -> "YouTube"
        AdRuleSource.UNKNOWN -> "Unknown"
    }

data class AnalyticsTimeBucket(
    val requestCount: Long,
    val blockedCount: Long
)

data class AnalyticsTimeBuckets(
    val buckets: List<AnalyticsTimeBucket>,
    val availableDays: Int,
    val requestedDays: Int
)

fun bucketAnalyticsTimestamps(
    requestTimestamps: List<Long>,
    blockedTimestamps: List<Long>,
    range: UsageTimeRange,
    nowMs: Long = System.currentTimeMillis()
): AnalyticsTimeBuckets {
    val (bucketCount, bucketSizeMs) = when (range) {
        UsageTimeRange.LAST_24H -> 24 to 3_600_000L
        UsageTimeRange.LAST_7D -> 7 to 86_400_000L
        UsageTimeRange.LAST_30D -> 30 to 86_400_000L
    }
    val start = nowMs - bucketCount * bucketSizeMs
    val requests = LongArray(bucketCount)
    val blocked = LongArray(bucketCount)
    for (timestamp in requestTimestamps) {
        if (timestamp < start || timestamp > nowMs) continue
        val index = ((timestamp - start) / bucketSizeMs).toInt().coerceIn(0, bucketCount - 1)
        requests[index] += 1L
    }
    for (timestamp in blockedTimestamps) {
        if (timestamp < start || timestamp > nowMs) continue
        val index = ((timestamp - start) / bucketSizeMs).toInt().coerceIn(0, bucketCount - 1)
        blocked[index] += 1L
    }
    val inRangeTimestamps = (requestTimestamps + blockedTimestamps).filter { timestamp ->
        timestamp in start..nowMs
    }
    val availableDays = if (inRangeTimestamps.isEmpty()) {
        0
    } else {
        val oldest = inRangeTimestamps.minOrNull() ?: nowMs
        ((nowMs - oldest) / 86_400_000L).toInt().coerceAtLeast(1)
    }
    return AnalyticsTimeBuckets(
        buckets = (0 until bucketCount).map { index ->
            AnalyticsTimeBucket(requests[index], blocked[index])
        },
        availableDays = availableDays.coerceAtMost(range.days),
        requestedDays = range.days
    )
}
