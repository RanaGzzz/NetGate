package com.aistudio.netgate.data.network

import java.net.InetAddress

data class ConnectivityCheck(
    val name: String,
    val passed: Boolean,
    val detail: String
)

data class ConnectivityDiagnosticsResult(
    val checks: List<ConnectivityCheck>,
    val ranAtMs: Long = System.currentTimeMillis()
) {
    val allPassed: Boolean get() = checks.isNotEmpty() && checks.all { it.passed }
}

class ConnectivityDiagnosticsEngine(
    private val gatewayAddress: () -> String? = { null },
    private val dnsServers: () -> List<String> = { emptyList() },
    private val hasIpv4: () -> Boolean = { false },
    private val hasIpv6: () -> Boolean = { false },
    private val isVpnActive: () -> Boolean = { false },
    private val gatewayReachable: (String) -> Boolean = { host ->
        runCatching { InetAddress.getByName(host).isReachable(2000) }.getOrDefault(false)
    },
    private val resolveHost: (String) -> Boolean = { host ->
        runCatching { InetAddress.getAllByName(host).isNotEmpty() }.getOrDefault(false)
    },
    private val httpCheck: () -> Boolean = {
        runCatching {
            val conn = java.net.URL("http://connectivitycheck.gstatic.com/generate_204").openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.requestMethod = "HEAD"
            val code = conn.responseCode
            conn.disconnect()
            code == 204
        }.getOrDefault(false)
    },
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    fun run(): ConnectivityDiagnosticsResult {
        val checks = mutableListOf<ConnectivityCheck>()

        // IPv4 / IPv6
        checks += ConnectivityCheck(
            name = "IPv4 connectivity",
            passed = hasIpv4(),
            detail = if (hasIpv4()) "IPv4 address assigned" else "No IPv4 address"
        )
        checks += ConnectivityCheck(
            name = "IPv6 connectivity",
            passed = hasIpv6(),
            detail = if (hasIpv6()) "IPv6 address assigned" else "No IPv6 address"
        )

        // Gateway
        val gw = gatewayAddress()
        if (gw.isNullOrBlank()) {
            checks += ConnectivityCheck("Gateway", false, "No gateway detected")
        } else {
            val reachable = gatewayReachable(gw)
            checks += ConnectivityCheck(
                "Gateway",
                reachable,
                if (reachable) "$gw reachable" else "$gw not reachable"
            )
        }

        // DNS
        val dns = dnsServers()
        if (dns.isEmpty()) {
            checks += ConnectivityCheck("DNS resolution", false, "No DNS servers configured")
        } else {
            val resolved = resolveHost("example.com")
            checks += ConnectivityCheck(
                "DNS resolution",
                resolved,
                if (resolved) "example.com resolved via ${dns.first()}" else "Failed to resolve example.com"
            )
        }

        // Internet
        val internet = httpCheck()
        checks += ConnectivityCheck(
            "Internet access",
            internet,
            if (internet) "Online" else "No internet access"
        )

        // VPN
        val vpn = isVpnActive()
        checks += ConnectivityCheck(
            "VPN status",
            true,
            if (vpn) "VPN active" else "No VPN active"
        )

        return ConnectivityDiagnosticsResult(checks = checks, ranAtMs = nowMs())
    }

    companion object {
        /**
         * Link-local IPv6 gateways (fe80::/10) are only reachable when the address carries the
         * scope id of the interface it belongs to (e.g. "fe80::1%wlan0"). Plain host addresses
         * returned by [java.net.LinkProperties] often omit it, so append it when missing.
         */
        fun scopeLinkLocalGateway(host: String?, interfaceName: String?): String? {
            if (host.isNullOrBlank()) return host
            if (host.contains('%')) return host
            if (!host.startsWith("fe80:", ignoreCase = true)) return host
            if (interfaceName.isNullOrBlank()) return host
            return "$host%$interfaceName"
        }
    }
}
