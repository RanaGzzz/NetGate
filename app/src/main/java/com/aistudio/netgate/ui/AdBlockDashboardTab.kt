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
fun AdBlockerDashboardTab(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    familyProtectionState: FamilyProtectionUiState,
    filterListsExpanded: Boolean,
    isWide: Boolean,
    sidePadding: androidx.compose.ui.unit.Dp,
    listBottomPadding: androidx.compose.ui.unit.Dp,
    onToggleAdBlocker: (Boolean) -> Unit,
    onSyncAdFilterLists: () -> Unit,
    onToggleEssentialPassthrough: (Boolean) -> Unit,
    onToggleUseDohUpstream: (Boolean) -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onToggleAdFilterList: (String, Boolean) -> Unit,
    onOpenAddCustomFilterDialog: () -> Unit,
    onDeleteCustomAdFilterList: (String) -> Unit,
    onSelectSmartProtectionProfile: (SmartProtectionProfile) -> Unit,
    onToggleFilterListsExpanded: () -> Unit,
    onOpenPerAppAdBlocking: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenAnalytics: () -> Unit,
    modifier: Modifier = Modifier
) {
                        if (isWide) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("ad_blocker_dashboard_list"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp)
                                ) {
                                    item(key = "ad_blocker_card") {
                                        AdBlockerHeroCard(
                                            state = state,
                                            isFirewallActive = isFirewallActive,
                                            onToggleAdBlocker = onToggleAdBlocker,
                                            onSyncFilterLists = onSyncAdFilterLists,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onRequestEnableFirewall = onRequestEnableFirewall,
                                            showUpstreamAndPassthroughInHero = false
                                        )
                                    }
                                    item(key = "ad_blocker_kpi_bento") {
                                        DashboardKpiBentoStrip(
                                            blockedAdsCount = state.blockedAdsCount,
                                            lifetimeAdsBlockedCount = state.lifetimeAdsBlockedCount,
                                            totalRequests = state.analytics.totalRequests,
                                            totalBlockedRequests = state.analytics.totalBlockedRequests,
                                            loadedDomainsCount = state.loadedAdDomainsCount,
                                            blockedTimestamps = state.analytics.blockedTimestamps,
                                            enabledLists = state.adFilterLists.count { it.isEnabled },
                                            totalLists = state.adFilterLists.size
                                        )
                                    }
                                    item(key = "dashboard_shortcuts") {
                                        DashboardShortcutsRow(
                                            onOpenPerAppAdBlocking = onOpenPerAppAdBlocking,
                                            onOpenAdvanced = onOpenAdvanced,
                                            onOpenAnalytics = onOpenAnalytics
                                        )
                                    }
                                    item(key = "family_protection_summary_card") {
                                        FamilyProtectionSummaryCard(
                                            familyState = familyProtectionState,
                                            modifier = Modifier.testTag("family_protection_summary_card")
                                        )
                                    }
                                    item(key = "ad_upstream_passthrough_card") {
                                        AdUpstreamAndPassthroughCard(
                                            upstreamTitle = state.selectedUpstreamDns.title,
                                            useDohUpstream = state.useDohUpstream,
                                            isEssentialPassthroughEnabled = state.isEssentialPassthroughEnabled,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough
                                        )
                                    }
                                    item(key = "dashboard_filter_lists_toggle") {
                                        FilterListsToggleCard(
                                            expanded = filterListsExpanded,
                                            enabledCount = state.adFilterLists.count { it.isEnabled },
                                            totalCount = state.adFilterLists.size,
                                            onToggle = onToggleFilterListsExpanded
                                        )
                                    }
                                    if (filterListsExpanded) {
                                        item(key = "dashboard_ad_lists_header") {
                                            AdListsHeaderRow(
                                                enabledCount = state.adFilterLists.count { it.isEnabled },
                                                onSyncAll = onSyncAdFilterLists
                                            )
                                        }
                                        adFilterSectionItems(
                                            adFilterLists = state.adFilterLists,
                                            onToggleAdFilterList = onToggleAdFilterList,
                                            onOpenAddCustomFilterDialog = onOpenAddCustomFilterDialog,
                                            onDeleteCustomAdFilterList = onDeleteCustomAdFilterList
                                        )
                                    }
                                }
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp)
                                ) {
                                    item(key = "smart_protection_profile_card") {
                                        SmartProtectionProfileCard(
                                            currentProfile = state.smartProtectionProfile,
                                            onSelectProfile = onSelectSmartProtectionProfile
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 680.dp)
                                        .align(Alignment.TopCenter)
                                        .testTag("ad_blocker_dashboard_list"),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 8.dp,
                                        bottom = listBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "ad_blocker_card") {
                                        AdBlockerHeroCard(
                                            state = state,
                                            isFirewallActive = isFirewallActive,
                                            onToggleAdBlocker = onToggleAdBlocker,
                                            onSyncFilterLists = onSyncAdFilterLists,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onRequestEnableFirewall = onRequestEnableFirewall,
                                            showUpstreamAndPassthroughInHero = false
                                        )
                                    }
                                    item(key = "ad_blocker_kpi_bento") {
                                        DashboardKpiBentoStrip(
                                            blockedAdsCount = state.blockedAdsCount,
                                            lifetimeAdsBlockedCount = state.lifetimeAdsBlockedCount,
                                            totalRequests = state.analytics.totalRequests,
                                            totalBlockedRequests = state.analytics.totalBlockedRequests,
                                            loadedDomainsCount = state.loadedAdDomainsCount,
                                            blockedTimestamps = state.analytics.blockedTimestamps,
                                            enabledLists = state.adFilterLists.count { it.isEnabled },
                                            totalLists = state.adFilterLists.size
                                        )
                                    }
                                    item(key = "dashboard_shortcuts") {
                                        DashboardShortcutsRow(
                                            onOpenPerAppAdBlocking = onOpenPerAppAdBlocking,
                                            onOpenAdvanced = onOpenAdvanced,
                                            onOpenAnalytics = onOpenAnalytics
                                        )
                                    }
                                    item(key = "family_protection_summary_card") {
                                        FamilyProtectionSummaryCard(
                                            familyState = familyProtectionState,
                                            modifier = Modifier.testTag("family_protection_summary_card")
                                        )
                                    }
                                    item(key = "ad_upstream_passthrough_card") {
                                        AdUpstreamAndPassthroughCard(
                                            upstreamTitle = state.selectedUpstreamDns.title,
                                            useDohUpstream = state.useDohUpstream,
                                            isEssentialPassthroughEnabled = state.isEssentialPassthroughEnabled,
                                            onToggleUseDohUpstream = onToggleUseDohUpstream,
                                            onToggleEssentialPassthrough = onToggleEssentialPassthrough
                                        )
                                    }
                                    item(key = "smart_protection_profile_card") {
                                        SmartProtectionProfileCard(
                                            currentProfile = state.smartProtectionProfile,
                                            onSelectProfile = onSelectSmartProtectionProfile
                                        )
                                    }
                                    item(key = "dashboard_filter_lists_toggle") {
                                        FilterListsToggleCard(
                                            expanded = filterListsExpanded,
                                            enabledCount = state.adFilterLists.count { it.isEnabled },
                                            totalCount = state.adFilterLists.size,
                                            onToggle = onToggleFilterListsExpanded
                                        )
                                    }
                                    if (filterListsExpanded) {
                                        item(key = "dashboard_ad_lists_header") {
                                            AdListsHeaderRow(
                                                enabledCount = state.adFilterLists.count { it.isEnabled },
                                                onSyncAll = onSyncAdFilterLists
                                            )
                                        }
                                        adFilterSectionItems(
                                            adFilterLists = state.adFilterLists,
                                            onToggleAdFilterList = onToggleAdFilterList,
                                            onOpenAddCustomFilterDialog = onOpenAddCustomFilterDialog,
                                            onDeleteCustomAdFilterList = onDeleteCustomAdFilterList
                                        )
                                    }
                                }
                            }
                        }
}

@Composable
internal fun DashboardShortcutsRow(
    onOpenPerAppAdBlocking: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenAnalytics: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_shortcuts_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DashboardShortcutButton(
            text = "Per-App",
            iconRes = io.eyram.iconsax.R.drawable.twotone_mobile,
            onClick = onOpenPerAppAdBlocking,
            modifier = Modifier.weight(1f)
        )
        DashboardShortcutButton(
            text = "Advanced",
            iconRes = io.eyram.iconsax.R.drawable.twotone_setting_2,
            onClick = onOpenAdvanced,
            modifier = Modifier.weight(1f)
        )
        DashboardShortcutButton(
            text = "Analytics",
            iconRes = io.eyram.iconsax.R.drawable.twotone_chart,
            onClick = onOpenAnalytics,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DashboardShortcutButton(
    text: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
            containerColor = accent.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
            .heightIn(min = 44.dp)
            .testTag("dashboard_shortcut_$text")
    ) {
        IconsaxTwoToneIcon(
            imageVector = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = iconRes),
            contentDescription = null,
            primaryColor = accent,
            secondaryColor = accent.copy(alpha = 0.5f),
            iconSize = 16.dp,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1
        )
    }
}
