package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import io.eyram.iconsax.R as IconsaxR

/**
 * Compact privacy-protection summary for the Advanced overview.
 *
 * This is presentation only. It reads existing state and does not change
 * filtering, policy, persistence, or navigation behavior.
 */
@Composable
internal fun PrivacyProtectionCard(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    val trackerLists = state.adFilterLists.filter { item ->
        item.category.contains("Track", ignoreCase = true) ||
            item.category.contains("Privacy", ignoreCase = true) ||
            item.id.contains("privacy", ignoreCase = true)
    }
    val trackerEnabledCount = trackerLists.count { it.isEnabled }
    val adBlockerOn = state.isAdBlockerEnabled

    val trackerStatus = when {
        !adBlockerOn || trackerEnabledCount == 0 -> "OFF"
        !isFirewallActive -> "CONFIGURED"
        else -> "ACTIVE"
    }
    val essentialStatus = when {
        !state.isEssentialPassthroughEnabled -> "OFF"
        !isFirewallActive -> "CONFIGURED"
        else -> "ACTIVE"
    }
    val dohStatus = when {
        !state.useDohUpstream -> "OFF"
        !isFirewallActive -> "CONFIGURED"
        else -> "ACTIVE"
    }
    val dnsTransportStatus = if (isFirewallActive) "ACTIVE" else "CONFIGURED"
    val antiPoisonStatus = when {
        !state.antiDnsPoisonEnabled -> "OFF"
        !isFirewallActive -> "CONFIGURED"
        else -> "ACTIVE"
    }
    val httpsProxyStatus = when {
        !state.isHttpsProxyEnabled -> "OFF"
        isFirewallActive && state.isHttpsProxyActive -> "ACTIVE"
        else -> "CONFIGURED"
    }
    val sniStatus = when {
        !state.isHttpsProxyEnabled -> "NOT_APPLICABLE"
        isFirewallActive && state.isHttpsProxyActive -> "ACTIVE"
        else -> "CONFIGURED"
    }
    val blockQuicStatus = when {
        !state.blockQuicForDpiBypass -> "OFF"
        !isFirewallActive -> "CONFIGURED"
        else -> "ACTIVE"
    }

    FrostedSurface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Privacy Protection",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Network privacy features available through NetGate and their limits.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_filter),
                name = "Tracker & ad-domain filtering",
                explanation = "Filter lists block known ad and tracker domains in DNS/HTTPS decisions.",
                status = trackerStatus,
                scope = "Through NetGate only. ${trackerEnabledCount} tracker list(s) enabled. Blocked decisions are matches, not confirmed prevention."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                name = "Essential passthrough",
                explanation = "Essential domains bypass filtering to keep services working.",
                status = essentialStatus,
                scope = "Applies to DNS/proxy decisions."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cloud),
                name = "DoH upstream",
                explanation = "DNS queries use an HTTPS upstream when enabled.",
                status = dohStatus,
                scope = "DNS path only. Apps or the OS can still use other DNS."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                name = "DNS transport",
                explanation = "Transport mode: ${state.dnsTransportMode.title}.",
                status = dnsTransportStatus,
                scope = "DNS path only."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                name = "Anti-DNS-poisoning",
                explanation = "Detects forged DNS responses.",
                status = antiPoisonStatus,
                scope = "DNS responses through NetGate."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                name = "HTTPS proxy",
                explanation = "Local HTTPS proxy inspects SNI and strips tracking parameters.",
                status = httpsProxyStatus,
                scope = "HTTPS traffic through NetGate. Not all apps or paths are covered."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security_safe),
                name = "SNI proxy preset",
                explanation = "Selected preset: ${state.sniProxyPreset.title}.",
                status = sniStatus,
                scope = "HTTPS/SNI path. Configured in SNI & DPI settings."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                name = "Block QUIC",
                explanation = "Blocks QUIC to force inspectable HTTPS.",
                status = blockQuicStatus,
                scope = "HTTPS/QUIC traffic through NetGate."
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            PrivacyCapabilityRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                name = "Privacy diagnostics",
                explanation = "DNS leak tests and browser diagnostics observe behavior.",
                status = "OBSERVED",
                scope = "Observation only. Diagnostics do not enforce or change policy."
            )

            Text(
                text = "Limits: per-app rules apply only when NetGate can identify one exact originating app. Settings here are read-only summaries; change them in their own screens. No comprehensive device-wide privacy protection is claimed.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PrivacyCapabilityRow(
    icon: ImageVector,
    name: String,
    explanation: String,
    status: String,
    scope: String,
    modifier: Modifier = Modifier
) {
    val statusColor = when (status) {
        "OFF", "UNAVAILABLE", "NOT_APPLICABLE" -> MaterialTheme.colorScheme.onSurfaceVariant
        "CONFIGURED", "INCONCLUSIVE", "NEEDS_ATTENTION" -> WarningAmber
        "ACTIVE", "ENFORCED" -> EmeraldPrimary
        "OBSERVED" -> WifiAccent
        "FAILED" -> BlockedRed
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconsaxTwoToneIcon(
            imageVector = icon,
            contentDescription = null,
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            iconSize = 18.dp,
            modifier = Modifier
                .size(18.dp)
                .padding(top = 2.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor,
                    maxLines = 1
                )
            }
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = scope,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
