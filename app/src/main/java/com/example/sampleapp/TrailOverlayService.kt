package com.example.sampleapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat

class TrailOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private lateinit var touchPad: View

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        trailView = WiiTrailView(this, R.drawable.wii_hand)

        val overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        windowManager.addView(trailView, overlayParams)

        val padSize = (150 * resources.displayMetrics.density).toInt()
        touchPad = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 28f * resources.displayMetrics.density
                setColor(Color.argb(55, 255, 255, 255))
                setStroke(
                    (2 * resources.displayMetrics.density).toInt(),
                    Color.argb(140, 120, 200, 255)
                )
            }
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_MOVE -> {
                        val metrics = resources.displayMetrics
                        val normX = (event.x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val normY = (event.y / height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        trailView.updatePointer(
                            normX * metrics.widthPixels,
                            normY * metrics.heightPixels
                        )
                        true
                    }
                    else -> false
                }
            }
        }

        val padParams = WindowManager.LayoutParams(
            padSize,
            padSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = (20 * resources.displayMetrics.density).toInt()
            y = (64 * resources.displayMetrics.density).toInt()
        }
        windowManager.addView(touchPad, padParams)
    }

    override fun onDestroy() {
        if (::touchPad.isInitialized) windowManager.removeView(touchPad)
        if (::trailView.isInitialized) windowManager.removeView(trailView)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotification() {
        val channelId = "wii_trail"
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Wii Trail", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Шлейф Wii активен")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
        startForeground(1, notification)
    }
}
