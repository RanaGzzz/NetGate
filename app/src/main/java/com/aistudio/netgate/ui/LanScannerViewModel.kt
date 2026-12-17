package com.aistudio.netgate.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.network.AndroidLanProbe
import com.aistudio.netgate.data.network.LanArpTable
import com.aistudio.netgate.data.network.LanNetworkInfo
import com.aistudio.netgate.data.network.LanNetworkInfoReader
import com.aistudio.netgate.data.network.LanScanResult
import com.aistudio.netgate.data.network.LanScannerEngine
import com.aistudio.netgate.data.network.LanSubnets
import com.aistudio.netgate.data.network.LocalNetworkPermission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LanScannerUiState(
    val network: LanNetworkInfo = LanNetworkInfo(),
    val isScanning: Boolean = false,
    val scannedHosts: Int = 0,
    val totalHosts: Int = 0,
    val result: LanScanResult? = null,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false
)

/**
 * User-initiated LAN discovery. No timer, no observer: the engine only runs while [scan] is active
 * and is cancelled with the screen.
 */
class LanScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = LanScannerEngine(
        probe = { ip -> AndroidLanProbe.probe(ip) },
        neighborTable = { LanArpTable.read() },
        hostnameLookup = { ip -> AndroidLanProbe.hostname(ip) }
    )

    private val _state = MutableStateFlow(
        LanScannerUiState(network = LanNetworkInfoReader.read(application))
    )
    val state: StateFlow<LanScannerUiState> = _state.asStateFlow()

    private var scanJob: Job? = null

    fun refreshNetworkInfo() {
        _state.update { it.copy(network = LanNetworkInfoReader.read(getApplication())) }
    }

    fun scan() {
        if (scanJob?.isActive == true) return
        val app = getApplication<Application>()
        val network = LanNetworkInfoReader.read(app)

        if (!network.isLocalNetwork || network.localIp == null) {
            _state.value = LanScannerUiState(
                network = network,
                statusMessage = "Connect to Wi-Fi or Ethernet to scan a local network.",
                statusIsError = true
            )
            return
        }
        if (LocalNetworkPermission.isRequired() && !LocalNetworkPermission.isGranted(app)) {
            _state.value = LanScannerUiState(
                network = network,
                statusMessage = "Allow nearby-device access in Settings so the scan can reach devices on Android 17+.",
                statusIsError = true
            )
            return
        }
        val target = LanSubnets.targetFor(network.localIp, network.prefixLength, network.gatewayIp)
        if (target == null || target.hosts.isEmpty()) {
            _state.value = LanScannerUiState(
                network = network,
                statusMessage = "This network has no scannable addresses.",
                statusIsError = true
            )
            return
        }

        _state.value = LanScannerUiState(
            network = network,
            isScanning = true,
            totalHosts = target.hosts.size
        )

        scanJob = viewModelScope.launch {
            try {
                val result = engine.scan(target) { done, total ->
                    _state.update { it.copy(scannedHosts = done, totalHosts = total) }
                }
                _state.update {
                    it.copy(
                        isScanning = false,
                        scannedHosts = result.probedHosts,
                        result = result
                    )
                }
            } catch (cancelled: CancellationException) {
                _state.update {
                    it.copy(isScanning = false, statusMessage = "Scan stopped.", statusIsError = false)
                }
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        isScanning = false,
                        statusMessage = "Scan failed: ${error.javaClass.simpleName}.",
                        statusIsError = true
                    )
                }
            }
        }
    }

    fun cancel() {
        scanJob?.cancel()
        scanJob = null
    }

    override fun onCleared() {
        scanJob?.cancel()
        super.onCleared()
    }
}
