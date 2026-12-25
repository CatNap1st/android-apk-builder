package com.example.sampleapp

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.DecelerateInterpolator
import kotlin.random.Random

class WiiAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private lateinit var touchWatcher: View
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

        touchWatcher = View(this).apply {
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    val metrics = resources.displayMetrics
                    val x = event.rawX
                    val y = event.rawY
                    if (x > 1f || y > 1f) {
                        flyTo(
                            x.coerceIn(0f, metrics.widthPixels.toFloat()),
                            y.coerceIn(0f, metrics.heightPixels.toFloat())
                        )
                    } else {
                        nudgePointer()
                    }
                }
                false
            }
        }

        val watchParams = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        windowManager.addView(touchWatcher, watchParams)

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
            AccessibilityEvent.TYPE_VIEW_SELECTED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                val source = event.source
                if (source != null) {
                    source.getBoundsInScreen(nodeBounds)
                    source.recycle()
                    val metrics = resources.displayMetrics
                    val isFullScreen = nodeBounds.width() >= metrics.widthPixels * 0.9f &&
                        nodeBounds.height() >= metrics.heightPixels * 0.9f
                    if (!nodeBounds.isEmpty && !isFullScreen) {
                        flyTo(nodeBounds.exactCenterX(), nodeBounds.exactCenterY())
                        return
                    }
                }
                if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                    event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
                ) {
                    nudgePointer()
                }
            }
            else -> Unit
        }
    }

    private fun nudgePointer() {
        val metrics = resources.displayMetrics
        val minX = metrics.widthPixels * 0.15f
        val maxX = metrics.widthPixels * 0.85f
        val minY = metrics.heightPixels * 0.18f
        val maxY = metrics.heightPixels * 0.82f
        val targetX = (lastX + Random.nextInt(-220, 221)).coerceIn(minX, maxX)
        val targetY = (lastY + Random.nextInt(-260, 261)).coerceIn(minY, maxY)
        flyTo(targetX, targetY)
    }

    private fun flyTo(targetX: Float, targetY: Float) {
        val startX = lastX
        val startY = lastY
        flyAnimator?.cancel()
        flyAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 160L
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
        if (::touchWatcher.isInitialized) windowManager.removeView(touchWatcher)
        if (::trailView.isInitialized) windowManager.removeView(trailView)
        super.onDestroy()
    }
}
