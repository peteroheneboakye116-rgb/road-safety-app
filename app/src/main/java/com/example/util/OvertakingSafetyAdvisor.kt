package com.example.util

import com.example.data.model.LaneOffset
import com.example.data.model.NearbyDriver
import com.example.data.model.RelativePosition
import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.RoadFurnitureType
import kotlin.math.abs

enum class OvertakingVerdict(val label: String) {
    CLEAR_TO_PASS("SAFE TO OVERTAKE"),
    CAUTION_MONITOR("CAUTION — MONITOR TRAFFIC"),
    DANGER_DO_NOT_PASS("DO NOT OVERTAKE"),
    NO_VEHICLES_NEARBY("ROAD CLEAR")
}

data class TrafficAlertSummary(
    val congestedCount: Int,
    val slowestSpeedKmh: Int,
    val closestDistanceMeters: Int?,
    val advisoryText: String
)

data class OvertakingAssessment(
    val verdict: OvertakingVerdict,
    val headline: String,
    val detail: String,
    val leadVehicle: NearbyDriver?,
    val rearVehicle: NearbyDriver?,
    val oncomingOrSideConflict: NearbyDriver?,
    val trafficSummary: TrafficAlertSummary?
)

/**
 * Evaluates real-time multi-vehicle telemetry ahead, behind, and in adjacent/oncoming lanes
 * to warn drivers before an unsafe overtaking maneuver and highlight slow traffic ahead.
 */
object OvertakingSafetyAdvisor {

    fun evaluate(
        userSpeedKmh: Int,
        speedLimitKmh: Int,
        userLat: Double,
        userLng: Double,
        nearbyDrivers: List<NearbyDriver>,
        roadHazards: List<RoadFurnitureHazard> = emptyList(),
        maxRangeMeters: Double = 1500.0
    ): OvertakingAssessment {
        val inRange = nearbyDrivers.filter { it.distanceMeters <= maxRangeMeters }

        // Lead vehicle ahead in the travel path
        val aheadVehicles = inRange
            .filter {
                it.relativePosition == RelativePosition.AHEAD &&
                    it.laneOffset != LaneOffset.OPPOSITE_TRAFFIC
            }
            .sortedBy { it.distanceMeters }

        val leadVehicle = aheadVehicles.firstOrNull { it.laneOffset == LaneOffset.SAME_LANE }
            ?: aheadVehicles.firstOrNull()

        // Closest vehicle behind (potential overtaking car from rear)
        val behindVehicles = inRange
            .filter { it.relativePosition == RelativePosition.BEHIND }
            .sortedBy { it.distanceMeters }

        val rearVehicle = behindVehicles.firstOrNull()

        // Blind-spot adjacent or oncoming traffic
        val oncomingVehicle = inRange
            .filter {
                it.laneOffset == LaneOffset.OPPOSITE_TRAFFIC &&
                    it.relativePosition == RelativePosition.AHEAD
            }
            .minByOrNull { it.distanceMeters }

        val blindSpotVehicle = inRange
            .filter { it.relativePosition == RelativePosition.ADJACENT && it.distanceMeters <= 45.0 }
            .minByOrNull { it.distanceMeters }

        // Traffic congestion ahead: vehicles moving <= 25 km/h or well under speed limit
        val slowVehiclesAhead = aheadVehicles.filter {
            it.speedKmh <= 25.0 || (speedLimitKmh >= 50 && it.speedKmh <= speedLimitKmh * 0.45)
        }
        val trafficSummary = if (slowVehiclesAhead.isNotEmpty()) {
            val slowest = slowVehiclesAhead.minByOrNull { it.speedKmh }
            val closestDist = slowVehiclesAhead.minOfOrNull { it.distanceMeters.toInt() }
            TrafficAlertSummary(
                congestedCount = slowVehiclesAhead.size,
                slowestSpeedKmh = slowest?.speedKmh?.toInt() ?: 0,
                closestDistanceMeters = closestDist,
                advisoryText = if (slowVehiclesAhead.size >= 2) {
                    "Slow traffic ahead (${slowVehiclesAhead.size} cars, ${slowest?.speedKmh?.toInt()} km/h at ${closestDist}m) — avoid congestion"
                } else {
                    "Slow vehicle ahead (${slowest?.speedKmh?.toInt()} km/h at ${closestDist}m) — stay alert"
                }
            )
        } else null

        // Road sign hazard within 220m that makes passing unsafe
        val passingHazard = roadHazards.firstOrNull { hazard ->
            val dist = DeviceMotionTracker.haversineMeters(userLat, userLng, hazard.latitude, hazard.longitude)
            dist <= 220.0 && (
                hazard.type == RoadFurnitureType.SHARP_CURVE ||
                    hazard.type == RoadFurnitureType.ZEBRA_CROSSING ||
                    hazard.type == RoadFurnitureType.SPEED_RAMP ||
                    hazard.type == RoadFurnitureType.SCHOOL_ZONE ||
                    hazard.type == RoadFurnitureType.ROAD_WORK
                )
        }

        // Check Time-To-Collision (TTC) with oncoming vehicle
        val oncomingClosingSpeedMps = if (oncomingVehicle != null) {
            (userSpeedKmh.coerceAtLeast(30) + oncomingVehicle.speedKmh) / 3.6
        } else 0.0
        val oncomingTtcSec = if (oncomingVehicle != null && oncomingClosingSpeedMps > 1.0) {
            oncomingVehicle.distanceMeters / oncomingClosingSpeedMps
        } else Double.MAX_VALUE

        // Rear vehicle closing fast check
        val rearClosingFast = rearVehicle != null &&
            rearVehicle.distanceMeters <= 120.0 &&
            (rearVehicle.speedKmh - userSpeedKmh) >= 8.0

        val leadSpeedTooHigh = leadVehicle != null &&
            leadVehicle.speedKmh >= speedLimitKmh.toDouble() &&
            leadVehicle.distanceMeters <= 180.0

        return when {
            inRange.isEmpty() -> {
                OvertakingAssessment(
                    verdict = OvertakingVerdict.NO_VEHICLES_NEARBY,
                    headline = "No Other Devices Nearby",
                    detail = "Live GPS speed active ($userSpeedKmh km/h). Waiting for other Road Safety App vehicles in range.",
                    leadVehicle = null,
                    rearVehicle = null,
                    oncomingOrSideConflict = null,
                    trafficSummary = null
                )
            }
            blindSpotVehicle != null -> {
                OvertakingAssessment(
                    verdict = OvertakingVerdict.DANGER_DO_NOT_PASS,
                    headline = "DO NOT OVERTAKE • BLIND SPOT",
                    detail = "${blindSpotVehicle.vehicleName} is adjacent at ${blindSpotVehicle.formattedDistance} (${blindSpotVehicle.speedKmh.toInt()} km/h).",
                    leadVehicle = leadVehicle,
                    rearVehicle = rearVehicle,
                    oncomingOrSideConflict = blindSpotVehicle,
                    trafficSummary = trafficSummary
                )
            }
            oncomingVehicle != null && (oncomingVehicle.distanceMeters <= 380.0 || oncomingTtcSec <= 9.0) -> {
                OvertakingAssessment(
                    verdict = OvertakingVerdict.DANGER_DO_NOT_PASS,
                    headline = "DO NOT OVERTAKE • ONCOMING CAR",
                    detail = "${oncomingVehicle.vehicleName} approaching opposite at ${oncomingVehicle.speedKmh.toInt()} km/h (${oncomingVehicle.formattedDistance} ahead).",
                    leadVehicle = leadVehicle,
                    rearVehicle = rearVehicle,
                    oncomingOrSideConflict = oncomingVehicle,
                    trafficSummary = trafficSummary
                )
            }
            rearClosingFast && rearVehicle != null -> {
                OvertakingAssessment(
                    verdict = OvertakingVerdict.DANGER_DO_NOT_PASS,
                    headline = "HOLD • CAR PASSING FROM BEHIND",
                    detail = "${rearVehicle.vehicleName} behind is closing at ${rearVehicle.speedKmh.toInt()} km/h (${rearVehicle.formattedDistance} rear).",
                    leadVehicle = leadVehicle,
                    rearVehicle = rearVehicle,
                    oncomingOrSideConflict = rearVehicle,
                    trafficSummary = trafficSummary
                )
            }
            passingHazard != null -> {
                OvertakingAssessment(
                    verdict = OvertakingVerdict.DANGER_DO_NOT_PASS,
                    headline = "NO PASSING • ${passingHazard.type.displayName.uppercase()}",
                    detail = "${passingHazard.title} nearby — hold lane until clear.",
                    leadVehicle = leadVehicle,
                    rearVehicle = rearVehicle,
                    oncomingOrSideConflict = oncomingVehicle,
                    trafficSummary = trafficSummary
                )
            }
            rearVehicle != null && rearVehicle.distanceMeters <= 90.0 -> {
                OvertakingAssessment(
                    verdict = OvertakingVerdict.CAUTION_MONITOR,
                    headline = "CAUTION • CAR CLOSE BEHIND",
                    detail = "${rearVehicle.vehicleName} is ${rearVehicle.formattedDistance} behind at ${rearVehicle.speedKmh.toInt()} km/h. Signal clearly before passing.",
                    leadVehicle = leadVehicle,
                    rearVehicle = rearVehicle,
                    oncomingOrSideConflict = rearVehicle,
                    trafficSummary = trafficSummary
                )
            }
            leadSpeedTooHigh && leadVehicle != null -> {
                OvertakingAssessment(
                    verdict = OvertakingVerdict.CAUTION_MONITOR,
                    headline = "LEAD CAR ALREADY AT SPEED LIMIT",
                    detail = "${leadVehicle.vehicleName} ahead is at ${leadVehicle.speedKmh.toInt()} km/h (${leadVehicle.formattedDistance}). Overtaking exceeds limit.",
                    leadVehicle = leadVehicle,
                    rearVehicle = rearVehicle,
                    oncomingOrSideConflict = null,
                    trafficSummary = trafficSummary
                )
            }
            else -> {
                val leadText = if (leadVehicle != null) {
                    "Ahead: ${leadVehicle.vehicleName} at ${leadVehicle.speedKmh.toInt()} km/h (${leadVehicle.formattedDistance})."
                } else {
                    "No slow lead car blocking ahead."
                }
                val rearText = if (rearVehicle != null) {
                    " Rear: ${rearVehicle.formattedDistance} at ${rearVehicle.speedKmh.toInt()} km/h."
                } else ""
                OvertakingAssessment(
                    verdict = OvertakingVerdict.CLEAR_TO_PASS,
                    headline = "OVERTAKING CORRIDOR CLEAR",
                    detail = "$leadText$rearText No clash detected.",
                    leadVehicle = leadVehicle,
                    rearVehicle = rearVehicle,
                    oncomingOrSideConflict = null,
                    trafficSummary = trafficSummary
                )
            }
        }
    }

    /**
     * Generates a concise spoken overtaking guidance message for TTS/co-pilot alerts.
     */
    fun buildSpokenGuidance(assessment: OvertakingAssessment, userSpeedKmh: Int): String {
        val leadPart = assessment.leadVehicle?.let {
            "Car ahead ${it.vehicleName} is moving at ${it.speedKmh.toInt()} kilometers per hour, ${it.formattedDistance} ahead."
        } ?: "No car directly ahead."
        val rearPart = assessment.rearVehicle?.let {
            "Car behind ${it.vehicleName} is ${it.formattedDistance} behind at ${it.speedKmh.toInt()} kilometers per hour."
        } ?: "No car close behind."
        return "${assessment.headline}. Your speed is $userSpeedKmh kilometers per hour. $leadPart $rearPart"
    }
}
