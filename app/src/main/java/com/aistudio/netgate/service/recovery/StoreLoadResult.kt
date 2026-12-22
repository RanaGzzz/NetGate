package com.aistudio.netgate.service.recovery

/**
 * Outcome of loading the recovery governor store.
 *
 * This is separate from the durable [RecoveryGovernor.Snapshot].
 */
enum class StoreLoadOutcome {
    LOADED_V2,
    MIGRATED_V1,
    MISSING,
    CORRUPT,
    UNSUPPORTED_VERSION,
    MIGRATION_FAILED
}

data class StoreLoadResult(
    val outcome: StoreLoadOutcome,
    val snapshot: RecoveryGovernor.Snapshot?,
    val detail: String? = null
)