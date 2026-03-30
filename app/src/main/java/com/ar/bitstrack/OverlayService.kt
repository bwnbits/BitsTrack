package com.ar.bitstrack

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.net.TrafficStats
import android.os.IBinder
import android.view.*
import android.widget.TextView

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var view: View

    private var lastRx = 0L
    private var lastTx = 0L

    override fun onCreate() {
        super.onCreate()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val inflater = LayoutInflater.from(this)
        view = inflater.inflate(R.layout.overlay_layout, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.END

        try {
            windowManager.addView(view, params)
        } catch (e: Exception) {
            stopSelf()
        }

        val main = view.findViewById<TextView>(R.id.mainSpeed)

        lastRx = TrafficStats.getTotalRxBytes()
        lastTx = TrafficStats.getTotalTxBytes()

        Thread {
            while (true) {

                val newRx = TrafficStats.getTotalRxBytes()
                val newTx = TrafficStats.getTotalTxBytes()

                val down = (newRx - lastRx) / 1024

                lastRx = newRx
                lastTx = newTx

                main.post {
                    main.text = "$down KB/s"
                }

                Thread.sleep(1000)
            }
        }.start()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        windowManager.removeView(view)
    }
}