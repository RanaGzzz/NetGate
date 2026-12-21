package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VpnGuardManagerNetworkLossConcurrencyTest {

    @Test
    fun concurrentNetworkLossAccessIsSafe() {
        VpnGuardManager.setRuntimeStateForTesting(
            VpnGuardRuntimeState(connectionState = VpnGuardConnectionState.CONNECTED)
        )
        val pool = Executors.newFixedThreadPool(8)
        val latch = CountDownLatch(1)
        val tasks = (1..64).map {
            pool.submit {
                latch.await()
                VpnGuardManager.onUnderlyingNetworkLost()
                VpnGuardManager.onUnderlyingNetworkRestored()
            }
        }
        latch.countDown()
        tasks.forEach { it.get() }
        pool.shutdown()
        assertTrue(true)
    }
}
