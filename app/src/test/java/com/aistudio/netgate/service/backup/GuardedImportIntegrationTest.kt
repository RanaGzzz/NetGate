package com.aistudio.netgate.service.backup

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.AppTimerEntity
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.VpnGuardProfileEntity
import com.aistudio.netgate.data.repository.FirewallRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/**
 * Real-storage tests for the guarded import boundary: the actual Room database, DataStore
 * preferences and file-backed marker/snapshot stores are used, with an isolated coordinator.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuardedImportIntegrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = NetGateDatabase.getInstance(context)
    private val firewallPrefs = FirewallPreferences(context)
    private val password = "testpassword".toCharArray()
    private val marker = RecoveryBlockStore.getInstance(context)
    private val snapshotStore = SettingsRecoverySnapshotStore(context)

    @Before
    fun setUp() = runBlocking {
        marker.clear()
        snapshotStore.clear()
        clearDatabase()
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:true"))
    }

    @After
    fun tearDown() = runBlocking {
        clearDatabase()
        marker.clear()
        snapshotStore.clear()
    }

    private suspend fun clearDatabase() {
        db.appNetworkRuleDao().clearAllRules()
        db.websiteRuleDao().clearAllRules()
        db.appTimerDao().clearAllTimers()
        val filterIds = db.adFilterListDao().getAllFilterListsOnce().map { it.id }
        if (filterIds.isNotEmpty()) {
            db.adFilterListDao().deleteFilterListsByIds(filterIds)
        }
        db.vpnGuardProfileDao().getAllProfilesOnce().forEach { profile ->
            db.vpnGuardProfileDao().deleteProfile(profile.id)
        }
    }

    private fun repository(): FirewallRepository = FirewallRepository(
        context = context,
        ruleDao = db.appNetworkRuleDao(),
        trafficUsageDao = db.appTrafficUsageDao(),
        websiteRuleDao = db.websiteRuleDao(),
        appTimerDao = db.appTimerDao(),
        adFilterListDao = db.adFilterListDao(),
        connectionHistoryDao = db.connectionHistoryDao(),
        preferences = firewallPrefs,
        vpnGuardProfileDao = db.vpnGuardProfileDao()
    )

    @Test
    fun `encrypted import releases the guard only after success`() = runBlocking {
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("original.pkg", true, false, 11L)))
        val exported = EncryptedBackupManager.export(context, password).getOrThrow()

        db.appNetworkRuleDao().clearAllRules()
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("stale.pkg", false, true, 22L)))

        val result = EncryptedBackupManager.import(context, exported, password)

        assertTrue(result.isSuccess)
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
        assertNull(snapshotStore.readSnapshot().getOrThrow())
        assertEquals(
            listOf("original.pkg"),
            db.appNetworkRuleDao().getAllRulesOnce().map { it.packageName }
        )
    }

    @Test
    fun `settings json import releases the guard only after success`() = runBlocking {
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("original.pkg", true, false, 11L)))
        val raw = repository().exportSettingsJson()

        db.appNetworkRuleDao().clearAllRules()
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("stale.pkg", false, true, 22L)))

        val result = repository().importSettingsJson(raw)

        assertTrue(result.isSuccess)
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
        assertEquals(
            listOf("original.pkg"),
            db.appNetworkRuleDao().getAllRulesOnce().map { it.packageName }
        )
    }

    @Test
    fun `failed encrypted import restores every touched store`() = runBlocking {
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("original.pkg", true, false, 11L)))
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:true"))
        val exported = EncryptedBackupManager.export(context, password).getOrThrow()

        db.appNetworkRuleDao().clearAllRules()
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("stale.pkg", false, true, 22L)))
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:false"))
        val preImportPreferences = firewallPrefs.exportRawSnapshot()

        EncryptedBackupManager.forceTransactionFailureForTest = true
        val result = try {
            EncryptedBackupManager.import(context, exported, password)
        } finally {
            EncryptedBackupManager.forceTransactionFailureForTest = false
        }

        assertTrue(result.isFailure)
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
        assertEquals(preImportPreferences, firewallPrefs.exportRawSnapshot())
        assertEquals(
            listOf("stale.pkg"),
            db.appNetworkRuleDao().getAllRulesOnce().map { it.packageName }
        )
    }

    @Test
    fun `interrupted import is recovered on the next start and retry is idempotent`() = runBlocking {
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("original.pkg", true, false, 11L)))
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:true"))

        val interrupted = SettingsRecoveryCoordinator(
            context,
            FailingRollbackDependencies(ProductionRecoveryDependencies(context))
        )
        val result = interrupted.runGuardedImport<Unit> {
            // Simulate the import having written some stores before the process died.
            db.appNetworkRuleDao().clearAllRules()
            db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("partial.pkg", false, true, 33L)))
            firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:false"))
            throw IllegalStateException("simulated process death")
        }

        assertTrue(result.isFailure)
        assertTrue(marker.isBlocked())
        assertTrue(snapshotStore.hasPending())

        // A new process starts with the same durable marker and snapshot.
        val recovered = SettingsRecoveryCoordinator(
            context,
            NoServiceRecoveryDependencies(ProductionRecoveryDependencies(context))
        )
        val recovery = recovered.recoverIfNeeded()

        assertTrue(recovery.isSuccess)
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
        assertEquals(
            listOf("original.pkg"),
            db.appNetworkRuleDao().getAllRulesOnce().map { it.packageName }
        )
        assertEquals("b:true", firewallPrefs.exportRawSnapshot()["is_firewall_enabled"])

        // A retry after success must stay a no-op success.
        assertTrue(recovered.recoverIfNeeded().isSuccess)
        assertFalse(marker.isBlocked())
    }

    @Test
    fun `rollback removes a preference key added by the failed import`() = runBlocking {
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:true"))
        val preImport = firewallPrefs.exportRawSnapshot()
        val coordinator = SettingsRecoveryCoordinator(
            context,
            RecordingDependencies(ProductionRecoveryDependencies(context))
        )

        val result = coordinator.runGuardedImport<Unit> {
            firewallPrefs.importRawSnapshot(
                mapOf(
                    "is_firewall_enabled" to "b:false",
                    "import_added_key" to "s:new-value"
                )
            )
            throw IllegalStateException("synthetic import failure")
        }

        assertTrue(result.isFailure)
        assertEquals(preImport, firewallPrefs.exportRawSnapshot())
        assertFalse(firewallPrefs.exportRawSnapshot().containsKey("import_added_key"))
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
    }

    @Test
    fun `rollback removes an advanced preference key added by the failed import`() = runBlocking {
        val advanced = AdvancedPreferences(context)
        val before = advanced.exportRawSnapshot()
        val coordinator = SettingsRecoveryCoordinator(
            context,
            RecordingDependencies(ProductionRecoveryDependencies(context))
        )

        val result = coordinator.runGuardedImport<Unit> {
            advanced.importRawSnapshot(mapOf("import_added_advanced_key" to "b:true"))
            throw IllegalStateException("synthetic import failure")
        }

        assertTrue(result.isFailure)
        assertEquals(before, advanced.exportRawSnapshot())
        assertFalse(advanced.exportRawSnapshot().containsKey("import_added_advanced_key"))
    }

    @Test
    fun `rollback restores a preference key removed and a value changed by the failed import`() = runBlocking {
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:true"))
        val preImport = firewallPrefs.exportRawSnapshot()
        val coordinator = SettingsRecoveryCoordinator(
            context,
            RecordingDependencies(ProductionRecoveryDependencies(context))
        )

        val result = coordinator.runGuardedImport<Unit> {
            // Authoritative replacement removes every other key and flips the firewall value.
            firewallPrefs.restoreRawSnapshot(mapOf("is_firewall_enabled" to "b:false"))
            throw IllegalStateException("synthetic import failure")
        }

        assertTrue(result.isFailure)
        assertEquals(preImport, firewallPrefs.exportRawSnapshot())
        assertFalse(marker.isBlocked())
    }

    @Test
    fun `partial room rollback fails and a later recovery completes it`() = runBlocking {
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("original.pkg", true, false, 11L)))
        val dependencies = RecordingDependencies(
            ProductionRecoveryDependencies(context),
            roomFailures = 1
        )
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)

        val result = coordinator.runGuardedImport<Unit> {
            db.appNetworkRuleDao().clearAllRules()
            db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("partial.pkg", false, true, 22L)))
            throw IllegalStateException("synthetic import failure")
        }

        assertTrue(result.isFailure)
        assertTrue(marker.isBlocked())
        assertTrue(snapshotStore.hasPending())

        val recovery = SettingsRecoveryCoordinator(
            context,
            RecordingDependencies(ProductionRecoveryDependencies(context))
        ).recoverIfNeeded()

        assertTrue(recovery.isSuccess)
        assertFalse(marker.isBlocked())
        assertEquals(
            listOf("original.pkg"),
            db.appNetworkRuleDao().getAllRulesOnce().map { it.packageName }
        )
    }

    @Test
    fun `partial dataStore rollback fails and a later recovery completes it`() = runBlocking {
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:true"))
        val preImport = firewallPrefs.exportRawSnapshot()
        val dependencies = RecordingDependencies(
            ProductionRecoveryDependencies(context),
            dataStoreFailures = 1
        )
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)

        val result = coordinator.runGuardedImport<Unit> {
            firewallPrefs.importRawSnapshot(mapOf("partial_key" to "s:partial"))
            throw IllegalStateException("synthetic import failure")
        }

        assertTrue(result.isFailure)
        assertTrue(marker.isBlocked())
        assertTrue(
            "the failed rollback leaves the imported key in place until the retry",
            firewallPrefs.exportRawSnapshot().containsKey("partial_key")
        )

        val recovery = SettingsRecoveryCoordinator(
            context,
            RecordingDependencies(ProductionRecoveryDependencies(context))
        ).recoverIfNeeded()

        assertTrue(recovery.isSuccess)
        assertFalse(marker.isBlocked())
        assertEquals(preImport, firewallPrefs.exportRawSnapshot())
    }

    @Test
    fun `conclusively failed marker activation does not block a later import`() = runBlocking {
        val temp = File(context.noBackupFilesDir, "netgate_recovery_block.tmp")
        temp.deleteRecursively()
        temp.mkdirs()
        File(temp, "child").writeText("x")
        val coordinator = SettingsRecoveryCoordinator(
            context,
            RecordingDependencies(ProductionRecoveryDependencies(context))
        )
        var mutated = false

        val first = coordinator.runGuardedImport {
            mutated = true
        }

        assertTrue(first.isFailure)
        assertFalse(mutated)
        assertFalse("no durable marker exists, so the memory block must not stick", marker.isBlocked())

        temp.deleteRecursively()

        val second = coordinator.runGuardedImport { }
        assertTrue(second.isSuccess)
        assertFalse(marker.isBlocked())
        assertFalse(snapshotStore.hasPending())
    }

    @Test
    fun `schema 1 recovery leaves timers and vpn profiles untouched`() = runBlocking {
        val timer = AppTimerEntity(
            packageName = "com.example.timer",
            blockWifiOnExpire = true,
            blockMobileDataOnExpire = false,
            durationMillis = 60_000L,
            expiresAtMillis = System.currentTimeMillis() + 60_000L
        )
        val profile = VpnGuardProfileEntity(
            id = "profile-1",
            name = "Profile",
            providerType = "CUSTOM_WIREGUARD",
            rawConfig = "config",
            endpointHost = "example.com",
            interfaceAddresses = "10.0.0.2/32",
            dnsServers = "1.1.1.1",
            mtu = 1280,
            routingMode = "WHOLE_SYSTEM",
            targetPackagesCsv = "",
            createdAt = 1L,
            lastConnectedAt = 2L
        )
        db.appTimerDao().upsertTimers(listOf(timer))
        db.vpnGuardProfileDao().upsertProfile(profile)

        val schemaOne = """
            {
              "format": "netgate_settings_recovery",
              "schemaVersion": 1,
              "createdAtMillis": 1,
              "appRules": [],
              "websiteRules": [],
              "adFilterLists": [],
              "preferences": {"is_firewall_enabled": "b:false"}
            }
        """.trimIndent()
        File(context.noBackupFilesDir, "netgate_settings_recovery_snapshot.json")
            .writeText(schemaOne)
        assertTrue(marker.activate().isSuccess)

        val recovery = SettingsRecoveryCoordinator(
            context,
            RecordingDependencies(ProductionRecoveryDependencies(context))
        ).recoverIfNeeded()

        assertTrue(recovery.isSuccess)
        assertFalse(marker.isBlocked())
        assertEquals(listOf(timer), db.appTimerDao().getAllTimersOnce())
        assertEquals(listOf(profile), db.vpnGuardProfileDao().getAllProfilesOnce())
        assertEquals("b:false", firewallPrefs.exportRawSnapshot()["is_firewall_enabled"])
    }

    @Test
    fun `rollback reconciles the service and reschedules timer alarms`() = runBlocking {
        val expiresAt = System.currentTimeMillis() + 120_000L
        db.appTimerDao().upsertTimers(
            listOf(
                AppTimerEntity(
                    packageName = "com.example.timer",
                    blockWifiOnExpire = true,
                    blockMobileDataOnExpire = false,
                    durationMillis = 120_000L,
                    expiresAtMillis = expiresAt
                )
            )
        )
        val dependencies = RecordingDependencies(ProductionRecoveryDependencies(context))
        val coordinator = SettingsRecoveryCoordinator(context, dependencies)

        val result = coordinator.runGuardedImport<Unit> {
            db.appTimerDao().clearAllTimers()
            throw IllegalStateException("synthetic import failure")
        }

        assertTrue(result.isFailure)
        assertEquals(1, dependencies.serviceReconciles)
        assertEquals(1, dependencies.timerReconciles)
        val alarms = shadowOf(
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ).scheduledAlarms
        assertTrue(
            "the restored timer must be armed again",
            alarms.any { it.triggerAtTime == expiresAt }
        )
    }

    @Test
    fun `a pending recovery blocks a new import`() = runBlocking {
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("original.pkg", true, false, 11L)))
        val raw = repository().exportSettingsJson()
        assertTrue(marker.activate().isSuccess)

        val result = repository().importSettingsJson(raw)

        assertTrue(result.isFailure)
        assertTrue(marker.isBlocked())
        db.appNetworkRuleDao().clearAllRules()
        db.appNetworkRuleDao().upsertRules(listOf(AppNetworkRuleEntity("original.pkg", true, false, 11L)))
    }

    /**
     * Real production dependencies with the service start replaced, so tests never launch the VPN
     * service and never wait for its recovery timeout. Rollback failures can be injected per store.
     */
    private class RecordingDependencies(
        private val real: RecoveryDependencies,
        private var roomFailures: Int = 0,
        private var dataStoreFailures: Int = 0
    ) : RecoveryDependencies by real {

        var serviceReconciles = 0
            private set
        var timerReconciles = 0
            private set

        override suspend fun recoverService(): Result<Unit> {
            serviceReconciles++
            return Result.success(Unit)
        }

        override suspend fun reconcileTimers(): Result<Unit> {
            timerReconciles++
            return real.reconcileTimers()
        }

        override suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            if (roomFailures > 0) {
                roomFailures--
                return Result.failure(IllegalStateException("synthetic room rollback failure"))
            }
            return real.restoreRoom(snapshot)
        }

        override suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> {
            if (dataStoreFailures > 0) {
                dataStoreFailures--
                return Result.failure(IllegalStateException("synthetic dataStore rollback failure"))
            }
            return real.restoreDataStore(snapshot)
        }
    }

    private class FailingRollbackDependencies(
        private val real: ProductionRecoveryDependencies
    ) : RecoveryDependencies by real {
        override suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> =
            Result.failure(IllegalStateException("synthetic rollback failure"))

        override suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> =
            Result.failure(IllegalStateException("synthetic rollback failure"))

        override suspend fun recoverService(): Result<Unit> = Result.success(Unit)
    }

    private class NoServiceRecoveryDependencies(
        private val real: ProductionRecoveryDependencies
    ) : RecoveryDependencies by real {
        override suspend fun recoverService(): Result<Unit> = Result.success(Unit)
    }

    
    @Test
    fun `concurrent preference update survives failed guarded import`() = runBlocking {
        marker.clear()
        snapshotStore.clear()
        clearDatabase()
        firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:true", "theme_mode" to "s:SYSTEM"))

        val coordinator = SettingsRecoveryCoordinator.getInstance(context)
        val importStarted = kotlinx.coroutines.CompletableDeferred<Unit>()
        var importResult: Result<Unit>? = null
        val importJob = launch(kotlinx.coroutines.Dispatchers.Default) {
            importResult = coordinator.runGuardedImport {
                importStarted.complete(Unit)
                firewallPrefs.importRawSnapshot(mapOf("is_firewall_enabled" to "b:false"))
                throw IllegalStateException("synthetic import failure")
            }
        }
        importStarted.await()

        val writerJob = async(kotlinx.coroutines.Dispatchers.Default) {
            firewallPrefs.setThemeMode(com.aistudio.netgate.data.model.ThemeMode.DARK)
        }

        importJob.join()
        writerJob.await()

        assertTrue(importResult!!.isFailure)
        val finalPrefs = firewallPrefs.exportRawSnapshot()
        assertEquals("b:true", finalPrefs["is_firewall_enabled"])
        assertEquals("s:DARK", finalPrefs["theme_mode"])
    }
}
