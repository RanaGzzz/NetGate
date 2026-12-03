package com.aistudio.netgate.service

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.os.Build
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.network.NetworkSnapshotProvider
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.ThroughputSample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToLong

/**
 * Pure, deterministic rate & daily usage calculator for incoming (Rx) and outgoing (Tx) bytes.
 * Handles baseline initialization, interface changes, counter resets/reboots, and UNSUPPORTED values.
 */
class TrafficRateCalculator(
    private val maxHistorySamples: Int = 45
) {
    private var lastTimestampMs: Long? = null
    private var lastRxBytes: Long? = null
    private var lastTxBytes: Long? = null
    private var lastInterfaceName: String? = null

    private var sessionRxBytes: Long = 0L
    private var sessionTxBytes: Long = 0L
    private var peakDownloadBytesPerSec: Long = 0L
    private var peakUploadBytesPerSec: Long = 0L

    private var currentDayKey: Long = -1L
    private var todayWifiRxBytes: Long = 0L
    private var todayWifiTxBytes: Long = 0L
    private var todayMobileRxBytes: Long = 0L
    private var todayMobileTxBytes: Long = 0L

    private var currentMonthKey: Long = -1L
    private var monthWifiRxBytes: Long = 0L
    private var monthWifiTxBytes: Long = 0L
    private var monthMobileRxBytes: Long = 0L
    private var monthMobileTxBytes: Long = 0L

    private val history = ArrayDeque<ThroughputSample>()

    fun seedDailyTotals(
        dayKey: Long,
        wifiRx: Long,
        wifiTx: Long,
        mobileRx: Long,
        mobileTx: Long
    ) {
        currentDayKey = dayKey
        todayWifiRxBytes = wifiRx.coerceAtLeast(0L)
        todayWifiTxBytes = wifiTx.coerceAtLeast(0L)
        todayMobileRxBytes = mobileRx.coerceAtLeast(0L)
        todayMobileTxBytes = mobileTx.coerceAtLeast(0L)
    }

    fun seedMonthTotals(
        monthKey: Long,
        wifiRx: Long,
        wifiTx: Long,
        mobileRx: Long,
        mobileTx: Long
    ) {
        currentMonthKey = monthKey
        monthWifiRxBytes = wifiRx.coerceAtLeast(0L)
        monthWifiTxBytes = wifiTx.coerceAtLeast(0L)
        monthMobileRxBytes = mobileRx.coerceAtLeast(0L)
        monthMobileTxBytes = mobileTx.coerceAtLeast(0L)
    }

    fun resetSession() {
        sessionRxBytes = 0L
        sessionTxBytes = 0L
        peakDownloadBytesPerSec = 0L
        peakUploadBytesPerSec = 0L
        history.clear()
    }

    fun update(
        rxBytes: Long,
        txBytes: Long,
        networkType: ActiveNetworkType,
        interfaceName: String?,
        timestampMs: Long,
        dayKey: Long,
        isServiceRunning: Boolean,
        monthKey: Long = -1L
    ): LiveNetworkTelemetry {
        if (currentDayKey != dayKey) {
            currentDayKey = dayKey
            todayWifiRxBytes = 0L
            todayWifiTxBytes = 0L
            todayMobileRxBytes = 0L
            todayMobileTxBytes = 0L
        }
        if (monthKey >= 0L && currentMonthKey != monthKey) {
            currentMonthKey = monthKey
            monthWifiRxBytes = 0L
            monthWifiTxBytes = 0L
            monthMobileRxBytes = 0L
            monthMobileTxBytes = 0L
        }

        val supported = rxBytes != TrafficStats.UNSUPPORTED.toLong() &&
            txBytes != TrafficStats.UNSUPPORTED.toLong() &&
            rxBytes >= 0L &&
            txBytes >= 0L

        if (!supported) {
            val sample = ThroughputSample(
                timestampMs = timestampMs,
                rxBytesPerSec = 0L,
                txBytesPerSec = 0L
            )
            appendSample(sample)
            return buildTelemetry(
                downloadRate = 0L,
                uploadRate = 0L,
                networkType = networkType,
                interfaceName = interfaceName,
                isServiceRunning = isServiceRunning,
                isTrafficStatsSupported = false
            )
        }

        val prevTime = lastTimestampMs
        val prevRx = lastRxBytes
        val prevTx = lastTxBytes
        val sameInterface = lastInterfaceName == null ||
            interfaceName == null ||
            lastInterfaceName == interfaceName

        var downloadRate = 0L
        var uploadRate = 0L

        if (prevTime != null && prevRx != null && prevTx != null && sameInterface) {
            val elapsedMs = (timestampMs - prevTime).coerceAtLeast(1L)
            val deltaRx = if (rxBytes >= prevRx) rxBytes - prevRx else 0L
            val deltaTx = if (txBytes >= prevTx) txBytes - prevTx else 0L

            if (elapsedMs in 100L..15_000L) {
                downloadRate = ((deltaRx * 1000.0) / elapsedMs.toDouble()).roundToLong().coerceAtLeast(0L)
                uploadRate = ((deltaTx * 1000.0) / elapsedMs.toDouble()).roundToLong().coerceAtLeast(0L)
            }

            sessionRxBytes += deltaRx
            sessionTxBytes += deltaTx

            when (networkType) {
                ActiveNetworkType.WIFI -> {
                    todayWifiRxBytes += deltaRx
                    todayWifiTxBytes += deltaTx
                    monthWifiRxBytes += deltaRx
                    monthWifiTxBytes += deltaTx
                }
                ActiveNetworkType.MOBILE_DATA -> {
                    todayMobileRxBytes += deltaRx
                    todayMobileTxBytes += deltaTx
                    monthMobileRxBytes += deltaRx
                    monthMobileTxBytes += deltaTx
                }
                ActiveNetworkType.OTHER -> {
                    todayWifiRxBytes += deltaRx
                    todayWifiTxBytes += deltaTx
                    monthWifiRxBytes += deltaRx
                    monthWifiTxBytes += deltaTx
                }
                ActiveNetworkType.NONE -> Unit
            }

            if (downloadRate > peakDownloadBytesPerSec) {
                peakDownloadBytesPerSec = downloadRate
            }
            if (uploadRate > peakUploadBytesPerSec) {
                peakUploadBytesPerSec = uploadRate
            }
        }

        lastTimestampMs = timestampMs
        lastRxBytes = rxBytes
        lastTxBytes = txBytes
        lastInterfaceName = interfaceName

        appendSample(
            ThroughputSample(
                timestampMs = timestampMs,
                rxBytesPerSec = downloadRate,
                txBytesPerSec = uploadRate
            )
        )

        return buildTelemetry(
            downloadRate = downloadRate,
            uploadRate = uploadRate,
            networkType = networkType,
            interfaceName = interfaceName,
            isServiceRunning = isServiceRunning,
            isTrafficStatsSupported = true
        )
    }

    private fun appendSample(sample: ThroughputSample) {
        if (history.size >= maxHistorySamples) {
            history.removeFirst()
        }
        history.addLast(sample)
    }

    private fun buildTelemetry(
        downloadRate: Long,
        uploadRate: Long,
        networkType: ActiveNetworkType,
        interfaceName: String?,
        isServiceRunning: Boolean,
        isTrafficStatsSupported: Boolean
    ): LiveNetworkTelemetry {
        return LiveNetworkTelemetry(
            downloadBytesPerSec = downloadRate,
            uploadBytesPerSec = uploadRate,
            peakDownloadBytesPerSec = peakDownloadBytesPerSec,
            peakUploadBytesPerSec = peakUploadBytesPerSec,
            sessionRxBytes = sessionRxBytes,
            sessionTxBytes = sessionTxBytes,
            todayWifiRxBytes = todayWifiRxBytes,
            todayWifiTxBytes = todayWifiTxBytes,
            todayMobileRxBytes = todayMobileRxBytes,
            todayMobileTxBytes = todayMobileTxBytes,
            monthWifiRxBytes = monthWifiRxBytes,
            monthWifiTxBytes = monthWifiTxBytes,
            monthMobileRxBytes = monthMobileRxBytes,
            monthMobileTxBytes = monthMobileTxBytes,
            activeNetworkType = networkType,
            activeInterfaceName = interfaceName,
            historySamples = history.toList(),
            isMonitorServiceRunning = isServiceRunning,
            isTrafficStatsSupported = isTrafficStatsSupported
        )
    }
}

/**
 * The five values [SystemNetworkMonitor] persists for the daily totals.
 *
 * Comparing these is what lets an idle device skip the write entirely.
 */
internal data class DailyTrafficSnapshot(
    val dayKey: Long,
    val wifiRx: Long,
    val wifiTx: Long,
    val mobileRx: Long,
    val mobileTx: Long
) {
    companion object {
        fun from(dayKey: Long, telemetry: LiveNetworkTelemetry) = DailyTrafficSnapshot(
            dayKey = dayKey,
            wifiRx = telemetry.todayWifiRxBytes,
            wifiTx = telemetry.todayWifiTxBytes,
            mobileRx = telemetry.todayMobileRxBytes,
            mobileTx = telemetry.todayMobileTxBytes
        )
    }
}

/**
 * Whether the daily totals need a write. A new day always does (the totals reset), and so does any
 * movement in a counter; nothing else does.
 */
internal fun shouldPersistDailyTotals(
    lastPersisted: DailyTrafficSnapshot?,
    next: DailyTrafficSnapshot
): Boolean = lastPersisted != next

object SystemNetworkMonitor {

    private const val PREFS_NAME = "netgate_live_usage_prefs"
    private const val KEY_DAY = "day_key"
    private const val KEY_WIFI_RX = "today_wifi_rx"
    private const val KEY_WIFI_TX = "today_wifi_tx"
    private const val KEY_MOBILE_RX = "today_mobile_rx"
    private const val KEY_MOBILE_TX = "today_mobile_tx"
    private const val KEY_MONTH = "month_key"
    private const val KEY_MONTH_WIFI_RX = "month_wifi_rx"
    private const val KEY_MONTH_WIFI_TX = "month_wifi_tx"
    private const val KEY_MONTH_MOBILE_RX = "month_mobile_rx"
    private const val KEY_MONTH_MOBILE_TX = "month_mobile_tx"

    /** Matches the previous unconditional persistence cadence, now as a floor rather than a trigger. */
    private const val PERSIST_MIN_INTERVAL_MS = 2_000L

    private val lock = Any()
    private val calculator = TrafficRateCalculator(maxHistorySamples = 45)

    /**
     * One process-wide connectivity callback that drops the shared network capture on every change.
     * Registered lazily on the first sample so the cache never has to be short enough to cover a
     * transport switch by timing alone.
     */
    private val snapshotInvalidationRegistered = AtomicBoolean(false)
    private var isSeededFromPrefs = false
    private var lastPersistedAtMs = 0L
    private var lastPersistedTotals: DailyTrafficSnapshot? = null

    private val _telemetryFlow = MutableStateFlow(LiveNetworkTelemetry())
    val telemetryFlow: StateFlow<LiveNetworkTelemetry> = _telemetryFlow.asStateFlow()

    private val _serviceActiveFlow = MutableStateFlow(false)

    /**
     * Whether the speed monitor is sampling. Collectors use this to stop their own duplicate
     * sampling loop instead of polling [isServiceActive] every second.
     */
    val serviceActiveFlow: StateFlow<Boolean> = _serviceActiveFlow.asStateFlow()

    @Volatile
    var isServiceActive: Boolean = false
        private set

    fun markServiceRunning(running: Boolean) {
        isServiceActive = running
        _serviceActiveFlow.value = running
        _telemetryFlow.value = _telemetryFlow.value.copy(isMonitorServiceRunning = running)
    }

    fun resetSession(context: Context) {
        synchronized(lock) {
            calculator.resetSession()
        }
        sampleNow(context)
    }

    fun sampleNow(context: Context): LiveNetworkTelemetry {
        val nowMs = System.currentTimeMillis()
        val dayKey = currentLocalDayKey(nowMs)
        val monthKey = currentLocalMonthKey(nowMs)
        val appContext = context.applicationContext
        val snapshot = readSystemNetworkCounters(appContext)

        val telemetry = synchronized(lock) {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!isSeededFromPrefs) {
                seedFromPrefsLocked(prefs, dayKey)
                isSeededFromPrefs = true
            }

            val updated = calculator.update(
                rxBytes = snapshot.rxBytes,
                txBytes = snapshot.txBytes,
                networkType = snapshot.networkType,
                interfaceName = snapshot.interfaceName,
                timestampMs = nowMs,
                dayKey = dayKey,
                isServiceRunning = isServiceActive,
                monthKey = monthKey
            )

            // Persist at most every 2 s, and then only when a total actually moved: an idle device
            // used to rewrite five SharedPreferences keys every 2 s for no change at all.
            if (nowMs - lastPersistedAtMs >= PERSIST_MIN_INTERVAL_MS) {
                val nextTotals = DailyTrafficSnapshot.from(dayKey, updated)
                if (shouldPersistDailyTotals(lastPersistedTotals, nextTotals)) {
                    persistDailyTotalsLocked(prefs, dayKey, monthKey, updated)
                    lastPersistedTotals = nextTotals
                    lastPersistedAtMs = nowMs
                }
            }

            updated
        }

        _telemetryFlow.value = telemetry
        return telemetry
    }

    fun flushToDisk(context: Context) {
        val nowMs = System.currentTimeMillis()
        val dayKey = currentLocalDayKey(nowMs)
        val appContext = context.applicationContext
        synchronized(lock) {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val telemetry = _telemetryFlow.value
            persistDailyTotalsLocked(prefs, dayKey, currentLocalMonthKey(nowMs), telemetry)
            lastPersistedTotals = DailyTrafficSnapshot.from(dayKey, telemetry)
            lastPersistedAtMs = nowMs
        }
    }

    private fun seedFromPrefsLocked(prefs: SharedPreferences, todayKey: Long) {
        val savedDay = prefs.getLong(KEY_DAY, -1L)
        if (savedDay == todayKey) {
            calculator.seedDailyTotals(
                dayKey = todayKey,
                wifiRx = prefs.getLong(KEY_WIFI_RX, 0L),
                wifiTx = prefs.getLong(KEY_WIFI_TX, 0L),
                mobileRx = prefs.getLong(KEY_MOBILE_RX, 0L),
                mobileTx = prefs.getLong(KEY_MOBILE_TX, 0L)
            )
        } else {
            calculator.seedDailyTotals(todayKey, 0L, 0L, 0L, 0L)
        }

        val monthKey = currentLocalMonthKey(System.currentTimeMillis())
        if (prefs.getLong(KEY_MONTH, -1L) == monthKey) {
            calculator.seedMonthTotals(
                monthKey = monthKey,
                wifiRx = prefs.getLong(KEY_MONTH_WIFI_RX, 0L),
                wifiTx = prefs.getLong(KEY_MONTH_WIFI_TX, 0L),
                mobileRx = prefs.getLong(KEY_MONTH_MOBILE_RX, 0L),
                mobileTx = prefs.getLong(KEY_MONTH_MOBILE_TX, 0L)
            )
        } else {
            calculator.seedMonthTotals(monthKey, 0L, 0L, 0L, 0L)
        }
    }

    private fun persistDailyTotalsLocked(
        prefs: SharedPreferences,
        dayKey: Long,
        monthKey: Long,
        telemetry: LiveNetworkTelemetry
    ) {
        prefs.edit()
            .putLong(KEY_DAY, dayKey)
            .putLong(KEY_WIFI_RX, telemetry.todayWifiRxBytes)
            .putLong(KEY_WIFI_TX, telemetry.todayWifiTxBytes)
            .putLong(KEY_MOBILE_RX, telemetry.todayMobileRxBytes)
            .putLong(KEY_MOBILE_TX, telemetry.todayMobileTxBytes)
            .putLong(KEY_MONTH, monthKey)
            .putLong(KEY_MONTH_WIFI_RX, telemetry.monthWifiRxBytes)
            .putLong(KEY_MONTH_WIFI_TX, telemetry.monthWifiTxBytes)
            .putLong(KEY_MONTH_MOBILE_RX, telemetry.monthMobileRxBytes)
            .putLong(KEY_MONTH_MOBILE_TX, telemetry.monthMobileTxBytes)
            .apply()
    }

    fun currentLocalMonthKey(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return cal.get(Calendar.YEAR).toLong() * 100L + (cal.get(Calendar.MONTH) + 1).toLong()
    }

    private data class CounterSnapshot(
        val rxBytes: Long,
        val txBytes: Long,
        val networkType: ActiveNetworkType,
        val interfaceName: String?
    )

    private fun ensureSnapshotInvalidation(context: Context) {
        if (!snapshotInvalidationRegistered.compareAndSet(false, true)) return
        runCatching {
            val cm = context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        NetworkSnapshotProvider.shared.invalidate()
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities
                    ) {
                        NetworkSnapshotProvider.shared.invalidate()
                    }

                    override fun onLost(network: Network) {
                        NetworkSnapshotProvider.shared.invalidate()
                    }
                }
            )
        }
    }

    private fun readSystemNetworkCounters(context: Context): CounterSnapshot {
        // The 1 s cadence is unchanged; the shared capture is reused across ticks and dropped on every
        // connectivity change (see below). TrafficStats remains the only counter source here
        // (NetworkStatsManager stays hotspot-only).
        ensureSnapshotInvalidation(context)
        val snapshot = NetworkSnapshotProvider.shared.snapshot(context)
        val physicalNetwork = snapshot.activePhysicalNetwork()
        val networkType = snapshot.activeNetworkType()

        val iface = physicalNetwork?.interfaceName?.takeIf { it.isNotBlank() && !it.startsWith("tun") }
        // Per-interface counters (getRxBytes(String)/getTxBytes(String)) only exist from API 31;
        // calling them on older devices would throw and crash the monitor.
        val perInterfaceCountersAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val ifaceRx = if (iface != null && perInterfaceCountersAvailable) {
            runCatching { TrafficStats.getRxBytes(iface) }.getOrDefault(TrafficStats.UNSUPPORTED.toLong())
        } else {
            TrafficStats.UNSUPPORTED.toLong()
        }
        val ifaceTx = if (iface != null && perInterfaceCountersAvailable) {
            runCatching { TrafficStats.getTxBytes(iface) }.getOrDefault(TrafficStats.UNSUPPORTED.toLong())
        } else {
            TrafficStats.UNSUPPORTED.toLong()
        }

        val unsupported = TrafficStats.UNSUPPORTED.toLong()
        val rxBytes: Long
        val txBytes: Long
        val resolvedIface: String?
        if (ifaceRx != unsupported && ifaceTx != unsupported && ifaceRx >= 0L && ifaceTx >= 0L) {
            rxBytes = ifaceRx
            txBytes = ifaceTx
            resolvedIface = iface
        } else {
            rxBytes = runCatching { TrafficStats.getTotalRxBytes() }.getOrDefault(unsupported)
            txBytes = runCatching { TrafficStats.getTotalTxBytes() }.getOrDefault(unsupported)
            resolvedIface = iface ?: "all"
        }

        return CounterSnapshot(
            rxBytes = rxBytes,
            txBytes = txBytes,
            networkType = networkType,
            interfaceName = resolvedIface
        )
    }

    fun currentLocalDayKey(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val year = cal.get(Calendar.YEAR).toLong()
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR).toLong()
        return year * 1000L + dayOfYear
    }
}
