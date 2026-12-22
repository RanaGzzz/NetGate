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
import androidx.core.app.NotificationManagerCompat
import com.aistudio.netgate.MainActivity
import com.aistudio.netgate.R
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.DataUsageLimitPeriod
import com.aistudio.netgate.data.model.DataSpikeDetector
import com.aistudio.netgate.data.model.DataUsageLimitPolicy
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.service.power.AdaptiveLoadPolicy
import com.aistudio.netgate.service.power.DeviceResourceState
import com.aistudio.netgate.service.power.DeviceStateSource
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.formatSpeedBytesPerSec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NetworkMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var prefsJob: Job? = null

    private lateinit var preferences: FirewallPreferences

    @Volatile
    private var currentStyle: StatusBarSpeedStyle = StatusBarSpeedStyle.DOWNLOAD_UPLOAD

    @Volatile
    private var showDailyUsage: Boolean = true

    @Volatile
    private var latestPrefs: FirewallPreferencesState = FirewallPreferencesState()

    /** Last notification content actually posted, so an unchanged frame costs nothing. */
    @Volatile
    private var lastNotificationSignature: String? = null

    /** Battery saver, doze and thermal edge signals; only the sampling cadence reads it. */
    private var deviceState: DeviceStateSource? = null

    private val dataSpikeDetector = DataSpikeDetector()
    private var lastSessionBytes = 0L

    /**
     * Screen-interactive gate, shared by the sampling cadence and the notification repaint.
     *
     * Event-driven like [DeviceStateSource]: the receiver is the only thing that changes the value, so
     * a tick reads a cached flow instead of asking the platform (`isInteractive` is a binder call, and
     * the 1 Hz loop used to make it on every sample).
     */
    private lateinit var screenMonitor: ScreenStateMonitor

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AppLogCollector.onServiceStarted("NetworkMonitorService")
        preferences = FirewallPreferences(applicationContext)
        createNotificationChannel()
        screenMonitor = ScreenStateMonitor(this).also { it.start() }
        deviceState = DeviceStateSource(this).also { it.start() }
        observePreferences()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                preferences.setStatusBarSpeedEnabled(false)
                stopMonitorService()
            }
            return START_NOT_STICKY
        }

        SystemNetworkMonitor.markServiceRunning(true)
        ServiceEventLog.record(
            LiveServiceId.NETWORK_MONITOR,
            ServiceEventKind.STARTED,
            "Network monitor service started"
        )
        val initialTelemetry = SystemNetworkMonitor.sampleNow(applicationContext)
        if (!startForegroundCompat(buildNotification(initialTelemetry))) {
            return START_NOT_STICKY
        }
        startSamplingLoop()
        return START_STICKY
    }

    override fun onDestroy() {
        AppLogCollector.onServiceStopped("NetworkMonitorService")
        monitorJob?.cancel()
        prefsJob?.cancel()
        screenMonitor.stop()
        deviceState?.stop()
        deviceState = null
        BackgroundPowerHelper.releaseServiceWakeLock("speed-monitor")
        SystemNetworkMonitor.flushToDisk(applicationContext)
        SystemNetworkMonitor.markServiceRunning(false)
        ServiceEventLog.record(
            LiveServiceId.NETWORK_MONITOR,
            ServiceEventKind.STOPPED,
            "Network monitor service stopped"
        )
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observePreferences() {
        prefsJob?.cancel()
        prefsJob = serviceScope.launch {
            preferences.preferencesFlow.collect { prefs ->
                latestPrefs = prefs
                val styleChanged = currentStyle != prefs.statusBarSpeedStyle ||
                    showDailyUsage != prefs.showStatusBarDailyUsage
                currentStyle = prefs.statusBarSpeedStyle
                showDailyUsage = prefs.showStatusBarDailyUsage

                if (!prefs.isStatusBarSpeedEnabled) {
                    stopMonitorService()
                    return@collect
                }
                if (styleChanged && SystemNetworkMonitor.isServiceActive) {
                    postNotification(SystemNetworkMonitor.telemetryFlow.value)
                }
            }
        }
    }

    private fun startSamplingLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive) {
                // The cadence trades refresh resolution for wakeups; a dark screen, the user's Low
                // Power Mode and platform pressure (battery saver, doze, severe thermal) each select
                // a coarser one. Enforcement never depends on this loop, and totals stay exact
                // because the counters are cumulative and the rate is derived from elapsed time.
                delay(
                    AdaptiveLoadPolicy.sampleIntervalMs(
                        userLowPowerMode = latestPrefs.lowPowerMode,
                        state = deviceState?.state?.value ?: DeviceResourceState(),
                        isScreenInteractive = screenMonitor.isInteractive
                    )
                )
                val telemetry = SystemNetworkMonitor.sampleNow(applicationContext)
                if (latestPrefs.autoBlockWifiOnIdleEnabled) {
                    WifiAutomationManager.evaluateIdleSample(
                        context = applicationContext,
                        activeNetworkType = telemetry.activeNetworkType,
                        totalBytesPerSec = telemetry.totalBytesPerSec,
                        prefs = latestPrefs,
                        samplingOwner = "network-monitor"
                    )
                }
                postNotification(telemetry)
                evaluateUsageLimit(telemetry)
                evaluateDataSpike(telemetry)
            }
        }
    }

    private fun evaluateUsageLimit(telemetry: LiveNetworkTelemetry) {
        val limit = latestPrefs.dataUsageLimit
        if (!limit.isConfigured) return
        val usedBytes = when (limit.period) {
            DataUsageLimitPeriod.DAILY -> telemetry.todayTotalBytes
            DataUsageLimitPeriod.MONTHLY -> telemetry.monthTotalBytes
        }
        val evaluation = DataUsageLimitPolicy.evaluate(
            state = limit,
            usedBytes = usedBytes,
            nowMillis = System.currentTimeMillis()
        )
        if (!evaluation.shouldNotify) return

        val manager = getSystemService(NotificationManager::class.java)
        if (manager != null) {
            ensureUsageAlertChannel(manager)
            val intent = PendingIntent.getActivity(
                this,
                104,
                Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.DATA_USAGE.name)
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val periodLabel = if (limit.period == DataUsageLimitPeriod.DAILY) "daily" else "monthly"
            val notification = NotificationCompat.Builder(this, USAGE_ALERT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_shield_notification)
                .setContentTitle(getString(R.string.data_usage_limit_title))
                .setContentText(
                    getString(
                        R.string.data_usage_limit_message,
                        periodLabel,
                        formatDataBytes(evaluation.usedBytes),
                        formatDataBytes(evaluation.limitBytes)
                    )
                )
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        getString(
                            R.string.data_usage_limit_message,
                            periodLabel,
                            formatDataBytes(evaluation.usedBytes),
                            formatDataBytes(evaluation.limitBytes)
                        )
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(intent)
                .build()
            runCatching { manager.notify(USAGE_ALERT_NOTIFICATION_ID, notification) }
        }
        serviceScope.launch {
            preferences.setDataUsageLimitNotifiedPeriod(evaluation.periodKey)
        }
    }

    private fun evaluateDataSpike(telemetry: LiveNetworkTelemetry) {
        val settings = latestPrefs.dataSpikeAlert
        if (!settings.isEnabled) {
            lastSessionBytes = telemetry.sessionTotalBytes
            return
        }
        val delta = (telemetry.sessionTotalBytes - lastSessionBytes).coerceAtLeast(0L)
        lastSessionBytes = telemetry.sessionTotalBytes
        val now = System.currentTimeMillis()
        dataSpikeDetector.record(now, delta)
        if (!dataSpikeDetector.shouldAlert(now, settings.thresholdBytes)) return

        val manager = getSystemService(NotificationManager::class.java) ?: return
        ensureUsageAlertChannel(manager)
        val intent = PendingIntent.getActivity(
            this,
            105,
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.DATA_USAGE.name)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, USAGE_ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(getString(R.string.data_spike_title))
            .setContentText(
                getString(
                    R.string.data_spike_message,
                    settings.thresholdMb
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()
        runCatching { manager.notify(SPIKE_ALERT_NOTIFICATION_ID, notification) }
    }

    private fun ensureUsageAlertChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (manager.getNotificationChannel(USAGE_ALERT_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            USAGE_ALERT_CHANNEL_ID,
            getString(R.string.data_usage_limit_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.data_usage_limit_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    private fun stopMonitorService() {
        monitorJob?.cancel()
        monitorJob = null
        SystemNetworkMonitor.flushToDisk(applicationContext)
        SystemNetworkMonitor.markServiceRunning(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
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
        }.fold(
            onSuccess = { true },
            onFailure = { error ->
                // Most commonly a denied POST_NOTIFICATIONS/FGS policy: the system would never show
                // the speed icon, so turn the preference back off instead of running invisibly.
                android.util.Log.w("NetworkMonitorService", "Unable to start speed monitor", error)
                SystemNetworkMonitor.flushToDisk(applicationContext)
                SystemNetworkMonitor.markServiceRunning(false)
                serviceScope.launch {
                    preferences.setStatusBarSpeedEnabled(false)
                    stopSelf()
                }
                false
            }
        )
    }

    private fun postNotification(telemetry: LiveNetworkTelemetry) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val signature = notificationSignature(telemetry, currentStyle, showDailyUsage)
        if (!shouldRefreshNotification(screenMonitor.isInteractive, signature, lastNotificationSignature)) return
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification(telemetry)) }
            .onSuccess { lastNotificationSignature = signature }
    }

    private fun createNotificationChannel() {
        ensureNotificationChannel(applicationContext)
    }

    private fun buildNotification(telemetry: LiveNetworkTelemetry): Notification {
        val openMonitorIntent = PendingIntent.getActivity(
            this,
            102,
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.DATA_USAGE.name)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            103,
            Intent(this, NetworkMonitorService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val netLabel = when (telemetry.activeNetworkType) {
            ActiveNetworkType.WIFI -> "Wi-Fi"
            ActiveNetworkType.MOBILE_DATA -> "Mobile"
            ActiveNetworkType.OTHER -> "Ethernet"
            ActiveNetworkType.NONE -> "Offline"
        }

        val dlSpeed = formatSpeedBytesPerSec(telemetry.downloadBytesPerSec)
        val ulSpeed = formatSpeedBytesPerSec(telemetry.uploadBytesPerSec)
        val title = "↓ $dlSpeed   ↑ $ulSpeed"

        val body = if (showDailyUsage) {
            "Today: ↓ ${formatDataBytes(telemetry.todayTotalRxBytes)} • ↑ ${formatDataBytes(telemetry.todayTotalTxBytes)} ($netLabel)"
        } else {
            "Session: ↓ ${formatDataBytes(telemetry.sessionRxBytes)} • ↑ ${formatDataBytes(telemetry.sessionTxBytes)} ($netLabel)"
        }

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle("NetGate Live Network • $netLabel")
            .addLine("Incoming (DL): $dlSpeed  (Peak ${formatSpeedBytesPerSec(telemetry.peakDownloadBytesPerSec)})")
            .addLine("Outgoing (UL): $ulSpeed  (Peak ${formatSpeedBytesPerSec(telemetry.peakUploadBytesPerSec)})")
            .addLine("Today Wi-Fi: ↓ ${formatDataBytes(telemetry.todayWifiRxBytes)}  •  ↑ ${formatDataBytes(telemetry.todayWifiTxBytes)}")
            .addLine("Today Mobile: ↓ ${formatDataBytes(telemetry.todayMobileRxBytes)}  •  ↑ ${formatDataBytes(telemetry.todayMobileTxBytes)}")

        val speedIcon = StatusBarIconRenderer.createSpeedIcon(this, telemetry, currentStyle)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(speedIcon)
            .setColor(android.graphics.Color.WHITE)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(inboxStyle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openMonitorIntent)
            .addAction(0, getString(R.string.speed_monitor_stop), stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.aistudio.netgate.service.NETWORK_MONITOR_START"
        const val ACTION_STOP = "com.aistudio.netgate.service.NETWORK_MONITOR_STOP"

        const val LEGACY_CHANNEL_ID = "netgate_speed_monitor_channel"
        const val CHANNEL_ID = "netgate_speed_monitor_channel_v2"
        const val USAGE_ALERT_CHANNEL_ID = "netgate_usage_alert_channel"
        private const val NOTIFICATION_ID = 4042
        private const val USAGE_ALERT_NOTIFICATION_ID = 4043
        private const val SPIKE_ALERT_NOTIFICATION_ID = 4044

        /**
         * Creates or upgrades the silent-sound IMPORTANCE_DEFAULT channel required on Android 15–17
         * so SystemUI does not hide the live status-bar speed icon as a silent/low-importance item.
         */
        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.speed_monitor_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.speed_monitor_channel_description)
                setShowBadge(false)
                enableVibration(false)
                enableLights(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        /**
         * Android 15–17 hides the status bar icon when notifications are blocked OR when the
         * channel importance is downgraded below IMPORTANCE_DEFAULT (e.g. Low/Min/Silent).
         */
        fun areNotificationsBlocked(context: Context): Boolean {
            val nm = NotificationManagerCompat.from(context)
            if (!nm.areNotificationsEnabled()) return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = nm.getNotificationChannel(CHANNEL_ID)
                if (channel != null && channel.importance < NotificationManager.IMPORTANCE_DEFAULT) {
                    return true
                }
            }
            return false
        }

        fun isChannelImportanceTooLow(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val nm = NotificationManagerCompat.from(context)
            if (!nm.areNotificationsEnabled()) return false
            val channel = nm.getNotificationChannel(CHANNEL_ID) ?: return false
            return channel.importance != NotificationManager.IMPORTANCE_NONE &&
                channel.importance < NotificationManager.IMPORTANCE_DEFAULT
        }

        /**
         * Whether a sampled frame is worth a notification rebuild.
         *
         * Sampling continues while the screen is off — the counters are kernel totals, so skipping a
         * repaint loses nothing — but nobody can see the status bar then, and an idle device was paying
         * a rebuild plus a `notify()` round trip every second for it. The first tick after the screen
         * comes back repaints, because the signature no longer matches what was last posted. The
         * cadence itself slows to [AdaptiveLoadPolicy.SCREEN_OFF_SAMPLE_INTERVAL_MS] meanwhile.
         */
        internal fun shouldRefreshNotification(
            isInteractive: Boolean,
            signature: String,
            lastPostedSignature: String?
        ): Boolean = isInteractive && signature != lastPostedSignature

        /**
         * Everything [buildNotification] renders, so an unchanged frame can skip the rebuild and the
         * `notify()` round trip. The 1 s loop used to repost "↓ 0 B/s ↑ 0 B/s" every second.
         */
        internal fun notificationSignature(
            telemetry: LiveNetworkTelemetry,
            style: StatusBarSpeedStyle,
            showDailyUsage: Boolean
        ): String {
            val totals = if (showDailyUsage) {
                "${formatDataBytes(telemetry.todayTotalRxBytes)}/${formatDataBytes(telemetry.todayTotalTxBytes)}"
            } else {
                "${formatDataBytes(telemetry.sessionRxBytes)}/${formatDataBytes(telemetry.sessionTxBytes)}"
            }
            return listOf(
                style.name,
                telemetry.activeNetworkType.name,
                formatSpeedBytesPerSec(telemetry.downloadBytesPerSec),
                formatSpeedBytesPerSec(telemetry.uploadBytesPerSec),
                formatSpeedBytesPerSec(telemetry.peakDownloadBytesPerSec),
                formatSpeedBytesPerSec(telemetry.peakUploadBytesPerSec),
                totals,
                formatDataBytes(telemetry.todayWifiRxBytes),
                formatDataBytes(telemetry.todayWifiTxBytes),
                formatDataBytes(telemetry.todayMobileRxBytes),
                formatDataBytes(telemetry.todayMobileTxBytes)
            ).joinToString("|")
        }

        fun start(context: Context) {
            val intent = Intent(context, NetworkMonitorService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, NetworkMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(intent)
            }
        }
    }
}
