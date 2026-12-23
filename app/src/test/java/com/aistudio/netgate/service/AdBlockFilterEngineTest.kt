package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
