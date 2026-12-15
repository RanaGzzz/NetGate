package com.aistudio.netgate.data.local

import org.json.JSONArray
import org.json.JSONException
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/**
 * Converts a [Preferences] snapshot into type-tagged string pairs and back, so the whole
 * DataStore can travel inside an encrypted backup without listing every key by hand.
 *
 * Tag prefixes: b=boolean, i=int, l=long, f=float, s=string, ss=string set.
 *
 * String sets are encoded as a JSON array so member values cannot collide with the former
 * unit-separator delimiter. Legacy backups that used the separator form are still decoded.
 */
object DataStoreBackupCodec {

    private const val SET_SEPARATOR = '\u0001'

    fun encode(preferences: Preferences): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for ((key, value) in preferences.asMap()) {
            val encoded = when (value) {
                is Boolean -> "b:$value"
                is Int -> "i:$value"
                is Long -> "l:$value"
                is Float -> if (value.isFinite()) "f:$value" else null
                is String -> "s:$value"
                is Set<*> -> {
                    val strings = value.filterIsInstance<String>()
                    if (strings.size != value.size) null
                    else "ss:" + JSONArray(strings).toString()
                }
                else -> null
            }
            if (encoded != null) out[key.name] = encoded
        }
        return out
    }

    fun apply(target: MutablePreferences, encoded: Map<String, String>) {
        for ((name, raw) in encoded) {
            if (name.isBlank()) throw IllegalArgumentException("Blank preference name")
            if (raw.length < 2) throw IllegalArgumentException("Invalid preference value: $name")
            when {
                raw.startsWith("b:") -> {
                    val parsed = raw.substring(2)
                    if (parsed != "true" && parsed != "false") {
                        throw IllegalArgumentException("Invalid boolean preference value: $name")
                    }
                    target[booleanPreferencesKey(name)] = parsed.toBoolean()
                }
                raw.startsWith("i:") -> {
                    val intValue = raw.substring(2).toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid integer preference value: $name")
                    target[intPreferencesKey(name)] = intValue
                }
                raw.startsWith("l:") -> {
                    val longValue = raw.substring(2).toLongOrNull()
                        ?: throw IllegalArgumentException("Invalid long preference value: $name")
                    target[longPreferencesKey(name)] = longValue
                }
                raw.startsWith("f:") -> {
                    val floatValue = raw.substring(2).toFloatOrNull()
                        ?: throw IllegalArgumentException("Invalid float preference value: $name")
                    require(floatValue.isFinite()) { "Invalid float preference value: $name" }
                    target[floatPreferencesKey(name)] = floatValue
                }
                raw.startsWith("ss:") -> {
                    val payload = raw.substring(3)
                    val values = if (payload.startsWith("[")) {
                        try {
                            val array = JSONArray(payload)
                            (0 until array.length()).map { array.getString(it) }.toSet()
                        } catch (error: JSONException) {
                            throw IllegalArgumentException("Invalid string-set preference value: $name", error)
                        }
                    } else {
                        payload.split(SET_SEPARATOR)
                            .filter { it.isNotEmpty() }
                            .toSet()
                    }
                    target[stringSetPreferencesKey(name)] = values
                }
                raw.startsWith("s:") ->
                    target[stringPreferencesKey(name)] = raw.substring(2)
                else ->
                    throw IllegalArgumentException("Unsupported preference value type: $name")
            }
        }
    }
}