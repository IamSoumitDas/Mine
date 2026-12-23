package com.soumit.mine.update

import java.io.File

data class AppUpdateInfo(
    val versionName: String,
    val changelog: String,
    val downloadUrl: String,
    val apkName: String,
    val sizeBytes: Long
)

sealed interface DownloadStatus {
    data object Idle : DownloadStatus
    data class Progress(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progress: Float
    ) : DownloadStatus
    data class Completed(val apkFile: File) : DownloadStatus
    data class Failed(val error: String) : DownloadStatus
}

data class UpdateUiState(
    val currentVersionName: String = "",
    val currentVersionCode: Long = 0L,
    val isChecking: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
    val isUpToDate: Boolean = false,
    val latestChangelog: String? = null,
    val downloadStatus: DownloadStatus = DownloadStatus.Idle,
    val errorMessage: String? = null,
    val showPermissionGuidance: Boolean = false,
    val installError: String? = null
)
