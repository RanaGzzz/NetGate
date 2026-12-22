package com.aistudio.netgate.health

import android.app.AppOpsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.os.Process
import androidx.core.app.NotificationManagerCompat
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.ui.FirewallUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gathers the read-only evidence for [HealthCheckPolicy].
 *
 * Runs off the main thread because it opens the rule database and asks the platform about
 * permissions. It never writes preferences, starts/stops services or touches the network.
 */
class HealthCheckCollector(private val context: Context) {

    private val appContext = context.applicationContext

    suspend fun collect(
        uiState: FirewallUiState,
        advanced: AdvancedPreferencesState,
        nowMs: Long = System.currentTimeMillis()
    ): HealthReport = withContext(Dispatchers.IO) {
        val prefs = uiState.preferences
        val vpn = uiState.vpnRuntimeState
        val guard = uiState.vpnGuardState.runtimeState

        val snapshot = HealthSnapshot(
            vpnConsentGranted = runCatching { VpnService.prepare(appContext) }.getOrNull() == null,
            serviceRunning = vpn.isServiceRunning,
            tunnelActive = vpn.isTunnelActive,
            tunnelError = vpn.tunnelError,
            notificationsEnabled = runCatching {
                NotificationManagerCompat.from(appContext).areNotificationsEnabled()
            }.getOrDefault(true),
            batteryOptimizationExempt = batteryOptimizationExempt(),
            usageAccessGranted = usageAccessGranted(),
            deepMonitorEnabled = prefs.isDeepMonitorEnabled,
            firewallEnabled = prefs.isFirewallEnabled,
            killSwitchEnabled = advanced.killSwitchEnabled,
            killSwitchEngaged = advanced.killSwitchEngaged,
            vpnGuardConnected = guard.isConnectedOrConnecting,
            vpnGuardPausedFirewall = guard.pausedLocalFirewallForVpn,
            vpnGuardError = guard.errorMessage,
            websiteFilterEnabled = prefs.websiteFilterMode != WebsiteFilterMode.OFF,
            adBlockerEnabled = prefs.isAdBlockerEnabled,
            loadedAdDomains = vpn.loadedAdDomainsCount,
            dnsQueriesObserved = vpn.allowedDnsQueriesCount + vpn.blockedDnsQueriesCount,
            dohEnabled = prefs.useDohUpstream,
            strictPrivateDns = hasStrictPrivateDns(),
            dpiModeActive = prefs.dpiBypassMode != DpiBypassMode.OFF,
            httpsProxyActive = vpn.isHttpsProxyActive,
            hotspotEnabled = prefs.hotspotProxyEnabled,
            hotspotRunning = uiState.hotspotProxyState.isProxyRunning,
            hotspotError = uiState.hotspotProxyState.errorMessage,
            databaseReadable = databaseReadable(),
            activeWifiTimerExpiresAtMs = prefs.globalWifiTimerExpiresAtMillis,
            globalWifiLocked = prefs.globalWifiBlocked,
            profileLockSsid = prefs.wifiProfileLockSsid,
            configuredBlockingSsids = prefs.wifiProfiles
                .filter { it.blockWifi }
                .map { it.ssid.trim().lowercase() }
                .toSet(),
            automationEnabled = prefs.autoBlockWifiOnWifiEnabled,
            automationOwnsLock = prefs.wifiAutomationLockActive,
            nowMs = nowMs
        )
        HealthCheckPolicy.evaluate(snapshot)
    }

    private fun batteryOptimizationExempt(): Boolean? {
        val powerManager = appContext.getSystemService(PowerManager::class.java) ?: return null
        return runCatching { powerManager.isIgnoringBatteryOptimizations(appContext.packageName) }
            .getOrNull()
    }

    private fun usageAccessGranted(): Boolean? {
        val appOps = appContext.getSystemService(AppOpsManager::class.java) ?: return null
        return runCatching {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            ) == AppOpsManager.MODE_ALLOWED
        }.getOrNull()
    }

    /** A configured Private DNS hostname can resolve names outside NetGate's filter. */
    private fun hasStrictPrivateDns(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            val connectivity = appContext.getSystemService(ConnectivityManager::class.java)
                ?: return false
            val properties = connectivity.getLinkProperties(connectivity.activeNetwork) ?: return false
            properties.isPrivateDnsActive && !properties.privateDnsServerName.isNullOrBlank()
        }.getOrDefault(false)
    }

    private fun databaseReadable(): Boolean =
        runCatching { NetGateDatabase.getInstance(appContext).openHelper.readableDatabase.version > 0 }
            .getOrDefault(false)
}
