package com.aistudio.netgate.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.model.InstalledAppInfo
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.ui.components.FrostedSurface

@Composable
fun PerAppAdBlockContent(
    installedApps: List<ManagedApp>,
    customAdRules: List<AdCustomRuleEntity>,
    loadIcon: suspend (String) -> ImageBitmap?,
    onAddCustomAdRule: (String, String?, String?) -> Unit,
    onUpdateCustomAdRule: (AdCustomRuleEntity) -> Unit,
    onToggleCustomAdRule: (String, Boolean) -> Unit,
    onDeleteCustomAdRule: (String) -> Unit,
    onClearCustomAdRuleOperation: () -> Unit,
    customAdRuleOperation: CustomAdRuleOperation?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPackage by remember { mutableStateOf<String?>(null) }
    val appsSorted = installedApps.sortedBy { it.appName.lowercase() }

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
                    text = "Per-App AdBlocking",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(onClick = onBack) { Text("Back") }
            }
            Text(
                text = "App-specific rules apply only when NetGate can identify one exact originating app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (selectedPackage == null) {
            items(appsSorted, key = { it.packageName }) { app ->
                val appRules = customAdRules.filter { it.appPackage == app.packageName }
                val enabledCount = appRules.count { it.isEnabled }
                FrostedSurface(
                    shape = RoundedCornerShape(16.dp),
                    borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(shape = CircleShape, modifier = Modifier.size(36.dp)) {
                            // Icon placeholder; loadIcon is suspend and cannot be called directly here.
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${appRules.size} rules (${enabledCount} enabled)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(onClick = { selectedPackage = app.packageName }) {
                            Text("Manage")
                        }
                    }
                }
            }
            // Rules for unavailable/missing apps
            val unavailableRules = customAdRules.filter { rule ->
                rule.appPackage != null && installedApps.none { it.packageName == rule.appPackage }
            }
            if (unavailableRules.isNotEmpty()) {
                item {
                    Text(
                        text = "Rules for unavailable apps",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(unavailableRules, key = { it.id }) { rule ->
                    FrostedSurface(
                        shape = RoundedCornerShape(16.dp),
                        borderAccent = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.domain ?: "",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Unavailable app: ${rule.appPackage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            OutlinedButton(onClick = { onDeleteCustomAdRule(rule.id) }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        } else {
            val pkg = selectedPackage!!
            val app = installedApps.find { it.packageName == pkg }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = app?.appName ?: pkg,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(onClick = { selectedPackage = null }) { Text("Back to apps") }
                }
            }
            item {
                CustomAdRulesCard(
                    rules = customAdRules.filter { it.appPackage == pkg },
                    installedApps = listOf(
                        com.aistudio.netgate.data.model.InstalledAppInfo(
                            packageName = pkg,
                            appName = app?.appName ?: pkg,
                            isSystemApp = app?.isSystemApp ?: false,
                            hasInternetPermission = app?.hasInternetPermission ?: false
                        )
                    ),
                    activeProfileId = "",
                    operation = customAdRuleOperation,
                    onAdd = { ruleType, domain, _ -> onAddCustomAdRule(ruleType, domain, pkg) },
                    onUpdate = onUpdateCustomAdRule,
                    onToggle = onToggleCustomAdRule,
                    onDelete = onDeleteCustomAdRule,
                    onClearOperation = onClearCustomAdRuleOperation
                )
            }
        }
    }
}