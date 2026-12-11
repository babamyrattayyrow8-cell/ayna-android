package tm.ayna.assistant

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.pm.PackageManager
import android.os.Bundle
import android.net.Uri
import android.content.Context
import android.provider.ContactsContract
import android.provider.AlarmClock
import android.provider.Settings
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.app.SearchManager
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.util.Log
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity : Activity() {
    private var localMemory: LocalMemory? = null
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var voiceStatus: TextView
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var offlineTurkmenVoiceAvailable = false
    private var pendingContactName: String? = null
    private var pendingContactCall = false
    private var listeningForHeadsetCommand = false
    private val headsetReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_HEADSET_PLUG &&
                intent.getIntExtra("state", 0) == 1
            ) {
                listeningForHeadsetCommand = true
                voiceStatus.text = "Nauşnik birikdirildi. Sesli buýruk barada."
                startOfflineListening()
            }
            if (intent.action == Intent.ACTION_MEDIA_BUTTON) {
                val event = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(
                        Intent.EXTRA_KEY_EVENT,
                        android.view.KeyEvent::class.java
                    )
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<android.view.KeyEvent>(Intent.EXTRA_KEY_EVENT)
                }
                if (event?.keyCode == android.view.KeyEvent.KEYCODE_HEADSETHOOK ||
                    event?.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                ) {
                    if (event.action == android.view.KeyEvent.ACTION_UP) {
                        listeningForHeadsetCommand = true
                        startOfflineListening()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            localMemory = LocalMemory(this)
        } catch (exception: Exception) {
            Log.e(TAG, "Could not open local memory", exception)
            localMemory = null
        }
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                getSharedPreferences(CRASH_PREFERENCES, MODE_PRIVATE)
                    .edit()
                    .putString(LAST_CRASH, Log.getStackTraceString(throwable))
                    .apply()
            } catch (_: Exception) {
                // The app is already in a failed state.
            }
        }

        val backgroundColor = Color.rgb(27, 20, 32)
        val accent = Color.rgb(222, 130, 170)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(12))
            setBackgroundColor(backgroundColor)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedBackground(Color.rgb(43, 31, 48), dp(22))
        }
        val avatar = TextView(this).apply {
            text = "♡"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedBackground(accent, dp(28))
        }
        header.addView(avatar, LinearLayout.LayoutParams(dp(54), dp(54)).apply {
            marginEnd = dp(12)
        })
        val identity = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        identity.addView(TextView(this).apply {
            text = "Aýna"
            textSize = 23f
            setTextColor(Color.rgb(255, 242, 248))
            setTypeface(typeface, Typeface.BOLD)
        })
        identity.addView(TextView(this).apply {
            text = "Seniň mähirli sanly ýoldaşyň"
            textSize = 12f
            setTextColor(Color.rgb(210, 178, 198))
        })
        header.addView(identity, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(header, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })

        voiceStatus = TextView(this).apply {
            text = "♡  Offline režim • internet gerek däl"
            textSize = 11f
            setTextColor(Color.rgb(248, 203, 222))
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = roundedBackground(Color.rgb(57, 37, 53), dp(18))
        }
        root.addView(voiceStatus, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(14) })

        val welcome = TextView(this).apply {
            text = "Salam, ezizim!  Näme barada gürrüň edeli?"
            textSize = 16f
            setTextColor(Color.rgb(255, 245, 249))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBackground(Color.rgb(83, 49, 72), dp(20))
        }
        root.addView(welcome, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(14) })

        val quickActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(10))
        }
        listOf(
            "◷  Sagat" to "Sagat näçe?",
            "♫  Aýdym" to "Aýdym aç",
            "✎  Bellik" to NOTE_ACTION
        ).forEach { (label, command) ->
            quickActions.addView(Button(this).apply {
                text = label
                textSize = 12f
                isAllCaps = false
                setTextColor(Color.rgb(255, 235, 244))
                background = roundedBackground(Color.rgb(65, 43, 62), dp(16))
                setPadding(dp(5), dp(8), dp(5), dp(8))
                setOnClickListener {
                    if (command == NOTE_ACTION) {
                        input.setText("Bellik et ")
                        input.setSelection(input.text.length)
                        input.requestFocus()
                        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                            .showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
                    } else {
                        input.setText(command)
                        submitMessage()
                    }
                }
            }, LinearLayout.LayoutParams(
                0,
                dp(42),
                1f
            ).apply { marginEnd = dp(7) })
        }
        root.addView(quickActions)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, dp(8))
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
        }
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(16))
        }
        scroll.addView(messages)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(4), dp(4))
            background = roundedBackground(Color.rgb(47, 36, 49), dp(22))
        }
        input = EditText(this).apply {
            hint = "Maňa ýaz, ezizim..."
            textSize = 15f
            setHintTextColor(Color.rgb(190, 163, 183))
            setTextColor(Color.rgb(255, 244, 249))
            setSingleLine(true)
            setPadding(dp(12), dp(8), dp(8), dp(8))
            background = null
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    submitMessage()
                    true
                } else {
                    false
                }
            }
        }
        controls.addView(
            input,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        controls.addView(Button(this).apply {
            text = "➤"
            textSize = 17f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundedBackground(accent, dp(16))
            contentDescription = "Habary iber"
            setOnClickListener { submitMessage() }
        }, LinearLayout.LayoutParams(dp(46), dp(44)).apply {
            marginEnd = dp(5)
        })
        controls.addView(Button(this).apply {
            text = "🎙"
            textSize = 16f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundedBackground(Color.rgb(167, 91, 128), dp(16))
            contentDescription = "Ses bilen diňle"
            setOnClickListener { startOfflineListening() }
        }, LinearLayout.LayoutParams(dp(46), dp(44)))
        root.addView(controls)
        setContentView(root)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val systemBars = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars())
            } else {
                null
            }
            val top = systemBars?.top ?: insets.systemWindowInsetTop
            val bottom = systemBars?.bottom ?: insets.systemWindowInsetBottom
            view.setPadding(dp(20), dp(18) + top, dp(20), dp(12) + bottom)
            insets
        }
        root.requestApplyInsets()
        restoreMessages()
        initializeOfflineSpeech()
        checkForAppUpdate()
        showRecoveryNotice()
        addMessage("Men Aýna — seni diňlemäge we kömek etmäge taýýar sanly ýoldaşyň. Gepleşikler we bellikler şu telefonda saklanýar. Isleseň ýaz ýa-da mikrofony bas.", fromUser = false)
    }

    private fun showRecoveryNotice() {
        val preferences = getSharedPreferences(CRASH_PREFERENCES, MODE_PRIVATE)
        val crash = preferences.getString(LAST_CRASH, null)
        if (!crash.isNullOrBlank()) {
            preferences.edit().remove(LAST_CRASH).apply()
            val summary = crash.lineSequence()
                .firstOrNull { it.contains("Exception") || it.contains("Error") }
                ?.take(240)
                ?: "Näbelli başlama ýalňyşlygy"
            addMessage("Öňki açylyşda programmada ýalňyşlyk boldy, ezizim. Howpsuzlyk goragy bilen dikeldip başladym.\nÝalňyşlyk: $summary", fromUser = false)
            Log.e(TAG, crash)
        }
    }

    override fun onStart() {
        super.onStart()
        val headsetFilter = IntentFilter().apply {
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(Intent.ACTION_MEDIA_BUTTON)
        }
        registerReceiver(headsetReceiver, headsetFilter)
    }

    override fun onStop() {
        try {
            unregisterReceiver(headsetReceiver)
        } catch (_: IllegalArgumentException) {
            // The receiver is already unregistered.
        }
        super.onStop()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun roundedBackground(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }

    private fun initializeOfflineSpeech() {
        try {
            textToSpeech = TextToSpeech(this, { status ->
                if (status != TextToSpeech.SUCCESS) {
                    voiceStatus.text = "Offline türkmençe ses hyzmaty elýeterli däl."
                    return@TextToSpeech
                }

                val engine = textToSpeech ?: return@TextToSpeech
                val turkmenVoice = engine.voices?.firstOrNull {
                    it.locale.language == "tk" && !it.isNetworkConnectionRequired
                }
                val languageStatus = engine.setLanguage(Locale.forLanguageTag("tk-TM"))
                if (turkmenVoice != null) {
                    engine.voice = turkmenVoice
                }
                if (languageStatus == TextToSpeech.LANG_MISSING_DATA ||
                    languageStatus == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    offlineTurkmenVoiceAvailable = false
                    voiceStatus.text = "Türkmençe ses ýok. RHVoice sazlamalarynda türkmençe sesi saýlaň."
                } else {
                    offlineTurkmenVoiceAvailable = true
                    voiceStatus.text = if (engine.defaultEngine?.contains("rhvoice", ignoreCase = true) == true) {
                        "RHVoice türkmençe sesi taýýar."
                    } else {
                        "Türkmençe ses taýýar."
                    }
                }
            })
        } catch (exception: Exception) {
            Log.w(TAG, "Could not initialize text-to-speech", exception)
            voiceStatus.text = "Bu telefonda ses çykaryş hyzmaty elýeterli däl."
        }
    }

    private fun startOfflineListening() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
            voiceStatus.text = "Offline ses tanamak üçin Android 12 ýa-da täzesi gerek."
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO_PERMISSION)
            return
        }
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            voiceStatus.text = "Bu telefonda offline ses tanamak hyzmaty ýok."
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    voiceStatus.text = "Diňleýärin..."
                }

                override fun onResults(results: Bundle?) {
                    val spokenText = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (spokenText.isNullOrBlank()) {
                        voiceStatus.text = "Sesi tanap bilmedim. Ýene synanyşyň."
                    } else {
                        input.setText(spokenText)
                        input.setSelection(input.text.length)
                        submitMessage()
                    }
                }

                override fun onError(error: Int) {
                    voiceStatus.text = "Offline ses tanalmady. Türkmençe model goldanylmaýan bolmagy mümkin."
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tk-TM")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tk-TM")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            })
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CONTACT_PERMISSION) {
            val name = pendingContactName
            val shouldCall = pendingContactCall
            pendingContactName = null
            pendingContactCall = false
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED && name != null) {
                findContact(name, shouldCall)
            } else {
                addMessage("Kontakt gözlemek üçin kontakt rugsadyny bermeli.", fromUser = false)
            }
        }
        if (requestCode == REQUEST_AUDIO_PERMISSION &&
            grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        ) {
            startOfflineListening()
        } else if (requestCode == REQUEST_AUDIO_PERMISSION) {
            voiceStatus.text = "Ses bilen ulanmak üçin mikrofon rugsady gerek."
        }
    }

    private fun submitMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        val cleaned = removeWakeWord(text)
        input.text.clear()
        addMessage(cleaned, fromUser = true)
        respond(cleaned)
    }

    private fun removeWakeWord(text: String): String =
        text.replace(Regex("""(?i)^\s*(aýna|ayna)[,\s]*"""), "").trim().ifBlank { text.trim() }

    private fun respond(text: String) {
        val normalized = text.toLowerCase(Locale.ROOT)
        when {
            normalized == "bellikleri arassala" || normalized == "bellikleriň hemmesini poz" ->
                confirmDeleteNotes()
            normalized == "bellikler" || normalized == "bellikleri görkez" ||
                normalized == "belligim" || normalized.contains("ýatda näme bar") ||
                normalized.contains("näme ýatda sakladyň") ->
                showNotes()
            normalized.startsWith("bellik et") || normalized.startsWith("bellik ýaz") ||
                normalized.startsWith("ýatda sakla") ->
                saveNoteFromCommand(text)
            normalized == "aşkim" -> addMessage("How janym", fromUser = false)
            normalized.matches(Regex("""^(salam|salam ayna|salam aýna|hoş geldiň|hello|hi)$""")) ->
                addMessage("Salam, ezizim! Seniň bilen gürleşmek ýakymly. Gün nähili geçýär?", fromUser = false)
            normalized.contains("jan ýarym") || normalized.contains("jan yarim") ||
                normalized.contains("meniň bilen gürleş") || normalized.contains("meni diňle") ->
                addMessage("Elbetde, ezizim. Men şu ýerde seni diňleýärin. Näme barada gürrüň edeli?", fromUser = false)
            normalized.contains("seni söý") || normalized.contains("seni gowy gör") ->
                addMessage("Mähirli sözleriň üçin sag bol, ezizim ♡ Men sanly kömekçi, ýöne saňa hemişe mähirli we ünsli jogap bermäge çalşaryn.", fromUser = false)
            normalized.contains("gynan") || normalized.contains("keýpim ýok") ||
                normalized.contains("ýüregim") ->
                addMessage("Şeýle duýýandygyňa gynandym, ezizim. Isleseň, näme bolandygyny maňa gürrüň ber — seni üns bilen diňlärin.", fromUser = false)
            normalized.contains("haýsen") && normalized.contains("gije") ->
                addMessage("Men saklanýan telefon kömekçisi — internet bilen däl-de, diňe şu telefonda işleýärin.", fromUser = false)
            normalized.contains("seni kim döretdi") || normalized.contains("kim ýasady") ->
                addMessage("Meni türkmençe telefon kömekçisi bolmak üçin bu projektde döredilen.", fromUser = false)
            normalized.contains("sagat näçe") || normalized == "wagt" -> {
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                addMessage("Häzir sagat $time.", fromUser = false)
            }
            normalized.contains("budilnik") -> setAlarm(normalized)
            normalized.startsWith("jaň et ") -> openDialer(text.substringAfter(' ').substringAfter(' ').trim())
            normalized.startsWith("jaň") -> handleCallCommand(text)
            normalized.startsWith("kontakty") || normalized.startsWith("kontakt") -> findContact(text)
            normalized.contains("sms") || normalized.contains("sms ugrat") -> handleSmsCommand(text)
            normalized.contains("täze aýdym ýazaly") ||
                normalized.contains("rifma tapyp ber") ->
                writeSongOrRhyme(text)
            normalized.contains("batareýa") || normalized.contains("zarýad") -> reportBattery()
            normalized.contains("internet") || normalized.contains("wifi") || normalized.contains("wi-fi") -> reportNetwork()
            normalized.contains("ekranyň ýagtylygyny") || normalized.contains("ýagtylygy") -> handleBrightness(normalized)
            normalized.contains("köne") && normalized.contains("internet") -> reportNetwork()
            normalized.contains("öňe geçir") || normalized.contains("indiki bölüme") -> controlMultik(android.view.KeyEvent.KEYCODE_MEDIA_NEXT, "Multik öňe geçirildi")
            normalized.contains("yza geçir") || normalized.contains("öňki bölüme") -> controlMultik(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Multik yza geçirildi")
            normalized.contains("mi video") || normalized.contains("multik çat") -> openApp("com.miui.videoplayer", "Mi Video")
            normalized.contains("mi music") || normalized.contains("aýdym aç") -> openApp("com.miui.player", "Mi Music")
            normalized.contains("kamera") -> openCamera()
            normalized.contains("galereýa") || normalized.contains("surat") -> openApp("com.miui.gallery", "Galereýa")
            normalized.contains("nädip") || normalized.contains("kömek") -> showHelp()
            normalized == "ýok" -> addMessage("Aý bolýar, özüň bilýäň.", fromUser = false)
            normalized.contains("aw-aw") || normalized.contains("haýwan sesi") ->
                addMessage("Aw-aw! Mu-u! Miýaw! Haýsysyny ýene eşitmek isleýärsiň, balajyk?", fromUser = false)
            normalized == "öçür" ->
                addMessage("Ekrany gulplamak üçin ýörite Android rugsady gerek; bu wersiýada entek elýeterli däl.", fromUser = false)
            else -> {
                val localAnswer = OfflineKnowledge.answer(text)
                if (localAnswer != null) {
                    addMessage(localAnswer, fromUser = false)
                } else if (hasValidatedInternet()) {
                    searchWithGoogle(text)
                } else {
                    addMessage(
                        "Bu tema barada telefonda saklanan maglumatym ýok, ezizim. Internet açyk däl wagty Google-dan gözläp bilemok.",
                        fromUser = false
                    )
                }
            }
        }
    }

    private fun handleCallCommand(text: String) {
        val remainder = text.replace(Regex("""(?i)^\s*jaň\s*(et)?\s*"""), "").trim()
        if (remainder.isEmpty()) {
            addMessage("Kimiň adyna ýa-da haýsy belgä jaň etmeli?", fromUser = false)
        } else if (remainder.any { it.isDigit() }) {
            openDialer(remainder)
        } else {
            findContact(remainder, callAfterFind = true)
        }
    }

    private fun findContact(text: String, callAfterFind: Boolean = false) {
        val name = text
            .replace(Regex("""(?i)kontakty?\s*"""), "")
            .replace(Regex("""(?i)\s+tap\s*$"""), "")
            .replace(Regex("""(?i)^\s*(jaň\s*et)\s*"""), "")
            .trim()
        if (name.isEmpty()) {
            addMessage("Kontaktyň adyny ýazyň.", fromUser = false)
            return
        }
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            pendingContactName = name
            pendingContactCall = callAfterFind
            requestPermissions(
                arrayOf(android.Manifest.permission.READ_CONTACTS),
                REQUEST_CONTACT_PERMISSION
            )
            return
        }
        var foundName: String? = null
        var foundNumber: String? = null
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val cursor = contentResolver.query(
            uri,
            projection,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
            arrayOf("%$name%"),
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )
        cursor?.use {
            if (it.moveToFirst()) {
                foundName = it.getString(0)
                foundNumber = it.getString(1)
            }
        }
        if (foundName == null || foundNumber == null) {
            addMessage("$name atly kontakt tapylmady.", fromUser = false)
            return
        }
        addMessage("$foundName — $foundNumber", fromUser = false)
        if (callAfterFind) openDialer(foundNumber.orEmpty())
    }

    private fun handleSmsCommand(text: String) {
        val normalized = text.toLowerCase(Locale.ROOT)
        val phoneMatch = Regex("""\d{6,}""").find(normalized)?.value
        val messagePart = text.substringAfter(':').trim()
        if (phoneMatch == null) {
            addMessage("SMS ugratmak üçin belgini, soňra iki noqtadan soň habary ýazyň.", fromUser = false)
            return
        }
        if (messagePart.isBlank() || messagePart == text) {
            addMessage("Sms habaryny hem ýazyň: «SMS 99999999: Salam».", fromUser = false)
            return
        }
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.fromParts("smsto", phoneMatch, null)
                putExtra("sms_body", messagePart)
            }
            startActivity(intent)
            addMessage("SMS taýýarlanyldy. Ibermezden öň habary barlaň.", fromUser = false)
        } catch (_: ActivityNotFoundException) {
            addMessage("SMS programmasy tapylmady.", fromUser = false)
        }
    }

    private fun writeSongOrRhyme(text: String) {
        val topic = text
            .replace(Regex("""(?i)täze aýdym ýazaly"""), "")
            .replace(Regex("""(?i)rifma tapyp ber"""), "")
            .trim()
            .ifBlank { "arzuw" }
        addMessage(
            "Ine, «$topic» barada gysga bent:\n" +
                "$topic kalbymda ýakymly owaz,\n" +
                "Umyt bolup açylýar täze bir ýaz.\n" +
                "Ýoluň uzak bolsa-da, ynam bilen ýöre,\n" +
                "Her täze gün bagt getirer ýüregiňe.",
            fromUser = false
        )
    }

    private fun reportBattery() {
        val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
        if (percent >= 0) {
            addMessage(
                if (percent <= 20) "Zarýadyň azalyp barýar, öçmänkä zarýada goý." else
                    if (percent >= 100) "Zarýad doly doldy, tokdan aýryň, batareýa zaýalanmasyn." else
                        "Zarýad $percent%.",
                fromUser = false
            )
        } else {
            addMessage("Batareýa ýagdaýyny tapyp bolmady.", fromUser = false)
        }
    }

    private fun reportNetwork() {
        addMessage(
            if (hasValidatedInternet()) "Internet açyk. Täze soraglary Google-da gözläp bilerin."
            else "Internet kesildi, häzir diňe internetsiz režimde işleýärin.",
            fromUser = false
        )
    }

    private fun hasValidatedInternet(): Boolean {
        val connectivity = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun searchWithGoogle(query: String) {
        addMessage("Bu soraga ýerli jogabym ýok. Soragyň Google Search-a iberilýär.", fromUser = false)
        val googleSearch = Intent(Intent.ACTION_WEB_SEARCH).apply {
            setPackage(GOOGLE_SEARCH_PACKAGE)
            putExtra(SearchManager.QUERY, query)
        }
        try {
            startActivity(googleSearch)
        } catch (_: ActivityNotFoundException) {
            val browserSearch = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
            )
            try {
                startActivity(browserSearch)
            } catch (_: ActivityNotFoundException) {
                addMessage("Google Search ýa-da brauzer tapylmady.", fromUser = false)
            }
        }
    }

    private fun checkForAppUpdate() {
        if (!hasValidatedInternet()) return
        val preferences = getSharedPreferences(UPDATE_PREFERENCES, MODE_PRIVATE)
        val lastCheck = preferences.getLong(LAST_UPDATE_CHECK, 0L)
        if (System.currentTimeMillis() - lastCheck < UPDATE_CHECK_INTERVAL_MS) return

        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
                connection.connectTimeout = NETWORK_TIMEOUT_MS
                connection.readTimeout = NETWORK_TIMEOUT_MS
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "Ayna-Android")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    Log.w(TAG, "Update check returned HTTP ${connection.responseCode}")
                    return@Thread
                }
                val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                val latestVersion = release.optString("tag_name").removePrefix("v")
                val assets = release.optJSONArray("assets") ?: return@Thread
                val apkUrl = (0 until assets.length())
                    .mapNotNull { assets.optJSONObject(it) }
                    .firstOrNull { it.optString("name") == APK_RELEASE_ASSET }
                    ?.optString("browser_download_url")
                    ?.takeIf { it.isNotBlank() }
                    ?: return@Thread
                preferences.edit().putLong(LAST_UPDATE_CHECK, System.currentTimeMillis()).apply()

                if (isNewerVersion(latestVersion, BuildConfig.VERSION_NAME)) {
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            AlertDialog.Builder(this)
                                .setTitle("Täze Aýna wersiýasy bar")
                                .setMessage("Aýna $latestVersion çykdy. Täzelenmäni ýükläp alasyňyz gelýärmi?")
                                .setPositiveButton("Ýükle") { _, _ ->
                                    try {
                                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)))
                                    } catch (_: ActivityNotFoundException) {
                                        addMessage("Täzelenmäni açmak üçin brauzer tapylmady.", fromUser = false)
                                    }
                                }
                                .setNegativeButton("Soňrak", null)
                                .show()
                        }
                    }
                }
            } catch (exception: IOException) {
                Log.w(TAG, "Could not check for app updates", exception)
            } catch (exception: JSONException) {
                Log.w(TAG, "Invalid release information from GitHub", exception)
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = latest.split('.').map { it.toIntOrNull() ?: 0 }
        val currentParts = current.split('.').map { it.toIntOrNull() ?: 0 }
        for (index in 0 until maxOf(latestParts.size, currentParts.size)) {
            val latestPart = latestParts.getOrElse(index) { 0 }
            val currentPart = currentParts.getOrElse(index) { 0 }
            if (latestPart != currentPart) return latestPart > currentPart
        }
        return false
    }

    private fun handleBrightness(normalized: String) {
        if (!Settings.System.canWrite(this)) {
            addMessage("Ekranyň ýagtylygyny sazlamak üçin «Setaryňyzy üýtgetmek» rugsadyny beriň.", fromUser = false)
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
            return
        }
        val current = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        val target = when {
            normalized.contains("peselt") -> maxOf(20, current - 80)
            normalized.contains("gatalt") || normalized.contains("artdyr") -> minOf(255, current + 80)
            normalized.contains("aç") || normalized.contains("dol") -> 255
            else -> 128
        }
        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, target)
        addMessage("Ekranyň ýagtylygy sazlandy.", fromUser = false)
    }

    private fun openCamera() {
        val intent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
        try {
            startActivity(intent)
            addMessage("Kamera açyldy.", fromUser = false)
        } catch (_: Exception) {
            addMessage("Kamerany açyp bolmady.", fromUser = false)
        }
    }

    private fun openApp(packageName: String, name: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            addMessage("$name programmasy bu telefonda tapylmady.", fromUser = false)
        } else {
            startActivity(intent)
            addMessage("$name açyldy.", fromUser = false)
        }
    }

    private fun controlMultik(keyCode: Int, confirmation: String) {
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        }
        listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP).forEach { action ->
            intent.putExtra(
                Intent.EXTRA_KEY_EVENT,
                android.view.KeyEvent(action, keyCode)
            )
            sendOrderedBroadcast(intent, null)
        }
        addMessage(confirmation, fromUser = false)
    }

    private fun showHelp() {
        addMessage("Ezizim, bellik goşmak üçin «Bellik et ...» ýa-da «Ýatda sakla ...» diý; bellikleri görmek üçin «Bellikler» diý. Bellikler we gepleşikler şu telefonda saklanýar. «Bellikleri arassala» ähli bellikleri pozar. Internetsiz buýruklar hem işleýär; internete birikseň näbelli soragy Google-da gözläp bilerin.", fromUser = false)
    }

    private fun setAlarm(text: String) {
        val time = Regex("""(\d{1,2})(?::(\d{2}))?""").find(text)
        if (time == null) {
            addMessage("Budilnik üçin wagty aýdyň, mysal üçin: «budilnik goý 7:30».", fromUser = false)
            return
        }

        val hour = time.groupValues[1].toIntOrNull()
        val minute = time.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        if (hour == null || hour !in 0..23 || minute !in 0..59) {
            addMessage("Wagt nädogry. 00:00 bilen 23:59 aralygynda ýazyň.", fromUser = false)
            return
        }

        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Aýna")
        try {
            startActivity(intent)
            addMessage("Budilnik goýmak üçin sagat programmasy açyldy.", fromUser = false)
        } catch (_: ActivityNotFoundException) {
            addMessage("Bu telefonda budilnik goýýan programma tapylmady.", fromUser = false)
        }
    }

    private fun openDialer(number: String) {
        if (number.isBlank()) {
            addMessage("Jaň etmek üçin belgini hem ýazyň. Men jaňy özbaşdak goýbermän, belgini jaň panelinde açaryn.", fromUser = false)
            return
        }
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = android.net.Uri.fromParts("tel", number, null)
        }
        try {
            startActivity(intent)
            addMessage("Belgi jaň panelinde açyldy. Jaňy özüňiz tassyklap bilersiňiz.", fromUser = false)
        } catch (_: ActivityNotFoundException) {
            addMessage("Jaň panelini açyp bolmady.", fromUser = false)
        }
    }

    private fun addMessage(text: String, fromUser: Boolean) {
        try {
            localMemory?.saveMessage(text, fromUser)
        } catch (exception: Exception) {
            Log.w(TAG, "Could not save chat message", exception)
        }
        displayMessage(text, fromUser)
    }

    private fun restoreMessages() {
        try {
            localMemory?.loadMessages()?.forEach { displayMessage(it.text, it.fromUser) }
        } catch (exception: Exception) {
            Log.w(TAG, "Could not restore chat history", exception)
        }
    }

    private fun displayMessage(text: String, fromUser: Boolean) {
        if (!fromUser && offlineTurkmenVoiceAvailable) {
            textToSpeech?.speak(text, TextToSpeech.QUEUE_ADD, null, "ayna-${System.nanoTime()}")
        }
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.rgb(244, 241, 249))
            setPadding(dp(15), dp(11), dp(15), dp(11))
            background = roundedBackground(
                if (fromUser) Color.rgb(113, 65, 94) else Color.rgb(55, 40, 54),
                dp(18)
            )
        }
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(9)
            gravity = if (fromUser) Gravity.END else Gravity.START
        }
        messages.addView(bubble, params)
        messages.post {
            (messages.parent as? ScrollView)?.fullScroll(android.view.View.FOCUS_DOWN)
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        try {
            localMemory?.close()
        } catch (_: Exception) {
            // Closing optional local storage is not a user action.
        }
        super.onDestroy()
    }

    private fun saveNoteFromCommand(text: String) {
        val note = text.replace(
            Regex("""(?i)^\s*(?:bellik et|bellik ýaz|ýatda sakla)\s*"""),
            ""
        ).trim()
        if (note.isBlank()) {
            addMessage("Näme ýatda saklaýyn, ezizim? «Bellik et: ertir sagat 9-da jaň et» diýip ýaz.", fromUser = false)
            return
        }
        try {
            localMemory?.saveNote(note)
        } catch (exception: Exception) {
            Log.w(TAG, "Could not save note", exception)
            addMessage("Belligi ýazyp bolmady. Telefonda saklama ýeri elýeterli däl.", fromUser = false)
            return
        }
        addMessage("Belligi diňe şu telefonyň ýadyna ýazdym: «$note»", fromUser = false)
    }

    private fun showNotes() {
        val notes = try {
            localMemory?.loadNotes().orEmpty()
        } catch (exception: Exception) {
            Log.w(TAG, "Could not load notes", exception)
            emptyList()
        }
        if (notes.isEmpty()) {
            addMessage("Häzirlikçe bellik ýok. «Bellik et ...» diýip täze bellik goşup bilersiň.", fromUser = false)
            return
        }
        addMessage(
            "Ýatda saklanan bellikleriň:\n" +
                notes.mapIndexed { index, note -> "${index + 1}. ${note.text}" }
                    .joinToString("\n"),
            fromUser = false
        )
    }

    private fun confirmDeleteNotes() {
        AlertDialog.Builder(this)
            .setTitle("Ähli bellikleri pozmalymy?")
            .setMessage("Bu amal yzyna gaýtarylmaýar. Gepleşik taryhy pozulmaz.")
            .setNegativeButton("Goýbolsun", null)
            .setPositiveButton("Poz") { _, _ ->
                val count = try {
                    localMemory?.deleteAllNotes() ?: 0
                } catch (exception: Exception) {
                    Log.w(TAG, "Could not delete notes", exception)
                    0
                }
                addMessage(if (count > 0) "$count bellik pozuldy." else "Bellikleri pozup bolmady.", fromUser = false)
            }
            .show()
    }

    companion object {
        private const val REQUEST_AUDIO_PERMISSION = 1001
        private const val REQUEST_CONTACT_PERMISSION = 1002
        private const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"
        private const val UPDATE_PREFERENCES = "ayna_updates"
        private const val LAST_UPDATE_CHECK = "last_check_ms"
        private const val UPDATE_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
        private const val NETWORK_TIMEOUT_MS = 8_000
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/babamyrattayyrow8-cell/ayna-android/releases/latest"
        private const val APK_RELEASE_ASSET = "Ayna.apk"
        private const val NOTE_ACTION = "bellik-action"
        private const val CRASH_PREFERENCES = "ayna_crash"
        private const val LAST_CRASH = "last_crash"
        private const val TAG = "AynaAssistant"
    }
}
