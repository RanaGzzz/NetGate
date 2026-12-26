package com.aistudio.netgate.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HotspotClientInfo
import com.aistudio.netgate.data.model.HotspotFilterProfile
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.WifiIdleStatus
import com.aistudio.netgate.data.model.formatCountdownTimer
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.service.WifiAutomationManager
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldBright
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalExpressiveMotion
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

@Composable
fun HotspotAndWifiContent(
    preferences: FirewallPreferencesState,
    hotspotState: HotspotProxyRuntimeState,
    connectionDetails: ConnectionDetails,
    idleStatus: WifiIdleStatus,
    nowMillis: Long,
    onToggleHotspotProxy: (Boolean) -> Unit,
    onSelectHotspotPort: (Int) -> Unit,
    onToggleApplyNetGateFilters: (Boolean) -> Unit,
    advancedPreferences: AdvancedPreferencesState = AdvancedPreferencesState(),
    onToggleShareActiveTunnel: (Boolean) -> Unit = {},
    onToggleRequireApproval: (Boolean) -> Unit = {},
    onApproveClient: (String) -> Unit = {},
    onBlockClient: (String) -> Unit = {},
    onSetClientProfile: (String, HotspotFilterProfile) -> Unit = { _, _ -> },
    onSetClientSpeedLimit: (String, Long) -> Unit = { _, _ -> },
    onToggleClientBlocked: (clientIp: String, blocked: Boolean) -> Unit,
    onSetClientDataCap: (clientIp: String, capBytes: Long) -> Unit,
    onSetClientLabel: (clientIp: String, label: String) -> Unit,
    onResetClientStats: (clientIp: String) -> Unit,
    onClearAllHotspotStats: () -> Unit,
    onRefreshHotspot: () -> Unit,
    onCopiedEndpoint: (String) -> Unit,
    onToggleGlobalWifiLock: (Boolean) -> Unit,
    onScheduleWifiTimer: (minutes: Int) -> Unit,
    onCancelWifiTimer: () -> Unit,
    onToggleAutoIdleLock: (Boolean) -> Unit,
    onToggleAutoBlockOnWifi: (Boolean) -> Unit,
    onSelectIdleMinutes: (Int) -> Unit,
    onToggleOpenPanelNotify: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingClient by remember { mutableStateOf<HotspotClientInfo?>(null) }
    var showCustomPortDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomTimerDialog by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("hotspot_wifi_screen")
    ) {
        val isWide = maxWidth >= 820.dp
        val portraitBottomPadding = rememberBottomNavClearancePadding()

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HotspotProxyBentoHeroCard(
                        preferences = preferences,
                        hotspotState = hotspotState,
                        onToggleHotspotProxy = onToggleHotspotProxy,
                        onSelectHotspotPort = onSelectHotspotPort,
                        onOpenCustomPortDialog = { showCustomPortDialog = true },
                        onToggleApplyNetGateFilters = onToggleApplyNetGateFilters,
                        onCopyEndpoint = { endpoint ->
                            copyText(context, "NetGate Hotspot Proxy", endpoint)
                            onCopiedEndpoint(endpoint)
                        },
                        onOpenHotspotSettings = {
                            runCatching { context.startActivity(WifiAutomationManager.buildHotspotSettingsIntent()) }
                        }
                    )

                    HotspotClientsCard(
                        hotspotState = hotspotState,
                        onToggleClientBlocked = onToggleClientBlocked,
                        onEditClient = { editingClient = it },
                        onClearAllStats = onClearAllHotspotStats
                    )

                    HotspotSecurityCard(
                        hotspotState = hotspotState,
                        advanced = advancedPreferences,
                        onToggleShareActiveTunnel = onToggleShareActiveTunnel,
                        onToggleRequireApproval = onToggleRequireApproval,
                        onApproveClient = onApproveClient,
                        onBlockClient = onBlockClient,
                        onSetClientProfile = onSetClientProfile,
                        onSetClientSpeedLimit = onSetClientSpeedLimit
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WifiAutomationCard(
                        preferences = preferences,
                        connectionDetails = connectionDetails,
                        idleStatus = idleStatus,
                        nowMillis = nowMillis,
                        onToggleGlobalWifiLock = onToggleGlobalWifiLock,
                        onOpenWifiPanel = {
                            runCatching { context.startActivity(WifiAutomationManager.buildWifiPanelIntent(context)) }
                        },
                        onScheduleWifiTimer = onScheduleWifiTimer,
                        onOpenCustomTimerDialog = { showCustomTimerDialog = true },
                        onCancelWifiTimer = onCancelWifiTimer,
                        onToggleAutoIdleLock = onToggleAutoIdleLock,
                        onToggleAutoBlockOnWifi = onToggleAutoBlockOnWifi,
                        onSelectIdleMinutes = onSelectIdleMinutes,
                        onToggleOpenPanelNotify = onToggleOpenPanelNotify
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = portraitBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HotspotProxyBentoHeroCard(
                        preferences = preferences,
                        hotspotState = hotspotState,
                        onToggleHotspotProxy = onToggleHotspotProxy,
                        onSelectHotspotPort = onSelectHotspotPort,
                        onOpenCustomPortDialog = { showCustomPortDialog = true },
                        onToggleApplyNetGateFilters = onToggleApplyNetGateFilters,
                        onCopyEndpoint = { endpoint ->
                            copyText(context, "NetGate Hotspot Proxy", endpoint)
                            onCopiedEndpoint(endpoint)
                        },
                        onOpenHotspotSettings = {
                            runCatching { context.startActivity(WifiAutomationManager.buildHotspotSettingsIntent()) }
                        }
                    )

                    HotspotClientsCard(
                        hotspotState = hotspotState,
                        onToggleClientBlocked = onToggleClientBlocked,
                        onEditClient = { editingClient = it },
                        onClearAllStats = onClearAllHotspotStats
                    )

                    HotspotSecurityCard(
                        hotspotState = hotspotState,
                        advanced = advancedPreferences,
                        onToggleShareActiveTunnel = onToggleShareActiveTunnel,
                        onToggleRequireApproval = onToggleRequireApproval,
                        onApproveClient = onApproveClient,
                        onBlockClient = onBlockClient,
                        onSetClientProfile = onSetClientProfile,
                        onSetClientSpeedLimit = onSetClientSpeedLimit
                    )

                    WifiAutomationCard(
                        preferences = preferences,
                        connectionDetails = connectionDetails,
                        idleStatus = idleStatus,
                        nowMillis = nowMillis,
                        onToggleGlobalWifiLock = onToggleGlobalWifiLock,
                        onOpenWifiPanel = {
                            runCatching { context.startActivity(WifiAutomationManager.buildWifiPanelIntent(context)) }
                        },
                        onScheduleWifiTimer = onScheduleWifiTimer,
                        onOpenCustomTimerDialog = { showCustomTimerDialog = true },
                        onCancelWifiTimer = onCancelWifiTimer,
                        onToggleAutoIdleLock = onToggleAutoIdleLock,
                        onToggleAutoBlockOnWifi = onToggleAutoBlockOnWifi,
                        onSelectIdleMinutes = onSelectIdleMinutes,
                        onToggleOpenPanelNotify = onToggleOpenPanelNotify
                    )
                }
            }
        }
    }

    editingClient?.let { client ->
        HotspotClientConfigDialog(
            client = client,
            onSave = { label, capBytes ->
                onSetClientLabel(client.clientIp, label)
                onSetClientDataCap(client.clientIp, capBytes)
                editingClient = null
            },
            onResetStats = {
                onResetClientStats(client.clientIp)
                editingClient = null
            },
            onDismiss = { editingClient = null }
        )
    }

    if (showCustomPortDialog) {
        CustomNumberDialog(
            title = "Hotspot Proxy Port",
            label = "Port (1024–65535)",
            initialValue = preferences.hotspotProxyPort.toString(),
            onConfirm = { value ->
                value.toIntOrNull()?.let { onSelectHotspotPort(it) }
                showCustomPortDialog = false
            },
            onDismiss = { showCustomPortDialog = false }
        )
    }

    if (showCustomTimerDialog) {
        CustomNumberDialog(
            title = "Wi-Fi Lock Timer",
            label = "Minutes (1–720)",
            initialValue = "45",
            onConfirm = { value ->
                value.toIntOrNull()?.let { onScheduleWifiTimer(it) }
                showCustomTimerDialog = false
            },
            onDismiss = { showCustomTimerDialog = false }
        )
    }
}

@Composable
private fun HotspotClientsCard(
    hotspotState: HotspotProxyRuntimeState,
    onToggleClientBlocked: (clientIp: String, blocked: Boolean) -> Unit,
    onEditClient: (HotspotClientInfo) -> Unit,
    onClearAllStats: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hotspot_clients_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HotspotClientComparisonCard(
            hotspotState = hotspotState,
            onOpenUsageAccess = { openUsageAccessSettings(context) },
            onClearAllStats = onClearAllStats
        )
        hotspotState.clients.forEach { client ->
            HotspotClientBentoCard(
                client = client,
                onToggleBlocked = { blocked -> onToggleClientBlocked(client.clientIp, blocked) },
                onEdit = { onEditClient(client) }
            )
        }
    }
}

@Composable
private fun WifiAutomationCard(
    preferences: FirewallPreferencesState,
    connectionDetails: ConnectionDetails,
    idleStatus: WifiIdleStatus,
    nowMillis: Long,
    onToggleGlobalWifiLock: (Boolean) -> Unit,
    onOpenWifiPanel: () -> Unit,
    onScheduleWifiTimer: (minutes: Int) -> Unit,
    onOpenCustomTimerDialog: () -> Unit,
    onCancelWifiTimer: () -> Unit,
    onToggleAutoIdleLock: (Boolean) -> Unit,
    onToggleAutoBlockOnWifi: (Boolean) -> Unit,
    onSelectIdleMinutes: (Int) -> Unit,
    onToggleOpenPanelNotify: (Boolean) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val isLocked = preferences.globalWifiBlocked
    val effectivePriority = LocalEffectivePerformancePriority.current
    val motionSpec = LocalExpressiveMotion.current
    val reducedMotion = LocalReducedMotion.current
    val timerRemainingMs = (preferences.globalWifiTimerExpiresAtMillis - nowMillis).coerceAtLeast(0L)
    val hasActiveTimer = preferences.globalWifiTimerExpiresAtMillis > 0L && timerRemainingMs > 0L
    val cardAccent = when {
        isLocked -> BlockedRed
        hasActiveTimer -> WarningAmber
        connectionDetails.activeNetworkType == ActiveNetworkType.WIFI -> EmeraldPrimary
        else -> WifiAccent
    }
    val statusBadgeText = when {
        isLocked -> "Locked • Traffic Paused"
        hasActiveTimer -> "Timer Armed • ${formatCountdownTimer(timerRemainingMs)}"
        connectionDetails.activeNetworkType == ActiveNetworkType.WIFI -> "Wi-Fi Active • Unblocked"
        else -> "Standby • Ready"
    }

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val heroShape = RoundedCornerShape(22.dp)

    FrostedSurface(
        shape = heroShape,
        borderAccent = cardAccent.copy(alpha = if (isLocked || hasActiveTimer) 0.72f else 0.56f),
        glowAccent = cardAccent,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = heroShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = cardAccent
                    )
                } else {
                    Modifier
                }
            )
            .testTag("wifi_automation_card")
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(
                        priority = effectivePriority,
                        damping = motionSpec.spatialDampingRatio,
                        stiffness = motionSpec.spatialStiffness,
                        isReducedMotion = reducedMotion
                    )
                )
        ) {
            // Header: Icon + Uncropped Bold Title on left; Lock Switch on right; Status Pill beneath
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
                            diameter = 46.dp,
                            isActive = !isLocked,
                            accentGlow = cardAccent
                        ) {
                            AuroraAnimatedIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                contentDescription = null,
                                tint = cardAccent,
                                animate = !isLocked,
                                pulseHalo = !isLocked,
                                size = 20.dp
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = cardAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                            border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.40f)),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val automationPolicy = LocalAnimationPolicy.current
                                val progress = rememberLifecycleMotionProgress(
                                    active = automationPolicy.infiniteAnimationsEnabled,
                                    durationMillis = if (isLocked) 2600 else 1500,
                                    label = "wifi_automation_icon"
                                ).value
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val radius = size.minDimension / 2f * 0.62f
                                    if (isLocked) {
                                        // lock state: subtle static pulse
                                        val pulse = 0.3f + 0.15f * kotlin.math.sin(progress * 2f * kotlin.math.PI).toFloat()
                                        drawCircle(
                                            color = BlockedRed.copy(alpha = pulse.coerceIn(0f, 1f)),
                                            radius = radius * 0.5f,
                                            center = center,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                        )
                                    } else {
                                        // automation sequence: travelling indicator
                                        val travel = progress
                                        val angle = travel * 2f * kotlin.math.PI.toFloat()
                                        val px = center.x + radius * kotlin.math.cos(angle)
                                        val py = center.y + radius * kotlin.math.sin(angle)
                                        drawCircle(
                                            color = cardAccent.copy(alpha = 0.8f),
                                            radius = 2.6.dp.toPx(),
                                            center = Offset(px, py)
                                        )
                                        // connection pulse ring
                                        val ringPhase = (progress * 2f) % 1f
                                        val ringRadius = radius * (0.4f + 0.6f * ringPhase)
                                        val ringAlpha = (1f - ringPhase).coerceIn(0f, 1f) * 0.4f
                                        if (ringAlpha > 0f) {
                                            drawCircle(
                                                color = cardAccent.copy(alpha = ringAlpha),
                                                radius = ringRadius,
                                                center = center,
                                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                            )
                                        }
                                    }
                                }
                                IconsaxTwoToneIcon(
                                    imageVector = if (isLocked) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                    contentDescription = null,
                                    primaryColor = cardAccent,
                                    secondaryColor = cardAccent.copy(alpha = 0.5f),
                                    iconSize = 20.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Global Wi-Fi Traffic Lock",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val wifiLockLabel = stringResource(R.string.cd_wifi_lock_switch)
                    Text(
                        text = "Lock",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLocked) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    NetGateSwitch(
                        checked = isLocked,
                        onCheckedChange = onToggleGlobalWifiLock,
                        compact = true,
                        modifier = Modifier
                            .semantics { contentDescription = wifiLockLabel }
                            .testTag("wifi_global_lock_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = cardAccent.copy(alpha = if (isDark) 0.22f else 0.14f),
                border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.52f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(cardAccent)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (cardAccent == EmeraldPrimary && isDark) EmeraldBright else cardAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Option 2 Bento Split: Left Guard State & Idle Gauge Tile + Right Quick OS Panel & Rules Tile
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                    },
                    border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.34f)),
                    modifier = Modifier
                        .weight(1.06f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Wi-Fi Guard",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconsaxTwoToneIcon(
                                imageVector = if (isLocked) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                contentDescription = null,
                                primaryColor = cardAccent,
                                secondaryColor = cardAccent.copy(alpha = 0.5f),
                                iconSize = 16.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                isLocked -> "Paused"
                                hasActiveTimer -> formatCountdownTimer(timerRemainingMs)
                                idleStatus.isTracking -> formatCountdownTimer(idleStatus.idleElapsedMillis)
                                connectionDetails.activeNetworkType == ActiveNetworkType.WIFI -> "Flowing"
                                else -> "Standby"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        val gaugeFraction = when {
                            isLocked -> 1f
                            hasActiveTimer && preferences.globalWifiTimerDurationMillis > 0L -> {
                                (timerRemainingMs.toFloat() / preferences.globalWifiTimerDurationMillis.toFloat()).coerceIn(0.06f, 1f)
                            }
                            idleStatus.isTracking -> idleStatus.progressFraction.coerceIn(0.08f, 1f)
                            connectionDetails.activeNetworkType == ActiveNetworkType.WIFI -> 0.45f
                            else -> 0.16f
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(gaugeFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            when {
                                                isLocked -> listOf(WarningAmber, BlockedRed)
                                                hasActiveTimer || idleStatus.isTracking -> listOf(WifiAccent, WarningAmber)
                                                else -> listOf(WifiAccent, EmeraldBright)
                                            }
                                        )
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when {
                                isLocked -> "All app Wi-Fi blocked"
                                idleStatus.isTracking -> "Idle guard ${formatCountdownTimer(idleStatus.thresholdMillis)}"
                                connectionDetails.activeNetworkType == ActiveNetworkType.WIFI -> "Traffic flowing normally"
                                else -> "Applies on Wi-Fi join"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLocked) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1.04f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WifiAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.48f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.08f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button, onClick = onOpenWifiPanel)
                            .testTag("wifi_open_panel_button")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "OS Switch",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WifiAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                                    contentDescription = null,
                iconSize = 15.dp,
                                    primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = "Open Android Wi-Fi Switch Panel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.92f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                                    contentDescription = null,
                                    primaryColor = EmeraldPrimary,
                                    secondaryColor = EmeraldPrimary.copy(alpha = 0.5f),
                                    iconSize = 13.dp,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Active Guards",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = buildString {
                                    append(if (preferences.autoBlockWifiOnWifiEnabled) "Any-WiFi ON" else "Any-WiFi OFF")
                                    append("\n")
                                    append(
                                        if (preferences.autoBlockWifiOnIdleEnabled) {
                                            "Idle ${preferences.autoBlockWifiIdleMinutes}m"
                                        } else {
                                            "Idle OFF"
                                        }
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val isDark = LocalIsDarkTheme.current
            val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
            val reduceTransparency by rememberReduceTransparencyState()
            val effectivePriority = LocalEffectivePerformancePriority.current
            val qpPanelColors = if (isQuantumPrism) {
                resolveQuantumPrismSurfaceColors(
                    level = QuantumPrismSurfaceLevel.PANEL,
                    isDark = isDark,
                    batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
                    reduceTransparency = reduceTransparency
                )
            } else null

            // Bento Sub-Card 1: Disable Wi-Fi Traffic on Timer
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = qpPanelColors?.fillTop ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.56f),
                border = BorderStroke(
                    1.dp,
                    when {
                        hasActiveTimer -> WarningAmber.copy(alpha = 0.52f)
                        qpPanelColors != null -> qpPanelColors.borderTop
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_timer_card")
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                                contentDescription = null,
                                primaryColor = if (hasActiveTimer) WarningAmber else WifiAccent,
                                secondaryColor = (if (hasActiveTimer) WarningAmber else WifiAccent).copy(alpha = 0.5f),
                                iconSize = 18.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Disable Wi-Fi Traffic on Timer",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (hasActiveTimer) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = WarningAmber.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = formatCountdownTimer(timerRemainingMs),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = WarningAmber,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .testTag("wifi_timer_countdown_text")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (hasActiveTimer) {
                        Button(
                            onClick = onCancelWifiTimer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wifi_timer_cancel_button")
                        ) {
                            Text("Cancel Wi-Fi Lock Timer")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(5 to "5m", 15 to "15m", 30 to "30m", 60 to "1h").forEach { (mins, label) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Button) { onScheduleWifiTimer(mins) }
                                        .testTag("wifi_timer_preset_$mins")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, DataAccent.copy(alpha = 0.30f)),
                                modifier = Modifier
                                    .weight(1.12f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button, onClick = onOpenCustomTimerDialog)
                                    .testTag("wifi_timer_custom_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Custom",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bento Sub-Card 2: Network-Aware Automation
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = qpPanelColors?.fillTop ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.56f),
                border = BorderStroke(
                    1.dp,
                    when {
                        preferences.autoBlockWifiOnWifiEnabled -> WifiAccent.copy(alpha = 0.45f)
                        qpPanelColors != null -> qpPanelColors.borderTop
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_network_automation_card")
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                contentDescription = null,
                                primaryColor = if (preferences.autoBlockWifiOnWifiEnabled) WifiAccent else MaterialTheme.colorScheme.secondary,
                                secondaryColor = (if (preferences.autoBlockWifiOnWifiEnabled) WifiAccent else MaterialTheme.colorScheme.secondary).copy(alpha = 0.5f),
                                iconSize = 18.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Block Wi-Fi on Any Wi-Fi Network",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pauses app Wi-Fi traffic while connected to Wi-Fi; mobile data is never touched",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val blockOnWifiLabel = stringResource(R.string.cd_block_wifi_on_wifi_switch)
                        NetGateSwitch(
                            checked = preferences.autoBlockWifiOnWifiEnabled,
                            onCheckedChange = onToggleAutoBlockOnWifi,
                            compact = true,
                            modifier = Modifier
                                .semantics { contentDescription = blockOnWifiLabel }
                                .testTag("wifi_network_auto_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "A manual lock, a saved-network profile, or a running timer always takes priority. Restoring Wi-Fi by hand keeps this rule off until you leave that network.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bento Sub-Card 3: Auto-Lock Wi-Fi When Idle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = qpPanelColors?.fillTop ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.56f),
                border = BorderStroke(
                    1.dp,
                    when {
                        preferences.autoBlockWifiOnIdleEnabled -> WarningAmber.copy(alpha = 0.45f)
                        qpPanelColors != null -> qpPanelColors.borderTop
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_idle_card")
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                                contentDescription = null,
                                primaryColor = if (preferences.autoBlockWifiOnIdleEnabled) WarningAmber else MaterialTheme.colorScheme.secondary,
                                secondaryColor = (if (preferences.autoBlockWifiOnIdleEnabled) WarningAmber else MaterialTheme.colorScheme.secondary).copy(alpha = 0.5f),
                                iconSize = 18.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Auto-Lock Wi-Fi When Not in Use",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Locks Wi-Fi traffic if throughput stays under 2 KB/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val autoIdleLockLabel = stringResource(R.string.cd_auto_lock_wifi_idle_switch)
                        NetGateSwitch(
                            checked = preferences.autoBlockWifiOnIdleEnabled,
                            onCheckedChange = onToggleAutoIdleLock,
                            compact = true,
                            modifier = Modifier
                                .semantics { contentDescription = autoIdleLockLabel }
                                .testTag("wifi_idle_auto_switch")
                        )
                    }

                    if (preferences.autoBlockWifiOnIdleEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val idlePresets = listOf(3, 5, 10, 15, 30)
                        GlassTabs(
                            items = idlePresets.map { mins ->
                                GlassTabItem(
                                    label = "${mins}m",
                                    testTag = "wifi_idle_minutes_$mins"
                                )
                            },
                            selectedIndex = idlePresets.indexOf(preferences.autoBlockWifiIdleMinutes),
                            onSelect = { index -> onSelectIdleMinutes(idlePresets[index]) },
                            variant = GlassTabVariant.CHIP,
                            minScrollableTabWidth = 56.dp,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (idleStatus.isTracking) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(idleStatus.progressFraction.coerceAtLeast(0.04f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            Brush.horizontalGradient(listOf(WifiAccent, WarningAmber))
                                        )
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Idle timer: ${formatCountdownTimer(idleStatus.idleElapsedMillis)} / ${formatCountdownTimer(idleStatus.thresholdMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_notification),
                                contentDescription = null,
                                primaryColor = if (preferences.autoBlockWifiOpenPanelNotify) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                secondaryColor = if (preferences.autoBlockWifiOpenPanelNotify) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                iconSize = 16.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "1-Tap Wi-Fi Panel Notification on Auto-Lock",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val panelNotifyLabel = stringResource(R.string.cd_wifi_panel_notify_switch)
                        NetGateSwitch(
                            checked = preferences.autoBlockWifiOpenPanelNotify,
                            onCheckedChange = onToggleOpenPanelNotify,
                            compact = true,
                            modifier = Modifier
                                .semantics { contentDescription = panelNotifyLabel }
                                .testTag("wifi_panel_notify_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = qpPanelColors?.fillBottom ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, qpPanelColors?.borderBottom ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                        contentDescription = null,
                iconSize = 15.dp,
                        primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Note: Android 10+ prevents apps from toggling hardware Wi-Fi off silently. NetGate blocks all Wi-Fi app traffic immediately through its local VPN and alerts you to flip the Wi-Fi switch in 1 tap.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HotspotClientConfigDialog(
    client: HotspotClientInfo,
    onSave: (label: String, capBytes: Long) -> Unit,
    onResetStats: () -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember(client.clientIp) { mutableStateOf(client.label) }
    var selectedCapBytes by remember(client.clientIp) { mutableStateOf(client.dataCapBytes) }

    val capPresets = listOf(
        0L to "Unlimited",
        100L * 1024L * 1024L to "100 MB",
        500L * 1024L * 1024L to "500 MB",
        1024L * 1024L * 1024L to "1 GB",
        2L * 1024L * 1024L * 1024L to "2 GB",
        5L * 1024L * 1024L * 1024L to "5 GB"
    )

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${client.clientIp}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NetGateTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = "Device Nickname (optional)",
                    placeholder = "e.g. Work Laptop",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Data Usage Cap",
                    style = MaterialTheme.typography.labelLarge
                )

                GlassGroupTrack(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        capPresets.chunked(3).forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                rowPresets.forEach { (bytes, title) ->
                                    GlassChipPill(
                                        item = GlassTabItem(label = title),
                                        selected = selectedCapBytes == bytes,
                                        onClick = { selectedCapBytes = bytes },
                                        fillWidth = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                TextButton(onClick = onResetStats) {
                    Text("Reset Session Byte Counter (${formatDataBytes(client.totalBytes)})")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(label, selectedCapBytes) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CustomNumberDialog(
    title: String,
    label: String,
    initialValue: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            NetGateTextField(
                value = text,
                onValueChange = { input -> text = input.filter { it.isDigit() } },
                label = label,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

/** Opens Android's Usage Access screen so OS tethering stats can be read. */
private fun openUsageAccessSettings(context: Context) {
    val pkgUri = Uri.fromParts("package", context.packageName, null)
    val candidates = listOf(
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply { data = pkgUri },
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.startActivity(intent)
                return
            }
        }
    }
}
