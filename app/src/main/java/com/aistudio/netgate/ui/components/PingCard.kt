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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.PingProbeOutcome
import com.aistudio.netgate.data.network.PingResult
import com.aistudio.netgate.data.network.TracerouteFamily
import com.aistudio.netgate.ui.PingViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WifiAccent

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PingCard(
    viewModel: PingViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasError = state.inputError != null || state.result?.error != null
    val accent = if (hasError) BlockedRed else WifiAccent

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.08f),
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ping_card")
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
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Ping",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "ICMP echo round-trip time and loss",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = state.hostInput,
                onValueChange = viewModel::onHostChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ping_host_input"),
                singleLine = true,
                label = { Text("Host or IP") },
                placeholder = { Text("example.com") },
                isError = state.inputError != null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { viewModel.ping() })
            )

            state.inputError?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TracerouteFamily.entries.forEach { family ->
                    FilterChip(
                        selected = state.family == family,
                        onClick = { viewModel.onFamilySelected(family) },
                        label = { Text(family.label) },
                        modifier = Modifier.testTag("ping_family_${family.label}")
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { if (state.isRunning) viewModel.cancel() else viewModel.ping() },
                    modifier = Modifier.testTag("ping_action")
                ) {
                    Text(if (state.isRunning) "Cancel" else "Ping")
                }
                if (state.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    state.result?.let { result ->
                        Text(
                            text = "${result.totalMs} ms",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            state.result?.let { result -> PingResultBody(result) }
        }
    }
}

@Composable
private fun PingResultBody(result: PingResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ping_result"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val error = result.error
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            return@Column
        }

        Text(
            text = listOfNotNull(
                result.targetAddress,
                result.familyLabel,
                "${result.received}/${result.sent} received",
                "${result.lossPercent}% loss"
            ).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = if (result.lossPercent == 0) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        result.probes.forEach { probe ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "seq ${probe.sequence}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(64.dp)
                )
                Text(
                    text = when (probe.outcome) {
                        is PingProbeOutcome.Timeout -> "timeout"
                        is PingProbeOutcome.Reply -> "${probe.rttMs} ms"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (probe.outcome) {
                        is PingProbeOutcome.Reply -> MaterialTheme.colorScheme.onSurface
                        is PingProbeOutcome.Timeout -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }

        val stats = listOfNotNull(
            result.minRttMs?.let { "min $it ms" },
            result.avgRttMs?.let { "avg $it ms" },
            result.maxRttMs?.let { "max $it ms" }
        )
        if (stats.isNotEmpty()) {
            Text(
                text = stats.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
