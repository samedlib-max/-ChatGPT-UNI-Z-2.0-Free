package az.uniz.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import org.json.JSONObject

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var status: TextView
    private lateinit var log: TextView
    private lateinit var commandInput: EditText
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private var speechAttempt = 0
    private var usingExplicitGoogleRecognizer = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var azTtsAvailable = false
    private var lastLocation: Location? = null
    private val io = Executors.newSingleThreadExecutor()
    private val audioRequest = 11
    private val speechUiRequest = 13
    private val locationRequest = 12

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildUi()
        say("Salam! Mən UNI-Z AI köməkçisiyəm. Danış düyməsinə toxunub əmr verə bilərsiniz.")
    }

    private fun buildUi() {
        // Scrollable layout with generous spacing for car displays and large system fonts.
        val page = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(0xFF101827.toInt())
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 20, 24, 24)
            setBackgroundColor(0xFF101827.toInt())
        }

        root.addView(TextView(this).apply {
            text = "UNI-Z AI  •  FREE"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            includeFontPadding = true
        }, LinearLayout.LayoutParams(-1, 64))

        status = TextView(this).apply {
            text = "İnternet bağlantısı tələb olunur"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(0xFF9DB4D0.toInt())
            maxLines = 2
            setPadding(8, 8, 8, 16)
        }
        root.addView(status, LinearLayout.LayoutParams(-1, -2))

        commandInput = EditText(this).apply {
            hint = "Əmr söyləyin və ya yazın"
            textSize = 18f
            singleLine = true
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF9DB4D0.toInt())
            setPadding(18, 14, 18, 14)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE ||
                    actionId == EditorInfo.IME_ACTION_GO ||
                    actionId == EditorInfo.IME_ACTION_SEND) {
                    val spokenCommand = text.toString().trim()
                    (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                        .hideSoftInputFromWindow(windowToken, 0)
                    if (spokenCommand.isNotBlank()) {
                        setText("")
                        command(spokenCommand)
                    }
                    true
                } else false
            }
        }
        root.addView(commandInput, LinearLayout.LayoutParams(-1, 64).apply {
            setMargins(0, 8, 0, 8)
        })

        val row1 = LinearLayout(this)
        addButton(row1, "🎙 DANIŞ") { listen() }
        addButton(row1, "📍 MÖVQE") { locate() }
        root.addView(row1, LinearLayout.LayoutParams(-1, 82).apply {
            setMargins(0, 8, 0, 8)
        })

        val row2 = LinearLayout(this)
        addButton(row2, "☀ HAVA") { weather() }
        addButton(row2, "YAXINLIQ") { nearby("restaurant") }
        root.addView(row2, LinearLayout.LayoutParams(-1, 82).apply {
            setMargins(0, 8, 0, 8)
        })

        val row3 = LinearLayout(this)
        addButton(row3, "WAZE") { openWaze() }
        addButton(row3, "YOUTUBE") { openYouTube("YouTube") }
        root.addView(row3, LinearLayout.LayoutParams(-1, 82).apply {
            setMargins(0, 8, 0, 8)
        })

        val row4 = LinearLayout(this)
        addButton(row4, "SAAT") { say("Cihazın yerli vaxtı: " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
        addButton(row4, "TƏMİZLƏ") { log.text = "" }
        root.addView(row4, LinearLayout.LayoutParams(-1, 82).apply {
            setMargins(0, 8, 0, 16)
        })

        log = TextView(this).apply {
            textSize = 18f
            setTextColor(0xFFE8EEF7.toInt())
            setPadding(16, 18, 16, 18)
            setLineSpacing(8f, 1.15f)
            includeFontPadding = true
        }
        root.addView(log, LinearLayout.LayoutParams(-1, -2))
        page.addView(root, android.widget.FrameLayout.LayoutParams(-1, -2))
        setContentView(page)
    }

    private fun addButton(row: LinearLayout, label: String, action: () -> Unit) {
        row.addView(Button(this).apply {
            text = label
            textSize = 17f
            isAllCaps = false
            minHeight = 0
            minWidth = 0
            maxLines = 1
            setSingleLine(true)
            gravity = Gravity.CENTER
            includeFontPadding = true
            setPadding(8, 8, 8, 8)
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(0, -1, 1f).apply {
            setMargins(8, 0, 8, 0)
        })
    }

    private fun addLine(who: String, text: String) {
        runOnUiThread { log.append(who + ": " + text + "\n\n") }
    }

    private fun say(text: String) {
        addLine("UNI-Z AI", text)
        if (::tts.isInitialized && azTtsAvailable) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "uniz_reply")
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            val az = tts.setLanguage(Locale("az", "AZ"))
            azTtsAvailable = az != TextToSpeech.LANG_MISSING_DATA &&
                az != TextToSpeech.LANG_NOT_SUPPORTED
            if (!azTtsAvailable) {
                addLine("Sistem", "Bu cihazda Azərbaycan dilində səs paketi mövcud deyil. Türk dilinə keçid söndürülüb.")
            }
        } else {
            addLine("Sistem", "Mətnin səsləndirilməsi xidməti başlatılmadı.")
        }
    }

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), audioRequest)
            return
        }
        // The Google recognition activity displayed text but did not return a result
        // on this device. Use the working Android keyboard dictation path instead.
        status.text = "Klaviatura mikrofonuna toxunun və Azərbaycan dilində danışın"
        commandInput.requestFocus()
        commandInput.post {
            val keyboard = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            keyboard.showSoftInput(commandInput, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    @Deprecated("Deprecated in Android API; retained for compatibility with the current activity-result flow")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != speechUiRequest) return
        if (resultCode == RESULT_OK) {
            val heard = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            status.text = "Hazır"
            if (!heard.isNullOrBlank()) command(heard)
            else addLine("Sistem", "Səs eşidildi, amma sözlər tanınmadı. Bir daha danışın.")
        } else {
            status.text = "Səs tanıma dayandırıldı"
            addLine("Sistem", "Səs tanıma pəncərəsi nəticə qaytarmadı. Xidmət ləğv edildi və ya xəta baş verdi.")
        }
    }

    private fun startRecognition(language: String, preferGoogle: Boolean) {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
            val recognitionIntent = Intent(RecognitionService.SERVICE_INTERFACE)
            val services = packageManager.queryIntentServices(recognitionIntent, PackageManager.MATCH_ALL)
            val googleService = services.firstOrNull {
                it.serviceInfo?.packageName == "com.google.android.googlequicksearchbox"
            }?.serviceInfo
            recognizer = if (preferGoogle && googleService != null) {
                usingExplicitGoogleRecognizer = true
                addLine("Sistem", "Google səs tanıma xidməti seçildi.")
                SpeechRecognizer.createSpeechRecognizer(
                    this,
                    android.content.ComponentName(googleService.packageName, googleService.name)
                )
            } else {
                usingExplicitGoogleRecognizer = false
                addLine("Sistem", if (googleService == null) "Google səs tanıma xidməti tapılmadı; standart xidmət istifadə olunur." else "Standart Android səs tanıma xidməti istifadə olunur.")
                SpeechRecognizer.createSpeechRecognizer(this)
            }
            val activeRecognizer = recognizer ?: throw IllegalStateException("SpeechRecognizer yaradılmadı")
            activeRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    status.text = "Dinləyirəm... (Azərbaycan dili)"
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { status.text = "Emal olunur..." }
                override fun onError(error: Int) {
                    if (recognizer === activeRecognizer) recognizer = null
                    try { activeRecognizer.destroy() } catch (_: Exception) {}
                    if (error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED &&
                        usingExplicitGoogleRecognizer && speechAttempt == 0) {
                        speechAttempt = 1
                        addLine("Sistem", "Google xidməti əlaqəni kəsdi. Standart Android xidməti ilə bir dəfə yenidən yoxlanılır.")
                        mainHandler.postDelayed({ startRecognition("az-AZ", preferGoogle = false) }, 700)
                        return
                    }
                    status.text = "Səs xətası: $error"
                    addLine("Sistem", speechErrorMessage(error))
                }
                override fun onResults(results: Bundle?) {
                    if (recognizer === activeRecognizer) recognizer = null
                    try { activeRecognizer.destroy() } catch (_: Exception) {}
                    status.text = "Hazır"
                    speechAttempt = 0
                    val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!heard.isNullOrBlank()) command(heard)
                    else addLine("Sistem", "Səs eşidildi, amma sözlər tanınmadı. Bir daha danışın.")
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            activeRecognizer.startListening(intent)
        } catch (e: Exception) {
            recognizer?.let {
                try { it.destroy() } catch (_: Exception) {}
            }
            recognizer = null
            status.text = "Səs sistemi başlatılmadı"
            addLine("Sistem", "Səs tanıma başlatma xətası: " + (e.message ?: "naməlum xəta"))
        }
    }

    private fun speechErrorMessage(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Mikrofonun audio axınında xəta var."
            SpeechRecognizer.ERROR_CLIENT -> "Səs tanıma müştəri xətası baş verdi. Mikrofon düyməsini yenidən basın."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon icazəsi yoxdur."
            SpeechRecognizer.ERROR_NETWORK -> "Səs tanıma şəbəkə xətası verdi. İnterneti yoxlayın."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Səs tanıma serverindən cavab gecikdi."
            SpeechRecognizer.ERROR_NO_MATCH -> "Danışıq tanınmadı. Daha aydın və bir qədər yaxın danışın."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Səs tanıma xidməti məşğuldur. Bir neçə saniyə sonra yenidən sınayın."
            SpeechRecognizer.ERROR_SERVER -> "Səs tanıma serverində xəta baş verdi."
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "Səs tanıma xidməti əlaqəni kəsdi. Tətbiqi yenidən açın."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Danışıq eşidilmədi. Mikrofon düyməsini basıb yenidən danışın."
            else -> "Səs tanınmadı. Xəta kodu: $error"
        }
    }

    private fun command(raw: String) {
        addLine("Siz", raw)
        val q = raw.lowercase(Locale("az", "AZ"))
        when {
            q.contains("youtube") || q.contains("mahnı") || q.contains("musiqi") || q.contains("video") -> {
                val search = raw.replace(Regex("(?i)youtube(-da)?|aç|tap|mahnısını|mahnılarını|videonu|musiqini"), "").trim()
                openYouTube(if (search.isBlank()) "YouTube" else search)
            }
            q.contains("waze") || q.contains("marşrut") || q.contains("yol göstər") -> openWaze()
            q.contains("hava") || q.contains("temperatur") -> weather()
            q.contains("haradayam") || q.contains("mövqey") || q.contains("yerimi") -> locate()
            q.contains("yanacaq") || q.contains("benzin") -> nearby("fuel")
            q.contains("park") || q.contains("dayanacaq") -> nearby("parking")
            q.contains("restoran") || q.contains("kafe") || q.contains("yemək") -> nearby("restaurant")
            q.contains("saat") || q.contains("vaxt") -> say("Cihazın yerli vaxtı: " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
            else -> say("Bu əmr hələ əlavə edilməyib. Hava, mövqe, yanacaq, restoran, dayanacaq və YouTube əmrlərini sınayın.")
        }
    }

    private fun locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), locationRequest)
            return
        }
        try {
            val manager = getSystemService(LOCATION_SERVICE) as LocationManager
            var best: Location? = null
            for (provider in manager.getProviders(true)) {
                val candidate = manager.getLastKnownLocation(provider) ?: continue
                if (best == null || candidate.accuracy < best!!.accuracy) best = candidate
            }
            lastLocation = best
            if (best == null) say("GPS mövqeyi hələ əldə edilməyib. GPS-i aktiv edin və yenidən sınayın.")
            else {
                val age = ((System.currentTimeMillis() - best!!.time) / 60000).coerceAtLeast(0)
                val freshness = if (age > 10) "Son məlum mövqedir, $age dəqiqə əvvəl yenilənib." else "Mövqe alındı."
                say(freshness + " Koordinatlar: " + best!!.latitude + ", " + best!!.longitude)
            }
        } catch (e: SecurityException) {
            say("Mövqe icazəsi verilməyib.")
        }
    }

    private fun weather() {
        val loc = lastLocation
        if (loc == null) { say("Əvvəlcə mövqeyinizi alın.") ; return }
        status.text = "Hava məlumatı yüklənir..."
        io.execute {
            try {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=" + loc.latitude +
                    "&longitude=" + loc.longitude + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m")
                val current = JSONObject(fetch(url)).getJSONObject("current")
                val answer = "Temperatur " + current.getDouble("temperature_2m").toInt() +
                    " dərəcədir. Hiss olunan " + current.getDouble("apparent_temperature").toInt() +
                    " dərəcə, rütubət " + current.getInt("relative_humidity_2m") +
                    " faiz, külək " + current.getDouble("wind_speed_10m").toInt() + " km/saat."
                runOnUiThread { status.text = "Hava yeniləndi" }
                say(answer)
            } catch (e: Exception) {
                runOnUiThread { status.text = "Hava məlumatı alınmadı" }
                say("Hava məlumatını almaq mümkün olmadı. İnterneti yoxlayın.")
            }
        }
    }

    private fun nearby(type: String) {
        val loc = lastLocation
        if (loc == null) { say("Yaxınlıqdakı yerləri tapmaq üçün əvvəlcə mövqeyinizi alın.") ; return }
        val filter = when (type) {
            "fuel" -> "node[\"amenity\"=\"fuel\"](around:5000,LAT,LON);"
            "parking" -> "node[\"amenity\"=\"parking\"](around:5000,LAT,LON);"
            else -> "node[\"amenity\"~\"restaurant|cafe|fast_food\"](around:5000,LAT,LON);"
        }.replace("LAT", loc.latitude.toString()).replace("LON", loc.longitude.toString())
        val query = "[out:json][timeout:15];(" + filter + ");out center 12;"
        status.text = "Xəritədə axtarılır..."
        io.execute {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val json = JSONObject(fetch(URL("https://overpass-api.de/api/interpreter?data=" + encoded)))
                val elements = json.getJSONArray("elements")
                val names = ArrayList<String>()
                for (i in 0 until minOf(elements.length(), 8)) {
                    val tags = elements.getJSONObject(i).optJSONObject("tags")
                    val name = tags?.optString("name", "") ?: ""
                    if (name.isNotBlank()) names.add(name)
                }
                runOnUiThread { status.text = "Axtarış tamamlandı" }
                if (names.isEmpty()) say("Xəritədə adlandırılmış obyekt tapılmadı. Bu, həmin obyektlərin olmadığı demək deyil.")
                else {
                    val label = when (type) { "fuel" -> "Yanacaqdoldurma məntəqələri"; "parking" -> "Dayanacaqlar"; else -> "Restoran və kafelər" }
                    say(label + ": " + names.joinToString(", ") + ". Bu xəritə məlumatıdır, canlı boş yer və ya qiymət məlumatı deyil.")
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Axtarış alınmadı" }
                say("Yaxınlıqdakı obyektləri tapmaq mümkün olmadı. Sonra yenidən sınayın.")
            }
        }
    }

    private fun openWaze() {
        val loc = lastLocation
        val uri = if (loc != null) Uri.parse("https://waze.com/ul?ll=" + loc.latitude + "," + loc.longitude + "&navigate=yes")
                  else Uri.parse("https://waze.com/ul")
        openExternal(uri, "Waze")
    }

    private fun openYouTube(query: String) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        openExternal(Uri.parse("https://www.youtube.com/results?search_query=" + encoded), "YouTube")
    }

    private fun openExternal(uri: Uri, name: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
            addLine("UNI-Z AI", name + " açılır.")
        } catch (e: Exception) { say(name + " açıla bilmədi. Tətbiqin quraşdırıldığını yoxlayın.") }
    }

    private fun fetch(url: URL): String {
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 15000
        connection.setRequestProperty("User-Agent", "UNI-Z-AI-Free/2.0")
        return try { connection.inputStream.bufferedReader().use { it.readText() } }
        finally { connection.disconnect() }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (results.isNotEmpty() && results.all { it == PackageManager.PERMISSION_GRANTED }) {
            if (requestCode == audioRequest) listen()
            if (requestCode == locationRequest) locate()
        } else say("Lazımi icazə verilmədi.")
    }

    override fun onDestroy() {
        recognizer?.destroy()
        if (::tts.isInitialized) tts.shutdown()
        io.shutdownNow()
        super.onDestroy()
    }
}
