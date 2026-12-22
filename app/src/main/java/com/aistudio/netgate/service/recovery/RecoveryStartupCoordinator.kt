package com.aistudio.netgate.service.recovery

/**
 * Pure coordinator for recovery startup policy.
 *
 * It has no Android context, filesystem access, coroutines, service references,
 * or side effects. Callers perform all storage and service operations.
 */
object RecoveryStartupCoordinator {

    fun decide(
        loadOutcome: StoreLoadOutcome,
        installationState: InstallationState
    ): RecoveryStartupDecision {
        val freshInitAllowed = loadOutcome == StoreLoadOutcome.MISSING &&
            installationState == InstallationState.CONFIRMED_FRESH_LOCAL_STATE

        val loadFailed = loadOutcome == StoreLoadOutcome.CORRUPT ||
            loadOutcome == StoreLoadOutcome.UNSUPPORTED_VERSION ||
            loadOutcome == StoreLoadOutcome.MIGRATION_FAILED

        val missingUnsafe = loadOutcome == StoreLoadOutcome.MISSING && !freshInitAllowed

        val activateBlock = loadFailed || missingUnsafe

        val allowRestore = loadOutcome == StoreLoadOutcome.LOADED_V2 ||
            loadOutcome == StoreLoadOutcome.MIGRATED_V1

        val allowPersist = !loadFailed && !missingUnsafe

        val reason = when {
            loadFailed -> "load failed: $loadOutcome"
            missingUnsafe -> "missing state on non-fresh installation: $installationState"
            freshInitAllowed -> "confirmed fresh local state"
            allowRestore -> "loaded persisted state: $loadOutcome"
            else -> "no safe startup action: $loadOutcome / $installationState"
        }

        return RecoveryStartupDecision(
            allowSnapshotRestore = allowRestore,
            allowFreshInitialization = freshInitAllowed,
            activateRecoveryBlock = activateBlock,
            allowSessionPersistence = allowPersist,
            reason = reason
        )
    }
}