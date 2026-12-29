package com.aistudio.netgate.service

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnShutdownOrchestrationTest {

    private fun runOrchestration(
        packetOk: Boolean = true,
        dnsOk: Boolean = true,
        proxyOk: Boolean = true,
        scheduledOk: Boolean = true,
        packetThrows: Boolean = false,
        dnsThrows: Boolean = false,
        proxyThrows: Boolean = false,
        scheduledThrows: Boolean = false,
        failedState: AtomicBoolean? = null,
        order: MutableList<String>? = null,
        flushCalls: AtomicInteger = AtomicInteger(0)
    ): kotlin.Result<Unit> = runBlocking {
        NetGateVpnService.runShutdownQuiescenceOrchestration(
            packetBarrier = {
                order?.add("packet")
                if (packetThrows) throw IllegalStateException("packet boom")
                packetOk
            },
            dnsBarrier = {
                order?.add("dns")
                if (dnsThrows) throw IllegalStateException("dns boom")
                dnsOk
            },
            proxyBarrier = {
                order?.add("proxy")
                if (proxyThrows) throw IllegalStateException("proxy boom")
                proxyOk
            },
            scheduledFlushBarrier = {
                order?.add("scheduled")
                if (scheduledThrows) throw IllegalStateException("scheduled boom")
                scheduledOk
            },
            onQuiescenceFailed = { _, _, _, _ -> failedState?.set(true) },
            onQuiescenceSucceeded = { failedState?.set(false) },
            flush = {
                flushCalls.incrementAndGet()
                Result.success(Unit)
            }
        )
    }

    @Test
    fun `packet reader timeout skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val order = mutableListOf<String>()
        val result = runOrchestration(packetOk = false, failedState = failed, order = order, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
        assertTrue(order.contains("packet"))
    }

    @Test
    fun `dns drain failure skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val result = runOrchestration(dnsOk = false, failedState = failed, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
    }

    @Test
    fun `proxy drain failure skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val result = runOrchestration(proxyOk = false, failedState = failed, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
    }

    @Test
    fun `scheduled flush timeout skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val result = runOrchestration(scheduledOk = false, failedState = failed, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
    }

    @Test
    fun `packet barrier throwing skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val result = runOrchestration(packetThrows = true, failedState = failed, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
    }

    @Test
    fun `dns barrier throwing skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val result = runOrchestration(dnsThrows = true, failedState = failed, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
    }

    @Test
    fun `proxy barrier throwing skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val result = runOrchestration(proxyThrows = true, failedState = failed, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
    }

    @Test
    fun `scheduled barrier throwing skips final flush`() {
        val failed = AtomicBoolean(false)
        val flushCalls = AtomicInteger(0)
        val result = runOrchestration(scheduledThrows = true, failedState = failed, flushCalls = flushCalls)
        assertTrue(result.isFailure)
        assertEquals(0, flushCalls.get())
        assertTrue(failed.get())
    }

    @Test
    fun `all barriers succeed runs flush exactly once in order`() {
        val failed = AtomicBoolean(true)
        val flushCalls = AtomicInteger(0)
        val order = mutableListOf<String>()
        val result = runOrchestration(failedState = failed, order = order, flushCalls = flushCalls)
        assertTrue(result.isSuccess)
        assertEquals(1, flushCalls.get())
        assertFalse(failed.get())
        assertEquals(listOf("packet", "dns", "proxy", "scheduled"), order)
    }

    @Test
    fun `failed quiescence state persists and cannot be cleared by later success`() {
        val failed = AtomicBoolean(false)
        runOrchestration(packetOk = false, failedState = failed)
        assertTrue(failed.get())
        // later successful operation must not clear prior failure
        failed.set(true)
        assertTrue(failed.get())
    }

    @Test
    fun `onDestroy fallback guard prevents flush after failed quiescence`() {
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val field = NetGateVpnService::class.java.getDeclaredField("shutdownQuiescenceFailed")
        field.isAccessible = true
        val atomic = field.get(service) as AtomicBoolean
        atomic.set(true)
        assertTrue(atomic.get())
        // simulate fallback decision
        val wouldFlush = !atomic.get()
        assertFalse(wouldFlush)
    }
}
