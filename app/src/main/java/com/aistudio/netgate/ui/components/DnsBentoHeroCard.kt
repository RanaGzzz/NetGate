package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.DnsCheckProbeStatus
import com.aistudio.netgate.data.model.DnsCheckState
import com.aistudio.netgate.data.model.DnsServerIdentity
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.auroraConicRim

/**
 * Option 2 Bento Hero Card for DNS Protection.
 * Features live latency waveform canvas on the left, stacked resolver status tiles and DoH switch
 * on the right, prominent Connected DNS check button, live verified exit node card, and system fallbacks.
 */
@Composable
internal fun DnsBentoHeroCard(
    dnsCheckState: DnsCheckState,
    preferences: FirewallPreferencesState,
    isFirewallActive: Boolean,
    onRunDnsCheck: () -> Unit,
    onToggleDohUpstream: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val reducedMotion = LocalReducedMotion.current
    val dnsQuerying = dnsCheckState.isChecking
    val dnsHasResponse = dnsCheckState.checkedAtMs > 0L || dnsCheckState.resolvedExitDnsIp != null
    val dnsNeutralColor = MaterialTheme.colorScheme.onSurfaceVariant
    val latencyGauge = remember(dnsCheckState.resolutionLatencyMs) {
        dnsLatencyGaugeState(dnsCheckState.resolutionLatencyMs)
    }
    // One-shot trigger for the central node's response pulse. It fires only for a genuine,
    // successful connected-DNS check and never repeats while idle.
    var responsePulseKey by remember { mutableStateOf(0) }
    LaunchedEffect(dnsCheckState.checkedAtMs, dnsCheckState.probeStatus) {
        if (dnsCheckState.probeStatus == DnsCheckProbeStatus.SUCCESS &&
            dnsCheckState.checkedAtMs > 0L
        ) {
            responsePulseKey += 1
        }
    }
    // The orbit only moves while a real DNS probe is running.
    val dnsIconProgress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled && dnsQuerying,
        durationMillis = 1200,
        label = "dns_icon_orbit"
    ).value
    var dnsServersExpanded by rememberSaveable { mutableStateOf(false) }
    val accent = when {
        dnsCheckState.errorMessage != null -> BlockedRed
        dnsCheckState.isEncrypted -> EmeraldPrimary
        else -> WarningAmber
    }

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val heroShape = RoundedCornerShape(22.dp)

    FrostedSurface(
        shape = heroShape,
        borderAccent = accent.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = heroShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = accent
                    )
                } else {
                    Modifier
                }
            )
            .testTag("active_dns_check_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row: Connected DNS Resolver title & encryption badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isAurora) {
                        AuroraBubbleOrb(
                            diameter = 50.dp,
                            isActive = dnsCheckState.isEncrypted,
                            accentGlow = accent
                        ) {
                            AuroraAnimatedIcon(
                                imageVector = if (dnsCheckState.isEncrypted) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                                contentDescription = null,
                                tint = accent,
                                animate = dnsCheckState.isEncrypted,
                                pulseHalo = dnsCheckState.isEncrypted,
                                size = 22.dp
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = if (isDark) 0.20f else 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val radius = (size.minDimension / 2f) - 3.dp.toPx()
                                    val orbitColor = if (dnsQuerying) accent else dnsNeutralColor
                                    // Orbit ring
                                    drawCircle(
                                        color = orbitColor.copy(alpha = 0.16f),
                                        radius = radius,
                                        center = center,
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                    // Query indicator travels around the globe only during a live probe.
                                    if (dnsQuerying) {
                                        val angle = dnsIconProgress * 2f * kotlin.math.PI
                                        val dotX = center.x + radius * kotlin.math.cos(angle).toFloat()
                                        val dotY = center.y + radius * kotlin.math.sin(angle).toFloat()
                                        drawCircle(
                                            color = orbitColor.copy(alpha = 0.95f),
                                            radius = 2.6.dp.toPx(),
                                            center = Offset(dotX, dotY)
                                        )
                                    }
                                    // Separate response pulse, tied to the same live probe.
                                    if (dnsQuerying && dnsHasResponse) {
                                        val pulsePhase = (dnsIconProgress * 1.3f) % 1f
                                        val pulseRadius = radius * (0.25f + 0.75f * pulsePhase)
                                        val pulseAlpha = (1f - pulsePhase).coerceIn(0f, 1f) * 0.38f
                                        if (pulseAlpha > 0f) {
                                            drawCircle(
                                                color = EmeraldPrimary.copy(alpha = pulseAlpha),
                                                radius = pulseRadius,
                                                center = center,
                                                style = Stroke(width = 1.6.dp.toPx())
                                            )
                                        }
                                    }
                                }
                                IconsaxTwoToneIcon(
                                    imageVector = if (dnsCheckState.isEncrypted) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                                    contentDescription = null,
                                    primaryColor = accent,
                                    secondaryColor = accent.copy(alpha = 0.5f),
                                    iconSize = 22.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Connected DNS Resolver",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = dnsCheckState.connectedProvider,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = if (isDark) 0.20f else 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
                ) {
                    Text(
                        text = if (dnsCheckState.isEncrypted) "ENCRYPTED" else "UNENCRYPTED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bento Split: Left Lookup Latency Gauge, Right Stacked Telemetry & DoH Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Left Tile: Measured Lookup Latency Gauge
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(120.dp)
                        .testTag("dns_latency_tile")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lookup Latency",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = latencyGauge.valueLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (latencyGauge.isEmpty) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    EmeraldPrimary
                                },
                                modifier = Modifier.testTag("dns_latency_value")
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        DnsFlowPulseCanvas(
                            amplitudeFraction = latencyGauge.targetFraction,
                            isEmpty = latencyGauge.isEmpty,
                            isTesting = dnsQuerying,
                            isSuccess = dnsCheckState.probeStatus == DnsCheckProbeStatus.SUCCESS &&
                                dnsCheckState.checkedAtMs > 0L,
                            isFailed = dnsCheckState.errorMessage != null,
                            responsePulseKey = responsePulseKey,
                            motionProgress = dnsIconProgress,
                            isEncrypted = dnsCheckState.isEncrypted,
                            reducedMotion = reducedMotion,
                            animationPolicy = animationPolicy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        Text(
                            text = if (latencyGauge.isEmpty) "No measurement yet" else "Measured lookup RTT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            modifier = Modifier.testTag("dns_latency_caption")
                        )
                    }
                }

                // Right Tile: Stacked Telemetry & DoH switch
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Connected Resolver summary pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = "Egress Transport",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = dnsCheckState.transportLabel.ifBlank {
                                    if (preferences.useDohUpstream) "DoH (RFC 8484)" else "UDP/53 Plaintext"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = WifiAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // DoH Toggle Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "DoH Transport",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "RFC 8484 HTTPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            NetGateSwitch(
                                checked = preferences.useDohUpstream,
                                onCheckedChange = onToggleDohUpstream,
                                compact = true,
                                modifier = Modifier.testTag("dns_tab_doh_switch")
                            )
                        }
                    }
                }
            }

            // Summary text
            if (dnsCheckState.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = dnsCheckState.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (dnsCheckState.errorMessage != null) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Verified DNS Resolver Box
            dnsCheckState.resolvedExitDnsIp?.let { exitIp ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldPrimary.copy(alpha = if (isDark) 0.12f else 0.08f),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_verified_exit_resolver_box")
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "VERIFIED DNS RESOLVER",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldPrimary
                            )
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                                contentDescription = null,
                                primaryColor = EmeraldPrimary,
                                secondaryColor = EmeraldPrimary.copy(alpha = 0.5f),
                                iconSize = 16.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                if (dnsCheckState.resolvedExitDnsFlag.isNotBlank()) {
                                    append(dnsCheckState.resolvedExitDnsFlag)
                                    append(" ")
                                }
                                append(exitIp)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val orgAndLocation = listOfNotNull(
                            dnsCheckState.resolvedExitDnsOrg?.takeIf { it.isNotBlank() },
                            dnsCheckState.resolvedExitDnsLocation?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (orgAndLocation.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = orgAndLocation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Telemetry Badges Row — always aligned on 1 horizontal line with zero cropping
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val transportValue = dnsCheckState.transportLabel.ifBlank {
                    if (preferences.useDohUpstream) "DoH (RFC 8484)" else "UDP/53"
                }
                LeakTelemetryBadge(
                    label = "DNS Transport",
                    value = transportValue,
                    accent = WifiAccent,
                    compact = true,
                    maxValueLines = 2,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                latencyGauge.measuredLatencyMs?.let { ms ->
                    LeakTelemetryBadge(
                        label = "Lookup RTT",
                        value = "$ms ms",
                        accent = EmeraldPrimary,
                        compact = true,
                        maxValueLines = 1,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
                LeakTelemetryBadge(
                    label = "Firewall Tunnel",
                    value = if (isFirewallActive) "Active" else "Standby",
                    accent = if (isFirewallActive) EmeraldPrimary else WarningAmber,
                    compact = true,
                    maxValueLines = 1,
                    modifier = Modifier.fillMaxHeight()
                )
            }

            // Collapsible Detected DNS Servers list (keeps Check Connected DNS button always visible below)
            if (dnsCheckState.systemDnsServers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val serverCount = dnsCheckState.systemDnsServers.size
                val encryptedCount = dnsCheckState.systemDnsServers.count { it.isEncrypted }
                val serversShape = RoundedCornerShape(12.dp)
                Surface(
                    shape = serversShape,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(serversShape)
                        .clickable { dnsServersExpanded = !dnsServersExpanded }
                        .testTag("toggle_detected_dns_servers")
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
                                text = "Detected DNS Servers ($serverCount)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$encryptedCount encrypted • ${serverCount - encryptedCount} interface",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconsaxTwoToneIcon(
                            imageVector = if (dnsServersExpanded) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                            contentDescription = if (dnsServersExpanded) "Collapse DNS servers" else "Expand DNS servers",
                iconSize = 24.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
                AnimatedVisibility(visible = dnsServersExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        dnsCheckState.systemDnsServers.forEach { server ->
                            DnsServerIdentityRow(server = server)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Prominent Connected DNS Check Button
            Button(
                onClick = onRunDnsCheck,
                enabled = !dnsCheckState.isChecking,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("check_active_dns_button")
            ) {
                if (dnsCheckState.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking Connected DNS…")
                } else {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                        contentDescription = null,
                        primaryColor = MaterialTheme.colorScheme.onSurface,
                        secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        iconSize = 18.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (dnsCheckState.checkedAtMs > 0L) {
                            "Re-check Connected DNS"
                        } else {
                            "Check Connected DNS"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DnsFlowPulseCanvas(
    amplitudeFraction: Float,
    isEmpty: Boolean,
    isTesting: Boolean,
    isSuccess: Boolean,
    isFailed: Boolean,
    responsePulseKey: Int,
    motionProgress: Float,
    isEncrypted: Boolean,
    reducedMotion: Boolean,
    animationPolicy: com.aistudio.netgate.ui.theme.AnimationPolicy? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val policy = animationPolicy ?: LocalAnimationPolicy.current
    val accent = if (isEncrypted) EmeraldPrimary else WifiAccent
    val idleAmplitude = 0.08f
    val targetAmplitude = when {
        isEmpty || isFailed -> idleAmplitude
        isTesting -> 0.34f
        else -> amplitudeFraction.coerceIn(idleAmplitude, 1f)
    }
    val animatedAmplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = MotionTokens.cleanTween(
            durationMillis = 460,
            priority = policy.priority,
            isReducedMotion = reducedMotion
        ),
        label = "dns_flow_pulse_amplitude"
    )

    // One-shot outward pulse. It runs only after a successful check and settles to zero.
    val pulse = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(responsePulseKey) {
        if (responsePulseKey <= 0 || reducedMotion) {
            pulse.snapTo(0f)
            return@LaunchedEffect
        }
        pulse.snapTo(0f)
        pulse.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(
                durationMillis = 720,
                easing = androidx.compose.animation.core.FastOutSlowInEasing
            )
        )
        pulse.snapTo(0f)
    }

    val mutedNodeColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val centerY = h * 0.5f
        val baseAmplitude = h * (0.06f + 0.30f * animatedAmplitude.coerceIn(0f, 1f))
        val phaseShift = if (isTesting) motionProgress * 6.2831855f else 0f
        val pointCount = 46
        val xs = FloatArray(pointCount)
        val ys = FloatArray(pointCount)
        for (i in 0 until pointCount) {
            val t = i / (pointCount - 1).toFloat()
            val x = t * w
            val envelope = (1f - kotlin.math.abs(t - 0.5f) * 1.15f).coerceIn(0.35f, 1f)
            val wave = kotlin.math.sin(t * 6.2831855f * 1.35f + phaseShift)
            val secondary = 0.35f * kotlin.math.sin(t * 6.2831855f * 2.7f - phaseShift * 0.6f)
            xs[i] = x
            ys[i] = centerY + (wave + secondary) * baseAmplitude * envelope
        }

        // Soft glow behind the wave.
        val glowPath = Path()
        glowPath.moveTo(xs[0], ys[0])
        for (i in 1 until pointCount - 1) {
            val xc = (xs[i] + xs[i + 1]) * 0.5f
            val yc = (ys[i] + ys[i + 1]) * 0.5f
            glowPath.cubicTo(xs[i], ys[i], xc, yc, xc, yc)
        }
        glowPath.lineTo(xs[pointCount - 1], ys[pointCount - 1])
        drawPath(
            path = glowPath,
            color = accent.copy(alpha = 0.16f),
            style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
        )

        // Crisp waveform line.
        val wavePath = Path()
        wavePath.moveTo(xs[0], ys[0])
        for (i in 1 until pointCount - 1) {
            val xc = (xs[i] + xs[i + 1]) * 0.5f
            val yc = (ys[i] + ys[i + 1]) * 0.5f
            wavePath.cubicTo(xs[i], ys[i], xc, yc, xc, yc)
        }
        wavePath.lineTo(xs[pointCount - 1], ys[pointCount - 1])
        drawPath(
            path = wavePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    accent.copy(alpha = 0.55f),
                    accent,
                    accent.copy(alpha = 0.75f)
                )
            ),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Central DNS response node.
        val nodeRadius = (5.dp + 3.dp * animatedAmplitude.coerceIn(0f, 1f)).toPx()
        drawCircle(
            color = accent.copy(alpha = 0.18f),
            radius = nodeRadius * 2.6f,
            center = Offset(w * 0.5f, centerY)
        )
        drawCircle(
            color = accent.copy(alpha = 0.92f),
            radius = nodeRadius,
            center = Offset(w * 0.5f, centerY)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.72f),
            radius = nodeRadius * 0.38f,
            center = Offset(w * 0.5f, centerY)
        )

        // One-shot outward pulse for a successful response.
        val pulseValue = pulse.value
        if (pulseValue > 0f && isSuccess && !reducedMotion) {
            val pulseRadius = nodeRadius + (w * 0.18f) * pulseValue
            val pulseAlpha = (1f - pulseValue).coerceIn(0f, 1f) * 0.55f
            drawCircle(
                color = accent.copy(alpha = pulseAlpha),
                radius = pulseRadius,
                center = Offset(w * 0.5f, centerY),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Failed state: keep a calm neutral wave and a muted node, with no success pulse.
        if (isFailed) {
            drawCircle(
                color = mutedNodeColor.copy(alpha = 0.22f),
                radius = nodeRadius * 0.85f,
                center = Offset(w * 0.5f, centerY)
            )
        }
    }
}
