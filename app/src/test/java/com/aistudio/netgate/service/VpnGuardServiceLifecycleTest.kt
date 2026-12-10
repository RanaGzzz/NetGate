package com.aistudio.netgate.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardServiceLifecycleTest {

    @Test
    fun stopBeforeCreateIsPreserved() {
        val context = RuntimeEnvironment.getApplication()
        VpnGuardService.stop(context)
        assertTrue(VpnGuardService.isPendingStopForTesting())

        Robolectric.buildService(VpnGuardService::class.java).create().get()

        // A stop requested before creation must survive onCreate.
        assertTrue(VpnGuardService.isPendingStopForTesting())
    }

    @Test
    fun onCreateResetsForegroundFlag() {
        Robolectric.buildService(VpnGuardService::class.java).create().get()
        assertFalse(VpnGuardService.isForegroundStartedForTesting())
    }

    @Test
    fun onCreateClearsStaleNotificationSignature() {
        Robolectric.buildService(VpnGuardService::class.java).create().get()
        Robolectric.buildService(VpnGuardService::class.java).create().get()
        assertNull(VpnGuardService.lastNotificationSignatureForTesting())
    }

    @Test
    fun startClearsPendingStop() {
        val context = RuntimeEnvironment.getApplication()
        VpnGuardService.stop(context)
        assertTrue(VpnGuardService.isPendingStopForTesting())
        VpnGuardService.start(context)
        assertFalse(VpnGuardService.isPendingStopForTesting())
    }
}