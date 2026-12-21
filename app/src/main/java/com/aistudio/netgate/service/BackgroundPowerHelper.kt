package com.aistudio.netgate.service

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.ConcurrentHashMap

/**
 * Helpers for keeping NetGate's foreground services (speed monitor, firewall VPN, hotspot proxy)
 * exempt from background battery restrictions and synchronizing Android's Overview/Recents flag.
 */
object BackgroundPowerHelper {

    private const val DEFAULT_WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L

    /**
     * Upper bound for a bounded operation lock, so a stuck operation cannot pin the CPU awake.
     *
     * Long enough for a tunnel to build or tear down (address/route/DNS/proxy setup) even on a loaded
     * device, short enough that a leaked lock expires on its own.
     */
    const val OPERATION_WAKE_LOCK_TIMEOUT_MS = 20_000L

    private data class HeldLock(val lock: PowerManager.WakeLock, val acquiredAtMs: Long, val timeoutMs: Long)

    /** One of NetGate's own wake locks, for Live Monitor visibility. */
    data class WakeLockInfo(val tag: String, val heldSinceMs: Long, val timeoutMs: Long)

    private val wakeLocks = ConcurrentHashMap<String, HeldLock>()

    /**
     * Acquires a partial wake lock for [tag] that expires after [timeoutMs].
     *
     * NetGate used to hold one of these for the whole lifetime of each foreground service, which kept
     * the SoC from idling for as long as the firewall, the speed readout or the hotspot proxy was on.
     * Packet-driven work (the TUN read loop, DNS resolution, proxied connections) is woken by the
     * network stack itself and needs no lock, so this is now only used for short, non-packet-driven
     * windows — prefer [withServiceWakeLock], which always releases.
     */
    fun acquireServiceWakeLock(
        context: Context,
        tag: String,
        timeoutMs: Long = DEFAULT_WAKE_LOCK_TIMEOUT_MS
    ) {
        val powerManager = context.applicationContext
            .getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        runCatching {
            val existing = wakeLocks[tag]
            if (existing != null && existing.lock.isHeld) return
            val lock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "NetGate:$tag"
            ).apply {
                setReferenceCounted(false)
                acquire(timeoutMs)
            }
            wakeLocks[tag] = HeldLock(lock = lock, acquiredAtMs = System.currentTimeMillis(), timeoutMs = timeoutMs)
        }
    }

    /**
     * Runs [block] under a bounded partial wake lock and releases it in `finally`.
     *
     * For work that must not be cut in half because the CPU went to sleep (building or tearing down
     * the tunnel), never for a service's whole lifetime and never as a substitute for packet-driven
     * wakeups. The lock also expires on its own after [timeoutMs] if [block] never returns.
     */
    inline fun <T> withServiceWakeLock(
        context: Context,
        tag: String,
        timeoutMs: Long = OPERATION_WAKE_LOCK_TIMEOUT_MS,
        block: () -> T
    ): T {
        acquireServiceWakeLock(context, tag, timeoutMs)
        return try {
            block()
        } finally {
            releaseServiceWakeLock(tag)
        }
    }

    fun releaseServiceWakeLock(tag: String) {
        runCatching {
            wakeLocks.remove(tag)?.let { held ->
                if (held.lock.isHeld) held.lock.release()
            }
        }
    }

    /**
     * Wake locks NetGate currently holds, newest first.
     *
     * Only locks this app created are observable; Android exposes no API to enumerate other apps'
     * or system wake locks, so the Live Monitor scopes this to NetGate.
     */
    fun heldWakeLocks(nowMs: Long = System.currentTimeMillis()): List<WakeLockInfo> =
        wakeLocks.entries
            .mapNotNull { (tag, held) ->
                if (!held.lock.isHeld) return@mapNotNull null
                if (nowMs - held.acquiredAtMs > held.timeoutMs) return@mapNotNull null
                WakeLockInfo(tag = tag, heldSinceMs = held.acquiredAtMs, timeoutMs = held.timeoutMs)
            }
            .sortedByDescending { it.heldSinceMs }

    fun isPowerSaveMode(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return runCatching { powerManager.isPowerSaveMode }.getOrDefault(false)
    }

    fun isDeviceIdleMode(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return runCatching { powerManager.isDeviceIdleMode }.getOrDefault(false)
    }

    fun areNotificationsEnabled(context: Context): Boolean =
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
            .getOrDefault(false)

    fun isBackgroundRestricted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false
        return runCatching { activityManager.isBackgroundRestricted }.getOrDefault(false)
    }

    fun areBatteryOptimizationsIgnored(context: Context): Boolean =
        isIgnoringBatteryOptimizations(context)

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return runCatching {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }

    fun buildDirectBatteryOptimizationIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun buildBatteryOptimizationListIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    enum class BatterySettingsOpenResult {
        OPENED_BATTERY_SETTINGS,
        OPENED_APP_DETAILS,
        FAILED
    }

    fun buildBatteryAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * Opens Android's battery-optimization settings list. If that screen is unavailable, falls back
     * to NetGate's App Info page. Never throws and never requests an exemption automatically.
     */
    fun openBatteryOptimizationSettings(context: Context): BatterySettingsOpenResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (tryStartActivity(context, buildBatteryOptimizationListIntent())) {
                return BatterySettingsOpenResult.OPENED_BATTERY_SETTINGS
            }
        }
        if (tryStartActivity(context, buildBatteryAppDetailsIntent(context))) {
            return BatterySettingsOpenResult.OPENED_APP_DETAILS
        }
        return BatterySettingsOpenResult.FAILED
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (e: android.content.ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        } catch (e: RuntimeException) {
            false
        }
    }

    fun requestIgnoreBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val directStarted = runCatching {
            context.startActivity(buildDirectBatteryOptimizationIntent(context))
            true
        }.getOrDefault(false)
        if (directStarted) return true

        val listStarted = runCatching {
            context.startActivity(buildBatteryOptimizationListIntent())
            true
        }.getOrDefault(false)
        if (listStarted) return true

        return runCatching {
            val detailsIntent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(detailsIntent)
            true
        }.getOrDefault(false)
    }

    fun applyExcludeFromRecents(context: Context, exclude: Boolean) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return
        runCatching {
            activityManager.appTasks.forEach { task ->
                runCatching { task.setExcludeFromRecents(exclude) }
            }
        }
    }
}
