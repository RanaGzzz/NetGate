package com.aistudio.netgate.service.power

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The adaptive layer's decision table: which platform states slow which nonessential refresh, and by
 * how much. Nothing here touches enforcement, and every choice is bounded and reversible.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdaptiveLoadPolicyTest {

    @Test
    fun `normal operation samples once a second`() {
        assertEquals(
            AdaptiveLoadPolicy.NORMAL_SAMPLE_INTERVAL_MS,
            AdaptiveLoadPolicy.sampleIntervalMs(
                userLowPowerMode = false,
                state = DeviceResourceState()
            )
        )
    }

    @Test
    fun `the user's low power choice is respected and never overridden`() {
        val pressure = DeviceResourceState(powerSave = true, thermal = ThermalPressure.CRITICAL)
        assertEquals(
            AdaptiveLoadPolicy.LOW_POWER_SAMPLE_INTERVAL_MS,
            AdaptiveLoadPolicy.sampleIntervalMs(userLowPowerMode = true, state = pressure)
        )
    }

    @Test
    fun `battery saver doze and severe thermal slow sampling to five seconds`() {
        val pressured = listOf(
            DeviceResourceState(powerSave = true),
            DeviceResourceState(deviceIdle = true),
            DeviceResourceState(thermal = ThermalPressure.SEVERE),
            DeviceResourceState(thermal = ThermalPressure.CRITICAL)
        )
        pressured.forEach { state ->
            assertEquals(
                "state $state must slow sampling",
                AdaptiveLoadPolicy.PRESSURE_SAMPLE_INTERVAL_MS,
                AdaptiveLoadPolicy.sampleIntervalMs(userLowPowerMode = false, state = state)
            )
        }
    }

    @Test
    fun `mild warmth does not slow sampling`() {
        listOf(ThermalPressure.LIGHT, ThermalPressure.MODERATE).forEach { thermal ->
            assertEquals(
                AdaptiveLoadPolicy.NORMAL_SAMPLE_INTERVAL_MS,
                AdaptiveLoadPolicy.sampleIntervalMs(
                    userLowPowerMode = false,
                    state = DeviceResourceState(thermal = thermal)
                )
            )
        }
    }

    @Test
    fun `no interval exceeds the rate window`() {
        // TrafficRateCalculator only reports a rate for gaps up to 15 s; a longer cadence would turn
        // every sample into a zero-rate sample.
        val worstCase = DeviceResourceState(powerSave = true, deviceIdle = true, thermal = ThermalPressure.CRITICAL)
        listOf(true, false).forEach { lowPower ->
            assertTrue(
                AdaptiveLoadPolicy.sampleIntervalMs(lowPower, worstCase) <=
                    AdaptiveLoadPolicy.MAX_SAMPLE_INTERVAL_MS
            )
        }
    }

    @Test
    fun `hotspot refresh slows under pressure and stays at three seconds otherwise`() {
        assertEquals(
            AdaptiveLoadPolicy.NORMAL_HOTSPOT_REFRESH_MS,
            AdaptiveLoadPolicy.hotspotRefreshIntervalMs(DeviceResourceState())
        )
        assertEquals(
            AdaptiveLoadPolicy.NORMAL_HOTSPOT_REFRESH_MS,
            AdaptiveLoadPolicy.hotspotRefreshIntervalMs(
                DeviceResourceState(thermal = ThermalPressure.MODERATE)
            )
        )
        assertEquals(
            AdaptiveLoadPolicy.PRESSURE_HOTSPOT_REFRESH_MS,
            AdaptiveLoadPolicy.hotspotRefreshIntervalMs(DeviceResourceState(powerSave = true))
        )
        assertEquals(
            AdaptiveLoadPolicy.PRESSURE_HOTSPOT_REFRESH_MS,
            AdaptiveLoadPolicy.hotspotRefreshIntervalMs(
                DeviceResourceState(thermal = ThermalPressure.CRITICAL)
            )
        )
    }

    @Test
    fun `thermal status maps onto pressure`() {
        assertEquals(ThermalPressure.NONE, thermalPressureOf(PowerManager.THERMAL_STATUS_NONE))
        assertEquals(ThermalPressure.LIGHT, thermalPressureOf(PowerManager.THERMAL_STATUS_LIGHT))
        assertEquals(ThermalPressure.MODERATE, thermalPressureOf(PowerManager.THERMAL_STATUS_MODERATE))
        assertEquals(ThermalPressure.SEVERE, thermalPressureOf(PowerManager.THERMAL_STATUS_SEVERE))
        assertEquals(ThermalPressure.CRITICAL, thermalPressureOf(PowerManager.THERMAL_STATUS_CRITICAL))
        assertEquals(ThermalPressure.CRITICAL, thermalPressureOf(PowerManager.THERMAL_STATUS_EMERGENCY))
        assertEquals(ThermalPressure.CRITICAL, thermalPressureOf(PowerManager.THERMAL_STATUS_SHUTDOWN))
        assertEquals("an unknown status must never be read as pressure", ThermalPressure.NONE, thermalPressureOf(99))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeviceStateSourceTest {

    private lateinit var context: Context
    private lateinit var powerManager: PowerManager
    private var source: DeviceStateSource? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(powerManager).setIsPowerSaveMode(false)
        shadowOf(powerManager).setIsDeviceIdleMode(false)
        shadowOf(powerManager).setCurrentThermalStatus(PowerManager.THERMAL_STATUS_NONE)
    }

    @Test
    fun `initial state reflects the platform`() {
        shadowOf(powerManager).setIsPowerSaveMode(true)
        shadowOf(powerManager).setIsDeviceIdleMode(true)
        shadowOf(powerManager).setCurrentThermalStatus(PowerManager.THERMAL_STATUS_SEVERE)

        source = DeviceStateSource(context)

        val state = source!!.state.value
        assertTrue(state.powerSave)
        assertTrue(state.deviceIdle)
        assertEquals(ThermalPressure.SEVERE, state.thermal)
        assertTrue(state.isUnderPressure)
    }

    @Test
    fun `a battery saver broadcast updates the state and clearing it restores normal`() {
        val gate = DeviceStateSource(context).also { source = it; it.start() }
        assertFalse(gate.state.value.isUnderPressure)

        shadowOf(powerManager).setIsPowerSaveMode(true)
        deliver(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        assertTrue(gate.state.value.powerSave)
        assertTrue(gate.state.value.isUnderPressure)

        shadowOf(powerManager).setIsPowerSaveMode(false)
        deliver(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        assertFalse("leaving battery saver must restore the normal cadence", gate.state.value.isUnderPressure)
    }

    @Test
    fun `doze is reported through its own broadcast`() {
        val gate = DeviceStateSource(context).also { source = it; it.start() }
        shadowOf(powerManager).setIsDeviceIdleMode(true)
        deliver(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
        assertTrue(gate.state.value.deviceIdle)
        assertTrue(gate.state.value.isUnderPressure)
    }

    @Test
    fun `the thermal listener is registered while started and removed on stop`() {
        val gate = DeviceStateSource(context)
        source = gate
        gate.start()
        assertTrue(
            "the thermal listener must be registered so no polling is needed",
            shadowOf(powerManager).thermalStatusListeners.isNotEmpty()
        )
        gate.stop()
        assertTrue(shadowOf(powerManager).thermalStatusListeners.isEmpty())
    }

    @Test
    fun `stop is safe to call more than once`() {
        val gate = DeviceStateSource(context)
        source = gate
        gate.start()
        gate.stop()
        gate.stop()
    }

    @Test
    fun `screen off broadcast marks the display noninteractive`() {
        val gate = DeviceStateSource(context).also { source = it; it.start() }
        shadowOf(powerManager).setIsInteractive(false)
        deliver(Intent.ACTION_SCREEN_OFF)
        assertFalse(gate.state.value.isScreenInteractive)
    }

    @Test
    fun `screen on broadcast marks the display interactive again`() {
        val gate = DeviceStateSource(context).also { source = it; it.start() }
        shadowOf(powerManager).setIsInteractive(false)
        deliver(Intent.ACTION_SCREEN_OFF)
        assertFalse(gate.state.value.isScreenInteractive)

        shadowOf(powerManager).setIsInteractive(true)
        deliver(Intent.ACTION_SCREEN_ON)
        assertTrue(gate.state.value.isScreenInteractive)
    }

    @Test
    fun `initial screen state is read from the power manager`() {
        shadowOf(powerManager).setIsInteractive(false)
        source = DeviceStateSource(context)
        assertFalse("a dark screen at construction must be reported", source!!.state.value.isScreenInteractive)

        shadowOf(powerManager).setIsInteractive(true)
        source = DeviceStateSource(context)
        assertTrue(source!!.state.value.isScreenInteractive)
    }

    @Test
    fun `repeated screen broadcasts keep one receiver and the latest state`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val gate = DeviceStateSource(context).also { source = it; it.start() }
        val afterStart = shadowOf(application).registeredReceivers.size

        repeat(5) {
            shadowOf(powerManager).setIsInteractive(false)
            deliver(Intent.ACTION_SCREEN_OFF)
            shadowOf(powerManager).setIsInteractive(true)
            deliver(Intent.ACTION_SCREEN_ON)
        }

        assertEquals(afterStart, shadowOf(application).registeredReceivers.size)
        assertTrue(gate.state.value.isScreenInteractive)
    }

    @Test
    fun `stopping releases the screen receiver`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val before = shadowOf(application).registeredReceivers.size
        val gate = DeviceStateSource(context).also { source = it }
        gate.start()
        assertEquals(before + 1, shadowOf(application).registeredReceivers.size)
        gate.stop()
        assertEquals(before, shadowOf(application).registeredReceivers.size)
    }

    private fun deliver(action: String) {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .registeredReceivers
            .last { wrapper -> wrapper.intentFilter?.hasAction(action) == true }
            .broadcastReceiver
            .onReceive(context, Intent(action))
    }
}
