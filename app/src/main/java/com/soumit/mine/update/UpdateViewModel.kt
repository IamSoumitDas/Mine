package com.soumit.mine.update

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GitHubAppUpdateRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private var autoUpdateEnabled = false
    private var autoInstallTriggeredForFile: String? = null

    init {
        loadCurrentVersion()
        observeRepository()
        checkForUpdates()
    }

    fun enableAutoUpdate() {
        autoUpdateEnabled = true
        val state = _uiState.value
        if (state.updateInfo != null && state.downloadStatus is DownloadStatus.Idle) {
            startDownload()
        } else if (state.downloadStatus is DownloadStatus.Completed) {
            val file = state.downloadStatus.apkFile
            if (autoInstallTriggeredForFile != file.absolutePath) {
                autoInstallTriggeredForFile = file.absolutePath
                installApk(file)
            }
        }
    }

    private fun loadCurrentVersion() {
        val ctx = getApplication<Application>()
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ctx.packageManager.getPackageInfo(
                ctx.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        }
        _uiState.update {
            it.copy(
                currentVersionName = packageInfo.versionName ?: "1.0.0",
                currentVersionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
            )
        }
    }

    private fun observeRepository() {
        viewModelScope.launch {
            repository.latestUpdateInfo.collect { info ->
                _uiState.update {
                    it.copy(
                        updateInfo = info,
                        isUpToDate = info == null && !it.isChecking && it.errorMessage == null
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.latestChangelog.collect { changelog ->
                _uiState.update { it.copy(latestChangelog = changelog) }
            }
        }
        viewModelScope.launch {
            repository.downloadStatus.collect { status ->
                _uiState.update { it.copy(downloadStatus = status) }
                if (autoUpdateEnabled && status is DownloadStatus.Completed) {
                    val path = status.apkFile.absolutePath
                    if (autoInstallTriggeredForFile != path) {
                        autoInstallTriggeredForFile = path
                        installApk(status.apkFile)
                    }
                }
            }
        }
    }

    fun checkForUpdates() {
        if (_uiState.value.isChecking) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isChecking = true,
                    errorMessage = null,
                    installError = null,
                    isUpToDate = false
                )
            }
            val result = repository.checkForUpdate()
            result.fold(
                onSuccess = { info ->
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            updateInfo = info,
                            isUpToDate = info == null
                        )
                    }
                    if (autoUpdateEnabled && info != null &&
                        _uiState.value.downloadStatus is DownloadStatus.Idle
                    ) {
                        startDownload()
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            errorMessage = error.localizedMessage ?: "Failed to check for updates"
                        )
                    }
                }
            )
        }
    }

    fun startDownload() {
        val info = _uiState.value.updateInfo ?: return
        _uiState.update { it.copy(installError = null, showPermissionGuidance = false) }
        repository.startDownload(info)
    }

    fun cancelDownload() {
        repository.cancelDownload()
    }

    fun installApk(apkFile: File) {
        val ctx = getApplication<Application>()
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            _uiState.update { it.copy(showPermissionGuidance = true) }
            return
        }
        _uiState.update { it.copy(showPermissionGuidance = false, installError = null) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            viewModelScope.launch {
                installWithPackageInstaller(ctx, apkFile)
            }
        } else {
            installWithActionView(ctx, apkFile)
        }
    }

    private suspend fun installWithPackageInstaller(ctx: Application, apkFile: File) =
        withContext(Dispatchers.IO) {
            runCatching {
                val packageInstaller = ctx.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL
                ).apply {
                    setAppPackageName(ctx.packageName)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(
                            PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                        )
                    }
                }

                val sessionId = packageInstaller.createSession(params)
                packageInstaller.openSession(sessionId).use { session ->
                    apkFile.inputStream().use { input ->
                        session.openWrite("base.apk", 0, apkFile.length()).use { output ->
                            input.copyTo(output)
                            session.fsync(output)
                        }
                    }

                    val intent = Intent(ctx, InstallResultReceiver::class.java)
                    val pendingIntent = PendingIntent.getBroadcast(
                        ctx,
                        sessionId,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )
                    session.commit(pendingIntent.intentSender)
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(installError = error.localizedMessage ?: "Unable to start update install")
                }
            }
        }

    private fun installWithActionView(ctx: Application, apkFile: File) {
        runCatching {
            val apkUri = FileProvider.getUriForFile(
                ctx,
                "${ctx.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        }.onFailure { error ->
            _uiState.update {
                it.copy(installError = error.localizedMessage ?: "Unable to launch installer")
            }
        }
    }

    fun openInstallPermissionSettings() {
        val ctx = getApplication<Application>()
        val candidates = listOf(
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${ctx.packageName}")
            ),
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES),
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${ctx.packageName}")
            )
        )

        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                ctx.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }

        _uiState.update {
            it.copy(
                installError = "Unable to open Install Unknown Apps settings. Enable it manually in Settings → Apps → Mine."
            )
        }
    }

    fun dismissPermissionGuidance() {
        _uiState.update { it.copy(showPermissionGuidance = false) }
    }
}
