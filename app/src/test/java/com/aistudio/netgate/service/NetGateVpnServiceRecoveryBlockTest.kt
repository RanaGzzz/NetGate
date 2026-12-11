package com.aistudio.netgate.service

import com.aistudio.netgate.service.backup.RecoveryBlockStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceRecoveryBlockTest {

    @Test
    fun `acknowledge sets in-memory state without clearing marker`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = RecoveryBlockStore.getInstance(context)
        store.clear()
        assertFalse(store.isBlocked())

        val service = NetGateVpnService()
        runBlocking { service.acknowledgeRecoveryBlock() }

        val field = NetGateVpnService::class.java
            .getDeclaredField("recoveryBlockAcknowledged")
            .apply { isAccessible = true }
        assertTrue(field.getBoolean(service))
        assertFalse(store.isBlocked())
    }

    @Test
    fun `acknowledge is repeatable`() {
        val service = NetGateVpnService()
        runBlocking {
            service.acknowledgeRecoveryBlock()
            service.acknowledgeRecoveryBlock()
        }

        val field = NetGateVpnService::class.java
            .getDeclaredField("recoveryBlockAcknowledged")
            .apply { isAccessible = true }
        assertTrue(field.getBoolean(service))
    }
}