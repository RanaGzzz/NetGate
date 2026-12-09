package com.aistudio.netgate.service.power

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Platform thermal pressure, in the order Android reports it. */
enum class ThermalPressure { NONE, LIGHT, MODERATE, SEVERE, CRITICAL }

/**
 * The device conditions that nonessential refresh work may adapt to.
 *
 * Only display/telemetry paths read this. Enforcement — the TUN read loop, per-app policy, DNS
 * filtering, the kill switch, DPI, VPN Guard and hotspot enforcement and their retry policies — never
 * consults it and behaves identically in every state.
 */
data class DeviceResourceState(
    val powerSave: Boolean = false,
    val deviceIdle: Boolean = false,
    val thermal: ThermalPressure = ThermalPressure.NONE,
    val isScreenInteractive: Boolean = true
) {

    /**
     * True when a nonessential refresh can afford to be less frequent.
     *
     * Battery saver and device idle mean the platform is already stretching wakeups. Thermal
     * pressure counts from [ThermalPressure.SEVERE]: light and moderate warmth are normal on a
     * charging phone and do not justify slowing a 1 Hz readout.
     */
    val isUnderPressure: Boolean
        get() = powerSave || deviceIdle || thermal >= ThermalPressure.SEVERE
}

/**
 * Cadences for the two nonessential refresh loops NetGate runs in the background.
 *
 * Both are bounded and reversible: the intervals return to their normal values as soon as the
 * platform reports normal conditions, and nothing here changes what is recorded or enforced — a
 * slower sample still accumulates exact totals because the counters are cumulative and the rate is
 * computed from elapsed time.
 */
object AdaptiveLoadPolicy {

    /** Normal status-bar/traffic sampling: one sample a second. */
    const val NORMAL_SAMPLE_INTERVAL_MS = 1_000L

    /** The interval the user's own Low Power Mode already selects. */
    const val LOW_POWER_SAMPLE_INTERVAL_MS = 5_000L

    /** Interval under battery saver, doze or severe thermal pressure. */
    const val PRESSURE_SAMPLE_INTERVAL_MS = 5_000L

    /**
     * Sampling interval while the display is off.
     *
     * The status-bar icon cannot be seen then, so its refresh resolution is worth nothing, but the
     * sample still feeds the Wi-Fi idle auto-block timer and the persisted daily totals. 10 s is the
     * coarsest interval that keeps both exact: `WifiAutomationManager.evaluateIdleSample` counts idle
     * time from real elapsed milliseconds capped at 10 s per tick, and the rate calculator only
     * derives a rate for gaps up to 15 s.
     */
    const val SCREEN_OFF_SAMPLE_INTERVAL_MS = 10_000L

    /**
     * Longest interval that still yields a rate: [com.aistudio.netgate.service.TrafficRateCalculator]
     * only reports a rate for gaps up to 15 s, so no policy may exceed this.
     */
    const val MAX_SAMPLE_INTERVAL_MS = 15_000L

    fun sampleIntervalMs(
        userLowPowerMode: Boolean,
        state: DeviceResourceState,
        isScreenInteractive: Boolean = true
    ): Long {
        // A dark screen outranks every other condition: nothing that consumes the frame is visible.
        if (!isScreenInteractive) return SCREEN_OFF_SAMPLE_INTERVAL_MS
        if (userLowPowerMode) return LOW_POWER_SAMPLE_INTERVAL_MS
        return if (state.isUnderPressure) PRESSURE_SAMPLE_INTERVAL_MS else NORMAL_SAMPLE_INTERVAL_MS
    }

    /** Hotspot card/notification refresh while the screen is on. */
    const val NORMAL_HOTSPOT_REFRESH_MS = 3_000L

    /** Same refresh under battery saver, doze or severe thermal pressure. */
    const val PRESSURE_HOTSPOT_REFRESH_MS = 10_000L

    fun hotspotRefreshIntervalMs(state: DeviceResourceState): Long =
        if (state.isUnderPressure) PRESSURE_HOTSPOT_REFRESH_MS else NORMAL_HOTSPOT_REFRESH_MS
}

/**
 * Publishes [DeviceResourceState] from Android's own power and thermal signals.
 *
 * Event-driven on purpose: the battery-saver/doze broadcasts and the thermal status listener are what
 * change the state, so a running loop only reads a `StateFlow` value instead of asking the platform
 * every tick. There is no throttling of its own and no persistent "battery mode" — the state simply
 * mirrors what the system reports, and reverts when the system reverts.
 *
 * A missing or unreadable signal is treated as "no pressure", so a device that cannot answer is never
 * slowed down by guesswork.
 */
internal class DeviceStateSource(context: Context) {

    private companion object {
        const val TAG = "DeviceStateSource"
    }

    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(PowerManager::class.java)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<DeviceResourceState> = _state.asStateFlow()

    private var receiver: BroadcastReceiver? = null
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null

    /** Registers the platform signals. Safe to call more than once; each call re-reads the state. */
    fun start() {
        _state.value = read()
        if (receiver != null) return

        val registered = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refresh()
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                registered,
                IntentFilter().apply {
                    addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                    addAction(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.onSuccess { receiver = registered }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val listener = PowerManager.OnThermalStatusChangedListener { refresh() }
                powerManager?.addThermalStatusListener(listener)
                thermalListener = listener
            }.onFailure { error ->
                // Without the listener we simply keep sampling at the normal cadence: no pressure is
                // assumed rather than guessed, so a device that cannot report thermal state is never
                // slowed down by inference.
                Log.w(TAG, "Thermal status listener unavailable", error)
            }
        }
    }

    /** Releases the receiver and the thermal listener. Safe to call more than once. */
    fun stop() {
        receiver?.let { runCatching { appContext.unregisterReceiver(it) } }
        receiver = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalListener?.let { listener ->
                runCatching { powerManager?.removeThermalStatusListener(listener) }
            }
        }
        thermalListener = null
    }

    /** Re-reads every signal; used by the platform callbacks and by tests. */
    fun refresh() {
        _state.value = read()
    }

    private fun read(): DeviceResourceState {
        val pm = powerManager ?: return DeviceResourceState()
        return DeviceResourceState(
            powerSave = runCatching { pm.isPowerSaveMode }.getOrDefault(false),
            deviceIdle = runCatching { pm.isDeviceIdleMode }.getOrDefault(false),
            thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { thermalPressureOf(pm.currentThermalStatus) }
                    .getOrDefault(ThermalPressure.NONE)
            } else {
                ThermalPressure.NONE
            },
            isScreenInteractive = runCatching { pm.isInteractive }.getOrDefault(true)
        )
    }
}

/** Maps a `PowerManager.THERMAL_STATUS_*` value onto [ThermalPressure]. */
internal fun thermalPressureOf(status: Int): ThermalPressure = when (status) {
    PowerManager.THERMAL_STATUS_NONE -> ThermalPressure.NONE
    PowerManager.THERMAL_STATUS_LIGHT -> ThermalPressure.LIGHT
    PowerManager.THERMAL_STATUS_MODERATE -> ThermalPressure.MODERATE
    PowerManager.THERMAL_STATUS_SEVERE -> ThermalPressure.SEVERE
    // Emergency and shutdown are strictly worse than critical for our purpose; both mean "stop the
    // nonessential work now".
    PowerManager.THERMAL_STATUS_CRITICAL,
    PowerManager.THERMAL_STATUS_EMERGENCY,
    PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalPressure.CRITICAL
    else -> ThermalPressure.NONE
}
