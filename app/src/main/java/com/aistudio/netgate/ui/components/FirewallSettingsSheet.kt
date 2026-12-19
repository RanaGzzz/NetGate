package com.aistudio.netgate.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AppIconStyle
import com.aistudio.netgate.data.model.AppUpdateStatus
import com.aistudio.netgate.data.model.AppUpdateUiState
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.BackupUiState
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HapticFeedbackStrength
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.security.BiometricAreaSettings
import com.aistudio.netgate.security.BiometricLockController
import com.aistudio.netgate.security.SecurityEventLog
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirewallSettingsSheet(
    preferences: FirewallPreferencesState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onThemeStyleChange: (NetGateThemeStyle) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit,
    onBlurStyleChange: (BlurEngineStyle) -> Unit,
    onBlurIntensityChange: (Float) -> Unit = {},
    onToggleBlurAnimation: (Boolean) -> Unit,
    onVisualPerformancePriorityChange: (VisualPerformancePriority) -> Unit = {},
    onOpenBackgroundAnimation: () -> Unit = {},
    onAppIconChange: (AppIconStyle) -> Unit = {},
    onToggleHapticsEnabled: (Boolean) -> Unit = {},
    onHapticStrengthChange: (HapticFeedbackStrength) -> Unit = {},
    onToggleNavHaptics: (Boolean) -> Unit = {},
    onToggleControlsHaptics: (Boolean) -> Unit = {},
    onToggleAlertsHaptics: (Boolean) -> Unit = {},
    onToggleCardTouchHaptics: (Boolean) -> Unit = {},
    onReplayStartupAnimation: () -> Unit = {},
    onToggleShowSystemApps: (Boolean) -> Unit,
    onToggleShowOfflineApps: (Boolean) -> Unit,
    onToggleStatusBarSpeed: (Boolean) -> Unit,
    onToggleDeepMonitor: (Boolean) -> Unit,
    onToggleFirewallPriority: (Boolean) -> Unit = {},
    onToggleExcludeFromRecents: (Boolean) -> Unit = {},
    onSelectStatusBarStyle: (com.aistudio.netgate.data.model.StatusBarSpeedStyle) -> Unit = {},
    onToggleShowDailyUsage: (Boolean) -> Unit = {},
    onToggleLowPowerMode: (Boolean) -> Unit = {},
    onToggleIncludeBetaUpdates: (Boolean) -> Unit = {},
    appUpdateState: AppUpdateUiState = AppUpdateUiState(
        currentVersionName = BuildConfig.VERSION_NAME,
        currentVersionCode = BuildConfig.VERSION_CODE
    ),
    vpnDpiLogsCount: Int = 0,
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onOpenAdvancedProtection: () -> Unit = {},
    advancedPreferences: AdvancedPreferencesState = AdvancedPreferencesState(),
    currentWifiSsid: String? = null,
    onToggleAutoReconnect: (Boolean) -> Unit = {},
    onToggleAutoVpnUnknownWifi: (Boolean) -> Unit = {},
    onSetWifiTrusted: (String, Boolean) -> Unit = { _, _ -> },
    onOpenChangelog: () -> Unit = {},
    onOpenVpnDpiLogs: () -> Unit = {},
    onExportSettings: (Uri) -> Unit = {},
    onImportSettings: (Uri) -> Unit = {},
    backupState: BackupUiState = BackupUiState(),
    onExportBackup: (String) -> Unit = {},
    onImportBackup: (String, String) -> Unit = { _, _ -> },
    onClearBackupState: () -> Unit = {},
    onOpenSecurityAudit: () -> Unit = {},
    onOpenSelfTest: () -> Unit = {},
    onShareDiagnostics: () -> Unit = {},
    selfTestScheduleEnabled: Boolean = false,
    onSelfTestScheduleToggle: (Boolean) -> Unit = {},
    onClearAllRules: () -> Unit,
    onAppLockChanged: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var biometricAppLock by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "app_lock")) }
    var biometricSettingsImport by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "settings_import")) }
    var biometricBackupExport by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "backup_export")) }
    var biometricBackupImport by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "backup_import")) }
    val appLockBiometricAvailable = remember(context) { BiometricLockController.isAvailable(context) }
    var isIgnoringBatteryOptimizations by remember {
        mutableStateOf(BackgroundPowerHelper.isIgnoringBatteryOptimizations(context))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isIgnoringBatteryOptimizations = BackgroundPowerHelper.isIgnoringBatteryOptimizations(context)
    }

    var appearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var hapticsExpanded by rememberSaveable { mutableStateOf(false) }
    var backgroundSystemExpanded by rememberSaveable { mutableStateOf(false) }
    var monitorExpanded by rememberSaveable { mutableStateOf(false) }
    var priorityExpanded by rememberSaveable { mutableStateOf(false) }
    var architectureExpanded by rememberSaveable { mutableStateOf(false) }
    var logsExpanded by rememberSaveable { mutableStateOf(false) }
    var protectionExpanded by rememberSaveable { mutableStateOf(false) }
    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var appLockExpanded by rememberSaveable { mutableStateOf(false) }
    var aboutExpanded by rememberSaveable {
        mutableStateOf(appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE)
    }
    var resetExpanded by rememberSaveable { mutableStateOf(false) }
    var alwaysOnExpanded by rememberSaveable { mutableStateOf(false) }

    var backupPassword by remember { mutableStateOf("") }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportPayload by remember { mutableStateOf<String?>(null) }
    var pendingImportName by rememberSaveable { mutableStateOf("") }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportSettings(uri) }
    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportSettings(uri) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingExportUri = uri
            onExportBackup(backupPassword)
        }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportPayload = readBackupTextFromUri(context, uri)
            pendingImportName = uri.lastPathSegment?.substringAfterLast('/') ?: "backup"
        }
    }

    LaunchedEffect(backupState.exportPayload, pendingExportUri) {
        val payload = backupState.exportPayload
        val uri = pendingExportUri
        if (payload != null && uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                }
            }
            pendingExportUri = null
            onClearBackupState()
        }
    }

    LaunchedEffect(appUpdateState.status) {
        if (appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE) {
            aboutExpanded = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = frostedSheetScrimColor(),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("firewall_settings_sheet")
            ) {
                FrostedSheetDragHandle()
                // Sheet Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.firewall_settings_sheet_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.firewall_settings_sheet_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SettingsStatusPill(
                        label = stringResource(R.string.firewall_settings_version_prefix, BuildConfig.VERSION_NAME),
                        accent = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // ─────────────────────────────────────────────────────────────
                // SECTION 1: PERSONALIZATION & SYSTEM MENUS
                // ─────────────────────────────────────────────────────────────
                SettingsSectionHeader(
                    title = stringResource(R.string.firewall_settings_section_personalization),
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_color_swatch)
                )

                SettingsAccordionCard(
                    title = stringResource(R.string.firewall_settings_appearance_title),
                    summary = stringResource(
                        R.string.firewall_settings_appearance_summary,
                        preferences.themeMode.label,
                        preferences.themeStyle.title,
                        preferences.blurEngineStyle.title
                    ),
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_color_swatch),
                    statusLabel = preferences.themeStyle.badgeLabel,
                    expanded = appearanceExpanded,
                    onToggleExpand = { appearanceExpanded = !appearanceExpanded },
                    modifier = Modifier.testTag("settings_appearance_card"),
                    headerModifier = Modifier.testTag("settings_open_appearance")
                ) {
                    AppearanceSettingsAccordionBody(
                        preferences = preferences,
                        onThemeModeChange = onThemeModeChange,
                        onThemeStyleChange = onThemeStyleChange,
                        onToggleDynamicColor = onToggleDynamicColor,
                        onBlurStyleChange = onBlurStyleChange,
                        onBlurIntensityChange = onBlurIntensityChange,
                        onToggleBlurAnimation = onToggleBlurAnimation,
                        onVisualPerformancePriorityChange = onVisualPerformancePriorityChange,
                        onOpenBackgroundAnimation = onOpenBackgroundAnimation,
                        onAppIconChange = onAppIconChange
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                val hapticsActive = preferences.hapticFeedbackEnabled &&
                    preferences.hapticFeedbackStrength != HapticFeedbackStrength.OFF
                SettingsAccordionCard(
                    title = stringResource(R.string.firewall_settings_haptic_title),
                    summary = if (hapticsActive) {
                        stringResource(
                            R.string.firewall_settings_haptic_summary_active,
                            preferences.hapticFeedbackStrength.title
                        )
                    } else {
                        stringResource(R.string.firewall_settings_haptic_summary_muted)
                    },
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_volume_high),
                    iconAccent = if (hapticsActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    statusLabel = if (hapticsActive) {
                        preferences.hapticFeedbackStrength.title
                    } else {
                        stringResource(R.string.firewall_settings_off)
                    },
                    statusAccent = if (hapticsActive) {
                        EmeraldPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    expanded = hapticsExpanded,
                    onToggleExpand = { hapticsExpanded = !hapticsExpanded },
                    modifier = Modifier.testTag("settings_haptic_card"),
                    headerModifier = Modifier.testTag("settings_open_haptics")
                ) {
                    HapticSettingsAccordionBody(
                        preferences = preferences,
                        onToggleHapticsEnabled = onToggleHapticsEnabled,
                        onStrengthChange = onHapticStrengthChange,
                        onToggleNavHaptics = onToggleNavHaptics,
                        onToggleControlsHaptics = onToggleControlsHaptics,
                        onToggleAlertsHaptics = onToggleAlertsHaptics,
                        onToggleCardTouchHaptics = onToggleCardTouchHaptics
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                val systemActiveCount = listOf(
                    preferences.isStatusBarSpeedEnabled,
                    preferences.excludeFromRecents,
                    isIgnoringBatteryOptimizations
                ).count { it }
                SettingsAccordionCard(
                    title = stringResource(R.string.firewall_settings_background_system_title),
                    summary = stringResource(R.string.firewall_settings_background_system_summary),
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                    iconAccent = if (isIgnoringBatteryOptimizations) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        WarningAmber
                    },
                    statusLabel = stringResource(R.string.firewall_settings_system_active_count, systemActiveCount),
                    statusAccent = if (isIgnoringBatteryOptimizations) {
                        EmeraldPrimary
                    } else {
                        WarningAmber
                    },
                    expanded = backgroundSystemExpanded,
                    onToggleExpand = { backgroundSystemExpanded = !backgroundSystemExpanded },
                    modifier = Modifier.testTag("settings_background_system_card"),
                    headerModifier = Modifier.testTag("settings_open_background_system")
                ) {
                    BackgroundSystemSettingsAccordionBody(
                        context = context,
                        preferences = preferences,
                        isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                        onToggleStatusBarSpeed = onToggleStatusBarSpeed,
                        onToggleExcludeFromRecents = onToggleExcludeFromRecents,
                        onSelectStatusBarStyle = onSelectStatusBarStyle,
                        onToggleShowDailyUsage = onToggleShowDailyUsage,
                        onToggleLowPowerMode = onToggleLowPowerMode,
                        onToggleIncludeBetaUpdates = onToggleIncludeBetaUpdates
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                            // ─────────────────────────────────────────────────────────────
                            // SECTION 2: FIREWALL & MONITORING
                            // ─────────────────────────────────────────────────────────────
                            SettingsSectionHeader(
                                title = stringResource(R.string.firewall_settings_section_firewall_monitoring),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield)
                            )

                            val enabledMonitorCount = listOf(
                                preferences.showSystemApps,
                                preferences.showOfflineApps,
                                preferences.isDeepMonitorEnabled
                            ).count { it }
                            val monitorSummaryParts = buildList {
                                if (preferences.showSystemApps) {
                                    add(stringResource(R.string.firewall_settings_monitor_item_system))
                                }
                                if (preferences.showOfflineApps) {
                                    add(stringResource(R.string.firewall_settings_monitor_item_offline))
                                }
                                if (preferences.isDeepMonitorEnabled) {
                                    add(stringResource(R.string.firewall_settings_monitor_item_deep))
                                }
                            }
                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_app_visibility_title),
                                summary = if (monitorSummaryParts.isEmpty()) {
                                    stringResource(R.string.firewall_settings_app_visibility_summary_off)
                                } else {
                                    stringResource(
                                        R.string.firewall_settings_app_visibility_summary_enabled,
                                        monitorSummaryParts.joinToString(" • ")
                                    )
                                },
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                                statusLabel = stringResource(
                                    R.string.firewall_settings_monitor_active_count,
                                    enabledMonitorCount
                                ),
                                statusAccent = if (enabledMonitorCount > 0) {
                                    EmeraldPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                expanded = monitorExpanded,
                                onToggleExpand = { monitorExpanded = !monitorExpanded },
                                modifier = Modifier.testTag("settings_firewall_monitor_card"),
                                headerModifier = Modifier.testTag("settings_firewall_monitor_header")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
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
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_blocking_priority_title),
                                summary = if (preferences.firewallPriority) {
                                    stringResource(R.string.firewall_settings_blocking_priority_summary_on)
                                } else {
                                    stringResource(R.string.firewall_settings_blocking_priority_summary_off)
                                },
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_text_block),
                                statusLabel = if (preferences.firewallPriority) {
                                    stringResource(R.string.firewall_settings_blocks_first)
                                } else {
                                    stringResource(R.string.firewall_settings_filters_first)
                                },
                                statusAccent = if (preferences.firewallPriority) {
                                    EmeraldPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                expanded = priorityExpanded,
                                onToggleExpand = { priorityExpanded = !priorityExpanded },
                                modifier = Modifier.testTag("settings_blocking_priority_card")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    CompactSwitchRow(
                                        title = stringResource(R.string.firewall_settings_block_before_filter_title),
                                        summary = stringResource(R.string.firewall_settings_block_before_filter_summary),
                                        expandedDescription = stringResource(R.string.firewall_settings_block_before_filter_description),
                                        checked = preferences.firewallPriority,
                                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_text_block),
                                        onCheckedChange = onToggleFirewallPriority,
                                        testTag = "settings_firewall_priority_switch"
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_always_on_title),
                                summary = stringResource(R.string.firewall_settings_always_on_summary),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                                expanded = alwaysOnExpanded,
                                onToggleExpand = { alwaysOnExpanded = !alwaysOnExpanded },
                                modifier = Modifier.testTag("settings_always_on_card"),
                                headerModifier = Modifier.testTag("settings_always_on_header")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                    Intent(Settings.ACTION_VPN_SETTINGS)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }.isSuccess
                                            if (!opened) {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Settings.ACTION_WIRELESS_SETTINGS)
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_banking_title),
                                summary = stringResource(R.string.firewall_settings_banking_summary),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify),
                                iconAccent = EmeraldPrimary,
                                tintColor = EmeraldPrimary.copy(alpha = 0.10f),
                                borderAccent = EmeraldPrimary.copy(alpha = 0.65f),
                                statusLabel = stringResource(R.string.firewall_settings_verified),
                                statusAccent = EmeraldPrimary,
                                expanded = architectureExpanded,
                                onToggleExpand = { architectureExpanded = !architectureExpanded },
                                modifier = Modifier.testTag("banking_safe_badge"),
                                headerModifier = Modifier.testTag("banking_safe_header")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.firewall_settings_banking_zero_accessibility),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = stringResource(R.string.firewall_settings_banking_local_sinkhole),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            // ─────────────────────────────────────────────────────────────
                            // SECTION 3: PROTECTION, LOGS & UPDATES
                            // ─────────────────────────────────────────────────────────────
                            SettingsSectionHeader(
                                title = stringResource(R.string.firewall_settings_section_protection_logs),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor)
                            )

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_diagnostics_title),
                                summary = stringResource(R.string.firewall_settings_diagnostics_summary),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor),
                                statusLabel = if (vpnDpiLogsCount > 0) {
                                    stringResource(R.string.firewall_settings_logs_count, vpnDpiLogsCount)
                                } else {
                                    stringResource(R.string.firewall_settings_live)
                                },
                                expanded = logsExpanded,
                                onToggleExpand = { logsExpanded = !logsExpanded },
                                modifier = Modifier.testTag("settings_diagnostics_logs_card"),
                                headerModifier = Modifier.testTag("settings_diagnostics_logs_header")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                stringResource(
                                                    R.string.firewall_settings_open_diagnostics_logs_count,
                                                    vpnDpiLogsCount
                                                )
                                            } else {
                                                stringResource(R.string.firewall_settings_open_diagnostics_logs)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val securityAuditEvents by SecurityEventLog.eventsFlow.collectAsState(initial = SecurityEventLog.snapshot())
                                    val securityAuditCount = securityAuditEvents.size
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
                                            text = if (securityAuditCount > 0) {
                                                "Security Audit Log ($securityAuditCount)"
                                            } else {
                                                "Security Audit Log"
                                            },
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
                                        NetGateSwitch(
                                            checked = selfTestScheduleEnabled,
                                            onCheckedChange = onSelfTestScheduleToggle,
                                            compact = true,
                                            modifier = Modifier.testTag("settings_selftest_schedule_toggle")
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_app_lock_title),
                                summary = stringResource(R.string.firewall_settings_app_lock_summary),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                                iconAccent = MaterialTheme.colorScheme.primary,
                                statusLabel = if (biometricAppLock) {
                                    stringResource(R.string.firewall_settings_enabled)
                                } else {
                                    stringResource(R.string.firewall_settings_disabled)
                                },
                                statusAccent = if (biometricAppLock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                expanded = appLockExpanded,
                                onToggleExpand = { appLockExpanded = !appLockExpanded },
                                modifier = Modifier.testTag("settings_app_lock"),
                                headerModifier = Modifier.testTag("settings_app_lock_header")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(0.dp)
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.firewall_settings_app_lock_status,
                                                if (biometricAppLock) {
                                                    stringResource(R.string.firewall_settings_enabled)
                                                } else {
                                                    stringResource(R.string.firewall_settings_disabled)
                                                }
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("settings_app_lock_status")
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.firewall_settings_app_lock_biometric,
                                                if (appLockBiometricAvailable) {
                                                    stringResource(R.string.firewall_settings_available)
                                                } else {
                                                    stringResource(R.string.firewall_settings_unavailable)
                                                }
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    SettingsCardDivider()
                                    CompactSwitchRow(
                                        title = "App lock",
                                        summary = "Require biometric or device credential to use NetGate after launch or resume",
                                        checked = biometricAppLock,
                                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                                        onCheckedChange = { value ->
                                            if (value && !appLockBiometricAvailable) return@CompactSwitchRow
                                            biometricAppLock = value
                                            BiometricAreaSettings.setProtected(context, "app_lock", value)
                                            onAppLockChanged(value)
                                        },
                                        testTag = "biometric_area_app_lock"
                                    )
                                    SettingsCardDivider()
                                    CompactSwitchRow(
                                        title = "Settings import",
                                        summary = "Require biometric/device credential before applying imported settings",
                                        checked = biometricSettingsImport,
                                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_import),
                                        onCheckedChange = { value ->
                                            biometricSettingsImport = value
                                            BiometricAreaSettings.setProtected(context, "settings_import", value)
                                        },
                                        testTag = "biometric_area_settings_import"
                                    )
                                    SettingsCardDivider()
                                    CompactSwitchRow(
                                        title = "Backup export",
                                        summary = "Require biometric/device credential before exporting encrypted backups",
                                        checked = biometricBackupExport,
                                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                                        onCheckedChange = { value ->
                                            biometricBackupExport = value
                                            BiometricAreaSettings.setProtected(context, "backup_export", value)
                                        },
                                        testTag = "biometric_area_backup_export"
                                    )
                                    SettingsCardDivider()
                                    CompactSwitchRow(
                                        title = "Backup import",
                                        summary = "Require biometric/device credential before importing encrypted backups",
                                        checked = biometricBackupImport,
                                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_import),
                                        onCheckedChange = { value ->
                                            biometricBackupImport = value
                                            BiometricAreaSettings.setProtected(context, "backup_import", value)
                                        },
                                        testTag = "biometric_area_backup_import"
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_advanced_title),
                                summary = stringResource(R.string.firewall_settings_advanced_summary),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                                iconAccent = MaterialTheme.colorScheme.secondary,
                                statusLabel = stringResource(R.string.firewall_settings_suite),
                                statusAccent = MaterialTheme.colorScheme.secondary,
                                expanded = protectionExpanded,
                                onToggleExpand = { protectionExpanded = !protectionExpanded },
                                modifier = Modifier.testTag("settings_advanced_protection_card"),
                                headerModifier = Modifier.testTag("settings_advanced_protection_header")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.firewall_settings_advanced_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            SettingsIconBadge(
                                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                                accent = if (advancedPreferences.autoReconnectEnabled) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Auto-Reconnect",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Retry the last profile after a drop or a Wi-Fi ↔ mobile switch",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        NetGateSwitch(
                                            checked = advancedPreferences.autoReconnectEnabled,
                                            onCheckedChange = onToggleAutoReconnect,
                                            compact = true,
                                            modifier = Modifier.testTag("advanced_auto_reconnect")
                                        )
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Start
                                    ) {
                                        IconsaxTwoToneIcon(
                                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                            contentDescription = null,
                iconSize = 24.dp,
                                            primaryColor = MaterialTheme.colorScheme.primary, secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "Trusted Wi-Fi Auto-VPN",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = currentWifiSsid ?: "Not connected to Wi-Fi",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            SettingsIconBadge(
                                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                                                accent = if (advancedPreferences.autoVpnOnUnknownWifi) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Connect on unknown Wi-Fi",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Automatically start the last VPN Hub profile on untrusted SSIDs",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        NetGateSwitch(
                                            checked = advancedPreferences.autoVpnOnUnknownWifi,
                                            onCheckedChange = onToggleAutoVpnUnknownWifi,
                                            compact = true,
                                            modifier = Modifier.testTag("advanced_auto_vpn_unknown")
                                        )
                                    }
                                    if (currentWifiSsid != null) {
                                        val isTrusted = advancedPreferences.trustedWifiSsids.any {
                                            it.equals(currentWifiSsid, ignoreCase = true)
                                        }
                                        OutlinedButton(
                                            onClick = { onSetWifiTrusted(currentWifiSsid, !isTrusted) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .align(Alignment.CenterHorizontally)
                                                .testTag("advanced_trust_current_wifi")
                                        ) {
                                            Text(
                                                if (isTrusted) {
                                                    "Mark \"$currentWifiSsid\" as untrusted"
                                                } else {
                                                    "Trust \"$currentWifiSsid\" (pause VPN)"
                                                }
                                            )
                                        }
                                    }
                                    if (advancedPreferences.trustedWifiSsids.isNotEmpty()) {
                                        Text(
                                            text = "Trusted: " + advancedPreferences.trustedWifiSsids.joinToString(", "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_backup_title),
                                summary = stringResource(R.string.firewall_settings_backup_summary),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_archive),
                                iconAccent = MaterialTheme.colorScheme.primary,
                                statusLabel = stringResource(R.string.firewall_settings_backup_badge),
                                statusAccent = MaterialTheme.colorScheme.primary,
                                expanded = backupExpanded,
                                onToggleExpand = { backupExpanded = !backupExpanded },
                                modifier = Modifier.testTag("settings_backup_card"),
                                headerModifier = Modifier.testTag("settings_backup_header")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // 1. App Backup (JSON)
                                    Text(
                                        text = stringResource(R.string.firewall_settings_app_backup_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                exportSettingsLauncher.launch("netgate-settings-${BuildConfig.VERSION_NAME}.json")
                                            },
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
                                            onClick = { importSettingsLauncher.launch(arrayOf("application/json")) },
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

                                    SettingsCardDivider()

                                    // 2. Encrypted Backup (AES-256)
                                    Text(
                                        text = stringResource(R.string.firewall_settings_encrypted_backup_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    OutlinedTextField(
                                        value = backupPassword,
                                        onValueChange = { backupPassword = it },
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                                createBackupLauncher.launch("netgate-backup-$stamp.ngeb")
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
                                            Text(
                                                text = "Export",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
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
                                            Text(
                                                text = "Choose File",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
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
                                            onClick = {
                                                pendingImportPayload?.let { payload ->
                                                    onImportBackup(payload, backupPassword)
                                                }
                                            },
                                            enabled = backupPassword.isNotEmpty() && !backupState.isWorking,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 18.dp, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Decrypt & Restore", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    backupState.message?.let {
                                        Text(
                                            text = it,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    backupState.error?.let {
                                        Text(
                                            text = it,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    if (backupState.isWorking) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // About & Updates Accordion Card
                            val updateAccent = when (appUpdateState.status) {
                                AppUpdateStatus.UPDATE_AVAILABLE -> EmeraldPrimary
                                AppUpdateStatus.UP_TO_DATE -> WifiAccent
                                AppUpdateStatus.ERROR -> BlockedRed
                                else -> MaterialTheme.colorScheme.primary
                            }
                            val updateBadgeLabel = when (appUpdateState.status) {
                                AppUpdateStatus.IDLE -> stringResource(
                                    R.string.firewall_settings_version_prefix,
                                    BuildConfig.VERSION_NAME
                                )
                                AppUpdateStatus.CHECKING -> stringResource(R.string.firewall_settings_checking)
                                AppUpdateStatus.UP_TO_DATE -> stringResource(R.string.firewall_settings_up_to_date)
                                AppUpdateStatus.UPDATE_AVAILABLE -> appUpdateState.latestRelease?.tagName.orEmpty()
                                    .ifBlank { stringResource(R.string.firewall_settings_update) }
                                AppUpdateStatus.ERROR -> stringResource(R.string.firewall_settings_check_failed)
                            }

                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_about_title),
                                summary = stringResource(
                                    R.string.firewall_settings_about_summary,
                                    BuildConfig.VERSION_NAME,
                                    BuildConfig.VERSION_CODE
                                ),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                iconAccent = updateAccent,
                                borderAccent = if (appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE) {
                                    EmeraldPrimary.copy(alpha = 0.6f)
                                } else {
                                    null
                                },
                                statusLabel = updateBadgeLabel,
                                statusAccent = updateAccent,
                                statusModifier = Modifier.testTag("settings_update_status_badge"),
                                summaryModifier = Modifier.testTag("settings_app_version"),
                                expanded = aboutExpanded,
                                onToggleExpand = { aboutExpanded = !aboutExpanded },
                                modifier = Modifier.testTag("settings_about_card"),
                                headerModifier = Modifier.testTag("settings_about_header")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    appUpdateState.latestRelease?.let { release ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = updateAccent.copy(alpha = 0.10f),
                                            border = BorderStroke(1.dp, updateAccent.copy(alpha = 0.28f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_latest_release_summary")
                                        ) {
                                            Column(modifier = Modifier.padding(6.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconsaxTwoToneIcon(
                                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_magic_star),
                                                        contentDescription = null,
                iconSize = 16.dp,
                                                        primaryColor = updateAccent, secondaryColor = updateAccent.copy(alpha = 0.5f),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = stringResource(
                                                            R.string.firewall_settings_release_title,
                                                            release.title,
                                                            release.tagName
                                                        ),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                val metaParts = buildList {
                                                    if (release.publishedAt.isNotBlank()) {
                                                        add(
                                                            stringResource(
                                                                R.string.firewall_settings_released_on,
                                                                release.publishedAt
                                                            )
                                                        )
                                                    }
                                                    if (!release.apkName.isNullOrBlank()) {
                                                        val size = if (release.apkSizeBytes > 0L) " (${formatDataBytes(release.apkSizeBytes)})" else ""
                                                        add("${release.apkName}$size")
                                                    }
                                                }
                                                if (metaParts.isNotEmpty()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = metaParts.joinToString(" • "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    appUpdateState.errorMessage?.let { err ->
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BlockedRed,
                                            modifier = Modifier.testTag("settings_update_error_text")
                                        )
                                    }

                                    if (appUpdateState.lastCheckedAtMs > 0L) {
                                        Text(
                                            text = stringResource(
                                                R.string.firewall_settings_last_checked,
                                                formatCheckedTime(appUpdateState.lastCheckedAtMs)
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = onCheckForUpdates,
                                            enabled = appUpdateState.status != AppUpdateStatus.CHECKING,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("settings_check_updates_button")
                                        ) {
                                            if (appUpdateState.status == AppUpdateStatus.CHECKING) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (appUpdateState.status == AppUpdateStatus.CHECKING) {
                                                    stringResource(R.string.firewall_settings_checking)
                                                } else {
                                                    stringResource(R.string.firewall_settings_check_updates)
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                onDismiss()
                                                onOpenChangelog()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("settings_open_changelog_button")
                                        ) {
                                            Icon(
                                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.firewall_settings_changelog),
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    appUpdateState.latestRelease?.let { release ->
                                        if (appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE) {
                                            Button(
                                                onClick = { openUrlInBrowser(context, release.preferredOpenUrl) },
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("settings_download_update_button")
                                            ) {
                                                Icon(
                                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (!release.apkName.isNullOrBlank()) {
                                                        stringResource(
                                                            R.string.firewall_settings_download_apk,
                                                            release.tagName
                                                        )
                                                    } else {
                                                        stringResource(
                                                            R.string.firewall_settings_open_release,
                                                            release.tagName
                                                        )
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (appUpdateState.canInstallDirectly) {
                                        Button(
                                            onClick = onDownloadUpdate,
                                            enabled = !appUpdateState.isDownloadingUpdate,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("settings_download_update")
                                        ) {
                                            Icon(
                                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                if (appUpdateState.isDownloadingUpdate) {
                                                    stringResource(
                                                        R.string.firewall_settings_downloading,
                                                        appUpdateState.downloadProgress
                                                    )
                                                } else {
                                                    stringResource(R.string.firewall_settings_download_install)
                                                }
                                            )
                                        }
                                    }

                                    SettingsCardDivider()

                                    buildIdentityText()?.let { identity ->
                                        Text(
                                            text = identity,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("settings_build_identity")
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { openRepository(context) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("settings_github_link")
                                    ) {
                                        Icon(
                                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.firewall_settings_github_repository),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Reset All App Rules Accordion Card
                            SettingsAccordionCard(
                                title = stringResource(R.string.firewall_settings_reset_title),
                                summary = stringResource(R.string.firewall_settings_reset_summary),
                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_broom),
                                iconAccent = MaterialTheme.colorScheme.error,
                                borderAccent = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                                statusLabel = stringResource(R.string.firewall_settings_reset_status),
                                statusAccent = MaterialTheme.colorScheme.error,
                                expanded = resetExpanded,
                                onToggleExpand = { resetExpanded = !resetExpanded },
                                modifier = Modifier.testTag("settings_reset_rules_card"),
                                headerModifier = Modifier.testTag("settings_reset_rules_header")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        }
        }
    }
}

private fun openRepository(context: Context) {
    openUrlInBrowser(context, "https://github.com/RanaGzzz/NetGate")
}

private fun openUrlInBrowser(context: Context, url: String) {
    val intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse(url)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun formatCheckedTime(millis: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
}

private fun buildIdentityText(): String? {
    val sha = BuildConfig.GIT_COMMIT_SHA.trim()
    val timestamp = BuildConfig.BUILD_TIMESTAMP.trim()
    val parts = buildList {
        if (sha.isNotEmpty()) add("commit ${sha.take(7)}")
        if (timestamp.length >= 16) add("built ${timestamp.substring(0, 16).replace('T', ' ')} UTC")
    }
    return if (parts.isEmpty()) null else parts.joinToString(" \u00b7 ")
}

private fun readBackupTextFromUri(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
}.getOrNull()
