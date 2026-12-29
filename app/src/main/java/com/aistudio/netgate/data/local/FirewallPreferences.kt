package com.aistudio.netgate.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aistudio.netgate.data.model.AppIconStyle
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.DataSpikeAlertState
import com.aistudio.netgate.data.model.DataUsageLimitPeriod
import com.aistudio.netgate.data.model.DataUsageLimitState
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HapticFeedbackStrength
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.SniProxyPreset
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.WifiSignalQuality
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.data.model.SavedWifiNetworkInfo
import com.aistudio.netgate.data.model.WifiProfile
import com.aistudio.netgate.data.model.classifyWifiSignalQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.firewallDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "netgate_preferences",
    // A truncated/corrupt preferences file must not crash-loop the app: reset to
    // empty preferences (all existing keys then fall back to their defaults).
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class FirewallPreferences private constructor(
    private val context: Context,
    private val injectedDataStore: DataStore<Preferences>?
) {

    constructor(context: Context) : this(context, null)

    private val rawDataStore: DataStore<Preferences> by lazy {
        injectedDataStore ?: context.firewallDataStore
    }

    private val dataStore: DataStore<Preferences> by lazy {
        LockedDataStore(rawDataStore)
    }

    private object Keys {
        val IS_FIREWALL_ENABLED = booleanPreferencesKey("is_firewall_enabled")
        val SHOW_OFFLINE_APPS = booleanPreferencesKey("show_offline_apps")
        val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        val DEFAULT_BLOCK_WIFI = booleanPreferencesKey("default_block_wifi")
        val DEFAULT_BLOCK_DATA = booleanPreferencesKey("default_block_data")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val WEBSITE_FILTER_MODE = stringPreferencesKey("website_filter_mode")
        val WEBSITE_BYPASS_PACKAGES = stringSetPreferencesKey("website_bypass_packages")
        val IS_AD_BLOCKER_ENABLED = booleanPreferencesKey("is_ad_blocker_enabled")
        val SMART_PROTECTION_PROFILE = stringPreferencesKey("smart_protection_profile")
        val BALANCED_DEFAULTS_V2_APPLIED = booleanPreferencesKey("balanced_defaults_v2_applied")
        val IS_ESSENTIAL_PASSTHROUGH_ENABLED = booleanPreferencesKey("is_essential_passthrough_enabled")
        val USE_DOH_UPSTREAM = booleanPreferencesKey("use_doh_upstream")
        val LIFETIME_ADS_BLOCKED_COUNT = longPreferencesKey("lifetime_ads_blocked_count")
        val SELECTED_UPSTREAM_DNS = stringPreferencesKey("selected_upstream_dns")
        val CUSTOM_DOH_URL = stringPreferencesKey("custom_doh_url")
        val CUSTOM_UDP_DNS_IP = stringPreferencesKey("custom_udp_dns_ip")
        val IS_HTTPS_PROXY_ENABLED = booleanPreferencesKey("is_https_proxy_enabled")
        val HTTPS_PROXY_PORT = intPreferencesKey("https_proxy_port")
        val IS_PROXY_STRIP_TRACKING_PARAMS = booleanPreferencesKey("is_proxy_strip_tracking_params")
        val IS_SAFE_SEARCH_ENABLED = booleanPreferencesKey("is_safe_search_enabled")
        val YOUTUBE_RESTRICTED_MODE = stringPreferencesKey("youtube_restricted_mode")
        val IS_YOUTUBE_AD_BLOCK_ENABLED = booleanPreferencesKey("is_youtube_ad_block_enabled")
        val SNI_PROXY_PRESET = stringPreferencesKey("sni_proxy_preset")
        val CUSTOM_SNI_PROXY_HOST = stringPreferencesKey("custom_sni_proxy_host")
        val CUSTOM_SNI_PROXY_PORT = intPreferencesKey("custom_sni_proxy_port")
        val IS_STATUS_BAR_SPEED_ENABLED = booleanPreferencesKey("is_status_bar_speed_enabled")
        val STATUS_BAR_SPEED_STYLE = stringPreferencesKey("status_bar_speed_style")
        val SHOW_STATUS_BAR_DAILY_USAGE = booleanPreferencesKey("show_status_bar_daily_usage")
        val IS_DEEP_MONITOR_ENABLED = booleanPreferencesKey("is_deep_monitor_enabled")
        val BLUR_ENGINE_STYLE = stringPreferencesKey("blur_engine_style")
        val BLUR_ENGINE_STYLE_MIGRATION_V2 = booleanPreferencesKey("blur_engine_style_migration_v2")
        val BLUR_ENGINE_STYLE_MIGRATION_V3 = booleanPreferencesKey("blur_engine_style_migration_v3")
        val THEME_STYLE_MIGRATION_V4 = booleanPreferencesKey("theme_style_migration_v4")
        val BLUR_INTENSITY = floatPreferencesKey("blur_intensity")
        val IS_BLUR_ANIMATION_ENABLED = booleanPreferencesKey("is_blur_animation_enabled")
        val VISUAL_PERFORMANCE_PRIORITY = stringPreferencesKey("visual_performance_priority")
        val BACKGROUND_ANIMATION = stringPreferencesKey("background_animation")
        val BACKGROUND_ANIMATION_SPEED = floatPreferencesKey("background_animation_speed")
        val BACKGROUND_PARALLAX_ENABLED = booleanPreferencesKey("background_parallax_enabled")
        val BACKGROUND_SEASONAL_ENABLED = booleanPreferencesKey("background_seasonal_enabled")
        val APP_ICON_STYLE = stringPreferencesKey("app_icon_style")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val HAPTIC_FEEDBACK_STRENGTH = stringPreferencesKey("haptic_feedback_strength")
        val HAPTIC_NAV_ENABLED = booleanPreferencesKey("haptic_nav_enabled")
        val HAPTIC_CONTROLS_ENABLED = booleanPreferencesKey("haptic_controls_enabled")
        val HAPTIC_ALERTS_ENABLED = booleanPreferencesKey("haptic_alerts_enabled")
        val HAPTIC_CARD_TOUCH_ENABLED = booleanPreferencesKey("haptic_card_touch_enabled")
        val HOTSPOT_PROXY_ENABLED = booleanPreferencesKey("hotspot_proxy_enabled")
        val HOTSPOT_PROXY_PORT = intPreferencesKey("hotspot_proxy_port")
        val HOTSPOT_APPLY_NETGATE_FILTERS = booleanPreferencesKey("hotspot_apply_netgate_filters")
        val HOTSPOT_BLOCKED_CLIENT_IPS = stringSetPreferencesKey("hotspot_blocked_client_ips")
        val HOTSPOT_CLIENT_CAPS_SET = stringSetPreferencesKey("hotspot_client_caps_set")
        val HOTSPOT_CLIENT_LABELS_SET = stringSetPreferencesKey("hotspot_client_labels_set")
        val GLOBAL_WIFI_BLOCKED = booleanPreferencesKey("global_wifi_blocked")
        val GLOBAL_WIFI_TIMER_EXPIRES_AT = longPreferencesKey("global_wifi_timer_expires_at")
        val GLOBAL_WIFI_TIMER_DURATION_MS = longPreferencesKey("global_wifi_timer_duration_ms")
        val AUTO_BLOCK_WIFI_ON_IDLE = booleanPreferencesKey("auto_block_wifi_on_idle")
        val AUTO_BLOCK_WIFI_IDLE_MINUTES = intPreferencesKey("auto_block_wifi_idle_minutes")
        val AUTO_BLOCK_WIFI_PANEL_NOTIFY = booleanPreferencesKey("auto_block_wifi_panel_notify")
        val AUTO_BLOCK_WIFI_ON_WIFI = booleanPreferencesKey("auto_block_wifi_on_wifi")
        val NETWORK_AUTOMATION_LOCK_ACTIVE = booleanPreferencesKey("network_automation_lock_active")
        val DPI_BYPASS_MODE = stringPreferencesKey("dpi_bypass_mode")
        val DPI_FRAGMENT_CHUNK_SIZE = intPreferencesKey("dpi_fragment_chunk_size")
        val DPI_FRAGMENT_DELAY_MS = intPreferencesKey("dpi_fragment_delay_ms")
        val DPI_IDLE_KEEPALIVE_ENABLED = booleanPreferencesKey("dpi_idle_keepalive_enabled")
        val BLOCK_QUIC_FOR_DPI_BYPASS = booleanPreferencesKey("block_quic_for_dpi_bypass")
        val ANTI_DNS_POISON_ENABLED = booleanPreferencesKey("anti_dns_poison_enabled")
        val DNS_TRANSPORT_MODE = stringPreferencesKey("dns_transport_mode")
        val DNS_RESPONSE_CACHE_ENABLED = booleanPreferencesKey("dns_response_cache_enabled")
        val DATA_USAGE_LIMIT_ENABLED = booleanPreferencesKey("data_usage_limit_enabled")
        val DATA_USAGE_LIMIT_PERIOD = stringPreferencesKey("data_usage_limit_period")
        val DATA_USAGE_LIMIT_BYTES = longPreferencesKey("data_usage_limit_bytes")
        val DATA_USAGE_LIMIT_LAST_NOTIFIED = stringPreferencesKey("data_usage_limit_last_notified")
        val DATA_SPIKE_ALERTS_ENABLED = booleanPreferencesKey("data_spike_alerts_enabled")
        val DATA_SPIKE_THRESHOLD_MB = intPreferencesKey("data_spike_threshold_mb")
        val WIFI_PROFILES = stringSetPreferencesKey("wifi_profiles")
        val WIFI_PROFILE_LOCK_SSID = stringPreferencesKey("wifi_profile_lock_ssid")
        val WIFI_PROFILE_SUPPRESSED_SSID = stringPreferencesKey("wifi_profile_suppressed_ssid")
        val EXCLUDE_FROM_RECENTS = booleanPreferencesKey("exclude_from_recents")
        val LOW_POWER_MODE = booleanPreferencesKey("low_power_mode")
        val INCLUDE_BETA_UPDATES = booleanPreferencesKey("include_beta_updates")
        val SELF_TEST_SCHEDULE_ENABLED = booleanPreferencesKey("self_test_schedule_enabled")
        val FIREWALL_PRIORITY = booleanPreferencesKey("firewall_priority")
        val SAVED_WIFI_OBSERVED_SET = stringSetPreferencesKey("saved_wifi_observed_set")
    }

    val preferencesFlow: Flow<FirewallPreferencesState> = dataStore.data.map { prefs ->
        val themeModeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeModeName } ?: ThemeMode.SYSTEM
        val themeStyleName = prefs[Keys.THEME_STYLE] ?: NetGateThemeStyle.NETGATE_DEFAULT.name
        val themeStyle = NetGateThemeStyle.entries.firstOrNull { it.name == themeStyleName }
            ?: NetGateThemeStyle.NETGATE_DEFAULT
        val websiteModeName = prefs[Keys.WEBSITE_FILTER_MODE] ?: WebsiteFilterMode.OFF.name
        val websiteMode = WebsiteFilterMode.entries.firstOrNull { it.name == websiteModeName }
            ?: WebsiteFilterMode.OFF
        val upstreamName = prefs[Keys.SELECTED_UPSTREAM_DNS] ?: UpstreamDnsServer.CLOUDFLARE_STANDARD.name
        val upstreamDns = UpstreamDnsServer.entries.firstOrNull { it.name == upstreamName }
            ?: UpstreamDnsServer.CLOUDFLARE_STANDARD
        val youtubeModeName = prefs[Keys.YOUTUBE_RESTRICTED_MODE] ?: YouTubeRestrictedMode.OFF.name
        val youtubeMode = YouTubeRestrictedMode.entries.firstOrNull { it.name == youtubeModeName }
            ?: YouTubeRestrictedMode.OFF
        val sniPresetName = prefs[Keys.SNI_PROXY_PRESET] ?: SniProxyPreset.STANDARD_DIRECT.name
        val sniPreset = SniProxyPreset.entries.firstOrNull { it.name == sniPresetName }
            ?: SniProxyPreset.STANDARD_DIRECT
        val statusBarStyleName = prefs[Keys.STATUS_BAR_SPEED_STYLE] ?: StatusBarSpeedStyle.DOWNLOAD_UPLOAD.name
        val statusBarStyle = StatusBarSpeedStyle.entries.firstOrNull { it.name == statusBarStyleName }
            ?: StatusBarSpeedStyle.DOWNLOAD_UPLOAD
        val rawBlurStyleName = prefs[Keys.BLUR_ENGINE_STYLE] ?: BlurEngineStyle.LIQUID_GLASS.name
        // Fletch Liquid Glass is the app-wide glass appearance; Off disables it. Legacy material
        // values are rewritten write-time by migrateLegacyBlurStyleIfNeeded().
        val blurStyle = BlurEngineStyle.entries.firstOrNull { it.name == rawBlurStyleName }
            ?: BlurEngineStyle.LIQUID_GLASS
        val perfPriorityName = prefs[Keys.VISUAL_PERFORMANCE_PRIORITY] ?: VisualPerformancePriority.BALANCED.name
        val visualPerformancePriority = VisualPerformancePriority.entries.firstOrNull { it.name == perfPriorityName }
            ?: VisualPerformancePriority.BALANCED
        val backgroundAnimationName = prefs[Keys.BACKGROUND_ANIMATION] ?: BackgroundAnimationStyle.NONE.name
        val backgroundAnimation = BackgroundAnimationStyle.entries.firstOrNull { it.name == backgroundAnimationName }
            ?: BackgroundAnimationStyle.NONE
        val appIconName = prefs[Keys.APP_ICON_STYLE] ?: AppIconStyle.EMERALD.name
        val appIconStyle = AppIconStyle.entries.firstOrNull { it.name == appIconName }
            ?: AppIconStyle.EMERALD
        val dpiModeName = prefs[Keys.DPI_BYPASS_MODE] ?: DpiBypassMode.OFF.name
        val dpiMode = DpiBypassMode.entries.firstOrNull { it.name == dpiModeName }
            ?: DpiBypassMode.OFF
        val dnsTransportName = prefs[Keys.DNS_TRANSPORT_MODE] ?: DnsTransportMode.DOH_WITH_FALLBACK.name
        val dnsTransport = DnsTransportMode.entries.firstOrNull { it.name == dnsTransportName }
            ?: DnsTransportMode.DOH_WITH_FALLBACK
        val smartProfileName = prefs[Keys.SMART_PROTECTION_PROFILE] ?: SmartProtectionProfile.BALANCED.name
        val smartProfile = SmartProtectionProfile.entries.firstOrNull { it.name == smartProfileName }
            ?: SmartProtectionProfile.BALANCED
        val hapticStrengthName = prefs[Keys.HAPTIC_FEEDBACK_STRENGTH] ?: HapticFeedbackStrength.CRISP.name
        val hapticStrength = HapticFeedbackStrength.entries.firstOrNull { it.name == hapticStrengthName }
            ?: HapticFeedbackStrength.CRISP

        FirewallPreferencesState(
            isFirewallEnabled = prefs[Keys.IS_FIREWALL_ENABLED] ?: false,
            showOfflineApps = prefs[Keys.SHOW_OFFLINE_APPS] ?: false,
            showSystemApps = prefs[Keys.SHOW_SYSTEM_APPS] ?: true,
            defaultBlockWifiForNewRules = prefs[Keys.DEFAULT_BLOCK_WIFI] ?: false,
            defaultBlockDataForNewRules = prefs[Keys.DEFAULT_BLOCK_DATA] ?: false,
            themeMode = themeMode,
            themeStyle = themeStyle,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
            websiteFilterMode = websiteMode,
            websiteBypassPackages = prefs[Keys.WEBSITE_BYPASS_PACKAGES] ?: emptySet(),
            isAdBlockerEnabled = prefs[Keys.IS_AD_BLOCKER_ENABLED] ?: false,
            smartProtectionProfile = smartProfile,
            isEssentialPassthroughEnabled = prefs[Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED] ?: true,
            useDohUpstream = prefs[Keys.USE_DOH_UPSTREAM] ?: true,
            lifetimeAdsBlockedCount = prefs[Keys.LIFETIME_ADS_BLOCKED_COUNT] ?: 0L,
            selectedUpstreamDns = upstreamDns,
            customDohUrl = prefs[Keys.CUSTOM_DOH_URL] ?: "",
            customUdpDnsIp = prefs[Keys.CUSTOM_UDP_DNS_IP] ?: "",
            isHttpsProxyEnabled = prefs[Keys.IS_HTTPS_PROXY_ENABLED] ?: false,
            httpsProxyPort = (prefs[Keys.HTTPS_PROXY_PORT] ?: 8899).coerceIn(1024, 65535),
            isProxyStripTrackingParams = prefs[Keys.IS_PROXY_STRIP_TRACKING_PARAMS] ?: true,
            isSafeSearchEnabled = prefs[Keys.IS_SAFE_SEARCH_ENABLED] ?: false,
            youtubeRestrictedMode = youtubeMode,
            isYoutubeAdBlockEnabled = prefs[Keys.IS_YOUTUBE_AD_BLOCK_ENABLED] ?: false,
            sniProxyPreset = sniPreset,
            customSniProxyHost = prefs[Keys.CUSTOM_SNI_PROXY_HOST] ?: "",
            customSniProxyPort = (prefs[Keys.CUSTOM_SNI_PROXY_PORT] ?: 8080).coerceIn(1, 65535),
            isStatusBarSpeedEnabled = prefs[Keys.IS_STATUS_BAR_SPEED_ENABLED] ?: false,
            statusBarSpeedStyle = statusBarStyle,
            showStatusBarDailyUsage = prefs[Keys.SHOW_STATUS_BAR_DAILY_USAGE] ?: true,
            isDeepMonitorEnabled = prefs[Keys.IS_DEEP_MONITOR_ENABLED] ?: true,
            lowPowerMode = prefs[Keys.LOW_POWER_MODE] ?: false,
            includeBetaUpdates = prefs[Keys.INCLUDE_BETA_UPDATES] ?: false,
            selfTestScheduleEnabled = prefs[Keys.SELF_TEST_SCHEDULE_ENABLED] ?: false,
            firewallPriority = prefs[Keys.FIREWALL_PRIORITY] ?: true,
            blurEngineStyle = blurStyle,
            blurIntensity = (prefs[Keys.BLUR_INTENSITY] ?: 1.0f).coerceIn(0.4f, 1.5f),
            isBlurAnimationEnabled = prefs[Keys.IS_BLUR_ANIMATION_ENABLED] ?: true,
            visualPerformancePriority = visualPerformancePriority,
            backgroundAnimation = backgroundAnimation,
            backgroundAnimationSpeed = (prefs[Keys.BACKGROUND_ANIMATION_SPEED] ?: 1.0f).coerceIn(0.25f, 2.5f),
            backgroundParallaxEnabled = prefs[Keys.BACKGROUND_PARALLAX_ENABLED] ?: false,
            backgroundSeasonalEnabled = prefs[Keys.BACKGROUND_SEASONAL_ENABLED] ?: false,
            appIconStyle = appIconStyle,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true,
            hapticFeedbackStrength = hapticStrength,
            hapticNavEnabled = prefs[Keys.HAPTIC_NAV_ENABLED] ?: true,
            hapticControlsEnabled = prefs[Keys.HAPTIC_CONTROLS_ENABLED] ?: true,
            hapticAlertsEnabled = prefs[Keys.HAPTIC_ALERTS_ENABLED] ?: true,
            hapticCardTouchEnabled = prefs[Keys.HAPTIC_CARD_TOUCH_ENABLED] ?: true,
            hotspotProxyEnabled = prefs[Keys.HOTSPOT_PROXY_ENABLED] ?: false,
            hotspotProxyPort = (prefs[Keys.HOTSPOT_PROXY_PORT] ?: 8890).coerceIn(1024, 65535),
            hotspotApplyNetGateFilters = prefs[Keys.HOTSPOT_APPLY_NETGATE_FILTERS] ?: true,
            hotspotBlockedClientIps = prefs[Keys.HOTSPOT_BLOCKED_CLIENT_IPS] ?: emptySet(),
            hotspotClientCaps = parseClientCaps(prefs[Keys.HOTSPOT_CLIENT_CAPS_SET]),
            hotspotClientLabels = parseClientLabels(prefs[Keys.HOTSPOT_CLIENT_LABELS_SET]),
            globalWifiBlocked = prefs[Keys.GLOBAL_WIFI_BLOCKED] ?: false,
            globalWifiTimerExpiresAtMillis = prefs[Keys.GLOBAL_WIFI_TIMER_EXPIRES_AT] ?: 0L,
            globalWifiTimerDurationMillis = prefs[Keys.GLOBAL_WIFI_TIMER_DURATION_MS] ?: 0L,
            autoBlockWifiOnIdleEnabled = prefs[Keys.AUTO_BLOCK_WIFI_ON_IDLE] ?: false,
            autoBlockWifiIdleMinutes = (prefs[Keys.AUTO_BLOCK_WIFI_IDLE_MINUTES] ?: 10).coerceIn(1, 240),
            autoBlockWifiOpenPanelNotify = prefs[Keys.AUTO_BLOCK_WIFI_PANEL_NOTIFY] ?: true,
            autoBlockWifiOnWifiEnabled = prefs[Keys.AUTO_BLOCK_WIFI_ON_WIFI] ?: false,
            wifiAutomationLockActive = prefs[Keys.NETWORK_AUTOMATION_LOCK_ACTIVE] ?: false,
            dpiBypassMode = dpiMode,
            dpiFragmentChunkSize = (prefs[Keys.DPI_FRAGMENT_CHUNK_SIZE] ?: 4).coerceIn(1, 32),
            dpiFragmentDelayMs = (prefs[Keys.DPI_FRAGMENT_DELAY_MS] ?: 1).coerceIn(0, 15),
            dpiIdleKeepAliveEnabled = prefs[Keys.DPI_IDLE_KEEPALIVE_ENABLED] ?: true,
            blockQuicForDpiBypass = prefs[Keys.BLOCK_QUIC_FOR_DPI_BYPASS] ?: true,
            antiDnsPoisonEnabled = prefs[Keys.ANTI_DNS_POISON_ENABLED] ?: true,
            dnsTransportMode = dnsTransport,
            dnsResponseCacheEnabled = prefs[Keys.DNS_RESPONSE_CACHE_ENABLED] ?: false,
            excludeFromRecents = prefs[Keys.EXCLUDE_FROM_RECENTS] ?: false,
            dataUsageLimit = DataUsageLimitState(
                isEnabled = prefs[Keys.DATA_USAGE_LIMIT_ENABLED] ?: false,
                period = DataUsageLimitPeriod.entries
                    .firstOrNull { it.name == prefs[Keys.DATA_USAGE_LIMIT_PERIOD] }
                    ?: DataUsageLimitPeriod.DAILY,
                limitBytes = (prefs[Keys.DATA_USAGE_LIMIT_BYTES] ?: 0L).coerceAtLeast(0L),
                lastNotifiedPeriodKey = prefs[Keys.DATA_USAGE_LIMIT_LAST_NOTIFIED] ?: ""
            ),
            dataSpikeAlert = DataSpikeAlertState(
                isEnabled = prefs[Keys.DATA_SPIKE_ALERTS_ENABLED] ?: false,
                thresholdMb = (prefs[Keys.DATA_SPIKE_THRESHOLD_MB] ?: 100).coerceIn(1, 100_000)
            ),
            wifiProfiles = parseWifiProfiles(prefs[Keys.WIFI_PROFILES]),
            wifiProfileLockSsid = prefs[Keys.WIFI_PROFILE_LOCK_SSID] ?: "",
            wifiProfileSuppressedSsid = prefs[Keys.WIFI_PROFILE_SUPPRESSED_SSID] ?: ""
        )
    }

    suspend fun setFirewallEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_FIREWALL_ENABLED] = enabled }
    }

    suspend fun setShowOfflineApps(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_OFFLINE_APPS] = show }
    }

    suspend fun setShowSystemApps(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_SYSTEM_APPS] = show }
    }

    suspend fun setDefaultBlockWifi(block: Boolean) {
        dataStore.edit { it[Keys.DEFAULT_BLOCK_WIFI] = block }
    }

    suspend fun setDefaultBlockData(block: Boolean) {
        dataStore.edit { it[Keys.DEFAULT_BLOCK_DATA] = block }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeStyle(style: NetGateThemeStyle) {
        dataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setWebsiteFilterMode(mode: WebsiteFilterMode) {
        dataStore.edit { it[Keys.WEBSITE_FILTER_MODE] = mode.name }
    }

    suspend fun toggleWebsiteBypassPackage(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.WEBSITE_BYPASS_PACKAGES] ?: emptySet()
            prefs[Keys.WEBSITE_BYPASS_PACKAGES] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    suspend fun clearWebsiteBypassPackages() {
        dataStore.edit { it[Keys.WEBSITE_BYPASS_PACKAGES] = emptySet() }
    }

    suspend fun setAdBlockerEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_AD_BLOCKER_ENABLED] = enabled }
    }

    suspend fun setSmartProtectionProfile(profile: SmartProtectionProfile) {
        dataStore.edit { prefs ->
            prefs[Keys.SMART_PROTECTION_PROFILE] = profile.name
            prefs[Keys.BALANCED_DEFAULTS_V2_APPLIED] = true
            when (profile) {
                SmartProtectionProfile.BALANCED -> {
                    prefs[Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED] = true
                }
                SmartProtectionProfile.MAXIMUM_PROTECTION -> {
                    prefs[Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED] = true
                    prefs[Keys.IS_YOUTUBE_AD_BLOCK_ENABLED] = true
                    prefs[Keys.IS_PROXY_STRIP_TRACKING_PARAMS] = true
                }
                SmartProtectionProfile.PRIVACY_FOCUSED -> {
                    prefs[Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED] = true
                    prefs[Keys.IS_PROXY_STRIP_TRACKING_PARAMS] = true
                }
                SmartProtectionProfile.FAMILY_SAFE -> {
                    prefs[Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED] = true
                    prefs[Keys.IS_SAFE_SEARCH_ENABLED] = true
                    prefs[Keys.IS_YOUTUBE_AD_BLOCK_ENABLED] = true
                    if ((prefs[Keys.YOUTUBE_RESTRICTED_MODE] ?: YouTubeRestrictedMode.OFF.name) == YouTubeRestrictedMode.OFF.name) {
                        prefs[Keys.YOUTUBE_RESTRICTED_MODE] = YouTubeRestrictedMode.MODERATE.name
                    }
                }
                SmartProtectionProfile.GAMING_MODE -> {
                    prefs[Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED] = true
                }
            }
        }
    }

    suspend fun markBalancedDefaultsV2AppliedIfUnset(): Boolean {
        var appliedNow = false
        dataStore.edit { prefs ->
            val alreadyApplied = prefs[Keys.BALANCED_DEFAULTS_V2_APPLIED] ?: false
            if (!alreadyApplied) {
                prefs[Keys.BALANCED_DEFAULTS_V2_APPLIED] = true
                if (prefs[Keys.SMART_PROTECTION_PROFILE].isNullOrBlank()) {
                    prefs[Keys.SMART_PROTECTION_PROFILE] = SmartProtectionProfile.BALANCED.name
                }
                appliedNow = true
            }
        }
        return appliedNow
    }

    suspend fun setEssentialPassthroughEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED] = enabled }
    }

    suspend fun setUseDohUpstream(enabled: Boolean) {
        dataStore.edit { it[Keys.USE_DOH_UPSTREAM] = enabled }
    }

    suspend fun incrementLifetimeAdsBlocked(delta: Long = 1L) {
        if (delta <= 0L) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.LIFETIME_ADS_BLOCKED_COUNT] ?: 0L
            prefs[Keys.LIFETIME_ADS_BLOCKED_COUNT] = current + delta
        }
    }

    /**
     * Monotonic absolute write for the lifetime AdBlock counter.
     *
     * The persisted value never decreases: the committed value is max(current, target).
     * Negative targets are treated as 0. Returns the value actually committed.
     *
     * This is safe to retry after an uncertain commit (timeout, cancellation, or a write
     * that commits and then throws): a retry with the same or a larger target converges to
     * the same committed value without double-counting.
     */
    suspend fun setLifetimeAdsBlockedCountAtLeast(target: Long): Long {
        val safeTarget = target.coerceAtLeast(0L)
        val updated = dataStore.edit { prefs ->
            val current = prefs[Keys.LIFETIME_ADS_BLOCKED_COUNT] ?: 0L
            val committed = if (safeTarget > current) safeTarget else current
            prefs[Keys.LIFETIME_ADS_BLOCKED_COUNT] = committed
        }
        return updated[Keys.LIFETIME_ADS_BLOCKED_COUNT] ?: 0L
    }

    suspend fun setSelectedUpstreamDns(server: UpstreamDnsServer) {
        dataStore.edit { it[Keys.SELECTED_UPSTREAM_DNS] = server.name }
    }

    suspend fun setCustomDnsEndpoints(dohUrl: String, udpIp: String) {
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_DOH_URL] = dohUrl.trim()
            prefs[Keys.CUSTOM_UDP_DNS_IP] = udpIp.trim()
        }
    }

    suspend fun setHttpsProxyEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_HTTPS_PROXY_ENABLED] = enabled }
    }

    suspend fun setHttpsProxyPort(port: Int) {
        dataStore.edit { it[Keys.HTTPS_PROXY_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun setProxyStripTrackingParams(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_PROXY_STRIP_TRACKING_PARAMS] = enabled }
    }

    suspend fun setSafeSearchEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_SAFE_SEARCH_ENABLED] = enabled }
    }

    suspend fun setYoutubeRestrictedMode(mode: YouTubeRestrictedMode) {
        dataStore.edit { it[Keys.YOUTUBE_RESTRICTED_MODE] = mode.name }
    }

    suspend fun setYoutubeAdBlockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_YOUTUBE_AD_BLOCK_ENABLED] = enabled }
    }

    suspend fun applySniProxyPreset(preset: SniProxyPreset) {
        dataStore.edit { prefs ->
            prefs[Keys.SNI_PROXY_PRESET] = preset.name
            prefs[Keys.IS_HTTPS_PROXY_ENABLED] = true
            prefs[Keys.IS_PROXY_STRIP_TRACKING_PARAMS] = preset.defaultStripTracking
            if (preset.defaultAdBlocker) {
                prefs[Keys.IS_AD_BLOCKER_ENABLED] = true
            }
            if (preset.defaultYoutubeAdBlock) {
                prefs[Keys.IS_YOUTUBE_AD_BLOCK_ENABLED] = true
            }
            if (preset.defaultSafeSearch) {
                prefs[Keys.IS_SAFE_SEARCH_ENABLED] = true
            }
            preset.defaultYoutubeMode?.let { mode ->
                prefs[Keys.YOUTUBE_RESTRICTED_MODE] = mode.name
            }
        }
    }

    suspend fun setCustomSniProxy(host: String, port: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_SNI_PROXY_HOST] = host.trim()
            prefs[Keys.CUSTOM_SNI_PROXY_PORT] = port.coerceIn(1, 65535)
            prefs[Keys.SNI_PROXY_PRESET] = SniProxyPreset.CUSTOM_UPSTREAM_SNI.name
            prefs[Keys.IS_HTTPS_PROXY_ENABLED] = true
        }
    }

    suspend fun setStatusBarSpeedEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_STATUS_BAR_SPEED_ENABLED] = enabled }
    }

    suspend fun setStatusBarSpeedStyle(style: StatusBarSpeedStyle) {
        dataStore.edit { it[Keys.STATUS_BAR_SPEED_STYLE] = style.name }
    }

    suspend fun setShowStatusBarDailyUsage(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_STATUS_BAR_DAILY_USAGE] = show }
    }

    suspend fun setDeepMonitorEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_DEEP_MONITOR_ENABLED] = enabled }
    }

    suspend fun setLowPowerMode(enabled: Boolean) {
        dataStore.edit { it[Keys.LOW_POWER_MODE] = enabled }
    }

    suspend fun setIncludeBetaUpdates(enabled: Boolean) {
        dataStore.edit { it[Keys.INCLUDE_BETA_UPDATES] = enabled }
    }

    suspend fun setSelfTestScheduleEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SELF_TEST_SCHEDULE_ENABLED] = enabled }
    }

    suspend fun setFirewallPriority(enabled: Boolean) {
        dataStore.edit { it[Keys.FIREWALL_PRIORITY] = enabled }
    }

    suspend fun setBlurEngineStyle(style: BlurEngineStyle) {
        dataStore.edit { it[Keys.BLUR_ENGINE_STYLE] = style.name }
    }

    /**
     * One-time deterministic migration of legacy MORPH preferences (pre-Phase 2.1).
     *
     * Legacy persisted value "MORPH" previously resolved to Frosted Glass under the default theme
     * and to Morph Glass under Material 3 Expressive. This migration rewrites the stored value to
     * the now-explicit FROSTED_GLASS / MORPH enum so identity no longer depends on the theme,
     * without touching any other material selection. Guarded by a version flag so it runs once.
     */
    suspend fun migrateLegacyBlurStyleIfNeeded() {
        dataStore.edit { prefs ->
            val alreadyMigrated = prefs[Keys.BLUR_ENGINE_STYLE_MIGRATION_V2] ?: false
            if (!alreadyMigrated) {
                val raw = prefs[Keys.BLUR_ENGINE_STYLE]
                if (raw == BlurEngineStyle.MORPH.name) {
                    val themeStyleName = prefs[Keys.THEME_STYLE] ?: NetGateThemeStyle.NETGATE_DEFAULT.name
                    val themeStyle = NetGateThemeStyle.entries.firstOrNull { it.name == themeStyleName }
                        ?: NetGateThemeStyle.NETGATE_DEFAULT
                    val target = if (themeStyle == NetGateThemeStyle.MATERIAL_3_EXPRESSIVE) {
                        BlurEngineStyle.MORPH
                    } else {
                        BlurEngineStyle.FROSTED_GLASS
                    }
                    prefs[Keys.BLUR_ENGINE_STYLE] = target.name
                }
                prefs[Keys.BLUR_ENGINE_STYLE_MIGRATION_V2] = true
            }
            // V3: the custom native materials were retired in favour of Fletch Liquid Glass.
            // Preserve the user's Off/on choice while moving every retired material to Liquid.
            val alreadyMigratedV3 = prefs[Keys.BLUR_ENGINE_STYLE_MIGRATION_V3] ?: false
            if (!alreadyMigratedV3) {
                val raw = prefs[Keys.BLUR_ENGINE_STYLE]
                if (raw != null && raw != BlurEngineStyle.OFF.name &&
                    raw != BlurEngineStyle.LIQUID_GLASS.name
                ) {
                    prefs[Keys.BLUR_ENGINE_STYLE] = BlurEngineStyle.LIQUID_GLASS.name
                }
                prefs[Keys.BLUR_ENGINE_STYLE_MIGRATION_V3] = true
            }
            // V4: renamed Liquid Glass theme to Liquid Obsidian and removed retired themes.
            val alreadyMigratedV4 = prefs[Keys.THEME_STYLE_MIGRATION_V4] ?: false
            if (!alreadyMigratedV4) {
                when (prefs[Keys.THEME_STYLE]) {
                    "LIQUID_GLASS" -> prefs[Keys.THEME_STYLE] = NetGateThemeStyle.LIQUID_OBSIDIAN.name
                    "NEON_AURORA", "SOLAR_FLARE", "QUANTUM_ICE" ->
                        prefs[Keys.THEME_STYLE] = NetGateThemeStyle.NETGATE_DEFAULT.name
                }
                prefs[Keys.THEME_STYLE_MIGRATION_V4] = true
            }
        }
    }

    suspend fun setBlurIntensity(intensity: Float) {
        dataStore.edit { it[Keys.BLUR_INTENSITY] = intensity.coerceIn(0.4f, 1.5f) }
    }

    suspend fun setBlurAnimationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_BLUR_ANIMATION_ENABLED] = enabled }
    }

    suspend fun setVisualPerformancePriority(priority: VisualPerformancePriority) {
        dataStore.edit { it[Keys.VISUAL_PERFORMANCE_PRIORITY] = priority.name }
    }

    suspend fun setBackgroundAnimation(style: BackgroundAnimationStyle) {
        dataStore.edit { it[Keys.BACKGROUND_ANIMATION] = style.name }
    }

    suspend fun setBackgroundAnimationSpeed(speed: Float) {
        dataStore.edit {
            it[Keys.BACKGROUND_ANIMATION_SPEED] = speed.coerceIn(0.25f, 2.5f)
        }
    }

    suspend fun setBackgroundParallaxEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BACKGROUND_PARALLAX_ENABLED] = enabled }
    }

    suspend fun setBackgroundSeasonalEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BACKGROUND_SEASONAL_ENABLED] = enabled }
    }

    suspend fun setAppIconStyle(style: AppIconStyle) {
        dataStore.edit { it[Keys.APP_ICON_STYLE] = style.name }
    }

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_FEEDBACK_ENABLED] = enabled }
    }

    suspend fun setHapticFeedbackStrength(strength: HapticFeedbackStrength) {
        dataStore.edit { it[Keys.HAPTIC_FEEDBACK_STRENGTH] = strength.name }
    }

    suspend fun setHapticNavEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_NAV_ENABLED] = enabled }
    }

    suspend fun setHapticControlsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_CONTROLS_ENABLED] = enabled }
    }

    suspend fun setHapticAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_ALERTS_ENABLED] = enabled }
    }

    suspend fun setHapticCardTouchEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_CARD_TOUCH_ENABLED] = enabled }
    }

    suspend fun setHotspotProxyEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HOTSPOT_PROXY_ENABLED] = enabled }
    }

    suspend fun setHotspotProxyPort(port: Int) {
        dataStore.edit { it[Keys.HOTSPOT_PROXY_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun setHotspotApplyNetGateFilters(enabled: Boolean) {
        dataStore.edit { it[Keys.HOTSPOT_APPLY_NETGATE_FILTERS] = enabled }
    }

    suspend fun setHotspotClientBlocked(clientIp: String, blocked: Boolean) {
        val clean = clientIp.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.HOTSPOT_BLOCKED_CLIENT_IPS] ?: emptySet()
            prefs[Keys.HOTSPOT_BLOCKED_CLIENT_IPS] = if (blocked) current + clean else current - clean
        }
    }

    suspend fun setHotspotClientDataCap(clientIp: String, capBytes: Long) {
        val clean = clientIp.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val map = parseClientCaps(prefs[Keys.HOTSPOT_CLIENT_CAPS_SET]).toMutableMap()
            if (capBytes <= 0L) {
                map.remove(clean)
            } else {
                map[clean] = capBytes
            }
            prefs[Keys.HOTSPOT_CLIENT_CAPS_SET] = map.entries.map { "${it.key}|${it.value}" }.toSet()
        }
    }

    suspend fun setHotspotClientLabel(clientIp: String, label: String) {
        val cleanIp = clientIp.trim()
        val cleanLabel = label.trim().replace("|", "")
        if (cleanIp.isEmpty()) return
        dataStore.edit { prefs ->
            val map = parseClientLabels(prefs[Keys.HOTSPOT_CLIENT_LABELS_SET]).toMutableMap()
            if (cleanLabel.isEmpty()) {
                map.remove(cleanIp)
            } else {
                map[cleanIp] = cleanLabel
            }
            prefs[Keys.HOTSPOT_CLIENT_LABELS_SET] = map.entries.map { "${it.key}|${it.value}" }.toSet()
        }
    }

    suspend fun setGlobalWifiBlocked(blocked: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.GLOBAL_WIFI_BLOCKED] = blocked
            if (!blocked && (prefs[Keys.GLOBAL_WIFI_TIMER_EXPIRES_AT] ?: 0L) <= System.currentTimeMillis()) {
                prefs[Keys.GLOBAL_WIFI_TIMER_EXPIRES_AT] = 0L
                prefs[Keys.GLOBAL_WIFI_TIMER_DURATION_MS] = 0L
            }
        }
    }

    suspend fun setGlobalWifiTimer(expiresAtMillis: Long, durationMillis: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.GLOBAL_WIFI_TIMER_EXPIRES_AT] = expiresAtMillis
            prefs[Keys.GLOBAL_WIFI_TIMER_DURATION_MS] = durationMillis
        }
    }

    suspend fun clearGlobalWifiTimer() {
        dataStore.edit { prefs ->
            prefs[Keys.GLOBAL_WIFI_TIMER_EXPIRES_AT] = 0L
            prefs[Keys.GLOBAL_WIFI_TIMER_DURATION_MS] = 0L
        }
    }

    suspend fun setAutoBlockWifiOnIdle(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_BLOCK_WIFI_ON_IDLE] = enabled }
    }

    suspend fun setAutoBlockWifiIdleMinutes(minutes: Int) {
        dataStore.edit { it[Keys.AUTO_BLOCK_WIFI_IDLE_MINUTES] = minutes.coerceIn(1, 240) }
    }

    suspend fun setAutoBlockWifiOpenPanelNotify(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_BLOCK_WIFI_PANEL_NOTIFY] = enabled }
    }

    suspend fun setAutoBlockWifiOnWifi(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_BLOCK_WIFI_ON_WIFI] = enabled }
    }

    /** Records whether the network-aware automation currently owns the Wi-Fi lock. */
    suspend fun setWifiAutomationLockActive(active: Boolean) {
        dataStore.edit { it[Keys.NETWORK_AUTOMATION_LOCK_ACTIVE] = active }
    }

    suspend fun setDpiBypassMode(mode: DpiBypassMode) {
        // DPI Bypass and the SNI/HTTPS proxy are independent persisted toggles.
        // The proxy server is still started at runtime when DPI Bypass is active
        // (see PerAppFirewallEngine.effectiveHttpsProxy), so DPI Bypass does not
        // need to mutate, or clobber, a manually configured SNI Proxy setting.
        dataStore.edit { prefs ->
            prefs[Keys.DPI_BYPASS_MODE] = mode.name
        }
    }

    suspend fun setDpiFragmentChunkSize(size: Int) {
        dataStore.edit { it[Keys.DPI_FRAGMENT_CHUNK_SIZE] = size.coerceIn(1, 32) }
    }

    suspend fun setDpiFragmentDelayMs(delayMs: Int) {
        dataStore.edit { it[Keys.DPI_FRAGMENT_DELAY_MS] = delayMs.coerceIn(0, 15) }
    }

    suspend fun setDpiIdleKeepAliveEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DPI_IDLE_KEEPALIVE_ENABLED] = enabled }
    }

    suspend fun setBlockQuicForDpiBypass(enabled: Boolean) {
        dataStore.edit { it[Keys.BLOCK_QUIC_FOR_DPI_BYPASS] = enabled }
    }

    suspend fun setAntiDnsPoisonEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ANTI_DNS_POISON_ENABLED] = enabled }
    }

    suspend fun setDnsResponseCacheEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DNS_RESPONSE_CACHE_ENABLED] = enabled }
    }

    suspend fun setDataUsageLimitEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DATA_USAGE_LIMIT_ENABLED] = enabled }
    }

    suspend fun setDataUsageLimitPeriod(period: DataUsageLimitPeriod) {
        dataStore.edit { it[Keys.DATA_USAGE_LIMIT_PERIOD] = period.name }
    }

    suspend fun setDataUsageLimitBytes(bytes: Long) {
        dataStore.edit { it[Keys.DATA_USAGE_LIMIT_BYTES] = bytes.coerceAtLeast(0L) }
    }

    suspend fun setDataUsageLimitNotifiedPeriod(periodKey: String) {
        dataStore.edit { it[Keys.DATA_USAGE_LIMIT_LAST_NOTIFIED] = periodKey }
    }

    suspend fun setDataSpikeAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DATA_SPIKE_ALERTS_ENABLED] = enabled }
    }

    suspend fun setDataSpikeThresholdMb(thresholdMb: Int) {
        dataStore.edit {
            it[Keys.DATA_SPIKE_THRESHOLD_MB] = thresholdMb.coerceIn(1, 100_000)
        }
    }

    /** Saves one SSID profile; the SSID is stored, the BSSID is deliberately not. */
    suspend fun setWifiProfile(ssid: String, blockWifi: Boolean) {
        val clean = ssid.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val others = parseWifiProfiles(prefs[Keys.WIFI_PROFILES])
                .filterNot { it.ssid.equals(clean, ignoreCase = true) }
            val next = others + WifiProfile(
                ssid = clean,
                blockWifi = blockWifi,
                updatedAtMs = System.currentTimeMillis()
            )
            prefs[Keys.WIFI_PROFILES] = next.mapNotNull { profile ->
                runCatching {
                    JSONObject().apply {
                        put("ssid", profile.ssid)
                        put("blockWifi", profile.blockWifi)
                        put("updatedAt", profile.updatedAtMs)
                    }.toString()
                }.getOrNull()
            }.toSet()
        }
    }

    /** Records which SSID's profile owns the current global Wi-Fi lock (empty = not profile-owned). */
    suspend fun setWifiProfileLockSsid(ssid: String) {
        val clean = ssid.trim()
        dataStore.edit { prefs ->
            if (clean.isEmpty()) prefs.remove(Keys.WIFI_PROFILE_LOCK_SSID)
            else prefs[Keys.WIFI_PROFILE_LOCK_SSID] = clean
        }
    }

    /**
     * SSID on which the user manually restored Wi-Fi, so its blocking profile stays dormant until
     * the device leaves that network.
     */
    suspend fun setWifiProfileSuppressedSsid(ssid: String) {
        val clean = ssid.trim()
        dataStore.edit { prefs ->
            if (clean.isEmpty()) prefs.remove(Keys.WIFI_PROFILE_SUPPRESSED_SSID)
            else prefs[Keys.WIFI_PROFILE_SUPPRESSED_SSID] = clean
        }
    }

    suspend fun removeWifiProfile(ssid: String) {
        val clean = ssid.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val remaining = parseWifiProfiles(prefs[Keys.WIFI_PROFILES])
                .filterNot { it.ssid.equals(clean, ignoreCase = true) }
            prefs[Keys.WIFI_PROFILES] = remaining.mapNotNull { profile ->
                runCatching {
                    JSONObject().apply {
                        put("ssid", profile.ssid)
                        put("blockWifi", profile.blockWifi)
                        put("updatedAt", profile.updatedAtMs)
                    }.toString()
                }.getOrNull()
            }.toSet()
        }
    }

    private fun parseWifiProfiles(raw: Set<String>?): List<WifiProfile> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.mapNotNull { line ->
            runCatching {
                val obj = JSONObject(line)
                val ssid = obj.optString("ssid", "").trim()
                if (ssid.isEmpty()) return@mapNotNull null
                WifiProfile(
                    ssid = ssid,
                    blockWifi = obj.optBoolean("blockWifi", false),
                    updatedAtMs = obj.optLong("updatedAt", 0L)
                )
            }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }
    }

    suspend fun setDnsTransportMode(mode: DnsTransportMode) {
        dataStore.edit { prefs ->
            prefs[Keys.DNS_TRANSPORT_MODE] = mode.name
            if (mode == DnsTransportMode.DOH_WITH_FALLBACK) {
                prefs[Keys.USE_DOH_UPSTREAM] = true
            }
        }
    }

    val observedWifiFlow: Flow<List<SavedWifiNetworkInfo>> = dataStore.data.map { prefs ->
        parseObservedWifi(prefs[Keys.SAVED_WIFI_OBSERVED_SET])
    }

    suspend fun recordObservedWifi(network: SavedWifiNetworkInfo) {
        val cleanSsid = network.ssid.trim()
        if (cleanSsid.isEmpty() || cleanSsid.equals("<unknown ssid>", ignoreCase = true)) return
        dataStore.edit { prefs ->
            val current = parseObservedWifi(prefs[Keys.SAVED_WIFI_OBSERVED_SET])
                .filterNot { it.ssid.equals(cleanSsid, ignoreCase = true) }
            val updated = (listOf(network.copy(ssid = cleanSsid, isSavedOnDevice = true)) + current)
                .sortedByDescending { it.lastSeenAtMs }
                .take(30)
            prefs[Keys.SAVED_WIFI_OBSERVED_SET] = updated.mapNotNull(::serializeObservedWifi).toSet()
        }
    }

    suspend fun clearObservedWifi() {
        dataStore.edit { it.remove(Keys.SAVED_WIFI_OBSERVED_SET) }
    }

    suspend fun setExcludeFromRecents(enabled: Boolean) {
        dataStore.edit { it[Keys.EXCLUDE_FROM_RECENTS] = enabled }
    }

    /** Whole-store snapshot used by encrypted backups. */
    suspend fun exportRawSnapshot(): Map<String, String> =
        DataStoreBackupCodec.encode(dataStore.data.first())

    suspend fun importRawSnapshot(values: Map<String, String>) {
        dataStore.edit { prefs -> DataStoreBackupCodec.apply(prefs, values) }
    }

    /** Replaces the whole store with [values] in one atomic edit; see branch docs. */
    suspend fun restoreRawSnapshot(values: Map<String, String>) {
        // Recovery already holds SettingsWriteLock, including across the NonCancellable restore block,
        // so this must use the underlying store instead of re-entering the lock.
        rawDataStore.edit { prefs ->
            prefs.clear()
            DataStoreBackupCodec.apply(prefs, values)
        }
    }

    /** Plain-JSON settings export: everything except keys that identify this device's clients. */
    suspend fun exportSettingsSnapshot(): Map<String, String> =
        exportRawSnapshot().filterKeys { it !in PERSONAL_KEYS_EXCLUDED_FROM_EXPORT }

    /** Applies a plain-JSON settings import, keeping device-local identity keys untouched. */
    suspend fun importSettingsSnapshot(values: Map<String, String>) {
        val filtered = values.filterKeys { it !in PERSONAL_KEYS_EXCLUDED_FROM_EXPORT }
        dataStore.edit { prefs -> DataStoreBackupCodec.apply(prefs, filtered) }
    }

    companion object {
        /** Tests can inject an isolated store; production keeps the app-wide delegate. */
        internal fun withDataStore(
            context: Context,
            dataStore: DataStore<Preferences>
        ): FirewallPreferences = FirewallPreferences(context, dataStore)

        /**
         * Hotspot/Wi-Fi identity data. It is part of the DataStore file that auto-backup carries,
         * so the plain-JSON settings export must never contain it.
         */
        val PERSONAL_KEYS_EXCLUDED_FROM_EXPORT: Set<String> = setOf(
            Keys.HOTSPOT_BLOCKED_CLIENT_IPS.name,
            Keys.HOTSPOT_CLIENT_CAPS_SET.name,
            Keys.HOTSPOT_CLIENT_LABELS_SET.name,
            Keys.SAVED_WIFI_OBSERVED_SET.name
        )

        private val ALL_KEYS: List<androidx.datastore.preferences.core.Preferences.Key<*>> = listOf(
            Keys.IS_FIREWALL_ENABLED,
            Keys.SHOW_OFFLINE_APPS,
            Keys.SHOW_SYSTEM_APPS,
            Keys.DEFAULT_BLOCK_WIFI,
            Keys.DEFAULT_BLOCK_DATA,
            Keys.THEME_MODE,
            Keys.THEME_STYLE,
            Keys.USE_DYNAMIC_COLOR,
            Keys.WEBSITE_FILTER_MODE,
            Keys.WEBSITE_BYPASS_PACKAGES,
            Keys.IS_AD_BLOCKER_ENABLED,
            Keys.SMART_PROTECTION_PROFILE,
            Keys.BALANCED_DEFAULTS_V2_APPLIED,
            Keys.IS_ESSENTIAL_PASSTHROUGH_ENABLED,
            Keys.USE_DOH_UPSTREAM,
            Keys.LIFETIME_ADS_BLOCKED_COUNT,
            Keys.SELECTED_UPSTREAM_DNS,
            Keys.CUSTOM_DOH_URL,
            Keys.CUSTOM_UDP_DNS_IP,
            Keys.IS_HTTPS_PROXY_ENABLED,
            Keys.HTTPS_PROXY_PORT,
            Keys.IS_PROXY_STRIP_TRACKING_PARAMS,
            Keys.IS_SAFE_SEARCH_ENABLED,
            Keys.YOUTUBE_RESTRICTED_MODE,
            Keys.IS_YOUTUBE_AD_BLOCK_ENABLED,
            Keys.SNI_PROXY_PRESET,
            Keys.CUSTOM_SNI_PROXY_HOST,
            Keys.CUSTOM_SNI_PROXY_PORT,
            Keys.IS_STATUS_BAR_SPEED_ENABLED,
            Keys.STATUS_BAR_SPEED_STYLE,
            Keys.SHOW_STATUS_BAR_DAILY_USAGE,
            Keys.IS_DEEP_MONITOR_ENABLED,
            Keys.BLUR_ENGINE_STYLE,
            Keys.BLUR_ENGINE_STYLE_MIGRATION_V2,
            Keys.BLUR_ENGINE_STYLE_MIGRATION_V3,
            Keys.THEME_STYLE_MIGRATION_V4,
            Keys.BLUR_INTENSITY,
            Keys.IS_BLUR_ANIMATION_ENABLED,
            Keys.VISUAL_PERFORMANCE_PRIORITY,
            Keys.BACKGROUND_ANIMATION,
            Keys.BACKGROUND_ANIMATION_SPEED,
            Keys.BACKGROUND_PARALLAX_ENABLED,
            Keys.BACKGROUND_SEASONAL_ENABLED,
            Keys.APP_ICON_STYLE,
            Keys.HAPTIC_FEEDBACK_ENABLED,
            Keys.HAPTIC_FEEDBACK_STRENGTH,
            Keys.HAPTIC_NAV_ENABLED,
            Keys.HAPTIC_CONTROLS_ENABLED,
            Keys.HAPTIC_ALERTS_ENABLED,
            Keys.HAPTIC_CARD_TOUCH_ENABLED,
            Keys.HOTSPOT_PROXY_ENABLED,
            Keys.HOTSPOT_PROXY_PORT,
            Keys.HOTSPOT_APPLY_NETGATE_FILTERS,
            Keys.HOTSPOT_BLOCKED_CLIENT_IPS,
            Keys.HOTSPOT_CLIENT_CAPS_SET,
            Keys.HOTSPOT_CLIENT_LABELS_SET,
            Keys.GLOBAL_WIFI_BLOCKED,
            Keys.GLOBAL_WIFI_TIMER_EXPIRES_AT,
            Keys.GLOBAL_WIFI_TIMER_DURATION_MS,
            Keys.AUTO_BLOCK_WIFI_ON_IDLE,
            Keys.AUTO_BLOCK_WIFI_IDLE_MINUTES,
            Keys.AUTO_BLOCK_WIFI_PANEL_NOTIFY,
            Keys.AUTO_BLOCK_WIFI_ON_WIFI,
            Keys.NETWORK_AUTOMATION_LOCK_ACTIVE,
            Keys.DPI_BYPASS_MODE,
            Keys.DPI_FRAGMENT_CHUNK_SIZE,
            Keys.DPI_FRAGMENT_DELAY_MS,
            Keys.DPI_IDLE_KEEPALIVE_ENABLED,
            Keys.BLOCK_QUIC_FOR_DPI_BYPASS,
            Keys.ANTI_DNS_POISON_ENABLED,
            Keys.DNS_TRANSPORT_MODE,
            Keys.DNS_RESPONSE_CACHE_ENABLED,
            Keys.DATA_USAGE_LIMIT_ENABLED,
            Keys.DATA_USAGE_LIMIT_PERIOD,
            Keys.DATA_USAGE_LIMIT_BYTES,
            Keys.DATA_USAGE_LIMIT_LAST_NOTIFIED,
            Keys.DATA_SPIKE_ALERTS_ENABLED,
            Keys.DATA_SPIKE_THRESHOLD_MB,
            Keys.WIFI_PROFILES,
            Keys.WIFI_PROFILE_LOCK_SSID,
            Keys.WIFI_PROFILE_SUPPRESSED_SSID,
            Keys.EXCLUDE_FROM_RECENTS,
            Keys.LOW_POWER_MODE,
            Keys.INCLUDE_BETA_UPDATES,
            Keys.SELF_TEST_SCHEDULE_ENABLED,
            Keys.FIREWALL_PRIORITY,
            Keys.SAVED_WIFI_OBSERVED_SET,
        )

        private val BOOLEAN_KEYS = setOf(
            "is_firewall_enabled",
            "show_offline_apps",
            "show_system_apps",
            "default_block_wifi",
            "default_block_data",
            "use_dynamic_color",
            "is_ad_blocker_enabled",
            "balanced_defaults_v2_applied",
            "is_essential_passthrough_enabled",
            "use_doh_upstream",
            "is_https_proxy_enabled",
            "is_proxy_strip_tracking_params",
            "is_safe_search_enabled",
            "is_youtube_ad_block_enabled",
            "is_status_bar_speed_enabled",
            "show_status_bar_daily_usage",
            "is_deep_monitor_enabled",
            "blur_engine_style_migration_v2",
            "blur_engine_style_migration_v3",
            "theme_style_migration_v4",
            "is_blur_animation_enabled",
            "background_parallax_enabled",
            "background_seasonal_enabled",
            "haptic_feedback_enabled",
            "haptic_nav_enabled",
            "haptic_controls_enabled",
            "haptic_alerts_enabled",
            "haptic_card_touch_enabled",
            "hotspot_proxy_enabled",
            "hotspot_apply_netgate_filters",
            "global_wifi_blocked",
            "auto_block_wifi_on_idle",
            "auto_block_wifi_panel_notify",
            "auto_block_wifi_on_wifi",
            "network_automation_lock_active",
            "dpi_idle_keepalive_enabled",
            "block_quic_for_dpi_bypass",
            "anti_dns_poison_enabled",
            "dns_response_cache_enabled",
            "data_usage_limit_enabled",
            "data_spike_alerts_enabled",
            "exclude_from_recents",
            "low_power_mode",
            "include_beta_updates",
            "self_test_schedule_enabled",
            "firewall_priority",
        )
        private val INT_KEYS = setOf(
            "https_proxy_port",
            "custom_sni_proxy_port",
            "hotspot_proxy_port",
            "auto_block_wifi_idle_minutes",
            "dpi_fragment_chunk_size",
            "dpi_fragment_delay_ms",
            "data_spike_threshold_mb",
        )
        private val LONG_KEYS = setOf(
            "lifetime_ads_blocked_count",
            "global_wifi_timer_expires_at",
            "global_wifi_timer_duration_ms",
            "data_usage_limit_bytes",
        )
        private val FLOAT_KEYS = setOf(
            "blur_intensity",
            "background_animation_speed",
        )
        private val STRING_KEYS = setOf(
            "theme_mode",
            "theme_style",
            "website_filter_mode",
            "smart_protection_profile",
            "selected_upstream_dns",
            "custom_doh_url",
            "custom_udp_dns_ip",
            "youtube_restricted_mode",
            "sni_proxy_preset",
            "custom_sni_proxy_host",
            "status_bar_speed_style",
            "blur_engine_style",
            "visual_performance_priority",
            "background_animation",
            "app_icon_style",
            "haptic_feedback_strength",
            "dpi_bypass_mode",
            "dns_transport_mode",
            "data_usage_limit_period",
            "data_usage_limit_last_notified",
            "wifi_profile_lock_ssid",
            "wifi_profile_suppressed_ssid",
        )
        private val STRINGSET_KEYS = setOf(
            "website_bypass_packages",
            "hotspot_blocked_client_ips",
            "hotspot_client_caps_set",
            "hotspot_client_labels_set",
            "wifi_profiles",
            "saved_wifi_observed_set",
        )

        private val INT_RANGES: Map<String, IntRange> = mapOf(
            "https_proxy_port" to 1024..65535,
            "custom_sni_proxy_port" to 1..65535,
            "hotspot_proxy_port" to 1024..65535,
            "auto_block_wifi_idle_minutes" to 1..240,
            "dpi_fragment_chunk_size" to 1..32,
            "dpi_fragment_delay_ms" to 0..15,
            "data_spike_threshold_mb" to 1..100000
        )

        private val FLOAT_RANGES: Map<String, ClosedFloatingPointRange<Float>> = mapOf(
            "blur_intensity" to 0.4f..1.5f,
            "background_animation_speed" to 0.25f..2.5f
        )

        private val ENUM_VALUES: Map<String, Set<String>> = mapOf(
            "theme_mode" to com.aistudio.netgate.data.model.ThemeMode.values().map { it.name }.toSet(),
            "theme_style" to com.aistudio.netgate.data.model.NetGateThemeStyle.values().map { it.name }.toSet(),
            "website_filter_mode" to com.aistudio.netgate.data.model.WebsiteFilterMode.values().map { it.name }.toSet(),
            "smart_protection_profile" to com.aistudio.netgate.data.model.SmartProtectionProfile.values().map { it.name }.toSet(),
            "selected_upstream_dns" to com.aistudio.netgate.data.model.UpstreamDnsServer.values().map { it.name }.toSet(),
            "youtube_restricted_mode" to com.aistudio.netgate.data.model.YouTubeRestrictedMode.values().map { it.name }.toSet(),
            "sni_proxy_preset" to com.aistudio.netgate.data.model.SniProxyPreset.values().map { it.name }.toSet(),
            "status_bar_speed_style" to com.aistudio.netgate.data.model.StatusBarSpeedStyle.values().map { it.name }.toSet(),
            "visual_performance_priority" to com.aistudio.netgate.data.model.VisualPerformancePriority.values().map { it.name }.toSet(),
            "background_animation" to com.aistudio.netgate.data.model.BackgroundAnimationStyle.values().map { it.name }.toSet(),
            "app_icon_style" to com.aistudio.netgate.data.model.AppIconStyle.values().map { it.name }.toSet(),
            "haptic_feedback_strength" to com.aistudio.netgate.data.model.HapticFeedbackStrength.values().map { it.name }.toSet(),
            "dpi_bypass_mode" to com.aistudio.netgate.data.model.DpiBypassMode.values().map { it.name }.toSet(),
            "dns_transport_mode" to com.aistudio.netgate.data.model.DnsTransportMode.values().map { it.name }.toSet(),
            "data_usage_limit_period" to com.aistudio.netgate.data.model.DataUsageLimitPeriod.values().map { it.name }.toSet(),
            "blur_engine_style" to com.aistudio.netgate.data.model.BlurEngineStyle.values().map { it.name }.toSet()
        )

        fun validateImportedPreference(name: String, raw: String): Result<Unit> = runCatching {
            require(raw.length >= 2) { "Preference value is too short: $name" }
            val key = ALL_KEYS.firstOrNull { it.name == name }
                ?: throw IllegalArgumentException("Unknown preference key: $name")
            val expectedPrefix = when {
                name in BOOLEAN_KEYS -> "b:"
                name in STRINGSET_KEYS -> "ss:"
                name in INT_KEYS -> "i:"
                name in LONG_KEYS -> "l:"
                name in FLOAT_KEYS -> "f:"
                name in STRING_KEYS -> "s:"
                else -> throw IllegalArgumentException("Unsupported preference type: $name")
            }
            require(raw.startsWith(expectedPrefix)) { "Preference $name has the wrong value type" }
            when (expectedPrefix) {
                "i:" -> {
                    val value = raw.substring(2).toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid integer for preference $name")
                    INT_RANGES[name]?.let { range ->
                        require(value in range) { "Preference $name is out of range" }
                    }
                }
                "l:" -> {
                    val value = raw.substring(2).toLongOrNull()
                        ?: throw IllegalArgumentException("Invalid long for preference $name")
                    if (name == Keys.DATA_USAGE_LIMIT_BYTES.name) {
                        require(value >= 0L) { "Preference $name is out of range" }
                    }
                }
                "f:" -> {
                    val value = raw.substring(2).toFloatOrNull()
                        ?: throw IllegalArgumentException("Invalid float for preference $name")
                    FLOAT_RANGES[name]?.let { range ->
                        require(value in range) { "Preference $name is out of range" }
                    }
                }
                "s:" -> {
                    ENUM_VALUES[name]?.let { allowed ->
                        require(raw.substring(2) in allowed) { "Invalid value for preference $name" }
                    }
                }
            }
        }

    }

    private fun serializeObservedWifi(item: SavedWifiNetworkInfo): String? = runCatching {
        JSONObject().apply {
            put("ssid", item.ssid)
            put("bssid", item.bssid)
            put("standard", item.standardLabel)
            put("freq", item.frequencyMhz ?: -1)
            put("band", item.bandLabel ?: "")
            put("channel", item.channel ?: -1)
            put("rssi", item.rssiDbm ?: Int.MIN_VALUE)
            put("txMbps", item.linkSpeedMbps ?: -1)
            put("rxMbps", item.rxLinkSpeedMbps ?: -1)
            put("security", item.securityLabel)
            put("seenAt", item.lastSeenAtMs)
        }.toString()
    }.getOrNull()

    private fun parseObservedWifi(raw: Set<String>?): List<SavedWifiNetworkInfo> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.mapNotNull { line ->
            runCatching {
                val obj = JSONObject(line)
                val ssid = obj.optString("ssid", "").trim()
                if (ssid.isEmpty()) return@mapNotNull null
                val rssi = obj.optInt("rssi", Int.MIN_VALUE).takeIf { it in -120..-1 }
                val freq = obj.optInt("freq", -1).takeIf { it > 0 }
                val channel = obj.optInt("channel", -1).takeIf { it > 0 }
                val txMbps = obj.optInt("txMbps", -1).takeIf { it > 0 }
                val rxMbps = obj.optInt("rxMbps", -1).takeIf { it > 0 }
                SavedWifiNetworkInfo(
                    ssid = ssid,
                    bssid = obj.optString("bssid", ""),
                    standardLabel = obj.optString("standard", "Wi-Fi").ifBlank { "Wi-Fi" },
                    frequencyMhz = freq,
                    bandLabel = obj.optString("band", "").takeIf { it.isNotBlank() },
                    channel = channel,
                    rssiDbm = rssi,
                    linkSpeedMbps = txMbps,
                    rxLinkSpeedMbps = rxMbps,
                    quality = classifyWifiSignalQuality(rssi),
                    securityLabel = obj.optString("security", ""),
                    isCurrentlyConnected = false,
                    isSavedOnDevice = true,
                    sourceLabel = "Observed on Device",
                    lastSeenAtMs = obj.optLong("seenAt", 0L)
                )
            }.getOrNull()
        }.sortedByDescending { it.lastSeenAtMs }
    }

    private fun parseClientCaps(raw: Set<String>?): Map<String, Long> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = LinkedHashMap<String, Long>()
        for (entry in raw) {
            val parts = entry.split('|', limit = 2)
            if (parts.size == 2) {
                val ip = parts[0].trim()
                val bytes = parts[1].toLongOrNull() ?: 0L
                if (ip.isNotEmpty() && bytes > 0L) out[ip] = bytes
            }
        }
        return out
    }

    private fun parseClientLabels(raw: Set<String>?): Map<String, String> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (entry in raw) {
            val parts = entry.split('|', limit = 2)
            if (parts.size == 2) {
                val ip = parts[0].trim()
                val label = parts[1].trim()
                if (ip.isNotEmpty() && label.isNotEmpty()) out[ip] = label
            }
        }
        return out
    }
}
