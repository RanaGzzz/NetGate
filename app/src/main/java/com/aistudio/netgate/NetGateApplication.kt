package com.aistudio.netgate

import android.app.Application
import android.content.ComponentCallbacks2
import com.aistudio.netgate.selftest.SelfTestChecks
import com.aistudio.netgate.service.AppLogCollector
import com.aistudio.netgate.service.backup.SettingsRecoveryCoordinator
import com.aistudio.netgate.service.CrashLogRecorder
import com.aistudio.netgate.service.GeoIpResolver
import com.aistudio.netgate.service.ServiceEventLog
import com.aistudio.netgate.service.dns.DnsResponseCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Process entry point. Registers the crash recorder and live app log collector as early as
 * possible so failures in firewall/VPN services are captured even before the UI is created.
 */
class NetGateApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashHandlingOnce()
        AppLogCollector.init(this)
        // Restores the small persisted tail of lifecycle events and their counters.
        ServiceEventLog.install(this)
        com.aistudio.netgate.service.NotificationCenter.install(this)
        ServiceEventLog.setEventListener { event ->
            com.aistudio.netgate.service.NotificationCenter.recordServiceEvent(event)
        }
        // If a self-test was killed mid-run, restore the firewall to its original state.
        // Run off the main thread to avoid blocking Application.onCreate / first frame.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { SettingsRecoveryCoordinator.getInstance(this@NetGateApplication).recoverIfNeeded() }
            try {
                SelfTestChecks.restorePendingFirewallIfNeeded(this@NetGateApplication)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Preserve startup: a failed restoration must not crash Application.onCreate.
            }
            // Deterministic one-time migration of legacy MORPH blur preferences (pre-Phase 2.1).
            runCatching { com.aistudio.netgate.data.local.FirewallPreferences(this@NetGateApplication).migrateLegacyBlurStyleIfNeeded() }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            DnsResponseCache.clear()
            GeoIpResolver.clearCache()
            AppLogCollector.trimToLast(TRIM_LOG_ENTRIES)
        }
    }

    /**
     * Installs the local-only crash handlers exactly once per process.
     *
     * Local diagnostics: uncaught exceptions land in filesDir/logs/netgate.log and are then handed
     * to the platform handler, so crash behaviour and reporting are unchanged. Installing again on
     * every `onCreate` would wrap the previous chain, recording one crash once per layer; a JVM that
     * recreates the application (which is what a Robolectric suite does) grew that chain per class.
     */
    private fun installCrashHandlingOnce() {
        synchronized(installLock) {
            if (crashHandlingInstalled) return
            crashHandlingInstalled = true
            AppLog.install(this)
            CrashLogRecorder.install(this)
        }
    }

    private companion object {
        private const val TRIM_LOG_ENTRIES = 100
        private val installLock = Any()

        @Volatile
        private var crashHandlingInstalled = false
    }
}
