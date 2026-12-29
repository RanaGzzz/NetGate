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
fun AdBlockerAnalyticsTab(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    loadIcon: suspend (String) -> ImageBitmap?,
    vpnRuntimeState: com.aistudio.netgate.service.VpnRuntimeState?,
    isBlockedActivityInspectorOpen: Boolean,
    sidePadding: androidx.compose.ui.unit.Dp,
    listBottomPadding: androidx.compose.ui.unit.Dp,
    onOpenBlockedActivity: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .testTag("ad_blocker_analytics_list"),
            contentPadding = PaddingValues(
                start = sidePadding,
                end = sidePadding,
                top = 8.dp,
                bottom = listBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isBlockedActivityInspectorOpen) {
                item(key = "protection_insights_dashboard") {
                    com.aistudio.netgate.ui.components.ProtectionInsightsDashboard(
                        analytics = state.analytics,
                        isThreatShieldActive = isFirewallActive && state.isAdBlockerEnabled,
                        loadIcon = loadIcon,
                        vpnRuntimeState = vpnRuntimeState,
                        onOpenBlockedActivity = onOpenBlockedActivity
                    )
                }
            }
        }
    }
}
