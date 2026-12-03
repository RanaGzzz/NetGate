package com.aistudio.netgate.ui.components

import com.aistudio.netgate.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.TracerouteFamily
import com.aistudio.netgate.data.network.TracerouteHopOutcome
import com.aistudio.netgate.data.network.TracerouteResult
import com.aistudio.netgate.ui.TracerouteViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WifiAccent

/**
 * Traceroute tool card: ICMP probes with a growing TTL, one row per hop.
 *
 * A hop that does not answer is shown as `*` with the wait that elapsed, never as an address NetGate
 * did not receive.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TracerouteCard(
    viewModel: TracerouteViewModel,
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
            .testTag("traceroute_card")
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
                            imageVector = Icons.Rounded.Route,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Traceroute",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "ICMP hops with a growing TTL",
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
                    .testTag("traceroute_host_input"),
                singleLine = true,
                label = { Text("Host or IP") },
                placeholder = { Text("example.com") },
                isError = state.inputError != null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { viewModel.trace() })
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
                        modifier = Modifier.testTag("traceroute_family_${family.label}")
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { if (state.isRunning) viewModel.cancel() else viewModel.trace() },
                    modifier = Modifier.testTag("traceroute_action")
                ) {
                    Text(if (state.isRunning) "Cancel" else "Trace")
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

            state.result?.let { result -> TracerouteResultBody(result) }
        }
    }
}

@Composable
private fun TracerouteResultBody(result: TracerouteResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("traceroute_result"),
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
                if (result.reached) "destination reached" else "destination not reached"
            ).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = if (result.reached) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        result.hops.forEach { hop ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${hop.ttl}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(28.dp)
                )
                Text(
                    text = when (hop.outcome) {
                        TracerouteHopOutcome.TIMEOUT -> "*"
                        else -> hop.address ?: result.targetAddress ?: "*"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (hop.outcome) {
                        TracerouteHopOutcome.DESTINATION -> EmeraldPrimary
                        TracerouteHopOutcome.HOP -> MaterialTheme.colorScheme.onSurface
                        TracerouteHopOutcome.TIMEOUT -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = hop.rttMs?.let { "$it ms" } ?: "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }

        result.notes.forEach { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
