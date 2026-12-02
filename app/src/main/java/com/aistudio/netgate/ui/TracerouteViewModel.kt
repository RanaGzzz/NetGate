package com.aistudio.netgate.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.network.TracerouteEngine
import com.aistudio.netgate.data.network.TracerouteFamily
import com.aistudio.netgate.data.network.TracerouteResult
import com.aistudio.netgate.data.network.TracerouteTarget
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TracerouteUiState(
    val hostInput: String = "",
    val family: TracerouteFamily = TracerouteFamily.AUTO,
    val isRunning: Boolean = false,
    val inputError: String? = null,
    val result: TracerouteResult? = null
)

/**
 * State holder for the traceroute tool.
 *
 * @param engine injected so tests can drive the state machine without opening an ICMP socket.
 */
class TracerouteViewModel(
    private val engine: TracerouteEngine = TracerouteEngine()
) : ViewModel() {

    private val _state = MutableStateFlow(TracerouteUiState())
    val state: StateFlow<TracerouteUiState> = _state.asStateFlow()

    private var traceJob: Job? = null

    fun onHostChanged(value: String) {
        _state.update { it.copy(hostInput = value, inputError = null) }
    }

    fun onFamilySelected(family: TracerouteFamily) {
        _state.update { it.copy(family = family) }
    }

    fun trace() {
        if (traceJob?.isActive == true) return

        when (val target = TracerouteEngine.parseTarget(_state.value.hostInput)) {
            is TracerouteTarget.Invalid -> {
                _state.update { it.copy(inputError = target.reason, result = null) }
            }

            is TracerouteTarget.Valid -> {
                val family = _state.value.family
                _state.update {
                    it.copy(hostInput = target.host, inputError = null, result = null, isRunning = true)
                }
                traceJob = viewModelScope.launch {
                    val result = engine.trace(host = target.host, family = family)
                    _state.update { it.copy(isRunning = false, result = result) }
                }
            }
        }
    }

    /** Cancels the running trace and closes its socket; the next tap starts a fresh one. */
    fun cancel() {
        traceJob?.cancel()
        traceJob = null
        _state.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        traceJob?.cancel()
        super.onCleared()
    }
}
