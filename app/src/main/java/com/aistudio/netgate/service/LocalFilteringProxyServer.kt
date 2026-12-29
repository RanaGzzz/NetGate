package com.aistudio.netgate.service

import com.aistudio.netgate.AppLog
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DpiBypassMode
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class ProxyFilterDecision(
    val allow: Boolean,
    val reason: String,
    val isAdBlock: Boolean = false,
    val filterListName: String = "",
    val blockReason: AdBlockReason = AdBlockReason.NONE,
    val fullUrl: String = "",
    val latencyMicros: Long = 0L,
    val appPackage: String = "",
    val appName: String = "",
    /** Verified socket attribution, or null when it is unavailable or unverified. */
    val appAttribution: AppAttribution? = null,
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN
)

/**
 * Root-free local HTTP/CONNECT & TLS SNI filtering proxy bound strictly to 127.0.0.1.
 * Evaluates CONNECT hostnames, HTTP Host/URL paths, and TLS ClientHello SNI against
 * NetGate's Website Rules & Ad Filter Engine without breaking TLS certificate pinning,
 * and applies stateless DPI bypass segmentation when enabled.
 */
class LocalFilteringProxyServer(
    private val port: Int,
    private val bindHost: String = "127.0.0.1",
    private val stripTrackingParams: Boolean,
    private val protectSocket: (Socket) -> Boolean,
    private val isClientBlocked: (Socket) -> Boolean = { false },
    private val clientBlockReason: (clientIp: String) -> String? = { null },
    private val evaluateRequest: (host: String, pathAndQuery: String?) -> ProxyFilterDecision,
    /** Optional per-client policy hook (hotspot per-device profiles). */
    private val evaluateRequestForClient:
        ((clientIp: String, host: String, pathAndQuery: String?) -> ProxyFilterDecision)? = null,
    /** Per-client bandwidth cap in bytes/second; 0 means unlimited. */
    private val clientThrottleBytesPerSec: (clientIp: String) -> Long = { 0L },
    /** Serves the hotspot proxy auto-config file when the client asks for /proxy.pac. */
    private val pacFileProvider: ((localAddress: String) -> String)? = null,
    private val resolveTargetHost: (host: String) -> String = { it },
    private val resolveTargetAddresses: (host: String) -> List<InetAddress> = { host ->
        defaultResolveAddressesIpv4First(host)
    },
    private val upstreamProxyProvider: () -> Pair<String, Int>? = { null },
    private val dpiBypassConfigProvider: () -> DpiBypassConfig = { DpiBypassConfig() },
    private val onDpiBypassApplied: (host: String, strategy: DpiStrategy) -> Unit = { _, _ -> },
    /** Passive DPI write telemetry. Null means this proxy instance does not record. */
    private val dpiTelemetry: DpiTelemetrySink? = null,
    private val onRequestLogged: (host: String, decision: ProxyFilterDecision) -> Unit,
    /** Optional callback invoked after a blocked HTTP response is written to the client. */
    private val onBlockResponseWritten: (host: String, decision: ProxyFilterDecision, writeAccepted: Boolean) -> Unit = { _, _, _ -> },
    /**
     * Test-only seam for forcing a failed or partial block-response write. Production callers omit it
     * and use the default implementation, which preserves the response bytes and status.
     */
    private val blockResponseWriterOverride: ((out: OutputStream, reason: String) -> Boolean)? = null,
    private val onClientTraffic: (
        clientIp: String,
        host: String,
        bytesSent: Long,
        bytesReceived: Long,
        allowed: Boolean
    ) -> Unit = { _, _, _, _, _ -> },
    private val onTrafficRelayed: (
        host: String,
        port: Int,
        protocol: String,
        remoteIp: String?,
        bytesSent: Long,
        bytesReceived: Long,
        decision: ProxyFilterDecision
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    private val resolveClientApp: ((Socket) -> Pair<String, String>?)? = null,
    /** Verified EXACT attribution for the accepted client socket, or null. */
    private val resolveClientAttribution: ((Socket) -> AppAttribution?)? = null,
    /** Evaluation with verified client attribution; falls back to [evaluateRequest]. */
    private val evaluateRequestForAttribution:
        ((appAttribution: AppAttribution?, host: String, pathAndQuery: String?) -> ProxyFilterDecision)? = null,
    /**
     * How long a CONNECT client may take to send its first tunnel payload. Without a bound a client
     * could hold one of the [MAX_CONCURRENT_TUNNEL_THREADS] relay slots forever by never writing.
     */
    private val connectPrefaceTimeoutMs: Int = 10_000
) {
    private fun writeBlockResponse(out: OutputStream, reason: String): Boolean =
        runCatching { blockResponseWriterOverride?.invoke(out, reason) ?: writeForbiddenResponse(out, reason) }.getOrDefault(false)

    private val running = AtomicBoolean(false)
    private val threadCounter = AtomicInteger(0)
    private var serverSocket: ServerSocket? = null
    private var acceptExecutor: ExecutorService? = null
    private var workerExecutor: ExecutorService? = null

    /** Client sockets of in-flight connections, closed on stop so worker threads cannot linger. */
    private val activeClients: MutableSet<Socket> = CopyOnWriteArraySet<Socket>()

    /**
     * Upstream sockets of in-flight relays. They are closed on stop for the same reason as
     * [activeClients]: a relay pump blocked in a read on the far side would otherwise survive the
     * executor shutdown and hold its worker thread.
     */
    private val activeUpstreams: MutableSet<Socket> = CopyOnWriteArraySet<Socket>()

    @Volatile
    var boundPort: Int = port
        private set

    val isRunning: Boolean get() = running.get()

    fun start(): Boolean {
        if (!running.compareAndSet(false, true)) return true
        return try {
            val bindAddr = InetAddress.getByName(bindHost)
            val server = ServerSocket().apply {
                reuseAddress = true
            }
            try {
                server.bind(InetSocketAddress(bindAddr, port), 128)
            } catch (bindErr: Exception) {
                if (port != 0 && bindHost == "127.0.0.1") {
                    // Fallback to an ephemeral loopback port if the default port is held in TIME_WAIT
                    server.bind(InetSocketAddress(bindAddr, 0), 128)
                } else {
                    throw bindErr
                }
            }
            boundPort = server.localPort
            serverSocket = server
            acceptExecutor = Executors.newSingleThreadExecutor()
            workerExecutor = newWorkerExecutor()

            acceptExecutor?.execute {
                while (running.get() && !server.isClosed) {
                    try {
                        val client = server.accept()
                        val worker = workerExecutor
                        if (worker == null) {
                            runCatching { client.close() }
                        } else {
                            activeClients.add(client)
                            val submitted = runCatching { worker.execute { handleClient(client) } }.isSuccess
                            if (!submitted) {
                                activeClients.remove(client)
                                runCatching { client.close() }
                            }
                        }
                    } catch (_: Exception) {
                        if (!running.get()) break
                    }
                }
            }
            true
        } catch (e: Exception) {
            // Port/bind failures carry no user data; keep the same fallback (stopped, return false).
            AppLog.error("LocalProxy", "start failed", e)
            running.set(false)
            stop()
            false
        }
    }

    fun stop(): Boolean {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        boundPort = port

        // Close every in-flight client so relay loops blocked in read() return immediately.
        // Copy into a fresh list via the collection constructor (not `toList()`, which has a
        // size==1 fast path that calls `first()` on a separate snapshot and can throw
        // NoSuchElementException under concurrent modification even on a CopyOnWriteArraySet).
        for (client in ArrayList(activeClients)) {
            runCatching { client.close() }
        }
        activeClients.clear()

        // Same for the far side of a relay: an interrupted pump still sits in a socket read.
        for (upstream in ArrayList(activeUpstreams)) {
            runCatching { upstream.close() }
        }
        activeUpstreams.clear()

        val accept = acceptExecutor
        acceptExecutor = null
        val workers = workerExecutor
        workerExecutor = null

        runCatching { accept?.shutdownNow() }
        runCatching { workers?.shutdownNow() }
        val acceptTerminated = runCatching { accept?.awaitTermination(SHUTDOWN_GRACE_MS, TimeUnit.MILLISECONDS) == true }.getOrDefault(false)
        val workersTerminated = runCatching { workers?.awaitTermination(SHUTDOWN_GRACE_MS, TimeUnit.MILLISECONDS) == true }.getOrDefault(false)
        return (accept == null || acceptTerminated) && (workers == null || workersTerminated)
    }

    private fun handleClient(client: Socket) {
        try {
            client.soTimeout = 15_000
            val clientIn = BufferedInputStream(client.getInputStream(), 8192)
            val clientOut = client.getOutputStream()

            val headerBytes = readHttpHeaderBlock(clientIn)
            if (headerBytes.isEmpty()) {
                runCatching { client.close() }
                return
            }

            val headerText = String(headerBytes, Charsets.ISO_8859_1)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty().trim()
            // Exactly method, target and version: extra tokens or a missing HTTP/1.x version are
            // malformed and are never forwarded to an upstream server.
            val parts = requestLine.split(' ').filter { it.isNotEmpty() }
            if (parts.size != 3 || !parts[2].startsWith("HTTP/1.")) {
                runCatching { client.close() }
                return
            }

            val method = parts[0].uppercase()
            val target = parts[1]
            val version = parts[2]
            val clientIp = client.inetAddress?.hostAddress.orEmpty()

            val ipBlockReason = if (clientIp.isNotEmpty()) clientBlockReason(clientIp) else null
            if (isClientBlocked(client) || ipBlockReason != null) {
                val blockedHost = parseAuthority(target, if (method == "CONNECT") 443 else 80).first
                    .ifBlank { target }
                val reason = ipBlockReason ?: "App Firewall"
                val decision = ProxyFilterDecision(allow = false, reason = reason, isAdBlock = false)
                onRequestLogged(blockedHost, decision)
                if (clientIp.isNotEmpty()) {
                    onClientTraffic(clientIp, blockedHost, 0L, 0L, false)
                }
                val clientBlockedWriteAccepted = writeBlockResponse(clientOut, decision.reason)
                onBlockResponseWritten(blockedHost, decision, clientBlockedWriteAccepted)
                runCatching { client.close() }
                return
            }

            if (method == "CONNECT") {
                handleHttpsConnectTunnel(
                    client = client,
                    clientIp = clientIp,
                    clientIn = clientIn,
                    clientOut = clientOut,
                    authority = target
                )
            } else {
                handlePlainHttpRequest(
                    client = client,
                    clientIp = clientIp,
                    clientIn = clientIn,
                    clientOut = clientOut,
                    method = method,
                    target = target,
                    version = version,
                    // subList is a view: `drop(1)` copied the whole header block list per request.
                    headerLines = lines.subList(1, lines.size)
                )
            }
        } catch (_: Exception) {
            runCatching { client.close() }
        } finally {
            activeClients.remove(client)
        }
    }

    private fun handleHttpsConnectTunnel(
        client: Socket,
        clientIp: String,
        clientIn: BufferedInputStream,
        clientOut: OutputStream,
        authority: String
    ) {
        val (host, targetPort) = parseAuthority(authority, defaultPort = 443)
        if (host.isEmpty()) {
            val invalidHostWriteAccepted = writeBlockResponse(clientOut, "Invalid target host")
            onBlockResponseWritten(host, ProxyFilterDecision(allow = false, reason = "Invalid target host"), invalidHostWriteAccepted)
            runCatching { client.close() }
            return
        }

        val initialDecision = decisionFor(client, clientIp, host, null)
        val connectFullUrl = "https://$host${if (targetPort != 443) ":$targetPort" else ""}"
        if (!initialDecision.allow) {
            val logged = enrichDecisionForLog(client, initialDecision, connectFullUrl)
            onRequestLogged(host, logged)
            onTrafficRelayed(host, targetPort, "HTTPS", null, authority.length.toLong(), 0L, logged)
            if (clientIp.isNotEmpty()) {
                onClientTraffic(clientIp, host, authority.length.toLong(), 0L, false)
            }
            val initialWriteAccepted = writeBlockResponse(clientOut, initialDecision.reason)
            onBlockResponseWritten(host, logged, initialWriteAccepted)
            runCatching { client.close() }
            return
        }

        val connectHost = resolveTargetHost(host).ifBlank { host }
        val upstreamProxy = upstreamProxyProvider()
        val dpiConfig = dpiBypassConfigProvider()
        val telemetry = if (dpiConfig.mode == DpiBypassMode.OFF) null else dpiTelemetry

        // Destination policy: a proxy client on the hotspot must not be able to reach this phone's
        // loopback services (including this proxy, which would recurse), link-local peers or LAN
        // hosts through the tunnel. Loopback clients are already able to connect to those
        // addresses themselves, so the guard applies to remote clients only.
        if (upstreamProxy == null && !isLoopbackClient(clientIp)) {
            val refusal = connectDestinationRefusal(clientIp, resolveCandidateAddresses(connectHost))
            if (refusal != null) {
                val blockedDecision = ProxyFilterDecision(allow = false, reason = refusal)
                val logged = enrichDecisionForLog(client, blockedDecision, connectFullUrl)
                onRequestLogged(host, logged)
                onTrafficRelayed(host, targetPort, "HTTPS", null, authority.length.toLong(), 0L, logged)
                if (clientIp.isNotEmpty()) {
                    onClientTraffic(clientIp, host, authority.length.toLong(), 0L, false)
                }
                val refusalWriteAccepted = writeBlockResponse(clientOut, refusal)
                onBlockResponseWritten(host, logged, refusalWriteAccepted)
                runCatching { client.close() }
                return
            }
        }

        var upstream: Socket = openUpstreamConnectSocket(
            connectHost = connectHost,
            targetPort = targetPort,
            upstreamProxy = upstreamProxy,
            dpiConfig = dpiConfig,
            clientOut = clientOut,
            clientIp = clientIp
        ) ?: run {
            runCatching { client.close() }
            return
        }

        try {
            upstream.soTimeout = 0
            client.soTimeout = 0
            client.keepAlive = dpiConfig.idleKeepAliveEnabled

            clientOut.write("HTTP/1.1 200 Connection Established\r\nProxy-Agent: NetGate-SNI-Proxy\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
            clientOut.flush()

            var remoteIp = upstream.inetAddress?.hostAddress
            var activeHost = host
            var initialBytesSent = 0L
            var initialBytesReceived = 0L

            // Read complete initial payload (including full multi-KB post-quantum TLS ClientHello).
            // Bounded: a client that never sends it would otherwise pin the tunnel indefinitely.
            client.soTimeout = connectPrefaceTimeoutMs
            val initialPayload = try {
                readInitialConnectPayload(clientIn)
            } finally {
                runCatching { client.soTimeout = 0 }
            }
            val peekLen = initialPayload.size
            if (peekLen > 0) {
                // Parsed once: the same walk feeds the SNI block decision and the segmentation below.
                val hello = DpiBypassEngine.parseTlsClientHello(initialPayload, peekLen)
                val isClientHello = hello != null
                val sniHost = hello?.sniHost
                if (!sniHost.isNullOrEmpty() && !sniHost.equals(host, ignoreCase = true)) {
                    val sniDecision = decisionFor(client, clientIp, sniHost, null)
                    val sniFullUrl = "https://$sniHost${if (targetPort != 443) ":$targetPort" else ""}"
                    if (!sniDecision.allow) {
                        val logged = enrichDecisionForLog(client, sniDecision, sniFullUrl)
                        onRequestLogged(sniHost, logged)
                        onTrafficRelayed(sniHost, targetPort, "HTTPS", remoteIp, peekLen.toLong(), 0L, logged)
                        if (clientIp.isNotEmpty()) {
                            onClientTraffic(clientIp, sniHost, peekLen.toLong(), 0L, false)
                        }
                        runCatching { upstream.close() }
                        runCatching { client.close() }
                        return
                    }
                    activeHost = sniHost
                }
                val activeUrl = "https://$activeHost${if (targetPort != 443) ":$targetPort" else ""}"
                onRequestLogged(activeHost, enrichDecisionForLog(client, initialDecision, activeUrl))

                if (!isClientHello) {
                    // Non-TLS CONNECT tunnel (e.g. WebSocket/raw TCP): forward intact without splitting
                    upstream.getOutputStream().write(initialPayload, 0, peekLen)
                    upstream.getOutputStream().flush()
                    initialBytesSent = peekLen.toLong()
                } else {
                    var activeStrategy = DpiBypassEngine.resolveStrategy(activeHost, dpiConfig)
                    var handshakeSent = false

                    if (dpiConfig.mode == DpiBypassMode.AUTOPILOT) {
                        val firstResp = writeAndProbeTlsServerHello(
                            upstream = upstream,
                            packet = initialPayload,
                            length = peekLen,
                            strategy = activeStrategy,
                            chunkSize = dpiConfig.chunkSize,
                            fragmentDelayMs = dpiConfig.fragmentDelayMs,
                            hello = hello,
                            telemetry = telemetry
                        )

                        if (firstResp != null) {
                            clientOut.write(firstResp)
                            clientOut.flush()
                            initialBytesReceived = firstResp.size.toLong()
                            handshakeSent = true
                            DpiBypassEngine.recordSuccess(activeHost, activeStrategy)
                            onDpiBypassApplied(activeHost, activeStrategy)
                        } else {
                            // Strategy timed out or received DPI RST/EOF: try escalated strategy, then DIRECT fallback
                            runCatching { upstream.close() }
                            val escalated = if (activeStrategy != DpiStrategy.MICRO_CHUNKS) {
                                DpiBypassEngine.escalateOnFailure(activeHost, activeStrategy) ?: DpiStrategy.MICRO_CHUNKS
                            } else {
                                null
                            }

                            var recovered = false
                            if (escalated != null) {
                                val retrySocket = openUpstreamConnectSocket(
                                    connectHost = connectHost,
                                    targetPort = targetPort,
                                    upstreamProxy = upstreamProxy,
                                    dpiConfig = dpiConfig,
                                    clientOut = null,
                                    clientIp = clientIp
                                )
                                if (retrySocket != null) {
                                    upstream = retrySocket
                                    remoteIp = upstream.inetAddress?.hostAddress
                                    val escalatedResp = writeAndProbeTlsServerHello(
                                        upstream = upstream,
                                        packet = initialPayload,
                                        length = peekLen,
                                        strategy = escalated,
                                        chunkSize = dpiConfig.chunkSize,
                                        fragmentDelayMs = dpiConfig.fragmentDelayMs,
                                        hello = hello,
                                        telemetry = telemetry
                                    )
                                    if (escalatedResp != null) {
                                        clientOut.write(escalatedResp)
                                        clientOut.flush()
                                        initialBytesReceived = escalatedResp.size.toLong()
                                        handshakeSent = true
                                        recovered = true
                                        DpiBypassEngine.recordSuccess(activeHost, escalated)
                                        onDpiBypassApplied(activeHost, escalated)
                                    } else {
                                        runCatching { upstream.close() }
                                    }
                                }
                            }

                            if (!recovered) {
                                // Final DIRECT fallback so strict servers/CDNs that reject TCP splitting still load
                                val directSocket = openUpstreamConnectSocket(
                                    connectHost = connectHost,
                                    targetPort = targetPort,
                                    upstreamProxy = upstreamProxy,
                                    dpiConfig = dpiConfig,
                                    clientOut = null,
                                    clientIp = clientIp
                                ) ?: run {
                                    runCatching { client.close() }
                                    return
                                }
                                upstream = directSocket
                                upstream.soTimeout = 0
                                remoteIp = upstream.inetAddress?.hostAddress
                                activeStrategy = DpiStrategy.DIRECT
                            }
                        }
                    }

                    if (!handshakeSent) {
                        DpiBypassEngine.writeTlsClientHello(
                            output = upstream.getOutputStream(),
                            packet = initialPayload,
                            length = peekLen,
                            strategy = activeStrategy,
                            chunkSize = dpiConfig.chunkSize,
                            fragmentDelayMs = dpiConfig.fragmentDelayMs,
                            hello = hello,
                            telemetry = telemetry
                        )
                        if (activeStrategy != DpiStrategy.DIRECT) {
                            DpiBypassEngine.recordSuccess(activeHost, activeStrategy)
                            onDpiBypassApplied(activeHost, activeStrategy)
                        }
                    }
                    initialBytesSent = peekLen.toLong()
                }
            } else {
                onRequestLogged(host, enrichDecisionForLog(client, initialDecision, connectFullUrl))
            }

            relayBidirectional(
                client = client,
                clientIp = clientIp,
                clientIn = clientIn,
                clientOut = clientOut,
                upstream = upstream,
                host = activeHost,
                port = targetPort,
                protocol = "HTTPS",
                remoteIp = remoteIp,
                initialBytesSent = initialBytesSent,
                initialBytesReceived = initialBytesReceived,
                decision = initialDecision
            )
        } catch (_: Exception) {
            runCatching { upstream.close() }
            runCatching { client.close() }
        }
    }

    /**
     * Reads the first payload of a CONNECT tunnel, assembling a complete TLS ClientHello record when
     * it arrives split across reads.
     *
     * The assembly buffer is allocated once at the record's declared size and filled in place; the
     * previous version copied the first read into a `ByteArrayOutputStream`, grew it through a
     * scratch buffer and then copied again on `toByteArray()`. The whole first read is handed back
     * as-is when it already fills the scratch buffer, which is the common case for large
     * post-quantum ClientHellos.
     */
    private fun readInitialConnectPayload(clientIn: BufferedInputStream): ByteArray {
        val firstChunk = ByteArray(4096)
        // Deliberately not swallowed: a SocketTimeoutException here is the preface timeout firing,
        // and the caller must tear the half-open tunnel down instead of relaying it.
        val firstLen = try {
            clientIn.read(firstChunk)
        } catch (_: SocketTimeoutException) {
            throw SocketTimeoutException("CONNECT preface timed out")
        }
        if (firstLen <= 0) return ByteArray(0)

        // If this is not a TLS Handshake record (0x16 0x03 ...), hand the raw bytes over untouched.
        if (firstLen < 5 ||
            (firstChunk[0].toInt() and 0xFF) != 0x16 ||
            (firstChunk[1].toInt() and 0xFF) != 0x03
        ) {
            return if (firstLen == firstChunk.size) firstChunk else firstChunk.copyOf(firstLen)
        }

        val recordPayloadLen = ((firstChunk[3].toInt() and 0xFF) shl 8) or (firstChunk[4].toInt() and 0xFF)
        val totalExpected = (5 + recordPayloadLen).coerceIn(5, 16_384)
        if (firstLen >= totalExpected) {
            return if (firstLen == firstChunk.size) firstChunk else firstChunk.copyOf(firstLen)
        }

        val assembled = ByteArray(totalExpected)
        System.arraycopy(firstChunk, 0, assembled, 0, firstLen)
        var filled = firstLen
        while (filled < totalExpected) {
            val readMore = runCatching {
                clientIn.read(assembled, filled, totalExpected - filled)
            }.getOrDefault(-1)
            if (readMore <= 0) break
            filled += readMore
        }
        return if (filled == assembled.size) assembled else assembled.copyOf(filled)
    }

    private fun writeAndProbeTlsServerHello(
        upstream: Socket,
        packet: ByteArray,
        length: Int,
        strategy: DpiStrategy,
        chunkSize: Int,
        fragmentDelayMs: Int,
        hello: TlsClientHelloInfo? = null,
        telemetry: DpiTelemetrySink? = null
    ): ByteArray? {
        return runCatching {
            DpiBypassEngine.writeTlsClientHello(
                output = upstream.getOutputStream(),
                packet = packet,
                length = length,
                strategy = strategy,
                chunkSize = chunkSize,
                fragmentDelayMs = fragmentDelayMs,
                hello = hello,
                telemetry = telemetry
            )
            upstream.soTimeout = 1_600
            val serverProbe = ByteArray(4096)
            val probeLen = upstream.getInputStream().read(serverProbe)
            upstream.soTimeout = 0
            if (probeLen > 0) serverProbe.copyOf(probeLen) else null
        }.getOrNull()
    }

    private fun openUpstreamConnectSocket(
        connectHost: String,
        targetPort: Int,
        upstreamProxy: Pair<String, Int>?,
        dpiConfig: DpiBypassConfig,
        clientOut: OutputStream?,
        clientIp: String
    ): Socket? {
        if (upstreamProxy != null) {
            val (proxyHost, proxyPort) = upstreamProxy
            val proxyCandidates = resolveCandidateAddresses(proxyHost)

            for (addr in proxyCandidates) {
                val candidate = Socket()
                if (!protectSocket(candidate)) {
                    runCatching { candidate.close() }
                    continue
                }
                candidate.tcpNoDelay = dpiConfig.mode != DpiBypassMode.OFF
                candidate.keepAlive = dpiConfig.idleKeepAliveEnabled
                val connectedOk = runCatching {
                    candidate.connect(InetSocketAddress(addr, proxyPort), 4_500)
                }.isSuccess
                if (!connectedOk) {
                    runCatching { candidate.close() }
                    continue
                }

                val handshakeOk = runCatching {
                    val upstreamOut = candidate.getOutputStream()
                    val connectReq = "CONNECT $connectHost:$targetPort HTTP/1.1\r\n" +
                        "Host: $connectHost:$targetPort\r\n" +
                        "Proxy-Connection: keep-alive\r\n\r\n"
                    upstreamOut.write(connectReq.toByteArray(Charsets.ISO_8859_1))
                    upstreamOut.flush()

                    val proxyRespBytes = readHttpHeaderBlock(candidate.getInputStream())
                    val statusLine = String(proxyRespBytes, Charsets.ISO_8859_1)
                        .substringBefore("\r\n")
                    if (!statusLine.contains(" 200")) {
                        if (clientOut != null) {
                            writeBlockResponse(clientOut, "Upstream SNI proxy rejected CONNECT")
                        }
                        runCatching { candidate.close() }
                        return null
                    }
                    true
                }.getOrDefault(false)

                if (handshakeOk) {
                    return candidate
                }
                runCatching { candidate.close() }
            }

            // Fallback to hostname-based connect if IP candidates were empty or unreachable
            val fallbackProxySocket = Socket()
            return try {
                if (!protectSocket(fallbackProxySocket)) {
                    runCatching { fallbackProxySocket.close() }
                    return null
                }
                fallbackProxySocket.tcpNoDelay = dpiConfig.mode != DpiBypassMode.OFF
                fallbackProxySocket.keepAlive = dpiConfig.idleKeepAliveEnabled
                fallbackProxySocket.connect(InetSocketAddress(proxyHost, proxyPort), 5_500)
                val upstreamOut = fallbackProxySocket.getOutputStream()
                val connectReq = "CONNECT $connectHost:$targetPort HTTP/1.1\r\n" +
                    "Host: $connectHost:$targetPort\r\n" +
                    "Proxy-Connection: keep-alive\r\n\r\n"
                upstreamOut.write(connectReq.toByteArray(Charsets.ISO_8859_1))
                upstreamOut.flush()

                val proxyRespBytes = readHttpHeaderBlock(fallbackProxySocket.getInputStream())
                val statusLine = String(proxyRespBytes, Charsets.ISO_8859_1)
                    .substringBefore("\r\n")
                if (!statusLine.contains(" 200")) {
                    if (clientOut != null) {
                        writeBlockResponse(clientOut, "Upstream SNI proxy rejected CONNECT")
                    }
                    runCatching { fallbackProxySocket.close() }
                    return null
                }
                fallbackProxySocket
            } catch (_: Exception) {
                runCatching { fallbackProxySocket.close() }
                null
            }
        }

        val candidates = resolveCandidateAddresses(connectHost)
        for (addr in candidates) {
            if (connectDestinationRefusal(clientIp, listOf(addr)) != null) continue
            val socket = Socket()
            if (!protectSocket(socket)) {
                runCatching { socket.close() }
                continue
            }
            socket.tcpNoDelay = dpiConfig.mode != DpiBypassMode.OFF
            socket.keepAlive = dpiConfig.idleKeepAliveEnabled
            val ok = runCatching {
                socket.connect(InetSocketAddress(addr, targetPort), 4_500)
            }.isSuccess
            if (ok) {
                return socket
            }
            runCatching { socket.close() }
        }

        // Last-resort connect if custom resolution returned nothing. The address is resolved here
        // (never handed to the socket as a name) so the destination guard covers this path too.
        val fallbackCandidates = runCatching {
            sortIpv4First(InetAddress.getAllByName(connectHost).toList())
        }.getOrDefault(emptyList())
        for (addr in fallbackCandidates) {
            if (connectDestinationRefusal(clientIp, listOf(addr)) != null) continue
            val fallback = Socket()
            if (!protectSocket(fallback)) {
                runCatching { fallback.close() }
                continue
            }
            fallback.tcpNoDelay = dpiConfig.mode != DpiBypassMode.OFF
            fallback.keepAlive = dpiConfig.idleKeepAliveEnabled
            val connected = runCatching {
                fallback.connect(InetSocketAddress(addr, targetPort), 5_500)
            }.isSuccess
            if (connected) return fallback
            runCatching { fallback.close() }
        }
        return null
    }

    private fun decisionFor(
        client: Socket,
        clientIp: String,
        host: String,
        pathAndQuery: String?
    ): ProxyFilterDecision {
        val attribution = runCatching { resolveClientAttribution?.invoke(client) }.getOrNull()
            ?.takeIf { it.type == AppAttributionType.EXACT && !it.primaryPackage.isNullOrBlank() }
        return evaluateRequestForClient?.invoke(clientIp, host, pathAndQuery)
            ?: evaluateRequestForAttribution?.invoke(attribution, host, pathAndQuery)
            ?: evaluateRequest(host, pathAndQuery)
    }

    private fun enrichDecisionForLog(
        client: Socket,
        decision: ProxyFilterDecision,
        fullUrl: String
    ): ProxyFilterDecision {
        val owner = runCatching { resolveClientApp?.invoke(client) }.getOrNull()
        val attribution = runCatching { resolveClientAttribution?.invoke(client) }.getOrNull()
        return decision.copy(
            fullUrl = fullUrl,
            appPackage = owner?.first ?: decision.appPackage,
            appName = owner?.second ?: decision.appName,
            appAttribution = attribution ?: decision.appAttribution
        )
    }

    private fun writePacResponse(out: OutputStream, body: String) {
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: application/x-ns-proxy-autoconfig\r\n" +
            "Cache-Control: no-store\r\n" +
            "Content-Length: ${bodyBytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        runCatching {
            out.write(header.toByteArray(Charsets.ISO_8859_1))
            out.write(bodyBytes)
            out.flush()
        }
    }

    private fun resolveCandidateAddresses(host: String): List<InetAddress> {
        val fromProvider = runCatching { resolveTargetAddresses(host) }.getOrNull().orEmpty()
        if (fromProvider.isNotEmpty()) {
            return sortIpv4First(fromProvider)
        }
        return defaultResolveAddressesIpv4First(host)
    }

    private fun handlePlainHttpRequest(
        client: Socket,
        clientIp: String,
        clientIn: BufferedInputStream,
        clientOut: OutputStream,
        method: String,
        target: String,
        version: String,
        headerLines: List<String>
    ) {
        val hostHeader = headerLines.firstOrNull {
            it.startsWith("Host:", ignoreCase = true)
        }?.substringAfter(':')?.trim().orEmpty()

        val cleanedTarget: String
        val authority: String
        val pathAndQuery: String

        if (target.startsWith("http://", ignoreCase = true)) {
            val withoutScheme = target.substring(7)
            val slashIdx = withoutScheme.indexOf('/')
            authority = if (slashIdx >= 0) withoutScheme.substring(0, slashIdx) else withoutScheme
            val rawPath = if (slashIdx >= 0) withoutScheme.substring(slashIdx) else "/"
            pathAndQuery = if (stripTrackingParams) {
                AdBlockFilterEngine.stripTrackingQueryParams(rawPath)
            } else {
                rawPath
            }
            cleanedTarget = pathAndQuery
        } else {
            authority = hostHeader
            pathAndQuery = if (stripTrackingParams) {
                AdBlockFilterEngine.stripTrackingQueryParams(target)
            } else {
                target
            }
            cleanedTarget = pathAndQuery
        }

        val (host, targetPort) = parseAuthority(authority, defaultPort = 80)
        if (host.isEmpty()) {
            val missingHostWriteAccepted = writeBlockResponse(clientOut, "Missing Host header")
            onBlockResponseWritten(host, ProxyFilterDecision(allow = false, reason = "Missing Host header"), missingHostWriteAccepted)
            runCatching { client.close() }
            return
        }

        val pacProvider = pacFileProvider
        if (pacProvider != null && method.equals("GET", ignoreCase = true) &&
            target.substringBefore('?').trimEnd('/').endsWith("/proxy.pac")
        ) {
            val localIp = client.localAddress?.hostAddress.orEmpty()
            writePacResponse(clientOut, pacProvider.invoke(localIp))
            runCatching { client.close() }
            return
        }

        val decision = decisionFor(client, clientIp, host, pathAndQuery)
        val fullUrl = "http://$host${if (targetPort != 80) ":$targetPort" else ""}$cleanedTarget"
        val enrichedDecision = enrichDecisionForLog(client, decision, fullUrl)
        onRequestLogged(host, enrichedDecision)
        if (!decision.allow) {
            onTrafficRelayed(host, targetPort, "HTTP", null, cleanedTarget.length.toLong(), 0L, enrichedDecision)
            if (clientIp.isNotEmpty()) {
                onClientTraffic(clientIp, host, cleanedTarget.length.toLong(), 0L, false)
            }
            val plainBlockWriteAccepted = writeBlockResponse(clientOut, decision.reason)
            onBlockResponseWritten(host, enrichedDecision, plainBlockWriteAccepted)
            runCatching { client.close() }
            return
        }

        val connectHost = resolveTargetHost(host).ifBlank { host }
        val dpiConfig = dpiBypassConfigProvider()
        val telemetry = if (dpiConfig.mode == DpiBypassMode.OFF) null else dpiTelemetry
        val strategy = DpiBypassEngine.resolveStrategy(host, dpiConfig)
        val upstream = openUpstreamConnectSocket(
            connectHost = connectHost,
            targetPort = targetPort,
            upstreamProxy = null,
            dpiConfig = dpiConfig,
            clientOut = clientOut,
            clientIp = clientIp
        ) ?: run {
            runCatching { client.close() }
            return
        }
        try {
            upstream.soTimeout = 0
            client.keepAlive = dpiConfig.idleKeepAliveEnabled
            client.soTimeout = 0

            val rebuiltHeaders = StringBuilder()
            rebuiltHeaders.append("$method $cleanedTarget $version\r\n")
            var hasHost = false
            for (line in headerLines) {
                if (line.isBlank()) continue
                if (line.startsWith("Proxy-Connection:", ignoreCase = true)) continue
                if (line.startsWith("Host:", ignoreCase = true)) hasHost = true
                rebuiltHeaders.append(line).append("\r\n")
            }
            if (!hasHost) {
                rebuiltHeaders.append("Host: $authority\r\n")
            }
            rebuiltHeaders.append("\r\n")

            val finalHeaderText = DpiBypassEngine.transformPlainHttpHeaders(rebuiltHeaders.toString(), strategy)
            val headerOutBytes = finalHeaderText.toByteArray(Charsets.ISO_8859_1)
            val upstreamOut = upstream.getOutputStream()
            DpiBypassEngine.writeHttpRequest(
                output = upstreamOut,
                headerBytes = headerOutBytes,
                strategy = strategy,
                chunkSize = dpiConfig.chunkSize,
                fragmentDelayMs = dpiConfig.fragmentDelayMs,
                telemetry = telemetry
            )
            if (strategy != DpiStrategy.DIRECT) {
                DpiBypassEngine.recordSuccess(host, strategy)
                onDpiBypassApplied(host, strategy)
            }

            relayBidirectional(
                client = client,
                clientIp = clientIp,
                clientIn = clientIn,
                clientOut = clientOut,
                upstream = upstream,
                host = host,
                port = targetPort,
                protocol = "HTTP",
                remoteIp = upstream.inetAddress?.hostAddress,
                initialBytesSent = headerOutBytes.size.toLong(),
                initialBytesReceived = 0L,
                decision = decision
            )
        } catch (_: Exception) {
            runCatching { upstream.close() }
            runCatching { client.close() }
        }
    }

    private fun relayBidirectional(
        client: Socket,
        clientIp: String,
        clientIn: InputStream,
        clientOut: OutputStream,
        upstream: Socket,
        host: String,
        port: Int,
        protocol: String,
        remoteIp: String?,
        initialBytesSent: Long,
        initialBytesReceived: Long,
        decision: ProxyFilterDecision
    ) {
        val upstreamIn = upstream.getInputStream()
        val upstreamOut = upstream.getOutputStream()
        val sentCounter = AtomicLong(initialBytesSent)
        val recvCounter = AtomicLong(initialBytesReceived)
        val abortedByPolicy = AtomicBoolean(false)
        val throttleBytesPerSec = runCatching { clientThrottleBytesPerSec(clientIp) }
            .getOrDefault(0L)
            .coerceAtLeast(0L)
        // Both pumps report here. The last one to finish flushes the remaining counters and
        // closes both sockets, so a tunnel never needs a third thread parked on a latch.
        val pumpsRemaining = AtomicInteger(2)
        activeUpstreams.add(upstream)

        fun enforceClientQuotaOrBan(): Boolean {
            if (clientIp.isNotEmpty() && clientBlockReason(clientIp) != null) {
                abortedByPolicy.set(true)
                runCatching { upstream.close() }
                runCatching { client.close() }
                return true
            }
            return false
        }

        // Emit initial connection registration immediately for live UI visibility
        if (initialBytesSent > 0L || initialBytesReceived > 0L) {
            val initialFlushSent = sentCounter.getAndSet(0L)
            val initialFlushRecv = recvCounter.getAndSet(0L)
            if (initialFlushSent > 0L || initialFlushRecv > 0L) {
                onTrafficRelayed(host, port, protocol, remoteIp, initialFlushSent, initialFlushRecv, decision)
                if (clientIp.isNotEmpty()) {
                    onClientTraffic(clientIp, host, initialFlushSent, initialFlushRecv, true)
                }
            }
        }
        if (enforceClientQuotaOrBan()) {
            // The ban path closed both sockets above but no pump will ever run for this relay, so
            // drop the registration here: finishPump() is what normally removes it, and a closed
            // socket left in the set would accumulate for the life of the proxy.
            activeUpstreams.remove(upstream)
            return
        }

        // The worker pool is nulled when the proxy stops. Handing the relay to a null executor used
        // to leave both sockets open forever, so fail closed and release them here.
        val executor = workerExecutor
        if (executor == null) {
            activeUpstreams.remove(upstream)
            runCatching { client.close() }
            runCatching { upstream.close() }
            return
        }

        fun finishPump() {
            if (pumpsRemaining.decrementAndGet() != 0) return
            val remSent = sentCounter.getAndSet(0L)
            val remRecv = recvCounter.getAndSet(0L)
            if (remSent > 0L || remRecv > 0L) {
                onTrafficRelayed(host, port, protocol, remoteIp, remSent, remRecv, decision)
                if (clientIp.isNotEmpty()) {
                    onClientTraffic(clientIp, host, remSent, remRecv, true)
                }
            }
            runCatching { upstream.close() }
            runCatching { client.close() }
            activeUpstreams.remove(upstream)
        }

        // A rejected submit means the pool is at its cap; that pump can never run, so release its
        // slot here and let the remaining pump do the final flush and close.
        fun submitPump(work: () -> Unit) {
            val accepted = runCatching {
                executor.execute {
                    try {
                        work()
                    } finally {
                        finishPump()
                    }
                }
            }.isSuccess
            if (!accepted) finishPump()
        }

        submitPump {
            runCatching {
                copyStreamWithProgress(clientIn, upstreamOut, abortedByPolicy, throttleBytesPerSec) { chunkBytes ->
                    val pending = sentCounter.addAndGet(chunkBytes)
                    if (pending >= 32_768L) {
                        val flushed = sentCounter.getAndSet(0L)
                        if (flushed > 0L) {
                            onTrafficRelayed(host, port, protocol, remoteIp, flushed, 0L, decision)
                            if (clientIp.isNotEmpty()) {
                                onClientTraffic(clientIp, host, flushed, 0L, true)
                            }
                        }
                        enforceClientQuotaOrBan()
                    }
                }
                runCatching { upstream.shutdownOutput() }
            }
        }

        submitPump {
            runCatching {
                copyStreamWithProgress(upstreamIn, clientOut, abortedByPolicy, throttleBytesPerSec) { chunkBytes ->
                    val pending = recvCounter.addAndGet(chunkBytes)
                    if (pending >= 32_768L) {
                        val flushed = recvCounter.getAndSet(0L)
                        if (flushed > 0L) {
                            onTrafficRelayed(host, port, protocol, remoteIp, 0L, flushed, decision)
                            if (clientIp.isNotEmpty()) {
                                onClientTraffic(clientIp, host, 0L, flushed, true)
                            }
                        }
                        enforceClientQuotaOrBan()
                    }
                }
                runCatching { client.shutdownOutput() }
            }
        }
    }

    /**
     * A tunnel needs a thread the moment it is accepted; there is no queue to park in. The pool is
     * capped so a flood of connections cannot create unbounded threads the way a cached pool could,
     * and the accept loop closes a client whose submit is rejected.
     */
    private fun newWorkerExecutor(): ExecutorService {
        val threadFactory = ThreadFactory { runnable ->
            Thread(runnable, WORKER_THREAD_PREFIX + threadCounter.incrementAndGet()).apply {
                isDaemon = true
            }
        }
        return ThreadPoolExecutor(
            0,
            MAX_CONCURRENT_TUNNEL_THREADS,
            WORKER_KEEP_ALIVE_SECONDS,
            TimeUnit.SECONDS,
            SynchronousQueue(),
            threadFactory
        )
    }

    private fun copyStreamWithProgress(
        input: InputStream,
        output: OutputStream,
        aborted: AtomicBoolean,
        bytesPerSec: Long = 0L,
        onBytes: (Long) -> Unit
    ) {
        val buf = ByteArray(16_384)
        val startedAt = System.currentTimeMillis()
        var totalBytes = 0L
        try {
            while (running.get() && !aborted.get()) {
                val read = input.read(buf)
                if (read < 0) break
                output.write(buf, 0, read)
                output.flush()
                if (read > 0) {
                    totalBytes += read
                    onBytes(read.toLong())
                    // Token-bucket style pacing for the per-device speed limiter.
                    if (bytesPerSec > 0L) {
                        val expectedMs = (totalBytes * 1000L) / bytesPerSec
                        val elapsedMs = System.currentTimeMillis() - startedAt
                        val sleepMs = (expectedMs - elapsedMs).coerceIn(0L, 250L)
                        if (sleepMs > 0L) {
                            try {
                                Thread.sleep(sleepMs)
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                                return
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Stream closed normally
        }
    }

    private fun readHttpHeaderBlock(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream(1024)
        var prev3 = 0
        var prev2 = 0
        var prev1 = 0
        var count = 0
        while (count < 16_384) {
            val b = input.read()
            if (b < 0) break
            out.write(b)
            count++
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                break
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        return out.toByteArray()
    }

    private fun writeForbiddenResponse(out: OutputStream, reason: String): Boolean {
        val body = "Blocked by NetGate HTTPS Filtering Proxy ($reason)"
        // Encoded once: the old code encoded the body a second time just to measure it.
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val resp = "HTTP/1.1 403 Forbidden\r\n" +
            "Content-Type: text/plain; charset=utf-8\r\n" +
            "Content-Length: ${bodyBytes.size}\r\n" +
            "Connection: close\r\n\r\n$body"
        return runCatching {
            out.write(resp.toByteArray(Charsets.UTF_8))
            out.flush()
            true
        }.getOrDefault(false)
    }

    companion object {
        /** Upper bound for executor termination on stop; never blocks the caller for long. */
        private const val SHUTDOWN_GRACE_MS = 500L

        /** Generous cap on tunnel threads: each CONNECT tunnel takes up to two relay threads. */
        private const val MAX_CONCURRENT_TUNNEL_THREADS = 256
        private const val WORKER_KEEP_ALIVE_SECONDS = 30L
        private const val WORKER_THREAD_PREFIX = "netgate-proxy-worker-"

        fun sortIpv4First(addresses: List<InetAddress>): List<InetAddress> {
            if (addresses.size <= 1) return addresses
            val v4 = addresses.filterIsInstance<Inet4Address>()
            val other = addresses.filter { it !is Inet4Address }
            return (v4 + other).distinct()
        }

        fun defaultResolveAddressesIpv4First(host: String): List<InetAddress> {
            return runCatching {
                sortIpv4First(InetAddress.getAllByName(host).toList())
            }.getOrDefault(emptyList())
        }

        /**
         * Splits an authority into host and port, returning an empty host when it is malformed.
         *
         * A bad authority must never fall back to the default port: `CONNECT host:99x` previously
         * became a tunnel to port 443, and a bare IPv6 address was split at its last colon so
         * `2001:db8::1` turned into host `2001:db8:` on port 1. Both are rejected now.
         */
        fun parseAuthority(authority: String, defaultPort: Int): Pair<String, Int> {
            val trimmed = authority.trim()
            if (trimmed.isEmpty()) return "" to defaultPort

            val host: String
            val portText: String?
            if (trimmed.startsWith("[")) {
                val endBracket = trimmed.indexOf(']')
                if (endBracket <= 1) return "" to defaultPort
                host = trimmed.substring(1, endBracket)
                val rest = trimmed.substring(endBracket + 1)
                portText = when {
                    rest.isEmpty() -> null
                    rest.startsWith(":") -> rest.substring(1)
                    else -> return "" to defaultPort
                }
            } else if (trimmed.count { it == ':' } >= 2) {
                // Unbracketed IPv6: RFC 3986 requires brackets before a port, so the whole string
                // is the host and nothing here may be mistaken for a port.
                host = trimmed
                portText = null
            } else {
                val colonIdx = trimmed.lastIndexOf(':')
                if (colonIdx == 0) return "" to defaultPort
                if (colonIdx > 0) {
                    host = trimmed.substring(0, colonIdx).trim()
                    portText = trimmed.substring(colonIdx + 1).trim()
                } else {
                    host = trimmed
                    portText = null
                }
            }

            if (!isValidAuthorityHost(host)) return "" to defaultPort
            val port = if (portText.isNullOrEmpty()) {
                defaultPort
            } else {
                portText.toIntOrNull() ?: return "" to defaultPort
            }
            if (port !in 1..65535) return "" to defaultPort
            return host to port
        }

        private fun isValidAuthorityHost(host: String): Boolean {
            if (host.isEmpty() || host.length > 253) return false
            if (host.any { it.isWhitespace() || it.isISOControl() }) return false
            if (host.any { it == '/' || it == '@' || it == '?' || it == '#' || it == '\\' || it == '[' || it == ']' }) {
                return false
            }
            if (host.count { it == ':' } >= 2) {
                return host.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }
            }
            return host.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }
        }

        /** True for clients that already have host-local access, i.e. the device's own apps. */
        internal fun isLoopbackClient(clientIp: String): Boolean {
            val ip = clientIp.trim().removeSurrounding("[", "]").substringBefore('%')
            if (ip.isEmpty()) return false
            return runCatching { InetAddress.getByName(ip).isLoopbackAddress }.getOrDefault(false)
        }

        /** Loopback, private, link-local, unspecified and multicast destinations. */
        internal fun isForbiddenProxyDestination(address: InetAddress): Boolean {
            if (address.isAnyLocalAddress || address.isLoopbackAddress ||
                address.isLinkLocalAddress || address.isMulticastAddress
            ) {
                return true
            }
            val bytes = address.address
            if (address is Inet4Address) {
                val first = bytes[0].toInt() and 0xFF
                val second = bytes[1].toInt() and 0xFF
                return first == 0 || first == 10 ||
                    (first == 172 && second in 16..31) ||
                    (first == 192 && second == 168) ||
                    first >= 224
            }
            if (address is Inet6Address) {
                // fc00::/7 unique-local addresses.
                return (bytes[0].toInt() and 0xFE) == 0xFC
            }
            return true
        }

        /**
         * Refusal reason for a resolved destination, or null when it may be proxied.
         *
         * Any forbidden candidate refuses the whole host: a name that resolves to both a public and
         * a private address must not be usable to reach the private one.
         */
        internal fun connectDestinationRefusal(clientIp: String, addresses: List<InetAddress>): String? {
            if (addresses.isEmpty()) return null
            if (isLoopbackClient(clientIp)) return null
            return if (addresses.any { isForbiddenProxyDestination(it) }) {
                "Destination not allowed"
            } else {
                null
            }
        }

        /**
         * Parses an unencrypted TLS ClientHello packet (record type 0x16, handshake type 0x01)
         * to extract the SNI server_name hostname without decrypting or MITM-ing TLS payloads.
         *
         * Kept as a named entry point for callers that only want the hostname; it delegates to the
         * engine's single ClientHello walk so the proxy and the DPI segmenter share one parser.
         */
        fun extractTlsSniHostname(packet: ByteArray, length: Int): String? =
            DpiBypassEngine.parseTlsClientHello(packet, length)?.sniHost
    }
}
