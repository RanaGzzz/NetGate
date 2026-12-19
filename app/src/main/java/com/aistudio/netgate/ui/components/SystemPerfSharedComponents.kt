package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.system.BatteryMetrics
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.resolveWcagAccessibleContentColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SysPerfCardHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconSlot: (@Composable () -> Unit)? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    titleFontSize: TextUnit = 14.sp,
    titleMaxLines: Int = 1,
    titleSoftWrap: Boolean = true,
    titleOverflow: TextOverflow = TextOverflow.Ellipsis,
    titleAutoSize: TextAutoSize? = null,
    subtitleSoftWrap: Boolean = true,
    subtitleOverflow: TextOverflow = TextOverflow.Ellipsis,
    subtitleMaxLines: Int = 1,
    subtitleAutoSize: TextAutoSize? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (iconSlot != null) {
                iconSlot()
                Spacer(modifier = Modifier.width(8.dp))
            } else if (icon != null) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconsaxTwoToneIcon(
                            imageVector = icon,
                            contentDescription = null,
                            primaryColor = accent,
                            secondaryColor = accent.copy(alpha = 0.5f),
                            iconSize = 18.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = titleFontSize),
                    fontWeight = FontWeight.SemiBold,
                    color = if (icon != null) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = titleMaxLines,
                    softWrap = titleSoftWrap,
                    overflow = titleOverflow,
                    autoSize = titleAutoSize,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = subtitleMaxLines,
                        softWrap = subtitleSoftWrap,
                        overflow = subtitleOverflow,
                        autoSize = subtitleAutoSize
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
internal fun SysPerfInfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    leadingDotColor: Color? = null,
    showDivider: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                if (leadingDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(leadingDotColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
internal fun SysPerfStatusPill(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SysPerfNoteText(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.52f),
        border = BorderStroke(
            width = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

@Composable
internal fun BatteryRingGauge(
    battery: BatteryMetrics,
    modifier: Modifier = Modifier
) {
    val pct = (battery.levelPercent ?: 0).coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (pct / 100f) * 280f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "batteryGaugeSweep"
    )
    val ringColor = when {
        battery.isCharging == true -> EmeraldPrimary
        battery.levelPercent == null -> MaterialTheme.colorScheme.outline
        pct <= 20 -> BlockedRed
        pct <= 40 -> WarningAmber
        else -> EmeraldPrimary
    }
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
    val powerText = if (battery.currentMa != null && battery.voltageMv != null) {
        String.format(Locale.US, "%.0f mW", (battery.currentMa * battery.voltageMv) / 1000f)
    } else {
        null
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val strokeWidth = 10.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                drawArc(
                    color = trackColor,
                    startAngle = 130f,
                    sweepAngle = 280f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (battery.levelPercent != null) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(ringColor, ringColor.copy(alpha = 0.72f), ringColor)),
                        startAngle = 130f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = battery.levelPercent?.let { "$it%" } ?: "Unavailable",
                    style = if (battery.levelPercent != null) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "— °C",
                    style = MaterialTheme.typography.labelMedium,
                    color = ringColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = listOfNotNull(
                powerText,
                battery.chargingStatus
            ).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun BatteryAndMultiMetricHistoryCard(
    samples: List<SystemHistorySample>,
    onClearHistory: () -> Unit,
    onOpenSelfTest: (() -> Unit)? = null,
    title: String = "History (session)",
    testTagPrefix: String = "sysperf_history"
) {
    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = EmeraldPrimary.copy(alpha = 0.50f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SysPerfCardHeader(
                title = title,
                subtitle = if (samples.isEmpty()) "Waiting for telemetry samples" else "${samples.size} samples captured",
                trailing = {
                    if (samples.isNotEmpty()) {
                        val minPct = samples.mapNotNull { it.batteryPercent }.minOrNull()
                        val maxPct = samples.mapNotNull { it.batteryPercent }.maxOrNull()
                        if (minPct != null && maxPct != null) {
                            SysPerfStatusPill(
                                label = "$minPct%–$maxPct%",
                                accent = EmeraldPrimary
                            )
                        }
                    }
                }
            )

            if (samples.isEmpty()) {
                Text(
                    text = "No samples yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val last30 = samples.takeLast(30)
                PerfAreaChart(
                    series = listOf(
                        PerfSeries(
                            label = "",
                            color = EmeraldPrimary,
                            values = last30.map { it.batteryPercent?.toFloat() },
                            min = 0f,
                            max = 100f,
                            filled = true
                        )
                    ),
                    height = 96.dp,
                    showLegend = false
                )
                Text(
                    text = "Battery % over last ${last30.size} samples (green).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Multi-metric trend chart (Battery %, Temp °C, Memory MB)
                MultiMetricTrendChart(samples = last30)

                last30.takeLast(5).reversed().forEach { s ->
                    Text(
                        text = "${formatTime(s.timestampMs)} • batt ${s.batteryPercent ?: "?"}% • ${
                            s.batteryTempC?.let { String.format(Locale.US, "%.1f", it) } ?: "?"
                        }°C • mem ${formatBytes(s.processMemoryBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onClearHistory,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("${testTagPrefix}_clear_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Clear history",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onOpenSelfTest != null) {
                    DiagnosticsSelfTestActionButton(
                        onClick = onOpenSelfTest,
                        modifier = Modifier.weight(1f),
                        testTag = "${testTagPrefix}_self_test_button"
                    )
                }
            }
        }
    }
}

@Composable
internal fun MultiMetricTrendChart(
    samples: List<SystemHistorySample>,
    modifier: Modifier = Modifier
) {
    if (samples.size < 2) return
    val battColor = EmeraldPrimary
    val tempColor = WarningAmber
    val memColor = WifiAccent
    val temps = samples.map { it.cpuTempC ?: it.batteryTempC }
    val knownTemps = temps.filterNotNull()
    val mems = samples.map { it.processMemoryBytes.toFloat() }
    val minM = mems.minOrNull() ?: 0f
    val maxM = mems.maxOrNull() ?: 1f

    PerfAreaChart(
        modifier = modifier,
        height = 110.dp,
        series = listOf(
            PerfSeries(
                label = "Battery %",
                color = battColor,
                values = samples.map { it.batteryPercent?.toFloat() },
                min = 0f,
                max = 100f
            ),
            PerfSeries(
                label = "Temp °C",
                color = tempColor,
                values = temps,
                min = if (knownTemps.isNotEmpty()) (knownTemps.min() - 5f).coerceAtLeast(0f) else null,
                max = if (knownTemps.isNotEmpty()) (knownTemps.max() + 5f).coerceAtLeast(60f) else null
            ),
            PerfSeries(
                label = "Memory",
                color = memColor,
                values = mems,
                min = minM * 0.9f,
                max = (maxM * 1.1f).coerceAtLeast(minM + 1024f)
            )
        )
    )
}

@Composable
internal fun ChartLegendItem(
    label: String,
    color: Color,
    dotSize: Dp = 8.dp,
    gap: Dp = 5.dp,
    fontSize: TextUnit = 11.sp,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    autoSize: TextAutoSize? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(gap))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = fontSize),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = softWrap,
            overflow = overflow,
            autoSize = autoSize
        )
    }
}

@Composable
internal fun DiagnosticsSelfTestActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Diagnostics & Self-Test",
    testTag: String = "sysperf_diagnostics_self_test_button"
) {
    val contentColor = resolveWcagAccessibleContentColor(
        background = WarningAmber,
        preferred = MaterialTheme.colorScheme.onSurface
    )
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = WarningAmber,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun BatteryUsageSettingsButton(
    context: Context,
    modifier: Modifier = Modifier,
    label: String = "Open battery usage settings",
    testTag: String = "sysperf_battery_usage_button"
) {
    OutlinedButton(
        onClick = { openBatteryUsageSettings(context) },
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_charging),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun openBatteryUsageSettings(context: Context) {
    val intent = try {
        Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
    } catch (_: Exception) {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        } catch (_: Exception) {
        }
    }
}

internal fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "${h}h ${m}m" else if (m > 0) "${m}m ${sec}s" else "${sec}s"
}

internal fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

internal fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0) return "0 B/s"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytesPerSec >= mb -> String.format(Locale.US, "%.2f MB/s", bytesPerSec / mb)
        bytesPerSec >= kb -> String.format(Locale.US, "%.1f KB/s", bytesPerSec / kb)
        else -> "$bytesPerSec B/s"
    }
}

internal fun formatTime(ms: Long): String {
    val d = SimpleDateFormat("HH:mm:ss", Locale.US)
    return d.format(Date(ms))
}
