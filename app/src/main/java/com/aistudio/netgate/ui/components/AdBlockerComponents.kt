package com.aistudio.netgate.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.SniProxyPreset
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.glassGlow
import com.aistudio.netgate.ui.theme.providerAccent
import com.aistudio.netgate.ui.theme.WifiAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DnsLogFilter(val label: String) {
    ALL("All"),
    ADS_BLOCKED("Ads Blocked"),
    ALLOWED("Allowed")
}

@Composable
fun AdBlockerHeroCard(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    onToggleAdBlocker: (Boolean) -> Unit,
    onSyncFilterLists: () -> Unit,
    onToggleEssentialPassthrough: (Boolean) -> Unit,
    onToggleUseDohUpstream: (Boolean) -> Unit,
    onRequestEnableFirewall: () -> Unit,
    analytics: AdAnalyticsSummary = state.analytics,
    duplicatesRemovedCount: Int = state.duplicatesRemovedCount,
    compressedCacheBytes: Long = state.compressedCacheBytes,
    avgLookupLatencyMicros: Long = state.avgLookupLatencyMicros,
    skippedFilterListCount: Int = state.skippedFilterListCount,
    showUpstreamAndPassthroughInHero: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Status colour: green while the blocker is on, red while it is off.
    val activeAccent = if (state.isAdBlockerEnabled) EmeraldPrimary else BlockedRed

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val heroShape = RoundedCornerShape(22.dp)

    FrostedSurface(
        shape = heroShape,
        borderAccent = activeAccent.copy(alpha = 0.50f),
        glowAccent = if (state.isAdBlockerEnabled) activeAccent else null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = heroShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = activeAccent
                    )
                } else {
                    Modifier
                }
            )
            .testTag("ad_blocker_hero_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isAurora) {
                        AuroraBubbleOrb(
                            diameter = 50.dp,
                            isActive = state.isAdBlockerEnabled,
                            accentGlow = activeAccent
                        ) {
                            AuroraAnimatedIcon(
                                imageVector = AuroraBubbleIcons.AdBlock,
                                contentDescription = null,
                                tint = activeAccent,
                                animate = state.isAdBlockerEnabled,
                                pulseHalo = state.isAdBlockerEnabled,
                                size = 22.dp
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = activeAccent.copy(alpha = 0.16f),
                            modifier = Modifier
                                .size(40.dp)
                                .glassGlow(
                                    color = activeAccent,
                                    enabled = state.isAdBlockerEnabled,
                                    shape = CircleShape,
                                    intensity = 0.70f,
                                    blurRadius = 9.dp
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.isAdBlockerEnabled) {
                                        Icons.Rounded.GppGood
                                    } else {
                                        Icons.Rounded.Security
                                    },
                                    contentDescription = null,
                                    tint = activeAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Content & Safety Blocker",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                !state.isAdBlockerEnabled -> "Off • Block ads, trackers & safety threats"
                                isFirewallActive -> "Active • Blocking ads & enforcing safety"
                                else -> "Ready • Enable NetGate Firewall to start filtering"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                !state.isAdBlockerEnabled -> BlockedRed
                                isFirewallActive -> EmeraldPrimary
                                else -> WarningAmber
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                NetGateSwitch(
                    checked = state.isAdBlockerEnabled,
                    onCheckedChange = { enabled ->
                        onToggleAdBlocker(enabled)
                        if (enabled && !isFirewallActive) {
                            onRequestEnableFirewall()
                        }
                    },
                    compact = false,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = activeAccent
                    ),
                    modifier = Modifier.testTag("ad_blocker_master_switch")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdStatPill(
                    label = "Session Ads",
                    value = state.blockedAdsCount.toString(),
                    accent = BlockedRed,
                    modifier = Modifier.weight(1f)
                )
                AdStatPill(
                    label = "Lifetime",
                    value = formatCompactNumber(state.lifetimeAdsBlockedCount),
                    accent = WifiAccent,
                    modifier = Modifier.weight(1f)
                )
                AdStatPill(
                    label = "Domains",
                    value = formatCompactNumber(state.loadedAdDomainsCount.toLong()),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(12.dp))

            AdAnalyticsMetricsSection(
                analytics = analytics,
                duplicatesRemovedCount = duplicatesRemovedCount,
                compressedCacheBytes = compressedCacheBytes,
                avgLookupLatencyMicros = avgLookupLatencyMicros,
                skippedFilterListCount = skippedFilterListCount
            )

            if (state.isAdBlockerEnabled && !isFirewallActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRequestEnableFirewall,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ad_blocker_enable_firewall_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Activate Firewall & Ad Blocker")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FilledTonalButton(
                onClick = onSyncFilterLists,
                enabled = !state.isSyncingAdLists,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("sync_ad_lists_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (state.isSyncingAdLists) {
                        "Downloading Filter Lists…"
                    } else {
                        "Sync Enabled Filter Lists"
                    }
                )
            }

            if (state.isSyncingAdLists) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (showUpstreamAndPassthroughInHero) {
                Spacer(modifier = Modifier.height(10.dp))

                AdOptionToggleRow(
                    title = "${state.selectedUpstreamDns.title} DoH Upstream",
                    subtitle = "Encrypt allowed DNS lookups via HTTPS (automatic UDP/53 fallback)",
                    checked = state.useDohUpstream,
                    onCheckedChange = onToggleUseDohUpstream,
                    testTag = "ad_doh_upstream_switch",
                    accent = state.selectedUpstreamDns.providerAccent()
                )

                Spacer(modifier = Modifier.height(8.dp))

                AdOptionToggleRow(
                    title = "Essential OS & Push Passthrough",
                    subtitle = "Always allow connectivity checks, payment gateways & FCM push services",
                    checked = state.isEssentialPassthroughEnabled,
                    onCheckedChange = onToggleEssentialPassthrough,
                    testTag = "ad_essential_passthrough_switch"
                )
            }
        }
    }
}

@Composable
fun AdUpstreamAndPassthroughCard(
    upstreamTitle: String,
    useDohUpstream: Boolean,
    isEssentialPassthroughEnabled: Boolean,
    onToggleUseDohUpstream: (Boolean) -> Unit,
    onToggleEssentialPassthrough: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val upstreamAccent = com.aistudio.netgate.data.model.UpstreamDnsServer.entries
        .firstOrNull { it.title.equals(upstreamTitle, ignoreCase = true) }
        ?.providerAccent()
        ?: if (upstreamTitle.contains("Cloudflare", ignoreCase = true)) CloudflareOrange else MaterialTheme.colorScheme.primary
    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = upstreamAccent.copy(alpha = 0.34f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_upstream_passthrough_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdOptionToggleRow(
                title = "$upstreamTitle DoH Upstream",
                subtitle = "Encrypt allowed DNS lookups via HTTPS",
                checked = useDohUpstream,
                onCheckedChange = onToggleUseDohUpstream,
                testTag = "ad_doh_upstream_switch",
                accent = upstreamAccent
            )
            AdOptionToggleRow(
                title = "Essential OS & Push Passthrough",
                subtitle = "Always allow connectivity checks & FCM push",
                checked = isEssentialPassthroughEnabled,
                onCheckedChange = onToggleEssentialPassthrough,
                testTag = "ad_essential_passthrough_switch"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafeSearchAndYoutubeCard(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    onToggleSafeSearch: (Boolean) -> Unit,
    onSelectYoutubeMode: (YouTubeRestrictedMode) -> Unit,
    onToggleYoutubeAdBlock: (Boolean) -> Unit,
    onRequestEnableFirewall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAnySafetyActive = state.isSafeSearchEnabled ||
        state.youtubeRestrictedMode != YouTubeRestrictedMode.OFF ||
        state.isYoutubeAdBlockEnabled
    // Green while enforcing, amber while waiting for firewall, cyan-blue when standby so the icon stays vivid.
    val accent = when {
        isAnySafetyActive && isFirewallActive -> EmeraldPrimary
        isAnySafetyActive -> WarningAmber
        else -> WifiAccent
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = if (isAnySafetyActive) accent.copy(alpha = 0.45f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("safesearch_youtube_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FamilyRestroom,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "SafeSearch & YouTube Guard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isAnySafetyActive) {
                            Text(
                                text = if (isFirewallActive) {
                                    "Active • ${state.safeRewriteCount} safe DNS rewrites applied"
                                } else {
                                    "Ready — enable NetGate Firewall to enforce"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = accent
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AdOptionToggleRow(
                title = "SafeSearch (Google, Bing, DDG)",
                subtitle = "Enforces strict SafeSearch VIPs across browsers",
                checked = state.isSafeSearchEnabled,
                onCheckedChange = { enabled ->
                    onToggleSafeSearch(enabled)
                    if (enabled && !isFirewallActive) {
                        onRequestEnableFirewall()
                    }
                },
                testTag = "safesearch_switch"
            )

            Spacer(modifier = Modifier.height(8.dp))

            AdOptionToggleRow(
                title = "YouTube Ad Blocker",
                subtitle = "Blocks YouTube ad-break tracking & doubleclick",
                checked = state.isYoutubeAdBlockEnabled,
                onCheckedChange = { enabled ->
                    onToggleYoutubeAdBlock(enabled)
                    if (enabled && !isFirewallActive) {
                        onRequestEnableFirewall()
                    }
                },
                testTag = "youtube_adblock_switch"
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "YouTube Restricted Mode (Kids Safety)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = state.youtubeRestrictedMode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            val ytModes = YouTubeRestrictedMode.entries
            GlassTabs(
                items = ytModes.map { mode ->
                    GlassTabItem(
                        label = mode.title,
                        testTag = "youtube_mode_${mode.name.lowercase()}"
                    )
                },
                selectedIndex = ytModes.indexOf(state.youtubeRestrictedMode),
                onSelect = { index ->
                    val mode = ytModes[index]
                    onSelectYoutubeMode(mode)
                    if (mode != YouTubeRestrictedMode.OFF && !isFirewallActive) {
                        onRequestEnableFirewall()
                    }
                },
                variant = GlassTabVariant.CHIP,
                forceEqualWidth = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HttpsFilteringProxyCard(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    onToggleHttpsProxy: (Boolean) -> Unit,
    onSelectProxyPort: (Int) -> Unit,
    onToggleStripTracking: (Boolean) -> Unit,
    onSelectSniPreset: (SniProxyPreset) -> Unit,
    onSaveCustomSniProxy: (host: String, port: Int) -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onCopiedEndpoint: (String) -> Unit,
    collapsibleDetails: Boolean = false,
    initiallyExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val endpoint = "127.0.0.1:${state.httpsProxyPort}"
    val primaryAccent = MaterialTheme.colorScheme.primary
    // Green while running, amber while waiting for the firewall, red while off.
    val activeAccent = when {
        state.isHttpsProxyEnabled && isFirewallActive && state.isHttpsProxyActive -> EmeraldPrimary
        state.isHttpsProxyEnabled -> WarningAmber
        else -> BlockedRed
    }
    var customHostInput by remember(state.customSniProxyHost) {
        mutableStateOf(state.customSniProxyHost)
    }
    var customPortInput by remember(state.customSniProxyPort) {
        mutableStateOf(state.customSniProxyPort.toString())
    }
    var detailsExpanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (detailsExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "sni_presets_chevron"
    )

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val proxyCardShape = RoundedCornerShape(22.dp)

    FrostedSurface(
        shape = proxyCardShape,
        borderAccent = activeAccent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = proxyCardShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = activeAccent
                    )
                } else {
                    Modifier
                }
            )
            .testTag("https_filtering_proxy_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isAurora) {
                        AuroraBubbleOrb(
                            diameter = 48.dp,
                            isActive = state.isHttpsProxyEnabled,
                            accentGlow = activeAccent
                        ) {
                            AuroraAnimatedIcon(
                                imageVector = AuroraBubbleIcons.ShieldCheck,
                                contentDescription = null,
                                tint = activeAccent,
                                animate = state.isHttpsProxyEnabled,
                                pulseHalo = state.isHttpsProxyEnabled,
                                size = 22.dp
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = activeAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.40f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.isHttpsProxyEnabled) {
                                        Icons.Rounded.GppGood
                                    } else {
                                        Icons.Rounded.GppBad
                                    },
                                    contentDescription = null,
                                    tint = activeAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (collapsibleDetails) "SNI Proxy & HTTPS" else "SNI Proxy & HTTPS Filter",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                !state.isHttpsProxyEnabled ->
                                    "Inspects CONNECT hosts, TLS SNI & ad URLs with presets"
                                isFirewallActive && state.isHttpsProxyActive ->
                                    "${state.sniProxyPreset.title} • $endpoint"
                                else ->
                                    "Ready on $endpoint — activate Firewall to start"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.isHttpsProxyEnabled) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                NetGateSwitch(
                    checked = state.isHttpsProxyEnabled,
                    onCheckedChange = { enabled ->
                        onToggleHttpsProxy(enabled)
                        if (enabled && !isFirewallActive) {
                            onRequestEnableFirewall()
                        }
                    },
                    compact = false,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = activeAccent
                    ),
                    modifier = Modifier.testTag("https_proxy_master_switch")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val isDarkMode = LocalIsDarkTheme.current
            if (collapsibleDetails) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdStatPill(
                        label = "PROXY BLOCKED",
                        value = state.blockedProxyRequestsCount.toString(),
                        accent = BlockedRed,
                        centered = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    AdStatPill(
                        label = "RELAYED",
                        value = state.allowedProxyRequestsCount.toString(),
                        accent = EmeraldPrimary,
                        centered = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDarkMode) 0.36f else 0.72f),
                    border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("NetGate Proxy", endpoint))
                            onCopiedEndpoint(endpoint)
                        }
                        .testTag("copy_https_proxy_endpoint")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LOCAL PROXY ENDPOINT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = endpoint,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = WifiAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = WifiAccent.copy(alpha = if (isDarkMode) 0.18f else 0.12f),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy $endpoint",
                                    tint = WifiAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdStatPill(
                        label = "Proxy Blocked",
                        value = state.blockedProxyRequestsCount.toString(),
                        accent = BlockedRed,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    AdStatPill(
                        label = "Relayed",
                        value = state.allowedProxyRequestsCount.toString(),
                        accent = EmeraldPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WifiAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = endpoint,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = WifiAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "SNI Endpoint",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("NetGate Proxy", endpoint))
                                    onCopiedEndpoint(endpoint)
                                },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("copy_https_proxy_endpoint")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy $endpoint",
                                    tint = WifiAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (collapsibleDetails) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        detailsExpanded -> primaryAccent.copy(alpha = if (isDarkMode) 0.16f else 0.10f)
                        isDarkMode -> Color.Black.copy(alpha = 0.22f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            detailsExpanded -> primaryAccent.copy(alpha = 0.48f)
                            isDarkMode -> Color.White.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { detailsExpanded = !detailsExpanded }
                        .testTag("sni_presets_accordion_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Http,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SNI Presets, Ports & Tracking",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = primaryAccent.copy(alpha = 0.16f),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = if (detailsExpanded) "Collapse SNI Presets" else "Expand SNI Presets",
                                    tint = primaryAccent,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(chevronRotation)
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }

            val showBody = !collapsibleDetails || detailsExpanded
            AnimatedVisibility(
                visible = showBody,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDarkMode) {
                        Color.Black.copy(alpha = 0.20f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)
                    },
                    border = BorderStroke(
                        1.dp,
                        primaryAccent.copy(alpha = if (isDarkMode) 0.28f else 0.24f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (collapsibleDetails) 8.dp else 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {

                    Text(
                        text = "SNI Proxy Presets",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.sniProxyPreset.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    val sniPresets = SniProxyPreset.entries
                    GlassChipFlowGroup(
                        items = sniPresets.map { preset ->
                            GlassTabItem(
                                label = preset.title,
                                testTag = "sni_preset_${preset.name.lowercase()}"
                            )
                        },
                        selectedIndex = sniPresets.indexOf(state.sniProxyPreset).takeIf { it >= 0 },
                        onSelect = { index ->
                            onSelectSniPreset(sniPresets[index])
                            if (!isFirewallActive) {
                                onRequestEnableFirewall()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state.sniProxyPreset == SniProxyPreset.CUSTOM_UPSTREAM_SNI) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customHostInput,
                                onValueChange = { customHostInput = it },
                                label = { Text("Upstream Proxy Host / IP") },
                                placeholder = { Text("proxy.example.com") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("custom_sni_host_input")
                            )
                            OutlinedTextField(
                                value = customPortInput,
                                onValueChange = { customPortInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                label = { Text("Port") },
                                placeholder = { Text("8080") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_sni_port_input")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = {
                                val portVal = customPortInput.toIntOrNull() ?: 8080
                                onSaveCustomSniProxy(customHostInput, portVal)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_custom_sni_proxy_button")
                        ) {
                            Text("Apply Upstream SNI Proxy")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val proxyPorts = listOf(8899, 8080, 8888)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Local Port:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GlassTabs(
                            items = proxyPorts.map { presetPort ->
                                GlassTabItem(
                                    label = presetPort.toString(),
                                    testTag = "proxy_port_chip_$presetPort",
                                    showSelectedCheckmark = false
                                )
                            },
                            selectedIndex = proxyPorts.indexOf(state.httpsProxyPort),
                            onSelect = { index -> onSelectProxyPort(proxyPorts[index]) },
                            variant = GlassTabVariant.CHIP,
                            forceEqualWidth = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    AdOptionToggleRow(
                        title = "Strip URL Tracking Parameters",
                        subtitle = "Removes utm_*, fbclid, gclid, igshid & ref params on HTTP requests",
                        checked = state.isProxyStripTrackingParams,
                        onCheckedChange = onToggleStripTracking,
                        testTag = "proxy_strip_tracking_switch"
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdOptionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    accent: Color? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent?.copy(alpha = 0.14f) ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
        border = BorderStroke(
            1.dp,
            accent?.copy(alpha = 0.55f) ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent ?: MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            NetGateSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                compact = true,
                colors = if (accent != null) {
                    SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = accent
                    )
                } else {
                    SwitchDefaults.colors()
                },
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun AdStatPill(
    label: String,
    value: String,
    accent: Color,
    centered: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AdFilterListRow(
    item: AdFilterListItem,
    onToggleEnabled: (Boolean) -> Unit,
    onDeleteCustomList: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = when {
        !item.isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        item.category.contains("Malware", ignoreCase = true) ||
            item.category.contains("Phishing", ignoreCase = true) -> BlockedRed
        else -> EmeraldPrimary
    }

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = if (item.isEnabled) accent.copy(alpha = 0.45f) else null,
        enableBackdropBlur = false,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_filter_list_row_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val syncLabel = if (item.lastSyncedAt > 0L) {
                    "${formatCompactNumber(item.domainCount.toLong())} domains • Synced ${formatTimestampShort(item.lastSyncedAt)}"
                } else {
                    "Not synced yet — tap Sync to download remote hosts"
                }
                Text(
                    text = syncLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.lastSyncedAt > 0L) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onDeleteCustomList != null) {
                IconButton(
                    onClick = onDeleteCustomList,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_custom_filter_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            NetGateSwitch(
                checked = item.isEnabled,
                onCheckedChange = onToggleEnabled,
                compact = true,
                modifier = Modifier.testTag("ad_filter_switch_${item.id}")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DnsLogsFilterCard(
    searchQuery: String,
    selectedFilter: DnsLogFilter,
    totalLogsCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (DnsLogFilter) -> Unit,
    modifier: Modifier = Modifier,
    blockedCount: Int? = null,
    allowedCount: Int? = null,
    compactHeader: Boolean = false,
    showFilterCounts: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = WifiAccent.copy(alpha = 0.36f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(if (compactHeader) 12.dp else 14.dp)) {
            if (!compactHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = WifiAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Live DNS Query Log ($totalLogsCount)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (blockedCount != null && allowedCount != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BlockedRed.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$blockedCount Blocked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BlockedRed,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = EmeraldPrimary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$allowedCount Allowed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap Block or Allow on any lookup to customize your Website Rules instantly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.42f else 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = WifiAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search domains, apps, or rules…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dns_log_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear DNS log search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            val dnsFilters = DnsLogFilter.entries
            val dnsFilterItems = remember(dnsFilters, showFilterCounts, totalLogsCount, blockedCount, allowedCount) {
                dnsFilters.map { filter ->
                    val badge = if (showFilterCounts) {
                        when (filter) {
                            DnsLogFilter.ALL -> totalLogsCount.toString()
                            DnsLogFilter.ADS_BLOCKED -> (blockedCount ?: 0).toString()
                            DnsLogFilter.ALLOWED -> (allowedCount ?: 0).toString()
                        }
                    } else {
                        null
                    }
                    val accentColor = when (filter) {
                        DnsLogFilter.ALL -> WifiAccent
                        DnsLogFilter.ADS_BLOCKED -> BlockedRed
                        DnsLogFilter.ALLOWED -> EmeraldPrimary
                    }
                    GlassTabItem(
                        label = filter.label,
                        badgeText = badge,
                        badgeColor = accentColor,
                        accentColor = accentColor,
                        testTag = "dns_log_filter_${filter.name.lowercase()}"
                    )
                }
            }
            GlassChipFlowGroup(
                items = dnsFilterItems,
                selectedIndex = dnsFilters.indexOf(selectedFilter).takeIf { it >= 0 },
                onSelect = { index -> onSelectFilter(dnsFilters[index]) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun DnsQueryLogRow(
    entry: DnsQueryLogEntry,
    onBlockDomain: (String) -> Unit,
    onAllowDomain: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (entry.status) {
        DnsQueryStatus.BLOCKED_AD -> BlockedRed
        DnsQueryStatus.BLOCKED_WEBSITE -> BlockedRed
        DnsQueryStatus.BLOCKED_HTTPS -> BlockedRed
        DnsQueryStatus.BLOCKED_APP -> WarningAmber
        DnsQueryStatus.PASSTHROUGH -> DataAccent
        DnsQueryStatus.SAFE_REWRITE -> WifiAccent
        DnsQueryStatus.ALLOWED -> EmeraldPrimary
    }
    val isBlocked = entry.status == DnsQueryStatus.BLOCKED_AD ||
        entry.status == DnsQueryStatus.BLOCKED_WEBSITE ||
        entry.status == DnsQueryStatus.BLOCKED_HTTPS ||
        entry.status == DnsQueryStatus.BLOCKED_APP

    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        borderAccent = accent.copy(alpha = 0.35f),
        enableBackdropBlur = false,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dns_log_row_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (entry.status) {
                            DnsQueryStatus.BLOCKED_AD, DnsQueryStatus.BLOCKED_WEBSITE -> Icons.Rounded.Block
                            DnsQueryStatus.BLOCKED_HTTPS -> Icons.Rounded.Http
                            DnsQueryStatus.BLOCKED_APP -> Icons.Rounded.Shield
                            DnsQueryStatus.PASSTHROUGH -> Icons.Rounded.VerifiedUser
                            DnsQueryStatus.SAFE_REWRITE -> Icons.Rounded.FamilyRestroom
                            DnsQueryStatus.ALLOWED -> Icons.Rounded.CheckCircle
                        },
                        contentDescription = entry.status.label,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.domain,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${entry.status.label} • ${entry.reason} • ${formatTimeHms(entry.timestampMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (isBlocked) {
                OutlinedButton(
                    onClick = { onAllowDomain(entry.domain) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dns_log_allow_${entry.domain}")
                ) {
                    Text("Allow", style = MaterialTheme.typography.labelSmall)
                }
            } else {
                OutlinedButton(
                    onClick = { onBlockDomain(entry.domain) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dns_log_block_${entry.domain}")
                ) {
                    Text("Block", style = MaterialTheme.typography.labelSmall, color = BlockedRed)
                }
            }
        }
    }
}

private fun formatCompactNumber(value: Long): String {
    return when {
        value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        value >= 1_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> value.toString()
    }
}

private fun formatTimestampShort(millis: Long): String {
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
}

private fun formatTimeHms(millis: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
}
