package com.aistudio.netgate

import android.content.ComponentCallbacks2
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AppLogCollector
import com.aistudio.netgate.service.GeoIpResolver
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.service.dns.DnsResponseCache
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateApplicationTrimMemoryTest {

    private lateinit var app: NetGateApplication
    private var testListId: String? = null

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        DnsResponseCache.clear()
        GeoIpResolver.clearLookupState()
        AppLogCollector.clear(app)
    }

    @After
    fun tearDown() {
        testListId?.let { AdBlockFilterEngine.deleteCacheFiles(app, it) }
        DnsResponseCache.clear()
        GeoIpResolver.clearLookupState()
        AppLogCollector.clear(app)
    }

    @Test
    fun `trim memory clears caches and keeps ad block rules`() {
        DnsResponseCache.put(
            qname = "trim.test",
            qtype = DnsRecordType.A,
            responsePayload = buildResponse("trim.test"),
            nowMs = 0L
        )
        GeoIpResolver.resolveImmediate("192.168.1.50")
        repeat(150) { index ->
            AppLogCollector.info("Trim", "Entry $index", "Message $index")
        }

        val listId = "test_trim_rules"
        testListId = listId
        AdBlockFilterEngine.writeCompressedCache(app, listId, listOf("trim-rule.test"))
        val list = AdFilterListEntity(
            id = listId,
            title = "Trim Rules",
            description = "Test list",
            sourceUrl = "https://example.test/trim.hosts",
            category = "ads",
            isEnabled = true,
            domainCount = 0
        )
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = app,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        val loadedBefore = AdBlockFilterEngine.getLastLoadedDomainsCount(app, listOf(list))
        assertEquals(snapshot.totalBlockedCount, loadedBefore)

        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)

        assertEquals(0, DnsResponseCache.size())
        assertEquals(0, GeoIpResolver.cachedEntryCount())
        assertEquals(100, AppLogCollector.entries.value.size)
        assertEquals(100, AppLogCollector.count.value)
        assertEquals(loadedBefore, AdBlockFilterEngine.getLastLoadedDomainsCount(app, listOf(list)))
    }

    private fun buildResponse(qname: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x12)
        out.write(0x34)
        out.write(0x81)
        out.write(0x80)
        out.write(0x00)
        out.write(0x01)
        out.write(0x00)
        out.write(0x01)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        for (label in qname.split('.').filter { it.isNotEmpty() }) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0x00)
        out.write(0x00)
        out.write(DnsRecordType.A)
        out.write(0x00)
        out.write(0x01)
        out.write(0xC0)
        out.write(0x0C)
        out.write(0x00)
        out.write(0x01)
        out.write(0x00)
        out.write(0x01)
        out.write(0x00)
        out.write(0x00)
        out.write(0x01)
        out.write(0x2C)
        out.write(0x00)
        out.write(0x04)
        out.write(byteArrayOf(93, 184.toByte(), 216.toByte(), 34))
        return out.toByteArray()
    }
}
