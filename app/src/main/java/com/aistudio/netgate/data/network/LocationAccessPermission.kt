package com.aistudio.netgate.data.network

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.edit

/** Shared state of the optional Location permission used by Wi-Fi diagnostics. */
enum class LocationAccessStatus {
    GRANTED,
    DENIED_REQUESTABLE,

    /**
     * Practical UI classification, not definitive proof of Android's internal permission state.
     *
     * Android does not expose a "permanently denied" flag. NetGate classifies the state this way
     * when a request was already recorded and Android reports no rationale for the requested
     * permissions. The system state can still change later (for example after a permission reset
     * or a new request), so the app re-reads the state on resume and on every request result.
     */
    PERMANENTLY_DENIED
}

/**
 * Single source of truth for NetGate's Wi-Fi Location permission.
 *
 * The helper is read-only except for recording that a request was shown. It never launches a
 * permission dialog or Settings screen by itself; callers do that only from an explicit user action.
 * Request history is recorded only after Android returns a permission result, not before the
 * request is launched.
 */
object LocationAccessPermission {

    private const val PREFS_NAME = "netgate_wifi_permission"
    private const val REQUESTED_KEY = "location_permission_requested"

    fun isGranted(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Permissions requested together by the user-initiated request.
     *
     * Android 12+ ignores a request that asks for FINE location without COARSE location. The
     * manifest declares both permissions, so the request and the rationale check use the same set.
     */
    fun requestedPermissions(): Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    /**
     * True when a permission result map contains at least one of the requested permissions.
     * An empty result must not count as a completed request.
     */
    fun containsRequestedPermission(result: Map<String, Boolean>): Boolean =
        result.keys.any { it in requestedPermissions() }

    /** True if NetGate already received a result for a system Location request. */
    fun hasRequested(context: Context): Boolean =
        prefs(context).getBoolean(REQUESTED_KEY, false)

    /** Persists the request history across process recreation. */
    fun markRequested(context: Context) {
        prefs(context).edit { putBoolean(REQUESTED_KEY, true) }
    }

    /**
     * Current state using the attached Activity when one is available.
     *
     * Rationale is evaluated for the same permissions that [requestedPermissions] asks for. When
     * no Activity is attached the rationale is unknown, so a recorded request stays requestable
     * instead of being classified as permanently denied.
     */
    fun status(context: Context, activity: Activity? = findActivity(context)): LocationAccessStatus {
        val shouldShowRationale = activity?.let { attached ->
            requestedPermissions().any { attached.shouldShowRequestPermissionRationale(it) }
        }
        return evaluate(
            granted = isGranted(context),
            requested = hasRequested(context),
            shouldShowRationale = shouldShowRationale
        )
    }

    /**
     * Pure state evaluation, exposed for focused tests.
     *
     * [LocationAccessStatus.PERMANENTLY_DENIED] here is the practical heuristic described on the
     * enum entry, not a value read from Android.
     */
    internal fun evaluate(
        granted: Boolean,
        requested: Boolean,
        shouldShowRationale: Boolean?
    ): LocationAccessStatus = when {
        granted -> LocationAccessStatus.GRANTED
        !requested -> LocationAccessStatus.DENIED_REQUESTABLE
        shouldShowRationale == false -> LocationAccessStatus.PERMANENTLY_DENIED
        else -> LocationAccessStatus.DENIED_REQUESTABLE
    }

    /** Finds the Activity behind a Compose or themed Context wrapper. */
    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        repeat(10) {
            if (current is Activity) return current
            current = (current as? ContextWrapper)?.baseContext ?: return null
        }
        return null
    }

    /** Opens Android's app-details page, with safe fallbacks if the OEM hides it. */
    fun openAppDetailsSettings(context: Context) {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        val candidates = listOf(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = packageUri },
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return
        }
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
