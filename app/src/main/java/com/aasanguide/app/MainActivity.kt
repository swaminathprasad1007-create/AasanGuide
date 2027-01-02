package com.aasanguide.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var apiKeyInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("AasanGuidePrefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0D47A1"), Color.parseColor("#1976D2"), Color.parseColor("#E3F2FD"))
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(44, 60, 44, 48)
        }

        val title = TextView(this).apply {
            text = "Aasan Guide"
            textSize = 34f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Ab har kaam hoga bilkul aasan — bina kisi confusion ke!"
            textSize = 15f
            setTextColor(Color.parseColor("#E1F5FE"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 32)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 48f
            }
            elevation = 16f
        }

        val keyLabel = TextView(this).apply {
            text = "🔑 Apni Gemini API Key Yahan Paste Karein:"
            textSize = 14f
            setTextColor(Color.parseColor("#0D47A1"))
            setPadding(0, 0, 0, 10)
        }

        apiKeyInput = EditText(this).apply {
            hint = "AIzaSy... yahan paste karein"
            setText(prefs.getString("gemini_api_key", ""))
            textSize = 14f
            setPadding(24, 20, 24, 20)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F1F8E9"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#1976D2"))
            }
        }

        val features = TextView(this).apply {
            text = "\n🔴  Screen par Laal Teer dikha kar batayega kahan dabana hai\n" +
                   "🗣️  Saaf Hindi awaaz mein har kadam samjhayega\n" +
                   "🛡️  Bank aur Password screen par apne aap ruk jayega"
            textSize = 14f
            setTextColor(Color.parseColor("#263238"))
        }

        statusText = TextView(this).apply {
            text = ""
            textSize = 14f
            setTextColor(Color.parseColor("#D84315"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 12)
        }

        val startBtn = Button(this).apply {
            text = "🚀  KEY SAVE AUR GUIDE CHALU"
            textSize = 17f
            setTextColor(Color.WHITE)
            setPadding(32, 32, 32, 32)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FF6D00"), Color.parseColor("#FF3D00"))
            ).apply { cornerRadius = 60f }
            setOnClickListener {
                val key = apiKeyInput.text.toString().trim()
                if (key.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Pehle apni Gemini API Key paste karein", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                prefs.edit().putString("gemini_api_key", key).apply()
                handleStartClick()
            }
        }

        card.addView(keyLabel)
        card.addView(apiKeyInput)
        card.addView(features)
        card.addView(statusText)
        card.addView(startBtn)

        root.addView(title)
        root.addView(subtitle)
        root.addView(card)
        scroll.addView(root)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        val overlayOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        val accessOk = isAccessibilityEnabled(this)
        statusText.text = when {
            !overlayOk -> "Kadam 1: Upar dikhne ki anumati (Overlay) dein"
            !accessOk -> "Kadam 2: Screen padhne ki anumati (Accessibility) ON karein"
            else -> "✅ Sab taiyar hai! Button dabayein"
        }
    }

    private fun handleStartClick() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (!isAccessibilityEnabled(this)) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        val intent = Intent(this, FloatingGuideService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
        moveTaskToBack(true)
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val service = "${context.packageName}/${ScreenReaderService::class.java.canonicalName}"
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (splitter.next().equals(service, ignoreCase = true)) return true
        }
        return false
    }
}
