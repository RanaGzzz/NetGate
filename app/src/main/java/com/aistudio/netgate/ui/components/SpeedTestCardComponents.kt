package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.BufferbloatGrader
import com.aistudio.netgate.data.network.GameLatencyCatalog
import com.aistudio.netgate.data.network.GameLatencyItem
import com.aistudio.netgate.data.network.GameLatencyProber
import com.aistudio.netgate.data.network.GamePlatform
import com.aistudio.netgate.data.network.SpeedTestPhase
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.data.network.VideoPlaybackReport
import com.aistudio.netgate.data.network.VideoPlaybackVerdict
import com.aistudio.netgate.data.network.VideoResolutionTier
import com.aistudio.netgate.data.network.VideoTierResult
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.countryAccent
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Card 1: Hero Speedometer Gauge & Live Waveform Card enclosed in Cyber Slate frosted glass.
 */
@Composable
fun SpeedTestHeroCard(
    state: SpeedTestState,
    displayedMbps: Double,
    animatedProgress: Float,
    networkLabel: String,
    countryLabel: String,
    onStartTest: () -> Unit,
    onStopTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val defaultAccent = MaterialTheme.colorScheme.primary
    val hasError = state.phase == SpeedTestPhase.ERROR
    val accent = if (hasError) BlockedRed else defaultAccent
    val borderBrush = toolsBorderGradient(accent = accent, isActive = state.isRunning, hasError = hasError)

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val heroShape = RoundedCornerShape(18.dp)

    FrostedSurface(
        shape = heroShape,
        borderAccent = if (hasError) BlockedRed.copy(alpha = 0.72f) else accent.copy(alpha = 0.62f),
        borderBrushOverride = if (isAurora) null else borderBrush,
        glowAccent = if (state.isRunning) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = heroShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = accent
                    )
                } else {
                    Modifier
                }
            )
            .testTag("speed_test_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Network Pill, Cloudflare Edge Pill, Country Pill
            HeroTopMetadataRow(
                networkLabel = networkLabel,
                countryLabel = countryLabel
            )

            // 240° Glowing Speedometer Gauge
            SpeedometerGauge(
                state = state,
                displayedMbps = displayedMbps,
                animatedProgress = animatedProgress
            )

            // Smooth Live Throughput Waveform directly underneath the gauge
            LiveThroughputWaveform(
                state = state,
                displayedMbps = displayedMbps,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            )

            // Vivid Action Pill Button ("Start Test" / "Stop Test")
            SpeedTestActionPill(
                isRunning = state.isRunning,
                onStart = onStartTest,
                onStop = onStopTest
            )
        }
    }
}

@Composable
private fun HeroTopMetadataRow(
    networkLabel: String,
    countryLabel: String
) {
    val isCellular = networkLabel.contains("Mobile", ignoreCase = true) ||
        networkLabel.contains("Data", ignoreCase = true) ||
        networkLabel.contains("Cellular", ignoreCase = true)
    val connectionIcon = if (isCellular) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
    val connectionTint = if (isCellular) DataAccent else WifiAccent
    val flagAccent = countryAccent(countryLabel) ?: MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Network Type Pill
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
            border = BorderStroke(1.dp, connectionTint.copy(alpha = 0.45f)),
            modifier = Modifier.testTag("speed_test_connection_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = connectionIcon,
                    contentDescription = null,
                iconSize = 14.dp,
                    primaryColor = connectionTint, secondaryColor = connectionTint.copy(alpha = 0.5f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = networkLabel.ifBlank { "Active Net" },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = connectionTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Server Edge Pill
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cloud),
                    contentDescription = null,
                iconSize = 13.dp,
                    primaryColor = ToolsNeonCyan, secondaryColor = ToolsNeonCyan.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Cloudflare Edge",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Country Pill
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
            border = BorderStroke(1.dp, flagAccent.copy(alpha = 0.50f)),
            modifier = Modifier.testTag("speed_test_country_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_map),
                    contentDescription = null,
                iconSize = 13.dp,
                    primaryColor = flagAccent, secondaryColor = flagAccent.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = countryLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = flagAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpeedometerGauge(
    state: SpeedTestState,
    displayedMbps: Double,
    animatedProgress: Float
) {
    val reducedMotion = LocalReducedMotion.current
    val motionActive by rememberMotionActive(!reducedMotion)
    val isRunning = state.isRunning
    val needlePhase by if (!isRunning && !reducedMotion && motionActive) {
        val infinite = rememberInfiniteTransition(label = "speedNeedleIdle")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "speedNeedlePhase"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }
    val needleSway = if (!isRunning && !reducedMotion) {
        4f * kotlin.math.sin(needlePhase * 2f * Math.PI).toFloat()
    } else {
        0f
    }
    val needleColor = MaterialTheme.colorScheme.onSurface
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
    val themePrimary = MaterialTheme.colorScheme.primary
    val themeTertiary = MaterialTheme.colorScheme.tertiary
    val gaugeGradient = when (state.phase) {
        SpeedTestPhase.UPLOAD -> listOf(themeTertiary, themePrimary)
        SpeedTestPhase.VIDEO_PLAYBACK -> listOf(ToolsNeonEmerald, themePrimary)
        else -> listOf(themePrimary, ToolsNeonEmerald)
    }
    val unitSubtitle = when (state.phase) {
        SpeedTestPhase.UPLOAD -> "Mbps Upload"
        SpeedTestPhase.PING -> "Measuring Ping…"
        SpeedTestPhase.VIDEO_PLAYBACK -> "Mbps Streaming"
        SpeedTestPhase.ERROR -> "Mbps"
        else -> "Mbps Download"
    }

    Box(
        modifier = Modifier.size(194.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 13.dp.toPx()
            val arcSize = Size(
                width = size.width - strokeWidth,
                height = size.height - strokeWidth
            )
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

            // Background arc (240 degrees)
            drawArc(
                color = trackColor,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active gradient arc
            drawArc(
                brush = Brush.sweepGradient(gaugeGradient),
                startAngle = 150f,
                sweepAngle = (240f * animatedProgress).coerceAtLeast(1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Speedometer needle
            val needleAngleDeg = 150f + 240f * animatedProgress.coerceIn(0f, 1f) + needleSway
            val needleAngle = Math.toRadians(needleAngleDeg.toDouble())
            val center = Offset(size.width / 2f, size.height / 2f)
            val needleLen = (size.minDimension / 2f) - strokeWidth
            val tip = Offset(
                center.x + needleLen * kotlin.math.cos(needleAngle).toFloat(),
                center.y + needleLen * kotlin.math.sin(needleAngle).toFloat()
            )
            drawLine(
                color = needleColor,
                start = center,
                end = tip,
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = needleColor,
                radius = 4.dp.toPx(),
                center = center
            )
            drawCircle(
                color = gaugeGradient.last(),
                radius = 2.5.dp.toPx(),
                center = tip
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "240°",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.60f)
            )
            Text(
                text = formatMbps(displayedMbps),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = unitSubtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val readiness = remember(state.downloadMbps, state.pingMs, state.loadedPingMs, state.videoPlaybackReport) {
            BufferbloatGrader.readinessLabel(
                downloadMbps = state.downloadMbps,
                idlePingMs = state.pingMs,
                loadedPingMs = state.loadedPingMs,
                maxSmoothVideo = state.videoPlaybackReport?.maxSmoothTier
            )
        }
        if (state.phase == SpeedTestPhase.ERROR) {
            Text(
                text = state.phase.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = BlockedRed,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            )
        } else if (readiness != null) {
            Surface(
                shape = CircleShape,
                color = themePrimary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, themePrimary.copy(alpha = 0.48f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .semantics(mergeDescendants = true) {}
                    .testTag("speed_test_readiness_pill")
            ) {
                Text(
                    text = readiness,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = themePrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveThroughputWaveform(
    state: SpeedTestState,
    displayedMbps: Double,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = state.isRunning && !reducedMotion && motionActive
    val phase by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "heroWaveTransition")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "heroWavePhase"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val dlColor = MaterialTheme.colorScheme.primary
    val ulColor = MaterialTheme.colorScheme.tertiary
    val dlSamples = state.downloadSamples
    val ulSamples = state.uploadSamples

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val usable = (h - 8.dp.toPx()).coerceAtLeast(1f)
        val base = h * 0.68f
        val p = if (reducedMotion) 0f else phase

        if (dlSamples.size >= 2 || ulSamples.size >= 2) {
            val peak = maxOf(
                dlSamples.maxOrNull() ?: 0.0,
                ulSamples.maxOrNull() ?: 0.0,
                10.0
            ) * 1.12

            fun drawSampleCurve(samples: List<Double>, color: Color, fillAlpha: Float, strokeDp: Float) {
                if (samples.size < 2) return
                val linePath = Path()
                val fillPath = Path().apply { moveTo(0f, h) }
                samples.forEachIndexed { idx, value ->
                    val x = w * (idx.toFloat() / (samples.size - 1))
                    val y = (h - 4.dp.toPx()) - usable * (value / peak).toFloat().coerceIn(0f, 1f)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.lineTo(x, y)
                    } else {
                        val prevX = w * ((idx - 1).toFloat() / (samples.size - 1))
                        val prevY = (h - 4.dp.toPx()) - usable * (samples[idx - 1] / peak).toFloat().coerceIn(0f, 1f)
                        val midX = (prevX + x) / 2f
                        linePath.cubicTo(midX, prevY, midX, y, x, y)
                        fillPath.cubicTo(midX, prevY, midX, y, x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(color.copy(alpha = fillAlpha), color.copy(alpha = 0f)))
                )
                drawPath(
                    path = linePath,
                    color = color,
                    style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            drawSampleCurve(dlSamples, dlColor, fillAlpha = 0.24f, strokeDp = 2.2f)
            drawSampleCurve(ulSamples, ulColor, fillAlpha = 0.14f, strokeDp = 1.8f)
        } else {
            val steps = 48
            val ampFraction = if (state.isRunning) (displayedMbps / 150.0).coerceIn(0.24, 0.44).toFloat() else 0.18f
            val amp = usable * ampFraction

            fun drawIdleWave(color: Color, freq: Float, shift: Float, alpha: Float, strokeDp: Float) {
                val path = Path()
                val fill = Path().apply { moveTo(0f, h) }
                for (i in 0..steps) {
                    val x = w * i / steps
                    val norm = i / steps.toFloat()
                    val t = norm * freq * Math.PI.toFloat() + p * 2f * Math.PI.toFloat() + shift
                    val envelope = 0.45f + 0.55f * sin(norm * Math.PI).toFloat()
                    val y = base - amp * envelope * sin(t.toDouble()).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    fill.lineTo(x, y)
                }
                fill.lineTo(w, h)
                fill.close()
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)))
                )
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            drawIdleWave(dlColor, freq = 4.2f, shift = 0f, alpha = 0.20f, strokeDp = 2.0f)
            drawIdleWave(ulColor.copy(alpha = 0.85f), freq = 3.4f, shift = 1.4f, alpha = 0.10f, strokeDp = 1.5f)
        }
    }
}

@Composable
private fun SpeedTestActionPill(
    isRunning: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "heroButtonScale"
    )

    Button(
        onClick = if (isRunning) onStop else onStart,
        interactionSource = interactionSource,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isRunning) BlockedRed else ToolsNeonCyan,
            contentColor = if (isRunning) Color.White else ToolsDarkButtonText
        ),
        contentPadding = PaddingValues(horizontal = 30.dp, vertical = 0.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 160.dp, minHeight = 42.dp)
            .height(42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("speed_test_action_button")
    ) {
        Icon(
            imageVector = if (isRunning) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_stop) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_play),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isRunning) "Stop Test" else "Start Test",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
    }
}

/**
 * Card 2: 5-Metric Strip Card (DL, UL, PING, LOADED, LOSS) enclosed in Cyber Slate frosted glass.
 */
@Composable
fun SpeedTestMetricsBarCard(
    state: SpeedTestState,
    modifier: Modifier = Modifier
) {
    val lossText = state.packetLossPercent?.let {
        String.format(Locale.US, "%.1f%%", it)
    } ?: "—"

    val themePrimary = MaterialTheme.colorScheme.primary
    val themeTertiary = MaterialTheme.colorScheme.tertiary
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = themePrimary.copy(alpha = 0.50f),
        borderBrushOverride = toolsBorderGradient(accent = themePrimary, isActive = false, hasError = false),
        modifier = modifier
            .fillMaxWidth()
            .testTag("speed_test_metrics_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricPillColumn(
                label = "DL",
                value = state.downloadMbps?.let { formatMbps(it) } ?: "—",
                color = themePrimary,
                modifier = Modifier.weight(1f)
            )
            MetricPillColumn(
                label = "UL",
                value = state.uploadMbps?.let { formatMbps(it) } ?: "—",
                color = themeTertiary,
                modifier = Modifier.weight(1f)
            )
            MetricPillColumn(
                label = "PING",
                value = state.pingMs?.let { "${it}ms" } ?: "—",
                color = WarningAmber,
                modifier = Modifier.weight(1f)
            )
            MetricPillColumn(
                label = "LOADED",
                value = state.loadedPingMs?.let { "${it}ms" } ?: "—",
                color = BlockedRed,
                modifier = Modifier.weight(1f)
            )
            MetricPillColumn(
                label = "LOSS",
                value = lossText,
                color = ToolsNeonEmerald,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricPillColumn(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Card 3: Game Latency Section Card with Live Probe Engine and Custom 25 Game Logos.
 */
@Composable
fun GameLatencySectionCard(
    state: SpeedTestState,
    currentCountry: String,
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val scope = rememberCoroutineScope()
    val isProbing by GameLatencyProber.isProbingFlow.collectAsStateWithLifecycle()
    val liveLatencies by GameLatencyProber.liveGameLatencies.collectAsStateWithLifecycle()

    // Trigger auto-probe when expanded or when speed test completes
    LaunchedEffect(expanded, state.phase) {
        if (expanded && liveLatencies.isEmpty() && !isProbing) {
            GameLatencyProber.probeAllGames(state.pingMs, state.jitterMs)
        }
        if (state.phase == SpeedTestPhase.COMPLETED && !isProbing) {
            GameLatencyProber.probeAllGames(state.pingMs, state.jitterMs)
        }
    }

    var platformFilter by remember { mutableStateOf<GamePlatform?>(null) }
    val primaryRegion = currentCountry.ifBlank { "Regional" }

    val allGames = remember(state.pingMs, state.jitterMs, liveLatencies) {
        GameLatencyCatalog.ALL_GAMES.map { spec ->
            val measured = liveLatencies[spec.id]
                ?: state.pingMs?.let { (it + (state.jitterMs ?: 0) / spec.jitterDivisor + spec.offsetMs).coerceAtLeast(4) }
            GameLatencyItem(
                id = spec.id,
                name = spec.name,
                serverLabel = spec.server ?: primaryRegion,
                latencyMs = measured,
                platform = spec.platform
            )
        }
    }

    val filteredGames = remember(allGames, platformFilter) {
        platformFilter?.let { filter -> allGames.filter { it.platform == filter } } ?: allGames
    }

    val bestLatency = filteredGames.mapNotNull { it.latencyMs }.minOrNull()
    val bestPillText = bestLatency?.let { "${it}ms best" } ?: "${allGames.size} Games"
    val bestPillColor = when {
        bestLatency == null -> ToolsNeonEmerald
        bestLatency <= 45 -> ToolsNeonEmerald
        bestLatency <= 90 -> WarningAmber
        else -> BlockedRed
    }

    val gameLatencyAnimationPolicy = LocalAnimationPolicy.current
    val gameLatencyIconProgress = rememberLifecycleMotionProgress(
        active = gameLatencyAnimationPolicy.infiniteAnimationsEnabled,
        durationMillis = if (isProbing) 900 else 2600,
        label = "game_latency_icon"
    ).value

    val borderBrush = toolsBorderGradient(accent = ToolsNeonEmerald, isActive = isProbing, hasError = false)

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = ToolsNeonEmerald.copy(alpha = 0.50f),
        borderBrushOverride = borderBrush,
        modifier = modifier
            .fillMaxWidth()
            .testTag("game_latency_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("game_latency_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_game),
                        contentDescription = null,
                iconSize = 19.dp,
                        primaryColor = ToolsNeonEmerald, secondaryColor = ToolsNeonEmerald.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(19.dp)
                            .drawWithContent {
                                val pulse = 0.5f + 0.5f * kotlin.math.sin(gameLatencyIconProgress * 2f * Math.PI).toFloat()
                                drawCircle(
                                    color = ToolsNeonEmerald.copy(alpha = (0.15f * pulse).coerceIn(0f, 1f)),
                                    radius = size.minDimension * 0.8f
                                )
                                drawContent()
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GAME LATENCY",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ToolsMockupStatusChip(
                        label = bestPillText,
                        accent = bestPillColor
                    )
                    IconsaxTwoToneIcon(
                        imageVector = if (expanded) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                        contentDescription = if (expanded) "Collapse" else "Expand",
                iconSize = 20.dp,
                        primaryColor = ToolsNeonEmerald, secondaryColor = ToolsNeonEmerald.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Controls row: Platform filter capsules + "Ping Games" button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ToolsCompactSegmentedCapsule(
                            options = listOf<GamePlatform?>(null) + GamePlatform.entries,
                            selected = platformFilter,
                            labelFor = { it?.label ?: "All" },
                            testTagFor = { "game_platform_${it?.name?.lowercase() ?: "all"}" },
                            accent = ToolsNeonEmerald,
                            onSelect = { platformFilter = it }
                        )

                        // "Ping Games" action button
                        Button(
                            onClick = {
                                scope.launch {
                                    GameLatencyProber.probeAllGames(state.pingMs, state.jitterMs)
                                }
                            },
                            enabled = !isProbing,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ToolsNeonEmerald,
                                contentColor = ToolsDarkButtonText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .testTag("ping_games_button")
                        ) {
                            if (isProbing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = ToolsDarkButtonText
                                )
                            } else {
                                Icon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isProbing) "Probing…" else "Ping Games",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    // 2-Column Game Cards Grid with Custom Logos
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        filteredGames.chunked(2).forEach { rowGames ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowGames.forEach { game ->
                                    GameLatencyBentoCard(
                                        item = game,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowGames.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameLatencyBentoCard(
    item: GameLatencyItem,
    modifier: Modifier = Modifier
) {
    val ms = item.latencyMs
    val latencyColor = when {
        ms == null -> MaterialTheme.colorScheme.onSurfaceVariant
        ms <= 45 -> ToolsNeonEmerald
        ms <= 90 -> WarningAmber
        else -> BlockedRed
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier.testTag("game_latency_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Game Emblem (top-left) + Latency HUD Pill (top-right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GameLogoBadge(gameId = item.id, size = 32.dp)

                Surface(
                    shape = CircleShape,
                    color = latencyColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, latencyColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        if (ms != null) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(latencyColor)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = ms?.let { "${it}ms" } ?: "—",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = latencyColor,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 2: Full uncropped Game Title + Region
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )
                Text(
                    text = item.serverLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Card 4: Video Playback Test Card enclosed in Cyber Slate frosted glass.
 */
@Composable
fun VideoPlaybackTestCard(
    state: SpeedTestState,
    onRunVideoTest: () -> Unit,
    onStopTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report = state.videoPlaybackReport
    val isTestingVideo = state.phase == SpeedTestPhase.VIDEO_PLAYBACK
    var selectedTier by remember(report) { mutableStateOf<VideoResolutionTier?>(report?.maxSmoothTier) }
    var detailsExpanded by remember(report) { mutableStateOf(true) }

    val heroAccent = when {
        report == null -> ToolsNeonCyan
        report.maxSmoothTier == VideoResolutionTier.ULTRA_HD_4K ||
            report.maxSmoothTier == VideoResolutionTier.QHD_2K ||
            report.maxSmoothTier == VideoResolutionTier.FHD_1080P -> ToolsNeonEmerald
        report.maxSmoothTier != null -> WarningAmber
        else -> BlockedRed
    }

    val borderBrush = toolsBorderGradient(accent = heroAccent, isActive = isTestingVideo, hasError = false)

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = if (isTestingVideo) ToolsNeonCyan else heroAccent.copy(alpha = 0.50f),
        borderBrushOverride = borderBrush,
        glowAccent = if (isTestingVideo) ToolsNeonCyan else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_playback_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = heroAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.40f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val animationPolicy = LocalAnimationPolicy.current
                            val progress = rememberLifecycleMotionProgress(
                                active = animationPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (isTestingVideo) 1000 else 3000,
                                label = "video_playback_icon"
                            ).value
                            val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension / 2f * 0.62f
                                if (isTestingVideo) {
                                    // buffering: rotating arc
                                    val sweep = 120f
                                    val start = (progress * 360f)
                                    drawArc(
                                        color = heroAccent.copy(alpha = 0.8f),
                                        startAngle = start,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                                    )
                                } else {
                                    // idle: subtle neutral pulse
                                    val pulse = 0.25f + 0.15f * kotlin.math.sin(progress * 2f * kotlin.math.PI).toFloat()
                                    drawCircle(
                                        color = neutralColor.copy(alpha = pulse.coerceIn(0f, 1f)),
                                        radius = radius * 0.5f,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_video),
                                contentDescription = null,
                iconSize = 19.dp,
                                primaryColor = heroAccent, secondaryColor = heroAccent.copy(alpha = 0.5f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Video Playback Test",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = report?.summary ?: "Checks 4K • 2K • 1080p • 720p • 420p streaming",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (report != null) {
                    ToolsMockupStatusChip(
                        label = report.maxSmoothTier?.let { "Up to ${it.shortLabel}" } ?: "Low Speed",
                        accent = heroAccent,
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("video_max_resolution_badge")
                    )
                }
            }

            // Testing Progress Simulation Bar
            if (isTestingVideo) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ToolsNeonCyan.copy(alpha = 0.08f))
                        .padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Streaming test packets across 5 bitrates…",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = ToolsNeonCyan
                        )
                        Text(
                            text = "Auditing",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = ToolsNeonCyan
                        )
                    }
                    if (LocalRawThemeStyle.current.isQuantumPrism) {
                        NetGateLinearProgressIndicator(
                            height = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = ToolsNeonCyan,
                            trackColor = ToolsNeonCyan.copy(alpha = 0.20f)
                        )
                    }
                }
            }

            // Quick Resolution Tiers Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                VideoResolutionTier.entries.forEach { tier ->
                    val tierResult = report?.tiers?.firstOrNull { it.tier == tier }
                    val isPass = tierResult?.verdict == VideoPlaybackVerdict.SMOOTH
                    val isBorderline = tierResult?.verdict == VideoPlaybackVerdict.BORDERLINE
                    val isBuffering = tierResult?.verdict == VideoPlaybackVerdict.BUFFERING

                    val tierCardBg = when {
                        isPass -> ToolsNeonEmerald.copy(alpha = 0.14f)
                        isBorderline -> WarningAmber.copy(alpha = 0.14f)
                        isBuffering -> BlockedRed.copy(alpha = 0.12f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                    }
                    val tierCardBorder = when {
                        isPass -> ToolsNeonEmerald.copy(alpha = 0.55f)
                        isBorderline -> WarningAmber.copy(alpha = 0.50f)
                        isBuffering -> BlockedRed.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
                    }
                    val tierTextColor = when {
                        isPass -> ToolsNeonEmerald
                        isBorderline -> WarningAmber
                        isBuffering -> BlockedRed
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tierCardBg,
                        border = BorderStroke(1.dp, tierCardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_tier_${tier.shortLabel.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            Text(
                                text = tier.shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                color = tierTextColor
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color.Black.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "${formatMbps(tier.requiredMbps)}M",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                            if (tierResult != null) {
                                IconsaxTwoToneIcon(
                                    imageVector = when {
                                        isPass -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
                                        isBorderline -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2)
                                        else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle)
                                    },
                                    contentDescription = null,
                iconSize = 13.dp,
                                    primaryColor = tierTextColor, secondaryColor = tierTextColor.copy(alpha = 0.5f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Telemetry Micro-Chips Strip (when report is present)
            if (report != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    VideoTelemetryMicroChip(
                        label = "Startup",
                        value = "${report.videoStartupMs}ms",
                        accent = ToolsNeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                    VideoTelemetryMicroChip(
                        label = "Stability",
                        value = "${report.stabilityPercent}%",
                        accent = if (report.stabilityPercent >= 80) ToolsNeonEmerald else WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                    VideoTelemetryMicroChip(
                        label = "Floor Rate",
                        value = "${formatMbps(report.sustainedFloorMbps)}M",
                        accent = heroAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Action Row: Toggle Details + Run Video Test button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { detailsExpanded = !detailsExpanded }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("video_details_toggle"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (detailsExpanded) "Hide Details" else "Show Details",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = ToolsNeonCyan
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    IconsaxTwoToneIcon(
                        imageVector = if (detailsExpanded) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                        contentDescription = null,
                iconSize = 16.dp,
                        primaryColor = ToolsNeonCyan, secondaryColor = ToolsNeonCyan.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                ToolsVibrantActionPill(
                    label = when {
                        isTestingVideo -> "Stop Video"
                        report != null -> "Re-test Video"
                        else -> "Test Video"
                    },
                    onClick = if (isTestingVideo) onStopTest else onRunVideoTest,
                    enabled = !state.isRunning || isTestingVideo,
                    accent = if (isTestingVideo) WarningAmber else ToolsNeonCyan,
                    modifier = Modifier.testTag("video_test_action_button")
                )
            }

            AnimatedVisibility(
                visible = detailsExpanded && report != null,
                enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    report?.tiers?.forEach { tierResult ->
                        VideoTierDetailRow(
                            result = tierResult,
                            isSelected = selectedTier == tierResult.tier,
                            onClick = { selectedTier = tierResult.tier }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTelemetryMicroChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun VideoTierDetailRow(
    result: VideoTierResult,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val tierColor = when (result.verdict) {
        VideoPlaybackVerdict.SMOOTH -> ToolsNeonEmerald
        VideoPlaybackVerdict.BORDERLINE -> WarningAmber
        VideoPlaybackVerdict.BUFFERING -> BlockedRed
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isSelected) 0.42f else 0.28f),
        border = BorderStroke(1.dp, if (isSelected) tierColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tierColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "${result.tier.shortLabel} • ${result.tier.detailLabel}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Req: ≥${formatMbps(result.tier.requiredMbps)} Mbps • ${result.note}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = tierColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, tierColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = result.verdict.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tierColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

internal fun formatMbps(value: Double): String {
    return if (value >= 100.0) {
        String.format(Locale.US, "%.0f", value)
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}
