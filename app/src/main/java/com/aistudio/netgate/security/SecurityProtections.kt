package com.aistudio.netgate.security


/** Biometric lock availability and gating policy (pure; no biometric data is stored). */
object BiometricLockPolicy {
    fun isAvailable(hardwarePresent: Boolean, enrolled: Boolean): Boolean =
        hardwarePresent && enrolled

    fun shouldRequireUnlock(
        enabled: Boolean,
        areaProtected: Boolean,
        available: Boolean
    ): Boolean = enabled && areaProtected && available
}

/** Wi-Fi safety assessment based only on information Android actually exposes. */
object WifiSafetyChecker {
    enum class Level { OPEN, WEAK, WPA2, WPA3, UNKNOWN }

    data class Result(val level: Level, val reason: String)

    fun evaluate(securityLabel: String?, isOpenNetwork: Boolean, captivePortal: Boolean): Result {
        if (isOpenNetwork) {
            return Result(Level.OPEN, "The network is open; traffic can be read or modified by anyone nearby.")
        }
        return when (securityLabel?.uppercase()) {
            "WPA3", "WPA3-SAE", "WPA3 ENTERPRISE" ->
                Result(Level.WPA3, "WPA3 is the strongest commonly available Wi-Fi protection.")
            "WPA2", "WPA2-PSK", "WPA2 ENTERPRISE" ->
                Result(Level.WPA2, "WPA2 is acceptable but older; prefer WPA3 where available.")
            "WEP", "WPA" ->
                Result(Level.WEAK, "The network uses a deprecated cipher and should be avoided.")
            null -> Result(
                Level.UNKNOWN,
                "Android did not report the security type, so safety cannot be confirmed."
            )
            else -> Result(
                Level.UNKNOWN,
                "Unrecognized security type; safety cannot be confirmed."
            )
        }.let { base ->
            if (captivePortal && base.level != Level.OPEN) {
                Result(base.level, base.reason + " A captive portal was detected; verify its certificate.")
            } else {
                base
            }
        }
    }
}

/** Capped, persisted security event log with redaction-friendly storage. */
object SecurityEventLog {
    private const val CAP = 200
    private const val PREFS = "netgate_security_audit"
    private const val KEY_EVENTS = "events"
    private val events = ArrayDeque<SecurityEvent>()
    private val _eventsFlow = kotlinx.coroutines.flow.MutableStateFlow<List<SecurityEvent>>(emptyList())
    val eventsFlow: kotlinx.coroutines.flow.StateFlow<List<SecurityEvent>> = _eventsFlow
    @Volatile
    private var appContext: android.content.Context? = null

    @Synchronized
    fun init(context: android.content.Context) {
        appContext = context.applicationContext
        load()
        _eventsFlow.value = events.toList()
    }

    @Synchronized
    fun record(type: String, detail: String, timestampMs: Long = System.currentTimeMillis()) {
        if (events.size >= CAP) events.removeFirst()
        events.addLast(SecurityEvent(timestampMs, type, DnsPrivacyPolicy.redactForExport(detail)))
        save()
        _eventsFlow.value = events.toList()
    }

    @Synchronized
    fun snapshot(): List<SecurityEvent> = events.toList()

    @Synchronized
    fun clear() {
        events.clear()
        save()
        _eventsFlow.value = emptyList()
    }

    @Synchronized
    fun size(): Int = events.size

    @Synchronized
    fun trimTo(max: Int) {
        while (events.size > max.coerceAtLeast(0)) events.removeFirst()
        save()
        _eventsFlow.value = events.toList()
    }

    @Synchronized
    private fun load() {
        val ctx = appContext ?: return
        val raw = ctx.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_EVENTS, null) ?: return
        events.clear()
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                events.addLast(
                    SecurityEvent(
                        timestampMs = o.optLong("t"),
                        type = o.optString("type"),
                        detail = o.optString("detail")
                    )
                )
            }
            while (events.size > CAP) events.removeFirst()
            _eventsFlow.value = events.toList()
        }
    }

    @Synchronized
    private fun save() {
        val ctx = appContext ?: return
        val arr = org.json.JSONArray()
        for (e in events) {
            arr.put(org.json.JSONObject().put("t", e.timestampMs).put("type", e.type).put("detail", e.detail))
        }
        ctx.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY_EVENTS, arr.toString()).apply()
    }
}

data class SecurityEvent(val timestampMs: Long, val type: String, val detail: String)

/** Validates imported configuration payloads before they are applied. */
object SettingsImportValidator {
    fun validate(raw: String): Result<Unit> = runCatching {
        require(raw.isNotBlank()) { "Import payload is empty" }
        require(raw.length <= 5 * 1024 * 1024) { "Import payload is too large" }
        require(!raw.contains('\u0000')) { "Import payload contains invalid bytes" }
        val trimmed = raw.trim()
        require(trimmed.startsWith("{") && trimmed.endsWith("}")) { "Import payload is not a JSON object" }
        require(raw.contains("\"netgate_settings\"")) {
            "Import payload is not a NetGate settings export"
        }
        require(raw.contains("\"schemaVersion\"")) { "Import payload is missing schema version" }
        val hasKnownKey = raw.contains("\"preferences\"") || raw.contains("\"appRules\"") || raw.contains("\"websiteRules\"") || raw.contains("\"adFilterLists\"")
        require(hasKnownKey) { "Import payload is missing preferences or rules" }
        require(!raw.contains("<script", ignoreCase = true) && !raw.contains("javascript:", ignoreCase = true)) {
            "Import payload contains unsafe content"
        }
        val preferencesStart = trimmed.indexOf("\"preferences\"")
        if (preferencesStart >= 0) {
            val objectStart = trimmed.indexOf('{', preferencesStart)
            if (objectStart >= 0) {
                var depth = 0
                var objectEnd = -1
                for (i in objectStart until trimmed.length) {
                    when (trimmed[i]) {
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) {
                                objectEnd = i
                                break
                            }
                        }
                    }
                }
                if (objectEnd > objectStart) {
                    val preferencesText = trimmed.substring(objectStart + 1, objectEnd)
                    val entryPattern = Regex("""\s*"([^"]*)"\s*:\s*"([^"]*)"\s*""")
                    val preferenceMatches = entryPattern.findAll(preferencesText).toList()
                    if (preferencesText.isBlank()) {
                        // Empty preferences objects are valid.
                    } else {
                        require(preferenceMatches.isNotEmpty()) { "Malformed preferences object" }
                        var position = 0
                        while (position < preferencesText.length && preferencesText[position].isWhitespace()) position++
                        for (index in preferenceMatches.indices) {
                            val match = preferenceMatches[index]
                            require(match.range.first == position) { "Malformed preferences object" }
                            position = match.range.last + 1
                            while (position < preferencesText.length && preferencesText[position].isWhitespace()) position++
                            if (index < preferenceMatches.lastIndex) {
                                require(position < preferencesText.length && preferencesText[position] == ',') {
                                    "Malformed preferences object"
                                }
                                position++
                                while (position < preferencesText.length && preferencesText[position].isWhitespace()) position++
                            }
                        }
                        require(position == preferencesText.length) { "Malformed preferences object" }
                    }

                    val seenKeys = mutableSetOf<String>()
                    for (match in entryPattern.findAll(preferencesText)) {
                        val name = match.groupValues[1]
                        val value = match.groupValues[2]
                        require(name !in seenKeys) { "Duplicate preference key: $name" }
                        seenKeys += name
                        com.aistudio.netgate.data.local.FirewallPreferences.validateImportedPreference(name, value).getOrThrow()
                    }
                }
            }
        }
    }
}

/** Validates update sources so unverified packages are never downloaded. */
object UpdateSourceValidator {
    private val SHA256 = Regex("^[0-9a-fA-F]{64}$")

    fun validate(url: String, expectedSha256: String, currentVersionCode: Int = 0, targetVersionCode: Int = 0): Result<Unit> = runCatching {
        require(url.startsWith("https://", ignoreCase = true)) { "Update URL must use HTTPS" }
        require(url.length <= 2048) { "Update URL is too long" }
        val host = url.substringAfter("://").substringBefore('/')
        require(host.isNotBlank()) { "Update URL host is missing" }
        require(!host.equals("localhost", ignoreCase = true) && host != "127.0.0.1") { "Update host is not allowed" }
        require(!url.contains("..")) { "Update URL contains path traversal" }
        require(SHA256.matches(expectedSha256)) { "A 64-character SHA-256 checksum is required" }
        if (currentVersionCode > 0 && targetVersionCode > 0) {
            require(targetVersionCode >= currentVersionCode) { "Update version is older than installed version" }
        }
    }
}

/** VPN, proxy and DNS-exposure safety checks for the active connection. */
object NetworkExposureChecker {
    enum class Level { SAFE, CAUTION, RISK }
    data class Result(val level: Level, val reason: String)

    fun evaluate(vpnActive: Boolean, proxyConfigured: Boolean, privateDnsActive: Boolean): Result {
        if (proxyConfigured) {
            return Result(Level.RISK, "A system proxy is configured; traffic may be intercepted.")
        }
        if (!vpnActive && !privateDnsActive) {
            return Result(Level.CAUTION, "No VPN or private DNS is active; DNS and traffic may be exposed.")
        }
        if (vpnActive && privateDnsActive) {
            return Result(Level.SAFE, "VPN and private DNS are active.")
        }
        if (vpnActive) {
            return Result(Level.SAFE, "VPN is active, but private DNS is not.")
        }
        return Result(Level.CAUTION, "Private DNS is active, but no VPN is in use.")
    }
}

/** DNS privacy helpers: only HTTPS DoH counts as private, and exports must be redacted. */
object DnsPrivacyPolicy {
    fun isPrivateTransport(dohUrl: String, dohEnabled: Boolean): Boolean =
        dohEnabled && dohUrl.startsWith("https://", ignoreCase = true)

    fun redactForExport(text: String): String = com.aistudio.netgate.selftest.SelfTestReport.redact(text)
}
