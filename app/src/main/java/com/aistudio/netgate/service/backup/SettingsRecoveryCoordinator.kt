package com.aistudio.netgate.service.backup

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.room.withTransaction
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.RecoveryServiceBridge
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

internal interface RecoveryDependencies {
    fun isMarkerBlocked(): Boolean

    fun activateMarker(): Result<Unit>

    fun clearMarker(): Result<Unit>

    fun readSnapshot(): Result<SettingsRecoverySnapshot?>

    fun clearSnapshot()

    suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit>

    suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit>

    suspend fun recoverService(): Result<Unit>
}

internal class ProductionRecoveryDependencies(
    context: Context,
    private val databaseProvider: (Context) -> NetGateDatabase = {
        NetGateDatabase.getInstance(it)
    },
    private val preferencesProvider: (Context) -> FirewallPreferences = {
        FirewallPreferences(it)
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

    override fun clearSnapshot() = snapshotStore.clear()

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
                }

                val restoredApp = database.appNetworkRuleDao().getAllRulesOnce()
                val restoredWebsite = database.websiteRuleDao().getAllRulesOnce()
                val restoredFilters = database.adFilterListDao().getAllFilterListsOnce()
                require(restoredApp == snapshot.appRules) { "App rule restore verification failed" }
                require(restoredWebsite == snapshot.websiteRules) { "Website rule restore verification failed" }
                require(restoredFilters == snapshot.adFilterLists) { "Ad filter restore verification failed" }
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
                preferences.importRawSnapshot(snapshot.preferences)
                val restored = preferences.exportRawSnapshot()
                require(restored == snapshot.preferences) { "DataStore restore verification failed" }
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

    private val mutex = Mutex()

    suspend fun recoverIfNeeded(): Result<Unit> = mutex.withLock {
        if (!dependencies.isMarkerBlocked()) {
            return@withLock Result.success(Unit)
        }

        val snapshotResult = dependencies.readSnapshot()
        val snapshot = snapshotResult.getOrElse { throwable ->
            return@withLock failure(throwable)
        } ?: return@withLock Result.failure(
            IllegalStateException("Recovery marker is active but the snapshot is missing")
        )

        val activation = dependencies.activateMarker()
        if (activation.isFailure) {
            return@withLock failure(
                activation.exceptionOrNull() ?: IllegalStateException("Recovery marker activation failed")
            )
        }

        val roomResult = dependencies.restoreRoom(snapshot)
        if (roomResult.isFailure) {
            return@withLock failure(
                roomResult.exceptionOrNull() ?: IllegalStateException("Room restore failed")
            )
        }

        val dataStoreResult = dependencies.restoreDataStore(snapshot)
        if (dataStoreResult.isFailure) {
            return@withLock failure(
                dataStoreResult.exceptionOrNull() ?: IllegalStateException("DataStore restore failed")
            )
        }

        val serviceResult = dependencies.recoverService()
        if (serviceResult.isFailure) {
            return@withLock failure(
                serviceResult.exceptionOrNull() ?: IllegalStateException("Authorized service recovery failed")
            )
        }

        val clearMarker = dependencies.clearMarker()
        if (clearMarker.isFailure) {
            return@withLock failure(
                clearMarker.exceptionOrNull() ?: IllegalStateException("Recovery marker deletion failed")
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
