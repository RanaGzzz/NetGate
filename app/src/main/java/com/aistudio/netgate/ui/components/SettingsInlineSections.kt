package com.aistudio.netgate.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.BackupUiState
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.security.BiometricAreaSettings
import com.aistudio.netgate.security.SecurityEventLog
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.NetGateSwitch
import io.eyram.iconsax.R as IconsaxR
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun FirewallEngineInlineSection(
    context: Context,
    preferences: FirewallPreferencesState,
    advancedPreferences: AdvancedPreferencesState,
    currentWifiSsid: String?,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onToggleShowOfflineApps: (Boolean) -> Unit,
    onToggleDeepMonitor: (Boolean) -> Unit,
    onToggleFirewallPriority: (Boolean) -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleAutoVpnUnknownWifi: (Boolean) -> Unit,
    onSetWifiTrusted: (String, Boolean) -> Unit,
    isTunnelActive: Boolean = false,
    tunnelMode: com.aistudio.netgate.service.FirewallTunnelMode? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("settings_firewall_monitor_card")
    ) {
        CompactSwitchRow(
            title = stringResource(R.string.firewall_settings_show_system_apps_title),
            summary = stringResource(R.string.firewall_settings_show_system_apps_summary),
            checked = preferences.showSystemApps,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_android),
            onCheckedChange = onToggleShowSystemApps,
            testTag = "settings_show_system_apps_switch"
        )
        SettingsCardDivider()
        CompactSwitchRow(
            title = stringResource(R.string.firewall_settings_show_offline_apps_title),
            summary = stringResource(R.string.firewall_settings_show_offline_apps_summary),
            checked = preferences.showOfflineApps,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
            onCheckedChange = onToggleShowOfflineApps,
            testTag = "settings_show_offline_apps_switch"
        )
        SettingsCardDivider()
        CompactSwitchRow(
            title = stringResource(R.string.firewall_settings_deep_monitor_title),
            summary = stringResource(R.string.firewall_settings_deep_monitor_summary),
            expandedDescription = stringResource(R.string.firewall_settings_deep_monitor_description),
            checked = preferences.isDeepMonitorEnabled,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
            onCheckedChange = onToggleDeepMonitor,
            testTag = "settings_deep_monitor_switch"
        )
        SettingsCardDivider()
        CompactSwitchRow(
            title = stringResource(R.string.firewall_settings_block_before_filter_title),
            summary = stringResource(R.string.firewall_settings_block_before_filter_summary),
            expandedDescription = stringResource(R.string.firewall_settings_block_before_filter_description),
            checked = preferences.firewallPriority,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_text_block),
            onCheckedChange = onToggleFirewallPriority,
            testTag = "settings_firewall_priority_switch"
        )
        Text(
            text = stringResource(R.string.hybrid_mode_limitation_warning),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("hybrid_mode_limitation_explanation"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isTunnelActive && tunnelMode == com.aistudio.netgate.service.FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER) {
            Text(
                text = "${stringResource(R.string.applied_firewall_mode_label)}: ${stringResource(R.string.applied_firewall_mode_hybrid)}",
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("applied_tunnel_mode"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsCardDivider()
        CompactSwitchRow(
            title = "Auto-Reconnect",
            summary = "Retry the last VPN profile after drops or Wi-Fi ↔ mobile switch",
            checked = advancedPreferences.autoReconnectEnabled,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
            onCheckedChange = onToggleAutoReconnect,
            testTag = "advanced_auto_reconnect"
        )
        SettingsCardDivider()
        CompactSwitchRow(
            title = "Connect on unknown Wi-Fi",
            summary = currentWifiSsid?.let { "Current Wi-Fi: $it" } ?: "Start VPN on untrusted networks",
            checked = advancedPreferences.autoVpnOnUnknownWifi,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
            onCheckedChange = onToggleAutoVpnUnknownWifi,
            testTag = "advanced_auto_vpn_unknown"
        )
        if (currentWifiSsid != null) {
            val isTrusted = advancedPreferences.trustedWifiSsids.any {
                it.equals(currentWifiSsid, ignoreCase = true)
            }
            OutlinedButton(
                onClick = { onSetWifiTrusted(currentWifiSsid, !isTrusted) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .heightIn(min = 48.dp)
                    .testTag("advanced_trust_current_wifi")
            ) {
                Text(
                    if (isTrusted) "Mark \"$currentWifiSsid\" as untrusted"
                    else "Trust \"$currentWifiSsid\" (pause VPN)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (advancedPreferences.trustedWifiSsids.isNotEmpty()) {
            Text(
                text = "Trusted: " + advancedPreferences.trustedWifiSsids.joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        SettingsCardDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.firewall_settings_always_on_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = {
                    val opened = runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.isSuccess
                    if (!opened) {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_always_on_button")
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.firewall_settings_open_system_vpn),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("banking_safe_badge")
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify),
                    contentDescription = null,
                    primaryColor = EmeraldPrimary,
                    secondaryColor = EmeraldPrimary.copy(alpha = 0.5f),
                    iconSize = 18.dp,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.firewall_settings_banking_zero_accessibility),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun AppLockInlineSection(
    context: Context,
    biometricAppLock: Boolean,
    biometricSettingsImport: Boolean,
    biometricBackupExport: Boolean,
    biometricBackupImport: Boolean,
    appLockBiometricAvailable: Boolean,
    onAppLockStateChange: (Boolean) -> Unit,
    onSettingsImportChange: (Boolean) -> Unit,
    onBackupExportChange: (Boolean) -> Unit,
    onBackupImportChange: (Boolean) -> Unit,
    onAppLockChanged: (Boolean) -> Unit,
    showAreaToggles: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_app_lock")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.firewall_settings_app_lock_status,
                    if (biometricAppLock) stringResource(R.string.firewall_settings_enabled)
                    else stringResource(R.string.firewall_settings_disabled)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_app_lock_status")
            )
            Text(
                text = stringResource(
                    R.string.firewall_settings_app_lock_biometric,
                    if (appLockBiometricAvailable) stringResource(R.string.firewall_settings_available)
                    else stringResource(R.string.firewall_settings_unavailable)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showAreaToggles) {
            SettingsCardDivider()
            CompactSwitchRow(
                title = "App lock",
                summary = "Require biometric or device credential on launch or resume",
                checked = biometricAppLock,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                onCheckedChange = { value ->
                    if (value && !appLockBiometricAvailable) return@CompactSwitchRow
                    onAppLockStateChange(value)
                    BiometricAreaSettings.setProtected(context, "app_lock", value)
                    onAppLockChanged(value)
                },
                testTag = "biometric_area_app_lock"
            )
            SettingsCardDivider()
            CompactSwitchRow(
                title = "Settings import",
                summary = "Require verification before applying imported settings",
                checked = biometricSettingsImport,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_import),
                onCheckedChange = { value ->
                    onSettingsImportChange(value)
                    BiometricAreaSettings.setProtected(context, "settings_import", value)
                },
                testTag = "biometric_area_settings_import"
            )
            SettingsCardDivider()
            CompactSwitchRow(
                title = "Backup export",
                summary = "Require verification before exporting encrypted backups",
                checked = biometricBackupExport,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                onCheckedChange = { value ->
                    onBackupExportChange(value)
                    BiometricAreaSettings.setProtected(context, "backup_export", value)
                },
                testTag = "biometric_area_backup_export"
            )
            SettingsCardDivider()
            CompactSwitchRow(
                title = "Backup import",
                summary = "Require verification before importing encrypted backups",
                checked = biometricBackupImport,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_import),
                onCheckedChange = { value ->
                    onBackupImportChange(value)
                    BiometricAreaSettings.setProtected(context, "backup_import", value)
                },
                testTag = "biometric_area_backup_import"
            )
        } else {
            SettingsCardDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Protected action scope",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "• App lock: Require biometric or device credential on launch or resume.\n" +
                        "• Settings import: Confirm before applying imported JSON settings.\n" +
                        "• Backup export: Confirm before saving encrypted .ngeb archives.\n" +
                        "• Backup import: Confirm before restoring encrypted .ngeb archives.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun BackupInlineSection(
    backupPassword: String,
    onBackupPasswordChange: (String) -> Unit,
    backupState: BackupUiState,
    pendingImportPayload: String?,
    pendingImportName: String,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportEncrypted: (String) -> Unit,
    onChooseEncryptedFile: () -> Unit,
    onDecryptAndRestore: (String, String) -> Unit,
    showJsonButtons: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_backup_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showJsonButtons) {
            Text(
                text = stringResource(R.string.firewall_settings_app_backup_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportJson,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_export_json_button")
                ) {
                    Text(
                        text = stringResource(R.string.firewall_settings_export),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onImportJson,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_import_json_button")
                ) {
                    Text(
                        text = stringResource(R.string.firewall_settings_import),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = stringResource(R.string.firewall_settings_file_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
        }

        Text(
            text = stringResource(R.string.firewall_settings_encrypted_backup_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedTextField(
            value = backupPassword,
            onValueChange = onBackupPasswordChange,
            label = { Text("Backup password") },
            placeholder = { Text("Min 8 characters") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("advanced_backup_password")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                    onExportEncrypted("netgate-backup-$stamp.ngeb")
                },
                enabled = backupPassword.length >= 8 && !backupState.isWorking,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("advanced_backup_export_button")
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_archive),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Export", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onChooseEncryptedFile,
                enabled = !backupState.isWorking,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("advanced_backup_choose_file_button")
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Choose File", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
        }
        Text(
            text = stringResource(R.string.firewall_settings_encrypted_backup_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (pendingImportPayload != null) {
            Text(
                text = "Selected: $pendingImportName",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { onDecryptAndRestore(pendingImportPayload, backupPassword) },
                enabled = backupPassword.isNotEmpty() && !backupState.isWorking,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                    contentDescription = null,
                    primaryColor = MaterialTheme.colorScheme.onPrimary,
                    secondaryColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.5f),
                    iconSize = 18.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Decrypt & Restore", maxLines = 1, softWrap = false)
            }
        }
        backupState.message?.let {
            Text(text = it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        backupState.error?.let {
            Text(text = it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        if (backupState.isWorking) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun DiagnosticsLogsInlineSection(
    vpnDpiLogsCount: Int,
    selfTestScheduleEnabled: Boolean,
    onSelfTestScheduleToggle: (Boolean) -> Unit,
    onOpenVpnDpiLogs: () -> Unit,
    onOpenSecurityAudit: () -> Unit,
    onOpenSelfTest: () -> Unit,
    onShareDiagnostics: () -> Unit,
    onDismiss: () -> Unit
) {
    val securityAuditEvents by SecurityEventLog.eventsFlow.collectAsState(initial = SecurityEventLog.snapshot())
    val securityAuditCount = securityAuditEvents.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_diagnostics_logs_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.firewall_settings_diagnostics_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilledTonalButton(
            onClick = {
                onDismiss()
                onOpenVpnDpiLogs()
            },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_open_vpn_dpi_logs_button")
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (vpnDpiLogsCount > 0) {
                    stringResource(R.string.firewall_settings_open_diagnostics_logs_count, vpnDpiLogsCount)
                } else {
                    stringResource(R.string.firewall_settings_open_diagnostics_logs)
                },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledTonalButton(
            onClick = {
                onDismiss()
                onOpenSecurityAudit()
            },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_security_audit_button")
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (securityAuditCount > 0) "Security Audit Log ($securityAuditCount)" else "Security Audit Log",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledTonalButton(
            onClick = onOpenSelfTest,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_open_self_test_button")
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.firewall_settings_run_self_test),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledTonalButton(
            onClick = onShareDiagnostics,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_share_diagnostics_button")
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_share),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.diagnostics_share_button),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.selftest_schedule_title),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.selftest_schedule_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            NetGateSwitch(
                checked = selfTestScheduleEnabled,
                onCheckedChange = onSelfTestScheduleToggle,
                compact = true,
                modifier = Modifier.testTag("settings_selftest_schedule_toggle")
            )
        }
    }
}

@Composable
internal fun ResetRulesInlineSection(
    onClearAllRules: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.firewall_settings_reset_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = {
                onClearAllRules()
                onDismiss()
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("clear_all_rules_button")
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_broom),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.firewall_settings_reset_title))
        }
    }
}

internal fun readBackupTextFromUri(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
}.getOrNull()
