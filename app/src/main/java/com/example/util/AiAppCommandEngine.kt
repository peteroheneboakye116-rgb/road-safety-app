package com.example.util

import android.util.Log
import com.example.data.model.RoadFurnitureHazard
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiAppCommandEngine"
const val AI_COMMAND_MODEL_NAME = "gemini-3.8-flash"

enum class AiAppAction {
    NONE,
    NAVIGATE_TAB,
    SWITCH_MAP_LAYER,
    TOGGLE_MAP_ENGINE,
    ZOOM_MAP,
    FLY_TO_LOCATION,
    CENTER_ON_USER,
    PIN_CURRENT_LOCATION,
    REPORT_ROAD_SIGN,
    START_DRIVE_SIMULATOR,
    STOP_DRIVE_SIMULATOR,
    TOGGLE_COPILOT,
    SELECT_ITINERARY,
    CACHE_ACTIVE_ROUTE_OFFLINE,
    CACHE_MAP_REGION,
    EXPORT_GPX,
    IDENTIFY_ROUTE_SIGNS,
    IDENTIFY_NEAREST_SIGN,
    BROADCAST_RADIO,
    SWITCH_VOICE_LANGUAGE
}

data class AppContextSnapshot(
    val activeTabIndex: Int,
    val activeTabName: String,
    val mapEngineName: String,
    val mapLayerName: String,
    val centerLat: Double,
    val centerLng: Double,
    val zoom: Double,
    val userLat: Double?,
    val userLng: Double?,
    val currentSpeedKmh: Int,
    val speedLimitKmh: Int,
    val isCoPilotActive: Boolean,
    val isDriveSimulatorActive: Boolean,
    val selectedVoiceLanguage: VoiceLanguage,
    val activeItineraryTitle: String?,
    val activeItinerarySummary: String,
    val availableItinerariesSummary: String,
    val roadSignsSummary: String,
    val routeCorridorSignsSummary: String,
    val pinsSummary: String,
    val favoritesSummary: String,
    val offlineCacheSummary: String,
    val radarSummary: String
) {
    fun toPromptContext(): String = buildString {
        appendLine("APP: Road Safety App")
        appendLine("ACTIVE_SCREEN: tab=$activeTabIndex ($activeTabName) [Tabs: 0=Map, 1=Radar & Convoy, 2=Pins & Room Favorites, 3=Trips & Offline Cache, 4=Friends]")
        appendLine("MAP_STATE: engine=$mapEngineName, layer=$mapLayerName, center=($centerLat, $centerLng), zoom=$zoom")
        appendLine("GPS_AND_VEHICLE: userGps=${if (userLat != null && userLng != null) "$userLat, $userLng" else "unavailable"}, speed=${currentSpeedKmh}km/h, limit=${speedLimitKmh}km/h, coPilot=$isCoPilotActive, driveSimulator=$isDriveSimulatorActive, voiceLang=${selectedVoiceLanguage.displayName}")
        appendLine("ACTIVE_ROUTE: ${activeItineraryTitle ?: "None"} | $activeItinerarySummary")
        appendLine("AVAILABLE_ROUTES: $availableItinerariesSummary")
        appendLine("ROAD_SAFETY_SIGNS_ON_ROUTE_CORRIDOR: $routeCorridorSignsSummary")
        appendLine("ALL_ROAD_SAFETY_SIGNS_ON_MAP: $roadSignsSummary")
        appendLine("TRAVEL_PINS: $pinsSummary")
        appendLine("ROOM_FAVORITE_SPOTS: $favoritesSummary")
        appendLine("OFFLINE_ROOM_CACHE: $offlineCacheSummary")
        appendLine("DRIVER_RADAR_AND_CONVOY: $radarSummary")
    }
}

data class AiCommandDirective(
    val action: AiAppAction = AiAppAction.NONE,
    val spokenResponse: String = "",
    val identifiedEntity: String = "",
    val targetTab: Int = -1,
    val mapLayer: String = "",
    val zoomDelta: Double = 0.0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val targetName: String = "",
    val signType: String = "",
    val speedLimitKmh: Int = 0,
    val enableFlag: Boolean = true,
    val radioMessage: String = "",
    val voiceLanguage: String = "",
    val errorMessage: String? = null
)

/**
 * Firebase AI Logic (`gemini-3.8-flash`) engine that empowers AI voice to:
 * 1. Command every screen, map control, routing simulator, and action in Road Safety App.
 * 2. Identify anything in the app (screens, pins, routes, offline cache, radar vehicles, road signs).
 * 3. Generate real-time spoken identification when routing reaches any road safety sign on the map.
 */
class AiAppCommandEngine {

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = AiAppAction.values().map { it.name },
                description = "Exact app action to execute based on the user's voice command, or NONE if purely answering/identifying."
            ),
            "spokenResponse" to Schema.string(
                description = "Concise, clear spoken response suitable for a driver, identifying requested app elements or confirming the executed command in the driver's preferred language."
            ),
            "identifiedEntity" to Schema.string(
                description = "Short label of what was identified or controlled (e.g. 'Speed Ramp Sign', 'Radar Dashboard', 'Satellite Live Map')."
            ),
            "targetTab" to Schema.integer(
                description = "Target navigation tab index when action is NAVIGATE_TAB: 0=Map, 1=Radar, 2=Pins, 3=Trips, 4=Friends."
            ),
            "mapLayer" to Schema.string(
                description = "Target map layer when action is SWITCH_MAP_LAYER: SATELLITE_LIVE, SATELLITE_DARK, TOPOGRAPHIC, or OUTDOORS."
            ),
            "zoomDelta" to Schema.double(
                description = "Zoom delta (+2.0 for zoom in, -2.0 for zoom out) when action is ZOOM_MAP."
            ),
            "latitude" to Schema.double(
                description = "Target latitude when action is FLY_TO_LOCATION."
            ),
            "longitude" to Schema.double(
                description = "Target longitude when action is FLY_TO_LOCATION."
            ),
            "targetName" to Schema.string(
                description = "Name or title for pinning location, selecting itinerary, or identifying a target location/sign."
            ),
            "signType" to Schema.string(
                description = "Road sign type when action is REPORT_ROAD_SIGN: SPEED_RAMP, SPEED_LIMIT, ZEBRA_CROSSING, SHARP_CURVE, SCHOOL_ZONE, STEEP_GRADE, TRAFFIC_LIGHT, ROAD_WORK."
            ),
            "speedLimitKmh" to Schema.integer(
                description = "Numeric speed limit when reporting SPEED_LIMIT sign."
            ),
            "enableFlag" to Schema.boolean(
                description = "Boolean toggle state when action is TOGGLE_COPILOT."
            ),
            "radioMessage" to Schema.string(
                description = "Message to broadcast over convoy radio when action is BROADCAST_RADIO."
            ),
            "voiceLanguage" to Schema.string(
                description = "Language enum name when action is SWITCH_VOICE_LANGUAGE: TWI, GHANA_ENGLISH, GA, EWE, DAGBANI, HAUSA, US_ENGLISH."
            )
        ),
        optionalProperties = listOf(
            "targetTab", "mapLayer", "zoomDelta", "latitude", "longitude",
            "targetName", "signType", "speedLimitKmh", "enableFlag", "radioMessage", "voiceLanguage"
        )
    )

    private val commandModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AI_COMMAND_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
                temperature = 0.2f
            },
            systemInstruction = com.google.firebase.ai.type.content {
                text(
                    "You are the Road Safety App AI Voice Controller. You can both IDENTIFY EVERYTHING inside the app " +
                        "(tabs, live GPS, Satellite Live map, pins, Room favorites, offline cached routes/tiles, radar cars, " +
                        "and all road safety signs on the map/route) AND COMMAND ANY APP ACTION via structured JSON. " +
                        "Keep spokenResponse under 45 words, clear and driver-safe. If the driver prefers Twi, Ghanaian English, " +
                        "Ga, Ewe, Dagbani, or Hausa, respond appropriately while keeping action fields exact."
                )
            }
        )
    }

    private val signIdentifierModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AI_COMMAND_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
            },
            systemInstruction = com.google.firebase.ai.type.content {
                text(
                    "You are Road Safety App's real-time AI Voice Road Sign Identifier. When a driver routing on the map " +
                        "reaches or taps a road safety sign, output ONLY 1 to 2 short spoken sentences identifying the sign, " +
                        "distance, speed limit or safety meaning, and clear driving action. Adapt to the requested language."
                )
            }
        )
    }

    suspend fun interpretAndCommand(
        userQuery: String,
        snapshot: AppContextSnapshot
    ): AiCommandDirective {
        val trimmed = userQuery.trim()
        if (trimmed.isBlank()) {
            return AiCommandDirective(
                spokenResponse = "Say a command or ask me to identify anything on the map or in the app.",
                errorMessage = "Empty voice command."
            )
        }

        return try {
            val prompt = buildString {
                appendLine("=== LIVE ROAD SAFETY APP CONTEXT ===")
                appendLine(snapshot.toPromptContext())
                appendLine("=== USER VOICE REQUEST ===")
                appendLine(trimmed)
            }
            val response = withTimeout(60_000L) {
                commandModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return AiCommandDirective(
                    errorMessage = "Gemini AI returned an empty response."
                )
            parseDirectiveJson(jsonText)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI voice command timed out", e)
            AiCommandDirective(errorMessage = "AI voice command timed out after 60 seconds. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process AI voice command", e)
            AiCommandDirective(errorMessage = e.localizedMessage ?: "AI voice command failed.")
        }
    }

    suspend fun identifyRoadSignOnArrival(
        hazard: RoadFurnitureHazard,
        distanceMeters: Int,
        routeTitle: String?,
        currentSpeedKmh: Int,
        language: VoiceLanguage
    ): Result<String> {
        return try {
            val prompt = buildString {
                appendLine("Preferred driver language: ${language.displayName} (${language.bcp47Tag}).")
                appendLine("Active route: ${routeTitle ?: "Live GPS Map"}.")
                appendLine("Road safety sign reached: ${hazard.type.displayName} — '${hazard.title}'.")
                appendLine("Description: ${hazard.description}.")
                appendLine("Distance ahead: $distanceMeters meters. Sign speed limit: ${hazard.speedLimitKmh} km/h. Driver current speed: $currentSpeedKmh km/h.")
                appendLine("Identify this road safety sign aloud clearly and concisely for the driver.")
            }
            val response = withTimeout(30_000L) {
                signIdentifierModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(IllegalStateException("AI sign identifier returned empty text."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI road sign identification timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI road sign identification failed", e)
            Result.failure(e)
        }
    }

    internal fun parseDirectiveJson(jsonText: String): AiCommandDirective {
        val json = JSONObject(jsonText)
        val actionRaw = json.optString("action", AiAppAction.NONE.name)
        val action = AiAppAction.values().firstOrNull { it.name == actionRaw } ?: AiAppAction.NONE

        return AiCommandDirective(
            action = action,
            spokenResponse = json.optString("spokenResponse", ""),
            identifiedEntity = json.optString("identifiedEntity", ""),
            targetTab = json.optInt("targetTab", -1),
            mapLayer = json.optString("mapLayer", ""),
            zoomDelta = json.optDouble("zoomDelta", 0.0),
            latitude = json.optDouble("latitude", 0.0),
            longitude = json.optDouble("longitude", 0.0),
            targetName = json.optString("targetName", ""),
            signType = json.optString("signType", ""),
            speedLimitKmh = json.optInt("speedLimitKmh", 0),
            enableFlag = json.optBoolean("enableFlag", true),
            radioMessage = json.optString("radioMessage", ""),
            voiceLanguage = json.optString("voiceLanguage", "")
        )
    }
}
