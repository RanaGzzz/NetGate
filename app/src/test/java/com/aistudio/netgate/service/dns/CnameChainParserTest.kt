package com.aistudio.netgate.service.dns

import com.aistudio.netgate.service.dns.CnameChainParser
import com.aistudio.netgate.service.dns.CnameObservationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class CnameChainParserTest {

    @Test
    fun `no cname records reports none`() {
        val response = builder()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34", 300)
            .build()

        val observation = CnameChainParser.observe(response, "example.com")

        assertEquals(CnameObservationStatus.NONE, observation.status)
        assertTrue(observation.links.isEmpty())
        assertEquals("example.com", observation.finalTarget)
        assertFalse(observation.hasCycle)
        assertFalse(observation.truncatedByHopLimit)
    }

    @Test
    fun `single hop cname is observed with ttl`() {
        val response = builder()
            .question("www.example.com", 1)
            .answerCname("www.example.com", "edge.example.com", 300)
            .answerA("edge.example.com", "93.184.216.34", 60)
            .build()

        val observation = CnameChainParser.observe(response, "www.example.com")

        assertEquals(CnameObservationStatus.OBSERVED, observation.status)
        assertEquals(1, observation.links.size)
        assertEquals("www.example.com", observation.links[0].owner)
        assertEquals("edge.example.com", observation.links[0].target)
        assertEquals(300L, observation.links[0].ttlSeconds)
        assertEquals(listOf("www.example.com", "edge.example.com"), observation.chain)
        assertEquals("edge.example.com", observation.finalTarget)
    }

    @Test
    fun `multi hop cname preserves intermediate relationships and ttls`() {
        val response = builder()
            .question("www.example.com", 1)
            .answerCname("www.example.com", "edge.example.com", 300)
            .answerCname("edge.example.com", "origin.example.com", 120)
            .answerA("origin.example.com", "93.184.216.34", 60)
            .build()

        val observation = CnameChainParser.observe(response, "www.example.com")

        assertEquals(CnameObservationStatus.OBSERVED, observation.status)
        assertEquals(2, observation.links.size)
        assertEquals("origin.example.com", observation.links[1].target)
        assertEquals(120L, observation.links[1].ttlSeconds)
        assertEquals(
            listOf("www.example.com", "edge.example.com", "origin.example.com"),
            observation.chain
        )
        assertEquals("origin.example.com", observation.finalTarget)
    }

    @Test
    fun `unrelated cname records are still reported as links`() {
        val response = builder()
            .question("www.example.com", 1)
            .answerCname("www.example.com", "edge.example.com", 300)
            .answerCname("other.example.com", "foo.example.com", 45)
            .answerA("edge.example.com", "93.184.216.34", 60)
            .build()

        val observation = CnameChainParser.observe(response, "www.example.com")

        assertEquals(2, observation.links.size)
        assertEquals(CnameObservationStatus.OBSERVED, observation.status)
        assertEquals("edge.example.com", observation.finalTarget)
    }

    @Test
    fun `cname cycle is detected`() {
        val response = builder()
            .question("www.example.com", 1)
            .answerCname("www.example.com", "edge.example.com", 300)
            .answerCname("edge.example.com", "www.example.com", 120)
            .build()

        val observation = CnameChainParser.observe(response, "www.example.com")

        assertTrue(observation.hasCycle)
        assertNull(observation.finalTarget)
        assertEquals(2, observation.links.size)
    }

    @Test
    fun `hop limit is enforced`() {
        val responseBuilder = builder().question("host0.example.com", 1)
        for (index in 0 until CnameChainParser.MAX_HOPS + 1) {
            responseBuilder.answerCname(
                "host$index.example.com",
                "host${index + 1}.example.com",
                60
            )
        }
        val response = responseBuilder.build()

        val observation = CnameChainParser.observe(response, "host0.example.com")

        assertTrue(observation.truncatedByHopLimit)
        assertNull(observation.finalTarget)
        assertEquals(CnameChainParser.MAX_HOPS + 1, observation.links.size)
        assertTrue(observation.links.size >= CnameChainParser.MAX_HOPS)
    }

    @Test
    fun `different ttls are preserved`() {
        val response = builder()
            .question("www.example.com", 1)
            .answerCname("www.example.com", "edge.example.com", 300)
            .answerCname("edge.example.com", "origin.example.com", 42)
            .build()

        val observation = CnameChainParser.observe(response, "www.example.com")

        assertEquals(300L, observation.links[0].ttlSeconds)
        assertEquals(42L, observation.links[1].ttlSeconds)
    }

    @Test
    fun `malformed response reports unavailable`() {
        val response = builder()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34", 60)
            .build()
            .copyOf(8)

        val observation = CnameChainParser.observe(response, "example.com")

        assertEquals(CnameObservationStatus.UNAVAILABLE, observation.status)
        assertTrue(observation.links.isEmpty())
        assertNull(observation.finalTarget)
    }

    @Test
    fun `truncated response reports unavailable`() {
        val response = builder()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34", 60)
            .build()
            .copyOfRange(0, 20)

        val observation = CnameChainParser.observe(response, "example.com")

        assertEquals(CnameObservationStatus.UNAVAILABLE, observation.status)
    }

    @Test
    fun `nxdomain reports unavailable`() {
        val response = builder()
            .question("missing.example.com", 1)
            .build(rcode = 3)

        val observation = CnameChainParser.observe(response, "missing.example.com")

        assertEquals(CnameObservationStatus.UNAVAILABLE, observation.status)
        assertTrue(observation.links.isEmpty())
        assertNull(observation.finalTarget)
    }

    @Test
    fun `servfail reports unavailable`() {
        val response = builder()
            .question("broken.example.com", 1)
            .build(rcode = 2)

        val observation = CnameChainParser.observe(response, "broken.example.com")

        assertEquals(CnameObservationStatus.UNAVAILABLE, observation.status)
    }

    @Test
    fun `nodata reports none`() {
        val response = builder()
            .question("empty.example.com", 28)
            .build()

        val observation = CnameChainParser.observe(response, "empty.example.com")

        assertEquals(CnameObservationStatus.NONE, observation.status)
        assertTrue(observation.links.isEmpty())
        assertEquals("empty.example.com", observation.finalTarget)
    }

    @Test
    fun `null payload reports unavailable`() {
        val observation = CnameChainParser.observe(null, "example.com")

        assertEquals(CnameObservationStatus.UNAVAILABLE, observation.status)
        assertTrue(observation.links.isEmpty())
        assertNull(observation.finalTarget)
    }

    @Test
    fun `empty queried host reports unavailable`() {
        val response = builder()
            .question("example.com", 1)
            .answerA("example.com", "93.184.216.34", 60)
            .build()

        val observation = CnameChainParser.observe(response, "   ")

        assertEquals(CnameObservationStatus.UNAVAILABLE, observation.status)
    }

    private fun builder() = ResponseBuilder()

    private class ResponseBuilder {
        private val questions = mutableListOf<ByteArray>()
        private val answers = mutableListOf<ByteArray>()

        fun question(name: String, type: Int): ResponseBuilder {
            questions += nameToWire(name) + u16(type) + u16(1)
            return this
        }

        fun answerA(name: String, address: String, ttl: Long = 60): ResponseBuilder {
            val rdata = address.split('.').map { it.toInt().toByte() }.toByteArray()
            answers += answer(name, type = 1, ttl = ttl, rdata = rdata)
            return this
        }

        fun answerCname(name: String, value: String, ttl: Long = 60): ResponseBuilder {
            answers += answer(name, type = 5, ttl = ttl, rdata = nameToWire(value))
            return this
        }

        fun build(rcode: Int = 0): ByteArray {
            val header = ByteArrayOutputStream()
            header.write(0x12); header.write(0x34)
            header.write(0x81); header.write(rcode and 0x0F)
            header.write((questions.size ushr 8) and 0xFF); header.write(questions.size and 0xFF)
            header.write((answers.size ushr 8) and 0xFF); header.write(answers.size and 0xFF)
            header.write(0x00); header.write(0x00)
            header.write(0x00); header.write(0x00)

            val out = ByteArrayOutputStream()
            out.write(header.toByteArray())
            questions.forEach { out.write(it) }
            answers.forEach { out.write(it) }
            return out.toByteArray()
        }

        private fun answer(name: String, type: Int, ttl: Long, rdata: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(nameToWire(name))
            out.write(u16(type))
            out.write(u16(1))
            out.write(u32(ttl))
            out.write(u16(rdata.size))
            out.write(rdata)
            return out.toByteArray()
        }

        private fun nameToWire(name: String): ByteArray {
            val out = ByteArrayOutputStream()
            name.trim().trimEnd('.').split('.').filter { it.isNotEmpty() }.forEach { label ->
                val bytes = label.toByteArray(Charsets.US_ASCII)
                out.write(bytes.size)
                out.write(bytes)
            }
            out.write(0)
            return out.toByteArray()
        }

        private fun u16(value: Int): ByteArray =
            byteArrayOf((value ushr 8).toByte(), (value and 0xFF).toByte())

        private fun u32(value: Long): ByteArray =
            byteArrayOf(
                ((value ushr 24) and 0xFF).toByte(),
                ((value ushr 16) and 0xFF).toByte(),
                ((value ushr 8) and 0xFF).toByte(),
                (value and 0xFF).toByte()
            )
    }
}
