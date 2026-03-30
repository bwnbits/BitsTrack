package com.ar.bitstrack

import android.annotation.SuppressLint
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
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
    private var isDragging = false
    private var lastSavedX = 0
    private var lastSavedY = 0

    private var hideRunnable: Runnable? = null
    private val handler = Handler(Looper.getMainLooper())

    private val statsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                NetworkService.ACTION_STATS_UPDATE -> {
                    val rxDelta = intent.getLongExtra(NetworkService.EXTRA_RX_DELTA, 0L)
                    val txDelta = intent.getLongExtra(NetworkService.EXTRA_TX_DELTA, 0L)
                    
                    if (settingsRepository.autoHide && rxDelta == 0L && txDelta == 0L) {
                        // Delay hiding to avoid flickering
                        hideRunnable?.let { handler.removeCallbacks(it) }
                        hideRunnable = Runnable { overlayView?.visibility = View.GONE }
                        handler.postDelayed(hideRunnable!!, 2000) // Hide after 2 seconds of no activity
                    } else {
                        // Cancel any pending hide and show immediately
                        hideRunnable?.let { handler.removeCallbacks(it) }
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
                "com.ar.bitstrack.OVERLAY_SETTINGS_CHANGED" -> {
                    applySettings()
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
                    isDragging = false
                    lastSavedX = params.x
                    lastSavedY = params.y
                    // Provide visual feedback during drag
                    overlayView?.alpha = (settingsRepository.transparency / 100f) * 0.7f
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = (event.rawX - initialTouchX).toInt()
                    val deltaY = (event.rawY - initialTouchY).toInt()
                    
                    // Only consider it dragging if moved more than 10 pixels
                    if (Math.abs(deltaX) > 10 || Math.abs(deltaY) > 10) {
                        isDragging = true
                    }
                    
                    if (isDragging) {
                        params.x = initialX + deltaX
                        params.y = initialY + deltaY
                        
                        // Constrain to screen bounds
                        val screenWidth = resources.displayMetrics.widthPixels
                        val screenHeight = resources.displayMetrics.heightPixels
                        val viewWidth = (overlayView?.width ?: 0).toFloat()
                        val viewHeight = (overlayView?.height ?: 0).toFloat()
                        val scale = when (settingsRepository.overlaySize) {
                            SettingsRepository.SIZE_SMALL -> 0.8f
                            SettingsRepository.SIZE_LARGE -> 1.2f
                            else -> 1.0f
                        }
                        
                        val scaledWidth = viewWidth * scale
                        val scaledHeight = viewHeight * scale
                        
                        params.x = params.x.coerceIn(0, (screenWidth - scaledWidth).toInt())
                        params.y = params.y.coerceIn(0, (screenHeight - scaledHeight).toInt())
                        
                        windowManager?.updateViewLayout(overlayView, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    // Restore normal transparency
                    overlayView?.alpha = settingsRepository.transparency / 100f
                    
                    // Only save position if we were actually dragging
                    if (isDragging && (params.x != lastSavedX || params.y != lastSavedY)) {
                        settingsRepository.overlayX = params.x
                        settingsRepository.overlayY = params.y
                        lastSavedX = params.x
                        lastSavedY = params.y
                    }
                    isDragging = false
                    true
                }
                else -> false
            }
        }

        windowManager?.addView(overlayView, params)
        
        val filter = IntentFilter().apply {
            addAction(NetworkService.ACTION_STATS_UPDATE)
            addAction("com.ar.bitstrack.OVERLAY_SETTINGS_CHANGED")
        }
        ContextCompat.registerReceiver(
            this, 
            statsReceiver, 
            filter, 
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun applySettings() {
        // Apply transparency
        val alpha = settingsRepository.transparency / 100f
        overlayView?.alpha = alpha
        
        // Apply size scaling
        val scale = when (settingsRepository.overlaySize) {
            SettingsRepository.SIZE_SMALL -> 0.8f
            SettingsRepository.SIZE_LARGE -> 1.2f
            else -> 1.0f
        }
        overlayView?.scaleX = scale
        overlayView?.scaleY = scale
        
        // Update text visibility based on showSeparate setting
        if (settingsRepository.showSeparate) {
            tvDown?.visibility = View.VISIBLE
            tvUp?.visibility = View.VISIBLE
        } else {
            tvUp?.visibility = View.GONE
            tvDown?.visibility = View.VISIBLE
        }
        
        // Update layout if needed
        overlayView?.let { windowManager?.updateViewLayout(it, it.layoutParams) }
    }

    override fun onDestroy() {
        super.onDestroy()
        hideRunnable?.let { handler.removeCallbacks(it) }
        unregisterReceiver(statsReceiver)
        overlayView?.let { windowManager?.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
