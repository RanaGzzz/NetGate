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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.accentColor
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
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

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_protection_profile_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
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
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SmartProtectionProfile.entries.forEach { profile ->
                    val isSelected = profile == currentProfile
                    val chipAccent = profile.accentColor()

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) {
                            chipAccent.copy(alpha = 0.20f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) {
                                chipAccent.copy(alpha = 0.75f)
                            } else {
                                chipAccent.copy(alpha = 0.30f)
                            }
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectProfile(profile) }
                            .testTag("profile_chip_${profile.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
                                        primaryColor = chipAccent, secondaryColor = chipAccent.copy(alpha = 0.5f),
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
                color = accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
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
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                        contentDescription = null,
                iconSize = 16.dp,
                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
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
 * Live interception metrics. Rendered inside the Ad & Tracker Blocker card so the blocker and its
 * analytics are one surface, matching the combined dashboard layout.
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
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            )
            Spacer(modifier = Modifier.width(12.dp))
            AnalyticsTotal(
                label = "Total Blocked",
                value = formatStatNumber(analytics.totalBlockedRequests),
                color = BlockedRed,
                modifier = Modifier.weight(1f),
                testTag = "analytics_stat_total_blocked"
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 5 Category Breakdown Tiles (Ads, Trackers, Malware, Phishing, Telemetry)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            CategoryPill(
                label = "Ads",
                count = analytics.adsBlocked,
                color = BlockedRed,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Trackers",
                count = analytics.trackersBlocked,
                color = WifiAccent,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Malware",
                count = analytics.malwareBlocked,
                color = WarningAmber,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Phishing",
                count = analytics.phishingBlocked,
                color = Color(0xFFE91E63),
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                modifier = Modifier.weight(1f)
            )
            CategoryPill(
                label = "Telemetry",
                count = analytics.telemetryBlocked,
                color = DataAccent,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Engine performance: latency, compressed cache, deduplication and the memory budget note.
        // A FlowRow keeps the memory-budget sentence on its own line instead of squeezing every
        // metric into a single unbreakable row.
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ad_engine_performance_bar")
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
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
                // Tells the user why not every enabled list is filtering: the engine stopped
                // adding domains once the device memory budget was reached.
                if (skippedFilterListCount > 0) {
                    Text(
                        text = "Memory budget: $skippedFilterListCount list" +
                            (if (skippedFilterListCount == 1) "" else "s") + " skipped",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber,
                        modifier = Modifier.testTag("ad_memory_budget_warning")
                    )
                }
            }
        }
    }
}

@Composable
fun AdAnalyticsDashboardCard(
    analytics: AdAnalyticsSummary,
    modifier: Modifier = Modifier
) {
    // Blocked activity is about what was stopped, so the card carries the "blocked" red.
    val accent = BlockedRed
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
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.36f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_analytics_dashboard_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                            contentDescription = null,
                iconSize = 20.dp,
                            primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                            modifier = Modifier
                                .size(20.dp)
                                .drawWithContent {
                                    if (hasBlockedActivity) {
                                        // A request dot approaches from the right and is deflected away from the activity icon.
                                        val p = analyticsProgress
                                        if (p < 0.72f) {
                                            val approach = p / 0.72f
                                            drawCircle(
                                                color = WifiAccent.copy(alpha = 0.88f),
                                                radius = 1.7.dp.toPx(),
                                                center = Offset(size.width * (1.18f - 0.42f * approach), size.height * 0.5f)
                                            )
                                        } else {
                                            val d = (p - 0.72f) / 0.28f
                                            drawCircle(
                                                color = BlockedRed.copy(alpha = (1f - d).coerceIn(0f, 1f)),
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
                                            color = analyticsNeutral.copy(alpha = 0.50f),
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
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Blocked Activity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Top blocked domains & apps generating requests",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (analytics.topBlockedDomains.isEmpty() && analytics.topApps.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "No blocked requests recorded yet. Browse with the firewall active to fill this in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Top Blocked Domains (if any)
            if (analytics.topBlockedDomains.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Top Blocked Domains",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    analytics.topBlockedDomains.take(5).forEach { top ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = top.domain,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BlockedRed.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${top.hits} hits",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BlockedRed,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Top Apps Generating Requests (if any)
            if (analytics.topApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Top Apps Generating Requests",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    analytics.topApps.take(4).forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = app.appName.ifBlank { app.appPackage },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${app.totalRequests} req (${app.blockedRequests} blocked)",
                                style = MaterialTheme.typography.labelSmall,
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
            color = color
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
            primaryColor = tint, secondaryColor = tint.copy(alpha = 0.5f),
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
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 13.dp,
                primaryColor = color, secondaryColor = color.copy(alpha = 0.5f),
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formatStatNumber(count),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = color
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
