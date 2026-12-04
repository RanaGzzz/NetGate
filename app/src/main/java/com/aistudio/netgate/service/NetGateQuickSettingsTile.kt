package com.aistudio.netgate.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.aistudio.netgate.MainActivity
import com.aistudio.netgate.R
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.widget.NetGateWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings tile that starts or stops the firewall VPN with one tap.
 *
 * The toggle itself is delegated to [NetGateWidgetProvider.handleWidgetAction] so VPN consent,
 * VPN Guard handover and kill-switch handling stay in exactly one place. The tile only adds what
 * a QS panel needs: its own Tile state and `startActivityAndCollapse` for the consent prompt.
 */
class NetGateQuickSettingsTile : TileService() {

    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { toggleProtection() } else toggleProtection()
    }

    private fun toggleProtection() {
        val prepareIntent = runCatching { VpnService.prepare(this) }.getOrNull()
        if (prepareIntent != null) {
            launchConsentPrompt()
            return
        }
        workScope().launch {
            runCatching {
                NetGateWidgetProvider.handleWidgetAction(
                    applicationContext,
                    NetGateWidgetProvider.ACTION_TOGGLE_VPN
                )
            }
            refreshTile()
            NetGateWidgetProvider.requestUpdate(applicationContext)
        }
    }

    private fun launchConsentPrompt() {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.FIREWALL.name)
            putExtra(MainActivity.EXTRA_REQUEST_VPN_CONSENT, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    3001,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            // Below Android 14 the PendingIntent overload does not exist and this one is not
            // deprecated yet, so the version guard (not a blanket suppression) is what makes it safe.
            @Suppress("DEPRECATION")
            @SuppressLint("StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        workScope().launch {
            val prefs = FirewallPreferences(applicationContext).preferencesFlow.first()
            val runtime = NetGateVpnService.runtimeState.value
            // A kill switch drops all traffic; it is not protection, so it must not read as active.
            val active = (prefs.isFirewallEnabled || runtime.isServiceRunning) &&
                !runtime.isKillSwitchActive
            qsTile?.apply {
                state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = getString(R.string.quick_settings_tile_label)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    subtitle = getString(
                        if (active) R.string.quick_settings_tile_active
                        else R.string.quick_settings_tile_inactive
                    )
                }
                updateTile()
            }
        }
    }

    private fun workScope(): CoroutineScope =
        scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
}
