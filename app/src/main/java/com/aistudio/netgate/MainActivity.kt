package com.aistudio.netgate

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.service.NetworkMonitorService
import com.aistudio.netgate.service.SystemNetworkMonitor
import com.aistudio.netgate.service.vpn.TunnelWatchdog
import com.aistudio.netgate.ui.FirewallScreen
import com.aistudio.netgate.ui.FirewallViewModel
import com.aistudio.netgate.ui.components.BottomNavConfigManager
import com.aistudio.netgate.ui.components.GlassToastHost
import com.aistudio.netgate.ui.components.LocalBottomNavConfig
import com.aistudio.netgate.ui.components.StartupSplashOverlay
import com.aistudio.netgate.ui.theme.NetGateTheme

class MainActivity : FragmentActivity() {

    private var pendingDestination by mutableStateOf<AppDestination?>(null)
    private var pendingVpnConsentRequest by mutableStateOf(false)
    private var latestExcludeFromRecents by mutableStateOf(false)
    private var lastAppliedExcludeFromRecents: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Move startup IPC & SharedPreferences reads off the main thread so the initial
        // window frame completes well within Android's SurfaceSyncGroup 1000ms budget.
        lifecycleScope.launch(Dispatchers.IO) {
            TunnelWatchdog.ensureStarted(applicationContext)
            BottomNavConfigManager.init(applicationContext)
        }
        pendingDestination = parseDestinationExtra(intent)
        pendingVpnConsentRequest = intent?.getBooleanExtra(EXTRA_REQUEST_VPN_CONSENT, false) == true

        setContent {
            val viewModel: FirewallViewModel = viewModel()
            val appPreferences by viewModel.appPreferencesFlow.collectAsStateWithLifecycle()
            val isVpnServiceRunning by viewModel.vpnServiceRunningFlow.collectAsStateWithLifecycle()
            val bottomNavConfig by BottomNavConfigManager.configFlow.collectAsStateWithLifecycle()

            LaunchedEffect(pendingDestination) {
                pendingDestination?.let { dest ->
                    viewModel.selectDestination(dest)
                    pendingDestination = null
                }
            }

            LaunchedEffect(appPreferences.excludeFromRecents) {
                latestExcludeFromRecents = appPreferences.excludeFromRecents
                if (lastAppliedExcludeFromRecents != appPreferences.excludeFromRecents) {
                    lastAppliedExcludeFromRecents = appPreferences.excludeFromRecents
                    BackgroundPowerHelper.applyExcludeFromRecents(
                        this@MainActivity,
                        appPreferences.excludeFromRecents
                    )
                }
            }

            NetGateTheme(
                themeMode = appPreferences.themeMode,
                themeStyle = appPreferences.themeStyle,
                dynamicColor = appPreferences.useDynamicColor,
                blurEngineStyle = appPreferences.blurEngineStyle,
                blurIntensity = appPreferences.blurIntensity,
                blurAnimationEnabled = appPreferences.isBlurAnimationEnabled,
                visualPerformancePriority = appPreferences.visualPerformancePriority,
                lowPowerMode = appPreferences.lowPowerMode,
                hapticConfig = com.aistudio.netgate.ui.haptics.NetGateHapticConfig(
                    enabled = appPreferences.hapticFeedbackEnabled,
                    strength = appPreferences.hapticFeedbackStrength,
                    navEnabled = appPreferences.hapticNavEnabled,
                    controlsEnabled = appPreferences.hapticControlsEnabled,
                    alertsEnabled = appPreferences.hapticAlertsEnabled,
                    cardTouchEnabled = appPreferences.hapticCardTouchEnabled
                )
            ) {
                CompositionLocalProvider(
                    LocalBottomNavConfig provides bottomNavConfig
                ) {
                    val activeDarkTheme = com.aistudio.netgate.ui.theme.LocalIsDarkTheme.current
                    val systemDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
                    var lastSyncedBarDark by remember { mutableStateOf(systemDarkTheme) }
                LaunchedEffect(activeDarkTheme) {
                    if (lastSyncedBarDark == activeDarkTheme) return@LaunchedEffect
                    withFrameNanos { }
                    lastSyncedBarDark = activeDarkTheme
                    // Update bar icon appearance in-place instead of calling enableEdgeToEdge()
                    // again, which forces a redundant WindowManager SurfaceSyncGroup relayout.
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !activeDarkTheme
                        isAppearanceLightNavigationBars = !activeDarkTheme
                    }
                }
                val vpnConsentLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        viewModel.onFirewallPermissionGranted()
                    } else {
                        viewModel.onVpnPermissionDenied()
                    }
                }

                val launchVpnConsentOrStart: () -> Unit = {
                    val prepareIntent = VpnService.prepare(this@MainActivity)
                    if (prepareIntent == null) {
                        viewModel.onFirewallPermissionGranted()
                    } else {
                        vpnConsentLauncher.launch(prepareIntent)
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (!granted) {
                        viewModel.onFirewallNotificationPermissionDenied()
                    }
                    launchVpnConsentOrStart()
                }

                val statusBarNotifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        NetworkMonitorService.ensureNotificationChannel(this@MainActivity)
                        viewModel.setStatusBarSpeedEnabled(true)
                        if (!SystemNetworkMonitor.isServiceActive) {
                            runCatching { NetworkMonitorService.start(this@MainActivity) }
                        }
                    } else {
                        viewModel.onStatusBarSpeedPermissionDenied()
                    }
                }

                val requestEnableFirewall: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            launchVpnConsentOrStart()
                        }
                    } else {
                        launchVpnConsentOrStart()
                    }
                }

                LaunchedEffect(pendingVpnConsentRequest) {
                    if (pendingVpnConsentRequest) {
                        pendingVpnConsentRequest = false
                        requestEnableFirewall()
                    }
                }

                val requestToggleStatusBarSpeed: (Boolean) -> Unit = { enable ->
                    if (!enable) {
                        viewModel.setStatusBarSpeedEnabled(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            statusBarNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            NetworkMonitorService.ensureNotificationChannel(this@MainActivity)
                            viewModel.setStatusBarSpeedEnabled(true)
                            if (!SystemNetworkMonitor.isServiceActive) {
                                runCatching { NetworkMonitorService.start(this@MainActivity) }
                            }
                        }
                    } else {
                        NetworkMonitorService.ensureNotificationChannel(this@MainActivity)
                        viewModel.setStatusBarSpeedEnabled(true)
                        if (!SystemNetworkMonitor.isServiceActive) {
                            runCatching { NetworkMonitorService.start(this@MainActivity) }
                        }
                    }
                }

                LaunchedEffect(appPreferences.isFirewallEnabled) {
                    if (appPreferences.isFirewallEnabled) {
                        withFrameNanos { }
                        delay(300L)
                        if (!NetGateVpnService.runtimeState.value.isServiceRunning &&
                            !VpnGuardManager.runtimeState.value.isConnectedOrConnecting &&
                            VpnService.prepare(this@MainActivity) == null
                        ) {
                            // A request being accepted is not a successful start; the service writes the
                            // persisted state only after it has actually started. On an explicit platform
                            // refusal, clear the stale request through the service's own stop path.
                            val accepted = NetGateVpnService.startOrReloadChecked(this@MainActivity)
                            if (!accepted) {
                                NetGateVpnService.stop(this@MainActivity)
                            }
                        }
                    }
                }

                LaunchedEffect(appPreferences.isStatusBarSpeedEnabled) {
                    if (appPreferences.isStatusBarSpeedEnabled && !SystemNetworkMonitor.isServiceActive) {
                        withFrameNanos { }
                        delay(300L)
                        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                        if (canNotify && !SystemNetworkMonitor.isServiceActive) {
                            NetworkMonitorService.ensureNotificationChannel(this@MainActivity)
                            runCatching { NetworkMonitorService.start(this@MainActivity) }
                        }
                    }
                }

                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    // Live throughput is sampled only while this screen can show it.
                    viewModel.setLiveTelemetryVisible(true)
                    // Refresh permission-derived state after returning from system Settings.
                    viewModel.refreshWifiDiagnostics()
                    if (appPreferences.isStatusBarSpeedEnabled && !SystemNetworkMonitor.isServiceActive) {
                        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                        if (canNotify && !NetworkMonitorService.areNotificationsBlocked(this@MainActivity)) {
                            NetworkMonitorService.ensureNotificationChannel(this@MainActivity)
                            runCatching { NetworkMonitorService.start(this@MainActivity) }
                        }
                    }
                }

                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                    viewModel.setLiveTelemetryVisible(false)
                }

                var showStartupAnimation by rememberSaveable { mutableStateOf(true) }
                var renderMainContent by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(showStartupAnimation) {
                    if (!showStartupAnimation) {
                        renderMainContent = true
                    } else if (!renderMainContent) {
                        // Let initial splash frames + WindowManager SurfaceSyncGroup transactions
                        // settle completely before hydrating the full FirewallScreen hierarchy.
                        withFrameNanos { }
                        withFrameNanos { }
                        delay(500L)
                        renderMainContent = true
                    }
                }
                var startupReplayNonce by remember { mutableIntStateOf(0) }
                val activeThemeStyle = appPreferences.themeStyle
                val effectivePriority = com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority.current
                val reducedMotion = com.aistudio.netgate.ui.theme.LocalReducedMotion.current
                val contentScale by animateFloatAsState(
                    targetValue = if (showStartupAnimation && !reducedMotion) 0.965f else 1f,
                    animationSpec = if (reducedMotion) {
                        androidx.compose.animation.core.snap()
                    } else if (activeThemeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN ||
                        activeThemeStyle == NetGateThemeStyle.MATERIAL_3_EXPRESSIVE
                    ) {
                        com.aistudio.netgate.ui.theme.MotionTokens.emphasisSpring(
                            themeStyle = activeThemeStyle,
                            priority = effectivePriority,
                            isReducedMotion = reducedMotion
                        )
                    } else {
                        com.aistudio.netgate.ui.theme.MotionTokens.cleanTween(
                            durationMillis = 360,
                            priority = effectivePriority,
                            isReducedMotion = reducedMotion
                        )
                    },
                    label = "startupContentRevealScale"
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    if (renderMainContent) {
                        FirewallScreen(
                            viewModel = viewModel,
                            onRequestEnableFirewall = requestEnableFirewall,
                            onRequestToggleStatusBarSpeed = requestToggleStatusBarSpeed,
                            onReplayStartupAnimation = {
                                startupReplayNonce += 1
                                showStartupAnimation = true
                            },
                            modifier = Modifier.graphicsLayer {
                                scaleX = contentScale
                                scaleY = contentScale
                            }
                        )
                    }

                    if (showStartupAnimation) {
                        key(startupReplayNonce) {
                            StartupSplashOverlay(
                                isFirewallActive = appPreferences.isFirewallEnabled &&
                                    isVpnServiceRunning,
                                onDismissed = { showStartupAnimation = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

    override fun onResume() {
        super.onResume()
        if (lastAppliedExcludeFromRecents != latestExcludeFromRecents) {
            lastAppliedExcludeFromRecents = latestExcludeFromRecents
            BackgroundPowerHelper.applyExcludeFromRecents(this, latestExcludeFromRecents)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDestinationExtra(intent)?.let { dest ->
            pendingDestination = dest
        }
        if (intent.getBooleanExtra(EXTRA_REQUEST_VPN_CONSENT, false)) {
            pendingVpnConsentRequest = true
        }
    }

    private fun parseDestinationExtra(intent: Intent?): AppDestination? {
        val raw = intent?.getStringExtra(EXTRA_DESTINATION) ?: return null
        return AppDestination.entries.firstOrNull { it.name == raw }
    }

    companion object {
        const val EXTRA_DESTINATION = "extra_destination"
        const val EXTRA_REQUEST_VPN_CONSENT = "extra_request_vpn_consent"
    }
}
