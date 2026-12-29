package com.aistudio.netgate.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.aistudio.netgate.ui.theme.LocalReducedMotion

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
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPackage by rememberSaveable { mutableStateOf<String?>(null) }

    val appsSorted = remember(installedApps, searchQuery) {
        installedApps
            .filter { app ->
                searchQuery.isBlank() ||
                    app.appName.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true)
            }
            .sortedBy { it.appName.lowercase() }
    }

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
                text = "App-specific rules apply only when NetGate can identify one exact originating app. Shared or unresolved traffic keeps global rules.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (selectedPackage == null) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(appsSorted, key = { it.packageName }) { app ->
                PerAppRow(
                    app = app,
                    rules = customAdRules.filter { it.appPackage == app.packageName },
                    loadIcon = loadIcon,
                    onManage = { selectedPackage = app.packageName }
                )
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

            if (appsSorted.isEmpty()) {
                item {
                    Text(
                        text = "No apps match your search.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val pkg = selectedPackage!!
            val app = installedApps.find { it.packageName == pkg }
            val appRules = customAdRules.filter { it.appPackage == pkg }
            val enabledCount = appRules.count { it.isEnabled }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AppIcon(packageName = pkg, loadIcon = loadIcon, size = 36.dp)
                        Column {
                            Text(
                                text = app?.appName ?: pkg,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pkg,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(onClick = { selectedPackage = null }) { Text("Back to apps") }
                }
            }

            item {
                FrostedSurface(
                    shape = RoundedCornerShape(16.dp),
                    borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Protection status",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${appRules.size} app-specific rules (${enabledCount} enabled).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Rules here add to global rules. They apply only when NetGate attributes traffic to this app exactly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                CustomAdRulesCard(
                    rules = appRules,
                    installedApps = listOf(
                        InstalledAppInfo(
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

            item {
                AdvancedSettingsSection(
                    advancedExpanded = rememberSaveable { mutableStateOf(false) },
                    pkg = pkg,
                    appRules = appRules,
                    enabledCount = enabledCount
                )
            }
        }
    }
}

@Composable
private fun PerAppRow(
    app: ManagedApp,
    rules: List<AdCustomRuleEntity>,
    loadIcon: suspend (String) -> ImageBitmap?,
    onManage: () -> Unit
) {
    val enabledCount = rules.count { it.isEnabled }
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
            AppIcon(packageName = app.packageName, loadIcon = loadIcon, size = 36.dp)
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
                    text = "${rules.size} rules (${enabledCount} enabled)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = onManage) { Text("Manage") }
        }
    }
}

@Composable
private fun AppIcon(
    packageName: String,
    loadIcon: suspend (String) -> ImageBitmap?,
    size: androidx.compose.ui.unit.Dp
) {
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        if (value == null) {
            value = loadIcon(packageName)
        }
    }
    Surface(shape = CircleShape, modifier = Modifier.size(size)) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap!!,
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun AdvancedSettingsSection(
    advancedExpanded: androidx.compose.runtime.MutableState<Boolean>,
    pkg: String,
    appRules: List<AdCustomRuleEntity>,
    enabledCount: Int
) {
    val reducedMotion = LocalReducedMotion.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(
            onClick = { advancedExpanded.value = !advancedExpanded.value },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (advancedExpanded.value) "Hide advanced settings" else "Advanced settings",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        AnimatedVisibility(
            visible = advancedExpanded.value,
            enter = if (reducedMotion) fadeIn() else expandVertically() + fadeIn(),
            exit = if (reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
        ) {
            FrostedSurface(
                shape = RoundedCornerShape(16.dp),
                borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Attribution details",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "App-specific rules apply only with exact attribution. Shared, unresolved, unknown, or system traffic is never guessed into this app; it keeps global rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Rule matching details",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Global rules still apply to this app's traffic. Per-app rules add to them. ${appRules.size} rules configured, ${enabledCount} enabled for $pkg.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Limitations",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "If NetGate cannot identify one exact originating app, only global rules apply. No new policy options are added here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
