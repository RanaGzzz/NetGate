package com.aistudio.netgate.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.SignalWifiBad
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.aistudio.netgate.ui.theme.NetGateSwitch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.SavedWifiNetworkInfo
import com.aistudio.netgate.data.model.WifiDiagnosticsUiState
import com.aistudio.netgate.data.model.WifiProfile
import com.aistudio.netgate.data.model.WifiProfilePolicy
import com.aistudio.netgate.data.model.WifiSavedAccessStatus
import com.aistudio.netgate.data.model.WifiSignalQuality
import com.aistudio.netgate.data.model.isGoodWifiSignal
import com.aistudio.netgate.data.model.rssiToSignalPercent
import com.aistudio.netgate.data.network.WifiConnector
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WifiAccent

@Composable
fun WifiAnalysisContent(
    state: WifiDiagnosticsUiState,
    onRefreshWifi: () -> Unit,
    onClearObservedHistory: () -> Unit,
    wifiProfiles: List<WifiProfile> = emptyList(),
    onSetWifiProfile: (ssid: String, blockWifi: Boolean) -> Unit = { _, _ -> },
    bottomPadding: Dp = rememberBottomNavClearancePadding(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshWifi()
    }

    var pendingConnectNetwork by remember { mutableStateOf<SavedWifiNetworkInfo?>(null) }
    var connectingSsid by remember { mutableStateOf<String?>(null) }

    fun connectToNetwork(network: SavedWifiNetworkInfo, passphrase: String?) {
        connectingSsid = network.ssid
        WifiConnector.connect(
            context = context,
            ssid = network.ssid,
            securityLabel = network.securityLabel,
            passphrase = passphrase
        ) { success, message ->
            connectingSsid = null
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            if (success) onRefreshWifi()
        }
    }

    fun requestConnect(network: SavedWifiNetworkInfo) {
        if (!WifiConnector.canJoinFromApp(network.securityLabel)) {
            Toast.makeText(context, WifiConnector.WEP_UNSUPPORTED_MESSAGE, Toast.LENGTH_SHORT).show()
            return
        }
        if (WifiConnector.requiresPassphrase(network.securityLabel)) {
            pendingConnectNetwork = network
        } else {
            connectToNetwork(network, null)
        }
    }

    pendingConnectNetwork?.let { network ->
        WifiPasswordDialog(
            ssid = network.ssid,
            onDismiss = { pendingConnectNetwork = null },
            onConnect = { passphrase ->
                pendingConnectNetwork = null
                connectToNetwork(network, passphrase)
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 820.dp)
            .testTag("wifi_analysis_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "wifi_connected_hero") {
            ConnectedWifiHeroCard(
                state = state,
                onGrantLocation = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            )
        }

        item(key = "wifi_signal_comparison") {
            WifiSignalComparisonBarCard(state = state)
        }

        item(key = "wifi_signal_quality_guide") {
            WifiQualityAndChannelDensityCard(
                state = state,
                activeQuality = state.connectedWifi?.quality,
                activeRssiDbm = state.connectedWifi?.rssiDbm
            )
        }

        item(key = "wifi_saved_header") {
            SavedWifiAccessCard(
                state = state,
                onGrantLocation = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                },
                onOpenSystemWifiSettings = { openSystemWifiSettings(context) },
                onClearObserved = onClearObservedHistory
            )
        }

        if (state.savedNetworks.isNotEmpty()) {
            items(
                items = state.savedNetworks,
                key = { "saved_${it.ssid.lowercase()}" }
            ) { network ->
                WifiNetworkTelemetryCard(
                    network = network,
                    isConnecting = connectingSsid == network.ssid,
                    profile = WifiProfilePolicy.resolve(wifiProfiles, network.ssid),
                    onToggleProfile = { block -> onSetWifiProfile(network.ssid, block) },
                    onConnect = { requestConnect(network) },
                    modifier = Modifier.testTag("saved_wifi_card_${network.ssid.lowercase().replace(" ", "_")}")
                )
            }
        }

        if (state.nearbyNetworks.isNotEmpty()) {
            item(key = "wifi_nearby_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val scanAccent = state.nearbyNetworks.firstOrNull()?.quality
                            ?.takeIf { it != WifiSignalQuality.UNAVAILABLE }
                            ?.let { wifiQualityAccentColor(it) }
                            ?: WifiAccent
                        Surface(
                            shape = CircleShape,
                            color = scanAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, scanAccent.copy(alpha = 0.40f)),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Radar,
                                    contentDescription = null,
                                    tint = scanAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Nearby Wi-Fi Networks (${state.nearbyNetworks.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Live Scan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(
                items = state.nearbyNetworks.take(20),
                key = { "nearby_${it.ssid.lowercase()}_${it.bssid}" }
            ) { network ->
                WifiNetworkTelemetryCard(
                    network = network,
                    isConnecting = connectingSsid == network.ssid,
                    onConnect = { requestConnect(network) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedWifiAccessCard(
    state: WifiDiagnosticsUiState,
    onGrantLocation: () -> Unit,
    onOpenSystemWifiSettings: () -> Unit,
    onClearObserved: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_wifi_header_card")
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
                        color = WifiAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.38f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.savedNetworks.isEmpty()) Icons.Rounded.SignalWifiBad else Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = WifiAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saved Wi-Fi on Device (${state.savedNetworks.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (state.accessStatus) {
                                WifiSavedAccessStatus.FULL_OS_LIST -> "System configured & live signal profiles"
                                WifiSavedAccessStatus.SCOPED_ANDROID_10_PLUS -> "Connected, device-saved & NetGate observed profiles"
                                WifiSavedAccessStatus.PERMISSION_NEEDED -> "Location permission needed to reveal SSIDs & scans"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (state.savedNetworks.any { !it.isCurrentlyConnected }) {
                    IconButton(onClick = onClearObserved) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear observed Wi-Fi history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.statusNote.isNotBlank() || state.savedNetworks.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.45f else 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.savedNetworks.isEmpty()) {
                            Text(
                                text = "No saved profiles captured yet",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val noteText = state.statusNote.ifBlank {
                            if (!state.hasLocationPermission) {
                                "Grant Wi-Fi Location access so NetGate can inspect your connected network's SSID, band, standard, and record real device Wi-Fi profiles."
                            } else {
                                "Connect to a Wi-Fi network to capture its Standard, Frequency Band, Signal Strength, Link Speed, and Quality rating."
                            }
                        }
                        Text(
                            text = noteText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.hasLocationPermission) {
                    Button(
                        onClick = onGrantLocation,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("wifi_grant_location_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiFind,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Grant Wi-Fi Location")
                    }
                }
                OutlinedButton(
                    onClick = onOpenSystemWifiSettings,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("wifi_open_system_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Android Saved Wi-Fi")
                }
            }
        }
    }
}

@Composable
private fun WifiNetworkTelemetryCard(
    network: SavedWifiNetworkInfo,
    isConnecting: Boolean = false,
    profile: WifiProfile? = null,
    onToggleProfile: (Boolean) -> Unit = {},
    onConnect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = wifiQualityAccentColor(network.quality)
    val rssi = network.rssiDbm
    val goodSignal = isGoodWifiSignal(rssi)
    val ssidKey = network.ssid.lowercase().replace(" ", "_")
    val percent = rssiToSignalPercent(rssi)

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = if (rssi != null) {
            accent.copy(alpha = if (network.isCurrentlyConnected) 0.90f else 0.50f)
        } else {
            null
        },
        glowAccent = if (network.isCurrentlyConnected) accent else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val badgeTint = if (rssi != null) accent else MaterialTheme.colorScheme.onSurfaceVariant
                    Surface(
                        shape = CircleShape,
                        color = badgeTint.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.40f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (network.quality) {
                                    WifiSignalQuality.EXCELLENT -> Icons.Rounded.SignalWifi4Bar
                                    WifiSignalQuality.GOOD, WifiSignalQuality.FAIR -> Icons.Rounded.Wifi
                                    WifiSignalQuality.WEAK -> Icons.Rounded.SignalWifiBad
                                    WifiSignalQuality.UNAVAILABLE -> Icons.Rounded.WifiOff
                                },
                                contentDescription = null,
                                tint = badgeTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = network.ssid,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildList {
                                if (network.sourceLabel.isNotBlank()) add(network.sourceLabel)
                                if (network.bssid.isNotBlank()) add(network.bssid)
                            }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WifiSignalBarsIndicator(
                        rssiDbm = rssi,
                        accent = if (rssi != null) accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            if (goodSignal) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (rssi != null) {
                                    "${network.quality.label} • $rssi dBm"
                                } else {
                                    "Saved"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Option 2 compact 3-column Bento Telemetry Strip keeping all extra details
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NetworkTelemetryMiniTile(
                    icon = Icons.Rounded.Router,
                    label = "Standard & Band",
                    primary = network.standardLabel,
                    secondary = buildWifiFrequencyBandLabel(network),
                    accent = WifiAccent,
                    isDark = isDark,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                )
                NetworkTelemetryMiniTile(
                    icon = Icons.Rounded.SignalWifi4Bar,
                    label = "Signal",
                    primary = rssi?.let { "$it dBm ($percent%)" } ?: "Out of range",
                    secondary = if (rssi != null) network.quality.label else "Unavailable",
                    accent = accent,
                    isDark = isDark,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                )
                NetworkTelemetryMiniTile(
                    icon = Icons.Rounded.Speed,
                    label = "Link Speed",
                    primary = buildWifiLinkSpeedLabel(network),
                    secondary = if (network.linkSpeedMbps != null || network.rxLinkSpeedMbps != null) {
                        "Negotiated rate"
                    } else {
                        "Live scan"
                    },
                    accent = DataAccent,
                    isDark = isDark,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            val secText = network.securityLabel.ifBlank { "Unknown" }
            val secColor = wifiSecurityAccentColor(
                securityLabel = network.securityLabel,
                fallback = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = secColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                        border = BorderStroke(1.dp, secColor.copy(alpha = 0.40f)),
                        modifier = Modifier.testTag("wifi_security_tag_$ssidKey")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = wifiSecurityIcon(network.securityLabel),
                                contentDescription = null,
                                tint = secColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Security:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = secText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = secColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (rssi != null && network.quality.description.isNotBlank()) {
                        Text(
                            text = network.quality.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                when {
                    network.isCurrentlyConnected -> WifiActionChip(
                        label = "Connected",
                        icon = Icons.Rounded.CheckCircle,
                        accent = accent,
                        enabled = false,
                        testTag = "wifi_connected_chip_$ssidKey",
                        onClick = {}
                    )
                    onConnect != null -> WifiActionChip(
                        label = if (isConnecting) "Connecting…" else "Connect",
                        icon = Icons.Rounded.Wifi,
                        accent = WifiAccent,
                        enabled = !isConnecting,
                        testTag = "wifi_connect_$ssidKey",
                        onClick = onConnect
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Block Wi-Fi on this network",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Applies only while connected to this SSID",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                NetGateSwitch(
                    checked = profile?.blockWifi == true,
                    onCheckedChange = onToggleProfile,
                    compact = true,
                    modifier = Modifier.testTag("wifi_profile_switch_$ssidKey")
                )
            }
        }
    }
}

@Composable
private fun NetworkTelemetryMiniTile(
    icon: ImageVector,
    label: String,
    primary: String,
    secondary: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.56f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
        },
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = primary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WifiActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .defaultMinSize(minHeight = if (enabled) 48.dp else 34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun WifiPasswordDialog(
    ssid: String,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var isVisible by rememberSaveable { mutableStateOf(false) }

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = WifiAccent
            )
        },
        title = { Text("Connect to $ssid") },
        text = {
            Column {
                Text(
                    text = "Enter this network's Wi-Fi password. Android keeps the credential in its own Wi-Fi settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    label = { Text("Wi-Fi password") },
                    visualTransformation = if (isVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { isVisible = !isVisible }) {
                            Icon(
                                imageVector = if (isVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (isVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wifi_password_field")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConnect(password) },
                enabled = password.isNotBlank(),
                modifier = Modifier.testTag("wifi_connect_confirm_button")
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun openSystemWifiSettings(context: Context) {
    val intent = Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
