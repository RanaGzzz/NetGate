package com.aistudio.netgate.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityProtectionsTest {

    @Test
    fun biometricAvailabilityAndGating() {
        assertFalse(BiometricLockPolicy.isAvailable(false, true))
        assertTrue(BiometricLockPolicy.isAvailable(true, true))
        assertFalse(BiometricLockPolicy.shouldRequireUnlock(true, true, false))
        assertTrue(BiometricLockPolicy.shouldRequireUnlock(true, true, true))
        assertFalse(BiometricLockPolicy.shouldRequireUnlock(false, true, true))
    }

    @Test
    fun wifiSafetyCheckerLevels() {
        assertEquals(WifiSafetyChecker.Level.OPEN, WifiSafetyChecker.evaluate(null, true, false).level)
        assertEquals(WifiSafetyChecker.Level.WPA3, WifiSafetyChecker.evaluate("WPA3-SAE", false, false).level)
        assertEquals(WifiSafetyChecker.Level.WEAK, WifiSafetyChecker.evaluate("WEP", false, false).level)
        assertEquals(WifiSafetyChecker.Level.UNKNOWN, WifiSafetyChecker.evaluate(null, false, false).level)
    }

    @Test
    fun securityEventLogCapsAndClears() {
        SecurityEventLog.clear()
        repeat(205) { SecurityEventLog.record("TEST", "detail-$it") }
        assertEquals(200, SecurityEventLog.size())
        SecurityEventLog.clear()
        assertEquals(0, SecurityEventLog.size())
    }

    @Test
    fun securityEventLogRecordsTypedEvents() {
        SecurityEventLog.clear()
        SecurityEventLog.record("BIOMETRIC_AUTH_FAILED", "settings import")
        assertEquals(1, SecurityEventLog.size())
        assertEquals("BIOMETRIC_AUTH_FAILED", SecurityEventLog.snapshot().first().type)
        SecurityEventLog.clear()
    }

    @Test
    fun securityEventLogTrimTo() {
        SecurityEventLog.clear()
        repeat(10) { SecurityEventLog.record("TEST", "detail-$it") }
        SecurityEventLog.trimTo(3)
        assertEquals(3, SecurityEventLog.size())
        SecurityEventLog.clear()
    }

    @Test
    fun settingsImportValidator() {
                assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{}}""").isSuccess)
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"appRules":[]}""").isSuccess)
        assertTrue(SettingsImportValidator.validate("   ").isFailure)
        assertTrue(SettingsImportValidator.validate("""{"foo":1}""").isFailure)
    }

    @Test
    fun settingsImportValidatorRejectsUnknownPreferenceKeys() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"not_a_real_key":"b:true"}}""").isFailure)
    }

    @Test
    fun settingsImportValidatorRejectsInvalidNumbers() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"https_proxy_port":"i:abc"}}""").isFailure)
    }

    @Test
    fun settingsImportValidatorRejectsOutOfRangeValues() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"https_proxy_port":"i:99999"}}""").isFailure)
    }

    @Test
    fun settingsImportValidatorRejectsInvalidEnums() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"theme_mode":"s:NOT_A_MODE"}}""").isFailure)
    }

    @Test
    fun settingsImportValidatorAcceptsValidPreference() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"theme_mode":"s:SYSTEM","https_proxy_port":"i:8080"}}""").isSuccess)
    }

    @Test
    fun settingsImportValidatorRejectsMalformedPreferenceEntries() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"https_proxy_port":123}}""").isFailure)
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"https_proxy_port":"i:8080",}}""").isFailure)
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"https_proxy_port":"i:8080" "theme_mode":"s:SYSTEM"}}""").isFailure)
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{foo}}""").isFailure)
    }

    @Test
    fun settingsImportValidatorRejectsMixedValidAndInvalidEntries() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"theme_mode":"s:SYSTEM","https_proxy_port":"i:abc"}}""").isFailure)
    }

    @Test
    fun settingsImportValidatorRejectsInvalidNumericValues() {
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"https_proxy_port":"i:abc"}}""").isFailure)
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"blur_intensity":"f:NaN"}}""").isFailure)
        assertTrue(SettingsImportValidator.validate("""{"format":"netgate_settings","schemaVersion":1,"preferences":{"blur_intensity":"f:Infinity"}}""").isFailure)
    }

    @Test
    fun updateSourceValidatorRequiresHttpsAndChecksum() {
        val good = UpdateSourceValidator.validate("https://example.com/app.apk", "a".repeat(64))
        assertTrue(good.isSuccess)
        assertTrue(UpdateSourceValidator.validate("http://example.com/app.apk", "a".repeat(64)).isFailure)
        assertTrue(UpdateSourceValidator.validate("https://example.com/app.apk", "short").isFailure)
    }

    @Test
    fun updateCompatibilityChecker() {
        assertTrue(UpdateCompatibilityChecker.isCompatible("com.example.app", "com.example.app", 1, 2))
        assertTrue(UpdateCompatibilityChecker.isCompatible("com.example.app", "com.example.app", 2, 2))
        assertFalse(UpdateCompatibilityChecker.isCompatible("com.example.app", "com.other.app", 1, 2))
        assertFalse(UpdateCompatibilityChecker.isCompatible("com.example.app", "com.example.app", 2, 1))
    }

    @Test
    fun networkExposureChecker() {
        assertEquals(NetworkExposureChecker.Level.RISK, NetworkExposureChecker.evaluate(false, true, false).level)
        assertEquals(NetworkExposureChecker.Level.SAFE, NetworkExposureChecker.evaluate(true, false, true).level)
        assertEquals(NetworkExposureChecker.Level.CAUTION, NetworkExposureChecker.evaluate(false, false, true).level)
    }

    @Test
    fun settingsIntegrityChecker() {
        val json = "{\"a\":1}"
        val hash = SettingsIntegrityChecker.compute(json)
        assertTrue(hash.length == 64)
        assertFalse(SettingsIntegrityChecker.verify("{\"a\":1,\"integrity\":\"bad\"}"))
    }

    @Test
    fun dnsPrivacyPolicy() {
        assertTrue(DnsPrivacyPolicy.isPrivateTransport("https://dns.example/dns-query", true))
        assertFalse(DnsPrivacyPolicy.isPrivateTransport("https://dns.example/dns-query", false))
        assertEquals("secret-token", DnsPrivacyPolicy.redactForExport("secret-token"))
    }

    
    @Test
    fun appLockProtectedActionsRequireSuccessfulAuthentication() {
        assertTrue(BiometricLockPolicy.shouldRequireUnlock(true, true, true))
        assertFalse(BiometricLockPolicy.shouldRequireUnlock(true, true, false))
        assertFalse(BiometricLockPolicy.shouldRequireUnlock(true, false, true))
        assertFalse(BiometricLockPolicy.shouldRequireUnlock(false, true, true))
    }
}
