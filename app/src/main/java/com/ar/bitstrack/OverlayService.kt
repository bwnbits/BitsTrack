package com.ar.bitstrack

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var tvDown: TextView? = null
    private var tvUp: TextView? = null

    private val statsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NetworkService.ACTION_STATS_UPDATE) {
                val down = intent.getStringExtra(NetworkService.EXTRA_SPEED_DOWN) ?: "0 B/s"
                val up = intent.getStringExtra(NetworkService.EXTRA_SPEED_UP) ?: "0 B/s"
                tvDown?.text = "↓ $down"
                tvUp?.text = "↑ $up"
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        
        overlayView = LayoutInflater.from(this).inflate(R.layout.layout_overlay, null)
        tvDown = overlayView?.findViewById(R.id.tvDown)
        tvUp = overlayView?.findViewById(R.id.tvUp)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) 
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY 
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or 
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            // Adjust margins to not overlap system icons (values in pixels, roughly matching dp)
            x = 20 // right margin
            y = 50 // top margin
        }

        windowManager?.addView(overlayView, params)
        
        ContextCompat.registerReceiver(
            this, 
            statsReceiver, 
            IntentFilter(NetworkService.ACTION_STATS_UPDATE), 
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(statsReceiver)
        overlayView?.let { windowManager?.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
