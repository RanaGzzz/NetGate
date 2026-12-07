package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.RemoteVpnServer
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RepoOvpnSource(
    val idPrefix: String,
    val displayLabel: String,
    val owner: String,
    val repo: String,
    val branch: String = "HEAD",
    val pathPrefix: String = "",
    val providerType: VpnGuardProviderType,
    val defaultUsername: String? = null,
    val defaultPassword: String? = null
)

data class RemoteOvpnEntry(
    val fileName: String,
    val repoPath: String,
    val rawUrl: String
)

/**
 * Fetches curated public OpenVPN (`.ovpn`) configurations from open-source community repositories
 * (Proton Free `.ovpn` mirrors and public automated OpenVPN feeds) using DoH-resilient DNS and
 * strict `OpenVpnConfigHelper` validation.
 */
object CommunityOvpnFeedClient {

    private val PROTON_SOURCES = listOf(
        RepoOvpnSource(
            idPrefix = "proton_free",
            displayLabel = "Proton Free",
            owner = "alefvanoon",
            repo = "Proton-Free-OVPN",
            providerType = VpnGuardProviderType.PROTON_VPN
        ),
        RepoOvpnSource(
            idPrefix = "proton_free",
            displayLabel = "Proton Free",
            owner = "Atemu",
            repo = "protonvpn-free-configs",
            pathPrefix = "udp",
            providerType = VpnGuardProviderType.PROTON_VPN
        )
    )

    private val COMMUNITY_SOURCES = listOf(
        RepoOvpnSource(
            idPrefix = "community_ovpn",
            displayLabel = "Public OpenVPN",
            owner = "9xN",
            repo = "auto-ovpn",
            pathPrefix = "configs",
            providerType = VpnGuardProviderType.MULLVAD_OR_OTHER,
            defaultUsername = "vpn",
            defaultPassword = "vpn"
        ),
        RepoOvpnSource(
            idPrefix = "community_ovpn",
            displayLabel = "Public OpenVPN",
            owner = "Zoult",
            repo = ".ovpn",
            providerType = VpnGuardProviderType.MULLVAD_OR_OTHER
        )
    )

    private val COUNTRY_CODE_REGEX = Regex("(^|[^a-zA-Z])([A-Za-z]{2})([^a-zA-Z]|$)")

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

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dohFallbackDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchProtonFreeProfiles(
        username: String = "",
        password: String = "",
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet(),
        maxProfiles: Int = 8
    ): Result<List<VpnGuardProfile>> = fetchProfilesFromSources(
        sources = PROTON_SOURCES,
        usernameOverride = username.trim().ifEmpty { null },
        passwordOverride = password.ifEmpty { null },
        routingMode = routingMode,
        targetPackages = targetPackages,
        maxProfiles = maxProfiles,
        emptyErrorMessage = "No Proton Free .ovpn mirrors are reachable right now. Try downloading directly from account.protonvpn.com."
    )

    suspend fun fetchCommunityFreeProfiles(
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet(),
        maxProfiles: Int = 8
    ): Result<List<VpnGuardProfile>> = fetchProfilesFromSources(
        sources = COMMUNITY_SOURCES,
        usernameOverride = null,
        passwordOverride = null,
        routingMode = routingMode,
        targetPackages = targetPackages,
        maxProfiles = maxProfiles,
        emptyErrorMessage = "No public OpenVPN mirror feeds are reachable right now."
    )

    suspend fun fetchCommunityLiveServers(
        maxServers: Int = 24
    ): Result<List<RemoteVpnServer>> = fetchServersFromSources(
        sources = COMMUNITY_SOURCES,
        usernameOverride = null,
        passwordOverride = null,
        maxServers = maxServers,
        emptyErrorMessage = "No public OpenVPN mirror feeds are reachable right now."
    )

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

    private suspend fun fetchProfilesFromSources(
        sources: List<RepoOvpnSource>,
        usernameOverride: String?,
        passwordOverride: String?,
        routingMode: VpnGuardRoutingMode,
        targetPackages: Set<String>,
        maxProfiles: Int,
        emptyErrorMessage: String
    ): Result<List<VpnGuardProfile>> = fetchServersFromSources(
        sources = sources,
        usernameOverride = usernameOverride,
        passwordOverride = passwordOverride,
        maxServers = maxProfiles,
        emptyErrorMessage = emptyErrorMessage
    ).mapCatching { servers ->
        val profiles = servers.mapNotNull { server ->
            toProfile(server, routingMode, targetPackages).getOrNull()
        }
        check(profiles.isNotEmpty()) { emptyErrorMessage }
        profiles
    }

    private suspend fun fetchServersFromSources(
        sources: List<RepoOvpnSource>,
        usernameOverride: String?,
        passwordOverride: String?,
        maxServers: Int,
        emptyErrorMessage: String
    ): Result<List<RemoteVpnServer>> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (source in sources) {
            val attempt = runCatching {
                val entries = discoverOvpnEntries(source)
                check(entries.isNotEmpty()) {
                    "No .ovpn files found in ${source.owner}/${source.repo}"
                }
                val selected = selectDiverseEntries(entries, maxCount = maxServers * 2)
                val servers = downloadAndBuildServers(
                    entries = selected,
                    source = source,
                    usernameOverride = usernameOverride,
                    passwordOverride = passwordOverride,
                    maxServers = maxServers
                )
                check(servers.isNotEmpty()) {
                    "${source.owner}/${source.repo} returned no valid OpenVPN configs"
                }
                servers
            }
            if (attempt.isSuccess) return@withContext attempt
            lastError = attempt.exceptionOrNull()
        }
        Result.failure(lastError ?: IllegalStateException(emptyErrorMessage))
    }

    private fun discoverOvpnEntries(source: RepoOvpnSource): List<RemoteOvpnEntry> {
        val treeUrl = "https://api.github.com/repos/${source.owner}/${source.repo}/git/trees/${source.branch}?recursive=1"
        val treeAttempt = runCatching {
            val json = executeGet(treeUrl, acceptHeader = "application/vnd.github+json")
            parseGitHubTreeEntries(
                jsonText = json,
                owner = source.owner,
                repo = source.repo,
                branch = source.branch,
                pathPrefix = source.pathPrefix
            )
        }.getOrNull()
        if (!treeAttempt.isNullOrEmpty()) return treeAttempt

        val cleanPath = source.pathPrefix.trim('/')
        val contentsUrl = if (cleanPath.isEmpty()) {
            "https://api.github.com/repos/${source.owner}/${source.repo}/contents"
        } else {
            "https://api.github.com/repos/${source.owner}/${source.repo}/contents/$cleanPath"
        }
        val contentsJson = executeGet(contentsUrl, acceptHeader = "application/vnd.github+json")
        return parseGitHubContentsEntries(contentsJson)
    }

    fun parseGitHubTreeEntries(
        jsonText: String,
        owner: String,
        repo: String,
        branch: String = "HEAD",
        pathPrefix: String = ""
    ): List<RemoteOvpnEntry> {
        val root = JSONObject(jsonText)
        val tree = root.optJSONArray("tree") ?: return emptyList()
        val prefix = pathPrefix.trim('/').lowercase()
        val out = mutableListOf<RemoteOvpnEntry>()
        for (i in 0 until tree.length()) {
            val item = tree.optJSONObject(i) ?: continue
            if (item.optString("type", "") != "blob") continue
            val path = item.optString("path", "").trim()
            if (!path.endsWith(".ovpn", ignoreCase = true)) continue
            if (prefix.isNotEmpty() && !path.lowercase().startsWith("$prefix/")) continue
            val fileName = path.substringAfterLast('/')
            val encodedPath = path.split('/').joinToString("/") { segment ->
                URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")
            }
            val rawUrl = "https://raw.githubusercontent.com/$owner/$repo/$branch/$encodedPath"
            out.add(RemoteOvpnEntry(fileName = fileName, repoPath = path, rawUrl = rawUrl))
        }
        return out
    }

    fun parseGitHubContentsEntries(jsonText: String): List<RemoteOvpnEntry> {
        val array = JSONArray(jsonText)
        val out = mutableListOf<RemoteOvpnEntry>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optString("type", "") != "file") continue
            val name = item.optString("name", "").trim()
            if (!name.endsWith(".ovpn", ignoreCase = true)) continue
            val downloadUrl = item.optString("download_url", "").trim()
            if (downloadUrl.isEmpty()) continue
            val repoPath = item.optString("path", name).trim()
            out.add(RemoteOvpnEntry(fileName = name, repoPath = repoPath, rawUrl = downloadUrl))
        }
        return out
    }

    fun selectDiverseEntries(entries: List<RemoteOvpnEntry>, maxCount: Int): List<RemoteOvpnEntry> {
        if (entries.size <= maxCount) return entries
        val preferred = entries.sortedWith(
            compareByDescending<RemoteOvpnEntry> { it.repoPath.contains("udp", ignoreCase = true) }
                .thenBy { it.fileName.lowercase() }
        )
        val buckets = LinkedHashMap<String, MutableList<RemoteOvpnEntry>>()
        for (entry in preferred) {
            val key = entry.fileName.take(2).lowercase()
            buckets.getOrPut(key) { mutableListOf() }.add(entry)
        }
        val selected = mutableListOf<RemoteOvpnEntry>()
        var round = 0
        while (selected.size < maxCount) {
            var addedInRound = false
            for (bucket in buckets.values) {
                if (round < bucket.size) {
                    selected.add(bucket[round])
                    addedInRound = true
                    if (selected.size >= maxCount) break
                }
            }
            if (!addedInRound) break
            round++
        }
        return selected
    }

    fun buildProfileFromRawOvpn(
        rawOvpn: String,
        entry: RemoteOvpnEntry,
        source: RepoOvpnSource,
        usernameOverride: String? = null,
        passwordOverride: String? = null,
        routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
        targetPackages: Set<String> = emptySet()
    ): Result<VpnGuardProfile> = runCatching {
        val server = buildServerFromRawOvpn(
            rawOvpn = rawOvpn,
            entry = entry,
            source = source,
            usernameOverride = usernameOverride,
            passwordOverride = passwordOverride
        ).getOrThrow()
        toProfile(server, routingMode, targetPackages).getOrThrow()
    }

    fun buildServerFromRawOvpn(
        rawOvpn: String,
        entry: RemoteOvpnEntry,
        source: RepoOvpnSource,
        usernameOverride: String? = null,
        passwordOverride: String? = null
    ): Result<RemoteVpnServer> = runCatching {
        require(OpenVpnConfigHelper.looksLikeOpenVpnConfig(rawOvpn)) {
            "${entry.fileName} is not a valid OpenVPN config"
        }
        val existingCreds = OpenVpnConfigHelper.extractCredentials(rawOvpn)
        val needsAuth = OpenVpnConfigHelper.requiresAuthUserPass(rawOvpn)
        val effectiveUser = when {
            !usernameOverride.isNullOrBlank() -> usernameOverride
            existingCreds.first.isNotBlank() -> existingCreds.first
            needsAuth -> source.defaultUsername
            else -> null
        }
        val effectivePass = when {
            !passwordOverride.isNullOrEmpty() -> passwordOverride
            existingCreds.second.isNotEmpty() -> existingCreds.second
            needsAuth -> source.defaultPassword
            else -> null
        }

        val safeKey = entry.repoPath.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
        val deterministicId = "${source.idPrefix}_$safeKey"
        val displayTitle = formatEntryDisplayName(source.displayLabel, entry.fileName)

        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = rawOvpn,
            nameHint = displayTitle,
            providerHint = source.providerType,
            idOverride = deterministicId,
            username = effectiveUser,
            password = effectivePass
        ).getOrThrow()

        val countryShort = inferCountryCode(entry.repoPath)
        val hostOnly = profile.endpointHost.substringBefore(':').trim().ifBlank { profile.endpointHost }
        val protoUpper = if (profile.endpointHost.contains("(tcp)", ignoreCase = true)) "TCP" else "UDP"
        val authNote = if (needsAuth && !effectiveUser.isNullOrBlank()) {
            "User '$effectiveUser'"
        } else {
            "OpenVPN3"
        }

        RemoteVpnServer(
            id = deterministicId,
            title = profile.name,
            hostOrIp = hostOnly,
            endpointSummary = profile.endpointHost,
            subtitle = "${source.owner}/${source.repo} • $authNote • DNS ${profile.dnsServers}",
            countryShort = countryShort,
            badgeLabel = protoUpper,
            ovpnConfig = profile.rawConfig,
            providerType = source.providerType
        )
    }

    private suspend fun downloadAndBuildServers(
        entries: List<RemoteOvpnEntry>,
        source: RepoOvpnSource,
        usernameOverride: String?,
        passwordOverride: String?,
        maxServers: Int
    ): List<RemoteVpnServer> = coroutineScope {
        val semaphore = Semaphore(4)
        val jobs = entries.map { entry ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    runCatching {
                        val raw = executeGet(entry.rawUrl, acceptHeader = "text/plain")
                        buildServerFromRawOvpn(
                            rawOvpn = raw,
                            entry = entry,
                            source = source,
                            usernameOverride = usernameOverride,
                            passwordOverride = passwordOverride
                        ).getOrThrow()
                    }.getOrNull()
                }
            }
        }
        jobs.awaitAll()
            .filterNotNull()
            .distinctBy { it.id }
            .take(maxServers)
    }

    private fun inferCountryCode(repoPath: String): String {
        val fileBase = repoPath.substringAfterLast('/').removeSuffix(".ovpn")
        val matches = COUNTRY_CODE_REGEX.findAll(fileBase)
            .map { it.groupValues[2].uppercase(Locale.US) }
            .filterNot { it in setOf("OV", "PN", "CA", "EU", "V4", "V6") && it == "OV" }
            .toList()
        return matches.firstOrNull { it != "OV" && it != "VPN" } ?: ""
    }

    private fun formatEntryDisplayName(providerLabel: String, fileName: String): String {
        val base = fileName
            .removeSuffix(".ovpn")
            .removeSuffix(".conf")
            .replace(".protonvpn", "", ignoreCase = true)
            .replace(".net", "", ignoreCase = true)
            .replace(".com", "", ignoreCase = true)
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (base.isBlank()) providerLabel else "$providerLabel • ${base.uppercase()}"
    }

    private fun executeGet(url: String, acceptHeader: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NetGate/1.0 Android")
            .header("Accept", acceptHeader)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            check(response.isSuccessful && body.isNotBlank()) {
                "Feed request failed (HTTP ${response.code})"
            }
            return body
        }
    }
}
