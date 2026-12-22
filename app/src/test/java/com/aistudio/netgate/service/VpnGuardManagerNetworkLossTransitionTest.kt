package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VpnGuardManagerNetworkLossTransitionTest {

    @Test
    fun lostSetsConnectingAndRestoredClearsFlag() {
        VpnGuardManager.setRuntimeStateForTesting(
            VpnGuardRuntimeState(connectionState = VpnGuardConnectionState.CONNECTED)
        )
        VpnGuardManager.onUnderlyingNetworkLost()
        assertEquals(VpnGuardConnectionState.CONNECTING, VpnGuardManager.runtimeState.value.connectionState)
        assertTrue(VpnGuardManager.networkLossReconnectingForTesting())

        VpnGuardManager.onUnderlyingNetworkRestored()
        assertTrue(!VpnGuardManager.networkLossReconnectingForTesting())
    }
}
