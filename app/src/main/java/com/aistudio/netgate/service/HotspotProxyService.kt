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
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.FamilyPolicyEntity
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.service.power.AdaptiveLoadPolicy
import com.aistudio.netgate.service.power.DeviceResourceState
import com.aistudio.netgate.service.power.DeviceStateSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class HotspotPolicySnapshot(
    val prefs: FirewallPreferencesState,
    val websiteRules: List<WebsiteRuleEntity>,
    val adLists: List<AdFilterListEntity>,
    val customRules: List<AdCustomRuleEntity>,
    val familyPolicies: List<FamilyPolicyEntity>
)

class HotspotProxyService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var configJob: Job? = null
    private var refreshJob: Job? = null
    private var advancedJob: Job? = null
    private lateinit var preferences: FirewallPreferences
    private lateinit var advancedPreferences: AdvancedPreferences
    private lateinit var screenMonitor: ScreenStateMonitor
    private var deviceState: DeviceStateSource? = null
    private var lastAdSignature: String? = null

    /** Last notification content actually posted, so an unchanged 3 s refresh costs nothing. */
    @Volatile
    private var lastNotificationSignature: String? = null
    private var cachedMatcher: AdBlockMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AppLogCollector.onServiceStarted("HotspotProxyService")
        preferences = FirewallPreferences(applicationContext)
        advancedPreferences = AdvancedPreferences(applicationContext)
        createNotificationChannel()
        screenMonitor = ScreenStateMonitor(this).also { it.start() }
        deviceState = DeviceStateSource(this).also { it.start() }
        observePolicies()
        observeAdvancedPreferences()
        startRefreshLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                preferences.setHotspotProxyEnabled(false)
                stopHotspotService()
            }
            return START_NOT_STICKY
        }

        startForegroundCompat(buildNotification(HotspotProxyManager.runtimeState.value))
        ServiceEventLog.record(
            LiveServiceId.HOTSPOT,
            ServiceEventKind.STARTED,
            "Hotspot proxy service started"
        )
        HotspotProxyManager.refreshEnvironment(applicationContext)
        return START_STICKY
    }

    override fun onDestroy() {
        AppLogCollector.onServiceStopped("HotspotProxyService")
        configJob?.cancel()
        refreshJob?.cancel()
        advancedJob?.cancel()
        screenMonitor.stop()
        deviceState?.stop()
        deviceState = null
        HotspotProxyManager.stop(applicationContext)
        ServiceEventLog.record(
            LiveServiceId.HOTSPOT,
            ServiceEventKind.STOPPED,
            "Hotspot proxy service stopped"
        )
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observePolicies() {
        val db = NetGateDatabase.getInstance(applicationContext)
        configJob = serviceScope.launch {
            withContext(Dispatchers.IO) {
                db.adFilterListDao().insertMissingFilterLists(AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS)
            }
            combine(
                preferences.preferencesFlow,
                db.websiteRuleDao().observeAllRules(),
                db.adFilterListDao().observeAllFilterLists(),
                db.adCustomRuleDao().observeAllRules(),
                db.familyPolicyDao().observeAllPolicies()
            ) { prefs, websiteRules, adLists, customRules, familyPolicies ->
                HotspotPolicySnapshot(prefs, websiteRules, adLists, customRules, familyPolicies)
            }.collectLatest { snapshot ->
                val prefs = snapshot.prefs
                val websiteRules = snapshot.websiteRules
                val adLists = snapshot.adLists
                val customRules = snapshot.customRules
                if (!prefs.hotspotProxyEnabled) {
                    stopHotspotService()
                    return@collectLatest
                }

                val activeProfileId = prefs.smartProtectionProfile.name
                val storedFamilyPolicy = snapshot.familyPolicies
                    .firstOrNull { it.profileId == activeProfileId }
                    ?.let { FamilyPolicyMapper.fromEntity(it).getOrNull() }
                val resolvedFamilyPolicy = FamilyPolicyResolver
                    .resolveForProfile(activeProfileId, storedFamilyPolicy)
                    .getOrElse {
                        FamilyPolicyResolver.resolveForProfile(activeProfileId, null).getOrNull()
                    }
                val adultFilterActive = prefs.hotspotApplyNetGateFilters &&
                    resolvedFamilyPolicy?.adultContentFiltering?.let { config ->
                        config.isEnabled &&
                            config.mode == AdultContentFilterMode.FILTER &&
                            config.filterListIds.isNotEmpty()
                    } == true
                val sig = if (!prefs.hotspotApplyNetGateFilters ||
                    (!prefs.isAdBlockerEnabled && !adultFilterActive)
                ) {
                    "OFF"
                } else {
                    computeAdMatcherSignature(
                        isAdBlockerEnabled = true,
                        adFilterLists = adLists,
                        smartProtectionProfile = prefs.smartProtectionProfile,
                        customRules = customRules
                    )
                }
                if (sig != lastAdSignature) {
                    lastAdSignature = sig
                    cachedMatcher = if (sig == "OFF") {
                        AdBlockMatcherSnapshot.EMPTY
                    } else {
                        withContext(Dispatchers.IO) {
                            AdBlockFilterEngine.buildMatcherSnapshot(
                                applicationContext,
                                adLists,
                                customRules = customRules,
                                activeProfileId = prefs.smartProtectionProfile.name
                            )
                        }
                    }
                }

                HotspotProxyManager.updateFilterPolicies(
                    prefs = prefs,
                    websiteRules = websiteRules,
                    adMatcher = cachedMatcher,
                    familyPolicy = resolvedFamilyPolicy
                )
                val started = HotspotProxyManager.startOrUpdate(applicationContext, prefs)
                if (!started) {
                    preferences.setHotspotProxyEnabled(false)
                    stopHotspotService()
                    return@collectLatest
                }
                postNotification(HotspotProxyManager.runtimeState.value)
            }
        }
    }

    private fun observeAdvancedPreferences() {
        advancedJob?.cancel()
        advancedJob = serviceScope.launch {
            advancedPreferences.flow.collect { advanced ->
                HotspotProxyManager.updateAdvancedPreferences(advanced)
            }
        }
    }

    /**
     * Keeps the hotspot card and notification current — but only while someone can see them.
     *
     * This used to wake every 3 s for the service's whole lifetime, including overnight with no
     * clients and the screen off, and each pass enumerated network interfaces and queried OS tethering
     * counters. While the screen is off the loop now suspends on [ScreenStateMonitor] instead, and its
     * first pass after the screen returns republishes from absolute counters.
     */
    private fun startRefreshLoop() {
        refreshJob = serviceScope.launch {
            while (isActive) {
                refreshEnvironmentAndNotification()
                if (screenMonitor.isInteractive) {
                    // Battery saver, doze and severe thermal pressure widen this refresh; the proxy,
                    // its policy and every client connection keep running unchanged either way.
                    delay(
                        AdaptiveLoadPolicy.hotspotRefreshIntervalMs(
                            deviceState?.state?.value ?: DeviceResourceState()
                        )
                    )
                } else {
                    screenMonitor.awaitInteractive()
                }
            }
        }
    }

    private fun refreshEnvironmentAndNotification() {
        HotspotProxyManager.refreshEnvironment(applicationContext)
        postNotification(HotspotProxyManager.runtimeState.value)
    }

    private fun stopHotspotService() {
        configJob?.cancel()
        refreshJob?.cancel()
        HotspotProxyManager.stop(applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun postNotification(state: HotspotProxyRuntimeState) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        // The 3 s refresh reposts the same text most of the time; skip the rebuild and the notify.
        val signature = "${state.shareModeLabel}|${state.suggestedProxyHost}|${state.activePort}|" +
            "${state.clients.size}|${formatDataBytes(state.totalRelayedBytes)}"
        if (signature == lastNotificationSignature) return
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification(state)) }
            .onSuccess { lastNotificationSignature = signature }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.hotspot_proxy_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.hotspot_proxy_channel_description)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: HotspotProxyRuntimeState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            201,
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.HOTSPOT.name)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            202,
            Intent(this, HotspotProxyService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clientsCount = state.clients.size
        val summary = "Proxy ${state.suggestedProxyHost}:${state.activePort} • $clientsCount client(s) • ${formatDataBytes(state.totalRelayedBytes)}"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("NetGate Hotspot Proxy • ${state.shareModeLabel}")
            .setContentText(summary)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "Stop Proxy", stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.aistudio.netgate.service.HOTSPOT_PROXY_START"
        const val ACTION_STOP = "com.aistudio.netgate.service.HOTSPOT_PROXY_STOP"
        private const val CHANNEL_ID = "netgate_hotspot_proxy_channel"
        private const val NOTIFICATION_ID = 4088

        fun start(context: Context) {
            val intent = Intent(context, HotspotProxyService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, HotspotProxyService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
