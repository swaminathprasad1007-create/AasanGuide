package com.aasanguide.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(0xFFF5F7FA.toInt())
        }

        val title = TextView(this).apply {
            text = "Aasan Guide"
            textSize = 30f
            setTextColor(0xFF1A73E8.toInt())
            gravity = Gravity.CENTER
        }

        val info = TextView(this).apply {
            text = "\nYeh app aapko har kaam mein madad karega:\n\n• Sarkari ya private form bharne mein\n• Mobile ki settings thik karne mein\n• Kisi bhi app ya website ko chalane mein\n\nNeeche button dabayein, phir screen par ek chhota gola (bubble) aayega.\n"
            textSize = 16f
            setTextColor(0xFF333333.toInt())
            gravity = Gravity.CENTER
        }

        val startBtn = Button(this).apply {
            text = "Guide Chalu Karein"
            textSize = 18f
            setBackgroundColor(0xFF1A73E8.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(40, 30, 40, 30)
            setOnClickListener {
                checkAndStartOverlay()
            }
        }

        layout.addView(title)
        layout.addView(info)
        layout.addView(startBtn)
        setContentView(layout)
    }

    private fun checkAndStartOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Kripya 'Display over other apps' ki anumati dein", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } else {
            val serviceIntent = Intent(this, FloatingGuideService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            moveTaskToBack(true)
        }
    }
}
