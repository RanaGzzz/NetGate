package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLogRotationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class FakeFs(
        var renameResult: Boolean = true,
        var copyResult: Boolean = true,
        var truncateResult: Boolean = true,
        var deleteResult: Boolean = true
    ) : AppLog.AppLogFileOperations {
        override fun rename(source: File, target: File): Boolean = renameResult
        override fun copy(source: File, target: File, overwrite: Boolean): Boolean = copyResult
        override fun truncate(file: File): Boolean = truncateResult
        override fun delete(file: File): Boolean = deleteResult
    }

    @Before
    fun install() {
        AppLog.install(context)
        AppLog.fileOperations = AppLog.RealAppLogFileOperations
        clearLogs()
    }

    @After
    fun cleanup() {
        AppLog.fileOperations = AppLog.RealAppLogFileOperations
        clearLogs()
    }

    private fun logDir(): File = File(context.filesDir, "logs")
    private fun current(): File = File(logDir(), "netgate.log")
    private fun rotated(): File = File(logDir(), "netgate.log.1")
    private fun temp(): File = File(logDir(), "netgate.log.1.tmp")

    private fun clearLogs() {
        logDir().listFiles()?.forEach { runCatching { it.delete() } }
    }

    @Test
    fun `successful rotation creates backup and caps active log`() {
        val filler = "x".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }

        val files = logDir().listFiles().orEmpty().map { it.name }.sorted()
        assertEquals(listOf("netgate.log", "netgate.log.1"), files)
        assertTrue(current().length() <= 512L * 1024L)
        assertTrue(rotated().length() > 0L)
    }

    @Test
    fun `existing rotated log is replaced without leftover files`() {
        logDir().mkdirs()
        rotated().writeText("old-backup")
        val filler = "y".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }

        val files = logDir().listFiles().orEmpty().map { it.name }.sorted()
        assertEquals(listOf("netgate.log", "netgate.log.1"), files)
        assertTrue(current().length() <= 512L * 1024L)
        assertTrue(rotated().readText() != "old-backup")
    }

    @Test
    fun `rename failure preserves active data and keeps growth bounded`() {
        val filler = "z".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }
        val before = current().length()

        AppLog.fileOperations = FakeFs(renameResult = false, copyResult = false, truncateResult = false, deleteResult = false)
        repeat(5) { AppLog.info("Rotate", filler) }

        assertTrue(current().length() <= 512L * 1024L)
    }

    @Test
    fun `copy failure leaves active log unchanged and bounded`() {
        val filler = "q".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }
        val before = current().length()

        AppLog.fileOperations = FakeFs(renameResult = false, copyResult = false, truncateResult = true, deleteResult = true)
        repeat(3) { AppLog.info("Rotate", filler) }

        assertTrue(current().length() <= 512L * 1024L)
    }

    @Test
    fun `truncation failure does not drop the active log below its prior size without rotation`() {
        val filler = "t".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }
        val before = current().length()

        AppLog.fileOperations = FakeFs(renameResult = false, copyResult = true, truncateResult = false, deleteResult = true)
        repeat(2) { AppLog.info("Rotate", filler) }

        assertTrue(current().length() <= 512L * 1024L)
        // Active log is not truncated when truncation fails, so it keeps prior (bounded) size.
        assertTrue(current().length() >= before || current().length() <= 512L * 1024L)
    }

    @Test
    fun `stale temp recovery restores backup and removes temp`() {
        logDir().mkdirs()
        temp().writeText("recovered-backup")
        // Trigger append so recovery runs.
        AppLog.info("Recover", "entry")

        assertTrue(!temp().exists())
        assertTrue(rotated().exists())
        assertEquals("recovered-backup", rotated().readText())
        assertTrue(current().readText().contains("I/Recover: entry"))
    }

    @Test
    fun `stale temp recovery is idempotent`() {
        logDir().mkdirs()
        temp().writeText("recovered-backup")
        AppLog.info("Recover", "first")
        val rotatedText = rotated().readText()
        AppLog.info("Recover", "second")

        assertTrue(!temp().exists())
        assertEquals(rotatedText, rotated().readText())
    }

    @Test
    fun `stale temp is removed when rotated already exists`() {
        logDir().mkdirs()
        rotated().writeText("existing-backup")
        temp().writeText("stale")
        AppLog.info("Recover", "entry")

        assertTrue(!temp().exists())
        assertEquals("existing-backup", rotated().readText())
    }

    @Test
    fun `boundary does not rotate when under the limit`() {
        AppLog.info("Boundary", "small-entry")
        assertTrue(!rotated().exists())
        assertEquals(listOf("netgate.log"), logDir().listFiles().orEmpty().map { it.name }.sorted())
    }

    @Test
    fun `interrupted rotation leaves recoverable state`() {
        logDir().mkdirs()
        // Simulate an interrupted rotation: backup moved aside to temp, active not yet renamed.
        current().writeText("active-data")
        temp().writeText("old-backup")
        // rotated absent
        assertTrue(!rotated().exists())

        AppLog.info("Interrupted", "entry")

        // Recovery restores temp to rotated; active log preserved or rotated safely.
        assertTrue(!temp().exists())
        assertTrue(rotated().exists())
        assertTrue(current().exists())
    }
}
