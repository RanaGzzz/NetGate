package com.aistudio.netgate.ui

import com.aistudio.netgate.R
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.aistudio.netgate.data.network.LocalNetworkPermission
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import android.net.VpnService
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.zIndex
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentOrigin
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.AppFilterMode
import com.aistudio.netgate.data.model.DataUsageSubTab
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightViolet
import com.aistudio.netgate.ui.theme.QuantumPrismStatusErrorDark
import com.aistudio.netgate.ui.theme.QuantumPrismStatusErrorLight
import com.aistudio.netgate.ui.theme.QuantumPrismStatusSuccessDark
import com.aistudio.netgate.ui.theme.QuantumPrismStatusSuccessLight
import com.aistudio.netgate.ui.theme.QuantumPrismStatusWarningDark
import com.aistudio.netgate.ui.theme.QuantumPrismStatusWarningLight
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.QuantumPrismViolet
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.model.VpnDpiLogCategory
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.WebsiteTabSection
import com.aistudio.netgate.ui.components.AppChangelogSheet
import com.aistudio.netgate.ui.components.AppDetailBottomSheet
import com.aistudio.netgate.ui.components.AppRuleRow
import com.aistudio.netgate.ui.components.AuroraAnimatedIcon
import com.aistudio.netgate.ui.components.IconsaxTwoTone
import com.aistudio.netgate.ui.components.IconsaxTwoToneIcon
import io.eyram.iconsax.R as IconsaxR
import com.aistudio.netgate.ui.components.AuroraAnimatedTabIcon
import com.aistudio.netgate.ui.components.BackgroundAnimationSheet
import com.aistudio.netgate.ui.components.BackupAndRestoreRulesDialog
import com.aistudio.netgate.ui.components.BatchSelectionBar
import com.aistudio.netgate.ui.components.ConnectionInfoSheet
import com.aistudio.netgate.ui.components.DnsProtectionContent
import com.aistudio.netgate.ui.components.ExportRulesDialog
import com.aistudio.netgate.ui.components.FirewallHeaderCard
import com.aistudio.netgate.ui.components.FirewallSettingsSheet
import com.aistudio.netgate.ui.components.FloatingFrostedNavBar
import com.aistudio.netgate.ui.components.FloatingVerticalGlassRailBar
import com.aistudio.netgate.ui.components.FrostedAlertDialog
import com.aistudio.netgate.ui.components.FrostedBackdrop
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.components.HotspotAndWifiContent
import com.aistudio.netgate.ui.components.ImportRulesDialog
import com.aistudio.netgate.ui.components.NetGateButton
import com.aistudio.netgate.ui.components.NetGateCircularProgressIndicator
import com.aistudio.netgate.ui.components.NotificationBellButton
import com.aistudio.netgate.ui.components.NotificationCenterPage
import com.aistudio.netgate.ui.components.QuantumPrismButtonVariant
import com.aistudio.netgate.ui.components.VpnDpiLogsSheet
import com.aistudio.netgate.ui.components.VpnGuardContent
import com.aistudio.netgate.ui.theme.QuantumPrismAmbientBackdrop
import com.aistudio.netgate.ui.theme.QuantumPrismDarkBg
import com.aistudio.netgate.ui.theme.QuantumPrismLightBg
import com.aistudio.netgate.ui.theme.QuantumPrismSection
import com.aistudio.netgate.service.vpn.TunnelWatchdog
import com.aistudio.netgate.ui.components.BottomNavStyle
import com.aistudio.netgate.ui.components.BottomNavTabId
import com.aistudio.netgate.ui.components.DEFAULT_TAB_ORDER
import com.aistudio.netgate.ui.components.LocalBottomNavConfig
import com.aistudio.netgate.ui.components.VerticalRailSide
import com.aistudio.netgate.ui.components.rememberBottomNavClearancePadding
import com.aistudio.netgate.ui.components.websiteManagementItems
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.glassCaptureRoot
import com.aistudio.netgate.ui.visual.engine.nativeBackdropContentModifier
import com.aistudio.netgate.service.AppLogCollector
import com.aistudio.netgate.service.NotificationCenter
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.data.model.AppNotificationActionType
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlurEngine.blurEngineModalDepth
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.currentProviderAccent
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalOverlayLiquidState
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.auroraSheenBorder
import com.aistudio.netgate.ui.theme.useBlurStyle
import io.github.fletchmckee.liquid.liquefiable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun LockSensitiveUiEffect(
    isAppLocked: Boolean,
    viewModel: FirewallViewModel,
    onClearLocalDialogs: () -> Unit
) {
    LaunchedEffect(isAppLocked) {
        if (isAppLocked) {
            onClearLocalDialogs()
            dismissLockedUi(viewModel)
        }
    }
}

internal fun dismissLockedUi(viewModel: FirewallViewModel) {
    viewModel.dismissSettingsImport()
    viewModel.closeSettings()
    viewModel.closeConnectionInfo()
    viewModel.closeChangelog()
    viewModel.closeVpnDpiLogs()
    viewModel.closeAppDetails()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirewallScreen(
    viewModel: FirewallViewModel,
    onRequestEnableFirewall: () -> Unit,
    onRequestToggleStatusBarSpeed: (Boolean) -> Unit,
    onReplayStartupAnimation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val customAdRules by viewModel.customAdRulesFlow.collectAsStateWithLifecycle()
    val customAdRuleOperation by viewModel.customAdRuleOperation.collectAsStateWithLifecycle()
    val vpnGuardRuntimeState by VpnGuardManager.runtimeState.collectAsStateWithLifecycle()
    val advancedPreferences by viewModel.advancedPreferences.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val appLogsCount by AppLogCollector.count.collectAsStateWithLifecycle()
    val appUsageToday by viewModel.appUsageToday.collectAsStateWithLifecycle()
    val settingsImportPending by viewModel.settingsImportPending.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val diagnosticsChooserTitle = stringResource(R.string.diagnostics_chooser_title)
    val diagnosticsExportFailed = stringResource(R.string.diagnostics_export_failed)
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val unreadCriticalNotificationCount by viewModel.unreadCriticalNotificationCount.collectAsStateWithLifecycle()
    val isNotificationsOpen by viewModel.isNotificationsOpen.collectAsStateWithLifecycle()
    val recoveryPending by TunnelWatchdog.recoveryPendingFlow.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    var appLockAreaProtected by remember { mutableStateOf(false) }
    var biometricAvailable by remember { mutableStateOf(false) }
    var showBackgroundSheet by rememberSaveable { mutableStateOf(false) }
    var showSelfTest by rememberSaveable { mutableStateOf(false) }
    var showSecurityAudit by rememberSaveable { mutableStateOf(false) }
    var selfTestInitialGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val selfTestViewModel: com.aistudio.netgate.selftest.SelfTestViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel()
    var isSniDpiSelected by rememberSaveable { mutableStateOf(false) }
    var selectedFirewallTab by rememberSaveable { mutableStateOf(FirewallContentTab.ALL_APPS) }
    var selectedWebsiteSection by rememberSaveable { mutableStateOf(WebsiteTabSection.BLOCKLIST) }
    var websiteDomainInput by rememberSaveable { mutableStateOf("") }
    var bypassAppSearchQuery by rememberSaveable { mutableStateOf("") }
    var isImportRulesDialogOpen by rememberSaveable { mutableStateOf(false) }
    var isExportRulesDialogOpen by rememberSaveable { mutableStateOf(false) }
    var isBackupRestoreDialogOpen by rememberSaveable { mutableStateOf(false) }
    var exportRulesPayload by rememberSaveable { mutableStateOf("") }
    var exportBackupPayload by rememberSaveable { mutableStateOf("") }
    LockSensitiveUiEffect(isAppLocked, viewModel) {
        showBackgroundSheet = false
        showSelfTest = false
        showSecurityAudit = false
        isImportRulesDialogOpen = false
        isExportRulesDialogOpen = false
        isBackupRestoreDialogOpen = false
        viewModel.closeNotifications()
    }
    LaunchedEffect(context, uiState.isSettingsOpen) {
        val (protected, available) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.aistudio.netgate.security.BiometricAreaSettings.isProtected(context, "app_lock") to
                com.aistudio.netgate.security.BiometricLockController.isAvailable(context)
        }
        appLockAreaProtected = protected
        biometricAvailable = available
        if (!protected) viewModel.unlockApp()
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    val protected =
                        com.aistudio.netgate.security.BiometricAreaSettings.isProtected(context, "app_lock")
                    val available =
                        com.aistudio.netgate.security.BiometricLockController.isAvailable(context)
                    if (protected && com.aistudio.netgate.security.BiometricEnrollmentChecker.hasEnrollmentChanged(context)) {
                        com.aistudio.netgate.security.SecurityEventLog.record(
                            "BIOMETRIC_ENROLLMENT_CHANGED",
                            "biometric enrollment changed"
                        )
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        appLockAreaProtected = protected
                        biometricAvailable = available
                        if (protected) viewModel.lockApp() else viewModel.unlockApp()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

        var showFamilyNavigationConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingFamilyNavigation by rememberSaveable { mutableStateOf<AppDestination?>(null) }
    var isFamilyNavigationSaving by remember { mutableStateOf(false) }
    var familyNavSaveRequested by remember { mutableStateOf(false) }
    var familyNavSavingProfileId by remember { mutableStateOf<String?>(null) }
    var pendingSniDpi by remember { mutableStateOf(false) }

    val dismissFamilyNavigationConfirm: () -> Unit = {
        if (!uiState.familyProtectionState.isSaving) {
            showFamilyNavigationConfirm = false
            pendingFamilyNavigation = null
            pendingSniDpi = false
            familyNavSaveRequested = false
            familyNavSavingProfileId = null
            isFamilyNavigationSaving = false
        }
    }

    LaunchedEffect(familyNavSaveRequested, uiState.familyProtectionState.isSaving, uiState.familyProtectionState.draftPolicy, uiState.familyProtectionState.activeProfileId) {
        if (familyNavSaveRequested && !uiState.familyProtectionState.isSaving) {
            val result = FamilyNavigationSaveResult(
                saveRequested = true,
                isSaving = false,
                draftCleared = uiState.familyProtectionState.draftPolicy == null,
                activeProfileId = uiState.familyProtectionState.activeProfileId,
                savingProfileId = familyNavSavingProfileId
            )
            familyNavSaveRequested = false
            isFamilyNavigationSaving = false
            familyNavSavingProfileId = null
            if (result.shouldNavigate) {
                showFamilyNavigationConfirm = false
                val dest = pendingFamilyNavigation
                val openSni = pendingSniDpi
                pendingFamilyNavigation = null
                pendingSniDpi = false
                if (dest != null) {
                    isSniDpiSelected = openSni
                    viewModel.selectDestination(dest)
                }
            }
        }
    }

    if (showFamilyNavigationConfirm) {
        val isSaving = uiState.familyProtectionState.isSaving
        FrostedAlertDialog(
            onDismissRequest = { dismissFamilyNavigationConfirm() },
            title = { Text("Unsaved family protection changes") },
            text = { Text("Save your changes, discard them, or stay on this screen.") },
            confirmButton = {
                Button(
                    onClick = {
                        if (isFamilyNavigationSaving || familyNavSaveRequested) return@Button
                        isFamilyNavigationSaving = true
                        familyNavSaveRequested = true
                        familyNavSavingProfileId = uiState.familyProtectionState.activeProfileId
                        viewModel.saveFamilyPolicy()
                    },
                    enabled = !isSaving && !isFamilyNavigationSaving,
                    modifier = Modifier.testTag("family_nav_save_button")
                ) {
                    if (isSaving || isFamilyNavigationSaving) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Save")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            if (isSaving) return@TextButton
                            viewModel.discardFamilyPolicyDraft()
                            val dest = pendingFamilyNavigation
                            val openSni = pendingSniDpi
                            dismissFamilyNavigationConfirm()
                            if (dest != null) {
                                isSniDpiSelected = openSni
                                viewModel.selectDestination(dest)
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("family_nav_discard_button")
                    ) {
                        Text("Discard")
                    }
                    TextButton(
                        onClick = {
                            if (isSaving) return@TextButton
                            dismissFamilyNavigationConfirm()
                        },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("family_nav_stay_button")
                    ) {
                        Text("Stay")
                    }
                }
            }
        )
    }

          val selectAppDestination: (AppDestination) -> Unit = { dest ->
        val hasDraft = uiState.familyProtectionState.draftPolicy != null
        if (shouldGuardFamilyNavigation(uiState.currentDestination, hasDraft, dest)) {
            pendingFamilyNavigation = dest
            showFamilyNavigationConfirm = true
        } else {
            isSniDpiSelected = false
            viewModel.selectDestination(dest)
        }
     }
    val selectSniDpi: () -> Unit = {
        if (uiState.isSelectionMode) {
            viewModel.exitSelectionMode()
        }
        val hasDraft = uiState.currentDestination == AppDestination.WEBSITES &&
            uiState.familyProtectionState.draftPolicy != null
        if (hasDraft) {
            pendingFamilyNavigation = AppDestination.FIREWALL
            pendingSniDpi = true
            showFamilyNavigationConfirm = true
        } else {
            viewModel.selectDestination(AppDestination.FIREWALL)
            isSniDpiSelected = true
        }
    }

    LaunchedEffect(uiState.currentDestination) {
        if (uiState.currentDestination != AppDestination.FIREWALL) {
            isSniDpiSelected = false
        }
    }

    val currentWifiSsid = remember(uiState.connectionDetails, uiState.currentDestination) {
        viewModel.currentWifiSsid()
    }
    val filteredBypassApps = remember(
        uiState.allManagedApps,
        uiState.websiteBlockerState.bypassPackages,
        bypassAppSearchQuery
    ) {
        val query = bypassAppSearchQuery.trim().lowercase()
        uiState.allManagedApps
            .filter { app ->
                query.isEmpty() ||
                    app.appName.lowercase().contains(query) ||
                    app.packageName.lowercase().contains(query)
            }
            .sortedWith(
                compareByDescending<ManagedApp> {
                    it.packageName in uiState.websiteBlockerState.bypassPackages
                }.thenBy { it.appName.lowercase() }
            )
    }

    BackHandler(enabled = uiState.isSelectionMode) {
        viewModel.exitSelectionMode()
    }

    BackHandler(enabled = !uiState.isSelectionMode && isSniDpiSelected) {
        isSniDpiSelected = false
    }

    BackHandler(
        enabled = !uiState.isSelectionMode &&
            !isSniDpiSelected &&
            uiState.currentDestination == AppDestination.FIREWALL &&
            selectedFirewallTab == FirewallContentTab.WEBSITES
    ) {
        selectedFirewallTab = FirewallContentTab.ALL_APPS
    }

    BackHandler(
        enabled = !uiState.isSelectionMode &&
            !isSniDpiSelected &&
            uiState.currentDestination != AppDestination.FIREWALL
    ) {
        selectAppDestination(AppDestination.FIREWALL)
    }

    BackHandler(
        enabled = !uiState.isSelectionMode &&
            !isSniDpiSelected &&
            uiState.currentDestination == AppDestination.FIREWALL &&
            uiState.familyProtectionState.draftPolicy != null
    ) {
        if (!showFamilyNavigationConfirm) {
            pendingFamilyNavigation = null
            pendingSniDpi = false
            showFamilyNavigationConfirm = true
        } else {
            dismissFamilyNavigationConfirm()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshConnectionDetails()
        if (uiState.currentDestination == AppDestination.DATA_USAGE) {
            viewModel.refreshDataUsage()
        } else if (uiState.currentDestination == AppDestination.HOTSPOT) {
            viewModel.refreshHotspotEnvironment()
        }
    }

    val isFirewallActive = uiState.preferences.isFirewallEnabled &&
        uiState.vpnRuntimeState.isServiceRunning &&
        uiState.vpnRuntimeState.isTunnelActive &&
        uiState.vpnRuntimeState.tunnelMode != null &&
        uiState.vpnRuntimeState.tunnelMode != FirewallTunnelMode.DISABLED &&
        !uiState.vpnRuntimeState.isKillSwitchActive
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current

    FrostedBackdrop(
        isFirewallActive = isFirewallActive,
        backgroundAnimation = uiState.preferences.backgroundAnimation,
        backgroundAnimationSpeed = uiState.preferences.backgroundAnimationSpeed,
        backgroundParallaxEnabled = uiState.preferences.backgroundParallaxEnabled,
        backgroundSeasonalEnabled = uiState.preferences.backgroundSeasonalEnabled,
        currentDestination = uiState.currentDestination,
        isSettingsOpen = uiState.isSettingsOpen || showBackgroundSheet || showSelfTest,
        isSniDpiSelected = isSniDpiSelected || showSecurityAudit,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideLayout = maxWidth >= 800.dp
            val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

            val hasOpenSheet = uiState.isSettingsOpen ||
                uiState.isConnectionInfoOpen ||
                showBackgroundSheet ||
                showSelfTest ||
                uiState.isChangelogOpen ||
                uiState.isVpnDpiLogsOpen ||
                uiState.inspectedApp != null

            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .blurEngineModalDepth(active = hasOpenSheet),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                ),
                topBar = {
                    val isVpnGuardTopBar = !isSniDpiSelected &&
                        uiState.currentDestination == AppDestination.VPN_GUARD
                    CenterAlignedTopAppBar(
                        expandedHeight = if (isVpnGuardTopBar) 60.dp else 76.dp,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        title = {
                            val headerKey = when {
                                isSniDpiSelected -> "SNI_DPI"
                                uiState.currentDestination == AppDestination.DATA_USAGE &&
                                    uiState.dataUsageState.selectedSubTab == DataUsageSubTab.WIFI -> "WIFI"
                                uiState.currentDestination == AppDestination.DATA_USAGE &&
                                    uiState.dataUsageState.selectedSubTab == DataUsageSubTab.SPEED_TEST -> "SPEED_TEST"
                                else -> uiState.currentDestination.name
                            }
                            AnimatedContent(
                                targetState = headerKey,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                        val enterMs = MotionTokens.stateDurationMillis(effectivePriority, reducedMotion)
                                        val exitMs = (enterMs * 0.67f).toInt().coerceAtLeast(60)
                                        (fadeIn(tween(enterMs, easing = FastOutSlowInEasing)) +
                                            slideInVertically(tween(enterMs, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
                                            (fadeOut(tween(exitMs, easing = FastOutSlowInEasing)) +
                                                slideOutVertically(tween(exitMs, easing = FastOutSlowInEasing)) { -it / 4 })
                                    }
                                },
                                label = "topbar_title_transition"
                            ) { key ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val titleText = when (key) {
                                        "SNI_DPI" -> stringResource(R.string.sni_dpi_title)
                                        "WIFI" -> stringResource(R.string.wifi_title)
                                        "SPEED_TEST" -> stringResource(R.string.speed_test_title)
                                        AppDestination.DATA_USAGE.name -> stringResource(R.string.data_usage_title)
                                        AppDestination.WEBSITES.name -> stringResource(R.string.websites_title)
                                        AppDestination.DNS.name -> stringResource(R.string.dns_title)
                                        AppDestination.HOTSPOT.name -> stringResource(R.string.hotspot_title)
                                        AppDestination.VPN_GUARD.name -> stringResource(R.string.vpn_guard_title)
                                        AppDestination.SYSTEM_PERFORMANCE.name -> stringResource(R.string.system_performance_title)
                                        AppDestination.TOOLS.name -> stringResource(R.string.tools_title)
                                        else -> stringResource(R.string.firewall_top_title)
                                    }
                                    val isQpFirewallHeader = LocalRawThemeStyle.current.isQuantumPrism &&
                                        key == AppDestination.FIREWALL.name
                                    if (isQpFirewallHeader) {
                                        val isDarkHeader = LocalIsDarkTheme.current
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_shield_notification),
                                                contentDescription = null,
                                                tint = if (isDarkHeader) QuantumPrismGlacialCyan else QuantumPrismLightCyan,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = titleText,
                                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = titleText,
                                            style = MaterialTheme.typography.headlineSmall,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Text(
                                        text = when (key) {
                                            "SNI_DPI" -> stringResource(R.string.sni_dpi_subtitle)
                                            "WIFI" -> stringResource(R.string.wifi_subtitle)
                                            "SPEED_TEST" -> stringResource(R.string.speed_test_subtitle)
                                            AppDestination.DATA_USAGE.name -> stringResource(R.string.data_usage_subtitle)
                                            AppDestination.WEBSITES.name -> stringResource(R.string.websites_subtitle)
                                            AppDestination.DNS.name -> stringResource(R.string.dns_subtitle)
                                            AppDestination.HOTSPOT.name -> stringResource(R.string.hotspot_subtitle)
                                            AppDestination.VPN_GUARD.name -> stringResource(R.string.vpn_guard_subtitle)
                                            AppDestination.SYSTEM_PERFORMANCE.name -> stringResource(R.string.system_performance_subtitle)
                                            AppDestination.TOOLS.name -> stringResource(R.string.tools_subtitle)
                                            else -> stringResource(R.string.firewall_top_subtitle)
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        softWrap = true,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        },
                        // Symmetric 48.dp + 4.dp padding on both sides keeps heading and description centered.
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 4.dp)) {
                                NotificationBellButton(
                                    unreadCount = unreadNotificationCount,
                                    unreadCriticalCount = unreadCriticalNotificationCount,
                                    onClick = { viewModel.openNotifications() }
                                )
                            }
                        },
                        actions = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp),
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { viewModel.openSettings() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("open_settings_button")
                                ) {
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting),
                                        contentDescription = stringResource(R.string.action_settings),
                                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        iconSize = 24.dp,
                                    )
                                }
                            }
                        }
                    )
                }
            ) { innerPadding ->
                val activeNavConfig = LocalBottomNavConfig.current
                val isPortraitVerticalRail = !isWideLayout &&
                    activeNavConfig.navStyle == BottomNavStyle.VERTICAL_RAIL &&
                    !uiState.isSelectionMode
                val isAutoHideVerticalRail = isPortraitVerticalRail && activeNavConfig.railAutoHide
                var isAutoHideRailVisible by rememberSaveable { mutableStateOf(true) }
                var autoHideInteractionNonce by remember { mutableIntStateOf(0) }

                LaunchedEffect(isAutoHideVerticalRail) {
                    if (isAutoHideVerticalRail) {
                        isAutoHideRailVisible = true
                        autoHideInteractionNonce++
                    }
                }

                LaunchedEffect(
                    isAutoHideVerticalRail,
                    isAutoHideRailVisible,
                    autoHideInteractionNonce,
                    uiState.isConnectionInfoOpen
                ) {
                    if (isAutoHideVerticalRail && isAutoHideRailVisible && !uiState.isConnectionInfoOpen) {
                        delay(3500L)
                        isAutoHideRailVisible = false
                    }
                }

                val verticalRailNestedScroll = remember(isAutoHideVerticalRail) {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (!isAutoHideVerticalRail || source != NestedScrollSource.UserInput) return Offset.Zero
                            if (available.y < -12f) {
                                isAutoHideRailVisible = false
                            } else if (available.y > 12f) {
                                isAutoHideRailVisible = true
                                autoHideInteractionNonce++
                            }
                            return Offset.Zero
                        }

                        override fun onPostScroll(
                            consumed: Offset,
                            available: Offset,
                            source: NestedScrollSource
                        ): Offset {
                            if (!isAutoHideVerticalRail || source != NestedScrollSource.UserInput) return Offset.Zero
                            if (consumed.y == 0f && available.y > 8f) {
                                isAutoHideRailVisible = true
                                autoHideInteractionNonce++
                            }
                            return Offset.Zero
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideLayout) {
                        val railGlass = useBlurStyle(useOverlayLiquid = true)
                        NavigationRail(
                            containerColor = railGlass.containerColor,
                            modifier = Modifier
                                .fillMaxHeight()
                                .drawBehind {
                                    val strokePx = railGlass.containerBorderWidth.toPx().coerceAtLeast(1f)
                                    drawLine(
                                        color = railGlass.containerBorderColor,
                                        start = Offset(size.width - strokePx * 0.5f, 0f),
                                        end = Offset(size.width - strokePx * 0.5f, size.height),
                                        strokeWidth = strokePx
                                    )
                                }
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            val isAuroraRail = LocalRawThemeStyle.current.isAuroraBubble
                            val firewallSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.FIREWALL
                            NavigationRailItem(
                                selected = firewallSelected,
                                onClick = { selectAppDestination(AppDestination.FIREWALL) },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.FIREWALL,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                                        contentDescription = stringResource(R.string.nav_firewall),
tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = firewallSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_firewall)) },
                                modifier = Modifier.testTag("nav_rail_firewall")
                            )
                            val websitesSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.WEBSITES
                            NavigationRailItem(
                                selected = websitesSelected,
                                onClick = { selectAppDestination(AppDestination.WEBSITES) },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.AD_BLOCKER,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                                        contentDescription = stringResource(R.string.nav_websites),
tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = websitesSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_websites)) },
                                modifier = Modifier.testTag("nav_rail_websites")
                            )
                            NavigationRailItem(
                                selected = isSniDpiSelected,
                                onClick = selectSniDpi,
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.SNI_DPI,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                                        contentDescription = stringResource(R.string.sni_dpi_title),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = isSniDpiSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.sni_dpi_title)) },
                                modifier = Modifier.testTag("nav_rail_sni_dpi")
                            )
                            val vpnSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.VPN_GUARD
                            NavigationRailItem(
                                selected = vpnSelected,
                                onClick = { selectAppDestination(AppDestination.VPN_GUARD) },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.VPN,
                                        imageVector = if (isAuroraRail) {
                                            ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
                                        } else {
                                            ImageVector.vectorResource(id = R.drawable.ic_vpn_tunnel_shield)
                                        },
                                        contentDescription = stringResource(R.string.nav_vpn_guard),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = vpnSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_vpn_guard)) },
                                modifier = Modifier.testTag("nav_rail_vpn_guard")
                            )
                            val dnsSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.DNS
                            NavigationRailItem(
                                selected = dnsSelected,
                                onClick = { selectAppDestination(AppDestination.DNS) },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.DNS,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                                        contentDescription = stringResource(R.string.nav_dns),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = dnsSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_dns)) },
                                modifier = Modifier.testTag("nav_rail_dns")
                            )
                            val hotspotSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.HOTSPOT
                            NavigationRailItem(
                                selected = hotspotSelected,
                                onClick = { selectAppDestination(AppDestination.HOTSPOT) },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.HOTSPOT,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                                        contentDescription = stringResource(R.string.nav_hotspot),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = hotspotSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_hotspot)) },
                                modifier = Modifier.testTag("nav_rail_hotspot")
                            )
                            val usageSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.DATA_USAGE &&
                                uiState.dataUsageState.selectedSubTab != DataUsageSubTab.WIFI &&
                                uiState.dataUsageState.selectedSubTab != DataUsageSubTab.SPEED_TEST
                            NavigationRailItem(
                                selected = usageSelected,
                                onClick = {
                                    selectAppDestination(AppDestination.DATA_USAGE)
                                    viewModel.selectDataUsageSubTab(DataUsageSubTab.OVERVIEW)
                                },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.USAGE,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                                        contentDescription = stringResource(R.string.nav_data_usage),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = usageSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_data_usage)) },
                                modifier = Modifier.testTag("nav_rail_data_usage")
                            )
                            val wifiSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.DATA_USAGE &&
                                uiState.dataUsageState.selectedSubTab == DataUsageSubTab.WIFI
                            NavigationRailItem(
                                selected = wifiSelected,
                                onClick = {
                                    selectAppDestination(AppDestination.DATA_USAGE)
                                    viewModel.selectDataUsageSubTab(DataUsageSubTab.WIFI)
                                },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.WIFI,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                        contentDescription = stringResource(R.string.wifi_title),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = wifiSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.wifi_title)) },
                                modifier = Modifier.testTag("nav_rail_wifi")
                            )
                            val speedSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.DATA_USAGE &&
                                uiState.dataUsageState.selectedSubTab == DataUsageSubTab.SPEED_TEST
                            NavigationRailItem(
                                selected = speedSelected,
                                onClick = {
                                    selectAppDestination(AppDestination.DATA_USAGE)
                                    viewModel.selectDataUsageSubTab(DataUsageSubTab.SPEED_TEST)
                                },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.SPEED_TEST,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                                        contentDescription = stringResource(R.string.speed_test_title),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = speedSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.speed_test_title)) },
                                modifier = Modifier.testTag("nav_rail_speed_test")
                            )
                            val perfSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.SYSTEM_PERFORMANCE
                            NavigationRailItem(
                                selected = perfSelected,
                                onClick = { selectAppDestination(AppDestination.SYSTEM_PERFORMANCE) },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.SYSTEM_PERF,
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1),
                                        contentDescription = stringResource(R.string.nav_system_performance),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = perfSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_system_performance)) },
                                modifier = Modifier.testTag("nav_rail_system_performance")
                            )
                            val toolsSelected = !isSniDpiSelected && uiState.currentDestination == AppDestination.TOOLS
                            NavigationRailItem(
                                selected = toolsSelected,
                                onClick = { selectAppDestination(AppDestination.TOOLS) },
                                icon = {
                                    AuroraAnimatedTabIcon(
                                        tabId = BottomNavTabId.TOOLS,
                                        imageVector = if (isAuroraRail) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_designtools) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_designtools),
                                        contentDescription = stringResource(R.string.nav_tools),
                tint = androidx.compose.material3.LocalContentColor.current,
                                        size = 22.dp,
                                        selected = toolsSelected
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_tools)) },
                                modifier = Modifier.testTag("nav_rail_tools")
                            )
                        }
                    } else if (isPortraitVerticalRail && !isAutoHideVerticalRail && activeNavConfig.railSide == VerticalRailSide.LEFT) {
                        FloatingVerticalGlassRailBar(
                            currentDestination = uiState.currentDestination,
                            isConnectionInfoOpen = uiState.isConnectionInfoOpen,
                            onSelectFirewall = { selectAppDestination(AppDestination.FIREWALL) },
                            onSelectWebsites = { selectAppDestination(AppDestination.WEBSITES) },
                            onSelectDataUsage = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.OVERVIEW)
                            },
                            onSelectDnsProtection = { selectAppDestination(AppDestination.DNS) },
                            onSelectHotspot = { selectAppDestination(AppDestination.HOTSPOT) },
                            onSelectVpnGuard = { selectAppDestination(AppDestination.VPN_GUARD) },
                            isSniDpiSelected = isSniDpiSelected,
                            onSelectSniDpi = selectSniDpi,
                            currentDataUsageSubTab = uiState.dataUsageState.selectedSubTab,
                            onSelectWifi = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.WIFI)
                            },
                            onSelectSpeedTest = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.SPEED_TEST)
                            },
                            onSelectSystemPerformance = {
                                selectAppDestination(AppDestination.SYSTEM_PERFORMANCE)
                            },
                            onSelectTools = {
                                selectAppDestination(AppDestination.TOOLS)
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .nestedScroll(verticalRailNestedScroll)
                    ) {
                        val overlayLiquidState = LocalOverlayLiquidState.current
                        val nativeBackdropHolder = LocalNativeBackdropBlurHolder.current
                        val nativeContentLayer = LocalNativeContentLayer.current
                        val nativeContentOriginState = LocalNativeContentOrigin.current
                        val nativeContentDensity = LocalDensity.current
                        val bottomNavConfig = LocalBottomNavConfig.current
                        val activeScreenKey = resolveActiveNavTabId(
                            destination = uiState.currentDestination,
                            isSniDpiSelected = isSniDpiSelected,
                            dataUsageSubTab = uiState.dataUsageState.selectedSubTab
                        )
                        AnimatedContent(
                            targetState = activeScreenKey,
                            transitionSpec = {
                                if (reducedMotion) {
                                    (EnterTransition.None togetherWith ExitTransition.None)
                                        .using(SizeTransform(clip = false))
                                } else {
                                    val forward = navOrderIndex(targetState, bottomNavConfig.orderedTabIds) >=
                                        navOrderIndex(initialState, bottomNavConfig.orderedTabIds)
                                    val screenDuration = MotionTokens.screenDurationMillis(effectivePriority, reducedMotion)
                                    val fadeEnterMs = (screenDuration * 0.82f).toInt().coerceAtLeast(80)
                                    val exitMs = (screenDuration * 0.76f).toInt().coerceAtLeast(70)
                                    val enter = slideInHorizontally(
                                        animationSpec = tween(screenDuration, easing = FastOutSlowInEasing),
                                        initialOffsetX = { fullWidth -> if (forward) fullWidth / 6 else -fullWidth / 6 }
                                    ) + fadeIn(
                                        animationSpec = tween(fadeEnterMs, easing = FastOutSlowInEasing)
                                    ) + scaleIn(
                                        initialScale = 0.975f,
                                        animationSpec = tween(screenDuration, easing = FastOutSlowInEasing)
                                    )
                                    val exit = slideOutHorizontally(
                                        animationSpec = tween(exitMs, easing = FastOutSlowInEasing),
                                        targetOffsetX = { fullWidth -> if (forward) -fullWidth / 7 else fullWidth / 7 }
                                    ) + fadeOut(
                                        animationSpec = tween((exitMs * 0.78f).toInt().coerceAtLeast(60), easing = FastOutSlowInEasing)
                                    ) + scaleOut(
                                        targetScale = 0.985f,
                                        animationSpec = tween(exitMs, easing = FastOutSlowInEasing)
                                    )
                                    (enter togetherWith exit).using(SizeTransform(clip = false))
                                }
                            },
                            label = "destination_shared_axis",
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (overlayLiquidState != null) {
                                        Modifier.glassCaptureRoot(overlayLiquidState)
                                    } else Modifier
                                )
                                .then(
                                    if (nativeContentLayer != null) {
                                        Modifier.nativeBackdropContentModifier(
                                            layer = nativeContentLayer,
                                            originState = nativeContentOriginState,
                                            holder = nativeBackdropHolder
                                        )
                                    } else Modifier
                                )
                        ) { targetTab ->
                            if (targetTab == BottomNavTabId.SNI_DPI) {
                                SniDpiContent(
                                    state = uiState.websiteBlockerState,
                                    isFirewallActive = isFirewallActive,
                                    isVpnActive = uiState.vpnGuardState.runtimeState.connectionState == VpnGuardConnectionState.CONNECTED,
                                    onToggleHttpsProxy = viewModel::setHttpsProxyEnabled,
                                    onSelectProxyPort = viewModel::setHttpsProxyPort,
                                    onToggleProxyStripTracking = viewModel::setProxyStripTrackingParams,
                                    onSelectSniPreset = viewModel::selectSniProxyPreset,
                                    onSaveCustomSniProxy = viewModel::saveCustomSniProxy,
                                    onSelectDpiMode = viewModel::setDpiBypassMode,
                                    onSelectDpiChunkSize = viewModel::setDpiFragmentChunkSize,
                                    onToggleDpiIdleKeepAlive = viewModel::setDpiIdleKeepAliveEnabled,
                                    onToggleBlockQuic = viewModel::setBlockQuicForDpiBypass,
                                    onToggleAntiDnsPoison = viewModel::setAntiDnsPoisonEnabled,
                                    onSelectDnsTransportMode = viewModel::setDnsTransportMode,
                                    onFlushDpiCache = viewModel::flushDnsAndAutopilotCache,
                                    onCopiedProxyEndpoint = viewModel::notifyCopiedDnsHostname,
                                    onClearDnsLogs = viewModel::clearDnsLogs,
                                    onRequestEnableFirewall = onRequestEnableFirewall,
                                    onOpenDpiLogs = { viewModel.openVpnDpiLogs(VpnDpiLogCategory.DPI_BYPASS) },
                                    onAllowDomainTemporarily = viewModel::allowDomainTemporarily,
                                    onAllowDomainPermanently = viewModel::allowDomainPermanently,
                                    onBlockDomainPermanently = viewModel::blockDomainPermanently,
                                    onReportFalsePositive = viewModel::reportFalsePositive,
                                    onNotifyCopied = viewModel::notifyFilterLogAction
                                )
                            } else when (targetTab.toAppDestination()) {
                                AppDestination.DATA_USAGE -> {
                                    val liveTelemetry by viewModel.liveTelemetryFlow.collectAsStateWithLifecycle()
                                    val scopedDataUsageState = when (targetTab) {
                                        BottomNavTabId.WIFI ->
                                            uiState.dataUsageState.copy(selectedSubTab = DataUsageSubTab.WIFI)
                                        BottomNavTabId.SPEED_TEST ->
                                            uiState.dataUsageState.copy(selectedSubTab = DataUsageSubTab.SPEED_TEST)
                                        else -> if (
                                            uiState.dataUsageState.selectedSubTab == DataUsageSubTab.WIFI ||
                                            uiState.dataUsageState.selectedSubTab == DataUsageSubTab.SPEED_TEST
                                        ) {
                                            uiState.dataUsageState.copy(selectedSubTab = DataUsageSubTab.OVERVIEW)
                                        } else {
                                            uiState.dataUsageState
                                        }
                                    }
                                    val activeNetLabel = when (uiState.effectiveNetworkType) {
                                        ActiveNetworkType.WIFI -> stringResource(R.string.wifi_title)
                                        ActiveNetworkType.MOBILE_DATA ->
                                            stringResource(R.string.firewall_screen_network_mobile)
                                        ActiveNetworkType.OTHER ->
                                            stringResource(R.string.firewall_screen_network_other)
                                        ActiveNetworkType.NONE ->
                                            stringResource(R.string.firewall_screen_network_offline)
                                    }
                                    DataUsageContent(
                                        state = scopedDataUsageState,
                                        liveTelemetry = liveTelemetry,
                                        isFirewallActive = isFirewallActive,
                                        isDeepMonitorEnabled = uiState.preferences.isDeepMonitorEnabled,
                                        isHttpsProxyActive = uiState.vpnRuntimeState.isHttpsProxyActive,
                                        isStatusBarSpeedEnabled = uiState.preferences.isStatusBarSpeedEnabled,
                                        statusBarSpeedStyle = uiState.preferences.statusBarSpeedStyle,
                                        showStatusBarDailyUsage = uiState.preferences.showStatusBarDailyUsage,
                                        dataUsageLimit = uiState.preferences.dataUsageLimit,
                                        onToggleDataUsageLimit = viewModel::setDataUsageLimitEnabled,
                                        onSelectDataUsageLimitPeriod = viewModel::setDataUsageLimitPeriod,
                                        onSetDataUsageLimitBytes = viewModel::setDataUsageLimitBytes,
                                        dataSpikeAlert = uiState.preferences.dataSpikeAlert,
                                        onToggleDataSpikeAlerts = viewModel::setDataSpikeAlertsEnabled,
                                        onSetDataSpikeThresholdMb = viewModel::setDataSpikeThresholdMb,
                                        wifiProfiles = uiState.preferences.wifiProfiles,
                                        onSetWifiProfile = viewModel::setWifiProfile,
                                        loadIcon = viewModel::getAppIconBitmap,
                                        onSelectSubTab = viewModel::selectDataUsageSubTab,
                                        onTimeRangeChange = viewModel::setUsageTimeRange,
                                        onChartModeChange = viewModel::setUsageChartMode,
                                        onFilterCategoryChange = viewModel::setUsageFilterCategory,
                                        // Explicit user action: never served from the cached snapshot.
                                        onRefreshUsage = { viewModel.refreshDataUsage(force = true) },
                                        onClearHistory = viewModel::clearTrafficHistory,
                                        onInspectApp = viewModel::openAppDetails,
                                        onToggleStatusBarSpeed = onRequestToggleStatusBarSpeed,
                                        onSelectStatusBarStyle = viewModel::setStatusBarSpeedStyle,
                                        onToggleShowDailyUsage = viewModel::setShowStatusBarDailyUsage,
                                        onResetLiveSession = viewModel::resetLiveSessionStats,
                                        onRequestEnableFirewall = onRequestEnableFirewall,
                                        onToggleDeepMonitor = viewModel::setDeepMonitorEnabled,
                                        onSetShowLiveSitesFeed = viewModel::setShowLiveSitesFeed,
                                        onSiteFilterChange = viewModel::setSiteTrafficFilter,
                                        onSiteSearchQueryChange = viewModel::setSiteSearchQuery,
                                        onToggleCountryFilter = viewModel::toggleCountryFilter,
                                        onClearConnectionHistory = viewModel::clearConnectionHistory,
                                        onQuickBlockSite = viewModel::quickBlockSiteFromMonitor,
                                        onQuickAllowSite = viewModel::quickAllowSiteFromMonitor,
                                        onQuickBlockApp = viewModel::quickBlockAppFromMonitor,
                                        onQuickAllowApp = viewModel::quickAllowAppFromMonitor,
                                        onRunSecurityAudit = viewModel::runDeviceSecurityAudit,
                                        onOpenFlaggedSitesFromAudit = viewModel::openFlaggedSitesFromAudit,
                                        speedTestState = uiState.speedTestState,
                                        activeNetworkLabel = activeNetLabel,
                                        onStartSpeedTest = viewModel::startSpeedTest,
                                        onStopSpeedTest = viewModel::stopSpeedTest,
                                        onRunVideoTest = viewModel::startVideoPlaybackTest,
                                        onRefreshWifi = viewModel::refreshWifiDiagnostics,
                                        onClearObservedWifi = viewModel::clearObservedWifiHistory
                                    )
                                }

                                AppDestination.WEBSITES -> {
                                    WebsiteBlockerContent(
                                        state = uiState.websiteBlockerState,
                                        vpnRuntimeState = uiState.vpnRuntimeState,
                                        allManagedApps = uiState.allManagedApps,
                                        isFirewallActive = isFirewallActive,
                                        connectionDetails = uiState.connectionDetails,
                                        loadIcon = viewModel::getAppIconBitmap,
                                        onSelectFilterMode = viewModel::setWebsiteFilterMode,
                                        onAddWebsiteRule = viewModel::addWebsiteRule,
                                        onToggleWebsiteRuleEnabled = viewModel::toggleWebsiteRuleEnabled,
                                        onDeleteWebsiteRule = viewModel::deleteWebsiteRule,
                                        onClearWebsiteRules = viewModel::clearWebsiteRules,
                                        onToggleBypassApp = viewModel::toggleWebsiteBypassApp,
                                        onClearBypassApps = viewModel::clearWebsiteBypassApps,
                                        onToggleAdBlocker = viewModel::setAdBlockerEnabled,
                                        onToggleAdFilterList = viewModel::toggleAdFilterList,
                                        onSyncAdFilterLists = viewModel::syncAdFilterLists,
                                        onToggleEssentialPassthrough = viewModel::setEssentialPassthroughEnabled,
                                        onToggleUseDohUpstream = viewModel::setUseDohUpstream,
                                        onToggleHttpsProxy = viewModel::setHttpsProxyEnabled,
                                        onSelectProxyPort = viewModel::setHttpsProxyPort,
                                        onToggleProxyStripTracking = viewModel::setProxyStripTrackingParams,
                                        onToggleSafeSearch = viewModel::setSafeSearchEnabled,
                                        onSelectYoutubeMode = viewModel::setYoutubeRestrictedMode,
                                        onToggleYoutubeAdBlock = viewModel::setYoutubeAdBlockEnabled,
                                        onSelectSniPreset = viewModel::selectSniProxyPreset,
                                        onSaveCustomSniProxy = viewModel::saveCustomSniProxy,
                                        onSelectDpiMode = viewModel::setDpiBypassMode,
                                        onSelectDpiChunkSize = viewModel::setDpiFragmentChunkSize,
                                        onToggleDpiIdleKeepAlive = viewModel::setDpiIdleKeepAliveEnabled,
                                        onToggleBlockQuic = viewModel::setBlockQuicForDpiBypass,
                                        onToggleAntiDnsPoison = viewModel::setAntiDnsPoisonEnabled,
                                        onSelectDnsTransportMode = viewModel::setDnsTransportMode,
                                        onFlushDpiCache = viewModel::flushDnsAndAutopilotCache,
                                        onAddCustomAdFilterList = viewModel::addCustomAdFilterList,
                                        onDeleteCustomAdFilterList = viewModel::deleteCustomAdFilterList,
                                        onCopiedProxyEndpoint = viewModel::notifyCopiedDnsHostname,
                                        onClearDnsLogs = viewModel::clearDnsLogs,
                                        onRequestEnableFirewall = onRequestEnableFirewall,
                                        onOpenDnsProtection = viewModel::openDnsProtection,
                                        onOpenDpiLogs = { viewModel.openVpnDpiLogs(VpnDpiLogCategory.DPI_BYPASS) },
                                        onSelectSmartProtectionProfile = viewModel::applySmartProtectionProfile,
                                        onAllowDomainTemporarily = viewModel::allowDomainTemporarily,
                                        onAllowDomainPermanently = viewModel::allowDomainPermanently,
                                        onBlockDomainPermanently = viewModel::blockDomainPermanently,
                                        onReportFalsePositive = viewModel::reportFalsePositive,
                                        onImportWebsiteRules = viewModel::importWebsiteRules,
                                        onExportWebsiteRules = viewModel::exportWebsiteRulesText,
                                        onExportBackupJson = viewModel::exportAdBlockBackupJson,
                                        onRestoreBackupJson = viewModel::restoreAdBlockBackupJson,
                                        onNotifyCopied = viewModel::notifyFilterLogAction,
                                        familyProtectionState = uiState.familyProtectionState,
                                        onSetFamilySafeSearchMode = viewModel::setFamilySafeSearchMode,
                                        onSetFamilyYoutubeRestrictionMode = viewModel::setFamilyYoutubeRestrictionMode,
                                        onSetFamilyAdultContentFiltering = viewModel::setFamilyAdultContentFiltering,
                                        onSetFamilyEnabledProviders = viewModel::setFamilyEnabledProviders,
                                        onSetFamilyPolicyExceptions = viewModel::setFamilyPolicyExceptions,
                                        onDiscardFamilyPolicyDraft = viewModel::discardFamilyPolicyDraft,
                                        onSaveFamilyPolicy = viewModel::saveFamilyPolicy,
                                        customAdRules = customAdRules,
                                        customAdRuleOperation = customAdRuleOperation,
                                        onAddCustomAdRule = viewModel::addCustomAdRule,
                                        onUpdateCustomAdRule = viewModel::updateCustomAdRule,
                                        onToggleCustomAdRule = viewModel::toggleCustomAdRuleEnabled,
                                        onDeleteCustomAdRule = viewModel::deleteCustomAdRule,
                                        onClearCustomAdRuleOperation = viewModel::clearCustomAdRuleOperation
                                    )
                                }



                                AppDestination.DNS -> {
                                    DnsProtectionContent(
                                        connectionDetails = uiState.connectionDetails,
                                        preferences = uiState.preferences,
                                        isFirewallActive = isFirewallActive,
                                        vpnRuntimeState = uiState.vpnRuntimeState,
                                        probeState = uiState.dnsProbeState,
                                        dnsPingAllState = uiState.dnsPingAllState,
                                        leakTestState = uiState.dnsLeakTestState,
                                        dnsCheckState = uiState.dnsCheckState,
                                        onSelectUpstreamDns = viewModel::selectUpstreamDns,
                                        onSaveCustomDns = viewModel::saveCustomDnsEndpoints,
                                        onToggleDohUpstream = viewModel::setUseDohUpstream,
                                        onRunDnsCheck = viewModel::runDnsCheck,
                                        onRunDnsLeakTest = viewModel::runDnsLeakTest,
                                        onTestCloudflareDoh = viewModel::testCloudflareDoh,
                                        onPingAllDnsResolvers = viewModel::pingAllDnsResolvers,
                                        onSelectDpiMode = viewModel::setDpiBypassMode,
                                        onSelectDpiChunkSize = viewModel::setDpiFragmentChunkSize,
                                        onToggleDpiIdleKeepAlive = viewModel::setDpiIdleKeepAliveEnabled,
                                        onToggleBlockQuic = viewModel::setBlockQuicForDpiBypass,
                                        onToggleAntiDnsPoison = viewModel::setAntiDnsPoisonEnabled,
                                        onToggleDnsCache = viewModel::setDnsResponseCacheEnabled,
                                        onSelectDnsTransportMode = viewModel::setDnsTransportMode,
                                        onFlushDpiCache = viewModel::flushDnsAndAutopilotCache,
                                        onRequestEnableFirewall = onRequestEnableFirewall,
                                        onCopiedHostname = viewModel::notifyCopiedDnsHostname
                                    )
                                }

                                AppDestination.HOTSPOT -> {
                                    val hotspotContext = LocalContext.current
                                    // Android 17+ needs a runtime grant before the proxy may reach
                                    // LAN clients. Ask at the moment the user enables it, then run
                                    // the normal enable path either way: a denial is reported by
                                    // HotspotProxyManager in the proxy card instead of the switch
                                    // silently doing nothing.
                                    val localNetworkLauncher = rememberLauncherForActivityResult(
                                        contract = ActivityResultContracts.RequestPermission()
                                    ) { _ ->
                                        viewModel.setHotspotProxyEnabled(true)
                                    }
                                    val clockMillis by viewModel.clockMillisFlow.collectAsStateWithLifecycle()
                                    HotspotAndWifiContent(
                                        preferences = uiState.preferences,
                                        hotspotState = uiState.hotspotProxyState,
                                        connectionDetails = uiState.connectionDetails,
                                        idleStatus = uiState.wifiIdleStatus,
                                        nowMillis = clockMillis,
                                        onToggleHotspotProxy = { enabled ->
                                            if (enabled && !LocalNetworkPermission.isGranted(hotspotContext)) {
                                                localNetworkLauncher.launch(LocalNetworkPermission.PERMISSION)
                                            } else {
                                                viewModel.setHotspotProxyEnabled(enabled)
                                            }
                                        },
                                        onSelectHotspotPort = viewModel::setHotspotProxyPort,
                                        onToggleApplyNetGateFilters = viewModel::setHotspotApplyNetGateFilters,
                                        advancedPreferences = advancedPreferences,
                                        onToggleShareActiveTunnel = viewModel::setHotspotShareActiveTunnel,
                                        onToggleRequireApproval = viewModel::setHotspotRequireApproval,
                                        onApproveClient = viewModel::approveHotspotClient,
                                        onBlockClient = viewModel::blockHotspotClient,
                                        onSetClientProfile = viewModel::setHotspotClientProfile,
                                        onSetClientSpeedLimit = viewModel::setHotspotClientSpeedLimit,
                                        onToggleClientBlocked = viewModel::toggleHotspotClientBlocked,
                                        onSetClientDataCap = viewModel::setHotspotClientDataCap,
                                        onSetClientLabel = viewModel::setHotspotClientLabel,
                                        onResetClientStats = viewModel::resetHotspotClientStats,
                                        onClearAllHotspotStats = viewModel::clearAllHotspotStats,
                                        onRefreshHotspot = viewModel::refreshHotspotEnvironment,
                                        onCopiedEndpoint = viewModel::notifyCopiedHotspotEndpoint,
                                        onToggleGlobalWifiLock = { locked ->
                                            viewModel.setGlobalWifiBlocked(locked)
                                            if (locked && VpnService.prepare(context) != null) {
                                                onRequestEnableFirewall()
                                            }
                                        },
                                        onScheduleWifiTimer = { minutes ->
                                            viewModel.scheduleGlobalWifiTimer(minutes)
                                            if (VpnService.prepare(context) != null) {
                                                onRequestEnableFirewall()
                                            }
                                        },
                                        onCancelWifiTimer = viewModel::cancelGlobalWifiTimer,
                                        onToggleAutoIdleLock = { enabled ->
                                            viewModel.setAutoBlockWifiOnIdle(enabled)
                                            if (enabled && VpnService.prepare(context) != null) {
                                                onRequestEnableFirewall()
                                            }
                                        },
                                        onToggleAutoBlockOnWifi = { enabled ->
                                            viewModel.setAutoBlockWifiOnWifi(enabled)
                                            if (enabled && VpnService.prepare(context) != null) {
                                                onRequestEnableFirewall()
                                            }
                                        },
                                        onSelectIdleMinutes = viewModel::setAutoBlockWifiIdleMinutes,
                                        onToggleOpenPanelNotify = viewModel::setAutoBlockWifiOpenPanelNotify
                                    )
                                }

                                AppDestination.VPN_GUARD -> {
                                    val clockMillis by viewModel.clockMillisFlow.collectAsStateWithLifecycle()
                                    VpnGuardContent(
                                        state = uiState.vpnGuardState,
                                        allManagedApps = uiState.allManagedApps,
                                        isLocalFirewallActive = isFirewallActive,
                                        isFirewallEnabled = uiState.preferences.isFirewallEnabled,
                                        dpiBypassMode = uiState.preferences.dpiBypassMode,
                                        nowMillis = clockMillis,
                                        loadIcon = viewModel::getAppIconBitmap,
                                        onSelectSubTab = viewModel::selectVpnGuardSubTab,
                                        onSelectProfile = viewModel::selectVpnGuardProfile,
                                        onImportWireGuardConfig = viewModel::importWireGuardConfig,
                                        onGenerateWarpProfile = viewModel::generateWarpProfile,
                                        onGenerateKeypairTemplate = viewModel::generateWireGuardKeypairTemplate,
                                        onUpdateProfileRouting = viewModel::updateVpnGuardProfileRouting,
                                        onDeleteProfile = viewModel::deleteVpnGuardProfile,
                                        onUpdateProfileCredentials = viewModel::updateVpnGuardProfileCredentials,
                                        onConnectProfile = viewModel::connectVpnGuardProfile,
                                        onDisconnect = viewModel::disconnectVpnGuard,
                                        onRefreshVpnGate = viewModel::refreshVpnGateServers,
                                        onVpnGateSearchChange = viewModel::setVpnGateSearchQuery,
                                        onVpnGateSortChange = viewModel::setVpnGateSortMode,
                                        onNotifyMessage = viewModel::notifyVpnGuardMessage,
                                        onOpenVpnLogs = { viewModel.openVpnDpiLogs(VpnDpiLogCategory.VPN_GUARD) },
                                        advancedPreferences = advancedPreferences,
                                        vpnRuntimeState = uiState.vpnRuntimeState,
                                        onToggleKillSwitch = viewModel::setKillSwitchEnabled,
                                        recoveryPending = recoveryPending,
                                        onConnectVpnGateServer = viewModel::connectVpnGateServerDirect,
                                        onSaveVpnGateServer = viewModel::saveVpnGateServerProfile,
                                        onApplySplitTunnelPreset = viewModel::applySplitTunnelPreset,
                                        onFetchRiseupVpn = viewModel::fetchRiseupVpnProfiles,
                                        onFetchProtonVpn = viewModel::fetchProtonFreeProfiles,
                                        onFetchCommunityOvpn = viewModel::fetchCommunityFreeOvpnProfiles,
                                        onRefreshRiseup = viewModel::refreshRiseupServers,
                                        onRiseupSearchChange = viewModel::setRiseupSearchQuery,
                                        onConnectRiseupServer = viewModel::connectRiseupServerDirect,
                                        onSaveRiseupServer = viewModel::saveRiseupServerProfile,
                                        onRefreshPublicOpenVpn = viewModel::refreshPublicOpenVpnServers,
                                        onPublicOpenVpnSearchChange = viewModel::setPublicOpenVpnSearchQuery,
                                        onConnectPublicOpenVpnServer = viewModel::connectPublicOpenVpnServerDirect,
                                        onSavePublicOpenVpnServer = viewModel::savePublicOpenVpnServerProfile
                                    )
                                }

                                AppDestination.SYSTEM_PERFORMANCE -> {
                                    val liveTelemetry by viewModel.liveTelemetryFlow.collectAsStateWithLifecycle()
                                    SystemPerformanceContent(
                                        uiState = uiState.copy(liveTelemetry = liveTelemetry),
                                        onOpenSelfTest = { showSelfTest = true },
                                        onRequestEnableFirewall = onRequestEnableFirewall,
                                        onDisableFirewall = viewModel::disableFirewall,
                                        onOpenDnsProtection = { selectAppDestination(AppDestination.DNS) },
                                        onOpenVpnHub = { selectAppDestination(AppDestination.VPN_GUARD) },
                                        onOpenSniDpi = { isSniDpiSelected = true },
                                        onToggleLowPowerMode = viewModel::setLowPowerMode,
                                        onToggleDeepMonitor = viewModel::setDeepMonitorEnabled,
                                        onResetNetworkStats = viewModel::resetLiveSessionStats,
                                        advancedPreferences = advancedPreferences,
                                        onHealthAction = { action ->
                                            when (action.kind) {
                                                com.aistudio.netgate.health.HealthActionKind.ENABLE_FIREWALL ->
                                                    onRequestEnableFirewall()
                                                com.aistudio.netgate.health.HealthActionKind.NOTIFICATIONS ->
                                                    runCatching {
                                                        context.startActivity(
                                                            android.content.Intent(
                                                                android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                                                            ).apply {
                                                                putExtra(
                                                                    android.provider.Settings.EXTRA_APP_PACKAGE,
                                                                    context.packageName
                                                                )
                                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                        )
                                                    }
                                                com.aistudio.netgate.health.HealthActionKind.BATTERY_OPTIMIZATION ->
                                                    viewModel.requestBatteryOptimizationExemption()
                                                com.aistudio.netgate.health.HealthActionKind.USAGE_ACCESS ->
                                                    runCatching {
                                                        context.startActivity(
                                                            android.content.Intent(
                                                                android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS
                                                            ).apply {
                                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                        )
                                                    }
                                                com.aistudio.netgate.health.HealthActionKind.DNS_SETTINGS ->
                                                    selectAppDestination(AppDestination.DNS)
                                                com.aistudio.netgate.health.HealthActionKind.DPI_SETTINGS ->
                                                    isSniDpiSelected = true
                                                com.aistudio.netgate.health.HealthActionKind.VPN_GUARD ->
                                                    selectAppDestination(AppDestination.VPN_GUARD)
                                                                                                com.aistudio.netgate.health.HealthActionKind.SELF_TEST -> {
                                                    selfTestInitialGroup = action.target
                                                    showSelfTest = true
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                AppDestination.TOOLS -> {
                                    ToolsContent(
                                        modifier = Modifier.fillMaxSize(),
                                        onOpenFeature = { source ->
                                            when (source) {
                                                com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource.ADBLOCK -> selectAppDestination(AppDestination.WEBSITES)
                                                com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource.DNS -> selectAppDestination(AppDestination.DNS)
                                                com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource.FIREWALL -> selectAppDestination(AppDestination.FIREWALL)
                                                com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource.SNI -> selectSniDpi()
                                                com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource.VPN -> selectAppDestination(AppDestination.VPN_GUARD)
                                                com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource.DPI -> selectSniDpi()
                                                com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource.HOTSPOT -> selectAppDestination(AppDestination.HOTSPOT)
                                            }
                                        }
                                    )
                                }

                                AppDestination.FIREWALL -> {
                                    val websiteState = uiState.websiteBlockerState
                                    val activeBlocklistCount = websiteState.blocklistRules.count { it.isEnabled }
                                    val activeWhitelistCount = websiteState.whitelistRules.count { it.isEnabled }
                                    val websiteRulesCount = when {
                                        websiteState.filterMode == WebsiteFilterMode.WHITELIST_ONLY -> activeWhitelistCount
                                        activeBlocklistCount > 0 -> activeBlocklistCount
                                        activeWhitelistCount > 0 -> activeWhitelistCount
                                        else -> 0
                                    }
                                    val websiteRulesBadge = when {
                                        websiteState.filterMode == WebsiteFilterMode.WHITELIST_ONLY ->
                                            stringResource(
                                                R.string.firewall_screen_whitelist_count,
                                                activeWhitelistCount
                                            )
                                        activeBlocklistCount == 0 && activeWhitelistCount > 0 ->
                                            stringResource(
                                                R.string.firewall_screen_whitelist_count,
                                                activeWhitelistCount
                                            )
                                        else ->
                                            stringResource(
                                                R.string.firewall_screen_blocklist_count,
                                                activeBlocklistCount
                                            )
                                    }
                                    val dnsSummary = if (
                                        uiState.preferences.selectedUpstreamDns == UpstreamDnsServer.CUSTOM_DNS
                                    ) {
                                        uiState.preferences.customUdpDnsIp.ifBlank {
                                            stringResource(R.string.firewall_screen_custom_dns)
                                        }
                                    } else {
                                        uiState.preferences.selectedUpstreamDns.primaryUdpIp
                                    }
                                    val openWebsitesTab: () -> Unit = {
                                        if (uiState.isSelectionMode) {
                                            viewModel.exitSelectionMode()
                                        }
                                        selectedFirewallTab = FirewallContentTab.WEBSITES
                                    }

                                    if (isWideLayout) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 20.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .width(360.dp)
                                                    .fillMaxHeight()
                                                    .verticalScroll(rememberScrollState())
                                            ) {
                                                FirewallHeaderCard(
                                                    isFirewallActive = isFirewallActive,
                                                    connectionDetails = uiState.connectionDetails,
                                                    totalAppsCount = uiState.allManagedApps.size,
                                                    wifiBlockedCount = uiState.wifiBlockedCount,
                                                    dataBlockedCount = uiState.dataBlockedCount,
                                                    activeBlockedNowCount = uiState.vpnRuntimeState.blockedActivePackagesCount,
                                                    isAdBlockerEnabled = uiState.preferences.isAdBlockerEnabled,
                                                    blockedAdsCount = uiState.vpnRuntimeState.blockedAdsCount,
                                                    liveTelemetryFlow = viewModel.liveTelemetryFlow,
                                                    isGlobalWifiBlocked = uiState.preferences.globalWifiBlocked,
                                                    isHotspotProxyActive = uiState.hotspotProxyState.isProxyRunning,
                                                    isFirewallEnabled = uiState.preferences.isFirewallEnabled,
                                                    isKillSwitchActive = uiState.vpnRuntimeState.isKillSwitchActive,
                                                    isVpnGuardActive = vpnGuardRuntimeState.connectionState == VpnGuardConnectionState.CONNECTED,
                                                    isVpnGuardConnecting = vpnGuardRuntimeState.connectionState == VpnGuardConnectionState.CONNECTING,
                                                    isVpnGuardDisconnecting = vpnGuardRuntimeState.connectionState == VpnGuardConnectionState.DISCONNECTING,
                                                    vpnGuardError = vpnGuardRuntimeState.errorMessage,
                                                    vpnGuardProfileLabel = vpnGuardRuntimeState.activeProfileName,
                                                    vpnGuardAccentColor = uiState.vpnGuardState.currentProviderAccent(),
                                                    blockedWebsitesCount = websiteRulesCount,
                                                    websiteRulesBadgeText = websiteRulesBadge,
                                                    dnsSummaryLabel = dnsSummary,
                                                    tunnelError = uiState.vpnRuntimeState.tunnelError,
                                                    isServiceRunning = uiState.vpnRuntimeState.isServiceRunning,
                                                    isTunnelActive = uiState.vpnRuntimeState.isTunnelActive,
                                                    tunnelMode = uiState.vpnRuntimeState.tunnelMode,
                                                    onToggleFirewall = { enable ->
                                                        if (enable) onRequestEnableFirewall() else viewModel.disableFirewall()
                                                    },
                                                    onOpenConnectionInfo = viewModel::openConnectionInfo,
                                                    onOpenDnsProtection = viewModel::openDnsProtection,
                                                    onOpenSpeedTest = viewModel::openSpeedTest,
                                                    onOpenAdBlocker = { selectAppDestination(AppDestination.WEBSITES) },
                                                    onOpenWebsitesTab = openWebsitesTab,
                                                    onOpenNetworkMonitor = { selectAppDestination(AppDestination.DATA_USAGE) },
                                                    onOpenHotspot = { selectAppDestination(AppDestination.HOTSPOT) },
                                                    onOpenVpnGuard = { selectAppDestination(AppDestination.VPN_GUARD) }
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                FirewallSegmentedTabToggle(
                                                    selectedTab = selectedFirewallTab,
                                                    totalAppsCount = uiState.allManagedApps.size,
                                                    onSelectTab = { tab ->
                                                        if (tab == FirewallContentTab.WEBSITES && uiState.isSelectionMode) {
                                                            viewModel.exitSelectionMode()
                                                        }
                                                        selectedFirewallTab = tab
                                                    }
                                                )
                                                if (selectedFirewallTab == FirewallContentTab.ALL_APPS) {
                                                    Spacer(modifier = Modifier.height(12.dp))
                                                    SearchAndFiltersBlock(
                                                        uiState = uiState,
                                                        onSearchQueryChange = viewModel::onSearchQueryChange,
                                                        onFilterModeChange = viewModel::onFilterModeChange
                                                    )
                                                }
                                            }

                                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                                if (selectedFirewallTab == FirewallContentTab.ALL_APPS) {
                                                    AppsCollectionContent(
                                                        uiState = uiState,
                                                        isGrid = true,
                                                        viewModel = viewModel,
                                                        bottomPadding = if (uiState.isSelectionMode) 168.dp else 24.dp,
                                                        appUsageToday = appUsageToday
                                                    )
                                                } else {
                                                    LazyColumn(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .testTag("firewall_websites_list"),
                                                        contentPadding = PaddingValues(bottom = 20.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        websiteManagementItems(
                                                            state = websiteState,
                                                            isFirewallActive = isFirewallActive,
                                                            connectionDetails = uiState.connectionDetails,
                                                            domainInput = websiteDomainInput,
                                                            selectedSection = selectedWebsiteSection,
                                                            filteredBypassApps = filteredBypassApps,
                                                            appSearchQuery = bypassAppSearchQuery,
                                                            loadIcon = viewModel::getAppIconBitmap,
                                                            onDomainInputChange = { websiteDomainInput = it },
                                                            onSelectFilterMode = viewModel::setWebsiteFilterMode,
                                                            onRequestEnableFirewall = onRequestEnableFirewall,
                                                            onOpenDnsProtection = viewModel::openDnsProtection,
                                                            onAllowDomainPermanently = viewModel::allowDomainPermanently,
                                                            onBlockDomainPermanently = viewModel::blockDomainPermanently,
                                                            onAllowDomainTemporarily = viewModel::allowDomainTemporarily,
                                                            onSelectSection = { selectedWebsiteSection = it },
                                                            onClearWebsiteRules = viewModel::clearWebsiteRules,
                                                            onClearBypassApps = viewModel::clearWebsiteBypassApps,
                                                            onOpenImport = { isImportRulesDialogOpen = true },
                                                            onOpenExport = {
                                                                coroutineScope.launch {
                                                                    exportRulesPayload = viewModel.exportWebsiteRulesText()
                                                                    isExportRulesDialogOpen = true
                                                                }
                                                            },
                                                            onOpenBackupRestore = {
                                                                coroutineScope.launch {
                                                                    exportBackupPayload = viewModel.exportAdBlockBackupJson()
                                                                    isBackupRestoreDialogOpen = true
                                                                }
                                                            },
                                                            onAppSearchQueryChange = { bypassAppSearchQuery = it },
                                                            onToggleWebsiteRuleEnabled = viewModel::toggleWebsiteRuleEnabled,
                                                            onDeleteWebsiteRule = viewModel::deleteWebsiteRule,
                                                            onToggleBypassApp = viewModel::toggleWebsiteBypassApp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .widthIn(max = 680.dp)
                                                    .align(Alignment.TopCenter)
                                            ) {
                                                val firewallHeaderBlock: @Composable () -> Unit = {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(bottom = 4.dp)
                                                    ) {
                                                        FirewallHeaderCard(
                                                            isFirewallActive = isFirewallActive,
                                                            connectionDetails = uiState.connectionDetails,
                                                            totalAppsCount = uiState.allManagedApps.size,
                                                            wifiBlockedCount = uiState.wifiBlockedCount,
                                                            dataBlockedCount = uiState.dataBlockedCount,
                                                            activeBlockedNowCount = uiState.vpnRuntimeState.blockedActivePackagesCount,
                                                            isAdBlockerEnabled = uiState.preferences.isAdBlockerEnabled,
                                                            blockedAdsCount = uiState.vpnRuntimeState.blockedAdsCount,
                                                            liveTelemetryFlow = viewModel.liveTelemetryFlow,
                                                            isGlobalWifiBlocked = uiState.preferences.globalWifiBlocked,
                                                            isHotspotProxyActive = uiState.hotspotProxyState.isProxyRunning,
                                                            isFirewallEnabled = uiState.preferences.isFirewallEnabled,
                                                            isKillSwitchActive = uiState.vpnRuntimeState.isKillSwitchActive,
                                                            isVpnGuardActive = vpnGuardRuntimeState.connectionState == VpnGuardConnectionState.CONNECTED,
                                                            isVpnGuardConnecting = vpnGuardRuntimeState.connectionState == VpnGuardConnectionState.CONNECTING,
                                                            isVpnGuardDisconnecting = vpnGuardRuntimeState.connectionState == VpnGuardConnectionState.DISCONNECTING,
                                                            vpnGuardError = vpnGuardRuntimeState.errorMessage,
                                                            vpnGuardProfileLabel = vpnGuardRuntimeState.activeProfileName,
                                                            vpnGuardAccentColor = uiState.vpnGuardState.currentProviderAccent(),
                                                            blockedWebsitesCount = websiteRulesCount,
                                                            websiteRulesBadgeText = websiteRulesBadge,
                                                            dnsSummaryLabel = dnsSummary,
                                                            tunnelError = uiState.vpnRuntimeState.tunnelError,
                                                    isServiceRunning = uiState.vpnRuntimeState.isServiceRunning,
                                                    isTunnelActive = uiState.vpnRuntimeState.isTunnelActive,
                                                    tunnelMode = uiState.vpnRuntimeState.tunnelMode,
                                                            onToggleFirewall = { enable ->
                                                                if (enable) onRequestEnableFirewall() else viewModel.disableFirewall()
                                                            },
                                                            onOpenConnectionInfo = viewModel::openConnectionInfo,
                                                            onOpenDnsProtection = viewModel::openDnsProtection,
                                                            onOpenSpeedTest = viewModel::openSpeedTest,
                                                            onOpenAdBlocker = { selectAppDestination(AppDestination.WEBSITES) },
                                                            onOpenWebsitesTab = openWebsitesTab,
                                                            onOpenNetworkMonitor = { selectAppDestination(AppDestination.DATA_USAGE) },
                                                            onOpenHotspot = { selectAppDestination(AppDestination.HOTSPOT) },
                                                            onOpenVpnGuard = { selectAppDestination(AppDestination.VPN_GUARD) }
                                                        )
                                                        Spacer(
                                                            modifier = Modifier.height(
                                                                if (LocalRawThemeStyle.current.isQuantumPrism) 12.dp else 14.dp
                                                            )
                                                        )
                                                        FirewallSegmentedTabToggle(
                                                            selectedTab = selectedFirewallTab,
                                                            totalAppsCount = uiState.allManagedApps.size,
                                                            onSelectTab = { tab ->
                                                                if (tab == FirewallContentTab.WEBSITES && uiState.isSelectionMode) {
                                                                    viewModel.exitSelectionMode()
                                                                }
                                                                selectedFirewallTab = tab
                                                            }
                                                        )
                                                    }
                                                }

                                                if (selectedFirewallTab == FirewallContentTab.ALL_APPS) {
                                                    AppsCollectionContent(
                                                        uiState = uiState,
                                                        isGrid = false,
                                                        viewModel = viewModel,
                                                        bottomPadding = rememberBottomNavClearancePadding(
                                                            extraPadding = if (uiState.isSelectionMode) 56.dp else 0.dp
                                                        ),
                                                        appUsageToday = appUsageToday,
                                                        headerContent = {
                                                            firewallHeaderBlock()
                                                        },
                                                        searchFiltersContent = {
                                                            SearchAndFiltersBlock(
                                                                uiState = uiState,
                                                                onSearchQueryChange = viewModel::onSearchQueryChange,
                                                                onFilterModeChange = viewModel::onFilterModeChange
                                                            )
                                                        }
                                                    )
                                                } else {
                                                    LazyColumn(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .testTag("firewall_websites_list"),
                                                        contentPadding = PaddingValues(
                                                            start = 16.dp,
                                                            end = 16.dp,
                                                            top = 8.dp,
                                                            bottom = rememberBottomNavClearancePadding()
                                                        ),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        item(key = "firewall_websites_header") {
                                                            firewallHeaderBlock()
                                                        }
                                                        websiteManagementItems(
                                                            state = websiteState,
                                                            isFirewallActive = isFirewallActive,
                                                            connectionDetails = uiState.connectionDetails,
                                                            domainInput = websiteDomainInput,
                                                            selectedSection = selectedWebsiteSection,
                                                            filteredBypassApps = filteredBypassApps,
                                                            appSearchQuery = bypassAppSearchQuery,
                                                            loadIcon = viewModel::getAppIconBitmap,
                                                            onDomainInputChange = { websiteDomainInput = it },
                                                            onSelectFilterMode = viewModel::setWebsiteFilterMode,
                                                            onRequestEnableFirewall = onRequestEnableFirewall,
                                                            onOpenDnsProtection = viewModel::openDnsProtection,
                                                            onAllowDomainPermanently = viewModel::allowDomainPermanently,
                                                            onBlockDomainPermanently = viewModel::blockDomainPermanently,
                                                            onAllowDomainTemporarily = viewModel::allowDomainTemporarily,
                                                            onSelectSection = { selectedWebsiteSection = it },
                                                            onClearWebsiteRules = viewModel::clearWebsiteRules,
                                                            onClearBypassApps = viewModel::clearWebsiteBypassApps,
                                                            onOpenImport = { isImportRulesDialogOpen = true },
                                                            onOpenExport = {
                                                                coroutineScope.launch {
                                                                    exportRulesPayload = viewModel.exportWebsiteRulesText()
                                                                    isExportRulesDialogOpen = true
                                                                }
                                                            },
                                                            onOpenBackupRestore = {
                                                                coroutineScope.launch {
                                                                    exportBackupPayload = viewModel.exportAdBlockBackupJson()
                                                                    isBackupRestoreDialogOpen = true
                                                                }
                                                            },
                                                            onAppSearchQueryChange = { bypassAppSearchQuery = it },
                                                            onToggleWebsiteRuleEnabled = viewModel::toggleWebsiteRuleEnabled,
                                                            onDeleteWebsiteRule = viewModel::deleteWebsiteRule,
                                                            onToggleBypassApp = viewModel::toggleWebsiteBypassApp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isWideLayout &&
                            !uiState.isSelectionMode &&
                            activeNavConfig.navStyle != BottomNavStyle.VERTICAL_RAIL,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        FloatingFrostedNavBar(
                            accentColor = if (isFirewallActive) EmeraldPrimary else BlockedRed,
                            vpnAccentColor = uiState.vpnGuardState.currentProviderAccent(),
                            currentDestination = uiState.currentDestination,
                            isConnectionInfoOpen = uiState.isConnectionInfoOpen,
                            onSelectFirewall = { selectAppDestination(AppDestination.FIREWALL) },
                            onSelectWebsites = { selectAppDestination(AppDestination.WEBSITES) },
                            onSelectDataUsage = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.OVERVIEW)
                            },
                            onSelectDnsProtection = { selectAppDestination(AppDestination.DNS) },
                            onSelectHotspot = { selectAppDestination(AppDestination.HOTSPOT) },
                            onSelectVpnGuard = { selectAppDestination(AppDestination.VPN_GUARD) },
                            isSniDpiSelected = isSniDpiSelected,
                            onSelectSniDpi = selectSniDpi,
                            currentDataUsageSubTab = uiState.dataUsageState.selectedSubTab,
                            onSelectWifi = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.WIFI)
                            },
                            onSelectSpeedTest = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.SPEED_TEST)
                            },
                            onSelectSystemPerformance = {
                                selectAppDestination(AppDestination.SYSTEM_PERFORMANCE)
                            },
                            onSelectTools = {
                                selectAppDestination(AppDestination.TOOLS)
                            }
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.isSelectionMode &&
                            uiState.currentDestination == AppDestination.FIREWALL &&
                            !isSniDpiSelected,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        val visiblePackages = uiState.filteredApps.map { it.packageName }.toSet()
                        val allVisibleSelected = visiblePackages.isNotEmpty() &&
                            visiblePackages.all { it in uiState.selectedPackages }

                        BatchSelectionBar(
                            selectedCount = uiState.selectedPackages.size,
                            allVisibleSelected = allVisibleSelected,
                            onSelectAll = viewModel::selectAllVisible,
                            onClearSelection = viewModel::clearSelection,
                            onExitSelection = viewModel::exitSelectionMode,
                            onApplyBatchAction = viewModel::applyBatchAction
                        )
                    }

                    if (isAutoHideVerticalRail) {
                        FloatingVerticalGlassRailBar(
                            currentDestination = uiState.currentDestination,
                            isConnectionInfoOpen = uiState.isConnectionInfoOpen,
                            onSelectFirewall = { selectAppDestination(AppDestination.FIREWALL) },
                            onSelectWebsites = { selectAppDestination(AppDestination.WEBSITES) },
                            onSelectDataUsage = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.OVERVIEW)
                            },
                            onSelectDnsProtection = { selectAppDestination(AppDestination.DNS) },
                            onSelectHotspot = { selectAppDestination(AppDestination.HOTSPOT) },
                            onSelectVpnGuard = { selectAppDestination(AppDestination.VPN_GUARD) },
                            isSniDpiSelected = isSniDpiSelected,
                            onSelectSniDpi = selectSniDpi,
                            currentDataUsageSubTab = uiState.dataUsageState.selectedSubTab,
                            onSelectWifi = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.WIFI)
                            },
                            onSelectSpeedTest = {
                                selectAppDestination(AppDestination.DATA_USAGE)
                                viewModel.selectDataUsageSubTab(DataUsageSubTab.SPEED_TEST)
                            },
                            onSelectSystemPerformance = {
                                selectAppDestination(AppDestination.SYSTEM_PERFORMANCE)
                            },
                            onSelectTools = {
                                selectAppDestination(AppDestination.TOOLS)
                            },
                            isAutoHideMode = true,
                            autoHideVisible = isAutoHideRailVisible,
                            onRevealAutoHide = {
                                isAutoHideRailVisible = true
                                autoHideInteractionNonce++
                            },
                            onHideAutoHide = {
                                isAutoHideRailVisible = false
                            },
                            onTabInteraction = {
                                autoHideInteractionNonce++
                            },
                            modifier = Modifier.align(
                                if (activeNavConfig.railSide == VerticalRailSide.LEFT) {
                                    Alignment.CenterStart
                                } else {
                                    Alignment.CenterEnd
                                }
                            )
                        )
                    }
                }
                if (isPortraitVerticalRail && !isAutoHideVerticalRail && activeNavConfig.railSide == VerticalRailSide.RIGHT) {
                    FloatingVerticalGlassRailBar(
                        currentDestination = uiState.currentDestination,
                        isConnectionInfoOpen = uiState.isConnectionInfoOpen,
                        onSelectFirewall = { selectAppDestination(AppDestination.FIREWALL) },
                        onSelectWebsites = { selectAppDestination(AppDestination.WEBSITES) },
                        onSelectDataUsage = {
                            selectAppDestination(AppDestination.DATA_USAGE)
                            viewModel.selectDataUsageSubTab(DataUsageSubTab.OVERVIEW)
                        },
                        onSelectDnsProtection = { selectAppDestination(AppDestination.DNS) },
                        onSelectHotspot = { selectAppDestination(AppDestination.HOTSPOT) },
                        onSelectVpnGuard = { selectAppDestination(AppDestination.VPN_GUARD) },
                        isSniDpiSelected = isSniDpiSelected,
                        onSelectSniDpi = selectSniDpi,
                        currentDataUsageSubTab = uiState.dataUsageState.selectedSubTab,
                        onSelectWifi = {
                            selectAppDestination(AppDestination.DATA_USAGE)
                            viewModel.selectDataUsageSubTab(DataUsageSubTab.WIFI)
                        },
                        onSelectSpeedTest = {
                            selectAppDestination(AppDestination.DATA_USAGE)
                            viewModel.selectDataUsageSubTab(DataUsageSubTab.SPEED_TEST)
                        },
                        onSelectSystemPerformance = {
                            selectAppDestination(AppDestination.SYSTEM_PERFORMANCE)
                        },
                        onSelectTools = {
                            selectAppDestination(AppDestination.TOOLS)
                        }
                    )
                }
            }
        }
        }

        AnimatedVisibility(
            visible = isNotificationsOpen,
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 6 }
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 6 }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            val netLabel = when (uiState.effectiveNetworkType) {
                com.aistudio.netgate.data.model.ActiveNetworkType.WIFI -> "Wi-Fi"
                com.aistudio.netgate.data.model.ActiveNetworkType.MOBILE_DATA -> "Mobile Data"
                com.aistudio.netgate.data.model.ActiveNetworkType.OTHER -> "Other"
                com.aistudio.netgate.data.model.ActiveNetworkType.NONE -> "Offline"
            }
            val networkSnapshot = "$netLabel • Firewall ${if (isFirewallActive) "On" else "Off"}"
            NotificationCenterPage(
                notifications = notifications,
                unreadCount = unreadNotificationCount,
                networkSnapshot = networkSnapshot,
                onMarkRead = viewModel::markNotificationRead,
                onMarkAllRead = viewModel::markAllNotificationsRead,
                onClearRead = viewModel::clearReadNotifications,
                onDeleteNotification = viewModel::deleteNotification,
                onNavigateAction = { item ->
                    when (item.actionType) {
                        AppNotificationActionType.OPEN_FIREWALL -> {
                            selectAppDestination(AppDestination.FIREWALL)
                            selectedFirewallTab = FirewallContentTab.ALL_APPS
                        }
                        AppNotificationActionType.OPEN_VPN -> selectAppDestination(AppDestination.VPN_GUARD)
                        AppNotificationActionType.OPEN_WEBSITES -> selectAppDestination(AppDestination.WEBSITES)
                        AppNotificationActionType.OPEN_DPI_BYPASS -> selectSniDpi()
                        AppNotificationActionType.OPEN_DNS -> selectAppDestination(AppDestination.DNS)
                        AppNotificationActionType.OPEN_HOTSPOT -> selectAppDestination(AppDestination.HOTSPOT)
                        AppNotificationActionType.OPEN_DATA_USAGE -> {
                            selectAppDestination(AppDestination.DATA_USAGE)
                            viewModel.selectDataUsageSubTab(DataUsageSubTab.OVERVIEW)
                        }
                        AppNotificationActionType.OPEN_WIFI -> {
                            selectAppDestination(AppDestination.DATA_USAGE)
                            viewModel.selectDataUsageSubTab(DataUsageSubTab.WIFI)
                        }
                        AppNotificationActionType.OPEN_SPEED_TEST -> {
                            selectAppDestination(AppDestination.DATA_USAGE)
                            viewModel.selectDataUsageSubTab(DataUsageSubTab.SPEED_TEST)
                        }
                        AppNotificationActionType.OPEN_SYSTEM_PERFORMANCE ->
                            selectAppDestination(AppDestination.SYSTEM_PERFORMANCE)
                        AppNotificationActionType.OPEN_TOOLS -> selectAppDestination(AppDestination.TOOLS)
                        AppNotificationActionType.OPEN_SETTINGS -> viewModel.openSettings()
                        AppNotificationActionType.OPEN_DIAGNOSTICS -> {
                            val category = when (item.category) {
                                com.aistudio.netgate.data.model.AppNotificationCategory.VPN ->
                                    VpnDpiLogCategory.VPN_GUARD
                                else -> VpnDpiLogCategory.ALL
                            }
                            viewModel.openVpnDpiLogs(category)
                        }
                        AppNotificationActionType.OPEN_PERMISSION_SETTINGS -> {
                            val launched = runCatching {
                                val intent = if (item.actionTarget == "battery") {
                                    android.content.Intent(
                                        android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                                    )
                                } else {
                                    android.content.Intent(
                                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        android.net.Uri.fromParts("package", context.packageName, null)
                                    )
                                }.apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                                context.startActivity(intent)
                            }.isSuccess
                            if (!launched) viewModel.openSettings()
                        }
                        AppNotificationActionType.NONE -> Unit
                    }
                },
                onDismiss = viewModel::closeNotifications
            )
        }
    }

    uiState.inspectedApp?.let { inspected ->
        val clockMillis by viewModel.clockMillisFlow.collectAsStateWithLifecycle()
        AppDetailBottomSheet(
            app = inspected,
            activeNetworkType = uiState.effectiveNetworkType,
            isFirewallActive = isFirewallActive,
            nowMillis = clockMillis,
            usage = uiState.dataUsageState.appItems.firstOrNull {
                it.packageName == inspected.packageName
            },
            loadIcon = viewModel::getAppIconBitmap,
            onUpdateRule = { blockWifi, blockData ->
                viewModel.setAppRules(inspected.packageName, blockWifi, blockData)
            },
            onScheduleTimer = { durationMinutes, target ->
                viewModel.scheduleAppTimer(inspected.packageName, durationMinutes, target)
                if (!isFirewallActive) {
                    onRequestEnableFirewall()
                }
            },
            onCancelTimer = {
                viewModel.cancelAppTimer(inspected.packageName)
            },
            onDismiss = viewModel::closeAppDetails
        )
    }

    if (uiState.isConnectionInfoOpen) {
        ConnectionInfoSheet(
            details = uiState.connectionDetails,
            onRefresh = viewModel::refreshConnectionDetails,
            onDismiss = viewModel::closeConnectionInfo,
            onRunPublicWifiSafety = viewModel::runPublicWifiSafetyCheck
        )
    }

    if (uiState.isSettingsOpen) {
        FirewallSettingsSheet(
            preferences = uiState.preferences,
            isFirewallActive = isFirewallActive,
            isTunnelActive = uiState.vpnRuntimeState.isTunnelActive,
            tunnelMode = uiState.vpnRuntimeState.tunnelMode,
            onThemeModeChange = viewModel::setThemeMode,
            onThemeStyleChange = viewModel::setThemeStyle,
            onToggleDynamicColor = viewModel::setUseDynamicColor,
            onBlurStyleChange = viewModel::setBlurEngineStyle,
            onBlurIntensityChange = viewModel::setBlurIntensity,
            onToggleBlurAnimation = viewModel::setBlurAnimationEnabled,
            onVisualPerformancePriorityChange = viewModel::setVisualPerformancePriority,
            onOpenBackgroundAnimation = {
                viewModel.closeSettings()
                showBackgroundSheet = true
            },
            onBackgroundAnimationChange = viewModel::setBackgroundAnimation,
            onAppIconChange = viewModel::setAppIconStyle,
            onToggleHapticsEnabled = viewModel::setHapticFeedbackEnabled,
            onHapticStrengthChange = viewModel::setHapticFeedbackStrength,
            onToggleNavHaptics = viewModel::setHapticNavEnabled,
            onToggleControlsHaptics = viewModel::setHapticControlsEnabled,
            onToggleAlertsHaptics = viewModel::setHapticAlertsEnabled,
            onToggleCardTouchHaptics = viewModel::setHapticCardTouchEnabled,
            onReplayStartupAnimation = {
                viewModel.closeSettings()
                onReplayStartupAnimation()
            },
            onToggleShowSystemApps = viewModel::setShowSystemApps,
            onToggleShowOfflineApps = viewModel::setShowOfflineApps,
            onToggleStatusBarSpeed = onRequestToggleStatusBarSpeed,
            onToggleDeepMonitor = viewModel::setDeepMonitorEnabled,
            onToggleFirewallPriority = viewModel::setFirewallPriority,
            onToggleExcludeFromRecents = viewModel::setExcludeFromRecents,
            onSelectStatusBarStyle = viewModel::setStatusBarSpeedStyle,
            onToggleShowDailyUsage = viewModel::setShowStatusBarDailyUsage,
            onToggleLowPowerMode = viewModel::setLowPowerMode,
            onToggleIncludeBetaUpdates = viewModel::setIncludeBetaUpdates,
            appUpdateState = uiState.appUpdateState,
            vpnDpiLogsCount = maxOf(uiState.vpnDpiLogs.size, appLogsCount),
            onCheckForUpdates = viewModel::checkForGitHubUpdates,
            onDownloadUpdate = viewModel::downloadAndInstallUpdate,
            advancedPreferences = advancedPreferences,
            currentWifiSsid = currentWifiSsid,
            onToggleAutoReconnect = viewModel::setAutoReconnectEnabled,
            onToggleAutoVpnUnknownWifi = viewModel::setAutoVpnOnUnknownWifi,
            onSetWifiTrusted = viewModel::setWifiTrusted,
            onOpenChangelog = viewModel::openChangelog,
            onOpenVpnDpiLogs = { viewModel.openVpnDpiLogs(VpnDpiLogCategory.ALL) },
            onExportSettings = viewModel::exportSettingsTo,
            onImportSettings = viewModel::importSettingsFrom,
            backupState = backupState,
            onExportBackup = { password ->
                val activity = context as? androidx.fragment.app.FragmentActivity
                val available = com.aistudio.netgate.security.BiometricLockController.isAvailable(context)
                val needsLock = com.aistudio.netgate.security.BiometricLockPolicy.shouldRequireUnlock(
                    enabled = true,
                    areaProtected = com.aistudio.netgate.security.BiometricAreaSettings.isProtected(context, "backup_export"),
                    available = available
                )
                if (needsLock && activity != null) {
                    com.aistudio.netgate.security.BiometricLockController.authenticate(
                        activity,
                        "Confirm backup export"
                    ) { success ->
                        if (success) viewModel.exportEncryptedBackup(password)
                        else com.aistudio.netgate.security.SecurityEventLog.record(
                            "BIOMETRIC_AUTH_FAILED",
                            "backup export"
                        )
                    }
                } else {
                    viewModel.exportEncryptedBackup(password)
                }
            },
            onImportBackup = { payload, password ->
                val activity = context as? androidx.fragment.app.FragmentActivity
                val available = com.aistudio.netgate.security.BiometricLockController.isAvailable(context)
                val needsLock = com.aistudio.netgate.security.BiometricLockPolicy.shouldRequireUnlock(
                    enabled = true,
                    areaProtected = com.aistudio.netgate.security.BiometricAreaSettings.isProtected(context, "backup_import"),
                    available = available
                )
                if (needsLock && activity != null) {
                    com.aistudio.netgate.security.BiometricLockController.authenticate(
                        activity,
                        "Confirm backup import"
                    ) { success ->
                        if (success) viewModel.importEncryptedBackup(payload, password)
                        else com.aistudio.netgate.security.SecurityEventLog.record(
                            "BIOMETRIC_AUTH_FAILED",
                            "backup import"
                        )
                    }
                } else {
                    viewModel.importEncryptedBackup(payload, password)
                }
            },
            onClearBackupState = viewModel::clearBackupState,
            onOpenSecurityAudit = { showSecurityAudit = true },
            onOpenSelfTest = { showSelfTest = true },
            selfTestScheduleEnabled = uiState.preferences.selfTestScheduleEnabled,
            onSelfTestScheduleToggle = viewModel::setSelfTestScheduleEnabled,
            onShareDiagnostics = {
                coroutineScope.launch {
                    val exportedFile = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val reportText = com.aistudio.netgate.service.DiagnosticsReportBuilder.build(
                            logs = AppLogCollector.entries.value,
                            selfTestResults = selfTestViewModel.results.value,
                            backdropCaptureSummary = com.aistudio.netgate.ui.visual.diagnostics.BackdropCaptureDiagnostics.summaryText()
                        )
                        AppLogCollector.exportDiagnosticsToCacheFile(context, reportText)
                    }
                    if (exportedFile != null) {
                        runCatching {
                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                exportedFile
                            )
                            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "NetGate Diagnostics Report")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = android.content.Intent.createChooser(shareIntent, diagnosticsChooserTitle).apply {
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(chooser)
                        }.onFailure {
                            NotificationCenter.recordMessage(diagnosticsExportFailed, context)
                        }
                    } else {
                        NotificationCenter.recordMessage(diagnosticsExportFailed, context)
                    }
                }
            },
            onClearAllRules = viewModel::clearAllRules,
            onAppLockChanged = { enabled ->
                appLockAreaProtected = enabled
                if (!enabled) viewModel.unlockApp()
            },
            onDismiss = viewModel::closeSettings
        )
    }

    if (settingsImportPending) {
        FrostedAlertDialog(
            onDismissRequest = viewModel::dismissSettingsImport,
            title = { Text(stringResource(R.string.firewall_screen_import_apply_title)) },
            text = {
                Text(stringResource(R.string.firewall_screen_import_apply_body))
            },
            confirmButton = {
                val qpActionColor = if (LocalRawThemeStyle.current.isQuantumPrism) {
                    if (LocalIsDarkTheme.current) QuantumPrismGlacialCyan else QuantumPrismLightCyan
                } else {
                    MaterialTheme.colorScheme.primary
                }
                TextButton(
                    onClick = {
                        val activity = context as? androidx.fragment.app.FragmentActivity
                        val available = com.aistudio.netgate.security.BiometricLockController.isAvailable(context)
                        val needsLock = com.aistudio.netgate.security.BiometricLockPolicy.shouldRequireUnlock(
                            enabled = true,
                            areaProtected = com.aistudio.netgate.security.BiometricAreaSettings.isProtected(context, "settings_import"),
                            available = available
                        )
                        if (needsLock && activity != null) {
                            com.aistudio.netgate.security.BiometricLockController.authenticate(
                                activity,
                                "Confirm settings import"
                            ) { success ->
                                if (success) viewModel.applyPendingSettingsImport()
                                else com.aistudio.netgate.security.SecurityEventLog.record(
                                    "BIOMETRIC_AUTH_FAILED",
                                    "settings import"
                                )
                            }
                        } else {
                            viewModel.applyPendingSettingsImport()
                        }
                    },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = qpActionColor),
                    modifier = Modifier.testTag("settings_import_apply_confirm")
                ) {
                    Text(stringResource(R.string.firewall_screen_import_apply_confirm))
                }
            },
            dismissButton = {
                val qpActionColor = if (LocalRawThemeStyle.current.isQuantumPrism) {
                    if (LocalIsDarkTheme.current) QuantumPrismGlacialCyan else QuantumPrismLightCyan
                } else {
                    MaterialTheme.colorScheme.primary
                }
                TextButton(
                    onClick = viewModel::dismissSettingsImport,
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = qpActionColor)
                ) {
                    Text(stringResource(R.string.firewall_screen_import_cancel))
                }
            }
        )
    }

    if (showSecurityAudit) {
        com.aistudio.netgate.ui.components.SecurityAuditSheet(
            onDismiss = { showSecurityAudit = false }
        )
    }

    if (showSelfTest) {
        com.aistudio.netgate.ui.components.SelfTestSheet(
            viewModel = selfTestViewModel,
            speedTestInProgress = uiState.speedTestState.isRunning,
            initialGroup = selfTestInitialGroup,
            onOpenLogs = { category -> viewModel.openVpnDpiLogs(category) },
            onDismiss = { selfTestInitialGroup = null; showSelfTest = false }
        )
    }

    if (uiState.isChangelogOpen) {
        AppChangelogSheet(
            updateState = uiState.appUpdateState,
            onCheckUpdates = viewModel::checkForGitHubUpdates,
            onCopiedChangelog = viewModel::notifyVpnGuardMessage,
            onDismiss = viewModel::closeChangelog
        )
    }

    if (uiState.isVpnDpiLogsOpen) {
        val appLogs by AppLogCollector.entries.collectAsStateWithLifecycle()
        VpnDpiLogsSheet(
            logs = uiState.vpnDpiLogs,
            appLogs = appLogs,
            initialCategory = uiState.vpnDpiLogsInitialCategory,
            vpnRuntimeState = uiState.vpnRuntimeState,
            vpnGuardRuntimeState = uiState.vpnGuardState.runtimeState,
            onClearLogs = viewModel::clearVpnDpiLogs,
            onCopyLogs = viewModel::notifyVpnGuardMessage,
            onDismiss = viewModel::closeVpnDpiLogs
        )
    }

    if (showBackgroundSheet) {
        BackgroundAnimationSheet(
            preferences = uiState.preferences,
            onSelectAnimation = viewModel::setBackgroundAnimation,
            onAnimationSpeedChange = viewModel::setBackgroundAnimationSpeed,
            onToggleParallax = viewModel::setBackgroundParallaxEnabled,
            onToggleSeasonal = viewModel::setBackgroundSeasonalEnabled,
            onDismiss = { showBackgroundSheet = false }
        )
    }

    if (isImportRulesDialogOpen) {
        ImportRulesDialog(
            onDismiss = { isImportRulesDialogOpen = false },
            onImport = viewModel::importWebsiteRules
        )
    }

    if (isExportRulesDialogOpen) {
        ExportRulesDialog(
            exportedText = exportRulesPayload,
            onDismiss = { isExportRulesDialogOpen = false },
            onNotifyCopied = viewModel::notifyFilterLogAction
        )
    }

    if (isBackupRestoreDialogOpen) {
        BackupAndRestoreRulesDialog(
            backupJson = exportBackupPayload,
            onDismiss = { isBackupRestoreDialogOpen = false },
            onRestore = viewModel::restoreAdBlockBackupJson,
            onNotifyCopied = viewModel::notifyFilterLogAction
        )
    }

    AppLockOverlay(
        isAppLocked = isAppLocked,
        context = context,
        viewModel = viewModel
    )
}

private fun resolveActiveNavTabId(
    destination: AppDestination,
    isSniDpiSelected: Boolean,
    dataUsageSubTab: DataUsageSubTab
): BottomNavTabId = when {
    isSniDpiSelected -> BottomNavTabId.SNI_DPI
    destination == AppDestination.FIREWALL -> BottomNavTabId.FIREWALL
    destination == AppDestination.WEBSITES -> BottomNavTabId.AD_BLOCKER
    destination == AppDestination.VPN_GUARD -> BottomNavTabId.VPN
    destination == AppDestination.DNS -> BottomNavTabId.DNS
    destination == AppDestination.HOTSPOT -> BottomNavTabId.HOTSPOT
    destination == AppDestination.DATA_USAGE -> when (dataUsageSubTab) {
        DataUsageSubTab.WIFI -> BottomNavTabId.WIFI
        DataUsageSubTab.SPEED_TEST -> BottomNavTabId.SPEED_TEST
        else -> BottomNavTabId.USAGE
    }
    destination == AppDestination.SYSTEM_PERFORMANCE -> BottomNavTabId.SYSTEM_PERF
    destination == AppDestination.TOOLS -> BottomNavTabId.TOOLS
    else -> BottomNavTabId.FIREWALL
}

private fun BottomNavTabId.toAppDestination(): AppDestination = when (this) {
    BottomNavTabId.FIREWALL -> AppDestination.FIREWALL
    BottomNavTabId.AD_BLOCKER -> AppDestination.WEBSITES
    BottomNavTabId.SNI_DPI -> AppDestination.FIREWALL
    BottomNavTabId.VPN -> AppDestination.VPN_GUARD
    BottomNavTabId.DNS -> AppDestination.DNS
    BottomNavTabId.HOTSPOT -> AppDestination.HOTSPOT
    BottomNavTabId.USAGE,
    BottomNavTabId.WIFI,
    BottomNavTabId.SPEED_TEST -> AppDestination.DATA_USAGE
    BottomNavTabId.SYSTEM_PERF -> AppDestination.SYSTEM_PERFORMANCE
    BottomNavTabId.TOOLS -> AppDestination.TOOLS
}

private fun navOrderIndex(
    tabId: BottomNavTabId,
    orderedTabIds: List<BottomNavTabId> = DEFAULT_TAB_ORDER
): Int = orderedTabIds.indexOf(tabId).takeIf { it >= 0 }
    ?: DEFAULT_TAB_ORDER.indexOf(tabId).takeIf { it >= 0 }
    ?: 0

private enum class FirewallContentTab {
    ALL_APPS,
    WEBSITES
}

@Composable
private fun FirewallSegmentedTabToggle(
    selectedTab: FirewallContentTab,
    totalAppsCount: Int,
    onSelectTab: (FirewallContentTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = FirewallContentTab.entries
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val allAppsLabel = stringResource(R.string.firewall_screen_tab_all_apps, totalAppsCount)
    val websitesLabel = stringResource(R.string.firewall_screen_tab_websites)
    val allAppsIcon = if (isAurora) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1)
    val websitesIcon = if (isAurora) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search)
    val tabItems = remember(totalAppsCount, allAppsLabel, websitesLabel, isAurora) {
        tabs.map { tab ->
            when (tab) {
                FirewallContentTab.ALL_APPS -> GlassTabItem(
                    label = allAppsLabel,
                    testTag = "firewall_tab_all_apps",
                    activeIcon = allAppsIcon,
                    inactiveIcon = allAppsIcon,
                    twoTone = true
                )
                FirewallContentTab.WEBSITES -> GlassTabItem(
                    label = websitesLabel,
                    testTag = "firewall_tab_websites",
                    activeIcon = websitesIcon,
                    inactiveIcon = websitesIcon,
                    twoTone = true
                )
            }
        }
    }
    GlassTabs(
        items = tabItems,
        selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
        onSelect = { index -> onSelectTab(tabs[index]) },
        variant = GlassTabVariant.TOP_SEGMENTED,
        forceEqualWidth = true,
        modifier = modifier.testTag("firewall_segmented_tabs")
    )
}

internal fun resolveSearchAccentsForQuantumPrism(isDark: Boolean): Pair<Color, Color> {
    val qpCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val qpViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    return qpCyan to qpViolet
}

@Composable
internal fun SearchAndFiltersBlock(
    uiState: FirewallUiState,
    onSearchQueryChange: (String) -> Unit,
    onFilterModeChange: (AppFilterMode) -> Unit
) {
    val rawStyle = LocalRawThemeStyle.current
    val isDark = LocalIsDarkTheme.current
    val isAurora = rawStyle.isAuroraBubble
    val isQuantumPrism = rawStyle.isQuantumPrism
    val (qpCyan, qpViolet) = resolveSearchAccentsForQuantumPrism(isDark)
    // Filters remain visible so app rules are easy to discover without an extra tap.
    Column(modifier = Modifier.fillMaxWidth()) {
        val searchShape = if (isAurora || isQuantumPrism) CircleShape else RoundedCornerShape(16.dp)
        FrostedSurface(
            shape = searchShape,
            surfaceLevel = if (isQuantumPrism) QuantumPrismSurfaceLevel.PANEL else QuantumPrismSurfaceLevel.CARD,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isAurora) {
                        Modifier.auroraSheenBorder(shape = searchShape, strokeWidth = 1.dp)
                    } else {
                        Modifier
                    }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                    contentDescription = null,
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    iconSize = 20.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                ) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_apps_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(if (isQuantumPrism) qpCyan else MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_search_input")
                    )
                }
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("clear_search_button")
                    ) {
                        if (isQuantumPrism) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isDark) Color(0xFF1F2D45) else Color(0xFFDCE8F7)
                                    )
                            ) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                    contentDescription = stringResource(R.string.firewall_screen_cd_clear_search),
                                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    iconSize = 16.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                contentDescription = stringResource(R.string.firewall_screen_cd_clear_search),
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                iconSize = 18.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(if (isQuantumPrism) 10.dp else 8.dp))

            val filterModes = AppFilterMode.entries
            val totalCount = uiState.allManagedApps.size
            val blockedCount = uiState.anyRestrictedCount
            val wifiBlocked = uiState.wifiBlockedCount
            val dataBlocked = uiState.dataBlockedCount
            val timersCount = uiState.activeTimersCount
            val allowedIcon = if (isQuantumPrism) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle) else null
            val blockedIcon = if (isQuantumPrism) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden) else null
            val wifiIcon = if (isQuantumPrism) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi) else null
            val dataIcon = if (isQuantumPrism) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile) else null
            val timerIcon = if (isQuantumPrism) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer) else null
            val qpBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
            val qpSuccess = if (isDark) QuantumPrismStatusSuccessDark else QuantumPrismStatusSuccessLight
            val qpCoral = if (isDark) QuantumPrismStatusErrorDark else QuantumPrismStatusErrorLight
            val qpWarning = if (isDark) QuantumPrismStatusWarningDark else QuantumPrismStatusWarningLight
            val filterChipItems = remember(
                totalCount,
                blockedCount,
                wifiBlocked,
                dataBlocked,
                timersCount,
                isQuantumPrism,
                isDark,
                qpCyan,
                qpBlue,
                qpSuccess,
                qpCoral,
                qpWarning
            ) {
                filterModes.map { mode ->
                    val count = when (mode) {
                        AppFilterMode.ALL -> totalCount
                        AppFilterMode.BLOCKED -> blockedCount
                        AppFilterMode.WIFI_BLOCKED -> wifiBlocked
                        AppFilterMode.DATA_BLOCKED -> dataBlocked
                        AppFilterMode.ALLOWED -> totalCount - blockedCount
                        AppFilterMode.TIMERS -> timersCount
                    }
                    val (chipIcon, chipAccent) = if (isQuantumPrism) {
                        when (mode) {
                            AppFilterMode.ALL -> null to qpCyan
                            AppFilterMode.ALLOWED -> allowedIcon to qpSuccess
                            AppFilterMode.BLOCKED -> blockedIcon to qpCoral
                            AppFilterMode.WIFI_BLOCKED -> wifiIcon to qpBlue
                            AppFilterMode.DATA_BLOCKED -> dataIcon to qpBlue
                            AppFilterMode.TIMERS -> timerIcon to qpWarning
                        }
                    } else {
                        null to null
                    }
                    GlassTabItem(
                        label = "${mode.label} ($count)",
                        testTag = "filter_chip_${mode.name.lowercase()}",
                        activeIcon = chipIcon,
                        inactiveIcon = chipIcon,
                        accentColor = chipAccent,
                        twoTone = isQuantumPrism && chipIcon != null
                    )
                }
            }
            com.aistudio.netgate.ui.components.LiquidGlassFilterChipRow(
                items = filterChipItems,
                selectedIndex = filterModes.indexOf(uiState.filterMode).coerceAtLeast(0),
                onSelect = { index -> onFilterModeChange(filterModes[index]) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(if (isQuantumPrism) 10.dp else 8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("app_list_hint")
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_finger_scan),
                    contentDescription = null,
                iconSize = 15.dp,
                    primaryColor = MaterialTheme.colorScheme.primary, secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.isSelectionMode) {
                        stringResource(R.string.firewall_screen_hint_selection)
                    } else {
                        stringResource(R.string.firewall_screen_hint_idle)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun AppsCollectionContent(
    uiState: FirewallUiState,
    isGrid: Boolean,
    viewModel: FirewallViewModel,
    bottomPadding: androidx.compose.ui.unit.Dp,
    appUsageToday: Map<String, com.aistudio.netgate.data.model.AppUsageToday> = emptyMap(),
    headerContent: (@Composable () -> Unit)? = null,
    searchFiltersContent: (@Composable () -> Unit)? = null
) {
    val isFirewallActive = uiState.preferences.isFirewallEnabled &&
        uiState.vpnRuntimeState.isServiceRunning &&
        uiState.vpnRuntimeState.isTunnelActive &&
        uiState.vpnRuntimeState.tunnelMode != null &&
        uiState.vpnRuntimeState.tunnelMode != FirewallTunnelMode.DISABLED &&
        !uiState.vpnRuntimeState.isKillSwitchActive

    if (uiState.isLoading) {
        Column(modifier = Modifier.fillMaxSize()) {
            headerContent?.let {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { it() }
            }
            searchFiltersContent?.let {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { it() }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NetGateCircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.firewall_screen_scanning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    if (isGrid) {
        if (uiState.filteredApps.isEmpty()) {
            EmptyAppsPlaceholder(
                hasFilters = uiState.searchQuery.isNotEmpty() || uiState.filterMode != AppFilterMode.ALL,
                onResetFilters = {
                    viewModel.onSearchQueryChange("")
                    viewModel.onFilterModeChange(AppFilterMode.ALL)
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("apps_grid")
            ) {
                gridItemsIndexed(
                    items = uiState.filteredApps,
                    key = { _, app -> app.packageName },
                    contentType = { _, _ -> "app_rule_row" }
                ) { index, app ->
                    AppRuleRow(
                        app = app,
                        activeNetworkType = uiState.effectiveNetworkType,
                        isFirewallActive = isFirewallActive,
                        isSelectionMode = uiState.isSelectionMode,
                        isSelected = app.packageName in uiState.selectedPackages,
                        isFeatured = index == 0,
                        clockMillisFlow = if (app.activeTimer != null) viewModel.clockMillisFlow else null,
                        loadIcon = viewModel::getAppIconBitmap,
                        cachedIcon = viewModel::getCachedAppIconBitmap,
                        usageToday = { packageName -> appUsageToday[packageName] },
                        onToggleWifi = { viewModel.toggleWifiBlock(app) },
                        onToggleData = { viewModel.toggleDataBlock(app) },
                        onRowClick = {
                            if (uiState.isSelectionMode) {
                                viewModel.togglePackageSelected(app.packageName)
                            } else {
                                viewModel.openAppDetails(app.packageName)
                            }
                        },
                        onRowLongClick = {
                            if (!uiState.isSelectionMode) {
                                viewModel.enterSelectionMode(app.packageName)
                            } else {
                                viewModel.togglePackageSelected(app.packageName)
                            }
                        },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(180),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            fadeOutSpec = tween(140)
                        )
                    )
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(
                if (LocalRawThemeStyle.current.isQuantumPrism) 12.dp else 6.dp
            ),
            modifier = Modifier
                .fillMaxSize()
                .testTag("apps_list")
        ) {
            if (headerContent != null) {
                item(key = "header_controls", contentType = "header") {
                    headerContent()
                }
            }
            if (searchFiltersContent != null) {
                item(key = "header_search_filters", contentType = "search_filters") {
                    searchFiltersContent()
                }
            }

            if (uiState.filteredApps.isEmpty()) {
                item(key = "empty_placeholder", contentType = "empty") {
                    EmptyAppsPlaceholder(
                        hasFilters = uiState.searchQuery.isNotEmpty() || uiState.filterMode != AppFilterMode.ALL,
                        onResetFilters = {
                            viewModel.onSearchQueryChange("")
                            viewModel.onFilterModeChange(AppFilterMode.ALL)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp)
                    )
                }
            } else {
                itemsIndexed(
                    items = uiState.filteredApps,
                    key = { _, app -> app.packageName },
                    contentType = { _, _ -> "app_rule_row" }
                ) { index, app ->
                    AppRuleRow(
                        app = app,
                        activeNetworkType = uiState.effectiveNetworkType,
                        isFirewallActive = isFirewallActive,
                        isSelectionMode = uiState.isSelectionMode,
                        isSelected = app.packageName in uiState.selectedPackages,
                        isFeatured = index == 0,
                        clockMillisFlow = if (app.activeTimer != null) viewModel.clockMillisFlow else null,
                        loadIcon = viewModel::getAppIconBitmap,
                        cachedIcon = viewModel::getCachedAppIconBitmap,
                        usageToday = { packageName -> appUsageToday[packageName] },
                        onToggleWifi = { viewModel.toggleWifiBlock(app) },
                        onToggleData = { viewModel.toggleDataBlock(app) },
                        onRowClick = {
                            if (uiState.isSelectionMode) {
                                viewModel.togglePackageSelected(app.packageName)
                            } else {
                                viewModel.openAppDetails(app.packageName)
                            }
                        },
                        onRowLongClick = {
                            if (!uiState.isSelectionMode) {
                                viewModel.enterSelectionMode(app.packageName)
                            } else {
                                viewModel.togglePackageSelected(app.packageName)
                            }
                        },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(180),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            fadeOutSpec = tween(140)
                        )
                    )
                }
            }
        }
    }
}

@Composable
internal fun AppLockOverlay(
    isAppLocked: Boolean,
    context: android.content.Context,
    viewModel: com.aistudio.netgate.ui.FirewallViewModel
) {
    if (!isAppLocked) return
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val isDark = LocalIsDarkTheme.current
    val unlockAction: () -> Unit = {
        val activity = context as? androidx.fragment.app.FragmentActivity
        if (activity != null) {
            com.aistudio.netgate.security.BiometricLockController.authenticate(
                activity,
                "Unlock NetGate",
                onResult = { success ->
                    if (success) viewModel.unlockApp()
                    else com.aistudio.netgate.security.SecurityEventLog.record("APP_LOCK_FAILED", "unlock failed")
                }
            )
        } else {
            com.aistudio.netgate.security.SecurityEventLog.record("APP_LOCK_FAILED", "activity unavailable")
        }
    }
    val unlockEnabled = com.aistudio.netgate.security.BiometricLockController.isAvailable(context) &&
        !com.aistudio.netgate.security.BiometricLockController.isAuthenticating()

    if (isQuantumPrism) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(10f)
                .background(if (isDark) QuantumPrismDarkBg else QuantumPrismLightBg)
        ) {
            QuantumPrismAmbientBackdrop(
                darkTheme = isDark,
                section = QuantumPrismSection.SECURITY
            )
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.firewall_screen_locked_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(12.dp))
                NetGateButton(
                    onClick = unlockAction,
                    enabled = unlockEnabled,
                    text = stringResource(R.string.firewall_screen_unlock),
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                    variant = QuantumPrismButtonVariant.PRIMARY
                )
            }
        }
    } else {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize().zIndex(10f),
            color = androidx.compose.material3.MaterialTheme.colorScheme.background
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.firewall_screen_locked_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(12.dp))
                androidx.compose.material3.Button(
                    onClick = unlockAction,
                    enabled = unlockEnabled
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                        contentDescription = null,
                        iconSize = 18.dp,
                        primaryColor = MaterialTheme.colorScheme.onPrimary,
                        secondaryColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.firewall_screen_unlock))
                }
            }
        }
    }
}

@Composable
private fun EmptyAppsPlaceholder(
    hasFilters: Boolean,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_filter_remove),
                contentDescription = null,
                iconSize = 44.dp,
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (hasFilters) {
                    stringResource(R.string.firewall_screen_no_matching)
                } else {
                    stringResource(R.string.firewall_screen_no_apps)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasFilters) {
                    stringResource(R.string.firewall_screen_empty_hint_filters)
                } else {
                    stringResource(R.string.firewall_screen_empty_hint_all)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (hasFilters) {
                Spacer(modifier = Modifier.height(14.dp))
                if (LocalRawThemeStyle.current.isQuantumPrism) {
                    NetGateButton(
                        onClick = onResetFilters,
                        variant = QuantumPrismButtonVariant.SECONDARY,
                        text = stringResource(R.string.firewall_screen_show_all_apps),
                        modifier = Modifier.testTag("reset_filters_button")
                    )
                } else {
                    OutlinedButton(
                        onClick = onResetFilters,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("reset_filters_button")
                    ) {
                        Text(stringResource(R.string.firewall_screen_show_all_apps))
                    }
                }
            }
        }
    }
}
