package com.aistudio.netgate.service.backup

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.room.withTransaction
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.service.AppTimerScheduler
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.RecoveryServiceBridge
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * The recovery operations the coordinator needs, grouped in one internal seam.
 *
 * Production always uses [ProductionRecoveryDependencies]. The seam exists so tests can replace
 * every storage and service operation with isolated fakes.
 */
internal interface RecoveryDependencies {
    fun isMarkerBlocked(): Boolean

    fun activateMarker(): Result<Unit>

    fun clearMarker(): Result<Unit>

    fun readSnapshot(): Result<SettingsRecoverySnapshot?>

    fun writeSnapshot(snapshot: SettingsRecoverySnapshot): Result<Unit>

    fun clearSnapshot()

    suspend fun captureSnapshot(): Result<SettingsRecoverySnapshot>

    suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit>

    suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit>

    suspend fun recoverService(): Result<Unit>

    /** Reschedules timer alarms from the current database rows. Best effort. */
    suspend fun reconcileTimers(): Result<Unit> = Result.success(Unit)
}

/**
 * Production wiring: the exact marker store, snapshot store, database, preferences and service
 * that the coordinator used before the seam. Behaviour is unchanged.
 */
internal class ProductionRecoveryDependencies(
    context: Context,
    private val databaseProvider: (Context) -> NetGateDatabase = {
        NetGateDatabase.getInstance(it)
    },
    private val preferencesProvider: (Context) -> FirewallPreferences = {
        FirewallPreferences(it)
    },
    private val advancedPreferencesProvider: (Context) -> AdvancedPreferences = {
        AdvancedPreferences(it)
    },
    private val serviceRecoveryTimeoutMillis: Long = 30_000L
) : RecoveryDependencies {

    private val appContext = context.applicationContext
    private val markerStore = RecoveryBlockStore.getInstance(appContext)
    private val snapshotStore = SettingsRecoverySnapshotStore(appContext)

    override fun isMarkerBlocked(): Boolean = markerStore.isBlocked()

    override fun activateMarker(): Result<Unit> = markerStore.activate()

    override fun clearMarker(): Result<Unit> = markerStore.clear()

    override fun readSnapshot(): Result<SettingsRecoverySnapshot?> = snapshotStore.readSnapshot()

    override fun writeSnapshot(snapshot: SettingsRecoverySnapshot): Result<Unit> =
        snapshotStore.writeSnapshot(snapshot)

    override fun clearSnapshot() = snapshotStore.clear()

    override suspend fun captureSnapshot(): Result<SettingsRecoverySnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val database = databaseProvider(appContext)
                SettingsRecoverySnapshot(
                    createdAtMillis = System.currentTimeMillis(),
                    appRules = database.appNetworkRuleDao().getAllRulesOnce(),
                    websiteRules = database.websiteRuleDao().getAllRulesOnce(),
                    adFilterLists = database.adFilterListDao().getAllFilterListsOnce(),
                    customRules = database.adCustomRuleDao().getAllRulesOnce(),
                    familyPolicies = database.familyPolicyDao().getAllPoliciesOnce(),
                    preferences = preferencesProvider(appContext).exportRawSnapshot(),
                    timers = database.appTimerDao().getAllTimersOnce(),
                    vpnProfiles = database.vpnGuardProfileDao().getAllProfilesOnce(),
                    advancedPreferences = advancedPreferencesProvider(appContext).exportRawSnapshot()
                )
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
        }

    override suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> {
        val callerContext = coroutineContext
        return withContext(Dispatchers.IO) {
            runCatching {
                val database = databaseProvider(appContext)
                database.withTransaction {
                    database.appNetworkRuleDao().clearAllRules()
                    database.websiteRuleDao().clearAllRules()
                    val existingFilterIds = database.adFilterListDao().getAllFilterListsOnce().map { it.id }
                    if (existingFilterIds.isNotEmpty()) {
                        database.adFilterListDao().deleteFilterListsByIds(existingFilterIds)
                    }
                    if (snapshot.appRules.isNotEmpty()) {
                        database.appNetworkRuleDao().upsertRules(snapshot.appRules)
                    }
                    if (snapshot.websiteRules.isNotEmpty()) {
                        database.websiteRuleDao().upsertRules(snapshot.websiteRules)
                    }
                    if (snapshot.adFilterLists.isNotEmpty()) {
                        database.adFilterListDao().upsertFilterLists(snapshot.adFilterLists)
                    }
                    if (snapshot.includesCustomRules) {
                        database.adCustomRuleDao().clearAllRules()
                        if (snapshot.customRules.isNotEmpty()) {
                            database.adCustomRuleDao().upsertRules(snapshot.customRules)
                        }
                    }
                    if (snapshot.includesFamilyPolicies) {
                        database.familyPolicyDao().clearAllPolicies()
                        snapshot.familyPolicies.forEach { policy ->
                            database.familyPolicyDao().upsertPolicy(policy)
                        }
                    }
                    if (snapshot.includesExtendedStores) {
                        database.appTimerDao().clearAllTimers()
                        if (snapshot.timers.isNotEmpty()) {
                            database.appTimerDao().upsertTimers(snapshot.timers)
                        }
                        database.vpnGuardProfileDao().getAllProfilesOnce().forEach { profile ->
                            database.vpnGuardProfileDao().deleteProfile(profile.id)
                        }
                        snapshot.vpnProfiles.forEach { profile ->
                            database.vpnGuardProfileDao().upsertProfile(profile)
                        }
                    }
                }

                val restoredApp = database.appNetworkRuleDao().getAllRulesOnce()
                val restoredWebsite = database.websiteRuleDao().getAllRulesOnce()
                val restoredFilters = database.adFilterListDao().getAllFilterListsOnce()
                // Room does not guarantee row order without ORDER BY, so compare stable orders.
                require(restoredApp.sortedBy { it.packageName } == snapshot.appRules.sortedBy { it.packageName }) {
                    "App rule restore verification failed"
                }
                require(restoredWebsite.sortedBy { it.domain } == snapshot.websiteRules.sortedBy { it.domain }) {
                    "Website rule restore verification failed"
                }
                require(restoredFilters.sortedBy { it.id } == snapshot.adFilterLists.sortedBy { it.id }) {
                    "Ad filter restore verification failed"
                }
                if (snapshot.includesCustomRules) {
                    val restoredCustom = database.adCustomRuleDao().getAllRulesOnce()
                    require(restoredCustom.sortedBy { it.id } == snapshot.customRules.sortedBy { it.id }) {
                        "Custom AdBlock rule restore verification failed"
                    }
                }
                if (snapshot.includesFamilyPolicies) {
                    val restoredFamily = database.familyPolicyDao().getAllPoliciesOnce()
                    require(restoredFamily.sortedBy { it.profileId } == snapshot.familyPolicies.sortedBy { it.profileId }) {
                        "Family protection policy restore verification failed"
                    }
                }
                if (snapshot.includesExtendedStores) {
                    val restoredTimers = database.appTimerDao().getAllTimersOnce()
                    val restoredProfiles = database.vpnGuardProfileDao().getAllProfilesOnce()
                    require(restoredTimers.sortedBy { it.packageName } == snapshot.timers.sortedBy { it.packageName }) {
                        "App timer restore verification failed"
                    }
                    require(restoredProfiles.sortedBy { it.id } == snapshot.vpnProfiles.sortedBy { it.id }) {
                        "VPN profile restore verification failed"
                    }
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) {
                    try {
                        callerContext.ensureActive()
                    } catch (e: CancellationException) {
                        throw throwable
                    }
                }
            }
        }
    }

    override suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> {
        val callerContext = coroutineContext
        return withContext(Dispatchers.IO) {
            runCatching {
                val preferences = preferencesProvider(appContext)
                // Authoritative: keys added by the failed import must disappear, not survive a merge.
                preferences.restoreRawSnapshot(snapshot.preferences)
                val restored = preferences.exportRawSnapshot()
                require(restored == snapshot.preferences) { "DataStore restore verification failed" }

                val advanced = snapshot.advancedPreferences
                if (advanced != null) {
                    val advancedPreferences = advancedPreferencesProvider(appContext)
                    advancedPreferences.restoreRawSnapshot(advanced)
                    val restoredAdvanced = advancedPreferences.exportRawSnapshot()
                    require(restoredAdvanced == advanced) {
                        "Advanced DataStore restore verification failed"
                    }
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) {
                    try {
                        callerContext.ensureActive()
                    } catch (e: CancellationException) {
                        throw throwable
                    }
                }
            }
        }
    }

    override suspend fun reconcileTimers(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { AppTimerScheduler.scheduleNextAlarm(appContext) }
    }

    override suspend fun recoverService(): Result<Unit> {
        val authorization = RecoveryAuthorization.issue()
        val deferred = CompletableDeferred<Result<Unit>>()
        RecoveryServiceBridge.register(authorization, deferred)

        val intent = Intent(appContext, NetGateVpnService::class.java).apply {
            action = NetGateVpnService.ACTION_RECOVER_SETTINGS
            putExtra(NetGateVpnService.EXTRA_RECOVERY_REQUEST_ID, authorization.requestId.toString())
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                @Suppress("DEPRECATION")
                appContext.startService(intent)
            }
            withTimeoutOrNull(serviceRecoveryTimeoutMillis) { deferred.await() }
                ?: Result.failure(IllegalStateException("Authorized service recovery timed out"))
        } catch (cancellation: CancellationException) {
            // External cancellation must stay cancellation: never report it as a recovery failure.
            // withTimeoutOrNull already turns its own timeout into the null failure above.
            throw cancellation
        } catch (throwable: Throwable) {
            Result.failure(throwable)
        } finally {
            RecoveryServiceBridge.remove(authorization.requestId)
        }
    }
}

class SettingsRecoveryCoordinator internal constructor(
    context: Context,
    private val dependencies: RecoveryDependencies
) {

    internal val appContext: Context = context.applicationContext


    suspend fun recoverIfNeeded(): Result<Unit> = SettingsWriteLock.withLock {
        if (!dependencies.isMarkerBlocked()) {
            // A snapshot without a marker is not treated as completed recovery.
            return@withLock Result.success(Unit)
        }

        val snapshotResult = dependencies.readSnapshot()
        val snapshot = snapshotResult.getOrElse { throwable ->
            return@withLock Result.failure(throwable)
        } ?: return@withLock Result.failure(
            IllegalStateException("Recovery marker is active but the snapshot is missing")
        )

        val activation = RecoveryBlockStore.recoveryLock.withLock {
            dependencies.activateMarker()
        }
        if (activation.isFailure) {
            return@withLock Result.failure(
                activation.exceptionOrNull() ?: IllegalStateException("Recovery marker activation failed")
            )
        }

        val roomResult = dependencies.restoreRoom(snapshot)
        if (roomResult.isFailure) {
            return@withLock Result.failure(
                roomResult.exceptionOrNull() ?: IllegalStateException("Room restore failed")
            )
        }

        val dataStoreResult = dependencies.restoreDataStore(snapshot)
        if (dataStoreResult.isFailure) {
            return@withLock Result.failure(
                dataStoreResult.exceptionOrNull() ?: IllegalStateException("DataStore restore failed")
            )
        }

        val serviceResult = dependencies.recoverService()
        if (serviceResult.isFailure) {
            return@withLock Result.failure(
                serviceResult.exceptionOrNull() ?: IllegalStateException("Authorized service recovery failed")
            )
        }

        val clearMarker = RecoveryBlockStore.recoveryLock.withLock {
            dependencies.clearMarker()
        }
        if (clearMarker.isFailure) {
            return@withLock Result.failure(
                clearMarker.exceptionOrNull() ?: IllegalStateException("Recovery marker deletion failed")
            )
        }
        dependencies.clearSnapshot()

        Result.success(Unit)
    }

    /**
     * Runs one settings import behind the durable recovery guard.
     *
     * Sequence: capture the current state, persist and verify the snapshot, activate the recovery
     * marker, then run [block]. On success the marker is cleared and the snapshot is removed.
     * On failure the snapshot is restored; if restoration fails the marker stays active so the
     * next app start can retry the recovery. Cancellation is always rethrown after cleanup.
     *
     * Only one guarded import or recovery can run at a time: both share [mutex].
     *
     * Remaining race, deliberately not fixed here: [mutex] serializes only this coordinator's
     * imports and recoveries. Other writers (UI toggles, services) write the same DataStore without
     * it, so a write that lands between snapshot capture and an authoritative rollback is
     * overwritten by the restored snapshot. Serializing every writer would need a lock shared by
     * all of them, which is a larger change than this remediation.
     */
    suspend fun <T> runGuardedImport(block: suspend () -> T): Result<T> = SettingsWriteLock.withLock {
        if (dependencies.isMarkerBlocked()) {
            return@withLock failure(
                IllegalStateException(
                    "A settings recovery is pending; finish it before importing settings"
                )
            )
        }

        val snapshot = dependencies.captureSnapshot().getOrElse { throwable ->
            return@withLock failure(throwable)
        }

        val written = dependencies.writeSnapshot(snapshot)
        if (written.isFailure) {
            return@withLock failure(
                written.exceptionOrNull() ?: IllegalStateException("Recovery snapshot write failed")
            )
        }

        val persisted = dependencies.readSnapshot().getOrElse { throwable ->
            return@withLock failure(throwable)
        }
        if (persisted == null || persisted != snapshot) {
            // Nothing was mutated yet, so the pending snapshot can be dropped safely.
            dependencies.clearSnapshot()
            return@withLock failure(
                IllegalStateException("Recovery snapshot verification failed")
            )
        }

        val activation = RecoveryBlockStore.recoveryLock.withLock {
            dependencies.activateMarker()
        }
        if (activation.isFailure) {
            return@withLock failure(
                activation.exceptionOrNull() ?: IllegalStateException("Recovery marker activation failed")
            )
        }
        if (!dependencies.isMarkerBlocked()) {
            return@withLock failure(
                IllegalStateException("Recovery marker activation was not durable")
            )
        }

        val outcome = runCatching { block() }
        val blockFailure = outcome.exceptionOrNull()
        if (blockFailure == null) {
            val released = releaseGuard()
            if (released.isFailure) {
                return@withLock failure(
                    released.exceptionOrNull() ?: IllegalStateException("Recovery marker deletion failed")
                )
            }
            return@withLock Result.success(outcome.getOrThrow())
        }

        // Restore the durable pre-import state even when the caller was cancelled.
        val restored = withContext(NonCancellable) {
            dependencies.restoreRoom(snapshot).exceptionOrNull()?.let { roomFailure ->
                return@withContext Result.failure<Unit>(roomFailure)
            }
            dependencies.restoreDataStore(snapshot)
        }
        if (restored.isFailure) {
            return@withLock failure(
                IllegalStateException(
                    "Settings import failed and the rollback failed; recovery will retry on next start",
                    restored.exceptionOrNull() ?: blockFailure
                )
            )
        }

        val released = releaseGuard()
        if (released.isFailure) {
            return@withLock failure(
                IllegalStateException(
                    "Settings were restored but the recovery marker could not be cleared",
                    released.exceptionOrNull() ?: blockFailure
                )
            )
        }
        reconcileAfterRollback(snapshot)
        return@withLock failure(blockFailure)
    }

    /**
     * Best-effort reconciliation after a rollback: restore timer alarms from the restored rows and
     * ask the service to rebuild its tunnel from the restored settings. The settings are already
     * durable at this point, so a failed reconcile must not turn a repaired import into a failed
     * one; the next app start reloads the service anyway.
     */
    private suspend fun reconcileAfterRollback(snapshot: SettingsRecoverySnapshot) =
        withContext(NonCancellable) {
            if (snapshot.includesExtendedStores) {
                runCatching { dependencies.reconcileTimers() }
            }
            runCatching { dependencies.recoverService() }
            Unit
        }

    private suspend fun releaseGuard(): Result<Unit> = withContext(NonCancellable) {
        val cleared = RecoveryBlockStore.recoveryLock.withLock {
            dependencies.clearMarker()
        }
        if (cleared.isFailure) {
            return@withContext Result.failure(
                cleared.exceptionOrNull() ?: IllegalStateException("Recovery marker deletion failed")
            )
        }
        dependencies.clearSnapshot()
        Result.success(Unit)
    }

    private fun failure(throwable: Throwable): Result<Nothing> {
        if (throwable is CancellationException) throw throwable
        return Result.failure(throwable)
    }

    companion object {
        @Volatile
        private var instance: SettingsRecoveryCoordinator? = null

        fun getInstance(context: Context): SettingsRecoveryCoordinator {
            val appContext = context.applicationContext
            val existing = instance
            if (existing != null && existing.appContext === appContext) {
                return existing
            }
            synchronized(this) {
                val current = instance
                if (current != null && current.appContext === appContext) {
                    return current
                }
                val created = SettingsRecoveryCoordinator(
                    appContext,
                    ProductionRecoveryDependencies(appContext)
                )
                instance = created
                return created
            }
        }
    }
}
