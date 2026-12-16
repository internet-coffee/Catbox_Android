package com.android.catboxclient.history

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.android.catboxclient.R
import com.android.catboxclient.common.FileType
import com.android.catboxclient.common.icon
import com.android.catboxclient.ui.theme.CatboxTheme

private const val DATE_TIME_FLAGS =
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL

@Composable
fun HistoryItem(
    item: HistoryItemUiModel,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onShowQr: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uploadedAt = remember(item.uploadedAt) {
        DateUtils.formatDateTime(context, item.uploadedAt, DATE_TIME_FLAGS)
    }

    ListItem(
        modifier = modifier.clickable(
            onClickLabel = stringResource(R.string.action_open),
            role = Role.Button,
            onClick = onClick
        ),
        leadingContent = {
            Icon(imageVector = item.fileType.icon, contentDescription = null)// 裝飾用，旁邊已有檔名
        },
        headlineContent = {
            Text(text = item.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = { Text(text = uploadedAt) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy)
                    )
                }
                HistoryItemMenu(onShowQr = onShowQr, onShare = onShare, onDelete = onDelete)
            }
        }
    )
}

private class HistoryItemPreviewProvider : PreviewParameterProvider<HistoryItemUiModel> {
    private val sampleNames = mapOf(
        FileType.IMAGE to "image.png",
        FileType.VIDEO to "video.mp4",
        FileType.AUDIO to "music.mp3",
        FileType.PDF to "document.pdf",
        FileType.TEXT to "notes.txt",
        FileType.APK to "app.apk",
        FileType.OTHER to "archive.zip"
    )

    override val values = sequence {
        FileType.entries.forEach { type ->
            val name = sampleNames.getValue(type)
            yield(sample(id = name, fileName = name))
        }
        yield(
            sample(
                id = "long",
                fileName = "a-very-long-file-name-that-should-be-truncated-in-the-middle.mp4",
            )
        )
    }

    private fun sample(id: String, fileName: String) = HistoryItemUiModel(
        id = id,
        fileName = fileName,
        fileType = FileType.fromFileName(fileName),
        url = "https://files.catbox.moe/abc123",
        uploadedAt = 1_700_000_000_000L
    )
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.5f)
@Composable
private fun HistoryItemPreview(
    @PreviewParameter(HistoryItemPreviewProvider::class) item: HistoryItemUiModel
) {
    CatboxTheme {
        HistoryItem(
            item = item,
            onClick = {},
            onCopy = {},
            onShowQr = {},
            onShare = {},
            onDelete = {})
    }
}