package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.VpnRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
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
    fun `late publishRuntimeState cannot mark a stopping service as running`() {
        val service = NetGateVpnService()

        val stoppingField = NetGateVpnService::class.java.getDeclaredField("stopping")
        stoppingField.isAccessible = true
        stoppingField.setBoolean(service, true)

        val publish = NetGateVpnService::class.java.getDeclaredMethod(
            "publishRuntimeState",
            Boolean::class.javaPrimitiveType,
            ActiveNetworkType::class.java,
            Int::class.javaPrimitiveType,
            WebsiteFilterMode::class.java,
            Boolean::class.javaPrimitiveType
        )
        publish.isAccessible = true
        publish.invoke(service, true, ActiveNetworkType.WIFI, 0, WebsiteFilterMode.OFF, false)

        assertFalse(NetGateVpnService.runtimeState.value.isServiceRunning)
    }

    @Test
    fun `late network recompute cannot revive a stopping service`() {
        val service = NetGateVpnService()

        val stoppingField = NetGateVpnService::class.java.getDeclaredField("stopping")
        stoppingField.isAccessible = true
        stoppingField.setBoolean(service, true)

        val recompute = NetGateVpnService::class.java.getDeclaredMethod("recomputeNetworkAndRebuild")
        recompute.isAccessible = true
        recompute.invoke(service)

        assertFalse(NetGateVpnService.runtimeState.value.isServiceRunning)
    }
}