package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.WebsiteFilterMode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceStoppingGuardTest {

    @Test
    fun `late publishRuntimeState cannot alter a stopping service runtime state`() {
        val service = NetGateVpnService()
        val initialRuntimeState = NetGateVpnService.runtimeState.value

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

        assertEquals(initialRuntimeState, NetGateVpnService.runtimeState.value)
    }

    @Test
    fun `late network recompute cannot alter a stopping service runtime state`() {
        val service = NetGateVpnService()
        val initialRuntimeState = NetGateVpnService.runtimeState.value

        val stoppingField = NetGateVpnService::class.java.getDeclaredField("stopping")
        stoppingField.isAccessible = true
        stoppingField.setBoolean(service, true)

        val recompute = NetGateVpnService::class.java.getDeclaredMethod("recomputeNetworkAndRebuild")
        recompute.isAccessible = true
        recompute.invoke(service)

        assertEquals(initialRuntimeState, NetGateVpnService.runtimeState.value)
    }
}