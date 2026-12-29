package com.android.catboxclient.upload

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.catboxclient.R
import com.android.catboxclient.UploadSession
import com.android.catboxclient.ui.theme.Sizes
import com.android.catboxclient.ui.theme.Spacing

/** 底部的整體進度：標題、進度條、檔案數 / 大小 / 速度，以及「取消」或「完成」。 */
@Composable
fun UploadSummaryCard(
    session: UploadSession,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onCopyAll: (text: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val finished = session.isFinished

    val title = when {
        !finished -> stringResource(
            R.string.upload_overall_progress,
            (session.overallProgress * 100).toInt()
        )

        session.failedCount > 0 -> stringResource(
            R.string.upload_completed_with_failures,
            session.failedCount
        )

        else -> stringResource(R.string.upload_completed)
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.medium)) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)

            Spacer(modifier = Modifier.height(Spacing.mediumSmall))
            LinearProgressIndicator(
                progress = { session.overallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.progressBarHeight),
                strokeCap = StrokeCap.Round
            )
            Spacer(modifier = Modifier.height(Spacing.mediumSmall))

            val detailStyle = MaterialTheme.typography.bodyMedium
            Text(
                text = stringResource(
                    R.string.upload_summary_files,
                    session.processedCount,
                    session.items.size
                ),
                style = detailStyle
            )
            Text(
                text = stringResource(
                    R.string.upload_summary_size,
                    Formatter.formatFileSize(context, session.uploadedBytes),
                    Formatter.formatFileSize(context, session.totalBytes)
                ),
                style = detailStyle
            )
            Text(
                text = stringResource(
                    R.string.upload_summary_speed,
                    Formatter.formatFileSize(context, session.bytesPerSecond)
                ),
                style = detailStyle
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (finished && session.completedUrls.size > 1) {
                    TextButton(onClick = { onCopyAll(session.completedUrls.joinToString("\n")) }) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(Spacing.small))
                        Text(stringResource(R.string.action_copy_all))
                    }
                }
                TextButton(onClick = if (finished) onDone else onCancel) {
                    Icon(
                        imageVector = if (finished) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = null // 旁邊有文字標籤
                    )
                    Spacer(modifier = Modifier.width(Spacing.small))
                    Text(
                        stringResource(if (finished) R.string.action_done else R.string.action_cancel)
                    )
                }
            }
        }
    }
}
