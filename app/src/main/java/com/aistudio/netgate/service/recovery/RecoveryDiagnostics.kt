package com.aistudio.netgate.service.recovery

import java.util.UUID

interface RecoveryDiagnostics {
    fun currentHealth(): FirewallHealthSnapshot
    fun recoveryHistory(limit: Int): List<RecoveryEvent>
    fun failureExplanation(attemptId: UUID?): String?
    fun networkTransitionHistory(limit: Int): List<NetworkTransitionEvent>
    fun recoveryEligibility(): RecoveryEligibility
    fun protectionAvailability(): ProtectionAvailability
}

data class FirewallHealthSnapshot(
    val serviceRunning: Boolean, val tunnelActive: Boolean, val enforcementActive: Boolean,
    val governorState: String, val failureCount: Int, val retryBudgetRemaining: Int,
    val lastFailureReason: String?, val foregroundPromotionBlocked: Boolean
)

data class RecoveryEvent(
    val eventId: UUID, val timestampMillis: Long, val eventType: String, val reasonCode: String,
    val failureCategory: String, val governorState: String, val failureCount: Int,
    val retryBudgetRemaining: Int, val nextEligibleRecoveryMillis: Long?,
    val serviceRunning: Boolean, val tunnelActive: Boolean, val enforcementActive: Boolean,
    val sessionId: UUID, val attemptId: UUID?, val outcome: String?
)

data class NetworkTransitionEvent(val timestampMillis: Long, val networkType: String, val transition: String)

data class RecoveryEligibility(val eligible: Boolean, val reasonCode: String, val nextEligibleMillis: Long?)

data class ProtectionAvailability(val available: Boolean, val reasonCode: String)
