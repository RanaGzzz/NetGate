package com.aistudio.netgate.ui.components

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.BackupUiState
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HapticFeedbackStrength
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.security.BiometricAreaSettings
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import io.eyram.iconsax.R as IconsaxR
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Directly visible Glass & Feel card on the Visual tab — zero buried accordions for core glass tuning.
 */
@Composable
internal fun VisualGlassAndFeelCard(
    preferences: FirewallPreferencesState,
    onBlurStyleChange: (BlurEngineStyle) -> Unit,
    onBlurIntensityChange: (Float) -> Unit,
    onToggleBlurAnimation: (Boolean) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onVisualPerformancePriorityChange: (VisualPerformancePriority) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalNetGateHaptics.current
    val isDark = LocalIsDarkTheme.current
    val blurOn = preferences.blurEngineStyle != BlurEngineStyle.OFF
    var sliderDraft by remember { mutableFloatStateOf(preferences.blurIntensity.coerceIn(0.4f, 1.5f)) }
    LaunchedEffect(preferences.blurIntensity) {
        sliderDraft = preferences.blurIntensity.coerceIn(0.4f, 1.5f)
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (blurOn) EmeraldPrimary.copy(alpha = 0.24f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_glass_and_feel_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "GLASS & FEEL",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.05.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (blurOn) "Liquid Glass" else "Solid",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (blurOn) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NetGateSwitch(
                        checked = blurOn,
                        onCheckedChange = { enabled ->
                            haptics.performToggle(enabled)
                            onBlurStyleChange(if (enabled) BlurEngineStyle.LIQUID_GLASS else BlurEngineStyle.OFF)
                        },
                        compact = true,
                        modifier = Modifier.testTag("settings_quick_glass_switch")
                    )
                }
            }

            if (blurOn) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Blur Intensity",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(sliderDraft * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = EmeraldPrimary
                        )
                    }
                    Slider(
                        value = sliderDraft,
                        onValueChange = { next ->
                            val clamped = next.coerceIn(0.4f, 1.5f)
                            if (abs(clamped - sliderDraft) >= 0.03f) {
                                haptics.perform(NetGateHapticCue.SLIDER_STEP)
                            }
                            sliderDraft = clamped
                            onBlurIntensityChange(clamped)
                        },
                        valueRange = 0.4f..1.5f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_quick_blur_slider")
                    )
                }
            }

            // Quality segmented pills
            val qualityEntries = remember {
                listOf(
                    VisualPerformancePriority.AUTO to "Auto",
                    VisualPerformancePriority.BATTERY_EFFICIENCY to "Battery",
                    VisualPerformancePriority.BALANCED to "Balanced",
                    VisualPerformancePriority.VISUAL_QUALITY to "Ultra"
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f))
                    .border(
                        0.75.dp,
                        if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                        CircleShape
                    )
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                qualityEntries.forEach { (priority, shortLabel) ->
                    val isSelected = preferences.visualPerformancePriority == priority
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) EmeraldPrimary.copy(alpha = if (isDark) 0.24f else 0.18f)
                                else Color.Transparent
                            )
                            .clickable(role = Role.RadioButton) {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                onVisualPerformancePriorityChange(priority)
                            }
                            .semantics { selected = isSelected }
                            .testTag("settings_quick_quality_${priority.name.lowercase()}")
                    ) {
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.5.sp
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            SettingsGroupedDivider()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                DirectToggleLine(
                    title = "Dynamic Color",
                    checked = preferences.useDynamicColor,
                    onCheckedChange = {
                        haptics.performToggle(it)
                        onToggleDynamicColor(it)
                    },
                    testTag = "settings_quick_dynamic_color_switch"
                )
            }
            DirectToggleLine(
                title = "Blur Motion",
                checked = preferences.isBlurAnimationEnabled,
                onCheckedChange = {
                    haptics.performToggle(it)
                    onToggleBlurAnimation(it)
                },
                testTag = "settings_quick_blur_motion_switch"
            )
        }
    }
}

/**
 * Compact 2x2 Engine quick-switch bento tile with direct switch or status badge.
 */
@Composable
internal fun EngineQuickSwitchTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isActive: Boolean,
    showSwitch: Boolean,
    onToggle: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        enableBackdropBlur = true,
        borderAccent = if (isActive) accent.copy(alpha = 0.36f) else null,
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button) {
                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                if (showSwitch && onToggle != null) onToggle(!isActive) else onClick()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SettingsFrostedIconOrb(
                    icon = icon,
                    accent = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 36.dp,
                    iconSize = 18.dp,
                    active = isActive
                )
                if (showSwitch && onToggle != null) {
                    NetGateSwitch(
                        checked = isActive,
                        onCheckedChange = { next ->
                            haptics.performToggle(next)
                            onToggle(next)
                        },
                        compact = true
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.36f))
                    ) {
                        Text(
                            text = if (isActive) "Active" else "Open",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Direct App Visibility card (no buried drawer) for Engine tab.
 */
@Composable
internal fun EngineAppVisibilityCard(
    showSystemApps: Boolean,
    showOfflineApps: Boolean,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onToggleShowOfflineApps: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalNetGateHaptics.current
    SettingsGroupedCard(modifier = modifier.testTag("settings_app_visibility_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "APP VISIBILITY",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.05.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DirectToggleLine(
                title = stringResource(R.string.firewall_settings_show_system_apps_title),
                checked = showSystemApps,
                onCheckedChange = {
                    haptics.performToggle(it)
                    onToggleShowSystemApps(it)
                },
                testTag = "settings_show_system_apps_switch"
            )
            SettingsGroupedDivider()
            DirectToggleLine(
                title = stringResource(R.string.firewall_settings_show_offline_apps_title),
                checked = showOfflineApps,
                onCheckedChange = {
                    haptics.performToggle(it)
                    onToggleShowOfflineApps(it)
                },
                testTag = "settings_show_offline_apps_switch"
            )
        }
    }
}

/**
 * Directly visible Trusted Wi-Fi & Unknown Network drawer body when user taps Trusted Wi-Fi tile.
 */
@Composable
internal fun TrustedWifiInlineBody(
    advancedPreferences: AdvancedPreferencesState,
    currentWifiSsid: String?,
    onToggleAutoVpnUnknownWifi: (Boolean) -> Unit,
    onSetWifiTrusted: (String, Boolean) -> Unit
) {
    val haptics = LocalNetGateHaptics.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DirectToggleLine(
            title = "Connect on unknown Wi-Fi",
            checked = advancedPreferences.autoVpnOnUnknownWifi,
            onCheckedChange = {
                haptics.performToggle(it)
                onToggleAutoVpnUnknownWifi(it)
            },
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
        Text(
            text = if (advancedPreferences.trustedWifiSsids.isNotEmpty()) {
                "Trusted: " + advancedPreferences.trustedWifiSsids.joinToString(", ")
            } else {
                "No trusted Wi-Fi networks saved yet."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Un-buried App Lock card with direct master switch and scope chips + expandable full descriptions.
 */
@Composable
internal fun PrivacyAppLockDirectCard(
    context: Context,
    biometricAppLock: Boolean,
    biometricSettingsImport: Boolean,
    biometricBackupExport: Boolean,
    biometricBackupImport: Boolean,
    appLockBiometricAvailable: Boolean,
    advancedExpanded: Boolean,
    onToggleAdvanced: () -> Unit,
    onAppLockStateChange: (Boolean) -> Unit,
    onSettingsImportChange: (Boolean) -> Unit,
    onBackupExportChange: (Boolean) -> Unit,
    onBackupImportChange: (Boolean) -> Unit,
    onAppLockChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalNetGateHaptics.current

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (biometricAppLock) WarningAmber.copy(alpha = 0.34f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_app_lock_direct_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_app_lock_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SettingsFrostedIconOrb(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                        accent = if (biometricAppLock) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 38.dp,
                        iconSize = 19.dp,
                        active = biometricAppLock
                    )
                    Column {
                        Text(
                            text = "App Lock",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (appLockBiometricAvailable) "Biometrics ready" else "Biometrics unavailable",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (appLockBiometricAvailable) EmeraldPrimary else WarningAmber
                        )
                    }
                }
                NetGateSwitch(
                    checked = biometricAppLock,
                    onCheckedChange = { value ->
                        if (value && !appLockBiometricAvailable) return@NetGateSwitch
                        haptics.performToggle(value)
                        onAppLockStateChange(value)
                        BiometricAreaSettings.setProtected(context, "app_lock", value)
                        onAppLockChanged(value)
                    },
                    compact = true,
                    modifier = Modifier.testTag("biometric_area_app_lock")
                )
            }

            // Scope chips directly visible
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScopeToggleChip(
                    label = "Import",
                    selected = biometricSettingsImport,
                    onClick = {
                        val next = !biometricSettingsImport
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onSettingsImportChange(next)
                        BiometricAreaSettings.setProtected(context, "settings_import", next)
                    },
                    modifier = Modifier.weight(1f).testTag("biometric_area_settings_import")
                )
                ScopeToggleChip(
                    label = "Export",
                    selected = biometricBackupExport,
                    onClick = {
                        val next = !biometricBackupExport
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onBackupExportChange(next)
                        BiometricAreaSettings.setProtected(context, "backup_export", next)
                    },
                    modifier = Modifier.weight(1f).testTag("biometric_area_backup_export")
                )
                ScopeToggleChip(
                    label = "Restore",
                    selected = biometricBackupImport,
                    onClick = {
                        val next = !biometricBackupImport
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onBackupImportChange(next)
                        BiometricAreaSettings.setProtected(context, "backup_import", next)
                    },
                    modifier = Modifier.weight(1f).testTag("biometric_area_backup_import")
                )
            }

            AdvancedExpandTriggerRow(
                label = "Verification details",
                expanded = advancedExpanded,
                onClick = onToggleAdvanced
            )
        }
    }
}

/**
 * Un-buried Backup & Restore card with direct JSON pills and expandable AES-256 encrypted backup.
 */
@Composable
internal fun PrivacyBackupDirectCard(
    backupState: BackupUiState,
    encryptedExpanded: Boolean,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onToggleEncrypted: () -> Unit,
    modifier: Modifier = Modifier,
    encryptedContent: @Composable () -> Unit
) {
    val haptics = LocalNetGateHaptics.current
    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_backup_direct_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsFrostedIconOrb(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cloud),
                    accent = WifiAccent,
                    size = 38.dp,
                    iconSize = 19.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Backup & Restore",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (backupState.isWorking) "Working…" else "JSON export or AES-256 encrypted",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onExportJson()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("settings_export_json_button")
                ) {
                    Text("Export JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onImportJson()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("settings_import_json_button")
                ) {
                    Text("Import", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            FilledTonalButton(
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onToggleEncrypted()
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .testTag("settings_backup_header")
            ) {
                Text(
                    text = if (encryptedExpanded) "Hide AES-256 Encrypted Backup" else "AES-256 Encrypted Backup ›",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            encryptedContent()
        }
    }
}

/**
 * Un-buried Haptics & Feel card with direct strength pills, Test button, AND expandable granular cues.
 */
@Composable
internal fun SystemHapticsDirectCard(
    preferences: FirewallPreferencesState,
    advancedExpanded: Boolean,
    onToggleHapticsEnabled: (Boolean) -> Unit,
    onStrengthChange: (HapticFeedbackStrength) -> Unit,
    onToggleAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
    advancedContent: @Composable () -> Unit
) {
    val haptics = LocalNetGateHaptics.current
    val isDark = LocalIsDarkTheme.current
    val isActivelyEnabled = preferences.hapticFeedbackEnabled &&
        preferences.hapticFeedbackStrength != HapticFeedbackStrength.OFF

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (isActivelyEnabled) EmeraldPrimary.copy(alpha = 0.24f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_haptics_direct_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsFrostedIconOrb(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_volume_high),
                        accent = if (isActivelyEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 36.dp,
                        iconSize = 18.dp,
                        active = isActivelyEnabled
                    )
                    Text(
                        text = "Haptics & Feel",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                NetGateSwitch(
                    checked = preferences.hapticFeedbackEnabled,
                    onCheckedChange = {
                        haptics.performToggle(it)
                        onToggleHapticsEnabled(it)
                    },
                    compact = true,
                    modifier = Modifier.testTag("settings_haptics_master_switch")
                )
            }

            // Direct 4-level strength capsule + Test pulse button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f))
                    .border(
                        0.75.dp,
                        if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                        CircleShape
                    )
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                HapticFeedbackStrength.entries.forEach { strength ->
                    val isSelected = preferences.hapticFeedbackStrength == strength
                    val shortLabel = strength.title
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) EmeraldPrimary.copy(alpha = if (isDark) 0.24f else 0.18f)
                                else Color.Transparent
                            )
                            .clickable(role = Role.RadioButton) {
                                onStrengthChange(strength)
                            }
                            .semantics { selected = isSelected }
                            .testTag("settings_quick_haptic_${strength.name.lowercase()}")
                    ) {
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.5.sp
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AdvancedExpandTriggerRow(
                    label = "Per-cue & advanced haptics",
                    expanded = advancedExpanded,
                    onClick = onToggleAdvanced,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_open_haptics")
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        haptics.perform(NetGateHapticCue.FIREWALL_POWER, ignoreMasterToggleForPreview = true)
                    },
                    enabled = isActivelyEnabled,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = "Test",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            advancedContent()
        }
    }
}

/**
 * Un-buried Power & Recents card with direct switches + live Battery status + expandable details.
 */
@Composable
internal fun SystemPowerDirectCard(
    context: Context,
    preferences: FirewallPreferencesState,
    isIgnoringBatteryOptimizations: Boolean,
    advancedExpanded: Boolean,
    onToggleLowPowerMode: (Boolean) -> Unit,
    onToggleExcludeFromRecents: (Boolean) -> Unit,
    onToggleAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
    advancedContent: @Composable () -> Unit
) {
    val haptics = LocalNetGateHaptics.current
    val batteryColor = if (isIgnoringBatteryOptimizations) EmeraldPrimary else WarningAmber

    SettingsGroupedCard(modifier = modifier.testTag("settings_power_direct_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "POWER & RECENTS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.05.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DirectToggleLine(
                title = "Low Power Mode",
                checked = preferences.lowPowerMode,
                onCheckedChange = {
                    haptics.performToggle(it)
                    onToggleLowPowerMode(it)
                },
                testTag = "settings_quick_low_power_switch"
            )
            SettingsGroupedDivider()
            DirectToggleLine(
                title = "Exclude from Recents",
                checked = preferences.excludeFromRecents,
                onCheckedChange = {
                    haptics.performToggle(it)
                    onToggleExcludeFromRecents(it)
                },
                testTag = "settings_quick_exclude_recents_switch"
            )
            SettingsGroupedDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) {
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        BackgroundPowerHelper.requestIgnoreBatteryOptimizations(context)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Battery",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isIgnoringBatteryOptimizations) "Unrestricted" else "Restricted • Fix ›",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = batteryColor
                )
            }
            AdvancedExpandTriggerRow(
                label = "More background & status options",
                expanded = advancedExpanded,
                onClick = onToggleAdvanced,
                modifier = Modifier.testTag("settings_open_background_system")
            )
            advancedContent()
        }
    }
}

@Composable
private fun DirectToggleLine(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        NetGateSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            compact = true,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ScopeToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val bg by animateColorAsState(
        targetValue = if (selected) EmeraldPrimary.copy(alpha = if (isDark) 0.20f else 0.14f)
        else if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f),
        label = "scopeChipBg_$label"
    )
    val border by animateColorAsState(
        targetValue = if (selected) EmeraldPrimary.copy(alpha = 0.56f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        label = "scopeChipBorder_$label"
    )
    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(0.85.dp, border),
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (selected) "✓ $label" else label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp
                ),
                color = if (selected) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun AdvancedExpandTriggerRow(
    label: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "advExpandChevron_$label"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        IconsaxTwoToneIcon(
            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
            contentDescription = null,
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            iconSize = 15.dp,
            modifier = Modifier
                .size(15.dp)
                .rotate(rotation)
        )
    }
}

internal fun openSystemVpnSettings(context: Context) {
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
}
