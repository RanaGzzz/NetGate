package com.aistudio.netgate.system

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TrendStoreTest {

    private lateinit var store: TrendStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        store = TrendStore(context)
        store.clear()
    }

    @Test
    fun appendAndReadRoundTripsSample() {
        val sample = TrendSample(
            timestampMs = 1_000L,
            processMemoryBytes = 42L,
            processCpuTimeMs = 7L,
            trafficRxBytes = 100L,
            trafficTxBytes = 200L
        )
        store.append(sample)
        val read = store.read()
        assertEquals(1, read.size)
        assertEquals(sample, read.first())
    }

    @Test
    fun nullTrafficIsPreserved() {
        store.append(
            TrendSample(
                timestampMs = 2_000L,
                processMemoryBytes = 1L,
                processCpuTimeMs = 2L,
                trafficRxBytes = null,
                trafficTxBytes = null
            )
        )
        val read = store.read().first()
        assertNull(read.trafficRxBytes)
        assertNull(read.trafficTxBytes)
    }

    @Test
    fun storeIsCappedAtCapacity() {
        repeat(1440 + 5) { index ->
            store.append(
                TrendSample(
                    timestampMs = index.toLong(),
                    processMemoryBytes = index.toLong(),
                    processCpuTimeMs = index.toLong(),
                    trafficRxBytes = null,
                    trafficTxBytes = null
                )
            )
        }
        val read = store.read()
        assertEquals(1440, read.size)
        // Oldest samples are dropped, newest kept.
        assertEquals(5L, read.first().timestampMs)
    }

    @Test
    fun clearRemovesAllSamples() {
        store.append(
            TrendSample(1L, 1L, 1L, null, null)
        )
        store.clear()
        assertTrue(store.read().isEmpty())
    }
}
