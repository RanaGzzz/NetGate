package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.service.AdBlockFilterEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
