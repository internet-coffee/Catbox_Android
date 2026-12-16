package com.android.catboxclient

import android.app.Application
import androidx.lifecycle.AndroidViewModel

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PreferenceRepository(application)

    fun getUserHash(): String = repository.getUserHash()

    fun onUserHashChange(hash: String) = repository.saveUserHash(hash)
}