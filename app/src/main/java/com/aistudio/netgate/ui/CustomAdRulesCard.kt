package com.aistudio.netgate.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.model.InstalledAppInfo
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.ui.components.FrostedAlertDialog
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import com.aistudio.netgate.ui.components.SegmentedPillSelector
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import io.eyram.iconsax.R as IconsaxR

data class CustomAdRuleOperation(
    val success: Boolean,
    val message: String?
)

private enum class CustomRuleFilter(val label: String) {
    ALL("All"),
    BLOCK("Block"),
    ALLOW("Allow")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomAdRulesCard(
    rules: List<AdCustomRuleEntity>,
    installedApps: List<InstalledAppInfo> = emptyList(),
    activeProfileId: String,
    operation: CustomAdRuleOperation? = null,
    onAdd: (ruleType: String, domain: String?, appPackage: String?) -> Unit,
    onUpdate: (AdCustomRuleEntity) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onClearOperation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = if (isDark) WifiAccent else WifiAccentDeep
    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AdCustomRuleEntity?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var activeFilter by rememberSaveable { mutableStateOf(CustomRuleFilter.ALL) }

    val filteredRules = remember(rules, activeFilter) {
        when (activeFilter) {
            CustomRuleFilter.ALL -> rules
            CustomRuleFilter.BLOCK -> rules.filter { it.ruleType == AdCustomRuleType.BLOCK }
            CustomRuleFilter.ALLOW -> rules.filter { it.ruleType == AdCustomRuleType.ALLOW }
        }
    }

    LaunchedEffect(operation) {
        if (operation?.success == true) {
            showEditor = false
            editingRule = null
            onClearOperation()
        }
    }

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.24f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Custom Blocking Rules",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.48f else 0.72f)
                ) {
                    Text(
                        text = "${rules.size} rules",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            editingRule = null
                            showEditor = true
                        }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.12f else 0.08f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 11.dp)
                        ) {
                            Text(
                                text = "+ Add Rule",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                ),
                                color = accent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (rules.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    SegmentedPillSelector(
                        options = CustomRuleFilter.entries.map { it.label },
                        selectedIndex = CustomRuleFilter.entries.indexOf(activeFilter).coerceAtLeast(0),
                        onSelect = { idx -> activeFilter = CustomRuleFilter.entries[idx] },
                        activeColor = when (activeFilter) {
                            CustomRuleFilter.BLOCK -> BlockedRed
                            CustomRuleFilter.ALLOW -> EmeraldPrimary
                            CustomRuleFilter.ALL -> accent
                        },
                        equalWidth = false,
                        horizontalItemPadding = 12.dp
                    )
                }
            }

            Text(
                text = "Create exceptions and custom domain blocking rules.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (operation?.message != null) {
                Text(
                    text = operation.message,
                    color = if (operation.success) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (rules.isEmpty()) {
                Text(
                    text = "No custom rules yet. Add a domain rule to customize your protection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else if (filteredRules.isEmpty()) {
                Text(
                    text = "No ${activeFilter.label.lowercase()} rules match this filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                Column {
                    filteredRules.forEachIndexed { index, rule ->
                        CustomAdRuleRow(
                            rule = rule,
                            onToggle = { onToggle(rule.id, it) },
                            onEdit = {
                                editingRule = rule
                                showEditor = true
                            },
                            onDelete = { pendingDeleteId = rule.id }
                        )
                        if (index < filteredRules.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        CustomAdRuleEditorDialog(
            rule = editingRule,
            installedApps = installedApps,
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
    val isDark = LocalIsDarkTheme.current
    val isBlock = rule.ruleType == AdCustomRuleType.BLOCK
    val badgeAccent = if (isBlock) BlockedRed else EmeraldPrimary
    val targetLabel = rule.domain ?: rule.appPackage.orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = badgeAccent.copy(alpha = if (isDark) 0.14f else 0.10f),
            border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.65f))
        ) {
            Text(
                text = rule.ruleType,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                ),
                color = badgeAccent,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = targetLabel,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(if (rule.domain != null) "Domain rule" else "App rule")
                    if (rule.appPackage != null && rule.domain != null) {
                        append(" • ${rule.appPackage}")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        NetGateSwitch(
            checked = rule.isEnabled,
            onCheckedChange = onToggle,
            compact = true
        )
        IconButton(onClick = onEdit) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_edit),
                contentDescription = "Edit $targetLabel",
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                iconSize = 17.dp,
                modifier = Modifier.size(17.dp)
            )
        }
        IconButton(onClick = onDelete) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                contentDescription = "Delete $targetLabel",
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                secondaryColor = BlockedRed.copy(alpha = 0.35f),
                iconSize = 17.dp,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomAdRuleEditorDialog(
    rule: AdCustomRuleEntity?,
    installedApps: List<InstalledAppInfo> = emptyList(),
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
    val missingTarget = domainInput.isBlank()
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
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SegmentedPillSelector(
                    options = listOf("Allow", "Block"),
                    selectedIndex = if (ruleType == AdCustomRuleType.BLOCK) 1 else 0,
                    onSelect = { idx ->
                        ruleType = if (idx == 1) AdCustomRuleType.BLOCK else AdCustomRuleType.ALLOW
                    },
                    activeColor = if (ruleType == AdCustomRuleType.BLOCK) BlockedRed else EmeraldPrimary,
                    equalWidth = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                var appScopeExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = appScopeExpanded,
                    onExpandedChange = { appScopeExpanded = !appScopeExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = when {
                            packageInput.isBlank() -> "Global (no app)"
                            installedApps.any { it.packageName == packageInput } ->
                                installedApps.first { it.packageName == packageInput }.appName
                            else -> "Unavailable app: $packageInput"
                        },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("App scope") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = appScopeExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = appScopeExpanded,
                        onDismissRequest = { appScopeExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Global (no app)") },
                            onClick = {
                                packageInput = ""
                                appScopeExpanded = false
                            }
                        )
                        installedApps.forEach { app ->
                            DropdownMenuItem(
                                text = { Text("${app.appName} (${app.packageName})") },
                                onClick = {
                                    packageInput = app.packageName
                                    appScopeExpanded = false
                                }
                            )
                        }
                        val hasInstalledMatch = installedApps.any { app -> app.packageName == packageInput }
                        if (packageInput.isNotBlank() && !hasInstalledMatch) {
                            DropdownMenuItem(
                                text = { Text("Unavailable app: $packageInput") },
                                onClick = { appScopeExpanded = false }
                            )
                        }
                    }
                }
                Text(
                    text = "App-specific rules apply only when NetGate can identify one exact originating app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = packageInput,
                    onValueChange = { packageInput = it },
                    label = { Text("Advanced app package") },
                    placeholder = { Text("com.example.app") },
                    singleLine = true,
                    isError = packageError != null,
                    supportingText = { packageError?.let { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                if (missingTarget) {
                    Text(
                        "A custom rule needs a valid domain.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled")
                    Spacer(modifier = Modifier.width(8.dp))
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
