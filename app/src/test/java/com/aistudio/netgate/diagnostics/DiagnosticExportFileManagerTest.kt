package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class DiagnosticExportFileManagerTest {

    private fun event(
        domain: String? = "secret.example.test",
        id: Long = 42L,
        timestampMs: Long = 1000L
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            decision = DiagnosticDecision.BLOCKED,
            decisionSource = "FILTER_LIST",
            matchedRule = "tracker.example.test",
            ruleListIdentity = "Secret List",
            precedence = "first-match",
            exception = "none",
            appAttribution = AppAttribution(
                uid = 7,
                type = AppAttributionType.EXACT,
                primaryPackage = "com.secret.app"
            ),
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                sourceListTitle = "Secret List Title"
            ),
            completeness = DiagnosticEvidenceCompleteness.COMPLETE,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
        )

    private fun batch(profile: DiagnosticExportPrivacyProfile = DiagnosticExportPrivacyProfile.DEFAULT): DiagnosticExportBatch {
        val first = event(id = 42L, domain = "first.example.test", timestampMs = 1000L)
        val second = event(id = 42L, domain = "second.example.test", timestampMs = 2000L).copy(id = 42L)
        return DiagnosticExportRedactor.redactBatch(
            listOf(first, second),
            emptyList(),
            emptyList(),
            profile
        )
    }

    @Test
    fun createsValidCacheFile() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val file = DiagnosticExportFileManager.writeExportFile(context, batch())
        assertTrue(file.exists())
        assertTrue(file.isFile)
        assertEquals(File(context.cacheDir, "diagnostics"), file.parentFile)
        val parsed = org.json.JSONObject(file.readText(Charsets.UTF_8))
        assertEquals(2, parsed.getJSONArray("events").length())
    }

    @Test
    fun usesSafeGeneratedFilename() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val file = DiagnosticExportFileManager.export(context, batch())
        assertTrue(file.name.matches(Regex("^netgate-diagnostic-export-[0-9a-fA-F-]+\\.json$")))
        assertFalse(file.name.contains("secret"))
        assertFalse(file.name.contains("example"))
    }

    @Test
    fun usesOnlyDiagnosticsCacheDirectory() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val file = DiagnosticExportFileManager.createExportFile(context, batch())
        assertEquals("diagnostics", file.parentFile?.name)
        assertEquals(context.cacheDir, file.parentFile?.parentFile)
    }

    @Test
    fun enforcesMaximumSize() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val before = File(context.cacheDir, "diagnostics").listFiles()?.size ?: 0
        var thrown = false
        try {
            DiagnosticExportFileManager.writeExportFile(context, batch(), maxBytes = 1)
        } catch (e: IllegalArgumentException) {
            thrown = true
        }
        assertTrue(thrown)
        val after = File(context.cacheDir, "diagnostics").listFiles()?.size ?: 0
        assertTrue(after <= before)
    }

    @Test
    fun oversizedExportDoesNotPublishPartialFile() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val before = dir.listFiles()?.filter { it.name.startsWith("netgate-diagnostic-export-") }?.size ?: 0
        try {
            DiagnosticExportFileManager.export(context, batch(), maxBytes = 1)
        } catch (_: IllegalArgumentException) {
        }
        val after = dir.listFiles()?.filter { it.name.startsWith("netgate-diagnostic-export-") }?.size ?: 0
        assertEquals(before, after)
    }

    @Test
    fun utf8JsonContentIsValid() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val file = DiagnosticExportFileManager.exportToCacheFile(context, batch())
        val text = file.readText(Charsets.UTF_8)
        org.json.JSONObject(text)
        assertFalse(text.contains("secret.example.test"))
    }

    @Test
    fun exactSizeLimitIsAccepted() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val first = DiagnosticExportFileManager.writeExportFile(context, batch())
        val size = first.length()
        first.delete()
        val second = DiagnosticExportFileManager.writeExportFile(context, batch(), maxBytes = size)
        assertTrue(second.exists())
        assertEquals(size, second.length())
    }

    @Test
    fun oneByteOverLimitIsRejected() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val first = DiagnosticExportFileManager.writeExportFile(context, batch())
        val size = first.length()
        first.delete()
        val dir = java.io.File(context.cacheDir, "diagnostics")
        val before = dir.listFiles()?.filter { it.name.startsWith("netgate-diagnostic-export-") }?.size ?: 0
        var thrown = false
        try {
            DiagnosticExportFileManager.writeExportFile(context, batch(), maxBytes = size - 1)
        } catch (e: IllegalArgumentException) {
            thrown = true
        }
        assertTrue(thrown)
        val after = dir.listFiles()?.filter { it.name.startsWith("netgate-diagnostic-export-") }?.size ?: 0
        assertEquals(before, after)
    }

    @Test
    fun repeatedExportsUseDistinctFilenames() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val first = DiagnosticExportFileManager.writeExportFile(context, batch())
        val second = DiagnosticExportFileManager.writeExportFile(context, batch())
        assertTrue(first.exists())
        assertTrue(second.exists())
        assertTrue(first.name != second.name)
    }

    @Test
    fun staleExportsAreCleanedUp() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val stale = java.io.File(dir, "netgate-diagnostic-export-stale.json").apply {
            writeText("{}")
            setLastModified(0L)
        }
        val unrelated = java.io.File(dir, "unrelated.txt").apply { writeText("keep") }
        val deleted = DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 10,
            nowMs = System.currentTimeMillis()
        )
        assertTrue(deleted >= 1)
        assertFalse(stale.exists())
        assertTrue(unrelated.exists())
    }

    @Test
    fun activeFilesAreProtectedFromCleanup() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val file = DiagnosticExportFileManager.writeExportFile(context, batch())
        val deleted = DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 0,
            nowMs = System.currentTimeMillis()
        )
        assertTrue(file.exists())
    }

    @Test
    fun cleanupFailureDoesNotThrow() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val count = DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 1L,
            maxFiles = 1,
            nowMs = 0L
        )
        assertTrue(count >= 0)
    }

    @Test
    fun temporaryFilesAreRemovedByCleanup() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val temp = java.io.File(dir, ".stale.json.tmp").apply {
            writeText("partial")
            setLastModified(0L)
        }
        DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 10,
            nowMs = System.currentTimeMillis()
        )
        assertFalse(temp.exists())
    }

    @Test
    fun concurrentExportsDoNotCollide() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val files = java.util.concurrent.ConcurrentLinkedQueue<java.io.File>()
        val threads = (1..4).map {
            Thread {
                files.add(DiagnosticExportFileManager.writeExportFile(context, batch()))
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        assertEquals(4, files.size)
        assertEquals(4, files.map { it.name }.distinct().size)
        files.forEach { assertTrue(it.exists()) }
    }

    @Test
    fun serializationFailureDoesNotLeavePublishedFile() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val before = dir.listFiles()?.filter { it.name.startsWith("netgate-diagnostic-export-") }?.size ?: 0
        try {
            DiagnosticExportFileManager.writeExportFile(context, batch(), maxBytes = 0)
        } catch (_: IllegalArgumentException) {
        }
        val after = dir.listFiles()?.filter { it.name.startsWith("netgate-diagnostic-export-") }?.size ?: 0
        assertEquals(before, after)
    }


    @Test
    fun activeWriteCannotBeCleanedUp() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val file = java.io.File(dir, "netgate-diagnostic-export-active-write.json").apply {
            writeText("{}")
            setLastModified(0L)
        }
        DiagnosticExportFileManager.markActiveWrite(file)
        val protectedCount = DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 0,
            nowMs = System.currentTimeMillis()
        )
        assertTrue(file.exists())
        DiagnosticExportFileManager.clearActiveWrite(file)
        DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 0,
            nowMs = System.currentTimeMillis()
        )
        assertFalse(file.exists())
    }

    @Test
    fun completedExportsDoNotRemainPermanentlyProtected() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val file = DiagnosticExportFileManager.writeExportFile(context, batch())
        file.setLastModified(0L)
        DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 0,
            nowMs = System.currentTimeMillis()
        )
        assertFalse(file.exists())
    }

    @Test
    fun protectionTrackingRemainsBounded() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
        for (i in 1..20) {
            val file = java.io.File(dir, "netgate-diagnostic-export-tracked-$i.json").apply { writeText("{}") }
            DiagnosticExportFileManager.markSharedExport(file)
        }
        assertTrue(DiagnosticExportFileManager.sharedExportCount() <= DiagnosticExportFileManager.MAX_TRACKED_SHARED_EXPORTS)
    }

    @Test
    fun publicCleanupHandlesFilesystemFailureSafely() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics")
        if (dir.exists()) dir.deleteRecursively()
        dir.writeText("not a directory")
        val count = DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 0,
            nowMs = System.currentTimeMillis()
        )
        assertEquals(0, count)
        dir.delete()
        dir.mkdirs()
    }

    @Test
    fun retentionRemovesOldestEligibleExportsAboveLimit() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val files = (1..3).map { index ->
            java.io.File(dir, "netgate-diagnostic-export-cap-$index.json").apply {
                writeText("{}")
                setLastModified(now - (4 - index) * 60_000L)
            }
        }
        DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 24L * 60L * 60L * 1000L,
            maxFiles = 1,
            nowMs = now
        )
        val remaining = files.count { it.exists() }
        assertEquals(1, remaining)
        assertTrue(files.last().exists())
    }

    @Test
    fun protectedExportsAreNotDeleted() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val file = java.io.File(dir, "netgate-diagnostic-export-protected.json").apply {
            writeText("{}")
            setLastModified(0L)
        }
        DiagnosticExportFileManager.markSharedExport(file)
        DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 0L,
            maxFiles = 0,
            nowMs = System.currentTimeMillis()
        )
        assertTrue(file.exists())
        DiagnosticExportFileManager.clearSharedExport(file)
        file.delete()
    }

    @Test
    fun cleanupEventuallyEnforcesCapAfterProtectionExpires() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = java.io.File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val oldTime = now - 10 * 60 * 1000L
        val files = (1..3).map { index ->
            java.io.File(dir, "netgate-diagnostic-export-expire-$index.json").apply {
                writeText("{}")
                setLastModified(oldTime)
            }
        }
        val markTime = System.currentTimeMillis()
        DiagnosticExportFileManager.markSharedExport(files.first())
        val deleted = DiagnosticExportFileManager.cleanupStaleExports(
            context,
            maxAgeMs = 24L * 60L * 60L * 1000L,
            maxFiles = 1,
            nowMs = markTime + DiagnosticExportFileManager.ACTIVE_FILE_GRACE_MS + 1000L
        )
        assertTrue(files.count { it.exists() } <= 1)
        files.forEach { it.delete() }
    }

}
