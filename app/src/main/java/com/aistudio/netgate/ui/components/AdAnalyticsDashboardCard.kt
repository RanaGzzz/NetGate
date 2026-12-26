package com.aistudio.netgate.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.vectorResource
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
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraCoralBlocked
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import io.eyram.iconsax.R as IconsaxR
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AdAnalyticsDashboardCard(
    analytics: AdAnalyticsSummary,
    modifier: Modifier = Modifier,
    isThreatShieldActive: Boolean = false,
    loadIcon: (suspend (String) -> ImageBitmap?)? = null,
    cachedIcon: (String) -> ImageBitmap? = { null }
) {
    // Blocked activity is about what was stopped, so the card carries NetGate's blocked red accent
    // while adapting surfaces, borders, and text to the active NetGate theme.
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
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

    FrostedSurface(
        shape = cardShape,
        borderAccent = accent.copy(alpha = 0.42f),
        modifier = modifier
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
            .testTag("ad_analytics_dashboard_card")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            val isCompactHeader = maxWidth < 370.dp

            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. Hero Header: Icon + Title/Subtitle + Shield Status Pill + Total Blocks Gauge
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        BlockedActivityHeroIconBadge(
                            accent = accent,
                            hasBlockedActivity = hasBlockedActivity,
                            analyticsProgress = analyticsProgress,
                            neutralColor = analyticsNeutral
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Blocked Activity",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                accent,
                                                reqAccent.copy(alpha = 0.75f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Top blocked domains & apps generating requests",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isCompactHeader) {
                        Spacer(modifier = Modifier.width(10.dp))
                        HeaderStatusAndBlocksCluster(
                            analytics = analytics,
                            isThreatShieldActive = isThreatShieldActive,
                            accent = accent,
                            shieldGreen = shieldGreen,
                            isDark = isDark,
                            horizontalEndAligned = true
                        )
                    }
                }

                if (isCompactHeader) {
                    Spacer(modifier = Modifier.height(10.dp))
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
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.24f else 0.42f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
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
                                text = "No blocked requests recorded yet. Browse with the firewall active to fill this in.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Activity over time (session telemetry only; no synthetic history)
                var selectedRange by rememberSaveable { mutableStateOf(UsageTimeRange.LAST_24H) }
                var selectedBucket by rememberSaveable { mutableStateOf<Int?>(null) }
                val reducedMotion = LocalReducedMotion.current
                val buckets = remember(
                    analytics.requestTimestamps,
                    analytics.blockedTimestamps,
                    selectedRange
                ) {
                    bucketAnalyticsTimestamps(
                        requestTimestamps = analytics.requestTimestamps,
                        blockedTimestamps = analytics.blockedTimestamps,
                        range = selectedRange,
                        nowMs = System.currentTimeMillis()
                    )
                }
                val rangeLabel = selectedRange.label
                val requestBuckets = buckets.buckets.map { it.requestCount }
                val blockedBuckets = buckets.buckets.map { it.blockedCount }
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "ACTIVITY OVER TIME",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UsageTimeRange.entries.forEach { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = { selectedRange = range },
                            label = { Text(range.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (requestBuckets.all { it == 0L } && blockedBuckets.all { it == 0L }) {
                    Text(
                        text = "No ${rangeLabel.lowercase()} activity recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val maxBucket = (requestBuckets + blockedBuckets).maxOrNull()?.coerceAtLeast(1L) ?: 1L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        requestBuckets.forEachIndexed { index, requestCount ->
                            val blockedCount = blockedBuckets.getOrElse(index) { 0L }
                            val requestHeight = (requestCount.toFloat() / maxBucket) * 72f
                            val blockedHeight = (blockedCount.toFloat() / maxBucket) * 72f
                            val animatedRequestHeight = animateFloatAsState(
                                targetValue = requestHeight,
                                animationSpec = if (reducedMotion) snap() else tween(280),
                                label = "request_bucket_$index"
                            ).value
                            val animatedBlockedHeight = animateFloatAsState(
                                targetValue = blockedHeight,
                                animationSpec = if (reducedMotion) snap() else tween(280),
                                label = "blocked_bucket_$index"
                            ).value
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { selectedBucket = index }
                                    .semantics {
                                        contentDescription = "Bucket ${index + 1}: ${requestCount} requests, ${blockedCount} blocked"
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(animatedRequestHeight.dp.coerceAtLeast(1.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(animatedBlockedHeight.dp.coerceAtLeast(0.dp))
                                        .background(accent)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val selected = selectedBucket
                    if (selected != null && selected in requestBuckets.indices) {
                        val requestCount = requestBuckets[selected]
                        val blockedCount = blockedBuckets.getOrElse(selected) { 0L }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = "Bucket ${selected + 1}: ${requestCount} requests, ${blockedCount} blocked",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    if (buckets.availableDays < selectedRange.days) {
                        Text(
                            text = "Available session history only: ${buckets.availableDays} of ${selectedRange.days} days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = "Blue: requests, red: blocked. Tap a bar for exact counts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 2. Top Blocked Domains
                val topDomains = remember(analytics.topBlockedDomains) {
                    analytics.topBlockedDomains.take(5)
                }
                if (topDomains.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val domainHitSeries = remember(topDomains) {
                        val maxHits = topDomains.maxOf { it.hits }.coerceAtLeast(1L).toFloat()
                        topDomains.reversed().map { (it.hits / maxHits).coerceIn(0.08f, 1f) }
                    }
                    SectionHeaderWithMiniTrend(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_radar),
                        title = "TOP BLOCKED DOMAINS",
                        accent = accent,
                        isSparkline = true,
                        normalizedPoints = domainHitSeries
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val maxDomainHits = topDomains.maxOf { it.hits }.coerceAtLeast(1L)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        topDomains.forEachIndexed { index, domainStat ->
                            TopBlockedDomainBarRow(
                                stat = domainStat,
                                rank = index,
                                maxHits = maxDomainHits,
                                accent = accent,
                                reqAccent = reqAccent,
                                isDark = isDark
                            )
                        }
                    }
                }

                // 3. Top Apps Generating Requests
                val topApps = remember(analytics.topApps) {
                    analytics.topApps.take(4)
                }
                if (topApps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val appSeries = remember(topApps) {
                        val maxReqs = topApps.maxOf { it.totalRequests }.coerceAtLeast(1L).toFloat()
                        topApps.reversed().map { (it.totalRequests / maxReqs).coerceIn(0.10f, 1f) }
                    }
                    SectionHeaderWithMiniTrend(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cpu),
                        title = "TOP APPS GENERATING REQUESTS",
                        accent = reqAccent,
                        isSparkline = false,
                        normalizedPoints = appSeries
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val maxAppRequests = topApps.maxOf { it.totalRequests }.coerceAtLeast(1L)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedActivityHeroIconBadge(
    accent: Color,
    hasBlockedActivity: Boolean,
    analyticsProgress: Float,
    neutralColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier.size(40.dp)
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
    val animatedRingSweep by animateFloatAsState(
        targetValue = if (analytics.totalBlockedRequests > 0L) blockRatio.coerceAtLeast(0.18f) else 0f,
        animationSpec = tween(durationMillis = 450),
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
private fun ThreatShieldPill(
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
private fun TotalBlocksRingMetric(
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
private fun SectionHeaderWithMiniTrend(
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
private fun TopBlockedDomainBarRow(
    stat: TopDomainStat,
    rank: Int,
    maxHits: Long,
    accent: Color,
    reqAccent: Color,
    isDark: Boolean
) {
    val targetFraction = (stat.hits.toFloat() / maxHits.toFloat()).coerceIn(0.10f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 360),
        label = "domain_bar_fraction_$rank"
    )
    val reasonAccent = when (stat.blockReason) {
        AdBlockReason.TRACKER -> reqAccent
        AdBlockReason.MALWARE -> WarningAmber
        AdBlockReason.TELEMETRY -> DataAccent
        AdBlockReason.ADS, AdBlockReason.PHISHING, AdBlockReason.CUSTOM_RULE, AdBlockReason.NONE -> accent
    }
    val rowBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    }
    val rowBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.30f else 0.45f)

    Surface(
        shape = RoundedCornerShape(11.dp),
        color = rowBg,
        border = BorderStroke(1.dp, rowBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocked_activity_domain_row_$rank")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Domain icon + domain name overlaid on the proportional bar fill
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (isDark) 0.14f else 0.08f),
                                    accent.copy(alpha = if (isDark) (if (rank == 0) 0.48f else 0.30f) else (if (rank == 0) 0.26f else 0.16f))
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = accent.copy(alpha = if (rank == 0) 0.72f else 0.40f),
                            shape = RoundedCornerShape(8.dp)
                        )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(
                            id = when (stat.blockReason) {
                                AdBlockReason.ADS, AdBlockReason.NONE -> IconsaxR.drawable.twotone_global_search
                                AdBlockReason.TRACKER -> IconsaxR.drawable.twotone_radar
                                AdBlockReason.MALWARE, AdBlockReason.PHISHING -> IconsaxR.drawable.twotone_danger
                                AdBlockReason.TELEMETRY -> IconsaxR.drawable.twotone_activity
                                AdBlockReason.CUSTOM_RULE -> IconsaxR.drawable.twotone_shield
                            }
                        ),
                        contentDescription = null,
                        iconSize = 15.dp,
                        primaryColor = reasonAccent,
                        secondaryColor = reasonAccent.copy(alpha = 0.45f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stat.domain,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (rank == 0) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dashboardProvenanceLabel(stat.provenance),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("blocked_activity_domain_provenance_$rank")
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Middle-right: compact equalizer spectrum reflecting relative volume
            DomainHitEqualizer(
                intensity = animatedFraction,
                accent = accent,
                muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                modifier = Modifier.size(width = 28.dp, height = 16.dp)
            )

            Spacer(modifier = Modifier.width(6.dp))

            // Far right: Hit count pill
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = if (isDark) 0.20f else 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = if (rank == 0) 0.65f else 0.36f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (rank == 0) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_danger),
                            contentDescription = null,
                            iconSize = 11.dp,
                            primaryColor = accent,
                            secondaryColor = accent.copy(alpha = 0.5f),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = "${formatWithCommas(stat.hits)} hits",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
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
private fun TopAppRequestRow(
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
    val reqFraction by animateFloatAsState(
        targetValue = (totalReqs.toFloat() / maxRequests.toFloat()).coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 360),
        label = "app_req_bar"
    )
    val blockedFractionTarget = if (totalReqs > 0L && blockedReqs > 0L) {
        (blockedReqs.toFloat() / totalReqs.toFloat()).coerceIn(0.08f, 1f)
    } else {
        0f
    }
    val blockedFraction by animateFloatAsState(
        targetValue = blockedFractionTarget,
        animationSpec = tween(durationMillis = 360),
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

    val rowBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    }
    val rowBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.30f else 0.45f)
    val appTitle = stat.appName.ifBlank { stat.appPackage }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = rowBg,
        border = BorderStroke(1.dp, rowBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp)
        ) {
            val isWideRow = maxWidth >= 460.dp

            if (isWideRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppSmallIconBadge(iconBitmap = iconBitmap, appTitle = appTitle, primaryColor = primaryColor, isDark = isDark)
                    Spacer(modifier = Modifier.width(8.dp))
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
                        Spacer(modifier = Modifier.width(8.dp))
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
                            .padding(start = 34.dp)
                    )
                }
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

private fun formatWithCommas(value: Long): String {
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
    val allTimestamps = requestTimestamps + blockedTimestamps
    val availableDays = if (allTimestamps.isEmpty()) {
        0
    } else {
        val oldest = allTimestamps.minOrNull() ?: nowMs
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
