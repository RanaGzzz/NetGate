package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.DnsLeakCheckItem
import com.aistudio.netgate.data.model.DnsLeakCheckStatus
import com.aistudio.netgate.data.model.DnsLeakTestState
import com.aistudio.netgate.data.model.DnsLeakVerdict
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

/**
 * Option 2 Bento: DNS Leak & Encryption Audit Card
 * Features a 4-grid security checklist, live telemetry row, detailed check list,
 * prominent "Run DNS Leak Test" button, and "Enable VPN" trigger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DnsLeakAuditBentoCard(
    leakTestState: DnsLeakTestState,
    preferences: FirewallPreferencesState,
    isFirewallActive: Boolean,
    vpnRuntimeState: VpnRuntimeState,
    onRunDnsLeakTest: () -> Unit,
    onRequestEnableFirewall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = when (leakTestState.verdict) {
        DnsLeakVerdict.NO_LEAK -> EmeraldPrimary
        DnsLeakVerdict.PARTIAL_RISK -> WarningAmber
        DnsLeakVerdict.LEAK_DETECTED -> BlockedRed
        DnsLeakVerdict.IDLE -> WifiAccent
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = accent.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dns_leak_test_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row: Verdict Icon & Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.20f else 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val leakPolicy = LocalAnimationPolicy.current
                            val leakProgress = rememberLifecycleMotionProgress(
                                active = leakPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (leakTestState.isRunning) 1200 else 3000,
                                label = "dns_leak_audit_icon"
                            ).value
                            val hasLeak = leakTestState.verdict == DnsLeakVerdict.LEAK_DETECTED
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension / 2f * 0.72f
                                if (leakTestState.isRunning) {
                                    val sweepStart = leakProgress * 360f
                                    drawArc(
                                        color = accent.copy(alpha = 0.85f),
                                        startAngle = sweepStart - 40f,
                                        sweepAngle = 80f,
                                        useCenter = false,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                                            width = 2.dp.toPx(),
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                                        ),
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                                    )
                                } else if (hasLeak) {
                                    val pulse = 0.45f + 0.35f * kotlin.math.sin(leakProgress * 2f * kotlin.math.PI).toFloat()
                                    drawCircle(
                                        color = BlockedRed.copy(alpha = pulse.coerceIn(0f, 1f)),
                                        radius = radius,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                                    )
                                } else {
                                    val pulse = 0.20f + 0.12f * kotlin.math.sin(leakProgress * 2f * kotlin.math.PI).toFloat()
                                    drawCircle(
                                        color = accent.copy(alpha = pulse.coerceIn(0f, 1f)),
                                        radius = radius * 0.7f,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = when (leakTestState.verdict) {
                                    DnsLeakVerdict.NO_LEAK -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
                                    DnsLeakVerdict.PARTIAL_RISK -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2)
                                    DnsLeakVerdict.LEAK_DETECTED -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_danger)
                                    DnsLeakVerdict.IDLE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_radar)
                                },
                                contentDescription = null,
                iconSize = 22.dp,
                                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "DNS Leak & Encryption Audit",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = leakTestState.verdict.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = accent
                        )
                    }
                }

                if (vpnRuntimeState.isTunnelActive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldPrimary.copy(alpha = if (isDark) 0.20f else 0.12f),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.40f))
                    ) {
                        Text(
                            text = "VPN TUN ON",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4-Grid Security Status Matrix (Option 2 Bento)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "Leak Protection Matrix",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SecurityMatrixTile(
                            label = "Egress IP",
                            status = if (leakTestState.verdict == DnsLeakVerdict.NO_LEAK) "Healthy ✓" else "Auditing",
                            accent = if (leakTestState.verdict == DnsLeakVerdict.NO_LEAK) EmeraldPrimary else WifiAccent,
                            modifier = Modifier.weight(1f)
                        )
                        SecurityMatrixTile(
                            label = "ISP Hijack",
                            status = if (leakTestState.verdict != DnsLeakVerdict.LEAK_DETECTED) "Secured ✓" else "Risk ⚠",
                            accent = if (leakTestState.verdict != DnsLeakVerdict.LEAK_DETECTED) EmeraldPrimary else BlockedRed,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SecurityMatrixTile(
                            label = "WebRTC",
                            status = if (leakTestState.verdict != DnsLeakVerdict.LEAK_DETECTED) "Guarded ✓" else "Exposed ⚠",
                            accent = if (leakTestState.verdict != DnsLeakVerdict.LEAK_DETECTED) EmeraldPrimary else WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                        SecurityMatrixTile(
                            label = "DoH Latency",
                            status = leakTestState.dohLatencyMs?.let { "$it ms" } ?: "Active ✓",
                            accent = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = leakTestState.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Telemetry Badges Row
            if (leakTestState.dohLatencyMs != null ||
                leakTestState.egressIp != null ||
                leakTestState.activeSystemDns.isNotEmpty()
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    leakTestState.dohLatencyMs?.let { ms ->
                        LeakTelemetryBadge(
                            label = "DoH Latency",
                            value = "$ms ms",
                            accent = EmeraldPrimary
                        )
                    }
                    leakTestState.egressIp?.let { ip ->
                        LeakTelemetryBadge(
                            label = "Egress IP",
                            value = ip,
                            accent = WifiAccent
                        )
                    }
                    leakTestState.egressColo?.let { colo ->
                        LeakTelemetryBadge(
                            label = "POP / Edge",
                            value = colo,
                            accent = WifiAccent
                        )
                    }
                    if (leakTestState.activeSystemDns.isNotEmpty()) {
                        LeakTelemetryBadge(
                            label = "System DNS",
                            value = "${leakTestState.activeSystemDns.size} server(s)",
                            accent = WarningAmber
                        )
                    }
                }
            }

            // Detailed Check Rows
            if (leakTestState.checks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    leakTestState.checks.forEach { checkItem ->
                        LeakCheckRow(item = checkItem)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons Row: Run Leak Test Button + Enable VPN Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = onRunDnsLeakTest,
                    enabled = !leakTestState.isRunning,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("run_dns_leak_test_button")
                ) {
                    if (leakTestState.isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Running Leak Audit…")
                    } else {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (leakTestState.lastTestedAtMs > 0L) "Re-run Leak Test" else "Run DNS Leak Test"
                        )
                    }
                }

                if (!isFirewallActive) {
                    FilledTonalButton(
                        onClick = onRequestEnableFirewall,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("leak_enable_firewall_button")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_logout),
                            contentDescription = "Enable Firewall",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enable VPN")
                    }
                }
            }

            if (preferences.isFirewallEnabled && !vpnRuntimeState.isTunnelActive) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tip: Enable Ad Blocker, Website Filter, or HTTPS Proxy so DNS routes through NetGate TUN.",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarningAmber
                )
            }
        }
    }
}

@Composable
private fun SecurityMatrixTile(
    label: String,
    status: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}
