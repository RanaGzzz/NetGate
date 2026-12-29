package com.aistudio.netgate.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdFilterListStatus
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.ui.components.SegmentedPillSelector
import com.aistudio.netgate.ui.components.TogglePillChip
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("UNUSED_PARAMETER")
@Composable
fun AdultContentFilterCard(
    state: WebsiteBlockerUiState,
    familyState: FamilyProtectionUiState,
    onSetConfig: (AdultContentFilteringConfig) -> Unit,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onSyncAdFilterLists: () -> Unit,
    onSaveFamilyPolicy: () -> Unit,
    showHeader: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    val draft = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val config = draft?.adultContentFiltering ?: AdultContentFilteringConfig()
    val adultLists = state.adFilterLists.filter { it.category == "Adult" }
    val isActive = config.isEnabled && config.mode == AdultContentFilterMode.FILTER && config.filterListIds.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.24f else 0.42f),
        border = BorderStroke(
            0.75.dp,
            if (config.isEnabled) BlockedRed.copy(alpha = 0.36f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Adult Content Filtering",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Uses only selected Adult-category filter lists.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SegmentedPillSelector(
                        options = listOf("OFF", "FILTER"),
                        selectedIndex = if (config.mode == AdultContentFilterMode.FILTER) 1 else 0,
                        onSelect = { idx ->
                            val enable = idx == 1
                            onSetConfig(
                                config.copy(
                                    mode = if (enable) AdultContentFilterMode.FILTER else AdultContentFilterMode.OFF,
                                    isEnabled = enable
                                )
                            )
                        },
                        activeColor = BlockedRed
                    )
                }
            }

            if (familyState.errorMessage != null) {
                Text(
                    text = familyState.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = if (isActive) {
                    "Status: Active selection. Enforcement also requires a loaded, usable list at runtime."
                } else {
                    "Status: Inactive. Selecting a list saves the choice; it does not enforce until enabled."
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (adultLists.isEmpty()) {
                Text(
                    text = "No Adult-category list is available. Sync lists to download NetAPI Adult Strict.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                adultLists.forEach { item ->
                    val isSelected = item.id in config.filterListIds
                    val isUsable = item.lastSyncedAt > 0L && item.status == AdFilterListStatus.SUCCESSFUL
                    val syncLabel = if (item.lastSyncedAt > 0L) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(item.lastSyncedAt))
                    } else {
                        "Not synced"
                    }
                    val readinessLabel = if (isUsable) {
                        "Usable"
                    } else if (item.lastSyncedAt > 0L) {
                        "Cached, not ready"
                    } else {
                        "Not downloaded"
                    }
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.42f else 0.76f),
                        border = BorderStroke(
                            0.75.dp,
                            if (isSelected) BlockedRed.copy(alpha = 0.36f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${item.domainCount} domains • $syncLabel • $readinessLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUsable) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Attribution: CC BY 4.0, https://netapi.com/list-of-adult-websites/",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            TogglePillChip(
                                label = if (isSelected) "Selected" else "Select",
                                selected = isSelected,
                                onClick = {
                                    val next = if (isSelected) {
                                        config.filterListIds - item.id
                                    } else {
                                        config.filterListIds + item.id
                                    }
                                    onSetConfig(config.copy(filterListIds = next))
                                    onToggleAdFilterList(item.id, item.id in next)
                                },
                                accent = BlockedRed,
                                leadingCheck = isSelected
                            )
                        }
                    }
                }
            }
            Text(
                text = "A selected list is usable only after it has been downloaded and synced successfully. Unavailable or unsynced lists fail open.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSyncAdFilterLists,
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Sync / Download Lists")
                }

            }
        }
    }
}
