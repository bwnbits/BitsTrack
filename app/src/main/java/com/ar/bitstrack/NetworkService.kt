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

    // FIX: Volatile flag to safely stop the monitoring thread when service is destroyed
    @Volatile
    private var isRunning = false

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        // FIX: Guard against UNSUPPORTED (-1) from TrafficStats
        lastRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0)
        lastTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0)

        // FIX: On Android 14+ (API 34+), startForeground requires the service type flag
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                createNotification("Starting..."),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, createNotification("Starting..."))
        }

        isRunning = true
        startMonitoring()
    }

    override fun onDestroy() {
        super.onDestroy()
        // FIX: Signal the thread to stop cleanly
        isRunning = false
    }

    private fun startMonitoring() {
        Thread {
            try {
                while (isRunning) {
                    val newRx = TrafficStats.getTotalRxBytes()
                    val newTx = TrafficStats.getTotalTxBytes()

                    // FIX: Skip update if TrafficStats returns UNSUPPORTED (-1)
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

                    val text = "↓ ${speedDown} KB/s   ↑ ${speedUp} KB/s"

                    val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    manager.notify(NOTIFICATION_ID, createNotification(text))

                    Thread.sleep(1000)
                }
            } catch (e: InterruptedException) {
                // Thread interrupted cleanly — no need to crash
            } catch (e: Exception) {
                e.printStackTrace()
                stopSelf()
            }
        }.start()
    }

    private fun createNotification(content: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("BitsTrack 🚀")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BitsTrack Speed",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setShowBadge(false)      // No badge for a live stats notification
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
