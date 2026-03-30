package com.ar.bitstrack

import android.app.*
import android.content.Intent
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class NetworkService : Service() {

    private var lastRx: Long = 0
    private var lastTx: Long = 0

    @Volatile
    private var isRunning = false

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        lastRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0)
        lastTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                createNotification("Starting...", "Starting..."),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, createNotification("Starting...", "Starting..."))
        }

        isRunning = true
        startMonitoring()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
    }

    // ✅ MAIN LOOP (FIXED)
    private fun startMonitoring() {
        Thread {
            try {
                while (isRunning) {

                    val newRx = TrafficStats.getTotalRxBytes()
                    val newTx = TrafficStats.getTotalTxBytes()

                    if (newRx == TrafficStats.UNSUPPORTED.toLong() ||
                        newTx == TrafficStats.UNSUPPORTED.toLong()
                    ) {
                        Thread.sleep(1000)
                        continue
                    }

                    val speedDown = (newRx - lastRx) / 1024
                    val speedUp = (newTx - lastTx) / 1024

                    lastRx = newRx
                    lastTx = newTx

                    val todayUsage = getTodayDataUsage()

                    val text = "↓ ${speedDown} KB/s ↑ ${speedUp} KB/s"
                    val bigText = "$text\nToday: $todayUsage"

                    val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    manager.notify(
                        NOTIFICATION_ID,
                        createNotification(text, bigText)
                    )

                    Thread.sleep(1000)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                stopSelf()
            }
        }.start()
    }

    // ✅ NOTIFICATION (UPDATED)
    private fun createNotification(content: String, bigText: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("BitsTrack 🚀")
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    // ✅ TODAY USAGE
    private fun getTodayDataUsage(): String {
        return try {
            val usageStatsManager =
                getSystemService(NETWORK_STATS_SERVICE) as android.app.usage.NetworkStatsManager

            val endTime = System.currentTimeMillis()

            val calendar = java.util.Calendar.getInstance()
            calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
            calendar.set(java.util.Calendar.MINUTE, 0)
            calendar.set(java.util.Calendar.SECOND, 0)

            val startTime = calendar.timeInMillis

            val stats = usageStatsManager.querySummary(
                android.net.ConnectivityManager.TYPE_WIFI,
                null,
                startTime,
                endTime
            )

            var totalBytes = 0L
            val bucket = android.app.usage.NetworkStats.Bucket()

            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                totalBytes += bucket.rxBytes + bucket.txBytes
            }

            stats.close()

            formatBytes(totalBytes)

        } catch (e: Exception) {
            "0 MB"
        }
    }

    private fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0

        return when {
            gb >= 1 -> String.format("%.2f GB", gb)
            mb >= 1 -> String.format("%.2f MB", mb)
            else -> String.format("%.0f KB", kb)
        }
    }

    // ✅ CHANNEL
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BitsTrack Speed",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "bitstrack_channel"
    }
}