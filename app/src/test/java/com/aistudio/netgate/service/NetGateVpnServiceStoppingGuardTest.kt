package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.service.FirewallTunnelMode
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceStoppingGuardTest {

    /**
     * `runtimeState` is process-wide, and a service torn down by another test in this Robolectric
     * sandbox can publish one last "running" state from a queued coroutine. These tests are about the
     * stopping guard, so each one starts from the documented stopped baseline instead of depending on
     * which test class ran before it.
     */
    @Before
    fun resetRuntimeState() {
        val stateField = NetGateVpnService::class.java
            .getDeclaredField("_runtimeState")
            .apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (stateField.get(null) as MutableStateFlow<VpnRuntimeState>).value = VpnRuntimeState()
        assertFalse(NetGateVpnService.runtimeState.value.isServiceRunning)
    }

    @Test
    fun `late publishRuntimeState cannot alter a stopping service runtime state`() {
        val service = NetGateVpnService()
        val initialRuntimeState = NetGateVpnService.runtimeState.value

        val stoppingField = NetGateVpnService::class.java.getDeclaredField("stoppingState")
        stoppingField.isAccessible = true
        stoppingField.setBoolean(service, true)

        val publish = NetGateVpnService::class.java.getDeclaredMethod(
            "publishRuntimeState",
            Boolean::class.javaPrimitiveType,
            ActiveNetworkType::class.java,
            Int::class.javaPrimitiveType,
            WebsiteFilterMode::class.java,
            Boolean::class.javaPrimitiveType,
            FirewallTunnelMode::class.java
        )
        publish.isAccessible = true
        publish.invoke(service, true, ActiveNetworkType.WIFI, 0, WebsiteFilterMode.OFF, false, null)

        assertEquals(initialRuntimeState, NetGateVpnService.runtimeState.value)
    }

    @Test
    fun `late network recompute cannot alter a stopping service runtime state`() {
        val service = NetGateVpnService()
        val initialRuntimeState = NetGateVpnService.runtimeState.value

        val stoppingField = NetGateVpnService::class.java.getDeclaredField("stoppingState")
        stoppingField.isAccessible = true
        stoppingField.setBoolean(service, true)

        val recompute = NetGateVpnService::class.java.getDeclaredMethod(
            "recomputeNetworkAndRebuild",
            Int::class.javaPrimitiveType
        )
        recompute.isAccessible = true
        recompute.invoke(service, 0)

        assertEquals(initialRuntimeState, NetGateVpnService.runtimeState.value)
    }
}