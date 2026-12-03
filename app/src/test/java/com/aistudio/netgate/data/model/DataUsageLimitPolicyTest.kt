package com.aistudio.netgate.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DataUsageLimitPolicyTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun time(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    @Test
    fun `daily key changes at midnight and monthly key changes at the month boundary`() {
        assertEquals("2026-12-03", DataUsageLimitPolicy.periodKey(time(2026, 12, 3), DataUsageLimitPeriod.DAILY, utc))
        assertEquals("2026-12-04", DataUsageLimitPolicy.periodKey(time(2026, 12, 4), DataUsageLimitPeriod.DAILY, utc))
        assertEquals("2026-12", DataUsageLimitPolicy.periodKey(time(2026, 12, 31), DataUsageLimitPeriod.MONTHLY, utc))
        assertEquals("2027-01", DataUsageLimitPolicy.periodKey(time(2027, 1, 1), DataUsageLimitPeriod.MONTHLY, utc))
    }

    @Test
    fun `below the cap does not notify`() {
        val state = DataUsageLimitState(isEnabled = true, limitBytes = 1_000L)
        val result = DataUsageLimitPolicy.evaluate(state, usedBytes = 999L, nowMillis = time(2026, 12, 3), zone = utc)
        assertFalse(result.isExceeded)
        assertFalse(result.shouldNotify)
    }

    @Test
    fun `reaching the cap notifies once per period`() {
        val state = DataUsageLimitState(isEnabled = true, limitBytes = 1_000L)
        val first = DataUsageLimitPolicy.evaluate(state, usedBytes = 1_000L, nowMillis = time(2026, 12, 3), zone = utc)
        assertTrue(first.isExceeded)
        assertTrue(first.shouldNotify)

        val warned = state.copy(lastNotifiedPeriodKey = first.periodKey)
        val again = DataUsageLimitPolicy.evaluate(warned, usedBytes = 2_000L, nowMillis = time(2026, 12, 3), zone = utc)
        assertTrue(again.isExceeded)
        assertFalse("already warned this period", again.shouldNotify)
    }

    @Test
    fun `a new period re-arms the warning`() {
        val state = DataUsageLimitState(
            isEnabled = true,
            limitBytes = 1_000L,
            lastNotifiedPeriodKey = "2026-12-03"
        )
        val nextDay = DataUsageLimitPolicy.evaluate(
            state,
            usedBytes = 1_000L,
            nowMillis = time(2026, 12, 4),
            zone = utc
        )
        assertTrue(nextDay.shouldNotify)
    }

    @Test
    fun `disabled or unconfigured limits never notify`() {
        val disabled = DataUsageLimitState(isEnabled = false, limitBytes = 1_000L)
        val noLimit = DataUsageLimitState(isEnabled = true, limitBytes = 0L)
        assertFalse(DataUsageLimitPolicy.evaluate(disabled, 5_000L, time(2026, 12, 3), utc).shouldNotify)
        assertFalse(DataUsageLimitPolicy.evaluate(noLimit, 5_000L, time(2026, 12, 3), utc).shouldNotify)
    }
}
