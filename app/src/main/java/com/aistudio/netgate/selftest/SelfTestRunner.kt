package com.aistudio.netgate.selftest

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout

/**
 * One named check. [active] marks checks that must only run when the user opted in.
 *
 * [timeoutMs] overrides [SelfTestRunner.DEFAULT_TIMEOUT_MS] for a check that legitimately needs a
 * longer budget than a single probe; a check cancelled by the default budget half-way through its
 * own work can leave service lifecycle work in flight behind it.
 */
class SelfTestCheck(
    val id: String,
    val group: String,
    val name: String,
    val active: Boolean = false,
    val timeoutMs: Long? = null,
    val body: suspend () -> TestOutcome
)

/**
 * Runs checks one at a time and emits a [TestResult] for each.
 *
 * Every check is wrapped in try/catch and [withTimeout], so a hanging engine, an exception or a
 * cancellation cannot take the caller down: the failure becomes a FAIL result carrying the stack
 * trace in [TestResult.detail]. Only genuine caller cancellation (the collecting coroutine is no
 * longer active) is rethrown.
 */
class SelfTestRunner(
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val elapsedMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val maxDetailChars: Int = DEFAULT_MAX_DETAIL_CHARS
) {

    fun run(checks: List<SelfTestCheck>): Flow<TestResult> = flow {
        for (check in checks) {
            val startedAt = elapsedMs()
            val wallStart = System.currentTimeMillis()
            val outcome = execute(check)
            emit(
                TestResult(
                    id = check.id,
                    group = check.group,
                    name = check.name,
                    status = outcome.status,
                    durationMs = (elapsedMs() - startedAt).coerceAtLeast(0L),
                    message = outcome.message,
                    detail = outcome.detail?.take(maxDetailChars),
                    description = outcome.description,
                    recommendation = outcome.recommendation,
                    startedAtMs = wallStart
                )
            )
        }
    }.flowOn(Dispatchers.Default)

    private suspend fun execute(check: SelfTestCheck): TestOutcome {
        val limit = check.timeoutMs ?: timeoutMs
        return try {
            withTimeout(limit) { check.body() }
        } catch (timeout: TimeoutCancellationException) {
            TestOutcome.fail("Timed out after $limit ms")
        } catch (cancel: CancellationException) {
            // A cancelled collector must stay cancelled; anything else that surfaces as a
            // CancellationException is treated as a failed check.
            if (!currentCoroutineContext().isActive) throw cancel
            TestOutcome.fail("Cancelled before it finished", cancel.stackTraceToString())
        } catch (error: Throwable) {
            TestOutcome.fail(
                message = "Failed: ${error::class.simpleName ?: "error"}",
                detail = error.stackTraceToString()
            )
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 8_000L
        const val DEFAULT_MAX_DETAIL_CHARS = 4_000
    }
}
