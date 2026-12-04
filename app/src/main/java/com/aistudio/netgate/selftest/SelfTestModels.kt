package com.aistudio.netgate.selftest

/** Outcome of one self-test. */
enum class TestStatus { PASS, FAIL, WARN, SKIP, NOT_SUPPORTED, RUNNING }

/**
 * One check (finished or in flight).
 *
 * [description] is a short human-readable explanation shown in the UI; [recommendation] is shown
 * next to a failing or skipped check. [startedAtMs] is the wall-clock start time so the UI can
 * show when a check ran, not just how long it took.
 *
 * [detail] is optional and only ever holds generated text (stack traces, synthetic values or
 * counts), never a real domain, IP address or another app's package name.
 */
data class TestResult(
    val id: String,
    val group: String,
    val name: String,
    val status: TestStatus,
    val durationMs: Long,
    val message: String,
    val detail: String? = null,
    val description: String? = null,
    val recommendation: String? = null,
    val startedAtMs: Long = 0L
) {
    val isFailing: Boolean get() = status == TestStatus.FAIL || status == TestStatus.WARN
}

/** Result a check body returns; the runner stamps id, group, name and duration. */
data class TestOutcome(
    val status: TestStatus,
    val message: String,
    val detail: String? = null,
    val description: String? = null,
    val recommendation: String? = null
) {
    companion object {
        fun pass(message: String, detail: String? = null, description: String? = null) =
            TestOutcome(TestStatus.PASS, message, detail, description, null)

        fun fail(message: String, detail: String? = null, description: String? = null, recommendation: String? = null) =
            TestOutcome(TestStatus.FAIL, message, detail, description, recommendation)

        fun warn(message: String, detail: String? = null, description: String? = null, recommendation: String? = null) =
            TestOutcome(TestStatus.WARN, message, detail, description, recommendation)

        fun skip(message: String, detail: String? = null, description: String? = null, recommendation: String? = null) =
            TestOutcome(TestStatus.SKIP, message, detail, description, recommendation)

        fun notSupported(message: String, detail: String? = null, description: String? = null, recommendation: String? = null) =
            TestOutcome(TestStatus.NOT_SUPPORTED, message, detail, description, recommendation)

        fun running(message: String, description: String? = null) =
            TestOutcome(TestStatus.RUNNING, message, null, description, null)
    }
}

/** Status counts shown in the summary bar and the report. */
data class TestSummary(
    val pass: Int = 0,
    val fail: Int = 0,
    val warn: Int = 0,
    val skip: Int = 0,
    val notSupported: Int = 0,
    val running: Int = 0
) {
    val total: Int get() = pass + fail + warn + skip + notSupported + running

    companion object {
        fun of(results: List<TestResult>): TestSummary = TestSummary(
            pass = results.count { it.status == TestStatus.PASS },
            fail = results.count { it.status == TestStatus.FAIL },
            warn = results.count { it.status == TestStatus.WARN },
            skip = results.count { it.status == TestStatus.SKIP },
            notSupported = results.count { it.status == TestStatus.NOT_SUPPORTED },
            running = results.count { it.status == TestStatus.RUNNING }
        )
    }
}
