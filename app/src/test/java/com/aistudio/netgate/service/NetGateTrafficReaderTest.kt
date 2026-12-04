package com.aistudio.netgate.service

import android.net.TrafficStats
import org.junit.Assert.assertEquals
import org.junit.Test

class NetGateTrafficReaderTest {

    @Test
    fun `unsupported counters are reported as unavailable`() {
        val reader = NetGateTrafficReader(
            uid = 42,
            readRxBytes = { TrafficStats.UNSUPPORTED.toLong() },
            readTxBytes = { TrafficStats.UNSUPPORTED.toLong() }
        )

        assertEquals(NetGateTraffic.Unavailable, reader.read())
    }

    @Test
    fun `a single unsupported counter makes the pair unavailable`() {
        val reader = NetGateTrafficReader(
            uid = 42,
            readRxBytes = { 1_024L },
            readTxBytes = { TrafficStats.UNSUPPORTED.toLong() }
        )

        assertEquals(NetGateTraffic.Unavailable, reader.read())
    }

    @Test
    fun `measured zero is a real value not unavailable`() {
        val reader = NetGateTrafficReader(
            uid = 42,
            readRxBytes = { 0L },
            readTxBytes = { 0L }
        )

        assertEquals(NetGateTraffic.Available(rxBytes = 0L, txBytes = 0L), reader.read())
    }

    @Test
    fun `measured bytes are passed through for the app uid`() {
        var seenUid = -1
        val reader = NetGateTrafficReader(
            uid = 10_123,
            readRxBytes = { uid ->
                seenUid = uid
                5_000L
            },
            readTxBytes = { 1_200L }
        )

        val traffic = reader.read()

        assertEquals(10_123, seenUid)
        assertEquals(NetGateTraffic.Available(rxBytes = 5_000L, txBytes = 1_200L), traffic)
    }

    @Test
    fun `a throwing counter is reported as unavailable`() {
        val reader = NetGateTrafficReader(
            uid = 42,
            readRxBytes = { error("boom") },
            readTxBytes = { 10L }
        )

        assertEquals(NetGateTraffic.Unavailable, reader.read())
    }
}
