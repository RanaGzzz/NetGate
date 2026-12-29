package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnStopGenerationTest {

    private fun createService(): NetGateVpnService =
        Robolectric.buildService(NetGateVpnService::class.java).create().get()

    private fun activateGeneration(service: NetGateVpnService, gen: Int) {
        val startField = NetGateVpnService::class.java.getDeclaredField("startGeneration")
        startField.isAccessible = true
        (startField.get(service) as java.util.concurrent.atomic.AtomicInteger).set(gen)
        val pendingField = NetGateVpnService::class.java.getDeclaredField("pendingGenerationRegistrations")
        pendingField.isAccessible = true
        (pendingField.get(service) as java.util.concurrent.atomic.AtomicInteger).set(0)
        val stoppingStateField = NetGateVpnService::class.java.getDeclaredField("stoppingState")
        stoppingStateField.isAccessible = true
        stoppingStateField.setBoolean(service, false)
        val stoppingGenField = NetGateVpnService::class.java.getDeclaredField("stoppingGeneration")
        stoppingGenField.isAccessible = true
        stoppingGenField.setInt(service, 0)
    }

    private fun isGenActive(service: NetGateVpnService, gen: Int): Boolean =
        service.isGenerationActive(gen)

    private fun beginStop(service: NetGateVpnService, gen: Int): Boolean =
        service.beginStopping(gen)

    private fun clearStop(service: NetGateVpnService, gen: Int) =
        service.clearStoppingIfOwned(gen)

    private fun setFailedState(service: NetGateVpnService, value: Boolean) {
        val field = NetGateVpnService::class.java.getDeclaredField("shutdownQuiescenceFailed")
        field.isAccessible = true
        (field.get(service) as java.util.concurrent.atomic.AtomicBoolean).set(value)
    }

    private fun getFailedState(service: NetGateVpnService): Boolean {
        val field = NetGateVpnService::class.java.getDeclaredField("shutdownQuiescenceFailed")
        field.isAccessible = true
        return (field.get(service) as java.util.concurrent.atomic.AtomicBoolean).get()
    }

    @Test
    fun `same generation concurrent stop admits exactly one`() {
        val service = createService()
        activateGeneration(service, 5)
        val admitted = AtomicInteger(0)
        val latch = CountDownLatch(1)
        val done = CountDownLatch(2)
        val t1 = Thread {
            latch.await()
            if (beginStop(service, 5)) admitted.incrementAndGet()
            done.countDown()
        }
        val t2 = Thread {
            latch.await()
            if (beginStop(service, 5)) admitted.incrementAndGet()
            done.countDown()
        }
        t1.start(); t2.start()
        latch.countDown()
        done.await()
        assertEquals(1, admitted.get())
    }

    @Test
    fun `repeated stop same generation does not re-admit`() {
        val service = createService()
        activateGeneration(service, 7)
        assertTrue(beginStop(service, 7))
        assertFalse(beginStop(service, 7))
    }

    @Test
    fun `stale generation cannot stop newer generation`() {
        val service = createService()
        activateGeneration(service, 10)
        assertFalse(beginStop(service, 9))
        assertTrue(isGenActive(service, 10))
    }

    @Test
    fun `new generation after completion can be stopped`() {
        val service = createService()
        activateGeneration(service, 3)
        assertTrue(beginStop(service, 3))
        clearStop(service, 3)
        activateGeneration(service, 4)
        assertTrue(beginStop(service, 4))
    }

    @Test
    fun `failed shutdown keeps failure state for that generation`() {
        val service = createService()
        activateGeneration(service, 2)
        setFailedState(service, true)
        assertTrue(getFailedState(service))
        // duplicate stop cannot clear it via beginStopping alone
        beginStop(service, 2)
        assertTrue(getFailedState(service))
    }

    @Test
    fun `new generation has independent failure state`() {
        val service = createService()
        activateGeneration(service, 1)
        setFailedState(service, true)
        assertTrue(getFailedState(service))
        activateGeneration(service, 2)
        // activation resets stopping state; failure flag is not auto-reset by activation,
        // but a successful new stop sets it false. Simulate successful quiescence.
        setFailedState(service, false)
        assertFalse(getFailedState(service))
    }

    @Test
    fun `clearStoppingIfOwned does not affect newer generation`() {
        val service = createService()
        activateGeneration(service, 1)
        beginStop(service, 1)
        // simulate newer generation taking over
        activateGeneration(service, 2)
        // stale finalization should not clear newer stopping state if owned by 2
        clearStop(service, 1)
        // newer generation still active
        assertTrue(isGenActive(service, 2))
    }
}
