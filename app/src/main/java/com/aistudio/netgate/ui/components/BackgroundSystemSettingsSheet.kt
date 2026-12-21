package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.service.NetworkMonitorService
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber

/**
 * Inline Background & System controls rendered inside the Background & System [SettingsAccordionCard]
 * on the main Settings list (no separate full-page drill-down).
 */
@Composable
fun BackgroundSystemSettingsAccordionBody(
    context: Context,
    preferences: FirewallPreferencesState,
    isIgnoringBatteryOptimizations: Boolean,
    onToggleStatusBarSpeed: (Boolean) -> Unit,
    onToggleExcludeFromRecents: (Boolean) -> Unit,
    onSelectStatusBarStyle: (StatusBarSpeedStyle) -> Unit = {},
    onToggleShowDailyUsage: (Boolean) -> Unit = {},
    onToggleLowPowerMode: (Boolean) -> Unit = {},
    onToggleIncludeBetaUpdates: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var statusBarSpeedExpanded by rememberSaveable { mutableStateOf(false) }
    var excludeRecentsExpanded by rememberSaveable { mutableStateOf(false) }
    var batteryExpanded by rememberSaveable { mutableStateOf(false) }
    var lowPowerExpanded by rememberSaveable { mutableStateOf(false) }
    var updateChannelExpanded by rememberSaveable { mutableStateOf(false) }

    var notificationsBlocked by remember {
        mutableStateOf(NetworkMonitorService.areNotificationsBlocked(context))
    }
    var channelTooLow by remember {
        mutableStateOf(NetworkMonitorService.isChannelImportanceTooLow(context))
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsBlocked = NetworkMonitorService.areNotificationsBlocked(context)
        channelTooLow = NetworkMonitorService.isChannelImportanceTooLow(context)
    }
    LaunchedEffect(preferences.isStatusBarSpeedEnabled) {
        if (preferences.isStatusBarSpeedEnabled) {
            NetworkMonitorService.ensureNotificationChannel(context)
        }
        notificationsBlocked = NetworkMonitorService.areNotificationsBlocked(context)
        channelTooLow = NetworkMonitorService.isChannelImportanceTooLow(context)
    }

    val batteryAccent = if (isIgnoringBatteryOptimizations) EmeraldPrimary else WarningAmber

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("background_system_settings_view"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SettingsAccordionCard(
            title = "Status Bar Speed Icon",
            summary = "Live upload/download speed & daily usage",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_notification),
            iconAccent = if (preferences.isStatusBarSpeedEnabled && !notificationsBlocked && !channelTooLow) {
                MaterialTheme.colorScheme.primary
            } else if (preferences.isStatusBarSpeedEnabled) {
                WarningAmber
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            statusLabel = when {
                !preferences.isStatusBarSpeedEnabled -> "Off"
                notificationsBlocked || channelTooLow -> "Needs Perm"
                else -> "Active"
            },
            statusAccent = when {
                !preferences.isStatusBarSpeedEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                notificationsBlocked || channelTooLow -> WarningAmber
                else -> EmeraldPrimary
            },
            expanded = statusBarSpeedExpanded,
            onToggleExpand = { statusBarSpeedExpanded = !statusBarSpeedExpanded },
            modifier = Modifier.testTag("settings_status_bar_speed_card"),
            headerModifier = Modifier.testTag("settings_status_bar_speed_header")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Pins a persistent notification showing live Rx/Tx transfer speed and daily mobile/Wi-Fi usage totals in the status bar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleStatusBarSpeed(!preferences.isStatusBarSpeedEnabled) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Show live speed icon",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    NetGateSwitch(
                        checked = preferences.isStatusBarSpeedEnabled,
                        onCheckedChange = null,
                        compact = true,
                        modifier = Modifier.testTag("settings_status_bar_speed_switch")
                    )
                }

                if (preferences.isStatusBarSpeedEnabled && (notificationsBlocked || channelTooLow)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WarningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_status_bar_permission_warning")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2),
                                    contentDescription = null,
                iconSize = 18.dp,
                                    primaryColor = WarningAmber, secondaryColor = WarningAmber.copy(alpha = 0.5f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (channelTooLow) {
                                        "Speed icon channel is set to Silent/Low — Android hides status bar icons below Default importance."
                                    } else {
                                        "Notifications are disabled for NetGate — allow notifications so the speed icon appears in the status bar."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            FilledTonalButton(
                                onClick = { openStatusBarNotificationSettings(context, channelTooLow) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_status_bar_fix_notif_button")
                            ) {
                                Text(
                                    text = "Open Notification Settings",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (preferences.isStatusBarSpeedEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f))

                    Text(
                        text = "Status Bar Icon Style",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val speedStyles = StatusBarSpeedStyle.entries
                    GlassChipFlowGroup(
                        items = speedStyles.map { style ->
                            GlassTabItem(
                                label = style.title,
                                testTag = "settings_status_bar_style_${style.name.lowercase()}"
                            )
                        },
                        selectedIndex = speedStyles.indexOf(preferences.statusBarSpeedStyle).takeIf { it >= 0 },
                        onSelect = { index -> onSelectStatusBarStyle(speedStyles[index]) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleShowDailyUsage(!preferences.showStatusBarDailyUsage) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show Today's Total in Notification",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (preferences.showStatusBarDailyUsage) {
                                    "Displays today's Wi-Fi + Mobile Rx/Tx totals"
                                } else {
                                    "Displays current session Rx/Tx totals"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        NetGateSwitch(
                            checked = preferences.showStatusBarDailyUsage,
                            onCheckedChange = onToggleShowDailyUsage,
                            compact = true,
                            modifier = Modifier.testTag("settings_status_bar_daily_usage_switch")
                        )
                    }
                }
            }
        }

        SettingsAccordionCard(
            title = "Low Power Mode",
            summary = "Fewer telemetry wakeups for long sessions",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_charging),
            iconAccent = if (preferences.lowPowerMode) {
                EmeraldPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            statusLabel = if (preferences.lowPowerMode) "On" else "Off",
            statusAccent = if (preferences.lowPowerMode) {
                EmeraldPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            expanded = lowPowerExpanded,
            onToggleExpand = { lowPowerExpanded = !lowPowerExpanded },
            modifier = Modifier.testTag("settings_low_power_card"),
            headerModifier = Modifier.testTag("settings_low_power_header")
        ) {
            AccordionToggleBody(
                description = "Samples live speed every 5 seconds instead of every second and rebuilds " +
                    "the status-bar icon less often. Blocking, DNS filtering and the firewall are " +
                    "unaffected; only the live readouts become coarser.",
                toggleLabel = "Reduce telemetry refresh",
                checked = preferences.lowPowerMode,
                onCheckedChange = onToggleLowPowerMode,
                switchTestTag = "settings_low_power_switch"
            )
        }

        SettingsAccordionCard(
            title = "Update Channel",
            summary = if (preferences.includeBetaUpdates) "Stable and pre-release builds" else "Stable releases only",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
            iconAccent = if (preferences.includeBetaUpdates) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            statusLabel = if (preferences.includeBetaUpdates) "Beta" else "Stable",
            statusAccent = if (preferences.includeBetaUpdates) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            expanded = updateChannelExpanded,
            onToggleExpand = { updateChannelExpanded = !updateChannelExpanded },
            modifier = Modifier.testTag("settings_update_channel_card"),
            headerModifier = Modifier.testTag("settings_update_channel_header")
        ) {
            AccordionToggleBody(
                description = "GitHub's latest-release endpoint never returns pre-releases, so beta " +
                    "builds like 3.10-beta.1 are only offered here when this is on.",
                toggleLabel = "Include pre-release builds",
                checked = preferences.includeBetaUpdates,
                onCheckedChange = onToggleIncludeBetaUpdates,
                switchTestTag = "settings_update_channel_switch"
            )
        }

        SettingsAccordionCard(
            title = "Exclude from Recents",
            summary = "Hide NetGate from Android Recent Apps",
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_eye_slash),
            iconAccent = if (preferences.excludeFromRecents) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            statusLabel = if (preferences.excludeFromRecents) "Hidden" else "Visible",
            statusAccent = if (preferences.excludeFromRecents) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            expanded = excludeRecentsExpanded,
            onToggleExpand = { excludeRecentsExpanded = !excludeRecentsExpanded },
            modifier = Modifier.testTag("settings_exclude_from_recents_card"),
            headerModifier = Modifier.testTag("settings_exclude_from_recents_header")
        ) {
            AccordionToggleBody(
                description = "Hides the NetGate preview card from Android's Recent Apps overview switcher while background firewall protection continues running.",
                toggleLabel = "Hide from Recent Apps",
                checked = preferences.excludeFromRecents,
                onCheckedChange = onToggleExcludeFromRecents,
                switchTestTag = "settings_exclude_from_recents_switch"
            )
        }

        SettingsAccordionCard(
            title = "Background & Battery",
            summary = if (isIgnoringBatteryOptimizations) {
                "Unrestricted background execution"
            } else {
                "Battery Saver may pause VPN or speed icon"
            },
            icon = if (isIgnoringBatteryOptimizations) {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
            } else {
                ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_charging)
            },
            iconAccent = batteryAccent,
            borderAccent = batteryAccent.copy(alpha = 0.45f),
            statusLabel = if (isIgnoringBatteryOptimizations) "Allowed" else "Restricted",
            statusAccent = batteryAccent,
            statusModifier = Modifier.testTag("settings_battery_status_badge"),
            expanded = batteryExpanded,
            onToggleExpand = { batteryExpanded = !batteryExpanded },
            modifier = Modifier.testTag("settings_battery_saver_card"),
            headerModifier = Modifier.testTag("settings_battery_saver_header")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isIgnoringBatteryOptimizations) {
                        "Unrestricted — Firewall, Status Bar Speed Icon & Hotspot Proxy stay alive reliably in the background."
                    } else {
                        "Allow NetGate to run unrestricted in background so Android Battery Saver cannot pause the speed icon or VPN."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = {
                        val result = BackgroundPowerHelper.openBatteryOptimizationSettings(context)
                        if (result == BackgroundPowerHelper.BatterySettingsOpenResult.FAILED) {
                            android.widget.Toast.makeText(
                                context,
                                "Could not open battery settings. Open Settings > Apps > NetGate > Battery manually.",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_battery_optimization_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_charging),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isIgnoringBatteryOptimizations) {
                            "Manage Battery Optimization"
                        } else {
                            "Allow Unrestricted Background"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AccordionToggleBody(
    description: String,
    toggleLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = toggleLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            NetGateSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                compact = true,
                modifier = Modifier.testTag(switchTestTag)
            )
        }
    }
}

private fun openStatusBarNotificationSettings(context: Context, openChannelSettings: Boolean) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        if (openChannelSettings) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, NetworkMonitorService.CHANNEL_ID)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    } else {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
    if (!opened) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching { context.startActivity(fallback) }
    }
}
