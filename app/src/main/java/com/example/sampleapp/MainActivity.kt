package com.example.sampleapp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var testTrailView: WiiTrailView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        stopService(Intent(this, TrailOverlayService::class.java))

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
    }

    override fun onResume() {
        super.onResume()
        stopService(Intent(this, TrailOverlayService::class.java))
        if (!isAccessibilityEnabled()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains("$packageName/${WiiAccessibilityService::class.java.name}") ||
            enabled.contains("$packageName/.WiiAccessibilityService")
    }
}
