package com.kingphone.ai

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var status: TextView
    private lateinit var commandInput: EditText
    private lateinit var history: TextView
    private lateinit var voiceButton: TextView
    private lateinit var tts: TextToSpeech

    private var provider = "Not connected"
    private var speechRecognizer: SpeechRecognizer? = null

    private val purple = Color.rgb(143, 92, 255)
    private val blue = Color.rgb(46, 153, 255)
    private val dark = Color.rgb(8, 11, 25)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)
        provider = getPreferences(0)
            .getString("provider", "Not connected") ?: "Not connected"

        buildInterface()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 45, 24, 24)
            setBackgroundColor(dark)
        }

        val title = TextView(this).apply {
            text = "KING PHONE AI"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "YOUR PERSONAL PHONE ASSISTANT"
            textSize = 11f
            setTextColor(blue)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 25)
        }

        status = TextView(this).apply {
            text = "SYSTEM READY • WAITING FOR COMMAND"
            textSize = 12f
            setTextColor(Color.GREEN)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 25)
        }

        voiceButton = TextView(this).apply {
            text = "K"
            textSize = 48f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(purple, blue)
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(4, Color.WHITE)
            }
            layoutParams = LinearLayout.LayoutParams(190, 190)
                .apply {
                    gravity = Gravity.CENTER
                    bottomMargin = 20
                }
            setOnClickListener { startVoiceInput() }
        }

        val voiceHint = TextView(this).apply {
            text = "TAP TO SPEAK"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 25)
        }

        commandInput = EditText(this).apply {
            hint = "Type a command..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            textSize = 15f
            setSingleLine(true)
            setPadding(16, 12, 16, 12)
            background = GradientDrawable().apply {
                setColor(Color.rgb(26, 31, 52))
                cornerRadius = 18f
                setStroke(1, blue)
            }
        }

        val executeButton = Button(this).apply {
            text = "EXECUTE COMMAND"
            setTextColor(Color.WHITE)
            setBackgroundColor(purple)
            setOnClickListener {
                handleCommand(commandInput.text.toString())
            }
        }

        val providerButton = Button(this).apply {
            text = "AI PROVIDER: $provider"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(35, 43, 70))
            setOnClickListener { chooseProvider() }
        }

        val geminiButton = Button(this).apply {
            text = if (GeminiKeyStore.read(this@MainActivity) != null) {
                "GEMINI: CONNECTED"
            } else {
                "CONNECT GEMINI"
            }
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(35, 70, 110))
            setOnClickListener { connectGemini() }
        }

        val historyTitle = TextView(this).apply {
            text = "COMMAND HISTORY"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(blue)
            setPadding(0, 20, 0, 8)
        }

        history = TextView(this).apply {
            text = "No commands yet."
            textSize = 13f
            setTextColor(Color.LTGRAY)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(status)
        root.addView(voiceButton)
        root.addView(voiceHint)
        root.addView(commandInput)
        root.addView(executeButton)
        root.addView(providerButton)
        root.addView(geminiButton)
        root.addView(historyTitle)
        root.addView(history)

        setContentView(root)
    }

    private fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateStatus("Speech recognition unavailable")
            return
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO), 100
            )
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                updateStatus("LISTENING...")
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                updateStatus("PROCESSING...")
            }

            override fun onError(error: Int) {
                updateStatus("VOICE ERROR: $error")
            }

            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )
                val command = words?.firstOrNull() ?: return
                commandInput.setText(command)
                handleCommand(command)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }

        speechRecognizer?.startListening(intent)
    }

    private fun handleCommand(raw: String) {
        val command = raw.trim()
        if (command.isEmpty()) return

        history.text = "• $command\n" + history.text
        updateStatus("COMMAND RECEIVED")

        val lower = command.lowercase(Locale.ROOT)

        if (lower.startsWith("open ")) {
            openApp(command.substringAfter(" ", "").trim())
        } else if (provider.equals("Gemini", ignoreCase = true)) {
            val key = GeminiKeyStore.read(this)

            if (key == null) {
                respond("Connect your Gemini API key first.")
            } else {
                askGemini(key, command)
            }
        } else {
            respond("Select Gemini and connect your API key to use AI commands.")
        }
    }

    private fun openApp(appName: String) {
        val launcher = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)

        val apps = packageManager.queryIntentActivities(launcher, 0)

        val match = apps.firstOrNull {
            it.loadLabel(packageManager).toString()
                .equals(appName, ignoreCase = true)
        }

        if (match == null) {
            respond("I could not find $appName on this phone.")
            return
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(
            match.activityInfo.packageName
        )

        if (launchIntent != null) {
            updateStatus("OPENING $appName")
            startActivity(launchIntent)
            speak("Opening $appName")
        } else {
            respond("I could not launch $appName.")
        }
    }

    private fun chooseProvider() {
        val choices = arrayOf("OpenAI", "Gemini", "Not connected")

        AlertDialog.Builder(this)
            .setTitle("Choose AI provider")
            .setItems(choices) { _, which ->
                provider = choices[which]
                getPreferences(0).edit()
                    .putString("provider", provider)
                    .apply()
                buildInterface()
            }
            .show()
    }

    private fun connectGemini() {
        val keyInput = EditText(this).apply {
            hint = "Paste Gemini API key"
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Connect Gemini")
            .setMessage(
                "Enter your Google AI Studio API key. " +
                "It will only be saved after a successful connection test."
            )
            .setView(keyInput)
            .setPositiveButton("TEST & SAVE", null)
            .setNegativeButton("CANCEL", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val key = keyInput.text.toString().trim()

                    if (key.isEmpty()) {
                        keyInput.error = "Enter your API key"
                        return@setOnClickListener
                    }

                    dialog.dismiss()
                    updateStatus("TESTING GEMINI CONNECTION")

                    Thread({
                        try {
                            val result = GeminiApi.test(key)

                            runOnUiThread {
                                try {
                                    GeminiKeyStore.save(this, key)
                                    provider = "Gemini"

                                    getPreferences(0).edit()
                                        .putString("provider", provider)
                                        .apply()

                                    buildInterface()
                                    respond("Gemini connected successfully.")
                                } catch (e: Exception) {
                                    respond("Could not securely save the key.")
                                }
                            }
                        } catch (e: Exception) {
                            val message = e.message ?: "Connection failed."

                            runOnUiThread {
                                updateStatus("GEMINI CONNECTION FAILED")
                                AlertDialog.Builder(this)
                                    .setTitle("Connection failed")
                                    .setMessage(message)
                                    .setPositiveButton("OK", null)
                                    .show()
                            }
                        }
                    }, "GeminiConnectionTest").start()
                }
        }

        dialog.show()
    }

    private fun askGemini(apiKey: String, prompt: String) {
        updateStatus("KING AI IS THINKING")

        Thread({
            try {
                val answer = GeminiApi.ask(apiKey, prompt)

                runOnUiThread {
                    respond(answer)
                }
            } catch (e: Exception) {
                val message = e.message ?: "Gemini request failed."

                runOnUiThread {
                    respond("Gemini error: $message")
                }
            }
        }, "GeminiRequest").start()
    }

    private fun respond(message: String) {
        updateStatus(message)
        speak(message)
    }

    private fun speak(message: String) {
        if (::tts.isInitialized) {
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "KING_REPLY")
        }
    }

    private fun updateStatus(message: String) {
        status.text = message.uppercase(Locale.ROOT)
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts.language = Locale.getDefault()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startVoiceInput()
        } else if (requestCode == 100) {
            updateStatus("MICROPHONE PERMISSION DENIED")
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
