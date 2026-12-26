package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.ConnectivityCheck
import com.aistudio.netgate.ui.ConnectivityDiagnosticsViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber

@Composable
fun ConnectivityDiagnosticsCard(
    viewModel: ConnectivityDiagnosticsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultAccent = MaterialTheme.colorScheme.primary
    val allPassed = state.result?.allPassed == true
    val hasIssues = state.result != null && !allPassed
    val accent = if (hasIssues) WarningAmber else defaultAccent
    val reducedMotion = LocalReducedMotion.current

    val checkLabels = listOf("Gateway", "DNS", "Internet", "VPN", "IPv4", "IPv6")
    val resolvedChecks = state.result?.checks.orEmpty()

    ToolsMockupCardShell(
        title = "Connectivity Diagnostics",
        description = "Verify Gateway, DNS, Internet, VPN & IP",
        accent = accent,
        isActive = state.isRunning,
        hasError = hasIssues,
        cardTestTag = "connectivity_diagnostics_card",
        iconSlot = {
            ConnectivityDiagnosticsAnimatedIconBadge(
                accent = accent,
                isRunning = state.isRunning,
                resolvedCount = resolvedChecks.count { it.passed },
                totalCount = resolvedChecks.size
            )
        },
        modifier = modifier
    ) {
        if (state.isRunning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = defaultAccent,
                trackColor = defaultAccent.copy(alpha = 0.16f)
            )
        }

        ConnectivityHealthBars(
            labels = checkLabels,
            resolvedChecks = resolvedChecks,
            isRunning = state.isRunning,
            accent = accent,
            reducedMotion = reducedMotion,
            modifier = Modifier.then(
                if (state.result != null) Modifier.testTag("connectivity_diagnostics_result") else Modifier
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val summaryText = when {
                state.isRunning -> "Running 6 checks…"
                state.result != null -> {
                    val passed = resolvedChecks.count { it.passed }
                    "$passed of ${resolvedChecks.size} checks passed"
                }
                else -> "Tap Run to probe network path"
            }
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                fontWeight = if (state.result != null) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    state.result?.allPassed == true -> ToolsNeonEmerald
                    hasIssues -> WarningAmber
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            ToolsVibrantActionPill(
                label = if (state.isRunning) "Running…" else "Run",
                onClick = { if (!state.isRunning) viewModel.run() },
                enabled = !state.isRunning,
                accent = defaultAccent,
                modifier = Modifier.testTag("connectivity_diagnostics_run")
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
                        .testTag("connectivity_diagnostics_status"),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(
                        text = if (allPassed) {
                            "All ${result.checks.size} checks passed"
                        } else {
                            "${result.checks.count { it.passed }} of ${result.checks.size} checks passed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allPassed) ToolsNeonEmerald else WarningAmber
                    )
                    result.checks.forEach { check ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = check.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = check.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (check.passed) ToolsNeonEmerald else BlockedRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticTargetPill(
    label: String,
    passed: Boolean?,
    modifier: Modifier = Modifier
) {
    val pillAccent = when (passed) {
        true -> ToolsNeonEmerald
        false -> BlockedRed
        null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f)
    }
    Surface(
        shape = CircleShape,
        color = toolsPillSurfaceColor(),
        border = BorderStroke(
            0.85.dp,
            when (passed) {
                true -> ToolsNeonEmerald.copy(alpha = 0.55f)
                false -> BlockedRed.copy(alpha = 0.55f)
                null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
            }
        ),
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconsaxTwoToneIcon(
                imageVector = when (passed) {
                    true -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
                    false -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle)
                    null -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle)
                },
                contentDescription = null,
                iconSize = 13.dp,
                primaryColor = pillAccent, secondaryColor = pillAccent.copy(alpha = 0.5f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
@Composable
private fun ConnectivityDiagnosticsAnimatedIconBadge(
    accent: Color,
    isRunning: Boolean,
    resolvedCount: Int,
    totalCount: Int
) {
    val isDark = com.aistudio.netgate.ui.theme.LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val duration = if (isRunning) 1400 else 3400
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = duration,
        label = "conn_diag_icon"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f * 0.62f
                val checkpointCount = 6
                // checkpoints around ring
                for (i in 0 until checkpointCount) {
                    val angle = (i.toFloat() / checkpointCount) * 2f * kotlin.math.PI.toFloat() - (kotlin.math.PI / 2).toFloat()
                    val cx = center.x + radius * kotlin.math.cos(angle)
                    val cy = center.y + radius * kotlin.math.sin(angle)
                    val litThreshold = (i + 1).toFloat() / checkpointCount
                    val lit = if (totalCount > 0) {
                        i < resolvedCount
                    } else {
                        progress >= litThreshold * 0.9f || isRunning && progress >= (i.toFloat() / checkpointCount)
                    }
                    val color = if (lit) {
                        if (totalCount > 0) ToolsNeonEmerald else accent
                    } else {
                        neutral.copy(alpha = 0.35f)
                    }
                    drawCircle(color = color, radius = 2.6.dp.toPx(), center = Offset(cx, cy))
                }
                // travelling signal
                val travelAngle = (progress * 2f * kotlin.math.PI).toFloat() - (kotlin.math.PI / 2).toFloat()
                val tx = center.x + radius * kotlin.math.cos(travelAngle)
                val ty = center.y + radius * kotlin.math.sin(travelAngle)
                drawCircle(
                    color = accent.copy(alpha = 0.85f),
                    radius = 3.2.dp.toPx(),
                    center = Offset(tx, ty)
                )
            }
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
