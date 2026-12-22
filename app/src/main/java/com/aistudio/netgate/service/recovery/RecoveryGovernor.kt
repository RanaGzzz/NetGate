package com.aistudio.netgate.service.recovery

import java.util.UUID

class RecoveryGovernor(
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val windowMillis: Long = 60_000L,
    private val budgetCount: Int = 3,
    private val initialCooldownMillis: Long = 5 * 60 * 1000L,
    private val extendedCooldownMillis: Long = 15 * 60 * 1000L,
    private val maxProbes: Int = 2
) {
    enum class State { HEALTHY, RETRYING, COOLDOWN, PROBE_PENDING, MANUAL_RETRY_PENDING, RECOVERY_HOLD }

    data class FailureRecord(
        val attemptId: UUID,
        /** Unix epoch milliseconds from the injected clock (wall-clock). */
        val timestampMillis: Long,
        val reason: String,
        val evidence: TerminationEvidence? = null
    )

    data class Snapshot(
        val state: State,
        val failureRecords: List<FailureRecord>,
        /** Unix epoch milliseconds; absolute wall-clock deadline, not a duration. */
        val cooldownExpiryMillis: Long,
        val probeCount: Int,
        val finalizedAttemptIds: Set<UUID>,
        val foregroundPromotionBlocked: Boolean,
        /** Unix epoch milliseconds or null; never normalized for clock jumps. */
        val lastSuccessMillis: Long?,
        val lastFailureReason: String?,
        val previousSessionId: UUID? = null,
        val previousCleanStopSessionId: UUID? = null,
        val bootIdentity: String? = null,
        val attemptInProgress: Boolean = false,
        val currentAttemptId: UUID? = null,
        /** Unix epoch milliseconds or null; never normalized for clock jumps. */
        val attemptStartedMillis: Long? = null
    )

    private var state: State = State.HEALTHY
    private val failureRecords = mutableListOf<FailureRecord>()
    private var cooldownExpiryMillis: Long = 0L
    private var probeCount: Int = 0
    private val finalizedAttemptIds = mutableSetOf<UUID>()
    private var foregroundPromotionBlocked: Boolean = false
    private var lastSuccessMillis: Long? = null
    private var lastFailureReason: String? = null
    // Service lifecycle metadata owned by governor for self-contained snapshots
    private var previousSessionId: UUID? = null
    private var previousCleanStopSessionId: UUID? = null
    private var bootIdentity: String? = null
    private var attemptInProgress: Boolean = false
    private var currentAttemptId: UUID? = null
    private var attemptStartedMillis: Long? = null
    // Finalized attempt IDs with timestamps for safe pruning
    private val finalizedAttemptTimestamps = mutableMapOf<UUID, Long>()
    // Last observed wall clock for jump detection (in-memory only).
    private var lastObservedClockMillis: Long? = null

    fun state(): State = state
    fun snapshot(): Snapshot = Snapshot(state, failureRecords.toList(), cooldownExpiryMillis, probeCount, finalizedAttemptTimestamps.keys.toSet(), foregroundPromotionBlocked, lastSuccessMillis, lastFailureReason, previousSessionId, previousCleanStopSessionId, bootIdentity, attemptInProgress, currentAttemptId, attemptStartedMillis)
    fun restore(s: Snapshot) {
        state = s.state; failureRecords.clear(); failureRecords.addAll(s.failureRecords)
        cooldownExpiryMillis = s.cooldownExpiryMillis; probeCount = s.probeCount
        finalizedAttemptTimestamps.clear()
        for (id in s.finalizedAttemptIds) {
            finalizedAttemptTimestamps[id] = s.attemptStartedMillis ?: System.currentTimeMillis()
        }
        foregroundPromotionBlocked = s.foregroundPromotionBlocked
        lastSuccessMillis = s.lastSuccessMillis; lastFailureReason = s.lastFailureReason
        previousSessionId = s.previousSessionId
        previousCleanStopSessionId = s.previousCleanStopSessionId
        bootIdentity = s.bootIdentity
        attemptInProgress = s.attemptInProgress
        currentAttemptId = s.currentAttemptId
        attemptStartedMillis = s.attemptStartedMillis
    }

    fun recordFailure(attemptId: UUID, reason: String): Boolean {
        if (attemptId in finalizedAttemptTimestamps) return false
        val now = clock()
        val last = lastObservedClockMillis
        val jump = last != null && (now < last || now - last > windowMillis)
        pruneOld(now)
        if (!jump) pruneFinalizedIds(now)
        failureRecords.add(FailureRecord(attemptId, now, reason))
        finalizedAttemptTimestamps[attemptId] = now
        lastFailureReason = reason
        val recent = if (jump) failureRecords.size else failureRecords.count { now - it.timestampMillis < windowMillis }
        if (recent >= budgetCount) enterCooldown(now, true) else state = State.RETRYING
        return true
    }

    fun recordSuccess() {
        state = State.HEALTHY; lastSuccessMillis = clock(); lastFailureReason = null
    }

    fun isCooldownExpired(): Boolean = clock() >= cooldownExpiryMillis
    fun eligibleForProbe(): Boolean = state == State.COOLDOWN && isCooldownExpired()

    fun beginProbe(): Boolean {
        if (state != State.COOLDOWN || !isCooldownExpired()) return false
        if (probeCount >= maxProbes) return false
        state = State.PROBE_PENDING; return true
    }

    fun probeFailed() {
        if (state != State.PROBE_PENDING) return
        probeCount++
        if (probeCount >= maxProbes) state = State.MANUAL_RETRY_PENDING
        else { enterCooldown(clock(), false); state = State.COOLDOWN }
    }

    fun probeSucceeded() {
        if (state != State.PROBE_PENDING) return
        state = State.HEALTHY; probeCount = 0; lastSuccessMillis = clock(); lastFailureReason = null
    }

    fun manualRetry(): Boolean {
        if (state != State.MANUAL_RETRY_PENDING && state != State.COOLDOWN) return false
        state = State.RETRYING; return true
    }

    fun setRecoveryHold(blocked: Boolean) {
        if (blocked) state = State.RECOVERY_HOLD
        else if (state == State.RECOVERY_HOLD) state = State.HEALTHY
    }

    fun setForegroundPromotionBlocked(blocked: Boolean) { foregroundPromotionBlocked = blocked }
    fun setPreviousSessionId(id: UUID?) { previousSessionId = id }
    fun setPreviousCleanStopSessionId(id: UUID?) { previousCleanStopSessionId = id }
    fun setBootIdentity(id: String?) { bootIdentity = id }
    fun bootIdentity(): String? = bootIdentity
    fun setAttemptInProgress(inProgress: Boolean) { attemptInProgress = inProgress }
    fun setCurrentAttemptId(id: UUID?) { currentAttemptId = id }
    fun setAttemptStartedMillis(ms: Long?) { attemptStartedMillis = ms }
    fun isForegroundPromotionBlocked(): Boolean = foregroundPromotionBlocked

    fun failureCount(): Int {
        val now = clock()
        val last = lastObservedClockMillis
        val jump = last != null && (now < last || now - last > windowMillis)
        pruneOld(now)
        return if (jump) failureRecords.size else failureRecords.count { now - it.timestampMillis < windowMillis }
    }
    fun retryBudgetRemaining(): Int = (budgetCount - failureCount()).coerceAtLeast(0)
    fun nextEligibleRecoveryMillis(): Long? = when (state) {
        State.COOLDOWN -> cooldownExpiryMillis
        State.MANUAL_RETRY_PENDING -> null
        else -> 0L
    }

    private fun pruneOld(now: Long) {
        // Wall-clock rollback: future timestamps are retained (conservative).
        // Forward jumps beyond the window are treated as suspicious and do not
        // prune, so recovery budget is not silently granted.
        val last = lastObservedClockMillis
        val jump = last != null && (now < last || now - last > windowMillis)
        lastObservedClockMillis = now
        if (jump) return
        failureRecords.removeAll { rec ->
            val age = now - rec.timestampMillis
            age >= windowMillis && rec.timestampMillis <= now
        }
    }
    fun pruneFinalizedIds(now: Long = clock()) {
        val last = lastObservedClockMillis
        val jump = last != null && (now < last || now - last > windowMillis)
        if (jump) { lastObservedClockMillis = now; return }
        lastObservedClockMillis = now
        val cutoff = now - windowMillis - (5 * 60 * 1000L)
        val toRemove = finalizedAttemptTimestamps.filter { it.value < cutoff && it.value <= now }.keys
        for (id in toRemove) finalizedAttemptTimestamps.remove(id)
    }
    private fun enterCooldown(now: Long, initial: Boolean) {
        cooldownExpiryMillis = now + if (initial) initialCooldownMillis else extendedCooldownMillis
        state = State.COOLDOWN
    }
}
