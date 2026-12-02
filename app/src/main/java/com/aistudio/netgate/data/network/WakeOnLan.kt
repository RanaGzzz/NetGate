package com.aistudio.netgate.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** A saved Wake-on-LAN target. Only the name, MAC and optional broadcast are stored. */
data class WolDevice(
    val id: String,
    val name: String,
    val mac: String,
    val broadcastAddress: String? = null,
    val port: Int = WolConfig.DEFAULT_PORT
) {
    val endpointLabel: String
        get() = "${broadcastAddress ?: WolConfig.DEFAULT_BROADCAST}:$port"
}

enum class WolField { NAME, MAC, BROADCAST, PORT }

sealed interface WolValidation {
    data class Valid(val device: WolDevice) : WolValidation
    data class Invalid(val field: WolField, val reason: String) : WolValidation
}

object WolConfig {

    const val DEFAULT_BROADCAST = "255.255.255.255"
    const val DEFAULT_PORT = 9
    const val MAX_NAME_LENGTH = 40

    private val HEX_ONLY = Regex("^[0-9a-f]{12}$")

    /**
     * Accepts `AA:BB:CC:DD:EE:FF`, `aa-bb-cc-dd-ee-ff`, `aabb.ccdd.eeff` and bare hex, returning the
     * canonical lowercase colon form, or null when the address is not 12 hex digits.
     */
    fun normalizeMac(raw: String): String? {
        val hex = raw.trim().lowercase().filter { it.isLetterOrDigit() }
        if (!HEX_ONLY.matches(hex)) return null
        return hex.chunked(2).joinToString(":")
    }

    fun macBytes(mac: String): ByteArray? {
        val hex = normalizeMac(mac)?.replace(":", "") ?: return null
        return ByteArray(6) { index ->
            hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    fun isPlausibleBroadcast(raw: String): Boolean {
        val value = raw.trim()
        if (value.isEmpty()) return false
        if (LanSubnets.ipv4ToLong(value) != null) return true
        // Something that is only digits and dots was meant as an IPv4 literal, so do not let it
        // through as a "hostname" (192.168.1.999 is a typo, not a DNS name).
        if (value.all { it.isDigit() || it == '.' }) return false
        // Hostname fallback: labels of letters/digits/hyphens, no spaces or URL syntax.
        if (value.length > 253 || value.any { it.isWhitespace() }) return false
        if ("://" in value || '/' in value) return false
        return value.split('.').all { label ->
            label.isNotEmpty() &&
                label.length <= 63 &&
                label.first().isLetterOrDigit() &&
                label.last().isLetterOrDigit() &&
                label.all { it.isLetterOrDigit() || it == '-' }
        }
    }

    /** Validates a form submission and returns either the device to save or the first bad field. */
    fun validate(
        id: String?,
        name: String,
        mac: String,
        broadcast: String,
        port: String,
        existing: List<WolDevice> = emptyList()
    ): WolValidation {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        if (cleanName.isEmpty()) {
            return WolValidation.Invalid(WolField.NAME, "Give this device a name.")
        }
        if (cleanName.length > MAX_NAME_LENGTH) {
            return WolValidation.Invalid(WolField.NAME, "Keep the name under $MAX_NAME_LENGTH characters.")
        }

        val normalizedMac = normalizeMac(mac)
        if (normalizedMac == null) {
            return WolValidation.Invalid(WolField.MAC, "Enter a MAC address like AA:BB:CC:DD:EE:FF.")
        }
        val duplicate = existing.firstOrNull { it.mac == normalizedMac && it.id != id }
        if (duplicate != null) {
            return WolValidation.Invalid(WolField.MAC, "\"${duplicate.name}\" already uses this MAC.")
        }

        val cleanBroadcast = broadcast.trim()
        if (cleanBroadcast.isNotEmpty() && !isPlausibleBroadcast(cleanBroadcast)) {
            return WolValidation.Invalid(
                WolField.BROADCAST,
                "Broadcast must be an IP address or hostname, or left empty."
            )
        }

        val parsedPort = port.trim().toIntOrNull()
            ?: return WolValidation.Invalid(WolField.PORT, "Port must be a number between 1 and 65535.")
        if (parsedPort !in 1..65535) {
            return WolValidation.Invalid(WolField.PORT, "Port must be a number between 1 and 65535.")
        }

        return WolValidation.Valid(
            WolDevice(
                id = id ?: java.util.UUID.randomUUID().toString(),
                name = cleanName,
                mac = normalizedMac,
                broadcastAddress = cleanBroadcast.ifBlank { null },
                port = parsedPort
            )
        )
    }
}

/** The 102-byte magic packet: six 0xFF bytes followed by the MAC repeated sixteen times. */
object MagicPacket {

    const val SIZE = 102

    fun build(mac: String): ByteArray? {
        val bytes = WolConfig.macBytes(mac) ?: return null
        val packet = ByteArray(SIZE)
        for (index in 0 until 6) packet[index] = 0xFF.toByte()
        for (repeat in 0 until 16) {
            bytes.copyInto(packet, destinationOffset = 6 + repeat * bytes.size)
        }
        return packet
    }
}

fun interface WolTransport {
    suspend fun send(packet: ByteArray, address: String, port: Int)
}

/** Sends the packet as a UDP broadcast; the socket is closed immediately afterwards. */
class UdpWolTransport : WolTransport {
    override suspend fun send(packet: ByteArray, address: String, port: Int) {
        withContext(Dispatchers.IO) {
            val target = InetAddress.getByName(address)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = SOCKET_TIMEOUT_MS
                socket.send(DatagramPacket(packet, packet.size, target, port))
            }
        }
    }

    private companion object {
        const val SOCKET_TIMEOUT_MS = 2_000
    }
}

data class WolSendResult(
    val success: Boolean,
    val deviceName: String,
    val address: String,
    val port: Int,
    val bytesSent: Int,
    val message: String,
    val elapsedMs: Long = 0L
)

/**
 * Validates the saved configuration, builds the magic packet and reports exactly what was attempted.
 * Nothing is retried automatically: one tap is one packet.
 */
class WakeOnLanSender(
    private val transport: WolTransport = UdpWolTransport(),
    private val nowMs: () -> Long = System::currentTimeMillis
) {

    suspend fun send(device: WolDevice): WolSendResult {
        val startedAt = nowMs()
        val packet = MagicPacket.build(device.mac)
            ?: return WolSendResult(
                success = false,
                deviceName = device.name,
                address = device.broadcastAddress ?: WolConfig.DEFAULT_BROADCAST,
                port = device.port,
                bytesSent = 0,
                message = "This device's MAC address is not valid, so no packet was sent.",
                elapsedMs = 0L
            )

        val address = device.broadcastAddress ?: WolConfig.DEFAULT_BROADCAST
        return try {
            transport.send(packet, address, device.port)
            WolSendResult(
                success = true,
                deviceName = device.name,
                address = address,
                port = device.port,
                bytesSent = packet.size,
                message = "Sent ${packet.size}-byte magic packet to ${device.name} via $address:${device.port}.",
                elapsedMs = (nowMs() - startedAt).coerceAtLeast(0L)
            )
        } catch (error: Throwable) {
            WolSendResult(
                success = false,
                deviceName = device.name,
                address = address,
                port = device.port,
                bytesSent = 0,
                message = "Could not send to $address:${device.port} — " +
                    (error.message ?: error.javaClass.simpleName) + ".",
                elapsedMs = (nowMs() - startedAt).coerceAtLeast(0L)
            )
        }
    }
}
