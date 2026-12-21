package com.aistudio.netgate.security

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Bounded, root-free probes for public Wi-Fi safety.
 *
 * These helpers never send browsing history and never bypass certificate validation.
 * Each call has a short timeout and returns null or an inconclusive result on failure.
 */
object PublicWifiProbes {

    private const val PROBE_TIMEOUT_MS = 4_000L
    private const val DOH_HOST = "cloudflare-dns.com"
    private const val TLS_PROBE_URL = "https://www.google.com/generate_204"
    private const val DNS_PROBE_HOST = "example.com"

    private val client = OkHttpClient.Builder()
        .connectTimeout(PROBE_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
        .readTimeout(PROBE_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
        .callTimeout(PROBE_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
        .build()

    suspend fun checkDnsHijacked(): Boolean? = try {
        withTimeout(PROBE_TIMEOUT_MS) {
            runCatching {
                val systemIps = InetAddress.getAllByName(DNS_PROBE_HOST)
                    .map { it.hostAddress }.toSet()
                val dohIps = fetchDohIps(DNS_PROBE_HOST)
                if (dohIps == null || systemIps.isEmpty()) {
                    null
                } else {
                    systemIps != dohIps
                }
            }.getOrNull()
        }
    } catch (e: Exception) {
        null
    }

    fun parseDohAnswers(json: String): Set<String>? {
        return runCatching {
            val parsed = JSONObject(json)
            val answers = parsed.optJSONArray("Answer") ?: return null
            buildSet {
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i) ?: continue
                    val data = item.optString("data")
                    if (data.isNotBlank()) add(data)
                }
            }.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun fetchDohIps(host: String): Set<String>? {
        return runCatching {
            val url = "https://$DOH_HOST/dns-query?name=$host&type=A"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                parseDohAnswers(body)
            }
        }.getOrNull()
    }

    suspend fun checkTls(): PublicWifiSafetyAnalyzer.CertState = try {
        withTimeout(PROBE_TIMEOUT_MS) {
            runCatching {
                val connection = URL(TLS_PROBE_URL).openConnection() as HttpsURLConnection
                connection.connectTimeout = PROBE_TIMEOUT_MS.toInt()
                connection.readTimeout = PROBE_TIMEOUT_MS.toInt()
                connection.requestMethod = "GET"
                connection.connect()
                val code = connection.responseCode
                connection.disconnect()
                if (code in 200..399) {
                    PublicWifiSafetyAnalyzer.CertState.SYSTEM_TRUSTED
                } else {
                    PublicWifiSafetyAnalyzer.CertState.UNSUPPORTED_OR_INCONCLUSIVE
                }
            }.getOrElse { error ->
                val name = error.javaClass.simpleName
                if (name.contains("Cert", ignoreCase = true) ||
                    name.contains("SSL", ignoreCase = true) ||
                    name.contains("Trust", ignoreCase = true)
                ) {
                    PublicWifiSafetyAnalyzer.CertState.VALIDATION_FAILED
                } else {
                    PublicWifiSafetyAnalyzer.CertState.UNSUPPORTED_OR_INCONCLUSIVE
                }
            }
        }
    } catch (e: Exception) {
        val name = e.javaClass.simpleName
        if (name.contains("Cert", ignoreCase = true) ||
            name.contains("SSL", ignoreCase = true) ||
            name.contains("Trust", ignoreCase = true)
        ) {
            PublicWifiSafetyAnalyzer.CertState.VALIDATION_FAILED
        } else {
            PublicWifiSafetyAnalyzer.CertState.UNSUPPORTED_OR_INCONCLUSIVE
        }
    }

    fun isChannelCongested(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_CONGESTED)
        }.getOrDefault(false)
    }
}
