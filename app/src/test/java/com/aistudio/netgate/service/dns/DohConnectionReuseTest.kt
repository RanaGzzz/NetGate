package com.aistudio.netgate.service.dns

import com.aistudio.netgate.service.AdBlockFilterEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.InputStream
import java.lang.management.ManagementFactory
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * Behaviour of the pooled DNS-over-HTTPS transport against a real (loopback) HTTP/1.1 server.
 *
 * The point of these tests is connection reuse: before this change every DoH query opened its own
 * connection with `Connection: close`, so every query paid a TCP connect plus a TLS handshake. The
 * server counts its accepted sockets, which is the observable proof that a query reused one.
 *
 * The server speaks cleartext HTTP so the test needs no certificate; TLS itself is OkHttp's
 * untouched default stack.
 */
@RunWith(RobolectricTestRunner::class)
class DohConnectionReuseTest {

    private val servers = mutableListOf<KeepAliveHttpServer>()

    @Before
    fun resetPool() {
        AdBlockFilterEngine.closeDohConnections()
    }

    @After
    fun stopServers() {
        servers.forEach { it.close() }
        servers.clear()
        AdBlockFilterEngine.closeDohConnections()
    }

    private fun startServer(
        status: String = "200 OK",
        forceClose: Boolean = false,
        delayMs: Long = 0,
        responseBytes: Int = 32
    ): KeepAliveHttpServer {
        val server = KeepAliveHttpServer(status, forceClose, delayMs, responseBytes)
        servers += server
        return server
    }

    private fun endpoint(server: KeepAliveHttpServer) = "http://127.0.0.1:${server.port}/dns-query"

    /** A 25-byte `A example` query; only the transaction ID varies between callers. */
    private fun query(txId: Int = 0x1234): ByteArray {
        val dns = ByteArrayOutputStream()
        dns.write((txId ushr 8) and 0xFF)
        dns.write(txId and 0xFF)
        dns.write(0x01); dns.write(0x00) // RD
        dns.write(0x00); dns.write(0x01) // QDCOUNT
        dns.write(ByteArray(6))
        val label = "example".toByteArray()
        dns.write(label.size)
        dns.write(label)
        dns.write(0x00)
        dns.write(0x00); dns.write(DnsRecordType.A)
        dns.write(0x00); dns.write(0x01) // IN
        return dns.toByteArray()
    }

    @Test
    fun `sequential queries reuse a single connection`() {
        val server = startServer()
        repeat(8) { i ->
            val response = AdBlockFilterEngine.forwardDnsOverHttps(query(txId = 0x1000 + i), endpoint(server))
            assertNotNull("query $i answered", response)
            assertEquals(32, response!!.size)
        }
        assertEquals("8 queries served", 8, server.requestCount.get())
        assertEquals("one pooled connection", 1, server.connectionCount.get())
    }

    @Test
    fun `a server that closes forces one connection per query`() {
        val server = startServer(forceClose = true)
        repeat(4) { i ->
            assertNotNull(AdBlockFilterEngine.forwardDnsOverHttps(query(txId = 0x2000 + i), endpoint(server)))
        }
        assertEquals(4, server.requestCount.get())
        assertEquals("no reuse when the peer closes", 4, server.connectionCount.get())
    }

    @Test
    fun `non-success status is rejected`() {
        val server = startServer(status = "503 Service Unavailable")
        assertNull(AdBlockFilterEngine.forwardDnsOverHttps(query(), endpoint(server)))
    }

    @Test
    fun `short body is rejected`() {
        val server = startServer(responseBytes = 8)
        assertNull(AdBlockFilterEngine.forwardDnsOverHttps(query(), endpoint(server)))
    }

    @Test
    fun `oversized body is rejected`() {
        val server = startServer(responseBytes = 70_000)
        assertNull(AdBlockFilterEngine.forwardDnsOverHttps(query(), endpoint(server)))
    }

    @Test
    fun `malformed payload is rejected without a request`() {
        val server = startServer()
        assertNull(AdBlockFilterEngine.forwardDnsOverHttps(ByteArray(4), endpoint(server)))
        assertEquals(0, server.requestCount.get())
    }

    @Test
    fun `draining the pool cancels an in-flight query`() {
        val server = startServer(delayMs = 10_000)
        val done = CountDownLatch(1)
        val result = AtomicReference<ByteArray?>(ByteArray(0))
        thread(isDaemon = true, name = "doh-inflight") {
            result.set(AdBlockFilterEngine.forwardDnsOverHttps(query(), endpoint(server)))
            done.countDown()
        }
        assertTrue("request reached the server", server.awaitRequest(3_000))

        val startedAt = System.nanoTime()
        AdBlockFilterEngine.closeDohConnections()
        assertTrue("call aborted", done.await(2, TimeUnit.SECONDS))
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        assertNull(result.get())
        assertTrue("aborted well before the 10s server delay, took ${elapsedMs}ms", elapsedMs < 2_000)
    }

    @Test
    fun `measures request cost with and without connection reuse`() {
        val reused = startServer()
        val closed = startServer(forceClose = true)
        val warmup = 3
        repeat(warmup) { AdBlockFilterEngine.forwardDnsOverHttps(query(), endpoint(reused)) }
        repeat(warmup) { AdBlockFilterEngine.forwardDnsOverHttps(query(), endpoint(closed)) }

        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val iterations = 20

        val beforeReuse = threads.currentThreadAllocatedBytes
        val beforeReuseCpu = threads.currentThreadCpuTime
        val reuseNanos = measure(iterations) { i ->
            AdBlockFilterEngine.forwardDnsOverHttps(query(txId = 0x3000 + i), endpoint(reused))
        }
        val reuseBytes = threads.currentThreadAllocatedBytes - beforeReuse
        val reuseCpu = threads.currentThreadCpuTime - beforeReuseCpu

        val beforeClose = threads.currentThreadAllocatedBytes
        val beforeCloseCpu = threads.currentThreadCpuTime
        val closeNanos = measure(iterations) { i ->
            AdBlockFilterEngine.forwardDnsOverHttps(query(txId = 0x4000 + i), endpoint(closed))
        }
        val closeBytes = threads.currentThreadAllocatedBytes - beforeClose
        val closeCpu = threads.currentThreadCpuTime - beforeCloseCpu

        val pooledLine = "pooled=%.0f us/request, %.0f us CPU/request, %.0f B/request, %d connection(s) for %d requests"
            .format(
                reuseNanos / iterations / 1_000.0,
                reuseCpu / iterations / 1_000.0,
                reuseBytes.toDouble() / iterations,
                reused.connectionCount.get(),
                reused.requestCount.get()
            )
        val closedLine = "new-connection-each=%.0f us/request, %.0f us CPU/request, %.0f B/request, %d connection(s) for %d requests"
            .format(
                closeNanos / iterations / 1_000.0,
                closeCpu / iterations / 1_000.0,
                closeBytes.toDouble() / iterations,
                closed.connectionCount.get(),
                closed.requestCount.get()
            )
        println("doh request cost: $pooledLine | $closedLine")

        assertEquals(warmup + iterations, reused.requestCount.get())
        assertEquals("pooled traffic opened a single connection", 1, reused.connectionCount.get())
        assertEquals("one connection per query without reuse", warmup + iterations, closed.connectionCount.get())
    }

    private fun measure(iterations: Int, block: (Int) -> Unit): Long {
        val startedAt = System.nanoTime()
        repeat(iterations) { block(it) }
        return System.nanoTime() - startedAt
    }

    /**
     * Minimal HTTP/1.1 server: reads a request (with its body) and answers with a fixed payload,
     * keeping the socket open unless [forceClose] is set. Counts sockets and requests.
     */
    private class KeepAliveHttpServer(
        private val status: String,
        private val forceClose: Boolean,
        private val delayMs: Long,
        private val responseBytes: Int
    ) : Closeable {

        private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        private val threads = CopyOnWriteArrayList<Thread>()
        private val requests = AtomicInteger()
        private val connections = AtomicInteger()

        @Volatile
        private var running = true

        val port: Int get() = serverSocket.localPort
        val requestCount: AtomicInteger get() = requests
        val connectionCount: AtomicInteger get() = connections

        init {
            threads += thread(isDaemon = true, name = "keep-alive-accept") {
                while (running) {
                    val client = try {
                        serverSocket.accept()
                    } catch (_: Exception) {
                        break
                    }
                    connections.incrementAndGet()
                    threads += thread(isDaemon = true, name = "keep-alive-conn") {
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
                // Headers and body must leave in one segment: two small writes would trip Nagle
                // against the client's delayed ACK and add a fixed ~40 ms to every keep-alive
                // request, which would look like a client-side cost.
                socket.tcpNoDelay = true
                val input = BufferedInputStream(socket.getInputStream())
                val output = socket.getOutputStream()
                while (running) {
                    val headers = readHeaders(input) ?: return
                    val contentLength = CONTENT_LENGTH.find(headers)?.groupValues?.get(1)?.toInt() ?: 0
                    if (!drainBody(input, contentLength)) return
                    requests.incrementAndGet()
                    if (delayMs > 0) Thread.sleep(delayMs)
                    val body = ByteArray(responseBytes) { 0x11 }
                    val connectionHeader = if (forceClose) "close" else "keep-alive"
                    val head = "HTTP/1.1 $status\r\n" +
                        "Content-Type: application/dns-message\r\n" +
                        "Content-Length: ${body.size}\r\n" +
                        "Connection: $connectionHeader\r\n\r\n"
                    val headBytes = head.toByteArray()
                    val frame = ByteArray(headBytes.size + body.size)
                    headBytes.copyInto(frame)
                    body.copyInto(frame, headBytes.size)
                    output.write(frame)
                    output.flush()
                    if (forceClose) return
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
}
