package com.example.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class RoadFurnitureType(
    val displayName: String,
    val defaultDistanceMeters: Int,
    val defaultSpeedKmh: Int,
    val ttsPrefix: String
) {
    SPEED_RAMP("Speed Ramp", 250, 20, "Caution: Speed ramp ahead in %d meters. Reduce speed to %d kilometers per hour."),
    SPEED_LIMIT("Speed Limit", 350, 50, "Speed limit zone ahead: %d kilometers per hour."),
    ZEBRA_CROSSING("Zebra Crossing", 200, 30, "Attention: Pedestrian zebra crossing ahead in %d meters. Watch for pedestrians."),
    SHARP_CURVE("Sharp Curve", 300, 35, "Caution: Sharp curve ahead. Please slow down."),
    SCHOOL_ZONE("School Zone", 300, 30, "Entering school zone in %d meters. Speed limit 30 kilometers per hour."),
    STEEP_GRADE("Steep Incline/Decline", 400, 40, "Steep grade ahead. Maintain controlled speed."),
    TRAFFIC_LIGHT("Traffic Signal", 300, 45, "Traffic signal ahead in %d meters."),
    ROAD_WORK("Road Construction", 350, 30, "Caution: Road work ahead. Expect slow traffic.")
}

@IgnoreExtraProperties
data class RoadFurnitureHazard(
    @DocumentId val id: String = "",
    val type: RoadFurnitureType = RoadFurnitureType.SPEED_RAMP,
    val title: String = "",
    val description: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedLimitKmh: Int = 50,
    val warningDistanceMeters: Int = 250,
    val reportedBy: String = "Driver Community",
    val verified: Boolean = true
) {
    fun getSpokenWarning(distanceMeters: Int): String {
        return when (type) {
            RoadFurnitureType.SPEED_RAMP ->
                String.format(type.ttsPrefix, distanceMeters, if (speedLimitKmh > 0) speedLimitKmh else 20)
            RoadFurnitureType.SPEED_LIMIT ->
                String.format(type.ttsPrefix, speedLimitKmh)
            RoadFurnitureType.ZEBRA_CROSSING ->
                String.format(type.ttsPrefix, distanceMeters)
            RoadFurnitureType.SHARP_CURVE ->
                type.ttsPrefix
            RoadFurnitureType.SCHOOL_ZONE ->
                String.format(type.ttsPrefix, distanceMeters)
            RoadFurnitureType.STEEP_GRADE ->
                type.ttsPrefix
            RoadFurnitureType.TRAFFIC_LIGHT ->
                String.format(type.ttsPrefix, distanceMeters)
            RoadFurnitureType.ROAD_WORK ->
                type.ttsPrefix
        }
    }
}
