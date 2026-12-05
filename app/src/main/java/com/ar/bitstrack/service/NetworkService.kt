package com.ar.bitstrack.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.ar.bitstrack.R
import com.ar.bitstrack.data.SettingsRepository
import com.ar.bitstrack.data.UsageHistory
import java.util.*

class NetworkService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastTotalRx: Long = 0
    private var lastTotalTx: Long = 0
    private var todayTotalBytes: Long = 0
    private var monthlyTotalBytes: Long = 0
    private var lastUpdateDateKey: String = ""

    private var hasWarnedMonthly90 = false
    private var hasWarnedDaily = false

    private lateinit var settingsRepository: SettingsRepository

    private val updateRunnable = object : Runnable {
        override fun run() {
            updateStats()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        settingsRepository = SettingsRepository(this)
        createNotificationChannel()
        loadProgress()
        
        lastTotalRx = TrafficStats.getTotalRxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }
        lastTotalTx = TrafficStats.getTotalTxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }
        
        val notification = createNotification("0 B/s", "0 B/s", "0 KB")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (settingsRepository.overlayEnabled && Settings.canDrawOverlays(this)) {
            startService(Intent(this, OverlayService::class.java))
        }

        handler.post(updateRunnable)
    }

    private fun updateStats() {
        val currentRx = TrafficStats.getTotalRxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }
        val currentTx = TrafficStats.getTotalTxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }

        val rxDelta = if (currentRx >= lastTotalRx) currentRx - lastTotalRx else currentRx
        val txDelta = if (currentTx >= lastTotalTx) currentTx - lastTotalTx else currentTx

        val currentDateKey = UsageHistory.dateKey(System.currentTimeMillis())
        val currentMonthKey = currentDateKey.substring(0, 7)

        if (currentMonthKey != lastUpdateDateKey.take(7)) {
            monthlyTotalBytes = 0
            hasWarnedMonthly90 = false
        }
        if (currentDateKey != lastUpdateDateKey) {
            todayTotalBytes = 0
            hasWarnedDaily = false
        }
        lastUpdateDateKey = currentDateKey

        val delta = rxDelta + txDelta
        todayTotalBytes += delta
        monthlyTotalBytes += delta
        
        val speedDown = formatSpeed(rxDelta)
        val speedUp = formatSpeed(txDelta)
        val totalToday = formatBytes(todayTotalBytes)

        checkBudgets()
        updateNotification(speedDown, speedUp, totalToday)

        lastTotalRx = currentRx
        lastTotalTx = currentTx
        UsageHistory.recordToday(this, todayTotalBytes)
        saveProgress()
        
        val intent = Intent(ACTION_STATS_UPDATE).apply {
            putExtra(EXTRA_SPEED_DOWN, speedDown)
            putExtra(EXTRA_SPEED_UP, speedUp)
            putExtra(EXTRA_TODAY_USAGE, totalToday)
            putExtra(EXTRA_MONTHLY_USAGE_BYTES, monthlyTotalBytes)
            putExtra(EXTRA_TODAY_USAGE_BYTES, todayTotalBytes)
            putExtra(EXTRA_RX_DELTA, rxDelta)
            putExtra(EXTRA_TX_DELTA, txDelta)
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun checkBudgets() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val monthlyLimitGB = prefs.getFloat(KEY_MONTHLY_LIMIT, 0f).toDouble()
        if (monthlyLimitGB > 0) {
            val limitBytes = monthlyLimitGB * 1024 * 1024 * 1024
            if (!hasWarnedMonthly90 && monthlyTotalBytes >= limitBytes * 0.9) {
                showWarningNotification("⚠️ 90% monthly data used")
                hasWarnedMonthly90 = true
            }

            val dailyLimitEnabled = prefs.getBoolean(KEY_DAILY_LIMIT_ENABLED, false)
            if (dailyLimitEnabled) {
                val daysInMonth = Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH)
                val dailyLimitBytes = limitBytes / daysInMonth
                if (!hasWarnedDaily && todayTotalBytes >= dailyLimitBytes) {
                    showWarningNotification("⚠️ Daily data limit exceeded")
                    hasWarnedDaily = true
                }
            }
        }
    }

    private fun showWarningNotification(message: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Data Alert")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun updateNotification(speedDown: String, speedUp: String, totalToday: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, createNotification(speedDown, speedUp, totalToday))
    }

    private fun createNotification(speedDown: String, speedUp: String, totalToday: String): Notification {
        val title = "↓ $speedDown  ↑ $speedUp"
        val appName = "BitsTrack 🚀"
        val expandedDetails = "$appName\nDownload: $speedDown\nUpload: $speedUp\nToday: $totalToday"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(appName)
            .setSmallIcon(android.R.drawable.stat_notify_more)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedDetails))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        return when (settingsRepository.units) {
            "kbps" -> String.format(Locale.US, "%.1f KB/s", bytesPerSecond / 1024.0)
            "mbps" -> String.format(Locale.US, "%.2f MB/s", bytesPerSecond / (1024.0 * 1024.0))
            else -> {
                when {
                    bytesPerSecond >= 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1f GB/s", bytesPerSecond / (1024.0 * 1024.0 * 1024.0))
                    bytesPerSecond >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB/s", bytesPerSecond / (1024.0 * 1024.0))
                    bytesPerSecond >= 1024 -> String.format(Locale.US, "%.1f KB/s", bytesPerSecond / 1024.0)
                    else -> "$bytesPerSecond B/s"
                }
            }
        }
    }

    private fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1 -> String.format(Locale.US, "%.2f MB", mb)
            else -> String.format(Locale.US, "%.1f KB", kb)
        }
    }

    private fun saveProgress() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putLong(KEY_TODAY_BYTES, todayTotalBytes)
            putLong(KEY_MONTHLY_BYTES, monthlyTotalBytes)
            putString(KEY_LAST_DATE, lastUpdateDateKey)
            apply()
        }
    }

    private fun loadProgress() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val calendar = Calendar.getInstance()
        val todayKey = UsageHistory.dateKey(calendar.timeInMillis)
        val currentMonthKey = todayKey.substring(0, 7)
        val savedDateKey = prefs.getString(KEY_LAST_DATE, null)

        todayTotalBytes = prefs.getLong(KEY_TODAY_BYTES, 0)
        monthlyTotalBytes = prefs.getLong(KEY_MONTHLY_BYTES, 0)

        if (savedDateKey != null) {
            if (savedDateKey != todayKey) todayTotalBytes = 0
            if (!savedDateKey.startsWith(currentMonthKey)) monthlyTotalBytes = 0
        } else {
            if (prefs.getInt(KEY_LAST_DAY, -1) != calendar.get(Calendar.DAY_OF_YEAR)) {
                todayTotalBytes = 0
            }
            if (prefs.getInt(KEY_LAST_MONTH, -1) != calendar.get(Calendar.MONTH)) {
                monthlyTotalBytes = 0
            }
        }

        lastUpdateDateKey = todayKey
        UsageHistory.recordToday(this, todayTotalBytes)
        saveProgress()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Network Usage Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                setSound(null, null)
                enableLights(false)
                enableVibration(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(updateRunnable)
        saveProgress()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        @Volatile var isRunning = false

        private const val NOTIFICATION_ID = 101
        private const val CHANNEL_ID = "network_monitor_channel"
        private const val PREFS_NAME = "network_stats_prefs"
        private const val KEY_TODAY_BYTES = "today_bytes"
        private const val KEY_MONTHLY_BYTES = "monthly_bytes"
        private const val KEY_LAST_DAY = "last_day"
        private const val KEY_LAST_MONTH = "last_month"
        private const val KEY_LAST_DATE = "last_date"
        
        const val KEY_MONTHLY_LIMIT = "monthly_limit_gb"
        const val KEY_DAILY_LIMIT_ENABLED = "daily_limit_enabled"
        
        const val ACTION_STATS_UPDATE = "com.ar.bitstrack.STATS_UPDATE"
        const val EXTRA_SPEED_DOWN = "speed_down"
        const val EXTRA_SPEED_UP = "speed_up"
        const val EXTRA_TODAY_USAGE = "today_usage"
        const val EXTRA_MONTHLY_USAGE_BYTES = "monthly_usage_bytes"
        const val EXTRA_TODAY_USAGE_BYTES = "today_usage_bytes"
        const val EXTRA_RX_DELTA = "rx_delta"
        const val EXTRA_TX_DELTA = "tx_delta"
    }
}
