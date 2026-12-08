package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.ConnectionRiskLevel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConnectionMonitorHubTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        ConnectionMonitorHub.clearLiveFeed()
        GeoIpResolver.clearLookupState()
    }

    @After
    fun tearDown() {
        ConnectionMonitorHub.clearLiveFeed()
        GeoIpResolver.clearLookupState()
    }

    private fun record(domain: String, ip: String, app: String = "") {
        ConnectionMonitorHub.recordConnection(
            context = context,
            domain = domain,
            remoteIp = ip,
            remotePort = 443,
            protocol = "HTTPS",
            appPackage = app,
            actionStatus = "ALLOWED"
        )
    }

    @Test
    fun `live feed keeps newest connection first`() {
        record("first.example.com", "198.51.100.1")
        Thread.sleep(300)
        record("second.example.com", "198.51.100.2")
        Thread.sleep(300)

        val feed = ConnectionMonitorHub.liveConnectionsFlow.value
        assertEquals(2, feed.size)
        assertEquals("second.example.com", feed.first().domain)
        assertEquals("first.example.com", feed.last().domain)
    }

    @Test
    fun `merging updates an existing live connection`() {
        record("example.com", "198.51.100.3")
        Thread.sleep(300)
        record("example.com", "198.51.100.3")
        Thread.sleep(300)

        val feed = ConnectionMonitorHub.liveConnectionsFlow.value
        assertEquals(1, feed.size)
        assertEquals(2, feed.first().hitCount)
    }

    @Test
    fun `live feed is bounded to 120 entries`() {
        repeat(130) { index ->
            record("domain$index.example.com", "198.51.100.${index % 200 + 1}")
        }
        Thread.sleep(300)

        assertTrue(ConnectionMonitorHub.liveConnectionsFlow.value.size <= 120)
    }

    @Test
    fun `app attribution is preserved`() {
        record("example.com", "198.51.100.4", app = "com.example.app")
        Thread.sleep(300)

        val record = ConnectionMonitorHub.liveConnectionsFlow.value.first()
        assertEquals("com.example.app", record.appPackage)
    }

    @Test
    fun `concurrent recording does not crash and stays bounded`() {
        val threads = (1..8).map { worker ->
            Thread {
                repeat(20) { index ->
                    record("worker$worker-$index.example.com", "198.51.100.${(worker * 20 + index) % 200 + 1}")
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        Thread.sleep(300)

        assertTrue(ConnectionMonitorHub.liveConnectionsFlow.value.size <= 120)
    }
}
