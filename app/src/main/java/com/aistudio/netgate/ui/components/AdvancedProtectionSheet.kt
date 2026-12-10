package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.AppUpdateUiState
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.service.vpn.TunnelWatchdog
import com.aistudio.netgate.data.model.BackupUiState

/**
 * Advanced protection settings: VPN kill switch, auto-reconnect, and trusted Wi-Fi automation.
 * Backup/Restore and App Lock live directly inside FirewallSettingsSheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedProtectionSheet(
    advanced: AdvancedPreferencesState,
    vpnRuntimeState: VpnRuntimeState = VpnRuntimeState(),
    backupState: BackupUiState = BackupUiState(),
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    currentSsid: String?,
    onToggleKillSwitch: (Boolean) -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleAutoVpnUnknownWifi: (Boolean) -> Unit,
    onSetWifiTrusted: (String, Boolean) -> Unit,
    onRequestBatteryExemption: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onExportBackup: (String) -> Unit = {},
    onImportBackup: (String, String) -> Unit = { _, _ -> },
    onClearBackupState: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenSecurityAudit: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FrostedSheetDragHandle()
                Text(
                    text = "Kill Switch & Automation",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "VPN kill switch, auto-reconnect & trusted Wi-Fi automation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SectionCard {
                    SwitchRow(
                        title = "VPN Kill Switch",
                        subtitle = "If the WireGuard/OpenVPN tunnel drops, block all traffic until it is back",
                        checked = advanced.killSwitchEnabled,
                        onCheckedChange = onToggleKillSwitch,
                        testTag = "advanced_kill_switch"
                    )
                    val killSwitchStatus = resolveKillSwitchStatus(
                        killSwitchEnabled = advanced.killSwitchEnabled,
                        killSwitchEngaged = advanced.killSwitchEngaged,
                        isServiceRunning = vpnRuntimeState.isServiceRunning,
                        isKillSwitchActive = vpnRuntimeState.isKillSwitchActive,
                        recoveryPending = TunnelWatchdog.isRecoveryPending
                    )
                    if (killSwitchStatus != KillSwitchStatus.DISABLED &&
                        killSwitchStatus != KillSwitchStatus.READY
                    ) {
                        Text(
                            text = killSwitchStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    SwitchRow(
                        title = "Auto-Reconnect",
                        subtitle = "Retry the last profile after a drop or a Wi-Fi ↔ mobile switch",
                        checked = advanced.autoReconnectEnabled,
                        onCheckedChange = onToggleAutoReconnect,
                        testTag = "advanced_auto_reconnect"
                    )
                }

                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Trusted Wi-Fi Auto-VPN",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = currentSsid ?: "Not connected to Wi-Fi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    SwitchRow(
                        title = "Connect on unknown Wi-Fi",
                        subtitle = "Automatically start the last VPN Hub profile on untrusted SSIDs",
                        checked = advanced.autoVpnOnUnknownWifi,
                        onCheckedChange = onToggleAutoVpnUnknownWifi,
                        testTag = "advanced_auto_vpn_unknown"
                    )
                    if (currentSsid != null) {
                        val isTrusted = advanced.trustedWifiSsids.any {
                            it.equals(currentSsid, ignoreCase = true)
                        }
                        OutlinedButton(
                            onClick = { onSetWifiTrusted(currentSsid, !isTrusted) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("advanced_trust_current_wifi")
                        ) {
                            Text(
                                if (isTrusted) {
                                    "Mark \"$currentSsid\" as untrusted"
                                } else {
                                    "Trust \"$currentSsid\" (pause VPN)"
                                }
                            )
                        }
                    }
                    if (advanced.trustedWifiSsids.isNotEmpty()) {
                        Text(
                            text = "Trusted: " + advanced.trustedWifiSsids.joinToString(", "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
