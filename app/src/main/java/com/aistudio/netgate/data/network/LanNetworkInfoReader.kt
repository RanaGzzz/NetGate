package com.aistudio.netgate.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address

/** What the active local network looks like, read from LinkProperties (no permissions needed). */
data class LanNetworkInfo(
    val localIp: String? = null,
    val prefixLength: Int = 0,
    val gatewayIp: String? = null,
    val transportLabel: String = "Offline",
    val isLocalNetwork: Boolean = false
)

object LanNetworkInfoReader {

    fun read(context: Context): LanNetworkInfo {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return LanNetworkInfo()

        // Prefer the physical Wi-Fi/Ethernet link so the scan still makes sense while a VPN owns
        // the default route.
        val networks = runCatching { manager.allNetworks.toList() }.getOrDefault(emptyList())
        val candidate = networks.firstOrNull { network ->
            val caps = manager.getNetworkCapabilities(network) ?: return@firstOrNull false
            (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } ?: manager.activeNetwork

        val caps = candidate?.let { manager.getNetworkCapabilities(it) }
        val linkProperties = candidate?.let { manager.getLinkProperties(it) }

        val localAddress = linkProperties?.linkAddresses?.firstOrNull { link ->
            link.address is Inet4Address && !link.address.isLoopbackAddress
        }
        val gateway = linkProperties?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway != null }
            ?.gateway?.hostAddress

        val label = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }

        return LanNetworkInfo(
            localIp = localAddress?.address?.hostAddress,
            prefixLength = localAddress?.prefixLength ?: 0,
            gatewayIp = gateway,
            transportLabel = label,
            isLocalNetwork = caps != null && (
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                )
        )
    }
}
