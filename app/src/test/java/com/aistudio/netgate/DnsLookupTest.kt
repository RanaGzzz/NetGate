package com.aistudio.netgate

import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.network.DnsLookupEngine
import com.aistudio.netgate.data.network.DnsLookupTarget
import com.aistudio.netgate.data.network.DnsLookupTransport
import com.aistudio.netgate.data.network.DnsLookupType
import com.aistudio.netgate.service.dns.DnsAnswerParser
import com.aistudio.netgate.service.dns.DnsResolutionContext
import com.aistudio.netgate.service.dns.DnsSocketPolicy
import com.aistudio.netgate.service.dns.DnsUpstreamResponse
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

/**
 * DNS lookup tool contract.
 *
 * The pieces that matter: input validation rejects what a DNS query cannot carry (with a reason),
 * the answer parser reports real records and never invents one, and a lookup is bounded in time and
 * surfaces the resolver's own failure instead of an empty list.
 */
class DnsLookupTest {

    // ---- Input validation -------------------------------------------------------------------

    @Test
    fun `a plain domain is accepted and normalized`() {
        val target = DnsLookupEngine.parseTarget("  Example.COM.  ")
        assertEquals(DnsLookupTarget.Host("example.com"), target)
    }

    @Test
    fun `underscored service names are accepted`() {
        assertEquals(
            DnsLookupTarget.Host("_dmarc.example.com"),
            DnsLookupEngine.parseTarget("_dmarc.example.com")
        )
    }

    @Test
    fun `invalid input is rejected with a reason`() {
        val cases = mapOf(
            "" to "Enter a domain name",
            "   " to "Enter a domain name",
            "two words.com" to "spaces",
            "https://example.com" to "hostname only",
            "example.com/path" to "hostname only",
            "1.1.1.1" to "IP address",
            "2606:4700::1111" to "IP address",
            "localhost" to "full domain name",
            "example..com" to "two dots",
            "-bad.example.com" to "hyphen",
            "bad-.example.com" to "hyphen",
            "exa mple.com" to "spaces",
            "example.com!" to "only contain"
        )
        cases.forEach { (input, expected) ->
            val target = DnsLookupEngine.parseTarget(input)
            assertTrue("expected rejection for '$input'", target is DnsLookupTarget.Invalid)
            val reason = (target as DnsLookupTarget.Invalid).reason
            assertTrue("'$input' should mention '$expected' but said: $reason", reason.contains(expected, ignoreCase = true))
        }
    }

    // ---- Answer parsing ---------------------------------------------------------------------

    @Test
    fun `an A answer is parsed through a compression pointer`() {
        val response = DnsResponseBuilder()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34", ttl = 300)
            .build()

        val parsed = DnsAnswerParser.parse(response)
        assertNotNull(parsed)
        assertEquals(0, parsed!!.rcode)
        assertEquals(1, parsed.answers.size)
        val record = parsed.answers.single()
        assertEquals("A", record.typeLabel)
        assertEquals("example.com", record.name)
        assertEquals(300L, record.ttlSeconds)
        assertEquals("93.184.216.34", record.value)
    }

    @Test
    fun `a CNAME chain and TXT text are parsed`() {
        val response = DnsResponseBuilder()
            .question("www.example.com", 5)
            .answerName("www.example.com", type = 5, value = "edge.example.com")
            .answerTxt("edge.example.com", "v=spf1 -all")
            .build()

        val parsed = DnsAnswerParser.parse(response)
        assertNotNull(parsed)
        val records = parsed!!.answers
        assertEquals(2, records.size)
        assertEquals("CNAME", records[0].typeLabel)
        assertEquals("edge.example.com", records[0].value)
        assertEquals("TXT", records[1].typeLabel)
        assertEquals("v=spf1 -all", records[1].value)
    }

    @Test
    fun `an unknown record type falls back to hex in wire order`() {
        val response = DnsResponseBuilder()
            .question("example.com", 99)
            .answerRaw("example.com", type = 99, rdata = byteArrayOf(0x01, 0xAB.toByte(), 0x7F, 0x00))
            .build()

        val parsed = DnsAnswerParser.parse(response)
        assertNotNull(parsed)
        val record = parsed!!.answers.single()
        assertEquals("TYPE99", record.typeLabel)
        assertEquals("01ab 7f00", record.value)
    }

    @Test
    fun `a query is not parsed as a response`() {
        val query = DnsResponseBuilder().question("example.com", 1).build(isResponse = false)
        assertNull(DnsAnswerParser.parse(query))
    }

    @Test
    fun `a truncated message is rejected instead of guessing`() {
        val response = DnsResponseBuilder()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34")
            .build()
        assertNull(DnsAnswerParser.parse(response.copyOf(response.size - 3)))
    }

    // ---- Engine -----------------------------------------------------------------------------

    @Test
    fun `a lookup reports records, resolver and elapsed time`() = runBlocking {
        val engine = DnsLookupEngine(transport = answering { query -> aAnswerPacket("93.184.216.34") })

        val result = engine.lookup("example.com", DnsLookupType.A, context(), timeoutMs = 2_000)

        assertNull(result.error)
        assertEquals("example.com", result.host)
        assertEquals("Test Resolver", result.resolver)
        assertEquals("DoH (test)", result.transport)
        assertEquals("93.184.216.34", result.records.single().value)
        assertTrue("elapsed time is reported", result.elapsedMs >= 1L)
    }

    @Test
    fun `an empty answer is a success with no records`() = runBlocking {
        val engine = DnsLookupEngine(transport = answering { noRecordsPacket() })

        val result = engine.lookup("v4only.example.com", DnsLookupType.AAAA, context())

        assertNull("nothing missing is not an error", result.error)
        assertTrue(result.records.isEmpty())
    }

    @Test
    fun `nxdomain surfaces the resolver code`() = runBlocking {
        val engine = DnsLookupEngine(transport = answering { rcodePacket(rcode = 3) })

        val result = engine.lookup("missing.example.com", DnsLookupType.A, context())

        assertFalse(result.isSuccess)
        assertTrue(result.error!!.contains("NXDOMAIN"))
    }

    @Test
    fun `no upstream answer is reported, not silently empty`() = runBlocking {
        val engine = DnsLookupEngine(
            transport = DnsLookupTransport { _, _, _ -> DnsUpstreamResponse(payload = null, label = "Test UDP") }
        )

        val result = engine.lookup("example.com", DnsLookupType.A, context())

        assertFalse(result.isSuccess)
        assertTrue(result.error!!.contains("No answer from Test Resolver"))
    }

    @Test
    fun `a slow resolver times out inside the budget`() = runBlocking {
        val engine = DnsLookupEngine(
            transport = DnsLookupTransport { _, _, _ ->
                Thread.sleep(400)
                DnsUpstreamResponse(payload = aAnswerPacket("93.184.216.34"), label = "Slow")
            }
        )

        val result = engine.lookup("example.com", DnsLookupType.A, context(), timeoutMs = 60)

        assertFalse(result.isSuccess)
        assertTrue(result.error!!.contains("within 60 ms"))
        assertTrue("the timeout is measured, not assumed", result.elapsedMs < 400)
    }

    // ---- Fixtures ---------------------------------------------------------------------------

    private fun context() = DnsResolutionContext(
        transportMode = DnsTransportMode.DOH_WITH_FALLBACK,
        useDohUpstream = true,
        dohUrl = "https://example.test/dns-query",
        upstreamTitle = "Test Resolver",
        udpDnsServers = emptyList(),
        antiDnsPoisonEnabled = false,
        socketPolicy = DnsSocketPolicy(
            protectSocket = { true },
            protectDatagramSocket = { true },
            selfDisallowedOnTunnel = false
        )
    )

    private fun answering(payload: (ByteArray) -> ByteArray) = DnsLookupTransport { query, _, _ ->
        DnsUpstreamResponse(payload = payload(query), label = "DoH (test)")
    }

    private fun aAnswerPacket(address: String) = DnsResponseBuilder()
        .question("example.com", 1)
        .answerA("example.com", address)
        .build()

    private fun noRecordsPacket() = DnsResponseBuilder().question("v4only.example.com", 28).build()

    private fun rcodePacket(rcode: Int) = DnsResponseBuilder().question("missing.example.com", 1).build(rcode = rcode)

    /** Minimal DNS message writer, independent of the production query builder. */
    private class DnsResponseBuilder {
        private val questions = mutableListOf<ByteArray>()
        private val answers = mutableListOf<ByteArray>()

        fun question(name: String, type: Int): DnsResponseBuilder {
            questions += nameToWire(name) + u16(type) + u16(1)
            return this
        }

        fun answerA(name: String, address: String, ttl: Long = 60): DnsResponseBuilder {
            val rdata = address.split('.').map { it.toInt().toByte() }.toByteArray()
            answers += answer(name, type = 1, ttl = ttl, rdata = rdata)
            return this
        }

        fun answerName(name: String, type: Int, value: String, ttl: Long = 60): DnsResponseBuilder {
            answers += answer(name, type = type, ttl = ttl, rdata = nameToWire(value))
            return this
        }

        fun answerRaw(name: String, type: Int, rdata: ByteArray, ttl: Long = 60): DnsResponseBuilder {
            answers += answer(name, type = type, ttl = ttl, rdata = rdata)
            return this
        }

        fun answerTxt(name: String, text: String, ttl: Long = 60): DnsResponseBuilder {
            val bytes = text.toByteArray()
            answers += answer(name, type = 16, ttl = ttl, rdata = byteArrayOf(bytes.size.toByte()) + bytes)
            return this
        }

        fun build(rcode: Int = 0, isResponse: Boolean = true): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(byteArrayOf(0x12, 0x34)) // transaction id
            val flags = (if (isResponse) 0x8000 else 0x0000) or 0x0100 or (rcode and 0x0F)
            out.write(u16(flags))
            out.write(u16(questions.size))
            out.write(u16(answers.size))
            out.write(byteArrayOf(0, 0, 0, 0)) // NSCOUNT + ARCOUNT
            questions.forEach { out.write(it) }
            answers.forEach { out.write(it) }
            return out.toByteArray()
        }

        private fun answer(name: String, type: Int, ttl: Long, rdata: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(byteArrayOf(0xC0.toByte(), 0x0C)) // pointer to the question name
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
            val out = ByteArrayOutputStream()
            name.trim('.').split('.').filter { it.isNotEmpty() }.forEach { label ->
                val bytes = label.toByteArray(Charsets.US_ASCII)
                out.write(bytes.size)
                out.write(bytes)
            }
            out.write(0)
            return out.toByteArray()
        }

        private fun u16(value: Int) = byteArrayOf(((value ushr 8) and 0xFF).toByte(), (value and 0xFF).toByte())
    }

}
