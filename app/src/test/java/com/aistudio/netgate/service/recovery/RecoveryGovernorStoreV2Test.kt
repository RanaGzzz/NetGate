package com.aistudio.netgate.service.recovery

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.aistudio.netgate.service.backup.RecoveryFileDurability
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecoveryGovernorStoreV2Test {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun cleanStoreFiles(dir: File) {
        File(dir, "recovery_governor.json").delete()
        File(dir, "recovery_governor.tmp").delete()
        File(dir, "recovery_governor.v1.bak").delete()
        File(dir, "recovery_governor.restore.tmp").delete()
    }

    private fun v1Json(id: UUID): String = """
        {
          "schemaVersion": 1,
          "governorState": "COOLDOWN",
          "failureRecords": [{"attemptId":"$id","timestampMillis":1234,"reason":"boom"}],
          "cooldownExpiryMillis": 9999,
          "probeCount": 1,
          "finalizedAttemptIds": ["$id"],
          "foregroundPromotionBlocked": true,
          "lastSuccessMillis": 1000,
          "lastFailureReason": "boom",
          "previousSessionId": "$id",
          "previousCleanStopSessionId": "$id",
          "attemptInProgress": true,
          "currentAttemptId": "$id",
          "attemptStartedMillis": 5000
        }
    """.trimIndent()

    @Test
    fun missingReturnsMissing() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val store = RecoveryGovernorStore(dir)
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MISSING, result.outcome)
        assertNull(result.snapshot)
        assertNull(store.load())
    }

    @Test
    fun v1MigratesToV2AndPreservesFields() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val store = RecoveryGovernorStore(dir)
        val id = UUID.randomUUID()
        File(dir, "recovery_governor.json").writeText(v1Json(id))
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MIGRATED_V1, result.outcome)
        val snap = result.snapshot!!
        assertEquals(RecoveryGovernor.State.COOLDOWN, snap.state)
        assertEquals(1, snap.failureRecords.size)
        assertNull(snap.failureRecords[0].evidence)
        assertEquals(9999L, snap.cooldownExpiryMillis)
        assertEquals(1, snap.probeCount)
        assertTrue(snap.foregroundPromotionBlocked)
        assertEquals(id, snap.previousSessionId)
        assertTrue(snap.attemptInProgress)
        assertTrue(File(dir, "recovery_governor.json").exists())
        assertTrue(File(dir, "recovery_governor.v1.bak").exists())
    }

    @Test
    fun v2LoadsAsLoadedV2() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val store = RecoveryGovernorStore(dir)
        val snap = RecoveryGovernor().snapshot()
        assertTrue(store.save(snap))
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.LOADED_V2, result.outcome)
        assertNotNull(result.snapshot)
    }

    @Test
    fun corruptReturnsCorrupt() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        File(dir, "recovery_governor.json").writeText("{not json")
        val store = RecoveryGovernorStore(dir)
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.CORRUPT, result.outcome)
        assertNull(result.snapshot)
        assertNull(store.load())
    }

    @Test
    fun corruptV2WithValidBackupRestores() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val id = UUID.randomUUID()
        // Valid v1 backup.
        File(dir, "recovery_governor.v1.bak").writeText(v1Json(id))
        // Corrupt current v2 state.
        File(dir, "recovery_governor.json").writeText("{not json")
        val store = RecoveryGovernorStore(dir)
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MIGRATED_V1, result.outcome)
        assertNotNull(result.snapshot)
        assertTrue(File(dir, "recovery_governor.json").exists())
    }

    @Test
    fun unsupportedVersionReturnsUnsupported() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        File(dir, "recovery_governor.json").writeText("""{"schemaVersion":99,"governorState":"HEALTHY"}""")
        val store = RecoveryGovernorStore(dir)
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.UNSUPPORTED_VERSION, result.outcome)
        assertNull(result.snapshot)
        assertNull(store.load())
    }

    @Test
    fun migrationFailureReturnsMigrationFailedAndLoadNull() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val id = UUID.randomUUID()
        File(dir, "recovery_governor.json").writeText(v1Json(id))
        // Block temp file creation to force migration failure.
        val tmpDir = File(dir, "recovery_governor.tmp")
        tmpDir.mkdirs()
        File(tmpDir, "blocker").writeText("x")
        val store = RecoveryGovernorStore(dir)
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MIGRATION_FAILED, result.outcome)
        assertNotNull(result.snapshot)
        assertNull(store.load())
        // Original v1 file should remain.
        assertTrue(File(dir, "recovery_governor.json").exists())
    }

    @Test
    fun missingStateWithBackupRestores() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val id = UUID.randomUUID()
        File(dir, "recovery_governor.v1.bak").writeText(v1Json(id))
        val store = RecoveryGovernorStore(dir)
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MIGRATED_V1, result.outcome)
        assertNotNull(result.snapshot)
        assertTrue(File(dir, "recovery_governor.json").exists())
    }

    @Test
    fun saveFailureReturnsFalse() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val store = RecoveryGovernorStore(dir)
        // Block temp file creation.
        val tmpDir = File(dir, "recovery_governor.tmp")
        tmpDir.mkdirs()
        File(tmpDir, "blocker").writeText("x")
        val snap = RecoveryGovernor().snapshot()
        assertTrue(!store.save(snap))
    }

    @Test
    fun perRecordBootEvidenceSurvives() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val store = RecoveryGovernorStore(dir)
        val id = UUID.randomUUID()
        val ev = TerminationEvidence(
            classification = TerminationClassification.CONFIRMED_ABNORMAL_TERMINATION,
            confidence = TerminationConfidence.HIGH,
            reason = "boom",
            timestampMillis = 1234L,
            bootIdentity = "boot-1"
        )
        val snap = RecoveryGovernor.Snapshot(
            state = RecoveryGovernor.State.RETRYING,
            failureRecords = listOf(RecoveryGovernor.FailureRecord(id, 1234L, "boom", ev)),
            cooldownExpiryMillis = 0L,
            probeCount = 0,
            finalizedAttemptIds = setOf(id),
            foregroundPromotionBlocked = false,
            lastSuccessMillis = null,
            lastFailureReason = "boom",
            previousSessionId = null,
            previousCleanStopSessionId = null,
            bootIdentity = "boot-current",
            attemptInProgress = false,
            currentAttemptId = null,
            attemptStartedMillis = null
        )
        assertTrue(store.save(snap))
        val loaded = store.load()!!
        assertEquals(1, loaded.failureRecords.size)
        assertNotNull(loaded.failureRecords[0].evidence)
        assertEquals("boot-1", loaded.failureRecords[0].evidence!!.bootIdentity)
        assertEquals("boot-current", loaded.bootIdentity)
    }

    @Test
    fun installationStateDetection() {
        val existing = InstallationStateDetector.detect(
            listOf(StateSignal("governor", exists = true, readable = true, readSucceeded = true))
        )
        assertEquals(InstallationState.EXISTING_INSTALLATION, existing)

        val fresh = InstallationStateDetector.detect(
            listOf(StateSignal("governor", exists = false, readable = true, readSucceeded = true))
        )
        assertEquals(InstallationState.CONFIRMED_FRESH_LOCAL_STATE, fresh)

        val indeterminate = InstallationStateDetector.detect(
            listOf(StateSignal("governor", exists = true, readable = false, readSucceeded = false))
        )
        assertEquals(InstallationState.INDETERMINATE, indeterminate)

        val empty = InstallationStateDetector.detect(emptyList())
        assertEquals(InstallationState.INDETERMINATE, empty)

        val failedAbsent = InstallationStateDetector.detect(
            listOf(StateSignal("governor", exists = false, readable = false, readSucceeded = false))
        )
        assertEquals(InstallationState.INDETERMINATE, failedAbsent)
    }

    @Test
    fun directorySyncFailureMigrationReturnsMigrationFailed() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val id = UUID.randomUUID()
        File(dir, "recovery_governor.json").writeText(v1Json(id))
        val store = RecoveryGovernorStore(dir) { RecoveryFileDurability.DirectorySyncOutcome.FAILED }
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MIGRATION_FAILED, result.outcome)
        assertNotNull(result.snapshot)
        assertNull(store.load())
    }

    @Test
    fun directorySyncFailureRestoreReturnsMissing() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val id = UUID.randomUUID()
        File(dir, "recovery_governor.v1.bak").writeText(v1Json(id))
        val store = RecoveryGovernorStore(dir) { RecoveryFileDurability.DirectorySyncOutcome.FAILED }
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MISSING, result.outcome)
        assertNull(result.snapshot)
    }

    @Test
    fun directorySyncFailureSaveReturnsFalse() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        val store = RecoveryGovernorStore(dir) { RecoveryFileDurability.DirectorySyncOutcome.FAILED }
        val snap = RecoveryGovernor().snapshot()
        assertTrue(!store.save(snap))
    }

    @Test
    fun leftoverTempFileIsIgnored() {
        val ctx = context()
        val dir = ctx.noBackupFilesDir
        cleanStoreFiles(dir)
        File(dir, "recovery_governor.tmp").writeText("garbage")
        val store = RecoveryGovernorStore(dir)
        val result = store.loadWithResult()
        assertEquals(StoreLoadOutcome.MISSING, result.outcome)
    }
}