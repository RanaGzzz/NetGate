package com.aistudio.netgate.service

import com.aistudio.netgate.data.local.AdFilterListDao
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.model.AdFilterListStatus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates filter-list refreshes.
 *
 * Refresh work is serialized per list, retried with bounded exponential backoff, and cancelled
 * cooperatively. A failed refresh leaves the previous cache and sync timestamp untouched.
 */
class AdFilterListRefreshManager(
    private val dao: AdFilterListDao,
    private val download: suspend (AdFilterListEntity) -> Result<Int>,
    private val connectivityAvailable: () -> Boolean = { true },
    private val sleeper: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) },
    private val maxRetries: Int = 3,
    private val baseBackoffMs: Long = 1_000L,
    private val maxBackoffMs: Long = 30_000L
) {

    private val mutexes = ConcurrentHashMap<String, Mutex>()

    suspend fun refresh(listId: String): Result<Int> {
        val mutex = mutexes.getOrPut(listId) { Mutex() }
        return mutex.withLock {
            val list = dao.getAllFilterListsOnce().firstOrNull { it.id == listId }
                ?: return@withLock Result.failure(IllegalArgumentException("Unknown filter list: $listId"))

            val startedAt = System.currentTimeMillis()
            dao.updateRefreshStatus(
                id = list.id,
                status = AdFilterListStatus.REFRESHING.name,
                attemptAt = startedAt,
                error = null,
                retryCount = 0,
                nextRetryAtMs = 0L,
                backoffMs = 0L
            )

            if (!connectivityAvailable()) {
                val error = IOException("No network connection")
                dao.updateRefreshStatus(
                    id = list.id,
                    status = AdFilterListStatus.FAILED.name,
                    attemptAt = System.currentTimeMillis(),
                    error = sanitizeRefreshError(error),
                    retryCount = 0,
                    nextRetryAtMs = 0L,
                    backoffMs = 0L
                )
                return@withLock Result.failure(error)
            }

            var attempt = 0
            var lastError: Throwable? = null
            while (attempt <= maxRetries) {
                if (attempt > 0) {
                    val delayMs = (baseBackoffMs * (1L shl (attempt - 1))).coerceAtMost(maxBackoffMs)
                    dao.updateRefreshStatus(
                        id = list.id,
                        status = AdFilterListStatus.REFRESHING.name,
                        attemptAt = System.currentTimeMillis(),
                        error = sanitizeRefreshError(lastError),
                        retryCount = attempt,
                        nextRetryAtMs = System.currentTimeMillis() + delayMs,
                        backoffMs = delayMs
                    )
                    sleeper(delayMs)
                }

                val result = download(list)
                if (result.isSuccess) {
                    val domainCount = result.getOrThrow()
                    dao.updateSyncStats(list.id, domainCount, System.currentTimeMillis())
                    dao.updateRefreshStatus(
                        id = list.id,
                        status = AdFilterListStatus.SUCCESSFUL.name,
                        attemptAt = System.currentTimeMillis(),
                        error = null,
                        retryCount = 0,
                        nextRetryAtMs = 0L,
                        backoffMs = 0L
                    )
                    return@withLock Result.success(domainCount)
                }

                lastError = result.exceptionOrNull()
                attempt++
            }

            dao.updateRefreshStatus(
                id = list.id,
                status = AdFilterListStatus.FAILED.name,
                attemptAt = System.currentTimeMillis(),
                error = sanitizeRefreshError(lastError ?: IOException("Filter refresh failed")),
                retryCount = attempt,
                nextRetryAtMs = 0L,
                backoffMs = 0L
            )

            Result.failure(lastError ?: IOException("Filter refresh failed"))
        }
    }

    suspend fun refreshEnabled(): Result<Int> {
        val enabledLists = dao.getAllFilterListsOnce().filter { it.isEnabled }
        if (enabledLists.isEmpty()) return Result.success(0)

        var syncedCount = 0
        var lastError: Throwable? = null
        for (list in enabledLists) {
            refresh(list.id).onSuccess { syncedCount++ }.onFailure { lastError = it }
        }

        return if (syncedCount == 0 && lastError != null) {
            Result.failure(lastError!!)
        } else {
            Result.success(syncedCount)
        }
    }

    companion object {
        const val MAX_ERROR_LENGTH = 200

        fun sanitizeRefreshError(throwable: Throwable?): String? {
            if (throwable == null) return null
            val raw = throwable.message ?: throwable::class.simpleName ?: "Filter refresh failed"
            var sanitized = raw
            // Remove URLs and query strings.
            sanitized = sanitized.replace(Regex("https?://[^\\s]+"), "[url]")
            // Remove IP addresses.
            sanitized = sanitized.replace(Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b"), "[ip]")
            // Remove hostname-like tokens.
            sanitized = sanitized.replace(
                Regex("\\b[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]*[a-zA-Z0-9])?)+\\b"),
                "[host]"
            )
            if (sanitized.length > MAX_ERROR_LENGTH) {
                sanitized = sanitized.take(MAX_ERROR_LENGTH - 3) + "..."
            }
            val result = sanitized.trim()
            return result.ifBlank { throwable::class.simpleName ?: "Filter refresh failed" }
        }
    }
}
