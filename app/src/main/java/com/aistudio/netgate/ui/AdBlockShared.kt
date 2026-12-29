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


enum class AdBlockerTab(val label: String) {
    DASHBOARD("Dashboard"),
    ADVANCED("Advanced"),
    ANALYTICS("Analytics"),
    TEST_CENTER("Protection Test Center")
}

enum class AdvancedDestination { HOME, PER_APP, FILTER_LISTS, SEARCH_PROTECTION, CONTENT_PROTECTION }

@Suppress("UNUSED_PARAMETER")

@Composable
internal fun AdBlockerTopPillTabs(
    selectedTab: AdBlockerTab,
    onSelectTab: (AdBlockerTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = AdBlockerTab.entries
    val tabItems = tabs.map { tab ->
        val (activeIcon, inactiveIcon) = when (tab) {
            AdBlockerTab.DASHBOARD -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor)
            AdBlockerTab.ADVANCED -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting)
            AdBlockerTab.ANALYTICS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart)
            AdBlockerTab.TEST_CENTER -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick) to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
        }
        GlassTabItem(
            label = tab.label,
            testTag = "ad_blocker_tab_${tab.name.lowercase()}",
            activeIcon = activeIcon,
            inactiveIcon = inactiveIcon
        )
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        GlassTabs(
            items = tabItems,
            selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
            onSelect = { index -> onSelectTab(tabs[index]) },
            variant = GlassTabVariant.TOP_SEGMENTED,
            forceEqualWidth = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("ad_blocker_tab_bar")
        )
    }
}

@Composable
internal fun AddCustomFilterButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("open_add_custom_filter_button")
    ) {
        IconsaxTwoToneIcon(
            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_add),
            contentDescription = null,
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            iconSize = 18.dp,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Add Custom Hosts / Filter URL",
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun AdListsHeaderRow(
    enabledCount: Int,
    onSyncAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Filter Lists ($enabledCount active)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        TextButton(
            onClick = onSyncAll,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("sync_current_ad_section_button")
        ) {
            Text("Sync All")
        }
    }
}

internal fun androidx.compose.foundation.lazy.LazyListScope.adFilterSectionItems(
    adFilterLists: List<AdFilterListItem>,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onOpenAddCustomFilterDialog: () -> Unit,
    onDeleteCustomAdFilterList: (String) -> Unit
) {
    item(key = "add_custom_filter_cta") {
        AddCustomFilterButton(onClick = onOpenAddCustomFilterDialog)
    }
    if (adFilterLists.isEmpty()) {
        item(key = "empty_ad_filters") {
            EmptyWebsiteRulesCard(
                title = "Loading ad filter lists…",
                subtitle = "Built-in ad & tracker protection core is active whenever Ad Blocker is turned on.",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_filter)
            )
        }
    } else {
        items(items = adFilterLists, key = { "adlist_${it.id}" }) { item ->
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

@Composable
fun AddCustomFilterListDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, url: String, category: String) -> Unit
) {
    var titleInput by rememberSaveable { mutableStateOf("") }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var categoryInput by rememberSaveable { mutableStateOf("Custom") }

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Filter List") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Supports Hosts (0.0.0.0), Adblock (||domain^), and OISD wildcard (*.domain) lists over HTTPS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("List Name") },
                    placeholder = { Text("e.g. HaGeZi Light") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_filter_title_input")
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("HTTPS Filter URL") },
                    placeholder = { Text("https://example.com/hosts.txt") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_filter_url_input")
                )
                OutlinedTextField(
                    value = categoryInput,
                    onValueChange = { categoryInput = it },
                    label = { Text("Category Tag") },
                    placeholder = { Text("Ads & Trackers") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_filter_category_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(titleInput, urlInput, categoryInput) },
                enabled = urlInput.trim().startsWith("https://", ignoreCase = true),
                modifier = Modifier.testTag("confirm_add_custom_filter_button")
            ) {
                Text("Add List")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun DashboardKpiBentoStrip(
    blockedAdsCount: Long,
    lifetimeAdsBlockedCount: Long,
    totalRequests: Long,
    totalBlockedRequests: Long,
    loadedDomainsCount: Int,
    blockedTimestamps: List<Long>,
    enabledLists: Int,
    totalLists: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val sparkPrimary = if (isDark) WifiAccent else WifiAccentDeep
    val sparkSecondary = MaterialTheme.colorScheme.tertiary
    val sparklineValues = remember(blockedTimestamps) {
        buildSparklineSeries(blockedTimestamps = blockedTimestamps, barCount = 14)
    }
    val healthRatio = if (totalLists > 0) (enabledLists.toFloat() / totalLists.toFloat()).coerceIn(0f, 1f) else 0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_blocker_kpi_bento_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FrostedSurface(
            shape = RoundedCornerShape(18.dp),
            borderAccent = sparkPrimary.copy(alpha = 0.28f),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Session activity",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Blocked ads",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = blockedAdsCount.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = sparkPrimary,
                            maxLines = 1
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Blocked decisions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = totalBlockedRequests.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = sparkPrimary,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = "Observed requests this session: $totalRequests",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                MiniBarSparkline(
                    values = sparklineValues,
                    primaryColor = sparkPrimary,
                    secondaryColor = sparkSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                )
                Text(
                    text = "Blocked decisions are DNS/HTTP/HTTPS matches, not confirmed prevention.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FrostedSurface(
            shape = RoundedCornerShape(18.dp),
            borderAccent = EmeraldPrimary.copy(alpha = 0.28f),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Coverage & lists",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lifetime blocked",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = lifetimeAdsBlockedCount.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            maxLines = 1
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Loaded domains",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = loadedDomainsCount.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = "Loaded domain count is an estimate.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter health",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "$enabledLists/$totalLists",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (enabledLists > 0) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                ProportionalMeterBar(
                    fraction = healthRatio,
                    startColor = EmeraldPrimary,
                    endColor = sparkPrimary,
                    height = 6.dp
                )
                Text(
                    text = if (totalLists > 0) "$enabledLists active lists" else "No lists loaded",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun FilterListsToggleCard(
    expanded: Boolean,
    enabledCount: Int,
    totalCount: Int,
    onToggle: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        borderAccent = if (expanded) accent.copy(alpha = 0.36f) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Filter Lists",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$enabledCount/$totalCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Icon(
                imageVector = ImageVector.vectorResource(
                    id = if (expanded) IconsaxR.drawable.twotone_arrow_up else IconsaxR.drawable.twotone_arrow_down
                ),
                contentDescription = if (expanded) "Collapse filter lists" else "Expand filter lists",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ProtectionCoverageMatrixCard(
    familyState: FamilyProtectionUiState,
    isFirewallActive: Boolean,
    isYoutubeAdBlockEnabled: Boolean,
    enabledCustomRuleCount: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val policy = familyState.draftPolicy ?: familyState.resolvedPolicy?.effectivePolicy
    val safeSearchActive = (policy?.safeSearchMode ?: com.aistudio.netgate.data.model.SafeSearchMode.OFF) !=
        com.aistudio.netgate.data.model.SafeSearchMode.OFF
    val youtubeActive = (policy?.youtubeRestrictionMode ?: YouTubeRestrictedMode.OFF) != YouTubeRestrictedMode.OFF ||
        isYoutubeAdBlockEnabled
    val adultActive = policy?.adultContentFiltering?.isEnabled == true
    val customActive = enabledCustomRuleCount > 0

    val layers = listOf(
        CoverageLayer("safe_search", "Safe Search", safeSearchActive, if (isDark) WifiAccent else WifiAccentDeep),
        CoverageLayer("youtube", "YouTube", youtubeActive, MaterialTheme.colorScheme.tertiary),
        CoverageLayer("adult", "Adult Lists", adultActive, BlockedRed),
        CoverageLayer("custom", "Custom", customActive, EmeraldPrimary)
    )
    val configuredCount = layers.count { it.active }
    val enforcedCount = if (isFirewallActive) configuredCount else 0

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("protection_coverage_matrix_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Protection Status",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.48f else 0.72f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f))
                ) {
                    Text(
                        text = "Profile: ${familyState.activeProfileId}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            StackedCoverageBar(layers = layers)
                            Text(
                    text = "$enforcedCount of ${layers.size} layers enforced",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = if (enforcedCount > 0) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isFirewallActive) {
                Text(
                    text = if (configuredCount > 0) {
                        "Configured only. Firewall is inactive, so enforcement is unavailable."
                    } else {
                        "Firewall is inactive. Configure layers above; enforcement starts when the firewall runs."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

