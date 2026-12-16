package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.WolConfig
import com.aistudio.netgate.data.network.WolDevice
import com.aistudio.netgate.ui.WakeOnLanViewModel
import com.aistudio.netgate.ui.WolDraft
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens

/** Saved Wake-on-LAN targets with a validated compact pill form matching the mockup. */
@Composable
fun WakeOnLanCard(
    viewModel: WakeOnLanViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultAccent = MaterialTheme.colorScheme.primary
    val error = state.fieldError != null || state.result?.success == false
    val accent = if (error) BlockedRed else defaultAccent
    val reducedMotion = LocalReducedMotion.current
    var showAdvancedOptions by rememberSaveable { mutableStateOf(false) }

    ToolsMockupCardShell(
        title = "Wake-on-LAN",
        description = "Send magic packets to wake saved devices",
        accent = accent,
        isActive = state.sendingDeviceId != null,
        hasError = error,
        cardTestTag = "wake_on_lan_card",
        icon = Icons.Rounded.PowerSettingsNew,
        headerTrailing = if (state.editingId != null || state.draft != WolDraft()) {
            {
                Surface(
                    shape = CircleShape,
                    color = toolsPillSurfaceColor(),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .clickable {
                            showAdvancedOptions = false
                            viewModel.cancelEdit()
                        }
                        .testTag("wol_cancel")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else null,
        modifier = modifier
    ) {
        if (state.devices.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.devices.forEach { device ->
                    WolDeviceCompactRow(
                        device = device,
                        isSending = state.sendingDeviceId == device.id,
                        onSend = { viewModel.send(device) },
                        onEdit = {
                            showAdvancedOptions = true
                            viewModel.editDevice(device)
                        },
                        onDelete = { viewModel.deleteDevice(device) }
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToolsCompactInputPill(
                value = state.draft.name,
                onValueChange = viewModel::onNameChanged,
                prefix = "Device",
                placeholder = "Device name",
                accent = accent,
                inputTestTag = "wol_name_input",
                modifier = Modifier.fillMaxWidth()
            )
            ToolsCompactInputPill(
                value = state.draft.mac,
                onValueChange = viewModel::onMacChanged,
                prefix = "MAC",
                placeholder = "AA:BB:CC:DD:EE:FF",
                accent = accent,
                inputTestTag = "wol_mac_input",
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = toolsPillSurfaceColor(),
                    border = BorderStroke(
                        1.dp,
                        if (showAdvancedOptions) accent.copy(alpha = 0.70f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { showAdvancedOptions = !showAdvancedOptions }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Toggle broadcast and port",
                            tint = if (showAdvancedOptions) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                ToolsVibrantActionPill(
                    label = if (state.editingId != null) "Save" else "Add",
                    onClick = { viewModel.saveDraft() },
                    accent = defaultAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wol_save")
                )
            }
        }

        AnimatedVisibility(
            visible = showAdvancedOptions || state.editingId != null,
            enter = fadeIn(MotionTokens.cleanTween(150, isReducedMotion = reducedMotion)) +
                expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
            exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolsCompactInputPill(
                    value = state.draft.broadcast,
                    onValueChange = viewModel::onBroadcastChanged,
                    prefix = "Broadcast",
                    placeholder = WolConfig.DEFAULT_BROADCAST,
                    accent = accent,
                    inputTestTag = "wol_broadcast_input",
                    modifier = Modifier.fillMaxWidth()
                )
                ToolsCompactInputPill(
                    value = state.draft.port,
                    onValueChange = viewModel::onPortChanged,
                    prefix = "Port",
                    placeholder = "9",
                    accent = accent,
                    inputTestTag = "wol_port_input",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        state.fieldError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = BlockedRed,
                modifier = Modifier.testTag("wol_field_error")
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wol_status"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (result.success) ToolsNeonEmerald else BlockedRed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wol_send_result")
                    )
                    IconButton(
                        onClick = viewModel::clearResult,
                        modifier = Modifier
                            .size(22.dp)
                            .testTag("wol_result_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss result",
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WolDeviceCompactRow(
    device: WolDevice,
    isSending: Boolean,
    onSend: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${device.mac} • ${device.endpointLabel}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onEdit,
            modifier = Modifier
                .size(30.dp)
                .testTag("wol_edit_${device.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit ${device.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(30.dp)
                .testTag("wol_delete_${device.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Delete ${device.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
        val themeAccent = MaterialTheme.colorScheme.primary
        if (isSending) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = themeAccent
            )
        } else {
            ToolsVibrantActionPill(
                label = "Send",
                onClick = onSend,
                accent = themeAccent,
                modifier = Modifier.testTag("wol_send_${device.id}")
            )
        }
    }
}
