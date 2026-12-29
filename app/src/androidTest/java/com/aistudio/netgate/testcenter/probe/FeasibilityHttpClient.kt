package com.aistudio.netgate.testcenter.probe

import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class FetchResult(
    val statusCode: Int?,
    val body: String?,
    val succeeded: Boolean,
    val timedOut: Boolean,
    val errorMessage: String?
)

object FeasibilityHttpClient {
    fun fetch(
        url: String,
        runId: String,
        requestId: String,
        useHttps: Boolean,
        connectTimeoutMs: Int = 2_000,
        readTimeoutMs: Int = 2_000
    ): FetchResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            if (useHttps) {
                val https = connection as HttpsURLConnection
                https.sslSocketFactory = TestSslContexts.clientSslContext().socketFactory
                https.hostnameVerifier = javax.net.ssl.HostnameVerifier { _, _ -> true }
            }
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("X-Run-Id", runId)
            connection.setRequestProperty("X-Request-Id", requestId)
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            FetchResult(
                statusCode = statusCode,
                body = body,
                succeeded = statusCode in 200..299,
                timedOut = false,
                errorMessage = null
            )
        } catch (e: java.net.SocketTimeoutException) {
            FetchResult(null, null, false, true, e.message)
        } catch (e: Throwable) {
            FetchResult(null, null, false, false, e.message)
        } finally {
            connection?.disconnect()
        }
    }
}
