package com.aistudio.netgate.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.network.CaptivePortalCheckPolicy
import com.aistudio.netgate.data.network.CaptivePortalDetector
import com.aistudio.netgate.data.network.CaptivePortalResult
import com.aistudio.netgate.data.network.OsValidation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil

data class CaptivePortalUiState(
    val networkLabel: String = "Unknown network",
    val osValidation: OsValidation = OsValidation.UNKNOWN,
    val isChecking: Boolean = false,
    val result: CaptivePortalResult? = null,
    val message: String? = null
)

/**
 * Captive portal checks happen only on an explicit tap and are throttled per network, so a user
 * cannot accidentally hammer the probe endpoint.
 */
class CaptivePortalViewModel(application: Application) : AndroidViewModel(application) {

    private val detector = CaptivePortalDetector(
        osValidation = { readOsValidation() },
        networkLabel = { readNetworkLabel() }
    )

    private val _state = MutableStateFlow(
        CaptivePortalUiState(
            networkLabel = readNetworkLabel(),
            osValidation = readOsValidation()
        )
    )
    val state: StateFlow<CaptivePortalUiState> = _state.asStateFlow()

    private var checkJob: Job? = null
    private var lastCheckedAtMs = 0L
    private var lastNetworkKey: String? = null

    fun refreshNetworkInfo() {
        _state.update {
            it.copy(networkLabel = readNetworkLabel(), osValidation = readOsValidation())
        }
    }

    fun check(force: Boolean = false) {
        if (checkJob?.isActive == true) return
        val now = System.currentTimeMillis()
        val key = readNetworkKey()

        if (!CaptivePortalCheckPolicy.shouldCheck(now, lastCheckedAtMs, lastNetworkKey, key, force)) {
            val remainingSeconds = ceil(
                (CaptivePortalCheckPolicy.MIN_INTERVAL_MS - (now - lastCheckedAtMs))
                    .coerceAtLeast(0L) / 1000.0
            ).toInt()
            _state.update {
                it.copy(message = "Checked moments ago on this network. Try again in ${remainingSeconds}s.")
            }
            return
        }

        lastCheckedAtMs = now
        lastNetworkKey = key
        _state.update { it.copy(isChecking = true, message = null) }

        checkJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { detector.check() }
                _state.update {
                    it.copy(
                        isChecking = false,
                        result = result,
                        networkLabel = readNetworkLabel(),
                        osValidation = readOsValidation()
                    )
                }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(isChecking = false) }
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        isChecking = false,
                        message = "Portal check failed: ${error.javaClass.simpleName}."
                    )
                }
            }
        }
    }

    private fun connectivityManager(): ConnectivityManager? =
        getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private fun activeCapabilities(): NetworkCapabilities? {
        val manager = connectivityManager() ?: return null
        val network = manager.activeNetwork ?: return null
        return manager.getNetworkCapabilities(network)
    }

    private fun readOsValidation(): OsValidation {
        val capabilities = activeCapabilities() ?: return OsValidation.UNKNOWN
        return when {
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) ->
                OsValidation.CAPTIVE_PORTAL
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ->
                OsValidation.VALIDATED
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ->
                OsValidation.UNVALIDATED
            else -> OsValidation.UNKNOWN
        }
    }

    private fun readNetworkLabel(): String {
        val capabilities = activeCapabilities() ?: return "Offline"
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            else -> "Other"
        }
    }

    private fun readNetworkKey(): String {
        val manager = connectivityManager() ?: return "offline"
        val network = manager.activeNetwork ?: return "offline"
        return "$network:${readNetworkLabel()}"
    }

    override fun onCleared() {
        checkJob?.cancel()
        super.onCleared()
    }
}
