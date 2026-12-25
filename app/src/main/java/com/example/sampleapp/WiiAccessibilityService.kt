package com.example.sampleapp

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class WiiAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private val nodeBounds = Rect()

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        trailView = WiiTrailView(this, R.drawable.wii_hand).apply {
            setOnGenericMotionListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_HOVER_MOVE ||
                    event.actionMasked == MotionEvent.ACTION_HOVER_ENTER
                ) {
                    updatePointer(event.rawX, event.rawY)
                }
                false
            }
        }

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
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val source = event?.source ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED,
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                source.getBoundsInScreen(nodeBounds)
                if (!nodeBounds.isEmpty) {
                    trailView.updatePointer(
                        nodeBounds.exactCenterX(),
                        nodeBounds.exactCenterY()
                    )
                }
            }
            else -> Unit
        }
        source.recycle()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::trailView.isInitialized) windowManager.removeView(trailView)
        super.onDestroy()
    }
}
