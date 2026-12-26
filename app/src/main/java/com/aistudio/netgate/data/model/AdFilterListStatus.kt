package com.aistudio.netgate.data.model

enum class AdFilterListStatus {
    DISABLED,
    REFRESHING,
    SUCCESSFUL,
    FAILED,
    INVALID_CACHE,
    UNAVAILABLE
}

enum class AdFilterCacheIntegrityStatus {
    VALID,
    INVALID,
    MISSING,
    UNKNOWN
}

data class AdFilterListStatusReport(
    val listId: String,
    val title: String,
    val isEnabled: Boolean,
    val status: AdFilterListStatus,
    val cacheIntegrity: AdFilterCacheIntegrityStatus,
    val lastSuccessfulSyncAt: Long,
    val lastRefreshAttemptAt: Long,
    val lastRefreshError: String?,
    val retryCount: Int,
    val nextRetryAtMs: Long,
    val lastBackoffMs: Long
)

data class AdFilterListHealthSummary(
    val totalLists: Int,
    val enabledLists: Int,
    val disabledLists: Int,
    val healthyLists: Int,
    val refreshingLists: Int,
    val failedLists: Int,
    val invalidCacheLists: Int,
    val unavailableLists: Int,
    val lastSuccessfulSyncAt: Long
)