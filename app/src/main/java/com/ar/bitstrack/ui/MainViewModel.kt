package com.ar.bitstrack.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import com.ar.bitstrack.data.SettingsRepository
import com.ar.bitstrack.service.NetworkService
import com.ar.bitstrack.service.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    /* ---------------- THEME ---------------- */

    private val _theme = MutableStateFlow(repository.theme)
    val theme: StateFlow<String> = _theme

    fun updateTheme(newTheme: String) {
        repository.theme = newTheme
        _theme.value = newTheme
    }

    /* ---------------- OVERLAY ---------------- */

    private val _overlayEnabled = MutableStateFlow(repository.overlayEnabled)
    val overlayEnabled: StateFlow<Boolean> = _overlayEnabled

    fun toggleOverlay(enabled: Boolean) {
        repository.overlayEnabled = enabled
        _overlayEnabled.value = enabled
    }

    /* ---------------- RUNNING STATE ---------------- */

    private val _isRunning = MutableStateFlow(NetworkService.isRunning)
    val isRunning: StateFlow<Boolean> = _isRunning

    fun refreshServiceState() {
        _isRunning.value = NetworkService.isRunning
    }

    /* ---------------- LIMITS ---------------- */

    private val _monthlyLimit = MutableStateFlow(0f)
    val monthlyLimit: StateFlow<Float> = _monthlyLimit

    private val _isDailyLimitEnabled = MutableStateFlow(false)
    val isDailyLimitEnabled: StateFlow<Boolean> = _isDailyLimitEnabled

    init {
        loadSettings()
    }

    fun updateMonthlyLimit(limit: Float) {
        _monthlyLimit.value = limit
        prefs().edit()
            .putFloat(NetworkService.KEY_MONTHLY_LIMIT, limit)
            .apply()
    }

    fun toggleDailyLimit(enabled: Boolean) {
        _isDailyLimitEnabled.value = enabled
        prefs().edit()
            .putBoolean(NetworkService.KEY_DAILY_LIMIT_ENABLED, enabled)
            .apply()
    }

    private fun loadSettings() {
        _overlayEnabled.value = repository.overlayEnabled

        val prefs = prefs()
        _monthlyLimit.value = prefs.getFloat(NetworkService.KEY_MONTHLY_LIMIT, 0f)
        _isDailyLimitEnabled.value =
            prefs.getBoolean(NetworkService.KEY_DAILY_LIMIT_ENABLED, false)
    }

    private fun prefs() =
        getApplication<Application>()
            .getSharedPreferences("network_stats_prefs", Context.MODE_PRIVATE)

    /* ---------------- SERVICE CONTROL ---------------- */

    fun startMonitoring() {
        val context = getApplication<Application>()

        val intent = Intent(context, NetworkService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }

        if (_overlayEnabled.value) {
            context.startService(Intent(context, OverlayService::class.java))
        }

        _isRunning.value = true
    }

    fun stopMonitoring() {
        val context = getApplication<Application>()

        context.stopService(Intent(context, NetworkService::class.java))
        context.stopService(Intent(context, OverlayService::class.java))

        _isRunning.value = false
    }
}