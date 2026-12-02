package com.aistudio.netgate.data.network

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Kernel neighbour table access.
 *
 * Android 10+ hides `/proc/net/arp` behind SELinux, so `ip neigh` is tried first and both parsers
 * are pure functions (and unit tested). An empty map simply means the OS did not expose MACs, which
 * the UI explains instead of guessing addresses.
 */
object LanArpTable {

    private val MAC_PATTERN = Regex("^([0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}$")

    fun read(): Map<String, String> {
        for (command in listOf(arrayOf("ip", "neigh", "show"), arrayOf("cat", "/proc/net/arp"))) {
            val output = runCatching {
                val process = ProcessBuilder(*command).redirectErrorStream(true).start()
                val text = process.inputStream.bufferedReader().use { it.readText() }
                process.waitFor()
                text
            }.getOrNull() ?: continue
            val parsed = if (command[0] == "ip") parseIpNeigh(output) else parseProcNetArp(output)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyMap()
    }

    /** Parses `ip neigh show` output, keeping only usable IPv4 entries with a lladdr. */
    fun parseIpNeigh(output: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        output.lineSequence().forEach { line ->
            val tokens = line.trim().split(Regex("\\s+"))
            val ip = tokens.firstOrNull()?.takeIf { LanSubnets.ipv4ToLong(it) != null } ?: return@forEach
            val lladdrIndex = tokens.indexOf("lladdr")
            val mac = tokens.getOrNull(lladdrIndex + 1)?.takeIf { MAC_PATTERN.matches(it) }
                ?: return@forEach
            val state = tokens.lastOrNull()?.uppercase().orEmpty()
            if (state == "FAILED" || state == "INCOMPLETE") return@forEach
            result[ip] = mac.lowercase()
        }
        return result
    }

    /** Parses the legacy `/proc/net/arp` table: IP, HW type, Flags, HW address, Mask, Device. */
    fun parseProcNetArp(output: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        output.lineSequence().drop(1).forEach { line ->
            val tokens = line.trim().split(Regex("\\s+"))
            val ip = tokens.getOrNull(0)?.takeIf { LanSubnets.ipv4ToLong(it) != null } ?: return@forEach
            // Flag 0x2 = ATF_COM: a complete, usable entry.
            val flags = tokens.getOrNull(2) ?: return@forEach
            val flagBits = flags.removePrefix("0x").removePrefix("0X").toIntOrNull(16)
            if (flagBits == null || flagBits and 0x2 == 0) return@forEach
            val mac = tokens.getOrNull(3)?.takeIf { MAC_PATTERN.matches(it) } ?: return@forEach
            result[ip] = mac.lowercase()
        }
        return result
    }
}

/**
 * Reachability probe for hosts that do not run a ping responder.
 *
 * A raw ICMP socket needs root on Android, so `InetAddress.isReachable` is only a fast path; the
 * real check is a short TCP connect to the ports home routers and devices commonly expose. Both
 * steps are deadline-bounded so a scan stays predictable.
 */
object AndroidLanProbe {

    private val TCP_PORTS = intArrayOf(443, 80)
    private const val ICMP_TIMEOUT_MS = 250
    private const val TCP_TIMEOUT_MS = 180

    fun probe(ip: String): String? {
        val address = runCatching { InetAddress.getByName(ip) }.getOrNull() ?: return null
        if (runCatching { address.isReachable(ICMP_TIMEOUT_MS) }.getOrDefault(false)) return "ICMP"
        for (port in TCP_PORTS) {
            val open = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(address, port), TCP_TIMEOUT_MS)
                    true
                }
            }.getOrDefault(false)
            if (open) return "TCP $port"
        }
        return null
    }

    fun hostname(ip: String): String? {
        val address = runCatching { InetAddress.getByName(ip) }.getOrNull() ?: return null
        val name = runCatching { address.canonicalHostName }.getOrNull() ?: return null
        return name.takeIf { it.isNotBlank() && it != ip }
    }
}
