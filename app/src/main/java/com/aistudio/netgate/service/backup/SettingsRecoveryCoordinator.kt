package com.aistudio.netgate.service.backup

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.room.withTransaction
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.RecoveryServiceBridge
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class SettingsRecoveryCoordinator private constructor(private val context: Context) {

    internal val appContext = context.applicationContext
    private val mutex = Mutex()
    private val markerStore = RecoveryBlockStore.getInstance(appContext)
    private val snapshotStore = SettingsRecoverySnapshotStore(appContext)

    suspend fun recoverIfNeeded(): Result<Unit> = mutex.withLock {
        if (!markerStore.isBlocked()) {
            // A snapshot without a marker is not treated as completed recovery.
            return@withLock Result.success(Unit)
        }

        val snapshotResult = snapshotStore.readSnapshot()
        val snapshot = snapshotResult.getOrElse { throwable ->
            return@withLock Result.failure(throwable)
        } ?: return@withLock Result.failure(
            IllegalStateException("Recovery marker is active but the snapshot is missing")
        )

        val activation = markerStore.activate()
        if (activation.isFailure) {
            return@withLock Result.failure(
                activation.exceptionOrNull() ?: IllegalStateException("Recovery marker activation failed")
            )
        }

        val roomResult = restoreRoom(snapshot)
        if (roomResult.isFailure) {
            return@withLock Result.failure(
                roomResult.exceptionOrNull() ?: IllegalStateException("Room restore failed")
            )
        }

        val dataStoreResult = restoreDataStore(snapshot)
        if (dataStoreResult.isFailure) {
            return@withLock Result.failure(
                dataStoreResult.exceptionOrNull() ?: IllegalStateException("DataStore restore failed")
            )
        }

        val serviceResult = recoverService()
        if (serviceResult.isFailure) {
            return@withLock Result.failure(
                serviceResult.exceptionOrNull() ?: IllegalStateException("Authorized service recovery failed")
            )
        }

        val clearMarker = markerStore.clear()
        if (clearMarker.isFailure) {
            return@withLock Result.failure(
                clearMarker.exceptionOrNull() ?: IllegalStateException("Recovery marker deletion failed")
            )
        }
        snapshotStore.clear()

        Result.success(Unit)
    }

    private suspend fun restoreRoom(snapshot: SettingsRecoverySnapshot): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val database = NetGateDatabase.getInstance(appContext)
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
            }
        }

    private suspend fun restoreDataStore(snapshot: SettingsRecoverySnapshot): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val preferences = FirewallPreferences(appContext)
                preferences.importRawSnapshot(snapshot.preferences)
                val restored = preferences.exportRawSnapshot()
                require(restored == snapshot.preferences) { "DataStore restore verification failed" }
            }
        }

    private suspend fun recoverService(): Result<Unit> {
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
            withTimeoutOrNull(30_000L) { deferred.await() }
                ?: Result.failure(IllegalStateException("Authorized service recovery timed out"))
        } catch (throwable: Throwable) {
            Result.failure(throwable)
        } finally {
            RecoveryServiceBridge.remove(authorization.requestId)
        }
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
                val created = SettingsRecoveryCoordinator(appContext)
                instance = created
                return created
            }
        }
    }
}