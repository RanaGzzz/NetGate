package com.aistudio.netgate.service.backup

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.nio.file.Files

/**
 * File-backed tests for the snapshot and recovery-marker durability sequence.
 *
 * The directory-sync step is injectable, so a sync failure can be produced deterministically.
 * The default implementation is exercised too: on a platform that refuses a directory handle it
 * reports nothing and the limitation is documented in [RecoveryFileDurability].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecoveryDurabilityTest {

    private val root: File = Files.createTempDirectory("netgate-durability").toFile()
    private val base: Context = ApplicationProvider.getApplicationContext()

    private val context: Context = object : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getNoBackupFilesDir(): File = root
    }

    private fun snapshot() = SettingsRecoverySnapshot(
        createdAtMillis = 1L,
        appRules = emptyList(),
        websiteRules = emptyList(),
        adFilterLists = emptyList(),
        preferences = mapOf("is_firewall_enabled" to "b:true")
    )

    private fun snapshotMarker(): File = File(root, "netgate_settings_recovery_marker")

    @After
    fun tearDown() {
        runCatching { root.deleteRecursively() }
    }

    @Test
    fun `snapshot write synchronizes the parent directory after the rename`() {
        val synced = mutableListOf<File>()
        val store = SettingsRecoverySnapshotStore(context) { synced += it; DirectorySyncOutcome.SYNCED }

        assertTrue(store.writeSnapshot(snapshot()).isSuccess)

        assertEquals(listOf(root, root), synced)
        assertTrue(snapshotMarker().exists())
    }

    @Test
    fun `directory synchronization failure fails the snapshot write and never writes the marker`() {
        val store = SettingsRecoverySnapshotStore(context) { throw IOException("synthetic sync failure") }

        val result = store.writeSnapshot(snapshot())

        assertTrue(result.isFailure)
        assertFalse(snapshotMarker().exists())
        assertFalse(store.hasPending())
    }

    @Test
    fun `snapshot replacement keeps the newest content`() {
        val store = SettingsRecoverySnapshotStore(context)
        assertTrue(store.writeSnapshot(snapshot()).isSuccess)

        val newer = snapshot().copy(preferences = mapOf("theme_mode" to "s:DARK"))
        assertTrue(store.writeSnapshot(newer).isSuccess)

        assertEquals(newer.preferences, store.readSnapshot().getOrThrow()!!.preferences)
    }

    
    @Test
    fun `stale temporary snapshot file is replaced by a valid write`() {
        val staleTemp = File(root, "netgate_settings_recovery_snapshot.json.tmp")
        staleTemp.writeText("stale")

        val store = SettingsRecoverySnapshotStore(context)

        assertTrue(store.writeSnapshot(snapshot()).isSuccess)
        assertEquals(snapshot().preferences, store.readSnapshot().getOrThrow()!!.preferences)
        assertFalse(staleTemp.exists())
    }

    
    @Test
    fun `stale temporary snapshot file alone is not a pending recovery`() {
        val staleTemp = File(root, "netgate_settings_recovery_snapshot.json.tmp")
        staleTemp.writeText("stale")

        val store = SettingsRecoverySnapshotStore(context)

        assertFalse(store.hasPending())
        assertNull(store.readSnapshot().getOrThrow())
        assertFalse(File(root, "netgate_settings_recovery_snapshot.json").exists())
    }
    @Test
    fun `unusable marker directory stays blocked after activation failure`() {
        val notADirectory = File(root, "not-a-directory")
        notADirectory.writeText("x")
        val brokenContext = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = notADirectory
        }
        val store = RecoveryBlockStore(brokenContext)

        val result = store.activate()

        assertTrue(result.isFailure)
        assertTrue("indeterminate marker state must fail closed", store.isBlocked())
    }

    @Test
    fun `marker activation synchronizes the parent directory`() {
        val synced = mutableListOf<File>()
        val store = RecoveryBlockStore(context) { synced += it; DirectorySyncOutcome.SYNCED }

        assertTrue(store.activate().isSuccess)

        assertEquals(listOf(root), synced)
        assertTrue(File(root, "netgate_recovery_block").exists())
    }

    @Test
    fun `directory synchronization failure after the marker rename stays blocked`() {
        val store = RecoveryBlockStore(context) { throw IOException("synthetic sync failure") }

        val result = store.activate()

        assertTrue(result.isFailure)
        assertTrue("the durable marker exists", File(root, "netgate_recovery_block").exists())
        assertTrue(store.isBlocked())
    }

    @Test
    fun `failed sync outcome fails snapshot write`() {
        val store = SettingsRecoverySnapshotStore(context) { DirectorySyncOutcome.FAILED }

        val result = store.writeSnapshot(snapshot())

        assertTrue(result.isFailure)
        assertFalse(snapshotMarker().exists())
    }

    
    @Test
    fun `file descriptor sync failure fails snapshot write`() {
        val store = SettingsRecoverySnapshotStore(
            context,
            fileSync = { throw IOException("file descriptor synchronization failed") }
        )

        val result = store.writeSnapshot(snapshot())

        assertTrue(result.isFailure)
        assertFalse(snapshotMarker().exists())
        assertFalse(File(root, "netgate_settings_recovery_snapshot.json").exists())
    }
    @Test
    fun `unsupported sync outcome does not fail snapshot write`() {
        val store = SettingsRecoverySnapshotStore(context) { DirectorySyncOutcome.UNSUPPORTED }

        assertTrue(store.writeSnapshot(snapshot()).isSuccess)
        assertTrue(snapshotMarker().exists())
    }

    @Test
    fun `snapshot clear synchronizes parent directory`() {
        val synced = mutableListOf<File>()
        val store = SettingsRecoverySnapshotStore(context) { synced += it; DirectorySyncOutcome.SYNCED }
        assertTrue(store.writeSnapshot(snapshot()).isSuccess)
        synced.clear()

        store.clear()

        assertEquals(listOf(root), synced)
    }

    @Test
    fun `marker clear synchronizes parent directory`() {
        val synced = mutableListOf<File>()
        val store = RecoveryBlockStore(context) { synced += it; DirectorySyncOutcome.SYNCED }
        assertTrue(store.activate().isSuccess)
        synced.clear()

        assertTrue(store.clear().isSuccess)
        assertEquals(listOf(root), synced)
    }
}
