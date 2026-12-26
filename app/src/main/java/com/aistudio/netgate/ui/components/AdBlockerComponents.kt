package com.aistudio.netgate.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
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
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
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

    val adBlockEnabled = state.isAdBlockerEnabled
    val adBlockActive = adBlockEnabled && isFirewallActive
    val adBlockAnimationPolicy = LocalAnimationPolicy.current
    val adBlockProgress = rememberLifecycleMotionProgress(
        active = adBlockAnimationPolicy.infiniteAnimationsEnabled,
        durationMillis = if (adBlockActive) 1500 else if (adBlockEnabled) 2600 else 3400,
        label = "adblock_icon_intercept"
    ).value
    val adBlockNeutral = MaterialTheme.colorScheme.onSurfaceVariant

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
        Column(modifier = Modifier.padding(12.dp)) {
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
                            AuroraAnimatedTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden),
                                contentDescription = null,
                                primaryColor = activeAccent,
                                secondaryColor = activeAccent.copy(alpha = 0.5f),
                                animate = true,
                                pulseHalo = state.isAdBlockerEnabled,
                                size = 22.dp,
                                scaleAmplitude = if (state.isAdBlockerEnabled) 0.09f else 0.04f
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
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val shieldColor = if (adBlockEnabled) activeAccent else adBlockNeutral
                                    // Incoming request indicator approaching the shield
                                    if (adBlockEnabled) {
                                        val approach = adBlockProgress
                                        // request starts at edge, moves to center
                                        val startX = size.width * 0.9f
                                        val endX = center.x
                                        val rx = startX + (endX - startX) * approach.coerceIn(0f, 0.85f)
                                        val ry = center.y + (size.height * 0.15f) * kotlin.math.sin(approach * 2f * kotlin.math.PI).toFloat()
                                        val reqAlpha = if (approach < 0.85f) 0.85f else (1f - (approach - 0.85f) / 0.15f).coerceIn(0f, 1f) * 0.85f
                                        if (reqAlpha > 0f) {
                                            drawCircle(
                                                color = WifiAccent.copy(alpha = reqAlpha),
                                                radius = 2.5.dp.toPx(),
                                                center = Offset(rx, ry)
                                            )
                                        }
                                        // Interception/blocking effect at shield: expanding rejection ring
                                        if (approach >= 0.8f) {
                                            val blockPhase = ((approach - 0.8f) / 0.2f).coerceIn(0f, 1f)
                                            val ringRadius = size.minDimension / 2f * (0.5f + 0.6f * blockPhase)
                                            val ringAlpha = (1f - blockPhase).coerceIn(0f, 1f) * 0.5f
                                            if (ringAlpha > 0f) {
                                                drawCircle(
                                                    color = BlockedRed.copy(alpha = ringAlpha),
                                                    radius = ringRadius,
                                                    center = center,
                                                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                                                )
                                            }
                                            // brief deflection: small line segment
                                            val deflectionAlpha = (1f - blockPhase).coerceIn(0f, 1f) * 0.6f
                                            if (deflectionAlpha > 0f) {
                                                drawLine(
                                                    color = BlockedRed.copy(alpha = deflectionAlpha),
                                                    start = Offset(center.x - 4.dp.toPx(), center.y - 4.dp.toPx()),
                                                    end = Offset(center.x + 4.dp.toPx(), center.y + 4.dp.toPx()),
                                                    strokeWidth = 1.5.dp.toPx(),
                                                    cap = StrokeCap.Round
                                                )
                                            }
                                        }
                                    } else {
                                        // Disabled: subtle neutral idle pulse
                                        val idlePhase = adBlockProgress
                                        val idleAlpha = 0.18f + 0.10f * kotlin.math.sin(idlePhase * 2f * kotlin.math.PI).toFloat()
                                        drawCircle(
                                            color = adBlockNeutral.copy(alpha = idleAlpha.coerceIn(0f, 1f)),
                                            radius = size.minDimension / 2f * 0.6f,
                                            center = center
                                        )
                                    }
                                }
                                IconsaxTwoToneIcon(
                                    imageVector = if (state.isAdBlockerEnabled) {
                                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
                                    } else {
                                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
                                    },
                                    contentDescription = null,
                                    primaryColor = activeAccent,
                                    secondaryColor = activeAccent.copy(alpha = 0.5f),
                                    iconSize = 22.dp,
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_toggle_on),
                        contentDescription = null,
                        primaryColor = MaterialTheme.colorScheme.onSurface,
                        secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        iconSize = 18.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Activate Firewall & Ad Blocker")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val syncAccent = if (LocalIsDarkTheme.current) WifiAccent else MaterialTheme.colorScheme.primary
            FilledTonalButton(
                onClick = onSyncFilterLists,
                enabled = !state.isSyncingAdLists,
                shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, syncAccent.copy(alpha = 0.42f)),
                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                    containerColor = syncAccent.copy(alpha = if (LocalIsDarkTheme.current) 0.16f else 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sync_ad_lists_button")
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                    contentDescription = null,
                    primaryColor = syncAccent,
                    secondaryColor = syncAccent.copy(alpha = 0.5f),
                    iconSize = 18.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.isSyncingAdLists) {
                        "Downloading Filter Lists…"
                    } else {
                        "Sync Enabled Filter Lists"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (state.isSyncingAdLists) {
                Spacer(modifier = Modifier.height(8.dp))
                NetGateLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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
    val isDark = LocalIsDarkTheme.current
    val upstreamAccent = com.aistudio.netgate.data.model.UpstreamDnsServer.entries
        .firstOrNull { it.title.equals(upstreamTitle, ignoreCase = true) }
        ?.providerAccent()
        ?: if (upstreamTitle.contains("Cloudflare", ignoreCase = true)) CloudflareOrange else MaterialTheme.colorScheme.primary
    val statusAccent = if (useDohUpstream) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = upstreamAccent.copy(alpha = 0.34f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_upstream_passthrough_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = upstreamAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(0.8.dp, upstreamAccent.copy(alpha = 0.42f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                                contentDescription = null,
                                primaryColor = upstreamAccent,
                                secondaryColor = upstreamAccent.copy(alpha = 0.45f),
                                iconSize = 18.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DNS Transport & Bypass",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = upstreamTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = upstreamAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = statusAccent.copy(alpha = if (isDark) 0.16f else 0.12f),
                    border = BorderStroke(0.8.dp, statusAccent.copy(alpha = 0.40f))
                ) {
                    Text(
                        text = if (useDohUpstream) "DoH Encrypted" else "Standard DNS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$upstreamTitle DoH Upstream",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Encrypt allowed DNS lookups via HTTPS",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                NetGateSwitch(
                    checked = useDohUpstream,
                    onCheckedChange = onToggleUseDohUpstream,
                    compact = true,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = upstreamAccent
                    ),
                    modifier = Modifier.testTag("ad_doh_upstream_switch")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.20f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Essential OS & Push Passthrough",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Always allow connectivity checks & FCM push",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                NetGateSwitch(
                    checked = isEssentialPassthroughEnabled,
                    onCheckedChange = onToggleEssentialPassthrough,
                    compact = true,
                    modifier = Modifier.testTag("ad_essential_passthrough_switch")
                )
            }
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
    val safetyPolicy = LocalAnimationPolicy.current
    val safetyEnforcing = isAnySafetyActive && isFirewallActive
    val safetyProgress = rememberLifecycleMotionProgress(
        active = safetyPolicy.infiniteAnimationsEnabled,
        durationMillis = when {
            safetyEnforcing -> 1700
            isAnySafetyActive -> 3000
            else -> 4200
        },
        label = "safesearch_guard_icon"
    ).value
    val safetyNeutral = MaterialTheme.colorScheme.onSurfaceVariant

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = if (isAnySafetyActive) accent.copy(alpha = 0.45f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("safesearch_youtube_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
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
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_people),
                                contentDescription = null,
                                primaryColor = accent,
                                secondaryColor = accent.copy(alpha = 0.5f),
                                iconSize = 20.dp,
                                modifier = Modifier
                                    .size(20.dp)
                                    .drawWithContent {
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val radius = size.minDimension / 2f * 1.12f
                                        if (safetyEnforcing) {
                                            // Guard sweep: a bright scanner arc circles the family icon while enforcement is live.
                                            drawArc(
                                                color = accent.copy(alpha = 0.90f),
                                                startAngle = safetyProgress * 360f,
                                                sweepAngle = 105f,
                                                useCenter = false,
                                                topLeft = Offset(center.x - radius, center.y - radius),
                                                size = Size(radius * 2f, radius * 2f),
                                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                        } else if (isAnySafetyActive) {
                                            // Enabled but firewall paused: marker waits in a tight horizontal rock.
                                            val angle = (safetyProgress * 2f * Math.PI).toFloat()
                                            val x = center.x + radius * kotlin.math.cos(angle)
                                            val y = center.y + radius * 0.30f * kotlin.math.sin(angle)
                                            drawCircle(
                                                color = accent.copy(alpha = 0.85f),
                                                radius = 1.7.dp.toPx(),
                                                center = Offset(x, y)
                                            )
                                        } else {
                                            // Inactive: neutral marker drifts slowly, with no filtering hint.
                                            val angle = (safetyProgress * 2f * Math.PI).toFloat()
                                            drawCircle(
                                                color = safetyNeutral.copy(alpha = 0.45f),
                                                radius = 1.4.dp.toPx(),
                                                center = Offset(
                                                    center.x + radius * kotlin.math.cos(angle),
                                                    center.y + radius * kotlin.math.sin(angle)
                                                )
                                            )
                                        }
                                        drawContent()
                                    }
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
                variant = GlassTabVariant.TOP_SEGMENTED,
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
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    // Green while running, amber while waiting for the firewall, red while off.
    val targetAccent = when {
        state.isHttpsProxyEnabled && isFirewallActive && state.isHttpsProxyActive -> EmeraldPrimary
        state.isHttpsProxyEnabled -> WarningAmber
        else -> BlockedRed
    }
    val activeAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = MotionTokens.cleanTween(240, effectivePriority, reducedMotion),
        label = "https_proxy_accent"
    )
    val animationPolicy = LocalAnimationPolicy.current
    val sniIconOn = state.isHttpsProxyEnabled && isFirewallActive && state.isHttpsProxyActive
    val sniIconPaused = state.isHttpsProxyEnabled && !sniIconOn
    val sniIconOff = !state.isHttpsProxyEnabled
    val sniIconActive = sniIconOn || sniIconPaused
    val allowIconPulse = animationPolicy.infiniteAnimationsEnabled && !reducedMotion
    val sniIconAnimating = sniIconActive && allowIconPulse
    val sniOffNeutralColor = MaterialTheme.colorScheme.onSurfaceVariant
    val sniIconProgressOn = rememberLifecycleMotionProgress(
        active = sniIconOn && allowIconPulse,
        durationMillis = 2000,
        label = "sni_icon_pulse_on"
    )
    val sniIconProgressPaused = rememberLifecycleMotionProgress(
        active = sniIconPaused && allowIconPulse,
        durationMillis = 2800,
        label = "sni_icon_pulse_paused"
    )
    val sniIconProgress = when {
        sniIconOn && allowIconPulse -> sniIconProgressOn.value
        sniIconPaused && allowIconPulse -> sniIconProgressPaused.value
        else -> 0f
    }
    val sniIconScale = when {
        sniIconOn && allowIconPulse -> 1f + 0.025f * kotlin.math.sin(sniIconProgress * 2f * Math.PI).toFloat()
        sniIconPaused && allowIconPulse -> 1f + 0.015f * kotlin.math.sin(sniIconProgress * 2f * Math.PI).toFloat()
        else -> 1f
    }
    val sniIconGlowBase by animateFloatAsState(
        targetValue = when {
            sniIconOn -> 0.30f
            sniIconPaused -> 0.22f
            else -> 0f
        },
        animationSpec = MotionTokens.cleanTween(240, effectivePriority, reducedMotion),
        label = "sni_icon_glow"
    )
    val sniIconGlowAlpha = sniIconGlowBase * if (sniIconAnimating) {
        0.75f + 0.25f * kotlin.math.sin(sniIconProgress * 2f * Math.PI).toFloat()
    } else {
        1f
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
        animationSpec = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = 0.85f,
            stiffness = Spring.StiffnessMedium,
            isReducedMotion = reducedMotion
        ),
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
        Column(modifier = Modifier.padding(12.dp)) {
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
                            AuroraAnimatedTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                                contentDescription = null,
                                primaryColor = activeAccent,
                                secondaryColor = activeAccent.copy(alpha = 0.5f),
                                animate = sniIconActive && allowIconPulse,
                                pulseHalo = sniIconOn && allowIconPulse,
                                size = 22.dp,
                                scaleAmplitude = when {
                                    sniIconOn -> 0.09f
                                    sniIconPaused -> 0.04f
                                    else -> 0f
                                }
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
                                IconsaxTwoToneIcon(
                                    imageVector = if (state.isHttpsProxyEnabled) {
                                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
                                    } else {
                                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_slash)
                                    },
                                    contentDescription = null,
                                    primaryColor = activeAccent,
                                    secondaryColor = activeAccent.copy(alpha = 0.5f),
                                    iconSize = 22.dp,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = sniIconScale
                                            scaleY = sniIconScale
                                        }
                                        .drawWithContent {
                                            val sniGlowColor = if (sniIconOff) sniOffNeutralColor else activeAccent
                                            if (sniIconGlowAlpha > 0f) {
                                                drawCircle(
                                                    color = sniGlowColor.copy(alpha = sniIconGlowAlpha.coerceIn(0f, 1f)),
                                                    radius = size.minDimension / 2f * 1.18f
                                                )
                                            }
                                            // Globe routing: an orbit ring around the icon.
                                            val orbitColor = if (sniIconOff) sniOffNeutralColor else activeAccent
                                            val orbitAlpha = if (sniIconOff) 0.16f else if (sniIconPaused) 0.20f else 0.26f
                                            val orbitRadius = size.minDimension / 2f * 1.05f
                                            drawCircle(
                                                color = orbitColor.copy(alpha = orbitAlpha),
                                                radius = orbitRadius,
                                                center = Offset(size.width / 2f, size.height / 2f),
                                                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                            drawContent()
                                            // Moving routing indicator along the orbit only while proxy is enabled.
                                            if (sniIconOn || sniIconPaused) {
                                                val indicatorBase = if (sniIconPaused) 0.24f else 0.34f
                                                val angle = sniIconProgress * 2f * Math.PI
                                                val cx = size.width / 2f + orbitRadius * kotlin.math.cos(angle).toFloat()
                                                val cy = size.height / 2f + orbitRadius * kotlin.math.sin(angle).toFloat()
                                                drawCircle(
                                                    color = Color.White.copy(alpha = indicatorBase),
                                                    radius = 2.2.dp.toPx(),
                                                    center = Offset(cx, cy)
                                                )
                                            }
                                        }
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                                    contentDescription = "Copy $endpoint",
                                    primaryColor = WifiAccent,
                                    secondaryColor = WifiAccent.copy(alpha = 0.5f),
                                    iconSize = 16.dp,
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                                    contentDescription = "Copy $endpoint",
                                    primaryColor = WifiAccent,
                                    secondaryColor = WifiAccent.copy(alpha = 0.5f),
                                    iconSize = 16.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
            val logCounts = remember(state.dnsQueryLogs) {
                val blocked = state.dnsQueryLogs.count { SniProxyAnalyticsComputer.isBlockedStatus(it.status) }
                val allowed = (state.dnsQueryLogs.size - blocked).coerceAtLeast(0)
                blocked to allowed
            }
            Spacer(modifier = Modifier.height(10.dp))
            SniProxyLiveAnalyticsCard(
                filteredLogs = state.dnsQueryLogs,
                totalLogsCount = state.dnsQueryLogs.size,
                blockedCount = logCounts.first,
                allowedCount = logCounts.second,
                isFilterActive = false,
                isWide = !collapsibleDetails,
                embedded = true
            )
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
                                                            IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_link),
                                    contentDescription = null,
                                    primaryColor = primaryAccent,
                                    secondaryColor = primaryAccent.copy(alpha = 0.5f),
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
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down_1),
                                    contentDescription = if (detailsExpanded) "Collapse SNI Presets" else "Expand SNI Presets",
                                    primaryColor = primaryAccent,
                                    secondaryColor = primaryAccent.copy(alpha = 0.5f),
                                    iconSize = 18.dp,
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
                enter = fadeIn(MotionTokens.cleanTween(180, effectivePriority, reducedMotion)) +
                    expandVertically(MotionTokens.cleanTween(220, effectivePriority, reducedMotion)),
                exit = fadeOut(MotionTokens.cleanTween(140, effectivePriority, reducedMotion)) +
                    shrinkVertically(MotionTokens.cleanTween(180, effectivePriority, reducedMotion))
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
                            .padding(8.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NetGateTextField(
                                value = customHostInput,
                                onValueChange = { customHostInput = it },
                                label = "Upstream Proxy Host / IP",
                                placeholder = "proxy.example.com",
                                singleLine = true,
                                testTag = "custom_sni_host_input",
                                modifier = Modifier.weight(2f)
                            )
                            NetGateTextField(
                                value = customPortInput,
                                onValueChange = { customPortInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                label = "Port",
                                placeholder = "8080",
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                testTag = "custom_sni_port_input",
                                modifier = Modifier.weight(1f)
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accent.copy(alpha = if (isDark) 0.56f else 0.44f),
                    accent.copy(alpha = if (isDark) 0.24f else 0.20f)
                )
            )
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.20f else 0.14f),
                            accent.copy(alpha = if (isDark) 0.09f else 0.06f)
                        )
                    )
                )
                .padding(horizontal = 11.dp, vertical = 10.dp),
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
    val isDark = LocalIsDarkTheme.current
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = if (item.isEnabled) accent.copy(alpha = 0.28f) else null,
        enableBackdropBlur = true,
        publishDiagnostics = true,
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
                color = accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                border = BorderStroke(
                    0.9.dp,
                    accent.copy(alpha = if (item.isEnabled) 0.42f else 0.22f)
                ),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_filter),
                        contentDescription = null,
                        primaryColor = accent,
                        secondaryColor = accent.copy(alpha = 0.45f),
                        iconSize = 19.dp,
                        modifier = Modifier.size(19.dp)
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
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.14f else 0.11f),
                        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.30f))
                    ) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
                if (item.domainCount > 0) {
                    Spacer(modifier = Modifier.height(5.dp))
                    val densityFraction = (item.domainCount.toFloat() / 120_000f).coerceIn(0.08f, 1f)
                    ProportionalMeterBar(
                        fraction = densityFraction,
                        startColor = accent.copy(alpha = 0.72f),
                        endColor = accent,
                        height = 3.dp
                    )
                }
            }
            if (onDeleteCustomList != null) {
                IconButton(
                    onClick = onDeleteCustomList,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_custom_filter_${item.id}")
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                        contentDescription = "Delete ${item.title}",
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                            contentDescription = null,
                            primaryColor = WifiAccent,
                            secondaryColor = WifiAccent.copy(alpha = 0.5f),
                            iconSize = 18.dp,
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
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                        contentDescription = null,
                        primaryColor = WifiAccent,
                        secondaryColor = WifiAccent.copy(alpha = 0.5f),
                        iconSize = 18.dp,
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
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                contentDescription = "Clear DNS log search",
                                primaryColor = MaterialTheme.colorScheme.onSurface,
                                secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                iconSize = 18.dp,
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

    val isDark = LocalIsDarkTheme.current
    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        borderAccent = accent.copy(alpha = 0.24f),
        enableBackdropBlur = true,
        publishDiagnostics = true,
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
                color = accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                border = BorderStroke(
                    0.85.dp,
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.28f else 0.78f),
                            accent.copy(alpha = 0.36f)
                        )
                    )
                ),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    IconsaxTwoToneIcon(
                        imageVector = when (entry.status) {
                            DnsQueryStatus.BLOCKED_AD, DnsQueryStatus.BLOCKED_WEBSITE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
                            DnsQueryStatus.BLOCKED_HTTPS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_link)
                            DnsQueryStatus.BLOCKED_APP -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield)
                            DnsQueryStatus.PASSTHROUGH -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify)
                            DnsQueryStatus.SAFE_REWRITE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_people)
                            DnsQueryStatus.ALLOWED -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
                        },
                        contentDescription = entry.status.label,
                        primaryColor = accent,
                        secondaryColor = accent.copy(alpha = 0.5f),
                        iconSize = 18.dp,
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
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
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
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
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
