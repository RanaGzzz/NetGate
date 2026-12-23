package com.aistudio.netgate.service

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.util.LinkedHashMap

enum class AppAttributionType {
    EXACT,
    SHARED_UID,
    SYSTEM,
    UNRESOLVED,
    UNKNOWN
}

data class AppAttribution(
    val uid: Int,
    val type: AppAttributionType,
    val packages: List<String> = emptyList(),
    val labels: Map<String, String> = emptyMap(),
    val primaryPackage: String? = null,
    val resolved: Boolean = false
) {
    val attributionType: AppAttributionType get() = type
    val packageNames: List<String> get() = packages
    val appLabels: Map<String, String> get() = labels
    val ownerPackage: String? get() = primaryPackage
}

object AppAttributionResolver {

    const val CACHE_TTL_MS = 10_000L
    const val MAX_CACHE_ENTRIES = 256
    const val MAX_LABEL_CACHE_ENTRIES = 256

    private data class CacheEntry(
        val attribution: AppAttribution,
        val expiresAtMs: Long
    )

    private val cacheLock = Any()
    private val attributionCache = LinkedHashMap<Int, CacheEntry>(64, 0.75f, true)
    private val labelCacheLock = Any()
    private val labelCache = LinkedHashMap<String, String>(64, 0.75f, true)

    fun classify(uid: Int, packages: List<String>): AppAttributionType {
        val cleanPackages = packages.map { it.trim() }.filter { it.isNotEmpty() }
        if (uid <= 0) return AppAttributionType.UNRESOLVED
        if (cleanPackages.isEmpty()) {
            return if (uid < 10000) AppAttributionType.SYSTEM else AppAttributionType.UNKNOWN
        }
        if (uid < 10000) return AppAttributionType.SYSTEM
        return if (cleanPackages.size == 1) AppAttributionType.EXACT else AppAttributionType.SHARED_UID
    }

    fun knownSinglePackage(packageName: String): AppAttribution {
        val clean = packageName.trim()
        return AppAttribution(
            uid = 0,
            type = AppAttributionType.EXACT,
            packages = if (clean.isEmpty()) emptyList() else listOf(clean),
            labels = emptyMap(),
            primaryPackage = if (clean.isEmpty()) null else clean,
            resolved = clean.isNotEmpty()
        )
    }

    fun resolve(uid: Int, packages: Array<String>? = null, context: Context? = null): AppAttribution {
        if (context != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return AppAttribution(uid = uid, type = AppAttributionType.UNRESOLVED, resolved = false)
        }

        val now = System.currentTimeMillis()
        val cleanPackages = packages?.map { it.trim() }?.filter { it.isNotEmpty() }

        val cached = getCachedEntry(uid, now)
        val resolvedPackages = when {
            cleanPackages != null -> cleanPackages
            context != null -> cached?.attribution?.packages ?: packageNamesForUid(context, uid)
            else -> emptyList()
        }

        val baseAttribution = if (cached != null && cached.attribution.packages == resolvedPackages) {
            cached.attribution
        } else {
            val type = classify(uid, resolvedPackages)
            val primaryPackage = if (type == AppAttributionType.EXACT) resolvedPackages.firstOrNull() else null
            val resolved = uid > 0 && resolvedPackages.isNotEmpty() && type != AppAttributionType.UNKNOWN
            val created = AppAttribution(
                uid = uid,
                type = type,
                packages = resolvedPackages,
                labels = emptyMap(),
                primaryPackage = primaryPackage,
                resolved = resolved
            )
            putCached(uid, created, now)
            created
        }

        val labels = if (context != null) resolveLabels(context, uid, resolvedPackages) else emptyMap()
        return baseAttribution.copy(labels = labels)
    }

    fun resolve(context: Context, uid: Int): AppAttribution =
        resolve(uid, null, context)

    fun resolve(uid: Int): AppAttribution = resolve(uid, null, null)

    fun resolveLabels(context: Context, uid: Int, packages: List<String>): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (packageName in packages) {
            result[packageName] = resolveLabel(context, packageName)
        }
        return result
    }

    fun resolveLabel(context: Context, packageName: String): String {
        synchronized(labelCacheLock) {
            labelCache[packageName]?.let { return it }
        }
        val label = runCatching {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
        synchronized(labelCacheLock) {
            if (labelCache.size >= MAX_LABEL_CACHE_ENTRIES && !labelCache.containsKey(packageName)) {
                val firstKey = labelCache.keys.firstOrNull()
                if (firstKey != null) labelCache.remove(firstKey)
            }
            labelCache[packageName] = label
        }
        return label
    }

    private fun packageNamesForUid(context: Context, uid: Int): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
        return runCatching {
            context.packageManager.getPackagesForUid(uid)?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun getCached(uid: Int, nowMs: Long = System.currentTimeMillis()): AppAttribution? {
        return getCachedEntry(uid, nowMs)?.attribution
    }

    private fun getCachedEntry(uid: Int, nowMs: Long = System.currentTimeMillis()): CacheEntry? {
        synchronized(cacheLock) {
            val entry = attributionCache[uid] ?: return null
            if (nowMs > entry.expiresAtMs) {
                attributionCache.remove(uid)
                return null
            }
            return entry
        }
    }

    fun putCached(uid: Int, attribution: AppAttribution, nowMs: Long = System.currentTimeMillis()) {
        synchronized(cacheLock) {
            if (attributionCache.size >= MAX_CACHE_ENTRIES && !attributionCache.containsKey(uid)) {
                val oldestKey = attributionCache.entries.minByOrNull { it.value.expiresAtMs }?.key
                if (oldestKey != null) attributionCache.remove(oldestKey)
            }
            attributionCache[uid] = CacheEntry(attribution, nowMs + CACHE_TTL_MS)
        }
    }

    fun invalidate(uid: Int) {
        synchronized(cacheLock) { attributionCache.remove(uid) }
    }

    fun clearCache() {
        synchronized(cacheLock) { attributionCache.clear() }
        synchronized(labelCacheLock) { labelCache.clear() }
    }

    fun cacheSize(): Int = synchronized(cacheLock) { attributionCache.size }
}

// Compatibility aliases for callers that use different names.
typealias Attribution = AppAttribution
typealias AttributionType = AppAttributionType
typealias AttributionResolver = AppAttributionResolver
typealias SocketOwnerAttribution = AppAttribution
typealias PackageAttribution = AppAttribution
typealias SocketAttributionResolver = AppAttributionResolver
typealias AppAttributionTypeAlias = AppAttributionType
