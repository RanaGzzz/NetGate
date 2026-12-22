package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.system.BatteryMetrics
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.system.ThermalMetrics
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private data class SessionTempStats(
    val minC: Float,
    val maxC: Float,
    val avgC: Float
)

private enum class ThermalIconMotion {
    CPU_CORES,
    GPU_PROCESS,
    SURFACE_WAVE,
    BATTERY_ENERGY
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun ThermalsTabContent(
    perfState: SystemPerformanceState,
    onClearHistory: () -> Unit,
    onOpenSelfTest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val thermal = perfState.thermal
    val battery = perfState.battery
    val hottestTemperatureC = listOfNotNull(
        thermal.cpuTemperatureCelsius,
        thermal.gpuTemperatureCelsius,
        thermal.skinTemperatureCelsius,
        battery.temperatureCelsius
    ).maxOrNull()
    val thermalAccent = when (thermal.status) {
        0 -> EmeraldPrimary
        1, 2 -> WarningAmber
        in 3..6 -> BlockedRed
        else -> MaterialTheme.colorScheme.outline
    }
    val headroomAccent = thermal.headroom?.let { perfLoadColor(it.coerceIn(0f, 1f)) } ?: thermalAccent

    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val motionActive by rememberMotionActive(
        !reducedMotion && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    )
    val animateMotion = motionActive && !reducedMotion &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    val infinite = rememberInfiniteTransition(label = "thermalsMotion")
    val wavePhase by if (animateMotion) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900),
                repeatMode = RepeatMode.Restart
            ),
            label = "thermalSparkWave"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val ledPulse by if (animateMotion) {
        infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250),
                repeatMode = RepeatMode.Reverse
            ),
            label = "thermalLedPulse"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val cpuStats = remember(perfState.history) { computeStats(perfState.history.mapNotNull { it.cpuTempC }) }
    val gpuStats = remember(perfState.history) { computeStats(perfState.history.mapNotNull { it.gpuTempC }) }
    val surfaceStats = remember(perfState.history) { computeStats(perfState.history.mapNotNull { it.skinTempC }) }
    val batteryStats = remember(perfState.history) { computeStats(perfState.history.mapNotNull { it.batteryTempC }) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_thermals_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Card 1: Device Thermal Monitor (Headroom Gauge, 4 Temp Bars, Live Wave Chart, Status Strip)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = thermalAccent.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_thermal_monitor_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "Device Thermal Monitor",
                    subtitle = "Hardware thermal zones & headroom",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sun),
                    iconSlot = {
                        ThermalMonitorAnimatedIconBadge(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sun),
                            accent = thermalAccent,
                            hottestTemperatureCelsius = hottestTemperatureC
                        )
                    },
                    accent = thermalAccent,
                    trailing = {
                        SysPerfStatusPill(
                            label = thermal.statusLabel,
                            accent = thermalAccent
                        )
                    }
                )

                ThermalZoneMeters(
                    thermal = thermal,
                    batteryTemperatureCelsius = battery.temperatureCelsius
                )

                ThermalHistoryMultiLineChart(
                    samples = perfState.history,
                    thermal = thermal
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PerfStatusChip(
                        title = "Thermal status",
                        value = thermal.statusLabel,
                        accent = thermalAccent,
                        modifier = Modifier.weight(1f)
                    )
                    PerfStatusChip(
                        title = "Thermal headroom",
                        value = thermal.headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "Unavailable",
                        accent = headroomAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Card 2: CPU, GPU, Battery & Zone Telemetry (Bento Breakdown + Other Zones)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = thermalAccent.copy(alpha = 0.48f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_thermal_zones_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "CPU, GPU, Battery & Zone Telemetry",
                    subtitle = "Session min / peak / avg, battery power & extra sensors",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram),
                    iconSlot = {
                        ThermalTelemetryAnimatedIconBadge(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram),
                            accent = thermalAccent,
                            cpuTemperatureCelsius = thermal.cpuTemperatureCelsius,
                            gpuTemperatureCelsius = thermal.gpuTemperatureCelsius,
                            batteryTemperatureCelsius = battery.temperatureCelsius,
                            zoneCount = thermal.otherZones.size
                        )
                    },
                    accent = thermalAccent
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val useTwoColumns = maxWidth >= 290.dp
                    if (useTwoColumns) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CpuThermalBentoTile(
                                    thermal = thermal,
                                    stats = cpuStats,
                                    ledPulse = ledPulse,
                                    wavePhase = wavePhase,
                                    animate = animateMotion,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                GpuThermalBentoTile(
                                    thermal = thermal,
                                    stats = gpuStats,
                                    ledPulse = ledPulse,
                                    wavePhase = wavePhase + 0.8f,
                                    animate = animateMotion,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SurfaceThermalBentoTile(
                                    thermal = thermal,
                                    stats = surfaceStats,
                                    ledPulse = ledPulse,
                                    wavePhase = wavePhase + 1.6f,
                                    animate = animateMotion,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                BatteryThermalBentoTile(
                                    battery = battery,
                                    stats = batteryStats,
                                    ledPulse = ledPulse,
                                    wavePhase = wavePhase + 2.4f,
                                    animate = animateMotion,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CpuThermalBentoTile(
                                thermal = thermal,
                                stats = cpuStats,
                                ledPulse = ledPulse,
                                wavePhase = wavePhase,
                                animate = animateMotion,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GpuThermalBentoTile(
                                thermal = thermal,
                                stats = gpuStats,
                                ledPulse = ledPulse,
                                wavePhase = wavePhase + 0.8f,
                                animate = animateMotion,
                                modifier = Modifier.fillMaxWidth()
                            )
                            SurfaceThermalBentoTile(
                                thermal = thermal,
                                stats = surfaceStats,
                                ledPulse = ledPulse,
                                wavePhase = wavePhase + 1.6f,
                                animate = animateMotion,
                                modifier = Modifier.fillMaxWidth()
                            )
                            BatteryThermalBentoTile(
                                battery = battery,
                                stats = batteryStats,
                                ledPulse = ledPulse,
                                wavePhase = wavePhase + 2.4f,
                                animate = animateMotion,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Additional device-reported thermal zones (PMIC, Modem, Charger IC, NPU, etc.)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sysperf_thermal_other_zones"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Other Thermal Zones",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SysPerfStatusPill(
                            label = if (thermal.otherZones.isEmpty()) "None exposed" else "${thermal.otherZones.size} zones",
                            accent = if (thermal.otherZones.isEmpty()) MaterialTheme.colorScheme.outline else WifiAccent
                        )
                    }
                    if (thermal.otherZones.isEmpty()) {
                        PerfStatusChip(
                            title = "Additional sensors",
                            value = "Unavailable on this Android build",
                            accent = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            thermal.otherZones.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    pair.forEach { zone ->
                                        PerfStatusChip(
                                            title = zone.category,
                                            value = String.format(Locale.US, "%.1f °C", zone.tempCelsius),
                                            accent = tempColor(zone.tempCelsius, defaultColor = WifiAccent),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 3: History Timeline
        BatteryAndMultiMetricHistoryCard(
            samples = perfState.history,
            onClearHistory = onClearHistory,
            onOpenSelfTest = null,
            title = "History Timeline",
            testTagPrefix = "sysperf_thermals_history"
        )
    }
}

@Composable
private fun ThermalMonitorAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    hottestTemperatureCelsius: Float?
) {
    val policy = LocalAnimationPolicy.current
    val hasReading = hottestTemperatureCelsius != null
    val level = hottestTemperatureCelsius?.let { ((it - 25f) / 65f).coerceIn(0.08f, 1f) }
    val moving = policy.infiniteAnimationsEnabled && hasReading
    val duration = if (level != null) {
        (2200f - 1100f * level).toInt().coerceAtLeast(900)
    } else {
        2200
    }
    val progress = rememberLifecycleMotionProgress(
        active = moving,
        durationMillis = duration,
        initialPhase = 0f,
        label = "thermal_monitor_level"
    ).value
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(
                modifier = Modifier
                    .size(18.dp)
                    .clipToBounds()
            ) {
                val railX = size.width - 1.4.dp.toPx()
                val topY = size.height * 0.14f
                val bottomY = size.height * 0.86f
                val meanY = if (hasReading) {
                    bottomY - (bottomY - topY) * (level ?: 0f)
                } else {
                    bottomY
                }
                drawLine(
                    color = accent.copy(alpha = 0.26f),
                    start = Offset(railX, topY),
                    end = Offset(railX, bottomY),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (hasReading) {
                    drawLine(
                        color = accent.copy(alpha = 0.55f),
                        start = Offset((railX - 2.2.dp.toPx()).coerceAtLeast(0f), meanY),
                        end = Offset(railX, meanY),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                val amplitude = (bottomY - topY) * 0.14f
                val markerY = if (moving) {
                    (meanY + amplitude * sin(progress * 2f * PI.toFloat()))
                        .coerceIn(topY, bottomY)
                } else {
                    meanY
                }
                drawCircle(
                    color = accent.copy(alpha = if (hasReading) 0.95f else 0.25f),
                    radius = 1.7.dp.toPx(),
                    center = Offset(railX, markerY)
                )
            }
        }
    }
}

@Composable
private fun ThermalTelemetryAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    cpuTemperatureCelsius: Float?,
    gpuTemperatureCelsius: Float?,
    batteryTemperatureCelsius: Float?,
    zoneCount: Int
) {
    val policy = LocalAnimationPolicy.current
    val cpuAvailable = cpuTemperatureCelsius != null
    val gpuAvailable = gpuTemperatureCelsius != null
    val batteryAvailable = batteryTemperatureCelsius != null
    val zoneAvailable = zoneCount > 0
    val anyAvailable = cpuAvailable || gpuAvailable || batteryAvailable || zoneAvailable
    val hottest = listOfNotNull(
        cpuTemperatureCelsius,
        gpuTemperatureCelsius,
        batteryTemperatureCelsius
    ).maxOrNull()
    val moving = policy.infiniteAnimationsEnabled && anyAvailable
    val duration = when {
        hottest == null -> 2000
        hottest >= 65f -> 1100
        hottest >= 45f -> 1600
        else -> 2100
    }
    val progress = rememberLifecycleMotionProgress(
        active = moving,
        durationMillis = duration,
        initialPhase = 0f,
        label = "thermal_telemetry_sensors"
    ).value
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(
                modifier = Modifier
                    .size(18.dp)
                    .clipToBounds()
            ) {
                val left = 1.4.dp.toPx()
                val right = size.width - 1.4.dp.toPx()
                val top = 1.4.dp.toPx()
                val bottom = size.height - 1.4.dp.toPx()

                // CPU: left edge, vertical travel bottom to top.
                val cpuProgress = if (moving) progress else 0.5f
                val cpuY = if (cpuAvailable) bottom - (bottom - top) * cpuProgress else bottom
                drawCircle(
                    color = BlockedRed.copy(
                        alpha = when {
                            !cpuAvailable -> 0.20f
                            moving -> 0.95f
                            else -> 0.65f
                        }
                    ),
                    radius = 1.5.dp.toPx(),
                    center = Offset(left, cpuY)
                )

                // GPU: top edge, horizontal travel right to left.
                val gpuProgress = if (moving) (progress + 0.33f) % 1f else 0.5f
                val gpuX = if (gpuAvailable) right - (right - left) * gpuProgress else right
                drawCircle(
                    color = WarningAmber.copy(
                        alpha = when {
                            !gpuAvailable -> 0.20f
                            moving -> 0.95f
                            else -> 0.65f
                        }
                    ),
                    radius = 1.5.dp.toPx(),
                    center = Offset(gpuX, top)
                )

                // Battery: bottom edge, horizontal rounded bar left to right.
                val batteryProgress = if (moving) (progress + 0.66f) % 1f else 0.5f
                val barWidth = 2.8.dp.toPx()
                val barHeight = 1.6.dp.toPx()
                val maxBarX = (right - left - barWidth).coerceAtLeast(0f)
                val barX = if (batteryAvailable) left + maxBarX * batteryProgress else left
                drawRoundRect(
                    color = EmeraldPrimary.copy(
                        alpha = when {
                            !batteryAvailable -> 0.20f
                            moving -> 0.95f
                            else -> 0.65f
                        }
                    ),
                    topLeft = Offset(barX, (bottom - barHeight / 2f).coerceAtLeast(0f)),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
                )

                // Zone: right edge, hollow ring travelling top to bottom.
                val zoneProgress = if (moving) (progress + 0.15f) % 1f else 0.5f
                val zoneY = if (zoneAvailable) top + (bottom - top) * zoneProgress else top
                drawCircle(
                    color = WifiAccent.copy(
                        alpha = when {
                            !zoneAvailable -> 0.22f
                            moving -> 0.95f
                            else -> 0.65f
                        }
                    ),
                    radius = 1.5.dp.toPx(),
                    center = Offset(right, zoneY),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun CpuThermalBentoTile(
    thermal: ThermalMetrics,
    stats: SessionTempStats?,
    ledPulse: Float,
    wavePhase: Float,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val temp = thermal.cpuTemperatureCelsius
    val rangeLine = stats?.let {
        String.format(Locale.US, "Min %.1f • Avg %.1f • Peak %.1f°C", it.minC, it.avgC, it.maxC)
    } ?: "Session range: awaiting samples"
    val extraLine = listOfNotNull(
        thermal.cpuZoneName?.let { "Zone: $it" },
        "Throttle: ${thermal.statusLabel}"
    ).joinToString(" • ")

    ThermalSensorBentoTile(
        title = "CPU Temp",
        valueText = temp?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable",
        primaryDetail = rangeLine,
        secondaryDetail = extraLine,
        tempCelsius = temp,
        accent = BlockedRed,
        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram),
        iconMotion = ThermalIconMotion.CPU_CORES,
        ledPulse = ledPulse,
        wavePhase = wavePhase,
        animate = animate,
        testTag = "sysperf_thermal_cpu_tile",
        modifier = modifier
    )
}

@Composable
private fun GpuThermalBentoTile(
    thermal: ThermalMetrics,
    stats: SessionTempStats?,
    ledPulse: Float,
    wavePhase: Float,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val temp = thermal.gpuTemperatureCelsius
    val rangeLine = stats?.let {
        String.format(Locale.US, "Min %.1f • Avg %.1f • Peak %.1f°C", it.minC, it.avgC, it.maxC)
    } ?: "Session range: awaiting samples"
    val extraLine = thermal.gpuZoneName?.let { "Zone: $it" } ?: "GPU sensor: device-reported"

    ThermalSensorBentoTile(
        title = "GPU Temp",
        valueText = temp?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable",
        primaryDetail = rangeLine,
        secondaryDetail = extraLine,
        tempCelsius = temp,
        accent = WarningAmber,
        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
        iconMotion = ThermalIconMotion.GPU_PROCESS,
        ledPulse = ledPulse,
        wavePhase = wavePhase,
        animate = animate,
        testTag = "sysperf_thermal_gpu_tile",
        modifier = modifier
    )
}

@Composable
private fun SurfaceThermalBentoTile(
    thermal: ThermalMetrics,
    stats: SessionTempStats?,
    ledPulse: Float,
    wavePhase: Float,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val temp = thermal.skinTemperatureCelsius
    val rangeLine = stats?.let {
        String.format(Locale.US, "Min %.1f • Avg %.1f • Peak %.1f°C", it.minC, it.avgC, it.maxC)
    } ?: "Session range: awaiting samples"
    val extraLine = thermal.skinZoneName?.let { "Zone: $it" } ?: "Surface sensor: device-reported"

    ThermalSensorBentoTile(
        title = "Surface Temp",
        valueText = temp?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable",
        primaryDetail = rangeLine,
        secondaryDetail = extraLine,
        tempCelsius = temp,
        accent = WifiAccent,
        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sun),
        iconMotion = ThermalIconMotion.SURFACE_WAVE,
        ledPulse = ledPulse,
        wavePhase = wavePhase,
        animate = animate,
        testTag = "sysperf_thermal_surface_tile",
        modifier = modifier
    )
}

@Composable
private fun BatteryThermalBentoTile(
    battery: BatteryMetrics,
    stats: SessionTempStats?,
    ledPulse: Float,
    wavePhase: Float,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val temp = battery.temperatureCelsius
    val healthAndCharge = listOfNotNull(
        battery.health?.let { "Health: $it" },
        battery.chargingStatus.takeIf { it != "Unavailable" },
        battery.chargingSource
    ).joinToString(" • ").ifEmpty {
        stats?.let { String.format(Locale.US, "Min %.1f • Peak %.1f°C", it.minC, it.maxC) }
            ?: "Health: Unavailable"
    }

    val powerMw = if (battery.currentMa != null && battery.voltageMv != null) {
        String.format(Locale.US, "%.0f mW", (battery.currentMa * battery.voltageMv) / 1000f)
    } else null
    val electrical = listOfNotNull(
        battery.voltageMv?.let { "${it}mV" },
        battery.currentMa?.let { "${it}mA" },
        powerMw
    ).joinToString(" • ")
    val secondary = when {
        electrical.isNotEmpty() && stats != null ->
            "$electrical • ${String.format(Locale.US, "Peak %.1f°C", stats.maxC)}"
        electrical.isNotEmpty() -> electrical
        stats != null -> String.format(Locale.US, "Min %.1f • Peak %.1f°C", stats.minC, stats.maxC)
        else -> "Power telemetry: awaiting battery update"
    }

    ThermalSensorBentoTile(
        title = "Battery Temp",
        valueText = temp?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable",
        primaryDetail = healthAndCharge,
        secondaryDetail = secondary,
        tempCelsius = temp,
        accent = EmeraldPrimary,
        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_charging),
        iconMotion = ThermalIconMotion.BATTERY_ENERGY,
        energyActive = battery.chargingStatus.contains("Charging", ignoreCase = true),
        ledPulse = ledPulse,
        wavePhase = wavePhase,
        animate = animate,
        testTag = "sysperf_thermal_battery_tile",
        modifier = modifier
    )
}

@Composable
private fun ThermalSensorBentoTile(
    title: String,
    valueText: String,
    primaryDetail: String,
    secondaryDetail: String,
    tempCelsius: Float?,
    accent: Color,
    icon: ImageVector,
    iconMotion: ThermalIconMotion,
    ledPulse: Float,
    wavePhase: Float,
    animate: Boolean,
    testTag: String,
    energyActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hasReading = tempCelsius != null
    val iconPolicy = LocalAnimationPolicy.current
    val tempNorm = ((tempCelsius ?: 45f) / 90f).coerceIn(0.3f, 1f)
    val iconDuration = when (iconMotion) {
        ThermalIconMotion.CPU_CORES -> if (hasReading) (1800f - 800f * tempNorm).toInt() else 3600
        ThermalIconMotion.GPU_PROCESS -> if (hasReading) (1700f - 700f * tempNorm).toInt() else 3600
        ThermalIconMotion.SURFACE_WAVE -> if (hasReading) 2200 else 3600
        ThermalIconMotion.BATTERY_ENERGY -> when {
            !hasReading -> 3600
            energyActive -> 1200
            else -> 2200
        }
    }.coerceAtLeast(700)
    val iconProgress = rememberLifecycleMotionProgress(
        active = iconPolicy.infiniteAnimationsEnabled,
        durationMillis = iconDuration,
        label = "thermal_tile_${iconMotion.name}"
    ).value
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (hasReading) 0.10f else 0.06f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (hasReading) 0.34f else 0.22f)),
        modifier = modifier
            .heightIn(min = 148.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (hasReading) accent.copy(alpha = ledPulse) else accent.copy(alpha = 0.45f))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(14.dp)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = icon,
                                contentDescription = null,
                iconSize = 14.dp,
                                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                                modifier = Modifier.size(14.dp)
                            )
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                            ) {
                                val activeAlpha = if (hasReading) 0.95f else 0.35f
                                when (iconMotion) {
                                    ThermalIconMotion.CPU_CORES -> {
                                        val activeIndex = if (hasReading) (iconProgress * 4f).toInt().coerceIn(0, 3) else -1
                                        for (i in 0..3) {
                                            val x = size.width * (0.16f + i * 0.225f)
                                            val y = size.height * 0.88f
                                            val isCurrent = i == activeIndex
                                            drawCircle(
                                                color = accent.copy(
                                                    alpha = when {
                                                        isCurrent -> activeAlpha
                                                        hasReading -> 0.32f
                                                        else -> 0.22f
                                                    }
                                                ),
                                                radius = (if (isCurrent) 1.6.dp else 1.0.dp).toPx(),
                                                center = Offset(x, y)
                                            )
                                        }
                                    }
                                    ThermalIconMotion.GPU_PROCESS -> {
                                        val dashLength = 5.dp.toPx()
                                        val travel = size.width + dashLength * 2f
                                        for (i in 0..1) {
                                            val p = (iconProgress + i * 0.5f) % 1f
                                            val start = Offset(
                                                -dashLength + p * travel,
                                                -dashLength + p * (size.height + dashLength)
                                            )
                                            drawLine(
                                                color = accent.copy(
                                                    alpha = if (hasReading) 0.95f - i * 0.3f else 0.32f
                                                ),
                                                start = start,
                                                end = Offset(start.x + dashLength, start.y + dashLength),
                                                strokeWidth = 1.7.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                        }
                                    }
                                    ThermalIconMotion.SURFACE_WAVE -> {
                                        fun waveX(t: Float): Float =
                                            size.width * (0.5f + 0.24f * sin(t * 2f * PI.toFloat()))
                                        fun wavePoint(t: Float): Offset =
                                            Offset(waveX(t), size.height * (0.95f - 0.85f * t))
                                        val trailT = (iconProgress - 0.16f + 1f) % 1f
                                        drawCircle(
                                            color = accent.copy(alpha = if (hasReading) 0.45f else 0.18f),
                                            radius = 1.2.dp.toPx(),
                                            center = wavePoint(trailT)
                                        )
                                        drawCircle(
                                            color = accent.copy(alpha = activeAlpha),
                                            radius = 1.7.dp.toPx(),
                                            center = wavePoint(iconProgress)
                                        )
                                    }
                                    ThermalIconMotion.BATTERY_ENERGY -> {
                                        val y = size.height * 0.86f
                                        val left = size.width * 0.14f
                                        val right = size.width * 0.86f
                                        drawLine(
                                            color = accent.copy(alpha = if (hasReading) 0.32f else 0.18f),
                                            start = Offset(left, y),
                                            end = Offset(right, y),
                                            strokeWidth = 1.0.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                        val dx = left + iconProgress * (right - left)
                                        if (energyActive) {
                                            val trailP = (iconProgress - 0.18f + 1f) % 1f
                                            drawCircle(
                                                color = accent.copy(alpha = 0.55f),
                                                radius = 1.2.dp.toPx(),
                                                center = Offset(left + trailP * (right - left), y)
                                            )
                                        }
                                        drawCircle(
                                            color = accent.copy(alpha = activeAlpha),
                                            radius = 1.7.dp.toPx(),
                                            center = Offset(dx, y)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ThermalIntensitySparkbar(
                        tempCelsius = tempCelsius,
                        accent = accent,
                        wavePhase = wavePhase,
                        animate = animate
                    )
                }

                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (hasReading) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = primaryDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = secondaryDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.copy(alpha = 0.90f),
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ThermalIntensitySparkbar(
    tempCelsius: Float?,
    accent: Color,
    wavePhase: Float,
    animate: Boolean
) {
    val active = tempCelsius != null
    val level = ((tempCelsius ?: 0f) / 90f).coerceIn(0.22f, 1f)
    val barColor = if (active) accent else accent.copy(alpha = 0.35f)

    Canvas(
        modifier = Modifier
            .width(18.dp)
            .height(12.dp)
    ) {
        val count = 5
        val gap = 1.4.dp.toPx()
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1.4.dp.toPx())
        for (i in 0 until count) {
            val profile = when (i) {
                0 -> 0.45f
                1 -> 0.72f
                2 -> 0.58f
                3 -> 0.90f
                else -> 0.68f
            }
            val heightFrac = when {
                !active -> 0.20f
                animate -> {
                    val osc = 0.18f * sin(wavePhase + i * 0.85f)
                    (profile * level + osc).coerceIn(0.22f, 1f)
                }
                else -> (profile * level).coerceIn(0.22f, 1f)
            }
            val bh = size.height * heightFrac
            drawRoundRect(
                color = barColor,
                topLeft = Offset(i * (barW + gap), size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun ThermalHistoryMultiLineChart(
    samples: List<SystemHistorySample>,
    thermal: ThermalMetrics
) {
    val last30 = samples.takeLast(30)
    val allTemps = last30.flatMap { listOfNotNull(it.cpuTempC, it.gpuTempC, it.skinTempC, it.batteryTempC) }

    if (last30.size < 2 || allTemps.isEmpty()) {
        SysPerfNoteText(
            "Collecting thermal sensor samples… Current: CPU Temp ${
                thermal.cpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"
            }, GPU Temp ${
                thermal.gpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"
            }, Surface Temp ${
                thermal.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"
            }."
        )
        return
    }

    val minT = (allTemps.min() - 4f).coerceAtLeast(15f)
    val maxT = (allTemps.max() + 4f).coerceAtLeast(minT + 10f)
    val cpuColor = BlockedRed
    val gpuColor = WarningAmber
    val surfaceColor = WifiAccent
    val battColor = EmeraldPrimary

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format(Locale.US, "%.0f°C – %.0f°C range", minT, maxT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Last ${last30.size} samples",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        PerfAreaChart(
            height = 116.dp,
            series = listOf(
                PerfSeries("CPU Temp", cpuColor, last30.map { it.cpuTempC }, minT, maxT, filled = true),
                PerfSeries("GPU Temp", gpuColor, last30.map { it.gpuTempC }, minT, maxT, filled = true),
                PerfSeries("Surface Temp", surfaceColor, last30.map { it.skinTempC }, minT, maxT, filled = true),
                PerfSeries("Battery Temp", battColor, last30.map { it.batteryTempC }, minT, maxT, filled = true)
            )
        )
    }
}

@Composable
private fun ThermalZoneMeters(
    thermal: ThermalMetrics,
    batteryTemperatureCelsius: Float?
) {
    val headroom = thermal.headroom?.coerceIn(0f, 1f)
    val ringAccent = if (headroom != null) perfLoadColor(headroom) else thermalAccentColor(thermal)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PerfRingGauge(
            fraction = headroom,
            accent = ringAccent,
            centerText = headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
            caption = "Headroom",
            size = 100.dp
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple("CPU Temp", thermal.cpuTemperatureCelsius, BlockedRed),
                Triple("GPU Temp", thermal.gpuTemperatureCelsius, WarningAmber),
                Triple("Surface Temp", thermal.skinTemperatureCelsius, WifiAccent),
                Triple("Battery Temp", batteryTemperatureCelsius, EmeraldPrimary)
            ).forEach { (label, temp, accent) ->
                PerfMeterBar(
                    label = label,
                    valueText = temp?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—",
                    fraction = temp?.let { (it / 95f).coerceIn(0.03f, 1f) },
                    accent = accent
                )
            }
        }
    }
}

private fun computeStats(values: List<Float>): SessionTempStats? {
    if (values.isEmpty()) return null
    val min = values.min()
    val max = values.max()
    val avg = (values.sumOf { it.toDouble() } / values.size).toFloat()
    return SessionTempStats(minC = min, maxC = max, avgC = avg)
}

private fun tempColor(tempC: Float, defaultColor: Color): Color = when {
    tempC >= 70f -> BlockedRed
    tempC >= 52f -> WarningAmber
    else -> defaultColor
}
