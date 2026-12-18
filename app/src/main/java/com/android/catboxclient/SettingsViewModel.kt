package com.android.catboxclient

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.catboxclient.update.UpdateChecker
import com.android.catboxclient.update.UpdateNotifications
import com.android.catboxclient.update.UpdateResult
import com.android.catboxclient.update.appVersionName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PreferenceRepository(application)

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    // Toast
    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = _messages.receiveAsFlow()

    fun getUserHash(): String = repository.getUserHash()

    fun onUserHashChange(hash: String) = repository.saveUserHash(hash)

    fun onCheckUpdate() {
        if (_isCheckingUpdate.value) return
        _isCheckingUpdate.value = true
        _messages.trySend(R.string.update_checking)

        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val result = withContext(Dispatchers.IO) {
                    UpdateChecker.check(app.appVersionName())
                }
                when (result) {
                    is UpdateResult.Available -> {
                        UpdateNotifications.notifyAvailable(app)
                        _messages.trySend(R.string.update_available)
                    }

                    UpdateResult.UpToDate -> _messages.trySend(R.string.update_up_to_date)
                    UpdateResult.Failed -> _messages.trySend(R.string.update_check_failed)
                }
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }
}