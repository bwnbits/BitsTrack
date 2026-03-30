package com.ar.bitstrack.ui

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ar.bitstrack.data.SettingsRepository
import com.ar.bitstrack.service.NetworkService
import com.ar.bitstrack.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class NetworkStats(
    val down: String = "0 B/s",
    val up: String = "0 B/s",
    val today: String = "0 KB",
    val todayBytes: Long = 0L,
    val monthlyBytes: Long = 0L
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository(application)

    private val _theme = MutableStateFlow(repository.theme)
    val theme: StateFlow<String> = _theme

    private val _overlayEnabled = MutableStateFlow(repository.overlayEnabled)
    val overlayEnabled: StateFlow<Boolean> = _overlayEnabled

    private val _stats = MutableStateFlow(NetworkStats())
    val stats: StateFlow<NetworkStats> = _stats

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning

    private val _monthlyLimit = MutableStateFlow(0f)
    val monthlyLimit: StateFlow<Float> = _monthlyLimit

    private val _isDailyLimitEnabled = MutableStateFlow(false)
    val isDailyLimitEnabled: StateFlow<Boolean> = _isDailyLimitEnabled

    init {
        loadSettings()
        checkServiceStatus()
    }

    fun updateTheme(newTheme: String) {
        repository.theme = newTheme
        _theme.value = newTheme
    }

    fun toggleOverlay(enabled: Boolean) {
        repository.overlayEnabled = enabled
        _overlayEnabled.value = enabled
        // Note: Permission check and service start/stop should be handled in Activity
    }

    fun updateStats(stats: NetworkStats) {
        _stats.value = stats
    }

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun updateMonthlyLimit(limit: Float) {
        _monthlyLimit.value = limit
        // Save to prefs
        getApplication<Application>().getSharedPreferences("network_stats_prefs", Context.MODE_PRIVATE).edit()
            .putFloat(NetworkService.KEY_MONTHLY_LIMIT, limit).apply()
    }

    fun toggleDailyLimit(enabled: Boolean) {
        _isDailyLimitEnabled.value = enabled
        getApplication<Application>().getSharedPreferences("network_stats_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean(NetworkService.KEY_DAILY_LIMIT_ENABLED, enabled).apply()
    }

    private fun loadSettings() {
        _overlayEnabled.value = repository.overlayEnabled

        val statsPrefs = getApplication<Application>().getSharedPreferences("network_stats_prefs", Context.MODE_PRIVATE)
        _monthlyLimit.value = statsPrefs.getFloat(NetworkService.KEY_MONTHLY_LIMIT, 0f)
        _isDailyLimitEnabled.value = statsPrefs.getBoolean(NetworkService.KEY_DAILY_LIMIT_ENABLED, false)

        _stats.value = _stats.value.copy(
            todayBytes = statsPrefs.getLong("today_bytes", 0L),
            monthlyBytes = statsPrefs.getLong("monthly_bytes", 0L)
        )
    }

    private fun checkServiceStatus() {
        val manager = getApplication<Application>().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        @Suppress("DEPRECATION")
        _isRunning.value = manager.getRunningServices(Integer.MAX_VALUE)
            .any { it.service.className == NetworkService::class.java.name }
    }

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
        _stats.value = NetworkStats()
    }
}
