package com.aistudio.netgate.testcenter.probe

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext

data class FixtureRequest(
    val runId: String?,
    val requestId: String?,
    val method: String,
    val path: String
)

/**
 * Minimal loopback-only HTTP/HTTPS fixture server for instrumented feasibility probes.
 *
 * It is not a VPN fixture and does not prove blocking. It only records independent
 * server-side receipt of synthetic requests.
 */
class LocalFixtureServer(
    private val sslContext: SSLContext? = null
) {
    private val records = ConcurrentLinkedQueue<FixtureRequest>()
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    @Volatile
    private var running = false

    val isHttps: Boolean
        get() = sslContext != null

    fun start() {
        if (running) return
        val socket = if (sslContext != null) {
            sslContext.serverSocketFactory.createServerSocket(
                0, 50, InetAddress.getByName("127.0.0.1")
            )
        } else {
            ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        }
        serverSocket = socket
        running = true
        acceptThread = Thread {
            while (running) {
                try {
                    val client = socket.accept()
                    executor.execute { handle(client) }
                } catch (_: Throwable) {
                    // Socket closed during shutdown.
                }
            }
        }.also {
            it.isDaemon = true
            it.name = "netgate-fixture-accept"
            it.start()
        }
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { acceptThread?.join(1_000) }
        acceptThread = null
        executor.shutdownNow()
        runCatching { executor.awaitTermination(1_000, TimeUnit.MILLISECONDS) }
    }

    val port: Int
        get() = serverSocket?.localPort ?: -1

    fun baseUrl(): String {
        val scheme = if (isHttps) "https" else "http"
        return "$scheme://127.0.0.1:$port"
    }

    fun requests(runId: String? = null, requestId: String? = null): List<FixtureRequest> {
        return records.filter { record ->
            (runId == null || record.runId == runId) &&
                (requestId == null || record.requestId == requestId)
        }.toList()
    }

    fun clearRecords() {
        records.clear()
    }

    private fun handle(client: Socket) {
        try {
            client.soTimeout = 2_000
            val input = client.getInputStream()
            val raw = readHeaders(input)
            val lines = raw.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0).orEmpty()
            val path = parts.getOrNull(1).orEmpty()
            var runId: String? = null
            var requestId: String? = null
            for (line in lines.drop(1)) {
                val index = line.indexOf(':')
                if (index <= 0) continue
                val name = line.substring(0, index).trim()
                val value = line.substring(index + 1).trim()
                if (name.equals("X-Run-Id", ignoreCase = true)) runId = value
                if (name.equals("X-Request-Id", ignoreCase = true)) requestId = value
            }
            records.add(FixtureRequest(runId, requestId, method, path))
            val body = "ok".toByteArray(Charsets.UTF_8)
            val response = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/plain; charset=utf-8\r\n" +
                "Content-Length: ${body.size}\r\n" +
                "Connection: close\r\n\r\n"
            client.getOutputStream().apply {
                write(response.toByteArray(Charsets.US_ASCII))
                write(body)
                flush()
            }
        } catch (_: Throwable) {
            // Client disconnected or fixture is shutting down.
        } finally {
            runCatching { client.close() }
        }
    }

    private fun readHeaders(input: InputStream): String {
        val output = ByteArrayOutputStream()
        var matched = 0
        while (true) {
            val value = input.read()
            if (value == -1) break
            output.write(value)
            matched = when {
                (matched == 0 || matched == 2) && value == '\r'.code -> matched + 1
                (matched == 1 || matched == 3) && value == '\n'.code -> matched + 1
                else -> 0
            }
            if (matched == 4) break
        }
        return output.toString(Charsets.US_ASCII.name())
    }
}
