package com.aistudio.netgate.service

import android.net.TrafficStats
import android.os.Process

/**
 * NetGate's own network traffic, as far as Android exposes it.
 *
 * `TrafficStats.getUidRxBytes/TxBytes` is the only public per-UID counter, and many devices answer
 * `UNSUPPORTED`. A negative answer is reported as [NetGateTraffic.Unavailable] so the UI can say the
 * metric is not reported instead of showing a fabricated 0 B.
 */
sealed interface NetGateTraffic {
    data class Available(val rxBytes: Long, val txBytes: Long) : NetGateTraffic
    data object Unavailable : NetGateTraffic
}

class NetGateTrafficReader(
    private val uid: Int = Process.myUid(),
    private val readRxBytes: (Int) -> Long = TrafficStats::getUidRxBytes,
    private val readTxBytes: (Int) -> Long = TrafficStats::getUidTxBytes
) {

    fun read(): NetGateTraffic {
        val rx: Long = runCatching { readRxBytes(uid) }.getOrDefault(-1L)
        val tx: Long = runCatching { readTxBytes(uid) }.getOrDefault(-1L)
        if (rx < 0L || tx < 0L) return NetGateTraffic.Unavailable
        return NetGateTraffic.Available(rxBytes = rx, txBytes = tx)
    }

    companion object {
        fun readCurrent(): NetGateTraffic = NetGateTrafficReader().read()
    }
}
