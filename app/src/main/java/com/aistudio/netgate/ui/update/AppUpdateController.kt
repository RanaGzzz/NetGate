package com.aistudio.netgate.ui.update

import android.app.Application
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.data.model.AppUpdateStatus
import com.aistudio.netgate.data.model.AppUpdateUiState
import com.aistudio.netgate.data.model.GitHubReleaseInfo
import com.aistudio.netgate.data.model.OtaCheckResult
import com.aistudio.netgate.data.network.GitHubUpdateCheckResult
import com.aistudio.netgate.data.network.ApkDownloadInstaller
import com.aistudio.netgate.data.network.GitHubReleaseUpdateChecker
import com.aistudio.netgate.data.network.OtaUpdateClient
import com.aistudio.netgate.security.SecurityEventLog
import com.aistudio.netgate.security.UpdateSourceValidator
import com.aistudio.netgate.service.AppLogCollector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppUpdateController(
    private val appContext: Application,
    private val scope: CoroutineScope,
    private val sendSnackbar: (String) -> Unit,
    private val readOtaManifestUrl: suspend () -> String,
    private val readIncludeBeta: () -> Boolean,
    private val checkOta: suspend (
        context: Application,
        manifestUrl: String,
        versionName: String,
        versionCode: Int
    ) -> Result<OtaCheckResult> = { ctx, url, vn, vc ->
        OtaUpdateClient.check(ctx, url, vn, vc)
    },
    private val checkGitHub: suspend (includeBeta: Boolean) -> GitHubUpdateCheckResult? = { includeBeta ->
        runCatching {
            GitHubReleaseUpdateChecker.checkForUpdates(includePrereleases = includeBeta)
        }.getOrNull()?.getOrNull()
    }
) {

    private val _state = MutableStateFlow(
        AppUpdateUiState(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE
        )
    )
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    private var lastNotifiedUpdateVersion: String? = null

    fun checkForGitHubUpdates(userInitiated: Boolean = true) {
        if (_state.value.status == AppUpdateStatus.CHECKING) return
        scope.launch {
            _state.value = _state.value.copy(
                status = AppUpdateStatus.CHECKING,
                errorMessage = null
            )
            val now = System.currentTimeMillis()
            val manifestUrl = runCatching { readOtaManifestUrl() }
                .getOrDefault(OtaUpdateClient.DEFAULT_MANIFEST_URL)
            val otaResult = checkOta(
                appContext,
                manifestUrl,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE
            )
            val github = if (otaResult.isFailure) {
                checkGitHub(readIncludeBeta())
            } else {
                null
            }

            otaResult.onSuccess { ota ->
                val release = github?.latestRelease ?: GitHubReleaseInfo(
                    tagName = "v${ota.build.versionName}",
                    versionName = ota.build.versionName,
                    title = "NetGate ${ota.build.versionName}",
                    body = ota.build.notes,
                    publishedAt = ota.build.publishedLabel,
                    htmlUrl = ota.build.htmlUrl,
                    apkDownloadUrl = ota.build.apkUrl.takeIf { it.isNotBlank() },
                    apkName = ota.build.apkUrl.substringAfterLast('/').takeIf { it.isNotBlank() }
                )
                _state.value = _state.value.copy(
                    status = if (ota.isUpdateAvailable) {
                        AppUpdateStatus.UPDATE_AVAILABLE
                    } else {
                        AppUpdateStatus.UP_TO_DATE
                    },
                    latestRelease = release,
                    recentReleases = github?.recentReleases ?: emptyList(),
                    lastCheckedAtMs = now,
                    errorMessage = null,
                    otaBuild = ota.build,
                    otaReason = ota.reason,
                    canInstallDirectly = ota.isUpdateAvailable && ota.build.apkUrl.isNotBlank()
                )
                if (ota.isUpdateAvailable) {
                    val alreadyNotified = lastNotifiedUpdateVersion == ota.build.versionName
                    if (userInitiated || !alreadyNotified) {
                        sendSnackbar(ota.reason)
                        lastNotifiedUpdateVersion = ota.build.versionName
                    }
                } else if (userInitiated) {
                    sendSnackbar(ota.reason)
                }
                AppLogCollector.info(
                    tag = "Updater",
                    title = "Update check complete",
                    message = ota.reason
                )
            }.onFailure { err ->
                val msg = err.message ?: "Unable to check for updates"
                _state.value = _state.value.copy(
                    status = AppUpdateStatus.ERROR,
                    lastCheckedAtMs = now,
                    errorMessage = msg
                )
                AppLogCollector.warn(
                    tag = "Updater",
                    title = "Update check failed",
                    message = "Update check failed"
                )
                if (userInitiated) {
                    sendSnackbar(msg)
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val current = _state.value
        val build = current.otaBuild
        if (build == null) {
            sendSnackbar("Check for updates first")
            return
        }
        if (build.apkUrl.isBlank()) {
            sendSnackbar("This update has no APK download link")
            return
        }
        val sourceCheck = UpdateSourceValidator.validate(
            build.apkUrl,
            build.sha256,
            currentVersionCode = BuildConfig.VERSION_CODE,
            targetVersionCode = build.versionCode
        )
        if (sourceCheck.isFailure) {
            SecurityEventLog.record("UPDATE_SOURCE_REJECTED", sourceCheck.exceptionOrNull()?.message ?: "invalid source")
            sendSnackbar(sourceCheck.exceptionOrNull()?.message ?: "Update source rejected")
            return
        }
        if (current.isDownloadingUpdate) return
        scope.launch {
            _state.value = current.copy(
                isDownloadingUpdate = true,
                downloadProgress = 0,
                errorMessage = null
            )
            ApkDownloadInstaller.download(appContext, build.apkUrl, build.sha256) { progress ->
                _state.value = _state.value.copy(downloadProgress = progress)
            }.onSuccess { file ->
                SecurityEventLog.record("UPDATE_DOWNLOADED", build.apkUrl)
                val install = ApkDownloadInstaller.install(appContext, file)
                _state.value = _state.value.copy(
                    isDownloadingUpdate = false,
                    downloadProgress = 100,
                    errorMessage = install.exceptionOrNull()?.message
                )
                sendSnackbar(
                    if (install.isSuccess) {
                        "Update downloaded — confirm the install prompt"
                    } else {
                        install.exceptionOrNull()?.message ?: "Could not start the install"
                    }
                )
            }.onFailure { err ->
                SecurityEventLog.record("UPDATE_DOWNLOAD_FAILED", err.message ?: "unknown")
                _state.value = _state.value.copy(
                    isDownloadingUpdate = false,
                    errorMessage = err.message
                )
                sendSnackbar(err.message ?: "Update download failed")
            }
        }
    }
}
