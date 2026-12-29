package com.aistudio.netgate

import com.aistudio.netgate.service.LifetimeCounterFlushCoordinator
import com.aistudio.netgate.service.LifetimeCounterPersistence
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max

@OptIn(ExperimentalCoroutinesApi::class)
class LifetimeCounterFlushCoordinatorTest {

    private class FakePersistence : LifetimeCounterPersistence {
        val store = AtomicLong(0L)
        var readDelayMs = 0L
        var writeDelayMs = 0L
        var writeException: Throwable? = null
        var writeCommitThenThrow = false
        var readException: Throwable? = null
        val writeCount = AtomicInteger(0)
        val readCount = AtomicInteger(0)

        override suspend fun read(): Long {
            readCount.incrementAndGet()
            if (readDelayMs > 0) delay(readDelayMs)
            readException?.let { throw it }
            return store.get()
        }

        override suspend fun setAtLeast(target: Long): Long {
            writeCount.incrementAndGet()
            if (writeDelayMs > 0) delay(writeDelayMs)
            if (writeCommitThenThrow) {
                val committed = max(store.get(), target.coerceAtLeast(0L))
                store.set(committed)
                throw RuntimeException("commit then throw")
            }
            writeException?.let { throw it }
            val committed = max(store.get(), target.coerceAtLeast(0L))
            store.set(committed)
            return committed
        }
    }

    // 1
    @Test
    fun `successful initialization from persisted baseline`() = runTest {
        val fake = FakePersistence().apply { store.set(42L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(42L)
        assertTrue(coord.isSeeded)
        assertEquals(42L, coord.inMemoryTotal())
        assertEquals(42L, coord.persistedTotalValue())
    }

    // 2
    @Test
    fun `increment after initialization`() = runTest {
        val fake = FakePersistence().apply { store.set(10L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(10L)
        coord.increment()
        assertEquals(11L, coord.inMemoryTotal())
        assertEquals(10L, coord.persistedTotalValue())
    }

    // 3
    @Test
    fun `multiple increments before initialization`() = runTest {
        val fake = FakePersistence().apply { store.set(5L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        repeat(3) { coord.increment() }
        assertEquals(3L, coord.inMemoryTotal()) // baseline 0 + 3
        coord.seed(5L)
        assertEquals(8L, coord.inMemoryTotal()) // 5 + 3
    }

    // 4
    @Test
    fun `increment concurrent with initialization`() = runTest {
        val fake = FakePersistence().apply { store.set(100L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        val jobs = (1..50).map { async { coord.increment() } }
        coord.seed(100L)
        jobs.awaitAll()
        // all 50 increments preserved plus baseline
        assertTrue(coord.inMemoryTotal() >= 150L)
    }

    // 5
    @Test
    fun `initialization failure preserves increments`() = runTest {
        val fake = FakePersistence().apply { readException = RuntimeException("read fail") }
        val coord = LifetimeCounterFlushCoordinator(fake)
        repeat(4) { coord.increment() }
        val seeded = coord.ensureSeeded()
        assertFalse(seeded)
        assertFalse(coord.isSeeded)
        assertEquals(4L, coord.inMemoryTotal()) // increments preserved
    }

    // 6
    @Test
    fun `retry initialization after failure`() = runTest {
        val fake = FakePersistence().apply { store.set(7L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        fake.readException = RuntimeException("read fail")
        assertFalse(coord.ensureSeeded())
        fake.readException = null
        assertTrue(coord.ensureSeeded())
        assertTrue(coord.isSeeded)
        assertEquals(7L, coord.persistedTotalValue())
    }

    // 7
    @Test
    fun `successful absolute flush`() = runTest {
        val fake = FakePersistence().apply { store.set(10L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(10L)
        coord.increment()
        coord.increment()
        val r = coord.flush()
        assertTrue(r.isSuccess)
        assertEquals(12L, fake.store.get())
        assertEquals(12L, coord.persistedTotalValue())
    }

    // 8
    @Test
    fun `no-op flush when unchanged`() = runTest {
        val fake = FakePersistence().apply { store.set(5L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(5L)
        coord.flush()
        val countBefore = fake.writeCount.get()
        coord.flush()
        assertEquals(countBefore, fake.writeCount.get())
    }

    // 9
    @Test
    fun `failed write leaves persisted state unchanged`() = runTest {
        val fake = FakePersistence().apply { store.set(3L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(3L)
        coord.increment()
        fake.writeException = RuntimeException("write fail")
        val r = coord.flush()
        assertTrue(r.isFailure)
        assertEquals(3L, fake.store.get()) // unchanged
        assertEquals(3L, coord.persistedTotalValue())
    }

    // 10
    @Test
    fun `cancellation propagates`() = runTest {
        val fake = FakePersistence().apply { store.set(1L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(1L)
        coord.increment()
        fake.writeException = CancellationException("cancelled")
        var thrown: Throwable? = null
        try {
            coord.flush()
        } catch (t: Throwable) {
            thrown = t
        }
        assertTrue(thrown is CancellationException)
    }

    // 11
    @Test
    fun `retry after ordinary failure`() = runTest {
        val fake = FakePersistence().apply { store.set(2L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(2L)
        coord.increment()
        fake.writeException = RuntimeException("fail")
        assertTrue(coord.flush().isFailure)
        fake.writeException = null
        assertTrue(coord.flush().isSuccess)
        assertEquals(3L, fake.store.get())
    }

    // 12
    @Test
    fun `commit-then-throw recovery without double-counting`() = runTest {
        val fake = FakePersistence().apply { store.set(4L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(4L)
        coord.increment()
        coord.increment()
        fake.writeCommitThenThrow = true
        val r1 = coord.flush()
        assertTrue(r1.isFailure)
        // committed value should be 6
        assertEquals(6L, fake.store.get())
        fake.writeCommitThenThrow = false
        // retry converges
        assertTrue(coord.flush().isSuccess)
        assertEquals(6L, fake.store.get())
        assertEquals(6L, coord.persistedTotalValue())
    }

    // 13
    @Test
    fun `concurrent increments are not lost`() = runTest {
        val fake = FakePersistence().apply { store.set(0L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        val jobs = (1..100).map { async { coord.increment() } }
        jobs.awaitAll()
        assertEquals(100L, coord.inMemoryTotal())
    }

    // 14
    @Test
    fun `concurrent flushes serialize`() = runTest {
        val fake = FakePersistence().apply { store.set(0L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        repeat(10) { coord.increment() }
        val jobs = (1..5).map { async { coord.flush() } }
        val results = jobs.awaitAll()
        assertTrue(results.all { it.isSuccess })
        assertEquals(10L, fake.store.get())
    }

    // 15
    @Test
    fun `external higher-value write reconciliation`() = runTest {
        val fake = FakePersistence().apply { store.set(10L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(10L)
        coord.increment() // 11
        coord.reconcile(50L)
        assertEquals(50L, coord.persistedTotalValue())
        assertTrue(coord.inMemoryTotal() >= 50L)
    }

    // 16
    @Test
    fun `external lower-value restore does not lower in-memory state`() = runTest {
        val fake = FakePersistence().apply { store.set(100L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(100L)
        coord.increment() // 101
        coord.reconcile(10L)
        assertTrue(coord.inMemoryTotal() >= 101L)
        assertTrue(coord.persistedTotalValue() >= 100L)
    }

    // 17
    @Test
    fun `reconciliation racing with flush`() = runTest {
        val fake = FakePersistence().apply { store.set(0L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        coord.increment()
        val r1 = async { coord.flush() }
        val r2 = async { coord.reconcile(5L) }
        r1.await()
        r2.await()
        assertTrue(coord.persistedTotalValue() >= 5L)
        assertTrue(coord.inMemoryTotal() >= 5L)
    }

    // 18
    @Test
    fun `concurrent shutdown callers share completion`() = runTest {
        val fake = FakePersistence().apply { store.set(0L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        coord.increment()
        val r1 = async { coord.shutdownFlush() }
        val r2 = async { coord.shutdownFlush() }
        val res1 = r1.await()
        val res2 = r2.await()
        assertTrue(res1.isSuccess)
        assertTrue(res2.isSuccess)
        assertEquals(1L, fake.store.get())
    }

    // 19
    @Test
    fun `failed shutdown can be retried safely`() = runTest {
        val fake = FakePersistence().apply { store.set(0L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        coord.increment()
        fake.writeException = RuntimeException("fail")
        val r1 = coord.shutdownFlush()
        assertTrue(r1.isFailure)
        coord.resetShutdownForRetry()
        fake.writeException = null
        val r2 = coord.shutdownFlush()
        assertTrue(r2.isSuccess)
        assertEquals(1L, fake.store.get())
    }

    // 20
    @Test
    fun `shutdown timeout is never reported as success`() = runTest {
        val fake = FakePersistence().apply { store.set(0L); writeDelayMs = 10_000 }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        coord.increment()
        val r = withTimeoutOrNull(100) { coord.shutdownFlush() }
        // either null (timeout) or failure; never success
        if (r != null) {
            assertFalse(r.isSuccess)
        }
    }

    // 21
    @Test
    fun `increments during active flush included in subsequent flush`() = runTest {
        val fake = FakePersistence().apply { store.set(0L); writeDelayMs = 50 }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        coord.increment() // 1
        val flushJob = async { coord.flush() }
        delay(10)
        coord.increment() // 2, during flush
        flushJob.await()
        // first flush may or may not include 2; second flush must
        coord.flush()
        assertEquals(2L, fake.store.get())
    }

    // 22
    @Test
    fun `monotonicity across repeated failures and retries`() = runTest {
        val fake = FakePersistence().apply { store.set(5L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(5L)
        coord.increment()
        fake.writeException = RuntimeException("fail")
        coord.flush()
        // persisted stays 5
        assertEquals(5L, coord.persistedTotalValue())
        fake.writeException = null
        coord.flush()
        assertEquals(6L, coord.persistedTotalValue())
        // never decreased
        assertTrue(coord.persistedTotalValue() >= 5L)
    }

    // increment rejection during shutdown
    @Test
    fun `increment rejected after shutdown starts`() = runTest {
        val fake = FakePersistence().apply { store.set(0L) }
        val coord = LifetimeCounterFlushCoordinator(fake)
        coord.seed(0L)
        coord.shutdownFlush()
        assertFalse(coord.increment())
    }
}
