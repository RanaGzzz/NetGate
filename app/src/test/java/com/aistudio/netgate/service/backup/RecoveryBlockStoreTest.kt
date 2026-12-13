package com.aistudio.netgate.service.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class RecoveryBlockStoreTest {

    private fun store(): RecoveryBlockStore =
        RecoveryBlockStore(ApplicationProvider.getApplicationContext())

    private fun directory(): File =
        ApplicationProvider.getApplicationContext<android.content.Context>().noBackupFilesDir

    private fun marker(): File = File(directory(), "netgate_recovery_block")
    private fun temp(): File = File(directory(), "netgate_recovery_block.tmp")

    @Test
    fun `confirmed absent marker is unblocked`() {
        marker().delete()
        temp().delete()
        val store = store()
        assertEquals(RecoveryBlockStore.State.UNBLOCKED, store.state())
        assertFalse(store.isBlocked())
    }

    @Test
    fun `activation persists marker and reports blocked`() {
        marker().delete()
        temp().delete()
        val store = store()

        assertTrue(store.activate().isSuccess)
        assertTrue(marker().exists())
        assertFalse(temp().exists())
        assertEquals(RecoveryBlockStore.State.BLOCKED, store.state())
        assertTrue(store.isBlocked())
    }

    @Test
    fun `clear removes marker and reports unblocked`() {
        marker().delete()
        temp().delete()
        val store = store()
        store.activate()

        assertTrue(store.clear().isSuccess)
        assertFalse(marker().exists())
        assertFalse(temp().exists())
        assertEquals(RecoveryBlockStore.State.UNBLOCKED, store.state())
        assertFalse(store.isBlocked())
    }

    @Test
    fun `corrupt marker is blocked`() {
        directory().mkdirs()
        marker().writeText("not-a-valid-marker")
        val store = store()

        assertEquals(RecoveryBlockStore.State.BLOCKED, store.state())
        assertTrue(store.isBlocked())
    }

    @Test
    fun `memory and file state use or semantics`() {
        marker().delete()
        val store = store()
        store.inMemoryBlocked.set(true)
        assertTrue(store.isBlocked())

        marker().writeText("blocked")
        store.inMemoryBlocked.set(false)
        assertTrue(store.isBlocked())
    }

    @Test
    fun `failed deletion leaves state blocked`() {
        directory().mkdirs()
        marker().mkdirs()
        File(marker(), "child").writeText("x")
        val store = store()

        assertTrue(store.clear().isFailure)
        assertTrue(store.isBlocked())
    }

    @Test
    fun `activation failure cleans temp file`() {
        marker().mkdirs()
        temp().delete()
        val store = store()

        assertTrue(store.activate().isFailure)
        assertFalse(temp().exists())
    }

    @Test
    fun `write failure with a conclusively absent marker clears the memory block`() {
        temp().mkdirs()
        File(temp(), "child").writeText("x")
        marker().delete()
        val store = store()

        assertTrue(store.activate().isFailure)
        assertFalse("no durable marker exists, so the memory block must not stick", store.inMemoryBlocked.get())
        assertFalse(store.isBlocked())
        temp().deleteRecursively()
    }

    @Test
    fun `a fresh store instance sees a durable marker from the file system`() {
        marker().delete()
        temp().delete()
        assertTrue(store().activate().isSuccess)

        // Not a real process death: a new instance starts with empty in-memory state.
        val fresh = store()
        assertFalse(fresh.inMemoryBlocked.get())
        assertTrue(fresh.isBlocked())
        assertTrue(fresh.clear().isSuccess)
        assertFalse(marker().exists())
    }

    @Test
    fun `clear when marker absent succeeds`() {
        marker().delete()
        temp().delete()
        val store = store()

        assertTrue(store.clear().isSuccess)
        assertEquals(RecoveryBlockStore.State.UNBLOCKED, store.state())
    }

    @Test
    fun `failed activation leaves in-memory blocked`() {
        marker().mkdirs()
        temp().delete()
        val store = store()
        store.inMemoryBlocked.set(false)

        assertTrue(store.activate().isFailure)
        assertTrue(store.inMemoryBlocked.get())
        assertTrue(store.isBlocked())
    }

    @Test
    fun `failed clear leaves in-memory blocked`() {
        directory().mkdirs()
        marker().mkdirs()
        File(marker(), "child").writeText("x")
        val store = store()
        store.inMemoryBlocked.set(false)

        assertTrue(store.clear().isFailure)
        assertTrue(store.inMemoryBlocked.get())
        assertTrue(store.isBlocked())
    }

    @Test
    fun `concurrent operations do not report unblocked during failed activation`() {
        marker().mkdirs()
        temp().delete()
        val store = store()
        val executor = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        val done = CountDownLatch(20)
        val sawUnblocked = java.util.concurrent.atomic.AtomicBoolean(false)

        repeat(20) {
            executor.submit {
                start.await()
                if (store.isBlocked() == false) {
                    sawUnblocked.set(true)
                }
                store.activate()
                done.countDown()
            }
        }

        start.countDown()
        assertTrue(done.await(10, TimeUnit.SECONDS))
        executor.shutdownNow()
        assertFalse(sawUnblocked.get())
        assertTrue(store.isBlocked())
    }

    @Test
    fun `repeated getInstance calls return same instance`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val first = RecoveryBlockStore.getInstance(context)
        val second = RecoveryBlockStore.getInstance(context)

        assertTrue(first === second)
    }

    @Test
    fun `getInstance unwraps context wrappers`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val wrapped = ContextWrapper(context)

        val first = RecoveryBlockStore.getInstance(context)
        val second = RecoveryBlockStore.getInstance(wrapped)

        assertTrue(first === second)
    }

    @Test
    fun `concurrent getInstance calls return one instance`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val executor = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        val done = CountDownLatch(32)
        val instances = java.util.concurrent.ConcurrentLinkedQueue<RecoveryBlockStore>()

        repeat(32) {
            executor.submit {
                start.await()
                instances.add(RecoveryBlockStore.getInstance(context))
                done.countDown()
            }
        }

        start.countDown()
        assertTrue(done.await(10, TimeUnit.SECONDS))
        executor.shutdownNow()
        assertEquals(1, instances.toSet().size)
    }
}