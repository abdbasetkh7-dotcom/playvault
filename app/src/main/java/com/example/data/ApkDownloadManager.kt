package com.example.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.model.ApkDownloadState
import com.example.model.Game
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class ApkDownloadManager(context: Context) {

    private val appContext = context.applicationContext
    private val downloadManager =
        appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _downloadStates = MutableStateFlow<Map<String, ApkDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, ApkDownloadState>> = _downloadStates.asStateFlow()

    private val activeDownloadJobs = mutableMapOf<String, Job>()
    private val downloadIdToGameId = mutableMapOf<Long, String>()

    private val completionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (completedId == -1L) return
            val gameId = downloadIdToGameId[completedId] ?: return
            queryAndApplyStatus(gameId, completedId)
        }
    }

    init {
        ContextCompat.registerReceiver(
            appContext,
            completionReceiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    fun startDownload(game: Game) {
        val url = game.apkDownloadUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            _downloadStates.update {
                it + (game.id to ApkDownloadState.Failed("Invalid APK URL"))
            }
            return
        }

        // Cancel any previous polling job for this game
        activeDownloadJobs[game.id]?.cancel()

        val safeTitle = game.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "game" }
        val fileName = "${safeTitle}_v${game.version.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.apk"

        // Remove stale file with same name in external files Downloads dir
        val downloadsDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val targetFile = if (downloadsDir != null) File(downloadsDir, fileName) else null
        if (targetFile?.exists() == true) {
            targetFile.delete()
        }

        try {
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle("${game.title} v${game.version}")
                .setDescription("Downloading ${game.title} (${game.size})")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, fileName)

            val downloadId = downloadManager.enqueue(request)
            downloadIdToGameId[downloadId] = game.id
            _downloadStates.update { it + (game.id to ApkDownloadState.Queued(downloadId)) }

            val pollJob = scope.launch {
                while (isActive) {
                    val isTerminal = queryAndApplyStatus(game.id, downloadId)
                    if (isTerminal) break
                    delay(350L)
                }
            }
            activeDownloadJobs[game.id] = pollJob
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enqueue APK download", e)
            _downloadStates.update {
                it + (game.id to ApkDownloadState.Failed(e.localizedMessage ?: "Unable to start download"))
            }
        }
    }

    fun cancelDownload(gameId: String) {
        activeDownloadJobs[gameId]?.cancel()
        activeDownloadJobs.remove(gameId)
        val downloadId = when (val state = _downloadStates.value[gameId]) {
            is ApkDownloadState.Queued -> state.downloadId
            is ApkDownloadState.Downloading -> state.downloadId
            is ApkDownloadState.Paused -> state.downloadId
            else -> null
        }
        if (downloadId != null) {
            downloadManager.remove(downloadId)
            downloadIdToGameId.remove(downloadId)
        }
        _downloadStates.update { it + (gameId to ApkDownloadState.Idle) }
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildInstallPermissionIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            )
        } else {
            Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun launchApkInstaller(localUri: Uri): Result<Unit> {
        return try {
            val contentUri = resolveFileProviderUri(localUri)
                ?: return Result.failure(IllegalStateException("Downloaded APK file could not be located."))

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(installIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch APK installer", e)
            Result.failure(e)
        }
    }

    private fun resolveFileProviderUri(localUri: Uri): Uri? {
        return when (localUri.scheme) {
            "content" -> localUri
            "file" -> {
                val path = localUri.path ?: return null
                val file = File(path)
                if (!file.exists()) return null
                FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    file
                )
            }
            else -> null
        }
    }

    private fun queryAndApplyStatus(gameId: String, downloadId: Long): Boolean {
        val query = DownloadManager.Query().setFilterById(downloadId)
        var cursor: Cursor? = null
        return try {
            cursor = downloadManager.query(query)
            if (cursor == null || !cursor.moveToFirst()) {
                _downloadStates.update { it + (gameId to ApkDownloadState.Idle) }
                return true
            }
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val bytesDownloaded =
                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val bytesTotal =
                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))

            when (status) {
                DownloadManager.STATUS_PENDING -> {
                    _downloadStates.update { it + (gameId to ApkDownloadState.Queued(downloadId)) }
                    false
                }
                DownloadManager.STATUS_RUNNING -> {
                    val percent = if (bytesTotal > 0L) {
                        ((bytesDownloaded * 100L) / bytesTotal).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    _downloadStates.update {
                        it + (gameId to ApkDownloadState.Downloading(
                            downloadId = downloadId,
                            progressPercent = percent,
                            downloadedBytes = bytesDownloaded,
                            totalBytes = bytesTotal
                        ))
                    }
                    false
                }
                DownloadManager.STATUS_PAUSED -> {
                    val reasonCode =
                        cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    _downloadStates.update {
                        it + (gameId to ApkDownloadState.Paused(downloadId, mapPauseReason(reasonCode)))
                    }
                    false
                }
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val localUriString =
                        cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                    val parsedUri = localUriString?.let { Uri.parse(it) }
                    if (parsedUri != null) {
                        _downloadStates.update {
                            it + (gameId to ApkDownloadState.Completed(downloadId, parsedUri))
                        }
                    } else {
                        _downloadStates.update {
                            it + (gameId to ApkDownloadState.Failed("Download finished but APK URI is missing."))
                        }
                    }
                    activeDownloadJobs.remove(gameId)
                    true
                }
                DownloadManager.STATUS_FAILED -> {
                    val reasonCode =
                        cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    _downloadStates.update {
                        it + (gameId to ApkDownloadState.Failed(mapErrorReason(reasonCode)))
                    }
                    activeDownloadJobs.remove(gameId)
                    true
                }
                else -> false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error querying DownloadManager status", e)
            false
        } finally {
            cursor?.close()
        }
    }

    private fun mapPauseReason(reason: Int): String = when (reason) {
        DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "Waiting for network"
        DownloadManager.PAUSED_WAITING_TO_RETRY -> "Retrying download…"
        DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Waiting for Wi-Fi"
        else -> "Paused"
    }

    private fun mapErrorReason(reason: Int): String = when (reason) {
        DownloadManager.ERROR_CANNOT_RESUME -> "Cannot resume download"
        DownloadManager.ERROR_FILE_ERROR -> "Storage write error"
        DownloadManager.ERROR_HTTP_DATA_ERROR -> "Network transfer error"
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Insufficient storage space"
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Too many redirects"
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Server returned an error"
        else -> "Download failed (code $reason)"
    }

    fun release() {
        try {
            appContext.unregisterReceiver(completionReceiver)
        } catch (_: Exception) {
        }
        activeDownloadJobs.values.forEach { it.cancel() }
        activeDownloadJobs.clear()
        scope.cancel()
    }

    companion object {
        private const val TAG = "ApkDownloadManager"
    }
}
