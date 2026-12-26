package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import java.io.File
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdFilterIntegrityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val createdIds = mutableListOf<String>()

    @After
    fun tearDown() {
        createdIds.forEach { AdBlockFilterEngine.deleteCacheFiles(context, it) }
        createdIds.clear()
    }

    private fun list(id: String): AdFilterListEntity = AdFilterListEntity(
        id = id,
        title = id,
        description = "",
        sourceUrl = "https://example.com/$id.txt",
        category = "Ads",
        isEnabled = true
    )

    @Test
    fun corruptedCacheIsRejectedAndDeleted() {
        val id = "integrity_corrupt"
        createdIds.add(id)
        val cache = AdBlockFilterEngine.getCacheFile(context, id)
        cache.parentFile?.mkdirs()
        cache.writeBytes(byteArrayOf(1, 2, 3, 4))
        assertFalse(AdBlockFilterEngine.validateCachedList(context, id))
        assertFalse(cache.exists())
    }

    @Test
    fun truncatedGzipIsRejectedAndDeleted() {
        val id = "integrity_trunc"
        createdIds.add(id)
        val cache = AdBlockFilterEngine.getCacheFile(context, id)
        cache.parentFile?.mkdirs()
        val full = File.createTempFile("full", ".gz")
        GZIPOutputStream(full.outputStream()).use { it.write("evil.example.com\n".toByteArray()) }
        val bytes = full.readBytes()
        cache.writeBytes(bytes.copyOf(bytes.size - 5))
        assertFalse(AdBlockFilterEngine.validateCachedList(context, id))
        assertFalse(cache.exists())
    }

    @Test
    fun emptyCacheIsRejectedAndDeleted() {
        val id = "integrity_empty"
        createdIds.add(id)
        val cache = AdBlockFilterEngine.getCacheFile(context, id)
        cache.parentFile?.mkdirs()
        GZIPOutputStream(cache.outputStream()).use { /* no content */ }
        assertFalse(AdBlockFilterEngine.validateCachedList(context, id))
        assertFalse(cache.exists())
    }

    @Test
    fun hashMismatchIsRejectedAndDeleted() {
        val id = "integrity_hash"
        createdIds.add(id)
        val entity = list(id)

        // Build a valid cache manually with a known domain.
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("tracker.example.com"))
        val hashFile = AdBlockFilterEngine.getCacheHashFile(context, id)
        hashFile.writeText("0".repeat(64))
        assertFalse(AdBlockFilterEngine.validateCachedList(context, id))
        assertFalse(AdBlockFilterEngine.getCacheFile(context, id).exists())
    }

    @Test
    fun atomicReplacementLeavesNoTempFile() {
        val id = "integrity_atomic"
        createdIds.add(id)
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("ad.example.com"))
        val temp = File(AdBlockFilterEngine.getCacheFile(context, id).parentFile, "$id.hosts.gz.tmp")
        assertFalse(temp.exists())
        assertTrue(AdBlockFilterEngine.getCacheFile(context, id).exists())
    }

    @Test
    fun invalidListDoesNotDisableValidList() {
        val validId = "integrity_valid"
        val badId = "integrity_bad"
        createdIds.add(validId)
        createdIds.add(badId)
        AdBlockFilterEngine.writeCompressedCache(context, validId, listOf("valid-ad.example.com"))
        val badCache = AdBlockFilterEngine.getCacheFile(context, badId)
        badCache.parentFile?.mkdirs()
        badCache.writeBytes(byteArrayOf(9, 9, 9))

        val lists = listOf(list(validId), list(badId))
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(context, lists)
        assertTrue(snapshot.matchBlockedRule("valid-ad.example.com").isBlocked)
    }

    @Test
    fun interruptedMismatchedCacheHashPairIsRejected() {
        val id = "integrity_interrupted_pair"
        createdIds.add(id)
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val staleHash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("new.example.com"))
        AdBlockFilterEngine.getCacheHashFile(context, id).writeText(staleHash)

        assertFalse(AdBlockFilterEngine.validateCachedList(context, id))
        assertFalse(AdBlockFilterEngine.getCacheFile(context, id).exists())
    }

    @Test
    fun recoveryAfterInterruptedReplacementIsSafe() {
        val id = "integrity_recovery"
        createdIds.add(id)
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val staleHash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("new.example.com"))
        AdBlockFilterEngine.getCacheHashFile(context, id).writeText(staleHash)

        assertFalse(AdBlockFilterEngine.validateCachedList(context, id))
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("recovered.example.com"))
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
        assertTrue(AdBlockFilterEngine.getCacheFile(context, id).exists())
    }

    @Test
    fun interruptedReplacementDoesNotActivateMismatchedPair() {
        val id = "integrity_no_activate"
        createdIds.add(id)
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val staleHash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("new.example.com"))
        AdBlockFilterEngine.getCacheHashFile(context, id).writeText(staleHash)

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(context, listOf(list(id)))
        assertFalse(snapshot.matchBlockedRule("old.example.com").isBlocked)
        assertFalse(snapshot.matchBlockedRule("new.example.com").isBlocked)
    }

    @Test
    fun cleanupRemovesOnlyOrphanedTempFiles() {
        val id = "integrity_cleanup"
        createdIds.add(id)
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("active.example.com"))
        val dir = AdBlockFilterEngine.getCacheFile(context, id).parentFile!!
        val orphanTmp = File(dir, "$id.hosts.gz.tmp")
        val orphanBak = File(dir, "$id.hosts.gz.bak")
        val orphanHashTmp = File(dir, "$id.hosts.gz.sha256.tmp")
        orphanTmp.writeText("temp")
        orphanBak.writeText("backup")
        orphanHashTmp.writeText("hash temp")
        val unrelated = File(dir, "unrelated.keep")
        unrelated.writeText("keep")

        AdBlockFilterEngine.cleanupOrphanedCacheTempFiles(context)

        assertFalse(orphanTmp.exists())
        assertFalse(orphanBak.exists())
        assertFalse(orphanHashTmp.exists())
        assertTrue(unrelated.exists())
        assertTrue(AdBlockFilterEngine.getCacheFile(context, id).exists())
        assertTrue(AdBlockFilterEngine.getCacheHashFile(context, id).exists())
        unrelated.delete()
    }
}
