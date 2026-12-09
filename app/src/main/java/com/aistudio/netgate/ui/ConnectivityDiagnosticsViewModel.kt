package com.aistudio.netgate.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import com.aistudio.netgate.data.network.ConnectivityDiagnosticsEngine
import com.aistudio.netgate.data.network.ConnectivityDiagnosticsResult
import com.aistudio.netgate.data.repository.FirewallRepository
import com.aistudio.netgate.service.VpnRuntimeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.net.NetworkInterface

data class ConnectivityDiagnosticsUiState(
    val isRunning: Boolean = false,
    val result: com.aistudio.netgate.data.network.ConnectivityDiagnosticsResult? = null
)

class ConnectivityDiagnosticsViewModel(application: Application) : AndroidViewModel(application) {

    private val engine: ConnectivityDiagnosticsEngine = ConnectivityDiagnosticsEngine(
        gatewayAddress = { gateway() },
        dnsServers = { dnsServers() },
        hasIpv4 = { hasIp(family = 4) },
        hasIpv6 = { hasIp(family = 6) },
        isVpnActive = { isVpnActive() }
    )

    private val _state = MutableStateFlow(ConnectivityDiagnosticsUiState())
    val state: StateFlow<ConnectivityDiagnosticsUiState> = _state.asStateFlow()

    fun run() {
        if (_state.value.isRunning) return
        _state.value = ConnectivityDiagnosticsUiState(isRunning = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { engine.run() }
            _state.value = ConnectivityDiagnosticsUiState(isRunning = false, result = result)
        }
    }

    private fun gateway(): String? {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net = cm?.activeNetwork ?: return null
        val lp: LinkProperties = cm.getLinkProperties(net) ?: return null
        val gateway = lp.routes.firstOrNull { it.isDefaultRoute && it.gateway != null }?.gateway?.hostAddress
        return ConnectivityDiagnosticsEngine.scopeLinkLocalGateway(gateway, lp.interfaceName)
    }

    private fun dnsServers(): List<String> {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net = cm?.activeNetwork ?: return emptyList()
        val lp: LinkProperties = cm.getLinkProperties(net) ?: return emptyList()
        return lp.dnsServers.mapNotNull { it.hostAddress }.distinct()
    }

    private fun hasIp(family: Int): Boolean {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()?.any { iface ->
                iface.inetAddresses?.toList()?.any { addr ->
                    if (family == 4) addr is java.net.Inet4Address && !addr.isLoopbackAddress
                    else addr is java.net.Inet6Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress
                } == true
            } == true
        }.getOrDefault(false)
    }

    private fun isVpnActive(): Boolean {
        return runCatching {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val net = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }.getOrDefault(false)
    }
}
