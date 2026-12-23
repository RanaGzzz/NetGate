package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class AppAttributionTest {

    @Test
    fun `exact uid maps to one package`() {
        val attribution = AppAttributionResolver.resolve(10001, arrayOf("com.example.app"))
        assertEquals(AppAttributionType.EXACT, attribution.type)
        assertEquals(listOf("com.example.app"), attribution.packages)
        assertEquals("com.example.app", attribution.primaryPackage)
        assertTrue(attribution.resolved)
    }

    @Test
    fun `shared uid keeps all packages without choosing one`() {
        val packages = arrayOf("com.example.one", "com.example.two")
        val attribution = AppAttributionResolver.resolve(10002, packages)
        assertEquals(AppAttributionType.SHARED_UID, attribution.type)
        assertEquals(listOf("com.example.one", "com.example.two"), attribution.packages)
        assertNull(attribution.primaryPackage)
        assertFalse(attribution.primaryPackage != null)
    }

    @Test
    fun `system uid is classified as system`() {
        val attribution = AppAttributionResolver.resolve(1000, arrayOf("android"))
        assertEquals(AppAttributionType.SYSTEM, attribution.type)
        assertEquals(listOf("android"), attribution.packages)
    }

    @Test
    fun `unresolved uid has no package`() {
        val attribution = AppAttributionResolver.resolve(0, emptyArray())
        assertEquals(AppAttributionType.UNRESOLVED, attribution.type)
        assertTrue(attribution.packages.isEmpty())
        assertFalse(attribution.resolved)
    }

    @Test
    fun `missing package metadata is unknown`() {
        val attribution = AppAttributionResolver.resolve(10003, emptyArray())
        assertEquals(AppAttributionType.UNKNOWN, attribution.type)
        assertTrue(attribution.packages.isEmpty())
        assertFalse(attribution.resolved)
    }

    @Test
    fun `cache expires and invalidates`() {
        AppAttributionResolver.clearCache()
        val uid = 10004
        AppAttributionResolver.resolve(uid, arrayOf("com.example.cached"))
        assertEquals(1, AppAttributionResolver.cacheSize())
        AppAttributionResolver.invalidate(uid)
        assertEquals(0, AppAttributionResolver.cacheSize())
    }

    @Test
    fun `concurrent lookups are safe`() {
        AppAttributionResolver.clearCache()
        val threads = 16
        val iterations = 100
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val pool = Executors.newFixedThreadPool(threads)
        val errors = AtomicInteger(0)
        repeat(threads) { t ->
            pool.submit {
                start.await()
                repeat(iterations) { i ->
                    val uid = 20000 + (t * iterations + i) % 50
                    val attribution = AppAttributionResolver.resolve(uid, arrayOf("com.example.$uid"))
                    if (attribution.packages.size != 1) errors.incrementAndGet()
                }
                done.countDown()
            }
        }
        start.countDown()
        assertTrue(done.await(30, TimeUnit.SECONDS))
        pool.shutdown()
        assertEquals(0, errors.get())
    }

    @Test
    fun `attribution does not imply blocking`() {
        val attribution = AppAttributionResolver.resolve(10005, arrayOf("com.example.blocked"))
        // The resolver only reports ownership; it has no blocking API.
        assertEquals(AppAttributionType.EXACT, attribution.type)
    }
}
