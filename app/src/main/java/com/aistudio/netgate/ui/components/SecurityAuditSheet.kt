package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.aistudio.netgate.security.SecurityEvent
import com.aistudio.netgate.security.DnsPrivacyPolicy
import com.aistudio.netgate.security.SecurityEventLog
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.AuroraGlowingDot
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SecurityEventUiMeta(
    val shortChipLabel: String,
    val title: String,
    val badgeLabel: String,
    val formattedDetail: String,
    val explanation: String,
    val accentKind: SecurityAccentKind
)

private enum class SecurityAccentKind {
    INFO,
    SUCCESS,
    WARNING,
    ALERT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAuditSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val events by SecurityEventLog.eventsFlow.collectAsState(initial = SecurityEventLog.snapshot())
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<String?>(null) }
    var showGuide by remember { mutableStateOf(true) }
    var searchFocused by remember { mutableStateOf(false) }

    val types = remember(events) { events.map { it.type }.distinct().sorted() }
    val filteredNewestFirst = remember(events, query, selectedType) {
        val q = query.trim()
        events.asReversed().filter { event ->
            val meta = describeSecurityEvent(event)
            (selectedType == null || event.type == selectedType) &&
                (q.isEmpty() ||
                    event.type.contains(q, ignoreCase = true) ||
                    event.detail.contains(q, ignoreCase = true) ||
                    meta.title.contains(q, ignoreCase = true) ||
                    meta.formattedDetail.contains(q, ignoreCase = true))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer(
            modifier = Modifier.testTag("security_audit_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FrostedSheetDragHandle()

                // Header Row: Shield Badge + Title + Entry Counter + Guide Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VpnThemeIconBadge(
                        accent = colorScheme.primary,
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                        isActive = events.isNotEmpty(),
                        diameter = 42.dp,
                        iconSize = 21.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Security Audit Log",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = CircleShape,
                                color = colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.12f),
                                border = BorderStroke(0.75.dp, colorScheme.primary.copy(alpha = 0.40f))
                            ) {
                                Text(
                                    text = "${filteredNewestFirst.size} / ${events.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "On-device history of lock, biometric, backup, and update events.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (showGuide) {
                            colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f)
                        } else {
                            colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.50f else 0.78f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (showGuide) colorScheme.primary.copy(alpha = 0.55f) else colorScheme.outlineVariant.copy(alpha = 0.40f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { showGuide = !showGuide }
                            .testTag("security_audit_guide_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                                contentDescription = "Toggle security audit guide",
                iconSize = 16.dp,
                                primaryColor = if (showGuide) colorScheme.primary else colorScheme.onSurfaceVariant, secondaryColor = if (showGuide) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Info",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showGuide) colorScheme.primary else colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Frosted Capsule Search Bar
                val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
                val qpCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
                Surface(
                    shape = CircleShape,
                    color = if (isQuantumPrism) {
                        if (isDark) QuantumPrismMidnightInk.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.90f)
                    } else {
                        colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.50f else 0.76f)
                    },
                    border = BorderStroke(
                        width = if (isQuantumPrism && searchFocused) 1.5.dp else 1.dp,
                        color = when {
                            searchFocused -> (if (isQuantumPrism) qpCyan else colorScheme.primary).copy(alpha = 0.85f)
                            isQuantumPrism -> qpCyan.copy(alpha = if (isDark) 0.34f else 0.42f)
                            else -> colorScheme.outlineVariant.copy(alpha = 0.42f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                            contentDescription = null,
                iconSize = 18.dp,
                            primaryColor = if (searchFocused) colorScheme.primary else colorScheme.onSurfaceVariant, secondaryColor = if (searchFocused) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search events (e.g. biometric, failed, import)…",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    color = colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { searchFocused = it.isFocused }
                                    .testTag("security_audit_search_input")
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier
                                    .size(48.dp)
                                    .minimumInteractiveComponentSize()
                            ) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                    contentDescription = "Clear search",
                iconSize = 16.dp,
                                    primaryColor = colorScheme.onSurfaceVariant, secondaryColor = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Scrollable Event Category Filter Chips (human-friendly labels, never wraps mid-word)
                if (types.isNotEmpty()) {
                    val filterOptions: List<Pair<String?, String>> = listOf(null to "All (${events.size})") +
                        types.map { type -> type to formatEventChipLabel(type) }
                    val selectedIndex = filterOptions.indexOfFirst { it.first == selectedType }.coerceAtLeast(0)

                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text(
                            text = "Filter by Event Category",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        GlassTabs(
                            items = filterOptions.map { (typeKey, label) ->
                                GlassTabItem(
                                    label = label,
                                    testTag = if (typeKey == null) "security_filter_all" else "security_filter_${typeKey.lowercase()}"
                                )
                            },
                            selectedIndex = selectedIndex,
                            onSelect = { idx -> selectedType = filterOptions[idx].first },
                            variant = GlassTabVariant.CHIP,
                            forceEqualWidth = false,
                            minScrollableTabWidth = 88.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Balanced 2x2 Action Grid (prevents any button squishing or text clipping)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Retention Limit & Export Controls",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VpnCapsuleActionPill(
                            label = "Keep 100",
                            onClick = {
                                SecurityEventLog.trimTo(100)
                            },
                            enabled = events.size > 100,
                            accent = colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_audit_keep_100")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VpnCapsuleActionPill(
                            label = "Clear Log",
                            onClick = {
                                SecurityEventLog.clear()
                                selectedType = null
                            },
                            enabled = events.isNotEmpty(),
                            isPrimary = events.isNotEmpty(),
                            isDestructive = events.isNotEmpty(),
                            accent = BlockedRed,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_audit_clear")
                        )
                        VpnCapsuleActionPill(
                            label = "Export JSON",
                            onClick = {
                                val json = JSONArray().apply {
                                    filteredNewestFirst.forEach { e ->
                                        put(
                                            JSONObject()
                                                .put("t", e.timestampMs)
                                                .put("type", e.type)
                                                .put("detail", com.aistudio.netgate.security.DnsPrivacyPolicy.redactForExport(e.detail))
                                        )
                                    }
                                }.toString(2)
                                val file = File(context.cacheDir, "netgate-security-audit.json")
                                file.writeText(json)
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "NetGate Security Audit")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val chooser = Intent.createChooser(shareIntent, "Export Security Audit").apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(chooser) }
                            },
                            enabled = filteredNewestFirst.isNotEmpty(),
                            isPrimary = filteredNewestFirst.isNotEmpty(),
                            accent = colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_audit_export")
                        )
                    }
                }

                // Scrollable Info Guide + Recorded Security Events List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 430.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(vertical = 0.dp)
                ) {
                    item(key = "security_audit_guide") {
                        AnimatedVisibility(
                            visible = showGuide,
                            enter = fadeIn() + expandVertically(
                                animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                            ),
                            exit = fadeOut() + shrinkVertically(
                                animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                            )
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.48f else 0.72f),
                                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.30f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("security_audit_guide_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconsaxTwoToneIcon(
                                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                                            contentDescription = null,
                iconSize = 16.dp,
                                            primaryColor = colorScheme.primary, secondaryColor = colorScheme.primary.copy(alpha = 0.5f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "What This Log & Each Setting Does",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "Records security-sensitive events locally (biometric changes, failed unlocks, settings/backup imports, and update checks). Sensitive data like IPs, hostnames, packages, SSIDs, and MACs are redacted automatically before saving.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                        color = colorScheme.onSurfaceVariant
                                    )
                                    HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.28f))
                                    SecurityGuideBullet(
                                        label = "Keep 100",
                                        description = "Trims older logs so only the newest 50 or 100 events stay stored (max capacity: 200)."
                                    )
                                    SecurityGuideBullet(
                                        label = "Clear Log",
                                        description = "Permanently deletes all recorded security events from this device."
                                    )
                                    SecurityGuideBullet(
                                        label = "Export JSON",
                                        description = "Shares currently filtered redacted events as netgate-security-audit.json."
                                    )
                                    SecurityGuideBullet(
                                        label = "Search & Filters",
                                        description = "Filter by event type or search keywords like biometric, failed, or backup."
                                    )
                                }
                            }
                        }
                    }

                    if (filteredNewestFirst.isEmpty()) {
                        item(key = "security_audit_empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.42f else 0.65f),
                                border = BorderStroke(0.75.dp, colorScheme.outlineVariant.copy(alpha = 0.34f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                                        contentDescription = null,
                iconSize = 26.dp,
                                        primaryColor = colorScheme.primary, secondaryColor = colorScheme.primary.copy(alpha = 0.5f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Text(
                                        text = if (events.isEmpty()) {
                                            "No security audit events recorded yet"
                                        } else {
                                            "No events match your current filter"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (events.isEmpty()) {
                                            "Future lock failures, biometric hardware/enrollment changes, backup imports, and update checks will appear here."
                                        } else {
                                            "Try clearing the search query or selecting All categories."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredNewestFirst) { event ->
                            SecurityEventCard(event = event)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityGuideBullet(
    label: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "$label — $description",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SecurityEventCard(event: SecurityEvent) {
    val isDark = LocalIsDarkTheme.current
    val colorScheme = MaterialTheme.colorScheme
    val meta = remember(event.type, event.detail) { describeSecurityEvent(event) }
    val accent = when (meta.accentKind) {
        SecurityAccentKind.SUCCESS -> EmeraldPrimary
        SecurityAccentKind.WARNING -> WarningAmber
        SecurityAccentKind.ALERT -> BlockedRed
        SecurityAccentKind.INFO -> colorScheme.primary
    }
    val formattedTime = remember(event.timestampMs) {
        if (event.timestampMs > 0L) {
            SimpleDateFormat("MMM dd, HH:mm:ss", Locale.getDefault()).format(Date(event.timestampMs))
        } else {
            "Unknown time"
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.46f else 0.72f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.36f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("security_audit_event_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
            ) {
                val eventPolicy = LocalAnimationPolicy.current
                val eventProgress = rememberLifecycleMotionProgress(
                    active = eventPolicy.infiniteAnimationsEnabled,
                    durationMillis = when (meta.accentKind) {
                        SecurityAccentKind.ALERT -> 850
                        SecurityAccentKind.WARNING -> 1400
                        else -> 2600
                    },
                    label = "security_event_sweep"
                ).value
                IconsaxTwoToneIcon(
                    imageVector = securityEventIcon(event.type),
                    contentDescription = null,
                iconSize = 18.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension * 0.40f
                    val sweepAngle = eventProgress * 2f * kotlin.math.PI.toFloat()
                    val tip = Offset(
                        center.x + radius * kotlin.math.cos(sweepAngle),
                        center.y + radius * kotlin.math.sin(sweepAngle)
                    )
                    val crown = Offset(
                        center.x + radius * 0.25f * kotlin.math.cos(sweepAngle),
                        center.y + radius * 0.25f * kotlin.math.sin(sweepAngle)
                    )
                    val trailAngle = sweepAngle - 0.7f
                    val trail = Offset(
                        center.x + radius * 0.75f * kotlin.math.cos(trailAngle),
                        center.y + radius * 0.75f * kotlin.math.sin(trailAngle)
                    )
                    val sweepAlpha = when (meta.accentKind) {
                        SecurityAccentKind.ALERT -> 0.95f
                        SecurityAccentKind.WARNING -> 0.85f
                        else -> 0.70f
                    }
                    drawLine(
                        color = accent.copy(alpha = sweepAlpha * 0.55f),
                        start = center,
                        end = trail,
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = accent.copy(alpha = sweepAlpha),
                        start = crown,
                        end = tip,
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = accent,
                        radius = 1.9.dp.toPx(),
                        center = tip
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = meta.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.40f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            AuroraGlowingDot(color = accent, dotSize = 4.dp)
                            Text(
                                text = meta.badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Text(
                    text = meta.formattedDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface
                )

                Text(
                    text = "${meta.explanation} • $formattedTime",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatEventChipLabel(rawType: String): String = when (rawType) {
    "BIOMETRIC_AVAILABILITY_CHANGED" -> "Biometric Status"
    "BIOMETRIC_ENROLLMENT_CHANGED" -> "Biometric Enrolled"
    "BIOMETRIC_AUTH_FAILED" -> "Biometric Failed"
    "APP_LOCK_FAILED" -> "App Lock Failed"
    "SETTINGS_IMPORT_REJECTED" -> "Import Rejected"
    "SETTINGS_IMPORT_APPLIED" -> "Settings Imported"
    "UPDATE_SOURCE_REJECTED" -> "Update Blocked"
    "UPDATE_DOWNLOADED" -> "Update Ready"
    "UPDATE_DOWNLOAD_FAILED" -> "Update Failed"
    else -> rawType.lowercase()
        .split('_')
        .filter { it.isNotBlank() }
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }
        .ifBlank { "Event" }
}

private fun describeSecurityEvent(event: SecurityEvent): SecurityEventUiMeta {
    val detail = event.detail.trim()
    return when (event.type) {
        "BIOMETRIC_AVAILABILITY_CHANGED" -> {
            val nowAvailable = detail.contains("true", ignoreCase = true)
            SecurityEventUiMeta(
                shortChipLabel = "Biometric Status",
                title = "Biometric Availability Changed",
                badgeLabel = if (nowAvailable) "READY" else "UNAVAILABLE",
                formattedDetail = if (nowAvailable) {
                    "Biometric unlock hardware is now available on this device."
                } else {
                    "Biometric unlock hardware became unavailable or was disabled."
                },
                explanation = "Device security check",
                accentKind = if (nowAvailable) SecurityAccentKind.SUCCESS else SecurityAccentKind.WARNING
            )
        }
        "BIOMETRIC_ENROLLMENT_CHANGED" -> SecurityEventUiMeta(
            shortChipLabel = "Biometric Enrolled",
            title = "Biometric Enrollment Changed",
            badgeLabel = "NOTICE",
            formattedDetail = "System fingerprints or face credentials changed since last check.",
            explanation = "Helps detect added/removed device biometrics",
            accentKind = SecurityAccentKind.WARNING
        )
        "BIOMETRIC_AUTH_FAILED" -> SecurityEventUiMeta(
            shortChipLabel = "Biometric Failed",
            title = "Biometric Verification Failed",
            badgeLabel = "BLOCKED",
            formattedDetail = if (detail.isNotBlank()) {
                "Protected action denied: $detail"
            } else {
                "Biometric prompt was cancelled or failed."
            },
            explanation = "Sensitive action remained locked",
            accentKind = SecurityAccentKind.ALERT
        )
        "APP_LOCK_FAILED" -> SecurityEventUiMeta(
            shortChipLabel = "App Lock Failed",
            title = "App Lock Attempt Failed",
            badgeLabel = "DENIED",
            formattedDetail = if (detail.isNotBlank()) {
                "Unlock rejected ($detail)."
            } else {
                "Unlock attempt failed."
            },
            explanation = "App lock stayed engaged",
            accentKind = SecurityAccentKind.ALERT
        )
        "SETTINGS_IMPORT_APPLIED" -> SecurityEventUiMeta(
            shortChipLabel = "Settings Imported",
            title = "Settings / Backup Imported",
            badgeLabel = "APPLIED",
            formattedDetail = detail.replace("app=", "App rules: ")
                .replace(" web=", " • Web rules: ")
                .replace(" filters=", " • Filter lists: ")
                .ifBlank { "Configuration import completed." },
            explanation = "Restored configuration rules",
            accentKind = SecurityAccentKind.SUCCESS
        )
        "SETTINGS_IMPORT_REJECTED" -> SecurityEventUiMeta(
            shortChipLabel = "Import Rejected",
            title = "Settings Import Rejected",
            badgeLabel = "REJECTED",
            formattedDetail = "Blocked invalid or corrupted backup payload ($detail).",
            explanation = "Malicious or malformed import prevented",
            accentKind = SecurityAccentKind.ALERT
        )
        "UPDATE_SOURCE_REJECTED" -> SecurityEventUiMeta(
            shortChipLabel = "Update Blocked",
            title = "Untrusted Update Source Blocked",
            badgeLabel = "BLOCKED",
            formattedDetail = "Rejected an update URL that did not match trusted release origin.",
            explanation = "Update integrity protection",
            accentKind = SecurityAccentKind.ALERT
        )
        "UPDATE_DOWNLOADED" -> SecurityEventUiMeta(
            shortChipLabel = "Update Ready",
            title = "Verified App Update Downloaded",
            badgeLabel = "VERIFIED",
            formattedDetail = "Update package downloaded cleanly for installation.",
            explanation = "Signed release download",
            accentKind = SecurityAccentKind.SUCCESS
        )
        "UPDATE_DOWNLOAD_FAILED" -> SecurityEventUiMeta(
            shortChipLabel = "Update Failed",
            title = "Update Download Failed",
            badgeLabel = "WARNING",
            formattedDetail = "Unable to complete app update download ($detail).",
            explanation = "No package installed",
            accentKind = SecurityAccentKind.WARNING
        )
        else -> SecurityEventUiMeta(
            shortChipLabel = formatEventChipLabel(event.type),
            title = formatEventChipLabel(event.type),
            badgeLabel = "EVENT",
            formattedDetail = detail.ifBlank { "Recorded security event." },
            explanation = "Local audit record",
            accentKind = SecurityAccentKind.INFO
        )
    }
}

@Composable
private fun securityEventIcon(type: String): ImageVector = when (type) {
    "BIOMETRIC_AVAILABILITY_CHANGED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_finger_scan)
    "BIOMETRIC_ENROLLMENT_CHANGED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_finger_scan)
    "BIOMETRIC_AUTH_FAILED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2)
    "APP_LOCK_FAILED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock)
    "SETTINGS_IMPORT_APPLIED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh)
    "SETTINGS_IMPORT_REJECTED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2)
    "UPDATE_SOURCE_REJECTED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh)
    "UPDATE_DOWNLOADED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
    "UPDATE_DOWNLOAD_FAILED" -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh)
    else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
}
