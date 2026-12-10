package com.aistudio.netgate.ui.visual.engine

import com.aistudio.netgate.ui.visual.engine.BlurRenderer.BoundedLruCache
import com.aistudio.netgate.ui.visual.engine.BlurRenderer.RenderEffectKey
import com.aistudio.netgate.ui.visual.engine.BlurRenderer.quantizeBlurRadius
import com.aistudio.netgate.ui.visual.engine.BlurRenderer.quantizeBlurSaturation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tests the bounded shared RenderEffect cache logic. Real HWUI RenderEffect identity cannot be
 * asserted in the JVM/Robolectric unit test environment, so the cache is exercised with
 * stand-in values through its internal key structure.
 */
class RenderEffectCacheTest {

    private fun key(radius: Float = 12f, saturation: Float = 1.2f, chain: Boolean = true) =
        RenderEffectKey(radius, saturation, chain)

    @Test
    fun `identical keys return the same instance across separate consumers`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        val created = AtomicInteger(0)
        val firstName = cache.getOrCreate(key()) { Any().also { created.incrementAndGet() } }
        val secondName = cache.getOrCreate(key()) { Any().also { created.incrementAndGet() } }

        assertSame(firstName, secondName)
        assertEquals("factory must run once per key", 1, created.get())
        assertEquals(1, cache.size())
    }

    @Test
    fun `different radius values produce different cache entries`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        val a = cache.getOrCreate(key(radius = 8f)) { Any() }
        val b = cache.getOrCreate(key(radius = 9f)) { Any() }

        assertNotSame(a, b)
        assertEquals(2, cache.size())
    }

    @Test
    fun `different saturation values produce different cache entries`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        val a = cache.getOrCreate(key(saturation = 1.2f)) { Any() }
        val b = cache.getOrCreate(key(saturation = 1.6f)) { Any() }

        assertNotSame(a, b)
        assertEquals(2, cache.size())
    }

    @Test
    fun `different saturation chain modes produce different cache entries`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        val chained = cache.getOrCreate(key(chain = true)) { Any() }
        val plain = cache.getOrCreate(key(chain = false)) { Any() }

        assertNotSame(chained, plain)
        assertEquals(2, cache.size())
    }

    @Test
    fun `quantized values share one entry while distinct buckets do not collide`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        val first = cache.getOrCreate(
            RenderEffectKey(quantizeBlurRadius(12.26f), quantizeBlurSaturation(1.201f), true)
        ) { Any() }
        val sameBucket = cache.getOrCreate(
            RenderEffectKey(quantizeBlurRadius(12.28f), quantizeBlurSaturation(1.204f), true)
        ) { Any() }
        val nextBucket = cache.getOrCreate(
            RenderEffectKey(quantizeBlurRadius(12.8f), quantizeBlurSaturation(1.206f), true)
        ) { Any() }

        assertSame(first, sameBucket)
        assertNotSame(first, nextBucket)
        assertEquals(2, cache.size())
        assertEquals(12.5f, quantizeBlurRadius(12.26f), 0f)
        assertEquals(12.5f, quantizeBlurRadius(12.28f), 0f)
        assertEquals(13f, quantizeBlurRadius(12.8f), 0f)
        assertEquals(1.2f, quantizeBlurSaturation(1.204f), 0f)
    }

    @Test
    fun `cache capacity never exceeds thirty two entries`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        repeat(200) { index ->
            cache.getOrCreate(key(radius = index.toFloat())) { Any() }
            assertTrue(cache.size() <= 32)
        }
        assertEquals(32, cache.size())
    }

    @Test
    fun `LRU eviction removes the least recently used entry`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        repeat(32) { index ->
            cache.getOrCreate(key(radius = index.toFloat())) { Any() }
        }
        // Touch key 0 so key 1 becomes the least recently used entry.
        val touched = cache.getOrCreate(key(radius = 0f)) { Any() }

        cache.getOrCreate(key(radius = 100f)) { Any() }

        assertTrue("recently touched entry must stay", cache.contains(key(radius = 0f)))
        assertFalse("least recently used entry must be evicted", cache.contains(key(radius = 1f)))
        assertTrue(cache.contains(key(radius = 100f)))
        assertEquals(32, cache.size())
        assertSame(touched, cache.getOrCreate(key(radius = 0f)) { Any() })
    }

    @Test
    fun `parallel get or create is safe and consistent`() {
        val cache = BoundedLruCache<RenderEffectKey, Any>(32)
        val creates = Array(4) { AtomicInteger(0) }
        val results = Array<Any?>(4) { null }
        val start = CountDownLatch(1)
        val done = CountDownLatch(8)
        val pool = Executors.newFixedThreadPool(8)
        try {
            repeat(8) {
                pool.execute {
                    start.await()
                    repeat(200) { step ->
                        val index = step % 4
                        val value = cache.getOrCreate(key(radius = index.toFloat())) {
                            creates[index].incrementAndGet()
                            Any()
                        }
                        val existing = results[index]
                        if (existing == null) {
                            results[index] = value
                        } else {
                            assertSame(existing, value)
                        }
                    }
                    done.countDown()
                }
            }
            start.countDown()
            assertTrue("workers must finish", done.await(30, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }

        repeat(4) { index ->
            assertEquals("key $index must be created once", 1, creates[index].get())
            assertSame(results[index], cache.getOrCreate(key(radius = index.toFloat())) { Any() })
        }
        assertEquals(4, cache.size())
    }
}
