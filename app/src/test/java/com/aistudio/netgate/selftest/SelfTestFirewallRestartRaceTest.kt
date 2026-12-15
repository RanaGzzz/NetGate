package com.aistudio.netgate.selftest

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.backup.RecoveryDependencies
import com.aistudio.netgate.service.backup.SettingsRecoveryCoordinator
import com.aistudio.netgate.service.backup.SettingsRecoverySnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Reproduces the race between the active firewall-restart self-test and a guarded settings import.
 *
 * The import in these tests represents imported settings that disable the firewall and stop the
 * running firewall service. Both operation orderings must leave the firewall stopped.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SelfTestFirewallRestartRaceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `an import waits for a running self-test and its disabled firewall stays disabled`() = runTest {
        val firewall = FakeFirewall()
        val stoppedOnce = CompletableDeferred<Unit>()
        val releaseSelfTest = CompletableDeferred<Unit>()
        firewall.afterStop = {
            stoppedOnce.complete(Unit)
            releaseSelfTest.await()
        }
        val environment = FakeEnvironment(firewall)
        var importEntered = false

        val selfTest = launch {
            runSelfTestFirewallRestart(environment, transitionTimeoutMs = 5_000L, pollIntervalMs = 1L)
        }
        stoppedOnce.await()

        val importJob = launch {
            SettingsRecoveryCoordinator(context, FakeImportDependencies()).runGuardedImport<Unit> {
                importEntered = true
                firewall.enabled = false
                if (firewall.running) {
                    firewall.stopCalls++
                    firewall.running = false
                }
            }
        }
        testScheduler.advanceUntilIdle()

        assertFalse("the import must wait while the self-test holds the settings lock", importEntered)
        assertFalse("the self-test stopped the firewall before releasing the lock", firewall.running)
        assertTrue(firewall.enabled)

        releaseSelfTest.complete(Unit)
        selfTest.join()
        importJob.join()

        assertTrue(importEntered)
        assertFalse("the imported settings disabled the firewall", firewall.enabled)
        assertFalse("the stale self-test must not restart the firewall after the import", firewall.running)
        assertEquals("self-test restart only; the import only stops it", 1, firewall.startCalls)
        assertEquals(2, firewall.stopCalls)
    }

    @Test
    fun `a self-test started during an import skips the restart when the import disabled the firewall`() = runTest {
        val firewall = FakeFirewall()
        val importEntered = CompletableDeferred<Unit>()
        val releaseImport = CompletableDeferred<Unit>()

        val importJob = launch {
            SettingsRecoveryCoordinator(context, FakeImportDependencies()).runGuardedImport<Unit> {
                importEntered.complete(Unit)
                releaseImport.await()
                firewall.enabled = false
                if (firewall.running) {
                    firewall.stopCalls++
                    firewall.running = false
                }
            }
        }
        importEntered.await()

        var outcome: TestOutcome? = null
        val selfTest = launch {
            outcome = runSelfTestFirewallRestart(
                FakeEnvironment(firewall),
                transitionTimeoutMs = 5_000L,
                pollIntervalMs = 1L
            )
        }
        testScheduler.advanceUntilIdle()

        assertEquals("the self-test must wait for the import lock", 0, firewall.stopCalls)
        assertEquals(0, firewall.startCalls)

        releaseImport.complete(Unit)
        importJob.join()
        selfTest.join()

        assertEquals(TestStatus.SKIP, outcome?.status)
        assertFalse("the imported settings disabled the firewall", firewall.enabled)
        assertFalse("the firewall must stay stopped after the import", firewall.running)
        assertEquals("only the import stopped the firewall", 1, firewall.stopCalls)
        assertEquals("the self-test must not start the firewall", 0, firewall.startCalls)
    }

    @Test
    fun `cancellation cleans up and restores the firewall before releasing the lock`() = runTest {
        val firewall = FakeFirewall()
        val stoppedOnce = CompletableDeferred<Unit>()
        val environment = FakeEnvironment(firewall)
        firewall.afterStop = {
            stoppedOnce.complete(Unit)
            awaitCancellation()
        }

        val selfTest = launch {
            runSelfTestFirewallRestart(environment, transitionTimeoutMs = 5_000L, pollIntervalMs = 1L)
        }
        stoppedOnce.await()
        selfTest.cancelAndJoin()

        assertTrue("cleanup must reach its suspension point", environment.cleanupSuspended)
        assertFalse("cleanup must clear the persisted self-test flag", environment.pending)
        assertTrue("cleanup must restore the firewall it stopped", firewall.running)
        assertEquals(1, firewall.startCalls)

        val result = SettingsRecoveryCoordinator(context, FakeImportDependencies()).runGuardedImport<Unit> {
            firewall.enabled = false
            if (firewall.running) {
                firewall.stopCalls++
                firewall.running = false
            }
        }
        assertTrue("the lock must be released after cleanup", result.isSuccess)
        assertFalse(firewall.running)
    }

    private class FakeFirewall {
        @Volatile var running = true
        @Volatile var enabled = true
        @Volatile var stopCalls = 0
        @Volatile var startCalls = 0
        var afterStop: (suspend () -> Unit)? = null
    }

    private class FakeEnvironment(private val firewall: FakeFirewall) : SelfTestFirewallEnvironment {
        @Volatile var pending = false
            private set
        @Volatile var cleanupSuspended = false
            private set

        override val isFirewallRunning: Boolean get() = firewall.running
        override val isTunnelActive: Boolean get() = firewall.running
        override fun vpnConsentMissing(): Boolean = false

        override suspend fun persistPendingRestore() {
            pending = true
        }

        override suspend fun clearPendingRestore() {
            // A real suspension point: without NonCancellable this throws CancellationException
            // while the test coroutine is cancelled, so the flag would never be cleared.
            cleanupSuspended = true
            yield()
            pending = false
        }

        override suspend fun stopFirewall() {
            firewall.stopCalls++
            firewall.running = false
            firewall.afterStop?.invoke()
        }

        override suspend fun startFirewall() {
            firewall.startCalls++
            firewall.running = true
        }
    }

    private class FakeImportDependencies : RecoveryDependencies {
        private var stored: SettingsRecoverySnapshot? = null
        private var blocked = false

        override fun isMarkerBlocked(): Boolean = blocked
        override fun activateMarker(): Result<Unit> {
            blocked = true
            return Result.success(Unit)
        }
        override fun clearMarker(): Result<Unit> {
            blocked = false
            return Result.success(Unit)
        }
        override fun readSnapshot(): Result<SettingsRecoverySnapshot?> = Result.success(stored)
        override fun writeSnapshot(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            stored = snapshot
            return Result.success(Unit)
        }
        override fun clearSnapshot() {
            stored = null
        }
        override suspend fun captureSnapshot(): Result<SettingsRecoverySnapshot> = Result.success(
            SettingsRecoverySnapshot(
                createdAtMillis = 1L,
                appRules = emptyList(),
                websiteRules = emptyList(),
                adFilterLists = emptyList(),
                preferences = mapOf("is_firewall_enabled" to "b:true")
            )
        )
        override suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> = Result.success(Unit)
        override suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> = Result.success(Unit)
        override suspend fun recoverService(): Result<Unit> = Result.success(Unit)
    }
}
