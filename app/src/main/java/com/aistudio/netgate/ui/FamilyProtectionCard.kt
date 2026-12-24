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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyProviderCapability
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode

@Composable
fun FamilyProtectionCard(
    familyState: FamilyProtectionUiState,
    adultLists: List<AdFilterListItem>,
    isYoutubeAdBlockEnabled: Boolean,
    onSetSafeSearchMode: (SafeSearchMode) -> Unit,
    onSetYoutubeMode: (YouTubeRestrictedMode) -> Unit,
    onSetAdultConfig: (AdultContentFilteringConfig) -> Unit,
    onToggleProvider: (String, Boolean) -> Unit,
    onToggleExcludedProvider: (String, Boolean) -> Unit,
    onSetExceptionDomains: (Set<String>) -> Unit,
    onToggleYoutubeAdBlock: (Boolean) -> Unit,
    onSyncAdFilterLists: () -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val hasUnsavedChanges = familyState.draftPolicy != null
    val providers = FamilyProviderRegistry.selectableProviderIds().sorted()
    val excluded = policy?.exceptions?.excludedProviderIds ?: emptySet()

    var exceptionText by remember { mutableStateOf("") }
    var initializedProfile by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(familyState.activeProfileId, familyState.draftPolicy == null) {
        if (familyState.draftPolicy == null && initializedProfile != familyState.activeProfileId) {
            exceptionText = familyState.resolvedPolicy?.effectivePolicy?.exceptions?.allowedDomains?.joinToString("\n").orEmpty()
            initializedProfile = familyState.activeProfileId
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Family Protection", style = MaterialTheme.typography.titleMedium)
            Text(
                "Active profile: ${familyState.activeProfileId}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (familyState.errorMessage != null) {
                Text(
                    familyState.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Text("Safe Search", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SafeSearchMode.entries.forEach { mode ->
                    FilterChip(
                        selected = (policy?.safeSearchMode ?: SafeSearchMode.OFF) == mode,
                        onClick = { onSetSafeSearchMode(mode) },
                        label = { Text(mode.name) }
                    )
                }
            }

            Text("YouTube Restricted Mode", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YouTubeRestrictedMode.entries.forEach { mode ->
                    FilterChip(
                        selected = (policy?.youtubeRestrictionMode ?: YouTubeRestrictedMode.OFF) == mode,
                        onClick = { onSetYoutubeMode(mode) },
                        label = { Text(mode.name) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isYoutubeAdBlockEnabled,
                    onClick = { onToggleYoutubeAdBlock(!isYoutubeAdBlockEnabled) },
                    label = { Text("YouTube Ad Blocker") }
                )
            }

            Text("Supported providers", style = MaterialTheme.typography.titleSmall)
            providers.forEach { id ->
                val definition = FamilyProviderRegistry.find(id)
                val selected = id in (policy?.enabledProviderIds ?: emptySet())
                val capability = definition?.capability?.name ?: "UNKNOWN"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(definition?.id ?: id, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            capability + if (definition?.capability == FamilyProviderCapability.BEST_EFFORT) " (best effort)" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleProvider(id, !selected) },
                        label = { Text(if (selected) "Enabled" else "Disabled") }
                    )
                    FilterChip(
                        selected = id in excluded,
                        onClick = { onToggleExcludedProvider(id, id !in excluded) },
                        label = { Text("Exclude") }
                    )
                }
            }

            Text("Family exception domains", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = exceptionText,
                onValueChange = { value ->
                    exceptionText = value
                    val domains = value.split(',', '\n')
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .toSet()
                    onSetExceptionDomains(domains)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("One domain per line") }
            )

            AdultContentFilterCard(
                state = WebsiteBlockerUiState(adFilterLists = adultLists),
                familyState = familyState,
                onSetConfig = onSetAdultConfig,
                onToggleAdFilterList = { _, _ -> },
                onSyncAdFilterLists = onSyncAdFilterLists,
                onSaveFamilyPolicy = onSave
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasUnsavedChanges) {
                    Button(onClick = onSave) { Text("Save Family Policy") }
                    TextButton(onClick = onDiscard) { Text("Discard") }
                }
            }
            if (hasUnsavedChanges) {
                Text("Unsaved changes", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun FamilyProtectionSummaryCard(
    familyState: FamilyProtectionUiState,
    modifier: Modifier = Modifier
) {
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Family Protection", style = MaterialTheme.typography.titleMedium)
            Text("Profile: ${familyState.activeProfileId}", style = MaterialTheme.typography.bodySmall)
            Text("Safe Search: ${policy?.safeSearchMode ?: SafeSearchMode.OFF}", style = MaterialTheme.typography.bodySmall)
            Text("YouTube: ${policy?.youtubeRestrictionMode ?: YouTubeRestrictedMode.OFF}", style = MaterialTheme.typography.bodySmall)
            Text("Adult Filtering: ${policy?.adultContentFiltering?.mode ?: com.aistudio.netgate.data.model.AdultContentFilterMode.OFF}", style = MaterialTheme.typography.bodySmall)
            if (familyState.draftPolicy != null) {
                Text("Unsaved changes", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
