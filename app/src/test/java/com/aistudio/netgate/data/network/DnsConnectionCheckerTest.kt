package com.aistudio.netgate.data.network

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsCheckProbeStatus
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.service.VpnRuntimeState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DnsConnectionCheckerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val offlinePrefs = FirewallPreferencesState(isFirewallEnabled = false)
    private val stoppedVpn = VpnRuntimeState(isServiceRunning = false)
    private val wifiDetails = ConnectionDetails(
        activeNetworkType = ActiveNetworkType.WIFI,
        dnsServers = listOf("192.168.1.1")
    )

    @Test
    fun `connected dns check probes the configured system resolver and reports real success`() = runBlocking {
        var endpoint: ConnectedDnsEndpoint? = null
        var query: ByteArray? = null
        val probe = ConnectedDnsProbe { target, sentQuery, _ ->
            endpoint = target
            query = sentQuery
            ConnectedDnsProbeOutcome.Success(answerIp = "93.184.216.34", latencyMs = 17)
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = offlinePrefs,
            vpnState = stoppedVpn,
            connectionDetails = wifiDetails,
            probe = probe
        )

        assertEquals(ConnectedDnsEndpoint.Udp("192.168.1.1"), endpoint)
        assertNotNull(query)
        // The query is a real DNS A query for the stable diagnostic host, not an ICMP echo.
        assertTrue(query!!.size > 12)
        assertEquals(1, query!![5].toInt() and 0xFF) // QDCOUNT = 1
        // The query name is the stable diagnostic host, not the unreliable whoami host.
        val qname = String(query!!, 13, query!!.size - 13 - 5, Charsets.US_ASCII)
        assertTrue(qname.contains("example"))
        assertTrue(qname.contains("com"))
        assertEquals(DnsCheckProbeStatus.SUCCESS, state.probeStatus)
        // The verified resolver box shows the queried endpoint, never the site A answer.
        assertEquals("192.168.1.1", state.resolvedExitDnsIp)
        assertEquals("Router / Local Gateway DNS", state.resolvedExitDnsOrg)
        assertNull(state.resolvedExitDnsLocation)
        assertEquals("", state.resolvedExitDnsFlag)
        assertEquals(17, state.resolutionLatencyMs)
        assertNull(state.errorMessage)
        assertTrue(state.checkedAtMs > 0L)
        assertTrue(state.summary.startsWith("Verified live resolver"))
    }

    @Test
    fun `connected dns lookup failure is reported as failed without latency`() = runBlocking {
        val probe = ConnectedDnsProbe { _, _, _ ->
            ConnectedDnsProbeOutcome.Failed("connection refused")
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = offlinePrefs,
            vpnState = stoppedVpn,
            connectionDetails = wifiDetails,
            probe = probe
        )

        assertEquals(DnsCheckProbeStatus.FAILED, state.probeStatus)
        assertNull(state.resolutionLatencyMs)
        assertNull(state.resolvedExitDnsIp)
        assertNotNull(state.errorMessage)
        assertTrue(state.errorMessage!!.contains("failed"))
        assertTrue(state.errorMessage!!.contains("connection refused"))
        assertEquals(state.errorMessage, state.summary)
        assertTrue(state.checkedAtMs > 0L)
    }

    @Test
    fun `connected dns timeout is reported separately from failure`() = runBlocking {
        val probe = ConnectedDnsProbe { _, _, _ -> ConnectedDnsProbeOutcome.Timeout }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = offlinePrefs,
            vpnState = stoppedVpn,
            connectionDetails = wifiDetails,
            probe = probe,
            timeoutMs = 1_500L
        )

        assertEquals(DnsCheckProbeStatus.TIMEOUT, state.probeStatus)
        assertNull(state.resolutionLatencyMs)
        assertNull(state.resolvedExitDnsIp)
        assertNotNull(state.errorMessage)
        assertTrue(state.errorMessage!!.contains("timed out"))
        assertTrue(state.errorMessage!!.contains("1500 ms"))
        assertTrue(state.checkedAtMs > 0L)
    }

    @Test
    fun `offline connected dns check is unavailable and does not send a probe`() = runBlocking {
        var probes = 0
        val probe = ConnectedDnsProbe { _, _, _ ->
            probes += 1
            ConnectedDnsProbeOutcome.Success("1.1.1.1", 10)
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = offlinePrefs,
            vpnState = stoppedVpn,
            connectionDetails = ConnectionDetails(activeNetworkType = ActiveNetworkType.NONE),
            probe = probe
        )

        assertEquals(0, probes)
        assertEquals(DnsCheckProbeStatus.UNAVAILABLE, state.probeStatus)
        assertNull(state.resolutionLatencyMs)
        assertNull(state.resolvedExitDnsIp)
        assertNotNull(state.errorMessage)
        assertTrue(state.errorMessage!!.contains("Offline"))
        assertTrue(state.checkedAtMs > 0L)
    }

    @Test
    fun `no discoverable system resolver is unavailable and not fabricated`() = runBlocking {
        var probes = 0
        val probe = ConnectedDnsProbe { _, _, _ ->
            probes += 1
            ConnectedDnsProbeOutcome.Success("1.1.1.1", 10)
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = offlinePrefs,
            vpnState = stoppedVpn,
            connectionDetails = ConnectionDetails(
                activeNetworkType = ActiveNetworkType.WIFI,
                dnsServers = emptyList()
            ),
            probe = probe
        )

        assertEquals(0, probes)
        assertEquals(DnsCheckProbeStatus.UNAVAILABLE, state.probeStatus)
        assertNull(state.resolutionLatencyMs)
        assertNull(state.resolvedExitDnsIp)
        assertTrue(state.errorMessage!!.contains("No active system DNS server"))
    }

    @Test
    fun `vpn doh check tests only the configured upstream and never substitutes another provider`() = runBlocking {
        val endpoints = mutableListOf<ConnectedDnsEndpoint>()
        val prefs = FirewallPreferencesState(
            isFirewallEnabled = true,
            isAdBlockerEnabled = true,
            useDohUpstream = true,
            selectedUpstreamDns = UpstreamDnsServer.ADGUARD_DNS
        )
        val probe = ConnectedDnsProbe { target, _, _ ->
            endpoints += target
            ConnectedDnsProbeOutcome.Failed("HTTP 503")
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = prefs,
            vpnState = VpnRuntimeState(isServiceRunning = true, isTunnelActive = true),
            connectionDetails = wifiDetails,
            probe = probe
        )

        assertEquals(
            listOf(ConnectedDnsEndpoint.Doh("https://dns.adguard-dns.com/dns-query")),
            endpoints
        )
        assertEquals(DnsCheckProbeStatus.FAILED, state.probeStatus)
        assertNull(state.resolutionLatencyMs)
        assertNull(state.resolvedExitDnsIp)
        assertTrue(state.errorMessage!!.contains("dns.adguard-dns.com"))
    }

    @Test
    fun `vpn udp check targets the configured provider address`() = runBlocking {
        var endpoint: ConnectedDnsEndpoint? = null
        val prefs = FirewallPreferencesState(
            isFirewallEnabled = true,
            isAdBlockerEnabled = true,
            useDohUpstream = false,
            selectedUpstreamDns = UpstreamDnsServer.QUAD9_SECURITY
        )
        val probe = ConnectedDnsProbe { target, _, _ ->
            endpoint = target
            ConnectedDnsProbeOutcome.Success("9.9.9.9", 12)
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = prefs,
            vpnState = VpnRuntimeState(isServiceRunning = true, isTunnelActive = true),
            connectionDetails = wifiDetails,
            probe = probe
        )

        assertEquals(ConnectedDnsEndpoint.Udp("9.9.9.9"), endpoint)
        assertEquals(DnsCheckProbeStatus.SUCCESS, state.probeStatus)
        assertEquals("9.9.9.9", state.resolvedExitDnsIp)
        assertEquals("Quad9 Threat Shield", state.resolvedExitDnsOrg)
        assertEquals(12, state.resolutionLatencyMs)
    }

    @Test
    fun `android private dns hostname is probed directly over dot`() = runBlocking {
        var endpoint: ConnectedDnsEndpoint? = null
        val details = ConnectionDetails(
            activeNetworkType = ActiveNetworkType.MOBILE_DATA,
            isPrivateDnsActive = true,
            privateDnsMode = "hostname",
            privateDnsHostname = "one.one.one.one",
            dnsServers = listOf("8.8.8.8")
        )
        val probe = ConnectedDnsProbe { target, _, _ ->
            endpoint = target
            ConnectedDnsProbeOutcome.Success("1.1.1.1", 21)
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = offlinePrefs,
            vpnState = stoppedVpn,
            connectionDetails = details,
            probe = probe
        )

        assertEquals(ConnectedDnsEndpoint.Dot("one.one.one.one"), endpoint)
        assertEquals(DnsCheckProbeStatus.SUCCESS, state.probeStatus)
        assertEquals("one.one.one.one", state.resolvedExitDnsIp)
        assertEquals("Cloudflare 1.1.1.1", state.resolvedExitDnsOrg)
        assertEquals(21, state.resolutionLatencyMs)
    }

    @Test
    fun `verified vpn doh resolver shows the configured doh host and not the answer ip`() = runBlocking {
        val prefs = FirewallPreferencesState(
            isFirewallEnabled = true,
            isAdBlockerEnabled = true,
            useDohUpstream = true,
            selectedUpstreamDns = UpstreamDnsServer.ADGUARD_DNS
        )
        val probe = ConnectedDnsProbe { _, _, _ ->
            ConnectedDnsProbeOutcome.Success(answerIp = "93.184.216.34", latencyMs = 23)
        }

        val state = DnsConnectionChecker.runLiveDnsCheck(
            context = context,
            prefs = prefs,
            vpnState = VpnRuntimeState(isServiceRunning = true, isTunnelActive = true),
            connectionDetails = wifiDetails,
            probe = probe
        )

        assertEquals(DnsCheckProbeStatus.SUCCESS, state.probeStatus)
        assertEquals("dns.adguard-dns.com", state.resolvedExitDnsIp)
        assertEquals("AdGuard DNS", state.resolvedExitDnsOrg)
        assertEquals(23, state.resolutionLatencyMs)
        assertTrue(state.summary.contains("dns.adguard-dns.com"))
        assertTrue(state.summary.contains("AdGuard DNS"))
        assertTrue(!state.summary.contains("93.184.216.34"))
    }

    // ---- Connected DNS response parsing regressions ----------------------------------------

    private val probeQuery = com.aistudio.netgate.service.dns.DnsResponseBuilder.buildQueryPayload(
        domain = CONNECTED_DNS_PROBE_HOST,
        qType = com.aistudio.netgate.service.dns.DnsRecordType.A,
        transactionId = 0x4D43
    )

    @Test
    fun `connected dns parser accepts a valid A response`() {
        val response = dnsResponse()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34")
            .build()

        assertEquals(
            ConnectedDnsAnswerResult.Resolved("93.184.216.34"),
            parseConnectedDnsResponse(probeQuery, response)
        )
        assertEquals("93.184.216.34", parseConnectedDnsAnswer(probeQuery, response))
    }

    @Test
    fun `connected dns parser follows a CNAME chain to its A record`() {
        val response = dnsResponse()
            .question("example.com", 1)
            .answerName("example.com", type = 5, value = "edge.example.net")
            .answerName("edge.example.net", type = 5, value = "final.example.net")
            .answerA("final.example.net", "203.0.113.9")
            .build()

        assertEquals(
            ConnectedDnsAnswerResult.Resolved("203.0.113.9"),
            parseConnectedDnsResponse(probeQuery, response)
        )
    }

    @Test
    fun `connected dns parser reports an empty answer as NODATA and never resolves it`() {
        val response = dnsResponse()
            .question("example.com", 1)
            .build(rcode = 0)

        val result = parseConnectedDnsResponse(probeQuery, response)
        assertEquals(ConnectedDnsAnswerResult.EmptyAnswer, result)
        assertNull(parseConnectedDnsAnswer(probeQuery, response))
        assertTrue(result.failureDescription(CONNECTED_DNS_PROBE_HOST)!!.contains("NODATA"))
    }

    @Test
    fun `connected dns parser distinguishes NXDOMAIN`() {
        val response = dnsResponse()
            .question("example.com", 1)
            .build(rcode = 3)

        val result = parseConnectedDnsResponse(probeQuery, response)
        assertEquals(ConnectedDnsAnswerResult.NxDomain, result)
        assertTrue(result.failureDescription(CONNECTED_DNS_PROBE_HOST)!!.contains("NXDOMAIN"))
    }

    @Test
    fun `connected dns parser distinguishes SERVFAIL`() {
        val response = dnsResponse()
            .question("example.com", 1)
            .build(rcode = 2)

        val result = parseConnectedDnsResponse(probeQuery, response)
        assertEquals(ConnectedDnsAnswerResult.ServFail, result)
        assertTrue(result.failureDescription(CONNECTED_DNS_PROBE_HOST)!!.contains("SERVFAIL"))
    }

    @Test
    fun `connected dns parser rejects malformed responses`() {
        val valid = dnsResponse()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34")
            .build()
        val shortened = valid.copyOf(valid.size - 3)
        val wrongId = valid.copyOf().also { it[0] = 0x00 }
        val notResponse = valid.copyOf().also { it[2] = (it[2].toInt() and 0x7F).toByte() }

        listOf(shortened, wrongId, notResponse, ByteArray(4)).forEach { malformed ->
            assertEquals(
                ConnectedDnsAnswerResult.Malformed,
                parseConnectedDnsResponse(probeQuery, malformed)
            )
        }
    }

    @Test
    fun `connected dns parser reports a valid response without an A answer separately`() {
        val response = dnsResponse()
            .question("example.com", 1)
            .answerName("example.com", type = 5, value = "edge.example.net")
            .build()

        val result = parseConnectedDnsResponse(probeQuery, response)
        assertEquals(ConnectedDnsAnswerResult.NoAAnswer, result)
        assertNull(parseConnectedDnsAnswer(probeQuery, response))
        assertTrue(result.failureDescription(CONNECTED_DNS_PROBE_HOST)!!.contains("no usable A"))
    }

    private class TestDnsResponseBuilder {
        private val questions = mutableListOf<ByteArray>()
        private val answers = mutableListOf<ByteArray>()

        fun question(name: String, type: Int): TestDnsResponseBuilder {
            questions += nameToWire(name) + u16(type) + u16(1)
            return this
        }

        fun answerA(name: String, address: String, ttl: Long = 60): TestDnsResponseBuilder {
            val rdata = address.split('.').map { it.toInt().toByte() }.toByteArray()
            answers += answer(name, type = 1, ttl = ttl, rdata = rdata)
            return this
        }

        fun answerName(
            name: String,
            type: Int,
            value: String,
            ttl: Long = 60
        ): TestDnsResponseBuilder {
            answers += answer(name, type = type, ttl = ttl, rdata = nameToWire(value))
            return this
        }

        fun build(rcode: Int = 0, isResponse: Boolean = true): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            out.write(byteArrayOf(0x4D, 0x43)) // same transaction id as the probe query
            val flags = (if (isResponse) 0x8000 else 0x0000) or 0x0100 or (rcode and 0x0F)
            out.write(u16(flags))
            out.write(u16(questions.size))
            out.write(u16(answers.size))
            out.write(byteArrayOf(0, 0, 0, 0))
            questions.forEach { out.write(it) }
            answers.forEach { out.write(it) }
            return out.toByteArray()
        }

        private fun answer(name: String, type: Int, ttl: Long, rdata: ByteArray): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            out.write(nameToWire(name))
            out.write(u16(type))
            out.write(u16(1))
            out.write(
                byteArrayOf(
                    ((ttl ushr 24) and 0xFF).toByte(),
                    ((ttl ushr 16) and 0xFF).toByte(),
                    ((ttl ushr 8) and 0xFF).toByte(),
                    (ttl and 0xFF).toByte()
                )
            )
            out.write(u16(rdata.size))
            out.write(rdata)
            return out.toByteArray()
        }

        private fun nameToWire(name: String): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            name.trim('.').split('.').filter { it.isNotEmpty() }.forEach { label ->
                val bytes = label.toByteArray(Charsets.US_ASCII)
                out.write(bytes.size)
                out.write(bytes)
            }
            out.write(0)
            return out.toByteArray()
        }

        private fun u16(value: Int): ByteArray =
            byteArrayOf(((value ushr 8) and 0xFF).toByte(), (value and 0xFF).toByte())
    }

    private fun dnsResponse(): TestDnsResponseBuilder = TestDnsResponseBuilder()
}
