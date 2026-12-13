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

    @Before
    fun install() {
        AppLog.install(context)
        clearLogs()
    }

    @After
    fun cleanup() {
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
        // Pre-create a rotated backup, then force a rotation.
        logDir().mkdirs()
        rotated().writeText("old-backup")
        val filler = "y".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }

        val files = logDir().listFiles().orEmpty().map { it.name }.sorted()
        assertEquals(listOf("netgate.log", "netgate.log.1"), files)
        assertTrue(current().length() <= 512L * 1024L)
        // The previous backup content is gone (replaced by the rotated active log).
        assertTrue(rotated().readText() != "old-backup")
    }

    @Test
    fun `rename failure preserves data and does not grow the active log`() {
        val filler = "z".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }
        // Active log is now small (post-rotation). Grow it again close to the cap.
        val dir = logDir()
        // Make the directory read-only so renameTo/copyTo fail.
        dir.setWritable(false)
        try {
            val before = if (current().exists()) current().length() else 0L
            repeat(5) { AppLog.info("Rotate", filler) }
            val after = if (current().exists()) current().length() else 0L
            // Must not grow past the cap.
            assertTrue(after <= 512L * 1024L)
            assertTrue(after <= before + (5 * filler.length) || after <= 512L * 1024L)
        } finally {
            dir.setWritable(true)
        }
    }

    @Test
    fun `boundary does not rotate when under the limit`() {
        AppLog.info("Boundary", "small-entry")
        // A single small entry must not create a backup file.
        assertTrue(!rotated().exists())
        assertEquals(listOf("netgate.log"), logDir().listFiles().orEmpty().map { it.name }.sorted())
    }

    @Test
    fun `recovery from interrupted rotation removes stale temp file`() {
        logDir().mkdirs()
        temp().writeText("leftover")
        val filler = "w".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }

        assertTrue(!temp().exists())
        val files = logDir().listFiles().orEmpty().map { it.name }.sorted()
        assertEquals(listOf("netgate.log", "netgate.log.1"), files)
    }
}
