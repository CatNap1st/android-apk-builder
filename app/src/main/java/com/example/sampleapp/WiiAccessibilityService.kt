package com.example.sampleapp

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.DecelerateInterpolator

class WiiAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private val nodeBounds = Rect()

    private var lastX = 0f
    private var lastY = 0f
    private var flyAnimator: ValueAnimator? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        trailView = WiiTrailView(this, R.drawable.wii_hand).apply {
            setOnGenericMotionListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_HOVER_MOVE ||
                    event.actionMasked == MotionEvent.ACTION_HOVER_ENTER
                ) {
                    flyAnimator?.cancel()
                    lastX = event.rawX
                    lastY = event.rawY
                    updatePointer(lastX, lastY)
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

        val metrics = resources.displayMetrics
        lastX = metrics.widthPixels * 0.5f
        lastY = metrics.heightPixels * 0.5f
        trailView.updatePointer(lastX, lastY)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED,
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val source = event.source ?: return
                source.getBoundsInScreen(nodeBounds)
                source.recycle()
                if (!nodeBounds.isEmpty) {
                    flyTo(nodeBounds.exactCenterX(), nodeBounds.exactCenterY())
                }
            }
            else -> Unit
        }
    }

    private fun flyTo(targetX: Float, targetY: Float) {
        val startX = lastX
        val startY = lastY
        flyAnimator?.cancel()
        flyAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 140L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                lastX = startX + (targetX - startX) * t
                lastY = startY + (targetY - startY) * t
                trailView.updatePointer(lastX, lastY)
            }
            start()
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        flyAnimator?.cancel()
        if (::trailView.isInitialized) windowManager.removeView(trailView)
        super.onDestroy()
    }
}
