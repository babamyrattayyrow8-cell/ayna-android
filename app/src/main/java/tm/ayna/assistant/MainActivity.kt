package tm.ayna.assistant

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.content.pm.PackageManager
import android.os.Bundle
import android.net.Uri
import android.content.Context
import android.content.ContentResolver
import android.database.Cursor
import android.provider.ContactsContract
import android.provider.AlarmClock
import android.provider.Settings
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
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
    private var rhvoiceEnginePackage: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 16)
            setBackgroundColor(Color.rgb(21, 18, 31))
        }

        val title = TextView(this).apply {
            text = "Aýna"
            textSize = 28f
            setTextColor(Color.rgb(65, 45, 100))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "ŞAHsy türkmençe kömekçi"
            textSize = 11f
            setTextColor(Color.rgb(145, 137, 158))
        }
        root.addView(subtitle)

        val status = TextView(this).apply {
            text = "INTERNET GEREK DAL"
            textSize = 10f
            setTextColor(Color.rgb(88, 171, 130))
            setPadding(0, 14, 0, 8)
        }
        root.addView(status)

        val quickActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 4, 0, 12)
        }
        listOf(
            "SAGAT" to "Sagat näçe?",
            "MULTIK" to "Aýna, multik çat",
            "KÖMEK" to "Kömek"
        ).forEach { (label, command) ->
            quickActions.addView(Button(this).apply {
                text = label
                textSize = 11f
                setTextColor(Color.rgb(238, 232, 248))
                setBackgroundColor(Color.rgb(56, 43, 78))
                setPadding(10, 8, 10, 8)
                setOnClickListener {
                    input.setText(command)
                    submitMessage()
                }
            }, LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply { marginEnd = 8 })
        }
        root.addView(quickActions)

        voiceStatus = TextView(this).apply {
            text = "Offline türkmençe ses barlanýar..."
            textSize = 13f
            setTextColor(Color.rgb(90, 85, 100))
        }
        root.addView(voiceStatus)

        val scroll = ScrollView(this)
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 20, 0, 16)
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
        }
        input = EditText(this).apply {
            hint = "Habaryňyzy ýazyň"
            setHintTextColor(Color.rgb(150, 143, 163))
            setTextColor(Color.rgb(245, 242, 250))
            setSingleLine(true)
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
            text = "Ugrat"
            setOnClickListener { submitMessage() }
        })
        controls.addView(Button(this).apply {
            text = "Diňle"
            setOnClickListener { startOfflineListening() }
        })
        root.addView(controls)
        setContentView(root)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val systemBars = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars())
            } else {
                null
            }
            val top = systemBars?.top ?: insets.systemWindowInsetTop
            val bottom = systemBars?.bottom ?: insets.systemWindowInsetBottom
            view.setPadding(24, 28 + top, 24, 16 + bottom)
            insets
        }
        root.requestApplyInsets()
        initializeOfflineSpeech()
        requestAppPermissions()
        addMessage("Salam! Men Aýna. Häzir sagady aýdyp ýa-da budilnik goýup bilerin.", fromUser = false)
    }

    private fun requestAppPermissions() {
        val needed = mutableListOf<String>()
        val permissionNames = arrayOf(
            android.Manifest.permission.RECORD_AUDIO,
            android.Manifest.permission.READ_CONTACTS,
            android.Manifest.permission.READ_SMS,
            android.Manifest.permission.RECEIVE_SMS,
            android.Manifest.permission.POST_NOTIFICATIONS
        )
        for (permission in permissionNames) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                needed.add(permission)
            }
        }
        if (needed.isNotEmpty()) {
            requestPermissions(needed.toTypedArray(), REQUEST_APP_PERMISSIONS)
        }
    }

    private fun initializeOfflineSpeech() {
        rhvoiceEnginePackage = packageManager
            .queryIntentActivities(Intent("android.intent.action.TTS_SERVICE"), 0)
            .map { it.activityInfo.packageName }
            .firstOrNull { it.contains("rhvoice", ignoreCase = true) }

        textToSpeech = TextToSpeech(this, { status ->
            if (status != TextToSpeech.SUCCESS) {
                voiceStatus.text = "Offline türkmençe ses hyzmaty elýeterli däl."
                return@TextToSpeech
            }

            val engine = textToSpeech ?: return@TextToSpeech
            val turkmenVoice = engine.voices?.firstOrNull {
                it.locale.language == "tk" && !it.isNetworkConnectionRequired
            }
            if (turkmenVoice == null) {
                offlineTurkmenVoiceAvailable = false
                voiceStatus.text = "Offline türkmençe ses modeli telefonda tapylmady."
            } else {
                engine.voice = turkmenVoice
                offlineTurkmenVoiceAvailable = true
                voiceStatus.text = if (rhvoiceEnginePackage != null) {
                    "RHVoice türkmençe offline sesi taýýar."
                } else {
                    "Türkmençe offline ses taýýar."
                }
            }
        }, rhvoiceEnginePackage)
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
        if (requestCode == REQUEST_APP_PERMISSIONS) {
            addMessage("Telefondaky rugsatlar täzelendi. Kontakt, bildiriş we jaň funksiýalary üçin gerekli rugsatlary tassykladyň.", fromUser = false)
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
        input.text.clear()
        addMessage(text, fromUser = true)
        respond(text)
    }

    private fun respond(text: String) {
        val normalized = text.toLowerCase(Locale.ROOT)
        when {
            normalized == "aşkim" -> addMessage("How janym", fromUser = false)
            normalized.contains("sagat näçe") || normalized == "wagt" -> {
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                addMessage("Häzir sagat $time.", fromUser = false)
            }
            normalized.contains("budilnik") -> setAlarm(normalized)
            normalized.startsWith("jaň et ") -> openDialer(text.substringAfter(' ').substringAfter(' ').trim())
            normalized.startsWith("jaň") -> handleCallCommand(text)
            normalized.startsWith("kontakty") || normalized.startsWith("kontakt") -> findContact(text)
            normalized.contains("sms") || normalized.contains("sms ugrat") -> handleSmsCommand(text)
            normalized.contains("batareýa") || normalized.contains("zarýad") -> reportBattery()
            normalized.contains("internet") || normalized.contains("wifi") || normalized.contains("wi-fi") -> reportNetwork()
            normalized.contains("ekranyň ýagtylygyny") || normalized.contains("ýagtylygy") -> handleBrightness(normalized)
            normalized.contains("köne") && normalized.contains("internet") -> reportNetwork()
            normalized.contains("mi video") || normalized.contains("multik çat") -> openApp("com.miui.videoplayer", "Mi Video")
            normalized.contains("öňe geçir") || normalized.contains("indiki bölüme") -> controlMultik(android.view.KeyEvent.KEYCODE_MEDIA_NEXT, "Multifi öňe geçirýärin")
            normalized.contains("yza geçir") || normalized.contains("öňki bölüme") -> controlMultik(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Multifi yza gaýtarýaryn")
            normalized.contains("mi music") || normalized.contains("aýdym") -> openApp("com.miui.player", "Mi Music")
            normalized.contains("kamera") -> openApp("com.android.camera", "Kamera")
            normalized.contains("kamera aç") -> openCamera()
            normalized.contains("galereýa") || normalized.contains("surat") -> openApp("com.miui.gallery", "Galereýa")
            normalized.contains("nädip") || normalized.contains("kömek") -> showHelp()
            normalized == "ýok" -> addMessage("Aý bolýar, özüň bilýäň.", fromUser = false)
            normalized.contains("täze aýdym ýazaly") ||
                normalized.contains("rifma tapyp ber") ->
                addMessage("Haýsy tema ýa-da söz üçin bent we rifma gerek?", fromUser = false)
            normalized.contains("multik çat") ->
                addMessage("Multik goýmak üçin Mi Video programmasyny açyň. Bu wersiýa entek beýleki programmalary dolandyrmaýar.", fromUser = false)
            normalized == "öçür" ->
                addMessage("Ekrany gulplamak üçin ýörite Android rugsady gerek; bu wersiýada entek elýeterli däl.", fromUser = false)
            else ->
                addMessage("Muny häzir ýerine ýetirip bilemok. Bu başlangyç wersiýada sagat, budilnik we belgini jaň panelinde açmak işleýär.", fromUser = false)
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
            addMessage("Käniň adyny ýazyň.", fromUser = false)
            return
        }
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            addMessage("Kontakt gözlemek üçin «Kontaktlary oka» rugsady gerek.", fromUser = false)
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
        if (callAfterFind) openDialer(foundNumber!!)
    }

    private fun handleSmsCommand(text: String) {
        val normalized = text.toLowerCase(Locale.ROOT)
        val phoneMatch = Regex("""\d{6,}""").find(normalized)?.value
        val messagePart = text.substringAfter(':').trim()
        if (phoneMatch == null) {
            addMessage("SMS ugratmak üçin belgini, soňra iki noqtadan soň habary ýazyň.", fromUser = false)
            return
        }
        if (checkSelfPermission(android.Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.SEND_SMS), REQUEST_SMS_PERMISSION)
            addMessage("SMS ugratmak üçin rugsat gerek.", fromUser = false)
            return
        }
        if (messagePart.isBlank() || messagePart == text) {
            addMessage("Sms habaryny hem ýazyň: «SMS 99999999: Salam».", fromUser = false)
            return
        }
        try {
            android.telephony.SmsManager.getDefault().sendTextMessage(phoneMatch, null, messagePart, null, null)
            addMessage("SMS habar $phoneMatch belgisine iberildi.", fromUser = false)
        } catch (_: Exception) {
            addMessage("SMS iberip bolmady.", fromUser = false)
        }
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
            putExtra(
                Intent.EXTRA_KEY_EVENT,
                android.view.KeyEvent(
                    android.view.KeyEvent.ACTION_DOWN,
                    keyCode
                )
            )
        }
        sendOrderedBroadcast(intent, null)
        addMessage("$confirmation.", fromUser = false)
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
            textSize = 16f
            setTextColor(Color.rgb(244, 241, 249))
            setPadding(16, 12, 16, 12)
            setBackgroundColor(
                if (fromUser) Color.rgb(82, 65, 116) else Color.rgb(42, 36, 55)
            )
        }
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 12
            gravity = if (fromUser) Gravity.END else Gravity.START
        }
        messages.addView(bubble, params)
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_AUDIO_PERMISSION = 1001
        private const val REQUEST_APP_PERMISSIONS = 1002
        private const val REQUEST_SMS_PERMISSION = 1003
    }
}
