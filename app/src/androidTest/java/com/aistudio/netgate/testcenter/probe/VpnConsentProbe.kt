package com.aistudio.netgate.testcenter.probe

import android.content.Context
import android.net.VpnService

object VpnConsentProbe {
    fun probe(context: Context?): VpnConsentState {
        if (context == null) {
            return VpnConsentState.CONSENT_STATE_UNAVAILABLE
        }
        return try {
            val consentIntent = VpnService.prepare(context)
            if (consentIntent == null) {
                VpnConsentState.CONSENT_ALREADY_AVAILABLE
            } else {
                VpnConsentState.CONSENT_REQUIRED
            }
        } catch (e: SecurityException) {
            VpnConsentState.CONSENT_STATE_UNAVAILABLE
        } catch (e: UnsupportedOperationException) {
            VpnConsentState.CONSENT_STATE_UNAVAILABLE
        } catch (e: Throwable) {
            VpnConsentState.PROBE_ERROR
        }
    }
}
