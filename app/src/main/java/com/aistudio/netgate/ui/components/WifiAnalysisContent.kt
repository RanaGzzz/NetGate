package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.aistudio.netgate.data.network.LocationAccessPermission
import com.aistudio.netgate.data.network.LocationAccessStatus
import com.aistudio.netgate.data.network.WifiConnector
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress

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
    val activity = remember(context) { LocationAccessPermission.findActivity(context) }
    var locationPermissionStatus by remember {
        mutableStateOf(LocationAccessPermission.status(context, activity))
    }
    var awaitingSettingsReturn by remember { mutableStateOf(false) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        // Record request history only when Android returned at least one requested permission.
        val hasResult = LocationAccessPermission.containsRequestedPermission(results)
        if (hasResult) {
            LocationAccessPermission.markRequested(context)
        }
        // Always re-read the state so an empty result cannot leave the card stale.
        locationPermissionStatus = LocationAccessPermission.status(context, activity)
        // Keep the Wi-Fi refresh only after a valid permission result.
        if (hasResult) {
            onRefreshWifi()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        locationPermissionStatus = LocationAccessPermission.status(context, activity)
        if (awaitingSettingsReturn) {
            awaitingSettingsReturn = false
            onRefreshWifi()
        }
    }
    val hasLocationPermission = locationPermissionStatus == LocationAccessStatus.GRANTED
    val locationPermissionPermanentlyDenied =
        locationPermissionStatus == LocationAccessStatus.PERMANENTLY_DENIED

    val requestLocationPermission = {
        when (locationPermissionStatus) {
            LocationAccessStatus.GRANTED -> onRefreshWifi()
            LocationAccessStatus.DENIED_REQUESTABLE -> {
                locationPermissionLauncher.launch(LocationAccessPermission.requestedPermissions())
            }
            LocationAccessStatus.PERMANENTLY_DENIED -> {
                awaitingSettingsReturn = true
                LocationAccessPermission.openAppDetailsSettings(context)
            }
        }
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "wifi_connected_hero") {
            ConnectedWifiHeroCard(
                state = state,
                onGrantLocation = requestLocationPermission,
                hasLocationPermission = hasLocationPermission,
                isLocationPermissionPermanentlyDenied = locationPermissionPermanentlyDenied
            )
        }

        item(key = "wifi_location_diagnostic") {
            WifiLocationDiagnosticCard(
                status = locationPermissionStatus,
                onAction = requestLocationPermission,
                modifier = Modifier.testTag("wifi_location_diagnostic_card")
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
                hasLocationPermission = hasLocationPermission,
                onGrantLocation = requestLocationPermission,
                isLocationPermissionPermanentlyDenied = locationPermissionPermanentlyDenied,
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
                        val nearbyScanPolicy = LocalAnimationPolicy.current
                        val nearbyScanProgress = rememberLifecycleMotionProgress(
                            active = nearbyScanPolicy.infiniteAnimationsEnabled,
                            durationMillis = if (state.isRefreshing) 1400 else 4200,
                            label = "nearby_wifi_scan_icon"
                        ).value
                        val nearbyNeutral = MaterialTheme.colorScheme.onSurfaceVariant
                        Surface(
                            shape = CircleShape,
                            color = scanAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, scanAccent.copy(alpha = 0.40f)),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_radar),
                                    contentDescription = null,
                iconSize = 18.dp,
                                    primaryColor = scanAccent, secondaryColor = scanAccent.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .drawWithContent {
                                            val center = Offset(size.width / 2f, size.height / 2f)
                                            val radius = size.minDimension * 0.62f
                                            if (state.isRefreshing) {
                                                // Actual scan is running: rotating radar sweep line with a fading wedge.
                                                val angle = nearbyScanProgress * 360f
                                                val rad = Math.toRadians(angle.toDouble())
                                                drawLine(
                                                    color = scanAccent.copy(alpha = 0.9f),
                                                    start = center,
                                                    end = Offset(
                                                        center.x + radius * kotlin.math.cos(rad).toFloat(),
                                                        center.y + radius * kotlin.math.sin(rad).toFloat()
                                                    ),
                                                    strokeWidth = 1.5.dp.toPx(),
                                                    cap = StrokeCap.Round
                                                )
                                                drawArc(
                                                    color = scanAccent.copy(alpha = 0.45f),
                                                    startAngle = angle - 55f,
                                                    sweepAngle = 55f,
                                                    useCenter = false,
                                                    topLeft = Offset(center.x - radius, center.y - radius),
                                                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                                                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                                                )
                                            } else {
                                                // No scan running: only a static neutral ring, no radar sweep.
                                                drawCircle(
                                                    color = nearbyNeutral.copy(alpha = 0.30f),
                                                    radius = radius * 0.75f,
                                                    center = center,
                                                    style = Stroke(width = 1.dp.toPx())
                                                )
                                            }
                                            drawContent()
                                        }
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
    hasLocationPermission: Boolean,
    onGrantLocation: () -> Unit,
    isLocationPermissionPermanentlyDenied: Boolean = false,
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
        Column(modifier = Modifier.padding(12.dp)) {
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
                            val hasSaved = state.savedNetworks.isNotEmpty()
                            val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
                            val animationPolicy = LocalAnimationPolicy.current
                            val progress = rememberLifecycleMotionProgress(
                                active = animationPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (hasSaved) 1700 else 3400,
                                label = "saved_wifi_icon"
                            ).value
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val count = state.savedNetworks.size.coerceIn(0, 6)
                                val radius = size.minDimension / 2f * 0.62f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                if (count > 0) {
                                    for (i in 0 until count) {
                                        val angle = (i.toFloat() / count) * 2f * kotlin.math.PI.toFloat()
                                        val nx = center.x + radius * kotlin.math.cos(angle)
                                        val ny = center.y + radius * kotlin.math.sin(angle)
                                        val pulse = if ((progress * count).toInt().coerceIn(0, count - 1) == i) 0.9f else 0.45f
                                        drawCircle(
                                            color = WifiAccent.copy(alpha = pulse),
                                            radius = 2.4.dp.toPx(),
                                            center = Offset(nx, ny)
                                        )
                                    }
                                } else {
                                    // idle: neutral arc sweep
                                    val sweep = progress * 360f
                                    drawArc(
                                        color = neutralColor.copy(alpha = 0.25f),
                                        startAngle = 0f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                                        topLeft = Offset(center.x - radius, center.y - radius),
                                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = if (state.savedNetworks.isEmpty()) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                contentDescription = null,
                iconSize = 20.dp,
                                primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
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
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                            contentDescription = "Clear observed Wi-Fi history",
                iconSize = 24.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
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
                        verticalArrangement = Arrangement.spacedBy(0.dp)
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
                            if (!hasLocationPermission) {
                                if (isLocationPermissionPermanentlyDenied) {
                                    "Location access is permanently denied. Open app settings to enable Wi-Fi SSID and scan access."
                                } else {
                                    "Grant Wi-Fi Location access so NetGate can inspect your connected network's SSID, band, standard, and record real device Wi-Fi profiles."
                                }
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
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!hasLocationPermission) {
                    Button(
                        onClick = onGrantLocation,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("wifi_grant_location_button")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isLocationPermissionPermanentlyDenied) {
                                "Open Location Settings"
                            } else {
                                "Grant Wi-Fi Location"
                            }
                        )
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
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting),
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
        Column(modifier = Modifier.padding(10.dp)) {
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
                            val animationPolicy = LocalAnimationPolicy.current
                            val progress = rememberLifecycleMotionProgress(
                                active = animationPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (isConnecting) 900 else 1800,
                                label = "wifi_net_telemetry_icon"
                            ).value
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val downY = center.y + (size.height * 0.25f) * kotlin.math.sin(progress * 2f * kotlin.math.PI).toFloat()
                                val upY = center.y - (size.height * 0.25f) * kotlin.math.sin((progress + 0.5f) * 2f * kotlin.math.PI).toFloat()
                                val hasSignal = rssi != null
                                val downAlpha = if (hasSignal) 0.75f else 0.25f
                                val upAlpha = if (hasSignal) 0.75f else 0.25f
                                drawCircle(
                                    color = EmeraldPrimary.copy(alpha = downAlpha),
                                    radius = 2.4.dp.toPx(),
                                    center = Offset(center.x - 5.dp.toPx(), downY)
                                )
                                drawCircle(
                                    color = WarningAmber.copy(alpha = upAlpha),
                                    radius = 2.4.dp.toPx(),
                                    center = Offset(center.x + 5.dp.toPx(), upY)
                                )
                            }
                            IconsaxTwoToneIcon(
                                imageVector = when (network.quality) {
                                    WifiSignalQuality.EXCELLENT -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
                                    WifiSignalQuality.GOOD, WifiSignalQuality.FAIR -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
                                    WifiSignalQuality.WEAK -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
                                    WifiSignalQuality.UNAVAILABLE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
                                },
                                contentDescription = null,
                iconSize = 20.dp,
                                primaryColor = badgeTint, secondaryColor = badgeTint.copy(alpha = 0.5f),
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
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                                    contentDescription = null,
                iconSize = 13.dp,
                                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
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
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                NetworkTelemetryMiniTile(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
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
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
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
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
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
                    verticalArrangement = Arrangement.spacedBy(0.dp)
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
                            IconsaxTwoToneIcon(
                                imageVector = wifiSecurityIcon(network.securityLabel),
                                contentDescription = null,
                                primaryColor = secColor,
                                secondaryColor = secColor.copy(alpha = 0.5f),
                                iconSize = 12.dp,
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
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                        accent = accent,
                        enabled = false,
                        testTag = "wifi_connected_chip_$ssidKey",
                        onClick = {}
                    )
                    onConnect != null -> WifiActionChip(
                        label = if (isConnecting) "Connecting…" else "Connect",
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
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
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                iconSize = 12.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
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
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 13.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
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
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                contentDescription = null,
                iconSize = 24.dp,
                primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f)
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
                                imageVector = if (isVisible) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_eye_slash) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_eye),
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

@Composable
private fun WifiLocationDiagnosticCard(
    status: LocationAccessStatus,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (status == LocationAccessStatus.GRANTED) EmeraldPrimary else WarningAmber
    val statusLabel = when (status) {
        LocationAccessStatus.GRANTED -> "Granted"
        LocationAccessStatus.DENIED_REQUESTABLE -> "Denied, requestable"
        LocationAccessStatus.PERMANENTLY_DENIED -> "Permanently denied"
    }
    val explanation = when (status) {
        LocationAccessStatus.GRANTED ->
            "Location permission is granted. NetGate can show the connected Wi-Fi name, nearby scans, and full Wi-Fi diagnostic details."
        LocationAccessStatus.DENIED_REQUESTABLE ->
            "Location permission is denied. Without it, Android hides the connected Wi-Fi name (SSID), nearby Wi-Fi scans, and BSSID details. Signal, band, and channel readings may also be incomplete."
        LocationAccessStatus.PERMANENTLY_DENIED ->
            "Location permission is permanently denied. Without it, Android hides the connected Wi-Fi name (SSID), nearby Wi-Fi scans, and BSSID details. Signal, band, and channel readings may also be incomplete. Open app settings to allow access."
    }

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.40f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_map),
                            contentDescription = null,
                            primaryColor = accent,
                            secondaryColor = accent.copy(alpha = 0.5f),
                            iconSize = 18.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Location Diagnostics",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("wifi_location_permission_status")
                            )
                        }
                    }
                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (status != LocationAccessStatus.GRANTED) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("wifi_location_permission_action")
                ) {
                    Text(
                        text = if (status == LocationAccessStatus.PERMANENTLY_DENIED) {
                            "Open App Settings"
                        } else {
                            "Grant Location Access"
                        }
                    )
                }
            }
        }
    }
}
