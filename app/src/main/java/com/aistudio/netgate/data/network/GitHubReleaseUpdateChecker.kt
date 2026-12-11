package com.aistudio.netgate.data.network

import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.data.model.GitHubReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class GitHubUpdateCheckResult(
    val latestRelease: GitHubReleaseInfo,
    val recentReleases: List<GitHubReleaseInfo>,
    val isUpdateAvailable: Boolean,
    val latestVersionCode: Int = 0
)

object GitHubReleaseUpdateChecker {

    const val REPO_OWNER = "RanaGzzz"
    const val REPO_NAME = "NetGate"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    const val RELEASES_PAGE_SIZE = 100
    const val MAX_RELEASE_PAGES = 10
    const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000

    suspend fun checkForUpdates(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        /**
         * The beta channel. `/releases/latest` never returns a pre-release, so opted-in testers are
         * served from the release list instead.
         */
        includePrereleases: Boolean = false,
        fetchPage: (Int) -> String = { page -> fetchJson(releasesListUrl(page)) },
        fetchLatestRelease: () -> GitHubReleaseInfo? = {
            runCatching { parseReleaseJson(fetchJson(LATEST_RELEASE_API_URL)) }.getOrNull()
        }
    ): Result<GitHubUpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val recentReleases = if (includePrereleases) {
                fetchReleasesList(fetchPage).filter { it.isPrerelease }
            } else {
                runCatching { fetchStableReleases(fetchPage) }.getOrDefault(emptyList())
                    .filter { !it.isPrerelease }
            }

            val stableLatest = if (includePrereleases) {
                Result.failure(IOException("Stable latest release is not used for beta updates"))
            } else {
                runCatching {
                    fetchLatestRelease() ?: throw IOException("No stable release is available")
                }
            }

            val latestRelease = if (includePrereleases) {
                selectLatestRelease(
                    recentReleases = recentReleases,
                    stableLatest = null,
                    includePrereleases = true
                ) ?: throw IOException("No beta release is available")
            } else {
                selectLatestRelease(
                    recentReleases = recentReleases,
                    stableLatest = stableLatest.getOrNull(),
                    includePrereleases = false
                ) ?: stableLatest.getOrElse { err ->
                    recentReleases.firstOrNull { !it.isPrerelease } ?: throw err
                }
            }

            val mergedRecent = if (recentReleases.isEmpty()) {
                listOf(latestRelease)
            } else if (recentReleases.none { it.tagName == latestRelease.tagName }) {
                listOf(latestRelease) + recentReleases
            } else {
                recentReleases
            }

            val updateAvailable = compareVersions(
                remoteVersion = latestRelease.versionName,
                currentVersion = currentVersionName
            ) > 0

            GitHubUpdateCheckResult(
                latestRelease = latestRelease,
                recentReleases = mergedRecent,
                isUpdateAvailable = updateAvailable,
                latestVersionCode = -1
            )
        }
    }

    /**
     * Picks the release the update card should show. [stableLatest] is `/releases/latest`, which by
     * definition hides pre-releases, so the beta channel has to look at the release list instead.
     */
    internal fun selectLatestRelease(
        recentReleases: List<GitHubReleaseInfo>,
        stableLatest: GitHubReleaseInfo?,
        includePrereleases: Boolean
    ): GitHubReleaseInfo? {
        if (includePrereleases) {
            return recentReleases
                .filter { it.isPrerelease }
                .maxWithOrNull { a, b -> compareVersions(a.versionName, b.versionName) }
        }
        return stableLatest
            ?: recentReleases.firstOrNull { !it.isPrerelease }
    }

    internal fun parseReleaseJson(json: String): GitHubReleaseInfo {
        val obj = JSONObject(json)
        return parseReleaseObject(obj)
    }

    internal fun parseReleasesListJson(json: String): List<GitHubReleaseInfo> {
        val array = JSONArray(json)
        val result = ArrayList<GitHubReleaseInfo>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            result += parseReleaseObject(obj)
        }
        return result
    }

    internal fun releasesListUrl(page: Int): String =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=$RELEASES_PAGE_SIZE&page=$page"

    internal suspend fun fetchReleasesList(
        fetchPage: (Int) -> String = { page -> fetchJson(releasesListUrl(page)) }
    ): List<GitHubReleaseInfo> {
        val releases = ArrayList<GitHubReleaseInfo>()
        val seenTags = LinkedHashSet<String>()
        var page = 1
        while (true) {
            currentCoroutineContext().ensureActive()
            if (page > MAX_RELEASE_PAGES) {
                throw IOException("GitHub Releases pagination exceeded $MAX_RELEASE_PAGES pages")
            }
            val pageReleases = parseReleasesListJson(fetchPage(page))
            if (pageReleases.isEmpty()) break

            var addedNewRelease = false
            for (release in pageReleases) {
                if (seenTags.add(release.tagName)) {
                    releases += release
                    addedNewRelease = true
                }
            }
            if (pageReleases.size < RELEASES_PAGE_SIZE) break
            if (!addedNewRelease) break
            page++
        }
        return releases
    }

    internal suspend fun fetchStableReleases(
        fetchPage: (Int) -> String = { page -> fetchJson(releasesListUrl(page)) }
    ): List<GitHubReleaseInfo> {
        val releases = ArrayList<GitHubReleaseInfo>()
        val seenTags = LinkedHashSet<String>()
        var page = 1
        while (true) {
            currentCoroutineContext().ensureActive()
            if (page > MAX_RELEASE_PAGES) {
                throw IOException("GitHub Releases pagination exceeded $MAX_RELEASE_PAGES pages")
            }
            val pageReleases = parseReleasesListJson(fetchPage(page))
            if (pageReleases.isEmpty()) break

            var addedNewRelease = false
            for (release in pageReleases) {
                if (seenTags.add(release.tagName)) {
                    releases += release
                    addedNewRelease = true
                }
            }
            if (pageReleases.any { !it.isPrerelease }) break
            if (pageReleases.size < RELEASES_PAGE_SIZE) break
            if (!addedNewRelease) break
            page++
        }
        return releases
    }

    private fun parseReleaseObject(obj: JSONObject): GitHubReleaseInfo {
        val tagName = obj.optString("tag_name").trim().ifEmpty {
            obj.optString("name").trim()
        }
        val cleanVersion = normalizeVersionString(tagName)
        val title = obj.optString("name").trim().ifEmpty { tagName.ifEmpty { "Release" } }
        val body = obj.optString("body").trim()
        val publishedAt = obj.optString("published_at").trim()
        val htmlUrl = obj.optString("html_url").trim().ifEmpty { RELEASES_PAGE_URL }
        val isPrerelease = obj.optBoolean("prerelease", false)

        val assets = obj.optJSONArray("assets")
        var apkDownloadUrl: String? = null
        var apkName: String? = null
        var apkSizeBytes = 0L

        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").trim()
                val downloadUrl = asset.optString("browser_download_url").trim()
                val contentType = asset.optString("content_type").trim()
                if (downloadUrl.isNotEmpty() && (
                        name.endsWith(".apk", ignoreCase = true) ||
                            contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
                        )
                ) {
                    apkDownloadUrl = downloadUrl
                    apkName = name.ifEmpty { "NetGate-$cleanVersion.apk" }
                    apkSizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)
                    break
                }
            }
        }

        return GitHubReleaseInfo(
            tagName = tagName.ifEmpty { cleanVersion },
            versionName = cleanVersion,
            title = title,
            body = body,
            publishedAt = formatPublishedDate(publishedAt),
            publishedAtIso = publishedAt,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkDownloadUrl,
            apkName = apkName,
            apkSizeBytes = apkSizeBytes,
            isPrerelease = isPrerelease
        )
    }

    internal fun normalizeVersionString(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("NetGate-")
            .removePrefix("netgate-")
            .removePrefix("v")
            .removePrefix("V")
            .trim()
        return trimmed.ifEmpty { "0.0" }
    }

    /**
     * Compares two version strings semantically.
     * Returns > 0 if [remoteVersion] is newer than [currentVersion],
     * 0 if equal, < 0 if older.
     */
    fun compareVersions(remoteVersion: String, currentVersion: String): Int {
        val remoteNorm = normalizeVersionString(remoteVersion)
        val currentNorm = normalizeVersionString(currentVersion)

        val (remoteCore, remotePre) = splitCoreAndPrerelease(remoteNorm)
        val (currentCore, currentPre) = splitCoreAndPrerelease(currentNorm)

        val remoteParts = parseNumericParts(remoteCore)
        val currentParts = parseNumericParts(currentCore)
        val maxLen = maxOf(remoteParts.size, currentParts.size)

        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }

        return when {
            remotePre == null && currentPre == null -> 0
            remotePre == null && currentPre != null -> 1
            remotePre != null && currentPre == null -> -1
            else -> comparePrerelease(remotePre, currentPre)
        }
    }

    private fun comparePrerelease(remote: String?, current: String?): Int {
        if (remote == null && current == null) return 0
        if (remote == null) return 1
        if (current == null) return -1

        val remoteIds = remote.split('.')
        val currentIds = current.split('.')
        val sharedCount = minOf(remoteIds.size, currentIds.size)
        for (index in 0 until sharedCount) {
            val result = comparePrereleaseIdentifier(remoteIds[index], currentIds[index])
            if (result != 0) return result
        }
        return remoteIds.size.compareTo(currentIds.size)
    }

    private fun comparePrereleaseIdentifier(left: String, right: String): Int {
        val leftNumeric = left.isNotEmpty() && left.all { it.isDigit() }
        val rightNumeric = right.isNotEmpty() && right.all { it.isDigit() }
        if (leftNumeric && rightNumeric) {
            val leftValue = left.toBigIntegerOrNull()
            val rightValue = right.toBigIntegerOrNull()
            if (leftValue != null && rightValue != null) {
                return leftValue.compareTo(rightValue)
            }
        }
        if (leftNumeric != rightNumeric) {
            // Numeric prerelease identifiers have lower precedence than text identifiers.
            return if (leftNumeric) -1 else 1
        }

        val (leftText, leftNumber) = splitTrailingNumber(left)
        val (rightText, rightNumber) = splitTrailingNumber(right)
        val textResult = leftText.compareTo(rightText, ignoreCase = true)
        if (textResult != 0) return textResult
        return when {
            leftNumber == null && rightNumber == null -> 0
            leftNumber == null -> -1
            rightNumber == null -> 1
            else -> leftNumber.compareTo(rightNumber)
        }
    }

    private fun splitTrailingNumber(value: String): Pair<String, Int?> {
        val lastNonDigit = value.indexOfLast { !it.isDigit() }
        if (lastNonDigit < 0) {
            // The whole identifier is numeric and is handled before this point.
            return value to null
        }
        if (lastNonDigit == value.lastIndex) {
            return value to null
        }
        val number = value.substring(lastNonDigit + 1).toIntOrNull()
        return value.substring(0, lastNonDigit + 1) to number
    }

    private fun splitCoreAndPrerelease(version: String): Pair<String, String?> {
        val clean = version.substringBefore('+')
        val dashIdx = clean.indexOf('-')
        return if (dashIdx >= 0) {
            clean.substring(0, dashIdx) to clean.substring(dashIdx + 1).ifBlank { null }
        } else {
            clean to null
        }
    }

    private fun parseNumericParts(core: String): List<Int> {
        return core.split('.')
            .mapNotNull { segment ->
                val digits = segment.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
            .ifEmpty { listOf(0) }
    }

    private fun formatPublishedDate(isoTimestamp: String): String {
        if (isoTimestamp.isBlank()) return ""
        val datePart = isoTimestamp.substringBefore('T').trim()
        return datePart.ifEmpty { isoTimestamp }
    }

    private fun fetchJson(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "NetGate-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val apiMsg = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(
                    if (!apiMsg.isNullOrBlank()) {
                        "GitHub API ($code): $apiMsg"
                    } else {
                        "GitHub Releases returned HTTP $code"
                    }
                )
            }
            body
        } finally {
            connection.disconnect()
        }
    }
}
