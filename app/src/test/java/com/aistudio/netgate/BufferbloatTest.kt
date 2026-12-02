package com.aistudio.netgate

import com.aistudio.netgate.data.network.BufferbloatEngine
import com.aistudio.netgate.data.network.BufferbloatGrade
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BufferbloatTest {

    @Test
    fun `grade thresholds follow the added latency`() {
        assertEquals(BufferbloatGrade.UNKNOWN, BufferbloatEngine.gradeFor(null))
        assertEquals(BufferbloatGrade.A, BufferbloatEngine.gradeFor(0))
        assertEquals(BufferbloatGrade.A, BufferbloatEngine.gradeFor(5))
        assertEquals(BufferbloatGrade.B, BufferbloatEngine.gradeFor(6))
        assertEquals(BufferbloatGrade.B, BufferbloatEngine.gradeFor(30))
        assertEquals(BufferbloatGrade.C, BufferbloatEngine.gradeFor(31))
        assertEquals(BufferbloatGrade.C, BufferbloatEngine.gradeFor(60))
        assertEquals(BufferbloatGrade.D, BufferbloatEngine.gradeFor(61))
        assertEquals(BufferbloatGrade.D, BufferbloatEngine.gradeFor(200))
        assertEquals(BufferbloatGrade.F, BufferbloatEngine.gradeFor(201))
    }

    @Test
    fun `median handles odd even and empty sample sets`() {
        assertEquals(null, BufferbloatEngine.median(emptyList()))
        assertEquals(14L, BufferbloatEngine.median(listOf(20L, 10L, 14L)))
        assertEquals(13L, BufferbloatEngine.median(listOf(16L, 10L, 14L, 12L)))
    }

    @Test
    fun `idle and loaded medians produce the increase and grade`() = runTest {
        val idle = ArrayDeque(listOf(10L, 12L, 14L, 16L))
        val loaded = ArrayDeque(listOf(70L, 72L, 74L, 76L))
        var underLoad = false
        val engine = BufferbloatEngine(
            latencySample = {
                if (underLoad) loaded.removeFirstOrNull() else idle.removeFirstOrNull()
            },
            loader = { onBytes ->
                underLoad = true
                onBytes(4096)
                awaitCancellation()
            },
            nowMs = { 0L }
        )

        val result = engine.run(idleSampleCount = 4, loadedSampleCount = 4, intervalMs = 10)

        assertTrue(result.isSuccess)
        assertEquals(13L, result.idleMedianMs)
        assertEquals(73L, result.loadedMedianMs)
        assertEquals(60L, result.increaseMs)
        assertEquals(BufferbloatGrade.C, result.grade)
        assertTrue(result.summary.contains("+60 ms"))
        assertEquals(4096L, result.downloadedBytes)
        assertFalse(result.limitations.isEmpty())
        assertTrue(result.limitations.any { it.contains("TCP") })
        assertTrue(result.limitations.any { it.contains("12 MB") })
    }

    @Test
    fun `no idle samples is reported as an error instead of a grade`() = runTest {
        var loaderRan = false
        val engine = BufferbloatEngine(
            latencySample = { null },
            loader = { loaderRan = true },
            nowMs = { 0L }
        )

        val result = engine.run(idleSampleCount = 3, loadedSampleCount = 3, intervalMs = 1)

        assertFalse(result.isSuccess)
        assertEquals(BufferbloatGrade.UNKNOWN, result.grade)
        assertTrue(result.error!!.contains("never answered"))
        assertFalse("no download starts without a baseline", loaderRan)
    }

    @Test
    fun `without loaded samples the grade is unknown but the run completes`() = runTest {
        var calls = 0
        val engine = BufferbloatEngine(
            latencySample = { calls++; if (calls <= 2) 10L else null },
            loader = { awaitCancellation() },
            nowMs = { 0L }
        )

        val result = engine.run(idleSampleCount = 2, loadedSampleCount = 2, intervalMs = 1)

        assertTrue(result.isSuccess)
        assertEquals(10L, result.idleMedianMs)
        assertEquals(null, result.loadedMedianMs)
        assertEquals(BufferbloatGrade.UNKNOWN, result.grade)
    }

    @Test
    fun `cancelling the test cancels the download`() = runTest {
        var loaderStarted = false
        var loaderCancelled = false
        val engine = BufferbloatEngine(
            latencySample = { 10L },
            loader = {
                try {
                    loaderStarted = true
                    awaitCancellation()
                } finally {
                    loaderCancelled = true
                }
            },
            nowMs = { 0L }
        )

        val job = launch { engine.run(idleSampleCount = 2, loadedSampleCount = 50, intervalMs = 10) }
        advanceTimeBy(1_500)
        runCurrent()
        assertTrue("the download is running while sampling", loaderStarted)

        job.cancelAndJoin()

        assertTrue("the loader coroutine was cancelled", loaderCancelled)
        assertTrue(job.isCancelled)
    }
}
