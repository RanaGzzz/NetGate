package com.aistudio.netgate.service.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Invariant tests for the shared recovery-aware import boundary in [SettingsRecoveryCoordinator].
 *
 * Every storage operation is a fake, so the tests observe the exact order of snapshot capture,
 * snapshot persistence, marker activation, mutation, rollback and cleanup.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecoveryGuardedImportTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `snapshot is written and the marker is active before the first mutation`() = runTest {
        val dependencies = FakeImportDependencies()
        var eventsBeforeMutation: List<String> = emptyList()
        var markerActiveDuringMutation = false

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            eventsBeforeMutation = dependencies.events.toList()
            markerActiveDuringMutation = dependencies.blocked
        }

        assertTrue(result.isSuccess)
        assertEquals(
            listOf("snapshot.capture", "snapshot.write", "snapshot.read", "marker.activate"),
            eventsBeforeMutation
        )
        assertTrue(markerActiveDuringMutation)
        assertFalse(dependencies.blocked)
        assertNull(dependencies.stored)
    }

    @Test
    fun `snapshot capture failure aborts before any mutation`() = runTest {
        val dependencies = FakeImportDependencies().apply {
            captureFailure = IllegalStateException("synthetic capture failure")
        }
        var mutated = false

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            mutated = true
        }

        assertEquals("synthetic capture failure", result.exceptionOrNull()?.message)
        assertFalse(mutated)
        assertFalse(dependencies.blocked)
        assertFalse(dependencies.events.contains("snapshot.write"))
    }

    @Test
    fun `snapshot write failure aborts and leaves no active marker`() = runTest {
        val dependencies = FakeImportDependencies().apply {
            writeFailure = IllegalStateException("synthetic write failure")
        }
        var mutated = false

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            mutated = true
        }

        assertEquals("synthetic write failure", result.exceptionOrNull()?.message)
        assertFalse(mutated)
        assertFalse(dependencies.blocked)
        assertFalse(dependencies.events.contains("marker.activate"))
    }

    @Test
    fun `snapshot verification failure aborts and drops the unneeded snapshot`() = runTest {
        val dependencies = FakeImportDependencies().apply { corruptWrittenSnapshot = true }
        var mutated = false

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            mutated = true
        }

        assertEquals("Recovery snapshot verification failed", result.exceptionOrNull()?.message)
        assertFalse(mutated)
        assertFalse(dependencies.blocked)
        assertNull(dependencies.stored)
    }

    @Test
    fun `marker activation failure aborts before mutation`() = runTest {
        val dependencies = FakeImportDependencies().apply {
            activateFailure = IllegalStateException("synthetic activation failure")
        }
        var mutated = false

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            mutated = true
        }

        assertEquals("synthetic activation failure", result.exceptionOrNull()?.message)
        assertFalse(mutated)
        assertFalse(dependencies.blocked)
    }

    @Test
    fun `marker that does not stay active aborts before mutation`() = runTest {
        val dependencies = FakeImportDependencies().apply { markerStaysOff = true }
        var mutated = false

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            mutated = true
        }

        assertEquals("Recovery marker activation was not durable", result.exceptionOrNull()?.message)
        assertFalse(mutated)
        assertFalse(dependencies.blocked)
    }

    @Test
    fun `successful import clears the marker and then the snapshot`() = runTest {
        val dependencies = FakeImportDependencies()

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            dependencies.events += "block"
            "done"
        }

        assertEquals("done", result.getOrNull())
        assertEquals(
            listOf(
                "snapshot.capture",
                "snapshot.write",
                "snapshot.read",
                "marker.activate",
                "block",
                "marker.clear",
                "snapshot.clear"
            ),
            dependencies.events
        )
        assertFalse(dependencies.blocked)
        assertFalse(dependencies.snapshotPresent)
    }

    @Test
    fun `failed import restores the snapshot before clearing the marker`() = runTest {
        val dependencies = FakeImportDependencies()

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            dependencies.events += "block"
            throw IllegalStateException("synthetic import failure")
        }

        assertEquals("synthetic import failure", result.exceptionOrNull()?.message)
        assertEquals(
            listOf(
                "snapshot.capture",
                "snapshot.write",
                "snapshot.read",
                "marker.activate",
                "block",
                "room.restore",
                "dataStore.restore",
                "marker.clear",
                "snapshot.clear",
                "service.recover"
            ),
            dependencies.events
        )
        assertFalse(dependencies.blocked)
        assertFalse(dependencies.snapshotPresent)
    }

    @Test
    fun `rollback failure keeps the marker active and the snapshot durable`() = runTest {
        val dependencies = FakeImportDependencies().apply {
            roomRestoreFailure = IllegalStateException("synthetic rollback failure")
        }

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            throw IllegalStateException("synthetic import failure")
        }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("rollback failed"))
        assertTrue(dependencies.blocked)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(dependencies.events.contains("marker.clear"))
        assertFalse(dependencies.events.contains("snapshot.clear"))
    }

    @Test
    fun `cancellation rolls back, rethrows and releases the marker`() = runTest {
        val dependencies = FakeImportDependencies()
        val entered = CompletableDeferred<Unit>()
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)

        val job = launch {
            coordinator.runGuardedImport<Unit> {
                entered.complete(Unit)
                awaitCancellation()
            }
        }
        entered.await()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertFalse(dependencies.blocked)
        assertFalse(dependencies.snapshotPresent)
        assertTrue(dependencies.events.contains("room.restore"))
        assertTrue(dependencies.events.contains("marker.clear"))
    }

    @Test
    fun `cancellation during a failing rollback keeps the marker active`() = runTest {
        val dependencies = FakeImportDependencies().apply {
            roomRestoreFailure = IllegalStateException("synthetic rollback failure")
        }
        val entered = CompletableDeferred<Unit>()
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)

        val job = launch {
            coordinator.runGuardedImport<Unit> {
                entered.complete(Unit)
                awaitCancellation()
            }
        }
        entered.await()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertTrue(dependencies.blocked)
        assertTrue(dependencies.snapshotPresent)
    }

    @Test
    fun `marker commit failure after a successful import keeps the guard active`() = runTest {
        val dependencies = FakeImportDependencies().apply {
            clearFailure = IllegalStateException("synthetic marker clear failure")
        }

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            dependencies.events += "block"
        }

        assertTrue(result.isFailure)
        assertTrue(dependencies.blocked)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(dependencies.events.contains("snapshot.clear"))
    }

    @Test
    fun `a pending recovery blocks a new import`() = runTest {
        val dependencies = FakeImportDependencies().apply { blocked = true }
        var mutated = false

        val result = SettingsRecoveryCoordinator(context, dependencies).runGuardedImport {
            mutated = true
        }

        assertTrue(result.isFailure)
        assertFalse(mutated)
        assertTrue(dependencies.events.isEmpty())
    }

    @Test
    fun `concurrent guarded imports are serialized`() = runTest {
        val dependencies = FakeImportDependencies()
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)
        val firstEntered = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        var secondEntered = false

        val first = launch {
            coordinator.runGuardedImport {
                firstEntered.complete(Unit)
                releaseFirst.await()
            }
        }
        firstEntered.await()

        val second = launch {
            coordinator.runGuardedImport {
                secondEntered = true
            }
        }

        testScheduler.advanceUntilIdle()
        assertFalse("the second import must wait for the first", secondEntered)

        releaseFirst.complete(Unit)
        first.join()
        second.join()

        assertTrue(secondEntered)
        assertFalse(dependencies.blocked)
    }

    private class FakeImportDependencies : RecoveryDependencies {

        val events = mutableListOf<String>()
        var blocked = false
        var snapshotPresent = false
        var stored: SettingsRecoverySnapshot? = null
        var captureFailure: Throwable? = null
        var writeFailure: Throwable? = null
        var corruptWrittenSnapshot = false
        var activateFailure: Throwable? = null
        var markerStaysOff = false
        var roomRestoreFailure: Throwable? = null
        var dataStoreRestoreFailure: Throwable? = null
        var clearFailure: Throwable? = null

        override fun isMarkerBlocked(): Boolean = blocked

        override fun activateMarker(): Result<Unit> {
            events += "marker.activate"
            activateFailure?.let { return Result.failure(it) }
            if (!markerStaysOff) blocked = true
            return Result.success(Unit)
        }

        override fun clearMarker(): Result<Unit> {
            events += "marker.clear"
            clearFailure?.let { return Result.failure(it) }
            blocked = false
            return Result.success(Unit)
        }

        override fun readSnapshot(): Result<SettingsRecoverySnapshot?> {
            events += "snapshot.read"
            return Result.success(stored)
        }

        override fun writeSnapshot(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            events += "snapshot.write"
            writeFailure?.let { return Result.failure(it) }
            stored = if (corruptWrittenSnapshot) {
                snapshot.copy(preferences = mapOf("corrupt" to "s:value"))
            } else {
                snapshot
            }
            snapshotPresent = true
            return Result.success(Unit)
        }

        override fun clearSnapshot() {
            events += "snapshot.clear"
            stored = null
            snapshotPresent = false
        }

        override suspend fun captureSnapshot(): Result<SettingsRecoverySnapshot> {
            events += "snapshot.capture"
            captureFailure?.let { return Result.failure(it) }
            return Result.success(snapshot())
        }

        override suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            events += "room.restore"
            roomRestoreFailure?.let { return Result.failure(it) }
            return Result.success(Unit)
        }

        override suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            events += "dataStore.restore"
            dataStoreRestoreFailure?.let { return Result.failure(it) }
            return Result.success(Unit)
        }

        override suspend fun recoverService(): Result<Unit> {
            events += "service.recover"
            return Result.success(Unit)
        }

        private fun snapshot() = SettingsRecoverySnapshot(
            createdAtMillis = 1L,
            appRules = emptyList(),
            websiteRules = emptyList(),
            adFilterLists = emptyList(),
            preferences = mapOf("is_firewall_enabled" to "b:true")
        )
    }
}
