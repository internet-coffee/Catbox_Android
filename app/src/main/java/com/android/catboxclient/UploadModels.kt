package com.android.catboxclient

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.android.catboxclient.common.FileType

/** 單一檔案在本次上傳中的狀態。 */
sealed interface ItemStatus {
    data object Waiting : ItemStatus
    data class Uploading(val progress: Float) : ItemStatus
    data class Done(val url: String) : ItemStatus
    data class Failed(
        @StringRes val messageRes: Int,
        val args: List<Any> = emptyList(),
        val progress: Float = 0f
    ) : ItemStatus
}

@Immutable
data class UploadItem(
    val id: Int,
    val fileName: String,
    val fileType: FileType,
    val sizeBytes: Long,
    val status: ItemStatus
) {
    val uploadedBytes: Long
        get() = when (val current = status) {
            is ItemStatus.Done -> sizeBytes.coerceAtLeast(0L)
            is ItemStatus.Uploading -> (sizeBytes.coerceAtLeast(0L) * current.progress).toLong()
            is ItemStatus.Failed -> (sizeBytes.coerceAtLeast(0L) * current.progress).toLong()
            else -> 0L
        }
}

@Immutable
data class UploadSession(
    val items: List<UploadItem>,
    val bytesPerSecond: Long = 0L
) {
    val totalBytes: Long
        get() = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }

    val uploadedBytes: Long
        get() = items.sumOf { it.uploadedBytes }

    val completedCount: Int
        get() = items.count { it.status is ItemStatus.Done }

    val completedUrls: List<String>
        get() = items.mapNotNull { (it.status as? ItemStatus.Done)?.url }

    val failedCount: Int
        get() = items.count { it.status is ItemStatus.Failed }

    val processedCount: Int
        get() = completedCount + failedCount

    val isFinished: Boolean
        get() = processedCount == items.size

    val overallProgress: Float
        get() = when {
            totalBytes > 0L -> (uploadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
            items.isEmpty() -> 0f
            else -> processedCount.toFloat() / items.size
        }
}

sealed interface UploadState {
    data object Idle : UploadState

    /** 已送出上傳請求 背景工作尚未開始 */
    data object Preparing : UploadState

    /** 上傳進行中或已結束 */
    data class Active(val session: UploadSession) : UploadState
}

val UploadState.isBusy: Boolean
    get() = this is UploadState.Preparing ||
            (this is UploadState.Active && !session.isFinished)