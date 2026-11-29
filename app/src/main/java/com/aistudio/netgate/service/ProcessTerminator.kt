package com.aistudio.netgate.service

import android.os.Build
import android.os.Process

/**
 * Final step of the uncaught-exception handlers: end the current process the way Android does for
 * an unhandled exception.
 *
 * This is deliberately a tiny seam. The handlers are also installed when the app runs inside a
 * Robolectric test JVM, where `exitProcess` would not end an app process - it would end the Gradle
 * test executor. On a device the behaviour is exactly what it always was: kill the process, then
 * exit with the conventional fatal code. Tests either run under Robolectric (which never reaches
 * the platform calls) or install a replacement through [installForTesting].
 */
object ProcessTerminator {

    /** Exit code Android uses for an unhandled exception. */
    private const val FATAL_EXIT_CODE = 10

    /** Replaces the platform termination step while set; only tests install this. */
    @Volatile
    private var testTermination: ((Int) -> Unit)? = null

    /**
     * Installs (or clears, with `null`) a replacement for the termination step and returns the
     * value it replaced, so a test can restore exactly what it found.
     */
    fun installForTesting(termination: ((Int) -> Unit)?): ((Int) -> Unit)? {
        val previous = testTermination
        testTermination = termination
        return previous
    }

    /**
     * Ends the process. Production keeps the platform path; a Robolectric run returns instead of
     * killing the test executor, so crash recording can still be exercised without the JVM dying.
     */
    fun terminate() {
        val replacement = testTermination
        if (replacement != null) {
            replacement(FATAL_EXIT_CODE)
            return
        }
        if (isRobolectricRuntime()) return
        Process.killProcess(Process.myPid())
        kotlin.system.exitProcess(FATAL_EXIT_CODE)
    }

    /** True when this code runs inside Robolectric rather than in the app process. */
    private fun isRobolectricRuntime(): Boolean = runCatching {
        Build.FINGERPRINT?.contains("robolectric", ignoreCase = true) == true
    }.getOrDefault(false)
}
