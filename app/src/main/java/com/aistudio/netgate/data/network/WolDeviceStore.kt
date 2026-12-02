package com.aistudio.netgate.data.network

import android.content.Context

/**
 * Plain-text persistable encoding for the Wake-on-LAN device list.
 *
 * One device per line, fields separated by `|` and escaped so a name can contain any character.
 * The codec is deliberately dependency-free so it can be unit tested without Android.
 */
object WolDeviceCodec {

    private const val FIELD_SEPARATOR = '|'
    private const val FIELD_COUNT = 5

    fun encode(devices: List<WolDevice>): String = devices.joinToString("\n") { device ->
        listOf(
            escape(device.id),
            escape(device.name),
            device.mac,
            escape(device.broadcastAddress.orEmpty()),
            device.port.toString()
        ).joinToString(FIELD_SEPARATOR.toString())
    }

    fun decode(raw: String?): List<WolDevice> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val fields = splitEscaped(line)
            if (fields.size != FIELD_COUNT) return@mapNotNull null
            val mac = WolConfig.normalizeMac(fields[2]) ?: return@mapNotNull null
            val port = fields[4].toIntOrNull()?.takeIf { it in 1..65535 } ?: WolConfig.DEFAULT_PORT
            val id = unescape(fields[0]).ifBlank { mac }
            WolDevice(
                id = id,
                name = unescape(fields[1]).ifBlank { mac },
                mac = mac,
                broadcastAddress = unescape(fields[3]).ifBlank { null },
                port = port
            )
        }.distinctBy { it.id }.toList()
    }

    private fun escape(value: String): String = buildString {
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                FIELD_SEPARATOR -> append("\\|")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(char)
            }
        }
    }

    private fun unescape(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\\' && index + 1 < value.length) {
                when (val next = value[index + 1]) {
                    'n' -> append('\n')
                    'r' -> append('\r')
                    '\\' -> append('\\')
                    FIELD_SEPARATOR -> append(FIELD_SEPARATOR)
                    else -> append(next)
                }
                index += 2
            } else {
                append(char)
                index++
            }
        }
    }

    private fun splitEscaped(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '\\' && index + 1 < line.length -> {
                    current.append(char).append(line[index + 1])
                    index += 2
                }
                char == FIELD_SEPARATOR -> {
                    fields += current.toString()
                    current.clear()
                    index++
                }
                else -> {
                    current.append(char)
                    index++
                }
            }
        }
        fields += current.toString()
        return fields
    }
}

/** Small SharedPreferences store for the user's saved Wake-on-LAN devices. */
class WolDeviceStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<WolDevice> = WolDeviceCodec.decode(prefs.getString(KEY_DEVICES, null))

    fun save(devices: List<WolDevice>) {
        prefs.edit().putString(KEY_DEVICES, WolDeviceCodec.encode(devices)).apply()
    }

    private companion object {
        const val PREFS_NAME = "netgate_wol_devices"
        const val KEY_DEVICES = "key_wol_devices"
    }
}
