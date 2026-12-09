package com.aistudio.netgate.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import com.aistudio.netgate.service.ServiceEventLog
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.service.power.AdaptiveLoadPolicy
import com.aistudio.netgate.service.power.DeviceStateSource
import com.aistudio.netgate.service.ServiceEventKind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.util.Locale
import java.io.File
import java.io.FileReader

data class BatteryMetrics(
    val levelPercent: Int? = null,
    val temperatureCelsius: Float? = null,
    val voltageMv: Int? = null,
    val chargingStatus: String = "Unavailable",
    val chargingSource: String? = null,
    val health: String? = null,
    val technology: String? = null,
    val currentMa: Int? = null,
    val currentAvgMa: Int? = null,
    val isCharging: Boolean? = null
)

data class ThermalZoneReading(
    val name: String,
    val category: String,
    val tempCelsius: Float
)

data class ThermalMetrics(
    val status: Int = -1,
    val statusLabel: String = "Unavailable",
    val headroom: Float? = null,
    val cpuTemperatureCelsius: Float? = null,
    val gpuTemperatureCelsius: Float? = null,
    val skinTemperatureCelsius: Float? = null,
    val cpuZoneName: String? = null,
    val gpuZoneName: String? = null,
    val skinZoneName: String? = null,
    val otherZones: List<ThermalZoneReading> = emptyList()
)

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val apiLevel: Int,
    val kernelVersion: String?,
    val appVersion: String,
    val appVersionCode: Long,
    val uptimeMs: Long,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val processMemoryBytes: Long,
    val javaHeapUsedBytes: Long,
    val nativeHeapUsedBytes: Long,
    val processCpuTimeMs: Long,
    val appUptimeMs: Long,
    val threadCount: Int = 0,
    val openFileDescriptorCount: Int = 0,
    val memoryInfoAvailable: Boolean = false
)

data class SystemHistorySample(
    val timestampMs: Long,
    val batteryPercent: Int?,
    val batteryTempC: Float?,
    val thermalStatus: Int,
    val processMemoryBytes: Long,
    val cpuTempC: Float? = null,
    val gpuTempC: Float? = null,
    val skinTempC: Float? = null,
    val thermalHeadroom: Float? = null,
    val cpuTimeMs: Long = 0L,
    val javaHeapBytes: Long = 0L,
    val nativeHeapBytes: Long = 0L
)

data class SystemPerformanceState(
    val deviceInfo: DeviceInfo? = null,
    val battery: BatteryMetrics = BatteryMetrics(),
    val thermal: ThermalMetrics = ThermalMetrics(),
    val monitoringEnabled: Boolean = true,
    val monitoringActive: Boolean = false,
    val history: List<SystemHistorySample> = emptyList()
)

class SystemPerformanceMonitor(
    private val context: Context,
    pollDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val thermalRootDir: File = File("/sys/class/thermal")
) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + pollDispatcher)
    private val _state = MutableStateFlow(SystemPerformanceState())
    val state: StateFlow<SystemPerformanceState> = _state.asStateFlow()

    private var batteryReceiverRegistered = false
    private var batteryReceiver: BroadcastReceiver? = null
    private var pollJob: Job? = null
    private var trendJob: Job? = null
    @Volatile private var historyGeneration = 0L
    @Volatile private var skipNextHistorySample = false
    private val trendStore = TrendStore(appContext)
    private val hourlyRollupStore = HourlyRollupStore(appContext)
    private val _trendSamples = MutableStateFlow(trendStore.read())
    val trendSamples: StateFlow<List<TrendSample>> = _trendSamples.asStateFlow()
    private val _hourlyRollups = MutableStateFlow(hourlyRollupStore.read())
    val hourlyRollups: StateFlow<List<HourlyRollup>> = _hourlyRollups.asStateFlow()
    private var lastRollupHour: Long = -1L
    private val appStartMs = SystemClock.elapsedRealtime()

    private val deviceStateSource = DeviceStateSource(appContext)
    @Volatile private var userLowPowerMode: Boolean = false

    /** Read-only view of the applied Low Power Mode, for tests. */
    internal val userLowPowerModeEnabled: Boolean get() = userLowPowerMode

    // Cached static device metadata (computed once).
    private var cachedManufacturer: String? = null
    private var cachedModel: String? = null
    private var cachedAndroidVersion: String? = null
    private var cachedApiLevel: Int = 0
    private var cachedKernelVersion: String? = null
    private var cachedAppVersion: String? = null
    private var cachedAppVersionCode: Long = 0L
    private var staticInfoCached: Boolean = false

    // Cached thermal zone file list + type metadata (discovered once).
    private var cachedThermalZones: List<Pair<java.io.File, String>>? = null

    // Throttle expensive thread/FD enumeration.
    private var lastThreadFdSampleMs: Long = 0L
    private var cachedThreadCount: Int = 0
    private var cachedFdCount: Int = 0

    fun start() {
        _state.update { it.copy(monitoringActive = true) }
        runCatching { deviceStateSource.start() }
        if (!batteryReceiverRegistered) {
            try {
                val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        if (intent != null) updateBattery(intent)
                    }
                }
                val sticky = appContext.registerReceiver(receiver, filter)
                if (sticky != null) updateBattery(sticky)
                batteryReceiver = receiver
                batteryReceiverRegistered = true
            } catch (_: Exception) {
                // ignore
            }
        }
        if (pollJob == null || pollJob?.isActive != true) {
            pollJob = scope.launch {
                while (isActive) {
                    if (_state.value.monitoringEnabled) {
                        refreshNonBattery()
                    }
                    val interval = AdaptiveLoadPolicy.sampleIntervalMs(
                        userLowPowerMode = userLowPowerMode,
                        state = deviceStateSource.state.value,
                        isScreenInteractive = deviceStateSource.state.value.isScreenInteractive
                    ).coerceAtLeast(250L)
                    delay(interval)
                }
            }
        }
        if (trendJob == null || trendJob?.isActive != true) {
            trendJob = scope.launch {
                while (isActive && _state.value.deviceInfo == null) {
                    delay(500L)
                }
                appendTrendSample()
                while (isActive) {
                    delay(60_000L)
                    appendTrendSample()
                }
            }
        }
    }

    /**
     * Collects one sample on the calling thread.
     *
     * The poll job runs on [Dispatchers.Default]; callers that need device info without waiting
     * for the next scheduled sample (the self-test runs on the same shared dispatcher) can ask for
     * it directly instead of racing a fixed delay.
     */
    fun refreshNow() {
        if (_state.value.monitoringEnabled) {
            runCatching { refreshNonBattery() }
        }
    }

    fun stop() {
        _state.update { it.copy(monitoringActive = false) }
        runCatching { deviceStateSource.stop() }
        pollJob?.cancel()
        pollJob = null
        trendJob?.cancel()
        trendJob = null
        try {
            batteryReceiver?.let { appContext.unregisterReceiver(it) }
        } catch (_: Exception) {
        }
        batteryReceiver = null
        batteryReceiverRegistered = false
    }

    fun setUserLowPowerMode(enabled: Boolean) {
        userLowPowerMode = enabled
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(monitoringEnabled = enabled)
        if (!enabled) {
            _state.value = _state.value.copy(history = _state.value.history)
        }
    }

    fun clearHistory() {
        historyGeneration++
        skipNextHistorySample = true
        _state.update { it.copy(history = emptyList()) }
        hourlyRollupStore.clear()
        _hourlyRollups.value = emptyList()
    }

    fun clearTrends() {
        trendStore.clear()
        hourlyRollupStore.clear()
        _trendSamples.value = emptyList()
        _hourlyRollups.value = emptyList()
    }

    private fun appendTrendSample() {
        if (!_state.value.monitoringEnabled) return
        val device = _state.value.deviceInfo ?: return
        val uid = Process.myUid()
        val rx = TrafficStats.getUidRxBytes(uid).takeIf { it >= 0L }
        val tx = TrafficStats.getUidTxBytes(uid).takeIf { it >= 0L }
        val now = System.currentTimeMillis()
        trendStore.append(
            TrendSample(
                timestampMs = now,
                processMemoryBytes = device.processMemoryBytes,
                processCpuTimeMs = device.processCpuTimeMs,
                trafficRxBytes = rx,
                trafficTxBytes = tx,
                restartCount = ServiceEventLog.counters.value.recoveries,
                batteryPercent = _state.value.battery.levelPercent,
                batteryTempC = _state.value.battery.temperatureCelsius
            )
        )
        _trendSamples.value = trendStore.read()

        val hour = now / 3_600_000L
        if (hour != lastRollupHour) {
            lastRollupHour = hour
            runCatching {
                ServiceEventLog.record(
                    LiveServiceId.NETWORK_MONITOR,
                    ServiceEventKind.INFO,
                    "Health sample: battery ${_state.value.battery.levelPercent ?: "—"}% • ${
                        _state.value.battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
                    }°C • ${device.processMemoryBytes / 1048576} MB",
                    timestampMs = now
                )
            }
            val cpuDelta = _trendSamples.value.takeLast(2).let { s ->
                if (s.size < 2) null else (s.last().processCpuTimeMs - s[s.size - 2].processCpuTimeMs).coerceAtLeast(0L).toFloat()
            }
            hourlyRollupStore.append(
                HourlyRollup(
                    hourStartMs = hour * 3_600_000L,
                    avgCpuMs = cpuDelta,
                    peakCpuMs = cpuDelta,
                    lastMemoryBytes = device.processMemoryBytes,
                    rxBytes = rx,
                    txBytes = tx,
                    restarts = ServiceEventLog.counters.value.recoveries,
                    avgBatteryPercent = _state.value.battery.levelPercent?.toFloat(),
                    avgTempC = _state.value.battery.temperatureCelsius
                )
            )
            _hourlyRollups.value = hourlyRollupStore.read()
        }
    }

    private fun updateBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = SystemPerformanceParsers.batteryLevelPercent(level, scale)

        val tempRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = SystemPerformanceParsers.batteryTemperatureCelsius(tempRaw)

        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1).let { if (it > 0) it else null }

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            else -> "Unavailable"
        }
        val isCharging = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> true
            BatteryManager.BATTERY_STATUS_DISCHARGING -> false
            BatteryManager.BATTERY_STATUS_FULL -> false
            else -> null
        }

        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> null
        }

        val healthRaw = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)
        val health = when (healthRaw) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> null
        }

        val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)

        val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val currentNow = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val v = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (v != null && v != Int.MIN_VALUE) v / 1000 else null // microamps -> mA
        } else null
        val currentAvg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val v = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            if (v != null && v != Int.MIN_VALUE) v / 1000 else null
        } else null

        val battery = BatteryMetrics(
            levelPercent = percent,
            temperatureCelsius = tempC,
            voltageMv = voltage,
            chargingStatus = statusLabel,
            chargingSource = source,
            health = health,
            technology = tech,
            currentMa = currentNow,
            currentAvgMa = currentAvg,
            isCharging = isCharging
        )
        _state.value = _state.value.copy(battery = battery)
    }

    private fun refreshNonBattery() {
        // Thermal
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try { pm?.currentThermalStatus ?: -1 } catch (_: Exception) { -1 }
        } else -1
        val thermalLabel = SystemPerformanceParsers.thermalStatusLabel(thermalStatus)
        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try { pm?.getThermalHeadroom(10) } catch (_: Exception) { null }
        } else null
        val thermalZones = readThermalZones()
        val thermal = ThermalMetrics(
            status = thermalStatus,
            statusLabel = thermalLabel,
            headroom = headroom,
            cpuTemperatureCelsius = thermalZones.cpuTemp,
            gpuTemperatureCelsius = thermalZones.gpuTemp,
            skinTemperatureCelsius = thermalZones.skinTemp,
            cpuZoneName = thermalZones.cpuZoneName,
            gpuZoneName = thermalZones.gpuZoneName,
            skinZoneName = thermalZones.skinZoneName,
            otherZones = thermalZones.otherZones
        )

        // Memory
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val memInfo = android.app.ActivityManager.MemoryInfo()
        val memoryInfoAvailable = if (am == null) false else runCatching { am.getMemoryInfo(memInfo) }.isSuccess
        val pids = intArrayOf(Process.myPid())
        val procMem = try { am?.getProcessMemoryInfo(pids)?.firstOrNull() } catch (_: Exception) { null }
        val processPss = (procMem?.totalPss ?: 0) * 1024L
        val javaHeap = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        val nativeHeap = android.os.Debug.getNativeHeapAllocatedSize()
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastThreadFdSampleMs >= 10_000L || lastThreadFdSampleMs == 0L) {
            cachedThreadCount = Thread.activeCount()
            cachedFdCount = try {
                java.io.File("/proc/self/fd").listFiles()?.size ?: 0
            } catch (_: Exception) { 0 }
            lastThreadFdSampleMs = nowMs
        }
        val threadCount = cachedThreadCount
        val fdCount = cachedFdCount

        // Device info (static fields cached once)
        if (!staticInfoCached) {
            val pi = try { appContext.packageManager.getPackageInfo(appContext.packageName, 0) } catch (_: Exception) { null }
            @Suppress("DEPRECATION")
            cachedAppVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi?.longVersionCode ?: 0L else (pi?.versionCode ?: 0).toLong()
            cachedKernelVersion = readKernelVersion()
            cachedManufacturer = Build.MANUFACTURER ?: "Unavailable"
            cachedModel = Build.MODEL ?: "Unavailable"
            cachedAndroidVersion = Build.VERSION.RELEASE ?: "Unavailable"
            cachedApiLevel = Build.VERSION.SDK_INT
            cachedAppVersion = pi?.versionName ?: "Unavailable"
            staticInfoCached = true
        }
        val deviceInfo = DeviceInfo(
            manufacturer = cachedManufacturer ?: "Unavailable",
            model = cachedModel ?: "Unavailable",
            androidVersion = cachedAndroidVersion ?: "Unavailable",
            apiLevel = cachedApiLevel,
            kernelVersion = cachedKernelVersion,
            appVersion = cachedAppVersion ?: "Unavailable",
            appVersionCode = cachedAppVersionCode,
            uptimeMs = SystemClock.uptimeMillis(),
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            processMemoryBytes = if (processPss > 0) processPss else javaHeap + nativeHeap,
            javaHeapUsedBytes = javaHeap,
            nativeHeapUsedBytes = nativeHeap,
            processCpuTimeMs = Process.getElapsedCpuTime(),
            appUptimeMs = SystemClock.elapsedRealtime() - appStartMs,
            threadCount = threadCount,
            openFileDescriptorCount = fdCount,
            memoryInfoAvailable = memoryInfoAvailable
        )

        // History
        val prev = _state.value
        val sampleGeneration = historyGeneration
        val skipHistory = skipNextHistorySample.also { skipNextHistorySample = false }
        val sample = SystemHistorySample(
            timestampMs = System.currentTimeMillis(),
            batteryPercent = prev.battery.levelPercent,
            batteryTempC = prev.battery.temperatureCelsius,
            thermalStatus = thermal.status,
            processMemoryBytes = deviceInfo.processMemoryBytes,
            cpuTempC = thermal.cpuTemperatureCelsius,
            gpuTempC = thermal.gpuTemperatureCelsius,
            skinTempC = thermal.skinTemperatureCelsius,
            thermalHeadroom = thermal.headroom,
            cpuTimeMs = deviceInfo.processCpuTimeMs,
            javaHeapBytes = deviceInfo.javaHeapUsedBytes,
            nativeHeapBytes = deviceInfo.nativeHeapUsedBytes
        )
        _state.update { current ->
            current.copy(
                deviceInfo = deviceInfo,
                thermal = thermal,
                history = if (!skipHistory && sampleGeneration == historyGeneration) {
                    (current.history + sample).takeLast(60)
                } else {
                    current.history
                }
            )
        }
    }

    private fun readKernelVersion(): String? {
        return try {
            val file = File("/proc/version")
            if (!file.canRead()) return System.getProperty("os.version")
            BufferedReader(FileReader(file)).use { it.readLine() }?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            System.getProperty("os.version")
        }
    }

    private data class ThermalZoneScan(
        val cpuTemp: Float?,
        val gpuTemp: Float?,
        val skinTemp: Float?,
        val cpuZoneName: String?,
        val gpuZoneName: String?,
        val skinZoneName: String?,
        val otherZones: List<ThermalZoneReading>
    )

    private fun readThermalZones(): ThermalZoneScan {
        var cpu: Float? = null
        var gpu: Float? = null
        var skin: Float? = null
        var cpuZoneName: String? = null
        var gpuZoneName: String? = null
        var skinZoneName: String? = null
        val otherByCategory = linkedMapOf<String, ThermalZoneReading>()
        try {
            val thermalDir = thermalRootDir
            val zoneFiles: List<Pair<File, String>> = if (cachedThermalZones != null) {
                cachedThermalZones!!
            } else {
                val listed = thermalDir.listFiles { f -> f.name.startsWith("thermal_zone") } ?: emptyArray()
                val built = listed.map { zone ->
                    val rawType = try { File(zone, "type").readText().trim() } catch (_: Exception) { "" }
                    zone to rawType
                }
                if (built.isNotEmpty()) cachedThermalZones = built
                built
            }
            for ((zone, rawType) in zoneFiles) {
                val type = rawType.lowercase()
                val tempRaw = try { File(zone, "temp").readText().trim() } catch (_: Exception) { "" }
                val temp = tempRaw.toFloatOrNull()?.let { it / 1000f } // millidegrees
                if (temp == null || temp <= 0f || temp > 200f) continue
                when (SystemPerformanceParsers.thermalZoneKind(type)) {
                    ThermalZoneKind.CPU -> if (cpu == null || temp > cpu) {
                        cpu = temp
                        cpuZoneName = rawType.ifEmpty { zone.name }
                    }
                    ThermalZoneKind.GPU -> if (gpu == null || temp > gpu) {
                        gpu = temp
                        gpuZoneName = rawType.ifEmpty { zone.name }
                    }
                    ThermalZoneKind.SKIN -> if (skin == null || temp > skin) {
                        skin = temp
                        skinZoneName = rawType.ifEmpty { zone.name }
                    }
                    null -> {
                        val category = SystemPerformanceParsers.otherThermalZoneLabel(rawType)
                        if (category != null) {
                            val existing = otherByCategory[category]
                            if (existing == null || temp > existing.tempCelsius) {
                                otherByCategory[category] = ThermalZoneReading(
                                    name = rawType.ifEmpty { zone.name },
                                    category = category,
                                    tempCelsius = temp
                                )
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return ThermalZoneScan(
            cpuTemp = cpu,
            gpuTemp = gpu,
            skinTemp = skin,
            cpuZoneName = cpuZoneName,
            gpuZoneName = gpuZoneName,
            skinZoneName = skinZoneName,
            otherZones = otherByCategory.values
                .sortedByDescending { it.tempCelsius }
                .take(6)
        )
    }

    fun thermalStatusLabel(status: Int): String {
        if (status < 0) return "Unavailable"
        return when (status) {
            PowerManager.THERMAL_STATUS_NONE -> "None"
            PowerManager.THERMAL_STATUS_LIGHT -> "Light"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
            PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
            else -> "Unknown ($status)"
        }
    }

    fun destroy() {
        stop()
        scope.cancel()
    }
}
