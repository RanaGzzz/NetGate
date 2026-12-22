package com.aistudio.netgate.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.UnknownHostException
import kotlin.math.roundToInt

enum class ServiceStatusKind(val label: String) {
    UP("Up"),
    SLOW("Slow"),
    DOWN("Down"),
    BLOCKED("Blocked")
}

data class ServiceEndpointSpec(
    val id: String,
    val name: String,
    val category: String,
    val host: String,
    val port: Int = 443
)

data class ServiceStatusResult(
    val spec: ServiceEndpointSpec,
    val status: ServiceStatusKind,
    val latencyMs: Int?,
    val detail: String
)

object DownSitesCatalog {
    val ALL_SERVICES: List<ServiceEndpointSpec> = listOf(
        ServiceEndpointSpec("youtube", "YouTube", "Video", "www.youtube.com"),
        ServiceEndpointSpec("cloudflare", "Cloudflare", "Infrastructure", "1.1.1.1"),
        ServiceEndpointSpec("whatsapp", "WhatsApp", "Messaging", "web.whatsapp.com"),
        ServiceEndpointSpec("github", "GitHub", "Developer", "github.com"),
        ServiceEndpointSpec("netflix", "Netflix", "Streaming", "www.netflix.com"),
        ServiceEndpointSpec("playstation", "PlayStation", "Gaming", "www.playstation.com"),
        ServiceEndpointSpec("discord", "Discord", "Social", "discord.com"),
        ServiceEndpointSpec("steam", "Steam", "Gaming", "store.steampowered.com"),
        ServiceEndpointSpec("google", "Google", "Search", "www.google.com"),
        ServiceEndpointSpec("spotify", "Spotify", "Music", "open.spotify.com"),
        ServiceEndpointSpec("xbox", "Xbox Live", "Gaming", "www.xbox.com"),
        ServiceEndpointSpec("x", "X (Twitter)", "Social", "x.com")
    )
}

/**
 * Live reachability prober distinguishing operational, slow, unreachable/outage,
 * and DNS-sinkholed (NetGate / AdBlock) endpoints.
 */
object DownSitesProber {
    private const val SLOW_THRESHOLD_MS = 280
    private const val TIMEOUT_MS = 2500

    private val _isProbingFlow = MutableStateFlow(false)
    val isProbingFlow: StateFlow<Boolean> = _isProbingFlow.asStateFlow()

    private val _resultsFlow = MutableStateFlow<List<ServiceStatusResult>>(emptyList())
    val resultsFlow: StateFlow<List<ServiceStatusResult>> = _resultsFlow.asStateFlow()

    private val _lastCheckedAtFlow = MutableStateFlow<Long?>(null)
    val lastCheckedAtFlow: StateFlow<Long?> = _lastCheckedAtFlow.asStateFlow()

    suspend fun probeAll() = withContext(Dispatchers.IO) {
        if (_isProbingFlow.value) return@withContext
        _isProbingFlow.value = true
        try {
            val results = coroutineScope {
                DownSitesCatalog.ALL_SERVICES.map { spec ->
                    async { probeService(spec) }
                }.awaitAll()
            }
            _resultsFlow.value = results
            _lastCheckedAtFlow.value = System.currentTimeMillis()
        } finally {
            _isProbingFlow.value = false
        }
    }

    fun setResultsForTest(results: List<ServiceStatusResult>) {
        _resultsFlow.value = results
        _lastCheckedAtFlow.value = System.currentTimeMillis()
    }

    private fun probeService(spec: ServiceEndpointSpec): ServiceStatusResult {
        val startNs = System.nanoTime()
        return try {
            val resolved = InetAddress.getByName(spec.host)
            val ip = resolved.hostAddress.orEmpty()
            if (isSinkholeAddress(ip)) {
                return ServiceStatusResult(
                    spec = spec,
                    status = ServiceStatusKind.BLOCKED,
                    latencyMs = null,
                    detail = "Blocked by DNS / Firewall"
                )
            }
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(resolved, spec.port), TIMEOUT_MS)
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000.0).roundToInt().coerceAtLeast(1)
                if (elapsedMs >= SLOW_THRESHOLD_MS) {
                    ServiceStatusResult(
                        spec = spec,
                        status = ServiceStatusKind.SLOW,
                        latencyMs = elapsedMs,
                        detail = "High latency • ${elapsedMs}ms"
                    )
                } else {
                    ServiceStatusResult(
                        spec = spec,
                        status = ServiceStatusKind.UP,
                        latencyMs = elapsedMs,
                        detail = "${spec.category} • Operational"
                    )
                }
            } finally {
                runCatching { socket.close() }
            }
        } catch (_: UnknownHostException) {
            ServiceStatusResult(
                spec = spec,
                status = ServiceStatusKind.BLOCKED,
                latencyMs = null,
                detail = "DNS unresolved / filtered"
            )
        } catch (_: Exception) {
            ServiceStatusResult(
                spec = spec,
                status = ServiceStatusKind.DOWN,
                latencyMs = null,
                detail = "Unreachable • Timeout"
            )
        }
    }

    private fun isSinkholeAddress(ip: String): Boolean {
        return ip == "0.0.0.0" || ip == "127.0.0.1" || ip == "::" || ip == "::1"
    }
}
