package com.ar.bitstrack.service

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
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.ar.bitstrack.R
import com.ar.bitstrack.data.SettingsRepository
import kotlin.math.abs

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var tvDown: TextView? = null
    private var tvUp: TextView? = null
    private lateinit var settingsRepository: SettingsRepository
    private var params: WindowManager.LayoutParams? = null

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isDragging = false

    private var hideRunnable: Runnable? = null
    private val handler = Handler(Looper.getMainLooper())

    private var lastDownText: String? = null
    private var lastUpText: String? = null

    private val statsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                NetworkService.ACTION_STATS_UPDATE -> {
                    val rxDelta = intent.getLongExtra(NetworkService.EXTRA_RX_DELTA, 0L)
                    val txDelta = intent.getLongExtra(NetworkService.EXTRA_TX_DELTA, 0L)
                    
                    lastDownText = intent.getStringExtra(NetworkService.EXTRA_SPEED_DOWN) ?: "0 B/s"
                    lastUpText = intent.getStringExtra(NetworkService.EXTRA_SPEED_UP) ?: "0 B/s"

                    if (settingsRepository.autoHide && rxDelta == 0L && txDelta == 0L) {
                        if (hideRunnable == null) {
                            hideRunnable = Runnable { 
                                overlayView?.visibility = View.GONE 
                                hideRunnable = null
                            }
                            handler.postDelayed(hideRunnable!!, 2000)
                        }
                    } else {
                        hideRunnable?.let { 
                            handler.removeCallbacks(it)
                            hideRunnable = null
                        }
                        overlayView?.visibility = View.VISIBLE
                        updateTextContent()
                    }
                }
                ACTION_OVERLAY_SETTINGS_CHANGED -> {
                    if (!settingsRepository.overlayEnabled) {
                        stopSelf()
                    } else {
                        applySettings()
                    }
                }
            }
        }
    }

    private fun updateTextContent() {
        val down = lastDownText ?: "0 B/s"
        val up = lastUpText ?: "0 B/s"
        
        if (settingsRepository.showSeparate) {
            tvDown?.visibility = View.VISIBLE
            tvUp?.visibility = View.VISIBLE
            tvDown?.text = "↓ $down"
            tvUp?.text = "↑ $up"
        } else {
            tvUp?.visibility = View.GONE
            tvDown?.text = "↓ $down  ↑ $up"
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!settingsRepository.overlayEnabled || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        
        overlayView = LayoutInflater.from(this).inflate(R.layout.layout_overlay, null)
        tvDown = overlayView?.findViewById(R.id.tvDown)
        tvUp = overlayView?.findViewById(R.id.tvUp)

        val p = WindowManager.LayoutParams(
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
        this.params = p

        applySettings()

        overlayView?.setOnTouchListener { _, event ->
            val params = this.params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    overlayView?.alpha = (settingsRepository.transparency / 100f) * 0.6f
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = (event.rawX - initialTouchX).toInt()
                    val deltaY = (event.rawY - initialTouchY).toInt()
                    
                    if (!isDragging && (abs(deltaX) > 10 || abs(deltaY) > 10)) {
                        isDragging = true
                    }
                    
                    if (isDragging) {
                        params.x = initialX + deltaX
                        params.y = initialY + deltaY
                        
                        // Bounds check
                        val screenWidth = resources.displayMetrics.widthPixels
                        val screenHeight = resources.displayMetrics.heightPixels
                        val viewWidth = overlayView?.width ?: 0
                        val viewHeight = overlayView?.height ?: 0
                        
                        params.x = params.x.coerceIn(0, screenWidth - viewWidth)
                        params.y = params.y.coerceIn(0, screenHeight - viewHeight)
                        
                        windowManager?.updateViewLayout(overlayView, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    overlayView?.alpha = settingsRepository.transparency / 100f
                    if (isDragging) {
                        settingsRepository.overlayX = params.x
                        settingsRepository.overlayY = params.y
                    }
                    isDragging = false
                    true
                }
                else -> false
            }
        }

        windowManager?.addView(overlayView, p)
        
        val filter = IntentFilter().apply {
            addAction(NetworkService.ACTION_STATS_UPDATE)
            addAction(ACTION_OVERLAY_SETTINGS_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statsReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(statsReceiver, filter)
        }
    }

    private fun applySettings() {
        val alpha = settingsRepository.transparency / 100f
        overlayView?.alpha = alpha
        
        val scale = when (settingsRepository.overlaySize) {
            SettingsRepository.SIZE_SMALL -> 0.85f
            SettingsRepository.SIZE_LARGE -> 1.25f
            else -> 1.0f
        }
        overlayView?.scaleX = scale
        overlayView?.scaleY = scale
        
        updateTextContent()
        
        if (overlayView?.parent != null && params != null) {
            windowManager?.updateViewLayout(overlayView, params)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        hideRunnable?.let { handler.removeCallbacks(it) }
        try {
            unregisterReceiver(statsReceiver)
        } catch (e: Exception) {}
        overlayView?.let { 
            if (it.parent != null) {
                windowManager?.removeView(it)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_OVERLAY_SETTINGS_CHANGED = "com.ar.bitstrack.OVERLAY_SETTINGS_CHANGED"
    }
}
