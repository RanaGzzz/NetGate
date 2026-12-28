package com.aistudio.netgate.testcenter.probe

import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.VpnRuntimeState

data class ServiceReadinessSnapshot(
    val isServiceRunning: Boolean,
    val isTunnelActive: Boolean,
    val stateUnavailable: Boolean = false,
    val observationFailed: Boolean = false
)

object ServiceReadinessProbe {
    internal var runtimeStateProvider: () -> VpnRuntimeState? = {
        NetGateVpnService.runtimeState.value
    }

    fun snapshot(): ServiceReadinessSnapshot {
        return try {
            val state = runtimeStateProvider()
            if (state == null) {
                ServiceReadinessSnapshot(
                    isServiceRunning = false,
                    isTunnelActive = false,
                    stateUnavailable = true
                )
            } else {
                ServiceReadinessSnapshot(
                    isServiceRunning = state.isServiceRunning,
                    isTunnelActive = state.isTunnelActive
                )
            }
        } catch (e: Exception) {
            ServiceReadinessSnapshot(
                isServiceRunning = false,
                isTunnelActive = false,
                observationFailed = true
            )
        }
    }

    fun classify(): ServiceReadinessState {
        val snapshot = snapshot()
        return when {
            snapshot.observationFailed -> ServiceReadinessState.PROBE_ERROR
            snapshot.stateUnavailable -> ServiceReadinessState.STATE_UNAVAILABLE
            snapshot.isTunnelActive -> ServiceReadinessState.TUN_ACTIVE
            snapshot.isServiceRunning -> ServiceReadinessState.SERVICE_READY
            else -> ServiceReadinessState.SERVICE_NOT_RUNNING
        }
    }
}
