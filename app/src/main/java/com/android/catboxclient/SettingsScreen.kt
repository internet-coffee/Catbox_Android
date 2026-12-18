package com.android.catboxclient

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.catboxclient.ui.theme.CatboxTheme
import com.android.catboxclient.ui.theme.Sizes
import com.android.catboxclient.ui.theme.Spacing

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel()
) {
    // 輸入中的文字由 UI 持有 變更時同步寫入儲存層。
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    var userHash by remember { mutableStateOf(viewModel.getUserHash()) }

    LaunchedEffect(viewModel, lifecycleOwner) {
        var toast: Toast? = null
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.messages.collect { messageRes ->
                toast?.cancel()
                toast = Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).also { it.show() }
            }
        }
    }

    SettingsContent(
        userHash = userHash,
        onUserHashChange = {
            userHash = it
            viewModel.onUserHashChange(it)
        },
        isCheckingUpdate = isCheckingUpdate,
        onCheckUpdate = viewModel::onCheckUpdate,
        onBack = onBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsContent(
    userHash: String,
    onUserHashChange: (String) -> Unit,
    isCheckingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.content_description_back)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(Spacing.medium)
        ) {
            Text(
                text = stringResource(R.string.settings_section_account),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(Spacing.medium))

            var passwordVisible by rememberSaveable { mutableStateOf(false) }

            OutlinedTextField(
                value = userHash,
                onValueChange = onUserHashChange,
                label = { Text(stringResource(R.string.settings_user_hash_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false
                ),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    val image =
                        if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = image,
                            contentDescription = stringResource(
                                if (passwordVisible) {
                                    R.string.content_description_hide_user_hash
                                } else {
                                    R.string.content_description_show_user_hash
                                }
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    Text(stringResource(R.string.settings_user_hash_hint))
                }
            )

            Spacer(modifier = Modifier.weight(1f))

            OutlinedButton(
                onClick = onCheckUpdate,
                enabled = !isCheckingUpdate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.primaryButtonHeight)
            ) {
                Text(
                    stringResource(R.string.settings_check_update),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.5f)
@Composable
private fun SettingsContentPreview() {
    CatboxTheme {
        SettingsContent(
            userHash = "0123456789abcdef",
            onUserHashChange = {},
            isCheckingUpdate = false,
            onCheckUpdate = {},
            onBack = {}
        )
    }
}