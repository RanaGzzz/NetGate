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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAuditSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var events by remember { mutableStateOf(SecurityEventLog.snapshot()) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text("Security Audit Log", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Events are persisted locally and redacted of IPs, hostnames and packages.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall
            )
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
                        events.forEach { e ->
                            put(org.json.JSONObject().put("t", e.timestampMs).put("type", e.type).put("detail", e.detail))
                        }
                    }.toString(2)
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("NetGate Security Audit", json))
                }) { Text("Copy JSON") }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(events) { event ->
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
