package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsProviderPreset
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.providerAccent

/**
 * Option 2 Bento: Android Private DNS (DoT) Hostnames & System Settings Bridge Card.
 * Displays OS DoT status, preset hostnames with one-tap copy buttons, and an
 * Open Android Private DNS Settings navigation button.
 */
@Composable
internal fun DnsPrivateDnsBridgeCard(
    connectionDetails: ConnectionDetails,
    preferences: FirewallPreferencesState,
    selectedPreset: DnsProviderPreset,
    onSelectPreset: (DnsProviderPreset) -> Unit,
    onCopyPreset: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isCfActive = connectionDetails.isCloudflarePrivateDns
    val isAnyPrivateActive = connectionDetails.isPrivateDnsActive
    val statusAccent = when {
        isCfActive -> CloudflareOrange
        isAnyPrivateActive -> EmeraldPrimary
        else -> WifiAccent
    }
    var hostnamesExpanded by rememberSaveable { mutableStateOf(false) }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = statusAccent.copy(alpha = 0.45f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row: Status of OS Private DNS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = statusAccent.copy(alpha = if (isDark) 0.20f else 0.12f),
                        border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val bridgePolicy = LocalAnimationPolicy.current
                            val bridgeProgress = rememberLifecycleMotionProgress(
                                active = bridgePolicy.infiniteAnimationsEnabled,
                                durationMillis = if (isAnyPrivateActive) 1400 else 3200,
                                label = "dns_private_bridge_icon"
                            ).value
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension / 2f * 0.72f
                                if (isAnyPrivateActive) {
                                    // encrypted tunnel flow
                                    for (i in 0..2) {
                                        val t = (bridgeProgress + i * 0.33f) % 1f
                                        val x = size.width * (0.15f + 0.7f * t)
                                        drawCircle(
                                            color = statusAccent.copy(alpha = (1f - t).coerceIn(0.2f, 1f) * 0.8f),
                                            radius = 2.dp.toPx(),
                                            center = Offset(x, center.y)
                                        )
                                    }
                                } else {
                                    val pulse = 0.20f + 0.12f * kotlin.math.sin(bridgeProgress * 2f * kotlin.math.PI).toFloat()
                                    drawCircle(
                                        color = statusAccent.copy(alpha = pulse.coerceIn(0f, 1f)),
                                        radius = radius * 0.6f,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = if (isCfActive) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                                contentDescription = null,
                iconSize = 24.dp,
                                primaryColor = statusAccent, secondaryColor = statusAccent.copy(alpha = 0.5f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = when {
                                isCfActive -> "Cloudflare Private DNS Active"
                                isAnyPrivateActive && !connectionDetails.privateDnsHostname.isNullOrBlank() ->
                                    "Custom Private DNS Active"
                                isAnyPrivateActive -> "Private DNS Active (Automatic)"
                                else -> "System Private DNS: Off / Default"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = statusAccent
                        )
                        Text(
                            text = when {
                                !connectionDetails.privateDnsHostname.isNullOrBlank() ->
                                    "Hostname: ${connectionDetails.privateDnsHostname}"
                                connectionDetails.dnsServers.isNotEmpty() ->
                                    "Interface DNS: ${connectionDetails.dnsServers.joinToString(", ")}"
                                else -> "Set Private DNS to ${selectedPreset.hostname} below"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Note: For Ad Blocker / Website Blocker inside NetGate VPN, keep Android Private DNS on Automatic and pick your upstream resolver above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Primary Action Button: Copy & Open Settings
            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = statusAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("copy_and_open_dns_settings_button")
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Copy ${selectedPreset.hostname} & Open Settings",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val hostnamesShape = RoundedCornerShape(14.dp)
            Surface(
                shape = hostnamesShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(hostnamesShape)
                    .clickable { hostnamesExpanded = !hostnamesExpanded }
                    .testTag("toggle_private_dns_hostnames")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Android Private DNS (DoT) Hostnames",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Selected: ${selectedPreset.title} (${selectedPreset.hostname})",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconsaxTwoToneIcon(
                        imageVector = if (hostnamesExpanded) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                        contentDescription = if (hostnamesExpanded) "Collapse DoT hostnames" else "Expand DoT hostnames",
                iconSize = 24.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }

            AnimatedVisibility(visible = hostnamesExpanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DnsProviderPreset.entries.forEach { preset ->
                        val selected = selectedPreset == preset
                        val presetAccent = preset.providerAccent()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = presetAccent.copy(alpha = if (selected) (if (isDark) 0.20f else 0.12f) else (if (isDark) 0.08f else 0.04f)),
                            border = BorderStroke(
                                width = 1.dp,
                                color = presetAccent.copy(alpha = if (selected) 0.85f else 0.30f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPreset(preset) }
                                .testTag("dns_preset_${preset.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSelectPreset(preset) },
                                    colors = RadioButtonDefaults.colors(selectedColor = presetAccent)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = presetAccent
                                    )
                                    Text(
                                        text = preset.hostname,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = presetAccent
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onCopyPreset(preset.hostname) },
                                    modifier = Modifier.testTag("copy_dns_${preset.name.lowercase()}")
                                ) {
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                                        contentDescription = "Copy ${preset.hostname}",
                iconSize = 18.dp,
                                        primaryColor = presetAccent, secondaryColor = presetAccent.copy(alpha = 0.5f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
