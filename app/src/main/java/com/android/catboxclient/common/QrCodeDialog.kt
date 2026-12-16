package com.android.catboxclient.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.android.catboxclient.QrCodeGenerator
import com.android.catboxclient.R
import com.android.catboxclient.ui.theme.CatboxTheme
import com.android.catboxclient.ui.theme.Sizes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val QR_BITMAP_SIZE_PX = 300

@Composable
fun QrCodeDialog(
    url: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 依網址記住結果 避免每次重新產生
    val qrImage by produceState<ImageBitmap?>(initialValue = null, url) {
        value = withContext(Dispatchers.Default) {
            QrCodeGenerator.generate(url, size = QR_BITMAP_SIZE_PX).asImageBitmap()
        }
    }

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        title = {
            Text(
                text = stringResource(R.string.dialog_qr_title),
                modifier = Modifier.Companion.fillMaxWidth(),
                textAlign = TextAlign.Companion.Center,
                fontWeight = FontWeight.Companion.Bold
            )
        },
        text = {
            Box(
                modifier = Modifier.Companion.fillMaxWidth(),
                contentAlignment = Alignment.Companion.Center
            ) {
                Box(modifier = Modifier.Companion.size(Sizes.qrCode)) {
                    qrImage?.let { bitmap ->
                        Image(
                            bitmap = bitmap,
                            contentDescription = stringResource(R.string.content_description_qr),
                            modifier = Modifier.Companion.fillMaxSize()
                        )
                    }
                }
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun QrCodeDialogPreview() {
    CatboxTheme {
        QrCodeDialog(url = "https://files.catbox.moe/abc123.png", onDismiss = {})
    }
}