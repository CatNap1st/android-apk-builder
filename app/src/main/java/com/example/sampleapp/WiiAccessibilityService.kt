package com.example.sampleapp

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlin.math.hypot

class WiiAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private lateinit var touchLayer: View

    private val handler = Handler(Looper.getMainLooper())
    private var activePath: Path? = null
    private var startX = 0f
    private var startY = 0f
    private var moved = false
    private var gestureStartMs = 0L

    private val safetyRestore = Runnable {
        if (::touchLayer.isInitialized) {
            touchLayer.visibility = View.VISIBLE
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        trailView = WiiTrailView(this, R.drawable.wii_hand)

        val drawParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        windowManager.addView(trailView, drawParams)

        val touchParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        touchLayer = View(this).apply {
            setOnTouchListener { _, event ->
                val x = event.rawX
                val y = event.rawY

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        trailView.updatePointer(x, y)
                        startX = x
                        startY = y
                        moved = false
                        activePath = Path().apply { moveTo(x, y) }
                        gestureStartMs = event.eventTime
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        trailView.updatePointer(x, y)
                        if (hypot((x - startX).toDouble(), (y - startY).toDouble()) > 16.0) {
                            moved = true
                        }
                        activePath?.lineTo(x, y)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        trailView.updatePointer(x, y)
                        val path = activePath
                        activePath = null
                        if (path != null) {
                            val duration = if (moved) {
                                (event.eventTime - gestureStartMs).coerceIn(30L, 1200L)
                            } else {
                                15L
                            }
                            replayGesture(path, duration)
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        activePath = null
                        true
                    }
                    else -> false
                }
            }
        }
        windowManager.addView(touchLayer, touchParams)
    }

    private fun replayGesture(path: Path, durationMs: Long) {
        touchLayer.visibility = View.GONE

        handler.removeCallbacks(safetyRestore)
        handler.postDelayed(safetyRestore, durationMs + 150L)

        touchLayer.post {
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        restoreLayer()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        restoreLayer()
                    }
                },
                handler
            )
            if (!dispatched) {
                restoreLayer()
            }
        }
    }

    private fun restoreLayer() {
        handler.removeCallbacks(safetyRestore)
        touchLayer.visibility = View.VISIBLE
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::touchLayer.isInitialized) windowManager.removeView(touchLayer)
        if (::trailView.isInitialized) windowManager.removeView(trailView)
        super.onDestroy()
    }
}
