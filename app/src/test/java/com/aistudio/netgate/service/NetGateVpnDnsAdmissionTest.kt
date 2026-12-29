package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnDnsAdmissionTest {

    private fun createService(): NetGateVpnService {
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val stoppingField = NetGateVpnService::class.java.getDeclaredField("stoppingState")
        stoppingField.isAccessible = true
        stoppingField.setBoolean(service, true)
        return service
    }

    private fun closeAdmission(service: NetGateVpnService) {
        val m = NetGateVpnService::class.java.getDeclaredMethod("closeDnsAdmission")
        m.isAccessible = true
        m.invoke(service)
    }

    private fun isAdmissionClosed(service: NetGateVpnService): Boolean {
        val f = NetGateVpnService::class.java.getDeclaredField("dnsAdmissionClosed")
        f.isAccessible = true
        return (f.get(service) as AtomicBoolean).get()
    }

    private fun inFlight(service: NetGateVpnService): Int {
        val f = NetGateVpnService::class.java.getDeclaredField("dnsInFlight")
        f.isAccessible = true
        return (f.get(service) as java.util.concurrent.atomic.AtomicInteger).get()
    }

    @Test
    fun `dns admission is closed after closeDnsAdmission`() {
        val service = createService()
        assertFalse(isAdmissionClosed(service))
        closeAdmission(service)
        assertTrue(isAdmissionClosed(service))
    }

    @Test
    fun `dns drain deferred is completed when no in-flight handlers`() {
        val service = createService()
        closeAdmission(service)
        val f = NetGateVpnService::class.java.getDeclaredField("dnsDrainDeferred")
        f.isAccessible = true
        val deferred = (f.get(service) as java.util.concurrent.atomic.AtomicReference<*>).get() as kotlinx.coroutines.CompletableDeferred<*>?
        assertTrue(deferred != null && deferred.isCompleted)
    }

    @Test
    fun `dns in-flight count starts at zero`() {
        val service = createService()
        assertEquals(0, inFlight(service))
    }
}
