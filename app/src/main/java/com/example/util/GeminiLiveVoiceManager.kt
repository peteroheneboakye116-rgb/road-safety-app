package com.example.util

import android.util.Log
import com.example.data.model.RoadFurnitureHazard
import com.google.firebase.Firebase
import com.google.firebase.ai.LiveGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

private const val TAG = "GeminiLiveVoiceManager"
const val GEMINI_LIVE_MODEL_NAME = "gemini-3.8-live"

enum class GeminiLiveVoice(val apiName: String, val label: String) {
    AOEDE("AOEDE", "Aoede"),
    CHARON("CHARON", "Charon"),
    FENRIR("FENRIR", "Fenrir"),
    KORE("KORE", "Kore"),
    PUCK("PUCK", "Puck")
}

enum class LiveSpeaker {
    USER,
    MODEL,
    SYSTEM
}

data class LiveTranscriptTurn(
    val id: String = UUID.randomUUID().toString(),
    val speaker: LiveSpeaker,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface LiveConnectionState {
    data object Disconnected : LiveConnectionState
    data object Connecting : LiveConnectionState
    data object Connected : LiveConnectionState
    data class Error(val message: String) : LiveConnectionState
}

data class LiveVoiceUiState(
    val modelName: String = GEMINI_LIVE_MODEL_NAME,
    val connectionState: LiveConnectionState = LiveConnectionState.Disconnected,
    val selectedVoice: GeminiLiveVoice = GeminiLiveVoice.AOEDE,
    val interruptionsEnabled: Boolean = true,
    val turns: List<LiveTranscriptTurn> = emptyList(),
    val isSendingText: Boolean = false
)

/**
 * Callback interface enabling Gemini 3.8 Live voice tools to command & inspect
 * every screen, map layer, route, pin, Room favorite, offline cache, and road safety sign.
 */
interface LiveAppToolExecutor {
    fun getFullAppStateJson(): Map<String, String>
    fun navigateToScreen(tabName: String): Map<String, String>
    fun switchMapControl(layerName: String?, zoomAction: String?, centerOnUser: Boolean, toggleEngine: Boolean): Map<String, String>
    fun identifyRoadSignsOnRoute(): Map<String, String>
    fun pinOrReportRoadSign(mode: String, title: String, signType: String?, speedLimitKmh: Int?): Map<String, String>
    fun controlRoutingAndCoPilot(command: String, itineraryQuery: String?): Map<String, String>
    fun switchVoiceLanguage(languageCode: String): Map<String, String>
}

/**
 * Manages real-time bidirectional audio conversations with Gemini Live API (`gemini-3.8-live`)
 * via Firebase AI Logic (`Firebase.ai.liveModel(...)`), including live function calling
 * to control the entire Road Safety App and identify road safety signs along the route.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiLiveVoiceManager(
    private val toolExecutor: LiveAppToolExecutor? = null
) {

    private val _state = MutableStateFlow(LiveVoiceUiState())
    val state: StateFlow<LiveVoiceUiState> = _state.asStateFlow()

    private val appControlTools: List<Tool> by lazy {
        listOf(
            Tool.functionDeclarations(
                listOf(
                    FunctionDeclaration(
                        name = "get_full_app_state",
                        description = "Inspects and identifies everything currently in Road Safety App: active tab, map layer, live GPS coordinates, speed, active route waypoints, all road safety signs on the map, pins, Room favorites, offline cached routes/tiles, and nearby radar traffic.",
                        parameters = emptyMap()
                    ),
                    FunctionDeclaration(
                        name = "navigate_to_screen",
                        description = "Switches the active screen/tab in Road Safety App.",
                        parameters = mapOf(
                            "screen" to Schema.enumeration(
                                values = listOf("MAP", "RADAR", "PINS", "TRIPS", "FRIENDS"),
                                description = "Target tab to open: MAP, RADAR, PINS, TRIPS, or FRIENDS."
                            )
                        )
                    ),
                    FunctionDeclaration(
                        name = "switch_map_control",
                        description = "Controls the map view: switches map style (SATELLITE_LIVE, SATELLITE_DARK, TOPOGRAPHIC, OUTDOORS), zooms in/out, centers on user GPS, or toggles Google Maps SDK vs Offline OSM Tiles.",
                        parameters = mapOf(
                            "layer" to Schema.string("Optional map layer: SATELLITE_LIVE, SATELLITE_DARK, TOPOGRAPHIC, or OUTDOORS."),
                            "zoom" to Schema.string("Optional zoom command: IN or OUT."),
                            "center_on_user" to Schema.boolean("Set true to center the map on user live GPS."),
                            "toggle_engine" to Schema.boolean("Set true to toggle between Google Maps SDK and Offline Tiles.")
                        )
                    ),
                    FunctionDeclaration(
                        name = "identify_road_signs_on_route",
                        description = "Identifies all road safety signs on the map that lie along the user's active route or near their current GPS position, including type, speed limit, distance, and safety warning.",
                        parameters = emptyMap()
                    ),
                    FunctionDeclaration(
                        name = "pin_location_or_report_sign",
                        description = "Drops a favorite pin at current GPS location or reports a new road safety sign on the map.",
                        parameters = mapOf(
                            "mode" to Schema.enumeration(
                                values = listOf("PIN_SPOT", "REPORT_SIGN"),
                                description = "PIN_SPOT to save current location to Room database, or REPORT_SIGN to place a road safety sign."
                            ),
                            "title" to Schema.string("Title for the pin or road sign."),
                            "sign_type" to Schema.string("Optional sign type for REPORT_SIGN: SPEED_RAMP, ZEBRA_CROSSING, SPEED_LIMIT, SHARP_CURVE, SCHOOL_ZONE, STEEP_GRADE, TRAFFIC_LIGHT, ROAD_WORK."),
                            "speed_limit_kmh" to Schema.integer("Optional speed limit in km/h.")
                        )
                    ),
                    FunctionDeclaration(
                        name = "control_routing_and_copilot",
                        description = "Starts or stops simulated route navigation, toggles Driver Co-Pilot HUD, selects a road trip itinerary, saves active route or current map region offline, or opens GPX export.",
                        parameters = mapOf(
                            "command" to Schema.enumeration(
                                values = listOf(
                                    "START_ROUTING",
                                    "STOP_ROUTING",
                                    "ENABLE_COPILOT",
                                    "DISABLE_COPILOT",
                                    "SELECT_ROUTE",
                                    "CACHE_OFFLINE",
                                    "CACHE_REGION",
                                    "EXPORT_GPX"
                                ),
                                description = "Routing or Co-Pilot command to run."
                            ),
                            "route_query" to Schema.string("Optional route name when command is SELECT_ROUTE or region name when command is CACHE_REGION.")
                        )
                    ),
                    FunctionDeclaration(
                        name = "set_voice_language",
                        description = "Switches the app's Ghanaian or English voice control language.",
                        parameters = mapOf(
                            "language" to Schema.enumeration(
                                values = listOf("TWI", "GHANA_ENGLISH", "GA", "EWE", "DAGBANI", "HAUSA", "US_ENGLISH"),
                                description = "Language code to activate."
                            )
                        )
                    )
                )
            )
        )
    }

    private val defaultLiveModel: LiveGenerativeModel by lazy {
        buildLiveModel(
            voice = _state.value.selectedVoice,
            systemPrompt = DEFAULT_SYSTEM_PROMPT
        )
    }

    private var activeSession: LiveSession? = null
    private var sessionJob: Job? = null

    private fun buildLiveModel(
        voice: GeminiLiveVoice,
        systemPrompt: String
    ): LiveGenerativeModel {
        val config = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice(voice.apiName))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
        }
        return Firebase.ai.liveModel(
            modelName = GEMINI_LIVE_MODEL_NAME,
            generationConfig = config,
            systemInstruction = content { text(systemPrompt) },
            tools = appControlTools
        )
    }

    fun selectVoice(voice: GeminiLiveVoice) {
        _state.value = _state.value.copy(selectedVoice = voice)
    }

    fun setInterruptionsEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(interruptionsEnabled = enabled)
    }

    fun clearTranscript() {
        _state.value = _state.value.copy(turns = emptyList())
    }

    fun isConnected(): Boolean = _state.value.connectionState is LiveConnectionState.Connected

    fun startConversation(
        scope: CoroutineScope,
        routeContextSummary: String = ""
    ) {
        if (_state.value.connectionState == LiveConnectionState.Connecting ||
            _state.value.connectionState == LiveConnectionState.Connected
        ) {
            return
        }

        sessionJob?.cancel()
        _state.value = _state.value.copy(connectionState = LiveConnectionState.Connecting)

        sessionJob = scope.launch(Dispatchers.IO) {
            try {
                val prompt = if (routeContextSummary.isBlank()) {
                    DEFAULT_SYSTEM_PROMPT
                } else {
                    "$DEFAULT_SYSTEM_PROMPT\n\nLive Trip, Map & App Context:\n$routeContextSummary"
                }

                val model = if (routeContextSummary.isBlank() &&
                    _state.value.selectedVoice == GeminiLiveVoice.AOEDE
                ) {
                    defaultLiveModel
                } else {
                    buildLiveModel(
                        voice = _state.value.selectedVoice,
                        systemPrompt = prompt
                    )
                }

                val session = withTimeout(60_000L) {
                    model.connect()
                }
                activeSession = session

                _state.value = _state.value.copy(
                    connectionState = LiveConnectionState.Connected
                )
                appendSystemMessage(
                    "Connected to $GEMINI_LIVE_MODEL_NAME (${_state.value.selectedVoice.label}). " +
                        "Ask to identify anything in the app, scan road signs, or command navigation!"
                )

                val conversationConfig = liveAudioConversationConfig {
                    enableInterruptions = _state.value.interruptionsEnabled
                    transcriptHandler = { inputTranscription, outputTranscription ->
                        inputTranscription?.text?.let { chunk ->
                            appendTranscriptChunk(LiveSpeaker.USER, chunk)
                        }
                        outputTranscription?.text?.let { chunk ->
                            appendTranscriptChunk(LiveSpeaker.MODEL, chunk)
                        }
                    }
                    functionCallHandler = { functionCall ->
                        handleLiveFunctionCall(functionCall)
                    }
                    goAwayHandler = { goAway ->
                        appendSystemMessage("Live session notice: ${goAway.timeLeft ?: "reconnecting soon"}")
                    }
                }

                session.startAudioConversation(conversationConfig)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timed out connecting to $GEMINI_LIVE_MODEL_NAME", e)
                _state.value = _state.value.copy(
                    connectionState = LiveConnectionState.Error(
                        "Connection to $GEMINI_LIVE_MODEL_NAME timed out after 60 seconds. Please try again."
                    )
                )
                cleanupSession()
            } catch (e: CancellationException) {
                cleanupSession()
                throw e
            } catch (e: SecurityException) {
                Log.e(TAG, "Microphone permission missing for Live API audio", e)
                _state.value = _state.value.copy(
                    connectionState = LiveConnectionState.Error(
                        "Microphone permission is required for real-time voice conversations."
                    )
                )
                cleanupSession()
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live API conversation error", e)
                _state.value = _state.value.copy(
                    connectionState = LiveConnectionState.Error(
                        e.localizedMessage ?: "Failed to connect to $GEMINI_LIVE_MODEL_NAME."
                    )
                )
                cleanupSession()
            }
        }
    }

    private fun handleLiveFunctionCall(functionCall: FunctionCallPart): FunctionResponsePart {
        val executor = toolExecutor
        if (executor == null) {
            return FunctionResponsePart(
                functionCall.name,
                JsonObject(mapOf("error" to JsonPrimitive("App tool executor unavailable.")))
            )
        }

        val resultMap: Map<String, String> = try {
            when (functionCall.name) {
                "get_full_app_state" -> executor.getFullAppStateJson()
                "navigate_to_screen" -> {
                    val screen = functionCall.args["screen"]?.jsonPrimitive?.content ?: "MAP"
                    executor.navigateToScreen(screen)
                }
                "switch_map_control" -> {
                    val layer = functionCall.args["layer"]?.jsonPrimitive?.content
                    val zoom = functionCall.args["zoom"]?.jsonPrimitive?.content
                    val center = functionCall.args["center_on_user"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                    val toggleEngine = functionCall.args["toggle_engine"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                    executor.switchMapControl(layer, zoom, center, toggleEngine)
                }
                "identify_road_signs_on_route" -> executor.identifyRoadSignsOnRoute()
                "pin_location_or_report_sign" -> {
                    val mode = functionCall.args["mode"]?.jsonPrimitive?.content ?: "PIN_SPOT"
                    val title = functionCall.args["title"]?.jsonPrimitive?.content ?: "Voice Pin"
                    val signType = functionCall.args["sign_type"]?.jsonPrimitive?.content
                    val speedLimit = functionCall.args["speed_limit_kmh"]?.jsonPrimitive?.content?.toIntOrNull()
                    executor.pinOrReportRoadSign(mode, title, signType, speedLimit)
                }
                "control_routing_and_copilot" -> {
                    val cmd = functionCall.args["command"]?.jsonPrimitive?.content ?: "START_ROUTING"
                    val query = functionCall.args["route_query"]?.jsonPrimitive?.content
                    executor.controlRoutingAndCoPilot(cmd, query)
                }
                "set_voice_language" -> {
                    val lang = functionCall.args["language"]?.jsonPrimitive?.content ?: "TWI"
                    executor.switchVoiceLanguage(lang)
                }
                else -> mapOf("error" to "Unknown tool: ${functionCall.name}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing live tool ${functionCall.name}", e)
            mapOf("error" to (e.localizedMessage ?: "Tool execution failed"))
        }

        appendSystemMessage("AI Command: ${functionCall.name} → ${resultMap["status"] ?: resultMap.values.firstOrNull().orEmpty()}")
        val jsonPayload = JsonObject(resultMap.mapValues { JsonPrimitive(it.value) })
        return FunctionResponsePart(functionCall.name, jsonPayload)
    }

    /**
     * Streams a real-time road sign arrival notification to an active Gemini Live audio session
     * so the AI voice immediately identifies the sign aloud when the user's routing reaches it.
     */
    fun notifyRoadSignReached(
        scope: CoroutineScope,
        hazard: RoadFurnitureHazard,
        distanceMeters: Int,
        language: VoiceLanguage
    ) {
        val session = activeSession ?: return
        if (session.isClosed()) return
        val alertPrompt =
            "[ROUTE_SIGN_REACHED] Driver just reached road safety sign '${hazard.title}' " +
                "(type=${hazard.type.displayName}, distance=${distanceMeters}m, speedLimit=${hazard.speedLimitKmh} km/h, " +
                "details='${hazard.description}'). Identify this sign aloud right now in ${language.displayName} in 1 short sentence."
        appendSystemMessage("Sign Reached: ${hazard.title} (${distanceMeters}m)")
        scope.launch(Dispatchers.IO) {
            try {
                withTimeout(15_000L) {
                    session.send(alertPrompt, turnComplete = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to notify active LiveSession of reached road sign", e)
            }
        }
    }

    fun sendTextPrompt(
        scope: CoroutineScope,
        text: String
    ) {
        val trimmed = text.trim()
        val session = activeSession
        if (trimmed.isEmpty()) return

        if (session == null || session.isClosed()) {
            _state.value = _state.value.copy(
                connectionState = LiveConnectionState.Error(
                    "Start a live voice session first to converse with $GEMINI_LIVE_MODEL_NAME."
                )
            )
            return
        }

        appendTurnExact(LiveSpeaker.USER, trimmed)
        _state.value = _state.value.copy(isSendingText = true)

        scope.launch(Dispatchers.IO) {
            try {
                withTimeout(30_000L) {
                    session.send(trimmed, turnComplete = true)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timed out sending live text turn", e)
                _state.value = _state.value.copy(
                    connectionState = LiveConnectionState.Error("Timed out sending message to Live API.")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send message to LiveSession", e)
                _state.value = _state.value.copy(
                    connectionState = LiveConnectionState.Error(
                        e.localizedMessage ?: "Failed to send message to $GEMINI_LIVE_MODEL_NAME."
                    )
                )
            } finally {
                _state.value = _state.value.copy(isSendingText = false)
            }
        }
    }

    fun stopConversation(scope: CoroutineScope? = null) {
        sessionJob?.cancel()
        sessionJob = null
        val session = activeSession
        activeSession = null
        try {
            session?.stopAudioConversation()
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring error stopping audio conversation", e)
        }
        if (session != null && scope != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    session.close()
                } catch (_: Exception) {
                }
            }
        }
        _state.value = _state.value.copy(connectionState = LiveConnectionState.Disconnected)
    }

    private fun cleanupSession() {
        val session = activeSession
        activeSession = null
        try {
            session?.stopAudioConversation()
        } catch (_: Exception) {
        }
    }

    internal fun appendTranscriptChunk(speaker: LiveSpeaker, rawChunk: String) {
        if (rawChunk.isBlank()) return
        val currentTurns = _state.value.turns.toMutableList()
        val last = currentTurns.lastOrNull()
        if (last != null && last.speaker == speaker) {
            val separator = if (last.text.endsWith(" ") || rawChunk.startsWith(" ")) "" else " "
            val merged = (last.text + separator + rawChunk.trimStart()).trim()
            currentTurns[currentTurns.lastIndex] = last.copy(text = merged)
        } else {
            currentTurns.add(
                LiveTranscriptTurn(
                    speaker = speaker,
                    text = rawChunk.trim()
                )
            )
        }
        _state.value = _state.value.copy(turns = currentTurns)
    }

    private fun appendTurnExact(speaker: LiveSpeaker, text: String) {
        val currentTurns = _state.value.turns + LiveTranscriptTurn(speaker = speaker, text = text)
        _state.value = _state.value.copy(turns = currentTurns)
    }

    private fun appendSystemMessage(text: String) {
        appendTurnExact(LiveSpeaker.SYSTEM, text)
    }

    companion object {
        private const val DEFAULT_SYSTEM_PROMPT =
            "You are Road Safety App AI Live Co-Pilot. You can command EVERY feature of this app using your tools " +
                "(switching screens, changing map layers, zooming/centering GPS, starting/stopping routing, pinning spots, " +
                "reporting road safety signs, switching Ghanaian languages like Twi/Ga/Ewe/Dagbani/Hausa/Pidgin) AND identify " +
                "everything in the app (pins, Room favorites, offline cached routes/tiles, radar cars, and road safety signs). " +
                "Always call get_full_app_state or identify_road_signs_on_route before answering questions about what is on the map " +
                "or in the app. Keep spoken answers concise and driver-safe."
    }
}
