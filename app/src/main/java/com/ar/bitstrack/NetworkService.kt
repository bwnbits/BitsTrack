package com.ar.bitstrack

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.util.*

class NetworkService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastTotalRx: Long = 0
    private var lastTotalTx: Long = 0
    private var todayTotalBytes: Long = 0
    private var lastUpdateDay: Int = -1

    private val updateRunnable = object : Runnable {
        override fun run() {
            updateStats()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        loadProgress()
        
        lastTotalRx = TrafficStats.getTotalRxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }
        lastTotalTx = TrafficStats.getTotalTxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }
        lastUpdateDay = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)

        val notification = createNotification("Initializing...", "Starting monitoring")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        handler.post(updateRunnable)
    }

    private fun updateStats() {
        val currentRx = TrafficStats.getTotalRxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }
        val currentTx = TrafficStats.getTotalTxBytes().let { if (it == TrafficStats.UNSUPPORTED.toLong()) 0 else it }

        val rxDelta = if (currentRx >= lastTotalRx) currentRx - lastTotalRx else currentRx
        val txDelta = if (currentTx >= lastTotalTx) currentTx - lastTotalTx else currentTx

        val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        if (currentDay != lastUpdateDay) {
            todayTotalBytes = 0
            lastUpdateDay = currentDay
        }

        todayTotalBytes += (rxDelta + txDelta)
        
        val speedDown = formatSpeed(rxDelta)
        val speedUp = formatSpeed(txDelta)
        val totalToday = formatBytes(todayTotalBytes)

        val contentText = "↓ $speedDown  ↑ $speedUp"
        val expandedText = "Download: $speedDown\nUpload: $speedUp\nToday: $totalToday"

        updateNotification(contentText, expandedText)

        lastTotalRx = currentRx
        lastTotalTx = currentTx
        saveProgress()
        
        // Broadcast to Activity
        val intent = Intent(ACTION_STATS_UPDATE).apply {
            putExtra(EXTRA_SPEED_DOWN, speedDown)
            putExtra(EXTRA_SPEED_UP, speedUp)
            putExtra(EXTRA_TODAY_USAGE, totalToday)
            `package` = packageName
        }
        sendBroadcast(intent)
    }

    private fun updateNotification(contentText: String, expandedText: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, createNotification(contentText, expandedText))
    }

    private fun createNotification(contentText: String, expandedText: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("BitsTrack 🚀")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        return when {
            bytesPerSecond >= 1024 * 1024 * 1024 -> String.format("%.1f GB/s", bytesPerSecond / (1024.0 * 1024.0 * 1024.0))
            bytesPerSecond >= 1024 * 1024 -> String.format("%.1f MB/s", bytesPerSecond / (1024.0 * 1024.0))
            bytesPerSecond >= 1024 -> String.format("%.1f KB/s", bytesPerSecond / 1024.0)
            else -> "$bytesPerSecond B/s"
        }
    }

    private fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1 -> String.format("%.2f GB", gb)
            mb >= 1 -> String.format("%.2f MB", mb)
            else -> String.format("%.1f KB", kb)
        }
    }

    private fun saveProgress() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_TODAY_BYTES, todayTotalBytes)
            .putInt(KEY_LAST_DAY, lastUpdateDay)
            .apply()
    }

    private fun loadProgress() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        todayTotalBytes = prefs.getLong(KEY_TODAY_BYTES, 0)
        lastUpdateDay = prefs.getInt(KEY_LAST_DAY, -1)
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
        handler.removeCallbacks(updateRunnable)
        saveProgress()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 101
        private const val CHANNEL_ID = "network_monitor_channel"
        private const val PREFS_NAME = "network_stats_prefs"
        private const val KEY_TODAY_BYTES = "today_bytes"
        private const val KEY_LAST_DAY = "last_day"
        
        const val ACTION_STATS_UPDATE = "com.ar.bitstrack.STATS_UPDATE"
        const val EXTRA_SPEED_DOWN = "speed_down"
        const val EXTRA_SPEED_UP = "speed_up"
        const val EXTRA_TODAY_USAGE = "today_usage"
    }
}
