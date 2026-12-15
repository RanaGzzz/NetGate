package com.aistudio.netgate.service.backup

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhysicalProcessDeathRecoveryTest {

    companion object {
        private const val TEST_ROOT_NAME = "netgate-process-death-recovery"
        private const val SENTINEL_PREFIX = "process-death-recovery"
    }

    private fun baseContext(): Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private fun testRoot(base: Context): File =
        File(base.cacheDir, TEST_ROOT_NAME)

    private fun requiredRunId(): String {
        val arguments: Bundle = InstrumentationRegistry.getArguments()
        val value = arguments.getString("processDeathRunId").orEmpty()
        require(value.matches(Regex("^[A-Za-z0-9-]+$"))) {
            "Missing or invalid processDeathRunId"
        }
        return value
    }

    private fun requiredSeedPid(): String {
        val arguments: Bundle = InstrumentationRegistry.getArguments()
        val value = arguments.getString("processDeathSeedPid").orEmpty()
        require(value.matches(Regex("^[0-9]+$"))) {
            "Missing or invalid processDeathSeedPid"
        }
        return value
    }

    private fun sentinelFile(root: File): File =
        File(root, "sentinel.txt")

    private fun verifySentinel(root: File, runId: String, seedPid: String) {
        val sentinel = sentinelFile(root)
        assertTrue("Missing test sentinel", sentinel.exists() && sentinel.isFile)
        val expected = "$SENTINEL_PREFIX:$runId:$seedPid"
        assertEquals("Invalid test sentinel", expected, sentinel.readText().trim())
    }

    private fun isolatedContext(base: Context, root: File): Context {
        root.mkdirs()
        return StorageContext(base, root)
    }

    @After
    fun tearDown() {
        // Cross-phase state must survive until the dedicated cleanup method runs.
        // The external harness also cleans the verified directory on exit.
    }
    @Test
    fun seedAndHoldProcessWithBlockedMarker() {
        val base = baseContext()
        val runId = requiredRunId()
        val root = testRoot(base)

        require(!root.exists()) {
            "Test root already exists: ${root.absolutePath}"
        }
        assertTrue(root.mkdirs())
        assertTrue(root.isDirectory)

        val context = isolatedContext(base, root)

        val preferences = FirewallPreferences(context)
        val seededPreferences = runBlocking {
            preferences.setFirewallEnabled(true)
            preferences.setShowSystemApps(false)
            preferences.exportRawSnapshot()
        }
        runBlocking { preferences.setFirewallEnabled(false) }

        val snapshot = SettingsRecoverySnapshot(
            createdAtMillis = 1_700_000_000_000L,
            appRules = listOf(
                AppNetworkRuleEntity(
                    packageName = "com.example.blocked",
                    blockWifi = true,
                    blockMobileData = false,
                    updatedAt = 11L
                )
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(
                    domain = "example.org",
                    ruleType = WebsiteRuleType.BLOCK,
                    isEnabled = true,
                    createdAt = 12L,
                    expiresAtMillis = 0L
                )
            ),
            adFilterLists = listOf(
                AdFilterListEntity(
                    id = "fixture_list",
                    title = "Fixture list",
                    description = "Test-owned fixture",
                    sourceUrl = "https://example.com/list.txt",
                    category = "test",
                    isEnabled = true,
                    domainCount = 3,
                    lastSyncedAt = 13L
                )
            ),
            preferences = seededPreferences
        )

        val snapshotStore = SettingsRecoverySnapshotStore(context)
        assertTrue(snapshotStore.writeSnapshot(snapshot).isSuccess)

        val marker = RecoveryBlockStore.getInstance(context)
        assertTrue(marker.activate().isSuccess)
        assertTrue(marker.isBlocked())
        assertTrue(snapshotStore.hasPending())

        val pid = Process.myPid()
        sentinelFile(root).writeText("$SENTINEL_PREFIX:$runId:$pid\n")
        File(root, "ready.txt").writeText("$pid\n$runId\n")
        kotlinx.coroutines.runBlocking { kotlinx.coroutines.awaitCancellation() }
    }
    @Test
    fun markerSurvivesProcessDeath() {
        val base = baseContext()
        val runId = requiredRunId()
        val seedPid = requiredSeedPid()
        val root = testRoot(base)
        assertTrue(root.exists())
        verifySentinel(root, runId, seedPid)

        val context = StorageContext(base, root)
        val marker = RecoveryBlockStore.getInstance(context)
        assertTrue(marker.isBlocked())

        val snapshotStore = SettingsRecoverySnapshotStore(context)
        assertTrue(snapshotStore.hasPending())
    }
    @Test
    fun recoveryResumesAfterProcessRestart() {
        val base = baseContext()
        val runId = requiredRunId()
        val seedPid = requiredSeedPid()
        val root = testRoot(base)
        assertTrue(root.exists())
        verifySentinel(root, runId, seedPid)

        val context = StorageContext(base, root)
        val marker = RecoveryBlockStore.getInstance(context)
        assertTrue(marker.isBlocked())

        val snapshotStore = SettingsRecoverySnapshotStore(context)
        assertTrue(snapshotStore.hasPending())

        val snapshot = snapshotStore.readSnapshot().getOrThrow()!!

        val preferences = FirewallPreferences(context)
        runBlocking { preferences.setFirewallEnabled(false) }

        val realDependencies = ProductionRecoveryDependencies(context)
        val dependencies = object : RecoveryDependencies by realDependencies {
            override suspend fun recoverService(): Result<Unit> =
                Result.success(Unit)
        }
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)

        val result = runBlocking { coordinator.recoverIfNeeded() }
        assertTrue(result.isSuccess)

        val database = NetGateDatabase.getInstance(context)
        val actualAppRules = runBlocking { database.appNetworkRuleDao().getAllRulesOnce() }
        val actualWebsiteRules = runBlocking { database.websiteRuleDao().getAllRulesOnce() }
        val actualAdFilterLists = runBlocking { database.adFilterListDao().getAllFilterListsOnce() }
        assertEquals(snapshot.appRules, actualAppRules)
        assertEquals(snapshot.websiteRules, actualWebsiteRules)
        assertEquals(snapshot.adFilterLists, actualAdFilterLists)

        val restoredPreferences = runBlocking { preferences.exportRawSnapshot() }
        assertEquals(snapshot.preferences, restoredPreferences)

        database.close()

        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
    }
    @Test
    fun failedRecoveryKeepsMarkerActive() {
        val base = baseContext()
        val runId = requiredRunId()
        val seedPid = requiredSeedPid()
        val root = testRoot(base)
        assertTrue(root.exists())
        verifySentinel(root, runId, seedPid)

        val context = StorageContext(base, root)

        val snapshot = SettingsRecoverySnapshot(
            createdAtMillis = 1L,
            appRules = emptyList(),
            websiteRules = emptyList(),
            adFilterLists = emptyList(),
            preferences = emptyMap()
        )
        val snapshotStore = SettingsRecoverySnapshotStore(context)
        assertTrue(snapshotStore.writeSnapshot(snapshot).isSuccess)

        val marker = RecoveryBlockStore.getInstance(context)
        assertTrue(marker.activate().isSuccess)
        assertTrue(marker.isBlocked())

        File(root, "no-backup/netgate_settings_recovery_snapshot.json")
            .writeText("{not valid JSON", Charsets.UTF_8)

        val realDependencies = ProductionRecoveryDependencies(context)
        val dependencies = object : RecoveryDependencies by realDependencies {
            override suspend fun recoverService(): Result<Unit> =
                Result.success(Unit)
        }
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)

        val result = runBlocking { coordinator.recoverIfNeeded() }
        assertTrue(result.isFailure)
        assertTrue(marker.isBlocked())
        assertTrue(
            File(root, "no-backup/netgate_settings_recovery_snapshot.json").exists()
        )
        verifySentinel(root, runId, seedPid)
        assertTrue(File(root, "ready.txt").exists())
    }

    @Test
    fun cleanupProcessDeathRecoveryState() {
        val base = baseContext()
        val runId = requiredRunId()
        val seedPid = requiredSeedPid()
        val root = testRoot(base)
        assertTrue(root.exists())
        verifySentinel(root, runId, seedPid)
    }

    private class StorageContext(
        base: Context,
        private val root: File
    ) : ContextWrapper(base) {
        private val databases: File = File(root, "databases").apply { mkdirs() }

        override fun getApplicationContext(): Context = this

        override fun getNoBackupFilesDir(): File =
            File(root, "no-backup").apply { mkdirs() }

        override fun getFilesDir(): File =
            File(root, "files").apply { mkdirs() }

        override fun getDatabasePath(name: String?): File =
            File(databases, name ?: "netgate_rules.db")

        override fun openOrCreateDatabase(
            name: String?,
            mode: Int,
            factory: SQLiteDatabase.CursorFactory?
        ): SQLiteDatabase =
            SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name), factory)
    }
}
