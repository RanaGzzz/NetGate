package com.aistudio.netgate.service.backup

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.RecoveryServiceBridge
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.UUID

/**
 * Isolated tests for [SettingsRecoveryCoordinator] through its internal dependency seam.
 *
 * Every storage and service operation is a fake. The context guard throws if any real database,
 * DataStore directory, no-backup directory or service start is touched.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsRecoveryCoordinatorSeamTest {

    private val guardedContext = GuardedContext(ApplicationProvider.getApplicationContext())

    @Test
    fun `successful recovery clears the marker after every step and then the snapshot`() = runTest {
        val dependencies = FakeDependencies()

        val result = SettingsRecoveryCoordinator(guardedContext, dependencies).recoverIfNeeded()

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(
                "marker.blocked",
                "snapshot.read",
                "marker.activate",
                "room",
                "dataStore",
                "service",
                "marker.clear",
                "snapshot.clear"
            ),
            dependencies.events
        )
        assertFalse(dependencies.markerActive)
        assertFalse(dependencies.snapshotPresent)
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `room restore failure keeps the marker active and stops later stages`() = runTest {
        val dependencies = FakeDependencies().apply {
            roomResult = Result.failure(IllegalStateException("synthetic room failure"))
        }

        val result = SettingsRecoveryCoordinator(guardedContext, dependencies).recoverIfNeeded()

        assertEquals("synthetic room failure", result.exceptionOrNull()?.message)
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertEquals(
            listOf("marker.blocked", "snapshot.read", "marker.activate", "room"),
            dependencies.events
        )
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `dataStore restore failure keeps the marker active and skips service recovery`() = runTest {
        val dependencies = FakeDependencies().apply {
            dataStoreResult = Result.failure(IllegalStateException("synthetic dataStore failure"))
        }

        val result = SettingsRecoveryCoordinator(guardedContext, dependencies).recoverIfNeeded()

        assertEquals("synthetic dataStore failure", result.exceptionOrNull()?.message)
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(dependencies.events.contains("service"))
        assertFalse(dependencies.events.contains("marker.clear"))
        assertFalse(dependencies.events.contains("snapshot.clear"))
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `service recovery failure keeps the marker and the snapshot`() = runTest {
        val dependencies = FakeDependencies().apply {
            serviceResult = Result.failure(IllegalStateException("synthetic service failure"))
        }

        val result = SettingsRecoveryCoordinator(guardedContext, dependencies).recoverIfNeeded()

        assertEquals("synthetic service failure", result.exceptionOrNull()?.message)
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(dependencies.events.contains("marker.clear"))
        assertFalse(dependencies.events.contains("snapshot.clear"))
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `marker clear failure keeps the snapshot and reports the failure`() = runTest {
        val dependencies = FakeDependencies().apply {
            clearResult = Result.failure(IllegalStateException("synthetic marker clear failure"))
        }

        val result = SettingsRecoveryCoordinator(guardedContext, dependencies).recoverIfNeeded()

        assertEquals("synthetic marker clear failure", result.exceptionOrNull()?.message)
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertEquals("marker.clear", dependencies.events.last())
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `overlapping recovery requests serialize without duplicated work`() = runTest {
        val serviceEntered = CompletableDeferred<Unit>()
        val serviceRelease = CompletableDeferred<Unit>()
        val dependencies = FakeDependencies(onService = {
            serviceEntered.complete(Unit)
            serviceRelease.await()
        })
        val coordinator = SettingsRecoveryCoordinator(guardedContext, dependencies)

        var firstResult: Result<Unit>? = null
        var secondResult: Result<Unit>? = null

        val first = launch { firstResult = coordinator.recoverIfNeeded() }
        serviceEntered.await()

        val second = launch { secondResult = coordinator.recoverIfNeeded() }
        runCurrent()

        // The second request is waiting on the coordinator mutex, so no second restore started.
        assertEquals(1, dependencies.events.count { it == "room" })
        assertEquals(1, dependencies.events.count { it == "snapshot.read" })
        assertEquals(1, dependencies.events.count { it == "service" })

        serviceRelease.complete(Unit)
        first.join()
        second.join()

        assertEquals(1, dependencies.events.count { it == "room" })
        assertEquals(1, dependencies.events.count { it == "dataStore" })
        assertEquals(1, dependencies.events.count { it == "service" })
        assertEquals(1, dependencies.events.count { it == "marker.clear" })
        assertEquals(1, dependencies.events.count { it == "snapshot.clear" })
        assertEquals(2, dependencies.events.count { it == "marker.blocked" })
        assertTrue(firstResult?.isSuccess == true)
        assertTrue(secondResult?.isSuccess == true)
        assertFalse(dependencies.markerActive)
        assertFalse(dependencies.snapshotPresent)
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `marker activation failure result aborts before any restore`() = runTest {
        val dependencies = FakeDependencies().apply {
            activateResult = Result.failure(IllegalStateException("synthetic activation failure"))
        }

        val result = SettingsRecoveryCoordinator(guardedContext, dependencies).recoverIfNeeded()

        assertEquals("synthetic activation failure", result.exceptionOrNull()?.message)
        assertEquals(
            listOf("marker.blocked", "snapshot.read", "marker.activate"),
            dependencies.events
        )
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `marker activation exception propagates before any restore`() = runTest {
        val dependencies = FakeDependencies().apply {
            activateException = IllegalStateException("synthetic activation throw")
        }

        val error = runCatching {
            SettingsRecoveryCoordinator(guardedContext, dependencies).recoverIfNeeded()
        }.exceptionOrNull()

        assertEquals("synthetic activation throw", error?.message)
        assertEquals(listOf("marker.blocked", "snapshot.read", "marker.activate"), dependencies.events)
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `production recoverService rethrows cancellation and keeps recovery state`() = runBlocking {
        val root = Files.createTempDirectory("netgate-recovery-cancel").toFile()
        val base = ApplicationProvider.getApplicationContext<Context>()
        val serviceCalled = CompletableDeferred<Unit>()
        var capturedIntent: Intent? = null
        val testContext = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this

            override fun getNoBackupFilesDir(): File = root

            override fun startForegroundService(service: Intent?): ComponentName? {
                capturedIntent = service
                serviceCalled.complete(Unit)
                return ComponentName(base.packageName, "test.RecoveryService")
            }
        }

        try {
            val marker = RecoveryBlockStore.getInstance(testContext)
            assertTrue(marker.activate().isSuccess)
            val snapshotStore = SettingsRecoverySnapshotStore(testContext)
            snapshotStore.writeSnapshot(
                SettingsRecoverySnapshot(
                    createdAtMillis = 1L,
                    appRules = emptyList(),
                    websiteRules = emptyList(),
                    adFilterLists = emptyList(),
                    preferences = emptyMap()
                )
            ).getOrThrow()

            val dependencies = ProductionRecoveryDependencies(testContext)
            var returned: Result<Unit>? = null
            val job = launch { returned = dependencies.recoverService() }

            serviceCalled.await()
            assertTrue(marker.isBlocked())

            job.cancelAndJoin()

            assertTrue(job.isCancelled)
            assertNull("cancellation must not become a Result", returned)
            assertEquals(NetGateVpnService.ACTION_RECOVER_SETTINGS, capturedIntent?.action)
            val requestId = UUID.fromString(
                capturedIntent!!.getStringExtra(NetGateVpnService.EXTRA_RECOVERY_REQUEST_ID)
            )
            assertNull(RecoveryServiceBridge.lookup(requestId))
            assertTrue(marker.isBlocked())
            assertTrue(snapshotStore.hasPending())
        } finally {
            runCatching { RecoveryBlockStore.getInstance(testContext).clear() }
            root.deleteRecursively()
        }
    }

    @Test
    fun `cancellation during service recovery stays fail-closed`() = runTest {
        val serviceEntered = CompletableDeferred<Unit>()
        val dependencies = FakeDependencies(onService = {
            serviceEntered.complete(Unit)
            awaitCancellation()
        })
        val coordinator = SettingsRecoveryCoordinator(guardedContext, dependencies)

        val job = launch { coordinator.recoverIfNeeded() }
        serviceEntered.await()
        job.cancelAndJoin()

        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(dependencies.events.contains("marker.clear"))
        assertFalse(dependencies.events.contains("snapshot.clear"))
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `room cancellation propagates and leaves marker active`() = runTest {
        val roomEntered = CompletableDeferred<Unit>()
        val dependencies = FakeDependencies(onRoom = {
            roomEntered.complete(Unit)
            awaitCancellation()
        })
        val coordinator = SettingsRecoveryCoordinator(guardedContext, dependencies)

        val job = launch { coordinator.recoverIfNeeded() }
        roomEntered.await()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(dependencies.events.contains("dataStore"))
        assertFalse(dependencies.events.contains("marker.clear"))
        assertFalse(dependencies.events.contains("snapshot.clear"))
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `dataStore cancellation propagates and leaves marker active`() = runTest {
        val dataStoreEntered = CompletableDeferred<Unit>()
        val dependencies = FakeDependencies(onDataStore = {
            dataStoreEntered.complete(Unit)
            awaitCancellation()
        })
        val coordinator = SettingsRecoveryCoordinator(guardedContext, dependencies)

        val job = launch { coordinator.recoverIfNeeded() }
        dataStoreEntered.await()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertTrue(dependencies.markerActive)
        assertTrue(dependencies.snapshotPresent)
        assertFalse(dependencies.events.contains("service"))
        assertFalse(dependencies.events.contains("marker.clear"))
        assertFalse(dependencies.events.contains("snapshot.clear"))
        assertFalse(guardedContext.touched)
    }

    @Test
    fun `recovery succeeds after a cancelled room attempt`() = runTest {
        val roomEntered = CompletableDeferred<Unit>()
        val cancellingDependencies = FakeDependencies(onRoom = {
            roomEntered.complete(Unit)
            awaitCancellation()
        })
        val cancellingCoordinator = SettingsRecoveryCoordinator(guardedContext, cancellingDependencies)
        val job = launch { cancellingCoordinator.recoverIfNeeded() }
        roomEntered.await()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)

        val successfulDependencies = FakeDependencies()
        val result = SettingsRecoveryCoordinator(guardedContext, successfulDependencies).recoverIfNeeded()

        assertTrue(result.isSuccess)
        assertFalse(successfulDependencies.markerActive)
        assertFalse(successfulDependencies.snapshotPresent)
        assertFalse(guardedContext.touched)
    }


    @Test
    fun `production restoreRoom returns failure on internal cancellation`() = runBlocking {
        val root = Files.createTempDirectory("netgate-room-cancel").toFile()
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testContext = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = root
        }
        try {
            val marker = RecoveryBlockStore.getInstance(testContext)
            assertTrue(marker.activate().isSuccess)
            val snapshotStore = SettingsRecoverySnapshotStore(testContext)
            snapshotStore.writeSnapshot(
                SettingsRecoverySnapshot(
                    createdAtMillis = 1L,
                    appRules = emptyList(),
                    websiteRules = emptyList(),
                    adFilterLists = emptyList(),
                    preferences = emptyMap()
                )
            ).getOrThrow()
            val snapshot = snapshotStore.readSnapshot().getOrThrow()!!
            val dependencies = ProductionRecoveryDependencies(
                testContext,
                databaseProvider = { throw CancellationException("cancelled") }
            )
            val result = dependencies.restoreRoom(snapshot)
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is CancellationException)
            assertTrue(marker.isBlocked())
            assertTrue(snapshotStore.hasPending())
        } finally {
            runCatching { RecoveryBlockStore.getInstance(testContext).clear() }
            root.deleteRecursively()
        }
    }

    @Test
    fun `production restoreDataStore returns failure on internal cancellation`() = runBlocking {
        val root = Files.createTempDirectory("netgate-datastore-cancel").toFile()
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testContext = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = root
        }
        try {
            val marker = RecoveryBlockStore.getInstance(testContext)
            assertTrue(marker.activate().isSuccess)
            val snapshotStore = SettingsRecoverySnapshotStore(testContext)
            snapshotStore.writeSnapshot(
                SettingsRecoverySnapshot(
                    createdAtMillis = 1L,
                    appRules = emptyList(),
                    websiteRules = emptyList(),
                    adFilterLists = emptyList(),
                    preferences = emptyMap()
                )
            ).getOrThrow()
            val snapshot = snapshotStore.readSnapshot().getOrThrow()!!
            val dependencies = ProductionRecoveryDependencies(
                testContext,
                preferencesProvider = { throw CancellationException("cancelled") }
            )
            val result = dependencies.restoreDataStore(snapshot)
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is CancellationException)
            assertTrue(marker.isBlocked())
            assertTrue(snapshotStore.hasPending())
        } finally {
            runCatching { RecoveryBlockStore.getInstance(testContext).clear() }
            root.deleteRecursively()
        }
    }


    private class FakeDependencies(
        private val onRoom: suspend () -> Unit = {},
        private val onDataStore: suspend () -> Unit = {},
        private val onService: suspend () -> Unit = {}
    ) : RecoveryDependencies {

        val events = mutableListOf<String>()
        var markerActive = true
        var snapshotPresent = true
        var activateResult: Result<Unit> = Result.success(Unit)
        var activateException: Throwable? = null
        var roomResult: Result<Unit> = Result.success(Unit)
        var dataStoreResult: Result<Unit> = Result.success(Unit)
        var serviceResult: Result<Unit> = Result.success(Unit)
        var clearResult: Result<Unit> = Result.success(Unit)
        var writeResult: Result<Unit> = Result.success(Unit)
        var capturedSnapshot: SettingsRecoverySnapshot = snapshot()

        override fun isMarkerBlocked(): Boolean {
            events += "marker.blocked"
            return markerActive
        }

        override fun activateMarker(): Result<Unit> {
            events += "marker.activate"
            activateException?.let { throw it }
            markerActive = true
            return activateResult
        }

        override fun clearMarker(): Result<Unit> {
            events += "marker.clear"
            if (clearResult.isSuccess) markerActive = false
            return clearResult
        }

        override fun readSnapshot(): Result<SettingsRecoverySnapshot?> {
            events += "snapshot.read"
            return Result.success(if (snapshotPresent) snapshot() else null)
        }

        override fun clearSnapshot() {
            events += "snapshot.clear"
            snapshotPresent = false
        }

        override fun writeSnapshot(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            events += "snapshot.write"
            if (writeResult.isSuccess) snapshotPresent = true
            return writeResult
        }

        override suspend fun captureSnapshot(): Result<SettingsRecoverySnapshot> {
            events += "snapshot.capture"
            return Result.success(capturedSnapshot)
        }

        override suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            events += "room"
            onRoom()
            return roomResult
        }

        override suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            events += "dataStore"
            onDataStore()
            return dataStoreResult
        }

        override suspend fun recoverService(): Result<Unit> {
            events += "service"
            onService()
            return serviceResult
        }

        private fun snapshot() = SettingsRecoverySnapshot(
            createdAtMillis = 1L,
            appRules = emptyList(),
            websiteRules = emptyList(),
            adFilterLists = emptyList(),
            preferences = emptyMap()
        )
    }

    /**
     * Throws on any access to production recovery storage or the VPN service, so a test fails
     * loudly if the coordinator reaches beyond its injected dependencies.
     */
    private class GuardedContext(base: Context) : ContextWrapper(base) {

        var touched = false
            private set

        override fun getApplicationContext(): Context = this

        override fun getNoBackupFilesDir(): File = reject("noBackupFilesDir")

        override fun getDatabasePath(name: String?): File = reject("databasePath")

        override fun getFilesDir(): File = reject("filesDir")

        override fun getCacheDir(): File = reject("cacheDir")

        override fun startService(service: Intent?): ComponentName? = reject("startService")

        override fun startForegroundService(service: Intent?): ComponentName? =
            reject("startForegroundService")

        private fun reject(resource: String): Nothing {
            touched = true
            throw AssertionError("Production resource was accessed: $resource")
        }
    }

    @Test
    fun `production recoverService times out and leaves recovery state`() = runBlocking {
        val root = Files.createTempDirectory("netgate-recovery-timeout").toFile()
        val base = ApplicationProvider.getApplicationContext<Context>()
        var capturedIntent: Intent? = null
        val testContext = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this

            override fun getNoBackupFilesDir(): File = root

            override fun startForegroundService(service: Intent?): ComponentName? {
                capturedIntent = service
                return ComponentName(base.packageName, "test.RecoveryService")
            }
        }

        try {
            val marker = RecoveryBlockStore.getInstance(testContext)
            assertTrue(marker.activate().isSuccess)
            val snapshotStore = SettingsRecoverySnapshotStore(testContext)
            snapshotStore.writeSnapshot(
                SettingsRecoverySnapshot(
                    createdAtMillis = 1L,
                    appRules = emptyList(),
                    websiteRules = emptyList(),
                    adFilterLists = emptyList(),
                    preferences = emptyMap()
                )
            ).getOrThrow()

            val dependencies = ProductionRecoveryDependencies(
                testContext,
                serviceRecoveryTimeoutMillis = 50L
            )
            val returned = dependencies.recoverService()

            assertTrue(returned.isFailure)
            assertEquals(
                "Authorized service recovery timed out",
                returned.exceptionOrNull()?.message
            )
            val requestId = UUID.fromString(
                capturedIntent!!.getStringExtra(NetGateVpnService.EXTRA_RECOVERY_REQUEST_ID)
            )
            assertNull(RecoveryServiceBridge.lookup(requestId))
            assertTrue(marker.isBlocked())
            assertTrue(snapshotStore.hasPending())
        } finally {
            runCatching { RecoveryBlockStore.getInstance(testContext).clear() }
            root.deleteRecursively()
        }
    }


    @Test
    fun `production restoreRoom propagates genuine caller cancellation`() = runBlocking {
        val root = Files.createTempDirectory("netgate-room-genuine-cancel").toFile()
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testContext = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = root
        }
        try {
            val marker = RecoveryBlockStore.getInstance(testContext)
            assertTrue(marker.activate().isSuccess)
            val snapshotStore = SettingsRecoverySnapshotStore(testContext)
            snapshotStore.writeSnapshot(
                SettingsRecoverySnapshot(
                    createdAtMillis = 1L,
                    appRules = emptyList(),
                    websiteRules = emptyList(),
                    adFilterLists = emptyList(),
                    preferences = emptyMap()
                )
            ).getOrThrow()
            val snapshot = snapshotStore.readSnapshot().getOrThrow()!!
            val dependencies = ProductionRecoveryDependencies(
                testContext,
                databaseProvider = { throw IllegalStateException("should not run") }
            )

            val job = launch {
                dependencies.restoreRoom(snapshot)
            }
            job.cancelAndJoin()

            assertTrue(job.isCancelled)
            assertTrue(marker.isBlocked())
            assertTrue(snapshotStore.hasPending())
        } finally {
            runCatching { RecoveryBlockStore.getInstance(testContext).clear() }
            root.deleteRecursively()
        }
    }


    @Test
    fun `production restoreDataStore propagates genuine caller cancellation`() = runBlocking {
        val root = Files.createTempDirectory("netgate-datastore-genuine-cancel").toFile()
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testContext = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = root
        }
        try {
            val marker = RecoveryBlockStore.getInstance(testContext)
            assertTrue(marker.activate().isSuccess)
            val snapshotStore = SettingsRecoverySnapshotStore(testContext)
            snapshotStore.writeSnapshot(
                SettingsRecoverySnapshot(
                    createdAtMillis = 1L,
                    appRules = emptyList(),
                    websiteRules = emptyList(),
                    adFilterLists = emptyList(),
                    preferences = emptyMap()
                )
            ).getOrThrow()
            val snapshot = snapshotStore.readSnapshot().getOrThrow()!!
            val dependencies = ProductionRecoveryDependencies(
                testContext,
                preferencesProvider = { throw IllegalStateException("should not run") }
            )

            val job = launch {
                dependencies.restoreDataStore(snapshot)
            }
            job.cancelAndJoin()

            assertTrue(job.isCancelled)
            assertTrue(marker.isBlocked())
            assertTrue(snapshotStore.hasPending())
        } finally {
            runCatching { RecoveryBlockStore.getInstance(testContext).clear() }
            root.deleteRecursively()
        }
    }

}
