package com.aistudio.netgate.service.recovery

/**
 * Pure decision describing how startup may use a loaded recovery snapshot.
 *
 * This model has no side effects and performs no storage or service operations.
 */
data class RecoveryStartupDecision(
    val allowSnapshotRestore: Boolean,
    val allowFreshInitialization: Boolean,
    val activateRecoveryBlock: Boolean,
    val allowSessionPersistence: Boolean,
    val reason: String
)