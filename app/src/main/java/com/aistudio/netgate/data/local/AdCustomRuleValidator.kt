package com.aistudio.netgate.data.local

import com.aistudio.netgate.service.policy.DomainNormalizer
import java.util.UUID

object AdCustomRuleValidator {

    private val PACKAGE_REGEX =
        Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    fun normalizeDomain(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return DomainNormalizer.normalize(raw)
    }

    fun normalizeAppPackage(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (!PACKAGE_REGEX.matches(value)) return null
        return value
    }

    fun validate(
        ruleType: String,
        domainRaw: String? = null,
        appPackageRaw: String? = null,
        profileId: String = "default",
        isEnabled: Boolean = true
    ): Result<AdCustomRuleEntity> {
        if (ruleType != AdCustomRuleType.ALLOW && ruleType != AdCustomRuleType.BLOCK) {
            return Result.failure(IllegalArgumentException("Rule type must be ALLOW or BLOCK"))
        }

        val normalizedDomain = if (domainRaw.isNullOrBlank()) {
            null
        } else {
            normalizeDomain(domainRaw)
                ?: return Result.failure(IllegalArgumentException("Enter a valid domain like example.com"))
        }

        val normalizedPackage = if (appPackageRaw.isNullOrBlank()) {
            null
        } else {
            normalizeAppPackage(appPackageRaw)
                ?: return Result.failure(IllegalArgumentException("Enter a valid app package name"))
        }

        if (normalizedDomain == null && normalizedPackage == null) {
            return Result.failure(
                IllegalArgumentException("A custom rule needs a valid domain or app package")
            )
        }

        val profile = profileId.trim().ifEmpty { "default" }
        val now = System.currentTimeMillis()
        return Result.success(
            AdCustomRuleEntity(
                id = "custom_${UUID.randomUUID()}",
                ruleType = ruleType,
                domain = normalizedDomain,
                appPackage = normalizedPackage,
                isEnabled = isEnabled,
                profileId = profile,
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
