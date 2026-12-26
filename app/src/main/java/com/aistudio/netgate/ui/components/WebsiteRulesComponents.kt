package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.TempAllowDuration
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.WebsiteRuleItem
import com.aistudio.netgate.data.model.WebsiteTabSection
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress

/** Quick-add sites with their brand colour (used for the chip icon). */
private val QUICK_SUGGESTED_SITES = listOf(
    "tiktok.com" to Color(0xFFFE2C55),
    "instagram.com" to Color(0xFFE1306C),
    "facebook.com" to Color(0xFF1877F2),
    "youtube.com" to Color(0xFFFF0000),
    "x.com" to Color(0xFFE7E9EA),
    "reddit.com" to Color(0xFFFF4500),
    "snapchat.com" to Color(0xFFFFFC00),
    "netflix.com" to Color(0xFFE50914),
    "twitch.tv" to Color(0xFF9146FF),
    "pinterest.com" to Color(0xFFE60023),
    "discord.com" to Color(0xFF5865F2),
    "telegram.org" to Color(0xFF26A5E4),
    "whatsapp.com" to Color(0xFF25D366),
    "spotify.com" to Color(0xFF1DB954),
    "linkedin.com" to Color(0xFF0A66C2),
    "tumblr.com" to Color(0xFF3B5998)
)
private val QUICK_SUGGESTED_DOMAINS = QUICK_SUGGESTED_SITES.map { it.first }

fun LazyListScope.websiteManagementItems(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    connectionDetails: ConnectionDetails,
    domainInput: String,
    selectedSection: WebsiteTabSection,
    filteredBypassApps: List<ManagedApp>,
    appSearchQuery: String,
    loadIcon: suspend (String) -> ImageBitmap?,
    onDomainInputChange: (String) -> Unit,
    onSelectFilterMode: (WebsiteFilterMode) -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onOpenDnsProtection: () -> Unit,
    onAllowDomainPermanently: (String) -> Unit,
    onBlockDomainPermanently: (String) -> Unit,
    onAllowDomainTemporarily: (String, TempAllowDuration) -> Unit,
    onSelectSection: (WebsiteTabSection) -> Unit,
    onClearWebsiteRules: (Boolean) -> Unit,
    onClearBypassApps: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onAppSearchQueryChange: (String) -> Unit,
    onToggleWebsiteRuleEnabled: (String, Boolean) -> Unit,
    onDeleteWebsiteRule: (String) -> Unit,
    onToggleBypassApp: (String) -> Unit
) {
    val effectiveRuleSection = when (selectedSection) {
        WebsiteTabSection.BLOCKLIST,
        WebsiteTabSection.WHITELIST,
        WebsiteTabSection.ALLOWED_APPS -> selectedSection
        else -> WebsiteTabSection.BLOCKLIST
    }

    item(key = "website_mode_card") {
        WebsiteModeControlCard(
            state = state,
            isFirewallActive = isFirewallActive,
            connectionDetails = connectionDetails,
            onSelectFilterMode = onSelectFilterMode,
            onRequestEnableFirewall = onRequestEnableFirewall,
            onOpenDnsProtection = onOpenDnsProtection
        )
    }

    item(key = "website_manual_input") {
        ManualDomainEntryCard(
            domainInput = domainInput,
            selectedSection = effectiveRuleSection,
            onDomainInputChange = onDomainInputChange,
            onAddRule = { isWhitelist ->
                if (isWhitelist) {
                    onAllowDomainPermanently(domainInput)
                } else {
                    onBlockDomainPermanently(domainInput)
                }
                onDomainInputChange("")
            },
            onQuickAddDomain = { domain, isWhitelist ->
                if (isWhitelist) {
                    onAllowDomainPermanently(domain)
                } else {
                    onBlockDomainPermanently(domain)
                }
            },
            onAddTemporaryRule = { domain, duration ->
                onAllowDomainTemporarily(domain, duration)
                onDomainInputChange("")
            }
        )
    }

    if (state.recentBlockedDomains.isNotEmpty()) {
        item(key = "website_recent_blocked") {
            RecentBlockedDomainsCard(
                domains = state.recentBlockedDomains,
                onAllowDomain = onAllowDomainPermanently
            )
        }
    }

    item(key = "website_rule_tabs") {
        WebsiteRulesSubTabsBar(
            selectedSection = effectiveRuleSection,
            blocklistCount = state.blocklistRules.size,
            whitelistCount = state.whitelistRules.size,
            allowedAppsCount = state.bypassPackages.size,
            onSelectSection = onSelectSection,
            onClearCurrent = {
                when (effectiveRuleSection) {
                    WebsiteTabSection.BLOCKLIST -> onClearWebsiteRules(false)
                    WebsiteTabSection.WHITELIST -> onClearWebsiteRules(true)
                    WebsiteTabSection.ALLOWED_APPS -> onClearBypassApps()
                    else -> Unit
                }
            },
            onOpenImport = onOpenImport,
            onOpenExport = onOpenExport,
            onOpenBackupRestore = onOpenBackupRestore
        )
    }

    websiteRulesSectionItems(
        selectedSection = effectiveRuleSection,
        blocklistRules = state.blocklistRules,
        whitelistRules = state.whitelistRules,
        filteredBypassApps = filteredBypassApps,
        bypassPackages = state.bypassPackages,
        appSearchQuery = appSearchQuery,
        onAppSearchQueryChange = onAppSearchQueryChange,
        loadIcon = loadIcon,
        onToggleRuleEnabled = onToggleWebsiteRuleEnabled,
        onDeleteRule = onDeleteWebsiteRule,
        onToggleBypassApp = onToggleBypassApp
    )
}

@Composable
fun WebsiteRulesSubTabsBar(
    selectedSection: WebsiteTabSection,
    blocklistCount: Int,
    whitelistCount: Int,
    allowedAppsCount: Int,
    onSelectSection: (WebsiteTabSection) -> Unit,
    onClearCurrent: () -> Unit,
    onOpenImport: () -> Unit = {},
    onOpenExport: () -> Unit = {},
    onOpenBackupRestore: () -> Unit = {}
) {
    val isDark = LocalIsDarkTheme.current
    val ruleSections = listOf(
        WebsiteTabSection.BLOCKLIST,
        WebsiteTabSection.WHITELIST,
        WebsiteTabSection.ALLOWED_APPS
    )
    val currentCount = when (selectedSection) {
        WebsiteTabSection.BLOCKLIST -> blocklistCount
        WebsiteTabSection.WHITELIST -> whitelistCount
        WebsiteTabSection.ALLOWED_APPS -> allowedAppsCount
        else -> 0
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Domain Rules & App Exceptions",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onOpenImport,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.testTag("rules_import_button")
            ) {
                Text("Import", maxLines = 1, softWrap = false)
            }
            TextButton(
                onClick = onOpenExport,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.testTag("rules_export_button")
            ) {
                Text("Export", maxLines = 1, softWrap = false)
            }
            TextButton(
                onClick = onOpenBackupRestore,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.testTag("rules_backup_restore_button")
            ) {
                Text("Backup", maxLines = 1, softWrap = false)
            }
            if (currentCount > 0) {
                TextButton(
                    onClick = onClearCurrent,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.testTag("clear_current_website_section_button")
                ) {
                    Text("Clear ($currentCount)", maxLines = 1, softWrap = false)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        val blocklistSectionIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
        val whitelistSectionIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
        val allowedAppsSectionIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1)
        val sectionTabItems = remember(blocklistCount, whitelistCount, allowedAppsCount, blocklistSectionIcon, whitelistSectionIcon, allowedAppsSectionIcon) {
            ruleSections.map { section ->
                val count = when (section) {
                    WebsiteTabSection.BLOCKLIST -> blocklistCount
                    WebsiteTabSection.WHITELIST -> whitelistCount
                    WebsiteTabSection.ALLOWED_APPS -> allowedAppsCount
                    else -> 0
                }
                val (activeIcon, inactiveIcon) = when (section) {
                    WebsiteTabSection.BLOCKLIST -> blocklistSectionIcon to blocklistSectionIcon
                    WebsiteTabSection.WHITELIST -> whitelistSectionIcon to whitelistSectionIcon
                    else -> allowedAppsSectionIcon to allowedAppsSectionIcon
                }
                GlassTabItem(
                    label = "${section.label} ($count)",
                    testTag = "website_section_tab_${section.name.lowercase()}",
                    activeIcon = activeIcon,
                    inactiveIcon = inactiveIcon
                )
            }
        }
        GlassTabs(
            items = sectionTabItems,
            selectedIndex = ruleSections.indexOf(selectedSection).coerceAtLeast(0),
            onSelect = { index -> onSelectSection(ruleSections[index]) },
            variant = GlassTabVariant.CHIP,
            minScrollableTabWidth = 114.dp
        )
    }
}

fun LazyListScope.websiteRulesSectionItems(
    selectedSection: WebsiteTabSection,
    blocklistRules: List<WebsiteRuleItem>,
    whitelistRules: List<WebsiteRuleItem>,
    filteredBypassApps: List<ManagedApp>,
    bypassPackages: Set<String>,
    appSearchQuery: String,
    onAppSearchQueryChange: (String) -> Unit,
    loadIcon: suspend (String) -> ImageBitmap?,
    onToggleRuleEnabled: (String, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onToggleBypassApp: (String) -> Unit
) {
    when (selectedSection) {
        WebsiteTabSection.BLOCKLIST -> {
            if (blocklistRules.isEmpty()) {
                item(key = "empty_blocklist") {
                    EmptyWebsiteRulesCard(
                        title = "No blocked websites yet",
                        subtitle = "Type any domain above (e.g. tiktok.com) and tap Blocklist to prevent browsers and apps from resolving it.",
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
                    )
                }
            } else {
                items(items = blocklistRules, key = { "block_${it.domain}" }) { rule ->
                    WebsiteRuleRow(
                        rule = rule,
                        onToggleEnabled = { enabled -> onToggleRuleEnabled(rule.domain, enabled) },
                        onDelete = { onDeleteRule(rule.domain) }
                    )
                }
            }
        }

        WebsiteTabSection.WHITELIST -> {
            if (whitelistRules.isEmpty()) {
                item(key = "empty_whitelist") {
                    EmptyWebsiteRulesCard(
                        title = "No whitelisted websites yet",
                        subtitle = "Add trusted domains here (e.g. wikipedia.org). Whitelisted domains always bypass both Ad Blocker and Website Lockdown.",
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
                    )
                }
            } else {
                items(items = whitelistRules, key = { "allow_${it.domain}" }) { rule ->
                    WebsiteRuleRow(
                        rule = rule,
                        onToggleEnabled = { enabled -> onToggleRuleEnabled(rule.domain, enabled) },
                        onDelete = { onDeleteRule(rule.domain) }
                    )
                }
            }
        }

        WebsiteTabSection.ALLOWED_APPS -> {
            item(key = "allowed_apps_header") {
                AllowedAppsSearchCard(
                    query = appSearchQuery,
                    onQueryChange = onAppSearchQueryChange,
                    selectedCount = bypassPackages.size
                )
            }
            if (filteredBypassApps.isEmpty()) {
                item(key = "empty_allowed_apps") {
                    EmptyWebsiteRulesCard(
                        title = "No matching apps",
                        subtitle = "Clear your app search query to select apps that bypass Website & Ad Filtering.",
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1)
                    )
                }
            } else {
                items(items = filteredBypassApps, key = { "bypass_${it.packageName}" }) { app ->
                    AllowedBypassAppRow(
                        app = app,
                        isBypassEnabled = app.packageName in bypassPackages,
                        loadIcon = loadIcon,
                        onToggle = { onToggleBypassApp(app.packageName) }
                    )
                }
            }
        }

        else -> Unit
    }
}

@Composable
fun WebsiteModeControlCard(
    state: WebsiteBlockerUiState,
    isFirewallActive: Boolean,
    connectionDetails: ConnectionDetails,
    onSelectFilterMode: (WebsiteFilterMode) -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onOpenDnsProtection: () -> Unit
) {
    val accent = when (state.filterMode) {
        WebsiteFilterMode.OFF -> WifiAccent
        WebsiteFilterMode.BLOCKLIST -> BlockedRed
        WebsiteFilterMode.WHITELIST_ONLY -> EmeraldPrimary
    }
    val modePolicy = LocalAnimationPolicy.current
    val modeEnforced = state.filterMode != WebsiteFilterMode.OFF && isFirewallActive
    val modeProgress = rememberLifecycleMotionProgress(
        active = modePolicy.infiniteAnimationsEnabled,
        durationMillis = when {
            !modeEnforced -> 3600
            state.filterMode == WebsiteFilterMode.BLOCKLIST -> 1500
            state.filterMode == WebsiteFilterMode.WHITELIST_ONLY -> 1800
            else -> 4200
        },
        label = "website_filter_mode_icon"
    ).value
    val modeNeutral = MaterialTheme.colorScheme.onSurfaceVariant

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        // Accent (and its hue) is shown in every mode, including Off.
        borderAccent = accent.copy(alpha = if (state.filterMode != WebsiteFilterMode.OFF) 0.55f else 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("website_mode_control_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = when (state.filterMode) {
                                    WebsiteFilterMode.OFF -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
                                    WebsiteFilterMode.BLOCKLIST -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
                                    WebsiteFilterMode.WHITELIST_ONLY -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock)
                                },
                                contentDescription = null,
                iconSize = 20.dp,
                                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .size(20.dp)
                                    .drawWithContent {
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val radius = size.minDimension * 0.72f
                                        val y = center.y
                                        when (state.filterMode) {
                                            WebsiteFilterMode.BLOCKLIST -> {
                                                // Blocklist: request dot enters from the right and is stopped at the icon edge.
                                                val p = modeProgress
                                                val startX = size.width * 1.15f
                                                val stopX = size.width * 0.62f
                                                val x = startX + (stopX - startX) * p
                                                drawCircle(
                                                    color = accent.copy(alpha = if (modeEnforced) 0.90f else 0.45f),
                                                    radius = 1.6.dp.toPx(),
                                                    center = Offset(x, y)
                                                )
                                                if (p > 0.86f) {
                                                    val burst = (p - 0.86f) / 0.14f
                                                    drawCircle(
                                                        color = accent.copy(alpha = (1f - burst).coerceIn(0f, 1f) * 0.7f),
                                                        radius = 3.dp.toPx() * (0.6f + burst * 0.6f),
                                                        center = Offset(stopX, y),
                                                        style = Stroke(width = 1.2.dp.toPx())
                                                    )
                                                }
                                            }
                                            WebsiteFilterMode.WHITELIST_ONLY -> {
                                                // Whitelist: trusted request dot passes through the locked ring.
                                                val p = modeProgress
                                                val x = size.width * (-0.20f + 1.40f * p)
                                                drawCircle(
                                                    color = accent.copy(alpha = if (modeEnforced) 0.90f else 0.45f),
                                                    radius = 1.6.dp.toPx(),
                                                    center = Offset(x, y)
                                                )
                                                drawArc(
                                                    color = accent.copy(alpha = if (modeEnforced) 0.65f else 0.30f),
                                                    startAngle = p * 360f,
                                                    sweepAngle = 80f,
                                                    useCenter = false,
                                                    topLeft = Offset(center.x - radius, center.y - radius),
                                                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                                                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
                                                )
                                            }
                                            WebsiteFilterMode.OFF -> {
                                                // Off: neutral marker drifts slowly around the globe icon.
                                                val angle = (modeProgress * 2f * Math.PI).toFloat()
                                                drawCircle(
                                                    color = modeNeutral.copy(alpha = 0.45f),
                                                    radius = 1.3.dp.toPx(),
                                                    center = Offset(
                                                        center.x + radius * kotlin.math.cos(angle),
                                                        center.y + radius * kotlin.math.sin(angle)
                                                    )
                                                )
                                            }
                                        }
                                        drawContent()
                                    }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Website Filter Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isFirewallActive) {
                                "VPN DNS Guard active"
                            } else {
                                "Firewall paused — tap Enable below"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isFirewallActive) MaterialTheme.colorScheme.primary else WarningAmber
                        )
                    }
                }

                if (isFirewallActive && state.filterMode != WebsiteFilterMode.OFF) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = state.filterMode.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (state.filterMode != WebsiteFilterMode.OFF && isFirewallActive) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DnsCounterPill(
                        label = "Blocked Queries",
                        count = state.blockedDnsCount,
                        accent = BlockedRed,
                        modifier = Modifier.weight(1f)
                    )
                    DnsCounterPill(
                        label = "Allowed Queries",
                        count = state.allowedDnsCount,
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!isFirewallActive && state.filterMode != WebsiteFilterMode.OFF) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequestEnableFirewall,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("website_enable_firewall_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_logout),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enable Firewall to Enforce Rules")
                }
            }

            if (connectionDetails.isPrivateDnsActive &&
                connectionDetails.privateDnsMode == "hostname" &&
                state.filterMode != WebsiteFilterMode.OFF
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WarningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2),
                            contentDescription = null,
                iconSize = 20.dp,
                            primaryColor = WarningAmber, secondaryColor = WarningAmber.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "System Private DNS (${connectionDetails.privateDnsHostname ?: "hostname"}) is active",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Android Private DNS-over-TLS can bypass local website filtering. Set Private DNS to Automatic when using Website Blocker.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenDnsProtection) {
                            Text("DNS")
                        }
                    }
                }
            }

            if (state.filterMode != WebsiteFilterMode.OFF) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WifiAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("website_doh_guard_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                            contentDescription = null,
                iconSize = 18.dp,
                            primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Chrome & Firefox Anti-DoH + IPv6 Guard active. Close & reopen any already-open browser tabs to clear cached IPs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WebsiteFilterMode.entries.forEach { mode ->
                    val selected = state.filterMode == mode
                    val modeAccent = when (mode) {
                        WebsiteFilterMode.OFF -> MaterialTheme.colorScheme.primary
                        WebsiteFilterMode.BLOCKLIST -> BlockedRed
                        WebsiteFilterMode.WHITELIST_ONLY -> MaterialTheme.colorScheme.primary
                    }
                    val onSelectThisMode = {
                        onSelectFilterMode(mode)
                        if (mode != WebsiteFilterMode.OFF && !isFirewallActive) {
                            onRequestEnableFirewall()
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            modeAccent.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) {
                                modeAccent.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onSelectThisMode)
                            .testTag("website_mode_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NetGateRadioButton(
                                selected = selected,
                                onClick = onSelectThisMode
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsCounterPill(
    label: String,
    count: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ManualDomainEntryCard(
    domainInput: String,
    selectedSection: WebsiteTabSection,
    onDomainInputChange: (String) -> Unit,
    onAddRule: (isWhitelist: Boolean) -> Unit,
    onQuickAddDomain: (String, Boolean) -> Unit,
    onAddTemporaryRule: ((domain: String, duration: TempAllowDuration) -> Unit)? = null
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val defaultTargetIsWhitelist = selectedSection == WebsiteTabSection.WHITELIST

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Add Website Manually",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enter a domain or URL (automatically covers subdomains like *.domain.com).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
            val isDark = LocalIsDarkTheme.current
            val qpCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isQuantumPrism) {
                    if (isDark) QuantumPrismMidnightInk.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.90f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                },
                border = BorderStroke(
                    1.dp,
                    if (isQuantumPrism) qpCyan.copy(alpha = if (isDark) 0.36f else 0.42f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val inputPolicy = LocalAnimationPolicy.current
                    val inputProgress = rememberLifecycleMotionProgress(
                        active = inputPolicy.infiniteAnimationsEnabled,
                        durationMillis = if (domainInput.isNotEmpty()) 1800 else 3600,
                        label = "manual_domain_input_icon"
                    ).value
                    val inputNeutral = MaterialTheme.colorScheme.onSurfaceVariant
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                        contentDescription = null,
                iconSize = 20.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(20.dp)
                            .drawWithContent {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension * 0.68f
                                if (domainInput.isNotEmpty()) {
                                    // Typing a domain: scan arc circles the globe input icon.
                                    drawArc(
                                        color = EmeraldPrimary.copy(alpha = 0.85f),
                                        startAngle = inputProgress * 360f,
                                        sweepAngle = 90f,
                                        useCenter = false,
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                } else {
                                    // Empty input: neutral marker drifts slowly.
                                    val angle = (inputProgress * 2f * Math.PI).toFloat()
                                    drawCircle(
                                        color = inputNeutral.copy(alpha = 0.42f),
                                        radius = 1.2.dp.toPx(),
                                        center = Offset(
                                            center.x + radius * kotlin.math.cos(angle),
                                            center.y + radius * kotlin.math.sin(angle)
                                        )
                                    )
                                }
                                drawContent()
                            }
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (domainInput.isEmpty()) {
                            Text(
                                text = "e.g. youtube.com or https://news.ycombinator.com",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = domainInput,
                            onValueChange = onDomainInputChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (domainInput.isNotBlank()) {
                                        onAddRule(defaultTargetIsWhitelist)
                                        keyboard?.hide()
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("website_domain_input")
                        )
                    }
                    if (domainInput.isNotEmpty()) {
                        IconButton(
                            onClick = { onDomainInputChange("") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_domain_input_button")
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                contentDescription = "Clear domain input",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = {
                        onAddRule(false)
                        keyboard?.hide()
                    },
                    enabled = domainInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlockedRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_blocklist_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Blocklist", maxLines = 1)
                }

                Button(
                    onClick = {
                        onAddRule(true)
                        keyboard?.hide()
                    },
                    enabled = domainInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_whitelist_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Whitelist", maxLines = 1)
                }
            }

            if (onAddTemporaryRule != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Temp Allow:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TempAllowDuration.entries.forEach { duration ->
                        OutlinedButton(
                            onClick = {
                                if (domainInput.isNotBlank()) {
                                    onAddTemporaryRule(domainInput, duration)
                                    keyboard?.hide()
                                }
                            },
                            enabled = domainInput.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("temp_allow_${duration.name.lowercase()}_button")
                        ) {
                            Text(
                                text = duration.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (defaultTargetIsWhitelist) {
                    "Quick-add to Whitelist:"
                } else {
                    "Quick-add to Blocklist:"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            val quickAddIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_add)
            val quickSuggestedItems = remember(quickAddIcon) {
                QUICK_SUGGESTED_SITES.map { (domain, brand) ->
                    GlassTabItem(
                        label = domain,
                        activeIcon = quickAddIcon,
                        accentColor = brand,
                        testTag = "quick_domain_$domain"
                    )
                }
            }
            // One swipeable row; each site keeps its full domain and a brand-coloured "+".
            GlassTabs(
                items = quickSuggestedItems,
                selectedIndex = -1,
                onSelect = { index -> onQuickAddDomain(QUICK_SUGGESTED_DOMAINS[index], defaultTargetIsWhitelist) },
                variant = GlassTabVariant.CHIP,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun RecentBlockedDomainsCard(
    domains: List<String>,
    onAllowDomain: (String) -> Unit
) {
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = BlockedRed.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "Recently Blocked Domains (tap to Whitelist)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            val recentVerifyIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify)
            val recentDomainItems = remember(domains, recentVerifyIcon) {
                domains.map { domain ->
                    GlassTabItem(
                        label = domain,
                        activeIcon = recentVerifyIcon,
                        contentDescription = "Allow $domain"
                    )
                }
            }
            GlassChipFlowGroup(
                items = recentDomainItems,
                selectedIndex = null,
                onSelect = { index -> onAllowDomain(domains[index]) },
                showContainerTrack = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun WebsiteRuleRow(
    rule: WebsiteRuleItem,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val accent = if (rule.isWhitelist) EmeraldPrimary else BlockedRed
    val borderBrush = if (rule.isEnabled) {
        if (rule.isWhitelist) {
            Brush.horizontalGradient(
                listOf(
                    EmeraldPrimary.copy(alpha = 0.75f),
                    EmeraldPrimary.copy(alpha = 0.30f)
                )
            )
        } else {
            Brush.horizontalGradient(
                listOf(
                    BlockedRed.copy(alpha = 0.85f),
                    BlockedRed.copy(alpha = 0.35f)
                )
            )
        }
    } else null

    val rulePolicy = LocalAnimationPolicy.current
    val ruleProgress = rememberLifecycleMotionProgress(
        active = rulePolicy.infiniteAnimationsEnabled,
        durationMillis = when {
            rule.isEnabled && rule.isWhitelist -> 1700
            rule.isEnabled -> 1400
            else -> 4200
        },
        label = "website_rule_icon"
    ).value
    val ruleNeutral = MaterialTheme.colorScheme.onSurfaceVariant
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderBrushOverride = borderBrush,
        borderAccent = if (rule.isEnabled && borderBrush == null) accent.copy(alpha = 0.45f) else null,
        enableBackdropBlur = false,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("website_rule_row_${rule.domain}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    IconsaxTwoToneIcon(
                        imageVector = if (rule.isWhitelist) {
                            ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify)
                        } else {
                            ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
                        },
                        contentDescription = null,
                iconSize = 20.dp,
                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(20.dp)
                            .drawWithContent {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                if (rule.isEnabled) {
                                    if (rule.isWhitelist) {
                                        // Enabled allow rule: trusted dot passes through the icon.
                                        val x = size.width * (-0.15f + 1.30f * ruleProgress)
                                        drawCircle(
                                            color = EmeraldPrimary.copy(alpha = 0.85f),
                                            radius = 1.5.dp.toPx(),
                                            center = Offset(x, size.height * 0.5f)
                                        )
                                    } else {
                                        // Enabled block rule: incoming dot stops at the icon edge and bounces away.
                                        val p = ruleProgress
                                        val stopX = size.width * 0.60f
                                        val x = size.width * 1.15f + (stopX - size.width * 1.15f) * p
                                        drawCircle(
                                            color = accent.copy(alpha = 0.88f),
                                            radius = 1.5.dp.toPx(),
                                            center = Offset(x, size.height * 0.5f)
                                        )
                                        if (p > 0.85f) {
                                            val d = (p - 0.85f) / 0.15f
                                            drawCircle(
                                                color = accent.copy(alpha = (1f - d).coerceIn(0f, 1f) * 0.7f),
                                                radius = 2.6.dp.toPx(),
                                                center = Offset(stopX, size.height * (0.5f - 0.3f * d)),
                                                style = Stroke(width = 1.1.dp.toPx())
                                            )
                                        }
                                    }
                                } else {
                                    // Disabled rule: neutral marker drifts slowly around the icon.
                                    val angle = (ruleProgress * 2f * Math.PI).toFloat()
                                    val r = size.minDimension * 0.64f
                                    drawCircle(
                                        color = ruleNeutral.copy(alpha = 0.42f),
                                        radius = 1.2.dp.toPx(),
                                        center = Offset(
                                            center.x + r * kotlin.math.cos(angle),
                                            center.y + r * kotlin.math.sin(angle)
                                        )
                                    )
                                }
                                drawContent()
                            }
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = rule.domain,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rule.isTemporary) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = WarningAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = if (rule.isExpired()) "Expired" else "Temporary",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        rule.isExpired() -> "Expired temporary allow (inactive)"
                        rule.isTemporary -> {
                            val remainingMinutes = ((rule.expiresAtMillis - System.currentTimeMillis()) / 60000L).coerceAtLeast(1)
                            val remainingHours = remainingMinutes / 60
                            val timeStr = if (remainingHours >= 24) "${remainingHours / 24}d left" else if (remainingHours > 0) "${remainingHours}h left" else "${remainingMinutes}m left"
                            "Temporary allow • $timeStr (${rule.domain} & *.${rule.domain})"
                        }
                        rule.isWhitelist -> "Permanent allow (${rule.domain} & *.${rule.domain})"
                        else -> "Permanent block (${rule.domain} & *.${rule.domain})"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            NetGateSwitch(
                checked = rule.isEnabled,
                onCheckedChange = onToggleEnabled,
                compact = true,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent
                ),
                modifier = Modifier.testTag("website_rule_switch_${rule.domain}")
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("website_rule_delete_${rule.domain}")
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                    contentDescription = "Delete ${rule.domain}",
                iconSize = 24.dp,
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun AllowedAppsSearchCard(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedCount: Int
) {
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = DataAccent.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "Selected Apps Bypass ($selectedCount selected)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Selected apps bypass Website Blocker & Lockdown so only these apps (plus your Whitelist domains) keep full internet access.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bypassSearchPolicy = LocalAnimationPolicy.current
                    val bypassSearchProgress = rememberLifecycleMotionProgress(
                        active = bypassSearchPolicy.infiniteAnimationsEnabled,
                        durationMillis = if (query.isNotEmpty()) 1800 else 3600,
                        label = "bypass_app_search_icon"
                    ).value
                    val bypassSearchAccent = MaterialTheme.colorScheme.primary
                    val bypassSearchNeutral = MaterialTheme.colorScheme.onSurfaceVariant
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                        contentDescription = null,
                iconSize = 18.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(18.dp)
                            .drawWithContent {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val r = size.minDimension * 0.48f
                                if (query.isNotEmpty()) {
                                    // Active app filter: scan marker orbits the search lens.
                                    val angle = (bypassSearchProgress * 2f * Math.PI).toFloat()
                                    drawCircle(
                                        color = bypassSearchAccent.copy(alpha = 0.85f),
                                        radius = 1.4.dp.toPx(),
                                        center = Offset(
                                            center.x + r * kotlin.math.cos(angle),
                                            center.y + r * kotlin.math.sin(angle)
                                        )
                                    )
                                } else {
                                    // Idle: tiny neutral marker slides along the lens.
                                    val x = size.width * (0.25f + 0.5f * ((bypassSearchProgress * 2f) % 1f))
                                    drawCircle(
                                        color = bypassSearchNeutral.copy(alpha = 0.45f),
                                        radius = 1.1.dp.toPx(),
                                        center = Offset(x, size.height * 0.5f)
                                    )
                                }
                                drawContent()
                            }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Filter apps to allow in Lockdown…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bypass_app_search_input")
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                contentDescription = "Clear app filter",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllowedBypassAppRow(
    app: ManagedApp,
    isBypassEnabled: Boolean,
    loadIcon: suspend (String) -> ImageBitmap?,
    onToggle: () -> Unit
) {
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = app.packageName) {
        value = loadIcon(app.packageName)
    }

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        tintColor = if (isBypassEnabled) WifiAccent.copy(alpha = 0.12f) else null,
        borderAccent = if (isBypassEnabled) WifiAccent.copy(alpha = 0.55f) else null,
        enableBackdropBlur = false,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle)
            .testTag("bypass_app_row_${app.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap!!,
                            contentDescription = app.appName,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1),
                            contentDescription = app.appName,
                iconSize = 20.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        app.isAnyBlocked -> "Blocked in App Firewall • Unblock there to allow"
                        isBypassEnabled -> "Allowed full internet in Lockdown"
                        else -> app.packageName
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (app.isAnyBlocked) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            NetGateSwitch(
                checked = isBypassEnabled,
                onCheckedChange = { onToggle() },
                compact = true,
                modifier = Modifier.testTag("bypass_app_switch_${app.packageName}")
            )
        }
    }
}

@Composable
fun EmptyWebsiteRulesCard(
    title: String,
    subtitle: String,
    icon: ImageVector
) {
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val emptyPolicy = LocalAnimationPolicy.current
            val emptyProgress = rememberLifecycleMotionProgress(
                active = emptyPolicy.infiniteAnimationsEnabled,
                durationMillis = 4000,
                label = "empty_website_rules_icon"
            ).value
            val emptyTint = MaterialTheme.colorScheme.onSurfaceVariant
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                primaryColor = emptyTint,
                secondaryColor = emptyTint.copy(alpha = 0.5f),
                iconSize = 40.dp,
                modifier = Modifier
                    .size(40.dp)
                    .drawWithContent {
                        // Empty rules state: a neutral marker drifts around the icon, no filtering implied.
                        val angle = (emptyProgress * 2f * Math.PI).toFloat()
                        val r = size.minDimension * 0.66f
                        drawCircle(
                            color = emptyTint.copy(alpha = 0.42f),
                            radius = 1.8.dp.toPx(),
                            center = Offset(
                                size.width / 2f + r * kotlin.math.cos(angle),
                                size.height / 2f + r * kotlin.math.sin(angle)
                            )
                        )
                        drawContent()
                    }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
