package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.system.ResourceWarning
import com.aistudio.netgate.system.ResourceWarningSeverity
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber

/**
 * "Unusually high resource use" card.
 *
 * Every row comes from a measured value with a stated threshold; the card never claims a cause and
 * stays out of the way ("No unusual resource use") when nothing crosses a threshold.
 */
@Composable
internal fun ResourceWarningCard(
    warnings: List<ResourceWarning>,
    modifier: Modifier = Modifier
) {
    val accent = when {
        warnings.any { it.severity == ResourceWarningSeverity.CRITICAL } -> BlockedRed
        warnings.isNotEmpty() -> WarningAmber
        else -> EmeraldPrimary
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = accent.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_resource_warnings_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SysPerfCardHeader(
                title = "Resource warnings",
                subtitle = if (warnings.isEmpty()) {
                    "No unusual memory, CPU, descriptor or restart behaviour"
                } else {
                    "${warnings.count { it.severity == ResourceWarningSeverity.CRITICAL }} critical, " +
                        "${warnings.count { it.severity == ResourceWarningSeverity.WARNING }} warning"
                },
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                accent = accent
            )

            warnings.forEach { warning ->
                val color = if (warning.severity == ResourceWarningSeverity.CRITICAL) BlockedRed else WarningAmber
                SysPerfInfoRow(
                    label = warning.title,
                    value = if (warning.severity == ResourceWarningSeverity.CRITICAL) "Critical" else "Warning",
                    valueColor = color,
                    leadingDotColor = color,
                    showDivider = true
                )
                Text(
                    text = warning.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (warnings.isNotEmpty()) {
                Text(
                    text = "Thresholds are NetGate's own; a missing measurement never raises a warning.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
