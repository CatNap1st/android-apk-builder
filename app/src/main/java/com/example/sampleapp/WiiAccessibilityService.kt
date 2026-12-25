package com.example.sampleapp

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PixelFormat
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

    private var activePath: Path? = null
    private var gestureStartMs = 0L
    private var replaying = false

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
                        activePath = Path().apply { moveTo(x, y) }
                        gestureStartMs = event.eventTime
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        trailView.updatePointer(x, y)
                        activePath?.lineTo(x, y)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        trailView.updatePointer(x, y)
                        val path = activePath
                        activePath = null
                        if (path != null) {
                            val duration = (event.eventTime - gestureStartMs).coerceIn(20L, 1200L)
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
        windowManager.updateViewLayout(touchLayer, touchParams)

        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) = restoreLayer()
                override fun onCancelled(gestureDescription: GestureDescription?) = restoreLayer()
            },
            null
        )
    }

    private fun restoreLayer() {
        touchParams.flags = touchParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager.updateViewLayout(touchLayer, touchParams) }
        replaying = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::touchLayer.isInitialized) windowManager.removeView(touchLayer)
        if (::trailView.isInitialized) windowManager.removeView(trailView)
        super.onDestroy()
    }
}
