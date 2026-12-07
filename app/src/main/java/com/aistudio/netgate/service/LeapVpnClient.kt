package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.RemoteVpnServer
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertPathValidator
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateFactory
import java.security.cert.CertificateNotYetValidException
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.util.ArrayDeque
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSession
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

data class LeapProviderPreset(
    val idPrefix: String,
    val displayName: String,
    val trustedHostSuffix: String,
    val providerJsonUrl: String,
    val fallbackApiBaseUrl: String,
    val fallbackCaUrl: String,
    val fallbackCaFingerprint: String,
    val providerType: VpnGuardProviderType
)

data class LeapBootstrapInfo(
    val apiBaseUrl: String,
    val caCertUrl: String,
    val caCertFingerprint: String = ""
)

/**
 * Fetches live anonymous OpenVPN client certificates and gateway definitions from LEAP/Bitmask v3
 * providers (such as RiseupVPN), verifying the provider's private CA against `provider.json`'s
 * `ca_cert_fingerprint` and building complete `.ovpn` profiles and live server list entries.
 */
object LeapVpnClient {

    val RISEUP_PRESET = LeapProviderPreset(
        idPrefix = "riseup",
        displayName = "RiseupVPN",
        trustedHostSuffix = "riseup.net",
        providerJsonUrl = "https://riseup.net/provider.json",
        fallbackApiBaseUrl = "https://api.black.riseup.net/3",
        fallbackCaUrl = "https://black.riseup.net/ca.crt",
        fallbackCaFingerprint = "SHA256: a5244308a1374709a9afce95e3ae47c1b44bc2398c0a70ccbf8b3a8a97f29494",
        providerType = VpnGuardProviderType.RISEUP_VPN
    )

    private val RESERVED_DIRECTIVES = setOf("client", "dev", "proto", "remote")

    private val CERT_BLOCK_REGEX = Regex(
        "-----BEGIN [A-Z0-9 ]*CERTIFICATE-----[\\s\\S]*?-----END [A-Z0-9 ]*CERTIFICATE-----"
    )
    private val KEY_BLOCK_REGEX = Regex(
        "-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----[\\s\\S]*?-----END [A-Z0-9 ]*PRIVATE KEY-----"
    )

    private val dohFallbackDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val system = runCatching { Dns.SYSTEM.lookup(hostname) }
                .getOrNull()
                .orEmpty()
                .filterNot { it.isLoopbackAddress || it.isAnyLocalAddress || it.isSiteLocalAddress }
            if (system.isNotEmpty()) return system
            val dohIps = AdBlockFilterEngine.resolveViaDoh(
                domain = hostname,
                dohUrl = "https://1.1.1.1/dns-query"
            )
            if (dohIps.isNotEmpty()) {
                val parsed = dohIps.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
                if (parsed.isNotEmpty()) return parsed
            }
            return runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull().orEmpty()
        }
    }

    private val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dohFallbackDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchLiveServers(
        preset: LeapProviderPreset = RISEUP_PRESET,
        maxServers: Int = 24
    ): Result<List<RemoteVpnServer>> = withContext(Dispatchers.IO) {
        runCatching {
            val bootstrap = fetchBootstrapInfo(preset)
            val caPem = fetchCaCertificatePem(
                caCertUrl = bootstrap.caCertUrl,
                expectedFingerprint = bootstrap.caCertFingerprint,
                preset = preset
            )

            val caAwareClient = buildClientTrustingCa(caPem, preset.trustedHostSuffix)
            val apiBase = bootstrap.apiBaseUrl.trimEnd('/')
            val eipUrl = "$apiBase/config/eip-service.json"
            val certUrl = "$apiBase/cert"
            val eipJson = runCatching { executeGet(baseClient, eipUrl) }
                .getOrElse { executeGetWithAiaRetry(caPem, preset.trustedHostSuffix, caAwareClient, eipUrl) }
            val certPem = runCatching { fetchClientCertPem(baseClient, certUrl) }
                .getOrElse { fetchClientCertPem(caAwareClient, certUrl) }

            val servers = parseEipServiceToServers(
                eipServiceJson = eipJson,
                caCertPem = caPem,
                clientCertAndKeyPem = certPem,
                preset = preset,
                maxServers = maxServers
            )
            check(servers.isNotEmpty()) {
                "${preset.displayName} returned no OpenVPN gateways"
            }
            servers
        }
    }

    suspend fun fetchProfiles(
        preset: LeapProviderPreset = RISEUP_PRESET,
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet(),
        maxProfiles: Int = 8
    ): Result<List<VpnGuardProfile>> = fetchLiveServers(preset, maxServers = maxProfiles).mapCatching { servers ->
        val profiles = servers.mapNotNull { server ->
            toProfile(server, routingMode, targetPackages).getOrNull()
        }
        check(profiles.isNotEmpty()) {
            "${preset.displayName} returned no valid OpenVPN profiles"
        }
        profiles
    }

    fun toProfile(
        server: RemoteVpnServer,
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet()
    ): Result<VpnGuardProfile> = OpenVpnConfigHelper.parseToProfile(
        rawConfig = server.ovpnConfig,
        nameHint = server.title,
        providerHint = server.providerType,
        idOverride = server.id,
        routingModeOverride = routingMode,
        targetPackagesOverride = targetPackages
    )

    private fun systemResilientClient(trustedHostSuffix: String): OkHttpClient =
        buildClientTrustingCa(caPem = "", trustedHostSuffix = trustedHostSuffix)

    private fun fetchBootstrapInfo(preset: LeapProviderPreset): LeapBootstrapInfo {
        val rawProviderJson = runCatching { executeGet(baseClient, preset.providerJsonUrl) }
            .getOrNull()
            ?: runCatching {
                executeGetWithAiaRetry(
                    caPem = "",
                    trustedHostSuffix = preset.trustedHostSuffix,
                    initialClient = systemResilientClient(preset.trustedHostSuffix),
                    url = preset.providerJsonUrl
                )
            }.getOrNull()
        if (!rawProviderJson.isNullOrBlank()) {
            parseProviderBootstrapJson(rawProviderJson, preset)?.let { return it }
        }
        return LeapBootstrapInfo(
            apiBaseUrl = preset.fallbackApiBaseUrl,
            caCertUrl = preset.fallbackCaUrl,
            caCertFingerprint = preset.fallbackCaFingerprint
        )
    }

    fun parseProviderBootstrapJson(
        providerJson: String,
        preset: LeapProviderPreset = RISEUP_PRESET
    ): LeapBootstrapInfo? = runCatching {
        val obj = JSONObject(providerJson)
        val apiUriFromArray = obj.optJSONArray("api_uris")?.let { arr ->
            (0 until arr.length()).firstNotNullOfOrNull { idx ->
                arr.optString(idx, "").trim().takeIf { it.isNotEmpty() }
            }
        }.orEmpty()
        val rawApiUri = obj.optString("api_uri", "").trim()
            .ifEmpty { apiUriFromArray }
            .trimEnd('/')
            .replace(":443", "")
        val apiVersion = obj.optString("api_version", "3").trim().ifEmpty { "3" }
        val apiBaseUrl = when {
            rawApiUri.isEmpty() -> preset.fallbackApiBaseUrl
            rawApiUri.endsWith("/$apiVersion") -> rawApiUri
            Regex(".*/v?\\d+$").matches(rawApiUri) -> rawApiUri
            else -> "$rawApiUri/$apiVersion"
        }
        val caCertUri = obj.optString("ca_cert_uri", "").trim()
            .ifEmpty { preset.fallbackCaUrl }
        val caFingerprint = obj.optString("ca_cert_fingerprint", "").trim()
            .ifEmpty { preset.fallbackCaFingerprint }
        LeapBootstrapInfo(
            apiBaseUrl = apiBaseUrl,
            caCertUrl = caCertUri,
            caCertFingerprint = caFingerprint
        )
    }.getOrNull()

    fun splitClientCertAndKey(combinedPem: String): Pair<String, String> {
        val certs = CERT_BLOCK_REGEX.findAll(combinedPem)
            .map { it.value.trim() }
            .toList()
            .joinToString("\n")
        val key = KEY_BLOCK_REGEX.find(combinedPem)?.value?.trim().orEmpty()
        return certs to key
    }

    fun parseEipServiceAndBuildProfiles(
        eipServiceJson: String,
        caCertPem: String,
        clientCertAndKeyPem: String,
        preset: LeapProviderPreset = RISEUP_PRESET,
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet(),
        maxProfiles: Int = 8
    ): List<VpnGuardProfile> {
        return parseEipServiceToServers(
            eipServiceJson = eipServiceJson,
            caCertPem = caCertPem,
            clientCertAndKeyPem = clientCertAndKeyPem,
            preset = preset,
            maxServers = maxProfiles
        ).mapNotNull { server ->
            toProfile(server, routingMode, targetPackages).getOrNull()
        }
    }

    fun parseEipServiceToServers(
        eipServiceJson: String,
        caCertPem: String,
        clientCertAndKeyPem: String,
        preset: LeapProviderPreset = RISEUP_PRESET,
        maxServers: Int = 24
    ): List<RemoteVpnServer> {
        val (clientCertPem, clientKeyPem) = splitClientCertAndKey(clientCertAndKeyPem)
        val cleanCa = CERT_BLOCK_REGEX.findAll(caCertPem)
            .map { it.value.trim() }
            .toList()
            .joinToString("\n")
            .ifBlank { caCertPem.trim() }

        require(cleanCa.contains("BEGIN CERTIFICATE")) {
            "${preset.displayName} CA PEM missing"
        }
        require(clientCertPem.isNotBlank() && clientKeyPem.isNotBlank()) {
            "${preset.displayName} client certificate or private key missing"
        }

        val root = JSONObject(eipServiceJson)
        val locationsObj = root.optJSONObject("locations")
        val openVpnConfigObj = root.optJSONObject("openvpn_configuration")
        val globalDirectives = extractOpenVpnDirectives(openVpnConfigObj)

        val gatewaysArray = root.optJSONArray("gateways") ?: return emptyList()
        val parsedServers = mutableListOf<RemoteVpnServer>()
        val seenIds = HashSet<String>()

        for (i in 0 until gatewaysArray.length()) {
            val gw = gatewaysArray.optJSONObject(i) ?: continue
            val ip = gw.optString("ip_address", "").trim()
            val host = gw.optString("host", "").trim()
            val remoteAddress = ip.ifBlank { host }
            if (remoteAddress.isBlank()) continue

            val endpoint = selectOpenVpnTransport(gw) ?: continue
            val locationKey = gw.optString("location", "").trim()
            val (locationLabel, countryShort) = formatLocationInfo(
                locationKey = locationKey,
                locationsObj = locationsObj,
                fallbackHost = host.ifBlank { remoteAddress }
            )

            val safeLoc = (locationKey.ifBlank { remoteAddress }).lowercase()
                .replace(Regex("[^a-z0-9._-]"), "_")
            val safeIp = remoteAddress.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val deterministicId = "${preset.idPrefix}_${safeLoc}_$safeIp"
            if (!seenIds.add(deterministicId)) continue

            val ovpnText = buildString {
                appendLine("client")
                appendLine("dev tun")
                appendLine("proto ${endpoint.second}")
                appendLine("remote $remoteAddress ${endpoint.first} ${endpoint.second}")
                appendLine("resolv-retry infinite")
                appendLine("nobind")
                appendLine("persist-key")
                appendLine("persist-tun")
                appendLine("remote-cert-tls server")
                for (directive in globalDirectives) {
                    appendLine(directive)
                }
                appendLine("<ca>")
                appendLine(cleanCa)
                appendLine("</ca>")
                appendLine("<cert>")
                appendLine(clientCertPem)
                appendLine("</cert>")
                appendLine("<key>")
                appendLine(clientKeyPem)
                appendLine("</key>")
            }.trim()

            // Verify OpenVpnConfigHelper can parse this config cleanly
            OpenVpnConfigHelper.parseToProfile(
                rawConfig = ovpnText,
                nameHint = "${preset.displayName} • $locationLabel",
                providerHint = preset.providerType,
                idOverride = deterministicId
            ).onSuccess {
                val protoUpper = endpoint.second.uppercase(Locale.US)
                parsedServers.add(
                    RemoteVpnServer(
                        id = deterministicId,
                        title = "${preset.displayName} • $locationLabel",
                        hostOrIp = host.ifBlank { remoteAddress },
                        endpointSummary = "$remoteAddress:${endpoint.first} ($protoUpper)",
                        subtitle = "LEAP Anonymous Cert • $protoUpper:${endpoint.first} • ${host.ifBlank { remoteAddress }}",
                        countryShort = countryShort,
                        badgeLabel = "$protoUpper ${endpoint.first}",
                        ovpnConfig = ovpnText,
                        providerType = preset.providerType
                    )
                )
            }

            if (parsedServers.size >= maxServers) break
        }
        return parsedServers
    }

    private fun extractOpenVpnDirectives(obj: JSONObject?): List<String> {
        if (obj == null) return listOf("cipher AES-256-GCM", "auth SHA512")
        val directives = mutableListOf<String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val rawKey = keys.next().trim()
            val lowerKey = rawKey.lowercase()
            if (lowerKey.isEmpty() || lowerKey in RESERVED_DIRECTIVES || lowerKey == "remote-cert-tls") {
                continue
            }
            val value = obj.opt(rawKey) ?: continue
            when (value) {
                is Boolean -> if (value) directives.add(rawKey)
                is Number -> directives.add("$rawKey $value")
                else -> {
                    val str = value.toString().trim()
                    if (str.equals("true", ignoreCase = true)) {
                        directives.add(rawKey)
                    } else if (!str.equals("false", ignoreCase = true) && str.isNotEmpty()) {
                        directives.add("$rawKey $str")
                    }
                }
            }
        }
        if (directives.none { it.startsWith("cipher ", ignoreCase = true) || it.startsWith("data-ciphers", ignoreCase = true) }) {
            directives.add("cipher AES-256-GCM")
        }
        return directives
    }

    private fun selectOpenVpnTransport(gateway: JSONObject): Pair<String, String>? {
        val caps = gateway.optJSONObject("capabilities") ?: return null
        val transports = caps.optJSONArray("transport")
        if (transports != null) {
            val candidates = mutableListOf<Pair<String, String>>()
            for (j in 0 until transports.length()) {
                val t = transports.optJSONObject(j) ?: continue
                if (!t.optString("type", "").equals("openvpn", ignoreCase = true)) continue
                val portsJson = t.optJSONArray("ports")
                val protosJson = t.optJSONArray("protocols")
                val ports = buildList {
                    if (portsJson != null) {
                        for (p in 0 until portsJson.length()) {
                            portsJson.optString(p, "").trim().takeIf { it.isNotEmpty() }?.let(::add)
                        }
                    }
                }.ifEmpty { listOf("1194") }
                val protos = buildList {
                    if (protosJson != null) {
                        for (p in 0 until protosJson.length()) {
                            protosJson.optString(p, "").trim().lowercase().takeIf { it.isNotEmpty() }?.let(::add)
                        }
                    }
                }.ifEmpty { listOf("udp") }

                for (proto in protos) {
                    for (port in ports) {
                        candidates.add(port to proto)
                    }
                }
            }
            return candidates.firstOrNull { it.second == "udp" && it.first == "1194" }
                ?: candidates.firstOrNull { it.second == "udp" }
                ?: candidates.firstOrNull { it.second == "tcp" && it.first == "443" }
                ?: candidates.firstOrNull()
        }

        val portsJson = caps.optJSONArray("ports")
        val protosJson = caps.optJSONArray("protocols")
        val port = portsJson?.optString(0, "")?.trim()?.ifEmpty { "1194" } ?: "1194"
        val proto = protosJson?.optString(0, "")?.trim()?.lowercase()?.ifEmpty { "udp" } ?: "udp"
        return port to proto
    }

    private fun formatLocationInfo(
        locationKey: String,
        locationsObj: JSONObject?,
        fallbackHost: String
    ): Pair<String, String> {
        val locObj = if (locationKey.isNotBlank()) locationsObj?.optJSONObject(locationKey) else null
        val name = locObj?.optString("name", "")?.trim().orEmpty()
        val country = locObj?.optString("country_code", "")?.trim()?.uppercase(Locale.US).orEmpty()
        val label = when {
            name.isNotBlank() && country.isNotBlank() && !name.contains(country, ignoreCase = true) -> "$name ($country)"
            name.isNotBlank() -> name
            locationKey.isNotBlank() -> locationKey.replace('_', ' ').replaceFirstChar { it.uppercase() }
            else -> fallbackHost
        }
        return label to country
    }

    /**
     * Downloads the LEAP CA certificate. Public web hosts work via system CAs; LEAP CA hosts such
     * as `black.riseup.net` often serve TLS using that same private CA, so when system trust fails
     * we retrieve the PEM and cryptographically verify its X.509 fingerprint against
     * `ca_cert_fingerprint` from `provider.json` (plus verify the peer TLS chain against it).
     */
    private fun fetchCaCertificatePem(
        caCertUrl: String,
        expectedFingerprint: String,
        preset: LeapProviderPreset
    ): String {
        val urlsToTry = listOf(caCertUrl, preset.fallbackCaUrl).distinct().filter { it.isNotBlank() }
        var lastError: Throwable? = null

        for (url in urlsToTry) {
            val baseAttempt = runCatching { executeGet(baseClient, url) }
            if (baseAttempt.isSuccess) {
                val pem = baseAttempt.getOrThrow()
                if (pem.contains("BEGIN CERTIFICATE")) {
                    return pem
                }
            } else {
                lastError = baseAttempt.exceptionOrNull()
            }

            val resilientAttempt = runCatching {
                executeGetWithAiaRetry(
                    caPem = "",
                    trustedHostSuffix = preset.trustedHostSuffix,
                    initialClient = systemResilientClient(preset.trustedHostSuffix),
                    url = url
                )
            }
            if (resilientAttempt.isSuccess) {
                val pem = resilientAttempt.getOrThrow()
                if (pem.contains("BEGIN CERTIFICATE")) {
                    return pem
                }
            } else {
                lastError = resilientAttempt.exceptionOrNull()
            }

            // black.riseup.net/ca.crt itself may use the Riseup CA not present in Android system trust.
            val pinned = parseFingerprintSpec(expectedFingerprint.ifBlank { preset.fallbackCaFingerprint })
            if (pinned != null) {
                val pinnedAttempt = runCatching {
                    fetchCaWithFingerprintVerification(url, pinned.first, pinned.second, preset.trustedHostSuffix)
                }
                if (pinnedAttempt.isSuccess) {
                    return pinnedAttempt.getOrThrow()
                }
                lastError = pinnedAttempt.exceptionOrNull()
            }
        }

        throw IllegalStateException(
            lastError?.message ?: "${preset.displayName} CA certificate unavailable"
        )
    }

    fun parseFingerprintSpec(spec: String): Pair<String, String>? {
        val clean = spec.trim()
        if (clean.isEmpty()) return null
        val (rawAlgo, rawHex) = if (clean.contains(':')) {
            clean.substringBefore(':').trim() to clean.substringAfter(':').trim()
        } else {
            "SHA-256" to clean
        }
        val hex = rawHex.replace(":", "").replace(" ", "").lowercase(Locale.US)
        if (hex.isEmpty() || !hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
        val algo = when (rawAlgo.uppercase(Locale.US).replace("-", "")) {
            "SHA256" -> "SHA-256"
            "SHA512" -> "SHA-512"
            "SHA1" -> "SHA-1"
            else -> if (hex.length == 64) "SHA-256" else "SHA-1"
        }
        return algo to hex
    }

    private fun fetchCaWithFingerprintVerification(
        url: String,
        digestAlgo: String,
        expectedHex: String,
        trustedHostSuffix: String
    ): String {
        var capturedPeerChain: Array<out X509Certificate>? = null
        val systemTm = defaultSystemTrustManager()

        val capturingTm = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                systemTm.checkClientTrusted(chain, authType)
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                if (chain.isNullOrEmpty()) {
                    throw CertificateException("Empty server certificate chain")
                }
                capturedPeerChain = chain
                // Try system trust first; if untrusted, defer full cryptographic verification
                // until the downloaded CA certificate matches expectedHex below.
                runCatching { systemTm.checkServerTrusted(chain, authType) }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> = systemTm.acceptedIssuers
        }

        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(capturingTm), null)
        }
        val bootstrapClient = baseClient.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, capturingTm)
            .hostnameVerifier(leapHostnameVerifier(trustedHostSuffix))
            .build()

        val pem = executeGet(bootstrapClient, url)
        val parsedCas = parseX509Certificates(pem)
        check(parsedCas.isNotEmpty()) { "Downloaded CA file contained no X.509 certificates" }

        val downloadedMatchesFingerprint = parsedCas.any { cert ->
            certificateFingerprintHex(cert, digestAlgo) == expectedHex
        }
        val chainMatchesFingerprint = capturedPeerChain?.any { cert ->
            certificateFingerprintHex(cert, digestAlgo) == expectedHex
        } == true

        if (!downloadedMatchesFingerprint && !chainMatchesFingerprint) {
            val actualList = (parsedCas.asSequence() + (capturedPeerChain?.asSequence() ?: emptySequence()))
                .map { cert -> "${cert.subjectX500Principal?.name}=${certificateFingerprintHex(cert, digestAlgo)}" }
                .distinct()
                .take(4)
                .joinToString("; ")
            error("CA certificate fingerprint mismatch ($digestAlgo): expected=$expectedHex, got=[$actualList]")
        }
        val chain = capturedPeerChain
        if (!chain.isNullOrEmpty()) {
            val systemValid = verifyViaSystemTrust(
                chain = chain,
                authType = "RSA",
                systemTm = systemTm,
                trustedHostSuffix = trustedHostSuffix,
                discoveredIntermediates = cachedAiaIntermediates,
                socket = null,
                engine = null
            ).isSuccess
            val caValid = verifyChainDirectlyAgainstCas(chain, parsedCas)
            check(systemValid || caValid) {
                "Server certificate for $url is not signed by the verified CA"
            }
        }
        return pem
    }

    private val cachedAiaIntermediates: MutableSet<X509Certificate> =
        Collections.synchronizedSet(LinkedHashSet())

    private fun executeGetWithAiaRetry(
        caPem: String,
        trustedHostSuffix: String,
        initialClient: OkHttpClient,
        url: String
    ): String {
        val beforeCount = synchronized(cachedAiaIntermediates) { cachedAiaIntermediates.size }
        return try {
            executeGet(initialClient, url)
        } catch (err: Throwable) {
            val afterCount = synchronized(cachedAiaIntermediates) { cachedAiaIntermediates.size }
            if (afterCount > beforeCount) {
                executeGet(buildClientTrustingCa(caPem, trustedHostSuffix), url)
            } else {
                throw err
            }
        }
    }

    private fun executeGet(httpClient: OkHttpClient, url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NetGate/1.0 Android")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            check(response.isSuccessful && body.isNotBlank()) {
                "HTTP ${response.code} from $url"
            }
            return body
        }
    }

    private fun fetchClientCertPem(httpClient: OkHttpClient, url: String): String {
        val getReq = Request.Builder()
            .url(url)
            .header("User-Agent", "NetGate/1.0 Android")
            .get()
            .build()
        httpClient.newCall(getReq).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.isSuccessful && body.contains("BEGIN CERTIFICATE")) {
                return body
            }
            if (response.code != 405 && response.code != 404) {
                error("Client cert fetch failed (HTTP ${response.code})")
            }
        }
        val postReq = Request.Builder()
            .url(url)
            .header("User-Agent", "NetGate/1.0 Android")
            .post("".toRequestBody(null))
            .build()
        httpClient.newCall(postReq).execute().use { response ->
            val body = response.body?.string().orEmpty()
            check(response.isSuccessful && body.contains("BEGIN CERTIFICATE")) {
                "Client cert fetch failed (HTTP ${response.code})"
            }
            return body
        }
    }

    private fun buildClientTrustingCa(caPem: String, trustedHostSuffix: String): OkHttpClient {
        val caCerts = if (caPem.isBlank()) emptyList() else parseX509Certificates(caPem)

        val systemTm = defaultSystemTrustManager()
        val customTm = if (caCerts.isNotEmpty()) {
            runCatching {
                val ks = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
                caCerts.forEachIndexed { idx, cert ->
                    ks.setCertificateEntry("leap_ca_$idx", cert)
                }
                val customTmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
                    init(ks)
                }
                customTmf.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()
            }.getOrNull()
        } else {
            null
        }
        val discoveredIntermediates = cachedAiaIntermediates

        val combinedTm = object : X509ExtendedTrustManager() {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                systemTm.checkClientTrusted(chain, authType)
            }

            override fun checkClientTrusted(
                chain: Array<out X509Certificate>?,
                authType: String?,
                socket: Socket?
            ) {
                if (systemTm is X509ExtendedTrustManager) {
                    systemTm.checkClientTrusted(chain, authType, socket)
                } else {
                    systemTm.checkClientTrusted(chain, authType)
                }
            }

            override fun checkClientTrusted(
                chain: Array<out X509Certificate>?,
                authType: String?,
                engine: SSLEngine?
            ) {
                if (systemTm is X509ExtendedTrustManager) {
                    systemTm.checkClientTrusted(chain, authType, engine)
                } else {
                    systemTm.checkClientTrusted(chain, authType)
                }
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                verifyCombinedServerChain(chain, authType, socket = null, engine = null)
            }

            override fun checkServerTrusted(
                chain: Array<out X509Certificate>?,
                authType: String?,
                socket: Socket?
            ) {
                verifyCombinedServerChain(chain, authType, socket = socket, engine = null)
            }

            override fun checkServerTrusted(
                chain: Array<out X509Certificate>?,
                authType: String?,
                engine: SSLEngine?
            ) {
                verifyCombinedServerChain(chain, authType, socket = null, engine = engine)
            }

            private fun verifyCombinedServerChain(
                chain: Array<out X509Certificate>?,
                authType: String?,
                socket: Socket?,
                engine: SSLEngine?
            ) {
                if (chain.isNullOrEmpty()) {
                    throw CertificateException("Empty server certificate chain")
                }
                val sysResult = verifyViaSystemTrust(
                    chain = chain,
                    authType = authType,
                    systemTm = systemTm,
                    trustedHostSuffix = trustedHostSuffix,
                    discoveredIntermediates = discoveredIntermediates,
                    socket = socket,
                    engine = engine
                )
                if (sysResult.isSuccess) {
                    return
                }
                if (customTm != null) {
                    val customSuccess = runCatching {
                        when {
                            socket != null && customTm is X509ExtendedTrustManager ->
                                customTm.checkServerTrusted(chain, authType, socket)
                            engine != null && customTm is X509ExtendedTrustManager ->
                                customTm.checkServerTrusted(chain, authType, engine)
                            else ->
                                customTm.checkServerTrusted(chain, authType)
                        }
                    }.isSuccess
                    if (customSuccess) return
                }
                // Direct cryptographic fallback when PKIX flags/keyUsage/ordering or device clock differ on LEAP CAs.
                if (caCerts.isNotEmpty() && verifyChainDirectlyAgainstCas(chain, caCerts)) {
                    return
                }
                val sysErr = sysResult.exceptionOrNull()
                val leaf = chain[0]
                throw CertificateException(
                    "Server certificate is not trusted by system or provider CA " +
                        "(leaf=${leaf.subjectX500Principal?.name}, issuer=${leaf.issuerX500Principal?.name}, " +
                        "chainLen=${chain.size}, systemErr=${sysErr?.javaClass?.simpleName}: ${sysErr?.message})"
                )
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> {
                val extra = synchronized(discoveredIntermediates) { discoveredIntermediates.toList() }
                return (systemTm.acceptedIssuers.toList() + caCerts + extra).toTypedArray()
            }
        }

        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(combinedTm), null)
        }
        return baseClient.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, combinedTm)
            .hostnameVerifier(leapHostnameVerifier(trustedHostSuffix))
            .build()
    }

    private fun leapHostnameVerifier(trustedHostSuffix: String): HostnameVerifier {
        val defaultVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
        val cleanSuffix = trustedHostSuffix.trim().lowercase(Locale.US)
        return HostnameVerifier { hostname, session ->
            if (defaultVerifier.verify(hostname, session)) {
                return@HostnameVerifier true
            }
            val hostLower = hostname.trim().lowercase(Locale.US)
            if (cleanSuffix.isEmpty() || (!hostLower.equals(cleanSuffix) && !hostLower.endsWith(".$cleanSuffix"))) {
                return@HostnameVerifier false
            }
            peerCertBelongsToProvider(session, cleanSuffix)
        }
    }

    private fun peerCertBelongsToProvider(session: SSLSession, trustedSuffix: String): Boolean {
        return runCatching {
            val leaf = session.peerCertificates.firstOrNull() as? X509Certificate ?: return false
            certMatchesTrustedHostSuffix(leaf, trustedSuffix)
        }.getOrDefault(false)
    }

    private fun certMatchesTrustedHostSuffix(cert: X509Certificate, trustedSuffix: String): Boolean {
        val cleanSuffix = trustedSuffix.trim().lowercase(Locale.US)
        if (cleanSuffix.isEmpty()) return false
        val subjectName = cert.subjectX500Principal?.name?.lowercase(Locale.US).orEmpty()
        val sans = cert.subjectAlternativeNames.orEmpty().mapNotNull { entry ->
            entry.getOrNull(1)?.toString()?.lowercase(Locale.US)
        }
        return subjectName.contains(cleanSuffix) ||
            sans.any { it == cleanSuffix || it.endsWith(".$cleanSuffix") }
    }

    private fun verifyViaSystemTrust(
        chain: Array<out X509Certificate>,
        authType: String?,
        systemTm: X509TrustManager,
        trustedHostSuffix: String,
        discoveredIntermediates: MutableSet<X509Certificate>,
        socket: Socket?,
        engine: SSLEngine?
    ): Result<Unit> {
        val directAttempt = runCatching {
            when {
                socket != null && systemTm is X509ExtendedTrustManager ->
                    systemTm.checkServerTrusted(chain, authType, socket)
                engine != null && systemTm is X509ExtendedTrustManager ->
                    systemTm.checkServerTrusted(chain, authType, engine)
                else ->
                    systemTm.checkServerTrusted(chain, authType)
            }
        }
        if (directAttempt.isSuccess) return Result.success(Unit)

        val directErr = directAttempt.exceptionOrNull()
        val hostAllowed = trustedHostSuffix.isBlank() || certMatchesTrustedHostSuffix(chain[0], trustedHostSuffix)

        // 1. If system trust failed only due to device/emulator clock skew, validate cryptographic
        // PKIX path against system root CAs within the leaf certificate's own validity window.
        if (hostAllowed && hasValidityDateError(directErr)) {
            if (verifySystemPkixWithinLeafWindow(chain, systemTm.acceptedIssuers)) {
                return Result.success(Unit)
            }
        }

        // 2. If the server omitted an intermediate CA (common on some servers relying on browser AIA),
        // fetch AIA caIssuers intermediates and re-verify the complete chain via systemTm / PKIX.
        if (hostAllowed) {
            val aiaCerts = fetchAiaIntermediates(chain)
            if (aiaCerts.isNotEmpty()) {
                val augmentedChain = (chain.toList() + aiaCerts).distinctBy {
                    it.encoded.contentHashCode() to it.subjectX500Principal?.name
                }.toTypedArray()

                val aiaDirect = runCatching { systemTm.checkServerTrusted(augmentedChain, authType) }
                if (aiaDirect.isSuccess) {
                    discoveredIntermediates.addAll(aiaCerts)
                    return Result.success(Unit)
                }
                if (hasValidityDateError(aiaDirect.exceptionOrNull()) &&
                    verifySystemPkixWithinLeafWindow(augmentedChain, systemTm.acceptedIssuers)
                ) {
                    discoveredIntermediates.addAll(aiaCerts)
                    return Result.success(Unit)
                }
            }
        }

        return Result.failure(directErr ?: CertificateException("System trust verification failed"))
    }

    private fun hasValidityDateError(error: Throwable?): Boolean {
        var cur: Throwable? = error
        var depth = 0
        while (cur != null && depth < 12) {
            if (cur is CertificateExpiredException || cur is CertificateNotYetValidException) {
                return true
            }
            val msg = cur.message.orEmpty().lowercase(Locale.US)
            if (msg.contains("not yet valid") || msg.contains("certificate expired") || msg.contains("validity")) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    internal fun verifySystemPkixWithinLeafWindow(
        chain: Array<out X509Certificate>,
        systemRoots: Array<X509Certificate>
    ): Boolean {
        if (chain.isEmpty() || systemRoots.isEmpty()) return false
        val leaf = chain[0]
        val startMs = leaf.notBefore.time
        val endMs = leaf.notAfter.time
        if (endMs <= startMs) return false
        val midpoint = Date(startMs + (endMs - startMs) / 2L)
        return runCatching {
            val ordered = orderChainFromLeaf(chain, systemRoots)
            val trimmed = ordered.dropLastWhile { cert ->
                ordered.size > 1 && systemRoots.any { root -> root.encoded.contentEquals(cert.encoded) }
            }.ifEmpty { ordered }

            if (trimmed.size == 1 && systemRoots.any { it.encoded.contentEquals(trimmed[0].encoded) }) {
                return@runCatching true
            }

            val anchors = systemRoots.map { TrustAnchor(it, null) }.toSet()
            val params = PKIXParameters(anchors).apply {
                isRevocationEnabled = false
                date = midpoint
            }
            val cf = CertificateFactory.getInstance("X.509")
            val certPath = cf.generateCertPath(trimmed)
            val validator = CertPathValidator.getInstance("PKIX")
            validator.validate(certPath, params)
            true
        }.getOrElse {
            // Fallback: if PKIX path ordering/constraints failed even though signatures cleanly reach a system root
            // at the leaf validity midpoint, verify every signature hop cryptographically against systemRoots.
            verifyChainDirectlyAgainstCas(chain, systemRoots.toList())
        }
    }

    private fun orderChainFromLeaf(
        chain: Array<out X509Certificate>,
        roots: Array<X509Certificate>
    ): List<X509Certificate> {
        if (chain.size <= 1) return chain.toList()
        val ordered = mutableListOf(chain[0])
        val used = HashSet<Int>().apply { add(0) }
        var current = chain[0]
        repeat(chain.size) {
            if (roots.any { root -> root.encoded.contentEquals(current.encoded) }) {
                return ordered
            }
            val nextIdx = chain.indices.firstOrNull { idx ->
                idx !in used &&
                    !chain[idx].encoded.contentEquals(current.encoded) &&
                    canVerifySignature(current, chain[idx])
            } ?: return ordered
            used.add(nextIdx)
            current = chain[nextIdx]
            ordered.add(current)
        }
        return ordered
    }

    private fun fetchAiaIntermediates(chain: Array<out X509Certificate>): List<X509Certificate> {
        val fetched = mutableListOf<X509Certificate>()
        val seenUrls = HashSet<String>()
        var frontier: List<X509Certificate> = chain.toList()

        // Follow at most 2 AIA hops to keep TLS handshakes fast.
        repeat(2) {
            val urls = frontier.flatMap { extractAiaCaIssuerUrls(it) }
                .distinct()
                .filter { seenUrls.add(it) }
                .take(3)
            if (urls.isEmpty()) return fetched

            val newlyFetched = mutableListOf<X509Certificate>()
            for (aiaUrl in urls) {
                val bytes = downloadSmallCertificateBytes(aiaUrl) ?: continue
                val certs = parseCertificatesFlexible(bytes)
                newlyFetched.addAll(certs)
            }
            if (newlyFetched.isEmpty()) return fetched
            fetched.addAll(newlyFetched)
            frontier = newlyFetched
        }
        return fetched
    }

    private fun downloadSmallCertificateBytes(rawUrl: String): ByteArray? = runCatching {
        val url = URL(rawUrl)
        if (!url.protocol.equals("http", ignoreCase = true) && !url.protocol.equals("https", ignoreCase = true)) {
            return null
        }
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "NetGate/1.0 Android")
        }
        try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { input ->
                val buffer = ByteArray(65536)
                var total = 0
                while (total < buffer.size) {
                    val read = input.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                buffer.copyOf(total)
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun parseCertificatesFlexible(bytes: ByteArray): List<X509Certificate> {
        if (bytes.isEmpty()) return emptyList()
        val cf = CertificateFactory.getInstance("X.509")
        val text = String(bytes, StandardCharsets.UTF_8)
        if (text.contains("BEGIN CERTIFICATE")) {
            return parseX509Certificates(text)
        }
        return runCatching {
            cf.generateCertificates(ByteArrayInputStream(bytes))
                .filterIsInstance<X509Certificate>()
                .toList()
        }.getOrDefault(emptyList())
    }

    internal fun extractAiaCaIssuerUrls(cert: X509Certificate): List<String> {
        val extBytes = cert.getExtensionValue("1.3.6.1.5.5.7.1.1") ?: return emptyList()
        return runCatching {
            // Unwrap outer OCTET STRING
            val outer = readDerTlv(extBytes, 0) ?: return emptyList()
            val innerSeqBytes = if (outer.tag == 0x04) outer.value else extBytes
            val seq = readDerTlv(innerSeqBytes, 0) ?: return emptyList()
            if (seq.tag != 0x30) return emptyList()

            val urls = mutableListOf<String>()
            var pos = 0
            while (pos < seq.value.size) {
                val accessDesc = readDerTlv(seq.value, pos) ?: break
                pos = accessDesc.nextOffset
                if (accessDesc.tag != 0x30) continue

                val oidTlv = readDerTlv(accessDesc.value, 0) ?: continue
                val locTlv = readDerTlv(accessDesc.value, oidTlv.nextOffset) ?: continue
                if (oidTlv.tag == 0x06 && oidTlv.value.contentEquals(OID_ID_AD_CA_ISSUERS) && locTlv.tag == 0x86) {
                    val uri = String(locTlv.value, StandardCharsets.US_ASCII).trim()
                    if (uri.startsWith("http://", ignoreCase = true) || uri.startsWith("https://", ignoreCase = true)) {
                        urls.add(uri)
                    }
                }
            }
            urls
        }.getOrDefault(emptyList())
    }

    private data class DerTlv(val tag: Int, val value: ByteArray, val nextOffset: Int)

    private fun readDerTlv(data: ByteArray, offset: Int): DerTlv? {
        if (offset + 2 > data.size) return null
        val tag = data[offset].toInt() and 0xFF
        val lenByte = data[offset + 1].toInt() and 0xFF
        var cursor = offset + 2
        val length = if ((lenByte and 0x80) == 0) {
            lenByte
        } else {
            val numBytes = lenByte and 0x7F
            if (numBytes == 0 || numBytes > 4 || cursor + numBytes > data.size) return null
            var len = 0
            for (i in 0 until numBytes) {
                len = (len shl 8) or (data[cursor + i].toInt() and 0xFF)
            }
            cursor += numBytes
            len
        }
        if (length < 0 || cursor + length > data.size) return null
        return DerTlv(
            tag = tag,
            value = data.copyOfRange(cursor, cursor + length),
            nextOffset = cursor + length
        )
    }

    private val OID_ID_AD_CA_ISSUERS = byteArrayOf(0x2B, 0x06, 0x01, 0x05, 0x05, 0x07, 0x30, 0x02)

    private fun defaultSystemTrustManager(): X509TrustManager {
        val defaultTmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
            init(null as KeyStore?)
        }
        return defaultTmf.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    private fun parseX509Certificates(pemText: String): List<X509Certificate> {
        val cf = CertificateFactory.getInstance("X.509")
        val blocks = CERT_BLOCK_REGEX.findAll(pemText).map { it.value }.toList()
        if (blocks.isEmpty()) {
            return runCatching {
                listOf(
                    cf.generateCertificate(
                        ByteArrayInputStream(pemText.toByteArray(StandardCharsets.UTF_8))
                    ) as X509Certificate
                )
            }.getOrDefault(emptyList())
        }
        return blocks.mapNotNull { block ->
            runCatching {
                cf.generateCertificate(
                    ByteArrayInputStream(block.toByteArray(StandardCharsets.UTF_8))
                ) as X509Certificate
            }.getOrNull()
        }
    }

    private fun certificateFingerprintHex(cert: X509Certificate, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(cert.encoded)
        return digest.joinToString("") { byte -> "%02x".format(Locale.US, byte) }
    }

    private fun canVerifySignature(child: X509Certificate, issuer: X509Certificate): Boolean {
        return runCatching { child.verify(issuer.publicKey) }.isSuccess
    }

    internal fun verifyChainDirectlyAgainstCas(
        chain: Array<out X509Certificate>,
        caCerts: List<X509Certificate>
    ): Boolean {
        if (chain.isEmpty() || caCerts.isEmpty()) return false

        val queue = ArrayDeque<X509Certificate>()
        val visited = HashSet<Int>()
        queue.add(chain[0])
        visited.add(0)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val directlyTrusted = caCerts.any { ca ->
                current.encoded.contentEquals(ca.encoded) || canVerifySignature(current, ca)
            }
            if (directlyTrusted) {
                return true
            }
            for (idx in chain.indices) {
                if (idx in visited) continue
                val candidate = chain[idx]
                if (canVerifySignature(current, candidate)) {
                    visited.add(idx)
                    queue.add(candidate)
                }
            }
        }
        return false
    }
}
