package com.example.sampleapp

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var testTrailView: WiiTrailView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        testTrailView = WiiTrailView(this, R.drawable.wii_hand).apply {
            setBackgroundColor(Color.parseColor("#181A20"))
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN ||
                    event.actionMasked == MotionEvent.ACTION_MOVE
                ) {
                    updatePointer(event.x, event.y)
                    true
                } else {
                    false
                }
            }
        }
        setContentView(testTrailView)

        ensureOverlayAndStart()
    }

    override fun onResume() {
        super.onResume()
        ensureOverlayAndStart()
    }

    private fun ensureOverlayAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }
        startForegroundService(Intent(this, TrailOverlayService::class.java))
    }
}
