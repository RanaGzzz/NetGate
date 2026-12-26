package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.DnsProbeState
import com.aistudio.netgate.data.model.DnsResolverPingAllState
import com.aistudio.netgate.data.model.DnsResolverPingResult
import com.aistudio.netgate.data.model.DnsResolverPingStatus
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.providerAccent
import kotlin.math.max

private data class BenchmarkEntry(
    val server: UpstreamDnsServer,
    val label: String,
    val singleProbeLatencyMs: Long?,
    val accentColor: Color
)

internal data class ResolverRowDisplay(
    val latencyMs: Int?,
    val statusText: String
)

/**
 * Chooses the honest text and bar value for one resolver row. A completed single-provider probe
 * wins over an older Ping All result for that same provider, because the user just asked for it.
 * Ping All results remain for providers that have no newer single-provider measurement.
 * Missing, testing, timed-out and failed results never get a latency value.
 */
internal fun resolverRowDisplay(
    singleProbeLatencyMs: Int?,
    pingResult: DnsResolverPingResult?
): ResolverRowDisplay {
    if (singleProbeLatencyMs != null) {
        return ResolverRowDisplay(singleProbeLatencyMs, "${singleProbeLatencyMs}ms")
    }
    if (pingResult != null) {
        when (pingResult.status) {
            DnsResolverPingStatus.TESTING -> return ResolverRowDisplay(null, "Testing…")
            DnsResolverPingStatus.TIMEOUT -> return ResolverRowDisplay(null, "Timeout")
            DnsResolverPingStatus.FAILED -> return ResolverRowDisplay(null, "Failed")
            DnsResolverPingStatus.SUCCESS -> {
                val latency = pingResult.medianLatencyMs
                return if (latency != null) {
                    ResolverRowDisplay(latency, "${latency}ms")
                } else {
                    ResolverRowDisplay(null, "Not tested")
                }
            }
            DnsResolverPingStatus.NOT_TESTED -> Unit
        }
    }
    return ResolverRowDisplay(null, "Not tested")
}

/**
 * Returns the probe latency only when the measurement belongs to [server].
 * [DnsProbeState] carries no provider identity, so the caller must pass the provider that was
 * selected when the probe was started. An unknown or different provider yields null.
 */
internal fun verifiedResolverLatencyMs(
    probeState: DnsProbeState,
    probedProvider: UpstreamDnsServer?,
    server: UpstreamDnsServer
): Long? {
    if (probeState.isTesting) return null
    val measured = probeState.latencyMs ?: return null
    if (probedProvider == null || probedProvider != server) return null
    return measured.toLong()
}

/**
 * Option 2 Bento: Upstream Resolver Latency Comparison Card
 * Displays horizontal latency comparison bars with a 20ms benchmark target line,
 * upstream provider selection, DoH latency probe button, and custom endpoint inputs.
 */
@Composable
internal fun DnsResolverComparisonCard(
    preferences: FirewallPreferencesState,
    probeState: DnsProbeState,
    onSelectUpstreamDns: (UpstreamDnsServer) -> Unit,
    onSaveCustomDns: (dohUrl: String, udpIp: String) -> Unit,
    onTestCloudflareDoh: () -> Unit,
    benchmarkState: DnsResolverPingAllState = DnsResolverPingAllState(),
    onPingAllDnsResolvers: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val headerAccent = preferences.selectedUpstreamDns.providerAccent()

    var customDohInput by remember(preferences.customDohUrl) {
        mutableStateOf(preferences.customDohUrl)
    }
    var customUdpInput by remember(preferences.customUdpDnsIp) {
        mutableStateOf(preferences.customUdpDnsIp)
    }
    var providersExpanded by rememberSaveable { mutableStateOf(false) }

    // Provider that was active when this card started the last DoH probe. DnsProbeState does not
    // record the tested provider, so a measurement is attributed only to this recorded provider.
    var probedProvider by remember { mutableStateOf<UpstreamDnsServer?>(null) }

    // A new Ping All session is newer than any single-provider probe. Clear the single-probe
    // attribution while it runs so every row shows the Ping All result and the next single probe
    // can override its own row again.
    LaunchedEffect(benchmarkState.isRunning) {
        if (benchmarkState.isRunning) probedProvider = null
    }

    // Comparison entries: latency is shown only for a verified provider-specific measurement.
    val benchmarks = remember(probeState, probedProvider, preferences.selectedUpstreamDns) {
        listOf(
            BenchmarkEntry(
                server = UpstreamDnsServer.CLOUDFLARE_STANDARD,
                label = "Cloudflare 1.1.1.1",
                singleProbeLatencyMs = verifiedResolverLatencyMs(probeState, probedProvider, UpstreamDnsServer.CLOUDFLARE_STANDARD),
                accentColor = CloudflareOrange
            ),
            BenchmarkEntry(
                server = UpstreamDnsServer.QUAD9_SECURITY,
                label = "Quad9 9.9.9.9",
                singleProbeLatencyMs = verifiedResolverLatencyMs(probeState, probedProvider, UpstreamDnsServer.QUAD9_SECURITY),
                accentColor = Color(0xFF9333EA)
            ),
            BenchmarkEntry(
                server = UpstreamDnsServer.ADGUARD_DNS,
                label = "AdGuard DNS",
                singleProbeLatencyMs = verifiedResolverLatencyMs(probeState, probedProvider, UpstreamDnsServer.ADGUARD_DNS),
                accentColor = EmeraldPrimary
            ),
            BenchmarkEntry(
                server = UpstreamDnsServer.GOOGLE_DNS,
                label = "Google DNS 8.8.8.8",
                singleProbeLatencyMs = verifiedResolverLatencyMs(probeState, probedProvider, UpstreamDnsServer.GOOGLE_DNS),
                accentColor = Color(0xFF3B82F6)
            ),
            BenchmarkEntry(
                server = UpstreamDnsServer.OPENDNS,
                label = "OpenDNS",
                singleProbeLatencyMs = verifiedResolverLatencyMs(probeState, probedProvider, UpstreamDnsServer.OPENDNS),
                accentColor = UpstreamDnsServer.OPENDNS.providerAccent()
            )
        )
    }

    val selectedProviderLatencyMs = verifiedResolverLatencyMs(
        probeState = probeState,
        probedProvider = probedProvider,
        server = preferences.selectedUpstreamDns
    )
    val testingProvider = if (probeState.isTesting) {
        probedProvider ?: preferences.selectedUpstreamDns
    } else {
        preferences.selectedUpstreamDns
    }

    val benchmarkCompletedCount = benchmarks.count { entry ->
        val status = benchmarkState.results[entry.server]?.status
        status == DnsResolverPingStatus.SUCCESS ||
            status == DnsResolverPingStatus.TIMEOUT ||
            status == DnsResolverPingStatus.FAILED
    }
    val benchmarkTestingEntry = benchmarks.firstOrNull { entry ->
        benchmarkState.results[entry.server]?.status == DnsResolverPingStatus.TESTING
    }
    val rowDisplays = benchmarks.associate { entry ->
        entry.server to resolverRowDisplay(
            singleProbeLatencyMs = entry.singleProbeLatencyMs?.toInt(),
            pingResult = benchmarkState.results[entry.server]
        )
    }
    val maxLatency = remember(benchmarks, benchmarkState.results) {
        max((rowDisplays.values.mapNotNull { it.latencyMs }.maxOrNull() ?: 0).toLong(), 35L)
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = headerAccent.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("vpn_upstream_dns_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = headerAccent.copy(alpha = if (isDark) 0.20f else 0.12f),
                    border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val resolverPolicy = LocalAnimationPolicy.current
                        val resolverProgress = rememberLifecycleMotionProgress(
                            active = resolverPolicy.infiniteAnimationsEnabled,
                            durationMillis = if (probeState.isTesting) 1100 else 3000,
                            label = "dns_resolver_compare_icon"
                        ).value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension / 2f * 0.72f
                            if (probeState.isTesting) {
                                val sweepStart = resolverProgress * 360f
                                drawArc(
                                    color = headerAccent.copy(alpha = 0.85f),
                                    startAngle = sweepStart - 30f,
                                    sweepAngle = 60f,
                                    useCenter = false,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 2.dp.toPx(),
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                                    ),
                                    topLeft = Offset(center.x - radius, center.y - radius),
                                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                                )
                            } else if (selectedProviderLatencyMs != null) {
                                val pulse = 0.30f + 0.20f * kotlin.math.sin(resolverProgress * 2f * kotlin.math.PI).toFloat()
                                drawCircle(
                                    color = headerAccent.copy(alpha = pulse.coerceIn(0f, 1f)),
                                    radius = radius * 0.7f,
                                    center = center,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                                )
                            } else {
                                val pulse = 0.18f + 0.10f * kotlin.math.sin(resolverProgress * 2f * kotlin.math.PI).toFloat()
                                drawCircle(
                                    color = headerAccent.copy(alpha = pulse.coerceIn(0f, 1f)),
                                    radius = radius * 0.6f,
                                    center = center,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                                )
                            }
                        }
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                            contentDescription = null,
                iconSize = 22.dp,
                            primaryColor = headerAccent, secondaryColor = headerAccent.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Resolver Latency Comparison",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Active upstream: ${preferences.selectedUpstreamDns.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Horizontal Gradient Comparison Bars Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Upstream Response Times",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "20ms Target Threshold",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Vertical Benchmark 20ms dashed line
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((benchmarks.size * 38).dp)
                        ) {
                            val targetFrac = (20f / maxLatency.toFloat()).coerceIn(0.1f, 0.95f)
                            val targetX = size.width * targetFrac
                            drawLine(
                                color = if (isDark) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.25f),
                                start = Offset(targetX, 0f),
                                end = Offset(targetX, size.height),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                        }

                        // Bar Rows
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            benchmarks.forEach { entry ->
                                val selected = preferences.selectedUpstreamDns == entry.server
                                val display = rowDisplays[entry.server]
                                    ?: ResolverRowDisplay(null, "Not tested")
                                val isFastest = !benchmarkState.isRunning &&
                                    benchmarkState.fastestServer == entry.server &&
                                    display.latencyMs != null
                                val progress = display.latencyMs
                                    ?.let { (it.toFloat() / maxLatency.toFloat()).coerceIn(0.12f, 1f) }
                                    ?: 0f
                                val animatedProgress by animateFloatAsState(targetValue = progress, label = "bar")

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSelectUpstreamDns(entry.server) }
                                        .testTag("resolver_row_${entry.server.name.lowercase()}")
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.width(115.dp)) {
                                        Text(
                                            text = entry.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) entry.accentColor else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isFastest) {
                                            Text(
                                                text = "Fastest",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPrimary,
                                                maxLines = 1,
                                                modifier = Modifier.testTag(
                                                    "resolver_fastest_${entry.server.name.lowercase()}"
                                                )
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(20.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                    alpha = if (isDark) 0.35f else 0.20f
                                                )
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(animatedProgress)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        colors = listOf(
                                                            entry.accentColor.copy(alpha = 0.70f),
                                                            entry.accentColor
                                                        )
                                                    )
                                                )
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Text(
                                        text = display.statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) entry.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .width(62.dp)
                                            .testTag("resolver_latency_value_${entry.server.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // DoH Latency Probe Button — matches DNS Bento primary action buttons
            Button(
                onClick = {
                    probedProvider = preferences.selectedUpstreamDns
                    onTestCloudflareDoh()
                },
                enabled = !probeState.isTesting && !benchmarkState.isRunning,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = headerAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_cloudflare_doh_button")
            ) {
                if (probeState.isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Testing ${testingProvider.title} DoH…",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            selectedProviderLatencyMs != null ->
                                "Probe ${preferences.selectedUpstreamDns.title} DoH (${selectedProviderLatencyMs} ms) — Retest"
                            probeState.errorMessage != null ->
                                "Retry DoH Latency Check"
                            else -> "Ping ${preferences.selectedUpstreamDns.title} DoH"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (probeState.errorMessage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = probeState.errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // User-initiated comparison of every supported provider using real DNS requests.
            FilledTonalButton(
                onClick = onPingAllDnsResolvers,
                enabled = !benchmarkState.isRunning && !probeState.isTesting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("ping_all_dns_button")
            ) {
                if (benchmarkState.isRunning) {
                    NetGateCircularProgressIndicator(
                        size = 18.dp,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Testing ${benchmarkTestingEntry?.label ?: "resolvers"}… " +
                            "($benchmarkCompletedCount/${benchmarks.size})",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val hasResults = benchmarkState.results.values.any {
                        it.status != DnsResolverPingStatus.NOT_TESTED
                    }
                    Text(
                        text = if (hasResults) {
                            "Ping All DNS Resolvers — Retest"
                        } else {
                            "Ping All DNS Resolvers"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Collapsible Upstream Resolver Radio List
            val providersShape = RoundedCornerShape(14.dp)
            Surface(
                shape = providersShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(providersShape)
                    .clickable { providersExpanded = !providersExpanded }
                    .testTag("toggle_upstream_providers")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Select Upstream Provider",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Active: ${preferences.selectedUpstreamDns.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = headerAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconsaxTwoToneIcon(
                        imageVector = if (providersExpanded) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                        contentDescription = if (providersExpanded) "Collapse upstream providers" else "Expand upstream providers",
                iconSize = 24.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }

            AnimatedVisibility(visible = providersExpanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        UpstreamDnsServer.entries.forEach { server ->
                            val selected = preferences.selectedUpstreamDns == server
                            val providerAccent = server.providerAccent()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = providerAccent.copy(alpha = if (selected) (if (isDark) 0.20f else 0.12f) else (if (isDark) 0.08f else 0.04f)),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = providerAccent.copy(alpha = if (selected) 0.85f else 0.30f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectUpstreamDns(server) }
                                    .testTag("upstream_dns_${server.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (LocalRawThemeStyle.current.isQuantumPrism) {
                                        NetGateRadioButton(
                                            selected = selected,
                                            onClick = { onSelectUpstreamDns(server) }
                                        )
                                    } else {
                                        RadioButton(
                                            selected = selected,
                                            onClick = { onSelectUpstreamDns(server) },
                                            colors = RadioButtonDefaults.colors(selectedColor = providerAccent)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = server.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = providerAccent
                                        )
                                        Text(
                                            text = server.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (server != UpstreamDnsServer.CUSTOM_DNS) {
                                            Text(
                                                text = "${server.primaryUdpIp} • ${server.dohUrl}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = providerAccent.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Custom Upstream DNS inputs
                    if (preferences.selectedUpstreamDns == UpstreamDnsServer.CUSTOM_DNS) {
                        Spacer(modifier = Modifier.height(12.dp))
                        NetGateTextField(
                            value = customDohInput,
                            onValueChange = { customDohInput = it },
                            label = "Custom DoH Endpoint URL",
                            placeholder = "https://dns.nextdns.io/your-id",
                            singleLine = true,
                            testTag = "custom_doh_url_input",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        NetGateTextField(
                            value = customUdpInput,
                            onValueChange = { customUdpInput = it },
                            label = "Fallback UDP DNS IP",
                            placeholder = "1.1.1.1",
                            singleLine = true,
                            testTag = "custom_udp_ip_input",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { onSaveCustomDns(customDohInput, customUdpInput) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("save_custom_dns_button")
                        ) {
                            Text("Save Custom Upstream DNS")
                        }
                    }
                }
            }
        }
    }
}
