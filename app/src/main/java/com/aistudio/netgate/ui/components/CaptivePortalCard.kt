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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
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
import com.aistudio.netgate.data.network.CaptivePortalStatus
import com.aistudio.netgate.data.network.OsValidation
import com.aistudio.netgate.ui.CaptivePortalViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber

/**
 * Manual captive-portal check with live link, OS validation, and probe metadata details.
 */
@Composable
fun CaptivePortalCard(
    viewModel: CaptivePortalViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultAccent = MaterialTheme.colorScheme.primary
    val accent = when (state.result?.status) {
        CaptivePortalStatus.CAPTIVE_PORTAL -> WarningAmber
        CaptivePortalStatus.NO_INTERNET -> BlockedRed
        CaptivePortalStatus.ONLINE -> ToolsNeonEmerald
        else -> defaultAccent
    }
    val reducedMotion = LocalReducedMotion.current

    val statusLabel = when {
        state.isChecking -> "Checking"
        state.result?.status == CaptivePortalStatus.ONLINE -> "Online"
        state.result?.status == CaptivePortalStatus.CAPTIVE_PORTAL -> "Portal"
        state.result?.status == CaptivePortalStatus.NO_INTERNET -> "Offline"
        else -> "Ready"
    }

    val osValidationLabel = when (state.osValidation) {
        OsValidation.VALIDATED -> "Validated"
        OsValidation.CAPTIVE_PORTAL -> "Portal Flagged"
        OsValidation.UNVALIDATED -> "Unvalidated"
        OsValidation.UNKNOWN -> "Unknown"
    }

    val probeVerdictLabel = state.result?.let { res ->
        val codeText = res.httpStatus?.let { "HTTP $it" }
        val hostText = res.portalHost
        listOfNotNull(codeText, hostText).joinToString(" • ").ifEmpty { statusLabel }
    } ?: "HTTP 204 Probe"

    ToolsMockupCardShell(
        title = "Captive Portal",
        description = "Detect sign-in portals vs. offline links",
        accent = accent,
        isActive = state.isChecking,
        hasError = state.result?.status == CaptivePortalStatus.NO_INTERNET,
        cardTestTag = "captive_portal_card",
        iconSlot = {
            CaptivePortalAnimatedIconBadge(
                accent = accent,
                isChecking = state.isChecking,
                status = state.result?.status
            )
        },
        headerTrailing = {
            ToolsMockupStatusChip(
                label = statusLabel,
                accent = accent,
                modifier = Modifier.testTag("captive_portal_status")
            )
        },
        modifier = modifier
    ) {
        CaptivePortalPipeline(
            osValidation = state.osValidation,
            status = state.result?.status,
            isChecking = state.isChecking,
            accent = accent,
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CaptivePortalInfoTile(
                    label = "Active Link",
                    value = state.networkLabel,
                    modifier = Modifier.weight(1f)
                )
                CaptivePortalInfoTile(
                    label = "OS Validation",
                    value = osValidationLabel,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CaptivePortalInfoTile(
                    label = "Probe Endpoint",
                    value = "gstatic.com/generate_204",
                    modifier = Modifier.weight(1f)
                )
                CaptivePortalInfoTile(
                    label = "Probe Verdict",
                    value = probeVerdictLabel,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ToolsVibrantActionPill(
            label = if (state.isChecking) "Checking…" else "Check",
            onClick = { viewModel.check() },
            enabled = !state.isChecking,
            accent = defaultAccent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("captive_portal_check")
        )

        if (state.isChecking) {
            NetGateLinearProgressIndicator(
                height = 3.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        state.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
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
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(
                        text = result.summary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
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
    }
}

@Composable
private fun CaptivePortalInfoTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = toolsPillSurfaceColor(),
        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CaptivePortalAnimatedIconBadge(
    accent: Color,
    isChecking: Boolean,
    status: CaptivePortalStatus?
) {
    val isDark = com.aistudio.netgate.ui.theme.LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val isPortal = status == CaptivePortalStatus.CAPTIVE_PORTAL
    val duration = if (isChecking) 1100 else 3200
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = duration,
        label = "captive_portal_icon"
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
                // Detection ring expanding
                val ringPhase = progress
                val ringRadius = size.minDimension / 2f * (0.35f + 0.55f * ringPhase)
                val ringAlpha = (1f - ringPhase).coerceIn(0f, 1f) * 0.55f
                if (ringAlpha > 0f) {
                    drawCircle(
                        color = (if (isChecking) accent else neutral).copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                    )
                }
                // Portal-discovery indicator: small dot only when portal actually detected
                if (isPortal) {
                    val pulse = 0.6f + 0.4f * kotlin.math.sin(progress * 2f * kotlin.math.PI).toFloat()
                    drawCircle(
                        color = WarningAmber.copy(alpha = (0.7f * pulse).coerceIn(0f, 1f)),
                        radius = 3.dp.toPx(),
                        center = Offset(center.x + size.width * 0.22f, center.y - size.height * 0.22f)
                    )
                }
            }
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
