package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.DownSitesCatalog
import com.aistudio.netgate.data.network.DownSitesProber
import com.aistudio.netgate.data.network.ServiceStatusKind
import com.aistudio.netgate.data.network.ServiceStatusResult
import com.aistudio.netgate.data.network.SpeedTestHistoryEntry
import com.aistudio.netgate.data.network.SpeedTestHistoryStore
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.WarningAmber
import io.eyram.iconsax.R as IconsaxR
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class SpeedTestTab(val label: String) {
    GAME_PINGS("Game Pings"),
    DOWN_SITES("Down Sites"),
    HISTORY("History")
}

private enum class HistoryNetworkFilter(val label: String) {
    ALL("All"),
    WIFI("Wi-Fi"),
    MOBILE("Mobile")
}

@Composable
fun SpeedTestSegmentedTabBar(
    selectedTab: SpeedTestTab,
    onSelectTab: (SpeedTestTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    FrostedSurface(
        shape = CircleShape,
        borderAccent = accent.copy(alpha = 0.38f),
        borderBrushOverride = toolsBorderGradient(accent = accent, isActive = false, hasError = false),
        modifier = modifier
            .fillMaxWidth()
            .testTag("speed_test_tab_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpeedTestTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val bgColor = if (isSelected) accent.copy(alpha = 0.22f) else Color.Transparent
                val borderColor = if (isSelected) accent.copy(alpha = 0.70f) else Color.Transparent
                val textColor = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = CircleShape,
                    color = bgColor,
                    border = if (isSelected) BorderStroke(1.dp, borderColor) else null,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onSelectTab(tab) }
                        .testTag("speed_test_tab_${tab.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DownSitesSectionCard(
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val isProbing by DownSitesProber.isProbingFlow.collectAsStateWithLifecycle()
    val results by DownSitesProber.resultsFlow.collectAsStateWithLifecycle()
    val lastCheckedAt by DownSitesProber.lastCheckedAtFlow.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (results.isEmpty() && !isProbing) {
            DownSitesProber.probeAll()
        }
    }

    val displayedResults = remember(results) {
        if (results.isNotEmpty()) {
            results
        } else {
            DownSitesCatalog.ALL_SERVICES.map { spec ->
                ServiceStatusResult(
                    spec = spec,
                    status = ServiceStatusKind.UP,
                    latencyMs = null,
                    detail = "${spec.category} • Pending check"
                )
            }
        }
    }

    val upCount = results.count { it.status == ServiceStatusKind.UP }
    val slowCount = results.count { it.status == ServiceStatusKind.SLOW }
    val downCount = results.count { it.status == ServiceStatusKind.DOWN }
    val blockedCount = results.count { it.status == ServiceStatusKind.BLOCKED }

    val themePrimary = MaterialTheme.colorScheme.primary
    val statusAccent = when {
        downCount > 0 -> BlockedRed
        slowCount > 0 -> WarningAmber
        else -> themePrimary
    }

    val summaryText = if (results.isEmpty()) {
        if (isProbing) "Checking…" else "${DownSitesCatalog.ALL_SERVICES.size} Sites"
    } else {
        buildString {
            append("$upCount Up • $slowCount Slow • $downCount Down")
            if (blockedCount > 0) append(" • $blockedCount Blocked")
        }
    }

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = statusAccent.copy(alpha = 0.48f),
        borderBrushOverride = toolsBorderGradient(accent = statusAccent, isActive = isProbing, hasError = downCount > 0),
        modifier = modifier
            .fillMaxWidth()
            .testTag("down_sites_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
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
                        iconSize = 19.dp,
                        primaryColor = statusAccent,
                        secondaryColor = statusAccent.copy(alpha = 0.5f),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "DOWN SITES",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val checkedLabel = lastCheckedAt?.let { "Checked ${timeFormatter.format(Date(it))}" }
                            ?: "Live reachability monitor"
                        Text(
                            text = checkedLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = {
                        scope.launch { DownSitesProber.probeAll() }
                    },
                    enabled = !isProbing,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .testTag("down_sites_check_button")
                ) {
                    if (isProbing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                            contentDescription = "Check sites now",
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isProbing) "Checking" else "Check Now",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Summary status pill
            ToolsMockupStatusChip(
                label = summaryText,
                accent = statusAccent,
                modifier = Modifier
                    .semantics(mergeDescendants = true) {}
                    .testTag("down_sites_summary_pill")
            )

            // 2-Column 2-Row uncropped bento grid
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                displayedResults.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { item ->
                            DownSiteBentoTile(
                                item = item,
                                hasMeasured = results.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Helpful DNS/Firewall legend
            Text(
                text = "Blocked = DNS sinkhole or NetGate Firewall • Down = timeout or upstream outage",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun DownSiteBentoTile(
    item: ServiceStatusResult,
    hasMeasured: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val statusColor = when {
        !hasMeasured -> MaterialTheme.colorScheme.onSurfaceVariant
        item.status == ServiceStatusKind.UP -> primaryColor
        item.status == ServiceStatusKind.SLOW -> WarningAmber
        item.status == ServiceStatusKind.DOWN -> BlockedRed
        else -> MaterialTheme.colorScheme.tertiary
    }
    val badgeLabel = when {
        !hasMeasured -> "…"
        item.status == ServiceStatusKind.UP -> item.latencyMs?.let { "${it}ms" } ?: "Up"
        item.status == ServiceStatusKind.SLOW -> item.latencyMs?.let { "${it}ms" } ?: "Slow"
        item.status == ServiceStatusKind.DOWN -> "Down"
        else -> "Blocked"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasMeasured && item.status == ServiceStatusKind.DOWN) {
                BlockedRed.copy(alpha = 0.50f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = modifier.testTag("down_site_card_${item.spec.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Service emblem + status/latency pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ServiceLogoBadge(serviceId = item.spec.id, size = 30.dp)
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = statusColor,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 2: Full uncropped name + detail subtitle
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.spec.name,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SpeedTestHistorySectionCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(context) {
        SpeedTestHistoryStore.init(context)
    }
    val allEntries by SpeedTestHistoryStore.historyFlow.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(HistoryNetworkFilter.ALL) }
    var selectedChartIndex by remember { mutableStateOf<Int?>(null) }

    val filteredEntries = remember(allEntries, filter) {
        when (filter) {
            HistoryNetworkFilter.ALL -> allEntries
            HistoryNetworkFilter.WIFI -> allEntries.filter {
                it.networkLabel.contains("Wi-Fi", ignoreCase = true)
            }
            HistoryNetworkFilter.MOBILE -> allEntries.filter {
                it.networkLabel.contains("Mobile", ignoreCase = true) ||
                    it.networkLabel.contains("Data", ignoreCase = true) ||
                    it.networkLabel.contains("Cellular", ignoreCase = true)
            }
        }
    }

    val summary = remember(filteredEntries) {
        SpeedTestHistoryStore.summarize(filteredEntries)
    }
    val chartEntries = remember(filteredEntries) {
        filteredEntries.take(12).reversed()
    }

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = primary.copy(alpha = 0.45f),
        borderBrushOverride = toolsBorderGradient(accent = primary, isActive = false, hasError = false),
        modifier = modifier
            .fillMaxWidth()
            .testTag("speed_test_history_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row + clear button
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
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
                        contentDescription = null,
                        iconSize = 19.dp,
                        primaryColor = primary,
                        secondaryColor = primary.copy(alpha = 0.5f),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SPEED HISTORY",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (allEntries.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            selectedChartIndex = null
                            SpeedTestHistoryStore.clear()
                        },
                        modifier = Modifier.testTag("speed_test_history_clear")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                            contentDescription = "Clear speed test history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Network filter pills + delta pill
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                HistoryNetworkFilter.entries.forEach { opt ->
                    val active = opt == filter
                    Surface(
                        shape = CircleShape,
                        color = if (active) primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        border = BorderStroke(
                            1.dp,
                            if (active) primary.copy(alpha = 0.70f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                selectedChartIndex = null
                                filter = opt
                            }
                            .testTag("history_filter_${opt.name.lowercase()}")
                    ) {
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                summary.deltaPercentVsPrevious?.let { delta ->
                    val sign = if (delta >= 0) "+" else ""
                    val deltaColor = if (delta >= 0) primary else WarningAmber
                    ToolsMockupStatusChip(
                        label = "$sign$delta% vs last run",
                        accent = deltaColor,
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("history_delta_pill")
                    )
                }
            }

            if (filteredEntries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No speed tests recorded yet",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Run a speed test to track download, upload, ping, and bufferbloat trends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Dual DL / UL trend chart with tap-to-inspect tooltip
                HistoryTrendChart(
                    entries = chartEntries,
                    selectedIndex = selectedChartIndex?.coerceIn(0, chartEntries.lastIndex),
                    onSelectIndex = { selectedChartIndex = it },
                    dlColor = primary,
                    ulColor = tertiary,
                    modifier = Modifier.fillMaxWidth()
                )

                // Summary Strip (Avg DL / Avg UL / Best Ping)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        HistoryStatCell(
                            label = "AVG DL",
                            value = "${formatMbps(summary.avgDownloadMbps)} Mbps",
                            accent = primary,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCell(
                            label = "AVG UL",
                            value = "${formatMbps(summary.avgUploadMbps)} Mbps",
                            accent = tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCell(
                            label = "BEST PING",
                            value = summary.bestPingMs?.let { "${it}ms" } ?: "—",
                            accent = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Recent Runs list
                Text(
                    text = "RECENT RUNS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    filteredEntries.take(10).forEach { entry ->
                        HistoryRunRow(
                            entry = entry,
                            formattedTime = dateFormatter.format(Date(entry.timestampMs)),
                            dlColor = primary,
                            ulColor = tertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTrendChart(
    entries: List<SpeedTestHistoryEntry>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    dlColor: Color,
    ulColor: Color,
    modifier: Modifier = Modifier
) {
    val maxSpeed = remember(entries) {
        (entries.maxOfOrNull { maxOf(it.downloadMbps, it.uploadMbps) } ?: 10.0).coerceAtLeast(10.0) * 1.15
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val selected = selectedIndex?.let { entries.getOrNull(it) }
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("DL", dlColor)
                    LegendDot("UL", ulColor)
                }
                val tooltipText = if (selected != null) {
                    "${fmt.format(Date(selected.timestampMs))} • ${formatMbps(selected.downloadMbps)}/${formatMbps(selected.uploadMbps)} Mbps"
                } else {
                    "Tap chart to inspect"
                }
                Text(
                    text = tooltipText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .pointerInput(entries) {
                        detectTapGestures { offset ->
                            if (entries.isEmpty()) return@detectTapGestures
                            val idx = if (entries.size == 1) {
                                0
                            } else {
                                ((offset.x / size.width.toFloat()) * (entries.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, entries.lastIndex)
                            }
                            onSelectIndex(idx)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 8.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

                // Horizontal guide lines
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val y = topPad + usableH * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun xFor(i: Int): Float = if (entries.size <= 1) w / 2f else w * (i.toFloat() / (entries.size - 1))
                fun yFor(mbps: Double): Float = topPad + usableH * (1f - (mbps / maxSpeed).toFloat().coerceIn(0f, 1f))

                if (entries.size >= 2) {
                    val dlPath = Path()
                    val dlFill = Path().apply { moveTo(xFor(0), h - bottomPad) }
                    val ulPath = Path()

                    entries.forEachIndexed { idx, e ->
                        val x = xFor(idx)
                        val yDl = yFor(e.downloadMbps)
                        val yUl = yFor(e.uploadMbps)
                        if (idx == 0) {
                            dlPath.moveTo(x, yDl)
                            dlFill.lineTo(x, yDl)
                            ulPath.moveTo(x, yUl)
                        } else {
                            val prevX = xFor(idx - 1)
                            val midX = (prevX + x) / 2f
                            dlPath.cubicTo(midX, yFor(entries[idx - 1].downloadMbps), midX, yDl, x, yDl)
                            dlFill.cubicTo(midX, yFor(entries[idx - 1].downloadMbps), midX, yDl, x, yDl)
                            ulPath.cubicTo(midX, yFor(entries[idx - 1].uploadMbps), midX, yUl, x, yUl)
                        }
                    }
                    dlFill.lineTo(xFor(entries.lastIndex), h - bottomPad)
                    dlFill.close()

                    drawPath(
                        path = dlFill,
                        brush = Brush.verticalGradient(listOf(dlColor.copy(alpha = 0.25f), Color.Transparent))
                    )
                    drawPath(
                        path = dlPath,
                        color = dlColor,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = ulPath,
                        color = ulColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Points + highlight
                entries.forEachIndexed { idx, e ->
                    val x = xFor(idx)
                    val isSel = idx == selectedIndex
                    drawCircle(
                        color = dlColor,
                        radius = if (isSel) 5.dp.toPx() else 2.8.dp.toPx(),
                        center = Offset(x, yFor(e.downloadMbps))
                    )
                    drawCircle(
                        color = ulColor,
                        radius = if (isSel) 4.2.dp.toPx() else 2.4.dp.toPx(),
                        center = Offset(x, yFor(e.uploadMbps))
                    )
                    if (isSel) {
                        drawLine(
                            color = dlColor.copy(alpha = 0.4f),
                            start = Offset(x, topPad),
                            end = Offset(x, h - bottomPad),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HistoryStatCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HistoryRunRow(
    entry: SpeedTestHistoryEntry,
    formattedTime: String,
    dlColor: Color,
    ulColor: Color
) {
    val gradeAccent = when (entry.bufferbloatGrade) {
        "A+", "A" -> MaterialTheme.colorScheme.primary
        "B", "C" -> WarningAmber
        "D", "F" -> BlockedRed
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_run_row_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                val meta = buildString {
                    append(entry.networkLabel.ifBlank { "Network" })
                    if (entry.countryLabel.isNotBlank()) {
                        append(" • ")
                        append(entry.countryLabel)
                    }
                    entry.pingMs?.let { append(" • ${it}ms") }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatMbps(entry.downloadMbps)} ↓",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                        color = dlColor
                    )
                    Text(
                        text = "${formatMbps(entry.uploadMbps)} ↑",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                        color = ulColor
                    )
                }

                entry.bufferbloatGrade?.let { grade ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = gradeAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, gradeAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = grade,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                            color = gradeAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}
