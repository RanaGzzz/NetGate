package com.aistudio.netgate.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.network.BoundedDownloadLoader
import com.aistudio.netgate.data.network.BufferbloatEngine
import com.aistudio.netgate.data.network.BufferbloatPhase
import com.aistudio.netgate.data.network.BufferbloatResult
import com.aistudio.netgate.data.network.TcpLatencySampler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BufferbloatUiState(
    val isRunning: Boolean = false,
    val phase: BufferbloatPhase = BufferbloatPhase.IDLE,
    val completedSamples: Int = 0,
    val totalSamples: Int = 0,
    val result: BufferbloatResult? = null,
    val message: String? = null
)

class BufferbloatViewModel(
    private val sampler: TcpLatencySampler = TcpLatencySampler(),
    private val loader: BoundedDownloadLoader = BoundedDownloadLoader()
) : ViewModel() {

    private val engine = BufferbloatEngine(
        latencySample = { sampler.sample() },
        loader = { onBytes -> loader.load(onBytes) }
    )

    private val _state = MutableStateFlow(BufferbloatUiState())
    val state: StateFlow<BufferbloatUiState> = _state.asStateFlow()

    private var runJob: Job? = null

    fun start() {
        if (runJob?.isActive == true) return
        _state.value = BufferbloatUiState(isRunning = true, phase = BufferbloatPhase.IDLE_LATENCY)
        runJob = viewModelScope.launch {
            try {
                val result = engine.run(
                    onPhase = { phase -> _state.update { it.copy(phase = phase) } },
                    onProgress = { phase, done, total ->
                        val offset = if (phase == BufferbloatPhase.UNDER_LOAD) {
                            BufferbloatEngine.DEFAULT_IDLE_SAMPLES
                        } else {
                            0
                        }
                        _state.update {
                            it.copy(completedSamples = done + offset, totalSamples = total + offset)
                        }
                    }
                )
                _state.update {
                    it.copy(
                        isRunning = false,
                        phase = BufferbloatPhase.DONE,
                        result = result,
                        completedSamples = it.totalSamples
                    )
                }
            } catch (cancelled: CancellationException) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        phase = BufferbloatPhase.IDLE,
                        message = "Test stopped."
                    )
                }
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        phase = BufferbloatPhase.IDLE,
                        message = "Test failed: ${error.javaClass.simpleName}."
                    )
                }
            }
        }
    }

    fun cancel() {
        runJob?.cancel()
        runJob = null
    }

    override fun onCleared() {
        runJob?.cancel()
        super.onCleared()
    }
}
