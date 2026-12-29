package com.android.catboxclient

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.catboxclient.ui.theme.Sizes
import com.android.catboxclient.ui.theme.Spacing
import com.android.catboxclient.upload.UploadSessionContent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatboxScreen(
    sharedUris: List<Uri>,
    onSharedUrisConsumed: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uploadState.collectAsStateWithLifecycle()
    val options by viewModel.options.collectAsStateWithLifecycle()

    val filePickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            if (uris.isNotEmpty()) viewModel.uploadFiles(context.applicationContext, uris)
        }

    LaunchedEffect(sharedUris) {
        if (sharedUris.isNotEmpty()) {
            if (state.isBusy) {
                Toast.makeText(context, R.string.error_upload_in_progress, Toast.LENGTH_LONG).show()
            } else if (viewModel.checkReadyToUpload(context.applicationContext)) {
                viewModel.uploadFiles(context.applicationContext, sharedUris)
            }
            onSharedUrisConsumed()
        }
    }

// Android 13+ 通知權限
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!permissionAsked &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionAsked = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.messages.collect { messageRes ->
                Toast.makeText(context, messageRes, Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            if (state !is UploadState.Active) {
                TopAppBar(
                    title = {},
                    actions = {
                        IconButton(onClick = onNavigateToHistory) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = stringResource(R.string.label_history)
                            )
                        }
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = stringResource(R.string.label_settings)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Companion.Transparent)
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.Companion
                .fillMaxSize()
                .padding(paddingValues)
                .padding(Spacing.large),
            horizontalAlignment = Alignment.Companion.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (val currentState = state) {
                is UploadState.Idle -> {
                    Icon(
                        painter = painterResource(id = R.drawable.outlined_package),
                        contentDescription = null,
                        Modifier.size(Sizes.heroIcon),
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Spacer(Modifier.height(Spacing.extraLarge))

                    val descriptionRes = when (options.service) {
                        ServiceType.CATBOX -> R.string.description_catbox
                        ServiceType.LITTERBOX -> R.string.description_litterbox
                    }
                    Text(
                        text = stringResource(descriptionRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Companion.Center,
                        minLines = 2
                    )

                    Spacer(Modifier.height(Spacing.medium))

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.Companion.fillMaxWidth()) {
                        SegmentedButton(
                            selected = options.service == ServiceType.CATBOX,
                            onClick = { viewModel.onServiceSelected(ServiceType.CATBOX) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = 0,
                                count = ServiceType.entries.size
                            )
                        ) { Text(stringResource(R.string.service_catbox)) }
                        SegmentedButton(
                            selected = options.service == ServiceType.LITTERBOX,
                            onClick = { viewModel.onServiceSelected(ServiceType.LITTERBOX) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = 1,
                                count = ServiceType.entries.size
                            )
                        ) { Text(stringResource(R.string.service_litterbox)) }
                    }

                    Box(
                        modifier = Modifier.Companion
                            .fillMaxWidth()
                            .heightIn(min = Sizes.optionRowMinHeight)
                            .padding(top = Spacing.medium)
                    ) {
                        if (options.service == ServiceType.LITTERBOX) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.Companion.fillMaxWidth()) {
                                LitterboxTime.entries.forEachIndexed { index, time ->
                                    SegmentedButton(
                                        selected = options.litterboxTime == time,
                                        onClick = { viewModel.onLitterboxTimeSelected(time) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = LitterboxTime.entries.size
                                        )
                                    ) { Text(stringResource(time.labelRes)) }
                                }
                            }
                        } else {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.Companion.fillMaxWidth()) {
                                CatboxAccountMode.entries.forEachIndexed { index, mode ->
                                    SegmentedButton(
                                        selected = options.catboxAccountMode == mode,
                                        onClick = { viewModel.onCatboxAccountModeSelected(mode) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = CatboxAccountMode.entries.size
                                        )
                                    ) { Text(stringResource(mode.labelRes)) }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(Spacing.medium))

                    Button(
                        onClick = {
                            if (viewModel.checkReadyToUpload(context.applicationContext)) {
                                filePickerLauncher.launch("*/*")
                            }
                        },
                        modifier = Modifier.Companion
                            .fillMaxWidth()
                            .height(Sizes.primaryButtonHeight),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(
                            stringResource(R.string.btn_upload),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Companion.Bold
                        )
                    }
                }

                is UploadState.Preparing -> {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(Spacing.large))
                    TextButton(onClick = { viewModel.cancelUpload(context.applicationContext) }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }

                is UploadState.Active -> UploadSessionContent(
                    session = currentState.session,
                    onCancel = { viewModel.cancelUpload(context.applicationContext) },
                    onDone = viewModel::resetState,
                    onCopy = context::copyToClipboard,
                    onOpen = context::openInBrowser,
                    onShare = context::shareText,
                    modifier = Modifier.Companion.weight(1f)
                )
            }
        }
    }
}