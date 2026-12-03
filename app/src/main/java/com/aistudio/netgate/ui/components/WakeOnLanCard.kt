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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.WolConfig
import com.aistudio.netgate.data.network.WolDevice
import com.aistudio.netgate.ui.WakeOnLanViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WifiAccent

/** Saved Wake-on-LAN targets with a validated form and an explicit per-device send result. */
@Composable
fun WakeOnLanCard(
    viewModel: WakeOnLanViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.fieldError != null || state.result?.success == false
    val accent = if (error) BlockedRed else WifiAccent

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.08f),
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wake_on_lan_card")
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
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Wake-on-LAN",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Send a magic packet to a saved device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.devices.isEmpty()) {
                Text(
                    text = "No devices saved yet. Add a MAC address below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.devices.forEach { device ->
                    WolDeviceRow(
                        device = device,
                        isSending = state.sendingDeviceId == device.id,
                        onSend = { viewModel.send(device) },
                        onEdit = { viewModel.editDevice(device) },
                        onDelete = { viewModel.deleteDevice(device) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }

            Text(
                text = if (state.editingId != null) "Edit device" else "Add device",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = state.draft.name,
                onValueChange = viewModel::onNameChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wol_name_input"),
                singleLine = true,
                label = { Text("Name") },
                placeholder = { Text("Living room PC") }
            )

            OutlinedTextField(
                value = state.draft.mac,
                onValueChange = viewModel::onMacChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wol_mac_input"),
                singleLine = true,
                label = { Text("MAC address") },
                placeholder = { Text("AA:BB:CC:DD:EE:FF") }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.draft.broadcast,
                    onValueChange = viewModel::onBroadcastChanged,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wol_broadcast_input"),
                    singleLine = true,
                    label = { Text("Broadcast (optional)") },
                    placeholder = { Text(WolConfig.DEFAULT_BROADCAST) }
                )
                OutlinedTextField(
                    value = state.draft.port,
                    onValueChange = viewModel::onPortChanged,
                    modifier = Modifier
                        .width(96.dp)
                        .testTag("wol_port_input"),
                    singleLine = true,
                    label = { Text("Port") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            state.fieldError?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = BlockedRed,
                    modifier = Modifier.testTag("wol_field_error")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.saveDraft() },
                    modifier = Modifier.testTag("wol_save")
                ) {
                    Text(if (state.editingId != null) "Save changes" else "Save device")
                }
                if (state.editingId != null || state.draft != com.aistudio.netgate.ui.WolDraft()) {
                    TextButton(
                        onClick = viewModel::cancelEdit,
                        modifier = Modifier.testTag("wol_cancel")
                    ) {
                        Text("Clear")
                    }
                }
            }

            state.result?.let { result ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.success) EmeraldPrimary else BlockedRed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wol_send_result")
                    )
                    IconButton(
                        onClick = viewModel::clearResult,
                        modifier = Modifier.size(24.dp).testTag("wol_result_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss result",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = "Success means the packet left this device. The target must have wake-on-LAN " +
                    "enabled in its firmware and be reachable on the same network.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WolDeviceRow(
    device: WolDevice,
    isSending: Boolean,
    onSend: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${device.mac} • ${device.endpointLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isSending) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = WifiAccent)
        } else {
            TextButton(onClick = onSend, modifier = Modifier.testTag("wol_send_${device.id}")) {
                Text("Send")
            }
        }
        TextButton(onClick = onEdit, modifier = Modifier.testTag("wol_edit_${device.id}")) {
            Text("Edit")
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("wol_delete_${device.id}")) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Delete ${device.name}",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
