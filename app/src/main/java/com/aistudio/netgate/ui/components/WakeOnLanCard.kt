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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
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
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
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
        iconSlot = {
            WakeOnLanAnimatedIconBadge(
                accent = accent,
                isSending = state.sendingDeviceId != null
            )
        },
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
        WolPacketPulseBanner(
            savedCount = state.devices.size,
            activeMac = state.draft.mac,
            isSending = state.sendingDeviceId != null,
            lastSuccess = state.result?.success,
            accent = accent,
            reducedMotion = reducedMotion
        )

        if (state.devices.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_add),
                            contentDescription = "Toggle broadcast and port",
                iconSize = 20.dp,
                            primaryColor = if (showAdvancedOptions) accent else MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = if (showAdvancedOptions) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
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
        horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .testTag("wol_edit_${device.id}")
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_edit),
                contentDescription = "Edit ${device.name}",
                iconSize = 15.dp,
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(15.dp)
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .testTag("wol_delete_${device.id}")
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                contentDescription = "Delete ${device.name}",
                iconSize = 15.dp,
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(15.dp)
            )
        }
        val themeAccent = MaterialTheme.colorScheme.primary
        if (isSending) {
            NetGateCircularProgressIndicator(
                size = 20.dp,
                strokeWidth = 2.dp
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

@Composable
private fun WakeOnLanAnimatedIconBadge(
    accent: Color,
    isSending: Boolean
) {
    val isDark = com.aistudio.netgate.ui.theme.LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val duration = if (isSending) 900 else 3200
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = duration,
        label = "wol_icon"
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
                val radius = size.minDimension / 2f * 0.62f
                // transmission pulse ring
                val pulsePhase = progress
                val pulseRadius = radius * (0.3f + 0.7f * pulsePhase)
                val pulseAlpha = (1f - pulsePhase).coerceIn(0f, 1f) * 0.5f
                if (pulseAlpha > 0f) {
                    drawCircle(
                        color = (if (isSending) accent else neutral).copy(alpha = pulseAlpha),
                        radius = pulseRadius,
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                    )
                }
                // outgoing packet travelling toward edge
                val packetPhase = progress
                val packetAngle = -kotlin.math.PI.toFloat() / 2f
                val packetDist = radius * (0.2f + 0.75f * packetPhase)
                val px = center.x + packetDist * kotlin.math.cos(packetAngle)
                val py = center.y + packetDist * kotlin.math.sin(packetAngle)
                val packetAlpha = if (isSending) 0.9f else 0.5f
                drawCircle(
                    color = (if (isSending) accent else neutral).copy(alpha = packetAlpha),
                    radius = 2.8.dp.toPx(),
                    center = Offset(px, py)
                )
            }
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_logout),
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
