package com.aistudio.netgate.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdCustomRuleValidatorTest {

    @Test
    fun validAppSpecificDomainRuleAccepted() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "ads.example.com",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        )
        assertTrue(result.isSuccess)
        assertEquals("ads.example.com", result.getOrThrow().domain)
        assertEquals("com.example.app", result.getOrThrow().appPackage)
    }

    @Test
    fun validGlobalDomainRuleAccepted() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.ALLOW,
            domainRaw = "safe.example.com",
            appPackageRaw = null,
            profileId = "BALANCED"
        )
        assertTrue(result.isSuccess)
        assertEquals("safe.example.com", result.getOrThrow().domain)
        assertEquals(null, result.getOrThrow().appPackage)
    }

    @Test
    fun blankDomainIgnoredWhenAppPackagePresent() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "   ",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        )
        assertTrue(result.isSuccess)
        assertEquals(null, result.getOrThrow().domain)
        assertEquals("com.example.app", result.getOrThrow().appPackage)
    }

    @Test
    fun whitespaceOnlyDomainIgnoredWhenAppPackagePresent() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "\t\n ",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        )
        assertTrue(result.isSuccess)
        assertEquals(null, result.getOrThrow().domain)
        assertEquals("com.example.app", result.getOrThrow().appPackage)
    }

    @Test
    fun invalidDomainRejected() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "not a domain",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun appPackageOnlyRuleAccepted() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = null,
            appPackageRaw = "  com.Example.App  ",
            profileId = "BALANCED"
        )
        assertTrue(result.isSuccess)
        assertEquals(null, result.getOrThrow().domain)
        assertEquals("com.Example.App", result.getOrThrow().appPackage)
    }

    @Test
    fun ruleRejectedWhenBothTargetsMissing() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = null,
            appPackageRaw = "   ",
            profileId = "BALANCED"
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun invalidAppPackageRejected() {
        val result = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "ads.example.com",
            appPackageRaw = "not-a-package",
            profileId = "BALANCED"
        )
        assertTrue(result.isFailure)
    }
}