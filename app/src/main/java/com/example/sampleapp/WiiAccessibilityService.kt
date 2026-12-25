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

class WiiAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private lateinit var touchLayer: View
    private lateinit var touchParams: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    private var activePath: Path? = null
    private var startX = 0f
    private var startY = 0f
    private var moved = false
    private var gestureStartMs = 0L
    private var replaying = false

    private val safetyRestore = Runnable { restoreLayer() }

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
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        windowManager.addView(trailView, drawParams)

        touchParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        touchLayer = View(this).apply {
            setOnTouchListener { _, event ->
                if (replaying) return@setOnTouchListener false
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
                        if (kotlin.math.hypot((x - startX).toDouble(), (y - startY).toDouble()) > 12.0) {
                            moved = true
                        }
                        activePath?.lineTo(x, y)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        trailView.updatePointer(x, y)
                        val path = activePath
                        activePath = null
                        if (path != null) {
                            if (!moved) {
                                path.lineTo(startX + 0.5f, startY + 0.5f)
                            }
                            val duration = if (moved) {
                                (event.eventTime - gestureStartMs).coerceIn(40L, 1500L)
                            } else {
                                45L
                            }
                            replayGesture(path, duration)
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        windowManager.addView(touchLayer, touchParams)
    }

    private fun replayGesture(path: Path, durationMs: Long) {
        replaying = true
        touchParams.flags = touchParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { windowManager.updateViewLayout(touchLayer, touchParams) }

        handler.removeCallbacks(safetyRestore)
        handler.postDelayed(safetyRestore, durationMs + 250L)

        handler.postDelayed({
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) = restoreLayer()
                    override fun onCancelled(gestureDescription: GestureDescription?) = restoreLayer()
                },
                handler
            )
            if (!dispatched) restoreLayer()
        }, 20L)
    }

    private fun restoreLayer() {
        handler.removeCallbacks(safetyRestore)
        touchParams.flags = touchParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager.updateViewLayout(touchLayer, touchParams) }
        replaying = false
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
