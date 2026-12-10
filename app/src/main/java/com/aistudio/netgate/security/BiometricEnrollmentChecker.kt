package com.aistudio.netgate.security

import android.content.Context
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

object BiometricEnrollmentChecker {

    private const val KEY_ALIAS = "netgate_biometric_enrollment"

    /**
     * Returns true when the biometric enrollment changed since the last check.
     *
     * The key is bound to the current enrollment: enrolling, removing or replacing a biometric
     * invalidates it, so [Cipher.init] then throws [KeyPermanentlyInvalidatedException] instead
     * of [UserNotAuthenticatedException]. The key requires authentication for every use, which is
     * what makes enrollment invalidation apply; we never relax that requirement.
     *
     * Authentication has not necessarily happened when this is called (startup / resume), so the
     * normal (unchanged) case surfaces as [UserNotAuthenticatedException] and is treated as
     * "not changed". No exception message is logged: messages can carry device or profile detail.
     */
    fun hasEnrollmentChanged(context: Context): Boolean {
        val keyStore = runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        }.getOrNull() ?: return false

        if (!keyStore.containsAlias(KEY_ALIAS)) {
            return generateKey(keyStore).let { false }
        }

        val key = runCatching {
            keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        }.getOrNull() ?: return false

        return try {
            val cipher = Cipher.getInstance("AES/CBC/PKCS7Padding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            false
        } catch (e: KeyPermanentlyInvalidatedException) {
            runCatching { keyStore.deleteEntry(KEY_ALIAS) }
            generateKey(keyStore)
            true
        } catch (e: UserNotAuthenticatedException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun generateKey(keyStore: KeyStore): Boolean {
        return runCatching {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = android.security.keystore.KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
                .build()
            generator.init(spec)
            generator.generateKey()
            true
        }.getOrDefault(false)
    }
}