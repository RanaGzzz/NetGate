package com.aistudio.netgate.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.AppIconStyle
import com.aistudio.netgate.data.model.AppUpdateStatus
import com.aistudio.netgate.data.model.AppUpdateUiState
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.BackupUiState
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HapticFeedbackStrength
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.security.BiometricAreaSettings
import com.aistudio.netgate.security.BiometricLockController
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import io.eyram.iconsax.R as IconsaxR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirewallSettingsSheet(
    preferences: FirewallPreferencesState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onThemeStyleChange: (NetGateThemeStyle) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit,
    onBlurStyleChange: (BlurEngineStyle) -> Unit,
    onBlurIntensityChange: (Float) -> Unit = {},
    onToggleBlurAnimation: (Boolean) -> Unit,
    onVisualPerformancePriorityChange: (VisualPerformancePriority) -> Unit = {},
    onOpenBackgroundAnimation: () -> Unit = {},
    onBackgroundAnimationChange: (BackgroundAnimationStyle) -> Unit = {},
    onAppIconChange: (AppIconStyle) -> Unit = {},
    onToggleHapticsEnabled: (Boolean) -> Unit = {},
    onHapticStrengthChange: (HapticFeedbackStrength) -> Unit = {},
    onToggleNavHaptics: (Boolean) -> Unit = {},
    onToggleControlsHaptics: (Boolean) -> Unit = {},
    onToggleAlertsHaptics: (Boolean) -> Unit = {},
    onToggleCardTouchHaptics: (Boolean) -> Unit = {},
    onReplayStartupAnimation: () -> Unit = {},
    onToggleShowSystemApps: (Boolean) -> Unit,
    onToggleShowOfflineApps: (Boolean) -> Unit,
    onToggleStatusBarSpeed: (Boolean) -> Unit,
    onToggleDeepMonitor: (Boolean) -> Unit,
    onToggleFirewallPriority: (Boolean) -> Unit = {},
    onToggleExcludeFromRecents: (Boolean) -> Unit = {},
    onSelectStatusBarStyle: (StatusBarSpeedStyle) -> Unit = {},
    onToggleShowDailyUsage: (Boolean) -> Unit = {},
    onToggleLowPowerMode: (Boolean) -> Unit = {},
    onToggleIncludeBetaUpdates: (Boolean) -> Unit = {},
    appUpdateState: AppUpdateUiState = AppUpdateUiState(
        currentVersionName = BuildConfig.VERSION_NAME,
        currentVersionCode = BuildConfig.VERSION_CODE
    ),
    vpnDpiLogsCount: Int = 0,
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onOpenAdvancedProtection: () -> Unit = {},
    advancedPreferences: AdvancedPreferencesState = AdvancedPreferencesState(),
    currentWifiSsid: String? = null,
    onToggleAutoReconnect: (Boolean) -> Unit = {},
    onToggleAutoVpnUnknownWifi: (Boolean) -> Unit = {},
    onSetWifiTrusted: (String, Boolean) -> Unit = { _, _ -> },
    onOpenChangelog: () -> Unit = {},
    onOpenVpnDpiLogs: () -> Unit = {},
    onExportSettings: (Uri) -> Unit = {},
    onImportSettings: (Uri) -> Unit = {},
    backupState: BackupUiState = BackupUiState(),
    onExportBackup: (String) -> Unit = {},
    onImportBackup: (String, String) -> Unit = { _, _ -> },
    onClearBackupState: () -> Unit = {},
    onOpenSecurityAudit: () -> Unit = {},
    onOpenSelfTest: () -> Unit = {},
    onShareDiagnostics: () -> Unit = {},
    selfTestScheduleEnabled: Boolean = false,
    onSelfTestScheduleToggle: (Boolean) -> Unit = {},
    onClearAllRules: () -> Unit,
    onAppLockChanged: (Boolean) -> Unit = {},
    isFirewallActive: Boolean = false,
    isTunnelActive: Boolean = false,
    tunnelMode: FirewallTunnelMode? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val bottomNavConfig by BottomNavConfigManager.configFlow.collectAsState()
    var localProfile by remember { mutableStateOf(SettingsLocalProfileStore.load(context)) }
    var showProfileDialog by remember { mutableStateOf(false) }
    val deviceModel = remember { SettingsLocalProfileStore.deviceModelLabel() }

    var selectedTab by rememberSaveable { mutableStateOf(SettingsCategoryTab.VISUAL) }
    var showAboutPage by rememberSaveable { mutableStateOf(false) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var biometricAppLock by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "app_lock")) }
    var biometricSettingsImport by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "settings_import")) }
    var biometricBackupExport by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "backup_export")) }
    var biometricBackupImport by remember { mutableStateOf(BiometricAreaSettings.isProtected(context, "backup_import")) }
    val appLockBiometricAvailable = remember(context) { BiometricLockController.isAvailable(context) }

    var isIgnoringBatteryOptimizations by remember {
        mutableStateOf(BackgroundPowerHelper.isIgnoringBatteryOptimizations(context))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isIgnoringBatteryOptimizations = BackgroundPowerHelper.isIgnoringBatteryOptimizations(context)
    }

    // Inline expandable drawers inside category tabs
    var appearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var firewallEngineExpanded by rememberSaveable { mutableStateOf(false) }
    var appLockExpanded by rememberSaveable { mutableStateOf(false) }
    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var hapticsExpanded by rememberSaveable { mutableStateOf(false) }
    var backgroundSystemExpanded by rememberSaveable { mutableStateOf(false) }
    var logsExpanded by rememberSaveable { mutableStateOf(false) }
    var resetExpanded by rememberSaveable { mutableStateOf(false) }

    var backupPassword by remember { mutableStateOf("") }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportPayload by remember { mutableStateOf<String?>(null) }
    var pendingImportName by rememberSaveable { mutableStateOf("") }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportSettings(uri) }
    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportSettings(uri) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingExportUri = uri
            onExportBackup(backupPassword)
        }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportPayload = readBackupTextFromUri(context, uri)
            pendingImportName = uri.lastPathSegment?.substringAfterLast('/') ?: "backup"
        }
    }

    LaunchedEffect(backupState.exportPayload, pendingExportUri) {
        val payload = backupState.exportPayload
        val uri = pendingExportUri
        if (payload != null && uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                }
            }
            pendingExportUri = null
            onClearBackupState()
        }
    }

    LaunchedEffect(showAboutPage) {
        scrollState.scrollTo(0)
    }

    val normalizedQuery = searchQuery.trim().lowercase()
    val isSearching = normalizedQuery.isNotEmpty()
    fun matches(vararg keywords: String): Boolean {
        if (!isSearching) return true
        return keywords.any { it.lowercase().contains(normalizedQuery) }
    }

    val showVisualGroup = if (isSearching) {
        matches("appearance", "theme", "liquid", "aurora", "obsidian", "light", "blur", "glass", "nav", "bottom", "animation", "mesh", "rings", "particles", "grid", "icon")
    } else selectedTab == SettingsCategoryTab.VISUAL

    val showEngineGroup = if (isSearching) {
        matches("firewall", "engine", "priority", "blocks first", "filter", "status bar", "speed", "always-on", "vpn", "visibility", "system apps", "offline", "deep monitor", "wifi", "trusted", "reconnect")
    } else selectedTab == SettingsCategoryTab.ENGINE

    val showPrivacyGroup = if (isSearching) {
        matches("privacy", "app lock", "biometric", "fingerprint", "banking", "backup", "sync", "restore", "json", "encrypted", "aes", "password")
    } else selectedTab == SettingsCategoryTab.PRIVACY

    val showSystemGroup = if (isSearching) {
        matches("system", "haptics", "feel", "vibration", "background", "power", "battery", "recents", "low power", "diagnostics", "logs", "audit", "self test", "about", "version", "update", "channel", "beta", "stable", "changelog", "license", "github", "reset", "clear", "rules")
    } else selectedTab == SettingsCategoryTab.SYSTEM

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        scrimColor = frostedSheetScrimColor(),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("firewall_settings_sheet")
            ) {
                FrostedSheetDragHandle()

                AnimatedContent(
                    targetState = showAboutPage,
                    transitionSpec = {
                        if (targetState) {
                            (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 4 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 4 } + fadeOut())
                        }
                    },
                    label = "settingsPageTransition"
                ) { isAbout ->
                    if (isAbout) {
                        AboutNetGatePage(
                            context = context,
                            includeBetaUpdates = preferences.includeBetaUpdates,
                            onToggleIncludeBetaUpdates = onToggleIncludeBetaUpdates,
                            appUpdateState = appUpdateState,
                            onCheckForUpdates = onCheckForUpdates,
                            onDownloadUpdate = onDownloadUpdate,
                            onOpenChangelog = {
                                onDismiss()
                                onOpenChangelog()
                            },
                            onShareDiagnostics = onShareDiagnostics,
                            onBack = { showAboutPage = false }
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SettingsBentoTopBar(
                                title = stringResource(R.string.firewall_settings_sheet_title),
                                onBack = onDismiss,
                                backContentDescription = "Close Settings",
                                trailingContent = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        SettingsSearchToggleButton(
                                            isSearchOpen = isSearchOpen,
                                            onClick = {
                                                isSearchOpen = !isSearchOpen
                                                if (!isSearchOpen) searchQuery = ""
                                            }
                                        )
                                        SettingsProfilePillButton(
                                            profile = localProfile,
                                            isProtectionActive = isFirewallActive,
                                            onClick = { showProfileDialog = true }
                                        )
                                    }
                                }
                            )

                            SettingsSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                visible = isSearchOpen
                            )

                            // Surface inline update banner immediately when an update exists
                            if (appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE && !isSearching) {
                                AboutUpdateStatusCard(
                                    context = context,
                                    appUpdateState = appUpdateState,
                                    updateAccent = EmeraldPrimary,
                                    onCheckForUpdates = onCheckForUpdates,
                                    onDownloadUpdate = onDownloadUpdate,
                                    onOpenChangelog = {
                                        onDismiss()
                                        onOpenChangelog()
                                    }
                                )
                            }

                            if (!isSearching) {
                                SettingsCategoryTabBar(
                                    selectedTab = selectedTab,
                                    onSelectTab = { selectedTab = it }
                                )
                            }

                            // ── VISUAL TAB ─────────────────────────────────────────────────
                            if (showVisualGroup) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (!isSearching || matches("theme", "liquid", "aurora", "obsidian", "light", "quantum", "prism")) {
                                        SettingsThemePreviewStrip(
                                            currentThemeMode = preferences.themeMode,
                                            currentThemeStyle = preferences.themeStyle,
                                            onSelectLiquid = {
                                                if (preferences.themeMode == ThemeMode.LIGHT) onThemeModeChange(ThemeMode.DARK)
                                                onThemeStyleChange(NetGateThemeStyle.LIQUID_OBSIDIAN)
                                            },
                                            onSelectAurora = {
                                                if (preferences.themeMode == ThemeMode.LIGHT) onThemeModeChange(ThemeMode.DARK)
                                                onThemeStyleChange(NetGateThemeStyle.AURORA_BUBBLE)
                                            },
                                            onSelectObsidian = {
                                                if (preferences.themeMode == ThemeMode.LIGHT) onThemeModeChange(ThemeMode.DARK)
                                                onThemeStyleChange(NetGateThemeStyle.MIDNIGHT_GLASS)
                                            },
                                            onSelectLight = { onThemeModeChange(ThemeMode.LIGHT) }
                                        )
                                    }

                                    if (!isSearching || matches("nav", "bottom", "pill", "dock", "rail")) {
                                        BottomNavVisualGallery(
                                            selectedStyle = bottomNavConfig.navStyle,
                                            onSelectStyle = { style ->
                                                BottomNavConfigManager.setNavStyle(context, style)
                                            }
                                        )
                                    }

                                    if (!isSearching || matches("background", "animation", "mesh", "rings", "particles", "grid", "lava")) {
                                        BackgroundAnimationVisualGallery(
                                            selectedStyle = preferences.backgroundAnimation,
                                            onSelectStyle = onBackgroundAnimationChange,
                                            onOpenFullEditor = onOpenBackgroundAnimation
                                        )
                                    }

                                    if (!isSearching || matches("app icon", "icon", "shield", "gate", "tunnel", "bastion")) {
                                        AppIconVisualGallery(
                                            selectedIcon = preferences.appIconStyle,
                                            onSelectIcon = onAppIconChange
                                        )
                                    }

                                    if (!isSearching || matches("blur", "glass", "dynamic", "quality", "performance", "motion", "feel")) {
                                        VisualGlassAndFeelCard(
                                            preferences = preferences,
                                            onBlurStyleChange = onBlurStyleChange,
                                            onBlurIntensityChange = onBlurIntensityChange,
                                            onToggleBlurAnimation = onToggleBlurAnimation,
                                            onToggleDynamicColor = onToggleDynamicColor,
                                            onVisualPerformancePriorityChange = onVisualPerformancePriorityChange
                                        )
                                    }

                                    if (!isSearching || matches("appearance", "blur", "glass", "dynamic", "performance", "accessibility", "theme style", "rail", "startup")) {
                                        SettingsGroupedCard {
                                            SettingsGroupedRow(
                                                title = "Advanced Appearance & Nav",
                                                trailingSummary = "${preferences.themeMode.label} • ${preferences.themeStyle.badgeLabel}",
                                                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_color_swatch),
                                                iconAccent = EmeraldPrimary,
                                                expanded = appearanceExpanded,
                                                onClick = { appearanceExpanded = !appearanceExpanded },
                                                modifier = Modifier.testTag("settings_open_appearance")
                                            )
                                            SettingsInlineDrawer(
                                                visible = appearanceExpanded,
                                                accent = EmeraldPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp).padding(bottom = 10.dp)
                                            ) {
                                                AppearanceSettingsAccordionBody(
                                                    preferences = preferences,
                                                    onThemeModeChange = onThemeModeChange,
                                                    onThemeStyleChange = onThemeStyleChange,
                                                    onToggleDynamicColor = onToggleDynamicColor,
                                                    onBlurStyleChange = onBlurStyleChange,
                                                    onBlurIntensityChange = onBlurIntensityChange,
                                                    onToggleBlurAnimation = onToggleBlurAnimation,
                                                    onVisualPerformancePriorityChange = onVisualPerformancePriorityChange,
                                                    onOpenBackgroundAnimation = onOpenBackgroundAnimation,
                                                    onAppIconChange = onAppIconChange
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // ── ENGINE TAB ─────────────────────────────────────────────────
                            if (showEngineGroup) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (!isSearching || matches("priority", "blocks first", "filter", "engine")) {
                                        BlockingPriorityFlowCard(
                                            blocksFirst = preferences.firewallPriority,
                                            onToggleBlocksFirst = onToggleFirewallPriority,
                                            isTunnelActive = isTunnelActive,
                                            tunnelMode = tunnelMode
                                        )
                                    }

                                    if (!isSearching || matches("status bar", "speed", "download", "upload")) {
                                        StatusBarSpeedPreviewCard(
                                            enabled = preferences.isStatusBarSpeedEnabled,
                                            style = preferences.statusBarSpeedStyle,
                                            onToggleEnabled = onToggleStatusBarSpeed,
                                            onSelectStyle = onSelectStatusBarStyle
                                        )
                                    }

                                    val trustedCount = advancedPreferences.trustedWifiSsids.size
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EngineQuickSwitchTile(
                                            title = "Auto-Reconnect",
                                            subtitle = if (advancedPreferences.autoReconnectEnabled) "ON" else "Off",
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                            accent = EmeraldPrimary,
                                            isActive = advancedPreferences.autoReconnectEnabled,
                                            showSwitch = true,
                                            onToggle = onToggleAutoReconnect,
                                            onClick = { onToggleAutoReconnect(!advancedPreferences.autoReconnectEnabled) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("advanced_auto_reconnect")
                                        )
                                        EngineQuickSwitchTile(
                                            title = "Always-On VPN",
                                            subtitle = if (isFirewallActive) "Active" else "Configure",
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                                            accent = EmeraldPrimary,
                                            isActive = isFirewallActive,
                                            showSwitch = false,
                                            onClick = { openSystemVpnSettings(context) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("settings_always_on_button")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EngineQuickSwitchTile(
                                            title = "Deep Monitor",
                                            subtitle = if (preferences.isDeepMonitorEnabled) "ON" else "Off",
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                                            accent = EmeraldPrimary,
                                            isActive = preferences.isDeepMonitorEnabled,
                                            showSwitch = true,
                                            onToggle = onToggleDeepMonitor,
                                            onClick = { onToggleDeepMonitor(!preferences.isDeepMonitorEnabled) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("settings_deep_monitor_switch")
                                        )
                                        EngineQuickSwitchTile(
                                            title = "Trusted Wi-Fi",
                                            subtitle = if (trustedCount > 0) "$trustedCount Saved" else "Manage",
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                            accent = if (trustedCount > 0) WarningAmber else WifiAccent,
                                            isActive = trustedCount > 0,
                                            showSwitch = false,
                                            onClick = { firewallEngineExpanded = !firewallEngineExpanded },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("settings_firewall_monitor_header")
                                        )
                                    }

                                    SettingsInlineDrawer(
                                        visible = firewallEngineExpanded,
                                        accent = WifiAccent
                                    ) {
                                        TrustedWifiInlineBody(
                                            advancedPreferences = advancedPreferences,
                                            currentWifiSsid = currentWifiSsid,
                                            onToggleAutoVpnUnknownWifi = onToggleAutoVpnUnknownWifi,
                                            onSetWifiTrusted = onSetWifiTrusted
                                        )
                                    }

                                    EngineAppVisibilityCard(
                                        showSystemApps = preferences.showSystemApps,
                                        showOfflineApps = preferences.showOfflineApps,
                                        onToggleShowSystemApps = onToggleShowSystemApps,
                                        onToggleShowOfflineApps = onToggleShowOfflineApps
                                    )
                                }
                            }

                            // ── PRIVACY TAB ────────────────────────────────────────────────
                            if (showPrivacyGroup) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    PrivacyAppLockDirectCard(
                                        context = context,
                                        biometricAppLock = biometricAppLock,
                                        biometricSettingsImport = biometricSettingsImport,
                                        biometricBackupExport = biometricBackupExport,
                                        biometricBackupImport = biometricBackupImport,
                                        appLockBiometricAvailable = appLockBiometricAvailable,
                                        advancedExpanded = appLockExpanded,
                                        onToggleAdvanced = { appLockExpanded = !appLockExpanded },
                                        onAppLockStateChange = { biometricAppLock = it },
                                        onSettingsImportChange = { biometricSettingsImport = it },
                                        onBackupExportChange = { biometricBackupExport = it },
                                        onBackupImportChange = { biometricBackupImport = it },
                                        onAppLockChanged = onAppLockChanged
                                    )

                                    SettingsInlineDrawer(
                                        visible = appLockExpanded,
                                        accent = WarningAmber
                                    ) {
                                        AppLockInlineSection(
                                            context = context,
                                            biometricAppLock = biometricAppLock,
                                            biometricSettingsImport = biometricSettingsImport,
                                            biometricBackupExport = biometricBackupExport,
                                            biometricBackupImport = biometricBackupImport,
                                            appLockBiometricAvailable = appLockBiometricAvailable,
                                            onAppLockStateChange = { biometricAppLock = it },
                                            onSettingsImportChange = { biometricSettingsImport = it },
                                            onBackupExportChange = { biometricBackupExport = it },
                                            onBackupImportChange = { biometricBackupImport = it },
                                            onAppLockChanged = onAppLockChanged,
                                            showAreaToggles = false
                                        )
                                    }

                                    SettingsGroupedCard(modifier = Modifier.testTag("banking_safe_badge")) {
                                        SettingsGroupedRow(
                                            title = stringResource(R.string.firewall_settings_banking_title),
                                            trailingSummary = stringResource(R.string.firewall_settings_verified),
                                            trailingBadgeColor = EmeraldPrimary,
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify),
                                            iconAccent = EmeraldPrimary,
                                            showChevron = false,
                                            onClick = {}
                                        )
                                    }

                                    PrivacyBackupDirectCard(
                                        backupState = backupState,
                                        encryptedExpanded = backupExpanded,
                                        onExportJson = {
                                            exportSettingsLauncher.launch("netgate-settings-${BuildConfig.VERSION_NAME}.json")
                                        },
                                        onImportJson = {
                                            importSettingsLauncher.launch(arrayOf("application/json"))
                                        },
                                        onToggleEncrypted = { backupExpanded = !backupExpanded }
                                    ) {
                                        SettingsInlineDrawer(
                                            visible = backupExpanded,
                                            accent = WifiAccent
                                        ) {
                                            BackupInlineSection(
                                                backupPassword = backupPassword,
                                                onBackupPasswordChange = { backupPassword = it },
                                                backupState = backupState,
                                                pendingImportPayload = pendingImportPayload,
                                                pendingImportName = pendingImportName,
                                                onExportJson = {
                                                    exportSettingsLauncher.launch("netgate-settings-${BuildConfig.VERSION_NAME}.json")
                                                },
                                                onImportJson = {
                                                    importSettingsLauncher.launch(arrayOf("application/json"))
                                                },
                                                onExportEncrypted = { fileName ->
                                                    createBackupLauncher.launch(fileName)
                                                },
                                                onChooseEncryptedFile = {
                                                    openBackupLauncher.launch(arrayOf("*/*"))
                                                },
                                                onDecryptAndRestore = onImportBackup,
                                                showJsonButtons = false
                                            )
                                        }
                                    }
                                }
                            }

                            // ── SYSTEM TAB ─────────────────────────────────────────────────
                            if (showSystemGroup) {
                                val aboutSummary = when (appUpdateState.status) {
                                    AppUpdateStatus.UPDATE_AVAILABLE -> "v${BuildConfig.VERSION_NAME} • Update available"
                                    AppUpdateStatus.CHECKING -> "v${BuildConfig.VERSION_NAME} • Checking…"
                                    AppUpdateStatus.UP_TO_DATE -> "v${BuildConfig.VERSION_NAME} • Up to date"
                                    AppUpdateStatus.ERROR -> "v${BuildConfig.VERSION_NAME} • Check failed"
                                    AppUpdateStatus.IDLE -> "v${BuildConfig.VERSION_NAME} • ${if (preferences.includeBetaUpdates) "Beta" else "Stable"}"
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SystemHapticsDirectCard(
                                        preferences = preferences,
                                        advancedExpanded = hapticsExpanded,
                                        onToggleHapticsEnabled = onToggleHapticsEnabled,
                                        onStrengthChange = onHapticStrengthChange,
                                        onToggleAdvanced = { hapticsExpanded = !hapticsExpanded }
                                    ) {
                                        SettingsInlineDrawer(
                                            visible = hapticsExpanded,
                                            accent = EmeraldPrimary
                                        ) {
                                            HapticSettingsAccordionBody(
                                                preferences = preferences,
                                                onToggleHapticsEnabled = onToggleHapticsEnabled,
                                                onStrengthChange = onHapticStrengthChange,
                                                onToggleNavHaptics = onToggleNavHaptics,
                                                onToggleControlsHaptics = onToggleControlsHaptics,
                                                onToggleAlertsHaptics = onToggleAlertsHaptics,
                                                onToggleCardTouchHaptics = onToggleCardTouchHaptics
                                            )
                                        }
                                    }

                                    SystemPowerDirectCard(
                                        context = context,
                                        preferences = preferences,
                                        isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                                        advancedExpanded = backgroundSystemExpanded,
                                        onToggleLowPowerMode = onToggleLowPowerMode,
                                        onToggleExcludeFromRecents = onToggleExcludeFromRecents,
                                        onToggleAdvanced = { backgroundSystemExpanded = !backgroundSystemExpanded }
                                    ) {
                                        SettingsInlineDrawer(
                                            visible = backgroundSystemExpanded,
                                            accent = if (isIgnoringBatteryOptimizations) EmeraldPrimary else WarningAmber
                                        ) {
                                            BackgroundSystemSettingsAccordionBody(
                                                context = context,
                                                preferences = preferences,
                                                isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                                                onToggleStatusBarSpeed = onToggleStatusBarSpeed,
                                                onToggleExcludeFromRecents = onToggleExcludeFromRecents,
                                                onSelectStatusBarStyle = onSelectStatusBarStyle,
                                                onToggleShowDailyUsage = onToggleShowDailyUsage,
                                                onToggleLowPowerMode = onToggleLowPowerMode,
                                                onToggleIncludeBetaUpdates = onToggleIncludeBetaUpdates
                                            )
                                        }
                                    }

                                    SettingsGroupedCard {
                                        SettingsGroupedRow(
                                            title = "Diagnostics & Logs",
                                            trailingSummary = if (vpnDpiLogsCount > 0) "$vpnDpiLogsCount events" else "Live",
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_document_text),
                                            iconAccent = Color(0xFF7BE8A8),
                                            expanded = logsExpanded,
                                            onClick = { logsExpanded = !logsExpanded },
                                            modifier = Modifier.testTag("settings_diagnostics_logs_header")
                                        )
                                        SettingsInlineDrawer(
                                            visible = logsExpanded,
                                            accent = Color(0xFF7BE8A8),
                                            modifier = Modifier.padding(horizontal = 10.dp).padding(bottom = 10.dp)
                                        ) {
                                            DiagnosticsLogsInlineSection(
                                                vpnDpiLogsCount = vpnDpiLogsCount,
                                                selfTestScheduleEnabled = selfTestScheduleEnabled,
                                                onSelfTestScheduleToggle = onSelfTestScheduleToggle,
                                                onOpenVpnDpiLogs = onOpenVpnDpiLogs,
                                                onOpenSecurityAudit = onOpenSecurityAudit,
                                                onOpenSelfTest = onOpenSelfTest,
                                                onShareDiagnostics = onShareDiagnostics,
                                                onDismiss = onDismiss
                                            )
                                        }

                                        SettingsGroupedDivider()
                                        SettingsGroupedRow(
                                            title = "About NetGate",
                                            trailingSummary = aboutSummary,
                                            trailingBadgeColor = if (appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE) EmeraldPrimary else null,
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                                            iconAccent = WifiAccent,
                                            onClick = { showAboutPage = true },
                                            modifier = Modifier.testTag("settings_about_header")
                                        )

                                        SettingsGroupedDivider()
                                        SettingsGroupedRow(
                                            title = stringResource(R.string.firewall_settings_reset_title),
                                            trailingSummary = stringResource(R.string.firewall_settings_reset_status),
                                            trailingBadgeColor = MaterialTheme.colorScheme.error,
                                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_broom),
                                            iconAccent = MaterialTheme.colorScheme.error,
                                            expanded = resetExpanded,
                                            onClick = { resetExpanded = !resetExpanded },
                                            modifier = Modifier.testTag("settings_reset_rules_header")
                                        )
                                        SettingsInlineDrawer(
                                            visible = resetExpanded,
                                            accent = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(horizontal = 10.dp).padding(bottom = 10.dp)
                                        ) {
                                            ResetRulesInlineSection(
                                                onClearAllRules = onClearAllRules,
                                                onDismiss = onDismiss
                                            )
                                        }
                                    }
                                }
                            }

                            if (isSearching && !showVisualGroup && !showEngineGroup && !showPrivacyGroup && !showSystemGroup) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "No matching settings",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    TextButton(onClick = { searchQuery = "" }) {
                                        Text("Clear search")
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        SettingsProfileEditorDialog(
            profile = localProfile,
            onDismiss = { showProfileDialog = false },
            onSave = { updated ->
                localProfile = updated
                SettingsLocalProfileStore.save(context, updated)
                showProfileDialog = false
            }
        )
    }
}
