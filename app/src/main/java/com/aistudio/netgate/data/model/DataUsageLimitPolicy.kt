package com.aistudio.netgate.data.model

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure period/notification logic for [DataUsageLimitState].
 *
 * Period keys are derived from the wall clock, so a new day or month starts a new bucket without a
 * stored "reset" job: the first evaluation after the boundary calculates a different key, which also
 * makes [DataUsageLimitState.lastNotifiedPeriodKey] no longer match and re-arms the warning. The key
 * itself is persisted with the preference, so a reboot or process restart cannot re-notify a period
 * that was already warned.
 */
object DataUsageLimitPolicy {

    data class Evaluation(
        val periodKey: String,
        val usedBytes: Long,
        val limitBytes: Long,
        val fraction: Float,
        val isExceeded: Boolean,
        val shouldNotify: Boolean
    )

    fun periodKey(
        nowMillis: Long,
        period: DataUsageLimitPeriod,
        zone: TimeZone = TimeZone.getDefault()
    ): String {
        val calendar = Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        return when (period) {
            DataUsageLimitPeriod.DAILY -> String.format(
                java.util.Locale.US,
                "%04d-%02d-%02d",
                year,
                month,
                calendar.get(Calendar.DAY_OF_MONTH)
            )
            DataUsageLimitPeriod.MONTHLY -> String.format(
                java.util.Locale.US,
                "%04d-%02d",
                year,
                month
            )
        }
    }

    fun evaluate(
        state: DataUsageLimitState,
        usedBytes: Long,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault()
    ): Evaluation {
        val key = periodKey(nowMillis, state.period, zone)
        val used = usedBytes.coerceAtLeast(0L)
        val limit = state.limitBytes.coerceAtLeast(0L)
        val fraction = if (limit <= 0L) 0f else (used.toDouble() / limit.toDouble()).toFloat()
        val isExceeded = limit > 0L && used >= limit
        val shouldNotify = state.isConfigured &&
            isExceeded &&
            state.lastNotifiedPeriodKey != key
        return Evaluation(
            periodKey = key,
            usedBytes = used,
            limitBytes = limit,
            fraction = fraction,
            isExceeded = isExceeded,
            shouldNotify = shouldNotify
        )
    }
}
