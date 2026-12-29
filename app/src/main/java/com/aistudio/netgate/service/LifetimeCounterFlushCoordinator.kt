package com.aistudio.netgate.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max

/**
 * Narrow persistence contract for the lifetime AdBlock counter.
 *
 * The coordinator depends only on this interface so it can be tested with a
 * controllable fake without touching DataStore.
 */
interface LifetimeCounterPersistence {
    /** Reads the currently persisted lifetime counter value. */
    suspend fun read(): Long

    /**
     * Monotonic absolute write. The committed value is max(current, target).
     * Negative targets are treated as 0. Returns the value actually committed.
     */
    suspend fun setAtLeast(target: Long): Long
}

/**
 * Durable coordinator for the lifetime AdBlock counter.
 *
 * The in-memory total is the single source of truth. DataStore is a durable
 * cache of it. Persistence writes are absolute (overwrite, not delta), so a
 * retry after an uncertain commit (timeout, cancellation, or a write that
 * commits and then throws) converges without double-counting.
 *
 * Increments are lock-free and never touch DataStore. Flushes are serialized
 * by a [Mutex]. External writes (backup/import/restore) are reconciled under
 * the same mutex.
 */
class LifetimeCounterFlushCoordinator(
    private val persistence: LifetimeCounterPersistence
) {

    // --- State ---

    /** All increments, pre-seed and post-seed. Lock-free. */
    private val increments = AtomicLong(0L)

    /** Persisted baseline once seeded; 0 before seeding. */
    private val baseline = AtomicLong(0L)

    /** Last value successfully persisted. */
    private val persistedTotal = AtomicLong(0L)

    /** Whether seeding completed successfully. */
    private val seeded = AtomicBoolean(false)

    /** Terminal shutdown flag. */
    private val shutdownStarted = AtomicBoolean(false)

    /** Serializes flush, seed, and reconciliation. */
    private val mutex = Mutex()

    /** Shared completion for concurrent shutdown callers. */
    private val shutdownDeferred = AtomicReference<CompletableDeferred<Result<Unit>>?>(null)

    // --- Constants ---

    private val seedTimeoutMs: Long = 2_000L
    private val shutdownTimeoutMs: Long = 2_000L
    private val retryBackoffMs: Long = 50L
    private val maxRetries: Int = 3

    // --- Public read-only state ---

    val isSeeded: Boolean get() = seeded.get()
    val isShutdownStarted: Boolean get() = shutdownStarted.get()

    fun inMemoryTotal(): Long = safeAdd(baseline.get(), increments.get())
    fun persistedTotalValue(): Long = persistedTotal.get()

    // --- Initialization ---

    /**
     * Seeds the coordinator from a persisted baseline.
     *
     * Increments that arrived before seeding are preserved because they live in
     * the separate [increments] counter, which is never reset.
     */
    suspend fun seed(persisted: Long) {
        mutex.withLock {
            val safePersisted = persisted.coerceAtLeast(0L)
            baseline.set(safePersisted)
            persistedTotal.set(max(persistedTotal.get(), safePersisted))
            seeded.set(true)
        }
    }

    /**
     * Ensures initialization succeeded. If not seeded, reads the persisted
     * value (with a timeout) and seeds. Returns true if seeded after the call.
     *
     * On failure or timeout, the coordinator stays unseeded and all increments
     * are preserved for a later retry.
     */
    suspend fun ensureSeeded(): Boolean {
        if (seeded.get()) return true
        return mutex.withLock {
            if (seeded.get()) return@withLock true
            val persisted = try {
                withTimeoutOrNull(seedTimeoutMs) { persistence.read() }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                return@withLock false
            } ?: return@withLock false
            val safePersisted = persisted.coerceAtLeast(0L)
            baseline.set(safePersisted)
            persistedTotal.set(max(persistedTotal.get(), safePersisted))
            seeded.set(true)
            true
        }
    }

    // --- Increment ---

    /**
     * Records one AdBlock event. Non-blocking, never touches DataStore.
     *
     * Returns false if shutdown has started and new work is rejected.
     */
    fun increment(): Boolean {
        if (shutdownStarted.get()) return false
        increments.incrementAndGet()
        return true
    }

    // --- Flush ---

    /**
     * Persists the current in-memory total if it exceeds the last persisted
     * value. No-op otherwise. Propagates [kotlinx.coroutines.CancellationException].
     */
    suspend fun flush(): Result<Unit> {
        if (!ensureSeeded()) {
            return Result.failure(IllegalStateException("initialization not complete"))
        }
        return mutex.withLock {
            val target = safeAdd(baseline.get(), increments.get())
            if (target <= persistedTotal.get()) {
                return@withLock Result.success(Unit)
            }
            val committed = try {
                persistence.setAtLeast(target)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                return@withLock Result.failure(e)
            }
            val newPersisted = max(persistedTotal.get(), committed.coerceAtLeast(0L))
            persistedTotal.set(newPersisted)
            Result.success(Unit)
        }
    }

    // --- External reconciliation ---

    /**
     * Reconciles an external DataStore change (backup/import/restore) with the
     * coordinator state. Never lowers either total. Preserves increments.
     */
    suspend fun reconcile(external: Long): Result<Unit> {
        val safeExternal = external.coerceAtLeast(0L)
        return mutex.withLock {
            if (!seeded.get()) {
                baseline.set(safeExternal)
                persistedTotal.set(max(persistedTotal.get(), safeExternal))
                seeded.set(true)
                return@withLock Result.success(Unit)
            }
            persistedTotal.set(max(persistedTotal.get(), safeExternal))
            baseline.set(max(baseline.get(), safeExternal))
            Result.success(Unit)
        }
    }

    // --- Shutdown ---

    /**
     * Shared shutdown completion. Concurrent callers await the same operation.
     * Bounded retries. Never reports success on timeout or failure.
     */
    suspend fun shutdownFlush(): Result<Unit> {
        val existing = shutdownDeferred.get()
        if (existing != null) {
            return awaitDeferred(existing)
        }
        val created = CompletableDeferred<Result<Unit>>()
        if (!shutdownDeferred.compareAndSet(null, created)) {
            return awaitDeferred(shutdownDeferred.get()!!)
        }
        shutdownStarted.set(true)
        var result: Result<Unit> = Result.failure(IllegalStateException("not run"))
        var attempt = 0
        while (attempt < maxRetries && !result.isSuccess) {
            result = try {
                withTimeoutOrNull(shutdownTimeoutMs) { flush() }
                    ?: Result.failure(java.util.concurrent.TimeoutException("shutdown flush timed out"))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            attempt++
            if (!result.isSuccess && attempt < maxRetries) {
                delay(retryBackoffMs)
            }
        }
        created.complete(result)
        return result
    }

    /**
     * Clears the shared shutdown deferred so a new retry can start after a
     * completed failure. Call only after the previous operation fully completed.
     */
    fun resetShutdownForRetry() {
        shutdownDeferred.set(null)
    }

    private suspend fun awaitDeferred(deferred: CompletableDeferred<Result<Unit>>): Result<Unit> {
        return withTimeoutOrNull(shutdownTimeoutMs) { deferred.await() }
            ?: Result.failure(java.util.concurrent.TimeoutException("shutdown flush timed out"))
    }

    // --- Helpers ---

    /**
     * Production adapter exposing [FirewallPreferences] through the persistence contract.
     * Reads the current persisted counter from the preferences flow.
     */
    class FirewallPreferencesLifetimeCounterPersistence(
        private val preferences: com.aistudio.netgate.data.local.FirewallPreferences
    ) : LifetimeCounterPersistence {
        override suspend fun read(): Long =
            preferences.preferencesFlow.first().lifetimeAdsBlockedCount

        override suspend fun setAtLeast(target: Long): Long =
            preferences.setLifetimeAdsBlockedCountAtLeast(target)
    }

    private fun safeAdd(a: Long, b: Long): Long {
        val sum = a + b
        if (b > 0 && sum < a) return Long.MAX_VALUE
        if (b < 0 && sum > a) return Long.MIN_VALUE
        return sum
    }
}
