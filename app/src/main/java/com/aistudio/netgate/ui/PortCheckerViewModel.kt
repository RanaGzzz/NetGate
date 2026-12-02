package com.aistudio.netgate.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.network.PortCheckResult
import com.aistudio.netgate.data.network.PortCheckTarget
import com.aistudio.netgate.data.network.PortCheckerEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PortCheckerUiState(
    val hostInput: String = "",
    val portInput: String = "443",
    val isRunning: Boolean = false,
    val inputError: String? = null,
    val result: PortCheckResult? = null
)

class PortCheckerViewModel(
    private val engine: PortCheckerEngine = PortCheckerEngine()
) : ViewModel() {

    private val _state = MutableStateFlow(PortCheckerUiState())
    val state: StateFlow<PortCheckerUiState> = _state.asStateFlow()

    private var checkJob: Job? = null

    fun onHostChanged(value: String) {
        _state.update { it.copy(hostInput = value, inputError = null) }
    }

    fun onPortChanged(value: String) {
        _state.update { it.copy(portInput = value, inputError = null) }
    }

    fun check() {
        if (checkJob?.isActive == true) return

        when (val target = PortCheckerEngine.parseTarget(_state.value.hostInput, _state.value.portInput)) {
            is PortCheckTarget.Invalid -> {
                _state.update { it.copy(inputError = target.reason, result = null, isRunning = false) }
            }

            is PortCheckTarget.Valid -> {
                _state.update {
                    it.copy(hostInput = target.host, portInput = target.port.toString(), inputError = null, result = null, isRunning = true)
                }
                checkJob = viewModelScope.launch {
                    val result = engine.check(host = target.host, port = target.port)
                    _state.update { it.copy(isRunning = false, result = result) }
                }
            }
        }
    }

    fun cancel() {
        checkJob?.cancel()
        checkJob = null
        _state.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        checkJob?.cancel()
        super.onCleared()
    }
}
