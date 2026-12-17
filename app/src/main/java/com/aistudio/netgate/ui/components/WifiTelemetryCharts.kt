package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.SignalWifiBad
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.SavedWifiNetworkInfo
import com.aistudio.netgate.data.model.WifiDiagnosticsUiState
import com.aistudio.netgate.data.model.WifiSignalQuality
import com.aistudio.netgate.data.model.isGoodWifiSignal
import com.aistudio.netgate.data.model.rssiToSignalPercent
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldBright
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConnectedWifiHeroCard(
    state: WifiDiagnosticsUiState,
    onGrantLocation: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val connected = state.connectedWifi
    val quality = connected?.quality ?: WifiSignalQuality.UNAVAILABLE
    val accent = wifiQualityAccentColor(quality)

    val rssiHistory = remember(connected?.ssid) { mutableStateListOf<Int>() }
    LaunchedEffect(connected?.ssid, connected?.rssiDbm, state.lastUpdatedAtMs) {
        val sample = connected?.rssiDbm ?: return@LaunchedEffect
        rssiHistory.add(sample)
        while (rssiHistory.size > 16) {
            rssiHistory.removeAt(0)
        }
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = if (connected != null) accent else MaterialTheme.colorScheme.outline,
        glowAccent = if (connected != null) accent else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connected_wifi_hero_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    connected != null && quality.isGoodOrBetter -> Icons.Rounded.SignalWifi4Bar
                                    connected != null -> Icons.Rounded.Wifi
                                    state.isWifiEnabled -> Icons.Rounded.WifiFind
                                    else -> Icons.Rounded.WifiOff
                                },
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val heroName = connected?.ssid
                            ?.removePrefix("Connected Wi-Fi ")
                            ?.removeSurrounding("(", ")")
                            ?.takeIf { it.isNotBlank() }
                        Text(
                            text = heroName ?: if (state.isWifiEnabled) {
                                "Wi-Fi On • Not Connected"
                            } else {
                                "Wi-Fi Radio Off"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (connected != null) {
                                            "Connected • ${quality.label}"
                                        } else if (state.isWifiEnabled) {
                                            "Scanning"
                                        } else {
                                            "Disabled"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                }
                            }
                            if (connected != null) {
                                val secLabel = connected.securityLabel.ifBlank { "Security Unknown" }
                                val secColor = wifiSecurityAccentColor(
                                    securityLabel = connected.securityLabel,
                                    fallback = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = secColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                                    border = BorderStroke(1.dp, secColor.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("connected_wifi_security_tag")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = wifiSecurityIcon(connected.securityLabel),
                                            contentDescription = null,
                                            tint = secColor,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = secLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = secColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = connected.standardLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (state.isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(20.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            if (connected != null) {
                Spacer(modifier = Modifier.height(14.dp))
                val rssi = connected.rssiDbm
                val percent = rssiToSignalPercent(rssi)
                val goodSignal = isGoodWifiSignal(rssi)

                // Bento Split: Live RSSI Waveform on left + Band/Ch & Link Speed tiles on right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1.22f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Live RSSI",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = rssi?.let { "$it dBm ($percent%)" } ?: "Unavailable",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            WifiRssiWaveformCanvas(
                                samples = if (rssiHistory.isNotEmpty()) rssiHistory.toList() else listOfNotNull(rssi),
                                accent = accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .testTag("wifi_live_rssi_waveform")
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Good: -67 dBm or stronger",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = if (goodSignal) "Good ✓" else quality.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BentoTelemetryTile(
                            label = "Frequency & Band",
                            value = buildWifiFrequencyBandLabel(connected),
                            icon = Icons.Rounded.NetworkCheck,
                            accent = DataAccent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                        BentoTelemetryTile(
                            label = "Link Speed",
                            value = buildWifiLinkSpeedLabel(connected),
                            icon = Icons.Rounded.Speed,
                            accent = EmeraldPrimary,
                            speedTxMbps = connected.linkSpeedMbps,
                            speedRxMbps = connected.rxLinkSpeedMbps,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Preserve full extra telemetry cleanly below the Bento section
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WifiHeroDetailChip(
                        icon = Icons.Rounded.Router,
                        label = "Standard",
                        value = connected.standardLabel,
                        accent = WifiAccent
                    )
                    WifiHeroDetailChip(
                        icon = Icons.Rounded.SignalWifi4Bar,
                        label = "Signal",
                        value = rssi?.let { "$it dBm (${quality.label})" } ?: "Unavailable",
                        accent = accent
                    )
                    val heroSecColor = wifiSecurityAccentColor(
                        securityLabel = connected.securityLabel,
                        fallback = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WifiHeroDetailChip(
                        icon = wifiSecurityIcon(connected.securityLabel),
                        label = "Security",
                        value = connected.securityLabel.ifBlank { "Unknown" },
                        accent = heroSecColor
                    )
                    if (connected.bssid.isNotBlank()) {
                        WifiHeroDetailChip(
                            icon = Icons.Rounded.Wifi,
                            label = "BSSID",
                            value = connected.bssid,
                            accent = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (quality.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = quality.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!state.hasLocationPermission && connected.ssid.contains("Hidden", ignoreCase = true)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onGrantLocation,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Reveal Wi-Fi Name (SSID) & Scan Nearby")
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Connect to Wi-Fi to inspect standard, band, RSSI waveform, and link speed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BentoTelemetryTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    speedTxMbps: Int? = null,
    speedRxMbps: Int? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
        },
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (speedTxMbps != null || speedRxMbps != null) {
                val maxSpeed = max(speedTxMbps ?: 0, speedRxMbps ?: 0).coerceAtLeast(100)
                val txFraction = ((speedTxMbps ?: 0).toFloat() / maxSpeed.toFloat()).coerceIn(0.08f, 1f)
                val rxFraction = ((speedRxMbps ?: speedTxMbps ?: 0).toFloat() / maxSpeed.toFloat()).coerceIn(0.08f, 1f)
                Spacer(modifier = Modifier.height(5.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(txFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(WifiAccent)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(rxFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(EmeraldBright)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiHeroDetailChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.58f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append("$label: ")
                    }
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        append(value)
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WifiRssiWaveformCanvas(
    samples: List<Int>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val gridColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val goodThresholdRatio = rssiToSignalPercent(-67) / 100f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val padTop = 4.dp.toPx()
        val padBottom = 4.dp.toPx()
        val usableH = (h - padTop - padBottom).coerceAtLeast(10f)

        // Subtle mid grid line
        drawLine(
            color = gridColor,
            start = Offset(0f, padTop + usableH * 0.5f),
            end = Offset(w, padTop + usableH * 0.5f),
            strokeWidth = 1.dp.toPx()
        )

        // Dashed -67 dBm Good Threshold line
        val goodY = padTop + usableH * (1f - goodThresholdRatio)
        drawLine(
            color = EmeraldPrimary.copy(alpha = 0.72f),
            start = Offset(0f, goodY),
            end = Offset(w, goodY),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        )

        val effective = when {
            samples.isEmpty() -> emptyList()
            samples.size == 1 -> listOf(samples[0], samples[0])
            else -> samples
        }
        if (effective.size < 2) return@Canvas

        val stepX = w / (effective.size - 1).toFloat()
        val points = effective.mapIndexed { idx, rssi ->
            val pct = (rssiToSignalPercent(rssi) / 100f).coerceIn(0.05f, 0.98f)
            Offset(
                x = idx * stepX,
                y = padTop + usableH * (1f - pct)
            )
        }

        val linePath = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val cur = points[i]
                val midX = (prev.x + cur.x) * 0.5f
                cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.36f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accent,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val lastPt = points.last()
        drawCircle(
            color = accent.copy(alpha = 0.30f),
            radius = 6.dp.toPx(),
            center = lastPt
        )
        drawCircle(
            color = accent,
            radius = 3.dp.toPx(),
            center = lastPt
        )
    }
}

@Composable
internal fun WifiSignalComparisonBarCard(
    state: WifiDiagnosticsUiState,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val rankedNetworks = remember(state.connectedWifi, state.savedNetworks, state.nearbyNetworks) {
        val merged = LinkedHashMap<String, SavedWifiNetworkInfo>()
        fun offer(item: SavedWifiNetworkInfo) {
            val key = item.ssid.trim().lowercase()
            if (key.isEmpty()) return
            val existing = merged[key]
            if (existing == null || item.isCurrentlyConnected ||
                ((item.rssiDbm ?: Int.MIN_VALUE) > (existing.rssiDbm ?: Int.MIN_VALUE) && !existing.isCurrentlyConnected)
            ) {
                merged[key] = item
            }
        }
        state.connectedWifi?.let(::offer)
        state.savedNetworks.forEach(::offer)
        state.nearbyNetworks.forEach(::offer)

        merged.values
            .filter { it.rssiDbm != null }
            .sortedWith(
                compareByDescending<SavedWifiNetworkInfo> { it.isCurrentlyConnected }
                    .thenByDescending { it.rssiDbm ?: Int.MIN_VALUE }
            )
            .take(7)
    }

    var selectedSsid by remember(rankedNetworks) {
        mutableStateOf(rankedNetworks.firstOrNull()?.ssid)
    }
    val selectedNetwork = rankedNetworks.firstOrNull { it.ssid == selectedSsid } ?: rankedNetworks.firstOrNull()
    val goodThresholdRatio = rssiToSignalPercent(-67) / 100f

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = WifiAccent.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wifi_signal_comparison_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wi-Fi Signal Comparison Bar Chart",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (rankedNetworks.isNotEmpty()) {
                            "Sorted strongest to weakest (${rankedNetworks.size} active signals)"
                        } else {
                            "Signal strength comparison across saved & nearby networks"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldPrimary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "-67 dBm Good",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (rankedNetworks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No live Wi-Fi signal measurements yet",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Enable Wi-Fi and grant Location permission to compare network dBm bars.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    rankedNetworks.forEach { net ->
                        val rssi = net.rssiDbm ?: -100
                        val targetFraction = (rssiToSignalPercent(rssi) / 100f).coerceIn(0.06f, 1f)
                        val animFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.8f),
                            label = "wifiBar_${net.ssid}"
                        )
                        val barAccent = wifiQualityAccentColor(net.quality)
                        val isSelected = selectedNetwork?.ssid == net.ssid

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) barAccent.copy(alpha = if (isDark) 0.14f else 0.09f)
                                    else Color.Transparent
                                )
                                .clickable { selectedSsid = net.ssid }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bandTag = net.bandLabel?.takeIf { it.isNotBlank() }
                            Text(
                                text = buildAnnotatedString {
                                    append(net.ssid)
                                    val suffix = when {
                                        net.isCurrentlyConnected -> " • Active"
                                        bandTag != null -> " ($bandTag)"
                                        else -> " (${net.quality.label})"
                                    }
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    ) {
                                        append(suffix)
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (net.isCurrentlyConnected || isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (net.isCurrentlyConnected) barAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(106.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                            ) {
                                val trackCorner = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(
                                    color = (if (isDark) Color.White else Color.Black).copy(alpha = 0.09f),
                                    size = size,
                                    cornerRadius = trackCorner
                                )
                                val barWidth = (size.width * animFraction).coerceAtLeast(8.dp.toPx())
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            WifiAccent.copy(alpha = 0.90f),
                                            barAccent
                                        )
                                    ),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = trackCorner
                                )
                                val thresholdX = size.width * goodThresholdRatio
                                drawLine(
                                    color = EmeraldPrimary.copy(alpha = 0.85f),
                                    start = Offset(thresholdX, -2.dp.toPx()),
                                    end = Offset(thresholdX, size.height + 2.dp.toPx()),
                                    strokeWidth = 1.4.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$rssi dBm",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = barAccent,
                                modifier = Modifier.width(56.dp)
                            )
                        }
                    }
                }

                selectedNetwork?.let { focusNet ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, wifiQualityAccentColor(focusNet.quality).copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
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
                                    text = "${focusNet.ssid} • ${focusNet.quality.label} (${rssiToSignalPercent(focusNet.rssiDbm)}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        focusNet.standardLabel.takeIf { it.isNotBlank() },
                                        buildWifiFrequencyBandLabel(focusNet).takeIf { it != "Unavailable" },
                                        focusNet.securityLabel.ifBlank { "Security Unknown" }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (focusNet.isCurrentlyConnected) {
                                Text(
                                    text = "Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WifiQualityAndChannelDensityCard(
    state: WifiDiagnosticsUiState,
    activeQuality: WifiSignalQuality?,
    activeRssiDbm: Int?
) {
    val guideAccent = activeQuality
        ?.takeIf { it != WifiSignalQuality.UNAVAILABLE }
        ?.let { wifiQualityAccentColor(it) }
        ?: EmeraldPrimary

    var showAllTiers by remember { mutableStateOf(false) }

    val bandStats = remember(state.connectedWifi, state.savedNetworks, state.nearbyNetworks) {
        val unique = LinkedHashMap<String, SavedWifiNetworkInfo>()
        fun add(net: SavedWifiNetworkInfo) {
            val k = "${net.ssid.lowercase()}_${net.bssid}"
            if (!unique.containsKey(k)) unique[k] = net
        }
        state.connectedWifi?.let(::add)
        state.savedNetworks.forEach(::add)
        state.nearbyNetworks.forEach(::add)

        fun bandFor(net: SavedWifiNetworkInfo): String? {
            val explicit = net.bandLabel.orEmpty()
            return when {
                explicit.contains("6") || (net.frequencyMhz ?: 0) >= 5925 -> "6 GHz"
                explicit.contains("5") || (net.frequencyMhz ?: 0) in 4900..5924 -> "5 GHz"
                explicit.contains("2.4") || (net.frequencyMhz ?: 0) in 2400..2500 -> "2.4 GHz"
                else -> null
            }
        }

        val all = unique.values.toList()
        listOf("2.4 GHz", "5 GHz", "6 GHz").map { band ->
            val nets = all.filter { bandFor(it) == band }
            val channels = nets.mapNotNull { it.channel }.distinct().sorted()
            Triple(band, nets.size, channels)
        }
    }

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = guideAccent.copy(alpha = 0.50f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wifi_quality_guide_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        color = guideAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, guideAccent.copy(alpha = 0.40f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SignalWifi4Bar,
                                contentDescription = null,
                                tint = guideAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Quality Guide & Channel Density",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = guideAccent
                        )
                        Text(
                            text = "Good signal threshold: ≥ -67 dBm",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showAllTiers = !showAllTiers }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (showAllTiers) "Compact" else "Details",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = if (showAllTiers) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showAllTiers) "Collapse tier details" else "Expand tier details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Compact Option 2 split: 4-Segment Tier Pill Bar (left) + Band Channel Density Meters (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val tiers = listOf(
                        WifiSignalQuality.WEAK,
                        WifiSignalQuality.FAIR,
                        WifiSignalQuality.GOOD,
                        WifiSignalQuality.EXCELLENT
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tiers.forEach { tier ->
                            val tColor = wifiQualityAccentColor(tier)
                            val isCurrent = activeQuality == tier
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (isCurrent) 10.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(tColor.copy(alpha = if (isCurrent) 1f else 0.45f))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        tiers.forEach { tier ->
                            val tColor = wifiQualityAccentColor(tier)
                            val isCurrent = activeQuality == tier
                            Text(
                                text = tier.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) tColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Channel Density segmented blocks for 2.4 / 5 / 6 GHz
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val maxBandCount = bandStats.maxOfOrNull { it.second }?.coerceAtLeast(4) ?: 4
                    bandStats.forEach { (band, count, channels) ->
                        val bandColor = when (band) {
                            "6 GHz" -> EmeraldPrimary
                            "5 GHz" -> WifiAccent
                            else -> WarningAmber
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                val filledBlocks = ((count.toFloat() / maxBandCount.toFloat()) * 4f)
                                    .let { if (count > 0) it.coerceAtLeast(1f) else 0f }
                                    .toInt()
                                    .coerceIn(0, 4)
                                repeat(4) { blockIdx ->
                                    Box(
                                        modifier = Modifier
                                            .size(width = 9.dp, height = 10.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (blockIdx < filledBlocks) bandColor
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = band,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (channels.isNotEmpty()) {
                                    "${count} AP • Ch ${channels.take(2).joinToString(",")}"
                                } else {
                                    "$count APs"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Signal closer to 0 dBm is stronger. For fast, stable video calls & low-ping browsing, stay at -67 dBm (Good) or better.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = showAllTiers) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    val detailedTiers = listOf(
                        WifiSignalQuality.EXCELLENT,
                        WifiSignalQuality.GOOD,
                        WifiSignalQuality.FAIR,
                        WifiSignalQuality.WEAK
                    )
                    detailedTiers.forEachIndexed { index, tier ->
                        val tierColor = wifiQualityAccentColor(tier)
                        val isCurrent = activeQuality == tier
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) tierColor.copy(alpha = 0.14f) else Color.Transparent,
                            border = if (isCurrent) BorderStroke(1.dp, tierColor.copy(alpha = 0.45f)) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(tierColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${tier.label} (${tier.rangeLabel})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isCurrent || tier == WifiSignalQuality.GOOD) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isCurrent) tierColor else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (tier == WifiSignalQuality.GOOD) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "• Good Threshold",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = tier.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isCurrent && activeRssiDbm != null) {
                                    Text(
                                        text = "$activeRssiDbm dBm",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tierColor
                                    )
                                }
                            }
                        }
                        if (index < detailedTiers.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WifiSignalBarsIndicator(
    rssiDbm: Int?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val percent = rssiToSignalPercent(rssiDbm)
    val litBars = when {
        rssiDbm == null -> 0
        percent >= 80 -> 5
        percent >= 60 -> 4
        percent >= 42 -> 3
        percent >= 22 -> 2
        else -> 1
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (bar in 1..5) {
            val barHeight = (5 + bar * 3).dp
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(
                        if (bar <= litBars) accent
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
            )
        }
    }
}

internal fun buildWifiFrequencyBandLabel(network: SavedWifiNetworkInfo): String {
    val band = network.bandLabel
    val freq = network.frequencyMhz?.let { "$it MHz" }
    val ch = network.channel?.let { "Ch $it" }
    return listOfNotNull(band, freq, ch).joinToString(" • ").ifBlank { "Unavailable" }
}

internal fun buildWifiLinkSpeedLabel(network: SavedWifiNetworkInfo): String {
    val tx = network.linkSpeedMbps
    val rx = network.rxLinkSpeedMbps
    return when {
        tx != null && rx != null -> "Tx $tx / Rx $rx Mbps"
        tx != null -> "$tx Mbps"
        rx != null -> "Rx $rx Mbps"
        else -> "N/A"
    }
}

internal fun wifiQualityAccentColor(quality: WifiSignalQuality): Color = when (quality) {
    WifiSignalQuality.EXCELLENT -> EmeraldPrimary
    WifiSignalQuality.GOOD -> WifiAccent
    WifiSignalQuality.FAIR -> WarningAmber
    WifiSignalQuality.WEAK -> BlockedRed
    WifiSignalQuality.UNAVAILABLE -> DataAccent
}

internal fun wifiSecurityAccentColor(securityLabel: String, fallback: Color): Color {
    val upper = securityLabel.trim().uppercase()
    return when {
        upper.isEmpty() -> fallback
        upper.contains("WEP") || upper == "WPA" -> BlockedRed
        upper.contains("OWE") -> DataAccent
        upper.contains("OPEN") -> WarningAmber
        upper.contains("WPA3") || upper.contains("SAE") -> EmeraldPrimary
        upper.contains("WPA2") || upper.contains("PSK") || upper.contains("EAP") || upper.contains("WAPI") -> DataAccent
        else -> fallback
    }
}

internal fun wifiSecurityIcon(securityLabel: String) = when {
    securityLabel.trim().equals("Open", ignoreCase = true) -> Icons.Rounded.LockOpen
    securityLabel.isBlank() -> Icons.Rounded.Shield
    else -> Icons.Rounded.Lock
}
