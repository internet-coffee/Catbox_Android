package com.android.catboxclient.history

import androidx.compose.runtime.Immutable
import com.android.catboxclient.ServiceType
import com.android.catboxclient.common.FileType
import java.util.UUID

/** 存在檔案裡的一筆上傳紀錄（資料層模型） */
@Immutable
data class HistoryEntry(
    val id: String,
    val fileName: String,
    val url: String,
    val service: ServiceType,
    val uploadedAt: Long
) {
    companion object {
        fun create(
            fileName: String,
            url: String,
            service: ServiceType,
            uploadedAt: Long = System.currentTimeMillis()
        ): HistoryEntry = HistoryEntry(
            id = UUID.randomUUID().toString(),
            fileName = fileName,
            url = url,
            service = service,
            uploadedAt = uploadedAt
        )
    }
}

/** UI 顯示用模型 */
@Immutable
data class HistoryItemUiModel(
    val id: String,
    val fileName: String,
    val fileType: FileType,
    val url: String,
    val uploadedAt: Long
)

sealed interface HistoryUiState {
    data object Loading : HistoryUiState
    data object Empty : HistoryUiState

    @Immutable
    data class Success(val items: List<HistoryItemUiModel>) : HistoryUiState
}