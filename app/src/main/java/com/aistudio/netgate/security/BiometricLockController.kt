package com.aistudio.netgate.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.util.concurrent.atomic.AtomicBoolean

object BiometricLockController {
    private val promptInFlight = AtomicBoolean(false)

    fun isAvailable(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        availabilityOverride: Boolean? = null,
        onResult: (Boolean) -> Unit
    ) {
        if (!promptInFlight.compareAndSet(false, true)) {
            onResult(false)
            return
        }

        val finish: (Boolean) -> Unit = { success ->
            promptInFlight.set(false)
            onResult(success)
        }

        val available = availabilityOverride ?: isAvailable(activity)
        if (!available) {
            finish(false)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    finish(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    finish(false)
                }

                override fun onAuthenticationFailed() {
                    // Keep prompting; do not report failure yet.
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Confirm to continue")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    fun isAuthenticating(): Boolean = promptInFlight.get()
}
