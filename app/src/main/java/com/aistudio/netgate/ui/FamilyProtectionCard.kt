package com.aistudio.netgate.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import com.aistudio.netgate.ui.components.SegmentedPillSelector
import com.aistudio.netgate.ui.components.TogglePillChip
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import io.eyram.iconsax.R as IconsaxR

enum class FamilyProtectionSection { SEARCH, CONTENT, ALL }

@OptIn(ExperimentalLayoutApi::class)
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
    modifier: Modifier = Modifier,
    showInlineSaveBar: Boolean = false,
    section: FamilyProtectionSection = FamilyProtectionSection.ALL
) {
    val cardTitle = when (section) {
        FamilyProtectionSection.SEARCH -> "Search Protection"
        FamilyProtectionSection.CONTENT -> "Content Protection"
        FamilyProtectionSection.ALL -> "Family Protection"
    }
    val isDark = LocalIsDarkTheme.current
    val accent = if (isDark) WifiAccent else WifiAccentDeep
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val hasUnsavedChanges = familyState.draftPolicy != null
    val providers = FamilyProviderRegistry.selectableProviderIds().sorted()
    val excluded = policy?.exceptions?.excludedProviderIds ?: emptySet()
    val exceptionDomains = policy?.exceptions?.allowedDomains ?: emptySet()

    var exceptionInput by remember { mutableStateOf("") }
    var showAddException by remember { mutableStateOf(false) }
    var showExclusions by remember { mutableStateOf(excluded.isNotEmpty()) }
    var initializedProfile by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(familyState.activeProfileId, familyState.draftPolicy == null) {
        if (familyState.draftPolicy == null && initializedProfile != familyState.activeProfileId) {
            exceptionInput = ""
            showAddException = false
            initializedProfile = familyState.activeProfileId
        }
    }

    val adultConfig = policy?.adultContentFiltering ?: AdultContentFilteringConfig()

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = if (hasUnsavedChanges) WarningAmber.copy(alpha = 0.44f) else accent.copy(alpha = 0.26f),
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
                    text = cardTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hasUnsavedChanges) {
                    Surface(
                        shape = CircleShape,
                        color = WarningAmber.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, WarningAmber.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Unsaved",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = WarningAmber,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = when (section) {
                    FamilyProtectionSection.SEARCH -> "Configure Safe Search, supported search providers, exclusions, and exception domains."
                    FamilyProtectionSection.CONTENT -> "Configure YouTube restrictions, YouTube ad blocking, and adult content filtering."
                    FamilyProtectionSection.ALL -> "Configure family-focused filtering and exceptions."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (familyState.isLoading) {
                Text(
                    text = "Loading family protection...",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (familyState.errorMessage != null) {
                Text(
                    text = familyState.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (providers.isEmpty()) {
                Text(
                    text = "No supported providers are available.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (section == FamilyProtectionSection.SEARCH || section == FamilyProtectionSection.ALL) {
            // Inline Safe Search row matching mockup
            val safeSearchModes = SafeSearchMode.entries
            InlineSegmentedPolicyRow(
                label = "Safe Search",
                options = safeSearchModes.map { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                selectedIndex = safeSearchModes.indexOf(policy?.safeSearchMode ?: SafeSearchMode.OFF).coerceAtLeast(0),
                onSelect = { idx -> onSetSafeSearchMode(safeSearchModes[idx]) },
                accent = accent
            )
            Text(
                text = "Applies Safe Search settings to supported providers. It does not block all unsafe content.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            }


            if (section == FamilyProtectionSection.CONTENT || section == FamilyProtectionSection.ALL) {
            // Inline YouTube Restricted Mode row matching mockup
            val ytModes = YouTubeRestrictedMode.entries
            InlineSegmentedPolicyRow(
                label = "YouTube Restricted Mode",
                options = ytModes.map { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                selectedIndex = ytModes.indexOf(policy?.youtubeRestrictionMode ?: YouTubeRestrictedMode.OFF).coerceAtLeast(0),
                onSelect = { idx -> onSetYoutubeMode(ytModes[idx]) },
                accent = accent
            )
            Text(
                text = "Configures YouTube Restricted Mode where supported. It does not block all content.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Flat YouTube Ad Blocker switch row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "YouTube Ad Blocker",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                NetGateSwitch(
                    checked = isYoutubeAdBlockEnabled,
                    onCheckedChange = onToggleYoutubeAdBlock,
                    compact = true
                )
            }
            Text(
                text = "Applies to supported YouTube requests through NetGate. It does not guarantee removal of all YouTube ads.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Flat Adult Content Filtering switch row with red active dot (matches mockup)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Adult Content Filtering",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NetGateSwitch(
                        checked = adultConfig.isEnabled,
                        onCheckedChange = { enable ->
                            onSetAdultConfig(
                                adultConfig.copy(
                                    mode = if (enable) AdultContentFilterMode.FILTER else AdultContentFilterMode.OFF,
                                    isEnabled = enable
                                )
                            )
                        },
                        compact = true
                    )
                }
            }

            Text(
                text = "Adult filtering uses the configured adult filter lists and policy settings.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Expand Adult list picker & CC BY 4.0 attribution cleanly when enabled
            AnimatedVisibility(
                visible = adultConfig.isEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                AdultContentFilterCard(
                    state = WebsiteBlockerUiState(adFilterLists = adultLists),
                    familyState = familyState,
                    onSetConfig = onSetAdultConfig,
                    // Intentional no-op: Family Protection selection updates only the
                    // profile-scoped draft filterListIds. Global ad-filter enablement is
                    // separately owned by the general AdBlock filter-list state, and
                    // this editor must not toggle global enablement.
                    onToggleAdFilterList = { _, _ -> },
                    onSyncAdFilterLists = onSyncAdFilterLists,
                    onSaveFamilyPolicy = onSave,
                    showHeader = false
                )
            }

            }

            if (section == FamilyProtectionSection.SEARCH || section == FamilyProtectionSection.ALL) {
            // Single-row Supported Providers with compact Excluded toggle chip (matches mockup)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Available Providers",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    providers.forEach { id ->
                        val definition = FamilyProviderRegistry.find(id)
                        val selected = id in (policy?.enabledProviderIds ?: emptySet())
                        val isExcluded = id in excluded
                        val label = (definition?.id ?: id).replaceFirstChar { it.uppercase() }
                        TogglePillChip(
                            label = label,
                            selected = selected && !isExcluded,
                            onClick = { onToggleProvider(id, !selected) },
                            accent = if (isExcluded) BlockedRed else accent,
                            leadingCheck = selected && !isExcluded,
                            leadingDot = false
                        )
                    }
                    if (providers.isNotEmpty()) {
                        TogglePillChip(
                            label = if (excluded.isNotEmpty()) "Excluded (${excluded.size})" else "Excluded",
                            selected = showExclusions || excluded.isNotEmpty(),
                            onClick = { showExclusions = !showExclusions },
                            accent = if (excluded.isNotEmpty()) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showExclusions && providers.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        providers.forEach { id ->
                            val definition = FamilyProviderRegistry.find(id)
                            val isExcluded = id in excluded
                            val label = (definition?.id ?: id).replaceFirstChar { it.uppercase() }
                            TogglePillChip(
                                label = if (isExcluded) "$label excluded" else "Exclude $label",
                                selected = isExcluded,
                                onClick = { onToggleExcludedProvider(id, !isExcluded) },
                                accent = BlockedRed
                            )
                        }
                    }
                }
            }

            // Exception Domains chips + inline "+ Add" trigger (matches mockup)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Exception Domains",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Exceptions apply only to Search Protection policy. They do not bypass unrelated protections.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    exceptionDomains.sorted().forEach { domain ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onSetExceptionDomains(exceptionDomains - domain) }
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.44f else 0.64f),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                        contentDescription = "Remove $domain",
                                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        iconSize = 13.dp,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { showAddException = !showAddException }
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = if (showAddException) "Cancel" else "+ Add",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showAddException,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = exceptionInput,
                            onValueChange = { exceptionInput = it },
                            singleLine = true,
                            label = { Text("Add exception domain") },
                            placeholder = { Text("school.edu") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val parsed = exceptionInput.split(',', '\n', ' ')
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .toSet()
                                if (parsed.isNotEmpty()) {
                                    onSetExceptionDomains(exceptionDomains + parsed)
                                    exceptionInput = ""
                                    showAddException = false
                                }
                            },
                            enabled = exceptionInput.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Add")
                        }
                    }
                }
            }

            }

            if (showInlineSaveBar) {
                AnimatedVisibility(
                    visible = hasUnsavedChanges,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    UnsavedPolicyBarContent(
                        accent = accent,
                        isDark = isDark,
                        onDiscard = onDiscard,
                        onSave = onSave,
                        isSaving = familyState.isSaving
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineSegmentedPolicyRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    accent: Color
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stack = maxWidth < 310.dp
        if (stack) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                SegmentedPillSelector(
                    options = options,
                    selectedIndex = selectedIndex,
                    onSelect = onSelect,
                    activeColor = accent,
                    equalWidth = true,
                    horizontalItemPadding = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                SegmentedPillSelector(
                    options = options,
                    selectedIndex = selectedIndex,
                    onSelect = onSelect,
                    activeColor = accent,
                    equalWidth = false,
                    horizontalItemPadding = 9.dp
                )
            }
        }
    }
}

@Composable
internal fun UnsavedPolicyBarContent(
    accent: Color,
    isDark: Boolean,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    isSaving: Boolean = false,
    modifier: Modifier = Modifier
) {
    val onAccentColor = if (accent.luminance() > 0.45f) Color(0xFF0A1420) else Color.White
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.96f else 0.98f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.42f)),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Unsaved policy changes",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            androidx.compose.material3.TextButton(
                onClick = onDiscard,
                colors = ButtonDefaults.textButtonColors(contentColor = accent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Discard", fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(enabled = !isSaving, onClick = onSave)
                    .testTag("family_policy_save_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isSaving) 0.6f else 1f),
                    modifier = Modifier.height(34.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp).testTag("family_policy_save_progress"),
                                strokeWidth = 2.dp,
                                color = onAccentColor
                            )
                        } else {
                            Text(
                                text = "Save Policy",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = onAccentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilyProtectionSummaryCard(
    familyState: FamilyProtectionUiState,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val safeMode = policy?.safeSearchMode ?: SafeSearchMode.OFF
    val ytMode = policy?.youtubeRestrictionMode ?: YouTubeRestrictedMode.OFF
    val adultMode = policy?.adultContentFiltering?.mode ?: AdultContentFilterMode.OFF
    val anyActive = safeMode != SafeSearchMode.OFF || ytMode != YouTubeRestrictedMode.OFF || adultMode != AdultContentFilterMode.OFF
    val badgeAccent = if (anyActive) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = if (anyActive) EmeraldPrimary.copy(alpha = 0.34f) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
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
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeAccent.copy(alpha = if (isDark) 0.16f else 0.12f),
                        border = BorderStroke(0.75.dp, badgeAccent.copy(alpha = 0.36f)),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_people),
                                contentDescription = null,
                                primaryColor = badgeAccent,
                                secondaryColor = badgeAccent.copy(alpha = 0.45f),
                                iconSize = 16.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Family Protection",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = badgeAccent.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, badgeAccent.copy(alpha = 0.36f))
                ) {
                    Text(
                        text = familyState.activeProfileId,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeAccent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryStatusChip("Safe Search", safeMode.name, safeMode != SafeSearchMode.OFF, isDark)
                SummaryStatusChip("YouTube", ytMode.name, ytMode != YouTubeRestrictedMode.OFF, isDark)
                SummaryStatusChip("Adult Filter", adultMode.name, adultMode != AdultContentFilterMode.OFF, isDark)
            }
        }
    }
}

@Composable
private fun SummaryStatusChip(
    label: String,
    value: String,
    active: Boolean,
    isDark: Boolean
) {
    val accent: Color = if (active) {
        if (label == "Adult Filter") BlockedRed else EmeraldPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (active) (if (isDark) 0.16f else 0.12f) else 0.08f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = if (active) 0.36f else 0.20f))
    ) {
        Text(
            text = "$label: ${value.lowercase().replaceFirstChar { it.uppercase() }}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SearchProtectionCard(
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
    modifier: Modifier = Modifier,
    showInlineSaveBar: Boolean = false
) = FamilyProtectionCard(
    familyState = familyState,
    adultLists = adultLists,
    isYoutubeAdBlockEnabled = isYoutubeAdBlockEnabled,
    onSetSafeSearchMode = onSetSafeSearchMode,
    onSetYoutubeMode = onSetYoutubeMode,
    onSetAdultConfig = onSetAdultConfig,
    onToggleProvider = onToggleProvider,
    onToggleExcludedProvider = onToggleExcludedProvider,
    onSetExceptionDomains = onSetExceptionDomains,
    onToggleYoutubeAdBlock = onToggleYoutubeAdBlock,
    onSyncAdFilterLists = onSyncAdFilterLists,
    onSave = onSave,
    onDiscard = onDiscard,
    modifier = modifier,
    showInlineSaveBar = showInlineSaveBar,
    section = FamilyProtectionSection.SEARCH
)

@Composable
fun ContentProtectionCard(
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
    modifier: Modifier = Modifier,
    showInlineSaveBar: Boolean = false
) = FamilyProtectionCard(
    familyState = familyState,
    adultLists = adultLists,
    isYoutubeAdBlockEnabled = isYoutubeAdBlockEnabled,
    onSetSafeSearchMode = onSetSafeSearchMode,
    onSetYoutubeMode = onSetYoutubeMode,
    onSetAdultConfig = onSetAdultConfig,
    onToggleProvider = onToggleProvider,
    onToggleExcludedProvider = onToggleExcludedProvider,
    onSetExceptionDomains = onSetExceptionDomains,
    onToggleYoutubeAdBlock = onToggleYoutubeAdBlock,
    onSyncAdFilterLists = onSyncAdFilterLists,
    onSave = onSave,
    onDiscard = onDiscard,
    modifier = modifier,
    showInlineSaveBar = showInlineSaveBar,
    section = FamilyProtectionSection.CONTENT
)
