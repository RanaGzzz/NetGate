package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.accentColor
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartProtectionProfileCard(
    currentProfile: SmartProtectionProfile,
    onSelectProfile: (SmartProtectionProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    // Every profile has its own accent; the card, the selected chip and the info row follow it.
    val accent = currentProfile.accentColor()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val isDark = LocalIsDarkTheme.current

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.44f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_protection_profile_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Smart Protection Profiles",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.42f))
                ) {
                    Text(
                        text = currentProfile.title,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmartProtectionProfile.entries.forEach { profile ->
                    val isSelected = profile == currentProfile
                    val chipAccent = profile.accentColor()

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) {
                            chipAccent.copy(alpha = if (isDark) 0.22f else 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.30f else 0.50f)
                        },
                        border = BorderStroke(
                            if (isSelected) 1.2.dp else 0.8.dp,
                            if (isSelected) {
                                chipAccent.copy(alpha = 0.80f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
                            }
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectProfile(profile) }
                            .testTag("profile_chip_${profile.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(chipAccent.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                                        contentDescription = "Selected",
                                        iconSize = 13.dp,
                                        primaryColor = chipAccent,
                                        secondaryColor = chipAccent.copy(alpha = 0.5f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(chipAccent)
                                )
                            }
                            Spacer(modifier = Modifier.width(if (isSelected) 6.dp else 8.dp))
                            Text(
                                text = profile.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) chipAccent else onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = if (isDark) 0.12f else 0.08f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                val profilePolicy = LocalAnimationPolicy.current
                val profileProgress = rememberLifecycleMotionProgress(
                    active = profilePolicy.infiniteAnimationsEnabled,
                    durationMillis = 1500,
                    label = "smart_profile_icon"
                ).value
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                        contentDescription = null,
                        iconSize = 16.dp,
                        primaryColor = accent,
                        secondaryColor = accent.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(16.dp)
                            .drawWithContent {
                                // Two charge sparks travel diagonally along the bolt.
                                for (i in 0 until 2) {
                                    val p = (profileProgress + i * 0.5f) % 1f
                                    drawCircle(
                                        color = accent.copy(alpha = (1f - p * 0.65f).coerceIn(0.18f, 0.92f)),
                                        radius = 1.15.dp.toPx(),
                                        center = Offset(
                                            size.width * (0.12f + 0.76f * p),
                                            size.height * (0.88f - 0.76f * p)
                                        )
                                    )
                                }
                                drawContent()
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = currentProfile.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Live interception metrics rendered inside the Content & Safety Blocker hero card.
 * Preserves the compact 2-total row, 5 category tiles, and performance strip while adding
 * a proportional block-rate bar, per-category share bars, and a memory-budget indicator bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdAnalyticsMetricsSection(
    analytics: AdAnalyticsSummary,
    duplicatesRemovedCount: Int,
    compressedCacheBytes: Long,
    avgLookupLatencyMicros: Long,
    skippedFilterListCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val trackerAccent = if (isDark) WifiAccent else WifiAccentDeep
    val phishingAccent = MaterialTheme.colorScheme.tertiary
    val blockRatePct = computeBlockRatePercent(analytics.totalRequests, analytics.totalBlockedRequests)
    val blockRateLabel = formatBlockRatePercent(blockRatePct)

    val categoryTotal = (
        analytics.adsBlocked +
            analytics.trackersBlocked +
            analytics.malwareBlocked +
            analytics.phishingBlocked +
            analytics.telemetryBlocked
        ).coerceAtLeast(0L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnalyticsTotal(
                label = "Total Requests",
                value = formatStatNumber(analytics.totalRequests),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                testTag = "analytics_stat_total_requests"
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            )
            Spacer(modifier = Modifier.width(10.dp))
            AnalyticsTotal(
                label = "Total Blocked",
                value = formatStatNumber(analytics.totalBlockedRequests),
                color = BlockedRed,
                modifier = Modifier.weight(1f),
                testTag = "analytics_stat_total_blocked"
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = trackerAccent.copy(alpha = if (isDark) 0.18f else 0.14f),
                border = BorderStroke(1.dp, trackerAccent.copy(alpha = 0.52f))
            ) {
                Text(
                    text = blockRateLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = trackerAccent,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        // Dual-tone block-rate progress bar directly beneath the Requests vs Blocked row
        ProportionalMeterBar(
            fraction = blockRatePct / 100f,
            startColor = trackerAccent,
            endColor = BlockedRed,
            height = 6.dp
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 5 Category Breakdown Tiles (Ads, Trackers, Malware, Phishing, Telemetry) with share bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CategoryPill(
                label = "Ads",
                count = analytics.adsBlocked,
                share = if (categoryTotal > 0L) analytics.adsBlocked.toFloat() / categoryTotal else 0f,
                color = BlockedRed,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Trackers",
                count = analytics.trackersBlocked,
                share = if (categoryTotal > 0L) analytics.trackersBlocked.toFloat() / categoryTotal else 0f,
                color = trackerAccent,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Malware",
                count = analytics.malwareBlocked,
                share = if (categoryTotal > 0L) analytics.malwareBlocked.toFloat() / categoryTotal else 0f,
                color = WarningAmber,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Phishing",
                count = analytics.phishingBlocked,
                share = if (categoryTotal > 0L) analytics.phishingBlocked.toFloat() / categoryTotal else 0f,
                color = phishingAccent,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Telemetry",
                count = analytics.telemetryBlocked,
                share = if (categoryTotal > 0L) analytics.telemetryBlocked.toFloat() / categoryTotal else 0f,
                color = DataAccent,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Engine performance: latency, compressed cache, deduplication, memory-budget note & micro bar.
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.32f else 0.48f),
            border = BorderStroke(
                0.8.dp,
                if (skippedFilterListCount > 0) {
                    WarningAmber.copy(alpha = 0.40f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ad_engine_performance_bar")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val latencyLabel = if (avgLookupLatencyMicros in 1..9999) {
                        String.format(Locale.US, "%.1f ms", avgLookupLatencyMicros / 1000.0)
                    } else if (avgLookupLatencyMicros >= 10000) {
                        "${avgLookupLatencyMicros / 1000L} ms"
                    } else {
                        "< 1 ms"
                    }
                    EngineMetric(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                        tint = EmeraldPrimary,
                        text = "DNS Latency: $latencyLabel",
                        textColor = EmeraldPrimary,
                        bold = true
                    )
                    EngineMetric(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_folder),
                        tint = DataAccent,
                        text = "GZIP: ${formatBytesCompact(compressedCacheBytes)}",
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (duplicatesRemovedCount > 0) {
                        EngineMetric(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                            tint = EmeraldPrimary,
                            text = "Dedup: -${formatStatNumber(duplicatesRemovedCount.toLong())}",
                            textColor = EmeraldPrimary
                        )
                    }
                    if (skippedFilterListCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = WarningAmber.copy(alpha = if (isDark) 0.16f else 0.14f)
                        ) {
                            Text(
                                text = "Memory budget: $skippedFilterListCount list" +
                                    (if (skippedFilterListCount == 1) "" else "s") + " skipped",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = WarningAmber,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("ad_memory_budget_warning")
                            )
                        }
                    }
                }
                // Real cache-size footprint indicator relative to a 12 MB visual reference band
                val cacheFraction = (compressedCacheBytes.toFloat() / (12f * 1024f * 1024f))
                    .coerceIn(if (compressedCacheBytes > 0L) 0.08f else 0f, 1f)
                ProportionalMeterBar(
                    fraction = if (skippedFilterListCount > 0) cacheFraction.coerceAtLeast(0.75f) else cacheFraction,
                    startColor = if (skippedFilterListCount > 0) WarningAmber else EmeraldPrimary,
                    endColor = trackerAccent,
                    height = 3.dp,
                    modifier = Modifier.padding(horizontal = 10.dp).padding(bottom = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun AnalyticsTotal(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.testTag(testTag)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EngineMetric(
    icon: ImageVector,
    tint: Color,
    text: String,
    textColor: Color,
    bold: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconsaxTwoToneIcon(
            imageVector = icon,
            contentDescription = null,
            iconSize = 15.dp,
            primaryColor = tint,
            secondaryColor = tint.copy(alpha = 0.5f),
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun CategoryPill(
    label: String,
    count: Long,
    share: Float,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = if (isDark) 0.13f else 0.10f),
        border = BorderStroke(0.8.dp, color.copy(alpha = if (count > 0L) 0.36f else 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(top = 7.dp, bottom = 5.dp, start = 4.dp, end = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 14.dp,
                primaryColor = color,
                secondaryColor = color.copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = formatStatNumber(count),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            ProportionalMeterBar(
                fraction = share,
                startColor = color.copy(alpha = 0.72f),
                endColor = color,
                height = 3.dp,
                modifier = Modifier.padding(horizontal = 3.dp)
            )
        }
    }
}

private fun formatStatNumber(num: Long): String {
    return when {
        num >= 1_000_000L -> String.format(Locale.US, "%.1fM", num / 1_000_000.0)
        num >= 1_000L -> String.format(Locale.US, "%.1fK", num / 1_000.0)
        else -> num.toString()
    }
}

private fun formatBytesCompact(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }
}
