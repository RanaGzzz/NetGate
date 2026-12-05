package com.aistudio.netgate.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

object BiometricEnrollmentChecker {
    private const val KEY_ALIAS = "netgate_biometric_enrollment"

    fun hasEnrollmentChanged(context: Context): Boolean {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            generateKey()
            return false
        }
        return try {
            val key = keyStore.getKey(KEY_ALIAS, null) as SecretKey
            val cipher = Cipher.getInstance("AES/CBC/PKCS7Padding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            false
        } catch (e: android.security.keystore.KeyPermanentlyInvalidatedException) {
            // Enrollment changed or was removed; regenerate for next check.
            keyStore.deleteEntry(KEY_ALIAS)
            generateKey()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun generateKey() {
        try {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                .setUserAuthenticationRequired(true)
                .build()
            generator.init(spec)
            generator.generateKey()
        } catch (_: Exception) {
            // No biometric enrolled (or keystore unavailable): leave the key absent
            // and treat enrollment as unchanged so the app keeps running.
        }
    }
}
