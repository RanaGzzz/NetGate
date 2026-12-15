package com.aistudio.netgate.service.backup

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.service.WireGuardConfigHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardRecoveryBlockTest {

    @Test
    fun `vpn guard connect is blocked while recovery marker is active`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val marker = RecoveryBlockStore.getInstance(context)
        marker.clear()
        marker.activate()

        try {
            ShadowVpnService.setPrepareResult(null)
            val (conf, _) = WireGuardConfigHelper.generateTemplateConfig("162.159.192.1:2408")
            val profile = WireGuardConfigHelper.parseToProfile(
                rawConfig = conf,
                nameHint = "Recovery Blocked"
            ).getOrThrow()

            val result = VpnGuardManager.connect(context, profile)

            assertTrue(result.isFailure)
            val error = result.exceptionOrNull()
            assertTrue(error is IllegalStateException)
            assertTrue(error?.message?.contains("recovery", ignoreCase = true) == true)
            assertEquals(
                VpnGuardConnectionState.DISCONNECTED,
                VpnGuardManager.runtimeState.value.connectionState
            )
        } finally {
            marker.clear()
        }
    }

    @Test
    fun `vpn guard connect is not blocked by recovery when marker is absent`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val marker = RecoveryBlockStore.getInstance(context)
        marker.clear()

        ShadowVpnService.setPrepareResult(null)
        val (conf, _) = WireGuardConfigHelper.generateTemplateConfig("162.159.192.1:2408")
        val profile = WireGuardConfigHelper.parseToProfile(
            rawConfig = conf,
            nameHint = "Normal Guard Connection",
            routingModeOverride = com.aistudio.netgate.data.model.VpnGuardRoutingMode.SELECTED_APPS,
            targetPackagesOverride = setOf("com.nonexistent.uninstalled.whatsapp.clone")
        ).getOrThrow()

        val result = VpnGuardManager.connect(context, profile)

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()
        assertFalse(error?.message?.contains("recovery", ignoreCase = true) == true)
        assertEquals(
            VpnGuardConnectionState.ERROR,
            VpnGuardManager.runtimeState.value.connectionState
        )

        VpnGuardManager.disconnect(context, restoreFirewallIfPaused = false)
        Unit
    }

    @Test
    fun `failed recovery leaves marker active and blocks guard connect`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val marker = RecoveryBlockStore.getInstance(context)
        marker.clear()
        SettingsRecoverySnapshotStore(context).clear()
        marker.activate()

        val result = SettingsRecoveryCoordinator.getInstance(context).recoverIfNeeded()

        assertTrue(result.isFailure)
        assertTrue(marker.isBlocked())

        ShadowVpnService.setPrepareResult(null)
        val (conf, _) = WireGuardConfigHelper.generateTemplateConfig("162.159.192.1:2408")
        val profile = WireGuardConfigHelper.parseToProfile(
            rawConfig = conf,
            nameHint = "Blocked After Failed Recovery"
        ).getOrThrow()

        val blockedResult = VpnGuardManager.connect(context, profile)
        assertTrue(blockedResult.isFailure)
        assertTrue(
            blockedResult.exceptionOrNull()?.message?.contains("recovery", ignoreCase = true) == true
        )

        marker.clear()
        Unit
    }

    @Test
    fun `successful recovery clears marker and unblocks guard connect`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val marker = RecoveryBlockStore.getInstance(context)
        val snapshotStore = SettingsRecoverySnapshotStore(context)
        marker.clear()
        snapshotStore.clear()

        val snapshot = SettingsRecoverySnapshot(
            createdAtMillis = 1L,
            appRules = emptyList(),
            websiteRules = emptyList(),
            adFilterLists = emptyList(),
            preferences = emptyMap()
        )
        assertTrue(snapshotStore.writeSnapshot(snapshot).isSuccess)
        assertTrue(marker.activate().isSuccess)

        val dependencies = object : RecoveryDependencies {
            override fun isMarkerBlocked(): Boolean = marker.isBlocked()

            override fun activateMarker(): Result<Unit> = marker.activate()

            override fun clearMarker(): Result<Unit> = marker.clear()

            override fun readSnapshot(): Result<SettingsRecoverySnapshot?> =
                snapshotStore.readSnapshot()

            override fun clearSnapshot() = snapshotStore.clear()

            override fun writeSnapshot(snapshot: SettingsRecoverySnapshot): Result<Unit> =
                snapshotStore.writeSnapshot(snapshot)

            override suspend fun captureSnapshot(): Result<SettingsRecoverySnapshot> =
                Result.failure(UnsupportedOperationException("capture is not used by this test"))

            override suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> =
                Result.success(Unit)

            override suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> =
                Result.success(Unit)

            override suspend fun recoverService(): Result<Unit> = Result.success(Unit)
        }

        val result = SettingsRecoveryCoordinator(context, dependencies).recoverIfNeeded()

        assertTrue(result.isSuccess)
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())

        ShadowVpnService.setPrepareResult(null)
        val (conf, _) = WireGuardConfigHelper.generateTemplateConfig("162.159.192.1:2408")
        val profile = WireGuardConfigHelper.parseToProfile(
            rawConfig = conf,
            nameHint = "Unblocked Guard Connection",
            routingModeOverride = com.aistudio.netgate.data.model.VpnGuardRoutingMode.SELECTED_APPS,
            targetPackagesOverride = setOf("com.nonexistent.uninstalled.whatsapp.clone")
        ).getOrThrow()

        val unblockedResult = VpnGuardManager.connect(context, profile)
        assertTrue(unblockedResult.isFailure)
        assertFalse(
            unblockedResult.exceptionOrNull()?.message?.contains("recovery", ignoreCase = true) == true
        )
    }
}
