package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.WolConfig
import com.aistudio.netgate.data.network.WolDevice
import com.aistudio.netgate.ui.WakeOnLanViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WifiAccent
import kotlin.math.sin

/** Saved Wake-on-LAN targets with a validated form and an explicit per-device send result. */
@Composable
fun WakeOnLanCard(
    viewModel: WakeOnLanViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.fieldError != null || state.result?.success == false
    val accent = if (error) BlockedRed else WifiAccent
    val reducedMotion = LocalReducedMotion.current

    val statusLabel = when {
        error -> "Error"
        state.sendingDeviceId != null -> "Sending"
        state.result != null -> "Completed"
        else -> "Ready"
    }
    val statusColor = when {
        error -> BlockedRed
        state.sendingDeviceId != null -> accent
        state.result != null -> if (state.result?.success == true) EmeraldPrimary else BlockedRed
        else -> WifiAccent
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.10f),
        borderAccent = accent.copy(alpha = 0.55f),
        glowAccent = if (state.sendingDeviceId != null) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("wake_on_lan_card")
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                        modifier = Modifier.size(38.dp)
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
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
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
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.sendingDeviceId != null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    CircularProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = accent.copy(alpha = 0.35f),
                        trackColor = accent.copy(alpha = 0.10f)
                    )
                }
                DottedWaveform(
                    modifier = Modifier.weight(1f),
                    accent = accent,
                    active = state.sendingDeviceId != null,
                    reducedMotion = reducedMotion
                )
                Button(
                    onClick = { viewModel.saveDraft() },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("wol_save")
                ) {
                    Text(if (state.editingId != null) "Save changes" else "Save device")
                }
            }

            val statusText = when {
                state.fieldError != null -> state.fieldError!!
                state.sendingDeviceId != null -> "Sending magic packet…"
                state.result != null -> state.result!!.message
                else -> "Ready"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("wol_status")
            )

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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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

            if (state.editingId != null || state.draft != com.aistudio.netgate.ui.WolDraft()) {
                TextButton(
                    onClick = viewModel::cancelEdit,
                    modifier = Modifier.testTag("wol_cancel")
                ) {
                    Text("Clear")
                }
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
private fun DottedWaveform(
    modifier: Modifier,
    accent: Color,
    active: Boolean,
    reducedMotion: Boolean
) {
    val transition = rememberInfiniteTransition(label = "wolWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reducedMotion || !active) 8000 else 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wolWavePhase"
    )
    Canvas(modifier = modifier.height(32.dp)) {
        val w = size.width
        val h = size.height
        val dots = 22
        val step = if (dots > 1) w / (dots - 1) else w
        val mid = h * 0.5f
        val amp = h * 0.32f
        val p = if (active && !reducedMotion) phase else 0f
        for (i in 0 until dots) {
            val x = i * step
            val t = (i.toFloat() / dots.toFloat()) * (2f * Math.PI.toFloat()) + p * (2f * Math.PI.toFloat())
            val y = mid + amp * sin(t.toDouble()).toFloat()
            drawCircle(
                color = accent.copy(alpha = if (active) 0.90f else 0.35f),
                radius = 2.dp.toPx(),
                center = Offset(x, y)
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
