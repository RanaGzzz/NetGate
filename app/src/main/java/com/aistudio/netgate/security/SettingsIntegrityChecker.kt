package com.aistudio.netgate.security

import org.json.JSONObject

object SettingsIntegrityChecker {
    private val knownKeys = setOf(
        "format", "schemaVersion", "exportedAt", "appRules",
        "websiteRules", "adFilterLists", "preferences"
    )

    private fun canonical(raw: String): String {
        val root = JSONObject(raw.trim())
        val out = JSONObject()
        for (key in knownKeys) {
            if (root.has(key)) out.put(key, root.get(key))
        }
        return out.toString()
    }

    fun compute(canonicalJson: String): String {
        // Accept either a canonical fragment or a full export; normalize to known keys.
        val normalized = runCatching { canonical(canonicalJson) }.getOrDefault(canonicalJson)
        return java.security.MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    fun verify(fullJson: String): Boolean = runCatching {
        val root = JSONObject(fullJson.trim())
        val provided = root.optString("integrity", "")
        if (provided.isBlank()) return true
        val computed = compute(fullJson)
        computed.equals(provided, ignoreCase = true)
    }.getOrDefault(false)
}
