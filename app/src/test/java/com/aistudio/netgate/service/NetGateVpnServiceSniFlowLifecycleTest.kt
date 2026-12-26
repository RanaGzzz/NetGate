package com.aistudio.netgate.service

import com.aistudio.netgate.service.TlsSniFlowKey
import com.aistudio.netgate.service.TlsSniInspection
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceSniFlowLifecycleTest {

    @After
    fun tearDown() {
        TlsSniInspector.clearFlowStates()
    }

    private fun seedFlowState() {
        val key = TlsSniFlowKey("10.0.0.1", "10.0.0.2", 1234, 443)
        val inspection = TlsSniInspection("ads.example", TlsSniInspectionStatus.BLOCKED)
        TlsSniInspector.tryEmitDiagnostic(key, inspection)
    }

    @Test
    fun `service destroy clears SNI flow state`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        seedFlowState()
        assertEquals(1, TlsSniInspector.flowStateCount())

        runCatching { controller.destroy() }

        assertEquals(0, TlsSniInspector.flowStateCount())
    }

    @Test
    fun `repeated service destroy is safe`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        seedFlowState()

        runCatching { controller.destroy() }
        runCatching { controller.destroy() }

        assertEquals(0, TlsSniInspector.flowStateCount())
    }

    @Test
    fun `network transition clears SNI flow state`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        seedFlowState()
        assertEquals(1, TlsSniInspector.flowStateCount())

        val method = NetGateVpnService::class.java.getDeclaredMethod("onNetworkChanged")
        method.isAccessible = true
        method.invoke(controller.get())

        assertEquals(0, TlsSniInspector.flowStateCount())
        runCatching { controller.destroy() }
    }
}
