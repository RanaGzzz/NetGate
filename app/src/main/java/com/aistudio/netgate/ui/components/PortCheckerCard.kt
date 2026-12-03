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
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.PortCheckOutcome
import com.aistudio.netgate.data.network.PortCheckResult
import com.aistudio.netgate.ui.PortCheckerViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WifiAccent

@Composable
fun PortCheckerCard(
    viewModel: PortCheckerViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasError = state.inputError != null || state.result?.error != null
    val accent = when (state.result?.outcome) {
        PortCheckOutcome.OPEN -> EmeraldPrimary
        PortCheckOutcome.CLOSED -> BlockedRed
        PortCheckOutcome.FILTERED -> BlockedRed
        null -> if (hasError) BlockedRed else WifiAccent
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.08f),
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("port_checker_card")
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
                            imageVector = Icons.Rounded.Router,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Port Checker",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "TCP connect to one host and port",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.hostInput,
                    onValueChange = viewModel::onHostChanged,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("port_checker_host_input"),
                    singleLine = true,
                    label = { Text("Host or IP") },
                    placeholder = { Text("example.com") },
                    isError = state.inputError != null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { viewModel.check() })
                )
                OutlinedTextField(
                    value = state.portInput,
                    onValueChange = viewModel::onPortChanged,
                    modifier = Modifier
                        .width(100.dp)
                        .testTag("port_checker_port_input"),
                    singleLine = true,
                    label = { Text("Port") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(onGo = { viewModel.check() })
                )
            }

            state.inputError?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { if (state.isRunning) viewModel.cancel() else viewModel.check() },
                    modifier = Modifier.testTag("port_checker_action")
                ) {
                    Text(if (state.isRunning) "Cancel" else "Check")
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

            state.result?.let { result -> PortCheckResultBody(result) }
        }
    }
}

@Composable
private fun PortCheckResultBody(result: PortCheckResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("port_checker_result"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val error = result.error
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            return@Column
        }

        val outcome = result.outcome
        val outcomeColor = when (outcome) {
            PortCheckOutcome.OPEN -> EmeraldPrimary
            PortCheckOutcome.CLOSED -> BlockedRed
            PortCheckOutcome.FILTERED -> BlockedRed
            null -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(
            text = listOfNotNull(
                result.address,
                "port ${result.port}",
                outcome?.label
            ).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = outcomeColor
        )

        result.rttMs?.let { rtt ->
            Text(
                text = "RTT $rtt ms",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val note = when (outcome) {
            PortCheckOutcome.OPEN -> "The port accepted the TCP connection."
            PortCheckOutcome.CLOSED -> "The host refused the connection (port closed)."
            PortCheckOutcome.FILTERED -> "No response — the port may be filtered or the host unreachable."
            null -> null
        }
        note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
