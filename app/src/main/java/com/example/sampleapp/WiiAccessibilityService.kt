package com.example.sampleapp

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.DecelerateInterpolator

class WiiAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private lateinit var trailView: WiiTrailView
    private lateinit var touchWatcher: View
    private val nodeBounds = Rect()
    private val overlayOffset = IntArray(2)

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
                    val (lx, ly) = toLocal(event.rawX, event.rawY)
                    lastX = lx
                    lastY = ly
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        windowManager.addView(trailView, drawParams)

        touchWatcher = View(this).apply {
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    val x = event.rawX
                    val y = event.rawY
                    if (x > 1f || y > 1f) {
                        val (lx, ly) = toLocal(x, y)
                        flyTo(lx, ly)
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
            AccessibilityEvent.TYPE_VIEW_SELECTED -> {
                val source = event.source ?: return
                source.getBoundsInScreen(nodeBounds)
                source.recycle()
                val metrics = resources.displayMetrics
                val isFullScreen = nodeBounds.width() >= metrics.widthPixels * 0.9f &&
                    nodeBounds.height() >= metrics.heightPixels * 0.9f
                if (!nodeBounds.isEmpty && !isFullScreen) {
                    val (lx, ly) = toLocal(nodeBounds.exactCenterX(), nodeBounds.exactCenterY())
                    flyTo(lx, ly)
                }
            }
            else -> Unit
        }
    }

    private fun toLocal(screenX: Float, screenY: Float): Pair<Float, Float> {
        trailView.getLocationOnScreen(overlayOffset)
        return (screenX - overlayOffset[0]) to (screenY - overlayOffset[1])
    }

    private fun flyTo(targetX: Float, targetY: Float) {
        val startX = lastX
        val startY = lastY
        flyAnimator?.cancel()
        flyAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260L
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
