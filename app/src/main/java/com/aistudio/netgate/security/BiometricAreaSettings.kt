package com.aistudio.netgate.security

import android.content.Context

object BiometricAreaSettings {
    private const val PREFS = "netgate_biometric_areas"
    private val defaults = mapOf(
        "settings_import" to true,
        "backup_export" to true,
        "backup_import" to true,
        "security_audit" to false
    )

    fun init(context: Context) {
        // Ensure defaults exist without overwriting user choices.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for ((key, value) in defaults) {
            if (!prefs.contains(key)) editor.putBoolean(key, value)
        }
        editor.apply()
    }

    fun isProtected(context: Context, area: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(area, defaults[area] ?: false)

    fun setProtected(context: Context, area: String, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(area, value).apply()
    }

    fun allAreas(): List<String> = defaults.keys.toList()
}
