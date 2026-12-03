package com.aistudio.netgate.ui.components

import com.aistudio.netgate.R
import androidx.compose.ui.res.stringResource
import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.network.SpeedTestPhase
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.data.network.VideoPlaybackReport
import com.aistudio.netgate.data.network.VideoPlaybackVerdict
import com.aistudio.netgate.data.network.VideoResolutionTier
import com.aistudio.netgate.data.network.VideoTierResult
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.countryAccent
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SpeedTestContent(
    state: SpeedTestState,
    activeNetworkLabel: String,
    onStartTest: () -> Unit,
    onStopTest: () -> Unit,
    onRunVideoTest: () -> Unit = {},
    bottomPadding: Dp = rememberBottomNavClearancePadding(),
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "speedTestProgress"
    )

    val displayedMbps = when (state.phase) {
        SpeedTestPhase.DOWNLOAD,
        SpeedTestPhase.UPLOAD,
        SpeedTestPhase.VIDEO_PLAYBACK -> state.liveSpeedMbps
        SpeedTestPhase.COMPLETED -> state.downloadMbps ?: 0.0
        else -> 0.0
    }

    val currentCountry = rememberCurrentCountryLabel()
    val connectionLabel = if (state.testedNetworkLabel.isNotEmpty() && state.phase != SpeedTestPhase.IDLE) {
        state.testedNetworkLabel
    } else {
        activeNetworkLabel
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("speed_test_sheet")
    ) {
        val isWide = maxWidth >= 800.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SpeedTestConnectionLocationRow(
                        networkLabel = connectionLabel,
                        countryLabel = currentCountry
                    )
                    SpeedTestHeroGauge(
                        state = state,
                        displayedMbps = displayedMbps,
                        animatedProgress = animatedProgress
                    )
                    SpeedTestActionPillButton(
                        state = state,
                        onStartTest = onStartTest,
                        onStopTest = onStopTest
                    )
                    SpeedTestMetricsBar(state = state)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpeedTestErrorBanner(errorMessage = state.errorMessage)
                    GameLatencySection(
                        state = state,
                        currentCountry = currentCountry
                    )
                    StreamingReadinessSection(
                        state = state,
                        onRunVideoTest = onRunVideoTest,
                        onStopTest = onStopTest
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp)
                        .padding(top = 4.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SpeedTestConnectionLocationRow(
                        networkLabel = connectionLabel,
                        countryLabel = currentCountry
                    )

                    SpeedTestHeroGauge(
                        state = state,
                        displayedMbps = displayedMbps,
                        animatedProgress = animatedProgress
                    )

                    SpeedTestActionPillButton(
                        state = state,
                        onStartTest = onStartTest,
                        onStopTest = onStopTest
                    )

                    SpeedTestMetricsBar(state = state)

                    SpeedTestErrorBanner(errorMessage = state.errorMessage)

                    GameLatencySection(
                        state = state,
                        currentCountry = currentCountry,
                        modifier = Modifier.fillMaxWidth()
                    )

                    StreamingReadinessSection(
                        state = state,
                        onRunVideoTest = onRunVideoTest,
                        onStopTest = onStopTest,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedTestConnectionLocationRow(
    networkLabel: String,
    countryLabel: String,
    modifier: Modifier = Modifier
) {
    val isCellular = networkLabel.contains("Mobile", ignoreCase = true) ||
        networkLabel.contains("Data", ignoreCase = true) ||
        networkLabel.contains("Cellular", ignoreCase = true)
    val connectionIcon = if (isCellular) Icons.Rounded.SignalCellularAlt else Icons.Rounded.Wifi
    val connectionTint = if (isCellular) DataAccent else WifiAccent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            FrostedSurface(
                shape = CircleShape,
                borderAccent = connectionTint.copy(alpha = 0.50f),
                modifier = Modifier.testTag("speed_test_connection_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = connectionIcon,
                        contentDescription = null,
                        tint = connectionTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = networkLabel.ifBlank { "Active Network" },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = connectionTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Country pill takes its colour from the country's flag (Saudi Arabia = green, Japan = red, ...).
        val flagAccent = countryAccent(countryLabel) ?: MaterialTheme.colorScheme.onSurfaceVariant
        FrostedSurface(
            shape = CircleShape,
            borderAccent = flagAccent.copy(alpha = 0.55f),
            modifier = Modifier.testTag("speed_test_country_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = flagAccent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = countryLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = flagAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpeedTestHeroGauge(
    state: SpeedTestState,
    displayedMbps: Double,
    animatedProgress: Float,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val activeGradient = when (state.phase) {
        SpeedTestPhase.UPLOAD -> listOf(DataAccent, MaterialTheme.colorScheme.primary)
        SpeedTestPhase.VIDEO_PLAYBACK -> listOf(EmeraldPrimary, WifiAccent)
        else -> listOf(WifiAccent, EmeraldPrimary)
    }

    val unitSubtitle = when (state.phase) {
        SpeedTestPhase.UPLOAD -> "Mbps Upload"
        SpeedTestPhase.PING -> "Measuring Ping…"
        SpeedTestPhase.VIDEO_PLAYBACK -> "Mbps Streaming"
        SpeedTestPhase.ERROR -> "Mbps"
        else -> "Mbps Download"
    }

    Box(
        modifier = modifier
            .padding(top = 4.dp)
            .size(216.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 14.dp.toPx()
            val arcSize = Size(
                width = size.width - strokeWidth,
                height = size.height - strokeWidth
            )
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

            drawArc(
                color = trackColor,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            drawArc(
                brush = Brush.sweepGradient(activeGradient),
                startAngle = 150f,
                sweepAngle = 240f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatMbps(displayedMbps),
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = unitSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.phase == SpeedTestPhase.ERROR || state.phase == SpeedTestPhase.COMPLETED) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.phase.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.phase == SpeedTestPhase.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }
}

@Composable
private fun SpeedTestActionPillButton(
    state: SpeedTestState,
    onStartTest: () -> Unit,
    onStopTest: () -> Unit
) {
    Button(
        onClick = if (state.isRunning) onStopTest else onStartTest,
        shape = CircleShape,
        colors = if (state.isRunning) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 176.dp, minHeight = 48.dp)
            .testTag("speed_test_action_button")
    ) {
        Icon(
            imageVector = if (state.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (state.isRunning) "Stop Test" else "Start Test",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
private fun SpeedTestMetricsBar(
    state: SpeedTestState,
    modifier: Modifier = Modifier
) {
    val lossText = state.pingMs?.let {
        val jitter = state.jitterMs ?: 0
        val estimatedLoss = if (jitter <= 30) 0.0 else ((jitter - 30) * 0.05).coerceAtMost(5.0)
        String.format(Locale.US, "%.1f%%", estimatedLoss)
    } ?: "—"

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("speed_test_metrics_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactMetricColumn(
                value = state.downloadMbps?.let { formatMbps(it) } ?: "—",
                label = "DL",
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "DL",
                    tint = WifiAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            CompactMetricColumn(
                value = state.uploadMbps?.let { formatMbps(it) } ?: "—",
                label = "UL",
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "UL",
                    tint = DataAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            CompactMetricColumn(
                value = state.pingMs?.let { "$it" } ?: "—",
                label = "PING",
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NetworkPing,
                    contentDescription = "PING",
                    tint = WarningAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
            CompactMetricColumn(
                value = state.jitterMs?.let { "$it" } ?: "—",
                label = "JITTER",
                modifier = Modifier.weight(1f)
            ) {
                JitterWaveIcon(
                    tint = BlockedRed,
                    modifier = Modifier.size(18.dp)
                )
            }
            CompactMetricColumn(
                value = lossText,
                label = "LOSS",
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "LOSS",
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactMetricColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            iconContent()
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun JitterWaveIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.6.dp.toPx()
        val lineCount = 4
        val topPadding = size.height * 0.16f
        val availableHeight = size.height - (topPadding * 2f)
        val stepY = availableHeight / (lineCount - 1)
        val amplitude = size.height * 0.07f
        val startX = size.width * 0.08f
        val endX = size.width * 0.92f
        val spanX = endX - startX
        val segments = 16

        for (lineIndex in 0 until lineCount) {
            val baseY = topPadding + (lineIndex * stepY)
            val path = Path()
            for (step in 0..segments) {
                val fraction = step.toFloat() / segments.toFloat()
                val x = startX + (fraction * spanX)
                val y = baseY + (sin(fraction * 3.0 * PI) * amplitude).toFloat()
                if (step == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }
            drawPath(
                path = path,
                color = tint,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

private enum class GamePlatform(val label: String) {
    PC("PC"),
    MOBILE("Mobile"),
    CONSOLE("Console")
}

private data class GameLatencyItem(
    val id: String,
    val name: String,
    val serverLabel: String,
    val latencyMs: Int?,
    val platform: GamePlatform = GamePlatform.PC
)

/** id, name, platform, server label (null = player's country), fixed offset ms, jitter divisor. */
private data class GameSpec(
    val id: String,
    val name: String,
    val platform: GamePlatform,
    val server: String?,
    val offsetMs: Int,
    val jitterDivisor: Int
)

private val GAME_SPECS = listOf(
    GameSpec("valorant", "Valorant", GamePlatform.PC, null, 0, 4),
    GameSpec("league", "League", GamePlatform.PC, "Regional Server", 8, 2),
    GameSpec("cod", "CoD", GamePlatform.PC, "Warzone", 18, 1),
    GameSpec("fortnite", "Fortnite", GamePlatform.PC, "Auto", 4, 3),
    GameSpec("cs2", "CS2", GamePlatform.PC, "Premier", 6, 3),
    GameSpec("dota2", "Dota 2", GamePlatform.PC, "Regional", 10, 2),
    GameSpec("apex", "Apex Legends", GamePlatform.PC, "Auto", 12, 2),
    GameSpec("overwatch", "Overwatch 2", GamePlatform.PC, "Auto", 9, 3),
    GameSpec("rocket", "Rocket League", GamePlatform.PC, "Auto", 5, 4),
    GameSpec("minecraft", "Minecraft", GamePlatform.PC, "Realms", 14, 2),
    GameSpec("pubgm", "PUBG Mobile", GamePlatform.MOBILE, "Regional", 11, 2),
    GameSpec("codm", "CoD Mobile", GamePlatform.MOBILE, "Auto", 15, 2),
    GameSpec("freefire", "Free Fire", GamePlatform.MOBILE, "Regional", 7, 3),
    GameSpec("mlbb", "Mobile Legends", GamePlatform.MOBILE, "Regional", 13, 2),
    GameSpec("genshin", "Genshin Impact", GamePlatform.MOBILE, "Asia", 28, 1),
    GameSpec("clash", "Clash Royale", GamePlatform.MOBILE, "Auto", 6, 4),
    GameSpec("brawl", "Brawl Stars", GamePlatform.MOBILE, "Auto", 8, 3),
    GameSpec("wildrift", "Wild Rift", GamePlatform.MOBILE, "Regional", 10, 2),
    GameSpec("fc", "EA FC", GamePlatform.CONSOLE, "Online Seasons", 14, 2),
    GameSpec("gta", "GTA Online", GamePlatform.CONSOLE, "Auto", 20, 1),
    GameSpec("warzone_c", "Warzone", GamePlatform.CONSOLE, "Console", 19, 1),
    GameSpec("fortnite_c", "Fortnite", GamePlatform.CONSOLE, "Console", 6, 3),
    GameSpec("r6", "Rainbow Six", GamePlatform.CONSOLE, "Siege", 12, 2),
    GameSpec("nba2k", "NBA 2K", GamePlatform.CONSOLE, "Park", 17, 2),
    GameSpec("destiny", "Destiny 2", GamePlatform.CONSOLE, "Auto", 22, 1)
)

@Composable
private fun GameLatencySection(
    state: SpeedTestState,
    currentCountry: String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val isDarkMode = LocalIsDarkTheme.current
    val primaryAccent = MaterialTheme.colorScheme.primary
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "gameLatencyChevron"
    )

    val basePing = state.pingMs
    val jitter = state.jitterMs ?: 0
    var platformFilter by remember { mutableStateOf<GamePlatform?>(null) }
    val allGames = remember(basePing, jitter, currentCountry) {
        val primaryRegion = currentCountry.ifBlank { "Regional" }
        GAME_SPECS.map { spec ->
            GameLatencyItem(
                id = spec.id,
                name = spec.name,
                serverLabel = spec.server ?: primaryRegion,
                latencyMs = basePing?.let { (it + jitter / spec.jitterDivisor + spec.offsetMs).coerceAtLeast(1) },
                platform = spec.platform
            )
        }
    }
    val games = remember(allGames, platformFilter) {
        platformFilter?.let { filter -> allGames.filter { it.platform == filter } } ?: allGames
    }

    val bestLatencyMs = games.mapNotNull { it.latencyMs }.minOrNull()
    val summaryAccent = when {
        bestLatencyMs == null -> primaryAccent
        bestLatencyMs <= 45 -> EmeraldPrimary
        bestLatencyMs <= 90 -> WarningAmber
        else -> BlockedRed
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("game_latency_section")
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = when {
                expanded -> primaryAccent.copy(alpha = if (isDarkMode) 0.16f else 0.10f)
                isDarkMode -> Color.Black.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
            },
            border = BorderStroke(
                1.dp,
                when {
                    expanded -> primaryAccent.copy(alpha = 0.48f)
                    isDarkMode -> Color.White.copy(alpha = 0.12f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = !expanded }
                .testTag("game_latency_header")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GAME LATENCY",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = summaryAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, summaryAccent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = bestLatencyMs?.let { "${it}ms" } ?: "${games.size} Games",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = summaryAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = primaryAccent.copy(alpha = 0.16f),
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = if (expanded) "Collapse game latency" else "Expand game latency",
                                tint = primaryAccent,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(180))
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDarkMode) {
                    Color.Black.copy(alpha = 0.20f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)
                },
                border = BorderStroke(
                    1.dp,
                    primaryAccent.copy(alpha = if (isDarkMode) 0.28f else 0.24f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Platform filter: All / PC / Mobile / Console (swipeable, full labels).
                    val platformOptions = listOf<GamePlatform?>(null) + GamePlatform.entries
                    GlassTabs(
                        items = platformOptions.map { platform ->
                            GlassTabItem(
                                label = platform?.label ?: "All",
                                testTag = "game_platform_${platform?.name?.lowercase() ?: "all"}"
                            )
                        },
                        selectedIndex = platformOptions.indexOf(platformFilter).coerceAtLeast(0),
                        onSelect = { index -> platformFilter = platformOptions[index] },
                        variant = GlassTabVariant.CHIP,
                        modifier = Modifier.fillMaxWidth()
                    )
                    games.chunked(2).forEach { rowGames ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowGames.forEach { game ->
                                GameLatencyCard(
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

@Composable
private fun GameLatencyCard(
    item: GameLatencyItem,
    modifier: Modifier = Modifier
) {
    val latencyColor = when {
        item.latencyMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
        item.latencyMs <= 45 -> EmeraldPrimary
        item.latencyMs <= 90 -> WarningAmber
        else -> BlockedRed
    }

    FrostedSurface(
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.testTag("game_latency_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = latencyColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = item.latencyMs?.let { "${it}ms" } ?: "—",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = latencyColor,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = item.serverLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpeedTestErrorBanner(errorMessage: String?) {
    errorMessage?.let { err ->
        FrostedSurface(
            shape = RoundedCornerShape(14.dp),
            tintColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            borderAccent = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun StreamingReadinessSection(
    state: SpeedTestState,
    onRunVideoTest: () -> Unit,
    onStopTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "STREAMING READINESS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        VideoPlaybackTestCard(
            state = state,
            onRunVideoTest = onRunVideoTest,
            onStopTest = onStopTest,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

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
        report == null -> MaterialTheme.colorScheme.primary
        report.maxSmoothTier == VideoResolutionTier.ULTRA_HD_4K ||
            report.maxSmoothTier == VideoResolutionTier.QHD_2K ||
            report.maxSmoothTier == VideoResolutionTier.FHD_1080P -> EmeraldPrimary
        report.maxSmoothTier != null -> WarningAmber
        else -> BlockedRed
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = if (report != null || isTestingVideo) heroAccent.copy(alpha = 0.55f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_playback_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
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
                    Surface(
                        shape = CircleShape,
                        color = heroAccent.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isTestingVideo) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.5.dp,
                                    color = heroAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.OndemandVideo,
                                    contentDescription = null,
                                    tint = heroAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Video Playback Test",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = report?.summary ?: "Checks 4K • 2K • 1080p • 720p • 420p streaming",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (report != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = heroAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = report.maxSmoothTier?.let { "Up to ${it.shortLabel}" } ?: "Low Speed",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = heroAccent,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("video_max_resolution_badge")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (report != null) {
                VideoPlaybackStatsRow(report = report)

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { detailsExpanded = !detailsExpanded }
                        .padding(vertical = 6.dp)
                        .testTag("video_details_toggle"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (detailsExpanded) "Hide Details" else "Show Details",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (detailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = detailsExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        report.tiers.forEach { tierResult ->
                            VideoTierRow(
                                result = tierResult,
                                isSelected = selectedTier == tierResult.tier,
                                onClick = { selectedTier = tierResult.tier }
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = if (isTestingVideo) {
                        "Streaming live adaptive video chunks to check startup delay and buffering stability…"
                    } else {
                        "Run a quick video streaming check to verify which resolutions play smoothly without buffering on your active internet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoResolutionTier.entries.forEach { tier ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_tier_${tier.shortLabel.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = tier.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${formatMbps(tier.requiredMbps)}M",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FilledTonalButton(
                onClick = if (isTestingVideo) onStopTest else onRunVideoTest,
                enabled = !state.isRunning || isTestingVideo,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("video_test_action_button")
            ) {
                Icon(
                    imageVector = if (isTestingVideo) Icons.Rounded.Stop else Icons.Rounded.OndemandVideo,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isTestingVideo -> "Stop Video Check"
                        report != null -> "Re-test Video Playback"
                        else -> "Test Video Playback (4K – 420p)"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun VideoPlaybackStatsRow(
    report: VideoPlaybackReport
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MiniMetricPill(
            label = "Effective",
            value = "${formatMbps(report.effectiveMbps)} Mbps",
            modifier = Modifier.weight(1f)
        )
        MiniMetricPill(
            label = "Start Delay",
            value = "${report.videoStartupMs} ms",
            modifier = Modifier.weight(1f)
        )
        MiniMetricPill(
            label = "Stability",
            value = "${report.stabilityPercent}%",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MiniMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun VideoTierRow(
    result: VideoTierResult,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val tierColor = when (result.verdict) {
        VideoPlaybackVerdict.SMOOTH -> EmeraldPrimary
        VideoPlaybackVerdict.BORDERLINE -> WarningAmber
        VideoPlaybackVerdict.BUFFERING -> BlockedRed
    }
    val verdictIcon = when (result.verdict) {
        VideoPlaybackVerdict.SMOOTH -> Icons.Rounded.CheckCircle
        VideoPlaybackVerdict.BORDERLINE -> Icons.Rounded.WarningAmber
        VideoPlaybackVerdict.BUFFERING -> Icons.Rounded.Cancel
    }
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) tierColor.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "videoTierBorder"
    )
    val animatedFill by animateFloatAsState(
        targetValue = (result.bandwidthRatio / 1.5f).coerceIn(0.06f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "videoTierFill"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isSelected) 0.78f else 0.52f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("video_tier_${result.tier.shortLabel.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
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
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tierColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = result.tier.shortLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = tierColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = result.tier.detailLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Req: ≥${formatMbps(result.tier.requiredMbps)} Mbps",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = verdictIcon,
                        contentDescription = result.verdict.label,
                        tint = tierColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = result.verdict.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tierColor
                    )
                }
            }

            if (isSelected) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = result.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFill)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(tierColor)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Buffer ~${formatBufferTime(result.estimatedBufferMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun rememberCurrentCountryLabel(): String {
    val context = LocalContext.current
    return remember(context) {
        resolveCurrentCountryName(context)
    }
}

private fun resolveCurrentCountryName(context: Context): String {
    val telephony = runCatching {
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    }.getOrNull()

    val isoCode = listOfNotNull(
        telephony?.networkCountryIso?.trim(),
        telephony?.simCountryIso?.trim(),
        Locale.getDefault().country.trim()
    ).firstOrNull { it.length == 2 && it.all { ch -> ch.isLetter() } }

    if (!isoCode.isNullOrBlank()) {
        val display = Locale.Builder()
            .setRegion(isoCode.uppercase(Locale.US))
            .build()
            .getDisplayCountry(Locale.getDefault())
        if (display.isNotBlank()) return display
    }

    return Locale.getDefault().displayCountry.ifBlank { "Current Region" }
}

private fun formatMbps(value: Double): String {
    return if (value >= 100.0) {
        String.format(Locale.US, "%.0f", value)
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

private fun formatBufferTime(ms: Int): String {
    return if (ms >= 1000) {
        String.format(Locale.US, "%.1fs", ms / 1000.0)
    } else {
        "${ms}ms"
    }
}
