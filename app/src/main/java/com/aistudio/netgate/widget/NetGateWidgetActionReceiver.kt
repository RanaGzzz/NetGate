package com.aistudio.netgate.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aistudio.netgate.service.NetGateVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles the widget's custom action broadcasts. Declared non-exported in the
 * manifest so only this app (and the PendingIntents it creates) can deliver
 * these actions, preventing forged broadcasts from other apps from toggling
 * VPN/firewall/DPI/ad-block/hotspot state.
 */
class NetGateWidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in NetGateWidgetProvider.WIDGET_ACTIONS) return

        val appContext = context.applicationContext
        val pendingResult = runCatching { goAsync() }.getOrNull()
        widgetScope.launch {
            try {
                NetGateWidgetProvider.handleWidgetAction(appContext, action)
                NetGateWidgetProvider.requestUpdate(appContext)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
