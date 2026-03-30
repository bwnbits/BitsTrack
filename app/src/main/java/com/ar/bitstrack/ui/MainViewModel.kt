package com.ar.bitstrack.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ar.bitstrack.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository(application)

    private val _theme = MutableStateFlow(repository.theme)
    val theme: StateFlow<String> = _theme

    private val _overlayEnabled = MutableStateFlow(repository.overlayEnabled)
    val overlayEnabled: StateFlow<Boolean> = _overlayEnabled

    fun updateTheme(newTheme: String) {
        repository.theme = newTheme
        _theme.value = newTheme
    }

    fun toggleOverlay(enabled: Boolean) {
        repository.overlayEnabled = enabled
        _overlayEnabled.value = enabled
    }
}
