package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.DataSpikeAlertState
import com.aistudio.netgate.data.model.DataUsageLimitPeriod
import com.aistudio.netgate.data.model.DataUsageLimitState
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.ui.theme.AuroraVioletGlow
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberObsidianGlassTokens
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WifiAccent
import kotlin.math.roundToInt

/**
 * Merged Card 4 for the redesigned Usage Overview page:
 * Combines Data Usage Limit and Data Spike Alerts into one compact glass card
 * with inline editable value pills and a glowing gradient cap progress bar.
 */
@Composable
fun UsageGuardsCard(
    limit: DataUsageLimitState,
    usedBytes: Long,
    spikeSettings: DataSpikeAlertState,
    onToggleLimit: (Boolean) -> Unit,
    onPeriodChange: (DataUsageLimitPeriod) -> Unit,
    onSetLimitBytes: (Long) -> Unit,
    onToggleSpikeAlerts: (Boolean) -> Unit,
    onSpikeThresholdChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val limitSwitchLabel = stringResource(R.string.cd_data_usage_limit_switch)
    val spikeSwitchLabel = stringResource(R.string.cd_data_spike_switch)

    var editingCap by remember { mutableStateOf(false) }
    var editingSpike by remember { mutableStateOf(false) }
    var mbText by remember(limit.limitBytes) {
        mutableStateOf(
            if (limit.limitBytes <= 0L) "" else (limit.limitBytes / (1024L * 1024L)).toString()
        )
    }
    var thresholdText by remember(spikeSettings.thresholdMb) {
        mutableStateOf(spikeSettings.thresholdMb.toString())
    }

    val capHeaderColor by animateColorAsState(
        targetValue = if (limit.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MotionTokens.cleanTween(200, effectivePriority, reducedMotion),
        label = "cap_header_color"
    )
    val spikeHeaderColor by animateColorAsState(
        targetValue = if (spikeSettings.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MotionTokens.cleanTween(200, effectivePriority, reducedMotion),
        label = "spike_header_color"
    )
    val pillBg = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val glassTokens = rememberObsidianGlassTokens()
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)

    val capConfigured = limit.limitBytes > 0L
    val capFraction = if (capConfigured) (usedBytes.toFloat() / limit.limitBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val capPercent = if (capConfigured) (capFraction * 100f).roundToInt() else 0
    val capLabel = if (capConfigured) formatDataBytes(limit.limitBytes) else "Set cap"
    val periodTitle = if (limit.period == DataUsageLimitPeriod.DAILY) "Daily Cap" else "Monthly Cap"

    FrostedSurface(
        shape = RoundedCornerShape(24.dp),
        borderAccent = if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.08f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Card Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                    contentDescription = null,
                    iconSize = 18.dp,
                    primaryColor = MaterialTheme.colorScheme.onSurface,
                    secondaryColor = WifiAccent.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Usage Guards & Alerts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Row 1: Data Cap
            Column(modifier = Modifier.testTag("data_usage_limit_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = periodTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = capHeaderColor,
                                maxLines = 1
                            )
                            // Compact Daily | Monthly inline switcher (Obsidian Liquid Glass)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = glassTokens.trackFill,
                                border = BorderStroke(1.dp, glassTokens.trackBorder)
                            ) {
                                Row(modifier = Modifier.padding(2.dp)) {
                                    DataUsageLimitPeriod.entries.forEach { period ->
                                        val isPeriodSelected = limit.period == period
                                        val pillShape = RoundedCornerShape(999.dp)
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .clip(pillShape)
                                                .then(
                                                    if (isPeriodSelected) {
                                                        Modifier
                                                            .background(glassTokens.activePillFillBrush, pillShape)
                                                            .border(1.dp, glassTokens.activePillRimBrush, pillShape)
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable(role = Role.Tab) { onPeriodChange(period) }
                                                .semantics(mergeDescendants = true) {
                                                    contentDescription = period.label
                                                    this.selected = isPeriodSelected
                                                }
                                                .testTag("data_usage_limit_period_${period.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = period.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = if (isPeriodSelected) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                color = if (isPeriodSelected) glassTokens.activeContentColor else glassTokens.inactiveContentColor,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (capConfigured) {
                                "${formatDataBytes(usedBytes)} / ${formatDataBytes(limit.limitBytes)} used ($capPercent%)"
                            } else {
                                "One alert per period when cap is reached"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Editable value pill
                    EditableValuePill(
                        text = capLabel,
                        showEditIcon = true,
                        bg = pillBg,
                        border = pillBorder,
                        onClick = { editingCap = !editingCap },
                        modifier = Modifier.testTag("data_usage_limit_edit_pill")
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    NetGateSwitch(
                        checked = limit.isEnabled,
                        onCheckedChange = onToggleLimit,
                        compact = true,
                        modifier = Modifier
                            .semantics { contentDescription = limitSwitchLabel }
                            .testTag("data_usage_limit_switch")
                    )
                }

                // Slim glowing gradient cap progress bar
                if (capConfigured) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val visualFrac = capFraction.coerceIn(0.03f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(visualFrac)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(WifiAccent, DataAccent, AuroraVioletGlow)
                                    )
                                )
                        )
                    }
                }

                AnimatedVisibility(
                    visible = editingCap,
                    enter = if (reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                    exit = if (reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = mbText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(7)
                                mbText = digits
                                onSetLimitBytes(digits.toLongOrNull()?.times(1024L * 1024L) ?: 0L)
                            },
                            label = { Text("Limit (MB)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_usage_limit_field")
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WifiAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { editingCap = false }
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = WifiAccent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = dividerColor,
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 12.dp)
            )

            // Row 2: Data Spike Alert
            Column(modifier = Modifier.testTag("data_spike_alert_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Data Spike Alert",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = spikeHeaderColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Notify above ${spikeSettings.thresholdMb} MB / min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    EditableValuePill(
                        text = "${spikeSettings.thresholdMb} MB/m",
                        showEditIcon = false,
                        bg = pillBg,
                        border = pillBorder,
                        onClick = { editingSpike = !editingSpike },
                        modifier = Modifier.testTag("data_spike_threshold_edit_pill")
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    NetGateSwitch(
                        checked = spikeSettings.isEnabled,
                        onCheckedChange = onToggleSpikeAlerts,
                        compact = true,
                        modifier = Modifier
                            .semantics { contentDescription = spikeSwitchLabel }
                            .testTag("data_spike_alert_switch")
                    )
                }

                AnimatedVisibility(
                    visible = editingSpike,
                    enter = if (reducedMotion) fadeIn() else expandVertically() + fadeIn(),
                    exit = if (reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(6)
                                thresholdText = digits
                                digits.toIntOrNull()?.let(onSpikeThresholdChange)
                            },
                            label = { Text("Spike threshold (MB/min)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_spike_threshold_field")
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WifiAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { editingSpike = false }
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = WifiAccent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableValuePill(
    text: String,
    showEditIcon: Boolean,
    bg: Color,
    border: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showEditIcon) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_edit),
                    contentDescription = "Edit value",
                    iconSize = 12.dp,
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
