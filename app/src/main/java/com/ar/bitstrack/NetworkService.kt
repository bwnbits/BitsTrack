package com.ar.bitstrack

import android.app.*
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class NetworkService : Service() {

    private var lastRx = 0L
    private var lastTx = 0L

    override fun onCreate() {
        super.onCreate()

        startForeground(1, createNotification("Starting..."))

        lastRx = TrafficStats.getTotalRxBytes()
        lastTx = TrafficStats.getTotalTxBytes()

        startMonitoring()
    }

    private fun startMonitoring() {
        Thread {
            while (true) {
                try {
                    val newRx = TrafficStats.getTotalRxBytes()
                    val newTx = TrafficStats.getTotalTxBytes()

                    val down = (newRx - lastRx) / 1024
                    val up = (newTx - lastTx) / 1024

                    lastRx = newRx
                    lastTx = newTx

                    val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    manager.notify(1, createNotification("↓ $down KB/s ↑ $up KB/s"))

                    Thread.sleep(1000)

                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }.start()
    }

    private fun createNotification(text: String): Notification {

        val channelId = "bitstrack"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "BitsTrack",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("BitsTrack 🚀")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: android.content.Intent?): IBinder? = null
}