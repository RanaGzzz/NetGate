package com.aistudio.netgate.service.backup

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * Device tests for recovery storage and validation that use a test-owned no-backup directory.
 *
 * These tests do not start the VPN, touch the production recovery marker, or change settings.
 */
@RunWith(AndroidJUnit4::class)
class RecoveryStoreInstrumentedTest {

    private lateinit var testDir: File
    private lateinit var testContext: Context

    @Before
    fun setUp() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        testDir = File(base.cacheDir, "recovery-store-test-${UUID.randomUUID()}").apply {
            assertTrue(mkdirs())
        }
        testContext = object : ContextWrapper(base) {
            override fun getNoBackupFilesDir(): File = testDir
        }
    }

    @After
    fun tearDown() {
        testDir.deleteRecursively()
    }

    @Test
    fun markerPersistsAcrossFreshStoreInstances() {
        val first = RecoveryBlockStore(testContext)
        assertTrue(first.activate().isSuccess)
        assertEquals(RecoveryBlockStore.State.BLOCKED, first.state())

        val second = RecoveryBlockStore(testContext)
        assertTrue(second.isBlocked())
        assertEquals(RecoveryBlockStore.State.BLOCKED, second.readState())
    }

    @Test
    fun existingValidMarkerActivationIsIdempotent() {
        val store = RecoveryBlockStore(testContext)
        assertTrue(store.activate().isSuccess)
        assertTrue(store.activate().isSuccess)
        assertTrue(store.isBlocked())
    }

    @Test
    fun corruptMarkerRemainsFailClosed() {
        File(testDir, "netgate_recovery_block").writeText("synthetic-corrupt-marker")

        val store = RecoveryBlockStore(testContext)
        assertEquals(RecoveryBlockStore.State.BLOCKED, store.state())
        assertTrue(store.isBlocked())
    }

    @Test
    fun invalidSnapshotIsRejectedWithoutClearingMarker() {
        val marker = RecoveryBlockStore(testContext)
        assertTrue(marker.activate().isSuccess)

        val snapshotStore = SettingsRecoverySnapshotStore(testContext)
        assertTrue(snapshotStore.writeSnapshot(getValidSnapshot()).isSuccess)
        assertTrue(snapshotStore.hasPending())

        File(testDir, "netgate_settings_recovery_snapshot.json")
            .writeText("{not valid JSON", Charsets.UTF_8)

        assertTrue(snapshotStore.readSnapshot().isFailure)
        assertTrue(marker.isBlocked())
    }

    @Test
    fun failedRecoveryReadLeavesMarkerActive() {
        val marker = RecoveryBlockStore(testContext)
        assertTrue(marker.activate().isSuccess)

        val snapshotStore = SettingsRecoverySnapshotStore(testContext)
        assertTrue(snapshotStore.writeSnapshot(getValidSnapshot()).isSuccess)
        File(testDir, "netgate_settings_recovery_snapshot.json").delete()

        assertTrue(snapshotStore.readSnapshot().getOrThrow() == null)
        assertTrue(marker.isBlocked())
    }

    private fun getValidSnapshot() = SettingsRecoverySnapshot(
        createdAtMillis = 1L,
        appRules = emptyList(),
        websiteRules = emptyList(),
        adFilterLists = emptyList(),
        preferences = emptyMap()
    )
}
