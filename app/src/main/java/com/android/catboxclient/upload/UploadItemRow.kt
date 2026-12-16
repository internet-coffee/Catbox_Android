package com.android.catboxclient.upload

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.android.catboxclient.ItemStatus
import com.android.catboxclient.R
import com.android.catboxclient.UploadItem
import com.android.catboxclient.common.FileType
import com.android.catboxclient.common.icon
import com.android.catboxclient.ui.theme.CatboxTheme
import com.android.catboxclient.ui.theme.Sizes
import com.android.catboxclient.ui.theme.Spacing

/** 清單中的一列：檔案圖示、檔名（含大小）、狀態；已完成時可展開四個動作。 */
@Composable
fun UploadItemRow(
    item: UploadItem,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCopy: (url: String) -> Unit,
    onShowQr: (url: String) -> Unit,
    onShare: (url: String) -> Unit,
    onOpen: (url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val doneUrl = (item.status as? ItemStatus.Done)?.url
    val sizeText = remember(item.sizeBytes) {
        if (item.sizeBytes >= 0) Formatter.formatShortFileSize(context, item.sizeBytes) else null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // 只有已完成的檔案才可點擊展開，其他狀態不要出現「按鈕」語意
            .then(
                if (doneUrl != null) {
                    Modifier.clickable(
                        onClickLabel = stringResource(
                            if (expanded) R.string.upload_item_actions_hide
                            else R.string.upload_item_actions_show
                        ),
                        role = Role.Button,
                        onClick = onToggleExpanded
                    )
                } else {
                    Modifier
                }
            )
            .padding(vertical = Spacing.small)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = item.fileType.icon,
                contentDescription = null, // 裝飾用，旁邊已有檔名
                modifier = Modifier.size(Sizes.fileTypeIcon)
            )
            Spacer(modifier = Modifier.width(Spacing.medium))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (sizeText != null) {
                        Spacer(modifier = Modifier.width(Spacing.extraSmall))
                        Text(
                            text = stringResource(R.string.upload_item_size, sizeText),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                    }
                }
                ItemStatusLine(item)
            }
        }

        if (doneUrl != null) {
            AnimatedVisibility(visible = expanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = Spacing.small),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small)
                ) {
                    ActionButton(
                        Icons.Default.OpenInBrowser,
                        R.string.action_open
                    ) { onOpen(doneUrl) }
                    ActionButton(
                        Icons.Default.ContentCopy,
                        R.string.action_copy
                    ) { onCopy(doneUrl) }
                    ActionButton(Icons.Default.Share, R.string.action_share) { onShare(doneUrl) }
                    ActionButton(
                        Icons.Default.QrCode,
                        R.string.action_qr_code
                    ) { onShowQr(doneUrl) }
                }
            }
        }
    }
}

@Composable
private fun ItemStatusLine(item: UploadItem) {
    val lineHeight = with(LocalDensity.current) {
        MaterialTheme.typography.bodyMedium.lineHeight.toDp()
    }
    Box(
        modifier = Modifier.heightIn(min = lineHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        when (val status = item.status) {
            is ItemStatus.Waiting -> Text(
                text = stringResource(R.string.upload_status_waiting),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            is ItemStatus.Uploading -> {
                val progressModifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.progressBarHeight)
                if (item.sizeBytes > 0) {
                    LinearProgressIndicator(
                        progress = { status.progress },
                        modifier = progressModifier,
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    // 不知道檔案大小時無法算進度，改用不確定進度條
                    LinearProgressIndicator(
                        modifier = progressModifier,
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            is ItemStatus.Done -> Text(
                text = stringResource(R.string.upload_status_done),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )

            is ItemStatus.Failed -> Text(
                text = stringResource(status.messageRes, *status.args.toTypedArray()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    @StringRes labelRes: Int,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // 旁邊有文字標籤
            modifier = Modifier.size(ButtonDefaults.IconSize)
        )
        Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(labelRes))
    }
}

// ───────── Preview ─────────

private class UploadItemPreviewProvider : PreviewParameterProvider<UploadItem> {
    override val values = sequenceOf(
        UploadItem(
            0,
            "2025-0401.png",
            FileType.IMAGE,
            9_646_899L,
            ItemStatus.Done("https://files.catbox.moe/a1b2c3.png")
        ),
        UploadItem(
            1,
            "report-final-version-2025-04-01-0000.pdf",
            FileType.PDF,
            131_072L,
            ItemStatus.Uploading(0.42f)
        ),
        UploadItem(2, "notes.txt", FileType.TEXT, 2_048L, ItemStatus.Waiting),
        UploadItem(
            3,
            "broken.apk",
            FileType.APK,
            31_457_280L,
            ItemStatus.Failed(R.string.error_unknown)
        )
    )
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Large font", showBackground = true, fontScale = 1.5f)
@Composable
private fun UploadItemRowPreview(
    @PreviewParameter(UploadItemPreviewProvider::class) item: UploadItem
) {
    CatboxTheme {
        UploadItemRow(
            item = item,
            expanded = item.status is ItemStatus.Done,
            onToggleExpanded = {},
            onCopy = {},
            onShowQr = {},
            onShare = {},
            onOpen = {}
        )
    }
}
