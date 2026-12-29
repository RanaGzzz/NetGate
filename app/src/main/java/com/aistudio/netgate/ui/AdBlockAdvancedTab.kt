package com.aistudio.netgate.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.SniProxyPreset
import com.aistudio.netgate.data.model.TempAllowDuration
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.ui.components.AdAnalyticsDashboardCard
import com.aistudio.netgate.ui.components.BlockedActivityInspectorView
import com.aistudio.netgate.ui.components.AdBlockDiagnosticOverviewCard
import com.aistudio.netgate.ui.components.AdBlockerHeroCard
import com.aistudio.netgate.ui.components.AdFilterListRow
import com.aistudio.netgate.ui.components.AdUpstreamAndPassthroughCard
import com.aistudio.netgate.ui.components.EmptyWebsiteRulesCard
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import com.aistudio.netgate.ui.components.FrostedAlertDialog
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.SafeSearchAndYoutubeCard
import com.aistudio.netgate.ui.components.SmartProtectionProfileCard
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor
import com.aistudio.netgate.testcenter.runtime.runProtectionTestScenario
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import com.aistudio.netgate.ui.components.CoverageLayer
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.MiniBarSparkline
import com.aistudio.netgate.ui.components.ProportionalMeterBar
import com.aistudio.netgate.ui.components.StackedCoverageBar
import com.aistudio.netgate.ui.components.buildSparklineSeries
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep

@Composable
fun AdBlockerAdvancedTab(
    state: WebsiteBlockerUiState,
    allManagedApps: List<ManagedApp>,
    isFirewallActive: Boolean,
    loadIcon: suspend (String) -> ImageBitmap?,
    familyProtectionState: FamilyProtectionUiState,
    customAdRules: List<com.aistudio.netgate.data.local.AdCustomRuleEntity>,
    customAdRuleOperation: CustomAdRuleOperation?,
    advancedDestination: AdvancedDestination,
    onAdvancedDestinationChange: (AdvancedDestination) -> Unit,
    isWide: Boolean,
    sidePadding: androidx.compose.ui.unit.Dp,
    listBottomPadding: androidx.compose.ui.unit.Dp,
    onOpenPerApp: () -> Unit,
    onOpenFilterLists: () -> Unit,
    onToggleAdBlocker: (Boolean) -> Unit,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onSyncAdFilterLists: () -> Unit,
    onAddCustomAdFilterList: (title: String, url: String, category: String) -> Unit,
    onDeleteCustomAdFilterList: (String) -> Unit,
    onAddCustomAdRule: (String, String?, String?) -> Unit,
    onUpdateCustomAdRule: (com.aistudio.netgate.data.local.AdCustomRuleEntity) -> Unit,
    onToggleCustomAdRule: (String, Boolean) -> Unit,
    onDeleteCustomAdRule: (String) -> Unit,
    onClearCustomAdRuleOperation: () -> Unit,
    onSetFamilySafeSearchMode: (com.aistudio.netgate.data.model.SafeSearchMode) -> Unit,
    onSetFamilyYoutubeRestrictionMode: (YouTubeRestrictedMode) -> Unit,
    onSetFamilyAdultContentFiltering: (AdultContentFilteringConfig) -> Unit,
    onSetFamilyEnabledProviders: (Set<String>) -> Unit,
    onSetFamilyPolicyExceptions: (com.aistudio.netgate.data.model.FamilyPolicyExceptions) -> Unit,
    onDiscardFamilyPolicyDraft: () -> Unit,
    onSaveFamilyPolicy: () -> Unit,
    onToggleYoutubeAdBlock: (Boolean) -> Unit,
    onToggleEssentialPassthrough: (Boolean) -> Unit,
    onToggleUseDohUpstream: (Boolean) -> Unit,
    onToggleHttpsProxy: (Boolean) -> Unit,
    onSelectProxyPort: (Int) -> Unit,
    onToggleProxyStripTracking: (Boolean) -> Unit,
    onToggleSafeSearch: (Boolean) -> Unit,
    onSelectYoutubeMode: (YouTubeRestrictedMode) -> Unit,
    onSelectSniPreset: (SniProxyPreset) -> Unit,
    onSaveCustomSniProxy: (host: String, port: Int) -> Unit,
    onSelectDpiMode: (DpiBypassMode) -> Unit,
    onSelectDpiChunkSize: (Int) -> Unit,
    onToggleDpiIdleKeepAlive: (Boolean) -> Unit,
    onToggleBlockQuic: (Boolean) -> Unit,
    onToggleAntiDnsPoison: (Boolean) -> Unit,
    onSelectDnsTransportMode: (DnsTransportMode) -> Unit,
    onFlushDpiCache: () -> Unit,
    onClearDnsLogs: () -> Unit,
    onOpenDnsProtection: () -> Unit,
    onOpenDpiLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
                        if (advancedDestination == AdvancedDestination.PER_APP) {
                            PerAppAdBlockContent(
                                installedApps = allManagedApps,
                                customAdRules = customAdRules,
                                loadIcon = loadIcon,
                                onAddCustomAdRule = onAddCustomAdRule,
                                onUpdateCustomAdRule = onUpdateCustomAdRule,
                                onToggleCustomAdRule = onToggleCustomAdRule,
                                onDeleteCustomAdRule = onDeleteCustomAdRule,
                                onClearCustomAdRuleOperation = onClearCustomAdRuleOperation,
                                customAdRuleOperation = customAdRuleOperation,
                                onBack = { onAdvancedDestinationChange(AdvancedDestination.HOME) },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (advancedDestination == AdvancedDestination.FILTER_LISTS) {
                            FilterListManagementContent(
                                state = state,
                                onToggleAdFilterList = onToggleAdFilterList,
                                onSyncAdFilterLists = onSyncAdFilterLists,
                                onAddCustomAdFilterList = onAddCustomAdFilterList,
                                onDeleteCustomAdFilterList = onDeleteCustomAdFilterList,
                                onBack = { onAdvancedDestinationChange(AdvancedDestination.HOME) },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (advancedDestination == AdvancedDestination.SEARCH_PROTECTION) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 760.dp)
                                        .align(Alignment.TopCenter)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        OutlinedButton(
                                            onClick = { onAdvancedDestinationChange(AdvancedDestination.HOME) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Back") }
                                    }
                                    item {
                                        SearchProtectionCard(
                                            familyState = familyProtectionState,
                                            adultLists = state.adFilterLists.filter { it.category == "Adult" },
                                            isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                            onSetSafeSearchMode = onSetFamilySafeSearchMode,
                                            onSetYoutubeMode = onSetFamilyYoutubeRestrictionMode,
                                            onSetAdultConfig = onSetFamilyAdultContentFiltering,
                                            onToggleProvider = { id, enabled ->
                                                val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                                val ids = current?.enabledProviderIds ?: emptySet()
                                                onSetFamilyEnabledProviders(if (enabled) ids + id else ids - id)
                                            },
                                            onToggleExcludedProvider = { id, excluded ->
                                                val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                                val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                                val next = if (excluded) currentExceptions.excludedProviderIds + id else currentExceptions.excludedProviderIds - id
                                                onSetFamilyPolicyExceptions(currentExceptions.copy(excludedProviderIds = next))
                                            },
                                            onSetExceptionDomains = { domains ->
                                                val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                                val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                                onSetFamilyPolicyExceptions(currentExceptions.copy(allowedDomains = domains))
                                            },
                                            onToggleYoutubeAdBlock = onToggleYoutubeAdBlock,
                                            onSyncAdFilterLists = onSyncAdFilterLists,
                                            onSave = onSaveFamilyPolicy,
                                            onDiscard = onDiscardFamilyPolicyDraft,
                                            showInlineSaveBar = true
                                        )
                                    }
                                }
                            }
                        } else if (advancedDestination == AdvancedDestination.CONTENT_PROTECTION) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 760.dp)
                                        .align(Alignment.TopCenter)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        OutlinedButton(
                                            onClick = { onAdvancedDestinationChange(AdvancedDestination.HOME) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Back") }
                                    }
                                    item {
                                        ContentProtectionCard(
                                            familyState = familyProtectionState,
                                            adultLists = state.adFilterLists.filter { it.category == "Adult" },
                                            isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                            onSetSafeSearchMode = onSetFamilySafeSearchMode,
                                            onSetYoutubeMode = onSetFamilyYoutubeRestrictionMode,
                                            onSetAdultConfig = onSetFamilyAdultContentFiltering,
                                            onToggleProvider = { id, enabled ->
                                                val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                                val ids = current?.enabledProviderIds ?: emptySet()
                                                onSetFamilyEnabledProviders(if (enabled) ids + id else ids - id)
                                            },
                                            onToggleExcludedProvider = { id, excluded ->
                                                val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                                val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                                val next = if (excluded) currentExceptions.excludedProviderIds + id else currentExceptions.excludedProviderIds - id
                                                onSetFamilyPolicyExceptions(currentExceptions.copy(excludedProviderIds = next))
                                            },
                                            onSetExceptionDomains = { domains ->
                                                val current = familyProtectionState.draftPolicy ?: familyProtectionState.resolvedPolicy?.effectivePolicy
                                                val currentExceptions = current?.exceptions ?: com.aistudio.netgate.data.model.FamilyPolicyExceptions()
                                                onSetFamilyPolicyExceptions(currentExceptions.copy(allowedDomains = domains))
                                            },
                                            onToggleYoutubeAdBlock = onToggleYoutubeAdBlock,
                                            onSyncAdFilterLists = onSyncAdFilterLists,
                                            onSave = onSaveFamilyPolicy,
                                            onDiscard = onDiscardFamilyPolicyDraft,
                                            showInlineSaveBar = true
                                        )
                                    }
                                }
                            }
                        } else {
                        val hasUnsavedFamilyPolicy = familyProtectionState.draftPolicy != null
                        val isDark = LocalIsDarkTheme.current
                        val barAccent = if (isDark) WifiAccent else WifiAccentDeep
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp)
                                    .align(Alignment.TopCenter)
                                    .testTag("ad_blocker_advanced_list"),
                                contentPadding = PaddingValues(
                                    start = sidePadding,
                                    end = sidePadding,
                                    top = 8.dp,
                                    bottom = listBottomPadding + if (hasUnsavedFamilyPolicy) 76.dp else 0.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isWide) {
                                    item(key = "advanced_top_bento") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(modifier = Modifier.weight(1.1f)) {
                                                ProtectionCoverageMatrixCard(
                                                    familyState = familyProtectionState,
                                                    isFirewallActive = isFirewallActive,
                                                    isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                                    enabledCustomRuleCount = customAdRules.count { it.isEnabled }
                                                )
                                            }
                                            Box(modifier = Modifier.weight(0.9f)) {
                                                FrostedSurface(
                                                    shape = RoundedCornerShape(20.dp),
                                                    borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "Filter Lists",
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = if (state.isSyncingAdLists) {
                                                                "Refreshing filter lists..."
                                                            } else if (state.adFilterSyncError != null) {
                                                                state.adFilterSyncError
                                                            } else if (state.adFilterLists.isEmpty()) {
                                                                "No filter lists available."
                                                            } else if (!isFirewallActive) {
                                                                "Configured only. Firewall is inactive."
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
                                                        OutlinedButton(
                                                            onClick = { onAdvancedDestinationChange(AdvancedDestination.FILTER_LISTS) },
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text("Manage Filter Lists")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    item(key = "protection_coverage_matrix_card") {
                                        ProtectionCoverageMatrixCard(
                                            familyState = familyProtectionState,
                                            isFirewallActive = isFirewallActive,
                                            isYoutubeAdBlockEnabled = state.isYoutubeAdBlockEnabled,
                                            enabledCustomRuleCount = customAdRules.count { it.isEnabled }
                                        )
                                    }
                                    item(key = "advanced_filter_lists_entry") {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            OutlinedButton(
                                                onClick = { onAdvancedDestinationChange(AdvancedDestination.FILTER_LISTS) },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Manage Filter Lists")
                                            }
                                            Text(
                                                text = if (state.isSyncingAdLists) {
                                                    "Refreshing filter lists..."
                                                } else if (state.adFilterSyncError != null) {
                                                    state.adFilterSyncError
                                                } else if (state.adFilterLists.isEmpty()) {
                                                    "No filter lists available."
                                                } else if (!isFirewallActive) {
                                                    "Configured only. Firewall is inactive."
                                                } else {
                                                    "${state.adFilterLists.count { it.isEnabled }} of ${state.adFilterLists.size} enabled"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (state.adFilterSyncError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (state.skippedFilterListCount > 0) {
                                                Text(
                                                    text = "${state.skippedFilterListCount} list(s) skipped due to memory limits.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                item(key = "search_protection_summary") {
                                    AdvancedSummaryCard(
                                        title = "Search Protection",
                                        subtitle = "Safe Search, YouTube restrictions, and provider filtering.",
                                        status = searchProtectionStatus(familyProtectionState, state.isYoutubeAdBlockEnabled),
                                        actionText = "Open Search Protection",
                                        onOpen = { onAdvancedDestinationChange(AdvancedDestination.SEARCH_PROTECTION) }
                                    )
                                }
                                item(key = "content_protection_summary") {
                                    AdvancedSummaryCard(
                                        title = "Content Protection",
                                        subtitle = "Adult content filtering and YouTube ad blocking.",
                                        status = contentProtectionStatus(familyProtectionState, state.isYoutubeAdBlockEnabled),
                                        actionText = "Open Content Protection",
                                        onOpen = { onAdvancedDestinationChange(AdvancedDestination.CONTENT_PROTECTION) }
                                    )
                                }
                                item(key = "privacy_protection_summary") {
                                    AdvancedSummaryCard(
                                        title = "Privacy Protection",
                                        subtitle = "Available network privacy features and their limits.",
                                        status = "DoH upstream, essential passthrough, and HTTPS proxy settings are configured elsewhere. No additional privacy switches are implemented here.",
                                        actionText = null,
                                        onOpen = null
                                    )
                                }
                                item(key = "custom_rules_summary") {
                                    AdvancedSummaryCard(
                                        title = "Custom Blocking Rules",
                                        subtitle = "Global and custom domain rules apply across apps. Per-App rules apply only when NetGate can identify one exact originating app.",
                                        status = "${customAdRules.count { it.isEnabled }} of ${customAdRules.size} custom rules enabled.",
                                        actionText = null,
                                        onOpen = null
                                    )
                                }
                                item(key = "custom_ad_rules_card") {
                                    CustomAdRulesCard(
                                        rules = customAdRules,
                                        installedApps = allManagedApps.map {
                                            com.aistudio.netgate.data.model.InstalledAppInfo(
                                                packageName = it.packageName,
                                                appName = it.appName,
                                                isSystemApp = it.isSystemApp,
                                                hasInternetPermission = it.hasInternetPermission
                                            )
                                        },
                                        activeProfileId = familyProtectionState.activeProfileId,
                                        operation = customAdRuleOperation,
                                        onAdd = { ruleType, domain, appPackage ->
                                            onAddCustomAdRule(ruleType, domain, appPackage)
                                        },
                                        onUpdate = onUpdateCustomAdRule,
                                        onToggle = onToggleCustomAdRule,
                                        onDelete = onDeleteCustomAdRule,
                                        onClearOperation = onClearCustomAdRuleOperation
                                    )
                                }
                                item(key = "per_app_adblock_summary") {
                                    AdvancedSummaryCard(
                                        title = "Per-App AdBlocking",
                                        subtitle = "App-specific policy depends on reliable exact attribution.",
                                        status = "${allManagedApps.size} managed apps.",
                                        actionText = "Manage Per-App AdBlocking",
                                        onOpen = { onAdvancedDestinationChange(AdvancedDestination.PER_APP) }
                                    )
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = hasUnsavedFamilyPolicy,
                                enter = fadeIn() + slideInVertically { it / 2 },
                                exit = fadeOut() + slideOutVertically { it / 2 },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .widthIn(max = 760.dp)
                                    .padding(
                                        start = sidePadding,
                                        end = sidePadding,
                                        bottom = (listBottomPadding - 8.dp).coerceAtLeast(12.dp)
                                    )
                            ) {
                                UnsavedPolicyBarContent(
                                    accent = barAccent,
                                    isDark = isDark,
                                    onDiscard = onDiscardFamilyPolicyDraft,
                                    onSave = onSaveFamilyPolicy,
                                    isSaving = familyProtectionState.isSaving,
                                    modifier = Modifier.testTag("floating_unsaved_policy_bar")
                                )
                            }
                        }
                        } // close else (HOME)
}

@Composable
internal fun AdvancedSummaryCard(
    title: String,
    subtitle: String,
    status: String,
    actionText: String?,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (actionText != null && onOpen != null) {
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(actionText)
                }
            }
        }
    }
}

private fun searchProtectionStatus(
    familyState: FamilyProtectionUiState,
    isYoutubeAdBlockEnabled: Boolean
): String {
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val safeSearch = policy?.safeSearchMode?.name ?: "OFF"
    val youtube = policy?.youtubeRestrictionMode?.name ?: "OFF"
    return "Safe Search: $safeSearch. YouTube restrictions: $youtube. YouTube ad blocking: ${if (isYoutubeAdBlockEnabled) "enabled" else "disabled"}."
}

private fun contentProtectionStatus(
    familyState: FamilyProtectionUiState,
    isYoutubeAdBlockEnabled: Boolean
): String {
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val adultEnabled = policy?.adultContentFiltering?.isEnabled == true
    return "Adult content filtering: ${if (adultEnabled) "enabled" else "disabled"}. YouTube ad blocking: ${if (isYoutubeAdBlockEnabled) "enabled" else "disabled"}."
}
