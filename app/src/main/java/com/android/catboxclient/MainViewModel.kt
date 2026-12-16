package com.android.catboxclient

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UploadOptions(
    val service: ServiceType = ServiceType.CATBOX,
    val catboxAccountMode: CatboxAccountMode = CatboxAccountMode.ANONYMOUS,
    val litterboxTime: LitterboxTime = LitterboxTime.HOUR_1
)

/**
 * 保存使用者選擇（服務、Litterbox 保存時間）
 * 送出上傳請求
 * 觀察 UploadStateHolder 的狀態給 UI
 */
class MainViewModel : ViewModel() {
    val uploadState: StateFlow<UploadState> = UploadStateHolder.state

    private val _options = MutableStateFlow(UploadOptions())
    val options: StateFlow<UploadOptions> = _options.asStateFlow()

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = _messages.receiveAsFlow()

    fun onServiceSelected(service: ServiceType) =
        _options.update { it.copy(service = service) }

    fun onLitterboxTimeSelected(time: LitterboxTime) =
        _options.update { it.copy(litterboxTime = time) }

    fun onCatboxAccountModeSelected(mode: CatboxAccountMode) =
        _options.update { it.copy(catboxAccountMode = mode) }

    /** Authorized 需要已設定 user hash */
    fun checkReadyToUpload(context: Context): Boolean {
        val options = _options.value
        val needsUserHash = options.service == ServiceType.CATBOX &&
                options.catboxAccountMode == CatboxAccountMode.AUTHORIZED
        if (needsUserHash && PreferenceRepository(context).getUserHash().isBlank()) {
            _messages.trySend(R.string.error_user_hash_required)
            return false
        }
        return true
    }

    fun uploadFiles(context: Context, uris: List<Uri>) {
        if (uris.isEmpty() || uploadState.value.isBusy) return

        UploadStateHolder.set(UploadState.Preparing)
        val options = _options.value
        viewModelScope.launch {
            val scheduled = withContext(Dispatchers.IO) {
                UploadScheduler.enqueue(
                    context,
                    UploadRequest(
                        uris,
                        options.service,
                        options.litterboxTime,
                        options.catboxAccountMode
                    )
                )
            }
            if (!scheduled) {
                UploadStateHolder.reset()
                _messages.trySend(R.string.error_schedule_failed)
            }
        }
    }

    fun cancelUpload(context: Context) = UploadScheduler.cancel(context)

    fun resetState() = UploadStateHolder.reset()
}