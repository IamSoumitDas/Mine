package com.soumit.mine.update

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GitHubAppUpdateRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    init {
        loadCurrentVersion()
        observeRepository()
        checkForUpdates()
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
            repository.downloadStatus.collect { status ->
                _uiState.update { it.copy(downloadStatus = status) }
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
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${ctx.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    fun dismissPermissionGuidance() {
        _uiState.update { it.copy(showPermissionGuidance = false) }
    }
}
