package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.service.AdBlockFilterEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdFilterDownloadLifecycleTest {

    private lateinit var context: Context
    private val createdIds = mutableListOf<String>()
    private val servers = mutableListOf<ServerSocket>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        createdIds.forEach { AdBlockFilterEngine.deleteCacheFiles(context, it) }
        createdIds.clear()
        servers.forEach { runCatching { it.close() } }
        servers.clear()
    }

    private fun id(name: String): String {
        val value = "download_$name"
        createdIds += value
        return value
    }

    private fun list(id: String, url: String): AdFilterListEntity = AdFilterListEntity(
        id = id,
        title = id,
        description = "",
        sourceUrl = url,
        category = "Ads",
        isEnabled = true
    )

    private fun startServer(handler: (Socket) -> Unit): ServerSocket {
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        servers += server
        Thread {
            while (!server.isClosed) {
                val client = try {
                    server.accept()
                } catch (e: Exception) {
                    break
                }
                Thread {
                    try {
                        handler(client)
                    } catch (e: Exception) {
                        runCatching { client.close() }
                    }
                }.start()
            }
        }.start()
        return server
    }

    private fun endpoint(server: ServerSocket): String =
        "http://127.0.0.1:${server.localPort}/list.txt"

    private fun readRequest(input: java.io.InputStream) {
        val reader = BufferedReader(InputStreamReader(input))
        var line = reader.readLine()
        while (!line.isNullOrEmpty()) {
            line = reader.readLine()
        }
    }

    private fun writeResponse(
        socket: Socket,
        status: String = "200 OK",
        headers: Map<String, String> = mapOf("Content-Type" to "text/plain"),
        body: ByteArray = ByteArray(0)
    ) {
        val output = socket.getOutputStream()
        output.write("HTTP/1.1 $status\r\n".toByteArray())
        headers.forEach { (key, value) -> output.write("$key: $value\r\n".toByteArray()) }
        if (!headers.containsKey("Content-Length")) {
            output.write("Content-Length: ${body.size}\r\n".toByteArray())
        }
        output.write("Connection: close\r\n\r\n".toByteArray())
        if (body.isNotEmpty()) output.write(body)
        output.flush()
    }

    @Test
    fun successfulDownloadRemainsCompatible() {
        val id = id("success")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, body = "ad.example.com\ntracker.example.com\n".toByteArray())
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
        }
        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrThrow())
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
    }

    @Test
    fun oversizedResponseIsRejected() {
        val id = id("oversized")
        val body = ByteArray(100) { 'a'.code.toByte() }
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, body = body)
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)), maxDownloadBytes = 10)
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("too large") == true || result.exceptionOrNull() is java.io.IOException)
    }

    @Test
    fun missingContentLengthCannotBypassLimit() {
        val id = id("missing_length")
        val body = ByteArray(100) { 'a'.code.toByte() }
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nConnection: close\r\n\r\n".toByteArray())
            output.write(body)
            output.flush()
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)), maxDownloadBytes = 10)
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun misleadingSmallContentLengthIsCaughtWhileStreaming() {
        val id = id("small_length")
        val body = ByteArray(100) { 'a'.code.toByte() }
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 1\r\nConnection: close\r\n\r\n".toByteArray())
            output.write(body)
            output.flush()
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)), maxDownloadBytes = 10)
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun misleadingLargeContentLengthIsRejectedBeforeParsing() {
        val id = id("large_length")
        val body = "ad.example.com\n".toByteArray()
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 1000\r\nConnection: close\r\n\r\n".toByteArray())
            output.write(body)
            output.flush()
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)), maxDownloadBytes = 10)
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("too large") == true)
    }

    @Test
    fun incompleteResponsePreservesPreviousCache() {
        val id = id("incomplete")
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val oldHash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()

        val body = "ad.example.com\n".toByteArray()
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 1000\r\nConnection: close\r\n\r\n".toByteArray())
            output.write(body)
            output.flush()
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)), maxDownloadBytes = 5000)
        }
        assertTrue(result.isFailure)
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
        assertEquals(oldHash, AdBlockFilterEngine.getCacheHashFile(context, id).readText())
    }

    @Test
    fun emptyResponseIsRejected() {
        val id = id("empty")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, body = ByteArray(0))
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun invalidResponseIsRejected() {
        val id = id("invalid")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, body = "this is not a valid filter line\n".toByteArray())
            socket.close()
        }
        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun cancellationDuringResponseReadingDoesNotReplaceCache() {
        val id = id("cancel")
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val oldHash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()

        val started = CountDownLatch(1)
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nConnection: close\r\n\r\n".toByteArray())
            output.write("first.example.com\n".toByteArray())
            output.flush()
            started.countDown()
            Thread.sleep(5000)
            runCatching {
                output.write("second.example.com\n".toByteArray())
                output.flush()
            }
            runCatching { socket.close() }
        }

        val scope = CoroutineScope(Dispatchers.Default)
        var job: Job? = null
        var thrown: Throwable? = null
        job = scope.launch {
            try {
                AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
            } catch (t: Throwable) {
                thrown = t
            }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        Thread.sleep(100)
        job.cancel()
        runBlocking { job.join() }

        assertTrue(thrown is kotlinx.coroutines.CancellationException || job.isCancelled)
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
        assertEquals(oldHash, AdBlockFilterEngine.getCacheHashFile(context, id).readText())
    }

    @Test
    fun cancellationBeforeConnectionAssignmentDoesNotConnect() {
        val id = id("cancel_before_assign")
        val accepted = CountDownLatch(1)
        val server = startServer { socket ->
            try {
                readRequest(socket.getInputStream())
            } catch (e: Exception) {
                // Connection may be closed immediately.
            }
            accepted.countDown()
        }

        val parentJob = Job()
        parentJob.cancel()
        val scope = CoroutineScope(Dispatchers.Default + parentJob)
        var thrown: Throwable? = null
        val job = scope.launch {
            try {
                AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
            } catch (t: Throwable) {
                thrown = t
            }
        }
        runBlocking { withTimeout(3000) { job.join() } }

        assertTrue(job.isCancelled || thrown is CancellationException)
        assertFalse(accepted.await(300, TimeUnit.MILLISECONDS))
    }

    @Test
    fun cancellationDuringConnectionEstablishmentClosesConnection() {
        val id = id("cancel_connect")
        val accepted = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            accepted.countDown()
            try {
                // Wait for the client to close the connection.
                socket.getInputStream().read()
            } catch (e: Exception) {
                // Closed or reset.
            } finally {
                closed.countDown()
            }
        }

        val scope = CoroutineScope(Dispatchers.Default)
        val job = scope.launch {
            try {
                AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
            } catch (t: Throwable) {
                // Expected cancellation.
            }
        }
        assertTrue(accepted.await(5, TimeUnit.SECONDS))
        Thread.sleep(100)
        job.cancel()
        runBlocking { withTimeout(4000) { job.join() } }

        assertTrue(job.isCancelled)
        assertTrue(closed.await(4, TimeUnit.SECONDS))
    }

    @Test
    fun cancellationClosesActiveConnectionDuringRead() {
        val id = id("cancel_close_active")
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val oldHash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()

        val started = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nConnection: close\r\n\r\n".toByteArray())
            output.write("first.example.com\n".toByteArray())
            output.flush()
            started.countDown()
            try {
                socket.getInputStream().read()
            } catch (e: Exception) {
                // Closed or reset.
            } finally {
                closed.countDown()
            }
        }

        val scope = CoroutineScope(Dispatchers.Default)
        val job = scope.launch {
            try {
                AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
            } catch (t: Throwable) {
                // Expected cancellation.
            }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        Thread.sleep(100)
        job.cancel()
        runBlocking { withTimeout(4000) { job.join() } }

        assertTrue(job.isCancelled)
        assertTrue(closed.await(4, TimeUnit.SECONDS))
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
        assertEquals(oldHash, AdBlockFilterEngine.getCacheHashFile(context, id).readText())
    }

    @Test
    fun cancellationDuringCacheWritePreservesPreviousCache() {
        val id = id("cancel_write")
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val oldHash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()
        val tempFile = File(
            AdBlockFilterEngine.getCacheFile(context, id).parentFile,
            "$id.hosts.gz.tmp"
        )

        var thrown: Throwable? = null
        try {
            AdBlockFilterEngine.writeCompressedCache(
                context,
                id,
                listOf("new.example.com"),
                shouldAbort = { true }
            )
        } catch (t: Throwable) {
            thrown = t
        }

        assertTrue(thrown is CancellationException)
        assertFalse(tempFile.exists())
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
        assertEquals(oldHash, AdBlockFilterEngine.getCacheHashFile(context, id).readText())
    }

    @Test
    fun concurrentDownloadsForDifferentListsBothSucceed() {
        val idA = id("concurrent_a")
        val idB = id("concurrent_b")
        val serverA = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, body = "a1.example.com\na2.example.com\n".toByteArray())
            socket.close()
        }
        val serverB = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, body = "b1.example.com\nb2.example.com\nb3.example.com\n".toByteArray())
            socket.close()
        }

        val results = runBlocking {
            listOf(
                async(Dispatchers.Default) {
                    AdBlockFilterEngine.downloadAndCacheFilterList(context, list(idA, endpoint(serverA)))
                },
                async(Dispatchers.Default) {
                    AdBlockFilterEngine.downloadAndCacheFilterList(context, list(idB, endpoint(serverB)))
                }
            ).awaitAll()
        }

        assertTrue(results[0].isSuccess)
        assertTrue(results[1].isSuccess)
        assertEquals(2, results[0].getOrThrow())
        assertEquals(3, results[1].getOrThrow())
        assertTrue(AdBlockFilterEngine.validateCachedList(context, idA))
        assertTrue(AdBlockFilterEngine.validateCachedList(context, idB))
    }

    private fun gzipBytes(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(text.toByteArray()) }
        return out.toByteArray()
    }

    @Test
    fun gzipResponseIsDecompressedAndAccepted() {
        val id = id("gzip_ok")
        val compressed = gzipBytes("alpha.example.com\nbeta.example.com\n")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(
                socket,
                headers = mapOf(
                    "Content-Type" to "text/plain",
                    "Content-Encoding" to "gzip",
                    "Content-Length" to compressed.size.toString()
                ),
                body = compressed
            )
            socket.close()
        }

        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
        }
        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrThrow())
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
    }

    @Test
    fun gzipDecompressedSizeLimitIsEnforced() {
        val id = id("gzip_limit")
        val text = "a.example.com\n".repeat(200_000)
        val compressed = gzipBytes(text)
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(
                socket,
                headers = mapOf(
                    "Content-Type" to "text/plain",
                    "Content-Encoding" to "gzip",
                    "Content-Length" to compressed.size.toString()
                ),
                body = compressed
            )
            socket.close()
        }

        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(
                context,
                list(id, endpoint(server)),
                maxDownloadBytes = 6_000
            )
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("exceeds") == true)
    }

    @Test
    fun htmlErrorResponseIsRejected() {
        val id = id("html")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(
                socket,
                headers = mapOf("Content-Type" to "text/html; charset=utf-8"),
                body = "ad.example.com\n".toByteArray()
            )
            socket.close()
        }

        val result = runBlocking {
            AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server)))
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("content type") == true)
    }

    @Test
    fun cleanupSkipsActiveTempFilesOfAnotherList() {
        val activeId = id("temp_active")
        val orphanId = id("temp_orphan")
        val dir = AdBlockFilterEngine.getCacheFile(context, activeId).parentFile!!
        val activeTemp = File(dir, "$activeId.hosts.gz.tmp")
        val orphanTemp = File(dir, "$orphanId.hosts.gz.tmp")
        activeTemp.writeText("active temp")
        orphanTemp.writeText("orphan temp")
        AdBlockFilterEngine.activeCacheTempFiles.add(activeTemp.absolutePath)
        try {
            AdBlockFilterEngine.cleanupOrphanedCacheTempFiles(context)
            assertTrue(activeTemp.exists())
            assertFalse(orphanTemp.exists())
        } finally {
            AdBlockFilterEngine.activeCacheTempFiles.remove(activeTemp.absolutePath)
            activeTemp.delete()
            orphanTemp.delete()
        }
    }

    @Test
    fun blockingCloseDoesNotHoldOwnershipLock() {
        val closer = AdBlockFilterEngine.DownloadConnectionCloser()
        val blockingStream = object : java.io.InputStream() {
            val closeStarted = CountDownLatch(1)
            val release = CountDownLatch(1)
            override fun read(): Int = -1
            override fun close() {
                closeStarted.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        assertTrue(closer.attachStream(blockingStream))

        val closeThread = Thread { closer.close() }
        closeThread.start()
        assertTrue(blockingStream.closeStarted.await(5, TimeUnit.SECONDS))

        val startNanos = System.nanoTime()
        val attached = closer.attachStream(java.io.ByteArrayInputStream(ByteArray(0)))
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
        assertFalse(attached)
        assertTrue(elapsedMs < 250L)

        blockingStream.release.countDown()
        closeThread.join(5000)
    }

    @Test
    fun concurrentWritesForSameListRemainValid() {
        val id = id("same_list_concurrent")
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))

        val results = runBlocking {
            listOf(
                async(Dispatchers.Default) {
                    AdBlockFilterEngine.writeCompressedCache(context, id, listOf("a.example.com"))
                },
                async(Dispatchers.Default) {
                    AdBlockFilterEngine.writeCompressedCache(context, id, listOf("b.example.com", "c.example.com"))
                }
            ).awaitAll()
        }

        assertTrue(results.all { it.exists() })
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
        val hash = AdBlockFilterEngine.getCacheHashFile(context, id).readText()
        assertEquals(
            AdBlockFilterEngine.sha256File(AdBlockFilterEngine.getCacheFile(context, id)),
            hash
        )
    }

    @Test
    fun conditionalRefreshSendsValidatorsAndPreservesCacheOn304() {
        val id = id("cond304")
        val firstServer = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(
                socket,
                headers = mapOf(
                    "Content-Type" to "text/plain",
                    "ETag" to "\"abc\"",
                    "Last-Modified" to "Wed, 01 Jan 2025 00:00:00 GMT"
                ),
                body = "ad.example.com\n".toByteArray()
            )
            socket.close()
        }
        val first = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(firstServer))) }
        assertTrue(first.isSuccess)
        val cacheBefore = AdBlockFilterEngine.getCacheFile(context, id).readBytes()
        val hashBefore = AdBlockFilterEngine.getCacheHashFile(context, id).readText()

        val captured = mutableListOf<Map<String, String>>()
        val secondServer = startServer { socket ->
            captured += readRequestHeaders(socket.getInputStream())
            writeResponse(
                socket,
                status = "304 Not Modified",
                headers = mapOf(
                    "Content-Type" to "text/plain",
                    "ETag" to "\"abc\"",
                    "Last-Modified" to "Wed, 01 Jan 2025 00:00:00 GMT"
                ),
                body = ByteArray(0)
            )
            socket.close()
        }
        val second = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(secondServer))) }
        assertTrue(second.isSuccess)
        assertArrayEquals(cacheBefore, AdBlockFilterEngine.getCacheFile(context, id).readBytes())
        assertEquals(hashBefore, AdBlockFilterEngine.getCacheHashFile(context, id).readText())
        assertEquals("\"abc\"", captured.last()["if-none-match"])
        assertTrue(captured.last().containsKey("if-modified-since"))
    }

    @Test
    fun downloadWithoutValidatorsIsUnconditionalAndRemovesMetadata() {
        val id = id("nometadata")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, body = "ad.example.com\n".toByteArray())
            socket.close()
        }
        val result = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server))) }
        assertTrue(result.isSuccess)
        assertFalse(AdBlockFilterEngine.getValidatorMetadataFile(context, id).exists())
    }

    @Test
    fun malformedMetadataCausesUnconditionalRequest() {
        val id = id("badmeta")
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        AdBlockFilterEngine.getValidatorMetadataFile(context, id).writeText("etag=\"old\"\nsha256=notahash\n")

        val captured = mutableListOf<Map<String, String>>()
        val server = startServer { socket ->
            captured += readRequestHeaders(socket.getInputStream())
            writeResponse(
                socket,
                headers = mapOf("Content-Type" to "text/plain", "ETag" to "\"new\""),
                body = "new.example.com\n".toByteArray()
            )
            socket.close()
        }
        val result = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server))) }
        assertTrue(result.isSuccess)
        assertFalse(captured.last().containsKey("if-none-match"))
    }

    @Test
    fun httpErrorPreservesCacheHashAndMetadata() {
        val id = id("httperror")
        val firstServer = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(
                socket,
                headers = mapOf("Content-Type" to "text/plain", "ETag" to "\"abc\""),
                body = "ad.example.com\n".toByteArray()
            )
            socket.close()
        }
        assertTrue(runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(firstServer))) }.isSuccess)
        val cacheBefore = AdBlockFilterEngine.getCacheFile(context, id).readBytes()
        val hashBefore = AdBlockFilterEngine.getCacheHashFile(context, id).readText()
        val metaBefore = AdBlockFilterEngine.getValidatorMetadataFile(context, id).readText()

        val errorServer = startServer { socket ->
            readRequest(socket.getInputStream())
            writeResponse(socket, status = "500 Internal Server Error", body = ByteArray(0))
            socket.close()
        }
        val result = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(errorServer))) }
        assertTrue(result.isFailure)
        assertArrayEquals(cacheBefore, AdBlockFilterEngine.getCacheFile(context, id).readBytes())
        assertEquals(hashBefore, AdBlockFilterEngine.getCacheHashFile(context, id).readText())
        assertEquals(metaBefore, AdBlockFilterEngine.getValidatorMetadataFile(context, id).readText())
    }

    @Test
    fun redirectWithinLimitSucceeds() {
        val id = id("redirectok")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            // First request redirects, second serves content.
            if (capturedRedirectCount.getAndIncrement() == 0) {
                output.write("HTTP/1.1 302 Found\r\nLocation: /final\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
            } else {
                output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 15\r\nConnection: close\r\n\r\n".toByteArray())
                output.write("ad.example.com\n".toByteArray())
            }
            output.flush()
            socket.close()
        }
        val result = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server))) }
        assertTrue(result.isSuccess)
    }

    private val capturedRedirectCount = java.util.concurrent.atomic.AtomicInteger(0)

    @Test
    fun tooManyRedirectsFailSafely() {
        val id = id("redirectloop")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 302 Found\r\nLocation: /loop\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            socket.close()
        }
        val result = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server))) }
        assertTrue(result.isFailure)
    }

    @Test
    fun downgradeRedirectIsRejected() {
        val id = id("downgrade")
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val output = socket.getOutputStream()
            output.write("HTTP/1.1 302 Found\r\nLocation: http://example.com/list.txt\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
            output.flush()
            socket.close()
        }
        val result = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server))) }
        assertTrue(result.isFailure)
    }

    @Test
    fun retryAfterInvalid304RecoversOnce() {
        val id = id("retry304")
        // Metadata exists but cache is missing, so 304 must retry unconditionally.
        AdBlockFilterEngine.writeCompressedCache(context, id, listOf("old.example.com"))
        val metadataHash = AdBlockFilterEngine.sha256File(AdBlockFilterEngine.getCacheFile(context, id))
        AdBlockFilterEngine.getValidatorMetadataFile(context, id).outputStream().use { out ->
            val p = java.util.Properties()
            p.setProperty("etag", "\"old\"")
            p.setProperty("sha256", metadataHash)
            p.store(out, null)
        }
        AdBlockFilterEngine.getCacheFile(context, id).delete()

        val requests = java.util.concurrent.atomic.AtomicInteger(0)
        val server = startServer { socket ->
            readRequest(socket.getInputStream())
            val count = requests.getAndIncrement()
            val output = socket.getOutputStream()
            if (count == 0) {
                output.write("HTTP/1.1 304 Not Modified\r\nETag: \"old\"\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
            } else {
                output.write("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nETag: \"new\"\r\nContent-Length: 16\r\nConnection: close\r\n\r\n".toByteArray())
                output.write("new.example.com\n".toByteArray())
            }
            output.flush()
            socket.close()
        }
        val result = runBlocking { AdBlockFilterEngine.downloadAndCacheFilterList(context, list(id, endpoint(server))) }
        assertTrue(result.isSuccess)
        assertEquals(2, requests.get())
        assertTrue(AdBlockFilterEngine.validateCachedList(context, id))
    }

    private fun readRequestHeaders(input: java.io.InputStream): Map<String, String> {
        val reader = java.io.BufferedReader(java.io.InputStreamReader(input))
        reader.readLine()
        val headers = linkedMapOf<String, String>()
        var line = reader.readLine()
        while (!line.isNullOrEmpty()) {
            val idx = line.indexOf(':')
            if (idx >= 0) headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
            line = reader.readLine()
        }
        return headers
    }
}
