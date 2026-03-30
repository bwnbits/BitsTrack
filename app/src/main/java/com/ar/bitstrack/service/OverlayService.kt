package com.ar.bitstrack.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.ar.bitstrack.R
import com.ar.bitstrack.data.SettingsRepository

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var tvDown: TextView? = null
    private var tvUp: TextView? = null
    private lateinit var settingsRepository: SettingsRepository

    private var initialX: Int = 0
    private var initialY: Int = 0
    private var initialTouchX: Float = 0f
    private var initialTouchY: Float = 0f

    private val statsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NetworkService.ACTION_STATS_UPDATE) {
                val rxDelta = intent.getLongExtra(NetworkService.EXTRA_RX_DELTA, 0L)
                val txDelta = intent.getLongExtra(NetworkService.EXTRA_TX_DELTA, 0L)
                
                if (settingsRepository.autoHide && rxDelta == 0L && txDelta == 0L) {
                    overlayView?.visibility = View.GONE
                } else {
                    overlayView?.visibility = View.VISIBLE
                    val down = intent.getStringExtra(NetworkService.EXTRA_SPEED_DOWN) ?: "0 B/s"
                    val up = intent.getStringExtra(NetworkService.EXTRA_SPEED_UP) ?: "0 B/s"
                    
                    if (settingsRepository.showSeparate) {
                        tvDown?.visibility = View.VISIBLE
                        tvUp?.visibility = View.VISIBLE
                        tvDown?.text = "↓ $down"
                        tvUp?.text = "↑ $up"
                    } else {
                        tvUp?.visibility = View.GONE
                        tvDown?.text = "↓ $down ↑ $up"
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        
        overlayView = LayoutInflater.from(this).inflate(R.layout.layout_overlay, null)
        tvDown = overlayView?.findViewById(R.id.tvDown)
        tvUp = overlayView?.findViewById(R.id.tvUp)

        applySettings()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) 
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY 
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (settingsRepository.overlayX != -1) settingsRepository.overlayX else 100
            y = if (settingsRepository.overlayY != -1) settingsRepository.overlayY else 100
        }

        overlayView?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager?.updateViewLayout(overlayView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    settingsRepository.overlayX = params.x
                    settingsRepository.overlayY = params.y
                    true
                }
                else -> false
            }
        }

        windowManager?.addView(overlayView, params)
        
        ContextCompat.registerReceiver(
            this, 
            statsReceiver, 
            IntentFilter(NetworkService.ACTION_STATS_UPDATE), 
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun applySettings() {
        val alpha = settingsRepository.transparency / 100f
        overlayView?.alpha = alpha
        
        val scale = when (settingsRepository.overlaySize) {
            SettingsRepository.SIZE_SMALL -> 0.8f
            SettingsRepository.SIZE_LARGE -> 1.2f
            else -> 1.0f
        }
        overlayView?.scaleX = scale
        overlayView?.scaleY = scale
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(statsReceiver)
        overlayView?.let { windowManager?.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
