package com.aistudio.netgate.data.network

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

enum class CaptivePortalStatus { UNKNOWN, ONLINE, CAPTIVE_PORTAL, NO_INTERNET }

/** Android's own verdict, from NetworkCapabilities. */
enum class OsValidation { VALIDATED, CAPTIVE_PORTAL, UNVALIDATED, UNKNOWN }

/** Raw result of one HTTP reachability probe. */
data class CaptivePortalProbe(
    val statusCode: Int? = null,
    val location: String? = null,
    val error: String? = null
)

data class CaptivePortalResult(
    val status: CaptivePortalStatus,
    val summary: String,
    val details: List<String> = emptyList(),
    val portalHost: String? = null,
    val httpStatus: Int? = null,
    val checkedAtMs: Long = 0L
)

/**
 * One HTTP probe against a well-known "generate_204" endpoint.
 *
 * A captive portal either answers with a different status code or redirects to its sign-in page;
 * a network with no internet fails the connection outright. The two are reported separately so the
 * user knows whether to look for a login page or to fix connectivity.
 *
 * The probe runs only when the user asks for it — there is no polling and no background observer.
 */
class CaptivePortalDetector(
    private val probe: () -> CaptivePortalProbe = { HttpCaptivePortalProbe.run() },
    private val osValidation: () -> OsValidation = { OsValidation.UNKNOWN },
    private val networkLabel: () -> String = { "Unknown network" },
    private val nowMs: () -> Long = System::currentTimeMillis
) {

    fun check(): CaptivePortalResult {
        val os = osValidation()
        val label = networkLabel()
        val raw = probe()
        val details = mutableListOf(
            "Network: $label",
            "Android: ${os.describe()}",
            "Probe: ${HttpCaptivePortalProbe.PROBE_URL}"
        )
        raw.statusCode?.let { details += "HTTP status: $it" }
        raw.location?.let { details += "Redirect: $it" }
        raw.error?.let { details += "Probe error: $it" }

        val status: CaptivePortalStatus
        val summary: String
        val portalHost = raw.location?.let { parseHost(it) }

        when {
            raw.statusCode == EXPECTED_NO_CONTENT -> {
                status = CaptivePortalStatus.ONLINE
                summary = when (os) {
                    OsValidation.CAPTIVE_PORTAL ->
                        "The probe reached the internet, but Android still flags a captive portal. " +
                            "Sign-in may be required for some apps."
                    else -> "Internet reachable — no captive portal detected."
                }
                if (os == OsValidation.CAPTIVE_PORTAL) {
                    details += "Android's portal flag and this probe disagree; trust the OS prompt if one appears."
                }
            }

            raw.statusCode != null -> {
                status = CaptivePortalStatus.CAPTIVE_PORTAL
                summary = if (portalHost != null) {
                    "Sign-in required before the internet works (portal at $portalHost)."
                } else {
                    "This network is intercepting requests for a sign-in page."
                }
                details += "A captive portal answers the probe with its own page instead of HTTP 204."
            }

            os == OsValidation.CAPTIVE_PORTAL -> {
                status = CaptivePortalStatus.CAPTIVE_PORTAL
                summary = "Android detected a captive portal, and the probe could not complete: " +
                    (raw.error ?: "no response")
            }

            else -> {
                status = CaptivePortalStatus.NO_INTERNET
                summary = "No internet access: ${raw.error ?: "the probe did not complete"}."
                details += "This is a connectivity failure, not a sign-in page."
            }
        }

        return CaptivePortalResult(
            status = status,
            summary = summary,
            details = details,
            portalHost = portalHost,
            httpStatus = raw.statusCode,
            checkedAtMs = nowMs()
        )
    }

    private fun parseHost(location: String): String? =
        runCatching { URI(location).host }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun OsValidation.describe(): String = when (this) {
        OsValidation.VALIDATED -> "network validated"
        OsValidation.CAPTIVE_PORTAL -> "captive portal flagged"
        OsValidation.UNVALIDATED -> "connected but not validated"
        OsValidation.UNKNOWN -> "no verdict"
    }

    private companion object {
        const val EXPECTED_NO_CONTENT = 204
    }
}

object HttpCaptivePortalProbe {

    const val PROBE_URL = "http://connectivitycheck.gstatic.com/generate_204"
    private const val TIMEOUT_MS = 4_000

    fun run(): CaptivePortalProbe {
        return try {
            val connection = URL(PROBE_URL).openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "NetGate-CaptivePortalProbe")
            try {
                CaptivePortalProbe(
                    statusCode = connection.responseCode,
                    location = connection.getHeaderField("Location")
                )
            } finally {
                connection.disconnect()
            }
        } catch (error: Throwable) {
            CaptivePortalProbe(error = error.message ?: error.javaClass.simpleName)
        }
    }
}

/**
 * Throttles probes: the same network is only re-checked after [MIN_INTERVAL_MS], unless the user
 * explicitly forces a check or the active network changed.
 */
object CaptivePortalCheckPolicy {

    const val MIN_INTERVAL_MS = 30_000L

    fun shouldCheck(
        nowMs: Long,
        lastCheckedAtMs: Long,
        lastNetworkKey: String?,
        currentNetworkKey: String,
        force: Boolean = false
    ): Boolean {
        if (force) return true
        if (lastCheckedAtMs <= 0L) return true
        if (lastNetworkKey != currentNetworkKey) return true
        return nowMs - lastCheckedAtMs >= MIN_INTERVAL_MS
    }
}
