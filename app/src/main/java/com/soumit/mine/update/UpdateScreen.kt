package com.soumit.mine.update

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soumit.mine.R
import com.soumit.mine.ui.theme.MineTheme
import java.io.File
import java.util.Locale

@Composable
fun UpdateRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isForcedUpdate: Boolean = false,
    updateViewModel: UpdateViewModel = viewModel()
) {
    val uiState by updateViewModel.uiState.collectAsState()

    UpdateScreen(
        uiState = uiState,
        isForcedUpdate = isForcedUpdate,
        onBack = onBack,
        onCheckForUpdates = updateViewModel::checkForUpdates,
        onDownload = updateViewModel::startDownload,
        onCancelDownload = updateViewModel::cancelDownload,
        onInstall = updateViewModel::installApk,
        onOpenInstallPermissionSettings = updateViewModel::openInstallPermissionSettings,
        onDismissPermissionGuidance = updateViewModel::dismissPermissionGuidance,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateScreen(
    uiState: UpdateUiState,
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: (File) -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onDismissPermissionGuidance: () -> Unit,
    modifier: Modifier = Modifier,
    isForcedUpdate: Boolean = false
) {
    if (isForcedUpdate) {
        BackHandler(enabled = true) { /* Consume back while forced update is active */ }
    } else {
        BackHandler(onBack = onBack)
    }
    val colorScheme = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (!isForcedUpdate) {
                TopAppBar(
                    title = { Text("App Updates") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Version Header Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        modifier = Modifier.size(64.dp),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_background),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = "Mine Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "Mine",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Installed ${uiState.currentVersionName.ifBlank { "1.0.0" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
                    if (uiState.updateInfo == null) {
                        if (uiState.isUpToDate && !uiState.isChecking) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "You're up to date",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        FilledTonalButton(
                            onClick = onCheckForUpdates,
                            enabled = !uiState.isChecking && uiState.downloadStatus !is DownloadStatus.Progress,
                            shape = CircleShape
                        ) {
                            if (uiState.isChecking) {
                                LoadingIndicator(
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Checking...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Check for Updates")
                            }
                        }
                        val latestNotes = uiState.latestChangelog
                        if (!latestNotes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(20.dp))
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "What's new",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = latestNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

            // Permission Guidance Banner
            AnimatedVisibility(visible = uiState.showPermissionGuidance) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.tertiaryContainer
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Allow app installs",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissPermissionGuidance,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Grant \"Install unknown apps\" permission for Mine to install downloaded updates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(onClick = onOpenInstallPermissionSettings) {
                            Text("Open Settings")
                        }
                    }
                }
            }

            // Error Card
            val activeError = uiState.installError ?: uiState.errorMessage
            if (activeError != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = activeError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Available Update Card
            val info = uiState.updateInfo
            if (info != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Version ${info.versionName} available",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colorScheme.onSurface
                                )
                                if (info.sizeBytes > 0L) {
                                    Text(
                                        text = formatBytes(info.sizeBytes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            when (val status = uiState.downloadStatus) {
                                is DownloadStatus.Idle -> {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Button(
                                        onClick = onDownload,
                                        shape = CircleShape
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Update")
                                    }
                                }
                                is DownloadStatus.Progress -> {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    OutlinedButton(
                                        onClick = onCancelDownload,
                                        shape = CircleShape
                                    ) {
                                        Text("Cancel")
                                    }
                                }
                                is DownloadStatus.Completed -> {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Button(
                                        onClick = { onInstall(status.apkFile) },
                                        shape = CircleShape
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.InstallMobile,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Install")
                                    }
                                }
                                is DownloadStatus.Failed -> {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Button(
                                        onClick = onDownload,
                                        shape = CircleShape
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "What's new",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = info.changelog,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        }

                        when (val status = uiState.downloadStatus) {
                            is DownloadStatus.Idle -> Unit

                            is DownloadStatus.Progress -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LinearWavyProgressIndicator(
                                        progress = { status.progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${(status.progress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colorScheme.primary
                                        )
                                        Text(
                                            text = if (status.totalBytes > 0L) {
                                                "${formatBytes(status.downloadedBytes)} / ${formatBytes(status.totalBytes)}"
                                            } else {
                                                formatBytes(status.downloadedBytes)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            is DownloadStatus.Completed -> Unit

                            is DownloadStatus.Failed -> {
                                Text(
                                    text = status.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.error,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.getDefault(), "%.1f MB", mb)
    } else {
        String.format(Locale.getDefault(), "%.0f KB", bytes / 1024.0)
    }
}

// ==========================================
// PREVIEWS
// ==========================================

private val previewUpdateInfo = AppUpdateInfo(
    versionName = "1.2.0",
    changelog = "• Redesigned Auth screen with Material 3 Expressive\n• Added GitHub Releases in-app updater\n• Stability and performance improvements",
    downloadUrl = "https://example.com/app-release.apk",
    apkName = "mine-v1.2.0.apk",
    sizeBytes = 14_680_064L
)

@Preview(name = "Update - Available Light", showBackground = true)
@Composable
fun UpdateScreenAvailablePreview() {
    MineTheme(darkTheme = false) {
        UpdateScreen(
            uiState = UpdateUiState(
                currentVersionName = "1.0.0",
                currentVersionCode = 1,
                updateInfo = previewUpdateInfo
            ),
            onBack = {},
            onCheckForUpdates = {},
            onDownload = {},
            onCancelDownload = {},
            onInstall = {},
            onOpenInstallPermissionSettings = {},
            onDismissPermissionGuidance = {}
        )
    }
}

@Preview(name = "Update - Available Dark", showBackground = true)
@Composable
fun UpdateScreenAvailableDarkPreview() {
    MineTheme(darkTheme = true) {
        UpdateScreen(
            uiState = UpdateUiState(
                currentVersionName = "1.0.0",
                currentVersionCode = 1,
                updateInfo = previewUpdateInfo
            ),
            onBack = {},
            onCheckForUpdates = {},
            onDownload = {},
            onCancelDownload = {},
            onInstall = {},
            onOpenInstallPermissionSettings = {},
            onDismissPermissionGuidance = {}
        )
    }
}

@Preview(name = "Update - Downloading", showBackground = true)
@Composable
fun UpdateScreenDownloadingPreview() {
    MineTheme {
        UpdateScreen(
            uiState = UpdateUiState(
                currentVersionName = "1.0.0",
                currentVersionCode = 1,
                updateInfo = previewUpdateInfo,
                downloadStatus = DownloadStatus.Progress(
                    downloadedBytes = 8_388_608L,
                    totalBytes = 14_680_064L,
                    progress = 0.57f
                )
            ),
            onBack = {},
            onCheckForUpdates = {},
            onDownload = {},
            onCancelDownload = {},
            onInstall = {},
            onOpenInstallPermissionSettings = {},
            onDismissPermissionGuidance = {}
        )
    }
}

@Preview(name = "Update - Up to Date", showBackground = true)
@Composable
fun UpdateScreenUpToDatePreview() {
    MineTheme {
        UpdateScreen(
            uiState = UpdateUiState(
                currentVersionName = "1.2.0",
                currentVersionCode = 3,
                isUpToDate = true,
                latestChangelog = previewUpdateInfo.changelog
            ),
            onBack = {},
            onCheckForUpdates = {},
            onDownload = {},
            onCancelDownload = {},
            onInstall = {},
            onOpenInstallPermissionSettings = {},
            onDismissPermissionGuidance = {}
        )
    }
}

@Preview(name = "Update - Error", showBackground = true)
@Composable
fun UpdateScreenErrorPreview() {
    MineTheme {
        UpdateScreen(
            uiState = UpdateUiState(
                currentVersionName = "1.0.0",
                currentVersionCode = 1,
                errorMessage = "GitHub API returned HTTP 403"
            ),
            onBack = {},
            onCheckForUpdates = {},
            onDownload = {},
            onCancelDownload = {},
            onInstall = {},
            onOpenInstallPermissionSettings = {},
            onDismissPermissionGuidance = {}
        )
    }
}
