package com.aistudio.netgate.testcenter.probe

import com.aistudio.netgate.service.NetGateVpnService

data class ServiceReadinessSnapshot(
    val isServiceRunning: Boolean,
    val isTunnelActive: Boolean
)

object ServiceReadinessProbe {
    fun snapshot(): ServiceReadinessSnapshot {
        return try {
            val state = NetGateVpnService.runtimeState.value
            ServiceReadinessSnapshot(
                isServiceRunning = state.isServiceRunning,
                isTunnelActive = state.isTunnelActive
            )
        } catch (e: Throwable) {
            ServiceReadinessSnapshot(false, false)
        }
    }

    fun classify(): ServiceReadinessState {
        return try {
            val state = NetGateVpnService.runtimeState.value
            when {
                state.isTunnelActive -> ServiceReadinessState.TUN_ACTIVE
                state.isServiceRunning -> ServiceReadinessState.SERVICE_READY
                else -> ServiceReadinessState.SERVICE_NOT_RUNNING
            }
        } catch (e: Throwable) {
            ServiceReadinessState.PROBE_ERROR
        }
    }
}
