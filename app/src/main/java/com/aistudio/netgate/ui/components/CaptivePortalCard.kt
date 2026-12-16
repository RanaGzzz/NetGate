package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
        icon = Icons.Rounded.Public,
        headerTrailing = {
            ToolsMockupStatusChip(
                label = statusLabel,
                accent = accent,
                modifier = Modifier.testTag("captive_portal_status")
            )
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = defaultAccent,
                trackColor = defaultAccent.copy(alpha = 0.16f)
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
                    verticalArrangement = Arrangement.spacedBy(3.dp)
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
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
