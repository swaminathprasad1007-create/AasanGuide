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
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
            setPadding(44, 64, 44, 48)
        }

        val badge = TextView(this).apply {
            text = "✨ AI Live Screen Assistant ✨"
            textSize = 13f
            setTextColor(Color.parseColor("#FFE082"))
            gravity = Gravity.CENTER
        }

        val title = TextView(this).apply {
            text = "Aasan Guide"
            textSize = 34f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 8)
        }

        val subtitle = TextView(this).apply {
            text = "Ab har kaam hoga bilkul aasan — bina kisi confusion ke!"
            textSize = 15f
            setTextColor(Color.parseColor("#E1F5FE"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 36)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 48f
            }
            elevation = 16f
        }

        val cardHeading = TextView(this).apply {
            text = "Yeh App Kya Madad Karega?"
            textSize = 19f
            setTextColor(Color.parseColor("#0D47A1"))
            setPadding(0, 0, 0, 20)
        }

        val features = TextView(this).apply {
            text = "🔴  Screen par Laal Teer (Red Arrow) dikha kar batayega kahan dabana hai\n\n" +
                   "🗣️  Saaf aur dheemi Hindi awaaz mein har kadam samjhayega\n\n" +
                   "📱  Mobile setting, form bharna, ya koi bhi app chalana sikhayega\n\n" +
                   "🛡️  Bank aur Password screen par apne aap ruk kar suraksha dega"
            textSize = 15f
            setTextColor(Color.parseColor("#263238"))
            setLineSpacing(6f, 1.1f)
        }

        statusText = TextView(this).apply {
            text = ""
            textSize = 14f
            setTextColor(Color.parseColor("#D84315"))
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 12)
        }

        val startBtn = Button(this).apply {
            text = "🚀  GUIDE CHALU KAREIN"
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(36, 34, 36, 34)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FF6D00"), Color.parseColor("#FF3D00"))
            ).apply {
                cornerRadius = 60f
            }
            setOnClickListener { handleStartClick() }
        }

        card.addView(cardHeading)
        card.addView(features)
        card.addView(statusText)
        card.addView(startBtn)

        root.addView(badge)
        root.addView(title)
        root.addView(subtitle)
        root.addView(card)
        scroll.addView(root)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    private fun updatePermissionStatus() {
        val overlayOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        val accessOk = isAccessibilityEnabled(this)
        statusText.text = when {
            !overlayOk -> "Kadam 1: Upar dikhne ki anumati (Overlay) dein"
            !accessOk -> "Kadam 2: Screen padhne ki anumati (Accessibility) ON karein"
            else -> "✅ Sab taiyar hai! Neeche button dabayein"
        }
    }

    private fun handleStartClick() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Aasan Guide ko ON karein", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (!isAccessibilityEnabled(this)) {
            Toast.makeText(this, "Installed Apps mein 'Aasan Guide' ko ON karein", Toast.LENGTH_LONG).show()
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
