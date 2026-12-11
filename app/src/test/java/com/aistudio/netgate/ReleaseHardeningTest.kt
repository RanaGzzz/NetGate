package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.GitHubReleaseInfo
import com.aistudio.netgate.data.model.OtaBuildInfo
import com.aistudio.netgate.data.network.GitHubReleaseUpdateChecker
import com.aistudio.netgate.data.network.OtaUpdateClient
import com.aistudio.netgate.data.network.LocalNetworkPermission
import com.aistudio.netgate.service.HashedDomainSet
import com.aistudio.netgate.service.security.KeystoreSecretBox
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Covers the follow-up work done after 3.9.6: the compact matcher set, the beta update channel,
 * the two new preferences and the Android 17 local-network gate.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseHardeningTest {

    @Test
    fun `hashed domain set answers membership and owner`() {
        val set = HashedDomainSet.Builder(4).apply {
            add("doubleclick.net", 3)
            add("ads.example.com", 7)
            add("doubleclick.net", 9)
        }.build()

        assertEquals(2, set.size)
        assertTrue(set.contains("doubleclick.net"))
        assertTrue(set.contains("ads.example.com"))
        assertFalse(set.contains("example.com"))
        // The first owner recorded for a duplicate wins.
        assertEquals(3, set.ownerOf("doubleclick.net"))
        assertEquals(7, set.ownerOf("ads.example.com"))
        assertEquals(HashedDomainSet.NO_OWNER, set.ownerOf("example.com"))
    }

    @Test
    fun `hashed domain set reports a duplicate instead of growing`() {
        val builder = HashedDomainSet.Builder(2)
        assertTrue(builder.add("tracker.example"))
        assertFalse(builder.add("tracker.example"))
        assertTrue(builder.add("other.example"))
        assertEquals(2, builder.uniqueSize)
        assertEquals(2, builder.build().size)
    }

    @Test
    fun `hashed domain set survives growth past its initial capacity`() {
        val builder = HashedDomainSet.Builder(2)
        val domains = (0 until 5_000).map { "host$it.example.com" }
        domains.forEach { builder.add(it) }
        assertEquals(domains.size, builder.uniqueSize)

        val set = builder.build()
        assertEquals(domains.size, set.size)
        assertTrue(set.contains("host0.example.com"))
        assertTrue(set.contains("host4999.example.com"))
        assertFalse(set.contains("host5000.example.com"))
    }

    @Test
    fun `hashed domain set refuses iteration instead of inventing entries`() {
        val set = HashedDomainSet.Builder(1).apply { add("a.example") }.build()
        try {
            set.iterator()
            fail("HashedDomainSet must not pretend to iterate over domains it no longer stores")
        } catch (expected: UnsupportedOperationException) {
            assertTrue(expected.message!!.contains("hashes"))
        }
    }

    @Test
    fun `empty hashed set is empty`() {
        assertTrue(HashedDomainSet.EMPTY.isEmpty())
        assertEquals(0, HashedDomainSet.EMPTY.size)
        assertFalse(HashedDomainSet.EMPTY.contains("anything.example"))
    }

    @Test
    fun `stable channel ignores prereleases`() {
        val beta = release("3.10-beta.1", prerelease = true)
        val stable = release("3.9.6", prerelease = false)

        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(beta, stable),
            stableLatest = stable,
            includePrereleases = false
        )
        assertEquals("3.9.6", selected?.versionName)
    }

    @Test
    fun `beta channel picks the newest build including prereleases`() {
        val stable = release("3.9.6", prerelease = false)
        val beta = release("3.10-beta.1", prerelease = true)

        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(stable, beta),
            stableLatest = stable,
            includePrereleases = true
        )
        assertEquals("3.10-beta.1", selected?.versionName)
    }

    @Test
    fun `beta channel keeps an older prerelease below a newer stable`() {
        val stable = release("3.10", prerelease = false)
        val oldBeta = release("3.10-beta.1", prerelease = true)

        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(oldBeta, stable),
            stableLatest = null,
            includePrereleases = true
        )
        assertEquals("3.10-beta.1", selected?.versionName)
    }

    @Test
    fun `release selection falls back to nothing when no release exists`() {
        assertNull(
            GitHubReleaseUpdateChecker.selectLatestRelease(
                recentReleases = emptyList(),
                stableLatest = null,
                includePrereleases = true
            )
        )
    }

    @Test
    fun `power and update-channel preferences default to off`() {
        val prefs = FirewallPreferencesState()
        assertFalse(prefs.lowPowerMode)
        assertFalse(prefs.includeBetaUpdates)
    }

    @Test
    fun `local network permission is not required before Android 17`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(LocalNetworkPermission.isRequired())
        assertTrue(LocalNetworkPermission.isGranted(context))
    }

    @Test
    fun `stored vpn configs round-trip through the secret box`() {
        val config = "[Interface]\nPrivateKey = c2VjcmV0LXByaXZhdGUta2V5\nAddress = 10.0.0.2/32"
        val sealed = KeystoreSecretBox.seal(config)

        // Without a usable Android Keystore (Robolectric) sealing degrades to plaintext, so the
        // round-trip has to hold either way; when it is available the value must not be readable.
        if (sealed != config) {
            assertTrue(KeystoreSecretBox.isSealed(sealed))
            assertFalse(sealed.contains("PrivateKey"))
        }
        assertEquals(config, KeystoreSecretBox.open(sealed))
    }

    @Test
    fun `a lost keystore key leaves a usable diagnostic instead of an empty config`() {
        val placeholder = KeystoreSecretBox.UNREADABLE_MARKER + "\n# sealed:enc:v1:AAAA:BBBB"

        assertTrue(KeystoreSecretBox.isUnreadable(placeholder))
        assertFalse(KeystoreSecretBox.isSealed(placeholder))
        // Sealing the placeholder again would bury the text and push the payload out of reach.
        assertEquals(placeholder, KeystoreSecretBox.seal(placeholder))
        assertEquals(placeholder, KeystoreSecretBox.open(placeholder))
        assertTrue(placeholder.contains("enc:v1:"))
        assertFalse(placeholder.isBlank())
    }

    @Test
    fun `sealing is idempotent`() {
        val once = KeystoreSecretBox.seal("token=abc")
        assertEquals(once, KeystoreSecretBox.seal(once))
        assertEquals("token=abc", KeystoreSecretBox.open(once))
    }

    @Test
    fun `compareVersions orders multi-digit prerelease identifiers`() {
        assertTrue(GitHubReleaseUpdateChecker.compareVersions("3.5-beta.10", "3.5-beta.2") > 0)
        assertTrue(GitHubReleaseUpdateChecker.compareVersions("3.5-beta.2", "3.5-beta.10") < 0)
        assertEquals(0, GitHubReleaseUpdateChecker.compareVersions("3.5-beta.2", "3.5-beta.2"))
    }

    @Test
    fun `compareVersions keeps stable after prerelease`() {
        assertTrue(GitHubReleaseUpdateChecker.compareVersions("3.5", "3.5-beta.1") > 0)
        assertTrue(GitHubReleaseUpdateChecker.compareVersions("3.5-beta.1", "3.5") < 0)
    }

    @Test
    fun `compareVersions handles core versions and malformed prereleases`() {
        assertTrue(GitHubReleaseUpdateChecker.compareVersions("4.0.0", "3.9.9") > 0)
        assertTrue(GitHubReleaseUpdateChecker.compareVersions("3.10.0", "3.9.9") > 0)
        assertEquals(0, GitHubReleaseUpdateChecker.compareVersions("3.4.0", "3.4"))
        assertTrue(GitHubReleaseUpdateChecker.compareVersions("3.5-beta", "3.5-alpha") > 0)
    }

    @Test
    fun `beta channel selects an available prerelease`() {
        val beta = release("3.10-beta.1", prerelease = true)
        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(beta),
            stableLatest = null,
            includePrereleases = true
        )
        assertEquals("3.10-beta.1", selected?.versionName)
    }

    @Test
    fun `beta channel does not select a newer stable release`() {
        val stable = release("3.10", prerelease = false)
        val oldBeta = release("3.10-beta.1", prerelease = true)
        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(oldBeta, stable),
            stableLatest = null,
            includePrereleases = true
        )
        assertEquals("3.10-beta.1", selected?.versionName)
    }

    @Test
    fun `stable channel excludes prereleases`() {
        val beta = release("3.10-beta.1", prerelease = true)
        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(beta),
            stableLatest = null,
            includePrereleases = false
        )
        assertNull(selected)
    }

    @Test
    fun `release selection handles more than eight releases`() {
        val releases = (1..12).map { release("3.0.$it", prerelease = it % 2 == 0) }
        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = releases,
            stableLatest = null,
            includePrereleases = true
        )
        assertEquals("3.0.12", selected?.versionName)
    }

    @Test
    fun `ota evaluate detects same version rebuild`() {
        val build = OtaBuildInfo(
            versionName = "3.4",
            versionCode = 7,
            buildId = "abc",
            publishedAtMs = 2_000_000L,
            publishedLabel = "2026-01-02",
            apkUrl = "https://example.com/app.apk",
            source = "OTA manifest"
        )
        val result = OtaUpdateClient.evaluate(
            build = build,
            currentVersionName = "3.4",
            currentVersionCode = 7,
            installedAt = 1_000_000L
        )
        assertTrue(result.isUpdateAvailable)
    }

    @Test
    fun `ota evaluate detects a newer version`() {
        val build = OtaBuildInfo(
            versionName = "3.5",
            versionCode = 8,
            buildId = "def",
            publishedAtMs = 2_000_000L,
            publishedLabel = "2026-01-02",
            apkUrl = "https://example.com/app.apk",
            source = "OTA manifest"
        )
        val result = OtaUpdateClient.evaluate(
            build = build,
            currentVersionName = "3.4",
            currentVersionCode = 7,
            installedAt = 1_000_000L
        )
        assertTrue(result.isUpdateAvailable)
    }


    @Test
    fun `beta channel ignores a higher stable release`() {
        val stable = release("3.11", prerelease = false)
        val beta = release("3.10-beta.1", prerelease = true)

        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(beta, stable),
            stableLatest = null,
            includePrereleases = true
        )

        assertEquals("3.10-beta.1", selected?.versionName)
    }

    @Test
    fun `beta channel selects the newest beta among mixed releases`() {
        val stable = release("3.11", prerelease = false)
        val oldBeta = release("3.10-beta.1", prerelease = true)
        val newBeta = release("3.10-beta.2", prerelease = true)

        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(stable, oldBeta, newBeta),
            stableLatest = null,
            includePrereleases = true
        )

        assertEquals("3.10-beta.2", selected?.versionName)
    }

    @Test
    fun `beta prerelease numeric ordering keeps beta dot ten above beta dot two`() {
        assertTrue(
            GitHubReleaseUpdateChecker.compareVersions("3.10-beta.10", "3.10-beta.2") > 0
        )
    }

    @Test
    fun `beta channel returns null when no prerelease exists`() {
        val stable = release("3.10", prerelease = false)

        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(stable),
            stableLatest = null,
            includePrereleases = true
        )

        assertNull(selected)
    }

    @Test
    fun `fetchReleasesList follows pages and keeps a beta beyond the first page`() {
        val firstPage = (1..100).joinToString(",") { index ->
            releaseJson("3.0.$index", prerelease = index % 2 == 0)
        }
        val secondPage = releaseJson("3.1.0-beta.1", prerelease = true)

        val releases = runBlocking { GitHubReleaseUpdateChecker.fetchReleasesList { page ->
            when (page) {
                1 -> "[$firstPage]"
                2 -> "[$secondPage]"
                else -> "[]"
            }
        } }

        assertEquals(101, releases.size)
        assertTrue(releases.any { it.versionName == "3.1.0-beta.1" && it.isPrerelease })
    }

    @Test
    fun `fetchReleasesList propagates page failures`() {
        try {
            runBlocking { GitHubReleaseUpdateChecker.fetchReleasesList { page ->
                throw IOException("page failed")
            } }
            fail("fetchReleasesList must not ignore a failed page")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("page failed"))
        }
    }

    @Test
    fun `fetchReleasesList rejects malformed page responses`() {
        try {
            runBlocking { GitHubReleaseUpdateChecker.fetchReleasesList { "not json" } }
            fail("fetchReleasesList must not accept malformed JSON")
        } catch (expected: Exception) {
            assertTrue(expected is org.json.JSONException || expected is IOException)
        }
    }


    @Test
    fun `stable discovery stops after an eligible stable release on page one`() {
        val firstPage = (1..100).joinToString(",") { index ->
            releaseJson("3.0.$index", prerelease = index % 2 != 0)
        }
        var calls = 0

        val releases = runBlocking {
            GitHubReleaseUpdateChecker.fetchStableReleases { page ->
                calls++
                when (page) {
                    1 -> "[$firstPage]"
                    else -> throw IOException("stable discovery must not fetch page $page")
                }
            }
        }

        assertEquals(100, releases.size)
        assertEquals(1, calls)
        assertTrue(releases.any { !it.isPrerelease })
    }

    @Test
    fun `stable discovery continues when page one has no stable release`() {
        val firstPage = (1..100).joinToString(",") { index ->
            releaseJson("3.0.$index", prerelease = true)
        }
        val secondPage = releaseJson("3.1.0", prerelease = false)
        var calls = 0

        val releases = runBlocking {
            GitHubReleaseUpdateChecker.fetchStableReleases { page ->
                calls++
                when (page) {
                    1 -> "[$firstPage]"
                    2 -> "[$secondPage]"
                    else -> "[]"
                }
            }
        }

        assertEquals(101, releases.size)
        assertEquals(2, calls)
        assertTrue(releases.any { !it.isPrerelease })
    }

    @Test
    fun `stable channel never selects prereleases`() {
        val beta = release("3.10-beta.1", prerelease = true)

        val selected = GitHubReleaseUpdateChecker.selectLatestRelease(
            recentReleases = listOf(beta),
            stableLatest = null,
            includePrereleases = false
        )

        assertNull(selected)
    }

    @Test
    fun `stable channel recent releases exclude prereleases`() {
        val mixedPage = listOf(
            releaseJson("3.2", prerelease = false),
            releaseJson("3.3-beta.1", prerelease = true)
        ).joinToString(",")

        val result = runBlocking {
            GitHubReleaseUpdateChecker.checkForUpdates(
                currentVersionName = "3.1",
                includePrereleases = false,
                fetchPage = { page ->
                    if (page == 1) "[$mixedPage]" else "[]"
                },
                fetchLatestRelease = { release("3.2", prerelease = false) }
            )
        }.getOrThrow()

        assertEquals("3.2", result.latestRelease.versionName)
        assertEquals(1, result.recentReleases.size)
        assertTrue(result.recentReleases.all { !it.isPrerelease })
        assertTrue(result.recentReleases.any { it.versionName == "3.2" })
    }

    @Test
    fun `beta channel recent releases contain prereleases only`() {
        val mixedPage = listOf(
            releaseJson("3.2", prerelease = false),
            releaseJson("3.3-beta.1", prerelease = true)
        ).joinToString(",")

        val result = runBlocking {
            GitHubReleaseUpdateChecker.checkForUpdates(
                currentVersionName = "3.1",
                includePrereleases = true,
                fetchPage = { page ->
                    if (page == 1) "[$mixedPage]" else "[]"
                }
            )
        }.getOrThrow()

        assertEquals("3.3-beta.1", result.latestRelease.versionName)
        assertEquals(1, result.recentReleases.size)
        assertTrue(result.recentReleases.all { it.isPrerelease })
        assertTrue(result.recentReleases.any { it.versionName == "3.3-beta.1" })
    }

    @Test
    fun `fetchReleasesList fails safely on a full tenth page`() {
        try {
            runBlocking {
                GitHubReleaseUpdateChecker.fetchReleasesList { page ->
                    if (page <= 10) {
                        val fullPage = (1..100).joinToString(",") { index ->
                            releaseJson("$page.$index", prerelease = false)
                        }
                        "[$fullPage]"
                    } else {
                        "[]"
                    }
                }
            }
            fail("A full tenth page must not be treated as complete")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("exceeded"))
        }
    }

    @Test
    fun `fetchReleasesList propagates cancellation between pages`() {
        val fullPage = (1..100).joinToString(",") {
            releaseJson("1.0.0", prerelease = false)
        }

        try {
            runBlocking {
                GitHubReleaseUpdateChecker.fetchReleasesList { page ->
                    if (page == 1) {
                        coroutineContext[Job]!!.cancel()
                        "[$fullPage]"
                    } else {
                        "[]"
                    }
                }
            }
            fail("Cancellation must propagate between pages")
        } catch (expected: CancellationException) {
            // Expected.
        }
    }

    @Test
    fun `fetchReleasesList propagates http 403 responses`() {
        try {
            runBlocking {
                GitHubReleaseUpdateChecker.fetchReleasesList { page ->
                    throw IOException("HTTP 403")
                }
            }
            fail("HTTP 403 must propagate")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("403"))
        }
    }

    @Test
    fun `fetchReleasesList propagates timeout failures`() {
        try {
            runBlocking {
                GitHubReleaseUpdateChecker.fetchReleasesList { page ->
                    throw IOException("timeout")
                }
            }
            fail("Timeout failures must propagate")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("timeout"))
        }
    }

    private fun releaseJson(version: String, prerelease: Boolean): String =
        """{"tag_name":"v$version","name":"NetGate $version","prerelease":$prerelease,"assets":[]}"""

    private fun release(version: String, prerelease: Boolean) = GitHubReleaseInfo(
        tagName = "v$version",
        versionName = version,
        title = "NetGate $version",
        body = "",
        publishedAt = "2026-11-26",
        htmlUrl = "https://github.com/RanaGzzz/NetGate/releases/tag/v$version",
        isPrerelease = prerelease
    )
}
