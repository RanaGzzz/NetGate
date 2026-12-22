package com.aistudio.netgate.data.network

import android.content.Context
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsCheckProbeStatus
import com.aistudio.netgate.data.model.DnsCheckState
import com.aistudio.netgate.data.model.DnsServerIdentity
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.countryCodeToFlagEmoji
import com.aistudio.netgate.service.GeoIpResolver
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.service.dns.DnsAnswerParser
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.service.dns.DnsResponseBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.DataInputStream
import java.io.InterruptedIOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.coroutines.resume

/**
 * Stable diagnostic hostname for the connected-DNS probe. The selected resolver answers a real A
 * query for this host. The TLD's authoritative servers are reliable across resolvers, unlike
 * `whoami.akamai.net`, which intermittently returned NODATA (RCODE 0, zero answers).
 */
const val CONNECTED_DNS_PROBE_HOST = "example.com"

/** Upper bound for one connected-DNS probe. */
const val CONNECTED_DNS_PROBE_TIMEOUT_MS = 3_500L

private const val CONNECTED_DNS_PROBE_TRANSACTION_ID = 0x4D43

/** The resolver endpoint that the device is actually configured to use. */
sealed interface ConnectedDnsEndpoint {
    val display: String

    data class Doh(val url: String) : ConnectedDnsEndpoint {
        override val display: String get() = "DoH $url"
    }

    data class Udp(val server: String) : ConnectedDnsEndpoint {
        override val display: String get() = "UDP $server:53"
    }

    data class Dot(val hostname: String) : ConnectedDnsEndpoint {
        override val display: String get() = "Private DNS $hostname:853"
    }
}

/** Honest outcome of one connected-DNS probe. No failure carries a latency. */
sealed interface ConnectedDnsProbeOutcome {
    data class Success(val answerIp: String, val latencyMs: Int) : ConnectedDnsProbeOutcome
    data object Timeout : ConnectedDnsProbeOutcome
    data class Failed(val reason: String) : ConnectedDnsProbeOutcome
    data class Unavailable(val reason: String) : ConnectedDnsProbeOutcome
}

fun interface ConnectedDnsProbe {
    suspend fun probe(
        endpoint: ConnectedDnsEndpoint,
        query: ByteArray,
        timeoutMs: Long
    ): ConnectedDnsProbeOutcome
}

/** Target chosen from the live configuration, or the reason no resolver can be tested. */
internal sealed interface ConnectedDnsTarget {
    data class Probe(val endpoint: ConnectedDnsEndpoint) : ConnectedDnsTarget
    data class Unavailable(val reason: String) : ConnectedDnsTarget
}

/**
 * Sends one real DNS query to the endpoint that the active configuration uses.
 *
 * The probe never falls back to a different provider: a failed or timed-out endpoint stays a
 * failed or timed-out result. DoH uses RFC 8484 POST, UDP uses port 53, and Android Private DNS
 * hostnames use DoT on port 853. All socket operations have a bounded timeout.
 */
object DirectConnectedDnsProbe : ConnectedDnsProbe {

    private val dnsMediaType = "application/dns-message".toMediaType()

    override suspend fun probe(
        endpoint: ConnectedDnsEndpoint,
        query: ByteArray,
        timeoutMs: Long
    ): ConnectedDnsProbeOutcome {
        return when (endpoint) {
            is ConnectedDnsEndpoint.Doh -> probeDoh(endpoint, query, timeoutMs)
            is ConnectedDnsEndpoint.Udp -> probeUdp(endpoint, query, timeoutMs)
            is ConnectedDnsEndpoint.Dot -> probeDot(endpoint, query, timeoutMs)
        }
    }

    private suspend fun probeDoh(
        endpoint: ConnectedDnsEndpoint.Doh,
        query: ByteArray,
        timeoutMs: Long
    ): ConnectedDnsProbeOutcome {
        val url = endpoint.url.trim()
        if (url.isEmpty()) return ConnectedDnsProbeOutcome.Failed("No DoH endpoint configured")
        val request = runCatching {
            Request.Builder()
                .url(url)
                .header("Accept", "application/dns-message")
                .post(query.toRequestBody(dnsMediaType))
                .build()
        }.getOrNull() ?: return ConnectedDnsProbeOutcome.Failed("Invalid DoH endpoint: $url")

        val client = OkHttpClient.Builder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
        val call = client.newCall(request)
        val startNs = System.nanoTime()
        return try {
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { runCatching { call.cancel() } }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: java.io.IOException) {
                        if (!continuation.isActive) return
                        continuation.resume(
                            if (e.isProbeTimeout()) {
                                ConnectedDnsProbeOutcome.Timeout
                            } else {
                                ConnectedDnsProbeOutcome.Failed(e.message ?: e.javaClass.simpleName)
                            }
                        )
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val outcome = runCatching {
                            response.use { res ->
                                if (!res.isSuccessful) {
                                    return@use ConnectedDnsProbeOutcome.Failed("HTTP ${res.code}")
                                }
                                val body = res.body
                                    ?: return@use ConnectedDnsProbeOutcome.Failed("Empty DNS response")
                                val bytes = body.bytes()
                                when (val parsed = parseConnectedDnsResponse(query, bytes)) {
                                    is ConnectedDnsAnswerResult.Resolved -> ConnectedDnsProbeOutcome.Success(
                                        answerIp = parsed.address,
                                        latencyMs = elapsedMs(startNs)
                                    )
                                    else -> ConnectedDnsProbeOutcome.Failed(
                                        parsed.failureDescription(CONNECTED_DNS_PROBE_HOST)
                                            ?: "DNS response had no usable A record"
                                    )
                                }
                            }
                        }.getOrElse { error ->
                            if (error.isProbeTimeout()) {
                                ConnectedDnsProbeOutcome.Timeout
                            } else {
                                ConnectedDnsProbeOutcome.Failed(
                                    error.message ?: error.javaClass.simpleName
                                )
                            }
                        }
                        if (continuation.isActive) continuation.resume(outcome)
                    }
                })
            }
        } finally {
            runCatching { client.dispatcher.cancelAll() }
            runCatching { client.connectionPool.evictAll() }
            runCatching { client.dispatcher.executorService.shutdown() }
        }
    }

    private suspend fun probeUdp(
        endpoint: ConnectedDnsEndpoint.Udp,
        query: ByteArray,
        timeoutMs: Long
    ): ConnectedDnsProbeOutcome = runInterruptible(Dispatchers.IO) {
        var socket: DatagramSocket? = null
        try {
            val server = InetAddress.getByName(endpoint.server.trim())
            socket = DatagramSocket()
            socket.soTimeout = timeoutMs.toInt()
            val startNs = System.nanoTime()
            socket.send(DatagramPacket(query, query.size, server, 53))
            val buffer = ByteArray(4096)
            val packet = DatagramPacket(buffer, buffer.size)
            socket.receive(packet)
            val bytes = buffer.copyOf(packet.length)
            when (val parsed = parseConnectedDnsResponse(query, bytes)) {
                is ConnectedDnsAnswerResult.Resolved ->
                    ConnectedDnsProbeOutcome.Success(parsed.address, elapsedMs(startNs))
                else -> return@runInterruptible ConnectedDnsProbeOutcome.Failed(
                    parsed.failureDescription(CONNECTED_DNS_PROBE_HOST)
                        ?: "DNS response had no usable A record"
                )
            }
        } catch (error: SocketTimeoutException) {
            ConnectedDnsProbeOutcome.Timeout
        } catch (error: InterruptedIOException) {
            ConnectedDnsProbeOutcome.Failed(error.message ?: "DNS request interrupted")
        } catch (error: Exception) {
            ConnectedDnsProbeOutcome.Failed(error.message ?: error.javaClass.simpleName)
        } finally {
            runCatching { socket?.close() }
        }
    }

    private suspend fun probeDot(
        endpoint: ConnectedDnsEndpoint.Dot,
        query: ByteArray,
        timeoutMs: Long
    ): ConnectedDnsProbeOutcome = runInterruptible(Dispatchers.IO) {
        var rawSocket: Socket? = null
        var tlsSocket: SSLSocket? = null
        try {
            val host = endpoint.hostname.trim()
            rawSocket = Socket()
            rawSocket.tcpNoDelay = true
            rawSocket.connect(InetSocketAddress(host, 853), timeoutMs.toInt())
            tlsSocket = SSLContext.getDefault().socketFactory
                .createSocket(rawSocket, host, 853, true) as SSLSocket
            tlsSocket.soTimeout = timeoutMs.toInt()
            tlsSocket.startHandshake()
            val startNs = System.nanoTime()
            val output = tlsSocket.outputStream
            val frame = ByteArray(2 + query.size)
            frame[0] = ((query.size ushr 8) and 0xFF).toByte()
            frame[1] = (query.size and 0xFF).toByte()
            System.arraycopy(query, 0, frame, 2, query.size)
            output.write(frame)
            output.flush()
            val input = DataInputStream(tlsSocket.inputStream)
            val length = input.readUnsignedShort()
            if (length < 12) {
                return@runInterruptible ConnectedDnsProbeOutcome.Failed(
                    "DNS response was too short"
                )
            }
            val bytes = ByteArray(length)
            input.readFully(bytes)
            when (val parsed = parseConnectedDnsResponse(query, bytes)) {
                is ConnectedDnsAnswerResult.Resolved ->
                    ConnectedDnsProbeOutcome.Success(parsed.address, elapsedMs(startNs))
                else -> return@runInterruptible ConnectedDnsProbeOutcome.Failed(
                    parsed.failureDescription(CONNECTED_DNS_PROBE_HOST)
                        ?: "DNS response had no usable A record"
                )
            }
        } catch (error: SocketTimeoutException) {
            ConnectedDnsProbeOutcome.Timeout
        } catch (error: InterruptedIOException) {
            ConnectedDnsProbeOutcome.Failed(error.message ?: "DNS request interrupted")
        } catch (error: Exception) {
            ConnectedDnsProbeOutcome.Failed(error.message ?: error.javaClass.simpleName)
        } finally {
            runCatching { tlsSocket?.close() }
            runCatching { rawSocket?.close() }
        }
    }
}

private fun elapsedMs(startNs: Long): Int =
    ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)

private fun Throwable.isProbeTimeout(): Boolean =
    this is SocketTimeoutException || this is InterruptedIOException

/** Typed outcome of validating a connected-DNS probe response. */
internal sealed interface ConnectedDnsAnswerResult {
    data class Resolved(val address: String) : ConnectedDnsAnswerResult
    data object EmptyAnswer : ConnectedDnsAnswerResult
    data object NoAAnswer : ConnectedDnsAnswerResult
    data object NxDomain : ConnectedDnsAnswerResult
    data object ServFail : ConnectedDnsAnswerResult
    data class ResolverError(val rcode: Int) : ConnectedDnsAnswerResult
    data object Malformed : ConnectedDnsAnswerResult
}

/** Human-readable failure reason; null only for [ConnectedDnsAnswerResult.Resolved]. */
internal fun ConnectedDnsAnswerResult.failureDescription(host: String): String? = when (this) {
    is ConnectedDnsAnswerResult.Resolved -> null
    ConnectedDnsAnswerResult.EmptyAnswer ->
        "DNS response for $host was NODATA (NOERROR with no answer records)"
    ConnectedDnsAnswerResult.NoAAnswer -> "DNS response for $host had no usable A record"
    ConnectedDnsAnswerResult.NxDomain -> "DNS resolver returned NXDOMAIN for $host"
    ConnectedDnsAnswerResult.ServFail -> "DNS resolver returned SERVFAIL for $host"
    is ConnectedDnsAnswerResult.ResolverError ->
        "DNS resolver returned error code $rcode for $host"
    ConnectedDnsAnswerResult.Malformed -> "DNS response for $host was malformed"
}

/**
 * Validates a DNS response and resolves the A record for the queried name, following any CNAME
 * chain. An empty answer, a missing A record, NXDOMAIN, SERVFAIL, another error RCODE and a
 * malformed message are all kept separate. A mismatch or malformed message never returns an
 * address. [parseConnectedDnsAnswer] keeps the address-only form for existing callers.
 */
internal fun parseConnectedDnsResponse(
    query: ByteArray,
    response: ByteArray
): ConnectedDnsAnswerResult {
    if (response.size < 12) return ConnectedDnsAnswerResult.Malformed
    if (response[0] != query[0] || response[1] != query[1]) {
        return ConnectedDnsAnswerResult.Malformed
    }
    if ((response[2].toInt() and 0x80) == 0) return ConnectedDnsAnswerResult.Malformed
    val parsed = DnsAnswerParser.parse(response) ?: return ConnectedDnsAnswerResult.Malformed
    if (parsed.isTruncated) return ConnectedDnsAnswerResult.Malformed
    when (parsed.rcode) {
        0 -> Unit
        2 -> return ConnectedDnsAnswerResult.ServFail
        3 -> return ConnectedDnsAnswerResult.NxDomain
        else -> return ConnectedDnsAnswerResult.ResolverError(parsed.rcode)
    }
    if (parsed.answers.isEmpty()) return ConnectedDnsAnswerResult.EmptyAnswer

    val queryName = parseQueryName(query)
    if (queryName == null) {
        val anyA = parsed.answers.firstOrNull { it.type == 1 && isValidIpv4(it.value) }
        return anyA?.let { ConnectedDnsAnswerResult.Resolved(it.value) }
            ?: ConnectedDnsAnswerResult.NoAAnswer
    }
    val canonical = followCnameChain(queryName, parsed.answers) ?: queryName
    val address = parsed.answers.firstOrNull { record ->
        record.type == 1 &&
            normalizeDnsName(record.name) == canonical &&
            isValidIpv4(record.value)
    }?.value
    return address?.let { ConnectedDnsAnswerResult.Resolved(it) }
        ?: ConnectedDnsAnswerResult.NoAAnswer
}

internal fun parseConnectedDnsAnswer(query: ByteArray, response: ByteArray): String? =
    (parseConnectedDnsResponse(query, response) as? ConnectedDnsAnswerResult.Resolved)?.address

private const val MAX_CNAME_HOPS = 8

private fun followCnameChain(
    start: String,
    answers: List<com.aistudio.netgate.service.dns.DnsAnswerRecord>
): String? {
    val aliases = HashMap<String, String>()
    answers.filter { it.type == 5 }.forEach { record ->
        val owner = normalizeDnsName(record.name)
        val target = normalizeDnsName(record.value)
        if (owner.isNotEmpty() && target.isNotEmpty()) aliases.putIfAbsent(owner, target)
    }
    var current = normalizeDnsName(start)
    val seen = HashSet<String>()
    repeat(MAX_CNAME_HOPS) {
        if (!seen.add(current)) return null
        val next = aliases[current] ?: return current
        current = next
    }
    return null
}

private fun normalizeDnsName(name: String): String =
    name.trim().trimEnd('.').lowercase()

private fun isValidIpv4(value: String): Boolean {
    val parts = value.trim().split('.')
    if (parts.size != 4) return false
    return parts.all { part ->
        val number = part.toIntOrNull() ?: return@all false
        part.isNotEmpty() && part.all { it.isDigit() } && number in 0..255
    }
}

private fun parseQueryName(query: ByteArray): String? {
    if (query.size < 12) return null
    val labels = ArrayList<String>()
    var cursor = 12
    while (cursor < query.size) {
        val length = query[cursor].toInt() and 0xFF
        cursor += 1
        if (length == 0) return if (labels.isEmpty()) null else labels.joinToString(".")
        if ((length and 0xC0) != 0 || cursor + length > query.size) return null
        labels += String(query, cursor, length, Charsets.US_ASCII)
        cursor += length
    }
    return null
}

/**
 * Picks the resolver that the device is actually configured to use. It never chooses a hard-coded
 * replacement provider when the configured endpoint is missing or fails.
 */
/** Identity of the selected resolver endpoint that answered the live lookup. */
internal data class VerifiedResolverIdentity(
    val address: String,
    val providerName: String
)

/**
 * Reports the resolver endpoint that was queried directly and answered. It never returns the
 * address from the probe's A answer, because that is a site address rather than the resolver.
 */
internal fun identifyVerifiedResolver(endpoint: ConnectedDnsEndpoint): VerifiedResolverIdentity {
    return when (endpoint) {
        is ConnectedDnsEndpoint.Doh -> {
            val host = endpoint.url.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore(':')
            val provider = if (isIpLiteral(host)) {
                DnsConnectionChecker.identifyKnownDnsIp(host)
            } else {
                val known = DnsConnectionChecker.identifyKnownPrivateDnsHostname(host)
                if (known.startsWith("Custom DoT")) "Custom DoH ($host)" else known
            }
            VerifiedResolverIdentity(address = host, providerName = provider)
        }

        is ConnectedDnsEndpoint.Udp -> VerifiedResolverIdentity(
            address = endpoint.server.trim(),
            providerName = DnsConnectionChecker.identifyKnownDnsIp(endpoint.server.trim())
        )

        is ConnectedDnsEndpoint.Dot -> {
            val host = endpoint.hostname.trim()
            VerifiedResolverIdentity(
                address = host,
                providerName = DnsConnectionChecker.identifyKnownPrivateDnsHostname(host)
            )
        }
    }
}

private fun isIpLiteral(host: String): Boolean {
    if (host.contains(':')) return true
    val parts = host.split('.')
    return parts.size == 4 && parts.all { part ->
        part.toIntOrNull()?.let { it in 0..255 && part.isNotEmpty() } == true
    }
}

internal fun selectConnectedDnsTarget(
    prefs: FirewallPreferencesState,
    vpnState: VpnRuntimeState,
    connectionDetails: ConnectionDetails,
    vpnDnsServers: List<String>,
    physicalDnsServers: List<String>,
    activeNetworkType: ActiveNetworkType
): ConnectedDnsTarget {
    val isVpnRunning = prefs.isFirewallEnabled && vpnState.isServiceRunning
    val isNetGateDnsProxyActive = isVpnRunning && (
        prefs.isAdBlockerEnabled ||
            prefs.websiteFilterMode != WebsiteFilterMode.OFF ||
            prefs.isHttpsProxyEnabled ||
            prefs.dpiBypassMode != DpiBypassMode.OFF ||
            prefs.isSafeSearchEnabled ||
            prefs.youtubeRestrictedMode.targetHost != null ||
            prefs.isYoutubeAdBlockEnabled ||
            prefs.isDeepMonitorEnabled
        )
    val hasCustomPrivateDns = connectionDetails.isPrivateDnsActive &&
        connectionDetails.privateDnsMode == "hostname" &&
        !connectionDetails.privateDnsHostname.isNullOrBlank()

    if (activeNetworkType == ActiveNetworkType.NONE && !vpnState.isServiceRunning) {
        return ConnectedDnsTarget.Unavailable(
            "Offline — connect to Wi-Fi or Mobile Data to run a live DNS check."
        )
    }

    if (isNetGateDnsProxyActive) {
        if (prefs.useDohUpstream) {
            val url = prefs.resolvedDohUrl().trim()
            if (url.isEmpty()) {
                return ConnectedDnsTarget.Unavailable(
                    "No DoH endpoint is configured for the active VPN DNS proxy."
                )
            }
            return ConnectedDnsTarget.Probe(ConnectedDnsEndpoint.Doh(url))
        }
        val udpIp = prefs.resolvedUdpDnsServers().firstOrNull()?.trim().orEmpty()
        if (udpIp.isEmpty()) {
            return ConnectedDnsTarget.Unavailable(
                "No UDP DNS server is configured for the active VPN DNS proxy."
            )
        }
        return ConnectedDnsTarget.Probe(ConnectedDnsEndpoint.Udp(udpIp))
    }

    if (hasCustomPrivateDns) {
        return ConnectedDnsTarget.Probe(
            ConnectedDnsEndpoint.Dot(connectionDetails.privateDnsHostname!!.trim())
        )
    }

    val systemServers = (physicalDnsServers + connectionDetails.dnsServers)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
    if (systemServers.isEmpty()) {
        return ConnectedDnsTarget.Unavailable(
            "No active system DNS server was found on this network."
        )
    }
    return ConnectedDnsTarget.Probe(ConnectedDnsEndpoint.Udp(systemServers.first()))
}

object DnsConnectionChecker {

    private val KNOWN_DNS_IPS: Map<String, String> = mapOf(
        "1.1.1.1" to "Cloudflare 1.1.1.1",
        "1.0.0.1" to "Cloudflare 1.1.1.1",
        "2606:4700:4700::1111" to "Cloudflare 1.1.1.1",
        "2606:4700:4700::1001" to "Cloudflare 1.1.1.1",
        "1.1.1.2" to "Cloudflare Security (Malware Block)",
        "1.0.0.2" to "Cloudflare Security (Malware Block)",
        "2606:4700:4700::1112" to "Cloudflare Security (Malware Block)",
        "1.1.1.3" to "Cloudflare Family (Malware + Adult Block)",
        "1.0.0.3" to "Cloudflare Family (Malware + Adult Block)",
        "2606:4700:4700::1113" to "Cloudflare Family (Malware + Adult Block)",
        "8.8.8.8" to "Google Public DNS",
        "8.8.4.4" to "Google Public DNS",
        "2001:4860:4860::8888" to "Google Public DNS",
        "2001:4860:4860::8844" to "Google Public DNS",
        "9.9.9.9" to "Quad9 Threat Shield",
        "149.112.112.112" to "Quad9 Threat Shield",
        "9.9.9.10" to "Quad9 Unfiltered",
        "2620:fe::fe" to "Quad9 Threat Shield",
        "2620:fe::9" to "Quad9 Threat Shield",
        "94.140.14.14" to "AdGuard DNS",
        "94.140.15.15" to "AdGuard DNS",
        "94.140.14.15" to "AdGuard Family DNS",
        "94.140.15.16" to "AdGuard Family DNS",
        "2a10:50c0::ad1:ff" to "AdGuard DNS",
        "2a10:50c0::ad2:ff" to "AdGuard DNS",
        "208.67.222.222" to "Cisco OpenDNS",
        "208.67.220.220" to "Cisco OpenDNS",
        "208.67.222.123" to "OpenDNS FamilyShield",
        "208.67.220.123" to "OpenDNS FamilyShield",
        "45.90.28.0" to "NextDNS",
        "45.90.30.0" to "NextDNS",
        "76.76.2.0" to "Control D",
        "76.76.10.0" to "Control D",
        "185.228.168.9" to "CleanBrowsing Security",
        "185.228.169.9" to "CleanBrowsing Security",
        "185.228.168.168" to "CleanBrowsing Family",
        "10.1.10.2" to "NetGate Local VPN DNS Proxy",
        "fd00:1:fd00:1:fd00:1:fd00:2" to "NetGate Local VPN DNS Proxy (IPv6)"
    )

    fun buildInstantSnapshot(
        prefs: FirewallPreferencesState,
        vpnState: VpnRuntimeState,
        connectionDetails: ConnectionDetails
    ): DnsCheckState {
        return evaluateDnsSnapshot(
            prefs = prefs,
            vpnState = vpnState,
            connectionDetails = connectionDetails,
            vpnDnsServers = emptyList(),
            physicalDnsServers = connectionDetails.dnsServers,
            resolvedExitDnsIp = null,
            resolvedExitDnsOrg = null,
            resolvedExitDnsLocation = null,
            resolvedExitDnsFlag = "",
            resolutionLatencyMs = null,
            checkedAtMs = 0L,
            probeError = null
        )
    }

    suspend fun runLiveDnsCheck(
        context: Context,
        prefs: FirewallPreferencesState,
        vpnState: VpnRuntimeState,
        connectionDetails: ConnectionDetails,
        probe: ConnectedDnsProbe = DirectConnectedDnsProbe,
        timeoutMs: Long = CONNECTED_DNS_PROBE_TIMEOUT_MS
    ): DnsCheckState = withContext(Dispatchers.IO) {
        // Fresh capture: VPN and physical interfaces are separated, and cached data is not reused.
        val snapshot = NetworkSnapshotProvider.shared.snapshot(context, allowCached = false)
        val vpnDnsList = snapshot.vpnDnsServers().distinct()
        val physicalDnsList = snapshot.physicalDnsServers()
        val combinedPhysical = (physicalDnsList + connectionDetails.dnsServers).distinct()
        val effectiveNetworkType = if (connectionDetails.activeNetworkType == ActiveNetworkType.NONE) {
            snapshot.activeNetworkType()
        } else {
            connectionDetails.activeNetworkType
        }
        val effectiveDetails = connectionDetails.copy(
            activeNetworkType = effectiveNetworkType,
            dnsServers = combinedPhysical
        )

        var exitIp: String? = null
        var latencyMs: Int? = null
        var probeError: String? = null
        var probeStatus = DnsCheckProbeStatus.IDLE
        var exitOrg: String? = null
        var exitLocation: String? = null
        var exitFlag = ""

        val target = selectConnectedDnsTarget(
            prefs = prefs,
            vpnState = vpnState,
            connectionDetails = effectiveDetails,
            vpnDnsServers = vpnDnsList,
            physicalDnsServers = combinedPhysical,
            activeNetworkType = effectiveNetworkType
        )

        when (target) {
            is ConnectedDnsTarget.Unavailable -> {
                probeStatus = DnsCheckProbeStatus.UNAVAILABLE
                probeError = target.reason
            }

            is ConnectedDnsTarget.Probe -> {
                val query = DnsResponseBuilder.buildQueryPayload(
                    domain = CONNECTED_DNS_PROBE_HOST,
                    qType = DnsRecordType.A,
                    transactionId = CONNECTED_DNS_PROBE_TRANSACTION_ID
                )
                val outcome = try {
                    probe.probe(target.endpoint, query, timeoutMs)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    ConnectedDnsProbeOutcome.Failed(
                        error.message ?: error.javaClass.simpleName
                    )
                }

                when (outcome) {
                    is ConnectedDnsProbeOutcome.Success -> {
                        val answer = outcome.answerIp.trim()
                        if (answer.isEmpty()) {
                            probeStatus = DnsCheckProbeStatus.FAILED
                            probeError = "DNS lookup for $CONNECTED_DNS_PROBE_HOST failed on " +
                                "${target.endpoint.display}: empty A answer."
                        } else {
                            // The diagnostic query went directly to the selected endpoint and a valid
                            // answer came back. Report that endpoint as the verified answering
                            // resolver. Never show the site address from the A answer as a resolver.
                            latencyMs = outcome.latencyMs.coerceAtLeast(1)
                            probeStatus = DnsCheckProbeStatus.SUCCESS
                            val identity = identifyVerifiedResolver(target.endpoint)
                            exitIp = identity.address
                            exitOrg = identity.providerName
                            exitLocation = null
                            exitFlag = ""
                        }
                    }

                    ConnectedDnsProbeOutcome.Timeout -> {
                        probeStatus = DnsCheckProbeStatus.TIMEOUT
                        probeError = "DNS lookup for $CONNECTED_DNS_PROBE_HOST timed out after " +
                            "${timeoutMs} ms on ${target.endpoint.display}."
                    }

                    is ConnectedDnsProbeOutcome.Failed -> {
                        probeStatus = DnsCheckProbeStatus.FAILED
                        probeError = "DNS lookup for $CONNECTED_DNS_PROBE_HOST failed on " +
                            "${target.endpoint.display}: ${outcome.reason}"
                    }

                    is ConnectedDnsProbeOutcome.Unavailable -> {
                        probeStatus = DnsCheckProbeStatus.UNAVAILABLE
                        probeError = outcome.reason
                    }
                }
            }
        }

        evaluateDnsSnapshot(
            prefs = prefs,
            vpnState = vpnState,
            connectionDetails = effectiveDetails,
            vpnDnsServers = vpnDnsList,
            physicalDnsServers = combinedPhysical,
            resolvedExitDnsIp = exitIp,
            resolvedExitDnsOrg = exitOrg,
            resolvedExitDnsLocation = exitLocation,
            resolvedExitDnsFlag = exitFlag,
            resolutionLatencyMs = latencyMs,
            checkedAtMs = System.currentTimeMillis(),
            probeError = probeError,
            probeStatus = probeStatus
        )
    }

    internal fun evaluateDnsSnapshot(
        prefs: FirewallPreferencesState,
        vpnState: VpnRuntimeState,
        connectionDetails: ConnectionDetails,
        vpnDnsServers: List<String>,
        physicalDnsServers: List<String>,
        resolvedExitDnsIp: String?,
        resolvedExitDnsOrg: String?,
        resolvedExitDnsLocation: String?,
        resolvedExitDnsFlag: String,
        resolutionLatencyMs: Int?,
        checkedAtMs: Long,
        probeError: String?,
        probeStatus: DnsCheckProbeStatus? = null
    ): DnsCheckState {
        val isVpnRunning = prefs.isFirewallEnabled && vpnState.isServiceRunning
        val isNetGateDnsProxyActive = isVpnRunning && (
            prefs.isAdBlockerEnabled ||
                prefs.websiteFilterMode != WebsiteFilterMode.OFF ||
                prefs.isHttpsProxyEnabled ||
                prefs.dpiBypassMode != DpiBypassMode.OFF ||
                prefs.isSafeSearchEnabled ||
                prefs.youtubeRestrictedMode.targetHost != null ||
                prefs.isYoutubeAdBlockEnabled ||
                prefs.isDeepMonitorEnabled
            )
        val hasCustomPrivateDns = connectionDetails.isPrivateDnsActive &&
            connectionDetails.privateDnsMode == "hostname" &&
            !connectionDetails.privateDnsHostname.isNullOrBlank()

        val identities = mutableListOf<DnsServerIdentity>()

        if (hasCustomPrivateDns) {
            val host = connectionDetails.privateDnsHostname!!
            identities += DnsServerIdentity(
                address = host,
                providerName = identifyKnownPrivateDnsHostname(host),
                roleLabel = "Android Private DNS (DoT)",
                isEncrypted = true
            )
        }

        if (isNetGateDnsProxyActive) {
            val upstreamLabel = if (prefs.useDohUpstream) {
                "${prefs.selectedUpstreamDns.title} (${prefs.resolvedDohUrl()})"
            } else {
                val udpIp = prefs.resolvedUdpDnsServers().firstOrNull() ?: "1.1.1.1"
                "${identifyKnownDnsIp(udpIp)} ($udpIp)"
            }
            identities += DnsServerIdentity(
                address = if (prefs.useDohUpstream) prefs.resolvedDohUrl() else (prefs.resolvedUdpDnsServers().firstOrNull() ?: "1.1.1.1"),
                providerName = upstreamLabel,
                roleLabel = if (prefs.useDohUpstream) "NetGate VPN Upstream (DoH)" else "NetGate VPN Upstream (UDP/53)",
                isEncrypted = prefs.useDohUpstream
            )
            vpnDnsServers.forEach { ip ->
                identities += DnsServerIdentity(
                    address = ip,
                    providerName = identifyKnownDnsIp(ip),
                    roleLabel = "Local VPN TUN Interface DNS",
                    isEncrypted = prefs.useDohUpstream
                )
            }
        }

        val networkLabel = when (connectionDetails.activeNetworkType) {
            ActiveNetworkType.WIFI -> "Wi-Fi DHCP DNS"
            ActiveNetworkType.MOBILE_DATA -> "Mobile Carrier DNS"
            ActiveNetworkType.OTHER -> "Ethernet DNS"
            ActiveNetworkType.NONE -> "Interface DNS"
        }
        physicalDnsServers.distinct().forEach { ip ->
            identities += DnsServerIdentity(
                address = ip,
                providerName = identifyKnownDnsIp(ip),
                roleLabel = networkLabel,
                isEncrypted = connectionDetails.isPrivateDnsActive && !isNetGateDnsProxyActive
            )
        }

        if (!resolvedExitDnsIp.isNullOrBlank()) {
            val exitProvider = classifyResolverOrg(resolvedExitDnsIp, resolvedExitDnsOrg)
            identities += DnsServerIdentity(
                address = resolvedExitDnsIp,
                providerName = exitProvider,
                roleLabel = "Live Verified Exit Resolver",
                isEncrypted = hasCustomPrivateDns || (isNetGateDnsProxyActive && prefs.useDohUpstream)
            )
        }

        val primaryProvider = when {
            hasCustomPrivateDns -> identifyKnownPrivateDnsHostname(connectionDetails.privateDnsHostname!!)
            isNetGateDnsProxyActive -> {
                if (prefs.selectedUpstreamDns.name == "CUSTOM_DNS") {
                    if (prefs.useDohUpstream) {
                        "Custom DoH (${prefs.resolvedDohUrl()})"
                    } else {
                        "Custom DNS (${prefs.resolvedUdpDnsServers().firstOrNull() ?: "1.1.1.1"})"
                    }
                } else {
                    prefs.selectedUpstreamDns.title
                }
            }
            !resolvedExitDnsIp.isNullOrBlank() -> classifyResolverOrg(resolvedExitDnsIp, resolvedExitDnsOrg)
            physicalDnsServers.isNotEmpty() -> identifyKnownDnsIp(physicalDnsServers.first())
            connectionDetails.activeNetworkType == ActiveNetworkType.NONE -> "Offline (No Active Network)"
            else -> "System Default DNS"
        }

        val transportLabel = when {
            hasCustomPrivateDns -> "Android Private DNS (DoT • Port 853)"
            isNetGateDnsProxyActive && prefs.useDohUpstream -> "Encrypted DoH via NetGate VPN"
            isNetGateDnsProxyActive -> "UDP/53 via NetGate VPN Proxy"
            connectionDetails.isPrivateDnsActive -> "Automatic Private DNS (Opportunistic DoT)"
            connectionDetails.activeNetworkType == ActiveNetworkType.WIFI -> "Wi-Fi Network DNS (Unencrypted Port 53)"
            connectionDetails.activeNetworkType == ActiveNetworkType.MOBILE_DATA -> "Mobile Carrier DNS (Unencrypted Port 53)"
            else -> "System Network DNS"
        }

        val isEncrypted = hasCustomPrivateDns ||
            (isNetGateDnsProxyActive && prefs.useDohUpstream) ||
            connectionDetails.isPrivateDnsActive

        val summary = when {
            probeError != null && checkedAtMs > 0L -> probeError
            checkedAtMs == 0L -> buildString {
                append("Currently configured to use $primaryProvider via $transportLabel.")
                if (physicalDnsServers.isNotEmpty() && !isNetGateDnsProxyActive) {
                    append(" Network DNS: ${physicalDnsServers.joinToString(", ")}.")
                }
            }
            resolutionLatencyMs != null && resolvedExitDnsIp.isNullOrBlank() ->
                "Verified live resolver: $primaryProvider via $transportLabel."
            hasCustomPrivateDns ->
                "System Private DNS (${connectionDetails.privateDnsHostname}) is handling lookups over TLS (DoT)."
            isNetGateDnsProxyActive ->
                "Verified: DNS queries are routed through NetGate VPN to $primaryProvider (${resolvedExitDnsIp ?: "TUN active"})."
            !resolvedExitDnsIp.isNullOrBlank() ->
                "Verified live resolver: ${classifyResolverOrg(resolvedExitDnsIp, resolvedExitDnsOrg)} ($resolvedExitDnsIp) via $transportLabel."
            else ->
                "Using network DNS: ${physicalDnsServers.joinToString(", ").ifEmpty { "Default gateway" }}."
        }

        val effectiveProbeStatus = probeStatus ?: when {
            checkedAtMs == 0L -> DnsCheckProbeStatus.IDLE
            probeError != null -> DnsCheckProbeStatus.FAILED
            resolutionLatencyMs != null -> DnsCheckProbeStatus.SUCCESS
            else -> DnsCheckProbeStatus.IDLE
        }

        return DnsCheckState(
            isChecking = false,
            probeStatus = effectiveProbeStatus,
            connectedProvider = primaryProvider,
            transportLabel = transportLabel,
            isEncrypted = isEncrypted,
            isUsingCustomPrivateDns = hasCustomPrivateDns,
            privateDnsHostname = connectionDetails.privateDnsHostname,
            resolvedExitDnsIp = resolvedExitDnsIp,
            resolvedExitDnsOrg = resolvedExitDnsOrg,
            resolvedExitDnsLocation = resolvedExitDnsLocation,
            resolvedExitDnsFlag = resolvedExitDnsFlag,
            systemDnsServers = identities.distinctBy { "${it.roleLabel}|${it.address}" },
            resolutionLatencyMs = resolutionLatencyMs,
            checkedAtMs = checkedAtMs,
            summary = summary,
            errorMessage = probeError
        )
    }

    fun identifyKnownDnsIp(ip: String): String {
        val clean = ip.trim().lowercase()
        KNOWN_DNS_IPS[clean]?.let { return it }
        return when {
            clean.startsWith("192.168.") || clean.startsWith("10.") || clean.startsWith("172.") || clean.startsWith("fe80:") ->
                "Router / Local Gateway DNS"
            clean.startsWith("172.68.") || clean.startsWith("172.69.") || clean.startsWith("162.158.") ->
                "Cloudflare DNS Edge"
            clean.startsWith("74.125.") || clean.startsWith("172.253.") || clean.startsWith("173.194.") ->
                "Google Public DNS Edge"
            clean.startsWith("94.140.") ->
                "AdGuard DNS Edge"
            clean.startsWith("45.90.") ->
                "NextDNS Edge"
            clean.startsWith("149.112.") || clean.startsWith("9.9.9.") ->
                "Quad9 DNS Edge"
            else -> "ISP / Network Resolver"
        }
    }

    fun identifyKnownPrivateDnsHostname(hostname: String): String {
        val h = hostname.trim().lowercase()
        return when {
            h.contains("security.cloudflare-dns.com") -> "Cloudflare Security (1.1.1.2)"
            h.contains("family.cloudflare-dns.com") -> "Cloudflare Family (1.1.1.3)"
            h.contains("one.one.one.one") || h.contains("cloudflare-dns.com") -> "Cloudflare 1.1.1.1"
            h.contains("dns.google") -> "Google Public DNS"
            h.contains("dns.quad9.net") -> "Quad9 Security"
            h.contains("family.adguard-dns.com") -> "AdGuard Family DNS"
            h.contains("adguard") -> "AdGuard DNS"
            h.contains("nextdns.io") -> "NextDNS"
            h.contains("controld.com") -> "Control D"
            h.contains("cleanbrowsing.org") -> "CleanBrowsing DNS"
            else -> "Custom DoT ($hostname)"
        }
    }

    fun classifyResolverOrg(ip: String, ispOrOrg: String?): String {
        val org = ispOrOrg?.trim().orEmpty()
        val lower = org.lowercase()
        return when {
            lower.contains("cloudflare") -> "Cloudflare 1.1.1.1"
            lower.contains("google") -> "Google Public DNS"
            lower.contains("adguard") -> "AdGuard DNS"
            lower.contains("quad9") -> "Quad9 Security"
            lower.contains("nextdns") -> "NextDNS"
            lower.contains("opendns") || lower.contains("cisco") -> "Cisco OpenDNS"
            org.isNotBlank() && org != "ISP / Network Resolver" -> org
            else -> identifyKnownDnsIp(ip)
        }
    }
}
