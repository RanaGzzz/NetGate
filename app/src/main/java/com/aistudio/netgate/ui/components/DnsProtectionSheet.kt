package com.aistudio.netgate.ui.components

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsCheckState
import com.aistudio.netgate.data.model.DnsLeakCheckItem
import com.aistudio.netgate.data.model.DnsLeakCheckStatus
import com.aistudio.netgate.data.model.DnsLeakTestState
import com.aistudio.netgate.data.model.DnsProbeState
import com.aistudio.netgate.data.model.DnsResolverPingAllState
import com.aistudio.netgate.data.model.DnsProviderPreset
import com.aistudio.netgate.data.model.DnsServerIdentity
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.ui.DnsLookupViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber

/**
 * Option 2 Bento DNS Protection Content.
 * Presents a cohesive Bento grid with live latency waveform, horizontal resolver latency comparison,
 * DNS leak and encryption audit matrix with prominent leak test and connected DNS check buttons,
 * interactive domain lookup tool, response cache hit-rate telemetry, and Android Private DNS (DoT) bridge.
 */
@Composable
fun DnsProtectionContent(
    connectionDetails: ConnectionDetails,
    preferences: FirewallPreferencesState,
    isFirewallActive: Boolean,
    vpnRuntimeState: VpnRuntimeState,
    probeState: DnsProbeState,
    leakTestState: DnsLeakTestState,
    dnsCheckState: DnsCheckState,
    onSelectUpstreamDns: (UpstreamDnsServer) -> Unit,
    onSaveCustomDns: (dohUrl: String, udpIp: String) -> Unit,
    onToggleDohUpstream: (Boolean) -> Unit,
    onRunDnsCheck: () -> Unit,
    onRunDnsLeakTest: () -> Unit,
    onTestCloudflareDoh: () -> Unit,
    dnsPingAllState: DnsResolverPingAllState = DnsResolverPingAllState(),
    onPingAllDnsResolvers: () -> Unit = {},
    onSelectDpiMode: (DpiBypassMode) -> Unit,
    onSelectDpiChunkSize: (Int) -> Unit,
    onToggleDpiIdleKeepAlive: (Boolean) -> Unit,
    onToggleBlockQuic: (Boolean) -> Unit,
    onToggleAntiDnsPoison: (Boolean) -> Unit,
    onToggleDnsCache: (Boolean) -> Unit = {},
    onSelectDnsTransportMode: (DnsTransportMode) -> Unit,
    onFlushDpiCache: () -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onCopiedHostname: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedPreset by remember { mutableStateOf(DnsProviderPreset.CLOUDFLARE_FAST) }
    val dnsLookupViewModel: DnsLookupViewModel = viewModel()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("dns_protection_sheet")
    ) {
        val isWide = maxWidth >= 800.dp
        val portraitBottomPadding = rememberBottomNavClearancePadding()

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Column: Active Hero Card, Leak Audit, and Domain Lookup
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DnsBentoHeroCard(
                        dnsCheckState = dnsCheckState,
                        preferences = preferences,
                        isFirewallActive = isFirewallActive,
                        onRunDnsCheck = onRunDnsCheck,
                        onToggleDohUpstream = onToggleDohUpstream
                    )

                    DnsLeakAuditBentoCard(
                        leakTestState = leakTestState,
                        preferences = preferences,
                        isFirewallActive = isFirewallActive,
                        vpnRuntimeState = vpnRuntimeState,
                        onRunDnsLeakTest = onRunDnsLeakTest,
                        onRequestEnableFirewall = onRequestEnableFirewall
                    )

                    DnsLookupCard(
                        preferences = preferences,
                        viewModel = dnsLookupViewModel
                    )
                }

                // Right Column: Latency Comparison Bars, Cache Telemetry, and DoT Bridge
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DnsResolverComparisonCard(
                        preferences = preferences,
                        probeState = probeState,
                        onSelectUpstreamDns = onSelectUpstreamDns,
                        onSaveCustomDns = onSaveCustomDns,
                        onTestCloudflareDoh = onTestCloudflareDoh,
                        benchmarkState = dnsPingAllState,
                        onPingAllDnsResolvers = onPingAllDnsResolvers
                    )

                    DnsResponseCacheBentoCard(
                        enabled = preferences.dnsResponseCacheEnabled,
                        onToggle = onToggleDnsCache
                    )

                    DnsPrivateDnsBridgeCard(
                        connectionDetails = connectionDetails,
                        preferences = preferences,
                        selectedPreset = selectedPreset,
                        onSelectPreset = { selectedPreset = it },
                        onCopyPreset = { host ->
                            copyToClipboard(context, "Private DNS Hostname", host)
                            onCopiedHostname(host)
                        },
                        onOpenSettings = {
                            copyToClipboard(context, "Private DNS Hostname", selectedPreset.hostname)
                            onCopiedHostname(selectedPreset.hostname)
                            openNetworkOrPrivateDnsSettings(context)
                        }
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = portraitBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Bento DNS Hero Card with live waveform and Connected DNS check button
                    DnsBentoHeroCard(
                        dnsCheckState = dnsCheckState,
                        preferences = preferences,
                        isFirewallActive = isFirewallActive,
                        onRunDnsCheck = onRunDnsCheck,
                        onToggleDohUpstream = onToggleDohUpstream
                    )

                    // 2. Upstream Resolver Latency Comparison Bar Chart
                    DnsResolverComparisonCard(
                        preferences = preferences,
                        probeState = probeState,
                        onSelectUpstreamDns = onSelectUpstreamDns,
                        onSaveCustomDns = onSaveCustomDns,
                        onTestCloudflareDoh = onTestCloudflareDoh,
                        benchmarkState = dnsPingAllState,
                        onPingAllDnsResolvers = onPingAllDnsResolvers
                    )

                    // 3. DNS Leak & Encryption Audit Bento Card with Run DNS Leak Test button
                    DnsLeakAuditBentoCard(
                        leakTestState = leakTestState,
                        preferences = preferences,
                        isFirewallActive = isFirewallActive,
                        vpnRuntimeState = vpnRuntimeState,
                        onRunDnsLeakTest = onRunDnsLeakTest,
                        onRequestEnableFirewall = onRequestEnableFirewall
                    )

                    // 4. Interactive DNS Domain Lookup Card
                    DnsLookupCard(
                        preferences = preferences,
                        viewModel = dnsLookupViewModel
                    )

                    // 5. DNS Response Cache Bento Card with hit-rate meter
                    DnsResponseCacheBentoCard(
                        enabled = preferences.dnsResponseCacheEnabled,
                        onToggle = onToggleDnsCache
                    )

                    // 6. Android Private DNS (DoT) Hostnames and Settings Bridge
                    DnsPrivateDnsBridgeCard(
                        connectionDetails = connectionDetails,
                        preferences = preferences,
                        selectedPreset = selectedPreset,
                        onSelectPreset = { selectedPreset = it },
                        onCopyPreset = { host ->
                            copyToClipboard(context, "Private DNS Hostname", host)
                            onCopiedHostname(host)
                        },
                        onOpenSettings = {
                            copyToClipboard(context, "Private DNS Hostname", selectedPreset.hostname)
                            onCopiedHostname(selectedPreset.hostname)
                            openNetworkOrPrivateDnsSettings(context)
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun LeakTelemetryBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    maxValueLines: Int = Int.MAX_VALUE
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = 6.dp
            )
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = maxValueLines
            )
        }
    }
}

@Composable
internal fun LeakCheckRow(item: DnsLeakCheckItem) {
    val itemAccent = when (item.status) {
        DnsLeakCheckStatus.PASS -> EmeraldPrimary
        DnsLeakCheckStatus.WARN -> WarningAmber
        DnsLeakCheckStatus.FAIL -> BlockedRed
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = itemAccent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, itemAccent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconsaxTwoToneIcon(
                imageVector = when (item.status) {
                    DnsLeakCheckStatus.PASS -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
                    DnsLeakCheckStatus.WARN -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2)
                    DnsLeakCheckStatus.FAIL -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_danger)
                },
                contentDescription = item.status.name,
                primaryColor = itemAccent,
                secondaryColor = itemAccent.copy(alpha = 0.5f),
                iconSize = 18.dp,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun DnsServerIdentityRow(server: DnsServerIdentity) {
    val badgeColor = if (server.isEncrypted) EmeraldPrimary else WarningAmber
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = server.roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = server.providerName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = server.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = if (server.isEncrypted) "Encrypted" else "Plaintext",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

internal fun openNetworkOrPrivateDnsSettings(context: Context) {
    val candidates = listOf(
        Intent("android.settings.PRIVATE_DNS_SETTINGS"),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.startActivity(intent)
                return
            }
        }
    }
}
