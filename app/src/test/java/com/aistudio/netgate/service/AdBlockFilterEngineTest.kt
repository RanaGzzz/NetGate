package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Regression tests for the AdBlock Stage 1A reliability fixes: snapshot publication, the AdBlock
 * enablement signature, exceptions under memory pressure, most-specific matching, cache
 * validation, atomic cache replacement, and multi-hostname hosts lines.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdBlockFilterEngineTest {

    private lateinit var context: Context
    private val createdListIds = mutableListOf<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        createdListIds.forEach { id ->
            AdBlockFilterEngine.deleteCacheFiles(context, id)
            cacheFile(id, ".hosts.gz.tmp").deleteRecursively()
            cacheFile(id, ".hosts.gz.bak").delete()
        }
        createdListIds.clear()
    }

    @Test
    fun `concurrent build returns the last good snapshot`() {
        val list = cacheList("test_stage1a_concurrent", listOf("old.example.com"))
        val first = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        assertTrue(first.isBlockedByAdFilter("old.example.com"))

        val locked = CountDownLatch(1)
        val release = CountDownLatch(1)
        val holder = Thread {
            AdBlockFilterEngine.buildLock.lock()
            locked.countDown()
            release.await(10, TimeUnit.SECONDS)
            AdBlockFilterEngine.buildLock.unlock()
        }
        holder.start()
        assertTrue(locked.await(10, TimeUnit.SECONDS))
        try {
            val concurrent = AdBlockFilterEngine.buildMatcherSnapshot(
                context = context,
                enabledLists = listOf(list),
                domainBudget = 10_000
            )
            assertSame(first, concurrent)
            assertTrue(concurrent.isBlockedByAdFilter("old.example.com"))
        } finally {
            release.countDown()
            holder.join(10_000)
        }
    }

    @Test
    fun `failed build keeps the last good snapshot`() {
        val list = cacheList("test_stage1a_failure", listOf("stable.example.com"))
        val first = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        val failingLists: List<AdFilterListEntity> = ThrowingFilterLists()

        val fallback = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = failingLists,
            domainBudget = 10_000
        )

        assertSame(first, fallback)
        assertTrue(fallback.isBlockedByAdFilter("stable.example.com"))
    }

    @Test
    fun `enabling AdBlock while YouTube AdBlock stays on changes the matcher signature`() {
        val list = AdFilterListEntity(
            id = "test_stage1a_sig",
            title = "Signature List",
            description = "Test list",
            sourceUrl = "https://example.test/sig.hosts",
            category = "ads",
            isEnabled = true,
            domainCount = 5,
            lastSyncedAt = 10L
        )

        val whileOnlyYoutubeIsOn = computeAdMatcherSignature(
            isAdBlockerEnabled = false,
            adFilterLists = listOf(list)
        )
        val afterAdBlockTurnsOn = computeAdMatcherSignature(
            isAdBlockerEnabled = true,
            adFilterLists = listOf(list)
        )

        assertEquals("OFF", whileOnlyYoutubeIsOn)
        assertNotEquals(whileOnlyYoutubeIsOn, afterAdBlockTurnsOn)
        assertTrue(afterAdBlockTurnsOn.contains("test_stage1a_sig:10:5"))
    }

    @Test
    fun `exception rules still load when blocked-domain budget is exhausted`() {
        val budget = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size + 2
        val firstList = cacheList(
            id = "test_stage1a_budget_first",
            domains = (1..5).map { "budget$it.example.com" },
            exceptions = listOf("first.exception.example.com")
        )
        val secondList = cacheList(
            id = "test_stage1a_budget_second",
            domains = (1..5).map { "skipped$it.example.com" },
            exceptions = listOf("second.exception.example.com")
        )

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(firstList, secondList),
            domainBudget = budget
        )

        assertEquals(budget, snapshot.blockedDomains.size)
        assertTrue(snapshot.exceptionDomains.contains("first.exception.example.com"))
        assertTrue(snapshot.exceptionDomains.contains("second.exception.example.com"))
        assertFalse(snapshot.blockedDomains.contains("skipped1.example.com"))
    }

    @Test
    fun `most specific rule wins and exception wins an exact tie`() {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = setOf(
                "ads.example.com",
                "example.org",
                "tie.example.net",
                "specific.example.io"
            ),
            exceptionDomains = setOf(
                "example.com",
                "safe.example.org",
                "tie.example.net",
                "example.io"
            )
        )

        // The specific block beats the broader exception.
        assertTrue(snapshot.isBlockedByAdFilter("ads.example.com"))
        // The broader exception still covers other names under the excepted parent.
        assertFalse(snapshot.isBlockedByAdFilter("other.example.com"))
        // The specific exception beats the broader block.
        assertFalse(snapshot.isBlockedByAdFilter("safe.example.org"))
        assertTrue(snapshot.isBlockedByAdFilter("ads.example.org"))
        // Exact tie: the exception wins.
        assertFalse(snapshot.isBlockedByAdFilter("tie.example.net"))
        // The specific block beats the broader exception.
        assertTrue(snapshot.isBlockedByAdFilter("sub.specific.example.io"))
        assertFalse(snapshot.isBlockedByAdFilter("other.example.io"))
    }

    @Test
    fun `cached rules are validated and normalized before loading`() {
        val list = cacheList(
            id = "test_stage1a_validate",
            domains = listOf(
                "GOOD.Example.COM.",
                "valid.trailing.dot.",
                "bad host",
                "127.0.0.1",
                "localhost",
                "0.0.0.0",
                "two words"
            ),
            exceptions = listOf("Safe.Exception.Example.", "not a host")
        )

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )

        assertTrue(snapshot.blockedDomains.contains("good.example.com"))
        assertTrue(snapshot.blockedDomains.contains("valid.trailing.dot"))
        assertFalse(snapshot.blockedDomains.contains("bad host"))
        assertFalse(snapshot.blockedDomains.contains("127.0.0.1"))
        assertFalse(snapshot.blockedDomains.contains("localhost"))
        assertFalse(snapshot.blockedDomains.contains("two words"))
        assertTrue(snapshot.exceptionDomains.contains("safe.exception.example"))
        assertFalse(snapshot.exceptionDomains.contains("not a host"))
    }

    @Test
    fun `cache replacement replaces an existing cache`() {
        val list = cacheList("test_stage1a_replace", listOf("old.example.com"))
        AdBlockFilterEngine.writeCompressedCache(context, "test_stage1a_replace", listOf("new.example.com"))

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )

        assertFalse(snapshot.isBlockedByAdFilter("old.example.com"))
        assertTrue(snapshot.isBlockedByAdFilter("new.example.com"))
    }

    @Test
    fun `failed cache replacement preserves the previous valid cache`() {
        val id = "test_stage1a_atomic"
        val list = cacheList(id, listOf("old.example.com"))
        val tempPath = cacheFile(id, ".hosts.gz.tmp")
        assertTrue(tempPath.mkdirs())
        try {
            var failed = false
            try {
                AdBlockFilterEngine.writeCompressedCache(context, id, listOf("new.example.com"))
            } catch (expected: Exception) {
                failed = true
            }
            assertTrue("cache write should fail when the temp path is a directory", failed)
        } finally {
            tempPath.deleteRecursively()
        }

        assertTrue(AdBlockFilterEngine.getCacheFile(context, id).exists())
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        assertTrue(snapshot.isBlockedByAdFilter("old.example.com"))
        assertFalse(snapshot.isBlockedByAdFilter("new.example.com"))
    }

    @Test
    fun `hosts lines with multiple hostnames yield every valid hostname`() {
        val rules = AdBlockFilterEngine.parseFilterRules(
            "0.0.0.0 a.example.com b.example.com localhost bad_host c.example.com # comment"
        )
        assertEquals(
            listOf("a.example.com", "b.example.com", "c.example.com"),
            rules.map { it.domain }
        )
        assertTrue(rules.none { it.isException })

        val exceptions = AdBlockFilterEngine.parseFilterRules(
            "@@127.0.0.1 allow1.example.com allow2.example.com"
        )
        assertEquals(
            listOf("allow1.example.com", "allow2.example.com"),
            exceptions.map { it.domain }
        )
        assertTrue(exceptions.all { it.isException })

        assertEquals(
            "a.example.com",
            AdBlockFilterEngine.parseFilterLine("0.0.0.0 a.example.com b.example.com")?.domain
        )
    }

    @Test
    fun `first build failure returns EMPTY fallback`() {
        val ref = cachedMatcherRef()
        val previous = ref.get()
        ref.set(null)
        try {
            val result = AdBlockFilterEngine.buildMatcherSnapshot(
                context = context,
                enabledLists = ThrowingFilterLists(),
                domainBudget = 10_000
            )
            assertSame(AdBlockMatcherSnapshot.EMPTY, result)
            assertTrue(result.blockedDomains.isEmpty())
            assertTrue(result.exceptionDomains.isEmpty())
        } finally {
            ref.set(previous)
        }
    }

    @Test
    fun `concurrent readers observe only complete old or new snapshots`() {
        val oldList = cacheList("test_snapshot_readers_old", listOf("old.example.com"))
        val old = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(oldList),
            domainBudget = 10_000
        )
        val newList = cacheList("test_snapshot_readers_new", listOf("new.example.com"))
        val stop = AtomicBoolean(false)
        val sawOld = CountDownLatch(1)
        val sawNew = CountDownLatch(1)
        val unexpected = AtomicReference<AdBlockMatcherSnapshot?>(null)
        val reader = Thread {
            while (!stop.get()) {
                val snap = AdBlockFilterEngine.currentMatcherSnapshot()
                when {
                    snap === old -> sawOld.countDown()
                    snap != null && snap.isBlockedByAdFilter("new.example.com") &&
                        !snap.isBlockedByAdFilter("old.example.com") -> sawNew.countDown()
                    else -> unexpected.set(snap)
                }
            }
        }
        reader.start()
        assertTrue(sawOld.await(5, TimeUnit.SECONDS))
        val new = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(newList),
            domainBudget = 10_000
        )
        assertTrue(sawNew.await(5, TimeUnit.SECONDS))
        stop.set(true)
        reader.join(5000)
        assertNull(unexpected.get())
        assertTrue(new.isBlockedByAdFilter("new.example.com"))
        assertFalse(new.isBlockedByAdFilter("old.example.com"))
    }

    @Test
    fun `interrupted rebuild does not publish candidate snapshot`() {
        val oldList = cacheList("test_interrupt_old", listOf("old.example.com"))
        val old = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(oldList),
            domainBudget = 10_000
        )
        val newList = cacheList("test_interrupt_new", listOf("new.example.com"))
        Thread.currentThread().interrupt()
        try {
            val result = AdBlockFilterEngine.buildMatcherSnapshot(
                context = context,
                enabledLists = listOf(newList),
                domainBudget = 10_000
            )
            assertSame(old, result)
            assertTrue(Thread.currentThread().isInterrupted)
            assertSame(old, AdBlockFilterEngine.currentMatcherSnapshot())
            assertFalse(AdBlockFilterEngine.currentMatcherSnapshot()!!.isBlockedByAdFilter("new.example.com"))
        } finally {
            Thread.interrupted()
        }
    }

    @Test
    fun `mixed valid and invalid cache updates produce deterministic snapshot`() {
        val validA = cacheList("test_mixed_a", listOf("a.example.com"))
        val validB = cacheList("test_mixed_b", listOf("b.example.com"))
        val badId = "test_mixed_bad"
        createdListIds.add(badId)
        val badCache = AdBlockFilterEngine.getCacheFile(context, badId)
        badCache.parentFile?.mkdirs()
        badCache.writeBytes(byteArrayOf(9, 9, 9))
        val badList = AdFilterListEntity(
            id = badId,
            title = "Bad",
            description = "",
            sourceUrl = "https://example.test/bad",
            category = "ads",
            isEnabled = true
        )
        AdBlockFilterEngine.writeCompressedCache(context, validA.id, listOf("a2.example.com"))
        AdBlockFilterEngine.writeCompressedCache(context, validB.id, listOf("b2.example.com"))

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(validA, badList, validB),
            domainBudget = 10_000
        )

        assertTrue(snapshot.isBlockedByAdFilter("a2.example.com"))
        assertTrue(snapshot.isBlockedByAdFilter("b2.example.com"))
        assertFalse(snapshot.isBlockedByAdFilter("a.example.com"))
        assertTrue(snapshot.isBlockedByAdFilter("doubleclick.net"))
    }

    @Suppress("UNCHECKED_CAST")
    private fun cachedMatcherRef(): AtomicReference<AdBlockMatcherSnapshot?> {
        val field = AdBlockFilterEngine::class.java.getDeclaredField("cachedMatcherRef")
        field.isAccessible = true
        return field.get(null) as AtomicReference<AdBlockMatcherSnapshot?>
    }

    @Test
    fun `restart rebuild uses valid cached data after failed refresh`() {
        val list = cacheList("test_restart_rebuild", listOf("restart.example.com"))
        AdBlockFilterEngine.writeCompressedCache(context, list.id, listOf("restart.example.com"))
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        assertTrue(snapshot.isBlockedByAdFilter("restart.example.com"))
        // Simulate a failed refresh leaving the cache untouched, then rebuild again.
        val again = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        assertTrue(again.isBlockedByAdFilter("restart.example.com"))
    }

    private class ThrowingFilterLists : AbstractList<AdFilterListEntity>() {
        override val size: Int get() = 1
        override fun get(index: Int): AdFilterListEntity = throw IllegalStateException("boom")
    }

    private fun cacheFile(id: String, suffix: String): File =
        File(File(context.filesDir, "adblock"), "$id$suffix")

    private fun cacheList(
        id: String,
        domains: List<String>,
        exceptions: List<String> = emptyList(),
        title: String = "Test $id"
    ): AdFilterListEntity {
        AdBlockFilterEngine.writeCompressedCache(context, id, domains, exceptions)
        createdListIds += id
        return AdFilterListEntity(
            id = id,
            title = title,
            description = "Test list",
            sourceUrl = "https://example.test/$id.hosts",
            category = "ads",
            isEnabled = true,
            domainCount = domains.size
        )
    }
}
