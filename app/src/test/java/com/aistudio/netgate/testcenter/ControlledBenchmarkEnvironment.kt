package com.aistudio.netgate.testcenter

import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory


data class ControlledHttpRequest(
    val runId: String,
    val requestId: String,
    val method: String,
    val path: String,
    val fixtureId: String?,
    val receivedAtMs: Long
)

data class ControlledHttpFixture(
    val fixtureId: String,
    val statusCode: Int,
    val body: String,
    val contentType: String = "text/plain; charset=utf-8"
)

data class ClientFetchResult(
    val statusCode: Int?,
    val body: String?,
    val succeeded: Boolean,
    val timedOut: Boolean,
    val errorMessage: String?
)

data class ControlledDnsQuery(
    val runId: String?,
    val requestId: String?,
    val queryName: String,
    val receivedAtMs: Long
)

class ControlledHttpBenchmarkServer(
    private val bindHost: String = "127.0.0.1"
) {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getByName(bindHost), 0), 0)
    private val records = ConcurrentLinkedQueue<ControlledHttpRequest>()
    private val fixtures = mutableMapOf<String, ControlledHttpFixture>()
    private val lock = Any()

    init {
        registerFixture("/baseline", ControlledHttpFixture("baseline", 200, "ok"))
        server.createContext("/") { exchange ->
            try {
                exchange.requestBody.use { it.readBytes() }
                val path = exchange.requestURI.path.ifBlank { "/" }
                val runId = exchange.requestHeaders.getFirst("X-Run-Id") ?: "unknown"
                val requestId = exchange.requestHeaders.getFirst("X-Request-Id") ?: UUID.randomUUID().toString()
                val fixture = synchronized(lock) { fixtures[path] }
                val fixtureId = fixture?.fixtureId
                records.add(
                    ControlledHttpRequest(
                        runId = runId,
                        requestId = requestId,
                        method = exchange.requestMethod,
                        path = path,
                        fixtureId = fixtureId,
                        receivedAtMs = System.currentTimeMillis()
                    )
                )
                if (fixture != null) {
                    val bytes = fixture.body.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.set("Content-Type", fixture.contentType)
                    exchange.sendResponseHeaders(fixture.statusCode, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                } else {
                    val bytes = "not found".toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.set("Content-Type", "text/plain; charset=utf-8")
                    exchange.sendResponseHeaders(404, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
            } finally {
                exchange.close()
            }
        }
    }

    fun start(): Boolean {
        return try {
            server.start()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun stop() {
        server.stop(0)
    }

    val boundPort: Int
        get() = server.address.port

    fun baseUrl(): String = "http://$bindHost:$boundPort"

    fun registerFixture(path: String, fixture: ControlledHttpFixture) {
        synchronized(lock) {
            fixtures[path] = fixture
        }
    }

    fun clearFixtures() {
        synchronized(lock) {
            fixtures.clear()
        }
    }

    fun requests(runId: String? = null, requestId: String? = null): List<ControlledHttpRequest> {
        return records.filter { record ->
            (runId == null || record.runId == runId) &&
                (requestId == null || record.requestId == requestId)
        }.toList()
    }

    fun clearRecords() {
        records.clear()
    }

    fun reset() {
        clearRecords()
        clearFixtures()
    }
}

object ControlledHttpClient {
    fun fetch(
        url: String,
        runId: String,
        requestId: String,
        connectTimeoutMs: Int = 2_000,
        readTimeoutMs: Int = 2_000
    ): ClientFetchResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("X-Run-Id", runId)
            connection.setRequestProperty("X-Request-Id", requestId)
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ClientFetchResult(
                statusCode = statusCode,
                body = body,
                succeeded = statusCode in 200..299,
                timedOut = false,
                errorMessage = null
            )
        } catch (e: java.net.SocketTimeoutException) {
            ClientFetchResult(null, null, false, true, e.message)
        } catch (e: Throwable) {
            ClientFetchResult(null, null, false, false, e.message)
        } finally {
            connection?.disconnect()
        }
    }
}

class ControlledDnsBenchmarkServer {
    private val socket = DatagramSocket(0, InetAddress.getByName("127.0.0.1"))
    private val records = ConcurrentLinkedQueue<ControlledDnsQuery>()
    @Volatile
    private var running = true
    private val thread = Thread {
        val buffer = ByteArray(512)
        while (running) {
            try {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val queryName = parseQueryName(packet.data, packet.length)
                val runId = queryName.split(".").getOrNull(1)
                val requestId = queryName.split(".").getOrNull(0)
                records.add(
                    ControlledDnsQuery(
                        runId = runId,
                        requestId = requestId,
                        queryName = queryName,
                        receivedAtMs = System.currentTimeMillis()
                    )
                )
                val response = buildResponse(packet.data, packet.length, queryName)
                val responsePacket = DatagramPacket(response, response.size, packet.address, packet.port)
                socket.send(responsePacket)
            } catch (_: Throwable) {
                // Socket closed during shutdown.
            }
        }
    }

    init {
        thread.isDaemon = true
        thread.start()
    }

    fun stop() {
        running = false
        socket.close()
        thread.join(1_000)
    }

    val boundPort: Int
        get() = socket.localPort

    fun queries(runId: String? = null, requestId: String? = null): List<ControlledDnsQuery> {
        return records.filter { record ->
            (runId == null || record.runId == runId) &&
                (requestId == null || record.requestId == requestId)
        }.toList()
    }

    fun clearRecords() {
        records.clear()
    }

    fun benchmarkQueryName(runId: String, requestId: String): String {
        return "$requestId.$runId.bench.test"
    }

    fun query(
        serverPort: Int,
        queryName: String,
        timeoutMs: Int = 2_000
    ): Boolean {
        val socket = DatagramSocket()
        return try {
            socket.soTimeout = timeoutMs
            val query = buildQuery(queryName)
            val address = InetAddress.getByName("127.0.0.1")
            socket.send(DatagramPacket(query, query.size, address, serverPort))
            val responseBuffer = ByteArray(512)
            val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
            socket.receive(responsePacket)
            true
        } catch (_: Throwable) {
            false
        } finally {
            socket.close()
        }
    }

    private fun parseQueryName(data: ByteArray, length: Int): String {
        var index = 12
        val labels = mutableListOf<String>()
        while (index < length && data[index].toInt() and 0xFF != 0) {
            val labelLength = data[index].toInt() and 0xFF
            if (labelLength == 0 || index + 1 + labelLength > length) break
            labels.add(String(data, index + 1, labelLength, Charsets.US_ASCII))
            index += 1 + labelLength
        }
        return labels.joinToString(".")
    }

    private fun buildResponse(query: ByteArray, length: Int, queryName: String): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(query.copyOfRange(0, 2)) // transaction id
        output.write(byteArrayOf(0x81.toByte(), 0x80.toByte())) // response, no error
        output.write(byteArrayOf(0x00, 0x01)) // qdcount
        output.write(byteArrayOf(0x00, 0x01)) // ancount
        output.write(byteArrayOf(0x00, 0x00)) // nscount
        output.write(byteArrayOf(0x00, 0x00)) // arcount
        // echo question
        var index = 12
        while (index < length && query[index].toInt() and 0xFF != 0) {
            val labelLength = query[index].toInt() and 0xFF
            output.write(query, index, 1 + labelLength)
            index += 1 + labelLength
        }
        output.write(0)
        output.write(query, index + 1, 4) // qtype + qclass
        // answer: pointer to question name, type A, class IN, ttl, rdlength, address
        output.write(byteArrayOf(0xC0.toByte(), 0x0C))
        output.write(byteArrayOf(0x00, 0x01)) // type A
        output.write(byteArrayOf(0x00, 0x01)) // class IN
        output.write(byteArrayOf(0x00, 0x00, 0x00, 0x3C)) // ttl
        output.write(byteArrayOf(0x00, 0x04)) // rdlength
        output.write(byteArrayOf(127, 0, 0, 1))
        return output.toByteArray()
    }

    private fun buildQuery(queryName: String): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(byteArrayOf(0x12, 0x34)) // transaction id
        output.write(byteArrayOf(0x01, 0x00)) // flags
        output.write(byteArrayOf(0x00, 0x01)) // qdcount
        output.write(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        for (label in queryName.split(".")) {
            output.write(label.length)
            output.write(label.toByteArray(Charsets.US_ASCII))
        }
        output.write(0)
        output.write(byteArrayOf(0x00, 0x01)) // type A
        output.write(byteArrayOf(0x00, 0x01)) // class IN
        return output.toByteArray()
    }
}

class ControlledHttpsBenchmarkServer(
    private val bindHost: String = "127.0.0.1"
) {
    private val sslContext: SSLContext
    private val server: com.sun.net.httpserver.HttpsServer
    private val records = ConcurrentLinkedQueue<ControlledHttpRequest>()
    private val fixtures = mutableMapOf<String, ControlledHttpFixture>()
    private val lock = Any()

    init {
        sslContext = createTestSslContext()
        server = com.sun.net.httpserver.HttpsServer.create(
            InetSocketAddress(InetAddress.getByName(bindHost), 0),
            0
        )
        server.httpsConfigurator = object : com.sun.net.httpserver.HttpsConfigurator(sslContext) {
            override fun configure(params: com.sun.net.httpserver.HttpsParameters) {
                params.setSSLParameters(sslContext.defaultSSLParameters)
            }
        }
        registerFixtureInternal("/baseline", ControlledHttpFixture("baseline", 200, "ok"))
        server.createContext("/") { exchange ->
            try {
                exchange.requestBody.use { it.readBytes() }
                val path = exchange.requestURI.path.ifBlank { "/" }
                val runId = exchange.requestHeaders.getFirst("X-Run-Id") ?: "unknown"
                val requestId = exchange.requestHeaders.getFirst("X-Request-Id") ?: UUID.randomUUID().toString()
                val fixture = synchronized(lock) { fixtures[path] }
                val fixtureId = fixture?.fixtureId
                records.add(
                    ControlledHttpRequest(
                        runId = runId,
                        requestId = requestId,
                        method = exchange.requestMethod,
                        path = path,
                        fixtureId = fixtureId,
                        receivedAtMs = System.currentTimeMillis()
                    )
                )
                if (fixture != null) {
                    val bytes = fixture.body.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.set("Content-Type", fixture.contentType)
                    exchange.sendResponseHeaders(fixture.statusCode, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                } else {
                    val bytes = "not found".toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.set("Content-Type", "text/plain; charset=utf-8")
                    exchange.sendResponseHeaders(404, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
            } finally {
                exchange.close()
            }
        }
    }

    fun start(): Boolean {
        return try {
            server.start()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun stop() {
        server.stop(0)
    }

    val boundPort: Int
        get() = server.address.port

    fun baseUrl(): String = "https://localhost:$boundPort"

    fun sslContext(): SSLContext = sslContext

    fun registerFixture(path: String, fixture: ControlledHttpFixture) {
        registerFixtureInternal(path, fixture)
    }

    private fun registerFixtureInternal(path: String, fixture: ControlledHttpFixture) {
        synchronized(lock) {
            fixtures[path] = fixture
        }
    }

    fun requests(runId: String? = null, requestId: String? = null): List<ControlledHttpRequest> {
        return records.filter { record ->
            (runId == null || record.runId == runId) &&
                (requestId == null || record.requestId == requestId)
        }.toList()
    }

    fun clearRecords() {
        records.clear()
    }

    fun reset() {
        clearRecords()
        synchronized(lock) {
            fixtures.clear()
            registerFixtureInternal("/baseline", ControlledHttpFixture("baseline", 200, "ok"))
        }
    }
}

object ControlledHttpsClient {
    fun fetch(
        url: String,
        sslContext: SSLContext,
        runId: String,
        requestId: String,
        connectTimeoutMs: Int = 2_000,
        readTimeoutMs: Int = 2_000,
        verifyHostname: Boolean = true
    ): ClientFetchResult {
        var connection: HttpsURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpsURLConnection
            connection.sslSocketFactory = sslContext.socketFactory
            if (!verifyHostname) {
                connection.hostnameVerifier = javax.net.ssl.HostnameVerifier { _, _ -> true }
            }
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("X-Run-Id", runId)
            connection.setRequestProperty("X-Request-Id", requestId)
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ClientFetchResult(
                statusCode = statusCode,
                body = body,
                succeeded = statusCode in 200..299,
                timedOut = false,
                errorMessage = null
            )
        } catch (e: java.net.SocketTimeoutException) {
            ClientFetchResult(null, null, false, true, e.message)
        } catch (e: Throwable) {
            ClientFetchResult(null, null, false, false, e.message)
        } finally {
            connection?.disconnect()
        }
    }
}

private fun createTestSslContext(): SSLContext {
    val keytool = java.io.File(System.getProperty("java.home"), "bin/keytool.exe")
        .takeIf { it.exists() }
        ?: java.io.File(System.getProperty("java.home"), "bin/keytool").takeIf { it.exists() }
        ?: throw IllegalStateException("keytool not found")
    val keyStoreFile = java.io.File.createTempFile("netgate-test-", ".p12")
    keyStoreFile.delete()
    val process = ProcessBuilder(
        keytool.absolutePath,
        "-genkeypair",
        "-alias", "netgate-test",
        "-keyalg", "RSA",
        "-keysize", "2048",
        "-validity", "365",
        "-keystore", keyStoreFile.absolutePath,
        "-storetype", "PKCS12",
        "-storepass", "changeit",
        "-keypass", "changeit",
        "-dname", "CN=localhost",
        "-ext", "SAN=dns:localhost,ip:127.0.0.1"
    ).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    if (process.waitFor() != 0) {
        throw IllegalStateException("keytool failed: $output")
    }
    val keyStore = java.security.KeyStore.getInstance("PKCS12")
    keyStoreFile.inputStream().use { input ->
        keyStore.load(input, "changeit".toCharArray())
    }
    val keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
    keyManagerFactory.init(keyStore, "changeit".toCharArray())
    val trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    trustManagerFactory.init(keyStore)
    val sslContext = SSLContext.getInstance("TLS")
    sslContext.init(keyManagerFactory.keyManagers, trustManagerFactory.trustManagers, java.security.SecureRandom())
    keyStoreFile.delete()
    return sslContext
}
