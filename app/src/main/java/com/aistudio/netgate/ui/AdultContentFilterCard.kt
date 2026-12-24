package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.AdultContentFilterMode

@Composable
fun AdultContentFilterCard(
    state: WebsiteBlockerUiState,
    familyState: FamilyProtectionUiState,
    onSetConfig: (AdultContentFilteringConfig) -> Unit,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onSyncAdFilterLists: () -> Unit,
    onSaveFamilyPolicy: () -> Unit
) {
    val draft = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val config = draft?.adultContentFiltering ?: AdultContentFilteringConfig()
    val adultLists = state.adFilterLists.filter { it.category == "Adult" }
    val hasUnsavedChanges = familyState.draftPolicy != null

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Adult Content Filtering",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Uses only selected Adult-category filter lists. OFF does not change other AdBlock protection.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.mode == AdultContentFilterMode.OFF,
                    onClick = {
                        onSetConfig(
                            config.copy(
                                mode = AdultContentFilterMode.OFF,
                                isEnabled = false
                            )
                        )
                    },
                    label = { Text("OFF") }
                )
                FilterChip(
                    selected = config.mode == AdultContentFilterMode.FILTER,
                    onClick = {
                        onSetConfig(
                            config.copy(
                                mode = AdultContentFilterMode.FILTER,
                                isEnabled = true
                            )
                        )
                    },
                    label = { Text("FILTER") }
                )
            }
            if (familyState.errorMessage != null) {
                Text(
                    text = familyState.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (adultLists.isEmpty()) {
                Text(
                    text = "No Adult-category list is available. Sync lists to download NetAPI Adult Strict.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                adultLists.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = item.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Status: ${item.status}, domains: ${item.domainCount}, last sync: ${item.lastSyncedAt}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Attribution: CC BY 4.0, https://netapi.com/list-of-adult-websites/",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilterChip(
                            selected = item.id in config.filterListIds,
                            onClick = {
                                val next = if (item.id in config.filterListIds) {
                                    config.filterListIds - item.id
                                } else {
                                    config.filterListIds + item.id
                                }
                                onSetConfig(config.copy(filterListIds = next))
                                onToggleAdFilterList(item.id, item.id in next)
                            },
                            label = { Text(if (item.id in config.filterListIds) "Selected" else "Select") }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSyncAdFilterLists) {
                    Text("Sync / Download Lists")
                }
                if (hasUnsavedChanges) {
                    Button(onClick = onSaveFamilyPolicy) {
                        Text("Save Changes")
                    }
                }
            }
            if (hasUnsavedChanges) {
                Text(
                    text = "Unsaved changes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
