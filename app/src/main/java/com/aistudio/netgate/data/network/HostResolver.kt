package com.aistudio.netgate.data.network

import com.aistudio.netgate.service.AdBlockFilterEngine
import java.net.InetAddress

/**
 * Resolves targets for the ping, traceroute and port-check tools.
 *
 * While NetGate's tunnel is up, the app process can see the tunnel's DNS server through
 * LinkProperties; queries to it from outside the tunnel return nothing, which made the tools report
 * "could not resolve" even though every other app had working DNS.
 *
 * The normal system resolver is tried first because it is fastest and correct on a plain network.
 * When it yields nothing, the name is resolved over the app's own DoH client against 1.1.1.1 —
 * an IP literal, so the fallback itself never needs name resolution.
 */
class HostResolver(
    private val systemLookup: (String) -> List<InetAddress> = { host ->
        InetAddress.getAllByName(host).toList()
    },
    private val dohLookup: (String) -> List<String> = { host ->
        AdBlockFilterEngine.resolveViaDoh(host)
    }
) {

    fun resolve(host: String): List<InetAddress> {
        val literal = ipLiteral(host)
        if (literal != null) return listOf(literal)

        val direct = runCatching { systemLookup(host) }.getOrDefault(emptyList())
        if (direct.isNotEmpty()) return direct

        return runCatching { dohLookup(host) }.getOrDefault(emptyList())
            .mapNotNull { answer -> ipLiteral(answer.trim()) }
            .distinctBy { it.hostAddress }
    }

    private fun ipLiteral(value: String): InetAddress? {
        val looksLikeIp = ':' in value || value.split('.').let { parts ->
            parts.size == 4 && parts.all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }
        }
        if (!looksLikeIp) return null
        return runCatching { InetAddress.getByName(value) }.getOrNull()
    }
}
