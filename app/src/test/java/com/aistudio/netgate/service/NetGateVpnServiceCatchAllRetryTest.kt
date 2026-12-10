package com.aistudio.netgate.service

import android.os.ParcelFileDescriptor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceCatchAllRetryTest {

    @Test
    fun `first attempt failure retries once and succeeds`() = runBlocking {
        val service = NetGateVpnService()
        var calls = 0
        val pipe = ParcelFileDescriptor.createPipe()
        val result = service.establishCatchAllWithRetry {
            calls++
            if (calls == 1) null else pipe[0]
        }
        assertEquals(2, calls)
        assertTrue(result === pipe[0])
        runCatching { pipe[0].close() }
        runCatching { pipe[1].close() }
        Unit
    }

    @Test
    fun `both attempts failing returns null after exactly two tries`() = runBlocking {
        val service = NetGateVpnService()
        var calls = 0
        val result = service.establishCatchAllWithRetry {
            calls++
            null
        }
        assertEquals(2, calls)
        assertNull(result)
        Unit
    }

    @Test
    fun `first attempt success does not retry`() = runBlocking {
        val service = NetGateVpnService()
        var calls = 0
        val pipe = ParcelFileDescriptor.createPipe()
        val result = service.establishCatchAllWithRetry {
            calls++
            pipe[0]
        }
        assertEquals(1, calls)
        assertTrue(result === pipe[0])
        runCatching { pipe[0].close() }
        runCatching { pipe[1].close() }
        Unit
    }
}