package com.example.model

import android.net.Uri

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Queued(val downloadId: Long) : ApkDownloadState
    data class Downloading(
        val downloadId: Long,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ApkDownloadState
    data class Paused(val downloadId: Long, val reason: String) : ApkDownloadState
    data class Completed(val downloadId: Long, val localUri: Uri) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}
