package com.aistudio.netgate.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.aistudio.netgate.MainActivity
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.util.concurrent.atomic.AtomicBoolean

class VpnGuardService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // Static companion state survives a service instance recreation within the same process.
        // Reset only the per-instance foreground/notification flags. pendingStop is deliberately
        // preserved so a stop requested before (or during) recreation is not erased.
        synchronized(stateLock) {
            isForegroundStarted.set(false)
            lastNotificationSignature = null
        }
        AppLogCollector.onServiceStarted("VpnGuardService")
        createNotificationChannel(this)
        channelReady.set(true)
    }

    /**
     * Clears per-instance companion state except [pendingStop], which is preserved across
     * recreation. Called from [onCreate] and from tests. Channel registration is left alone.
     */
    internal fun resetLifecycleState() {
        synchronized(stateLock) {
            isForegroundStarted.set(false)
            lastNotificationSignature = null
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val needsPromotion = synchronized(stateLock) { !isForegroundStarted.get() }
                if (needsPromotion) {
                    promoteForegroundSafely(buildNotification(this, VpnGuardManager.runtimeState.value))
                }
                synchronized(stateLock) {
                    pendingStop.set(false)
                    isForegroundStarted.set(false)
                }
                VpnGuardManager.disconnectAsync(applicationContext, restoreFirewallIfPaused = false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_NOTIFICATION -> {
                val needsPromotion = synchronized(stateLock) { !isForegroundStarted.get() }
                if (needsPromotion) {
                    promoteForegroundSafely(buildNotification(this, VpnGuardManager.runtimeState.value))
                } else {
                    runCatching {
                        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                        mgr?.notify(NOTIFICATION_ID, buildNotification(this, VpnGuardManager.runtimeState.value))
                    }
                }
                return START_STICKY
            }
            else -> {
                ensureChannel(this)
                val notification = buildNotification(this, VpnGuardManager.runtimeState.value)
                val promoted = promoteForegroundSafely(notification)
                val wasPending = synchronized(stateLock) {
                    isForegroundStarted.set(promoted)
                    lastNotificationSignature = null
                    pendingStop.getAndSet(false)
                }
                if (wasPending || !promoted) {
                    synchronized(stateLock) { isForegroundStarted.set(false) }
                    stopSelf()
                    return START_NOT_STICKY
                }
                ServiceEventLog.record(
                    LiveServiceId.VPN_GUARD,
                    ServiceEventKind.STARTED,
                    "VPN Guard foreground service started"
                )
                return START_STICKY
            }
        }
    }

    private fun promoteForegroundSafely(notification: Notification): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
    }

    override fun onDestroy() {
        AppLogCollector.onServiceStopped("VpnGuardService")
        synchronized(stateLock) {
            isForegroundStarted.set(false)
            pendingStop.set(false)
            lastNotificationSignature = null
        }
        ServiceEventLog.record(
            LiveServiceId.VPN_GUARD,
            ServiceEventKind.STOPPED,
            "VPN Guard foreground service stopped"
        )
        serviceScope.cancel()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "netgate_vpn_guard_channel"
        private const val NOTIFICATION_ID = 1094
        private const val ACTION_START = "com.aistudio.netgate.action.VPN_GUARD_START"
        private const val ACTION_STOP = "com.aistudio.netgate.action.VPN_GUARD_STOP"
        private const val ACTION_UPDATE_NOTIFICATION = "com.aistudio.netgate.action.VPN_GUARD_UPDATE"

        private val stateLock = Any()

        private val isForegroundStarted = AtomicBoolean(false)
        private val pendingStop = AtomicBoolean(false)

        /** Guards the one-time channel registration; it used to run on every stats notification. */
        private val channelReady = AtomicBoolean(false)

        // Test-only accessors for the companion state, so lifecycle tests can assert that a
        // recreated service does not inherit stale values.
        internal fun isForegroundStartedForTesting(): Boolean = isForegroundStarted.get()

        internal fun isPendingStopForTesting(): Boolean = pendingStop.get()

        internal fun lastNotificationSignatureForTesting(): String? = lastNotificationSignature

        /** Rendered text of the last posted notification; see [updateNotification]. */
        @Volatile
        private var lastNotificationSignature: String? = null

        private fun ensureChannel(context: Context) {
            if (channelReady.get()) {
                // The channel may have been deleted by the system; recreate it in that case.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    if (mgr?.getNotificationChannel(CHANNEL_ID) == null) {
                        runCatching { createNotificationChannel(context) }
                    }
                }
                return
            }
            runCatching { createNotificationChannel(context) }
            channelReady.set(true)
        }

        fun start(context: Context) {
            synchronized(stateLock) { pendingStop.set(false) }
            val intent = Intent(context, VpnGuardService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun updateNotification(context: Context, state: VpnGuardRuntimeState) {
            val isPausedNetworkLoss =
                state.connectionState == VpnGuardConnectionState.CONNECTING &&
                    state.errorMessage == "Network lost - reconnecting"
            if (state.connectionState != VpnGuardConnectionState.CONNECTED && !isPausedNetworkLoss) return
            val signature = vpnGuardNotificationSignature(state)
            synchronized(stateLock) {
                if (signature == lastNotificationSignature) return
                lastNotificationSignature = signature
            }
            // The tunnel stats loop calls this once a second; skip the rebuild when the rendered text
            // did not change (idle tunnel, or the same KB/MB bucket) and the notify() binder call with it.
            runCatching {
                ensureChannel(context)
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                mgr?.notify(NOTIFICATION_ID, buildNotification(context, state))
            }
        }

        fun stop(context: Context) {
            val shouldStopService: Boolean
            synchronized(stateLock) {
                pendingStop.set(true)
                shouldStopService = isForegroundStarted.get()
            }
            if (shouldStopService) {
                runCatching {
                    context.stopService(Intent(context, VpnGuardService::class.java))
                }
            }
        }

        private fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.vpn_guard_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.vpn_guard_channel_description)
                    setShowBadge(false)
                }
                mgr.createNotificationChannel(channel)
            }
        }

        private fun buildNotification(context: Context, state: VpnGuardRuntimeState): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.VPN_GUARD.name)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                410,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val stopIntent = Intent(context, VpnGuardService::class.java).apply {
                action = ACTION_STOP
            }
            val stopPending = PendingIntent.getService(
                context,
                411,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val scopeTitle = vpnGuardNotificationTitle(state)
            val text = vpnGuardNotificationText(state)

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_vpn_tunnel_shield)
                .setContentTitle(scopeTitle)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openPending)
                .addAction(0, "Disconnect", stopPending)
                .build()
        }
    }
}
