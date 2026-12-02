package com.aistudio.netgate.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.network.DnsLookupEngine
import com.aistudio.netgate.data.network.DnsLookupResult
import com.aistudio.netgate.data.network.DnsLookupTarget
import com.aistudio.netgate.data.network.DnsLookupType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DnsLookupUiState(
    val hostInput: String = "",
    val type: DnsLookupType = DnsLookupType.A,
    val isRunning: Boolean = false,
    val inputError: String? = null,
    val result: DnsLookupResult? = null
)

/**
 * State holder for the DNS lookup tool.
 *
 * It owns the one running lookup so the screen can cancel it, and it keeps no history: nothing is
 * persisted or logged, and the last result lives only as long as the screen does.
 */
class DnsLookupViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(DnsLookupUiState())
    val state: StateFlow<DnsLookupUiState> = _state.asStateFlow()

    private val engine = DnsLookupEngine()
    private var lookupJob: Job? = null

    fun onHostChanged(value: String) {
        _state.update { it.copy(hostInput = value, inputError = null) }
    }

    fun onTypeSelected(type: DnsLookupType) {
        _state.update { it.copy(type = type) }
    }

    fun lookup(preferences: FirewallPreferencesState) {
        if (lookupJob?.isActive == true) return

        when (val target = DnsLookupEngine.parseTarget(_state.value.hostInput)) {
            is DnsLookupTarget.Invalid -> {
                _state.update { it.copy(inputError = target.reason, result = null, isRunning = false) }
            }

            is DnsLookupTarget.Host -> {
                val type = _state.value.type
                _state.update {
                    it.copy(hostInput = target.name, inputError = null, result = null, isRunning = true)
                }
                lookupJob = viewModelScope.launch {
                    val result = engine.lookup(
                        host = target.name,
                        type = type,
                        context = DnsLookupEngine.contextFor(preferences)
                    )
                    _state.update { it.copy(isRunning = false, result = result) }
                }
            }
        }
    }

    /** Cancels the running lookup; the next tap starts a fresh one. */
    fun cancel() {
        lookupJob?.cancel()
        lookupJob = null
        _state.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        lookupJob?.cancel()
        super.onCleared()
    }
}
