package com.android.catboxclient.history

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.catboxclient.R
import com.android.catboxclient.common.FileType
import com.android.catboxclient.common.QrCodeDialog
import com.android.catboxclient.copyToClipboard
import com.android.catboxclient.openInBrowser
import com.android.catboxclient.shareText
import com.android.catboxclient.ui.theme.CatboxTheme

class HistoryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CatboxTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    HistoryScreen(onBack = { finish() })
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HistoryContent(
        uiState = uiState,
        onBack = onBack,
        onOpen = context::openInBrowser,
        onCopy = context::copyToClipboard,
        onShare = context::shareText,
        onDelete = viewModel::onDelete,
        onClearAll = viewModel::onClearAll,
        modifier = modifier
    )
}

@Composable
private fun HistoryContent(
    uiState: HistoryUiState,
    onBack: () -> Unit,
    onOpen: (url: String) -> Unit,
    onCopy: (url: String) -> Unit,
    onShare: (url: String) -> Unit,
    onDelete: (id: String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var qrUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearAllDialog by rememberSaveable { mutableStateOf(false) }

    qrUrl?.let { url ->
        QrCodeDialog(url = url, onDismiss = { qrUrl = null })
    }

    if (showClearAllDialog) {
        ClearAllDialog(
            onConfirm = {
                showClearAllDialog = false
                onClearAll()
            },
            onDismiss = { showClearAllDialog = false }
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            HistoryTopBar(
                showClearAll = uiState is HistoryUiState.Success,
                onBack = onBack,
                onClearAll = { showClearAllDialog = true }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            is HistoryUiState.Loading -> CenteredBox(Modifier.padding(innerPadding)) {
                CircularProgressIndicator()
            }

            is HistoryUiState.Empty -> CenteredBox(Modifier.padding(innerPadding)) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            is HistoryUiState.Success -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = innerPadding
            ) {
                items(items = uiState.items, key = { it.id }) { item ->
                    HistoryItem(
                        item = item,
                        onClick = { onOpen(item.url) },
                        onCopy = { onCopy(item.url) },
                        onShowQr = { qrUrl = item.url },
                        onShare = { onShare(item.url) },
                        onDelete = { onDelete(item.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryTopBar(
    showClearAll: Boolean,
    onBack: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        modifier = modifier,
        title = { Text(stringResource(R.string.history_title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.content_description_back)
                )
            }
        },
        actions = {
            // 沒有紀錄時不顯示全部清除
            if (showClearAll) {
                IconButton(onClick = onClearAll) {
                    Icon(
                        imageVector = Icons.Default.ClearAll,
                        contentDescription = stringResource(R.string.history_clear_all)
                    )
                }
            }
        }
    )
}

@Composable
private fun CenteredBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) { content() }
}

private class HistoryUiStatePreviewProvider : PreviewParameterProvider<HistoryUiState> {
    override val values = sequenceOf(
        HistoryUiState.Loading,
        HistoryUiState.Empty,
        HistoryUiState.Success(
            listOf(
                HistoryItemUiModel(
                    id = "1",
                    fileName = "image.png",
                    fileType = FileType.IMAGE,
                    url = "https://files.catbox.moe/abc123.png",
                    uploadedAt = 1_700_000_000_000L
                ),
                HistoryItemUiModel(
                    id = "2",
                    fileName = "video.mp4",
                    fileType = FileType.VIDEO,
                    url = "https://litter.catbox.moe/xyz789.mp4",
                    uploadedAt = 1_700_000_000_000L
                )
            )
        )
    )
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.5f)
@Composable
private fun HistoryContentPreview(
    @PreviewParameter(HistoryUiStatePreviewProvider::class) uiState: HistoryUiState
) {
    CatboxTheme {
        HistoryContent(
            uiState = uiState,
            onBack = {},
            onCopy = {},
            onShare = {},
            onDelete = {},
            onOpen = {},
            onClearAll = {}
        )
    }
}