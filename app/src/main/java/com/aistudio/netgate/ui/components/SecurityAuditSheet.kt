package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.security.SecurityEvent
import com.aistudio.netgate.security.SecurityEventLog
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAuditSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var events by remember { mutableStateOf(SecurityEventLog.snapshot()) }
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<String?>(null) }

    val types = remember(events) { events.map { it.type }.distinct().sorted() }
    val filtered = remember(events, query, selectedType) {
        events.filter { event ->
            (selectedType == null || event.type == selectedType) &&
                (query.isBlank() || event.type.contains(query, ignoreCase = true) || event.detail.contains(query, ignoreCase = true))
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text("Security Audit Log", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Events are stored locally. Counts, statuses and timestamps remain. IPs, hostnames, packages, SSIDs and MAC addresses are redacted when recorded.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { selectedType = null }) { Text(if (selectedType == null) "All (active)" else "All") }
                types.take(4).forEach { type ->
                    OutlinedButton(onClick = { selectedType = type }) {
                        Text(if (selectedType == type) "$type (active)" else type)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    SecurityEventLog.trimTo(50)
                    events = SecurityEventLog.snapshot()
                }) { Text("Keep 50") }
                OutlinedButton(onClick = {
                    SecurityEventLog.trimTo(100)
                    events = SecurityEventLog.snapshot()
                }) { Text("Keep 100") }
                OutlinedButton(onClick = {
                    SecurityEventLog.clear()
                    events = SecurityEventLog.snapshot()
                }) { Text("Clear") }
                OutlinedButton(onClick = {
                    val json = org.json.JSONArray().apply {
                        filtered.forEach { e ->
                            put(org.json.JSONObject().put("t", e.timestampMs).put("type", e.type).put("detail", e.detail))
                        }
                    }.toString(2)
                    val file = File(context.cacheDir, "netgate-security-audit.json")
                    file.writeText(json)
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "NetGate Security Audit")
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = android.content.Intent.createChooser(shareIntent, "Export Security Audit").apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(chooser) }
                }) { Text("Export") }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(filtered) { event ->
                    Text(
                        text = "${event.timestampMs} ${event.type}: ${event.detail}",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
