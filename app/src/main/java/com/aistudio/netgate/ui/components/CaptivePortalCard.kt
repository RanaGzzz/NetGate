package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.CaptivePortalStatus
import com.aistudio.netgate.ui.CaptivePortalViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import kotlin.math.sin

/**
 * Manual captive-portal check. The result separates "sign in here" from "no internet at all" and
 * lists exactly what was probed, so the verdict can be judged rather than trusted blindly.
 */
@Composable
fun CaptivePortalCard(
    viewModel: CaptivePortalViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val accent = when (state.result?.status) {
        CaptivePortalStatus.CAPTIVE_PORTAL -> WarningAmber
        CaptivePortalStatus.NO_INTERNET -> BlockedRed
        CaptivePortalStatus.ONLINE -> EmeraldPrimary
        else -> WifiAccent
    }
    val reducedMotion = LocalReducedMotion.current

    val statusLabel = when {
        state.isChecking -> "Checking"
        state.result?.status == CaptivePortalStatus.ONLINE -> "Online"
        state.result?.status == CaptivePortalStatus.CAPTIVE_PORTAL -> "Portal"
        state.result?.status == CaptivePortalStatus.NO_INTERNET -> "Offline"
        else -> "Ready"
    }
    val statusColor = when {
        state.isChecking -> accent
        state.result?.status == CaptivePortalStatus.ONLINE -> EmeraldPrimary
        state.result?.status == CaptivePortalStatus.CAPTIVE_PORTAL -> WarningAmber
        state.result?.status == CaptivePortalStatus.NO_INTERNET -> BlockedRed
        else -> WifiAccent
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.10f),
        borderAccent = accent.copy(alpha = 0.55f),
        glowAccent = if (state.isChecking) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("captive_portal_card")
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Captive Portal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sign-in network vs. no internet on ${state.networkLabel.lowercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    CircularProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = accent.copy(alpha = 0.35f),
                        trackColor = accent.copy(alpha = 0.10f)
                    )
                }
                DottedWaveform(
                    modifier = Modifier.weight(1f),
                    accent = accent,
                    active = state.isChecking,
                    reducedMotion = reducedMotion
                )
                Button(
                    onClick = { viewModel.check() },
                    enabled = !state.isChecking,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("captive_portal_check")
                ) {
                    Text(if (state.isChecking) "Checking…" else "Check network")
                }
            }

            val statusText = when {
                state.isChecking -> "Checking network…"
                state.result?.status == CaptivePortalStatus.ONLINE -> "Online"
                state.result?.status == CaptivePortalStatus.CAPTIVE_PORTAL -> "Sign-in required"
                state.result?.status == CaptivePortalStatus.NO_INTERNET -> "No internet"
                state.message != null -> state.message!!
                else -> "Ready"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("captive_portal_status")
            )

            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("captive_portal_message")
                )
            }

            AnimatedVisibility(
                visible = state.result != null,
                enter = fadeIn(MotionTokens.cleanTween(160, isReducedMotion = reducedMotion)) +
                    expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
                exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                    shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
            ) {
                state.result?.let { result ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("captive_portal_result"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = result.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                        result.details.forEach { detail ->
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Text(
                text = "One HTTP probe is used, and the same network is not re-checked for 30 s. " +
                    "Android's own portal prompt remains authoritative — a portal that lets the " +
                    "probe through can still require sign-in.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DottedWaveform(
    modifier: Modifier,
    accent: Color,
    active: Boolean,
    reducedMotion: Boolean
) {
    val transition = rememberInfiniteTransition(label = "captiveWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reducedMotion || !active) 8000 else 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "captiveWavePhase"
    )
    Canvas(modifier = modifier.height(32.dp)) {
        val w = size.width
        val h = size.height
        val dots = 22
        val step = if (dots > 1) w / (dots - 1) else w
        val mid = h * 0.5f
        val amp = h * 0.32f
        val p = if (active && !reducedMotion) phase else 0f
        for (i in 0 until dots) {
            val x = i * step
            val t = (i.toFloat() / dots.toFloat()) * (2f * Math.PI.toFloat()) + p * (2f * Math.PI.toFloat())
            val y = mid + amp * sin(t.toDouble()).toFloat()
            drawCircle(
                color = accent.copy(alpha = if (active) 0.90f else 0.35f),
                radius = 2.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}
