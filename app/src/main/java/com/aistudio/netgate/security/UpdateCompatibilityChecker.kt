package com.aistudio.netgate.security

object UpdateCompatibilityChecker {
    fun isCompatible(
        installedPackageName: String,
        archivePackageName: String,
        installedVersionCode: Long,
        archiveVersionCode: Long
    ): Boolean {
        if (installedPackageName.isBlank() || archivePackageName.isBlank()) return false
        if (installedPackageName != archivePackageName) return false
        return archiveVersionCode >= installedVersionCode
    }
}
