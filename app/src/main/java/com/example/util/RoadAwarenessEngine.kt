package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.model.RoadFurnitureHazard
import com.example.ui.map.MapProjection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ActiveHazardAlert(
    val hazard: RoadFurnitureHazard,
    val distanceMeters: Int,
    val isImminent: Boolean // True if < 100 meters
)

class RoadAwarenessEngine(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isTtsReady = false

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _voiceLanguage = MutableStateFlow(VoiceLanguage.TWI)
    val voiceLanguage: StateFlow<VoiceLanguage> = _voiceLanguage.asStateFlow()

    private val _activeAlert = MutableStateFlow<ActiveHazardAlert?>(null)
    val activeAlert: StateFlow<ActiveHazardAlert?> = _activeAlert.asStateFlow()

    private val _lastSpokenMessage = MutableStateFlow<String?>(null)
    val lastSpokenMessage: StateFlow<String?> = _lastSpokenMessage.asStateFlow()

    // Cooldown map: hazardId -> timestamp last announced
    private val announcedCooldown = ConcurrentHashMap<String, Long>()
    private val COOLDOWN_MS = 60_000L // 1 minute per hazard

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            applyTtsLocale(_voiceLanguage.value)
            tts?.setSpeechRate(1.0f)
            tts?.setPitch(1.0f)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {}
                override fun onError(utteranceId: String?) {
                    Log.w("RoadAwareness", "TTS error on utterance: $utteranceId")
                }
            })
            isTtsReady = true
        } else {
            Log.e("RoadAwareness", "TextToSpeech initialization failed.")
        }
    }

    fun setVoiceLanguage(language: VoiceLanguage) {
        _voiceLanguage.value = language
        if (isTtsReady) {
            applyTtsLocale(language)
        }
    }

    private fun applyTtsLocale(language: VoiceLanguage) {
        val engine = tts ?: return
        val candidates = listOf(
            language.locale,
            Locale("en", "GH"),
            Locale.UK,
            Locale.US
        )
        for (candidate in candidates) {
            val availability = engine.isLanguageAvailable(candidate)
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = candidate
                return
            }
        }
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        if (muted) {
            tts?.stop()
        }
    }

    fun speak(text: String, flush: Boolean = false) {
        _lastSpokenMessage.value = text
        if (_isMuted.value || !isTtsReady) return
        val queueMode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, queueMode, null, "trailpin_alert_${System.currentTimeMillis()}")
    }

    /**
     * Evaluates hazards against vehicle position and speed.
     * Returns nearest hazard ahead and triggers localized voice alert if within range.
     */
    fun evaluateVehiclePosition(
        vehLat: Double,
        vehLng: Double,
        currentSpeedKmh: Int,
        hazards: List<RoadFurnitureHazard>
    ): ActiveHazardAlert? {
        return evaluateRouteAndProximity(
            vehLat = vehLat,
            vehLng = vehLng,
            currentSpeedKmh = currentSpeedKmh,
            hazards = hazards,
            waypoints = emptyList(),
            speakFallbackOnArrival = true
        ).first
    }

    /**
     * Evaluates hazards against live vehicle GPS and active route waypoints.
     * Returns (closestAlert, isNewlyReachedSign) so the AI voice engine can identify
     * any road safety sign as soon as the user's routing reaches it.
     */
    fun evaluateRouteAndProximity(
        vehLat: Double,
        vehLng: Double,
        currentSpeedKmh: Int,
        hazards: List<RoadFurnitureHazard>,
        waypoints: List<com.example.data.model.Waypoint> = emptyList(),
        speakFallbackOnArrival: Boolean = false
    ): Pair<ActiveHazardAlert?, Boolean> {
        val now = System.currentTimeMillis()
        var closestAlert: ActiveHazardAlert? = null
        var minDistance = Double.MAX_VALUE
        var newlyReached = false

        for (hazard in hazards) {
            val distKm = MapProjection.calculateDistanceKm(vehLat, vehLng, hazard.latitude, hazard.longitude)
            val distMeters = (distKm * 1000.0).toInt()
            val onCorridor = waypoints.isEmpty() || waypoints.any { wp ->
                MapProjection.calculateDistanceKm(wp.latitude, wp.longitude, hazard.latitude, hazard.longitude) * 1000.0 <= 5000.0
            }
            val effectiveThreshold = if (onCorridor) {
                (hazard.warningDistanceMeters + 120).coerceAtLeast(300)
            } else {
                hazard.warningDistanceMeters
            }

            if (distMeters <= effectiveThreshold && distMeters < minDistance) {
                minDistance = distMeters.toDouble()
                val isImminent = distMeters <= 100 || (currentSpeedKmh > hazard.speedLimitKmh && distMeters <= 200)
                closestAlert = ActiveHazardAlert(hazard, distMeters, isImminent)

                val lastAnnounced = announcedCooldown[hazard.id] ?: 0L
                if (now - lastAnnounced > COOLDOWN_MS) {
                    announcedCooldown[hazard.id] = now
                    newlyReached = true
                    if (speakFallbackOnArrival) {
                        val message = GhanaianVoiceStrings.hazardWarning(_voiceLanguage.value, hazard, distMeters)
                        speak(message, flush = isImminent)
                    }
                }
            }
        }

        _activeAlert.value = closestAlert
        return Pair(closestAlert, newlyReached)
    }

    /**
     * Finds all road safety signs situated along or near an active route's waypoints.
     */
    fun findRouteCorridorHazards(
        waypoints: List<com.example.data.model.Waypoint>,
        hazards: List<RoadFurnitureHazard>,
        userLat: Double,
        userLng: Double,
        corridorMeters: Double = 5000.0
    ): List<RouteSafetySignMatch> {
        return hazards.mapNotNull { hazard ->
            val userDistMeters = (MapProjection.calculateDistanceKm(
                userLat, userLng, hazard.latitude, hazard.longitude
            ) * 1000.0).toInt()

            if (waypoints.isEmpty()) {
                if (userDistMeters <= corridorMeters) {
                    RouteSafetySignMatch(
                        hazard = hazard,
                        distanceToUserMeters = userDistMeters,
                        nearestWaypointName = null,
                        isOnRouteCorridor = true
                    )
                } else null
            } else {
                var bestWpName: String? = null
                var bestWpDist = Double.MAX_VALUE
                for (wp in waypoints) {
                    val d = MapProjection.calculateDistanceKm(wp.latitude, wp.longitude, hazard.latitude, hazard.longitude) * 1000.0
                    if (d < bestWpDist) {
                        bestWpDist = d
                        bestWpName = wp.name
                    }
                }
                if (bestWpDist <= corridorMeters || userDistMeters <= corridorMeters) {
                    RouteSafetySignMatch(
                        hazard = hazard,
                        distanceToUserMeters = userDistMeters,
                        nearestWaypointName = bestWpName,
                        isOnRouteCorridor = bestWpDist <= corridorMeters
                    )
                } else null
            }
        }.sortedBy { it.distanceToUserMeters }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

data class RouteSafetySignMatch(
    val hazard: RoadFurnitureHazard,
    val distanceToUserMeters: Int,
    val nearestWaypointName: String?,
    val isOnRouteCorridor: Boolean
)
