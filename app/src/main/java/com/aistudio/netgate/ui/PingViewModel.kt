package com.aistudio.netgate.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.network.PingResult
import com.aistudio.netgate.data.network.PingTarget
import com.aistudio.netgate.data.network.PingEngine
import com.aistudio.netgate.data.network.TracerouteFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PingUiState(
    val hostInput: String = "",
    val family: TracerouteFamily = TracerouteFamily.AUTO,
    val isRunning: Boolean = false,
    val inputError: String? = null,
    val result: PingResult? = null
)

class PingViewModel(
    private val engine: PingEngine = PingEngine()
) : ViewModel() {

    private val _state = MutableStateFlow(PingUiState())
    val state: StateFlow<PingUiState> = _state.asStateFlow()

    private var pingJob: Job? = null

    fun onHostChanged(value: String) {
        _state.update { it.copy(hostInput = value, inputError = null) }
    }

    fun onFamilySelected(family: TracerouteFamily) {
        _state.update { it.copy(family = family) }
    }

    fun ping() {
        if (pingJob?.isActive == true) return

        when (val target = PingEngine.parseTarget(_state.value.hostInput)) {
            is PingTarget.Invalid -> {
                _state.update { it.copy(inputError = target.reason, result = null, isRunning = false) }
            }

            is PingTarget.Valid -> {
                val family = _state.value.family
                _state.update {
                    it.copy(hostInput = target.host, inputError = null, result = null, isRunning = true)
                }
                pingJob = viewModelScope.launch {
                    val result = engine.ping(host = target.host, family = family)
                    _state.update { it.copy(isRunning = false, result = result) }
                }
            }
        }
    }

    fun cancel() {
        pingJob?.cancel()
        pingJob = null
        _state.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        pingJob?.cancel()
        super.onCleared()
    }
}
