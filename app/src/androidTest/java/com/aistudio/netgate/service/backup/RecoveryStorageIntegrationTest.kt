package com.aistudio.netgate.service.backup

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RecoveryStorageIntegrationTest {

    private lateinit var root: File
    private lateinit var context: Context
    private lateinit var database: NetGateDatabase
    private lateinit var dataStoreFile: File
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>

    @Before
    fun setUp() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        root = File(base.cacheDir, "netgate-recovery-storage-${UUID.randomUUID()}").apply { mkdirs() }
        context = StorageContext(base, root)
        database = openDatabase()
        dataStoreFile = File(root, "datastore/netgate_preferences.preferences_pb")
        newDataStore()
    }

    @After
    fun tearDown() {
        runCatching { database.close() }
        closeDataStore()
        root.deleteRecursively()
    }

    @Test
    fun realRoomRestoreWritesFixtureRowsAndSurvivesReopeningDatabase() = runBlocking {
        val fixture = snapshot()

        val result = dependencies().restoreRoom(fixture)

        assertTrue(result.isSuccess)
        assertStoredRows(fixture)

        database.close()
        database = openDatabase()

        assertStoredRows(fixture)
    }

    @Test
    fun realDataStoreRestoreWritesPreferencesAndSurvivesReopeningFile() = runBlocking {
        val preferences = FirewallPreferences.withDataStore(context, dataStore)
        preferences.setFirewallEnabled(true)
        preferences.setShowSystemApps(false)
        val seeded = preferences.exportRawSnapshot()
        assertTrue(seeded.isNotEmpty())

        preferences.setFirewallEnabled(false)

        val result = dependencies().restoreDataStore(snapshot(preferences = seeded))

        assertTrue(result.isSuccess)
        assertEquals(seeded, preferences.exportRawSnapshot())

        closeDataStore()
        newDataStore()

        assertEquals(seeded, FirewallPreferences.withDataStore(context, dataStore).exportRawSnapshot())
    }

    @Test
    fun coordinatorSuccessRestoresRealStorageBeforeClearingMarker() = runBlocking {
        val preferences = FirewallPreferences.withDataStore(context, dataStore)
        preferences.setFirewallEnabled(true)
        val seeded = preferences.exportRawSnapshot()
        preferences.setFirewallEnabled(false)

        val fixture = snapshot(preferences = seeded)
        val snapshotStore = SettingsRecoverySnapshotStore(context)
        assertTrue(snapshotStore.writeSnapshot(fixture).isSuccess)
        val marker = RecoveryBlockStore.getInstance(context)
        assertTrue(marker.activate().isSuccess)
        assertTrue(marker.isBlocked())

        var serviceCalls = 0
        var markerActiveAtService = false
        var roomVerifiedAtService = false
        var preferencesVerifiedAtService = false
        val real = dependencies(preferences)
        val dependencies = object : RecoveryDependencies by real {
            override suspend fun recoverService(): Result<Unit> {
                serviceCalls++
                markerActiveAtService = marker.isBlocked()
                roomVerifiedAtService =
                    database.appNetworkRuleDao().getAllRulesOnce() == fixture.appRules
                preferencesVerifiedAtService = preferences.exportRawSnapshot() == seeded
                return Result.success(Unit)
            }
        }

        val result = SettingsRecoveryCoordinator(context, dependencies).recoverIfNeeded()

        assertTrue(result.isSuccess)
        assertEquals(1, serviceCalls)
        assertTrue(markerActiveAtService)
        assertTrue(roomVerifiedAtService)
        assertTrue(preferencesVerifiedAtService)
        assertStoredRows(fixture)
        assertEquals(seeded, preferences.exportRawSnapshot())
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
    }

    @Test
    fun roomFailurePreservesMarkerAndSnapshot() = runBlocking {
        val fixture = snapshot()
        val snapshotStore = SettingsRecoverySnapshotStore(context)
        assertTrue(snapshotStore.writeSnapshot(fixture).isSuccess)
        val marker = RecoveryBlockStore.getInstance(context)
        assertTrue(marker.activate().isSuccess)
        assertTrue(marker.isBlocked())

        database.close()

        var serviceCalls = 0
        val real = dependencies()
        val dependencies = object : RecoveryDependencies by real {
            override suspend fun recoverService(): Result<Unit> {
                serviceCalls++
                return Result.success(Unit)
            }
        }

        val result = SettingsRecoveryCoordinator(context, dependencies).recoverIfNeeded()

        assertTrue(result.isFailure)
        assertEquals(0, serviceCalls)
        assertTrue(marker.isBlocked())
        assertTrue(snapshotStore.hasPending())
    }

    @Test
    fun dataStoreFailurePreservesMarkerAndSnapshot() = runBlocking {
        val healthy = FirewallPreferences.withDataStore(context, dataStore)
        healthy.setFirewallEnabled(true)
        val fixture = snapshot(preferences = healthy.exportRawSnapshot())
        healthy.setFirewallEnabled(false)
        val snapshotStore = SettingsRecoverySnapshotStore(context)
        assertTrue(snapshotStore.writeSnapshot(fixture).isSuccess)
        val marker = RecoveryBlockStore.getInstance(context)
        assertTrue(marker.activate().isSuccess)
        assertTrue(marker.isBlocked())

        val blockingFile = File(root, "not-a-directory").apply { writeText("blocked") }
        val brokenFile = File(blockingFile, "preferences.preferences_pb")
        val brokenScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val brokenStore = PreferenceDataStoreFactory.create(
                scope = brokenScope,
                produceFile = { brokenFile }
            )
            var serviceCalls = 0
            val real = ProductionRecoveryDependencies(
                context,
                { database },
                { FirewallPreferences.withDataStore(context, brokenStore) }
            )
            val dependencies = object : RecoveryDependencies by real {
                override suspend fun recoverService(): Result<Unit> {
                    serviceCalls++
                    return Result.success(Unit)
                }
            }

            val result = SettingsRecoveryCoordinator(context, dependencies).recoverIfNeeded()

            assertTrue(result.isFailure)
            assertEquals(0, serviceCalls)
            assertTrue(marker.isBlocked())
            assertTrue(snapshotStore.hasPending())
        } finally {
            brokenScope.cancel()
        }
    }

    private fun openDatabase(): NetGateDatabase =
        Room.databaseBuilder(context, NetGateDatabase::class.java, DATABASE_NAME).build()

    private fun newDataStore() {
        dataStoreFile.parentFile?.mkdirs()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dataStoreFile }
        )
    }

    private fun closeDataStore() {
        runCatching { dataStoreScope.cancel() }
        runCatching { runBlocking { dataStoreScope.coroutineContext[Job]?.join() } }
    }

    private fun dependencies(
        preferences: FirewallPreferences = FirewallPreferences.withDataStore(context, dataStore)
    ): ProductionRecoveryDependencies = ProductionRecoveryDependencies(
        context,
        { database },
        { preferences }
    )

    private suspend fun assertStoredRows(fixture: SettingsRecoverySnapshot) {
        assertEquals(fixture.appRules, database.appNetworkRuleDao().getAllRulesOnce())
        assertEquals(fixture.websiteRules, database.websiteRuleDao().getAllRulesOnce())
        assertEquals(fixture.adFilterLists, database.adFilterListDao().getAllFilterListsOnce())
    }

    private fun snapshot(
        preferences: Map<String, String> = emptyMap()
    ) = SettingsRecoverySnapshot(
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
        preferences = preferences
    )

    private class StorageContext(base: Context, private val root: File) : ContextWrapper(base) {

        private val databases: File = File(root, "databases").apply { mkdirs() }

        override fun getApplicationContext(): Context = this

        override fun getNoBackupFilesDir(): File = File(root, "no-backup").apply { mkdirs() }

        override fun getFilesDir(): File = File(root, "files").apply { mkdirs() }

        override fun getDatabasePath(name: String?): File = File(databases, name ?: DATABASE_NAME)

        override fun openOrCreateDatabase(
            name: String?,
            mode: Int,
            factory: SQLiteDatabase.CursorFactory?
        ): SQLiteDatabase = SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name), factory)
    }

    private companion object {
        const val DATABASE_NAME = "recovery-integration-test.db"
    }
}
