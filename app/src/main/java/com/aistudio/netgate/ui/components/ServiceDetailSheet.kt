package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.service.NetGateTraffic
import com.aistudio.netgate.service.NetGateTrafficReader
import com.aistudio.netgate.service.ServiceEventLog
import com.aistudio.netgate.system.NetGateResourceSnapshot
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Live Monitor detail for one service: current state, its own counters, NetGate-scoped traffic and
 * wake locks, and the recent structured lifecycle events. Values come from state NetGate already
 * holds; nothing new is polled while the sheet is open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ServiceDetailSheet(
    service: LiveServiceId,
    uiState: FirewallUiState,
    advanced: AdvancedPreferencesState,
    resources: NetGateResourceSnapshot,
    onDismiss: () -> Unit
) {
    val events by ServiceEventLog.events.collectAsStateWithLifecycle()
    val counters by ServiceEventLog.counters.collectAsStateWithLifecycle()
    val traffic by produceState<NetGateTraffic>(initialValue = NetGateTraffic.Unavailable) {
        value = withContext(Dispatchers.IO) { NetGateTrafficReader.readCurrent() }
    }
    val wakeLocks = remember(service) { BackgroundPowerHelper.heldWakeLocks() }
    val model = remember(
        service,
        uiState.vpnRuntimeState,
        uiState.vpnGuardState.runtimeState,
        uiState.hotspotProxyState,
        uiState.liveTelemetry,
        uiState.preferences,
        advanced,
        traffic,
        events,
        wakeLocks,
        counters,
        resources
    ) {
        buildServiceDetail(
            service = service,
            uiState = uiState,
            advanced = advanced,
            traffic = traffic,
            wakeLocks = wakeLocks,
            events = events,
            counters = counters,
            resources = resources
        )
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val sheetAccent = if (model.running) EmeraldPrimary else WarningAmber

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer(accentColor = sheetAccent) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp)
                    .testTag("service_detail_sheet")
            ) {
                FrostedSheetDragHandle(sheetState = sheetState)
                ServiceDetailContent(model)
            }
        }
    }
}

@Composable
internal fun ServiceDetailContent(model: ServiceDetailModel) {
    val accent = if (model.running) EmeraldPrimary else WarningAmber
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassIconOrb(
            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cpu),
            contentDescription = null,
            accent = accent,
            size = 44.dp,
            iconSize = 21.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = model.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "What NetGate is doing right now — measured state, not preferences.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        SysPerfStatusPill(
            label = model.status,
            accent = accent
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.30f),
        pressFeedback = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            model.rows.forEachIndexed { index, row ->
                SysPerfInfoRow(
                    label = row.label,
                    value = row.value,
                    showDivider = index < model.rows.lastIndex
                )
            }
        }
    }

    model.resources?.let { resources ->
        Spacer(modifier = Modifier.height(12.dp))
        FrostedSurface(
            shape = RoundedCornerShape(20.dp),
            borderAccent = WifiAccent.copy(alpha = 0.28f),
            pressFeedback = false,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "NetGate resources",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassBentoTile(
                        label = "Memory (PSS)",
                        value = formatBytes(resources.processMemoryBytes),
                        accent = WifiAccent,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassBentoTile(
                        label = "CPU estimate",
                        value = resources.cpuEstimatePercent?.let { "~${it.toInt()}%" } ?: "N/A",
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassBentoTile(
                        label = "Threads",
                        value = resources.threadCount.toString(),
                        accent = DataAccent,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassBentoTile(
                        label = "Descriptors",
                        value = resources.openFileDescriptorCount.toString(),
                        accent = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "The CPU figure is a delta of process CPU time over " +
                        "${resources.cpuWindowMs / 1000.0}s, not a platform CPU measurement; multi-core use can exceed 100%.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = DataAccent.copy(alpha = 0.25f),
        pressFeedback = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "NetGate network traffic",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            when (val traffic = model.traffic) {
                is NetGateTraffic.Available -> {
                    SysPerfInfoRow(
                        label = "This app, since boot",
                        value = "RX ${formatBytes(traffic.rxBytes)} • TX ${formatBytes(traffic.txBytes)}",
                        showDivider = false
                    )
                    Text(
                        text = "Measured from Android's per-UID byte counters.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                NetGateTraffic.Unavailable -> {
                    SysPerfInfoRow(
                        label = "This app, since boot",
                        value = "Not available",
                        showDivider = false
                    )
                    Text(
                        text = "Android did not report per-UID traffic counters on this device, so no NetGate " +
                            "figure is shown instead of a fabricated one.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        pressFeedback = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Wake locks held",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (model.wakeLocks.isEmpty()) {
                Text(
                    text = "None. Only NetGate's own locks can be observed; Android does not expose other apps' locks.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                model.wakeLocks.forEach { lock ->
                    SysPerfInfoRow(
                        label = lock.tag,
                        value = "held ${((lock.timeoutMs / 1000L).coerceAtLeast(1L))}s max",
                        showDivider = true
                    )
                }
                Text(
                    text = "Only NetGate's own wake locks are visible to the app.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        pressFeedback = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Recent events",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (model.events.isEmpty()) {
                Text(
                    text = "No lifecycle events recorded this session.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                model.events.forEach { event ->
                    val time = remember(event.timestampMs) {
                        runCatching {
                            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(event.timestampMs))
                        }.getOrDefault("--:--:--")
                    }
                    Text(
                        text = "$time • ${event.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Bounded to the last ${ServiceEventLog.MAX_EVENTS} lifecycle events; never persisted.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    model.notes.forEach { note ->
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = note,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
