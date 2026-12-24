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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.ui.components.FrostedAlertDialog

data class CustomAdRuleOperation(
    val success: Boolean,
    val message: String?
)

@Composable
fun CustomAdRulesCard(
    rules: List<AdCustomRuleEntity>,
    activeProfileId: String,
    operation: CustomAdRuleOperation? = null,
    onAdd: (ruleType: String, domain: String?, appPackage: String?) -> Unit,
    onUpdate: (AdCustomRuleEntity) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onClearOperation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AdCustomRuleEntity?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(operation) {
        if (operation?.success == true) {
            showEditor = false
            editingRule = null
            onClearOperation()
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Custom AdBlock Rules", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Profile: $activeProfileId",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = {
                    editingRule = null
                    showEditor = true
                }) {
                    Text("Add Rule")
                }
            }

            if (operation?.message != null) {
                Text(
                    text = operation.message,
                    color = if (operation.success) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (rules.isEmpty()) {
                Text(
                    "No custom rules for this profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rules.forEach { rule ->
                        CustomAdRuleRow(
                            rule = rule,
                            onToggle = { onToggle(rule.id, it) },
                            onEdit = {
                                editingRule = rule
                                showEditor = true
                            },
                            onDelete = { pendingDeleteId = rule.id }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        CustomAdRuleEditorDialog(
            rule = editingRule,
            onDismiss = {
                showEditor = false
                editingRule = null
            },
            onSave = { ruleType, domain, appPackage, enabled ->
                val current = editingRule
                if (current == null) {
                    onAdd(ruleType, domain, appPackage)
                } else {
                    onUpdate(
                        current.copy(
                            ruleType = ruleType,
                            domain = AdCustomRuleValidator.normalizeDomain(domain),
                            appPackage = AdCustomRuleValidator.normalizeAppPackage(appPackage),
                            isEnabled = enabled
                        )
                    )
                }
            }
        )
    }

    val deleteId = pendingDeleteId
    if (deleteId != null) {
        FrostedAlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete custom rule?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    onDelete(deleteId)
                    pendingDeleteId = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CustomAdRuleRow(
    rule: AdCustomRuleEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${rule.ruleType} ${rule.domain ?: rule.appPackage.orEmpty()}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = if (rule.domain != null) "Domain rule" else "App rule",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (rule.appPackage != null) {
                Text(
                    text = "Package: ${rule.appPackage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Profile: ${rule.profileId}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = rule.isEnabled, onCheckedChange = onToggle)
        TextButton(onClick = onEdit) { Text("Edit") }
        TextButton(onClick = onDelete) { Text("Delete") }
    }
}

@Composable
private fun CustomAdRuleEditorDialog(
    rule: AdCustomRuleEntity?,
    onDismiss: () -> Unit,
    onSave: (ruleType: String, domain: String?, appPackage: String?, enabled: Boolean) -> Unit
) {
    var ruleType by remember { mutableStateOf(rule?.ruleType ?: AdCustomRuleType.BLOCK) }
    var domainInput by remember { mutableStateOf(rule?.domain.orEmpty()) }
    var packageInput by remember { mutableStateOf(rule?.appPackage.orEmpty()) }
    var enabled by remember { mutableStateOf(rule?.isEnabled ?: true) }

    val domainError = remember(domainInput) {
        if (domainInput.isBlank()) null
        else if (AdCustomRuleValidator.normalizeDomain(domainInput) == null) "Enter a valid domain like example.com"
        else null
    }
    val packageError = remember(packageInput) {
        if (packageInput.isBlank()) null
        else if (AdCustomRuleValidator.normalizeAppPackage(packageInput) == null) "Enter a valid app package name"
        else null
    }
    val missingTarget = domainInput.isBlank() && packageInput.isBlank()
    val canSave = !missingTarget && domainError == null && packageError == null

    val hasUnsavedChanges = rule == null ||
        rule.ruleType != ruleType ||
        rule.domain != AdCustomRuleValidator.normalizeDomain(domainInput) ||
        rule.appPackage != AdCustomRuleValidator.normalizeAppPackage(packageInput) ||
        rule.isEnabled != enabled

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rule == null) "Add Custom Rule" else "Edit Custom Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = ruleType == AdCustomRuleType.ALLOW,
                        onClick = { ruleType = AdCustomRuleType.ALLOW },
                        label = { Text("Allow") }
                    )
                    FilterChip(
                        selected = ruleType == AdCustomRuleType.BLOCK,
                        onClick = { ruleType = AdCustomRuleType.BLOCK },
                        label = { Text("Block") }
                    )
                }
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    label = { Text("Domain") },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    isError = domainError != null,
                    supportingText = { domainError?.let { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = packageInput,
                    onValueChange = { packageInput = it },
                    label = { Text("App package") },
                    placeholder = { Text("com.example.app") },
                    singleLine = true,
                    isError = packageError != null,
                    supportingText = { packageError?.let { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                if (missingTarget) {
                    Text(
                        "A custom rule needs a domain or an app package.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                if (hasUnsavedChanges) {
                    Text(
                        "Unsaved changes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ruleType,
                        domainInput.ifBlank { null },
                        packageInput.ifBlank { null },
                        enabled
                    )
                },
                enabled = canSave
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
