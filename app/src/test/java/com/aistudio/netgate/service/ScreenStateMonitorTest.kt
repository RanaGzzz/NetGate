package com.aistudio.netgate.service

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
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
 * Screen-off refresh gating: the mechanism that lets the hotspot and VPN Guard refresh loops stop
 * waking while nothing they feed can be seen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScreenStateMonitorTest {

    private lateinit var context: Context
    private lateinit var powerManager: PowerManager
    private var monitor: ScreenStateMonitor? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        shadowOf(powerManager).setIsInteractive(true)
    }

    @After
    fun tearDown() {
        monitor?.stop()
    }

    @Test
    fun `awaitInteractive does not suspend while the screen is on`() = runTest {
        val gate = ScreenStateMonitor(context).also { monitor = it; it.start() }
        assertTrue(gate.isInteractive)
        // Would time out if the gate wrongly suspended with the screen on.
        withTimeout(1_000L) { gate.awaitInteractive() }
    }

    @Test
    fun `a loop parks while the screen is off and resumes on the screen-on broadcast`() = runTest {
        val gate = ScreenStateMonitor(context).also { monitor = it; it.start() }
        shadowOf(powerManager).setIsInteractive(false)
        screenReceiver(Intent.ACTION_SCREEN_OFF).onReceive(context, Intent(Intent.ACTION_SCREEN_OFF))
        assertFalse(gate.isInteractive)

        var resumed = false
        val waiter = launch {
            gate.awaitInteractive()
            resumed = true
        }
        runCurrent()
        assertFalse("a parked loop must not run while the screen is off", resumed)

        shadowOf(powerManager).setIsInteractive(true)
        screenReceiver(Intent.ACTION_SCREEN_ON).onReceive(context, Intent(Intent.ACTION_SCREEN_ON))
        runCurrent()
        assertTrue("the screen-on signal must resume the parked loop", resumed)

        waiter.cancel()
    }

    @Test
    fun `the screen receiver is registered once and removed on stop`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val before = shadowOf(application).registeredReceivers.size
        val gate = ScreenStateMonitor(context)
        monitor = gate

        gate.start()
        gate.start()
        assertEquals(before + 1, shadowOf(application).registeredReceivers.size)

        gate.stop()
        gate.stop()
        assertEquals(before, shadowOf(application).registeredReceivers.size)
    }

    private fun screenReceiver(action: String) =
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .registeredReceivers
            .last { wrapper -> wrapper.intentFilter?.hasAction(action) == true }
            .broadcastReceiver
}
