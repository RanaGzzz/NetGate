package com.aistudio.netgate.service

import android.content.Context
import com.aistudio.netgate.data.local.AdFilterListDao
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.model.AdFilterCacheIntegrityStatus
import com.aistudio.netgate.data.model.AdFilterListHealthSummary
import com.aistudio.netgate.data.model.AdFilterListStatus
import com.aistudio.netgate.data.model.AdFilterListStatusReport

object AdFilterListStatusReporter {

    suspend fun report(context: Context, dao: AdFilterListDao, listId: String): AdFilterListStatusReport? {
        val entity = dao.getAllFilterListsOnce().firstOrNull { it.id == listId }
            ?: return null
        return report(context, entity)
    }

    suspend fun reports(context: Context, dao: AdFilterListDao): List<AdFilterListStatusReport> {
        return dao.getAllFilterListsOnce().map { report(context, it) }
    }

    suspend fun healthSummary(context: Context, dao: AdFilterListDao): AdFilterListHealthSummary {
        val reports = reports(context, dao)
        return AdFilterListHealthSummary(
            totalLists = reports.size,
            enabledLists = reports.count { it.isEnabled },
            disabledLists = reports.count { it.status == AdFilterListStatus.DISABLED },
            healthyLists = reports.count { it.status == AdFilterListStatus.SUCCESSFUL },
            refreshingLists = reports.count { it.status == AdFilterListStatus.REFRESHING },
            failedLists = reports.count { it.status == AdFilterListStatus.FAILED },
            invalidCacheLists = reports.count { it.status == AdFilterListStatus.INVALID_CACHE },
            unavailableLists = reports.count { it.status == AdFilterListStatus.UNAVAILABLE },
            lastSuccessfulSyncAt = reports.maxOfOrNull { it.lastSuccessfulSyncAt } ?: 0L
        )
    }

    private fun report(context: Context, entity: AdFilterListEntity): AdFilterListStatusReport {
        val cacheIntegrity = cacheIntegrity(context, entity.id)
        val status = deriveStatus(entity, cacheIntegrity)
        return AdFilterListStatusReport(
            listId = entity.id,
            title = entity.title,
            isEnabled = entity.isEnabled,
            status = status,
            cacheIntegrity = cacheIntegrity,
            lastSuccessfulSyncAt = entity.lastSyncedAt,
            lastRefreshAttemptAt = entity.lastRefreshAttemptAt,
            lastRefreshError = entity.lastRefreshError,
            retryCount = entity.retryCount,
            nextRetryAtMs = entity.nextRetryAtMs,
            lastBackoffMs = entity.lastBackoffMs
        )
    }

    private fun deriveStatus(
        entity: AdFilterListEntity,
        cacheIntegrity: AdFilterCacheIntegrityStatus
    ): AdFilterListStatus {
        if (!entity.isEnabled) return AdFilterListStatus.DISABLED
        val persisted = runCatching { AdFilterListStatus.valueOf(entity.status) }
            .getOrDefault(AdFilterListStatus.UNAVAILABLE)
        if (persisted == AdFilterListStatus.REFRESHING) return AdFilterListStatus.REFRESHING
        if (!entity.lastRefreshError.isNullOrBlank()) return AdFilterListStatus.FAILED
        if (cacheIntegrity == AdFilterCacheIntegrityStatus.INVALID) return AdFilterListStatus.INVALID_CACHE
        if (cacheIntegrity == AdFilterCacheIntegrityStatus.MISSING) {
            return AdFilterListStatus.UNAVAILABLE
        }
        return AdFilterListStatus.SUCCESSFUL
    }

    private fun cacheIntegrity(context: Context, listId: String): AdFilterCacheIntegrityStatus {
        val cacheFile = AdBlockFilterEngine.getCacheFile(context, listId)
        if (!cacheFile.exists()) return AdFilterCacheIntegrityStatus.MISSING
        if (!AdBlockFilterEngine.validateCacheFile(cacheFile)) return AdFilterCacheIntegrityStatus.INVALID
        val hashFile = AdBlockFilterEngine.getCacheHashFile(context, listId)
        if (hashFile.exists() && hashFile.canRead()) {
            val expected = runCatching { hashFile.readText().trim() }.getOrDefault("")
            val actual = runCatching { AdBlockFilterEngine.sha256File(cacheFile) }.getOrDefault("")
            if (expected.isBlank() || actual.isBlank() || expected != actual) {
                return AdFilterCacheIntegrityStatus.INVALID
            }
        }
        return AdFilterCacheIntegrityStatus.VALID
    }
}