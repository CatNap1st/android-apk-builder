package com.example.sampleapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.View
import kotlin.math.abs

class WiiTrailView(context: Context, resId: Int) : View(context) {

    private data class TrailPoint(
        val x: Float,
        val y: Float,
        val angle: Float,
        val timeMs: Long
    )

    private val handBitmap: Bitmap = Bitmap.createScaledBitmap(
        BitmapFactory.decodeResource(resources, resId),
        128,
        128,
        true
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val history = ArrayDeque<TrailPoint>()

    private val maxCopies = 6
    private val sampleIntervalMs = 20L
    private val fadeDurationMs = 180L

    private var currentX = -500f
    private var currentY = -500f
    private var currentAngle = 0f
    private var lastSampleTime = 0L

    fun updatePointer(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val dx = x - currentX
        currentX = x
        currentY = y
        currentAngle = (dx * 0.45f).coerceIn(-18f, 18f)

        if (now - lastSampleTime >= sampleIntervalMs) {
            history.addLast(TrailPoint(x, y, currentAngle, now))
            while (history.size > maxCopies) {
                history.removeFirst()
            }
            lastSampleTime = now
        }
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.uptimeMillis()

        while (history.isNotEmpty() && now - history.first().timeMs > fadeDurationMs) {
            history.removeFirst()
        }

        val total = history.size
        history.forEachIndexed { index, point ->
            val ageFactor = 1f - (now - point.timeMs).toFloat() / fadeDurationMs
            val orderFactor = (index + 1).toFloat() / (total + 1)
            paint.alpha = (ageFactor * orderFactor * 180f).toInt().coerceIn(0, 255)
            drawHand(canvas, point.x, point.y, point.angle)
        }

        if (currentX >= 0f && currentY >= 0f) {
            paint.alpha = 255
            drawHand(canvas, currentX, currentY, currentAngle)
        }

        if (history.isNotEmpty() || abs(currentAngle) > 0.2f) {
            currentAngle *= 0.85f
            postInvalidateOnAnimation()
        }
    }

    private fun drawHand(canvas: Canvas, x: Float, y: Float, angle: Float) {
        val hotspotX = handBitmap.width * 0.22f
        val hotspotY = handBitmap.height * 0.08f
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        canvas.drawBitmap(handBitmap, -hotspotX, -hotspotY, paint)
        canvas.restore()
    }
}
