package com.aistudio.netgate.testcenter.probe

import android.content.Context
import android.content.Intent
import android.net.VpnService

object VpnConsentProbe {
    internal var prepareOverride: ((Context?) -> Intent?)? = null

    fun probe(context: Context?): VpnConsentState {
        if (context == null) {
            return VpnConsentState.CONSENT_STATE_UNAVAILABLE
        }
        return try {
            val consentIntent = if (prepareOverride != null) {
                prepareOverride!!.invoke(context)
            } else {
                VpnService.prepare(context)
            }
            if (consentIntent == null) {
                VpnConsentState.CONSENT_ALREADY_AVAILABLE
            } else {
                VpnConsentState.CONSENT_REQUIRED
            }
        } catch (e: SecurityException) {
            VpnConsentState.CONSENT_STATE_UNAVAILABLE
        } catch (e: UnsupportedOperationException) {
            VpnConsentState.CONSENT_STATE_UNAVAILABLE
        } catch (e: Exception) {
            VpnConsentState.PROBE_ERROR
        }
    }
}
