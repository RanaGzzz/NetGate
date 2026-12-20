package com.aistudio.netgate.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.auroraConicRim
import io.eyram.iconsax.R as IconsaxR
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TreeMap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

val SniAnalyticsChartPointCountKey = SemanticsPropertyKey<Int>("SniAnalyticsChartPointCount")
val SniAnalyticsChartAllowedSegmentsKey = SemanticsPropertyKey<Int>("SniAnalyticsChartAllowedSegments")
val SniAnalyticsChartBlockedSegmentsKey = SemanticsPropertyKey<Int>("SniAnalyticsChartBlockedSegments")
val SniAnalyticsChartMaxHitsKey = SemanticsPropertyKey<Int>("SniAnalyticsChartMaxHits")

@Immutable
data class SniActivityPoint(
    val timestampMs: Long,
    val allowedHits: Int,
    val blockedHits: Int
)

@Immutable
data class SniActivitySeries(
    val points: List<SniActivityPoint>,
    val bucketSizeMs: Long,
    val minTimestampMs: Long,
    val maxTimestampMs: Long,
    val maxHits: Int
) {
    val hasData: Boolean get() = points.isNotEmpty() && maxHits > 0

    companion object {
        val EMPTY = SniActivitySeries(
            points = emptyList(),
            bucketSizeMs = 0L,
            minTimestampMs = 0L,
            maxTimestampMs = 0L,
            maxHits = 0
        )
    }
}

@Immutable
data class SniCategoryStat(
    val reason: AdBlockReason,
    val count: Int,
    val fraction: Float
)

@Immutable
data class SniDomainStat(
    val domain: String,
    val count: Int,
    val blockedCount: Int,
    val allowedCount: Int,
    val fractionOfTop: Float
)

@Immutable
data class SniProxyLiveAnalyticsData(
    val series: SniActivitySeries,
    val categories: List<SniCategoryStat>,
    val topDomains: List<SniDomainStat>
)

object SniProxyAnalyticsComputer {

    private const val ONE_SECOND_MS = 1_000L
    private const val ONE_MINUTE_MS = 60_000L

    fun isBlockedStatus(status: DnsQueryStatus): Boolean =
        status == DnsQueryStatus.BLOCKED_AD ||
            status == DnsQueryStatus.BLOCKED_WEBSITE ||
            status == DnsQueryStatus.BLOCKED_HTTPS ||
            status == DnsQueryStatus.BLOCKED_APP

    fun chooseBucketSizeMs(spanMs: Long): Long = when {
        spanMs <= 0L -> 5L * ONE_SECOND_MS
        spanMs <= ONE_MINUTE_MS -> 5L * ONE_SECOND_MS
        spanMs <= 5L * ONE_MINUTE_MS -> 15L * ONE_SECOND_MS
        spanMs <= 30L * ONE_MINUTE_MS -> ONE_MINUTE_MS
        spanMs <= 2L * 60L * ONE_MINUTE_MS -> 5L * ONE_MINUTE_MS
        else -> {
            val minutes = ceil(spanMs.toDouble() / (24.0 * ONE_MINUTE_MS)).toLong().coerceAtLeast(10L)
            minutes * ONE_MINUTE_MS
        }
    }

    /**
     * Groups genuine log entries into chronological timestamp buckets.
     * Missing intermediate intervals are intentionally omitted so real gaps stay visible.
     */
    fun buildActivitySeries(entries: List<DnsQueryLogEntry>): SniActivitySeries {
        val timestamped = entries.filter { it.timestampMs > 0L }
        if (timestamped.isEmpty()) return SniActivitySeries.EMPTY

        val minRaw = timestamped.minOf { it.timestampMs }
        val maxRaw = timestamped.maxOf { it.timestampMs }
        val bucketSizeMs = chooseBucketSizeMs((maxRaw - minRaw).coerceAtLeast(0L))

        val buckets = TreeMap<Long, IntArray>() // [0] = allowedHits, [1] = blockedHits
        for (entry in timestamped) {
            val bucketStart = (entry.timestampMs / bucketSizeMs) * bucketSizeMs
            val hits = entry.hitCount.coerceAtLeast(1)
            val counts = buckets.getOrPut(bucketStart) { IntArray(2) }
            if (isBlockedStatus(entry.status)) {
                counts[1] += hits
            } else {
                counts[0] += hits
            }
        }

        val points = buckets.entries.map { (ts, counts) ->
            SniActivityPoint(
                timestampMs = ts,
                allowedHits = counts[0],
                blockedHits = counts[1]
            )
        }
        val maxHits = points.maxOf { max(it.allowedHits, it.blockedHits) }.coerceAtLeast(0)
        return SniActivitySeries(
            points = points,
            bucketSizeMs = bucketSizeMs,
            minTimestampMs = points.first().timestampMs,
            maxTimestampMs = points.last().timestampMs,
            maxHits = maxHits
        )
    }

    /**
     * Splits a series into contiguous active segments (value > 0), breaking whenever
     * there is a genuine gap between buckets or an inactive zero-count interval.
     */
    fun buildSeriesSegments(
        points: List<SniActivityPoint>,
        bucketSizeMs: Long,
        valueSelector: (SniActivityPoint) -> Int
    ): List<List<SniActivityPoint>> {
        if (points.isEmpty()) return emptyList()
        val maxAdjacentDeltaMs = if (bucketSizeMs > 0L) (bucketSizeMs * 1.5).toLong() else 0L
        val segments = mutableListOf<List<SniActivityPoint>>()
        var current = mutableListOf<SniActivityPoint>()

        for (point in points) {
            val value = valueSelector(point)
            if (value <= 0) {
                if (current.isNotEmpty()) {
                    segments.add(current)
                    current = mutableListOf()
                }
                continue
            }
            if (current.isNotEmpty()) {
                val delta = point.timestampMs - current.last().timestampMs
                if (delta < 0L || (maxAdjacentDeltaMs > 0L && delta > maxAdjacentDeltaMs)) {
                    segments.add(current)
                    current = mutableListOf()
                }
            }
            current.add(point)
        }
        if (current.isNotEmpty()) {
            segments.add(current)
        }
        return segments
    }

    /**
     * Builds real category proportions solely from existing AdBlockReason values.
     * Returns an empty list when no categorized block entries exist.
     */
    fun buildCategoryDistribution(entries: List<DnsQueryLogEntry>): List<SniCategoryStat> {
        val counts = mutableMapOf<AdBlockReason, Int>()
        for (entry in entries) {
            if (entry.blockReason == AdBlockReason.NONE) continue
            val hits = entry.hitCount.coerceAtLeast(1)
            counts[entry.blockReason] = (counts[entry.blockReason] ?: 0) + hits
        }
        val total = counts.values.sum()
        if (total <= 0) return emptyList()
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<AdBlockReason, Int>> { it.value }.thenBy { it.key.label })
            .map { (reason, count) ->
                SniCategoryStat(
                    reason = reason,
                    count = count,
                    fraction = count.toFloat() / total.toFloat()
                )
            }
    }

    /**
     * Aggregates the most frequent domains present in the given (already filtered) log list.
     */
    fun buildTopDomains(entries: List<DnsQueryLogEntry>, limit: Int = 5): List<SniDomainStat> {
        if (limit <= 0) return emptyList()
        val totals = mutableMapOf<String, IntArray>() // [0] = allowed, [1] = blocked
        for (entry in entries) {
            val domain = entry.domain.trim().lowercase(Locale.ROOT)
            if (domain.isEmpty()) continue
            val hits = entry.hitCount.coerceAtLeast(1)
            val counts = totals.getOrPut(domain) { IntArray(2) }
            if (isBlockedStatus(entry.status)) {
                counts[1] += hits
            } else {
                counts[0] += hits
            }
        }
        if (totals.isEmpty()) return emptyList()
        val sorted = totals.entries
            .map { (domain, counts) -> Triple(domain, counts[0], counts[1]) }
            .sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second + it.third }.thenBy { it.first })
            .take(limit)
        val topTotal = (sorted.first().second + sorted.first().third).coerceAtLeast(1)
        return sorted.map { (domain, allowed, blocked) ->
            val total = allowed + blocked
            SniDomainStat(
                domain = domain,
                count = total,
                blockedCount = blocked,
                allowedCount = allowed,
                fractionOfTop = total.toFloat() / topTotal.toFloat()
            )
        }
    }

    fun compute(entries: List<DnsQueryLogEntry>, maxDomains: Int = 5): SniProxyLiveAnalyticsData =
        SniProxyLiveAnalyticsData(
            series = buildActivitySeries(entries),
            categories = buildCategoryDistribution(entries),
            topDomains = buildTopDomains(entries, limit = maxDomains)
        )
}

@Composable
fun SniProxyLiveAnalyticsCard(
    filteredLogs: List<DnsQueryLogEntry>,
    totalLogsCount: Int,
    blockedCount: Int,
    allowedCount: Int,
    isFilterActive: Boolean,
    isWide: Boolean = false,
    embedded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val accent = WifiAccent

    val analytics = remember(filteredLogs) {
        SniProxyAnalyticsComputer.compute(filteredLogs)
    }

    if (embedded) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.28f else 0.58f),
            border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.26f else 0.22f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("https_proxy_live_analytics")
        ) {
            SniProxyLiveAnalyticsBody(
                analytics = analytics,
                filteredLogsCount = filteredLogs.size,
                totalLogsCount = totalLogsCount,
                blockedCount = blockedCount,
                allowedCount = allowedCount,
                isFilterActive = isFilterActive,
                isWide = isWide,
                accent = accent,
                effectivePriority = effectivePriority,
                reducedMotion = reducedMotion,
                compact = true
            )
        }
    } else {
        val cardShape = RoundedCornerShape(22.dp)
        FrostedSurface(
            shape = cardShape,
            borderAccent = accent.copy(alpha = 0.38f),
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
                .testTag("sni_proxy_live_analytics_card")
        ) {
            SniProxyLiveAnalyticsBody(
                analytics = analytics,
                filteredLogsCount = filteredLogs.size,
                totalLogsCount = totalLogsCount,
                blockedCount = blockedCount,
                allowedCount = allowedCount,
                isFilterActive = isFilterActive,
                isWide = isWide,
                accent = accent,
                effectivePriority = effectivePriority,
                reducedMotion = reducedMotion,
                compact = false
            )
        }
    }
}

@Composable
private fun SniProxyLiveAnalyticsBody(
    analytics: SniProxyLiveAnalyticsData,
    filteredLogsCount: Int,
    totalLogsCount: Int,
    blockedCount: Int,
    allowedCount: Int,
    isFilterActive: Boolean,
    isWide: Boolean,
    accent: Color,
    effectivePriority: com.aistudio.netgate.data.model.VisualPerformancePriority,
    reducedMotion: Boolean,
    compact: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val contentPadding = if (compact) 10.dp else 12.dp
    val sectionGap = if (compact) 8.dp else 10.dp
    Column(modifier = Modifier.padding(contentPadding)) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
                    modifier = Modifier.size(if (compact) 28.dp else 34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val iconDp = if (compact) 15.dp else 18.dp
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_status_up),
                            contentDescription = null,
                            primaryColor = accent,
                            secondaryColor = accent.copy(alpha = 0.5f),
                            iconSize = iconDp,
                            modifier = Modifier.size(iconDp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(if (compact) 8.dp else 10.dp))
                Column {
                    Text(
                        text = "Live Analytics",
                        style = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                            .copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isFilterActive) {
                            "Showing $filteredLogsCount of $totalLogsCount matching logs"
                        } else {
                            "Timestamped activity from live logs"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isFilterActive) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WarningAmber.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.36f))
                ) {
                    Text(
                        text = "FILTERED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = WarningAmber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(sectionGap))

        // 1. Compact Activity Metric Cards (reusing existing counters)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnalyticsMetricCard(
                label = "Total Requests",
                value = totalLogsCount.toString(),
                accent = accent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sni_analytics_metric_total")
            )
            AnalyticsMetricCard(
                label = "Allowed",
                value = allowedCount.toString(),
                accent = EmeraldPrimary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sni_analytics_metric_allowed")
            )
            AnalyticsMetricCard(
                label = "Blocked",
                value = blockedCount.toString(),
                accent = BlockedRed,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sni_analytics_metric_blocked")
            )
        }

        Spacer(modifier = Modifier.height(sectionGap))

        // 2. Live Activity Line Chart (genuine timestamps, real gaps, no fabrication)
        SniLiveActivityChartSection(
            series = analytics.series,
            effectivePriority = effectivePriority,
            reducedMotion = reducedMotion
        )

        // 3. Category Distribution & 4. Top Domains
        val hasCategories = analytics.categories.isNotEmpty()
        val hasTopDomains = analytics.topDomains.isNotEmpty()
        if (hasCategories || hasTopDomains) {
            Spacer(modifier = Modifier.height(sectionGap))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(sectionGap))

            if (isWide && hasCategories && hasTopDomains) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryDistributionSection(
                        categories = analytics.categories,
                        effectivePriority = effectivePriority,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.weight(1f)
                    )
                    TopDomainsSection(
                        domains = analytics.topDomains,
                        effectivePriority = effectivePriority,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                if (hasCategories) {
                    CategoryDistributionSection(
                        categories = analytics.categories,
                        effectivePriority = effectivePriority,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (hasCategories && hasTopDomains) {
                    Spacer(modifier = Modifier.height(sectionGap))
                }
                if (hasTopDomains) {
                    TopDomainsSection(
                        domains = analytics.topDomains,
                        effectivePriority = effectivePriority,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SniLiveActivityChartSection(
    series: SniActivitySeries,
    effectivePriority: com.aistudio.netgate.data.model.VisualPerformancePriority,
    reducedMotion: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val allowedSegments = remember(series) {
        SniProxyAnalyticsComputer.buildSeriesSegments(series.points, series.bucketSizeMs) { it.allowedHits }
    }
    val blockedSegments = remember(series) {
        SniProxyAnalyticsComputer.buildSeriesSegments(series.points, series.bucketSizeMs) { it.blockedHits }
    }
    val chartAlpha by animateFloatAsState(
        targetValue = if (series.hasData) 1f else 0f,
        animationSpec = MotionTokens.cleanTween(200, effectivePriority, reducedMotion),
        label = "sni_analytics_chart_alpha"
    )
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.40f)
    val bucketLabel = remember(series.bucketSizeMs) { formatBucketLabel(series.bucketSizeMs) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.36f else 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Activity Timeline",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = EmeraldPrimary, label = "Allowed")
                    LegendDot(color = BlockedRed, label = "Blocked")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (!series.hasData) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .testTag("sni_analytics_chart_empty")
                ) {
                    Text(
                        text = "No timestamped activity in current view",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .semantics {
                            this[SniAnalyticsChartPointCountKey] = series.points.size
                            this[SniAnalyticsChartAllowedSegmentsKey] = allowedSegments.size
                            this[SniAnalyticsChartBlockedSegmentsKey] = blockedSegments.size
                            this[SniAnalyticsChartMaxHitsKey] = series.maxHits
                        }
                        .testTag("sni_analytics_activity_chart")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val padStart = 4.dp.toPx()
                        val padEnd = 4.dp.toPx()
                        val padTop = 8.dp.toPx()
                        val padBottom = 6.dp.toPx()
                        val plotW = (size.width - padStart - padEnd).coerceAtLeast(1f)
                        val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                        val baselineY = padTop + plotH

                        // Subtle horizontal gridlines (0%, 50%, 100%)
                        val strokePx = 1.dp.toPx()
                        for (i in 0..2) {
                            val y = padTop + (plotH * i / 2f)
                            drawLine(
                                color = gridColor,
                                start = Offset(padStart, y),
                                end = Offset(padStart + plotW, y),
                                strokeWidth = strokePx
                            )
                        }

                        val spanMs = (series.maxTimestampMs - series.minTimestampMs).coerceAtLeast(0L)
                        val maxVal = series.maxHits.coerceAtLeast(1).toFloat()

                        fun xFor(ts: Long): Float = if (spanMs <= 0L) {
                            padStart + plotW / 2f
                        } else {
                            padStart + ((ts - series.minTimestampMs).toFloat() / spanMs.toFloat()) * plotW
                        }

                        fun yFor(value: Int): Float =
                            baselineY - (value.toFloat() / maxVal).coerceIn(0f, 1f) * plotH

                        fun drawSeries(
                            segments: List<List<SniActivityPoint>>,
                            color: Color,
                            valueSelector: (SniActivityPoint) -> Int
                        ) {
                            val alpha = chartAlpha.coerceIn(0f, 1f)
                            if (alpha <= 0f) return
                            val lineWidth = 2.dp.toPx()
                            val dotRadius = 3.dp.toPx()
                            for (segment in segments) {
                                if (segment.size >= 2) {
                                    val path = Path()
                                    segment.forEachIndexed { idx, pt ->
                                        val px = xFor(pt.timestampMs)
                                        val py = yFor(valueSelector(pt))
                                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                    }
                                    drawPath(
                                        path = path,
                                        color = color.copy(alpha = 0.92f * alpha),
                                        style = Stroke(
                                            width = lineWidth,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                                for (pt in segment) {
                                    val px = xFor(pt.timestampMs)
                                    val py = yFor(valueSelector(pt))
                                    drawCircle(
                                        color = color.copy(alpha = alpha),
                                        radius = dotRadius,
                                        center = Offset(px, py)
                                    )
                                }
                            }
                        }

                        drawSeries(allowedSegments, EmeraldPrimary) { it.allowedHits }
                        drawSeries(blockedSegments, BlockedRed) { it.blockedHits }
                    }

                    Text(
                        text = "Peak ${series.maxHits}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatAxisTime(series.minTimestampMs, series.maxTimestampMs - series.minTimestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "$bucketLabel bins",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatAxisTime(series.maxTimestampMs, series.maxTimestampMs - series.minTimestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryDistributionSection(
    categories: List<SniCategoryStat>,
    effectivePriority: com.aistudio.netgate.data.model.VisualPerformancePriority,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.35f)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.32f else 0.68f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
        modifier = modifier.testTag("sni_analytics_categories")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Block Categories",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            categories.forEach { stat ->
                val color = categoryColor(stat.reason)
                val pct = (stat.fraction * 100f).roundToInt()
                val animatedFraction by animateFloatAsState(
                    targetValue = stat.fraction.coerceIn(0f, 1f),
                    animationSpec = MotionTokens.cleanTween(220, effectivePriority, reducedMotion),
                    label = "sni_category_${stat.reason.name}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stat.reason.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${stat.count} ($pct%)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = color,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    ) {
                        val r = CornerRadius(size.height / 2f)
                        drawRoundRect(color = trackColor, cornerRadius = r)
                        val fillW = (size.width * animatedFraction).coerceAtLeast(if (stat.count > 0) 4.dp.toPx() else 0f)
                        if (fillW > 0f) {
                            drawRoundRect(
                                color = color,
                                size = Size(fillW.coerceAtMost(size.width), size.height),
                                cornerRadius = r
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopDomainsSection(
    domains: List<SniDomainStat>,
    effectivePriority: com.aistudio.netgate.data.model.VisualPerformancePriority,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.35f)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.32f else 0.68f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
        modifier = modifier.testTag("sni_analytics_top_domains")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Top Domains",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            domains.forEach { stat ->
                val animatedTotalFraction by animateFloatAsState(
                    targetValue = stat.fractionOfTop.coerceIn(0f, 1f),
                    animationSpec = MotionTokens.cleanTween(220, effectivePriority, reducedMotion),
                    label = "sni_domain_${stat.domain}"
                )
                val blockedRatio = if (stat.count > 0) stat.blockedCount.toFloat() / stat.count.toFloat() else 0f
                val countColor = when {
                    stat.blockedCount > 0 && stat.allowedCount == 0 -> BlockedRed
                    stat.allowedCount > 0 && stat.blockedCount == 0 -> EmeraldPrimary
                    else -> WifiAccent
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stat.domain,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stat.count.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = countColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    ) {
                        val r = CornerRadius(size.height / 2f)
                        drawRoundRect(color = trackColor, cornerRadius = r)
                        val totalW = (size.width * animatedTotalFraction).coerceAtMost(size.width)
                        val blockedW = totalW * blockedRatio
                        val allowedW = (totalW - blockedW).coerceAtLeast(0f)
                        if (blockedW > 0f) {
                            drawRoundRect(
                                color = BlockedRed,
                                size = Size(blockedW, size.height),
                                cornerRadius = r
                            )
                        }
                        if (allowedW > 0f) {
                            drawRoundRect(
                                color = EmeraldPrimary,
                                topLeft = Offset(blockedW, 0f),
                                size = Size(allowedW, size.height),
                                cornerRadius = r
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier.size(7.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun categoryColor(reason: AdBlockReason): Color = when (reason) {
    AdBlockReason.ADS -> BlockedRed
    AdBlockReason.TRACKER -> WarningAmber
    AdBlockReason.MALWARE -> BlockedRed
    AdBlockReason.PHISHING -> CloudflareOrange
    AdBlockReason.TELEMETRY -> DataAccent
    AdBlockReason.CUSTOM_RULE -> WifiAccent
    AdBlockReason.NONE -> EmeraldPrimary
}

private fun formatBucketLabel(bucketSizeMs: Long): String = when {
    bucketSizeMs < 60_000L -> "${(bucketSizeMs / 1_000L).coerceAtLeast(1L)}s"
    else -> "${(bucketSizeMs / 60_000L).coerceAtLeast(1L)}m"
}

private fun formatAxisTime(timestampMs: Long, spanMs: Long): String {
    val pattern = if (spanMs <= 10L * 60_000L) "HH:mm:ss" else "HH:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMs))
}
