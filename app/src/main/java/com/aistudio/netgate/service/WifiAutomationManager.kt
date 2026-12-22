package com.aistudio.netgate.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.net.wifi.WifiManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.aistudio.netgate.MainActivity
import com.aistudio.netgate.R
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.NetworkAutomationAction
import com.aistudio.netgate.data.model.NetworkAutomationPolicy
import com.aistudio.netgate.data.model.WifiIdleStatus
import com.aistudio.netgate.data.model.WifiProfileLockAction
import com.aistudio.netgate.data.model.WifiProfilePolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.sync.withLock

/**
 * Who is holding the global Wi-Fi lock. Only a [PROFILE] lock is released on an SSID change and
 * only an [AUTOMATION] lock is released when the network type changes; anything else is the user.
 */
enum class WifiLockOrigin { USER, PROFILE, AUTOMATION }

data class WifiIdleTickResult(
    val idleElapsedMillis: Long,
    val thresholdMillis: Long,
    val isTracking: Boolean,
    val shouldTriggerLock: Boolean
)

/**
 * Pure deterministic idle Wi-Fi detector.
 * Counts continuous idle milliseconds when connected to Wi-Fi and traffic stays below 2 KB/s.
 */
class WifiIdleStateMachine(
    private val idleBytesPerSecThreshold: Long = DEFAULT_IDLE_BYTES_PER_SEC
) {
    private var accumulatedIdleMs: Long = 0L

    fun reset() {
        accumulatedIdleMs = 0L
    }

    fun onTick(
        isWifiActive: Boolean,
        isAlreadyLocked: Boolean,
        autoLockEnabled: Boolean,
        thresholdMinutes: Int,
        totalBytesPerSec: Long,
        deltaMillis: Long
    ): WifiIdleTickResult {
        val thresholdMs = thresholdMinutes.coerceIn(1, 240) * 60_000L
        if (!autoLockEnabled || !isWifiActive || isAlreadyLocked) {
            accumulatedIdleMs = 0L
            return WifiIdleTickResult(
                idleElapsedMillis = 0L,
                thresholdMillis = thresholdMs,
                isTracking = false,
                shouldTriggerLock = false
            )
        }

        if (totalBytesPerSec >= idleBytesPerSecThreshold) {
            accumulatedIdleMs = 0L
            return WifiIdleTickResult(
                idleElapsedMillis = 0L,
                thresholdMillis = thresholdMs,
                isTracking = true,
                shouldTriggerLock = false
            )
        }

        accumulatedIdleMs = (accumulatedIdleMs + deltaMillis.coerceAtLeast(0L)).coerceAtMost(thresholdMs)
        val triggered = accumulatedIdleMs >= thresholdMs
        if (triggered) {
            accumulatedIdleMs = 0L
        }
        return WifiIdleTickResult(
            idleElapsedMillis = if (triggered) thresholdMs else accumulatedIdleMs,
            thresholdMillis = thresholdMs,
            isTracking = true,
            shouldTriggerLock = triggered
        )
    }

    companion object {
        const val DEFAULT_IDLE_BYTES_PER_SEC = 2048L
    }
}

/**
 * Deadline arithmetic for the Wi-Fi automation loop in `NetGateVpnService`.
 *
 * Pure on purpose: the battery cost of the loop is decided entirely by the value it returns, so the
 * "how long may we sleep" decision is unit-tested instead of being buried in a service.
 */
internal object WifiAutomationScheduler {

    /**
     * Shortest re-check after a deadline was due but its state had not settled yet (the preference or
     * rule write that clears it is asynchronous), so a fired deadline cannot spin the loop.
     */
    const val MIN_RECHECK_DELAY_MS = 1_000L

    /** Idle auto-block is the only consumer that needs continuous throughput samples. */
    const val IDLE_SAMPLE_INTERVAL_MS = 2_000L

    /**
     * Safety re-validation cap: a missed wake signal may delay automation by at most this much.
     * Four wakeups an hour in the worst case, instead of the 1,800 an unconditional 2 s tick cost.
     */
    const val MAX_SLEEP_MS = 15 * 60 * 1000L

    /**
     * Milliseconds to sleep before the next automation pass.
     *
     * Returns `null` when nothing is scheduled — the caller then waits for a change signal instead of
     * waking up to find out that nothing changed.
     */
    fun nextDelayMs(
        nowMs: Long,
        globalWifiTimerExpiresAtMs: Long,
        earliestRuleExpiryAtMs: Long,
        idleSamplingActive: Boolean
    ): Long? {
        if (idleSamplingActive) return IDLE_SAMPLE_INTERVAL_MS

        var nextDeadlineMs: Long? = null
        if (globalWifiTimerExpiresAtMs > 0L) nextDeadlineMs = globalWifiTimerExpiresAtMs
        if (earliestRuleExpiryAtMs > 0L &&
            (nextDeadlineMs == null || earliestRuleExpiryAtMs < nextDeadlineMs)
        ) {
            nextDeadlineMs = earliestRuleExpiryAtMs
        }
        val deadline = nextDeadlineMs ?: return null
        return (deadline - nowMs).coerceIn(MIN_RECHECK_DELAY_MS, MAX_SLEEP_MS)
    }
}

object WifiAutomationManager {

    const val ACTION_GLOBAL_WIFI_TIMER = "com.aistudio.netgate.service.ACTION_GLOBAL_WIFI_TIMER"
    const val ACTION_UNLOCK_GLOBAL_WIFI = "com.aistudio.netgate.service.ACTION_UNLOCK_GLOBAL_WIFI"

    private const val TIMER_ALARM_REQUEST_CODE = 7099
    private const val CHANNEL_ID = "netgate_wifi_automation_channel"
    private const val NOTIFICATION_ID = 4099

    private val idleLock = Any()
    private val profileLockMutex = Mutex()
    private val idleTriggerMutex = Mutex()
    private val idleStateMachine = WifiIdleStateMachine()
    private var lastIdleCheckMs: Long = 0L
    private var lastSamplingOwner: String? = null
    private var samplingOwnerInitialized: Boolean = false
    private val idleLockTriggerPending = AtomicBoolean(false)

    private val _idleStatus = MutableStateFlow(WifiIdleStatus())
    val idleStatus: StateFlow<WifiIdleStatus> = _idleStatus.asStateFlow()

    suspend fun scheduleWifiTimer(context: Context, durationMinutes: Int): Long {
        val durationMs = durationMinutes.coerceIn(1, 720) * 60_000L
        val nowMs = System.currentTimeMillis()
        val expiresAt = nowMs + durationMs

        val prefs = FirewallPreferences(context.applicationContext)
        prefs.setGlobalWifiTimer(expiresAtMillis = expiresAt, durationMillis = durationMs)
        scheduleAlarm(context.applicationContext, expiresAt)
        return expiresAt
    }

    suspend fun cancelWifiTimer(context: Context) {
        val appContext = context.applicationContext
        FirewallPreferences(appContext).clearGlobalWifiTimer()
        cancelAlarm(appContext)
    }

    /**
     * Enables or releases the global Wi-Fi lock.
     *
     * [origin] records who asked, and [profileSsid] is set only by [applyWifiProfileForNetwork].
     * Ownership is deliberately explicit: a profile lock is released only on an SSID change, the
     * network-aware rule releases only its own lock, and any other restore is the user's decision
     * for the current network, so it keeps saved profiles and the rule dormant there.
     */
    suspend fun setGlobalWifiLocked(
        context: Context,
        locked: Boolean,
        triggerReasonTitle: String? = null,
        triggerReasonBody: String? = null,
        origin: WifiLockOrigin = WifiLockOrigin.USER,
        profileSsid: String? = null
    ) {
        val appContext = context.applicationContext
        val prefs = FirewallPreferences(appContext)
        val before = prefs.preferencesFlow.first()
        ServiceEventLog.record(
            LiveServiceId.AUTOMATION,
            ServiceEventKind.INFO,
            "Wi-Fi traffic lock ${if (locked) "applied" else "released"} (${origin.name.lowercase()})"
        )
        prefs.setGlobalWifiBlocked(locked)
        prefs.setWifiProfileLockSsid(
            if (locked && origin == WifiLockOrigin.PROFILE) profileSsid.orEmpty() else ""
        )
        val ownedByAutomation = locked && origin == WifiLockOrigin.AUTOMATION
        if (before.wifiAutomationLockActive != ownedByAutomation) {
            // Any lock taken (or released) by the user, a timer or a profile transfers ownership.
            prefs.setWifiAutomationLockActive(ownedByAutomation)
        }
        when {
            locked -> prefs.setWifiProfileSuppressedSsid("")
            origin == WifiLockOrigin.USER ->
                prefs.setWifiProfileSuppressedSsid(currentSsid(appContext).orEmpty())
        }
        if (!locked) {
            idleTriggerMutex.withLock {
                idleLockTriggerPending.set(false)
                synchronized(idleLock) {
                    idleStateMachine.reset()
                    lastIdleCheckMs = 0L
                    lastSamplingOwner = null
                    samplingOwnerInitialized = false
                    _idleStatus.value = WifiIdleStatus()
                }
            }
            dismissNotification(appContext)
        } else if (triggerReasonTitle != null && triggerReasonBody != null) {
            if (before.autoBlockWifiOpenPanelNotify) {
                postWifiLockedNotification(appContext, triggerReasonTitle, triggerReasonBody)
            }
        }

        val currentPrefs = prefs.preferencesFlow.first()
        if (currentPrefs.isFirewallEnabled || VpnService.prepare(appContext) == null) {
            // The service owns the persisted firewall-enabled state; startOrReload writes true only
            // after it has actually started, so a failed start cannot leave a stale enabled claim.
            if (locked || currentPrefs.isFirewallEnabled) {
                NetGateVpnService.startOrReload(appContext)
            }
        }
    }

    /**
     * Applies (or restores) the saved Wi-Fi profile that matches the network we just moved to.
     *
     * Safe by construction: a manual lock or a pending timer is never taken over, and a release only
     * happens when this policy itself applied the current lock, so leaving a profiled SSID cannot
     * silently undo something the user asked for.
     */
    suspend fun applyWifiProfileForNetwork(
        context: Context,
        networkType: ActiveNetworkType,
        connectedSsid: String? = null
    ) = profileLockMutex.withLock {
        val appContext = context.applicationContext
        val prefs = FirewallPreferences(appContext)
        val state = prefs.preferencesFlow.first()
        val ssid = connectedSsidFor(appContext, networkType, connectedSsid)
        val hasActiveTimer = state.globalWifiTimerExpiresAtMillis > System.currentTimeMillis()
        val suppressed = WifiProfilePolicy.normalizeSsid(state.wifiProfileSuppressedSsid)
        if (suppressed != null &&
            ssid != null &&
            !WifiProfilePolicy.isUnknownSsid(ssid) &&
            !suppressed.equals(ssid, ignoreCase = true)
        ) {
            // Leaving the network the user restored on re-arms its profile for the next join.
            prefs.setWifiProfileSuppressedSsid("")
        }

        when (
            WifiProfilePolicy.decide(
                profiles = state.wifiProfiles,
                connectedSsid = ssid,
                isGlobalWifiLocked = state.globalWifiBlocked,
                hasActiveTimer = hasActiveTimer,
                appliedProfileSsid = state.wifiProfileLockSsid,
                suppressedProfileSsid = suppressed
            )
        ) {
            WifiProfileLockAction.APPLY -> {
                val profile = WifiProfilePolicy.resolve(state.wifiProfiles, ssid)
                if (profile?.blockWifi == true) {
                    setGlobalWifiLocked(
                        context = appContext,
                        locked = true,
                        triggerReasonTitle = "Wi-Fi Profile Lock",
                        triggerReasonBody = "\"${profile.ssid}\" is set to block Wi-Fi in NetGate. Tap to restore access.",
                        origin = WifiLockOrigin.PROFILE,
                        profileSsid = profile.ssid
                    )
                }
            }

            WifiProfileLockAction.RELEASE -> setGlobalWifiLocked(
                context = appContext,
                locked = false,
                origin = WifiLockOrigin.PROFILE
            )

            WifiProfileLockAction.NONE -> Unit
        }
    }

    /**
     * Network-aware automation: block Wi-Fi app traffic while the device stays on Wi-Fi.
     *
     * Safe by construction, like the profile handling above: a manual lock, a profile lock and an
     * active timer all take precedence, only the rule's own lock is ever released, and a manual
     * restore on the current network keeps it dormant until the device leaves.
     */
    suspend fun applyNetworkAutomationForNetwork(
        context: Context,
        networkType: ActiveNetworkType,
        connectedSsid: String? = null
    ) = profileLockMutex.withLock {
        val appContext = context.applicationContext
        val prefs = FirewallPreferences(appContext)
        val state = prefs.preferencesFlow.first()
        val ssid = connectedSsidFor(appContext, networkType, connectedSsid)

        when (
            NetworkAutomationPolicy.decide(
                enabled = state.autoBlockWifiOnWifiEnabled,
                networkType = networkType,
                isGlobalWifiLocked = state.globalWifiBlocked,
                lockAppliedByAutomation = state.wifiAutomationLockActive,
                hasActiveTimer = state.globalWifiTimerExpiresAtMillis > System.currentTimeMillis(),
                profileOwnsLock = WifiProfilePolicy.normalizeSsid(state.wifiProfileLockSsid) != null,
                suppressedSsid = state.wifiProfileSuppressedSsid,
                connectedSsid = ssid
            )
        ) {
            NetworkAutomationAction.LOCK_WIFI -> setGlobalWifiLocked(
                context = appContext,
                locked = true,
                triggerReasonTitle = "Wi-Fi Automation Active",
                triggerReasonBody = "App Wi-Fi traffic is paused while you stay on this network. Tap to restore access.",
                origin = WifiLockOrigin.AUTOMATION
            )

            NetworkAutomationAction.UNLOCK_WIFI -> setGlobalWifiLocked(
                context = appContext,
                locked = false,
                origin = WifiLockOrigin.AUTOMATION
            )

            NetworkAutomationAction.NONE -> Unit
        }
    }

    /** SSID that matters for the current network: only a live Wi-Fi connection has one. */
    private fun connectedSsidFor(
        context: Context,
        networkType: ActiveNetworkType,
        connectedSsid: String?
    ): String? = if (networkType != ActiveNetworkType.WIFI) {
        null
    } else {
        connectedSsid?.trim()?.takeIf { it.isNotEmpty() } ?: currentSsid(context)
    }

    /** Connectivity-based network type for callers that are not the VPN service's own callback. */
    fun currentNetworkType(context: Context): ActiveNetworkType {
        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return ActiveNetworkType.NONE
        val caps = runCatching {
            cm.getNetworkCapabilities(cm.activeNetwork ?: return ActiveNetworkType.NONE)
        }.getOrNull() ?: return ActiveNetworkType.NONE
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return ActiveNetworkType.NONE
        }
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ActiveNetworkType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ActiveNetworkType.MOBILE_DATA
            else -> ActiveNetworkType.OTHER
        }
    }

    @Suppress("DEPRECATION")
    private fun currentSsid(context: Context): String? {
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        val raw = runCatching { wifiManager.connectionInfo?.ssid }.getOrNull() ?: return null
        val clean = raw.trim().removePrefix("\"").removeSuffix("\"")
        if (clean.isEmpty() || clean.equals("<unknown ssid>", ignoreCase = true)) return null
        return clean
    }

    suspend fun processDueWifiTimer(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val appContext = context.applicationContext
        val prefsRepo = FirewallPreferences(appContext)
        val prefs = prefsRepo.preferencesFlow.first()
        val expiresAt = prefs.globalWifiTimerExpiresAtMillis
        if (expiresAt <= 0L) return false

        if (nowMillis < expiresAt) {
            scheduleAlarm(appContext, expiresAt)
            return false
        }

        prefsRepo.clearGlobalWifiTimer()
        cancelAlarm(appContext)
        setGlobalWifiLocked(
            context = appContext,
            locked = true,
            triggerReasonTitle = "Wi-Fi Timer Expired",
            triggerReasonBody = "NetGate blocked all Wi-Fi app traffic. Tap to turn off the system Wi-Fi switch or restore access."
        )
        return true
    }

    suspend fun evaluateIdleSample(
        context: Context,
        activeNetworkType: ActiveNetworkType,
        totalBytesPerSec: Long,
        prefs: FirewallPreferencesState,
        nowMillis: Long = System.currentTimeMillis(),
        samplingOwner: String? = null
    ) {
        val appContext = context.applicationContext
        val result = synchronized(idleLock) {
            val ownerChanged = samplingOwnerInitialized && lastSamplingOwner != samplingOwner
            if (ownerChanged) {
                lastIdleCheckMs = 0L
            }
            if (!samplingOwnerInitialized) {
                samplingOwnerInitialized = true
            }
            lastSamplingOwner = samplingOwner
            val delta = if (!ownerChanged && lastIdleCheckMs > 0L) {
                (nowMillis - lastIdleCheckMs).coerceIn(0L, 10_000L)
            } else {
                0L
            }
            lastIdleCheckMs = nowMillis
            idleStateMachine.onTick(
                isWifiActive = activeNetworkType == ActiveNetworkType.WIFI,
                isAlreadyLocked = prefs.globalWifiBlocked,
                autoLockEnabled = prefs.autoBlockWifiOnIdleEnabled,
                thresholdMinutes = prefs.autoBlockWifiIdleMinutes,
                totalBytesPerSec = totalBytesPerSec,
                deltaMillis = delta
            )
        }

        _idleStatus.value = WifiIdleStatus(
            isTracking = result.isTracking,
            idleElapsedMillis = result.idleElapsedMillis,
            thresholdMillis = result.thresholdMillis
        )

        if (result.shouldTriggerLock && idleLockTriggerPending.compareAndSet(false, true)) {
            idleTriggerMutex.withLock {
                try {
                    setGlobalWifiLocked(
                        context = appContext,
                        locked = true,
                        triggerReasonTitle = "Wi-Fi Idle Lock Triggered",
                        triggerReasonBody = "No Wi-Fi activity for ${prefs.autoBlockWifiIdleMinutes} min — Wi-Fi traffic paused by NetGate."
                    )
                } finally {
                    idleLockTriggerPending.set(false)
                }
            }
        }
    }

    suspend fun resetIdleProgress() {
        idleTriggerMutex.withLock {
            idleLockTriggerPending.set(false)
            synchronized(idleLock) {
                idleStateMachine.reset()
                lastIdleCheckMs = 0L
                lastSamplingOwner = null
                samplingOwnerInitialized = false
            }
        }
        _idleStatus.value = WifiIdleStatus()
    }

    private fun scheduleAlarm(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            TIMER_ALARM_REQUEST_CODE,
            Intent(context, AppTimerReceiver::class.java).apply { action = ACTION_GLOBAL_WIFI_TIMER },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 250L),
                pi
            )
        }
    }

    private fun cancelAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            TIMER_ALARM_REQUEST_CODE,
            Intent(context, AppTimerReceiver::class.java).apply { action = ACTION_GLOBAL_WIFI_TIMER },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching { alarmManager.cancel(pi) }
    }

    fun buildWifiPanelIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun buildHotspotSettingsIntent(): Intent {
        return Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun postWifiLockedNotification(context: Context, title: String, body: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.wifi_automation_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.wifi_automation_channel_description)
            }
            nm.createNotificationChannel(channel)
        }

        val openAppPi = PendingIntent.getActivity(
            context,
            210,
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_DESTINATION, AppDestination.HOTSPOT.name)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val wifiPanelPi = PendingIntent.getActivity(
            context,
            211,
            buildWifiPanelIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val unlockPi = PendingIntent.getBroadcast(
            context,
            212,
            Intent(context, AppTimerReceiver::class.java).apply { action = ACTION_UNLOCK_GLOBAL_WIFI },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openAppPi)
            .addAction(0, "Wi-Fi Panel", wifiPanelPi)
            .addAction(0, "Restore Wi-Fi", unlockPi)
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }

    fun dismissNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.cancel(NOTIFICATION_ID) }
    }
}
