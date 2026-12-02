package com.aistudio.netgate.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.netgate.data.network.WakeOnLanSender
import com.aistudio.netgate.data.network.WolConfig
import com.aistudio.netgate.data.network.WolDevice
import com.aistudio.netgate.data.network.WolDeviceStore
import com.aistudio.netgate.data.network.WolSendResult
import com.aistudio.netgate.data.network.WolValidation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WolDraft(
    val name: String = "",
    val mac: String = "",
    val broadcast: String = "",
    val port: String = WolConfig.DEFAULT_PORT.toString()
)

data class WakeOnLanUiState(
    val devices: List<WolDevice> = emptyList(),
    val draft: WolDraft = WolDraft(),
    val editingId: String? = null,
    val fieldError: String? = null,
    val sendingDeviceId: String? = null,
    val result: WolSendResult? = null
)

class WakeOnLanViewModel(application: Application) : AndroidViewModel(application) {

    private val store = WolDeviceStore(application)
    private val sender = WakeOnLanSender()

    private val _state = MutableStateFlow(WakeOnLanUiState(devices = store.load()))
    val state: StateFlow<WakeOnLanUiState> = _state.asStateFlow()

    private var sendJob: Job? = null

    fun onNameChanged(value: String) = updateDraft { it.copy(name = value) }
    fun onMacChanged(value: String) = updateDraft { it.copy(mac = value) }
    fun onBroadcastChanged(value: String) = updateDraft { it.copy(broadcast = value) }
    fun onPortChanged(value: String) = updateDraft { it.copy(port = value.filter { char -> char.isDigit() }) }

    /** Validates the current draft and saves it, returning false when a field needs attention. */
    fun saveDraft(): Boolean {
        val current = _state.value
        return when (
            val validation = WolConfig.validate(
                id = current.editingId,
                name = current.draft.name,
                mac = current.draft.mac,
                broadcast = current.draft.broadcast,
                port = current.draft.port,
                existing = current.devices
            )
        ) {
            is WolValidation.Invalid -> {
                _state.update { it.copy(fieldError = validation.reason) }
                false
            }

            is WolValidation.Valid -> {
                val updated = current.devices
                    .filterNot { it.id == validation.device.id }
                    .plus(validation.device)
                    .sortedBy { it.name.lowercase() }
                store.save(updated)
                _state.update {
                    it.copy(
                        devices = updated,
                        draft = WolDraft(),
                        editingId = null,
                        fieldError = null
                    )
                }
                true
            }
        }
    }

    fun editDevice(device: WolDevice) {
        _state.update {
            it.copy(
                editingId = device.id,
                draft = WolDraft(
                    name = device.name,
                    mac = device.mac,
                    broadcast = device.broadcastAddress.orEmpty(),
                    port = device.port.toString()
                ),
                fieldError = null
            )
        }
    }

    fun cancelEdit() {
        _state.update { it.copy(editingId = null, draft = WolDraft(), fieldError = null) }
    }

    fun deleteDevice(device: WolDevice) {
        val updated = _state.value.devices.filterNot { it.id == device.id }
        store.save(updated)
        _state.update {
            it.copy(
                devices = updated,
                editingId = if (it.editingId == device.id) null else it.editingId,
                draft = if (it.editingId == device.id) WolDraft() else it.draft
            )
        }
    }

    fun send(device: WolDevice) {
        if (sendJob?.isActive == true) return
        _state.update { it.copy(sendingDeviceId = device.id, result = null) }
        sendJob = viewModelScope.launch {
            try {
                val result = sender.send(device)
                _state.update { it.copy(sendingDeviceId = null, result = result) }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(sendingDeviceId = null) }
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        sendingDeviceId = null,
                        result = WolSendResult(
                            success = false,
                            deviceName = device.name,
                            address = device.broadcastAddress ?: WolConfig.DEFAULT_BROADCAST,
                            port = device.port,
                            bytesSent = 0,
                            message = "Could not send: ${error.javaClass.simpleName}."
                        )
                    )
                }
            }
        }
    }

    fun clearResult() {
        _state.update { it.copy(result = null) }
    }

    private fun updateDraft(transform: (WolDraft) -> WolDraft) {
        _state.update { it.copy(draft = transform(it.draft), fieldError = null) }
    }

    override fun onCleared() {
        sendJob?.cancel()
        super.onCleared()
    }
}
