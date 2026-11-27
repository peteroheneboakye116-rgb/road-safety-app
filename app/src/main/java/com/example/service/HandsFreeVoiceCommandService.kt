package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.util.GhanaianEnglishIntentEngine
import com.example.util.GhanaianVoiceIntent
import com.example.util.MapVoiceIntentType
import com.example.util.VoiceCommandManager
import com.example.util.VoiceCommandResult
import com.example.util.VoiceLanguage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android Intent-based foreground/bound-free voice command service optimized for
 * Ghanaian English (`en-GH`) & Pidgin driving commands while keeping Android's
 * continuous microphone listening safe during TTS speech windows.
 */
class HandsFreeVoiceCommandService : Service(), RecognitionListener {

    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var restartRunnable: Runnable? = null
    private var isForegroundActive: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY

        when (action) {
            VoiceCommandServiceContract.ACTION_START_HANDS_FREE -> {
                val lang = resolveLanguage(intent.getStringExtra(VoiceCommandServiceContract.EXTRA_LANGUAGE_TAG))
                val continuous = intent.getBooleanExtra(VoiceCommandServiceContract.EXTRA_CONTINUOUS_MODE, true)

                if (!hasRecordAudioPermission()) {
                    _serviceState.value = _serviceState.value.copy(
                        isServiceRunning = false,
                        isListening = false,
                        isContinuousMode = false,
                        statusNote = "Microphone permission is required for hands-free driving voice control."
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                promoteToForeground(lang)
                _serviceState.value = _serviceState.value.copy(
                    isServiceRunning = true,
                    isContinuousMode = continuous,
                    activeLanguage = lang,
                    statusNote = "Hands-free ${lang.shortBadge} ready"
                )
                beginRecognition()
                return if (continuous) START_STICKY else START_NOT_STICKY
            }

            VoiceCommandServiceContract.ACTION_LISTEN_ONCE -> {
                val lang = resolveLanguage(
                    intent.getStringExtra(VoiceCommandServiceContract.EXTRA_LANGUAGE_TAG),
                    fallback = _serviceState.value.activeLanguage
                )
                if (!hasRecordAudioPermission()) {
                    _serviceState.value = _serviceState.value.copy(
                        isListening = false,
                        statusNote = "Microphone permission is required."
                    )
                    return START_NOT_STICKY
                }
                _serviceState.value = _serviceState.value.copy(
                    isServiceRunning = true,
                    isContinuousMode = false,
                    activeLanguage = lang,
                    statusNote = lang.listeningLabel()
                )
                beginRecognition()
                return START_NOT_STICKY
            }

            VoiceCommandServiceContract.ACTION_PROCESS_TEXT -> {
                val transcript = intent.getStringExtra(VoiceCommandServiceContract.EXTRA_TRANSCRIPT)
                    .orEmpty()
                    .trim()
                val lang = resolveLanguage(
                    intent.getStringExtra(VoiceCommandServiceContract.EXTRA_LANGUAGE_TAG),
                    fallback = _serviceState.value.activeLanguage
                )
                if (transcript.isNotBlank()) {
                    val resolved = resolveIntent(listOf(transcript), null, lang)
                    dispatchIntent(resolved)
                }
                return if (_serviceState.value.isContinuousMode && isForegroundActive) {
                    START_STICKY
                } else {
                    START_NOT_STICKY
                }
            }

            VoiceCommandServiceContract.ACTION_SET_LANGUAGE -> {
                val lang = resolveLanguage(
                    intent.getStringExtra(VoiceCommandServiceContract.EXTRA_LANGUAGE_TAG),
                    fallback = _serviceState.value.activeLanguage
                )
                _serviceState.value = _serviceState.value.copy(
                    activeLanguage = lang,
                    statusNote = "Voice language set to ${lang.displayName}"
                )
                if (isForegroundActive) {
                    updateForegroundNotification(lang)
                }
                return if (_serviceState.value.isServiceRunning) START_STICKY else START_NOT_STICKY
            }

            VoiceCommandServiceContract.ACTION_STOP_HANDS_FREE -> {
                stopHandsFreeInternal()
                return START_NOT_STICKY
            }
        }

        return START_NOT_STICKY
    }

    private fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun resolveLanguage(
        tag: String?,
        fallback: VoiceLanguage = VoiceLanguage.GHANA_ENGLISH
    ): VoiceLanguage {
        if (tag.isNullOrBlank()) return fallback
        return VoiceLanguage.values().firstOrNull {
            it.bcp47Tag.equals(tag, ignoreCase = true) || it.name.equals(tag, ignoreCase = true)
        } ?: fallback
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm?.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Hands-Free Driving Voice Control",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps Ghanaian English voice commands active while driving."
                    setShowBadge(false)
                }
                nm?.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(language: VoiceLanguage): Notification {
        ensureNotificationChannel()

        val launchAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            launchAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopServiceIntent = VoiceCommandServiceContract.buildStopIntent(this)
        val stopPendingIntent = PendingIntent.getService(
            this,
            101,
            stopServiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val currentState = _serviceState.value
        val detail = currentState.lastIntent?.intentType?.displayLabel
            ?: "Say \"Wetin dey front\", \"Pin dis place\", \"Center my car\""

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Hands-Free Voice (${language.shortBadge})")
            .setContentText(detail)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopPendingIntent
            )
            .build()
    }

    private fun promoteToForeground(language: VoiceLanguage) {
        try {
            val notification = buildNotification(language)
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
            isForegroundActive = true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to promote voice service to foreground: ${e.message}")
            isForegroundActive = false
        }
    }

    private fun updateForegroundNotification(language: VoiceLanguage) {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIFICATION_ID, buildNotification(language))
        } catch (e: Exception) {
            Log.w(TAG, "Notification update skipped: ${e.message}")
        }
    }

    private fun ensureSpeechRecognizer(): SpeechRecognizer? {
        if (speechRecognizer != null) return speechRecognizer
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.w(TAG, "On-device SpeechRecognizer unavailable; quick-text intent dispatch remains active.")
            return null
        }
        return try {
            SpeechRecognizer.createSpeechRecognizer(applicationContext).apply {
                setRecognitionListener(this@HandsFreeVoiceCommandService)
                speechRecognizer = this
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to initialize SpeechRecognizer: ${e.message}")
            null
        }
    }

    private fun beginRecognition() {
        cancelScheduledRestart()
        val state = _serviceState.value
        if (!state.isServiceRunning || !hasRecordAudioPermission()) return

        val recognizer = ensureSpeechRecognizer() ?: run {
            _serviceState.value = state.copy(
                isListening = false,
                statusNote = "${state.activeLanguage.shortBadge} intent service ready (ASR engine offline)"
            )
            return
        }

        val lang = state.activeLanguage
        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.bcp47Tag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }

        try {
            recognizer.startListening(recognizerIntent)
            _serviceState.value = _serviceState.value.copy(
                isListening = true,
                statusNote = lang.listeningLabel()
            )
        } catch (e: Exception) {
            Log.e(TAG, "SpeechRecognizer startListening failed: ${e.message}")
            _serviceState.value = _serviceState.value.copy(
                isListening = false,
                statusNote = "Mic busy — retrying hands-free listener"
            )
            scheduleContinuousRestart(delayMs = 1800L)
        }
    }

    private fun scheduleContinuousRestart(delayMs: Long = 1200L) {
        cancelScheduledRestart()
        val state = _serviceState.value
        if (!state.isServiceRunning || !state.isContinuousMode) return

        val remainingTtsGuard = (suppressRestartUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val effectiveDelay = maxOf(delayMs, remainingTtsGuard + 350L)

        val runnable = Runnable {
            if (_serviceState.value.isServiceRunning && _serviceState.value.isContinuousMode) {
                beginRecognition()
            }
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, effectiveDelay)
    }

    private fun cancelScheduledRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun resolveIntent(
        hypotheses: List<String>,
        confidenceScores: FloatArray?,
        language: VoiceLanguage
    ): GhanaianVoiceIntent {
        if (language == VoiceLanguage.GHANA_ENGLISH || language == VoiceLanguage.US_ENGLISH) {
            return GhanaianEnglishIntentEngine.classifyBestHypothesis(hypotheses, confidenceScores)
        }

        // For Twi, Ga, Ewe, Dagbani, Hausa: match localized command first, then fall back to EN-GH
        hypotheses.forEachIndexed { index, candidate ->
            val parsed = VoiceCommandManager.parseCommand(candidate)
            if (parsed !is VoiceCommandResult.Unrecognized) {
                val conf = confidenceScores?.getOrNull(index)?.takeIf { it > 0f } ?: 0.94f
                return convertLegacyResult(candidate, parsed, conf)
            }
        }
        return GhanaianEnglishIntentEngine.classifyBestHypothesis(hypotheses, confidenceScores)
    }

    private fun convertLegacyResult(
        rawTranscript: String,
        parsed: VoiceCommandResult,
        confidence: Float
    ): GhanaianVoiceIntent {
        val norm = GhanaianEnglishIntentEngine.normalizeGhanaianEnglish(rawTranscript)
        val (type, slots, spoken) = when (parsed) {
            is VoiceCommandResult.PinCurrentLocation -> Triple(
                MapVoiceIntentType.PIN_CURRENT_LOCATION,
                mapOf("title" to parsed.title),
                "Pinning ${parsed.title}."
            )
            is VoiceCommandResult.ReportHazard -> Triple(
                MapVoiceIntentType.REPORT_ROAD_HAZARD,
                mapOf(
                    "hazardType" to parsed.type,
                    "speedLimit" to parsed.speedLimit.toString(),
                    "title" to "Driver Reported ${parsed.type.lowercase().replace('_', ' ')}"
                ),
                "Reported road hazard ahead."
            )
            is VoiceCommandResult.ChangeMapLayer -> Triple(
                MapVoiceIntentType.SWITCH_MAP_LAYER,
                mapOf("layer" to parsed.layerName),
                "Switched map layer."
            )
            is VoiceCommandResult.ZoomMap -> Triple(
                if (parsed.zoomIn) MapVoiceIntentType.ZOOM_IN else MapVoiceIntentType.ZOOM_OUT,
                emptyMap(),
                if (parsed.zoomIn) "Zooming in." else "Zooming out."
            )
            is VoiceCommandResult.AnnounceHazardsAhead -> Triple(
                MapVoiceIntentType.QUERY_HAZARDS_AHEAD,
                emptyMap(),
                "Checking hazards ahead."
            )
            is VoiceCommandResult.AnnounceNextWaypoint -> Triple(
                MapVoiceIntentType.QUERY_NEXT_STOP,
                emptyMap(),
                "Checking next stop."
            )
            is VoiceCommandResult.AnnounceSpeed -> Triple(
                MapVoiceIntentType.QUERY_SPEED,
                emptyMap(),
                "Checking live speed."
            )
            is VoiceCommandResult.AnnounceCarsAhead -> Triple(
                MapVoiceIntentType.ANNOUNCE_CARS_AHEAD,
                emptyMap(),
                "Checking cars ahead."
            )
            is VoiceCommandResult.AnnounceCarsBehind -> Triple(
                MapVoiceIntentType.ANNOUNCE_CARS_BEHIND,
                emptyMap(),
                "Checking cars behind."
            )
            is VoiceCommandResult.OpenRadarDashboard -> Triple(
                MapVoiceIntentType.OPEN_RADAR,
                emptyMap(),
                "Opening radar."
            )
            is VoiceCommandResult.IdentifyRouteSigns -> Triple(
                MapVoiceIntentType.SCAN_ROUTE_SIGNS,
                emptyMap(),
                "Scanning road safety signs on route."
            )
            is VoiceCommandResult.CacheCurrentRegionOffline -> Triple(
                MapVoiceIntentType.CACHE_REGION_OFFLINE,
                emptyMap(),
                "Caching map region offline."
            )
            is VoiceCommandResult.CheckOvertakeSafety -> Triple(
                MapVoiceIntentType.CHECK_OVERTAKE_SAFETY,
                emptyMap(),
                "Checking overtaking clearance."
            )
            is VoiceCommandResult.TriggerExportGpx -> Triple(
                MapVoiceIntentType.EXPORT_ROUTE,
                emptyMap(),
                "Opening GPX export."
            )
            is VoiceCommandResult.ActionExecuted -> when (parsed.commandType) {
                "MUTE" -> Triple(MapVoiceIntentType.MUTE_VOICE, emptyMap(), parsed.feedbackSpoken)
                "UNMUTE" -> Triple(MapVoiceIntentType.UNMUTE_VOICE, emptyMap(), parsed.feedbackSpoken)
                else -> Triple(MapVoiceIntentType.UNKNOWN, emptyMap(), parsed.feedbackSpoken)
            }
            is VoiceCommandResult.AskAiAssistant -> Triple(
                MapVoiceIntentType.ASK_AI_ASSISTANT,
                mapOf("query" to parsed.query),
                "Asking AI Co-Pilot."
            )
            is VoiceCommandResult.TransmitRadioMessage -> Triple(
                MapVoiceIntentType.ASK_AI_ASSISTANT,
                mapOf("query" to rawTranscript),
                parsed.message
            )
            is VoiceCommandResult.Unrecognized -> Triple(
                MapVoiceIntentType.UNKNOWN,
                emptyMap(),
                parsed.rawText
            )
        }

        return GhanaianVoiceIntent(
            intentType = type,
            confidence = confidence.coerceIn(0f, 1f),
            rawTranscript = rawTranscript,
            normalizedTranscript = norm,
            slots = slots,
            spokenConfirmation = spoken
        )
    }

    private fun dispatchIntent(intent: GhanaianVoiceIntent) {
        val current = _serviceState.value
        val updatedCount = if (intent.isActionable) current.commandsExecutedCount + 1 else current.commandsExecutedCount
        _serviceState.value = current.copy(
            lastTranscript = intent.rawTranscript,
            lastIntent = intent,
            commandsExecutedCount = updatedCount,
            statusNote = if (intent.isActionable) {
                "Executed: ${intent.intentType.displayLabel}"
            } else {
                "Heard: \"${intent.rawTranscript}\""
            }
        )

        if (isForegroundActive) {
            updateForegroundNotification(current.activeLanguage)
        }

        // Dispatch scoped Android Broadcast Intent for App Receivers
        val broadcastIntent = GhanaianEnglishIntentEngine.toBroadcastIntent(
            action = VoiceCommandServiceContract.ACTION_MAP_VOICE_INTENT,
            packageName = packageName,
            voiceIntent = intent
        )
        sendBroadcast(broadcastIntent)

        // Emit on in-process SharedFlow for immediate reactive handling
        _intentEvents.tryEmit(intent)

        if (intent.intentType == MapVoiceIntentType.STOP_HANDS_FREE) {
            stopHandsFreeInternal()
        }
    }

    private fun stopHandsFreeInternal() {
        cancelScheduledRestart()
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (e: Exception) {
            Log.d(TAG, "Stop listening cleanup: ${e.message}")
        }
        if (isForegroundActive) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundActive = false
        }
        _serviceState.value = _serviceState.value.copy(
            isServiceRunning = false,
            isListening = false,
            isContinuousMode = false,
            audioRms = 0f,
            statusNote = "Hands-free voice paused"
        )
        stopSelf()
    }

    // --- RecognitionListener ---

    override fun onReadyForSpeech(params: Bundle?) {
        _serviceState.value = _serviceState.value.copy(
            isListening = true,
            statusNote = _serviceState.value.activeLanguage.listeningLabel()
        )
    }

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(rmsdB: Float) {
        _serviceState.value = _serviceState.value.copy(audioRms = rmsdB.coerceIn(0f, 10f))
    }

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {
        _serviceState.value = _serviceState.value.copy(isListening = false, audioRms = 0f)
    }

    override fun onError(error: Int) {
        val state = _serviceState.value
        _serviceState.value = state.copy(isListening = false, audioRms = 0f)

        if (!state.isServiceRunning) return

        val shouldRetry = error == SpeechRecognizer.ERROR_NO_MATCH ||
            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
            error == SpeechRecognizer.ERROR_CLIENT

        if (state.isContinuousMode && shouldRetry) {
            scheduleContinuousRestart(delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1800L else 1100L)
        } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            stopHandsFreeInternal()
        }
    }

    override fun onResults(results: Bundle?) {
        val state = _serviceState.value
        _serviceState.value = state.copy(isListening = false, audioRms = 0f)

        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
        if (matches.isNotEmpty()) {
            val intent = resolveIntent(matches, scores, state.activeLanguage)
            dispatchIntent(intent)
        }

        if (_serviceState.value.isServiceRunning && _serviceState.value.isContinuousMode) {
            scheduleContinuousRestart(delayMs = 1500L)
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!partial.isNullOrBlank()) {
            _serviceState.value = _serviceState.value.copy(lastTranscript = partial)
        }
    }

    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onDestroy() {
        cancelScheduledRestart()
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        isForegroundActive = false
        _serviceState.value = _serviceState.value.copy(
            isServiceRunning = false,
            isListening = false,
            isContinuousMode = false,
            audioRms = 0f
        )
        super.onDestroy()
    }

    companion object {
        private const val TAG = "HandsFreeVoiceService"
        private const val CHANNEL_ID = "hands_free_voice_channel"
        private const val NOTIFICATION_ID = 4109

        private val _serviceState = MutableStateFlow(HandsFreeServiceState())
        val serviceState: StateFlow<HandsFreeServiceState> = _serviceState.asStateFlow()

        private val _intentEvents = MutableSharedFlow<GhanaianVoiceIntent>(
            replay = 0,
            extraBufferCapacity = 16
        )
        val intentEvents: SharedFlow<GhanaianVoiceIntent> = _intentEvents.asSharedFlow()

        @Volatile
        private var suppressRestartUntilMs: Long = 0L

        /**
         * Delays continuous microphone restart briefly while the vehicle speaks an alert
         * so the speech recognizer does not transcribe its own TTS output.
         */
        fun notifySpeechOutputWindow(durationMs: Long = 2200L) {
            val target = System.currentTimeMillis() + durationMs.coerceIn(600L, 6500L)
            if (target > suppressRestartUntilMs) {
                suppressRestartUntilMs = target
            }
        }
    }
}
