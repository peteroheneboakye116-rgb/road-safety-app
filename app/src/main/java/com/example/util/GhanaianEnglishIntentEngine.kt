package com.example.util

import android.content.Intent
import java.util.Locale
import java.util.UUID

/**
 * Structured map & driving safety intents supported by the hands-free Ghanaian English voice service.
 */
enum class MapVoiceIntentType(val displayLabel: String) {
    PIN_CURRENT_LOCATION("Pin Current Location"),
    SAVE_FAVORITE_SPOT("Save Favorite Spot"),
    CENTER_ON_USER("Center Map on Car"),
    ZOOM_IN("Zoom In Map"),
    ZOOM_OUT("Zoom Out Map"),
    FIT_ACTIVE_ROUTE("Fit Full Route"),
    PAN_DIRECTION("Pan Map"),
    SWITCH_MAP_LAYER("Switch Map Layer"),
    TOGGLE_MAP_ENGINE("Switch Map Engine"),
    FLY_TO_GHANA_PLACE("Navigate / Fly to Location"),
    REPORT_ROAD_HAZARD("Report Road Hazard"),
    QUERY_HAZARDS_AHEAD("Check Road Ahead"),
    QUERY_SPEED("Check Live Speed"),
    QUERY_NEXT_STOP("Check Next Stop"),
    CHECK_OVERTAKE_SAFETY("Check Overtake Safety"),
    ANNOUNCE_CARS_AHEAD("Check Cars Ahead"),
    ANNOUNCE_CARS_BEHIND("Check Cars Behind"),
    SCAN_ROUTE_SIGNS("Scan Route Signs"),
    CACHE_REGION_OFFLINE("Cache Map Offline"),
    OPEN_RADAR("Open Driver Radar"),
    OPEN_MAP("Show Map View"),
    OPEN_TRIPS("Show Trips List"),
    OPEN_PINS("Show Saved Pins"),
    EXPORT_ROUTE("Export GPX Route"),
    MUTE_VOICE("Mute Voice Alerts"),
    UNMUTE_VOICE("Unmute Voice Alerts"),
    STOP_HANDS_FREE("Stop Hands-Free Listening"),
    ASK_AI_ASSISTANT("Ask AI Co-Pilot"),
    UNKNOWN("Unrecognized")
}

data class GhanaianVoiceIntent(
    val intentId: String = UUID.randomUUID().toString(),
    val intentType: MapVoiceIntentType,
    val confidence: Float,
    val rawTranscript: String,
    val normalizedTranscript: String,
    val slots: Map<String, String> = emptyMap(),
    val spokenConfirmation: String
) {
    val isActionable: Boolean
        get() = intentType != MapVoiceIntentType.UNKNOWN
}

data class GhanaGeoPoint(
    val canonicalName: String,
    val latitude: Double,
    val longitude: Double,
    val recommendedZoom: Double = 13.5,
    val aliases: List<String>
)

/**
 * Intent-based NLU engine specifically optimized for Ghanaian English (`en-GH`),
 * Ghanaian Pidgin driving phrasing, and common Android SpeechRecognizer accent homophones.
 */
object GhanaianEnglishIntentEngine {

    val EXTRA_INTENT_ID = "com.example.voice.EXTRA_INTENT_ID"
    val EXTRA_INTENT_TYPE = "com.example.voice.EXTRA_INTENT_TYPE"
    val EXTRA_CONFIDENCE = "com.example.voice.EXTRA_CONFIDENCE"
    val EXTRA_RAW_TRANSCRIPT = "com.example.voice.EXTRA_RAW_TRANSCRIPT"
    val EXTRA_NORMALIZED_TRANSCRIPT = "com.example.voice.EXTRA_NORMALIZED_TRANSCRIPT"
    val EXTRA_SPOKEN_CONFIRMATION = "com.example.voice.EXTRA_SPOKEN_CONFIRMATION"
    val EXTRA_SLOTS_KEYS = "com.example.voice.EXTRA_SLOTS_KEYS"
    val EXTRA_SLOTS_VALUES = "com.example.voice.EXTRA_SLOTS_VALUES"

    private val ghanaPlaces = listOf(
        GhanaGeoPoint("Accra Central", 5.5502, -0.2174, 13.0, listOf("accra", "accra central", "makola", "tudu")),
        GhanaGeoPoint("Kwame Nkrumah Circle", 5.5698, -0.2148, 15.0, listOf("circle", "nkrumah circle", "circle interchange", "odawna")),
        GhanaGeoPoint("Tema Motorway", 5.6540, -0.0950, 13.5, listOf("tema motorway", "motorway", "tollbooth", "tema")),
        GhanaGeoPoint("East Legon", 5.6358, -0.1586, 14.5, listOf("east legon", "american house", "shiashie")),
        GhanaGeoPoint("University of Ghana, Legon", 5.6506, -0.1869, 14.5, listOf("legon", "okponglo")),
        GhanaGeoPoint("Madina", 5.6796, -0.1636, 14.5, listOf("madina", "zongo junction", "atomic")),
        GhanaGeoPoint("Adenta", 5.7069, -0.1592, 14.0, listOf("adenta", "adenta barrier")),
        GhanaGeoPoint("Aburi Hills", 5.8480, -0.1745, 13.5, listOf("aburi", "aburi gardens", "peduase")),
        GhanaGeoPoint("Nsawam", 5.8089, -0.3506, 13.5, listOf("nsawam", "adoagyiri")),
        GhanaGeoPoint("Achimota", 5.6164, -0.2339, 14.5, listOf("achimota", "achimota forest", "mile 7")),
        GhanaGeoPoint("Lapaz", 5.6079, -0.2496, 15.0, listOf("lapaz", "nyamekye", "george bush highway")),
        GhanaGeoPoint("Kaneshie", 5.5681, -0.2368, 15.0, listOf("kaneshie", "kaneshie market")),
        GhanaGeoPoint("Spintex Road", 5.6327, -0.1047, 14.0, listOf("spintex", "manet", "palace mall")),
        GhanaGeoPoint("Kotoka International Airport", 5.6052, -0.1668, 14.5, listOf("airport", "kotoka", "airport city")),
        GhanaGeoPoint("Osu Oxford Street", 5.5560, -0.1818, 15.0, listOf("osu", "oxford street", "danquah circle")),
        GhanaGeoPoint("Kasoa", 5.5345, -0.4168, 13.5, listOf("kasoa", "obom road")),
        GhanaGeoPoint("Winneba", 5.3511, -0.6232, 13.0, listOf("winneba", "winneba junction")),
        GhanaGeoPoint("Cape Coast", 5.1053, -1.2466, 13.0, listOf("cape coast", "ucc", "elmina")),
        GhanaGeoPoint("Takoradi", 4.9016, -1.7831, 13.0, listOf("takoradi", "sekondi", "market circle")),
        GhanaGeoPoint("Kumasi", 6.6885, -1.6244, 12.8, listOf("kumasi", "kejetia", "adum", "knust", "asokwa")),
        GhanaGeoPoint("Koforidua", 6.0941, -0.2591, 13.2, listOf("koforidua", "koftown")),
        GhanaGeoPoint("Ho", 6.6101, 0.4713, 13.2, listOf("ho", "ho central")),
        GhanaGeoPoint("Tamale", 9.4034, -0.8424, 13.0, listOf("tamale", "northern")),
        GhanaGeoPoint("Sunyani", 7.3349, -2.3123, 13.2, listOf("sunyani")),
        GhanaGeoPoint("Techiman", 7.5897, -1.9384, 13.2, listOf("techiman"))
    )

    private val ghanaPhoneticReplacements = listOf(
        // Ghanaian TH-stopping & Pidgin contractions normalized alongside standard English
        Regex("\\bdis\\b") to "this",
        Regex("\\bdat\\b") to "that",
        Regex("\\bdem\\b") to "them",
        Regex("\\bdere\\b") to "there",
        Regex("\\bde\\b") to "the",
        Regex("\\bwetin\\b") to "what",
        Regex("\\bmake i\\b") to "let me",
        Regex("\\babeg\\b") to "please",
        Regex("\\bchale\\b") to "",
        Regex("\\bboss\\b") to "",
        Regex("\\bwey\\b") to "which",
        Regex("\\bdon\\b") to "has",
        Regex("\\bfor here\\b") to "here",
        Regex("\\bfor front\\b") to "ahead",
        Regex("\\bdey front\\b") to "is ahead",
        Regex("\\bin front\\b") to "ahead",
        Regex("\\bdey back\\b") to "is behind",
        Regex("\\bdey here\\b") to "is here",
        Regex("\\bdey\\b") to "is",
        Regex("\\bbe\\b") to "is",
        // Common Android ASR homophones for Ghanaian English speakers
        Regex("\\b(bean|pen|peen)\\s+(this|dis|here|spot|place|location)\\b") to "pin $2",
        Regex("\\b(zibra|sibra|sebra)\\b") to "zebra",
        Regex("\\b(rumps|rump|romp|hump|gallop|galop)\\b") to "ramp",
        Regex("\\bspeed\\s*bump\\b") to "speed ramp",
        Regex("\\b(satelite|satelit|satelight)\\b") to "satellite",
        Regex("\\b(over take|overtake|pass am|cross am)\\b") to "overtake",
        Regex("\\b(rada|rader)\\b") to "radar",
        Regex("\\b(cach|kesh|cash)\\s+(map|region|area|route|this)\\b") to "cache $2",
        Regex("\\bcentre\\b") to "center",
        Regex("\\bfavourit(e|es)\\b") to "favorite$1"
    )

    fun normalizeGhanaianEnglish(raw: String): String {
        var text = normalizeGhanaianText(raw)
        for ((pattern, replacement) in ghanaPhoneticReplacements) {
            text = text.replace(pattern, replacement)
        }
        return text.replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Ranks multiple speech recognition hypotheses (and optional ASR confidence scores)
     * and returns the best actionable Ghanaian English map intent.
     */
    fun classifyBestHypothesis(
        hypotheses: List<String>,
        confidenceScores: FloatArray? = null
    ): GhanaianVoiceIntent {
        if (hypotheses.isEmpty()) {
            return GhanaianVoiceIntent(
                intentType = MapVoiceIntentType.UNKNOWN,
                confidence = 0f,
                rawTranscript = "",
                normalizedTranscript = "",
                spokenConfirmation = GhanaianVoiceStrings.unrecognized(VoiceLanguage.GHANA_ENGLISH)
            )
        }

        var bestIntent: GhanaianVoiceIntent? = null
        hypotheses.forEachIndexed { index, candidate ->
            val asrScore = confidenceScores?.getOrNull(index)?.takeIf { it > 0f } ?: (1.0f - index * 0.08f).coerceAtLeast(0.45f)
            val classified = classify(candidate, asrScore)
            if (classified.isActionable) {
                val currentBest = bestIntent
                if (currentBest == null || classified.confidence > currentBest.confidence) {
                    bestIntent = classified
                }
            }
        }

        return bestIntent ?: classify(hypotheses.first(), confidenceScores?.firstOrNull() ?: 0.5f)
    }

    /**
     * Classifies a single spoken phrase in Ghanaian English into a structured map or driving safety intent.
     */
    fun classify(rawTranscript: String, asrConfidence: Float = 1.0f): GhanaianVoiceIntent {
        val rawNorm = normalizeGhanaianText(rawTranscript)
        val norm = normalizeGhanaianEnglish(rawTranscript)
        val combined = "$rawNorm | $norm"
        val baseScore = asrConfidence.coerceIn(0.4f, 1.0f)

        fun build(
            type: MapVoiceIntentType,
            weight: Float,
            spoken: String,
            slots: Map<String, String> = emptyMap()
        ) = GhanaianVoiceIntent(
            intentType = type,
            confidence = (baseScore * weight).coerceIn(0f, 1f),
            rawTranscript = rawTranscript,
            normalizedTranscript = norm,
            slots = slots,
            spokenConfirmation = spoken
        )

        if (norm.isBlank()) {
            return build(
                MapVoiceIntentType.UNKNOWN,
                0f,
                GhanaianVoiceStrings.unrecognized(VoiceLanguage.GHANA_ENGLISH)
            )
        }

        // 1. Stop / Pause Hands-Free Voice Service
        if (norm.containsAny(
                "stop listening", "pause listening", "pause voice", "hands free off",
                "stop voice", "off mic", "turn off mic", "close voice"
            )
        ) {
            return build(
                MapVoiceIntentType.STOP_HANDS_FREE,
                0.98f,
                "Hands-free voice paused. Tap the mic anytime you want me back."
            )
        }

        // 2. Mute / Unmute Speech Feedback
        if (norm.containsAny("unmute", "voice on", "speak up", "talk to me", "loud speaker")) {
            return build(
                MapVoiceIntentType.UNMUTE_VOICE,
                0.96f,
                "Voice alerts are back on."
            )
        }
        if (norm.containsAny("mute voice", "mute alerts", "keep quiet", "quiet mode", "shush") || norm == "mute") {
            return build(
                MapVoiceIntentType.MUTE_VOICE,
                0.96f,
                "Voice alerts muted."
            )
        }

        // 3. Identify / Scan Road Safety Signs on Route
        if (norm.containsAny(
                "identify road sign", "identify road safety sign", "identify signs",
                "scan route signs", "scan signs", "read road signs", "check signs ahead",
                "what signs are ahead", "road safety signs"
            )
        ) {
            return build(
                MapVoiceIntentType.SCAN_ROUTE_SIGNS,
                0.95f,
                "Scanning road safety signs along your route."
            )
        }

        // 4. Overtaking Safety & Traffic Avoidance Check
        if (norm.containsAny(
                "overtake", "can i pass", "safe to pass", "overtaking",
                "is road clear to pass", "check traffic", "avoid traffic",
                "traffic heavy", "any car coming", "clash"
            )
        ) {
            return build(
                MapVoiceIntentType.CHECK_OVERTAKE_SAFETY,
                0.96f,
                "Checking overtaking clearance and nearby traffic speeds."
            )
        }

        // 5. Offline Map Region Caching
        if (norm.containsAny(
                "cache region", "cache this region", "cache area", "cache this area",
                "cache map", "cache route", "download map", "download region",
                "download this area", "save map offline", "keep map offline", "offline region"
            )
        ) {
            return build(
                MapVoiceIntentType.CACHE_REGION_OFFLINE,
                0.95f,
                "Caching this map region for offline driving."
            )
        }

        // 6. Report Road Hazards & Furniture (must precede generic "ahead" / "spot" queries)
        if (norm.containsAny(
                "report speed ramp", "speed ramp is here", "put speed ramp",
                "add speed ramp", "mark speed ramp", "gallop is here", "ramp here", "ramp is here"
            ) || (norm.containsAny("speed ramp", "ramp") && norm.containsAny("here", "report", "add", "mark", "put"))
        ) {
            return build(
                MapVoiceIntentType.REPORT_ROAD_HAZARD,
                0.96f,
                "Reported speed ramp at your current location.",
                slots = mapOf("hazardType" to "SPEED_RAMP", "title" to "Driver Reported Speed Ramp")
            )
        }
        if (norm.containsAny(
                "report zebra", "zebra crossing is here", "add zebra", "pedestrian crossing here"
            )
        ) {
            return build(
                MapVoiceIntentType.REPORT_ROAD_HAZARD,
                0.95f,
                "Reported zebra crossing at your spot.",
                slots = mapOf("hazardType" to "ZEBRA_CROSSING", "title" to "Driver Reported Zebra Crossing")
            )
        }
        if (norm.containsAny("report road work", "construction here", "pothole here", "road work here", "report pothole")) {
            return build(
                MapVoiceIntentType.REPORT_ROAD_HAZARD,
                0.94f,
                "Reported road work hazard at your location.",
                slots = mapOf("hazardType" to "ROAD_WORK", "title" to "Driver Reported Road Work")
            )
        }
        if (norm.containsAny("report curve", "sharp curve here", "sharp bend here", "report bend")) {
            return build(
                MapVoiceIntentType.REPORT_ROAD_HAZARD,
                0.94f,
                "Reported sharp curve ahead.",
                slots = mapOf("hazardType" to "SHARP_CURVE", "title" to "Driver Reported Sharp Curve")
            )
        }
        if (norm.containsAny("report speed limit", "set speed limit") ||
            (norm.contains("speed limit") && Regex("\\b(20|30|40|50|60|80|100)\\b").containsMatchIn(norm))
        ) {
            val match = Regex("\\b(20|30|40|50|60|80|100)\\b").find(norm)
            val limit = match?.groupValues?.getOrNull(1) ?: "50"
            return build(
                MapVoiceIntentType.REPORT_ROAD_HAZARD,
                0.94f,
                "Reported $limit kilometers per hour speed limit zone.",
                slots = mapOf("hazardType" to "SPEED_LIMIT", "speedLimit" to limit, "title" to "Speed Limit $limit km/h")
            )
        }

        // 7. Save Favorite Spot / Pin Current Location (with optional custom title extraction)
        if (norm.containsAny("save favorite", "add favorite", "bookmark this", "favorite this spot")) {
            val extractedTitle = extractTitleSlot(rawTranscript, listOf("favorite", "bookmark", "spot", "place"))
                ?: "Saved Spot"
            return build(
                MapVoiceIntentType.SAVE_FAVORITE_SPOT,
                0.95f,
                "Saved $extractedTitle to your offline favorites.",
                slots = mapOf("title" to extractedTitle)
            )
        }
        if (norm.containsAny(
                "pin location", "pin current location", "pin this place", "pin this spot",
                "drop pin", "drop a pin", "pin here", "mark this place", "mark this spot",
                "save this place", "save this spot", "pin my location"
            ) || norm == "pin"
        ) {
            val extractedTitle = extractTitleSlot(rawTranscript, listOf("location", "place", "spot", "here", "pin"))
                ?: inferCategoryPinTitle(norm)
            return build(
                MapVoiceIntentType.PIN_CURRENT_LOCATION,
                0.97f,
                "Pinning $extractedTitle at your current GPS spot.",
                slots = mapOf("title" to extractedTitle)
            )
        }

        // 8. Center Map on User's Moving Car
        if (norm.containsAny(
                "center map", "center location", "center on me", "center my car", "center my location",
                "find me", "locate me", "where am i", "where i am", "where i is",
                "bring map back", "follow my car", "track my car", "recenter", "my location"
            )
        ) {
            return build(
                MapVoiceIntentType.CENTER_ON_USER,
                0.96f,
                "Centering map on your live car location."
            )
        }

        // 9. Fit Full Route on Map
        if (norm.containsAny("fit route", "full route", "whole route", "show entire trip", "fit trip", "overview map")) {
            return build(
                MapVoiceIntentType.FIT_ACTIVE_ROUTE,
                0.95f,
                "Zooming out to show your full route."
            )
        }

        // 10. Map Zoom In / Out
        if (norm.containsAny("zoom in", "come closer", "bring it close", "closer view", "enlarge map", "magnify")) {
            return build(
                MapVoiceIntentType.ZOOM_IN,
                0.95f,
                "Zooming in closer on the map."
            )
        }
        if (norm.containsAny("zoom out", "step back", "pull back", "wide view", "wider view", "far view")) {
            return build(
                MapVoiceIntentType.ZOOM_OUT,
                0.95f,
                "Zooming out for a wider map view."
            )
        }

        // 11. Pan Map in Cardinal / Screen Direction
        val panDir = when {
            norm.containsAny("pan north", "move map north", "move up", "scroll up", "look north") -> "NORTH"
            norm.containsAny("pan south", "move map south", "move down", "scroll down", "look south") -> "SOUTH"
            norm.containsAny("pan east", "move map east", "move right", "scroll right", "pan right") -> "EAST"
            norm.containsAny("pan west", "move map west", "move left", "scroll left", "pan left") -> "WEST"
            else -> null
        }
        if (panDir != null) {
            return build(
                MapVoiceIntentType.PAN_DIRECTION,
                0.92f,
                "Moving map view ${panDir.lowercase(Locale.US)}.",
                slots = mapOf("direction" to panDir)
            )
        }

        // 12. Map Layer & Engine Controls
        if (norm.containsAny("satellite", "live image", "aerial", "earth view", "hybrid map")) {
            return build(
                MapVoiceIntentType.SWITCH_MAP_LAYER,
                0.96f,
                "Switched to Satellite Live imagery.",
                slots = mapOf("layer" to "SATELLITE_LIVE")
            )
        }
        if (norm.containsAny("night map", "dark mode", "dark map", "dark nav")) {
            return build(
                MapVoiceIntentType.SWITCH_MAP_LAYER,
                0.95f,
                "Switched to Dark Night navigation map.",
                slots = mapOf("layer" to "SATELLITE_DARK")
            )
        }
        if (norm.containsAny("terrain", "topo map", "topographic")) {
            return build(
                MapVoiceIntentType.SWITCH_MAP_LAYER,
                0.95f,
                "Switched to Topographic terrain map.",
                slots = mapOf("layer" to "TOPOGRAPHIC")
            )
        }
        if (norm.containsAny("street map", "normal map", "standard map", "outdoors map", "day map")) {
            return build(
                MapVoiceIntentType.SWITCH_MAP_LAYER,
                0.94f,
                "Switched to standard street view.",
                slots = mapOf("layer" to "OUTDOORS")
            )
        }
        if (norm.containsAny("offline tiles", "osm tiles", "cached map")) {
            return build(
                MapVoiceIntentType.TOGGLE_MAP_ENGINE,
                0.93f,
                "Switched to offline cached map tiles.",
                slots = mapOf("useGoogleMapsSdk" to "false")
            )
        }
        if (norm.containsAny("google map", "google sdk", "online map")) {
            return build(
                MapVoiceIntentType.TOGGLE_MAP_ENGINE,
                0.93f,
                "Switched to Google Maps live view.",
                slots = mapOf("useGoogleMapsSdk" to "true")
            )
        }

        // 13. Cars Ahead / Cars Behind / Open Radar
        if (norm.containsAny("car ahead", "cars ahead", "car is ahead", "who is ahead", "any car ahead", "traffic ahead", "vehicle ahead")) {
            return build(
                MapVoiceIntentType.ANNOUNCE_CARS_AHEAD,
                0.95f,
                "Checking cars moving ahead of you."
            )
        }
        if (norm.containsAny("car behind", "cars behind", "car is behind", "who is behind", "tailgater", "rear traffic")) {
            return build(
                MapVoiceIntentType.ANNOUNCE_CARS_BEHIND,
                0.95f,
                "Checking vehicles behind you."
            )
        }
        if (norm.containsAny("open radar", "show radar", "see radar", "driver radar", "convoy radar") || norm == "radar") {
            return build(
                MapVoiceIntentType.OPEN_RADAR,
                0.95f,
                "Opening the Driver Radar cockpit."
            )
        }

        // 14. Switch Screen Tabs Hands-Free
        if (norm.containsAny("open map", "show map", "back to map", "go to map")) {
            return build(
                MapVoiceIntentType.OPEN_MAP,
                0.93f,
                "Showing the live driving map."
            )
        }
        if (norm.containsAny("open trips", "show trips", "road trips", "my routes")) {
            return build(
                MapVoiceIntentType.OPEN_TRIPS,
                0.93f,
                "Opening your road trips list."
            )
        }
        if (norm.containsAny("open pins", "show pins", "saved spots", "show favorites")) {
            return build(
                MapVoiceIntentType.OPEN_PINS,
                0.93f,
                "Opening your saved pins and favorite spots."
            )
        }

        // 15. Export GPX
        if (norm.containsAny("export route", "export gpx", "share gpx", "send to garmin")) {
            return build(
                MapVoiceIntentType.EXPORT_ROUTE,
                0.94f,
                "Opening route export."
            )
        }

        // 16. Fly / Move Map to Ghanaian Places & Highways
        val matchedPlace = findGhanaPlace(norm)
        if (matchedPlace != null && (
                norm.containsAny(
                    "go to", "fly to", "take me to", "show me", "carry me to", "navigate to",
                    "move to", "move map to", "pan map to", "head to", "drive to", "locate", "check "
                ) || norm.contains("to ")
            )
        ) {
            return build(
                MapVoiceIntentType.FLY_TO_GHANA_PLACE,
                0.94f,
                "Moving map to ${matchedPlace.canonicalName}.",
                slots = mapOf(
                    "placeName" to matchedPlace.canonicalName,
                    "lat" to matchedPlace.latitude.toString(),
                    "lng" to matchedPlace.longitude.toString(),
                    "zoom" to matchedPlace.recommendedZoom.toString()
                )
            )
        }

        // 17. Speed & Next Stop Queries
        if (norm.containsAny("my speed", "how fast", "current speed", "what speed", "speed limit", "am i speeding")) {
            return build(
                MapVoiceIntentType.QUERY_SPEED,
                0.95f,
                "Checking your current speed and speed limit."
            )
        }
        if (norm.containsAny("next stop", "next waypoint", "how far", "where are we going", "destination")) {
            return build(
                MapVoiceIntentType.QUERY_NEXT_STOP,
                0.94f,
                "Checking distance to your next stop."
            )
        }

        // 18. Road Awareness / Hazards Ahead ("Wetin dey front?", "What is ahead?")
        if (norm.containsAny(
                "what is ahead", "whats ahead", "what ahead", "check ahead", "anything ahead",
                "hazard", "awareness", "check front", "road condition", "any bump", "any gallop",
                "police check"
            ) || (norm.contains("what") && norm.contains("ahead")) || combined.contains("wetin dey front")
        ) {
            return build(
                MapVoiceIntentType.QUERY_HAZARDS_AHEAD,
                0.94f,
                "Checking speed ramps, crossings, and hazards ahead."
            )
        }

        // 19. Fallback to AI Co-Pilot if explicitly asking an open question
        if (norm.containsAny("identify everything", "explain", "help me", "what is on", "ask ai")) {
            return build(
                MapVoiceIntentType.ASK_AI_ASSISTANT,
                0.85f,
                "Asking AI Co-Pilot.",
                slots = mapOf("query" to rawTranscript)
            )
        }

        return build(
            MapVoiceIntentType.UNKNOWN,
            0.25f,
            GhanaianVoiceStrings.unrecognized(VoiceLanguage.GHANA_ENGLISH)
        )
    }

    fun findGhanaPlace(normalizedText: String): GhanaGeoPoint? {
        return ghanaPlaces.firstOrNull { place ->
            place.aliases.any { alias ->
                normalizedText.contains(alias)
            }
        }
    }

    private fun extractTitleSlot(rawTranscript: String, genericWords: List<String>): String? {
        val asMarker = Regex("(?:called|named|as)\\s+([A-Za-z0-9'\\- ]{2,32})$", RegexOption.IGNORE_CASE)
            .find(rawTranscript.trim())
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
        if (!asMarker.isNullOrBlank()) return asMarker

        val cleaned = rawTranscript.trim()
        return if (cleaned.length in 3..32 &&
            genericWords.none { cleaned.lowercase(Locale.US).contains(it) }
        ) {
            cleaned
        } else null
    }

    private fun inferCategoryPinTitle(norm: String): String = when {
        norm.containsAny("fuel", "filling station", "shell", "goil", "total", "gas") -> "Fuel Station"
        norm.containsAny("chop", "food", "waakye", "restaurant", "cafe") -> "Food Stop"
        norm.containsAny("view", "scenic", "hill") -> "Scenic Viewpoint"
        norm.containsAny("junction", "roundabout") -> "Pinned Junction"
        else -> "Pinned Spot"
    }

    fun toBroadcastIntent(
        action: String,
        packageName: String,
        voiceIntent: GhanaianVoiceIntent
    ): Intent {
        val keys = ArrayList(voiceIntent.slots.keys)
        val values = ArrayList(keys.map { voiceIntent.slots[it].orEmpty() })
        return Intent(action).apply {
            setPackage(packageName)
            putExtra(EXTRA_INTENT_ID, voiceIntent.intentId)
            putExtra(EXTRA_INTENT_TYPE, voiceIntent.intentType.name)
            putExtra(EXTRA_CONFIDENCE, voiceIntent.confidence)
            putExtra(EXTRA_RAW_TRANSCRIPT, voiceIntent.rawTranscript)
            putExtra(EXTRA_NORMALIZED_TRANSCRIPT, voiceIntent.normalizedTranscript)
            putExtra(EXTRA_SPOKEN_CONFIRMATION, voiceIntent.spokenConfirmation)
            putStringArrayListExtra(EXTRA_SLOTS_KEYS, keys)
            putStringArrayListExtra(EXTRA_SLOTS_VALUES, values)
        }
    }

    fun fromBroadcastIntent(intent: Intent): GhanaianVoiceIntent? {
        val typeName = intent.getStringExtra(EXTRA_INTENT_TYPE) ?: return null
        val intentType = try {
            MapVoiceIntentType.valueOf(typeName)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val keys = intent.getStringArrayListExtra(EXTRA_SLOTS_KEYS).orEmpty()
        val values = intent.getStringArrayListExtra(EXTRA_SLOTS_VALUES).orEmpty()
        val slots = keys.zip(values).toMap()

        return GhanaianVoiceIntent(
            intentId = intent.getStringExtra(EXTRA_INTENT_ID) ?: UUID.randomUUID().toString(),
            intentType = intentType,
            confidence = intent.getFloatExtra(EXTRA_CONFIDENCE, 1.0f),
            rawTranscript = intent.getStringExtra(EXTRA_RAW_TRANSCRIPT).orEmpty(),
            normalizedTranscript = intent.getStringExtra(EXTRA_NORMALIZED_TRANSCRIPT).orEmpty(),
            slots = slots,
            spokenConfirmation = intent.getStringExtra(EXTRA_SPOKEN_CONFIRMATION).orEmpty()
        )
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }
}
