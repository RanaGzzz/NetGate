package com.aistudio.netgate.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.aistudio.netgate.AppLog
import com.aistudio.netgate.MainActivity
import com.aistudio.netgate.R
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.service.HotspotProxyManager
import com.aistudio.netgate.service.HotspotProxyService
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.VpnGuardManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class NetGateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = runCatching { goAsync() }.getOrNull()
        widgetScope.launch {
            try {
                updateWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
            } catch (error: Throwable) {
                // This provider is exported so the system can deliver APPWIDGET_UPDATE, which means
                // any app can deliver that broadcast with arbitrary ids. An update failure must not
                // escape a `launch` (it would reach the uncaught handler and kill the process).
                AppLog.warn("Widget", "widget update failed: ${error.javaClass.simpleName}")
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_VPN = "com.aistudio.netgate.widget.ACTION_TOGGLE_VPN"
        const val ACTION_TOGGLE_DPI = "com.aistudio.netgate.widget.ACTION_TOGGLE_DPI"
        const val ACTION_TOGGLE_ADBLOCK = "com.aistudio.netgate.widget.ACTION_TOGGLE_ADBLOCK"
        const val ACTION_TOGGLE_HOTSPOT = "com.aistudio.netgate.widget.ACTION_TOGGLE_HOTSPOT"
        const val ACTION_REFRESH = "com.aistudio.netgate.widget.ACTION_REFRESH"

        val WIDGET_ACTIONS = setOf(
            ACTION_TOGGLE_VPN,
            ACTION_TOGGLE_DPI,
            ACTION_TOGGLE_ADBLOCK,
            ACTION_TOGGLE_HOTSPOT,
            ACTION_REFRESH
        )

        private const val FALLBACK_COLOR_ACTIVE = 0xFF10B981.toInt()
        private const val FALLBACK_COLOR_ACTIVE_TEXT = 0xFFA7F3D0.toInt()
        private const val FALLBACK_COLOR_INACTIVE = 0xFF94A3B8.toInt()

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return
            val ids = runCatching {
                manager.getAppWidgetIds(ComponentName(appContext, NetGateWidgetProvider::class.java))
            }.getOrDefault(IntArray(0))
            if (ids.isEmpty()) return

            widgetScope.launch {
                runCatching { updateWidgets(appContext, manager, ids) }
            }
        }

        internal suspend fun handleWidgetAction(context: Context, action: String) {
            val preferences = FirewallPreferences(context)
            val currentPrefs = preferences.preferencesFlow.first()

            when (action) {
                ACTION_TOGGLE_VPN -> {
                    val isCurrentlyActive = currentPrefs.isFirewallEnabled ||
                        NetGateVpnService.runtimeState.value.isServiceRunning
                                         if (isCurrentlyActive) {
                        // The service owns the persisted firewall-enabled state; stop writes false after
                        // teardown, so a failed stop cannot leave a stale disabled claim.
                        NetGateVpnService.stop(context)
                    } else {
                        val prepareIntent = runCatching { VpnService.prepare(context) }.getOrNull()
                        if (prepareIntent != null) {
                            val launchIntent = Intent(context, MainActivity::class.java).apply {
                                putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.FIREWALL.name)
                                putExtra(MainActivity.EXTRA_REQUEST_VPN_CONSENT, true)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            runCatching { context.startActivity(launchIntent) }
                        } else {
                            if (VpnGuardManager.runtimeState.value.isConnectedOrConnecting) {
                                VpnGuardManager.disconnect(context, restoreFirewallIfPaused = false)
                            }
                            // The service owns the persisted firewall-enabled state; startOrReload writes
                            // true only after it has actually started.
                            NetGateVpnService.startOrReload(context)
                        }
                    }
                }

                ACTION_TOGGLE_DPI -> {
                    val targetMode = if (currentPrefs.dpiBypassMode == DpiBypassMode.OFF) {
                        DpiBypassMode.AUTOPILOT
                    } else {
                        DpiBypassMode.OFF
                    }
                    preferences.setDpiBypassMode(targetMode)
                }

                ACTION_TOGGLE_ADBLOCK -> {
                    preferences.setAdBlockerEnabled(!currentPrefs.isAdBlockerEnabled)
                }

                ACTION_TOGGLE_HOTSPOT -> {
                    val target = !currentPrefs.hotspotProxyEnabled
                    preferences.setHotspotProxyEnabled(target)
                    if (target) {
                        HotspotProxyService.start(context)
                        HotspotProxyManager.startOrUpdate(
                            context,
                            currentPrefs.copy(hotspotProxyEnabled = true)
                        )
                    } else {
                        HotspotProxyService.stop(context)
                        HotspotProxyManager.stop(context)
                    }
                }

                ACTION_REFRESH -> {
                    HotspotProxyManager.refreshEnvironment(context)
                }
            }
        }

        private suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            requestedIds: IntArray
        ) {
            // The broadcast is public (the provider must be exported for APPWIDGET_UPDATE), so its
            // ids are untrusted. Updating a widget this app does not own throws SecurityException,
            // and a forged list would also be an unbounded amount of binder work.
            val ownedIds = runCatching {
                appWidgetManager.getAppWidgetIds(ComponentName(context, NetGateWidgetProvider::class.java))
            }.getOrDefault(IntArray(0))
            val appWidgetIds = filterOwnedWidgetIds(requestedIds, ownedIds)
            if (appWidgetIds.isEmpty()) return

            val prefs = FirewallPreferences(context).preferencesFlow.first()
            val vpnRunning = NetGateVpnService.runtimeState.value.isServiceRunning
            val killSwitchActive = NetGateVpnService.runtimeState.value.isKillSwitchActive
            val hotspotRunning = HotspotProxyManager.runtimeState.value.isProxyRunning
            val views = buildRemoteViews(
                context = context,
                prefs = prefs,
                vpnRunning = vpnRunning,
                killSwitchActive = killSwitchActive,
                hotspotRunning = hotspotRunning
            )
            for (widgetId in appWidgetIds) {
                runCatching { appWidgetManager.updateAppWidget(widgetId, views) }
            }
        }

        /**
         * Keeps only ids this provider actually owns, de-duplicated and in request order.
         *
         * An APPWIDGET_UPDATE broadcast can be sent by any app to this exported provider, so the
         * ids it carries are attacker-controlled input rather than a trusted widget list.
         */
        internal fun filterOwnedWidgetIds(requested: IntArray, owned: IntArray): IntArray {
            if (requested.isEmpty() || owned.isEmpty()) return IntArray(0)
            val ownedSet = owned.toHashSet()
            return requested.distinct().filter { it in ownedSet }.toIntArray()
        }

        internal fun buildRemoteViews(
            context: Context,
            prefs: FirewallPreferencesState,
            vpnRunning: Boolean,
            killSwitchActive: Boolean = false,
            hotspotRunning: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_netgate_controls)

            val useDynamicYou = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && prefs.useDynamicColor
            val activeAccentColor = if (useDynamicYou) {
                ContextCompat.getColor(context, R.color.widget_active_accent)
            } else {
                FALLBACK_COLOR_ACTIVE
            }
            val activeTextColor = if (useDynamicYou) {
                ContextCompat.getColor(context, R.color.widget_active_text)
            } else {
                FALLBACK_COLOR_ACTIVE_TEXT
            }
            val inactiveColor = if (useDynamicYou) {
                ContextCompat.getColor(context, R.color.widget_inactive_tint)
            } else {
                FALLBACK_COLOR_INACTIVE
            }
            val titleTextColor = ContextCompat.getColor(context, R.color.widget_title_text)
            val subtitleTextColor = ContextCompat.getColor(context, R.color.widget_subtitle_text)

            // A kill switch drops all traffic; it is not normal VPN protection, so do not report
            // "Protected" merely because the firewall TUN is up.
            val vpnActive = (prefs.isFirewallEnabled || vpnRunning) && !killSwitchActive
            val dpiActive = prefs.dpiBypassMode != DpiBypassMode.OFF
            val adBlockActive = prefs.isAdBlockerEnabled
            val hotspotActive = prefs.hotspotProxyEnabled || hotspotRunning

            val activeCount = listOf(vpnActive, dpiActive, adBlockActive, hotspotActive).count { it }
            val statusText = when {
                killSwitchActive -> "Kill Switch • $activeCount ON"
                vpnActive -> "Protected • $activeCount ON"
                hotspotActive -> "Hotspot • $activeCount ON"
                activeCount > 0 -> "$activeCount Ready"
                else -> "Standby"
            }
            val anyHighlighted = vpnActive || hotspotActive
            views.setInt(R.id.widget_brand_icon, "setColorFilter", activeAccentColor)
            views.setTextColor(R.id.widget_title, titleTextColor)
            views.setInt(R.id.widget_refresh_btn, "setColorFilter", subtitleTextColor)

            views.setTextViewText(R.id.widget_status_pill, statusText)
            views.setInt(
                R.id.widget_status_pill,
                "setBackgroundResource",
                if (anyHighlighted) R.drawable.widget_badge_active else R.drawable.widget_badge_inactive
            )
            views.setTextColor(
                R.id.widget_status_pill,
                if (anyHighlighted) activeTextColor else inactiveColor
            )

            val dpiLabel = prefs.dpiBypassMode.title

            bindTile(
                views = views,
                tileId = R.id.widget_tile_vpn,
                iconId = R.id.widget_icon_vpn,
                labelId = R.id.widget_label_vpn,
                stateId = R.id.widget_state_vpn,
                isActive = vpnActive,
                stateLabel = if (vpnActive) "Active" else "Paused",
                activeIconColor = activeAccentColor,
                activeTextColor = activeTextColor,
                inactiveColor = inactiveColor,
                titleTextColor = titleTextColor,
                pendingIntent = createActionPendingIntent(context, ACTION_TOGGLE_VPN, 1001)
            )
            bindTile(
                views = views,
                tileId = R.id.widget_tile_dpi,
                iconId = R.id.widget_icon_dpi,
                labelId = R.id.widget_label_dpi,
                stateId = R.id.widget_state_dpi,
                isActive = dpiActive,
                stateLabel = dpiLabel,
                activeIconColor = activeAccentColor,
                activeTextColor = activeTextColor,
                inactiveColor = inactiveColor,
                titleTextColor = titleTextColor,
                pendingIntent = createActionPendingIntent(context, ACTION_TOGGLE_DPI, 1002)
            )
            bindTile(
                views = views,
                tileId = R.id.widget_tile_adblock,
                iconId = R.id.widget_icon_adblock,
                labelId = R.id.widget_label_adblock,
                stateId = R.id.widget_state_adblock,
                isActive = adBlockActive,
                stateLabel = if (adBlockActive) "On" else "Off",
                activeIconColor = activeAccentColor,
                activeTextColor = activeTextColor,
                inactiveColor = inactiveColor,
                titleTextColor = titleTextColor,
                pendingIntent = createActionPendingIntent(context, ACTION_TOGGLE_ADBLOCK, 1003)
            )
            bindTile(
                views = views,
                tileId = R.id.widget_tile_hotspot,
                iconId = R.id.widget_icon_hotspot,
                labelId = R.id.widget_label_hotspot,
                stateId = R.id.widget_state_hotspot,
                isActive = hotspotActive,
                stateLabel = if (hotspotActive) "Sharing" else "Off",
                activeIconColor = activeAccentColor,
                activeTextColor = activeTextColor,
                inactiveColor = inactiveColor,
                titleTextColor = titleTextColor,
                pendingIntent = createActionPendingIntent(context, ACTION_TOGGLE_HOTSPOT, 1004)
            )

            val openAppIntent = PendingIntent.getActivity(
                context,
                1000,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header, openAppIntent)
            views.setOnClickPendingIntent(
                R.id.widget_refresh_btn,
                createActionPendingIntent(context, ACTION_REFRESH, 1005)
            )

            return views
        }

        private fun bindTile(
            views: RemoteViews,
            tileId: Int,
            iconId: Int,
            labelId: Int,
            stateId: Int,
            isActive: Boolean,
            stateLabel: String,
            activeIconColor: Int,
            activeTextColor: Int,
            inactiveColor: Int,
            titleTextColor: Int,
            pendingIntent: PendingIntent
        ) {
            views.setInt(
                tileId,
                "setBackgroundResource",
                if (isActive) R.drawable.widget_tile_active else R.drawable.widget_tile_inactive
            )
            views.setInt(
                iconId,
                "setColorFilter",
                if (isActive) activeIconColor else inactiveColor
            )
            views.setTextColor(labelId, titleTextColor)
            views.setTextViewText(stateId, stateLabel)
            views.setTextColor(
                stateId,
                if (isActive) activeTextColor else inactiveColor
            )
            views.setOnClickPendingIntent(tileId, pendingIntent)
        }

        private fun createActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, NetGateWidgetActionReceiver::class.java).apply {
                this.action = action
                // Keep delivery explicit and within this app so external callers cannot
                // reach the (non-exported) action receiver.
                `package` = context.packageName
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
