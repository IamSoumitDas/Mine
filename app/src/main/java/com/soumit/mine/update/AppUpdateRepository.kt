package com.soumit.mine.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class GitHubAppUpdateRepository(
    private val context: Context,
    private val githubReleasesUrl: String = "https://api.github.com/repos/IamSoumitDas/Mine/releases/latest"
) {
    private val _latestUpdateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val latestUpdateInfo: StateFlow<AppUpdateInfo?> = _latestUpdateInfo.asStateFlow()

    private val _latestChangelog = MutableStateFlow<String?>(null)
    val latestChangelog: StateFlow<String?> = _latestChangelog.asStateFlow()

    private val _downloadStatus = MutableStateFlow<DownloadStatus>(DownloadStatus.Idle)
    val downloadStatus: StateFlow<DownloadStatus> = _downloadStatus.asStateFlow()

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    suspend fun checkForUpdate(): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(githubReleasesUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "Mine-App")
            }

            try {
                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    _latestUpdateInfo.value = null
                    return@runCatching null
                }
                if (responseCode !in 200..299) {
                    throw IllegalStateException("GitHub API returned HTTP $responseCode")
                }

                val responseBody = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseBody)
                val tagName = json.optString("tag_name", "")
                val body = json.optString("body", "")
                _latestChangelog.value = body.trim().ifBlank { null }
                val assetsArray = json.optJSONArray("assets")

                var apkName: String? = null
                var downloadUrl: String? = null
                var sizeBytes = 0L

                if (assetsArray != null) {
                    for (i in 0 until assetsArray.length()) {
                        val asset = assetsArray.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkName = name
                            downloadUrl = asset.optString("browser_download_url", "")
                            sizeBytes = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (apkName.isNullOrBlank() || downloadUrl.isNullOrBlank()) {
                    _latestUpdateInfo.value = null
                    return@runCatching null
                }

                val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(
                        context.packageName,
                        PackageManager.PackageInfoFlags.of(0)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(context.packageName, 0)
                }

                val currentVersionName = packageInfo.versionName ?: "1.0.0"
                val currentVersionCode = PackageInfoCompat.getLongVersionCode(packageInfo)

                val candidateVersion = tagName.ifBlank {
                    extractVersionFromApkName(apkName) ?: "1.0.0"
                }

                if (!isNewerVersion(candidateVersion, currentVersionName, currentVersionCode)) {
                    _latestUpdateInfo.value = null
                    return@runCatching null
                }

                val updateInfo = AppUpdateInfo(
                    versionName = candidateVersion.removePrefix("v").removePrefix("V"),
                    changelog = body.ifBlank { "Performance improvements and bug fixes." },
                    downloadUrl = downloadUrl,
                    apkName = apkName,
                    sizeBytes = sizeBytes
                )
                _latestUpdateInfo.value = updateInfo

                if (downloadJob?.isActive != true) {
                    val cached = findValidCachedApk(updateInfo.apkName, updateInfo.sizeBytes)
                    if (cached != null) {
                        _downloadStatus.value = DownloadStatus.Completed(cached)
                    } else if (_downloadStatus.value is DownloadStatus.Completed) {
                        _downloadStatus.value = DownloadStatus.Idle
                    }
                }

                updateInfo
            } finally {
                connection.disconnect()
            }
        }
    }

    fun startDownload(updateInfo: AppUpdateInfo) {
        if (downloadJob?.isActive == true) return

        val cached = findValidCachedApk(updateInfo.apkName, updateInfo.sizeBytes)
        if (cached != null) {
            _downloadStatus.value = DownloadStatus.Completed(cached)
            return
        }

        downloadJob = repoScope.launch {
            performDownload(updateInfo.downloadUrl, updateInfo.apkName, updateInfo.sizeBytes)
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val updatesDir = File(context.cacheDir, "updates")
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".tmp")) {
                file.delete()
            }
        }
        if (_downloadStatus.value is DownloadStatus.Progress) {
            _downloadStatus.value = DownloadStatus.Idle
        }
    }

    private fun findValidCachedApk(apkName: String, expectedSizeBytes: Long): File? {
        val file = File(File(context.cacheDir, "updates"), apkName)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        if (expectedSizeBytes > 0L && file.length() != expectedSizeBytes) return null
        return file
    }

    private suspend fun performDownload(
        downloadUrl: String,
        apkName: String,
        expectedSizeBytes: Long
    ) = withContext(Dispatchers.IO) {
        _downloadStatus.value = DownloadStatus.Progress(0L, expectedSizeBytes, 0f)

        val updatesDir = File(context.cacheDir, "updates").apply {
            if (!exists()) mkdirs()
        }
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".apk") && file.name != apkName) {
                file.delete()
            }
        }

        val outputFile = File(updatesDir, apkName)
        val tempFile = File(updatesDir, "$apkName.tmp")
        if (tempFile.exists()) tempFile.delete()

        var currentUrl = downloadUrl
        var connection: HttpURLConnection? = null
        var redirects = 0
        val maxRedirects = 5

        try {
            while (redirects < maxRedirects) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mine-App")
                }
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                    code == HttpURLConnection.HTTP_MOVED_TEMP ||
                    code == 307 || code == 308
                ) {
                    val newUrl = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (newUrl != null) {
                        currentUrl = newUrl
                        redirects++
                        continue
                    }
                }
                connection = conn
                break
            }

            val conn = connection ?: throw IllegalStateException("Too many redirects")
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Download failed with HTTP ${conn.responseCode}")
            }

            val totalBytes = if (conn.contentLengthLong > 0L) conn.contentLengthLong else expectedSizeBytes
            var downloadedBytes = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var bytesRead: Int
                    var lastEmitted = 0L
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        val now = System.currentTimeMillis()
                        if (now - lastEmitted >= 120L || downloadedBytes == totalBytes) {
                            val progress = if (totalBytes > 0L) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            _downloadStatus.value = DownloadStatus.Progress(downloadedBytes, totalBytes, progress)
                            lastEmitted = now
                        }
                    }
                    output.flush()
                }
            }

            if (outputFile.exists()) outputFile.delete()
            if (!tempFile.renameTo(outputFile)) {
                tempFile.copyTo(outputFile, overwrite = true)
                tempFile.delete()
            }

            _downloadStatus.value = DownloadStatus.Completed(outputFile)
        } catch (e: CancellationException) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            _downloadStatus.value = DownloadStatus.Failed(e.localizedMessage ?: "Download failed")
        } finally {
            connection?.disconnect()
        }
    }

    private fun extractVersionFromApkName(name: String): String? {
        val regex = Regex("""v?(\d+\.\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
        return regex.find(name)?.groupValues?.getOrNull(1)
    }

    internal fun isNewerVersion(
        remoteTag: String,
        currentVersionName: String,
        currentVersionCode: Long
    ): Boolean {
        val cleanRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = currentVersionName.trim().removePrefix("v").removePrefix("V")

        val remoteParts = cleanRemote.split(".").mapNotNull { it.toIntOrNull() }
        val currentParts = cleanCurrent.split(".").mapNotNull { it.toIntOrNull() }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }

        val remoteCode = cleanRemote.toLongOrNull()
        return remoteCode != null && remoteCode > currentVersionCode
    }
}
