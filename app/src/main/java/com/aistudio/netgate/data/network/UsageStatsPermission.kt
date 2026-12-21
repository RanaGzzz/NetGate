package com.aistudio.netgate.data.network

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process

/**
 * Shared evaluation of the optional "Usage Access" permission (PACKAGE_USAGE_STATS).
 *
 * Both the data-usage feature and the health check need the same answer, so the logic lives
 * here instead of being duplicated. The helper is read-only: it never changes settings, requests
 * access, or opens Settings.
 */
object UsageStatsPermission {

    /**
     * Tri-state check:
     * - true: Usage Access granted.
     * - false: Usage Access definitively denied.
     * - null: AppOps service unavailable or the check could not be evaluated safely.
     */
    fun check(context: Context): Boolean? = check(context, ::defaultAppOps, ::defaultMode)

    /** Boolean convenience for callers whose contract requires a non-null result. */
    fun isGranted(context: Context): Boolean = check(context) == true

    internal fun check(
        context: Context,
        appOpsProvider: (Context) -> AppOpsManager? = ::defaultAppOps,
        modeProvider: (AppOpsManager, Context, () -> Boolean, (String) -> Unit) -> Int = ::defaultMode,
        manifestPermissionProvider: (Context) -> Boolean = ::defaultManifestPermission,
        useUnsafeProvider: () -> Boolean = { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q },
        methodObserver: (String) -> Unit = {}
    ): Boolean? = runCatching {
        val appOps = appOpsProvider(context) ?: return null
        val mode = modeProvider(appOps, context, useUnsafeProvider, methodObserver)
        val manifestGranted = if (mode == AppOpsManager.MODE_DEFAULT) {
            manifestPermissionProvider(context)
        } else {
            false
        }
        evaluate(mode, manifestGranted)
    }.getOrNull()

    private fun defaultManifestPermission(context: Context): Boolean =
        context.checkCallingOrSelfPermission(
            android.Manifest.permission.PACKAGE_USAGE_STATS
        ) == PackageManager.PERMISSION_GRANTED

    private fun defaultAppOps(context: Context): AppOpsManager? =
        context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager

    internal fun defaultMode(
        appOps: AppOpsManager,
        context: Context,
        useUnsafeProvider: () -> Boolean = { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q },
        methodObserver: (String) -> Unit = {},
        apiSupportsUnsafeProvider: () -> Boolean = { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q }
    ): Int =
        // unsafeCheckOpNoThrow exists only on Android 10 (API 29) and newer.
        if (useUnsafeProvider() &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            apiSupportsUnsafeProvider()
        ) {
            methodObserver("unsafe")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            methodObserver("legacy")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }

    /** Pure evaluation, exposed for focused unit tests. */
    internal fun evaluate(mode: Int, manifestGranted: Boolean): Boolean =
        when (mode) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT -> manifestGranted
            else -> false
        }
}