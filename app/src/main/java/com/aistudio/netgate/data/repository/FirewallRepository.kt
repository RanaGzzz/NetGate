package com.aistudio.netgate.data.repository

import android.Manifest
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.database.sqlite.SQLiteException
import java.io.IOException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.aistudio.netgate.data.local.AdCustomRuleDao
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.repository.FamilyPolicyRepository
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.AdFilterListDao
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.local.AppNetworkRuleDao
import com.aistudio.netgate.data.local.AppNetworkRuleEntity
import com.aistudio.netgate.data.local.AppTimerDao
import com.aistudio.netgate.data.local.AppTimerEntity
import com.aistudio.netgate.data.local.AppTrafficHistoryEntity
import com.aistudio.netgate.data.local.AppTrafficUsageDao
import com.aistudio.netgate.data.local.AppTrafficUsageEntity
import com.aistudio.netgate.data.local.AppTrafficWithRuleTuple
import com.aistudio.netgate.data.local.ConnectionHistoryDao
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.service.backup.SettingsRecoveryCoordinator
import com.aistudio.netgate.service.backup.SettingsTransferPayload
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.local.VpnGuardProfileDao
import com.aistudio.netgate.data.local.VpnGuardProfileEntity
import com.aistudio.netgate.data.local.WebsiteRuleDao
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AdFilterListItem
import com.aistudio.netgate.data.model.AppCountdownTimer
import com.aistudio.netgate.data.model.AppUsageToday
import com.aistudio.netgate.data.model.BatchAction
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.security.WifiSafetyChecker
import com.aistudio.netgate.security.PublicWifiSafetyAnalyzer
import com.aistudio.netgate.security.PublicWifiProbes
import com.aistudio.netgate.data.model.DailyTrafficHistoryPoint
import com.aistudio.netgate.data.model.DataUsageSummary
import com.aistudio.netgate.data.model.DeviceSecurityAuditReport
import com.aistudio.netgate.data.model.DnsCheckState
import com.aistudio.netgate.data.model.DnsLeakTestState
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HistoricalUsageTotals
import com.aistudio.netgate.data.model.InstalledAppInfo
import com.aistudio.netgate.data.model.SavedWifiNetworkInfo
import com.aistudio.netgate.data.model.SiteConnectionRecord
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGateServer
import com.aistudio.netgate.data.model.WebsiteRuleItem
import com.aistudio.netgate.data.model.WifiDiagnosticsUiState
import com.aistudio.netgate.data.model.WifiSavedAccessStatus
import com.aistudio.netgate.data.model.classifyWifiSignalQuality
import com.aistudio.netgate.data.model.frequencyToWifiChannel
import com.aistudio.netgate.data.model.wifiBandFromFrequency
import com.aistudio.netgate.data.model.wifiCapabilitiesToSecurityLabel
import com.aistudio.netgate.data.model.wifiStandardLabelFromCode
import com.aistudio.netgate.data.network.DnsConnectionChecker
import com.aistudio.netgate.data.network.DnsLeakTester
import com.aistudio.netgate.data.network.LocationAccessPermission
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdFilterListRefreshManager
import com.aistudio.netgate.service.AppTimerScheduler
import com.aistudio.netgate.service.ConnectionMonitorHub
import com.aistudio.netgate.service.DnsPacketFilter
import com.aistudio.netgate.service.SecurityAuditEngine
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.service.OpenVpnConfigHelper
import com.aistudio.netgate.service.backup.RulesBackupCodec
import com.aistudio.netgate.service.backup.SettingsImportSummary
import com.aistudio.netgate.service.backup.SettingsTransferCodec
import com.aistudio.netgate.service.security.KeystoreSecretBox
import androidx.room.withTransaction
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import java.net.URL
import java.util.Calendar

class FirewallRepository(
    private val context: Context,
    private val ruleDao: AppNetworkRuleDao,
    private val trafficUsageDao: AppTrafficUsageDao,
    private val websiteRuleDao: WebsiteRuleDao,
    private val appTimerDao: AppTimerDao,
    private val adFilterListDao: AdFilterListDao,
    private val connectionHistoryDao: ConnectionHistoryDao,
    val preferences: FirewallPreferences,
    vpnGuardProfileDao: VpnGuardProfileDao? = null,
    database: NetGateDatabase? = null
) {
    private val guardProfileDao: VpnGuardProfileDao by lazy {
        vpnGuardProfileDao ?: NetGateDatabase.getInstance(context).vpnGuardProfileDao()
    }
    private val adCustomRuleDao: AdCustomRuleDao by lazy {
        resolvedDatabase.adCustomRuleDao()
    }
    private suspend fun activeCustomAdRules(): List<AdCustomRuleEntity> =
        adCustomRuleDao.getRulesForProfileOnce(
            preferences.preferencesFlow.first().smartProtectionProfile.name
        )
    private val resolvedDatabase: NetGateDatabase by lazy {
        database ?: NetGateDatabase.getInstance(context)
    }
    private val migrationMutex = Mutex()
    val rulesFlow: Flow<List<AppNetworkRuleEntity>> = ruleDao.observeAllRules()
    val appTimersFlow: Flow<List<AppCountdownTimer>> = appTimerDao.observeAllTimers()
        .map { entities ->
            entities.map { entity ->
                AppCountdownTimer(
                    packageName = entity.packageName,
                    blockWifiOnExpire = entity.blockWifiOnExpire,
                    blockMobileDataOnExpire = entity.blockMobileDataOnExpire,
                    durationMillis = entity.durationMillis,
                    expiresAtMillis = entity.expiresAtMillis,
                    createdAtMillis = entity.createdAtMillis
                )
            }
        }
    val preferencesFlow: Flow<FirewallPreferencesState> = preferences.preferencesFlow
    val websiteRulesFlow: Flow<List<WebsiteRuleItem>> = websiteRuleDao.observeAllRules()
        .map { entities ->
            entities.map { entity ->
                WebsiteRuleItem(
                    domain = entity.domain,
                    isWhitelist = entity.ruleType == WebsiteRuleType.ALLOW,
                    isEnabled = entity.isEnabled,
                    createdAt = entity.createdAt,
                    expiresAtMillis = entity.expiresAtMillis
                )
            }
        }

    val adCustomRulesFlow: Flow<List<AdCustomRuleEntity>> =
        preferences.preferencesFlow.flatMapLatest { prefs ->
            adCustomRuleDao.observeRulesForProfile(prefs.smartProtectionProfile.name)
        }
    val adFilterListsFlow: Flow<List<AdFilterListItem>> = adFilterListDao.observeAllFilterLists()
        .map { entities ->
            entities.map { entity ->
                AdFilterListItem(
                    id = entity.id,
                    title = entity.title,
                    description = entity.description,
                    sourceUrl = entity.sourceUrl,
                    category = entity.category,
                    isEnabled = entity.isEnabled,
                    domainCount = entity.domainCount,
                    lastSyncedAt = entity.lastSyncedAt,
                    status = runCatching { com.aistudio.netgate.data.model.AdFilterListStatus.valueOf(entity.status) }
                        .getOrDefault(com.aistudio.netgate.data.model.AdFilterListStatus.UNAVAILABLE),
                    lastRefreshAttemptAt = entity.lastRefreshAttemptAt,
                    lastRefreshError = entity.lastRefreshError,
                    retryCount = entity.retryCount,
                    nextRetryAtMs = entity.nextRetryAtMs,
                    lastBackoffMs = entity.lastBackoffMs
                )
            }
        }

    val vpnGuardProfilesFlow: Flow<List<VpnGuardProfile>>
        get() = guardProfileDao.observeAllProfiles()
            .onEach { entities -> resealLegacyProfiles(entities) }
            .map { list -> list.map { it.toModel() } }

    /**
     * Rows written before at-rest sealing existed are readable plaintext. They are accepted, then
     * re-saved sealed so the next read (and every later backup of the database) is encrypted.
     */
    private suspend fun resealLegacyProfiles(entities: List<VpnGuardProfileEntity>) {
        for (entity in entities) {
            if (!KeystoreSecretBox.requiresSealing(entity.rawConfig)) continue
            val sealed = KeystoreSecretBox.seal(entity.rawConfig)
            // Sealing degrades to the same text when no Keystore is available; skip the write then.
            if (sealed != entity.rawConfig) {
                guardProfileDao.upsertProfile(entity.copy(rawConfig = sealed))
            }
        }
    }

    suspend fun saveVpnGuardProfile(profile: VpnGuardProfile) {
        guardProfileDao.upsertProfile(VpnGuardProfileEntity.fromModel(profile))
    }

    suspend fun updateVpnGuardProfileCredentials(
        profileId: String,
        username: String,
        password: String
    ): Boolean {
        val entity = guardProfileDao.getProfileById(profileId) ?: return false
        val model = entity.toModel()
        val updatedRaw = OpenVpnConfigHelper.embedCredentialsMetadata(model.rawConfig, username, password)
        saveVpnGuardProfile(model.copy(rawConfig = updatedRaw))
        return true
    }

    suspend fun updateVpnGuardProfileRawConfig(profileId: String, rawConfig: String): Boolean {
        val entity = guardProfileDao.getProfileById(profileId) ?: return false
        val model = entity.toModel()
        saveVpnGuardProfile(model.copy(rawConfig = rawConfig))
        return true
    }

    suspend fun migrateLegacyVpnGateProfiles(): Map<String, String> = migrationMutex.withLock {
        val mapping = linkedMapOf<String, String>()
        val all = guardProfileDao.getAllProfilesOnce()
        val vpngate = all.filter {
            it.providerType == com.aistudio.netgate.data.model.VpnGuardProviderType.VPNGATE.name
        }
        val legacy = vpngate.filter { isLegacyVpnGateProfileId(it.id) }

        // Group by a normalized configuration signature that ignores the remote IP line and
        // credential metadata. Only migrate when the signature is unique, so identity is never guessed.
        val bySignature = vpngate.groupBy { normalizedConfigSignature(it.toModel().rawConfig) }
        for (oldEntity in legacy) {
            val oldModel = oldEntity.toModel()
            val signature = normalizedConfigSignature(oldModel.rawConfig)
            val group = bySignature[signature].orEmpty()
            val hasNonLegacy = group.any { !isLegacyVpnGateProfileId(it.id) }
            val legacyCount = group.count { isLegacyVpnGateProfileId(it.id) }
            if (hasNonLegacy || legacyCount != 1) continue

            val newId = "vpngate_$signature"
            if (group.any { it.id == newId }) continue
            if (guardProfileDao.getProfileById(newId) != null) continue

            saveVpnGuardProfile(oldModel.copy(id = newId))
            deleteVpnGuardProfile(oldEntity.id)
            mapping[oldEntity.id] = newId
        }
        mapping
    }

    private fun isLegacyVpnGateProfileId(id: String): Boolean {
        val suffix = id.removePrefix("vpngate_")
        return suffix.matches(Regex("""\d+\.\d+\.\d+\.\d+"""))
    }

    private fun normalizedConfigSignature(rawConfig: String): String {
        val withoutRemote = rawConfig.lines()
            .filterNot { it.trim().startsWith("remote ", ignoreCase = true) }
            .filterNot { it.trim().startsWith("#!netgate-", ignoreCase = true) }
            .joinToString("") { it.trim() }
            .trim()
        // Simple deterministic signature without external hashing dependencies.
        // Use unsigned hex so negative and positive hash codes cannot collide.
        return Integer.toUnsignedString(withoutRemote.hashCode(), 16)
    }

    suspend fun updateVpnGuardRouting(
        profileId: String,
        routingMode: VpnGuardRoutingMode,
        targetPackages: Set<String>
    ) {
        guardProfileDao.updateRoutingScope(
            id = profileId,
            routingMode = routingMode.name,
            packagesCsv = targetPackages.map { it.trim() }.filter { it.isNotEmpty() }.sorted().joinToString(",")
        )
    }

    suspend fun markVpnGuardConnected(profileId: String, timestampMs: Long = System.currentTimeMillis()) {
        guardProfileDao.markConnectedAt(profileId, timestampMs)
    }

    suspend fun deleteVpnGuardProfile(profileId: String) {
        guardProfileDao.deleteProfile(profileId)
    }

    /** Plain-JSON export of rules, filter subscriptions and preferences (no VPN profiles). */
    suspend fun exportSettingsJson(): String = withContext(Dispatchers.IO) {
        SettingsTransferCodec.encode(
            appRules = ruleDao.getAllRulesOnce(),
            websiteRules = websiteRuleDao.getAllRulesOnce(),
            adFilterLists = adFilterListDao.getAllFilterListsOnce(),
            preferences = preferences.exportSettingsSnapshot(),
            customRules = adCustomRuleDao.getAllRulesOnce(),
            familyPolicies = resolvedDatabase.familyPolicyDao().getAllPoliciesOnce().map { entity ->
                FamilyPolicyMapper.fromEntity(entity).getOrThrow()
            }
        )
    }

    /**
     * Applies a settings import: rules are replaced in one Room transaction (so a failure leaves
     * the previous rules intact), then preferences are written. The VPN service is not touched
     * here; the caller reloads it only after the user confirms.
     */
    suspend fun importSettingsJson(raw: String): Result<SettingsImportSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = SettingsTransferCodec.decode(raw).getOrThrow()

                SettingsRecoveryCoordinator.getInstance(context)
                    .runGuardedImport {
                        NetGateDatabase.getInstance(context).withTransaction {
                            ruleDao.clearAllRules()
                            if (payload.appRules.isNotEmpty()) ruleDao.upsertRules(payload.appRules)
                            websiteRuleDao.clearAllRules()
                            if (payload.websiteRules.isNotEmpty()) {
                                websiteRuleDao.upsertRules(payload.websiteRules)
                            }
                            if (payload.adFilterLists.isNotEmpty()) {
                                adFilterListDao.upsertFilterLists(payload.adFilterLists)
                            }
                            payload.customRules?.let { customRules ->
                                adCustomRuleDao.clearAllRules()
                                if (customRules.isNotEmpty()) {
                                    adCustomRuleDao.upsertRules(customRules)
                                }
                            }
                            payload.familyPolicies?.let { policies ->
                                resolvedDatabase.familyPolicyDao().clearAllPolicies()
                                policies.forEach { policy ->
                                    FamilyPolicyRepository(resolvedDatabase.familyPolicyDao()).savePolicy(policy)
                                }
                            }
                        }
                        preferences.importSettingsSnapshot(payload.preferences)
                        verifySettingsImport(payload)
                    }
                    .exceptionOrNull()
                    ?.let { throwable -> throw throwable }

                SettingsImportSummary(
                    appRules = payload.appRules.size,
                    websiteRules = payload.websiteRules.size,
                    adFilterLists = payload.adFilterLists.size,
                    customRules = payload.customRules?.size ?: 0
                )
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
            }
        }

    /** Fails the import when a touched store does not hold the imported values. */
    private suspend fun verifySettingsImport(payload: SettingsTransferPayload) {
        val actualRules = ruleDao.getAllRulesOnce().associateBy { it.packageName }
        require(actualRules == payload.appRules.associateBy { it.packageName }) {
            "App rule import verification failed"
        }
        val actualWebsiteRules = websiteRuleDao.getAllRulesOnce().associateBy { it.domain }
        require(actualWebsiteRules == payload.websiteRules.associateBy { it.domain }) {
            "Website rule import verification failed"
        }
        val actualFilterLists = adFilterListDao.getAllFilterListsOnce().associateBy { it.id }
        for (list in payload.adFilterLists) {
            require(actualFilterLists[list.id] == list) {
                "Ad filter import verification failed for ${list.id}"
            }
        }
        payload.customRules?.let { expectedCustomRules ->
            val actualCustomRules = adCustomRuleDao.getAllRulesOnce().associateBy { it.id }
            require(actualCustomRules == expectedCustomRules.associateBy { it.id }) {
                "Custom AdBlock rule import verification failed"
            }
        }
        payload.familyPolicies?.let { expectedPolicies ->
            val actualPolicies = resolvedDatabase.familyPolicyDao().getAllPoliciesOnce().associateBy { it.profileId }
            require(actualPolicies == expectedPolicies.associateBy { it.profileId }) {
                "Family protection policy import verification failed"
            }
        }
        val expectedPreferences = payload.preferences.filterKeys {
            it !in FirewallPreferences.PERSONAL_KEYS_EXCLUDED_FROM_EXPORT
        }
        val actualPreferences = preferences.exportRawSnapshot()
        for ((key, value) in expectedPreferences) {
            require(actualPreferences[key] == value) {
                "Settings import verification failed for $key"
            }
        }
    }
    val trafficSummaryFlow: Flow<DataUsageSummary> = trafficUsageDao.observeBlockedVsAllowedSummary()
        .map { tuple ->
            DataUsageSummary(
                blockedTotalBytes = tuple.blockedTotalBytes,
                blockedWifiBytes = tuple.blockedWifiBytes,
                blockedMobileBytes = tuple.blockedMobileBytes,
                allowedTotalBytes = tuple.allowedTotalBytes,
                allowedWifiBytes = tuple.allowedWifiBytes,
                allowedMobileBytes = tuple.allowedMobileBytes,
                totalWifiRxBytes = tuple.totalWifiRxBytes,
                totalWifiTxBytes = tuple.totalWifiTxBytes,
                totalMobileRxBytes = tuple.totalMobileRxBytes,
                totalMobileTxBytes = tuple.totalMobileTxBytes,
                blockedAppsCount = tuple.blockedAppsCount,
                allowedAppsCount = tuple.allowedAppsCount,
                lastSyncedAt = tuple.lastSyncedAt
            )
        }
    val trafficUsageWithRulesFlow: Flow<List<AppTrafficWithRuleTuple>> =
        trafficUsageDao.observeUsageJoinedWithRules()

    fun appUsageTodayFlow(epochDay: Long = todayEpochDay()): Flow<Map<String, AppUsageToday>> =
        trafficUsageDao.observeAppUsageForDay(epochDay).map { rows ->
            rows.associate { row ->
                row.packageName to AppUsageToday(
                    wifiBytes = row.wifiTotalBytes,
                    mobileBytes = row.mobileTotalBytes
                )
            }
        }

    fun observeAppUsageToday(epochDay: Long = todayEpochDay()): Flow<Map<String, AppUsageToday>> =
        appUsageTodayFlow(epochDay)

    private fun todayEpochDay(): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayMidnightMs = cal.timeInMillis
        val tzOffsetMs = cal.timeZone.getOffset(System.currentTimeMillis()).toLong()
        return (todayMidnightMs + tzOffsetMs) / 86_400_000L
    }
    val dailyTrafficHistoryFlow: Flow<List<DailyTrafficHistoryPoint>> =
        trafficUsageDao.observeDailyTrafficHistory(limit = 14)
            .map { rows ->
                rows.map { row ->
                    DailyTrafficHistoryPoint(
                        dateEpochDay = row.dateEpochDay,
                        wifiRxBytes = row.wifiRxBytes,
                        wifiTxBytes = row.wifiTxBytes,
                        mobileRxBytes = row.mobileRxBytes,
                        mobileTxBytes = row.mobileTxBytes,
                        appsCount = row.appsCount
                    )
                }.sortedBy { it.dateEpochDay }
            }
    val historicalTotalsFlow: Flow<HistoricalUsageTotals> =
        trafficUsageDao.observeHistoricalTotals()
            .map { tuple ->
                HistoricalUsageTotals(
                    totalWifiRxBytes = tuple.totalWifiRxBytes,
                    totalWifiTxBytes = tuple.totalWifiTxBytes,
                    totalMobileRxBytes = tuple.totalMobileRxBytes,
                    totalMobileTxBytes = tuple.totalMobileTxBytes,
                    daysTrackedCount = tuple.daysTrackedCount
                )
            }
    val connectionHistoryFlow: Flow<List<SiteConnectionRecord>> =
        connectionHistoryDao.observeRecentConnections(limit = 250)
            .map { entities -> entities.map(ConnectionMonitorHub::entityToModel) }
    val flaggedConnectionsCountFlow: Flow<Int> =
        connectionHistoryDao.observeFlaggedConnectionsCount()

    suspend fun getAllRulesOnce(): List<AppNetworkRuleEntity> = withContext(Dispatchers.IO) {
        ruleDao.getAllRulesOnce()
    }

    suspend fun getInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager

        // Enumerate every installed package, not only MAIN/LAUNCHER entries: services, widgets and
        // embedded SDK packages make network calls too and must be blockable by the firewall.
        val applications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }

        applications
            .asSequence()
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { appInfo ->
                val label = pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty()
                    .ifEmpty { appInfo.packageName }
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val hasInternet = hasInternetPermission(pm, appInfo.packageName)

                InstalledAppInfo(
                    packageName = appInfo.packageName,
                    appName = label,
                    isSystemApp = isSystem,
                    hasInternetPermission = hasInternet
                )
            }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    suspend fun loadAppIcon(packageName: String): Drawable? = withContext(Dispatchers.IO) {
        runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull()
    }

    private fun hasInternetPermission(pm: PackageManager, packageName: String): Boolean {
        return runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
            pkgInfo.requestedPermissions?.contains(Manifest.permission.INTERNET) == true
        }.getOrDefault(true)
    }

    suspend fun setAppRule(
        packageName: String,
        blockWifi: Boolean,
        blockMobileData: Boolean
    ) {
        if (!blockWifi && !blockMobileData) {
            ruleDao.deleteRule(packageName)
        } else {
            ruleDao.upsertRule(
                AppNetworkRuleEntity(
                    packageName = packageName,
                    blockWifi = blockWifi,
                    blockMobileData = blockMobileData,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleWifiBlock(packageName: String) {
        resolvedDatabase.withTransaction {
            val current = ruleDao.getRuleOnce(packageName)
            val newWifi = !(current?.blockWifi ?: false)
            val newMobile = current?.blockMobileData ?: false
            if (!newWifi && !newMobile) {
                ruleDao.deleteRule(packageName)
            } else {
                ruleDao.upsertRule(
                    AppNetworkRuleEntity(
                        packageName = packageName,
                        blockWifi = newWifi,
                        blockMobileData = newMobile,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun toggleDataBlock(packageName: String) {
        resolvedDatabase.withTransaction {
            val current = ruleDao.getRuleOnce(packageName)
            val newWifi = current?.blockWifi ?: false
            val newMobile = !(current?.blockMobileData ?: false)
            if (!newWifi && !newMobile) {
                ruleDao.deleteRule(packageName)
            } else {
                ruleDao.upsertRule(
                    AppNetworkRuleEntity(
                        packageName = packageName,
                        blockWifi = newWifi,
                        blockMobileData = newMobile,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun applyBatchAction(
        packageNames: Set<String>,
        action: BatchAction
    ) {
        if (packageNames.isEmpty()) return
        val existingMap = ruleDao.getAllRulesOnce().associateBy { it.packageName }
        val now = System.currentTimeMillis()

        when (action) {
            BatchAction.ALLOW_ALL -> {
                packageNames.forEach { ruleDao.deleteRule(it) }
            }
            BatchAction.BLOCK_BOTH -> {
                val updates = packageNames.map { pkg ->
                    AppNetworkRuleEntity(
                        packageName = pkg,
                        blockWifi = true,
                        blockMobileData = true,
                        updatedAt = now
                    )
                }
                ruleDao.upsertRules(updates)
            }
            BatchAction.BLOCK_WIFI -> {
                val updates = packageNames.map { pkg ->
                    val current = existingMap[pkg]
                    AppNetworkRuleEntity(
                        packageName = pkg,
                        blockWifi = true,
                        blockMobileData = current?.blockMobileData ?: false,
                        updatedAt = now
                    )
                }
                ruleDao.upsertRules(updates)
            }
            BatchAction.BLOCK_DATA -> {
                val updates = packageNames.map { pkg ->
                    val current = existingMap[pkg]
                    AppNetworkRuleEntity(
                        packageName = pkg,
                        blockWifi = current?.blockWifi ?: false,
                        blockMobileData = true,
                        updatedAt = now
                    )
                }
                ruleDao.upsertRules(updates)
            }
        }
    }

    suspend fun clearAllRules() {
        ruleDao.clearAllRules()
    }

    suspend fun scheduleAppTimer(
        packageName: String,
        durationMinutes: Int,
        blockWifiOnExpire: Boolean,
        blockMobileDataOnExpire: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if ((!blockWifiOnExpire && !blockMobileDataOnExpire) || durationMinutes <= 0) return
        val durationMs = durationMinutes.toLong() * 60_000L
        appTimerDao.upsertTimer(
            AppTimerEntity(
                packageName = packageName,
                blockWifiOnExpire = blockWifiOnExpire,
                blockMobileDataOnExpire = blockMobileDataOnExpire,
                durationMillis = durationMs,
                expiresAtMillis = nowMillis + durationMs,
                createdAtMillis = nowMillis
            )
        )
        runCatching { AppTimerScheduler.scheduleNextAlarm(context) }
    }

    suspend fun cancelAppTimer(packageName: String) {
        appTimerDao.deleteTimer(packageName)
        runCatching { AppTimerScheduler.scheduleNextAlarm(context) }
    }

    suspend fun processDueTimers(nowMillis: Long = System.currentTimeMillis()): List<String> {
        val db = resolvedDatabase
        val expired = AppTimerScheduler.processDueTimersWithDaos(
            database = db,
            nowMillis = nowMillis
        )
        if (expired.isNotEmpty()) {
            runCatching { AppTimerScheduler.scheduleNextAlarm(context) }
        }
        return expired
    }

    suspend fun addWebsiteRule(
        rawDomain: String,
        isWhitelist: Boolean,
        expiresAtMillis: Long = 0L
    ): Result<String> {
        val normalized = DnsPacketFilter.normalizeDomainInput(rawDomain)
            ?: return Result.failure(IllegalArgumentException("Enter a valid domain like example.com"))
        return try {
            websiteRuleDao.upsertRule(
                WebsiteRuleEntity(
                    domain = normalized,
                    ruleType = if (isWhitelist) WebsiteRuleType.ALLOW else WebsiteRuleType.BLOCK,
                    isEnabled = true,
                    createdAt = System.currentTimeMillis(),
                    expiresAtMillis = expiresAtMillis
                )
            )
            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SQLiteException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(e)
        }
    }

    suspend fun purgeExpiredWebsiteRules(nowMillis: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.IO) {
            websiteRuleDao.deleteExpiredRules(nowMillis)
        }

    suspend fun setWebsiteRuleEnabled(domain: String, enabled: Boolean) {
        websiteRuleDao.setRuleEnabled(domain, enabled)
    }

    suspend fun deleteWebsiteRule(domain: String) {
        websiteRuleDao.deleteRule(domain)
    }

    suspend fun addCustomAdRule(
        ruleType: String,
        domainRaw: String? = null,
        appPackageRaw: String? = null,
        profileId: String? = null,
        isEnabled: Boolean = true
    ): Result<AdCustomRuleEntity> = withContext(Dispatchers.IO) {
        val targetProfile = profileId
            ?: preferences.preferencesFlow.first().smartProtectionProfile.name
        val result = AdCustomRuleValidator.validate(
            ruleType = ruleType,
            domainRaw = domainRaw,
            appPackageRaw = appPackageRaw,
            profileId = targetProfile,
            isEnabled = isEnabled
        )
        result.onSuccess { rule ->
            adCustomRuleDao.upsertRule(rule)
        }
        result
    }

    suspend fun updateCustomAdRule(rule: AdCustomRuleEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val validated = AdCustomRuleValidator.validate(
            ruleType = rule.ruleType,
            domainRaw = rule.domain,
            appPackageRaw = rule.appPackage,
            profileId = rule.profileId,
            isEnabled = rule.isEnabled
        ).getOrElse { error ->
            return@withContext Result.failure(error)
        }
        runCatching {
            adCustomRuleDao.upsertRule(
                validated.copy(
                    id = rule.id,
                    createdAt = rule.createdAt,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteCustomAdRule(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { adCustomRuleDao.deleteRule(id) }
    }

    suspend fun setCustomAdRuleEnabled(id: String, enabled: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                adCustomRuleDao.setRuleEnabled(id, enabled)
            }
        }

    suspend fun getCustomAdRules(profileId: String): List<AdCustomRuleEntity> =
        withContext(Dispatchers.IO) {
            adCustomRuleDao.getRulesForProfileOnce(profileId)
        }

    suspend fun getAllCustomAdRules(): List<AdCustomRuleEntity> = withContext(Dispatchers.IO) {
        adCustomRuleDao.getAllRulesOnce()
    }

    suspend fun clearWebsiteRules(isWhitelist: Boolean) {
        websiteRuleDao.clearRulesByType(
            if (isWhitelist) WebsiteRuleType.ALLOW else WebsiteRuleType.BLOCK
        )
    }

    suspend fun importWebsiteRules(
        rawText: String,
        defaultIsWhitelist: Boolean = false
    ): Result<Int> = withContext(Dispatchers.IO) {
        val parsed = RulesBackupCodec.parseImportedRules(
            rawText = rawText,
            defaultIsWhitelist = defaultIsWhitelist
        )
        if (parsed.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("No valid domains found in rules text")
            )
        }
        websiteRuleDao.upsertRules(parsed)
        Result.success(parsed.size)
    }

    suspend fun exportWebsiteRulesText(): String = withContext(Dispatchers.IO) {
        val items = websiteRuleDao.getAllRulesOnce().map { entity ->
            WebsiteRuleItem(
                domain = entity.domain,
                isWhitelist = entity.ruleType == WebsiteRuleType.ALLOW,
                isEnabled = entity.isEnabled,
                createdAt = entity.createdAt,
                expiresAtMillis = entity.expiresAtMillis
            )
        }
        RulesBackupCodec.exportRulesAsText(items)
    }

    suspend fun exportAdBlockBackupJson(): String = withContext(Dispatchers.IO) {
        val rules = websiteRuleDao.getAllRulesOnce().map { entity ->
            WebsiteRuleItem(
                domain = entity.domain,
                isWhitelist = entity.ruleType == WebsiteRuleType.ALLOW,
                isEnabled = entity.isEnabled,
                createdAt = entity.createdAt,
                expiresAtMillis = entity.expiresAtMillis
            )
        }
        val lists = adFilterListDao.getAllFilterListsOnce().map { entity ->
            AdFilterListItem(
                id = entity.id,
                title = entity.title,
                description = entity.description,
                sourceUrl = entity.sourceUrl,
                category = entity.category,
                isEnabled = entity.isEnabled,
                domainCount = entity.domainCount,
                lastSyncedAt = entity.lastSyncedAt
            )
        }
        val profile = preferences.preferencesFlow.first().smartProtectionProfile
        RulesBackupCodec.encodeBackupJson(
            rules = rules,
            filterLists = lists,
            profile = profile,
            customRules = adCustomRuleDao.getAllRulesOnce(),
            familyPolicies = resolvedDatabase.familyPolicyDao().getAllPoliciesOnce().map { entity ->
                FamilyPolicyMapper.fromEntity(entity).getOrThrow()
            }
        )
    }

    suspend fun restoreAdBlockBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        val decoded = RulesBackupCodec.decodeBackupJson(rawJson)
        val payload = decoded.getOrElse { return@withContext Result.failure(it) }
        ensureDefaultAdFilterListsSeeded()

        val guarded = SettingsRecoveryCoordinator.getInstance(context).runGuardedImport {
            preferences.setSmartProtectionProfile(payload.profile)
            if (payload.enabledFilterIds.isNotEmpty()) {
                adFilterListDao.getAllFilterListsOnce().forEach { list ->
                    val targetEnabled = list.id in payload.enabledFilterIds
                    if (list.isEnabled != targetEnabled) {
                        adFilterListDao.setListEnabled(list.id, targetEnabled)
                    }
                }
            } else {
                val allIds = adFilterListDao.getAllFilterListsOnce().map { it.id }
                val enabledIds = AdBlockFilterEngine.enabledListIdsForProfile(payload.profile, allIds)
                allIds.forEach { id ->
                    adFilterListDao.setListEnabled(id, id in enabledIds)
                }
            }
            resolvedDatabase.withTransaction {
                if (payload.rules.isNotEmpty()) {
                    websiteRuleDao.upsertRules(payload.rules)
                }
                payload.customRules?.let { customRules ->
                    adCustomRuleDao.clearAllRules()
                    if (customRules.isNotEmpty()) {
                        adCustomRuleDao.upsertRules(customRules)
                    }
                }
                payload.familyPolicies?.let { policies ->
                    resolvedDatabase.familyPolicyDao().clearAllPolicies()
                    policies.forEach { policy ->
                        FamilyPolicyRepository(resolvedDatabase.familyPolicyDao()).savePolicy(policy)
                    }
                }
            }
            payload.customRules?.let { expected ->
                val actual = adCustomRuleDao.getAllRulesOnce().associateBy { it.id }
                require(actual == expected.associateBy { it.id }) {
                    "Custom AdBlock rule restore verification failed"
                }
            }
        }
        guarded.exceptionOrNull()?.let { error ->
            return@withContext Result.failure(error)
        }
        val refreshedLists = adFilterListDao.getAllFilterListsOnce()
        AdBlockFilterEngine.buildMatcherSnapshotAsync(
            context,
            refreshedLists,
            adCustomRuleDao.getRulesForProfileOnce(payload.profile.name),
            payload.profile.name
        )
        Result.success(payload.rules.size)
    }

    suspend fun ensureDefaultAdFilterListsSeeded() = withContext(Dispatchers.IO) {
        adFilterListDao.deleteFilterListsByIds(AdBlockFilterEngine.LEGACY_REMOVED_LIST_IDS.toList())
        adFilterListDao.insertMissingFilterLists(AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS)
        if (preferences.markBalancedDefaultsV2AppliedIfUnset()) {
            adFilterListDao.getAllFilterListsOnce()
                .filter { !it.id.startsWith("custom_") }
                .forEach { entity ->
                    val shouldEnable = entity.id in AdBlockFilterEngine.BALANCED_DEFAULT_LIST_IDS
                    if (entity.isEnabled != shouldEnable) {
                        adFilterListDao.setListEnabled(entity.id, shouldEnable)
                    }
                }
        }
    }

    suspend fun applySmartProtectionProfile(profile: SmartProtectionProfile) = withContext(Dispatchers.IO) {
        ensureDefaultAdFilterListsSeeded()
        preferences.setSmartProtectionProfile(profile)
        val allLists = adFilterListDao.getAllFilterListsOnce()
        val enabledIds = AdBlockFilterEngine.enabledListIdsForProfile(
            profile = profile,
            availableListIds = allLists.map { it.id }
        )
        // Write the whole selection in one batch. Toggling 20+ rows one by one emitted a Room
        // invalidation per row and recomposed the dashboard once per list, which is what made
        // picking a Smart Protection profile feel like the app was hanging.
        val changed = allLists
            .filter { it.isEnabled != (it.id in enabledIds) }
            .map { it.copy(isEnabled = it.id in enabledIds) }
        if (changed.isNotEmpty()) {
            adFilterListDao.upsertFilterLists(changed)
        }
        val updatedLists = adFilterListDao.getAllFilterListsOnce()
        AdBlockFilterEngine.buildMatcherSnapshotAsync(
            context,
            updatedLists,
            adCustomRuleDao.getRulesForProfileOnce(profile.name),
            profile.name
        )
    }

    suspend fun warmAdBlockMatcherAsync() = withContext(Dispatchers.IO) {
        val lists = adFilterListDao.getAllFilterListsOnce()
        AdBlockFilterEngine.buildMatcherSnapshotAsync(
            context,
            lists,
            activeCustomAdRules(),
            preferences.preferencesFlow.first().smartProtectionProfile.name
        )
    }

    suspend fun toggleAdFilterList(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val existing = adFilterListDao.getAllFilterListsOnce().firstOrNull { it.id == id }
            ?: return@withContext
        if (existing.isEnabled == enabled) return@withContext
        adFilterListDao.setListEnabled(id, enabled)
        val updatedLists = adFilterListDao.getAllFilterListsOnce()
        val profile = preferences.preferencesFlow.first().smartProtectionProfile.name
        AdBlockFilterEngine.buildMatcherSnapshot(
            context,
            updatedLists,
            adCustomRuleDao.getRulesForProfileOnce(profile),
            profile
        )
    }

    suspend fun addCustomAdFilterList(
        rawTitle: String,
        rawUrl: String,
        rawCategory: String
    ): Result<AdFilterListItem> = withContext(Dispatchers.IO) {
        val title = rawTitle.trim().ifEmpty { "Custom Filter List" }
        val url = rawUrl.trim()
        if (!url.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("Filter URL must start with https://")
            )
        }
        val parsedHost = runCatching { URL(url).host }.getOrNull().orEmpty()
        if (parsedHost.isBlank() || '.' !in parsedHost) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid HTTPS hosts or Adblock list URL")
            )
        }
        val category = rawCategory.trim().ifEmpty { "Custom" }
        val id = "custom_${System.currentTimeMillis()}"
        val entity = AdFilterListEntity(
            id = id,
            title = title,
            description = "Custom filter ($parsedHost)",
            sourceUrl = url,
            category = category,
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        )
        adFilterListDao.upsertFilterLists(listOf(entity))
        Result.success(
            AdFilterListItem(
                id = entity.id,
                title = entity.title,
                description = entity.description,
                sourceUrl = entity.sourceUrl,
                category = entity.category,
                isEnabled = entity.isEnabled,
                domainCount = entity.domainCount,
                lastSyncedAt = entity.lastSyncedAt
            )
        )
    }

    suspend fun deleteCustomAdFilterList(id: String) = withContext(Dispatchers.IO) {
        if (!id.startsWith("custom_")) return@withContext
        adFilterListDao.deleteFilterList(id)
        AdBlockFilterEngine.deleteCacheFiles(context, id)
    }

    suspend fun syncEnabledAdFilterLists(): Result<Int> = withContext(Dispatchers.IO) {
        ensureDefaultAdFilterListsSeeded()
        val allLists = adFilterListDao.getAllFilterListsOnce()
        val enabledLists = allLists.filter { it.isEnabled }
        if (enabledLists.isEmpty()) {
            val profile = preferences.preferencesFlow.first().smartProtectionProfile.name
            val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
                context,
                emptyList(),
                adCustomRuleDao.getRulesForProfileOnce(profile),
                profile
            )
            return@withContext Result.success(snapshot.totalBlockedCount)
        }

        var syncedCount = 0
        var lastError: Throwable? = null
        val now = System.currentTimeMillis()
        for (list in enabledLists) {
            adFilterListDao.updateRefreshStatus(
                id = list.id,
                status = com.aistudio.netgate.data.model.AdFilterListStatus.REFRESHING.name,
                attemptAt = now,
                error = null,
                retryCount = 0,
                nextRetryAtMs = 0L,
                backoffMs = 0L
            )
            val res = AdBlockFilterEngine.downloadAndCacheFilterList(context, list)
            res.onSuccess { domainCount ->
                adFilterListDao.updateSyncStats(list.id, domainCount, now)
                adFilterListDao.updateRefreshStatus(
                    id = list.id,
                    status = com.aistudio.netgate.data.model.AdFilterListStatus.SUCCESSFUL.name,
                    attemptAt = now,
                    error = null,
                    retryCount = 0,
                    nextRetryAtMs = 0L,
                    backoffMs = 0L
                )
                syncedCount++
            }.onFailure { err ->
                lastError = err
                adFilterListDao.updateRefreshStatus(
                    id = list.id,
                    status = com.aistudio.netgate.data.model.AdFilterListStatus.FAILED.name,
                    attemptAt = now,
                    error = AdFilterListRefreshManager.sanitizeRefreshError(err),
                    retryCount = 0,
                    nextRetryAtMs = 0L,
                    backoffMs = 0L
                )
            }
        }

        val updatedLists = adFilterListDao.getAllFilterListsOnce()
        val profile = preferences.preferencesFlow.first().smartProtectionProfile.name
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context,
            updatedLists,
            adCustomRuleDao.getRulesForProfileOnce(profile),
            profile
        )

        if (syncedCount == 0 && lastError != null) {
            Result.failure(lastError!!)
        } else {
            Result.success(snapshot.totalBlockedCount)
        }
    }

    suspend fun getLoadedAdDomainsCount(): Int = withContext(Dispatchers.IO) {
        val lists = adFilterListDao.getAllFilterListsOnce()
        AdBlockFilterEngine.getLastLoadedDomainsCount(context, lists)
    }

    fun detectCurrentNetworkType(): ActiveNetworkType {
        return detectConnectionDetails().activeNetworkType
    }

    /**
     * Last capture where a physical network was actually connected. Used while a VPN owns the
     * active network, because some devices stop reporting the underlying Wi-Fi/cellular network
     * for a moment; without this the Wi-Fi and Data chips in the UI flipped to "OFF" and the
     * Wi-Fi icons kept disappearing while switching WARP/OpenVPN profiles.
     */
    @Volatile
    private var lastStableConnectionDetails: ConnectionDetails? = null

    private fun stabilizeConnectionDetails(
        details: ConnectionDetails,
        isWifiRadioOn: Boolean,
        isMobileDataSettingOn: Boolean
    ): ConnectionDetails {
        if (details.activeNetworkType != ActiveNetworkType.NONE) {
            lastStableConnectionDetails = details
            return details
        }
        val vpnActive = runCatching {
            com.aistudio.netgate.data.network.NetworkSnapshotProvider.shared
                .snapshot(context)
                .isVpnActive
        }.getOrDefault(false)
        if (!vpnActive) {
            lastStableConnectionDetails = null
            return details
        }
        val previous = lastStableConnectionDetails ?: return details
        return previous.copy(
            isWifiRadioEnabled = isWifiRadioOn || previous.isWifiRadioEnabled,
            isMobileDataEnabled = isMobileDataSettingOn || previous.isMobileDataEnabled,
            allInterfaces = previous.allInterfaces,
            publicIp = previous.publicIp,
            wifiSafetyLevel = previous.wifiSafetyLevel,
            wifiSafetyReason = previous.wifiSafetyReason,
            wifiCaptivePortal = previous.wifiCaptivePortal,
            publicWifiSafetyVerdict = previous.publicWifiSafetyVerdict,
            publicWifiSafetyReasons = previous.publicWifiSafetyReasons,
            publicWifiSafetyActions = previous.publicWifiSafetyActions
        )
    }

    private fun enumerateNetworkInterfaces(): List<String> {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()?.mapNotNull { iface ->
                val addrs = iface.inetAddresses?.toList()?.mapNotNull { it.hostAddress }?.distinct().orEmpty()
                if (addrs.isEmpty()) null else "${iface.name}: ${addrs.joinToString(", ")}"
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    /**
     * Runs the bounded public Wi-Fi safety probes and the pure analyzer, stores the result for later
     * reads, and returns it. Safe to call repeatedly; failures degrade to inconclusive results.
     */
    suspend fun analyzePublicWifiSafety(
        securityType: String? = null,
        openNetwork: Boolean = false,
        captivePortal: Boolean = false,
        channelCongested: Boolean = false,
        localDeviceCount: Int = 0
    ): PublicWifiSafetyAnalyzer.Result {
        val dnsHijacked = try { PublicWifiProbes.checkDnsHijacked() } catch (e: Throwable) { null }
        val certState = try { PublicWifiProbes.checkTls() } catch (e: Throwable) { PublicWifiSafetyAnalyzer.CertState.UNSUPPORTED_OR_INCONCLUSIVE }
        val congested = channelCongested || try { PublicWifiProbes.isChannelCongested(context) } catch (e: Throwable) { false }
        val result = PublicWifiSafetyAnalyzer.evaluate(
            PublicWifiSafetyAnalyzer.Input(
                securityType = securityType,
                openNetwork = openNetwork,
                captivePortal = captivePortal,
                dnsHijacked = dnsHijacked,
                certState = certState,
                channelCongested = congested,
                localDeviceCount = localDeviceCount
            )
        )
        lastPublicWifiSafetyResult = result
        return result
    }

    suspend fun runPublicWifiSafetyCheck(
        securityType: String? = null,
        openNetwork: Boolean = false,
        captivePortal: Boolean = false,
        channelCongested: Boolean = false,
        localDeviceCount: Int = 0
    ): PublicWifiSafetyAnalyzer.Result =
        analyzePublicWifiSafety(securityType, openNetwork, captivePortal, channelCongested, localDeviceCount)

    suspend fun checkPublicWifiSafety(
        securityType: String? = null,
        openNetwork: Boolean = false,
        captivePortal: Boolean = false,
        channelCongested: Boolean = false,
        localDeviceCount: Int = 0
    ): PublicWifiSafetyAnalyzer.Result =
        analyzePublicWifiSafety(securityType, openNetwork, captivePortal, channelCongested, localDeviceCount)

    suspend fun analyzePublicWifiSafety(): PublicWifiSafetyAnalyzer.Result =
        analyzePublicWifiSafety(null, false, false, false, 0)

    suspend fun runPublicWifiSafetyAnalysis(
        securityType: String? = null,
        openNetwork: Boolean = false,
        captivePortal: Boolean = false,
        channelCongested: Boolean = false,
        localDeviceCount: Int = 0
    ): PublicWifiSafetyAnalyzer.Result =
        analyzePublicWifiSafety(securityType, openNetwork, captivePortal, channelCongested, localDeviceCount)

    @Volatile
    private var lastPublicWifiSafetyResult: PublicWifiSafetyAnalyzer.Result? = null

    fun lastPublicWifiSafetyResult(): PublicWifiSafetyAnalyzer.Result? = lastPublicWifiSafetyResult

    fun detectConnectionDetails(): ConnectionDetails {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        val isWifiRadioOn = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
        val isMobileDataSettingOn = runCatching {
            Settings.Global.getInt(context.contentResolver, "mobile_data", 1) == 1
        }.getOrDefault(false)

        if (cm == null) {
            return ConnectionDetails(
                isWifiRadioEnabled = isWifiRadioOn,
                isMobileDataEnabled = isMobileDataSettingOn,
                allInterfaces = enumerateNetworkInterfaces()
            )
        }

        var wifiNetwork: Network? = null
        var wifiCaps: NetworkCapabilities? = null
        var cellNetwork: Network? = null
        var cellCaps: NetworkCapabilities? = null
        var otherNetwork: Network? = null
        var otherCaps: NetworkCapabilities? = null

        @Suppress("DEPRECATION")
        val allNetworks = runCatching { cm.allNetworks }.getOrDefault(emptyArray())
        for (net in allNetworks) {
            val caps = cm.getNetworkCapabilities(net) ?: continue
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) continue
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                    wifiNetwork = net
                    wifiCaps = caps
                }
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                    cellNetwork = net
                    cellCaps = caps
                }
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                    otherNetwork = net
                    otherCaps = caps
                }
            }
        }

        // Fallback to activeNetwork if it is not our VPN
        if (wifiNetwork == null && cellNetwork == null && otherNetwork == null) {
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            if (active != null && caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                        wifiNetwork = active
                        wifiCaps = caps
                    }
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                        cellNetwork = active
                        cellCaps = caps
                    }
                    else -> {
                        otherNetwork = active
                        otherCaps = caps
                    }
                }
            }
        }

        val activeType = when {
            wifiNetwork != null -> ActiveNetworkType.WIFI
            cellNetwork != null -> ActiveNetworkType.MOBILE_DATA
            otherNetwork != null -> ActiveNetworkType.OTHER
            else -> ActiveNetworkType.NONE
        }

        val primaryNet = wifiNetwork ?: cellNetwork ?: otherNetwork
        val primaryCaps = wifiCaps ?: cellCaps ?: otherCaps
        val linkProps: LinkProperties? = primaryNet?.let { runCatching { cm.getLinkProperties(it) }.getOrNull() }

        val ipv4 = linkProps?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }
            ?.address?.hostAddress
        val ipv6 = linkProps?.linkAddresses
            ?.firstOrNull { it.address is Inet6Address && !it.address.isLinkLocalAddress }
            ?.address?.hostAddress
            ?: linkProps?.linkAddresses?.firstOrNull { it.address is Inet6Address }?.address?.hostAddress

        val gateway = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway != null }
            ?.gateway?.hostAddress

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            .orEmpty()

        val wifiInfo: WifiInfo? = if (wifiNetwork != null) {
            val transportWifi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                wifiCaps?.transportInfo as? WifiInfo
            } else {
                null
            }
            @Suppress("DEPRECATION")
            transportWifi ?: runCatching { wifiManager?.connectionInfo }.getOrNull()
        } else {
            null
        }

        val rssi = wifiInfo?.rssi?.takeIf { it in -120..-1 }
        val signalLabel = rssi?.let {
            when {
                it >= -55 -> "Excellent"
                it >= -67 -> "Good"
                it >= -75 -> "Fair"
                else -> "Weak"
            }
        }
        val freq = wifiInfo?.frequency?.takeIf { it > 0 }
        val bandLabel = freq?.let {
            when {
                it >= 5925 -> "6 GHz"
                it >= 4900 -> "5 GHz"
                it >= 2400 -> "2.4 GHz"
                else -> "$it MHz"
            }
        }
        val linkSpeed = wifiInfo?.linkSpeed?.takeIf { it > 0 }
        val rxLinkSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.rxLinkSpeedMbps?.takeIf { it > 0 }
        } else {
            null
        }
        val wifiStandardLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiInfo != null) {
            when (wifiInfo.wifiStandard) {
                ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 (802.11ax)"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                ScanResult.WIFI_STANDARD_LEGACY -> "Legacy (802.11a/b/g)"
                else -> null
            }
        } else {
            null
        }

        val rawSsid = runCatching { wifiInfo?.ssid }.getOrNull()
        val cleanSsid = sanitizeWifiSsid(rawSsid)
        val cleanBssid = runCatching { wifiInfo?.bssid }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" }
        val channel = frequencyToWifiChannel(freq)
        val securityLabel = resolveWifiSecurityLabel(wifiInfo)
        val wifiCaptivePortal = wifiCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val wifiSafety = WifiSafetyChecker.evaluate(securityLabel, securityLabel == "Open", wifiCaptivePortal)
        val publicWifiSafety = lastPublicWifiSafetyResult
        val privateDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.isPrivateDnsActive == true
        } else {
            false
        }
        val vpnActive = runCatching {
            cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
        }.getOrDefault(false)
        val proxyConfigured = runCatching { android.net.Proxy.getDefaultHost()?.isNotBlank() == true }.getOrDefault(false)
        val networkExposure = com.aistudio.netgate.security.NetworkExposureChecker.evaluate(
            vpnActive = vpnActive,
            proxyConfigured = proxyConfigured,
            privateDnsActive = privateDnsActive
        )
        val privateDnsServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.privateDnsServerName
        } else {
            null
        }
        val privateDnsMode = runCatching {
            Settings.Global.getString(context.contentResolver, "private_dns_mode")
        }.getOrNull()
        val privateDnsSpecifier = runCatching {
            Settings.Global.getString(context.contentResolver, "private_dns_specifier")
        }.getOrNull()
        val resolvedPrivateDnsHost = privateDnsServer
            ?: privateDnsSpecifier?.takeIf { privateDnsMode == "hostname" && it.isNotBlank() }

        return stabilizeConnectionDetails(
            ConnectionDetails(
                activeNetworkType = activeType,
                isWifiRadioEnabled = isWifiRadioOn || wifiNetwork != null,
                isWifiConnected = wifiNetwork != null,
                isMobileDataEnabled = isMobileDataSettingOn || cellNetwork != null,
                isMobileDataConnected = cellNetwork != null,
                interfaceName = linkProps?.interfaceName,
                ipv4Address = ipv4,
                ipv6Address = ipv6,
                gatewayAddress = gateway,
                dnsServers = dnsServers,
                isMetered = primaryCaps?.let { !it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) } ?: false,
                isValidated = primaryCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ?: false,
                downstreamKbps = primaryCaps?.linkDownstreamBandwidthKbps ?: 0,
                upstreamKbps = primaryCaps?.linkUpstreamBandwidthKbps ?: 0,
                isPrivateDnsActive = privateDnsActive || (privateDnsMode == "hostname" && !resolvedPrivateDnsHost.isNullOrBlank()),
                privateDnsHostname = resolvedPrivateDnsHost,
                privateDnsMode = privateDnsMode,
                wifiSsid = cleanSsid,
                wifiBssid = cleanBssid,
                wifiRssiDbm = rssi,
                wifiSignalLabel = signalLabel,
                wifiLinkSpeedMbps = linkSpeed,
                wifiRxLinkSpeedMbps = rxLinkSpeed,
                wifiFrequencyMhz = freq,
                wifiChannel = channel,
                wifiBandLabel = bandLabel,
                wifiStandardLabel = wifiStandardLabel,
                wifiSecurityLabel = securityLabel,
                                wifiSafetyLevel = wifiSafety.level.name,
                wifiSafetyReason = wifiSafety.reason,
                wifiCaptivePortal = wifiCaptivePortal,
                publicWifiSafetyVerdict = publicWifiSafety?.verdict?.name,
                publicWifiSafetyReasons = publicWifiSafety?.reasons ?: emptyList(),
                publicWifiSafetyActions = publicWifiSafety?.actions ?: emptyList(),
                networkExposureLevel = networkExposure.level.name,
                networkExposureReason = networkExposure.reason,
                allInterfaces = enumerateNetworkInterfaces()
            ),
            isWifiRadioOn = isWifiRadioOn,
            isMobileDataSettingOn = isMobileDataSettingOn
        )
    }

    suspend fun fetchPublicIp(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = java.net.URL("https://api.ipify.org?format=text")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.requestMethod = "GET"
            conn.inputStream.bufferedReader().use { it.readText().trim() }.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun inspectWifiDiagnostics(
        observedSaved: List<SavedWifiNetworkInfo>
    ): WifiDiagnosticsUiState = withContext(Dispatchers.IO) {
        val details = detectConnectionDetails()
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val hasLocationPermission = LocationAccessPermission.isGranted(context)
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasWifiStatePermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_WIFI_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val canReadWifiLocationData =
            hasLocationPermission && (hasFineLocation || hasCoarseLocation)

        val nowMs = System.currentTimeMillis()

        val scanResults = if (canReadWifiLocationData && wifiManager != null) {
            runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        // Best live scan match per SSID & per BSSID (strongest RSSI) for enriching saved/connected metadata
        val bestScanBySsid = LinkedHashMap<String, SavedWifiNetworkInfo>()
        val bestScanByBssid = LinkedHashMap<String, SavedWifiNetworkInfo>()
        for (scan in scanResults) {
            @Suppress("DEPRECATION")
            val rawName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                scan.wifiSsid?.toString() ?: scan.SSID
            } else {
                scan.SSID
            }
            val ssid = sanitizeWifiSsid(rawName) ?: continue
            val freq = scan.frequency.takeIf { it > 0 }
            val rssi = scan.level.takeIf { it in -120..-1 }
            val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                wifiStandardLabelFromCode(scan.wifiStandard)
            } else {
                inferLegacyStandard(freq, scan.channelWidth)
            }
            val candidate = SavedWifiNetworkInfo(
                ssid = ssid,
                bssid = scan.BSSID.orEmpty(),
                standardLabel = standard,
                frequencyMhz = freq,
                bandLabel = wifiBandFromFrequency(freq),
                channel = frequencyToWifiChannel(freq),
                rssiDbm = rssi,
                linkSpeedMbps = null,
                rxLinkSpeedMbps = null,
                quality = classifyWifiSignalQuality(rssi),
                securityLabel = wifiCapabilitiesToSecurityLabel(scan.capabilities),
                isCurrentlyConnected = false,
                isSavedOnDevice = false,
                sourceLabel = "Nearby Wi-Fi",
                lastSeenAtMs = nowMs
            )
            val existing = bestScanBySsid[ssid.lowercase()]
            if (existing == null || (candidate.rssiDbm ?: -120) > (existing.rssiDbm ?: -120)) {
                bestScanBySsid[ssid.lowercase()] = candidate
            }
            val bssidKey = candidate.bssid.trim().lowercase()
            if (bssidKey.isNotBlank()) {
                val existingBssid = bestScanByBssid[bssidKey]
                if (existingBssid == null || (candidate.rssiDbm ?: -120) > (existingBssid.rssiDbm ?: -120)) {
                    bestScanByBssid[bssidKey] = candidate
                }
            }
        }

        val connectedWifi = if (details.isWifiConnected) {
            val resolvedSsid = details.wifiSsid ?: "SSID Hidden"
            val scanMatch = details.wifiSsid?.let { bestScanBySsid[it.lowercase()] }
                ?: details.wifiBssid?.let { bestScanByBssid[it.trim().lowercase()] }
            val observedMatch = details.wifiSsid?.let { ssid ->
                observedSaved.firstOrNull { it.ssid.equals(ssid, ignoreCase = true) }
            }
            val entry = SavedWifiNetworkInfo(
                ssid = resolvedSsid,
                bssid = details.wifiBssid ?: scanMatch?.bssid.orEmpty(),
                standardLabel = details.wifiStandardLabel ?: scanMatch?.standardLabel ?: "Wi-Fi",
                frequencyMhz = details.wifiFrequencyMhz ?: scanMatch?.frequencyMhz,
                bandLabel = details.wifiBandLabel ?: scanMatch?.bandLabel,
                channel = details.wifiChannel ?: scanMatch?.channel,
                rssiDbm = details.wifiRssiDbm ?: scanMatch?.rssiDbm,
                linkSpeedMbps = details.wifiLinkSpeedMbps,
                rxLinkSpeedMbps = details.wifiRxLinkSpeedMbps,
                quality = classifyWifiSignalQuality(details.wifiRssiDbm ?: scanMatch?.rssiDbm),
                securityLabel = details.wifiSecurityLabel?.takeIf { it.isNotBlank() }
                    ?: scanMatch?.securityLabel?.takeIf { it.isNotBlank() }
                    ?: observedMatch?.securityLabel.orEmpty(),
                isCurrentlyConnected = true,
                isSavedOnDevice = true,
                sourceLabel = "Connected & Saved",
                lastSeenAtMs = nowMs
            )
            if (!details.wifiSsid.isNullOrBlank()) {
                runCatching { preferences.recordObservedWifi(entry) }
            }
            entry
        } else {
            null
        }

        // Real OS configured networks (available on Android < 10; callerConfiguredNetworks on Android 13+)
        val osConfiguredSsids = LinkedHashSet<String>()
        var hasFullOsSavedList = false
        if (wifiManager != null && canReadWifiLocationData) {
            @Suppress("DEPRECATION")
            val legacyConfigured = runCatching { wifiManager.configuredNetworks }.getOrDefault(emptyList())
            if (!legacyConfigured.isNullOrEmpty()) {
                hasFullOsSavedList = true
                for (cfg in legacyConfigured) {
                    @Suppress("DEPRECATION")
                    sanitizeWifiSsid(cfg.SSID)?.let { osConfiguredSsids.add(it) }
                }
            }
            // callerConfiguredNetworks needs ACCESS_WIFI_STATE (normal), not Location. It still
            // returns only caller-owned networks and raises SecurityException for other callers.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hasWifiStatePermission) {
                val callerConfigs = runCatching { wifiManager.callerConfiguredNetworks }.getOrDefault(emptyList())
                for (cfg in callerConfigs) {
                    @Suppress("DEPRECATION")
                    sanitizeWifiSsid(cfg.SSID)?.let { osConfiguredSsids.add(it) }
                }
            }
        }

        val savedMap = LinkedHashMap<String, SavedWifiNetworkInfo>()
        if (connectedWifi != null && !details.wifiSsid.isNullOrBlank()) {
            savedMap[connectedWifi.ssid.lowercase()] = connectedWifi
        }
        for (ssid in osConfiguredSsids) {
            val key = ssid.lowercase()
            val liveScan = bestScanBySsid[key]
            val prevObserved = observedSaved.firstOrNull { it.ssid.equals(ssid, ignoreCase = true) }
            val existing = savedMap[key]
            if (existing == null) {
                savedMap[key] = SavedWifiNetworkInfo(
                    ssid = ssid,
                    bssid = liveScan?.bssid ?: prevObserved?.bssid.orEmpty(),
                    standardLabel = liveScan?.standardLabel ?: prevObserved?.standardLabel ?: "Wi-Fi",
                    frequencyMhz = liveScan?.frequencyMhz ?: prevObserved?.frequencyMhz,
                    bandLabel = liveScan?.bandLabel ?: prevObserved?.bandLabel,
                    channel = liveScan?.channel ?: prevObserved?.channel,
                    rssiDbm = liveScan?.rssiDbm ?: prevObserved?.rssiDbm,
                    linkSpeedMbps = prevObserved?.linkSpeedMbps,
                    rxLinkSpeedMbps = prevObserved?.rxLinkSpeedMbps,
                    quality = classifyWifiSignalQuality(liveScan?.rssiDbm ?: prevObserved?.rssiDbm),
                    securityLabel = liveScan?.securityLabel?.ifBlank { prevObserved?.securityLabel.orEmpty() }
                        ?: prevObserved?.securityLabel.orEmpty(),
                    isCurrentlyConnected = false,
                    isSavedOnDevice = true,
                    sourceLabel = if (liveScan != null) "Device Saved • In Range" else "Device Saved",
                    lastSeenAtMs = liveScan?.lastSeenAtMs ?: prevObserved?.lastSeenAtMs ?: nowMs
                )
            }
        }
        for (obs in observedSaved) {
            val key = obs.ssid.lowercase()
            if (key in savedMap) continue
            val liveScan = bestScanBySsid[key]
            val mergedRssi = liveScan?.rssiDbm ?: obs.rssiDbm
            savedMap[key] = obs.copy(
                bssid = liveScan?.bssid?.ifBlank { obs.bssid } ?: obs.bssid,
                standardLabel = liveScan?.standardLabel ?: obs.standardLabel,
                frequencyMhz = liveScan?.frequencyMhz ?: obs.frequencyMhz,
                bandLabel = liveScan?.bandLabel ?: obs.bandLabel,
                channel = liveScan?.channel ?: obs.channel,
                rssiDbm = mergedRssi,
                quality = classifyWifiSignalQuality(mergedRssi),
                securityLabel = liveScan?.securityLabel?.ifBlank { obs.securityLabel } ?: obs.securityLabel,
                isCurrentlyConnected = false,
                isSavedOnDevice = true,
                sourceLabel = if (liveScan != null) "Saved on Device • In Range" else "Saved on Device",
                lastSeenAtMs = liveScan?.lastSeenAtMs ?: obs.lastSeenAtMs
            )
        }

        val savedNetworks = savedMap.values.sortedWith(
            compareByDescending<SavedWifiNetworkInfo> { it.isCurrentlyConnected }
                .thenByDescending { it.rssiDbm ?: Int.MIN_VALUE }
                .thenByDescending { it.lastSeenAtMs }
        )

        val nearbyNetworks = bestScanBySsid.values
            .filter { scan ->
                val lower = scan.ssid.lowercase()
                lower != details.wifiSsid?.lowercase() && lower !in savedMap
            }
            .sortedByDescending { it.rssiDbm ?: Int.MIN_VALUE }

        val accessStatus = when {
            !hasLocationPermission -> WifiSavedAccessStatus.PERMISSION_NEEDED
            hasFullOsSavedList -> WifiSavedAccessStatus.FULL_OS_LIST
            else -> WifiSavedAccessStatus.SCOPED_ANDROID_10_PLUS
        }

        val statusNote = when (accessStatus) {
            WifiSavedAccessStatus.PERMISSION_NEEDED ->
                "Grant Location permission so Android lets NetGate reveal the active Wi-Fi name (SSID), scan nearby networks, and record device Wi-Fi profiles with live frequency & signal stats."
            WifiSavedAccessStatus.FULL_OS_LIST ->
                "Showing saved system Wi-Fi profiles enriched with live band, standard, link speed, and signal quality."
            WifiSavedAccessStatus.SCOPED_ANDROID_10_PLUS ->
                "Android 10+ limits third-party apps from reading the full system Wi-Fi password list. NetGate lists live connected & previously observed device Wi-Fi networks plus nearby scan metrics; tap Android Wi-Fi Settings to manage all saved credentials."
        }

        WifiDiagnosticsUiState(
            isRefreshing = false,
            isWifiEnabled = details.isWifiRadioEnabled,
            hasLocationPermission = hasLocationPermission,
            accessStatus = accessStatus,
            connectedWifi = connectedWifi,
            savedNetworks = savedNetworks,
            nearbyNetworks = nearbyNetworks,
            lastUpdatedAtMs = nowMs,
            statusNote = statusNote
        )
    }

    private fun sanitizeWifiSsid(raw: String?): String? {
        val clean = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"")?.trim().orEmpty()
        if (clean.isEmpty()) return null
        if (clean.equals("<unknown ssid>", ignoreCase = true)) return null
        if (clean.equals("0x", ignoreCase = true)) return null
        return clean
    }

    private fun resolveWifiSecurityLabel(wifiInfo: WifiInfo?): String? {
        if (wifiInfo == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return when (wifiInfo.currentSecurityType) {
            WifiInfo.SECURITY_TYPE_SAE -> "WPA3-SAE"
            WifiInfo.SECURITY_TYPE_PSK -> "WPA2-PSK"
            WifiInfo.SECURITY_TYPE_EAP -> "WPA2 Enterprise"
            WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE,
            WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT -> "WPA3 Enterprise"
            WifiInfo.SECURITY_TYPE_OWE -> "OWE (Enhanced Open)"
            WifiInfo.SECURITY_TYPE_OPEN -> "Open"
            WifiInfo.SECURITY_TYPE_WEP -> "WEP (Legacy)"
            WifiInfo.SECURITY_TYPE_WAPI_PSK -> "WAPI-PSK"
            else -> null
        }
    }

    private fun inferLegacyStandard(frequencyMhz: Int?, channelWidth: Int): String {
        return when {
            frequencyMhz != null && frequencyMhz >= 5925 -> "Wi-Fi 6E (6 GHz)"
            frequencyMhz != null && frequencyMhz >= 4900 && channelWidth >= ScanResult.CHANNEL_WIDTH_80MHZ -> "Wi-Fi 5/6 (802.11ac/ax)"
            frequencyMhz != null && frequencyMhz >= 4900 -> "Wi-Fi 5 (802.11ac)"
            frequencyMhz != null && frequencyMhz >= 2400 -> "Wi-Fi 4 (802.11n)"
            else -> "Wi-Fi"
        }
    }

    suspend fun runDnsLeakTest(
        prefs: FirewallPreferencesState,
        vpnState: VpnRuntimeState,
        connectionDetails: ConnectionDetails
    ): DnsLeakTestState = DnsLeakTester.runDiagnostic(
        context = context,
        prefs = prefs,
        vpnState = vpnState,
        connectionDetails = connectionDetails
    )

    suspend fun runLiveDnsCheck(
        prefs: FirewallPreferencesState,
        vpnState: VpnRuntimeState,
        connectionDetails: ConnectionDetails
    ): DnsCheckState = DnsConnectionChecker.runLiveDnsCheck(
        context = context,
        prefs = prefs,
        vpnState = vpnState,
        connectionDetails = connectionDetails
    )

    suspend fun testCloudflareDohLatency(
        dohEndpointUrl: String = "https://1.1.1.1/dns-query"
    ): Result<Int> = withContext(Dispatchers.IO) {
        val sampleQuery = byteArrayOf(
            0x19, 0x73,
            0x01, 0x00,
            0x00, 0x01,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x0A, 'c'.code.toByte(), 'l'.code.toByte(), 'o'.code.toByte(), 'u'.code.toByte(),
            'd'.code.toByte(), 'f'.code.toByte(), 'l'.code.toByte(), 'a'.code.toByte(),
            'r'.code.toByte(), 'e'.code.toByte(),
            0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0x00,
            0x00, 0x01,
            0x00, 0x01
        )
        try {
            val startNs = System.nanoTime()
            val resp = AdBlockFilterEngine.forwardDnsOverHttps(sampleQuery, dohEndpointUrl)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            if (resp != null && resp.size >= 12) {
                Result.success(elapsedMs)
            } else {
                Result.failure(IllegalStateException("DoH endpoint unreachable: $dohEndpointUrl"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isFirewallEnabledOnce(): Boolean = preferencesFlow.first().isFirewallEnabled

    fun hasUsageStatsPermission(): Boolean {
        return com.aistudio.netgate.data.network.UsageStatsPermission.check(context) == true
    }

    suspend fun clearTrafficHistory() {
        trafficUsageDao.clearHistory()
    }

    suspend fun clearConnectionHistory() = withContext(Dispatchers.IO) {
        connectionHistoryDao.clearAll()
        ConnectionMonitorHub.clearLiveFeed()
    }

    suspend fun runDeviceSecurityAudit(
        recentConnections: List<SiteConnectionRecord>
    ): DeviceSecurityAuditReport = withContext(Dispatchers.IO) {
        SecurityAuditEngine.runDeviceSecurityAudit(context, recentConnections)
    }

    suspend fun setDeepMonitorEnabled(enabled: Boolean) {
        preferences.setDeepMonitorEnabled(enabled)
    }

    /**
     * A usage sync costs 2 NetworkStats queries for the range, 2 per day for the 7-day history, and a
     * full rewrite of `app_traffic_usage`; that rewrite invalidates every dashboard flow, rebuilding the
     * per-app list and the summary. Reopening the app used to pay all of it again for data that had not
     * moved, so a sync that succeeded recently is reused unless the user asks for one explicitly.
     */
    private val usageSyncLock = Any()
    private var lastUsageSyncAtMs = 0L
    private var lastUsageSyncPeriodDays = -1

    suspend fun syncNetworkTrafficUsageToRoom(
        installedApps: List<InstalledAppInfo>,
        periodDays: Int,
        force: Boolean = false
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) {
            return@withContext Result.failure(SecurityException("Usage Access permission required"))
        }

        val requestedAtMs = System.currentTimeMillis()
        val cachedIsFresh = synchronized(usageSyncLock) {
            !force &&
                periodDays == lastUsageSyncPeriodDays &&
                shouldSkipUsageSync(lastUsageSyncAtMs, requestedAtMs)
        }
        if (cachedIsFresh) {
            val rows = runCatching { trafficUsageDao.countUsageRows() }.getOrDefault(0)
            if (rows > 0) return@withContext Result.success(0)
        }
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return@withContext Result.failure(IllegalStateException("NetworkStatsManager unavailable"))

        try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - periodDays.toLong() * 86_400_000L

            @Suppress("DEPRECATION")
            val wifiByUid = queryRxTxByUid(nsm, ConnectivityManager.TYPE_WIFI, startTime, endTime)
            @Suppress("DEPRECATION")
            val mobileByUid = queryRxTxByUid(nsm, ConnectivityManager.TYPE_MOBILE, startTime, endTime)

            val pm = context.packageManager
            val existingRules = ruleDao.getAllRulesOnce().associateBy { it.packageName }

            // Map installed apps to their Linux UID; attribute shared-UID traffic once to avoid double counting.
            val appsByUid = mutableMapOf<Int, MutableList<InstalledAppInfo>>()
            for (app in installedApps) {
                val uid = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(
                            app.packageName,
                            PackageManager.ApplicationInfoFlags.of(0L)
                        ).uid
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(app.packageName, 0).uid
                    }
                }.getOrNull() ?: continue
                appsByUid.getOrPut(uid) { mutableListOf() }.add(app)
            }

            val entities = mutableListOf<AppTrafficUsageEntity>()
            val primaryPkgByUid = mutableMapOf<Int, String>()
            val syncedAt = System.currentTimeMillis()
            for ((uid, group) in appsByUid) {
                val primaryPkg = group.firstOrNull { app ->
                    val rule = existingRules[app.packageName]
                    rule != null && (rule.blockWifi || rule.blockMobileData)
                }?.packageName ?: group.first().packageName
                primaryPkgByUid[uid] = primaryPkg

                val wifiStats = wifiByUid[uid] ?: RxTxBytes()
                val mobileStats = mobileByUid[uid] ?: RxTxBytes()

                for (app in group) {
                    val isPrimary = app.packageName == primaryPkg
                    val wRx = if (isPrimary) wifiStats.rxBytes else 0L
                    val wTx = if (isPrimary) wifiStats.txBytes else 0L
                    val mRx = if (isPrimary) mobileStats.rxBytes else 0L
                    val mTx = if (isPrimary) mobileStats.txBytes else 0L

                    entities.add(
                        AppTrafficUsageEntity(
                            packageName = app.packageName,
                            wifiBytes = wRx + wTx,
                            mobileBytes = mRx + mTx,
                            wifiRxBytes = wRx,
                            wifiTxBytes = wTx,
                            mobileRxBytes = mRx,
                            mobileTxBytes = mTx,
                            periodDays = periodDays,
                            syncedAt = syncedAt
                        )
                    )
                }
            }

            trafficUsageDao.replaceSnapshot(entities)

            // Also persist per-day historical Rx/Tx records in Room (preserved across syncs).
            val historyEntries = mutableListOf<AppTrafficHistoryEntity>()
            val daysToSyncHistory = minOf(periodDays, 7).coerceAtLeast(1)
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayMidnightMs = cal.timeInMillis
            val tzOffsetMs = cal.timeZone.getOffset(syncedAt).toLong()

            for (offset in 0 until daysToSyncHistory) {
                val dayStart = todayMidnightMs - offset.toLong() * 86_400_000L
                val dayEnd = if (offset == 0) syncedAt else (dayStart + 86_400_000L - 1L)
                val epochDay = (dayStart + tzOffsetMs) / 86_400_000L

                @Suppress("DEPRECATION")
                val dayWifi = queryRxTxByUid(nsm, ConnectivityManager.TYPE_WIFI, dayStart, dayEnd)
                @Suppress("DEPRECATION")
                val dayMobile = queryRxTxByUid(nsm, ConnectivityManager.TYPE_MOBILE, dayStart, dayEnd)

                val activeUids = dayWifi.keys + dayMobile.keys
                for (uid in activeUids) {
                    val pkg = primaryPkgByUid[uid] ?: continue
                    val w = dayWifi[uid] ?: RxTxBytes()
                    val m = dayMobile[uid] ?: RxTxBytes()
                    if (w.total + m.total > 0L) {
                        historyEntries.add(
                            AppTrafficHistoryEntity(
                                dateEpochDay = epochDay,
                                packageName = pkg,
                                wifiRxBytes = w.rxBytes,
                                wifiTxBytes = w.txBytes,
                                mobileRxBytes = m.rxBytes,
                                mobileTxBytes = m.txBytes,
                                recordedAt = syncedAt
                            )
                        )
                    }
                }
            }

            if (historyEntries.isNotEmpty()) {
                trafficUsageDao.upsertHistoryEntries(historyEntries)
            }

            synchronized(usageSyncLock) {
                lastUsageSyncAtMs = System.currentTimeMillis()
                lastUsageSyncPeriodDays = periodDays
            }

            Result.success(entities.size)
        } catch (se: SecurityException) {
            Result.failure(se)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class RxTxBytes(
        val rxBytes: Long = 0L,
        val txBytes: Long = 0L
    ) {
        val total: Long get() = rxBytes + txBytes
    }

    /** Window in which a completed usage sync is reused instead of re-querying the OS. */
    internal companion object {
        internal const val USAGE_SYNC_REUSE_WINDOW_MS = 60_000L

        fun gateUsage(
            hasAccess: Boolean,
            map: Map<String, AppUsageToday>
        ): Map<String, AppUsageToday> = if (hasAccess) map else emptyMap()
    }

    private fun queryRxTxByUid(
        nsm: NetworkStatsManager,
        networkType: Int,
        startTime: Long,
        endTime: Long
    ): Map<Int, RxTxBytes> {
        val result = mutableMapOf<Int, RxTxBytes>()
        var stats: NetworkStats? = null
        try {
            stats = nsm.querySummary(networkType, null, startTime, endTime)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                if (stats.getNextBucket(bucket)) {
                    val uid = bucket.uid
                    val rx = bucket.rxBytes.coerceAtLeast(0L)
                    val tx = bucket.txBytes.coerceAtLeast(0L)
                    if (rx > 0L || tx > 0L) {
                        val prev = result[uid] ?: RxTxBytes()
                        result[uid] = RxTxBytes(
                            rxBytes = prev.rxBytes + rx,
                            txBytes = prev.txBytes + tx
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            throw SecurityException("Usage Access permission required")
        } catch (_: Exception) {
            // Best effort if one transport is unavailable on this device
        } finally {
            runCatching { stats?.close() }
        }
        return result
    }

}

/**
 * Whether a usage sync may be answered from the snapshot already in Room.
 *
 * Only a *completed* sync counts ([lastSyncAtMs] is set after the write), and a clock that moved
 * backwards (time change, restore) is treated as stale rather than fresh so the sync runs again.
 */
internal fun shouldSkipUsageSync(
    lastSyncAtMs: Long,
    nowMs: Long,
    reuseWindowMs: Long = FirewallRepository.USAGE_SYNC_REUSE_WINDOW_MS
): Boolean {
    if (lastSyncAtMs <= 0L) return false
    val age = nowMs - lastSyncAtMs
    return age in 0 until reuseWindowMs
}
