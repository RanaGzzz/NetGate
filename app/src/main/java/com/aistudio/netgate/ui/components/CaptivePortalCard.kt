package com.aistudio.netgate.ui.components

import com.aistudio.netgate.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.CaptivePortalStatus
import com.aistudio.netgate.ui.CaptivePortalViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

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

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.08f),
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("captive_portal_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(42.dp)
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
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { viewModel.check() },
                    enabled = !state.isChecking,
                    modifier = Modifier.testTag("captive_portal_check")
                ) {
                    Text(if (state.isChecking) "Checking…" else "Check network")
                }
                if (state.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    state.result?.let { result ->
                        Text(
                            text = when (result.status) {
                                CaptivePortalStatus.ONLINE -> "Online"
                                CaptivePortalStatus.CAPTIVE_PORTAL -> "Sign-in required"
                                CaptivePortalStatus.NO_INTERNET -> "No internet"
                                CaptivePortalStatus.UNKNOWN -> "Unknown"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.testTag("captive_portal_verdict")
                        )
                    }
                }
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("captive_portal_message")
                )
            }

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
