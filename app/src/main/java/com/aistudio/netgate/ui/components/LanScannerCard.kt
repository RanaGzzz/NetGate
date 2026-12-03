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
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import com.aistudio.netgate.data.network.LanDevice
import com.aistudio.netgate.data.network.LanScanResult
import com.aistudio.netgate.ui.LanScannerViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WifiAccent

/**
 * User-initiated local network discovery.
 *
 * The card shows the address it will sweep before anything runs, and the result lists only devices
 * that answered. Nothing is stored or sent anywhere.
 */
@Composable
fun LanScannerCard(
    viewModel: LanScannerViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val accent = if (state.statusMessage != null) BlockedRed else WifiAccent

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.08f),
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("lan_scanner_card")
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
                            imageVector = Icons.Rounded.Lan,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "LAN Scanner",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Devices on this ${state.network.transportLabel.lowercase()} network",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val localIp = state.network.localIp
            Text(
                text = if (localIp != null) {
                    "This device $localIp/${state.network.prefixLength} • Gateway " +
                        (state.network.gatewayIp ?: "unknown")
                } else {
                    "No local network address"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { if (state.isScanning) viewModel.cancel() else viewModel.scan() },
                    modifier = Modifier.testTag("lan_scanner_action")
                ) {
                    Text(if (state.isScanning) "Stop" else "Scan network")
                }
                if (state.isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                    Text(
                        text = "Scanned ${state.scannedHosts} / ${state.totalHosts}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            state.statusMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = BlockedRed,
                    modifier = Modifier.testTag("lan_scanner_status")
                )
            }

            state.result?.let { result -> LanScanResultBody(result) }
        }
    }
}

@Composable
private fun LanScanResultBody(result: LanScanResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lan_scanner_result"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "${result.reachableCount} device(s) answered • " +
                "${result.probedHosts} addresses probed • ${result.elapsedMs} ms",
            style = MaterialTheme.typography.labelSmall,
            color = if (result.reachableCount > 0) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        result.devices.forEach { device ->
            LanDeviceRow(device)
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

@Composable
private fun LanDeviceRow(device: LanDevice) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = device.ip,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (device.isGateway) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "gateway",
                        style = MaterialTheme.typography.labelSmall,
                        color = WifiAccent
                    )
                }
            }
            Text(
                text = device.hostname ?: "Unknown hostname",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = device.mac ?: "MAC unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = listOfNotNull(
                    device.method,
                    if (device.reachable) "reachable" else "no reply"
                ).joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = if (device.reachable) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
