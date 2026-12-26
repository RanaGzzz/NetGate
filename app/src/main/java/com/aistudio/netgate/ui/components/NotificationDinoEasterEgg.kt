package com.aistudio.netgate.ui.components

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.EmeraldDeep
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import io.eyram.iconsax.R as IconsaxR
import java.util.Locale
import kotlin.random.Random

private const val DINO_PREFS_NAME = "netgate_dino_easter_egg"
private const val KEY_DINO_HIGH_SCORE = "high_score"

private enum class DinoGamePhase {
    READY,
    PLAYING,
    GAME_OVER
}

private enum class DinoObstacleKind {
    SPIKE_SINGLE,
    SPIKE_DOUBLE,
    TRACKER_DRONE
}

private data class DinoObstacle(
    val xNorm: Float, // 0f = left edge, 1f = right edge
    val kind: DinoObstacleKind,
    val passed: Boolean = false
)

// Crisp 12x12 pixel bitmap for the NetGate Shield Dino (frame A / B legs)
private val DinoRowsFrameA = listOf(
    "      ##### ",
    "     ## ####",
    "     #######",
    "     ####   ",
    "#    ###### ",
    "#   ####### ",
    "## #######  ",
    " #########  ",
    "  #######   ",
    "   ##  ##   ",
    "   #    #   ",
    "   ##   ##  "
)

private val DinoRowsFrameB = listOf(
    "      ##### ",
    "     ## ####",
    "     #######",
    "     ####   ",
    "#    ###### ",
    "#   ####### ",
    "## #######  ",
    " #########  ",
    "  #######   ",
    "   ##  ##   ",
    "    #  #    ",
    "    ## ##   "
)

/**
 * Compact pixel-art Shield Dino icon used as the hidden Easter egg launcher glyph.
 */
@Composable
internal fun ShieldDinoGlyph(
    dinoColor: Color,
    eyeColor: Color,
    shieldColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawPixelShieldDino(
            origin = Offset.Zero,
            pixelSize = size.minDimension / 12f,
            dinoColor = dinoColor,
            eyeColor = eyeColor,
            shieldColor = shieldColor,
            legFrameA = true
        )
    }
}

/**
 * Subtle, discreet 48dp touch-target Easter egg launcher tucked into the Notification Center corner.
 */
@Composable
internal fun NotificationDinoLauncherButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val dinoTint = if (isDark) EmeraldPrimary.copy(alpha = 0.78f) else EmeraldDeep.copy(alpha = 0.80f)
    val eyeTint = if (isDark) Color(0xFF0A1014) else Color.White

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Open hidden Shield Dino mini-game" }
            .testTag("dino_easter_egg_trigger")
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDark) {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
            } else {
                Color.White.copy(alpha = 0.84f)
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
            ),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                ShieldDinoGlyph(
                    dinoColor = dinoTint,
                    eyeColor = eyeTint,
                    shieldColor = if (isDark) WifiAccent else EmeraldPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Hidden Shield Dino mini-runner Easter egg dialog.
 * Runs a lightweight frame loop strictly while visible and playing.
 */
@Composable
internal fun ShieldDinoGameDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalNetGateHaptics.current
    val prefs = remember(context) {
        context.getSharedPreferences(DINO_PREFS_NAME, Context.MODE_PRIVATE)
    }

    var phase by remember { mutableStateOf(DinoGamePhase.READY) }
    var score by remember { mutableIntStateOf(0) }
    var highScore by remember { mutableIntStateOf(prefs.getInt(KEY_DINO_HIGH_SCORE, 0)) }
    var dinoY by remember { mutableFloatStateOf(0f) } // height above ground in normalized units
    var dinoVelY by remember { mutableFloatStateOf(0f) }
    var groundScroll by remember { mutableFloatStateOf(0f) }
    var legTimer by remember { mutableFloatStateOf(0f) }
    var spawnCooldown by remember { mutableFloatStateOf(0.85f) }
    val obstacles = remember { mutableStateListOf<DinoObstacle>() }
    var distanceAccum by remember { mutableFloatStateOf(0f) }
    var lastMilestone by remember { mutableIntStateOf(0) }

    val saveHighScoreIfNeeded: (Int) -> Unit = { current ->
        if (current > highScore) {
            highScore = current
            prefs.edit().putInt(KEY_DINO_HIGH_SCORE, current).apply()
        }
    }

    val startOrResetGame: () -> Unit = {
        phase = DinoGamePhase.PLAYING
        score = 0
        distanceAccum = 0f
        lastMilestone = 0
        dinoY = 0f
        dinoVelY = 0f
        legTimer = 0f
        spawnCooldown = 0.72f
        obstacles.clear()
        haptics.perform(NetGateHapticCue.CHIP_SELECT)
    }

    val performJumpOrAction: () -> Unit = {
        when (phase) {
            DinoGamePhase.READY -> {
                startOrResetGame()
                dinoVelY = 2.45f
            }
            DinoGamePhase.PLAYING -> {
                if (dinoY <= 0.02f) {
                    dinoVelY = 2.45f
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                }
            }
            DinoGamePhase.GAME_OVER -> {
                startOrResetGame()
            }
        }
    }

    // Main lightweight game loop (runs strictly when dialog is open AND actively playing)
    LaunchedEffect(phase, reducedMotion) {
        if (phase != DinoGamePhase.PLAYING) return@LaunchedEffect
        var lastNanos = 0L
        val gravity = 6.9f
        val dinoXLeft = 0.14f
        val dinoXRight = 0.255f

        while (phase == DinoGamePhase.PLAYING) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = frameNanos

                val speedFactor = if (reducedMotion) 0.58f else (0.76f + (score / 120f).coerceAtMost(0.55f))
                groundScroll = (groundScroll + speedFactor * dt * 2.2f) % 1f
                legTimer += dt * (if (reducedMotion) 5f else 10f)

                // Dino jump physics
                if (dinoY > 0f || dinoVelY > 0f) {
                    dinoY += dinoVelY * dt
                    dinoVelY -= gravity * dt
                    if (dinoY <= 0f) {
                        dinoY = 0f
                        dinoVelY = 0f
                    }
                }

                // Distance-based score
                distanceAccum += dt * (11f + (score / 30f).coerceAtMost(8f))
                val nextScore = distanceAccum.toInt()
                if (nextScore != score) {
                    score = nextScore
                    if (score > 0 && score / 25 > lastMilestone) {
                        lastMilestone = score / 25
                        haptics.perform(NetGateHapticCue.SUCCESS)
                    }
                }

                // Spawn obstacles
                spawnCooldown -= dt
                if (spawnCooldown <= 0f) {
                    val roll = Random.nextFloat()
                    val kind = when {
                        score >= 15 && roll > 0.76f -> DinoObstacleKind.TRACKER_DRONE
                        roll > 0.44f -> DinoObstacleKind.SPIKE_DOUBLE
                        else -> DinoObstacleKind.SPIKE_SINGLE
                    }
                    obstacles.add(DinoObstacle(xNorm = 1.06f, kind = kind))
                    val baseGap = (1.15f - (score / 220f).coerceAtMost(0.42f))
                    spawnCooldown = baseGap + Random.nextFloat() * 0.65f
                }

                // Advance obstacles and check collisions
                var collided = false
                for (i in obstacles.indices.reversed()) {
                    val obs = obstacles[i]
                    val nextX = obs.xNorm - speedFactor * dt * 0.92f
                    if (nextX < -0.14f) {
                        obstacles.removeAt(i)
                    } else {
                        val updated = obs.copy(xNorm = nextX)
                        obstacles[i] = updated

                        val obsWidth = when (updated.kind) {
                            DinoObstacleKind.SPIKE_SINGLE -> 0.042f
                            DinoObstacleKind.SPIKE_DOUBLE -> 0.072f
                            DinoObstacleKind.TRACKER_DRONE -> 0.056f
                        }
                        val overlapX = nextX < dinoXRight && (nextX + obsWidth) > dinoXLeft
                        if (overlapX) {
                            val hit = when (updated.kind) {
                                DinoObstacleKind.SPIKE_SINGLE,
                                DinoObstacleKind.SPIKE_DOUBLE -> dinoY < 0.24f
                                DinoObstacleKind.TRACKER_DRONE -> dinoY in 0.14f..0.46f
                            }
                            if (hit) collided = true
                        }
                    }
                }

                if (collided) {
                    saveHighScoreIfNeeded(score)
                    phase = DinoGamePhase.GAME_OVER
                    haptics.perform(NetGateHapticCue.WARNING_REJECT)
                }
            }
        }
    }

    // Gentle idle bob while waiting to start
    val infiniteTransition = rememberInfiniteTransition(label = "dinoIdle")
    val idleBob by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedMotion) 0f else 0.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dinoIdleBob"
    )

    val primary = if (isDark) EmeraldPrimary else EmeraldDeep
    val shieldAccent = if (isDark) WifiAccent else EmeraldPrimary
    val spikeColor = if (isDark) BlockedRedBright else MaterialTheme.colorScheme.error
    val droneColor = WarningAmber
    val eyeColor = if (isDark) MaterialTheme.colorScheme.surface else Color.White
    val groundColor = primary.copy(alpha = if (isDark) 0.55f else 0.45f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.96f else 0.98f),
            border = BorderStroke(
                1.dp,
                primary.copy(alpha = if (isDark) 0.34f else 0.24f)
            ),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .padding(horizontal = 20.dp)
                .testTag("dino_game_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(primary.copy(alpha = 0.14f))
                        ) {
                            ShieldDinoGlyph(
                                dinoColor = primary,
                                eyeColor = eyeColor,
                                shieldColor = shieldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Shield Dino",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Hidden NetGate Easter Egg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dino_game_close_button")
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                            contentDescription = "Close Shield Dino game",
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            iconSize = 22.dp
                        )
                    }
                }

                // Playfield Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(188.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = if (isDark) {
                                    listOf(
                                        MaterialTheme.colorScheme.background,
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                } else {
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceContainerLow,
                                        MaterialTheme.colorScheme.background
                                    )
                                }
                            )
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = performJumpOrAction
                        )
                        .semantics { contentDescription = "Shield Dino play area. Tap to jump." }
                        .testTag("dino_game_jump_area")
                ) {
                    // Score HUD
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "HI %04d", highScore),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                        )
                        Text(
                            text = String.format(Locale.US, "%04d", score),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = primary
                        )
                    }

                    // Live Canvas Scene
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val groundY = size.height * 0.80f
                        val pixelSize = (size.height * 0.022f).coerceAtLeast(3.2f)
                        val dinoHeightPx = pixelSize * 12f
                        val visualLift = if (phase == DinoGamePhase.READY) idleBob else dinoY
                        val dinoTopY = groundY - dinoHeightPx - (visualLift * size.height * 0.52f)
                        val dinoLeftX = size.width * 0.13f

                        // Horizon line
                        drawLine(
                            color = groundColor,
                            start = Offset(0f, groundY),
                            end = Offset(size.width, groundY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Scrolling ground dashes
                        val stepPx = 34.dp.toPx()
                        val offsetPx = (groundScroll * stepPx) % stepPx
                        var x = -offsetPx
                        while (x < size.width + stepPx) {
                            drawLine(
                                color = groundColor.copy(alpha = 0.42f),
                                start = Offset(x, groundY + 7.dp.toPx()),
                                end = Offset(x + 12.dp.toPx(), groundY + 7.dp.toPx()),
                                strokeWidth = 1.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            x += stepPx
                        }

                        // Soft ambient glow behind dino
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(primary.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(dinoLeftX + dinoHeightPx * 0.5f, dinoTopY + dinoHeightPx * 0.5f),
                                radius = dinoHeightPx * 1.15f
                            ),
                            radius = dinoHeightPx * 1.15f,
                            center = Offset(dinoLeftX + dinoHeightPx * 0.5f, dinoTopY + dinoHeightPx * 0.5f)
                        )

                        // Draw Shield Dino sprite
                        val legFrameA = (legTimer.toInt() % 2 == 0) || dinoY > 0.02f || phase != DinoGamePhase.PLAYING
                        drawPixelShieldDino(
                            origin = Offset(dinoLeftX, dinoTopY),
                            pixelSize = pixelSize,
                            dinoColor = if (phase == DinoGamePhase.GAME_OVER) spikeColor else primary,
                            eyeColor = eyeColor,
                            shieldColor = shieldAccent,
                            legFrameA = legFrameA
                        )

                        // Draw Obstacles
                        obstacles.forEach { obs ->
                            val ox = obs.xNorm * size.width
                            when (obs.kind) {
                                DinoObstacleKind.SPIKE_SINGLE -> {
                                    drawPacketSpike(
                                        x = ox,
                                        groundY = groundY,
                                        width = 16.dp.toPx(),
                                        height = 24.dp.toPx(),
                                        color = spikeColor
                                    )
                                }
                                DinoObstacleKind.SPIKE_DOUBLE -> {
                                    drawPacketSpike(
                                        x = ox,
                                        groundY = groundY,
                                        width = 14.dp.toPx(),
                                        height = 22.dp.toPx(),
                                        color = spikeColor
                                    )
                                    drawPacketSpike(
                                        x = ox + 13.dp.toPx(),
                                        groundY = groundY,
                                        width = 14.dp.toPx(),
                                        height = 17.dp.toPx(),
                                        color = spikeColor.copy(alpha = 0.88f)
                                    )
                                }
                                DinoObstacleKind.TRACKER_DRONE -> {
                                    val cy = groundY - 42.dp.toPx()
                                    val r = 9.dp.toPx()
                                    val diamond = Path().apply {
                                        moveTo(ox + r, cy - r)
                                        lineTo(ox + r * 2f, cy)
                                        lineTo(ox + r, cy + r)
                                        lineTo(ox, cy)
                                        close()
                                    }
                                    drawPath(diamond, color = droneColor)
                                    drawPath(
                                        diamond,
                                        color = Color.White.copy(alpha = 0.65f),
                                        style = Stroke(width = 1.2.dp.toPx())
                                    )
                                }
                            }
                        }
                    }

                    // Overlay Hint / Game Over badge
                    if (phase != DinoGamePhase.PLAYING) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(bottom = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (phase == DinoGamePhase.READY) "Tap to Start" else "Packet Hit!",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (phase == DinoGamePhase.READY) MaterialTheme.colorScheme.onSurface else spikeColor,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (phase == DinoGamePhase.READY) {
                                    "Dodge blocked-packet spikes"
                                } else {
                                    "Score $score • Best $highScore"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Bottom Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (phase == DinoGamePhase.PLAYING) "Tap anywhere to jump" else "Local high score saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = performJumpOrAction,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = if (isDark) Color(0xFF061510) else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dino_game_restart_button")
                    ) {
                        Text(
                            text = when (phase) {
                                DinoGamePhase.READY -> "Play"
                                DinoGamePhase.PLAYING -> "Jump"
                                DinoGamePhase.GAME_OVER -> "Play Again"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawPixelShieldDino(
    origin: Offset,
    pixelSize: Float,
    dinoColor: Color,
    eyeColor: Color,
    shieldColor: Color,
    legFrameA: Boolean
) {
    val rows = if (legFrameA) DinoRowsFrameA else DinoRowsFrameB
    rows.forEachIndexed { r, row ->
        row.forEachIndexed { c, ch ->
            if (ch == '#') {
                drawRoundRect(
                    color = dinoColor,
                    topLeft = Offset(origin.x + c * pixelSize, origin.y + r * pixelSize),
                    size = Size(pixelSize * 1.04f, pixelSize * 1.04f),
                    cornerRadius = CornerRadius(pixelSize * 0.14f, pixelSize * 0.14f)
                )
            }
        }
    }
    // Crisp eye dot
    drawRect(
        color = eyeColor,
        topLeft = Offset(origin.x + 8.1f * pixelSize, origin.y + 1.2f * pixelSize),
        size = Size(pixelSize * 0.95f, pixelSize * 0.95f)
    )
    // Tiny glowing mini-shield held on front arm
    val sx = origin.x + 9.2f * pixelSize
    val sy = origin.y + 5.1f * pixelSize
    val sw = pixelSize * 3.0f
    val sh = pixelSize * 3.5f
    val shieldPath = Path().apply {
        moveTo(sx + sw * 0.5f, sy)
        lineTo(sx + sw, sy + sh * 0.24f)
        lineTo(sx + sw, sy + sh * 0.58f)
        lineTo(sx + sw * 0.5f, sy + sh)
        lineTo(sx, sy + sh * 0.58f)
        lineTo(sx, sy + sh * 0.24f)
        close()
    }
    drawPath(shieldPath, color = shieldColor)
}

private fun DrawScope.drawPacketSpike(
    x: Float,
    groundY: Float,
    width: Float,
    height: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(x, groundY)
        lineTo(x + width * 0.5f, groundY - height)
        lineTo(x + width, groundY)
        close()
    }
    drawPath(path, color = color)
}
