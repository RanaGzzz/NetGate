package com.aistudio.netgate.ui.components

import com.aistudio.netgate.R
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.glassCard
import com.aistudio.netgate.ui.theme.glassPill
import com.aistudio.netgate.ui.theme.rememberGlassCtaBrush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.VpnGateServer
import com.aistudio.netgate.data.model.VpnGateSortMode
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardProtocol
import com.aistudio.netgate.data.model.SplitTunnelPreset
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardSubTab
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.data.model.VpnGuardUiState
import com.aistudio.netgate.data.model.RemoteVpnServer
import com.aistudio.netgate.data.model.formatCountdownTimer
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.formatSpeedBytesPerSec
import com.aistudio.netgate.service.OpenVpnConfigHelper
import com.aistudio.netgate.service.WireGuardConfigHelper
import com.aistudio.netgate.service.security.KeystoreSecretBox
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.countryAccent
import com.aistudio.netgate.ui.theme.currentProviderAccent
import com.aistudio.netgate.ui.theme.accentColor

private enum class VpnHubMainTab(val label: String) {
    QUICK_CONNECT("Quick Connect"),
    ADD_CONFIG("Add Config"),
    SERVER_LIST("Server List")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VpnGuardContent(
    state: VpnGuardUiState,
    allManagedApps: List<ManagedApp>,
    isLocalFirewallActive: Boolean,
    isFirewallEnabled: Boolean = false,
    dpiBypassMode: DpiBypassMode = DpiBypassMode.OFF,
    nowMillis: Long,
    loadIcon: suspend (String) -> ImageBitmap?,
    onSelectSubTab: (VpnGuardSubTab) -> Unit,
    onSelectProfile: (String) -> Unit,
    onImportWireGuardConfig: (String, String, VpnGuardRoutingMode, Set<String>) -> Unit,
    onGenerateWarpProfile: (String, VpnGuardRoutingMode, Set<String>, Boolean) -> Unit,
    onGenerateKeypairTemplate: (String) -> Unit,
    onUpdateProfileRouting: (String, VpnGuardRoutingMode, Set<String>) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onUpdateProfileCredentials: (String, String, String) -> Unit = { _, _, _ -> },
    onConnectProfile: (VpnGuardProfile) -> Unit,
    onDisconnect: (Boolean) -> Unit,
    onRefreshVpnGate: (Boolean) -> Unit,
    onVpnGateSearchChange: (String) -> Unit,
    onVpnGateSortChange: (VpnGateSortMode) -> Unit,
    onNotifyMessage: (String) -> Unit,
    onOpenVpnLogs: (() -> Unit)? = null,
    advancedPreferences: AdvancedPreferencesState = AdvancedPreferencesState(),
    vpnRuntimeState: VpnRuntimeState = VpnRuntimeState(),
    onToggleKillSwitch: (Boolean) -> Unit = {},
    recoveryPending: Boolean = false,
    onConnectVpnGateServer: ((VpnGateServer) -> Unit)? = null,
    onSaveVpnGateServer: ((VpnGateServer) -> Unit)? = null,
    onApplySplitTunnelPreset: ((String, SplitTunnelPreset) -> Unit)? = null,
    onFetchRiseupVpn: (() -> Unit)? = null,
    onFetchProtonVpn: ((String, String) -> Unit)? = null,
    onFetchCommunityOvpn: (() -> Unit)? = null,
    onRefreshRiseup: (Boolean) -> Unit = {},
    onRiseupSearchChange: (String) -> Unit = {},
    onConnectRiseupServer: ((RemoteVpnServer) -> Unit)? = null,
    onSaveRiseupServer: ((RemoteVpnServer) -> Unit)? = null,
    onRefreshPublicOpenVpn: (Boolean) -> Unit = {},
    onPublicOpenVpnSearchChange: (String) -> Unit = {},
    onConnectPublicOpenVpnServer: ((RemoteVpnServer) -> Unit)? = null,
    onSavePublicOpenVpnServer: ((RemoteVpnServer) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val portraitBottomPadding = rememberBottomNavClearancePadding()

    var pendingConnectProfile by remember { mutableStateOf<VpnGuardProfile?>(null) }
    var pendingConnectVpnGate by remember { mutableStateOf<VpnGateServer?>(null) }
    var pendingConnectRemoteServer by remember {
        mutableStateOf<Pair<RemoteVpnServer, ((RemoteVpnServer) -> Unit)?>?>(null)
    }
    var pendingWarpConnectAfterPermission by rememberSaveable { mutableStateOf(false) }
    var pendingExportContent by remember { mutableStateOf<String?>(null) }

    var showPasteDialog by rememberSaveable { mutableStateOf(false) }
    var showProtonFetchDialog by rememberSaveable { mutableStateOf(false) }
    var viewedConfigProfile by remember { mutableStateOf<VpnGuardProfile?>(null) }
    var editingCredentialsProfile by remember { mutableStateOf<VpnGuardProfile?>(null) }
    var appPickerProfile by remember { mutableStateOf<VpnGuardProfile?>(null) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingConnectProfile?.let { profile ->
                onConnectProfile(profile)
                pendingConnectProfile = null
            }
            pendingConnectVpnGate?.let { gateServer ->
                pendingConnectVpnGate = null
                onConnectVpnGateServer?.invoke(gateServer)
            }
            pendingConnectRemoteServer?.let { (remoteServer, callback) ->
                pendingConnectRemoteServer = null
                callback?.invoke(remoteServer)
            }
            if (pendingWarpConnectAfterPermission) {
                pendingWarpConnectAfterPermission = false
                onGenerateWarpProfile("Cloudflare WARP", VpnGuardRoutingMode.WHOLE_SYSTEM, emptySet(), true)
            }
        } else {
            pendingConnectProfile = null
            pendingConnectVpnGate = null
            pendingConnectRemoteServer = null
            pendingWarpConnectAfterPermission = false
            onNotifyMessage("Android VPN permission denied")
        }
    }

    val connectWithPermissionCheck: (VpnGuardProfile) -> Unit = { profile ->
        if (KeystoreSecretBox.isUnreadable(profile.rawConfig)) {
            // A profile whose Keystore key is gone cannot tunnel: say so instead of starting a
            // connection that is guaranteed to fail with a parser error.
            onNotifyMessage("${profile.name}: credentials unavailable — re-import the configuration")
        } else {
            val prepareIntent = VpnService.prepare(context)
            if (prepareIntent == null) {
                onConnectProfile(profile)
            } else {
                pendingConnectProfile = profile
                vpnPermissionLauncher.launch(prepareIntent)
            }
        }
    }

    val connectVpnGateWithPermissionCheck: (VpnGateServer) -> Unit = { server ->
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent == null) {
            onConnectVpnGateServer?.invoke(server)
        } else {
            pendingConnectVpnGate = server
            vpnPermissionLauncher.launch(prepareIntent)
        }
    }

    val connectRemoteServerWithPermissionCheck: (RemoteVpnServer, ((RemoteVpnServer) -> Unit)?) -> Unit =
        { server, callback ->
            val prepareIntent = VpnService.prepare(context)
            if (prepareIntent == null) {
                callback?.invoke(server)
            } else {
                pendingConnectRemoteServer = server to callback
                vpnPermissionLauncher.launch(prepareIntent)
            }
        }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val displayName = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringAfterLast(':')
                    ?.ifBlank { "Imported VPN Profile" }
                    ?: "Imported VPN Profile"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                }.orEmpty()
                if (content.isBlank()) {
                    onNotifyMessage("Selected config file is empty")
                } else {
                    onImportWireGuardConfig(content, displayName, VpnGuardRoutingMode.WHOLE_SYSTEM, emptySet())
                }
            }.onFailure { err ->
                onNotifyMessage(err.message ?: "Unable to read config file")
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        val textToWrite = pendingExportContent
        pendingExportContent = null
        if (uri != null && !textToWrite.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(textToWrite)
                }
                onNotifyMessage("Saved config file to Downloads / Files")
            }.onFailure { err ->
                onNotifyMessage(err.message ?: "Unable to save config file")
            }
        }
    }

    val startExportConfig: (String, String) -> Unit = { fileName, content ->
        pendingExportContent = content
        exportFileLauncher.launch(fileName)
    }

    val runtime = state.runtimeState
    val isConnected = runtime.connectionState == VpnGuardConnectionState.CONNECTED
    val isConnecting = runtime.connectionState == VpnGuardConnectionState.CONNECTING
    val isDisconnecting = runtime.connectionState == VpnGuardConnectionState.DISCONNECTING
    val selectedProfile = state.profiles.firstOrNull { it.id == state.selectedProfileId }

    var selectedEngineTab by rememberSaveable { mutableStateOf(VpnEngineTab.WARP) }
    // Keep the selected tab aligned with the actually active engine while connected.
    LaunchedEffect(runtime.connectionState, runtime.activeProfileName) {
        if (isConnected) {
            val name = runtime.activeProfileName.lowercase()
            selectedEngineTab = when {
                name.contains("warp") -> VpnEngineTab.WARP
                name.contains("vpngate") -> VpnEngineTab.VPNGATE
                runtime.protocol == VpnGuardProtocol.OPENVPN -> VpnEngineTab.OPENVPN
                else -> VpnEngineTab.WIREGUARD
            }
        }
    }

    var isAddConfigSelected by rememberSaveable { mutableStateOf(false) }
    var lastServerSubTab by rememberSaveable { mutableStateOf(VpnGuardSubTab.VPNGATE) }
    val isServerSubTab = state.selectedSubTab == VpnGuardSubTab.VPNGATE ||
        state.selectedSubTab == VpnGuardSubTab.RISEUP ||
        state.selectedSubTab == VpnGuardSubTab.PUBLIC_OPENVPN ||
        state.selectedSubTab == VpnGuardSubTab.PROVIDERS
    LaunchedEffect(state.selectedSubTab) {
        if (isServerSubTab) {
            lastServerSubTab = state.selectedSubTab
            isAddConfigSelected = false
        }
    }
    val activeMainTab = when {
        isServerSubTab -> VpnHubMainTab.SERVER_LIST
        isAddConfigSelected -> VpnHubMainTab.ADD_CONFIG
        else -> VpnHubMainTab.QUICK_CONNECT
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = portraitBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 860.dp)
            .testTag("vpn_guard_screen")
    ) {
        item(key = "vpn_guard_subtabs") {
            val mainTabs = VpnHubMainTab.entries
            val quickIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash)
            val addIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_add)
            val serverIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
            val mainTabItems = mainTabs.map { tab ->
                val icon = when (tab) {
                    VpnHubMainTab.QUICK_CONNECT -> quickIcon
                    VpnHubMainTab.ADD_CONFIG -> addIcon
                    VpnHubMainTab.SERVER_LIST -> serverIcon
                }
                val tag = when (tab) {
                    VpnHubMainTab.QUICK_CONNECT -> "vpn_guard_tab_quick_connect"
                    VpnHubMainTab.ADD_CONFIG -> "vpn_guard_tab_add_config"
                    VpnHubMainTab.SERVER_LIST -> "vpn_guard_tab_server_list"
                }
                GlassTabItem(
                    label = tab.label,
                    testTag = tag,
                    activeIcon = icon,
                    inactiveIcon = icon,
                    twoTone = true
                )
            }
            GlassTabs(
                items = mainTabItems,
                selectedIndex = mainTabs.indexOf(activeMainTab).coerceAtLeast(0),
                onSelect = { index ->
                    when (mainTabs[index]) {
                        VpnHubMainTab.QUICK_CONNECT -> {
                            isAddConfigSelected = false
                            onSelectSubTab(VpnGuardSubTab.PROFILES)
                        }
                        VpnHubMainTab.ADD_CONFIG -> {
                            isAddConfigSelected = true
                            onSelectSubTab(VpnGuardSubTab.PROFILES)
                        }
                        VpnHubMainTab.SERVER_LIST -> {
                            isAddConfigSelected = false
                            onSelectSubTab(lastServerSubTab)
                        }
                    }
                },
                variant = GlassTabVariant.CHIP,
                minScrollableTabWidth = 104.dp
            )
        }

        when (activeMainTab) {
            VpnHubMainTab.QUICK_CONNECT -> {
                item(key = "vpn_guard_hero") {
                    val themeStyle = LocalRawThemeStyle.current
                    val isDark = LocalIsDarkTheme.current
                    SegmentedVpnHeroCard(
                        style = themeStyle,
                        darkTheme = isDark,
                        isConnected = isConnected,
                        selectedTab = selectedEngineTab,
                        onSelectTab = { tab ->
                            // While connected or reconnecting, the active engine is authoritative; ignore tab switches so
                            // the session is never silently retargeted.
                            if (!isConnected && !isConnecting && !isDisconnecting) selectedEngineTab = tab
                        },
                        onPrimaryActionClick = {
                            if (isDisconnecting) {
                                // Disconnect already in progress; ignore new actions.
                            } else if (isConnected || isConnecting) {
                                onDisconnect(false)
                            } else {
                                when (selectedEngineTab) {
                                    VpnEngineTab.WARP -> {
                                        val prep = VpnService.prepare(context)
                                        if (prep == null) {
                                            onGenerateWarpProfile("Cloudflare WARP", VpnGuardRoutingMode.WHOLE_SYSTEM, emptySet(), true)
                                        } else {
                                            pendingWarpConnectAfterPermission = true
                                            vpnPermissionLauncher.launch(prep)
                                        }
                                    }
                                    VpnEngineTab.WIREGUARD, VpnEngineTab.OPENVPN -> {
                                        val protocol = if (selectedEngineTab == VpnEngineTab.WIREGUARD) VpnGuardProtocol.WIREGUARD else VpnGuardProtocol.OPENVPN
                                        val profile = state.profiles.firstOrNull { it.id == state.selectedProfileId && it.protocol == protocol }
                                        if (profile != null) {
                                            connectWithPermissionCheck(profile)
                                        } else {
                                            onNotifyMessage("Import a ${selectedEngineTab.label} profile first")
                                        }
                                    }
                                    VpnEngineTab.VPNGATE -> {
                                        onNotifyMessage("Open the Server List tab to connect a VPNGate relay")
                                    }
                                }
                            }
                        },
                        onOpenLogsClick = { onOpenVpnLogs?.invoke() },
                        killSwitchEnabled = advancedPreferences.killSwitchEnabled,
                        killSwitchEngaged = advancedPreferences.killSwitchEngaged,
                        isVpnServiceRunning = vpnRuntimeState.isServiceRunning,
                        isKillSwitchActive = vpnRuntimeState.isKillSwitchActive,
                        recoveryPending = recoveryPending,
                        onToggleKillSwitch = onToggleKillSwitch,
                        dpiBypassMode = dpiBypassMode,
                        isLocalFirewallActive = isLocalFirewallActive,
                        isFirewallEnabled = isFirewallEnabled,
                        runtime = runtime,
                        nowMillis = nowMillis,
                        modifier = Modifier.testTag("vpn_guard_hero_card")
                    )
                }

                item(key = "vpn_guard_status_block") {
                    val showStatus = runtime.connectionState != VpnGuardConnectionState.DISCONNECTED
                    if (showStatus) {
                        FrostedSurface(
                            shape = RoundedCornerShape(16.dp),
                            borderAccent = when (runtime.connectionState) {
                                VpnGuardConnectionState.ERROR -> BlockedRed.copy(alpha = 0.55f)
                                VpnGuardConnectionState.CONNECTED -> EmeraldPrimary.copy(alpha = 0.45f)
                                else -> null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vpn_guard_status_block")
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = when (runtime.connectionState) {
                                        VpnGuardConnectionState.CONNECTED -> "Connected (${runtime.protocol.label})"
                                        VpnGuardConnectionState.CONNECTING -> "Connecting (${runtime.protocol.label})…"
                                        VpnGuardConnectionState.DISCONNECTING -> "Disconnecting…"
                                        VpnGuardConnectionState.ERROR -> "Error"
                                        VpnGuardConnectionState.DISCONNECTED -> ""
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when (runtime.connectionState) {
                                        VpnGuardConnectionState.ERROR -> BlockedRed
                                        VpnGuardConnectionState.CONNECTED -> EmeraldPrimary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (runtime.activeProfileName.isNotBlank()) {
                                    Text(
                                        text = runtime.activeProfileName + if (runtime.endpoint.isNotBlank()) " • ${runtime.endpoint}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (runtime.errorMessage != null && runtime.connectionState == VpnGuardConnectionState.ERROR) {
                                    Text(
                                        text = runtime.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BlockedRed,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isConnected) {
                                    Text(
                                        text = "↓ ${formatDataBytes(runtime.rxBytes)} (${formatSpeedBytesPerSec(runtime.rxSpeedBytesPerSec)})  ↑ ${formatDataBytes(runtime.txBytes)} (${formatSpeedBytesPerSec(runtime.txSpeedBytesPerSec)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val scopeBadge = when (runtime.routingMode) {
                                        VpnGuardRoutingMode.WHOLE_SYSTEM -> "Whole System"
                                        VpnGuardRoutingMode.SELECTED_APPS -> "${runtime.routedPackagesCount} Selected App(s)"
                                        VpnGuardRoutingMode.EXCLUDE_APPS -> "All Except ${runtime.routedPackagesCount} App(s)"
                                    }
                                    Text(
                                        text = "Scope: $scopeBadge • Tunnel IP: ${runtime.tunnelAddresses.ifBlank { "Assigned" }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Active engine: ${runtime.protocol.label} • Profile: ${runtime.activeProfileName.ifBlank { "—" }} • Uptime: ${formatCountdownTimer((nowMillis - runtime.connectedSinceMs).coerceAtLeast(0L))}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isConnected && dpiBypassMode != DpiBypassMode.OFF) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = WarningAmber.copy(alpha = 0.10f),
                                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.30f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "DPI Bypass is temporarily paused because VPN is active. It will automatically resume when you disconnect VPN.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WarningAmber,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Firewall: ${if (isLocalFirewallActive) "Active" else "Inactive"} • DPI: ${if (dpiBypassMode != DpiBypassMode.OFF) "Paused (VPN active)" else "Disabled"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isLocalFirewallActive && !isConnected && !isConnecting) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = WifiAccent.copy(alpha = if (isDark) 0.16f else 0.10f),
                                        border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Android permits one active VPN service at a time — connecting a VPN tunnel will pause NetGate's local firewall TUN until you disconnect.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "saved_profiles_heading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp)
                            .padding(top = 2.dp)
                    ) {
                        Text(
                            text = "Saved Profiles",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Manage your saved connections, adjust routing rules (split-tunneling), and connect instantly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (state.profiles.isEmpty()) {
                    item(key = "empty_profiles") {
                        val emptyProfilePolicy = LocalAnimationPolicy.current
                        val emptyProfileProgress = rememberLifecycleMotionProgress(
                            active = emptyProfilePolicy.infiniteAnimationsEnabled,
                            durationMillis = 3600,
                            label = "vpn_empty_profiles_icon"
                        ).value
                        val emptyProfileTint = MaterialTheme.colorScheme.primary
                        FrostedSurface(
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                                    contentDescription = null,
                iconSize = 40.dp,
                                    primaryColor = MaterialTheme.colorScheme.primary, secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .size(40.dp)
                                        .drawWithContent {
                                            // Empty state: a neutral marker drifts around the shield, no VPN activity is implied.
                                            val center = Offset(size.width / 2f, size.height / 2f)
                                            val r = size.minDimension * 0.66f
                                            val angle = (emptyProfileProgress * 2f * Math.PI).toFloat()
                                            drawCircle(
                                                color = emptyProfileTint.copy(alpha = 0.50f),
                                                radius = 2.dp.toPx(),
                                                center = Offset(
                                                    center.x + r * kotlin.math.cos(angle),
                                                    center.y + r * kotlin.math.sin(angle)
                                                )
                                            )
                                            drawContent()
                                        }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No VPN Profiles Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Open Add Config for an instant free Cloudflare WARP profile, load a WireGuard .conf or OpenVPN .ovpn file, or connect directly in Server List.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(state.profiles, key = { it.id }) { profile ->
                        val isActiveProfile = runtime.activeProfileId == profile.id &&
                            (isConnected || isConnecting || isDisconnecting)
                        val isSelectedProfile = state.selectedProfileId == profile.id
                        VpnGuardProfileCard(
                            profile = profile,
                            isSelected = isSelectedProfile,
                            isActive = isActiveProfile,
                            isConnecting = isActiveProfile && isConnecting,
                            isDisconnecting = isDisconnecting,
                            onSelect = { onSelectProfile(profile.id) },
                            onConnect = { connectWithPermissionCheck(profile) },
                            onDisconnect = { onDisconnect(false) },
                            onChangeRoutingMode = { newMode ->
                                val nextPackages = when (newMode) {
                                    VpnGuardRoutingMode.WHOLE_SYSTEM -> emptySet()
                                    VpnGuardRoutingMode.SELECTED_APPS ->
                                        profile.targetPackages.ifEmpty { WireGuardConfigHelper.WHATSAPP_PACKAGES }
                                    VpnGuardRoutingMode.EXCLUDE_APPS ->
                                        profile.targetPackages
                                }
                                if (newMode == VpnGuardRoutingMode.EXCLUDE_APPS && nextPackages.isEmpty()) {
                                    appPickerProfile = profile.copy(routingMode = newMode)
                                } else {
                                    onUpdateProfileRouting(profile.id, newMode, nextPackages)
                                }
                            },
                            onOpenAppPicker = { appPickerProfile = profile },
                            onQuickWhatsAppPreset = {
                                onUpdateProfileRouting(
                                    profile.id,
                                    VpnGuardRoutingMode.SELECTED_APPS,
                                    WireGuardConfigHelper.WHATSAPP_PACKAGES
                                )
                            },
                            onApplySplitTunnelPreset = onApplySplitTunnelPreset,
                            onDownloadConf = {
                                val effective = if (profile.protocol == VpnGuardProtocol.OPENVPN) {
                                    OpenVpnConfigHelper.prepareRuntimeConfig(profile.rawConfig)
                                } else {
                                    WireGuardConfigHelper.buildEffectiveConfigText(
                                        profile.rawConfig,
                                        profile.routingMode,
                                        profile.targetPackages
                                    )
                                }
                                val safeName = profile.name
                                    .lowercase()
                                    .replace(Regex("[^a-z0-9_-]+"), "_")
                                    .trim('_')
                                    .ifEmpty {
                                        if (profile.protocol == VpnGuardProtocol.OPENVPN) "netgate_ovpn" else "netgate_wg"
                                    }
                                startExportConfig("$safeName.${profile.protocol.fileExtension}", effective)
                            },
                            onViewConf = { viewedConfigProfile = profile },
                            onDelete = { onDeleteProfile(profile.id) },
                            onEditCredentials = {
                                if (profile.protocol == VpnGuardProtocol.OPENVPN) {
                                    editingCredentialsProfile = profile
                                }
                            }
                        )
                    }
                }

                item(key = "about_vpn_hub") {
                    FrostedSurface(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("about_vpn_hub_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lamp),
                                    contentDescription = null,
                iconSize = 18.dp,
                                    primaryColor = MaterialTheme.colorScheme.primary, secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "About VPN",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "VPN is your central command for secure networking. It combines the speed of Cloudflare WARP for instant privacy, the flexibility of custom WireGuard & OpenVPN configs, and the power of VPNGate relays for accessing geo-restricted content. Use split-tunneling to choose exactly which apps route through the VPN without slowing down your whole device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            VpnHubMainTab.ADD_CONFIG -> {
                item(key = "wg_quick_actions") {
                    val addConfigPolicy = LocalAnimationPolicy.current
                    val addConfigProgress = rememberLifecycleMotionProgress(
                        active = addConfigPolicy.infiniteAnimationsEnabled,
                        durationMillis = if (state.isGeneratingWarp) 1200 else 3200,
                        label = "vpn_add_config_cloud_icon"
                    ).value
                    val addConfigNeutral = MaterialTheme.colorScheme.onSurfaceVariant
                    FrostedSurface(
                        shape = RoundedCornerShape(22.dp),
                        borderAccent = WifiAccent.copy(alpha = 0.50f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = WifiAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.40f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        IconsaxTwoToneIcon(
                                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cloud),
                                            contentDescription = null,
                iconSize = 22.dp,
                                            primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
                                            modifier = Modifier
                                                .size(22.dp)
                                                .drawWithContent {
                                                    if (state.isGeneratingWarp) {
                                                        // Live WARP registration: config packets rise into the cloud.
                                                        for (i in 0 until 2) {
                                                            val p = (addConfigProgress + i * 0.5f) % 1f
                                                            drawCircle(
                                                                color = WifiAccent.copy(alpha = (1f - p * 0.55f).coerceIn(0.2f, 0.95f)),
                                                                radius = 1.5.dp.toPx(),
                                                                center = Offset(
                                                                    size.width * (0.5f + (i - 0.5f) * 0.28f),
                                                                    size.height * (0.90f - 0.55f * p)
                                                                )
                                                            )
                                                        }
                                                    } else {
                                                        // Idle: a single neutral marker drifts around the cloud.
                                                        val angle = (addConfigProgress * 2f * Math.PI).toFloat()
                                                        val r = size.minDimension * 0.66f
                                                        drawCircle(
                                                            color = addConfigNeutral.copy(alpha = 0.45f),
                                                            radius = 1.3.dp.toPx(),
                                                            center = Offset(
                                                                size.width / 2f + r * kotlin.math.cos(angle),
                                                                size.height / 2f + r * kotlin.math.sin(angle)
                                                            )
                                                        )
                                                    }
                                                    drawContent()
                                                }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                    Text(
                                        text = "Load or Generate Profiles",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WifiAccent
                                    )
                                    Text(
                                        text = "Create a live Cloudflare WARP config, or import your own WireGuard (.conf) and OpenVPN (.ovpn) files to connect securely.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    onGenerateWarpProfile(
                                        "Cloudflare WARP",
                                        VpnGuardRoutingMode.WHOLE_SYSTEM,
                                        emptySet(),
                                        false
                                    )
                                },
                                enabled = !state.isGeneratingWarp,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("vpn_guard_generate_warp_button")
                            ) {
                                if (state.isGeneratingWarp) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (state.isGeneratingWarp) "Registering WARP…" else "Generate WARP .conf")
                            }

                            if (!state.warpError.isNullOrBlank()) {
                                Text(
                                    text = state.warpError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("vpn_guard_warp_error")
                                )
                            }

                            OutlinedButton(
                                onClick = { importFileLauncher.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("vpn_guard_import_conf_button")
                            ) {
                                Icon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_folder_open),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Load .conf / .ovpn File")
                            }

                            OutlinedButton(
                                onClick = { showPasteDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("vpn_guard_paste_conf_button")
                            ) {
                                Icon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clipboard),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Paste Config Text")
                            }

                            OutlinedButton(
                                onClick = { onGenerateKeypairTemplate("Custom WireGuard") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("vpn_guard_keypair_button")
                            ) {
                                Icon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("New Keypair .conf")
                            }
                        }
                    }
                }
            }

            VpnHubMainTab.SERVER_LIST -> {
                val activeServerSubTab = when (state.selectedSubTab) {
                    VpnGuardSubTab.RISEUP,
                    VpnGuardSubTab.PUBLIC_OPENVPN,
                    VpnGuardSubTab.PROVIDERS -> state.selectedSubTab
                    else -> VpnGuardSubTab.VPNGATE
                }

                item(key = "server_list_subtabs") {
                    val serverTabs = listOf(
                        VpnGuardSubTab.VPNGATE,
                        VpnGuardSubTab.RISEUP,
                        VpnGuardSubTab.PUBLIC_OPENVPN,
                        VpnGuardSubTab.PROVIDERS
                    )
                    GlassTabs(
                        items = serverTabs.map { tab ->
                            val label = when (tab) {
                                VpnGuardSubTab.VPNGATE -> if (state.vpnGateServers.isNotEmpty()) {
                                    "${tab.label} (${state.vpnGateServers.size})"
                                } else {
                                    tab.label
                                }
                                VpnGuardSubTab.RISEUP -> if (state.riseupServers.isNotEmpty()) {
                                    "${tab.label} (${state.riseupServers.size})"
                                } else {
                                    tab.label
                                }
                                VpnGuardSubTab.PUBLIC_OPENVPN -> if (state.publicOpenVpnServers.isNotEmpty()) {
                                    "${tab.label} (${state.publicOpenVpnServers.size})"
                                } else {
                                    tab.label
                                }
                                else -> tab.label
                            }
                            GlassTabItem(
                                label = label,
                                testTag = "vpn_guard_tab_${tab.name.lowercase()}",
                                showSelectedCheckmark = false
                            )
                        },
                        selectedIndex = serverTabs.indexOf(activeServerSubTab).coerceAtLeast(0),
                        onSelect = { index ->
                            val target = serverTabs[index]
                            lastServerSubTab = target
                            onSelectSubTab(target)
                        },
                        variant = GlassTabVariant.CHIP,
                        forceEqualWidth = false,
                        minScrollableTabWidth = 96.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                when (activeServerSubTab) {
                    VpnGuardSubTab.PROVIDERS -> {
                        item(key = "open_source_providers") {
                            OpenSourceProvidersSection(
                                isGeneratingWarp = state.isGeneratingWarp,
                                isFetchingRiseup = state.isFetchingRiseup,
                                isFetchingProton = state.isFetchingProton,
                                isFetchingCommunityOvpn = state.isFetchingCommunityOvpn,
                                warpError = state.warpError,
                                riseupFetchError = state.riseupFetchError,
                                protonFetchError = state.protonFetchError,
                                communityOvpnFetchError = state.communityOvpnFetchError,
                                onGenerateWarp = {
                                    onGenerateWarpProfile(
                                        "Cloudflare WARP",
                                        VpnGuardRoutingMode.WHOLE_SYSTEM,
                                        emptySet(),
                                        false
                                    )
                                },
                                onFetchRiseup = { onFetchRiseupVpn?.invoke() },
                                onFetchProton = { showProtonFetchDialog = true },
                                onFetchCommunityOvpn = { onFetchCommunityOvpn?.invoke() },
                                onImportConf = { importFileLauncher.launch(arrayOf("*/*")) },
                                onPasteConf = { showPasteDialog = true },
                                onOpenVpnGate = {
                                    lastServerSubTab = VpnGuardSubTab.VPNGATE
                                    onSelectSubTab(VpnGuardSubTab.VPNGATE)
                                },
                                onOpenUrl = { url -> openBrowserUrl(context, url, onNotifyMessage) }
                            )
                        }
                    }

                    VpnGuardSubTab.RISEUP -> {
                        remoteOpenVpnServerListItems(
                            tagPrefix = "riseup",
                            servers = state.riseupServers,
                            searchQuery = state.riseupSearchQuery,
                            searchPlaceholder = "Filter RiseupVPN gateways by city, country, or host…",
                            isLoading = state.isLoadingRiseup,
                            loadingMessage = "Fetching RiseupVPN gateways & anonymous LEAP certs…",
                            errorMessage = state.riseupError,
                            errorTitle = "Unable to reach RiseupVPN gateways",
                            serverLabel = "RiseupVPN",
                            isConnected = isConnected,
                            isConnecting = isConnecting,
                            isDisconnecting = isDisconnecting,
                            activeProfileId = runtime.activeProfileId,
                            activeServerIp = runtime.activeServerIp,
                            onSearchChange = onRiseupSearchChange,
                            onRefresh = { onRefreshRiseup(true) },
                            onConnectServer = { server ->
                                connectRemoteServerWithPermissionCheck(server, onConnectRiseupServer)
                            },
                            onDisconnect = { onDisconnect(false) },
                            onSaveServer = { server ->
                                val saveCallback = onSaveRiseupServer
                                if (saveCallback != null) {
                                    saveCallback(server)
                                } else {
                                    onImportWireGuardConfig(
                                        server.ovpnConfig,
                                        "${server.title}.ovpn",
                                        VpnGuardRoutingMode.WHOLE_SYSTEM,
                                        emptySet()
                                    )
                                }
                            },
                            onDownloadOvpn = { server ->
                                val safeName = server.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                startExportConfig("$safeName.ovpn", server.ovpnConfig)
                            },
                            onCopyOvpn = { server ->
                                copyToClipboard(context, server.title, server.ovpnConfig)
                                onNotifyMessage("Copied ${server.title} .ovpn config")
                            }
                        )
                    }

                    VpnGuardSubTab.PUBLIC_OPENVPN -> {
                        remoteOpenVpnServerListItems(
                            tagPrefix = "public_openvpn",
                            servers = state.publicOpenVpnServers,
                            searchQuery = state.publicOpenVpnSearchQuery,
                            searchPlaceholder = "Filter Public OpenVPN servers by country, host, or feed…",
                            isLoading = state.isLoadingPublicOpenVpn,
                            loadingMessage = "Fetching live Public OpenVPN feed…",
                            errorMessage = state.publicOpenVpnError,
                            errorTitle = "Unable to reach Public OpenVPN feeds",
                            serverLabel = "Public OpenVPN",
                            isConnected = isConnected,
                            isConnecting = isConnecting,
                            isDisconnecting = isDisconnecting,
                            activeProfileId = runtime.activeProfileId,
                            activeServerIp = runtime.activeServerIp,
                            onSearchChange = onPublicOpenVpnSearchChange,
                            onRefresh = { onRefreshPublicOpenVpn(true) },
                            onConnectServer = { server ->
                                connectRemoteServerWithPermissionCheck(server, onConnectPublicOpenVpnServer)
                            },
                            onDisconnect = { onDisconnect(false) },
                            onSaveServer = { server ->
                                val saveCallback = onSavePublicOpenVpnServer
                                if (saveCallback != null) {
                                    saveCallback(server)
                                } else {
                                    onImportWireGuardConfig(
                                        server.ovpnConfig,
                                        "${server.title}.ovpn",
                                        VpnGuardRoutingMode.WHOLE_SYSTEM,
                                        emptySet()
                                    )
                                }
                            },
                            onDownloadOvpn = { server ->
                                val safeName = server.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                startExportConfig("$safeName.ovpn", server.ovpnConfig)
                            },
                            onCopyOvpn = { server ->
                                copyToClipboard(context, server.title, server.ovpnConfig)
                                onNotifyMessage("Copied ${server.title} .ovpn config")
                            }
                        )
                    }

                    else -> {
                        item(key = "vpngate_controls") {
                            FrostedSurface(
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = state.vpnGateSearchQuery,
                                            onValueChange = onVpnGateSearchChange,
                                            singleLine = true,
                                            placeholder = {
                                                Text(
                                                    "Filter by country, IP, or operator…",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            leadingIcon = {
                                                val searchPolicy = LocalAnimationPolicy.current
                                                val searchProgress = rememberLifecycleMotionProgress(
                                                    active = searchPolicy.infiniteAnimationsEnabled,
                                                    durationMillis = if (state.isLoadingVpnGate) 1400 else 3000,
                                                    label = "vpngate_search_icon"
                                                ).value
                                                val vpnGateSearchAccent = MaterialTheme.colorScheme.primary
                                                IconsaxTwoToneIcon(
                                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                                                    contentDescription = null,
                                                    primaryColor = vpnGateSearchAccent,
                                                    secondaryColor = vpnGateSearchAccent.copy(alpha = 0.5f),
                                                    iconSize = 20.dp,
                                                    modifier = Modifier.drawWithContent {
                                                        val center = Offset(size.width / 2f, size.height / 2f)
                                                        val r = size.minDimension * 0.58f
                                                        if (state.isLoadingVpnGate) {
                                                            // Fetching servers: sweep arc travels around the search lens.
                                                            drawArc(
                                                                color = vpnGateSearchAccent.copy(alpha = 0.85f),
                                                                startAngle = searchProgress * 360f,
                                                                sweepAngle = 80f,
                                                                useCenter = false,
                                                                topLeft = Offset(center.x - r, center.y - r),
                                                                size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                                                                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                                                            )
                                                        } else if (state.vpnGateSearchQuery.isNotBlank()) {
                                                            // Active filter: small marker tracks beside the icon.
                                                            val x = size.width * (0.15f + 0.7f * ((searchProgress * 2f) % 1f))
                                                            drawCircle(
                                                                color = vpnGateSearchAccent.copy(alpha = 0.75f),
                                                                radius = 1.3.dp.toPx(),
                                                                center = Offset(x, size.height * 0.90f)
                                                            )
                                                        }
                                                        drawContent()
                                                    }
                                                )
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("vpngate_search_input")
                                        )
                                        FilledTonalIconButton(
                                            onClick = { onRefreshVpnGate(true) },
                                            enabled = !state.isLoadingVpnGate,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("vpngate_refresh_button")
                                        ) {
                                            if (state.isLoadingVpnGate) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                IconsaxTwoToneIcon(
                                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                                    contentDescription = "Refresh VPNGate servers",
                                                    primaryColor = MaterialTheme.colorScheme.onSurface,
                                                    secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                                    iconSize = 20.dp,
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    val sortModes = remember { VpnGateSortMode.entries }
                                    val sortTabItems = remember(sortModes) {
                                        sortModes.map { mode ->
                                            GlassTabItem(
                                                label = mode.label,
                                                showSelectedCheckmark = false
                                            )
                                        }
                                    }
                                    GlassTabs(
                                        items = sortTabItems,
                                        selectedIndex = sortModes.indexOf(state.vpnGateSortMode),
                                        onSelect = { index -> onVpnGateSortChange(sortModes[index]) },
                                        variant = GlassTabVariant.CHIP,
                                        forceEqualWidth = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        if (state.isLoadingVpnGate && state.vpnGateServers.isEmpty()) {
                            item(key = "vpngate_loading") {
                                FrostedSurface(
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text("Fetching live VPNGate server list via DoH-resilient transport…")
                                    }
                                }
                            }
                        } else if (state.vpnGateError != null && state.vpnGateServers.isEmpty()) {
                            item(key = "vpngate_error") {
                                FrostedSurface(
                                    shape = RoundedCornerShape(20.dp),
                                    borderAccent = BlockedRed,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "Unable to reach VPNGate feed",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BlockedRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = state.vpnGateError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        OutlinedButton(onClick = { onRefreshVpnGate(true) }) {
                                            Text("Retry Fetch")
                                        }
                                    }
                                }
                            }
                        } else if (state.vpnGateServers.isEmpty()) {
                            item(key = "vpngate_empty") {
                                FrostedSurface(
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vpngate_empty_state")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        VpnEmptyStatePublicIcon(modifier = Modifier.size(32.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = if (state.vpnGateSearchQuery.isNotBlank()) {
                                                "No VPNGate servers match your filter."
                                            } else {
                                                "No VPNGate servers available right now."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.vpnGateServers.take(80), key = { "${it.hostName}_${it.ip}" }) { server ->
                                val deterministicId = "vpngate_${server.hostName.ifBlank { server.ip }.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                                val matchesActive = (isConnected || isConnecting || isDisconnecting) &&
                                    (runtime.activeProfileId == deterministicId || runtime.activeServerIp == server.ip)
                                VpnGateServerCard(
                                    server = server,
                                    isActive = matchesActive,
                                    isConnecting = isConnecting && matchesActive,
                                    isDisconnecting = isDisconnecting,
                                    onConnectDirect = { connectVpnGateWithPermissionCheck(server) },
                                    onDisconnect = { onDisconnect(false) },
                                    onSaveProfile = {
                                        val saveCallback = onSaveVpnGateServer
                                        if (saveCallback != null) {
                                            saveCallback(server)
                                        } else {
                                            onImportWireGuardConfig(
                                                server.ovpnConfig,
                                                "${server.countryLong} (${server.ip}).ovpn",
                                                VpnGuardRoutingMode.WHOLE_SYSTEM,
                                                emptySet()
                                            )
                                        }
                                    },
                                    onDownloadOvpn = {
                                        val fileName = "vpngate_${server.countryShort.lowercase()}_${server.ip.replace('.', '_')}.ovpn"
                                        startExportConfig(fileName, server.ovpnConfig)
                                    },
                                    onCopyOvpn = {
                                        copyToClipboard(context, "VPNGate .ovpn (${server.countryLong})", server.ovpnConfig)
                                        onNotifyMessage("Copied ${server.countryLong} .ovpn config")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        PasteVpnConfigDialog(
            onDismiss = { showPasteDialog = false },
            onSave = { name, rawConf, routingMode, packages ->
                showPasteDialog = false
                onImportWireGuardConfig(rawConf, name, routingMode, packages)
            }
        )
    }

    if (showProtonFetchDialog) {
        ProtonFetchCredentialsDialog(
            onDismiss = { showProtonFetchDialog = false },
            onFetch = { username, password ->
                showProtonFetchDialog = false
                onFetchProtonVpn?.invoke(username, password)
            }
        )
    }

    viewedConfigProfile?.let { profile ->
        val effectiveText = if (profile.protocol == VpnGuardProtocol.OPENVPN) {
            OpenVpnConfigHelper.prepareRuntimeConfig(profile.rawConfig)
        } else {
            WireGuardConfigHelper.buildEffectiveConfigText(
                profile.rawConfig,
                profile.routingMode,
                profile.targetPackages
            )
        }
        FrostedAlertDialog(
            onDismissRequest = { viewedConfigProfile = null },
            title = { Text("${profile.name} (.${profile.protocol.fileExtension})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = effectiveText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyToClipboard(context, profile.name, effectiveText)
                        onNotifyMessage("Copied ${profile.protocol.label} .${profile.protocol.fileExtension} to clipboard")
                        viewedConfigProfile = null
                    }
                ) {
                    Text("Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewedConfigProfile = null }) {
                    Text("Close")
                }
            }
        )
    }

    editingCredentialsProfile?.takeIf { it.protocol == VpnGuardProtocol.OPENVPN }?.let { profile ->
        val initial = OpenVpnConfigHelper.extractCredentials(profile.rawConfig)
        var username by remember(editingCredentialsProfile) { mutableStateOf(initial.first) }
        var password by remember(editingCredentialsProfile) { mutableStateOf(initial.second) }
        FrostedAlertDialog(
            onDismissRequest = { editingCredentialsProfile = null },
            title = { Text("Edit Credentials — ${profile.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateProfileCredentials(profile.id, username, password)
                    editingCredentialsProfile = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingCredentialsProfile = null }) { Text("Cancel") }
            }
        )
    }

    appPickerProfile?.let { profile ->
        SplitTunnelAppPickerSheet(
            profile = profile,
            allApps = allManagedApps,
            loadIcon = loadIcon,
            onDismiss = { appPickerProfile = null },
            onSave = { mode, selectedSet ->
                appPickerProfile = null
                onUpdateProfileRouting(profile.id, mode, selectedSet)
            }
        )
    }
}

@Composable
private fun VpnEmptyStatePublicIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val policy = LocalAnimationPolicy.current
    val progress = rememberLifecycleMotionProgress(
        active = policy.infiniteAnimationsEnabled,
        durationMillis = 3600,
        label = "vpn_empty_public_icon"
    ).value
    IconsaxTwoToneIcon(
        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
        contentDescription = null,
        primaryColor = tint,
        secondaryColor = tint.copy(alpha = 0.5f),
        iconSize = 32.dp,
        modifier = modifier.drawWithContent {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.64f
            val angle = (progress * 2f * Math.PI).toFloat()
            drawCircle(
                color = tint.copy(alpha = 0.45f),
                radius = 1.6.dp.toPx(),
                center = Offset(
                    center.x + r * kotlin.math.cos(angle),
                    center.y + r * kotlin.math.sin(angle)
                )
            )
            drawContent()
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VpnGuardProfileCard(
    profile: VpnGuardProfile,
    isSelected: Boolean,
    isActive: Boolean,
    isConnecting: Boolean,
    isDisconnecting: Boolean = false,
    onSelect: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onChangeRoutingMode: (VpnGuardRoutingMode) -> Unit,
    onOpenAppPicker: () -> Unit,
    onQuickWhatsAppPreset: () -> Unit,
    onApplySplitTunnelPreset: ((String, SplitTunnelPreset) -> Unit)? = null,
    onDownloadConf: () -> Unit,
    onViewConf: () -> Unit,
    onDelete: () -> Unit,
    onEditCredentials: () -> Unit = {}
) {
    val isDark = LocalIsDarkTheme.current
    val providerAccent = profile.providerType.accentColor()
    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = providerAccent.copy(
            alpha = when {
                isActive -> 0.95f
                isSelected -> 0.75f
                else -> 0.40f
            }
        ),
        enableBackdropBlur = true,
        publishDiagnostics = false,
        pressFeedback = true,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("vpn_guard_profile_${profile.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = providerAccent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, providerAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val profilePolicy = LocalAnimationPolicy.current
                        val profileProgress = rememberLifecycleMotionProgress(
                            active = profilePolicy.infiniteAnimationsEnabled,
                            durationMillis = if (isConnecting || isDisconnecting) 1100 else if (isActive) 1500 else 3200,
                            label = "vpn_guard_profile_icon"
                        ).value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension / 2f * 0.72f
                            // Static tunnel ring keeps the badge shape; movement shows the live state.
                            drawCircle(
                                color = providerAccent.copy(alpha = if (isActive) 0.45f else 0.22f),
                                radius = radius * 0.7f,
                                center = center,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (isActive) 1.6.dp.toPx() else 1.2.dp.toPx())
                            )
                            if (isConnecting || isDisconnecting) {
                                val sweepStart = profileProgress * 360f
                                drawArc(
                                    color = providerAccent.copy(alpha = 0.90f),
                                    startAngle = sweepStart - 35f,
                                    sweepAngle = 70f,
                                    useCenter = false,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 2.dp.toPx(),
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                                    ),
                                    topLeft = Offset(center.x - radius, center.y - radius),
                                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                                )
                            } else {
                                // A packet dot travels around the ring; active profiles move faster and brighter.
                                val angle = (profileProgress * 2f * Math.PI).toFloat()
                                val orbitR = radius * 0.82f
                                drawCircle(
                                    color = providerAccent.copy(alpha = if (isActive) 0.95f else if (isSelected) 0.70f else 0.40f),
                                    radius = (if (isActive) 2.4.dp else 1.9.dp).toPx(),
                                    center = Offset(
                                        center.x + orbitR * kotlin.math.cos(angle),
                                        center.y + orbitR * kotlin.math.sin(angle)
                                    )
                                )
                            }
                        }
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                            contentDescription = null,
                iconSize = 22.dp,
                            primaryColor = providerAccent, secondaryColor = providerAccent.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    // Name on its own line; the provider badge never wraps (it used to squeeze into
                    // "VP / NG / ate" next to long names).
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = providerAccent.copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = profile.providerType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = providerAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${profile.endpointHost.ifBlank { "No endpoint" }} • DNS ${profile.dnsServers} • MTU ${profile.mtu}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (KeystoreSecretBox.isUnreadable(profile.rawConfig)) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Credentials unavailable — re-import this profile",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (profile.protocol == VpnGuardProtocol.OPENVPN) {
                    IconButton(onClick = onEditCredentials) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_edit),
                            contentDescription = "Edit credentials ${profile.name}",
                iconSize = 24.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                        contentDescription = "Delete profile ${profile.name}",
                iconSize = 24.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Routing Scope",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))

            val routingModes = VpnGuardRoutingMode.entries
            GlassTabs(
                items = routingModes.map { mode ->
                    val suffix = if (mode != VpnGuardRoutingMode.WHOLE_SYSTEM && profile.routingMode == mode) {
                        " (${profile.targetPackages.size})"
                    } else {
                        ""
                    }
                    GlassTabItem(label = mode.title + suffix)
                },
                selectedIndex = routingModes.indexOf(profile.routingMode),
                onSelect = { index -> onChangeRoutingMode(routingModes[index]) },
                variant = GlassTabVariant.CHIP,
                minScrollableTabWidth = 100.dp,
                modifier = Modifier.fillMaxWidth()
            )

            onApplySplitTunnelPreset?.let { applyPreset ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Quick split-tunnel presets",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                val presets = SplitTunnelPreset.entries
                // One swipeable line with full labels.
                GlassTabs(
                    items = presets.map { preset ->
                        GlassTabItem(label = preset.title)
                    },
                    selectedIndex = -1,
                    onSelect = { index -> applyPreset(profile.id, presets[index]) },
                    variant = GlassTabVariant.CHIP,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (profile.routingMode != VpnGuardRoutingMode.WHOLE_SYSTEM) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenAppPicker,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Apps (${profile.targetPackages.size})")
                    }
                    if (profile.routingMode == VpnGuardRoutingMode.SELECTED_APPS) {
                        OutlinedButton(
                            onClick = onQuickWhatsAppPreset,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("WhatsApp & Calls Preset")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { if (isActive) onDisconnect() else onConnect() },
                    enabled = !isConnecting && !isDisconnecting,
                    colors = if (isActive) {
                        ButtonDefaults.buttonColors(containerColor = BlockedRed)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vpn_guard_profile_connect_${profile.id}")
                ) {
                    IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_toggle_on), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            isDisconnecting && isActive -> "Disconnecting…"
                            isConnecting -> "Connecting…"
                            isActive -> "Disconnect"
                            else -> "Connect"
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onDownloadConf,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.weight(1.2f)
                ) {
                    IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_import), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Download .${profile.protocol.fileExtension}",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onViewConf,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(0.8f)
                ) {
                    IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "View",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun VpnGateServerCard(
    server: VpnGateServer,
    isActive: Boolean,
    isConnecting: Boolean,
    isDisconnecting: Boolean = false,
    onConnectDirect: () -> Unit,
    onDisconnect: () -> Unit,
    onSaveProfile: () -> Unit,
    onDownloadOvpn: () -> Unit,
    onCopyOvpn: () -> Unit
) {
    // Accent follows the country flag (Japan = red, Saudi Arabia = green, ...); active servers are green.
    val flagAccent = countryAccent(server.countryShort) ?: countryAccent(server.countryLong)
    val serverAccent = when {
        isActive -> EmeraldPrimary
        else -> flagAccent ?: MaterialTheme.colorScheme.primary
    }
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = serverAccent.copy(alpha = if (isActive) 0.9f else 0.55f),
        enableBackdropBlur = true,
        publishDiagnostics = false,
        pressFeedback = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = server.countryFlag,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = server.countryLong,
                    style = MaterialTheme.typography.titleMedium,
                    color = serverAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldPrimary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (server.pingMs > 0) "${server.pingMs} ms" else "Ping N/A",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "${server.ip} • ${server.hostName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "Speed: ${server.speedMbpsText} • Sessions: ${server.numVpnSessions} • ${server.operatorName.ifBlank { "Academic Volunteer" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { if (isActive) onDisconnect() else onConnectDirect() },
                    enabled = !isConnecting && !isDisconnecting,
                    colors = if (isActive) {
                        ButtonDefaults.buttonColors(containerColor = BlockedRed)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("vpngate_connect_${server.ip}")
                ) {
                    if (isConnecting || (isDisconnecting && isActive)) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            ImageVector.vectorResource(id = IconsaxR.drawable.twotone_logout),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = when {
                            isDisconnecting && isActive -> "Disconnecting…"
                            isConnecting -> "Connecting…"
                            isActive -> "Disconnect"
                            else -> "Connect"
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onSaveProfile,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_bookmark), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Save",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onDownloadOvpn,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(
                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_document_download),
                        contentDescription = "Download .ovpn",
                        modifier = Modifier.size(17.dp)
                    )
                }

                OutlinedButton(
                    onClick = onCopyOvpn,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(
                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                        contentDescription = "Copy .ovpn",
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.remoteOpenVpnServerListItems(
    tagPrefix: String,
    servers: List<RemoteVpnServer>,
    searchQuery: String,
    searchPlaceholder: String,
    isLoading: Boolean,
    loadingMessage: String,
    errorMessage: String?,
    errorTitle: String,
    serverLabel: String,
    isConnected: Boolean,
    isConnecting: Boolean,
    isDisconnecting: Boolean,
    activeProfileId: String?,
    activeServerIp: String,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onConnectServer: (RemoteVpnServer) -> Unit,
    onDisconnect: () -> Unit,
    onSaveServer: (RemoteVpnServer) -> Unit,
    onDownloadOvpn: (RemoteVpnServer) -> Unit,
    onCopyOvpn: (RemoteVpnServer) -> Unit
) {
    item(key = "${tagPrefix}_controls") {
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            searchPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        val remoteSearchPolicy = LocalAnimationPolicy.current
                        val remoteSearchProgress = rememberLifecycleMotionProgress(
                            active = remoteSearchPolicy.infiniteAnimationsEnabled,
                            durationMillis = if (isLoading) 1400 else 3000,
                            label = "remote_vpn_search_icon"
                        ).value
                        val remoteSearchAccent = MaterialTheme.colorScheme.primary
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                            contentDescription = null,
                            modifier = Modifier.drawWithContent {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val r = size.minDimension * 0.58f
                                if (isLoading) {
                                    drawArc(
                                        color = remoteSearchAccent.copy(alpha = 0.85f),
                                        startAngle = remoteSearchProgress * 360f,
                                        sweepAngle = 80f,
                                        useCenter = false,
                                        topLeft = Offset(center.x - r, center.y - r),
                                        size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                } else if (searchQuery.isNotBlank()) {
                                    val x = size.width * (0.15f + 0.7f * ((remoteSearchProgress * 2f) % 1f))
                                    drawCircle(
                                        color = remoteSearchAccent.copy(alpha = 0.75f),
                                        radius = 1.3.dp.toPx(),
                                        center = Offset(x, size.height * 0.90f)
                                    )
                                }
                                drawContent()
                            }
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}_search_input")
                )
                FilledTonalIconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${tagPrefix}_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                            contentDescription = "Refresh servers"
                        )
                    }
                }
            }
        }
    }

    if (isLoading && servers.isEmpty()) {
        item(key = "${tagPrefix}_loading") {
            FrostedSurface(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(loadingMessage)
                }
            }
        }
    } else if (errorMessage != null && servers.isEmpty()) {
        item(key = "${tagPrefix}_error") {
            FrostedSurface(
                shape = RoundedCornerShape(20.dp),
                borderAccent = BlockedRed,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = errorTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = BlockedRed,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = onRefresh) {
                        Text("Retry Fetch")
                    }
                }
            }
        }
    } else if (servers.isEmpty()) {
        item(key = "${tagPrefix}_empty") {
            FrostedSurface(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_empty_state")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    VpnEmptyStatePublicIcon(modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) {
                            "No $serverLabel servers match your filter."
                        } else {
                            "No $serverLabel servers available right now."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        items(servers.take(80), key = { it.id }) { server ->
            val remoteIpPart = server.endpointSummary.substringBefore(':')
            val matchesActive = (isConnected || isConnecting || isDisconnecting) &&
                (activeProfileId == server.id || (remoteIpPart.isNotBlank() && activeServerIp == remoteIpPart))
            RemoteVpnServerCard(
                server = server,
                isActive = matchesActive,
                isConnecting = isConnecting && matchesActive,
                isDisconnecting = isDisconnecting,
                onConnectDirect = { onConnectServer(server) },
                onDisconnect = onDisconnect,
                onSaveProfile = { onSaveServer(server) },
                onDownloadOvpn = { onDownloadOvpn(server) },
                onCopyOvpn = { onCopyOvpn(server) }
            )
        }
    }
}

@Composable
private fun RemoteVpnServerCard(
    server: RemoteVpnServer,
    isActive: Boolean,
    isConnecting: Boolean,
    isDisconnecting: Boolean = false,
    onConnectDirect: () -> Unit,
    onDisconnect: () -> Unit,
    onSaveProfile: () -> Unit,
    onDownloadOvpn: () -> Unit,
    onCopyOvpn: () -> Unit
) {
    val flagAccent = countryAccent(server.countryShort)
    val providerAccent = server.providerType.accentColor()
    val serverAccent = when {
        isActive -> EmeraldPrimary
        else -> flagAccent ?: providerAccent
    }
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = serverAccent.copy(alpha = if (isActive) 0.9f else 0.55f),
        enableBackdropBlur = true,
        publishDiagnostics = false,
        pressFeedback = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = server.countryFlag,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = server.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = serverAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = serverAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = server.badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = serverAccent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = server.endpointSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = server.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { if (isActive) onDisconnect() else onConnectDirect() },
                    enabled = !isConnecting && !isDisconnecting,
                    colors = if (isActive) {
                        ButtonDefaults.buttonColors(containerColor = BlockedRed)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("remote_connect_${server.id}")
                ) {
                    if (isConnecting || (isDisconnecting && isActive)) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            ImageVector.vectorResource(id = IconsaxR.drawable.twotone_logout),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = when {
                            isDisconnecting && isActive -> "Disconnecting…"
                            isConnecting -> "Connecting…"
                            isActive -> "Disconnect"
                            else -> "Connect"
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onSaveProfile,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_save_${server.id}")
                ) {
                    IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_bookmark), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Save",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onDownloadOvpn,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(
                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_document_download),
                        contentDescription = "Download .ovpn",
                        modifier = Modifier.size(17.dp)
                    )
                }

                OutlinedButton(
                    onClick = onCopyOvpn,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(
                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                        contentDescription = "Copy .ovpn",
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenSourceProvidersSection(
    isGeneratingWarp: Boolean,
    isFetchingRiseup: Boolean,
    isFetchingProton: Boolean,
    isFetchingCommunityOvpn: Boolean,
    warpError: String? = null,
    riseupFetchError: String? = null,
    protonFetchError: String? = null,
    communityOvpnFetchError: String? = null,
    onGenerateWarp: () -> Unit,
    onFetchRiseup: () -> Unit,
    onFetchProton: () -> Unit,
    onFetchCommunityOvpn: () -> Unit,
    onImportConf: () -> Unit,
    onPasteConf: () -> Unit,
    onOpenVpnGate: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ProviderGuideCard(
            title = "Cloudflare WARP (WireGuard Engine)",
            badge = "Built-In • Free",
            description = "Registers a live Curve25519 key directly with Cloudflare WARP, generates a genuine WireGuard .conf file you can download or connect inside NetGate with WhatsApp-only or Whole-System split tunneling.",
            primaryLabel = if (isGeneratingWarp) "Registering WARP…" else "Generate WARP .conf",
            isPrimaryLoading = isGeneratingWarp,
            errorMessage = warpError,
            errorTestTag = "provider_warp_error",
            onPrimaryClick = onGenerateWarp,
            accent = VpnGuardProviderType.CLOUDFLARE_WARP.accentColor()
        )

        ProviderGuideCard(
            title = "RiseupVPN (LEAP OpenVPN • No Account)",
            badge = "OpenVPN • Auto-Fetch",
            description = "Automatically fetches anonymous LEAP client certificates and live RiseupVPN gateways, building ready-to-connect OpenVPN3 profiles directly in NetGate.",
            primaryLabel = if (isFetchingRiseup) "Fetching RiseupVPN…" else "Auto-Fetch RiseupVPN",
            secondaryLabel = "Browse RiseupVPN",
            isPrimaryLoading = isFetchingRiseup,
            errorMessage = riseupFetchError,
            errorTestTag = "provider_riseup_error",
            primaryTestTag = "provider_fetch_riseup_button",
            onPrimaryClick = onFetchRiseup,
            onSecondaryClick = { onOpenUrl("https://riseup.net/en/vpn") },
            accent = VpnGuardProviderType.RISEUP_VPN.accentColor()
        )

        ProviderGuideCard(
            title = "Proton VPN (Open-Source • Free Tier)",
            badge = "OpenVPN • Auto-Fetch",
            description = "Auto-fetches community-mirrored Proton Free .ovpn configs (with optional OpenVPN/IKEv2 credentials from account.protonvpn.com) or lets you open the Proton download portal.",
            primaryLabel = if (isFetchingProton) "Fetching Proton Free…" else "Auto-Fetch Proton Free",
            secondaryLabel = "Proton Portal",
            isPrimaryLoading = isFetchingProton,
            errorMessage = protonFetchError,
            errorTestTag = "provider_proton_error",
            primaryTestTag = "provider_fetch_proton_button",
            onPrimaryClick = onFetchProton,
            onSecondaryClick = { onOpenUrl("https://account.protonvpn.com/downloads") },
            accent = VpnGuardProviderType.PROTON_VPN.accentColor()
        )

        ProviderGuideCard(
            title = "VPNGate Academic Relays (University of Tsukuba)",
            badge = "OpenVPN • Direct Connect",
            description = "Open-source academic volunteer VPN network with live ping, speed, and Base64 .ovpn configs that connect directly inside NetGate via OpenVPN3.",
            primaryLabel = "Connect VPNGate Live",
            secondaryLabel = "Load .ovpn File",
            onPrimaryClick = onOpenVpnGate,
            onSecondaryClick = onImportConf,
            accent = VpnGuardProviderType.VPNGATE.accentColor()
        )

        ProviderGuideCard(
            title = "Public OpenVPN Feeds (auto-ovpn & Mirrors)",
            badge = "OpenVPN • Auto-Fetch",
            description = "Automatically fetches verified open-source public .ovpn server profiles from community mirrors and saves them into Quick Connect.",
            primaryLabel = if (isFetchingCommunityOvpn) "Fetching Free .ovpn…" else "Auto-Fetch Free .ovpn",
            secondaryLabel = "Load .ovpn File",
            isPrimaryLoading = isFetchingCommunityOvpn,
            errorMessage = communityOvpnFetchError,
            errorTestTag = "provider_community_error",
            primaryTestTag = "provider_fetch_community_button",
            onPrimaryClick = onFetchCommunityOvpn,
            onSecondaryClick = onImportConf,
            accent = VpnGuardProviderType.MULLVAD_OR_OTHER.accentColor()
        )

        ProviderGuideCard(
            title = "Windscribe / Mullvad / Self-Hosted wg-easy",
            badge = "Open-Source",
            description = "Any standard WireGuard (.conf) or OpenVPN (.ovpn) config from Mullvad, IVPN, Windscribe, or your own VPS loads directly into NetGate VPN.",
            primaryLabel = "Paste Config Text",
            secondaryLabel = "Load .conf / .ovpn",
            onPrimaryClick = onPasteConf,
            onSecondaryClick = onImportConf,
            accent = VpnGuardProviderType.WINDSCRIBE.accentColor()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderGuideCard(
    title: String,
    badge: String,
    description: String,
    primaryLabel: String,
    secondaryLabel: String? = null,
    isPrimaryLoading: Boolean = false,
    errorMessage: String? = null,
    errorTestTag: String? = null,
    primaryTestTag: String? = null,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: (() -> Unit)? = null,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val guidePolicy = LocalAnimationPolicy.current
                        val guideProgress = rememberLifecycleMotionProgress(
                            active = guidePolicy.infiniteAnimationsEnabled,
                            durationMillis = if (isPrimaryLoading) 1100 else 3400,
                            label = "provider_guide_icon"
                        ).value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension / 2f * 0.72f
                            drawCircle(
                                color = accent.copy(alpha = if (isPrimaryLoading) 0.48f else 0.24f),
                                radius = radius * 0.66f,
                                center = center,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                            )
                            if (isPrimaryLoading) {
                                // Live fetch: scan arc rotates around the provider shield.
                                val sweepStart = guideProgress * 360f
                                drawArc(
                                    color = accent.copy(alpha = 0.90f),
                                    startAngle = sweepStart - 30f,
                                    sweepAngle = 60f,
                                    useCenter = false,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 2.dp.toPx(),
                                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                                    ),
                                    topLeft = Offset(center.x - radius, center.y - radius),
                                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                                )
                            } else {
                                // Idle provider: a small marker orbits the shield ring.
                                val angle = (guideProgress * 2f * Math.PI).toFloat()
                                val orbitR = radius * 0.80f
                                drawCircle(
                                    color = accent.copy(alpha = 0.65f),
                                    radius = 1.8.dp.toPx(),
                                    center = Offset(
                                        center.x + orbitR * kotlin.math.cos(angle),
                                        center.y + orbitR * kotlin.math.sin(angle)
                                    )
                                )
                            }
                        }
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                            contentDescription = null,
                iconSize = 20.dp,
                            primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.20f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilledTonalButton(
                    onClick = onPrimaryClick,
                    enabled = !isPrimaryLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = if (primaryTestTag != null) Modifier.testTag(primaryTestTag) else Modifier
                ) {
                    if (isPrimaryLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(primaryLabel)
                }
                if (secondaryLabel != null && onSecondaryClick != null) {
                    OutlinedButton(onClick = onSecondaryClick, shape = RoundedCornerShape(12.dp)) {
                        Text(secondaryLabel)
                    }
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = if (errorTestTag != null) Modifier.testTag(errorTestTag) else Modifier
                )
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PasteVpnConfigDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, VpnGuardRoutingMode, Set<String>) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var rawText by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var routingMode by remember { mutableStateOf(VpnGuardRoutingMode.WHOLE_SYSTEM) }
    var whatsappOnly by rememberSaveable { mutableStateOf(false) }

    val isOpenVpn = remember(rawText) { OpenVpnConfigHelper.looksLikeOpenVpnConfig(rawText) }
    val needsCredentials = remember(rawText, isOpenVpn) {
        isOpenVpn && OpenVpnConfigHelper.requiresAuthUserPass(rawText)
    }

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isOpenVpn) "Paste OpenVPN (.ovpn)" else "Paste WireGuard / OpenVPN"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("WireGuard (.conf) or OpenVPN (.ovpn)") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
                if (needsCredentials) {
                    Text(
                        text = "Detected auth-user-pass in .ovpn — add credentials if required by server:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            whatsappOnly = !whatsappOnly
                            routingMode = if (whatsappOnly) {
                                VpnGuardRoutingMode.SELECTED_APPS
                            } else {
                                VpnGuardRoutingMode.WHOLE_SYSTEM
                            }
                        }
                ) {
                    val whatsappOnlyLabel = stringResource(R.string.cd_whatsapp_only)
                    Checkbox(
                        checked = whatsappOnly,
                        onCheckedChange = { checked ->
                            whatsappOnly = checked
                            routingMode = if (checked) {
                                VpnGuardRoutingMode.SELECTED_APPS
                            } else {
                                VpnGuardRoutingMode.WHOLE_SYSTEM
                            }
                        },
                        modifier = Modifier.semantics { contentDescription = whatsappOnlyLabel }
                    )
                    Text(
                        text = "Route WhatsApp & Business Calls Only",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pkgs = if (whatsappOnly) WireGuardConfigHelper.WHATSAPP_PACKAGES else emptySet()
                    val finalText = if (isOpenVpn && (username.isNotBlank() || password.isNotEmpty())) {
                        OpenVpnConfigHelper.embedCredentialsMetadata(rawText, username, password)
                    } else {
                        rawText
                    }
                    onSave(name, finalText, routingMode, pkgs)
                },
                enabled = rawText.isNotBlank()
            ) {
                Text("Import Profile")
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
private fun ProtonFetchCredentialsDialog(
    onDismiss: () -> Unit,
    onFetch: (String, String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto-Fetch Proton Free (.ovpn)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Proton Free OpenVPN servers require your dedicated OpenVPN/IKEv2 username & password (found under Account at account.protonvpn.com). You can enter them now or leave blank to download the .ovpn profiles first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("OpenVPN Username (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("OpenVPN Password (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onFetch(username.trim(), password) },
                modifier = Modifier.testTag("proton_fetch_confirm_button")
            ) {
                Text("Fetch Free .ovpn")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SplitTunnelAppPickerSheet(
    profile: VpnGuardProfile,
    allApps: List<ManagedApp>,
    loadIcon: suspend (String) -> ImageBitmap?,
    onDismiss: () -> Unit,
    onSave: (VpnGuardRoutingMode, Set<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPackages by remember(profile.id) { mutableStateOf(profile.targetPackages) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var currentMode by remember(profile.id) {
        mutableStateOf(
            if (profile.routingMode == VpnGuardRoutingMode.WHOLE_SYSTEM) {
                VpnGuardRoutingMode.SELECTED_APPS
            } else {
                profile.routingMode
            }
        )
    }

    val filteredApps = remember(allApps, searchQuery, selectedPackages) {
        val q = searchQuery.trim().lowercase()
        allApps
            .filter {
                q.isEmpty() ||
                    it.appName.lowercase().contains(q) ||
                    it.packageName.lowercase().contains(q)
            }
            .sortedWith(
                compareByDescending<ManagedApp> { it.packageName in selectedPackages }
                    .thenBy { it.isSystemApp }
                    .thenBy { it.appName.lowercase() }
            )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp)
            ) {
                FrostedSheetDragHandle()
            Text(
                text = "Split-Tunnel Apps (${profile.name})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            val pickerModes = listOf(
                VpnGuardRoutingMode.SELECTED_APPS to "Only Selected Apps Use VPN",
                VpnGuardRoutingMode.EXCLUDE_APPS to "Bypass Selected Apps"
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassChipFlowGroup(
                    items = pickerModes.map { (_, title) -> GlassTabItem(label = title) },
                    selectedIndex = pickerModes.indexOfFirst { it.first == currentMode }.takeIf { it >= 0 },
                    onSelect = { index -> currentMode = pickerModes[index].first },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        currentMode = VpnGuardRoutingMode.SELECTED_APPS
                        selectedPackages = selectedPackages + WireGuardConfigHelper.WHATSAPP_PACKAGES
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("+ WhatsApp")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps…") },
                singleLine = true,
                leadingIcon = { IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal), contentDescription = null, primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), iconSize = 20.dp) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    var iconBitmap by remember(app.packageName) { mutableStateOf<ImageBitmap?>(null) }
                    LaunchedEffect(app.packageName) {
                        iconBitmap = loadIcon(app.packageName)
                    }
                    val checked = app.packageName in selectedPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedPackages = if (checked) {
                                    selectedPackages - app.packageName
                                } else {
                                    selectedPackages + app.packageName
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap!!,
                                contentDescription = app.appName,
                                modifier = Modifier.size(32.dp)
                            )
                        } else {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1),
                                contentDescription = app.appName,
                                primaryColor = MaterialTheme.colorScheme.onSurface,
                                secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                iconSize = 32.dp,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val appSelectLabel = stringResource(R.string.cd_select_app, app.appName)
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isNowChecked ->
                                selectedPackages = if (isNowChecked) {
                                    selectedPackages + app.packageName
                                } else {
                                    selectedPackages - app.packageName
                                }
                            },
                            modifier = Modifier.semantics { contentDescription = appSelectLabel }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onSave(currentMode, selectedPackages) },
                    enabled = selectedPackages.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply (${selectedPackages.size})")
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

private fun openBrowserUrl(
    context: Context,
    url: String,
    onMessage: (String) -> Unit
) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        onMessage("Unable to open $url")
    }
}
