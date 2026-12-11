package tm.ayna.assistant

import android.app.Activity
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
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity : Activity() {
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
                val event = intent.getParcelableExtra<android.view.KeyEvent>(Intent.EXTRA_KEY_EVENT)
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

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(12))
            setBackgroundColor(Color.rgb(21, 18, 31))
        }

        val title = TextView(this).apply {
            text = "Aýna"
            textSize = 27f
            setTextColor(Color.rgb(246, 241, 255))
            setTypeface(typeface, Typeface.BOLD)
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "ŞAHSY TÜRKMENÇE KÖMEKÇI"
            textSize = 11f
            setTextColor(Color.rgb(165, 153, 186))
            setPadding(0, 0, 0, dp(12))
        }
        root.addView(subtitle)

        voiceStatus = TextView(this).apply {
            text = "OFFLINE • SES TAÝÝARLANÝAR"
            textSize = 10f
            setTextColor(Color.rgb(112, 211, 160))
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = roundedBackground(Color.rgb(34, 55, 47), dp(18))
        }
        root.addView(voiceStatus, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })

        val quickActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(12))
        }
        listOf(
            "◷  SAGAT" to "Sagat näçe?",
            "♫  MULTIK" to "Aýna, multik çat",
            "✦  KÖMEK" to "Kömek"
        ).forEach { (label, command) ->
            quickActions.addView(Button(this).apply {
                text = label
                textSize = 11f
                isAllCaps = false
                setTextColor(Color.rgb(238, 229, 255))
                background = roundedBackground(Color.rgb(54, 41, 78), dp(14))
                setPadding(dp(7), dp(8), dp(7), dp(8))
                setOnClickListener {
                    input.setText(command)
                    submitMessage()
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
            background = roundedBackground(Color.rgb(39, 34, 51), dp(20))
        }
        input = EditText(this).apply {
            hint = "Habaryňyzy ýazyň..."
            textSize = 15f
            setHintTextColor(Color.rgb(165, 155, 181))
            setTextColor(Color.rgb(246, 242, 252))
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
            background = roundedBackground(Color.rgb(105, 74, 160), dp(16))
            contentDescription = "Habary ugrat"
            setOnClickListener { submitMessage() }
        }, LinearLayout.LayoutParams(dp(46), dp(44)).apply {
            marginEnd = dp(5)
        })
        controls.addView(Button(this).apply {
            text = "🎙"
            textSize = 16f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundedBackground(Color.rgb(47, 127, 91), dp(16))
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
        initializeOfflineSpeech()
        addMessage("Salam! Men Aýna. Buýruklary ýazyp ýa-da mikrofony basyp aýdyp bilersiňiz.", fromUser = false)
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
            normalized == "aşkim" -> addMessage("How janym", fromUser = false)
            normalized.matches(Regex("""^(salam|salam ayna|hoş geldiň|hello|hi)$""")) ->
                addMessage("Salam! Men Aýna. Näme kömek edip bilerin?", fromUser = false)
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
            else ->
                addMessage(
                    "«$text» barada dogry jogap bermek üçin bu offline wersiýada täze sözlemiň aňy çäkli. Telefon buýrugy üçin kömek düwmesine basyp, goldanýan gysga buýruklary görüp bilersiňiz.",
                    fromUser = false
                )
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
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork
        val connected = active != null &&
            cm.getNetworkCapabilities(active)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        addMessage(
            if (connected) "Internet açyk. Maglumatlary täzeledim."
            else "Internet kesildi, häzir diňe internetsiz režimde işleýärin.",
            fromUser = false
        )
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
        addMessage("Sagat näçe? Budilnik goý 7:30. Jaň et Adyň. Kontakty Adyň tap. SMS 99999999: Salam. Batareýa. Internet. Ekranyň ýagtylygyny peselt ýa-da aç. Mi Video, Mi Music ýa-da Kamera aç.", fromUser = false)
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
        if (!fromUser && offlineTurkmenVoiceAvailable) {
            textToSpeech?.speak(text, TextToSpeech.QUEUE_ADD, null, "ayna-${System.nanoTime()}")
        }
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.rgb(244, 241, 249))
            setPadding(dp(15), dp(11), dp(15), dp(11))
            background = roundedBackground(
                if (fromUser) Color.rgb(82, 65, 116) else Color.rgb(42, 36, 55),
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
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_AUDIO_PERMISSION = 1001
        private const val REQUEST_CONTACT_PERMISSION = 1002
    }
}
