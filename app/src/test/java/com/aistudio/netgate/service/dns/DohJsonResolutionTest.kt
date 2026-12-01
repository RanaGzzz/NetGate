package com.aistudio.netgate.service.dns

import com.aistudio.netgate.service.AdBlockFilterEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * The JSON (`application/dns-json`) lookup used to bootstrap WARP/VPN Gate endpoints must share the
 * pooled DoH client: one connection for repeated lookups, bounded body reads, and cancellation when
 * the tunnel or network goes away.
 */
@RunWith(RobolectricTestRunner::class)
class DohJsonResolutionTest {

    private val servers = mutableListOf<JsonDohServer>()

    @Before
    fun resetPool() {
        AdBlockFilterEngine.closeDohConnections()
    }

    @After
    fun tearDown() {
        servers.forEach { it.close() }
        servers.clear()
        AdBlockFilterEngine.closeDohConnections()
    }

    private fun startServer(
        body: String = ANSWERS,
        status: String = "200 OK",
        delayMs: Long = 0
    ): JsonDohServer {
        val server = JsonDohServer(body, status, delayMs)
        servers += server
        return server
    }

    private fun endpoint(server: JsonDohServer) = "http://127.0.0.1:${server.port}/dns-query"

    @Test
    fun `json answers are parsed, deduped and limited to A records`() {
        val server = startServer()
        val ips = AdBlockFilterEngine.resolveViaDoh("example.com", endpoint(server))
        assertEquals(listOf("1.2.3.4", "5.6.7.8"), ips)
        assertTrue(
            "the query string must carry the encoded name and A type, saw '${server.lastRequestLine}'",
            server.lastRequestLine.contains("name=example.com&type=A")
        )
    }

    @Test
    fun `repeated json lookups reuse one pooled connection`() {
        val server = startServer()
        repeat(3) { assertTrue(AdBlockFilterEngine.resolveViaDoh("example.com", endpoint(server)).isNotEmpty()) }
        assertEquals(3, server.requestCount.get())
        assertEquals("one pooled connection for three lookups", 1, server.connectionCount.get())
    }

    @Test
    fun `non-success status and malformed json yield no answers`() {
        val failing = startServer(status = "500 Internal Server Error")
        assertEquals(emptyList<String>(), AdBlockFilterEngine.resolveViaDoh("example.com", endpoint(failing)))

        val malformed = startServer(body = "{not json")
        assertEquals(emptyList<String>(), AdBlockFilterEngine.resolveViaDoh("example.com", endpoint(malformed)))
    }

    @Test
    fun `an empty domain makes no request`() {
        val server = startServer()
        assertEquals(emptyList<String>(), AdBlockFilterEngine.resolveViaDoh("   ", endpoint(server)))
        assertEquals(0, server.requestCount.get())
    }

    @Test
    fun `draining the pool aborts an in-flight json lookup`() {
        val server = startServer(delayMs = 10_000)
        val done = CountDownLatch(1)
        val result = AtomicReference(listOf("unset"))
        thread(isDaemon = true, name = "json-doh-inflight") {
            result.set(AdBlockFilterEngine.resolveViaDoh("example.com", endpoint(server)))
            done.countDown()
        }
        assertTrue("lookup reached the server", server.awaitRequest(3_000))

        val startedAt = System.nanoTime()
        AdBlockFilterEngine.closeDohConnections()
        assertTrue("lookup aborted", done.await(2, TimeUnit.SECONDS))
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        assertEquals(emptyList<String>(), result.get())
        assertTrue("aborted well before the 10s server delay, took ${elapsedMs}ms", elapsedMs < 2_000)
    }

    /** Minimal keep-alive HTTP/1.1 server answering every request with [body]. */
    private class JsonDohServer(
        private val body: String,
        private val status: String,
        private val delayMs: Long
    ) : Closeable {

        private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        private val threads = CopyOnWriteArrayList<Thread>()
        private val requests = AtomicInteger()
        private val connections = AtomicInteger()

        @Volatile
        private var running = true

        @Volatile
        var lastRequestLine: String = ""

        val port: Int get() = serverSocket.localPort
        val requestCount: AtomicInteger get() = requests
        val connectionCount: AtomicInteger get() = connections

        init {
            threads += thread(isDaemon = true, name = "json-doh-accept") {
                while (running) {
                    val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                    connections.incrementAndGet()
                    threads += thread(isDaemon = true, name = "json-doh-conn") {
                        runCatching { serve(client) }
                    }
                }
            }
        }

        fun awaitRequest(timeoutMs: Int): Boolean {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                if (requests.get() > 0) return true
                Thread.sleep(10)
            }
            return false
        }

        private fun serve(client: Socket) {
            client.use { socket ->
                socket.tcpNoDelay = true
                val input = BufferedInputStream(socket.getInputStream())
                val output = socket.getOutputStream()
                while (running) {
                    val head = readHeaders(input) ?: return
                    lastRequestLine = head.substringBefore("\r\n")
                    val contentLength = CONTENT_LENGTH.find(head)?.groupValues?.get(1)?.toInt() ?: 0
                    if (!drainBody(input, contentLength)) return
                    requests.incrementAndGet()
                    if (delayMs > 0) Thread.sleep(delayMs)
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    val response = "HTTP/1.1 $status\r\n" +
                        "Content-Type: application/dns-json\r\n" +
                        "Content-Length: ${bytes.size}\r\n" +
                        "Connection: keep-alive\r\n\r\n"
                    output.write(response.toByteArray(Charsets.ISO_8859_1))
                    output.write(bytes)
                    output.flush()
                }
            }
        }

        private fun readHeaders(input: InputStream): String? {
            val builder = StringBuilder()
            var matched = 0
            while (true) {
                val read = input.read()
                if (read < 0) return null
                builder.append(read.toChar())
                matched = when {
                    (matched == 0 || matched == 2) && read == '\r'.code -> matched + 1
                    (matched == 1 || matched == 3) && read == '\n'.code -> matched + 1
                    else -> 0
                }
                if (matched == 4) return builder.toString()
            }
        }

        private fun drainBody(input: InputStream, length: Int): Boolean {
            var remaining = length
            val buffer = ByteArray(2048)
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (read < 0) return false
                remaining -= read
            }
            return true
        }

        override fun close() {
            running = false
            runCatching { serverSocket.close() }
            threads.forEach { it.interrupt() }
        }

        private companion object {
            val CONTENT_LENGTH = Regex("(?i)content-length:\\s*(\\d+)")
        }
    }

    private companion object {
        const val ANSWERS = """
            {"Status":0,"Answer":[
              {"name":"example.com","type":1,"TTL":60,"data":"1.2.3.4"},
              {"name":"example.com","type":1,"TTL":60,"data":"1.2.3.4"},
              {"name":"example.com","type":1,"TTL":60,"data":"5.6.7.8"},
              {"name":"example.com","type":28,"TTL":60,"data":"2001:db8::1"},
              {"name":"example.com","type":5,"TTL":60,"data":"alias.example.com"},
              {"name":"example.com","type":1,"TTL":60,"data":"not-an-ip"}
            ]}
        """
    }
}
