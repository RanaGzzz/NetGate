package com.aistudio.netgate

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.ProcessTerminator
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local-only diagnostics: the append-only log, its rotation, the promise that exception messages
 * are never written, and the crash handler chaining.
 *
 * The uncaught-exception handler and the process-termination step are JVM-global state, so every
 * test captures what it found and restores exactly that afterwards. A test that left real
 * termination installed could end the Gradle test executor, and a test that left a handler other
 * than the one it found would change how every later test reacts to a leaked uncaught exception.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLogTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var originalHandler: Thread.UncaughtExceptionHandler? = null
    private var originalTermination: ((Int) -> Unit)? = null

    @Before
    fun captureGlobalState() {
        originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        originalTermination = ProcessTerminator.installForTesting { }
    }

    @After
    fun restoreGlobalState() {
        ProcessTerminator.installForTesting(originalTermination)
        // Restore exactly what was found, `null` included. A null default handler is the pristine
        // JVM state rather than contamination: the JVM's built-in handler prints the stack trace, so
        // a leaked thread's exception stays diagnosable. Install a no-op handler instead and that
        // exception would vanish for every test that runs afterwards.
        Thread.setDefaultUncaughtExceptionHandler(originalHandler)
    }

    private fun logFile(): File = File(File(context.filesDir, "logs"), "netgate.log")

    @Test
    fun `writes tagged lines into filesDir logs netgate log`() {
        AppLog.install(context)
        AppLog.info("Tunnel", "rebuilt")

        val file = logFile()
        assertTrue(file.isFile)
        val text = file.readText()
        assertTrue(text.contains("I/Tunnel: rebuilt"))
    }

    @Test
    fun `rotation keeps at most two files and caps the active log`() {
        AppLog.install(context)
        val filler = "x".repeat(4_000)
        repeat(200) { AppLog.info("Rotate", filler) }

        val dir = File(context.filesDir, "logs")
        val files = dir.listFiles().orEmpty().map { it.name }.sorted()
        assertEquals(listOf("netgate.log", "netgate.log.1"), files)
        assertTrue(logFile().length() <= 512L * 1024L)
        assertTrue(File(dir, "netgate.log.1").length() > 0L)
    }

    @Test
    fun `exception messages are never written to the log`() {
        AppLog.install(context)
        AppLog.error(
            "Tunnel",
            "establish failed",
            RuntimeException("secret.example.com 10.1.2.3 profile-key")
        )

        val text = logFile().readText()
        assertTrue(text.contains("E/Tunnel: establish failed"))
        assertTrue(text.contains("java.lang.RuntimeException"))
        assertFalse(text.contains("secret.example.com"))
        assertFalse(text.contains("10.1.2.3"))
        assertFalse(text.contains("profile-key"))
    }

    @Test
    fun `crash handler logs the crash and still chains to the previous handler`() {
        val chained = AtomicBoolean(false)
        Thread.setDefaultUncaughtExceptionHandler { _, _ -> chained.set(true) }

        AppLog.install(context)
        val handler = requireNotNull(Thread.getDefaultUncaughtExceptionHandler())
        handler.uncaughtException(Thread.currentThread(), IllegalStateException("boom"))

        assertTrue(chained.get())
        val text = logFile().readText()
        assertTrue(text.contains("F/Crash: uncaught exception"))
        assertTrue(text.contains("java.lang.IllegalStateException"))
        assertFalse(text.contains("boom"))
    }

    @Test
    fun `crash handler requests termination only when no previous handler exists`() {
        val terminationCodes = mutableListOf<Int>()
        Thread.setDefaultUncaughtExceptionHandler(null)
        ProcessTerminator.installForTesting { code -> terminationCodes += code }

        AppLog.install(context)
        val handler = requireNotNull(Thread.getDefaultUncaughtExceptionHandler())
        handler.uncaughtException(Thread.currentThread(), IllegalStateException("boom"))

        // The chained-handler case is covered above; here the recorder is the last handler, so it
        // must ask for the platform's fatal exit code instead of leaving the process half-dead.
        assertEquals(listOf(10), terminationCodes)
        assertTrue(logFile().readText().contains("F/Crash: uncaught exception"))
    }

    @Test
    fun `installing twice does not add another handler layer`() {
        AppLog.install(context)
        val afterFirst = Thread.getDefaultUncaughtExceptionHandler()

        AppLog.install(context)
        val afterSecond = Thread.getDefaultUncaughtExceptionHandler()

        // Regression: every install used to wrap the current handler, so one crash was recorded
        // once per layer and the chain only grew.
        assertSame(afterFirst, afterSecond)
    }

    @Test
    fun `installing twice with no previous handler records the crash once`() {
        Thread.setDefaultUncaughtExceptionHandler(null)
        AppLog.install(context)
        AppLog.install(context)

        val handler = requireNotNull(Thread.getDefaultUncaughtExceptionHandler())
        handler.uncaughtException(Thread.currentThread(), IllegalStateException("duplicate"))

        val recorded = Regex("F/Crash: uncaught exception").findAll(logFile().readText()).count()
        assertEquals(1, recorded)
    }

    @Test
    fun `termination is safe under Robolectric instead of ending the test JVM`() {
        // No test replacement: the Robolectric guard is what must keep this call from reaching
        // exitProcess(10), which would kill the Gradle test executor mid-suite.
        ProcessTerminator.installForTesting(null)
        ProcessTerminator.terminate()
    }

    @Test
    fun `startOrReload swallows a refused service start`() {
        val refusing = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName? {
                throw IllegalStateException("background start not allowed")
            }
        }

        // Must not throw: the caller keeps its state and the user can retry.
        NetGateVpnService.startOrReload(refusing)
    }
}
