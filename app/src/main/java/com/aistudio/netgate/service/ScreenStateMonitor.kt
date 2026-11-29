package com.aistudio.netgate.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Screen-interactive gate for refresh loops that only feed something a person can see.
 *
 * A 1–3 s loop that repaints a notification or a stats card has no observer while the screen is off,
 * yet it keeps waking the CPU for the whole session. [awaitInteractive] suspends such a loop instead:
 * there are no wakeups until the screen comes back, and the first iteration after it returns
 * republishes from absolute counters, so nothing is lost.
 *
 * Not a substitute for work that has to happen while the screen is off — enforcement, packet
 * handling and the traffic sampler all keep running regardless. Only use this for refresh paths whose
 * sole consumer is the visible UI or the status bar.
 *
 * The receiver exists only between [start] and [stop], so a stopped service leaves nothing registered.
 */
internal class ScreenStateMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(PowerManager::class.java)

    private val _isInteractive = MutableStateFlow(readInteractive())

    /** Current state; true when the platform cannot answer, so a missing manager never parks a loop. */
    val isInteractiveFlow: StateFlow<Boolean> = _isInteractive.asStateFlow()

    val isInteractive: Boolean
        get() = _isInteractive.value

    private var receiver: BroadcastReceiver? = null

    /** Registers the screen-state receiver. Safe to call more than once; each call re-reads the state. */
    fun start() {
        _isInteractive.value = readInteractive()
        if (receiver != null) return
        val registered = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                // Re-read instead of trusting the action: SCREEN_ON and SCREEN_OFF can arrive out of
                // order during a fast off/on cycle.
                _isInteractive.value = readInteractive()
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                registered,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.onSuccess {
            _isInteractive.value = readInteractive()
            receiver = registered
        }
    }

    /** Unregisters the receiver. Safe to call more than once. */
    fun stop() {
        receiver?.let { runCatching { appContext.unregisterReceiver(it) } }
        receiver = null
    }

    /**
     * Returns at once while the screen is on, and otherwise suspends until it is.
     *
     * Reads the state first so a screen that came back before this call is not missed.
     */
    suspend fun awaitInteractive() {
        if (isInteractive) return
        _isInteractive.first { it }
    }

    private fun readInteractive(): Boolean = powerManager?.isInteractive ?: true
}
