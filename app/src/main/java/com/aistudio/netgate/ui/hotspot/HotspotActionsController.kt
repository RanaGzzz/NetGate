package com.aistudio.netgate.ui.hotspot

import android.app.Application
import android.content.Context
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.HotspotFilterProfile
import com.aistudio.netgate.service.HotspotProxyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HotspotActionsController(
    private val appContext: Application,
    private val scope: CoroutineScope,
    private val advancedPreferencesStore: AdvancedPreferences,
    private val readPreferences: () -> FirewallPreferences,
    private val sendSnackbar: (String) -> Unit,
    private val resetClientStats: (String) -> Unit = HotspotProxyManager::resetClientStats,
    private val clearAllClientStats: () -> Unit = HotspotProxyManager::clearAllClientStats,
    private val refreshEnvironment: (Context) -> Unit = HotspotProxyManager::refreshEnvironment
) {

    fun setHotspotShareActiveTunnel(enabled: Boolean) {
        scope.launch {
            advancedPreferencesStore.setHotspotShareActiveTunnel(enabled)
            refreshEnvironment(appContext)
        }
    }

    fun setHotspotRequireApproval(enabled: Boolean) {
        scope.launch {
            advancedPreferencesStore.setHotspotRequireApproval(enabled)
            refreshEnvironment(appContext)
        }
    }

    fun approveHotspotClient(clientIp: String) {
        scope.launch {
            advancedPreferencesStore.approveHotspotClient(clientIp)
            readPreferences().setHotspotClientBlocked(clientIp, false)
            refreshEnvironment(appContext)
            sendSnackbar("Device $clientIp approved")
        }
    }

    fun blockHotspotClient(clientIp: String) {
        scope.launch {
            advancedPreferencesStore.revokeHotspotClient(clientIp)
            readPreferences().setHotspotClientBlocked(clientIp, true)
            refreshEnvironment(appContext)
            sendSnackbar("Device $clientIp blocked")
        }
    }

    fun setHotspotClientProfile(clientIp: String, profile: HotspotFilterProfile) {
        scope.launch {
            advancedPreferencesStore.setHotspotClientProfile(clientIp, profile)
            refreshEnvironment(appContext)
        }
    }

    fun setHotspotClientSpeedLimit(clientIp: String, bytesPerSec: Long) {
        scope.launch {
            advancedPreferencesStore.setHotspotClientSpeedLimit(clientIp, bytesPerSec)
            refreshEnvironment(appContext)
        }
    }

    fun setHotspotApplyNetGateFilters(enabled: Boolean) {
        scope.launch {
            readPreferences().setHotspotApplyNetGateFilters(enabled)
            sendSnackbar(
                if (enabled) "Hotspot clients will share NetGate ad & site filters"
                else "Hotspot Proxy switched to Direct Relay"
            )
        }
    }

    fun toggleHotspotClientBlocked(clientIp: String, blocked: Boolean) {
        scope.launch {
            readPreferences().setHotspotClientBlocked(clientIp, blocked)
            sendSnackbar(
                if (blocked) "Blocked Hotspot client $clientIp"
                else "Allowed Hotspot client $clientIp"
            )
        }
    }

    fun setHotspotClientDataCap(clientIp: String, capBytes: Long) {
        scope.launch {
            readPreferences().setHotspotClientDataCap(clientIp, capBytes)
            sendSnackbar(
                if (capBytes > 0L) {
                    "Set cap on $clientIp to ${com.aistudio.netgate.data.model.formatDataBytes(capBytes)}"
                } else {
                    "Removed data cap on $clientIp"
                }
            )
        }
    }

    fun setHotspotClientLabel(clientIp: String, label: String) {
        scope.launch {
            readPreferences().setHotspotClientLabel(clientIp, label)
        }
    }

    fun resetHotspotClientStats(clientIp: String) {
        resetClientStats(clientIp)
        sendSnackbar("Cleared usage counter for $clientIp")
    }

    fun clearAllHotspotStats() {
        clearAllClientStats()
        sendSnackbar("Cleared Hotspot client session stats")
    }

    fun refreshHotspotEnvironment() {
        scope.launch(Dispatchers.IO) {
            refreshEnvironment(appContext)
        }
    }

    fun notifyCopiedHotspotEndpoint(endpoint: String) {
        sendSnackbar("Copied Hotspot proxy $endpoint")
    }
}
