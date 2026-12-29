package com.android.catboxclient.upload

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.android.catboxclient.ItemStatus
import com.android.catboxclient.R
import com.android.catboxclient.UploadItem
import com.android.catboxclient.UploadSession
import com.android.catboxclient.common.FileType
import com.android.catboxclient.common.QrCodeDialog
import com.android.catboxclient.ui.theme.CatboxTheme
import com.android.catboxclient.ui.theme.Spacing

/**
 * 上傳畫面：標題、檔案清單、底部的整體進度卡片。
 * 已完成的檔案點一下會展開「複製 / QR Code / 分享 / 開啟」。
 */
@Composable
fun UploadSessionContent(
    session: UploadSession,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onCopy: (url: String) -> Unit,
    onOpen: (url: String) -> Unit,
    onShare: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    // 同一時間只展開一列；旋轉後保留
    var expandedId by rememberSaveable { mutableStateOf<Int?>(null) }
    var qrUrl by rememberSaveable { mutableStateOf<String?>(null) }

    qrUrl?.let { url ->
        QrCodeDialog(url = url, onDismiss = { qrUrl = null })
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.state_uploading),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(Spacing.medium))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(items = session.items, key = { it.id }) { item ->
                UploadItemRow(
                    item = item,
                    expanded = expandedId == item.id,
                    onToggleExpanded = {
                        expandedId = if (expandedId == item.id) null else item.id
                    },
                    onCopy = onCopy,
                    onShowQr = { qrUrl = it },
                    onShare = onShare,
                    onOpen = onOpen
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.medium))
        UploadSummaryCard(session = session, onCancel = onCancel, onDone = onDone, onCopyAll = onCopy)
    }
}

// ───────── Preview ─────────

private val previewItems = listOf(
    UploadItem(
        id = 0,
        fileName = "2025-04010-a-very-long-file-name-0000.pdf",
        fileType = FileType.PDF,
        sizeBytes = 131_072L,
        status = ItemStatus.Done("https://files.catbox.moe/a1b2c3.pdf")
    ),
    UploadItem(
        id = 1,
        fileName = "2025-0401.png",
        fileType = FileType.IMAGE,
        sizeBytes = 10_066_329L,
        status = ItemStatus.Uploading(progress = 0.42f)
    ),
    UploadItem(
        id = 2,
        fileName = "notes.txt",
        fileType = FileType.TEXT,
        sizeBytes = 2_048L,
        status = ItemStatus.Waiting
    )
)

private class UploadSessionPreviewProvider : PreviewParameterProvider<UploadSession> {
    override val values = sequenceOf(
        // 上傳中
        UploadSession(items = previewItems, bytesPerSecond = 5_662_310L),
        // 全部完成
        UploadSession(
            items = previewItems.map {
                it.copy(status = ItemStatus.Done("https://files.catbox.moe/${it.id}"))
            },
            bytesPerSecond = 5_662_310L
        ),
        // 完成但有一個失敗
        UploadSession(
            items = previewItems.mapIndexed { index, item ->
                if (index == 2) {
                    item.copy(status = ItemStatus.Failed(messageRes = R.string.error_unknown))
                } else {
                    item.copy(status = ItemStatus.Done("https://files.catbox.moe/${item.id}"))
                }
            },
            bytesPerSecond = 5_662_310L
        )
    )
}

@Preview(name = "Light", showBackground = true, heightDp = 640)
@Preview(
    name = "Dark",
    showBackground = true,
    heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Large font", showBackground = true, heightDp = 640, fontScale = 1.5f)
@Composable
private fun UploadSessionContentPreview(
    @PreviewParameter(UploadSessionPreviewProvider::class) session: UploadSession
) {
    CatboxTheme {
        UploadSessionContent(
            session = session,
            onCancel = {},
            onDone = {},
            onCopy = {},
            onOpen = {},
            onShare = {},
            modifier = Modifier.fillMaxSize()
        )
    }
}
