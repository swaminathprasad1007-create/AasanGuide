package com.aasanguide.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class FloatingGuideService : Service(), TextToSpeech.OnInitListener {

    private lateinit var windowManager: WindowManager
    private lateinit var bubbleView: LinearLayout
    private lateinit var guideCard: LinearLayout
    private lateinit var guideText: TextView
    private lateinit var typeRow: LinearLayout
    private lateinit var typeInput: EditText
    private lateinit var redPointer: TextView
    private lateinit var pointerParams: WindowManager.LayoutParams
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var userGoal: String = ""
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStepRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        startForegroundNotification()
        setupOverlays()

        ScreenReaderService.onScreenChanged = {
            if (userGoal.isNotEmpty() && guideCard.visibility == View.VISIBLE) {
                autoStepRunnable?.let { mainHandler.removeCallbacks(it) }
                autoStepRunnable = Runnable { analyzeCurrentScreen() }
                mainHandler.postDelayed(autoStepRunnable!!, 1500)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("hi", "IN")
            tts?.setSpeechRate(0.85f)
        }
    }

    private fun speakHindi(text: String) {
        guideText.text = text
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "guide_utterance")
    }

    private fun startForegroundNotification() {
        val channelId = "aasan_guide_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Aasan Guide", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
                .setContentTitle("Aasan Guide Chalu Hai")
                .setContentText("Madad ke liye bubble par tap karein")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("Aasan Guide").setSmallIcon(android.R.drawable.ic_dialog_info).build()
        }
        startForeground(1, notification)
    }

    private fun setupOverlays() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        redPointer = TextView(this).apply {
            text = "🔴 Yahan Tap Karein 👆"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(24, 14, 24, 14)
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#D50000"))
                cornerRadius = 40f
                setStroke(4, Color.YELLOW)
            }
        }
        pointerParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 500
        }
        windowManager.addView(redPointer, pointerParams)

        bubbleView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 18, 24, 18)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#0D47A1"), Color.parseColor("#1976D2"))
            ).apply {
                cornerRadius = 40f
                setStroke(4, Color.WHITE)
            }
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val header = TextView(this).apply {
            text = "🔵 Aasan Guide   "
            setTextColor(Color.WHITE)
            textSize = 15f
        }

        val closeBtn = TextView(this).apply {
            text = " ❌ "
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(12, 4, 12, 4)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#C62828"))
                cornerRadius = 20f
            }
            setOnClickListener {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        topBar.addView(header)
        topBar.addView(closeBtn)

        guideCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, 14, 0, 0)
        }

        guideText = TextView(this).apply {
            text = "Boliye ya likhiye, aapko kya kaam karna hai?"
            setTextColor(Color.parseColor("#FFF59D"))
            textSize = 15f
            setPadding(0, 0, 0, 14)
        }

        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val micBtn = Button(this).apply {
            text = "🎤 Bolein"
            textSize = 13f
            setBackgroundColor(Color.parseColor("#FF6D00"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                setOverlayFocusable(false)
                typeRow.visibility = View.GONE
                startListening()
            }
        }

        val typeToggleBtn = Button(this).apply {
            text = "⌨️ Likhein"
            textSize = 13f
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                if (typeRow.visibility == View.GONE) {
                    typeRow.visibility = View.VISIBLE
                    setOverlayFocusable(true)
                    typeInput.requestFocus()
                } else {
                    typeRow.visibility = View.GONE
                    setOverlayFocusable(false)
                }
            }
        }

        actionRow.addView(micBtn)
        actionRow.addView(typeToggleBtn)

        typeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(0, 10, 0, 0)
        }

        typeInput = EditText(this).apply {
            hint = "Yahan kaam likhein..."
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
            textSize = 14f
            setPadding(16, 12, 16, 12)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val sendBtn = Button(this).apply {
            text = "➡️"
            textSize = 14f
            setBackgroundColor(Color.parseColor("#00838F"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val typed = typeInput.text.toString().trim()
                if (typed.isNotEmpty()) {
                    userGoal = typed
                    typeRow.visibility = View.GONE
                    setOverlayFocusable(false)
                    guideText.text = "Aapne likha: $typed\nScreen dekh raha hoon..."
                    analyzeCurrentScreen()
                }
            }
        }

        typeRow.addView(typeInput)
        typeRow.addView(sendBtn)

        guideCard.addView(guideText)
        guideCard.addView(actionRow)
        guideCard.addView(typeRow)
        bubbleView.addView(topBar)
        bubbleView.addView(guideCard)
                bubbleParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 180
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f

        bubbleView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = bubbleParams.x
                    initY = bubbleParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    bubbleParams.x = initX + (event.rawX - touchX).toInt()
                    bubbleParams.y = initY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(bubbleView, bubbleParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (Math.abs(event.rawX - touchX) < 12 && Math.abs(event.rawY - touchY) < 12) {
                        if (guideCard.visibility == View.GONE) {
                            guideCard.visibility = View.VISIBLE
                            speakHindi("Boliye ya likhiye, aapko kya kaam karna hai?")
                        } else {
                            guideCard.visibility = View.GONE
                            typeRow.visibility = View.GONE
                            redPointer.visibility = View.GONE
                            setOverlayFocusable(false)
                        }
                    }
                    true
                }
                else -> false
            }
        }
        windowManager.addView(bubbleView, bubbleParams)
    }

    private fun setOverlayFocusable(focusable: Boolean) {
        bubbleParams.flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        windowManager.updateViewLayout(bubbleView, bubbleParams)
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speakHindi("Aapke phone mein voice search chalu nahi hai")
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        }
        guideText.text = "🎤 Sun raha hoon... boliye"
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                speakHindi("Awaaz samajh nahi aayi, kripya dobara bolein")
            }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                if (spoken.isNotEmpty()) {
                    userGoal = spoken
                    guideText.text = "Aapne kaha: $spoken\nScreen dekh raha hoon..."
                    analyzeCurrentScreen()
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer?.startListening(intent)
    }

    private fun analyzeCurrentScreen() {
        val prefs = getSharedPreferences("AasanGuidePrefs", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("gemini_api_key", "")?.trim() ?: ""
        if (savedKey.isEmpty()) {
            speakHindi("Kripya pehle Aasan Guide app khol kar apni API key save karein")
            return
        }
        val reader = ScreenReaderService.instance
        if (reader == null) {
            speakHindi("Kripya pehle Aasan Guide ki Accessibility setting ON karein")
            return
        }
        if (ScreenReaderService.isSensitiveScreen) {
            redPointer.visibility = View.GONE
            speakHindi("Suraksha ke liye bank ya password screen par guide ruk gaya hai")
            return
        }
        val items = reader.getScreenElements()
        if (items.isEmpty()) {
            speakHindi("Is screen par koi button nahi dikh raha, thoda neeche khiskayein")
            return
        }
        val screenSummary = items.take(40).mapIndexed { idx, it ->
            "[$idx] '${it.text}' at (${it.bounds.centerX()},${it.bounds.centerY()})"
        }.joinToString("\n")

        Thread {
            try {
                val prompt = "Tum ek aasan Hindi mobile guide ho jo kam padhe-likhe logon ko screen dekh kar madad karta hai. User ka kaam: \"$userGoal\". Screen par dikhne wale buttons:\n$screenSummary\nSirf JSON mein jawab do: {\"index\": button_number_ya_-1, \"hindi_guide\": \"chhota aasan Hindi nirdesh\"}"

                val host = "generativelanguage" + ".googleapis.com"
                val apiUrl = "https://$host/v1beta/models/gemini-2.5-flash:generateContent?key=$savedKey"
                val conn = URL(apiUrl).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true

                val body = JSONObject().put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                ))
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseStr = stream?.bufferedReader()?.readText() ?: ""

                if (code !in 200..299) {
                    val errMsg = try {
                        JSONObject(responseStr).getJSONObject("error").getString("message")
                    } catch (ex: Exception) { "Code $code" }
                    mainHandler.post {
                        guideText.text = "Error ($code): $errMsg"
                        speakHindi("Server se jawab nahi mila")
                    }
                    return@Thread
                }

                val rawText = JSONObject(responseStr)
                    .getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                    .getString("text")
                    .replace("```json", "").replace("```", "").trim()

                val resultJson = JSONObject(rawText)
                val targetIndex = resultJson.optInt("index", -1)
                val hindiMsg = resultJson.optString("hindi_guide", "Neeche diye button par tap karein")

                mainHandler.post {
                    speakHindi(hindiMsg)
                    if (targetIndex in items.indices) {
                        val b = items[targetIndex].bounds
                        pointerParams.x = (b.centerX() - 120).coerceAtLeast(10)
                        pointerParams.y = (b.top - 70).coerceAtLeast(50)
                        redPointer.visibility = View.VISIBLE
                        windowManager.updateViewLayout(redPointer, pointerParams)
                    } else {
                        redPointer.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    guideText.text = "Error: ${e.message}"
                    speakHindi("Internet ya API key check karein")
                }
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        ScreenReaderService.onScreenChanged = null
        autoStepRunnable?.let { mainHandler.removeCallbacks(it) }
        tts?.shutdown()
        speechRecognizer?.destroy()
        if (::bubbleView.isInitialized) windowManager.removeView(bubbleView)
        if (::redPointer.isInitialized) windowManager.removeView(redPointer)
    }
}
