package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.RoadFurnitureType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class VoiceCommandResult {
    data class ActionExecuted(val feedbackSpoken: String, val commandType: String) : VoiceCommandResult()
    data class ReportHazard(val type: String, val speedLimit: Int = 0) : VoiceCommandResult()
    data class PinCurrentLocation(val title: String) : VoiceCommandResult()
    object TriggerExportGpx : VoiceCommandResult()
    data class ChangeMapLayer(val layerName: String) : VoiceCommandResult()
    data class ZoomMap(val zoomIn: Boolean) : VoiceCommandResult()
    object AnnounceNextWaypoint : VoiceCommandResult()
    object AnnounceHazardsAhead : VoiceCommandResult()
    object AnnounceSpeed : VoiceCommandResult()
    object AnnounceCarsAhead : VoiceCommandResult()
    object AnnounceCarsBehind : VoiceCommandResult()
    object OpenRadarDashboard : VoiceCommandResult()
    object IdentifyRouteSigns : VoiceCommandResult()
    object CacheCurrentRegionOffline : VoiceCommandResult()
    object CheckOvertakeSafety : VoiceCommandResult()
    data class TransmitRadioMessage(val message: String) : VoiceCommandResult()
    data class AskAiAssistant(val query: String) : VoiceCommandResult()
    data class Unrecognized(val rawText: String) : VoiceCommandResult()
}

class VoiceCommandManager(
    private val context: Context,
    private val awarenessEngine: RoadAwarenessEngine
) : RecognitionListener {

    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _audioRms = MutableStateFlow(0f)
    val audioRms: StateFlow<Float> = _audioRms.asStateFlow()

    private val _lastTranscript = MutableStateFlow<String?>(null)
    val lastTranscript: StateFlow<String?> = _lastTranscript.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(VoiceLanguage.TWI)
    val selectedLanguage: StateFlow<VoiceLanguage> = _selectedLanguage.asStateFlow()

    var onCommandParsed: ((VoiceCommandResult) -> Unit)? = null

    init {
        initRecognizer()
    }

    private fun initRecognizer() {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(this@VoiceCommandManager)
            }
        } else {
            Log.w("VoiceCommand", "Speech recognition not available on device.")
        }
    }

    fun setVoiceLanguage(language: VoiceLanguage) {
        _selectedLanguage.value = language
        awarenessEngine.setVoiceLanguage(language)
    }

    fun startListening() {
        if (_isListening.value) return
        val lang = _selectedLanguage.value
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            speechRecognizer?.startListening(intent)
            _isListening.value = true
        } catch (e: Exception) {
            Log.e("VoiceCommand", "Failed to start listening: ${e.message}")
            _isListening.value = false
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            Log.e("VoiceCommand", "Failed to stop listening: ${e.message}")
        }
        _isListening.value = false
    }

    // --- RECOGNITION LISTENER ---

    override fun onReadyForSpeech(params: Bundle?) {
        _isListening.value = true
    }

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(rmsdB: Float) {
        _audioRms.value = rmsdB.coerceIn(0f, 10f)
    }

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {
        _isListening.value = false
    }

    override fun onError(error: Int) {
        _isListening.value = false
        Log.d("VoiceCommand", "Speech recognizer error code: $error")
    }

    override fun onResults(results: Bundle?) {
        _isListening.value = false
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
        if (matches.isEmpty()) return

        // Try each speech recognition hypothesis to maximize Ghanaian phrase matching
        var matchedResult: VoiceCommandResult? = null
        var matchedText = matches.first()
        for (candidate in matches) {
            val parsed = parseCommand(candidate)
            if (parsed !is VoiceCommandResult.Unrecognized) {
                matchedResult = parsed
                matchedText = candidate
                break
            }
        }

        _lastTranscript.value = matchedText
        dispatchParsedResult(matchedText, matchedResult ?: VoiceCommandResult.Unrecognized(matchedText))
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        matches?.firstOrNull()?.let {
            _lastTranscript.value = it
        }
    }

    override fun onEvent(eventType: Int, params: Bundle?) {}

    /**
     * Parses driver natural language phrases (Ghanaian languages + English) into actions.
     */
    fun processVoiceText(text: String) {
        _lastTranscript.value = text
        val result = parseCommand(text)
        dispatchParsedResult(text, result)
    }

    private fun dispatchParsedResult(rawText: String, result: VoiceCommandResult) {
        val lang = _selectedLanguage.value
        when (result) {
            is VoiceCommandResult.ReportHazard -> {
                val spoken = when (result.type) {
                    "SPEED_RAMP" -> GhanaianVoiceStrings.hazardWarning(
                        lang,
                        com.example.data.model.RoadFurnitureHazard(
                            type = RoadFurnitureType.SPEED_RAMP,
                            title = "Speed Ramp"
                        ),
                        0
                    )
                    "ZEBRA_CROSSING" -> GhanaianVoiceStrings.hazardWarning(
                        lang,
                        com.example.data.model.RoadFurnitureHazard(
                            type = RoadFurnitureType.ZEBRA_CROSSING,
                            title = "Zebra Crossing"
                        ),
                        0
                    )
                    "SPEED_LIMIT" -> "Reporting speed limit zone: ${result.speedLimit} km/h."
                    else -> "Reporting ${result.type.lowercase().replace('_', ' ')} alert."
                }
                awarenessEngine.speak(spoken)
                onCommandParsed?.invoke(result)
            }
            is VoiceCommandResult.PinCurrentLocation -> {
                awarenessEngine.speak(GhanaianVoiceStrings.pinSaved(lang, result.title))
                onCommandParsed?.invoke(result)
            }
            is VoiceCommandResult.TriggerExportGpx -> {
                awarenessEngine.speak("Opening route export for your GPS device.")
                onCommandParsed?.invoke(result)
            }
            is VoiceCommandResult.ChangeMapLayer -> {
                val label = when (result.layerName) {
                    "SATELLITE_LIVE" -> "Satellite Live"
                    "TOPOGRAPHIC" -> "Topo Terrain"
                    "SATELLITE_DARK" -> "Dark Night Nav"
                    else -> "Outdoors"
                }
                awarenessEngine.speak("Switched to $label map.")
                onCommandParsed?.invoke(result)
            }
            is VoiceCommandResult.ActionExecuted -> {
                if (result.commandType == "MUTE") {
                    awarenessEngine.setMuted(true)
                } else if (result.commandType == "UNMUTE") {
                    awarenessEngine.setMuted(false)
                    awarenessEngine.speak(GhanaianVoiceStrings.languageSwitched(lang))
                }
                onCommandParsed?.invoke(result)
            }
            is VoiceCommandResult.Unrecognized -> {
                // Delegate natural language commands & "identify everything" queries to Gemini AI in TrailViewModel
                onCommandParsed?.invoke(result)
            }
            else -> {
                onCommandParsed?.invoke(result)
            }
        }
    }

    fun destroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    companion object {
        /**
         * Pure multilingual command parser supporting English, Ghanaian Pidgin,
         * Twi (Akan), Ga, Ewe, Dagbani, and Hausa voice commands.
         */
        fun parseCommand(text: String): VoiceCommandResult {
            val norm = normalizeGhanaianText(text)
            val lower = text.lowercase().trim()

            return when {
                // 0a. Identify Road Safety Signs on Route / Map (must precede generic "ahead" / "road")
                norm.containsAny(
                    "identify road sign", "identify road safety sign", "identify signs",
                    "scan route signs", "route signs", "road safety signs",
                    "what signs are on", "kyere kwan so ahyensode"
                ) -> VoiceCommandResult.IdentifyRouteSigns

                // 0b. Explicit AI App Identification / Natural Command (must precede generic "radar" / "ahead" / "pin")
                norm.containsAny(
                    "identify everything", "what is on this screen", "explain this app",
                    "help me", "ai command", "ask ai", "tell me everything", "identify all"
                ) -> VoiceCommandResult.AskAiAssistant(text)

                // 0c. Cache Current Map Region Offline
                norm.containsAny(
                    "cache region", "cache this region", "cache map region",
                    "cache this map region", "cache area", "download map",
                    "download region", "save map offline", "offline region"
                ) -> VoiceCommandResult.CacheCurrentRegionOffline

                // 0d. Overtaking Safety & Traffic Ahead/Behind Check
                norm.containsAny(
                    "overtake", "can i pass", "safe to pass", "overtaking",
                    "clash", "check traffic", "avoid traffic"
                ) -> VoiceCommandResult.CheckOvertakeSafety

                // 1. Cars Ahead (English + Pidgin + Twi + Ga + Ewe + Dagbani + Hausa)
                norm.containsAny(
                    "cars ahead", "who is ahead", "car ahead", "traffic ahead",
                    "car dey front", "wetin car dey front",
                    "kaa wo anim", "kaa a ewo anim", "lore wo anim", "ka wo anim",
                    "tsone ye hie", "tsone ni ye hie",
                    "vu le ngogbe", "u le ngogbe",
                    "loori be tooni",
                    "mota a gaba", "mota ke gaba"
                ) -> VoiceCommandResult.AnnounceCarsAhead

                // 2. Cars Behind
                norm.containsAny(
                    "cars behind", "who is behind", "car behind", "traffic behind", "rear traffic",
                    "car dey back", "who dey back",
                    "kaa wo akyi", "kaa a ewo akyi", "lore wo akyi", "kaa akyi",
                    "tsone ye see", "tsone ni ye see",
                    "vu le megbe", "u le megbe",
                    "loori be nyaana", "loori be nyaanga",
                    "mota a baya"
                ) -> VoiceCommandResult.AnnounceCarsBehind

                // 3. Open Radar / Convoy Dashboard
                norm.containsAny(
                    "open radar", "show radar", "convoy radar", "make i see radar",
                    "bue radar", "kyere radar", "hwe radar",
                    "gbele radar",
                    "vu radar", "fia radar",
                    "yoo radar",
                    "bude radar",
                    "radar"
                ) -> VoiceCommandResult.OpenRadarDashboard

                // 4. Transmit Radio / Broadcast Dispatch
                norm.startsWith("transmit") || norm.startsWith("broadcast") || norm.startsWith("radio") ||
                    norm.startsWith("ka kyere afoforo") || norm.startsWith("bo dawuro") ||
                    norm.startsWith("gblo na amewo") -> {
                    val dispatch = lower
                        .replace(Regex("^(transmit|broadcast|radio|ka kyerɛ afoforo|bɔ dawuro|gblɔ na amewo)\\s*"), "")
                        .trim()
                    val payload = if (dispatch.isBlank()) "Caution: Traffic slowing down ahead" else dispatch
                    VoiceCommandResult.TransmitRadioMessage(payload)
                }

                // 5. Report Speed Ramp / Bump (MUST come before generic "ahead" check)
                norm.containsAny(
                    "report speed ramp", "report speed bump", "add speed ramp", "speed ramp here",
                    "speed ramp dey here", "speed ramp wo ha", "bo speed ramp", "kwan siw",
                    "speed ramp ye bie", "modzi kpo", "speed ramp be kpe", "speed ramp a nan"
                ) -> VoiceCommandResult.ReportHazard("SPEED_RAMP")

                // 6. Report Zebra Crossing
                norm.containsAny(
                    "report zebra", "report crossing", "pedestrian crossing", "zebra crossing here",
                    "zebra crossing dey", "zebra crossing wo ha", "nnipa twam", "nipa twam", "ntwambea",
                    "gbomei afo mli", "amewo tso mo", "wurin ketarewa"
                ) -> VoiceCommandResult.ReportHazard("ZEBRA_CROSSING")

                // 7. Report Speed Limit with explicit value
                norm.containsAny("report speed limit", "mmra ntem") ||
                    (norm.contains("speed limit") && norm.containsAny("20", "30", "40", "50", "60", "80", "100")) -> {
                    val limit = when {
                        norm.contains("20") -> 20
                        norm.contains("30") -> 30
                        norm.contains("40") -> 40
                        norm.contains("50") -> 50
                        norm.contains("60") -> 60
                        norm.contains("80") -> 80
                        norm.contains("100") -> 100
                        else -> 50
                    }
                    VoiceCommandResult.ReportHazard("SPEED_LIMIT", limit)
                }

                // 8. Report Sharp Curve
                norm.containsAny(
                    "report curve", "sharp bend", "hairpin",
                    "kwan konton", "konton", "kwan kyea", "mo gologolo"
                ) -> VoiceCommandResult.ReportHazard("SHARP_CURVE")

                // 9. Pin Current Location (English + Pidgin + Twi + Ga + Ewe + Dagbani + Hausa)
                norm.containsAny(
                    "pin", "drop pin", "save spot", "pin dis place", "save dis spot",
                    "bo pin", "sie ha", "hye ha nsow", "fa ha to ho", "gyina ha",
                    "ke he nee", "shi pin",
                    "dzra afisia", "da dzesisi", "tso pin",
                    "gbaagi kpe", "zanmi kpe",
                    "ajiye nan", "sa pin"
                ) -> {
                    val title = when {
                        norm.containsAny("view", "feefee", "ani", "scenic") -> "Scenic Viewpoint"
                        norm.containsAny("camp", "nsra") -> "Campsite"
                        norm.containsAny("food", "cafe", "aduan", "nni", "abinci") -> "Food Stop"
                        else -> "Pinned Spot"
                    }
                    VoiceCommandResult.PinCurrentLocation(title)
                }

                // 10. Hazard & Road Awareness Queries ("What's ahead?")
                norm.containsAny(
                    "ahead", "hazard", "awareness", "what s next", "whats next", "road furniture",
                    "wetin dey front",
                    "den na ewo anim", "eben na ewo anim", "anim ho ye den", "bo me koko", "asem ben", "anim",
                    "meni yo hie", "hie le",
                    "nuka le ngogbe", "afoku le ngogbe", "ngogbe",
                    "bo n be tooni", "bo nbe tooni", "tooni",
                    "me ke gaba", "hatari a gaba"
                ) -> VoiceCommandResult.AnnounceHazardsAhead

                // 11. Waypoint & Next Stop Queries
                norm.containsAny(
                    "next stop", "next waypoint", "how far", "directions",
                    "baabi a yereko", "yereko he", "ahenda",
                    "he ni woyaa",
                    "afika mieyina", "afika miyina",
                    "ya ka ti chani",
                    "inda za mu"
                ) -> VoiceCommandResult.AnnounceNextWaypoint

                // 12. Current Speed & Speed Limit Queries
                norm.containsAny(
                    "current speed", "how fast", "my speed", "speed limit",
                    "me ko ntem sen", "ntem sen", "speed sen", "ko bokoo",
                    "miyaa oya", "oya sen",
                    "aleke mele du dzi", "dudidi",
                    "chandi yoli", "ninsim",
                    "gudu nawa"
                ) -> VoiceCommandResult.AnnounceSpeed

                // 13. Export GPX
                norm.containsAny(
                    "export", "gpx", "garmin",
                    "fa kwan no ko", "fa ko gps", "ke gbe le ya"
                ) -> VoiceCommandResult.TriggerExportGpx

                // 14. Map Layer Controls
                norm.containsAny("satellite", "aerial", "live image", "earth", "soro mfoni") ->
                    VoiceCommandResult.ChangeMapLayer("SATELLITE_LIVE")
                norm.containsAny("topo", "terrain", "asase", "bepo", "anyigba") ->
                    VoiceCommandResult.ChangeMapLayer("TOPOGRAPHIC")
                norm.containsAny("dark", "night", "anadwo", "sum", "za") ->
                    VoiceCommandResult.ChangeMapLayer("SATELLITE_DARK")
                norm.containsAny("outdoor", "day", "awia") ->
                    VoiceCommandResult.ChangeMapLayer("OUTDOORS")

                // 15. Map Zoom
                norm.containsAny("zoom in", "ye no kese", "ben ha", "feemo le agbo", "na woalolo") ->
                    VoiceCommandResult.ZoomMap(true)
                norm.containsAny("zoom out", "twe ko akyi", "ye no ketewa", "feemo le bibioo", "de edzi kpoto") ->
                    VoiceCommandResult.ZoomMap(false)

                // 16. Mute / Unmute
                norm.containsAny("unmute", "voice on", "kasa bio", "bue nne", "ka bio", "wie ekonn", "fo nu", "yelimi", "yi magana") ->
                    VoiceCommandResult.ActionExecuted("Voice alerts enabled", "UNMUTE")
                norm.containsAny("mute", "ye komm", "gyae kasa", "feemo dio", "zi kpi", "maali zaa", "yi shiru") ->
                    VoiceCommandResult.ActionExecuted("Voice alerts muted", "MUTE")

                else -> VoiceCommandResult.Unrecognized(text)
            }
        }

        private fun String.containsAny(vararg needles: String): Boolean {
            return needles.any { this.contains(it) }
        }
    }
}
