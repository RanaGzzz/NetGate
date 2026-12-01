package com.aistudio.netgate.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aistudio.netgate.data.local.FirewallPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val systemReschedule = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (!systemReschedule &&
            action != AppTimerScheduler.ACTION_CHECK_TIMERS &&
            action != WifiAutomationManager.ACTION_GLOBAL_WIFI_TIMER &&
            action != WifiAutomationManager.ACTION_UNLOCK_GLOBAL_WIFI
        ) {
            return
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when {
                    systemReschedule -> rescheduleAfterSystemEvent(appContext)
                    action == AppTimerScheduler.ACTION_CHECK_TIMERS -> applyDueAppTimers(appContext)
                    action == WifiAutomationManager.ACTION_GLOBAL_WIFI_TIMER -> {
                        WifiAutomationManager.processDueWifiTimer(appContext)
                    }
                    action == WifiAutomationManager.ACTION_UNLOCK_GLOBAL_WIFI -> {
                        WifiAutomationManager.setGlobalWifiLocked(appContext, locked = false)
                    }
                }
            } catch (_: Throwable) {
                // A failure here must never escape the coroutine and crash the process; the timers
                // and Wi-Fi automations simply retry on their next alarm.
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * Re-arms every timer the system lost with the process.
     *
     * AlarmManager drops all pending alarms when the device reboots or the app is replaced, while the
     * app timers live in Room and the global Wi-Fi deadline in DataStore. Without this both would
     * stay armed only on paper: a timer that expired while the device was off is applied now, and a
     * timer still in the future gets its alarm back.
     */
    internal suspend fun rescheduleAfterSystemEvent(context: Context) {
        applyDueAppTimers(context)
        WifiAutomationManager.processDueWifiTimer(context)
    }

    private suspend fun applyDueAppTimers(context: Context) {
        val expired = AppTimerScheduler.processDueTimers(context)
        if (expired.isEmpty()) return
        val prefs = FirewallPreferences(context).preferencesFlow.first()
        if (prefs.isFirewallEnabled) {
            NetGateVpnService.startOrReload(context)
        }
    }
}
