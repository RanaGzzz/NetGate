package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.components.AdFilterListRow

@Composable
fun FilterListManagementContent(
    state: WebsiteBlockerUiState,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onSyncAdFilterLists: () -> Unit,
    onAddCustomAdFilterList: (String, String, String) -> Unit,
    onDeleteCustomAdFilterList: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isAddFilterDialogOpen by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filter-List Management",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(onClick = onBack) { Text("Back") }
            }
            Text(
                text = if (state.isSyncingAdLists) {
                    "Refreshing filter lists..."
                } else if (state.adFilterSyncError != null) {
                    state.adFilterSyncError
                } else if (state.adFilterLists.isEmpty()) {
                    "No filter lists available."
                } else {
                    "${state.adFilterLists.count { it.isEnabled }} of ${state.adFilterLists.size} enabled"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (state.adFilterSyncError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.skippedFilterListCount > 0) {
                Text(
                    text = "${state.skippedFilterListCount} list(s) skipped due to memory limits.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = onSyncAdFilterLists, modifier = Modifier.fillMaxWidth()) {
                Text("Sync All")
            }
            OutlinedButton(onClick = { isAddFilterDialogOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Add Custom Hosts / Filter URL")
            }
        }

        if (state.adFilterLists.isEmpty()) {
            item {
                Text(
                    text = "Loading ad filter lists…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.adFilterLists, key = { "adlist_${it.id}" }) { item ->
                AdFilterListRow(
                    item = item,
                    onToggleEnabled = { enabled -> onToggleAdFilterList(item.id, enabled) },
                    onDeleteCustomList = if (item.id.startsWith("custom_")) {
                        { onDeleteCustomAdFilterList(item.id) }
                    } else {
                        null
                    }
                )
            }
        }
    }

    if (isAddFilterDialogOpen) {
        AddCustomFilterListDialog(
            onDismiss = { isAddFilterDialogOpen = false },
            onConfirm = { title, url, category ->
                onAddCustomAdFilterList(title, url, category)
                isAddFilterDialogOpen = false
            }
        )
    }
}