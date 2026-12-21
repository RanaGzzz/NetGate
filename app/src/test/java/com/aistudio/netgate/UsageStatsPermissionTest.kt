package com.aistudio.netgate

import android.app.AppOpsManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.network.UsageStatsPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UsageStatsPermissionTest {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun appOps(): AppOpsManager =
        context().getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

    @Test
    fun `evaluate MODE_ALLOWED is granted`() {
        assertTrue(UsageStatsPermission.evaluate(AppOpsManager.MODE_ALLOWED, false))
    }

    @Test
    fun `evaluate MODE_DEFAULT with manifest permission is granted`() {
        assertTrue(UsageStatsPermission.evaluate(AppOpsManager.MODE_DEFAULT, true))
    }

    @Test
    fun `evaluate MODE_DEFAULT without manifest permission is denied`() {
        assertFalse(UsageStatsPermission.evaluate(AppOpsManager.MODE_DEFAULT, false))
    }

    @Test
    fun `evaluate MODE_IGNORED is denied`() {
        assertFalse(UsageStatsPermission.evaluate(AppOpsManager.MODE_IGNORED, true))
    }

    @Test
    fun `evaluate MODE_ERRORED is denied`() {
        assertFalse(UsageStatsPermission.evaluate(AppOpsManager.MODE_ERRORED, true))
    }

    @Test
    fun `check returns true for MODE_ALLOWED`() {
        val ops = appOps()
        val result = UsageStatsPermission.check(context(), appOpsProvider = { ops }, modeProvider = { _, _, _, _ -> AppOpsManager.MODE_ALLOWED })
        assertTrue(result == true)
    }

    @Test
    fun `check returns true for MODE_DEFAULT with manifest permission`() {
        val ops = appOps()
        val result = UsageStatsPermission.check(
            context(),
            appOpsProvider = { ops },
            modeProvider = { _, _, _, _ -> AppOpsManager.MODE_DEFAULT },
            manifestPermissionProvider = { true }
        )
        assertTrue(result == true)
    }

    @Test
    fun `check returns false for MODE_DEFAULT without manifest permission`() {
        val ops = appOps()
        val result = UsageStatsPermission.check(
            context(),
            appOpsProvider = { ops },
            modeProvider = { _, _, _, _ -> AppOpsManager.MODE_DEFAULT },
            manifestPermissionProvider = { false }
        )
        assertTrue(result == false)
    }

    @Test
    fun `check returns false for MODE_IGNORED`() {
        val ops = appOps()
        val result = UsageStatsPermission.check(context(), appOpsProvider = { ops }, modeProvider = { _, _, _, _ -> AppOpsManager.MODE_IGNORED })
        assertTrue(result == false)
    }

    @Test
    fun `check returns false for MODE_ERRORED`() {
        val ops = appOps()
        val result = UsageStatsPermission.check(context(), appOpsProvider = { ops }, modeProvider = { _, _, _, _ -> AppOpsManager.MODE_ERRORED })
        assertTrue(result == false)
    }

    @Test
    fun `check returns null when AppOps service is missing`() {
        val result = UsageStatsPermission.check(context(), appOpsProvider = { null })
        assertNull(result)
    }

    @Test
    fun `check returns null when AppOps evaluation throws`() {
        val result = UsageStatsPermission.check(
            context(),
            modeProvider = { _, _, _, _ -> throw IllegalStateException("boom") }
        )
        assertNull(result)
    }

    @Test
    fun `check returns null when manifest permission check throws`() {
        val ops = appOps()
        val result = UsageStatsPermission.check(
            context(),
            appOpsProvider = { ops },
            modeProvider = { _, _, _, _ -> AppOpsManager.MODE_DEFAULT },
            manifestPermissionProvider = { throw IllegalStateException("boom") }
        )
        assertNull(result)
    }

    @Test
    fun `Boolean callers treat null as not granted`() {
        val result = UsageStatsPermission.check(context(), appOpsProvider = { null })
        assertFalse(result == true)
    }

    @Test
    fun `api 28 path selects checkOpNoThrow`() {
        val ops = appOps()
        assertNotNull(ops)
        val used = mutableListOf<String>()
        UsageStatsPermission.check(
            context(),
            appOpsProvider = { ops },
            modeProvider = { a, c, u, o -> UsageStatsPermission.defaultMode(a, c, u, o) },
            useUnsafeProvider = { false },
            methodObserver = { used.add(it) }
        )
        assertEquals(listOf("legacy"), used)
    }

    @Test
    fun `api 29 path selects unsafeCheckOpNoThrow`() {
        val ops = appOps()
        assertNotNull(ops)
        val used = mutableListOf<String>()
        UsageStatsPermission.check(
            context(),
            appOpsProvider = { ops },
            modeProvider = { a, c, u, o -> UsageStatsPermission.defaultMode(a, c, u, o) },
            useUnsafeProvider = { true },
            methodObserver = { used.add(it) }
        )
        assertEquals(listOf("unsafe"), used)
    }

    @Test
    fun `api 28 uses legacy method even when unsafe provider is requested`() {
        val ops = appOps()
        assertNotNull(ops)
        val used = mutableListOf<String>()
        UsageStatsPermission.check(
            context(),
            appOpsProvider = { ops },
            modeProvider = { a, c, u, o ->
                UsageStatsPermission.defaultMode(
                    appOps = a,
                    context = c,
                    useUnsafeProvider = u,
                    methodObserver = o,
                    apiSupportsUnsafeProvider = { false }
                )
            },
            useUnsafeProvider = { true },
            methodObserver = { used.add(it) }
        )
        assertEquals(listOf("legacy"), used)
    }

    @Test
    fun `api 29 uses unsafe method when supported`() {
        val ops = appOps()
        assertNotNull(ops)
        val used = mutableListOf<String>()
        UsageStatsPermission.check(
            context(),
            appOpsProvider = { ops },
            modeProvider = { a, c, u, o ->
                UsageStatsPermission.defaultMode(
                    appOps = a,
                    context = c,
                    useUnsafeProvider = u,
                    methodObserver = o,
                    apiSupportsUnsafeProvider = { true }
                )
            },
            useUnsafeProvider = { true },
            methodObserver = { used.add(it) }
        )
        assertEquals(listOf("unsafe"), used)
    }
}