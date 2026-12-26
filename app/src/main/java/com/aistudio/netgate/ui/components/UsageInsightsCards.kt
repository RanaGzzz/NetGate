package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.DailyTrafficHistoryPoint
import com.aistudio.netgate.data.model.DataUsageSummary
import com.aistudio.netgate.data.model.HistoricalUsageTotals
import com.aistudio.netgate.data.model.UsageChartMode
import com.aistudio.netgate.data.model.UsageFilterCategory
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Merged v2 Usage Overview card combining time-range & Sync controls,
 * Sent vs. Received hero summary, and solid glowing stacked daily bars
 * while preserving NetGate's Liquid Glass styling, Iconsax icons, and animations.
 */
@Composable
fun TrafficInsightsCard(
    summary: DataUsageSummary,
    selectedRange: UsageTimeRange,
    isSyncing: Boolean,
    hasUsageAccess: Boolean,
    dailyHistory: List<DailyTrafficHistoryPoint>,
    historicalTotals: HistoricalUsageTotals,
    onSelectRange: (UsageTimeRange) -> Unit,
    onRefresh: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val reducedMotion = LocalReducedMotion.current || !animationPolicy.canAnimate
    val barSpec: AnimationSpec<Float> = if (reducedMotion) {
        snap()
    } else {
        spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.82f)
    }

    val totalBytes = summary.totalRxBytes + summary.totalTxBytes
    val hasData = totalBytes > 0L
    val rawRxFraction = if (hasData) {
        (summary.totalRxBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val rxFraction by animateFloatAsState(
        targetValue = rawRxFraction,
        animationSpec = barSpec,
        label = "traffic_insights_rx_fraction"
    )
    val rxPct = if (hasData) (rawRxFraction * 100f).roundToInt() else 0
    val txPct = if (hasData) (100 - rxPct).coerceAtLeast(0) else 0

    val dividerColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val pillTrackBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    val pillTrackBorder = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)

    FrostedSurface(
        shape = RoundedCornerShape(24.dp),
        borderAccent = if (isDark) WifiAccent.copy(alpha = 0.28f) else WifiAccent.copy(alpha = 0.34f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("traffic_insights_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: animated swap icon + title + clear history trash action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val headingProgress = rememberLifecycleMotionProgress(
                    active = animationPolicy.infiniteAnimationsEnabled,
                    durationMillis = 2200,
                    label = "traffic_insights_heading_icon"
                ).value

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WifiAccent.copy(alpha = if (isDark) 0.16f else 0.13f),
                        border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.34f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_swap_horizontal),
                                contentDescription = null,
                                iconSize = 18.dp,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = WifiAccent,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        val wave = kotlin.math.sin(headingProgress * 2f * Math.PI).toFloat()
                                        translationX = wave * 2.dp.toPx()
                                        alpha = 0.84f + 0.16f * wave
                                    }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Traffic Insights",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (dailyHistory.isNotEmpty()) {
                    IconButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_traffic_history_button")
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                            contentDescription = "Clear Room history",
                            iconSize = 20.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            // Inline controls: compact range toggle (Today/24h | 7D | 30D) + Sync pill button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = pillTrackBg,
                    border = BorderStroke(1.dp, pillTrackBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UsageTimeRange.entries.forEach { range ->
                            val isSelected = range == selectedRange
                            val shortLabel = when (range) {
                                UsageTimeRange.LAST_24H -> "24h"
                                UsageTimeRange.LAST_7D -> "7D"
                                UsageTimeRange.LAST_30D -> "30D"
                            }
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isSelected && isDark -> Color.White.copy(alpha = 0.15f)
                                    isSelected -> Color.White.copy(alpha = 0.92f)
                                    else -> Color.Transparent
                                },
                                border = if (isSelected) {
                                    BorderStroke(
                                        1.dp,
                                        if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f)
                                    )
                                } else null,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .semantics { selected = isSelected }
                                    .clip(CircleShape)
                                    .clickable(role = Role.RadioButton) { onSelectRange(range) }
                                    .testTag("usage_range_${range.name.lowercase()}")
                            ) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) {
                                        if (isDark) Color(0xFFF5F7FB) else MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = WifiAccent.copy(alpha = if (isDark) 0.14f else 0.12f),
                    border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.58f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(enabled = !isSyncing, role = Role.Button, onClick = onRefresh)
                        .testTag("sync_usage_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = WifiAccent
                            )
                        } else {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                contentDescription = if (hasUsageAccess) "Refresh usage stats" else "Check usage access",
                                iconSize = 15.dp,
                                primaryColor = WifiAccent,
                                secondaryColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = if (isSyncing) "Syncing" else "Sync",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Hero total + compact animated Rx / Tx micro-pills (sent_received_summary_card contract)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sent_received_summary_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatDataBytes(totalBytes),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        val subtitle = if (historicalTotals.daysTrackedCount > 0) {
                            "${selectedRange.label} • ${historicalTotals.daysTrackedCount} day${if (historicalTotals.daysTrackedCount == 1) "" else "s"} persisted"
                        } else {
                            "${selectedRange.label} • Wi-Fi + Mobile Data"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DirectionMicroPill(
                            bytes = summary.totalRxBytes,
                            accent = EmeraldPrimary,
                            isReceived = true,
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                            modifier = Modifier.testTag("total_received_tile")
                        )
                        DirectionMicroPill(
                            bytes = summary.totalTxBytes,
                            accent = WarningAmber,
                            isReceived = false,
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up),
                            modifier = Modifier.testTag("total_sent_tile")
                        )
                    }
                }

                // Glowing proportional Rx vs Tx horizontal capsule bar
                val glowRxAlpha = if (isDark) 0.34f else 0.22f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f))
                ) {
                    if (hasData) {
                        val safeRxWeight = rxFraction.coerceIn(0.04f, 0.96f)
                        val safeTxWeight = (1f - safeRxWeight).coerceAtLeast(0.04f)
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .weight(safeRxWeight)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                EmeraldPrimary,
                                                WifiAccent
                                            )
                                        )
                                    )
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .weight(safeTxWeight)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                WarningAmber.copy(alpha = 0.9f),
                                                WarningAmber
                                            )
                                        )
                                    )
                            )
                        }
                        // Subtle top specular glass glint
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = glowRxAlpha),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }

                // Rx / Tx & Wi-Fi / Mobile metadata strip
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "↓ Received $rxPct% (${formatDataBytes(summary.totalRxBytes)})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = EmeraldPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "↑ Sent $txPct% (${formatDataBytes(summary.totalTxBytes)})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = WarningAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        InlineLegendDot(
                            color = WifiAccent,
                            label = "Wi-Fi ${formatDataBytes(summary.totalWifiBytes)}",
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        InlineLegendDot(
                            color = DataAccent,
                            label = "Mobile ${formatDataBytes(summary.totalMobileBytes)}",
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = dividerColor)

            // Embedded Historical Daily Stacked Column Chart (solid glowing cyan/violet v2 bars)
            HistoricalDailyStackedSection(
                dailyHistory = dailyHistory,
                historicalTotals = historicalTotals,
                barSpec = barSpec,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("historical_traffic_chart_card")
            )
        }
    }
}

@Composable
private fun DirectionMicroPill(
    bytes: Long,
    accent: Color,
    isReceived: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val policy = LocalAnimationPolicy.current
    val progress = rememberLifecycleMotionProgress(
        active = policy.infiniteAnimationsEnabled,
        durationMillis = if (bytes > 0L) 1800 else 3400,
        label = "direction_pill_icon"
    ).value
    val hasDirectionData = bytes > 0L
    val wave = if (hasDirectionData) kotlin.math.sin(progress * 2f * Math.PI).toFloat() else 0f
    val shiftY = (if (isReceived) 1f else -1f) * wave * 1.8f

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = if (isReceived) "Received" else "Sent",
                iconSize = 13.dp,
                primaryColor = accent,
                secondaryColor = accent.copy(alpha = 0.55f),
                modifier = Modifier
                    .size(13.dp)
                    .graphicsLayer { translationY = shiftY }
                    .drawWithContent {
                        if (hasDirectionData) {
                            drawCircle(
                                color = accent.copy(alpha = 0.38f),
                                radius = 1.1.dp.toPx(),
                                center = Offset(size.width / 2f, size.height / 2f - shiftY)
                            )
                        }
                        drawContent()
                    }
            )
            Text(
                text = formatDataBytes(bytes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InlineLegendDot(
    color: Color,
    label: String,
    textColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier.size(7.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HistoricalDailyStackedSection(
    dailyHistory: List<DailyTrafficHistoryPoint>,
    historicalTotals: HistoricalUsageTotals,
    barSpec: AnimationSpec<Float>,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val textMeasurer = rememberTextMeasurer()
    val visiblePoints = remember(dailyHistory) {
        if (dailyHistory.size > 7) dailyHistory.takeLast(7) else dailyHistory
    }
    val historySignature = remember(visiblePoints) {
        visiblePoints.map { listOf(it.dateEpochDay, it.wifiBytes, it.mobileBytes, it.appsCount) }
    }
    var selectedDayIndex by remember(historySignature) {
        mutableIntStateOf(if (visiblePoints.isNotEmpty()) visiblePoints.lastIndex else -1)
    }
    val maxDayBytes = remember(visiblePoints) {
        (visiblePoints.maxOfOrNull { it.totalBytes } ?: 1L).coerceAtLeast(1L)
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (visiblePoints.isNotEmpty()) 1f else 0f,
        animationSpec = barSpec,
        label = "historical_bars_reveal"
    )

    val gridColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val axisLabelStyle = TextStyle(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium
    )
    val calloutFill = if (isDark) Color(0xFF151C24).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.94f)
    val calloutBorder = if (isDark) WifiAccent.copy(alpha = 0.55f) else WifiAccent.copy(alpha = 0.65f)
    val calloutTextStyle = TextStyle(
        color = if (isDark) Color.White else Color(0xFF0E1722),
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold
    )

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Sub-header with existing animated equalizer clock icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = WifiAccent.copy(alpha = 0.14f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val hasHistory = visiblePoints.isNotEmpty()
                        val policy = LocalAnimationPolicy.current
                        val progress = rememberLifecycleMotionProgress(
                            active = policy.infiniteAnimationsEnabled,
                            durationMillis = if (hasHistory) 2000 else 3400,
                            label = "traffic_insights_history_icon"
                        ).value
                        val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (hasHistory) {
                                val barCount = 4
                                val barW = size.width / (barCount * 2f + 1f)
                                val maxH = size.height * 0.52f
                                val baseY = size.height * 0.78f
                                for (i in 0 until barCount) {
                                    val h = maxH * ((i + 1).toFloat() / barCount) *
                                        (0.6f + 0.4f * kotlin.math.sin((progress + i * 0.2f) * 2f * kotlin.math.PI).toFloat())
                                    val x = (i + 1) * barW + i * barW
                                    drawRect(
                                        color = WifiAccent.copy(alpha = 0.42f),
                                        topLeft = Offset(x, baseY - h.coerceAtLeast(2.dp.toPx())),
                                        size = Size(barW, h.coerceAtLeast(2.dp.toPx()))
                                    )
                                }
                            } else {
                                val pulse = 0.25f + 0.15f * kotlin.math.sin(progress * 2f * Math.PI).toFloat()
                                drawCircle(
                                    color = neutralColor.copy(alpha = pulse.coerceIn(0f, 1f)),
                                    radius = size.minDimension * 0.30f,
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    style = Stroke(width = 1.4.dp.toPx())
                                )
                            }
                        }
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
                            contentDescription = null,
                            iconSize = 15.dp,
                            primaryColor = WifiAccent,
                            secondaryColor = WifiAccent.copy(alpha = 0.55f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = "Daily History",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (historicalTotals.daysTrackedCount > 0) {
                Text(
                    text = "${historicalTotals.daysTrackedCount}d • ${formatDataBytes(historicalTotals.grandTotalBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (visiblePoints.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No historical days saved yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap Sync after enabling Usage Access to archive daily Wi-Fi and Mobile totals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val safeSelectedIndex = selectedDayIndex.coerceIn(0, visiblePoints.lastIndex)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .testTag("historical_daily_canvas")
                    .pointerInput(visiblePoints.size) {
                        detectTapGestures { offset ->
                            val leftAxisWidth = 46.dp.toPx()
                            val usableW = (size.width - leftAxisWidth - 6.dp.toPx()).coerceAtLeast(1f)
                            val relX = ((offset.x - leftAxisWidth) / usableW).coerceIn(0f, 0.999f)
                            selectedDayIndex = (relX * visiblePoints.size).toInt().coerceIn(0, visiblePoints.lastIndex)
                        }
                    }
            ) {
                val leftAxisWidth = 46.dp.toPx()
                val topPad = 32.dp.toPx() // room for floating callout pill
                val bottomPad = 24.dp.toPx()
                val rightPad = 6.dp.toPx()

                val chartLeft = leftAxisWidth
                val chartRight = (size.width - rightPad).coerceAtLeast(chartLeft + 40f)
                val chartBottom = (size.height - bottomPad).coerceAtLeast(topPad + 30f)
                val chartHeight = chartBottom - topPad
                val chartWidth = chartRight - chartLeft

                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(0f to 0L, 0.5f to maxDayBytes / 2L, 1f to maxDayBytes).forEach { (frac, v) ->
                    val y = chartBottom - chartHeight * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(chartLeft, y),
                        end = Offset(chartRight, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (frac == 0f) null else dash
                    )
                    val lbl = if (frac == 0f) "0" else formatDataBytes(v)
                    val measured = textMeasurer.measure(lbl, axisLabelStyle)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            x = (chartLeft - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                            y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                        )
                    )
                }

                val slotW = chartWidth / visiblePoints.size.toFloat()
                val barW = (slotW * 0.50f).coerceIn(14.dp.toPx(), 28.dp.toPx())
                val segRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                val segGap = 1.5.dp.toPx()

                var calloutCenterX = chartLeft + chartWidth / 2f
                var calloutAnchorY = topPad

                visiblePoints.forEachIndexed { idx, point ->
                    val centerX = chartLeft + slotW * (idx + 0.5f)
                    val isSelected = idx == safeSelectedIndex
                    val barAlpha = if (isSelected) 1f else 0.78f

                    val totalFrac = (point.totalBytes.toFloat() / maxDayBytes.toFloat()).coerceIn(0f, 1f)
                    val animatedH = (chartHeight * totalFrac * revealProgress)
                        .let { if (point.totalBytes > 0L) it.coerceAtLeast(6.dp.toPx()) else 0f }

                    if (isSelected) {
                        val highlightW = (barW + 10.dp.toPx()).coerceAtMost(slotW - 2.dp.toPx())
                        val highlightTop = (chartBottom - animatedH - 6.dp.toPx()).coerceAtLeast(topPad - 4.dp.toPx())
                        drawRoundRect(
                            color = WifiAccent.copy(alpha = if (isDark) 0.12f else 0.09f),
                            topLeft = Offset(centerX - highlightW / 2f, highlightTop),
                            size = Size(highlightW, (chartBottom - highlightTop).coerceAtLeast(10.dp.toPx())),
                            cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                        )
                        drawRoundRect(
                            color = WifiAccent.copy(alpha = 0.55f),
                            topLeft = Offset(centerX - highlightW / 2f, highlightTop),
                            size = Size(highlightW, (chartBottom - highlightTop).coerceAtLeast(10.dp.toPx())),
                            cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        calloutCenterX = centerX
                        calloutAnchorY = highlightTop
                    }

                    if (animatedH > 0f) {
                        val mobileRatio = (point.mobileBytes.toFloat() / point.totalBytes.toFloat()).coerceIn(0f, 1f)
                        val rawMobileH = animatedH * mobileRatio
                        val rawWifiH = (animatedH - rawMobileH).coerceAtLeast(0f)
                        val hasBoth = rawWifiH > 2.dp.toPx() && rawMobileH > 2.dp.toPx()
                        val wifiH = if (hasBoth) (rawWifiH - segGap / 2f).coerceAtLeast(3.dp.toPx()) else rawWifiH
                        val mobileH = if (hasBoth) (rawMobileH - segGap / 2f).coerceAtLeast(3.dp.toPx()) else rawMobileH

                        // Subtle glow behind the solid bar (stronger on selected day)
                        drawRoundRect(
                            color = WifiAccent.copy(alpha = if (isSelected) 0.28f else 0.10f),
                            topLeft = Offset(centerX - barW / 2f - 2.dp.toPx(), chartBottom - animatedH - 1.dp.toPx()),
                            size = Size(barW + 4.dp.toPx(), animatedH + 2.dp.toPx()),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )

                        // Bottom solid glowing segment: Wi-Fi (cyan)
                        if (wifiH > 0f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF67E8F9).copy(alpha = barAlpha),
                                        WifiAccent.copy(alpha = barAlpha)
                                    ),
                                    startY = chartBottom - wifiH,
                                    endY = chartBottom
                                ),
                                topLeft = Offset(centerX - barW / 2f, chartBottom - wifiH),
                                size = Size(barW, wifiH),
                                cornerRadius = segRadius
                            )
                        }

                        // Top solid glowing segment: Mobile Data (violet)
                        if (mobileH > 0f) {
                            val mobileTop = chartBottom - animatedH
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFC4B5FD).copy(alpha = barAlpha),
                                        DataAccent.copy(alpha = barAlpha)
                                    ),
                                    startY = mobileTop,
                                    endY = mobileTop + mobileH
                                ),
                                topLeft = Offset(centerX - barW / 2f, mobileTop),
                                size = Size(barW, mobileH),
                                cornerRadius = segRadius
                            )
                        }
                    }

                    val dayLabel = formatEpochDayWeekday(point.dateEpochDay)
                    val dayMeasured = textMeasurer.measure(
                        dayLabel,
                        axisLabelStyle.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                if (isDark) Color.White else Color.Black
                            } else {
                                axisLabelStyle.color
                            }
                        )
                    )
                    drawText(
                        textLayoutResult = dayMeasured,
                        topLeft = Offset(
                            x = (centerX - dayMeasured.size.width / 2f)
                                .coerceIn(chartLeft, chartRight - dayMeasured.size.width),
                            y = chartBottom + 6.dp.toPx()
                        )
                    )
                }

                // Floating glass callout pill above the selected bar
                val sel = visiblePoints[safeSelectedIndex]
                val calloutText = "${formatEpochDayWeekday(sel.dateEpochDay)} • ${formatDataBytes(sel.totalBytes)}"
                val calloutMeasured = textMeasurer.measure(calloutText, calloutTextStyle)
                val pillPadH = 8.dp.toPx()
                val pillPadV = 4.dp.toPx()
                val pillW = calloutMeasured.size.width + pillPadH * 2f
                val pillH = calloutMeasured.size.height + pillPadV * 2f
                val pillLeft = (calloutCenterX - pillW / 2f).coerceIn(chartLeft, (chartRight - pillW).coerceAtLeast(chartLeft))
                val pillTop = (calloutAnchorY - pillH - 6.dp.toPx()).coerceAtLeast(2.dp.toPx())

                drawRoundRect(
                    color = calloutFill,
                    topLeft = Offset(pillLeft, pillTop),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                )
                drawRoundRect(
                    color = calloutBorder,
                    topLeft = Offset(pillLeft, pillTop),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
                val notchX = calloutCenterX.coerceIn(pillLeft + 8.dp.toPx(), pillLeft + pillW - 8.dp.toPx())
                val notchPath = Path().apply {
                    moveTo(notchX - 4.dp.toPx(), pillTop + pillH)
                    lineTo(notchX, pillTop + pillH + 4.dp.toPx())
                    lineTo(notchX + 4.dp.toPx(), pillTop + pillH)
                    close()
                }
                drawPath(notchPath, color = calloutFill)
                drawText(
                    textLayoutResult = calloutMeasured,
                    topLeft = Offset(pillLeft + pillPadH, pillTop + pillPadV)
                )
            }

            // Compact selected day details row (tap cycles through days)
            val selectedPoint = visiblePoints[safeSelectedIndex]
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f),
                border = BorderStroke(
                    1.dp,
                    if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { selectedDayIndex = (safeSelectedIndex + 1) % visiblePoints.size }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatEpochDayFull(selectedPoint.dateEpochDay)} • ${selectedPoint.appsCount} apps",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "↓ ${formatDataBytes(selectedPoint.rxBytes)} • ↑ ${formatDataBytes(selectedPoint.txBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Firewall Traffic breakdown card delegating to the v2 BlockedVsAllowedBarChart.
 */
@Composable
fun FirewallTrafficCard(
    summary: DataUsageSummary,
    chartMode: UsageChartMode,
    selectedCategory: UsageFilterCategory,
    periodLabel: String,
    onChartModeChange: (UsageChartMode) -> Unit,
    onSelectCategory: (UsageFilterCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    BlockedVsAllowedBarChart(
        summary = summary,
        chartMode = chartMode,
        selectedCategory = selectedCategory,
        periodLabel = periodLabel,
        onChartModeChange = onChartModeChange,
        onSelectCategory = onSelectCategory,
        modifier = modifier
    )
}

private fun formatEpochDayWeekday(epochDay: Long): String {
    val fmt = SimpleDateFormat("EEE", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(epochDay * 86_400_000L))
}

private fun formatEpochDayFull(epochDay: Long): String {
    val fmt = SimpleDateFormat("EEE, MMM d", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(epochDay * 86_400_000L))
}
