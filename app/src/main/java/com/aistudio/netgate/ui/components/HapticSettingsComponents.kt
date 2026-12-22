package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HapticFeedbackStrength
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue

@Composable
fun HapticSettingsAccordionBody(
    preferences: FirewallPreferencesState,
    onToggleHapticsEnabled: (Boolean) -> Unit,
    onStrengthChange: (HapticFeedbackStrength) -> Unit,
    onToggleNavHaptics: (Boolean) -> Unit,
    onToggleControlsHaptics: (Boolean) -> Unit,
    onToggleAlertsHaptics: (Boolean) -> Unit,
    onToggleCardTouchHaptics: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalNetGateHaptics.current
    val isActivelyEnabled =
        preferences.hapticFeedbackEnabled && preferences.hapticFeedbackStrength != HapticFeedbackStrength.OFF

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("haptic_settings_body")
    ) {
        CompactSwitchRow(
            title = "Tactile Haptic Feedback",
            summary = "Mechanical pulses powered by Android haptic primitives",
            checked = preferences.hapticFeedbackEnabled,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_volume_high),
            onCheckedChange = onToggleHapticsEnabled,
            testTag = "settings_haptics_enabled_switch"
        )

        SettingsCardDivider()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Strength Profile",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (preferences.hapticFeedbackEnabled) {
                        preferences.hapticFeedbackStrength.title
                    } else {
                        "Muted"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("haptic_strength_active_label")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HapticFeedbackStrength.entries.chunked(2).forEach { rowEntries ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rowEntries.forEach { strength ->
                            GlassChipPill(
                                item = GlassTabItem(
                                    label = strength.title,
                                    testTag = "haptic_strength_${strength.name.lowercase()}"
                                ),
                                selected = preferences.hapticFeedbackStrength == strength,
                                onClick = {
                                    onStrengthChange(strength)
                                },
                                fillWidth = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowEntries.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Text(
                text = preferences.hapticFeedbackStrength.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FilledTonalButton(
                onClick = {
                    haptics.perform(NetGateHapticCue.FIREWALL_POWER, ignoreMasterToggleForPreview = true)
                },
                enabled = isActivelyEnabled,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_haptics_test_button")
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_volume_high),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isActivelyEnabled) {
                        "Test Haptic Pulse"
                    } else {
                        "Enable Haptics to Preview"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SettingsCardDivider()

        CompactSwitchRow(
            title = "Navigation & Tabs",
            summary = "Bottom bar tabs, segmented controls & chips",
            checked = preferences.hapticNavEnabled,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mouse),
            onCheckedChange = onToggleNavHaptics,
            testTag = "settings_haptics_nav_switch"
        )

        SettingsCardDivider()

        CompactSwitchRow(
            title = "Controls & Shield Switch",
            summary = "Firewall power switch, toggles, sliders & reorder",
            checked = preferences.hapticControlsEnabled,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
            onCheckedChange = onToggleControlsHaptics,
            testTag = "settings_haptics_controls_switch"
        )

        SettingsCardDivider()

        CompactSwitchRow(
            title = "Alerts & Confirmations",
            summary = "Completion cues and blocked action alerts",
            checked = preferences.hapticAlertsEnabled,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_notification),
            onCheckedChange = onToggleAlertsHaptics,
            testTag = "settings_haptics_alerts_switch"
        )

        SettingsCardDivider()

        CompactSwitchRow(
            title = "Card Touch Haptics",
            summary = "Tactile feedback when pressing interactive cards",
            checked = preferences.hapticCardTouchEnabled,
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mouse),
            onCheckedChange = onToggleCardTouchHaptics,
            testTag = "settings_haptics_card_touch_switch"
        )
    }
}
