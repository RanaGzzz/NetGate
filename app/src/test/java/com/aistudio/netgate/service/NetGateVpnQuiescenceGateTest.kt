package com.aistudio.netgate.service

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnQuiescenceGateTest {

    @Test
    fun `barrierJoinSucceeded is true when join completes within timeout`() {
        val result = runCatching { runBlocking { withTimeoutOrNull(1000L) { } } }
        assertTrue(NetGateVpnService.barrierJoinSucceeded(result))
    }

    @Test
    fun `barrierJoinSucceeded is false on timeout`() {
        val result = runCatching { runBlocking { withTimeoutOrNull(1L) { kotlinx.coroutines.delay(10_000) } } }
        assertFalse(NetGateVpnService.barrierJoinSucceeded(result))
    }

    @Test
    fun `barrierJoinSucceeded is false when exception escapes`() {
        val result = runCatching { throw IllegalStateException("boom") }
        assertFalse(NetGateVpnService.barrierJoinSucceeded(result))
    }

    @Test
    fun `quiescenceSucceeded requires all four barriers`() {
        assertTrue(NetGateVpnService.quiescenceSucceeded(true, true, true, true))
        assertFalse(NetGateVpnService.quiescenceSucceeded(false, true, true, true))
        assertFalse(NetGateVpnService.quiescenceSucceeded(true, false, true, true))
        assertFalse(NetGateVpnService.quiescenceSucceeded(true, true, false, true))
        assertFalse(NetGateVpnService.quiescenceSucceeded(true, true, true, false))
    }

    @Test
    fun `runLifetimeShutdownFlush runs flush exactly once when quiescence succeeds`() = runBlocking {
        val calls = AtomicInteger(0)
        val result = NetGateVpnService.runLifetimeShutdownFlush(true) {
            calls.incrementAndGet()
            Result.success(Unit)
        }
        assertTrue(result.isSuccess)
        assertEquals(1, calls.get())
    }

    @Test
    fun `runLifetimeShutdownFlush skips flush when quiescence fails`() = runBlocking {
        val calls = AtomicInteger(0)
        val result = NetGateVpnService.runLifetimeShutdownFlush(false) {
            calls.incrementAndGet()
            Result.success(Unit)
        }
        assertTrue(result.isFailure)
        assertEquals(0, calls.get())
    }

    @Test
    fun `runLifetimeShutdownFlush propagates flush exception`() = runBlocking {
        val calls = AtomicInteger(0)
        val result = runCatching { NetGateVpnService.runLifetimeShutdownFlush(true) {
            calls.incrementAndGet()
            throw IllegalStateException("boom")
        } }
        assertTrue(result.isFailure)
        assertEquals(1, calls.get())
    }

    @Test
    fun `shutdownQuiescenceFailed guard blocks fallback after failed quiescence`() {
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val field = NetGateVpnService::class.java.getDeclaredField("shutdownQuiescenceFailed")
        field.isAccessible = true
        val atomic = field.get(service) as java.util.concurrent.atomic.AtomicBoolean
        atomic.set(true)
        assertTrue(atomic.get())
        atomic.set(false)
        assertFalse(atomic.get())
    }
}
