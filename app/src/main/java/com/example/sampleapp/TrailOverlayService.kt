package com.example.sampleapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import rikka.shizuku.Shizuku

class TrailOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private val mainHandler = Handler(Looper.getMainLooper())
    private var readerService: ITouchReaderService? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(packageName, TouchReaderService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("touch_reader")
            .version(1)
    }

    private val touchCallback = object : ITouchCallback.Stub() {
        override fun onTouch(normX: Float, normY: Float) {
            val metrics = resources.displayMetrics
            val x = normX * metrics.widthPixels
            val y = normY * metrics.heightPixels
            mainHandler.post { trailView.updatePointer(x, y) }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            readerService = ITouchReaderService.Stub.asInterface(service)
            readerService?.startReading(touchCallback)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            readerService = null
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        trailView = WiiTrailView(this, R.drawable.wii_hand)

        val params = WindowManager.LayoutParams(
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

        windowManager.addView(trailView, params)
        Shizuku.bindUserService(userServiceArgs, serviceConnection)
    }

    override fun onDestroy() {
        runCatching { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true) }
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
Используйте код с осторожностью
