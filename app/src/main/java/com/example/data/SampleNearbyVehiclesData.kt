package com.example.data

import com.example.data.model.ConferenceChannel
import com.example.data.model.LaneOffset
import com.example.data.model.NearbyDriver
import com.example.data.model.RadioTransmission
import com.example.data.model.RelativePosition
import com.example.data.model.TransmissionType
import com.example.util.CorridorVehicleState
import com.example.util.RouteCorridor

object SampleNearbyVehiclesData {

    val defaultChannels = listOf(
        ConferenceChannel(
            id = "ch_19",
            name = "Channel 19 – Highway Convoy",
            frequencyLabel = "27.185 MHz (Digital CB)",
            description = "Standard driver road radio for traffic, hazards, and convoy coordination",
            activeParticipants = 5
        ),
        ConferenceChannel(
            id = "ch_radar",
            name = "Proximity Radar (3km Local)",
            frequencyLabel = "Auto-P2P Mesh",
            description = "Direct peer-to-peer audio net for all vehicles within 3km of your car",
            activeParticipants = 4
        ),
        ConferenceChannel(
            id = "ch_scenic",
            name = "Pacific Coast Cruisers",
            frequencyLabel = "Scenic Route Net",
            description = "Travelers sharing scenic stops, photo points, and viewpoint parking",
            activeParticipants = 3
        )
    )

    val sampleTransmissions = listOf(
        RadioTransmission(
            id = "tx_1",
            senderId = "driver_1",
            senderName = "Marcus T.",
            vehicleName = "Blue F-150",
            text = "Heads up: Speed ramp ahead in 200m near the coastal bend. Drop to 30.",
            timestamp = System.currentTimeMillis() - 15000,
            type = TransmissionType.HAZARD_ALERT,
            relativePositionText = "Ahead 140m"
        ),
        RadioTransmission(
            id = "tx_2",
            senderId = "driver_2",
            senderName = "Elena R.",
            vehicleName = "Silver Outback",
            text = "Copy that Marcus, braking now. Clear road behind me.",
            timestamp = System.currentTimeMillis() - 8000,
            type = TransmissionType.CONVOY_CHECKIN,
            relativePositionText = "Behind 85m"
        ),
        RadioTransmission(
            id = "tx_3",
            senderId = "driver_3",
            senderName = "Dave K.",
            vehicleName = "Red Model Y",
            text = "Highway patrol clocking speed limit near mile marker 42.",
            timestamp = System.currentTimeMillis() - 3000,
            type = TransmissionType.SPEED_CHECK,
            relativePositionText = "Ahead 420m"
        )
    )

    /**
     * Generates dynamic vehicles positioned ahead and behind relative to the driver's current coordinates and heading.
     */
    fun generateNearbyFleet(
        driverLat: Double,
        driverLng: Double,
        driverHeading: Double,
        roadSpeedLimit: Int
    ): List<NearbyDriver> {
        val headingRad = Math.toRadians(driverHeading)
        val latPerMeter = 1.0 / 111320.0
        val lngPerMeter = 1.0 / (111320.0 * kotlin.math.cos(Math.toRadians(driverLat)))

        // Forward vector
        val forwardLat = kotlin.math.cos(headingRad)
        val forwardLng = kotlin.math.sin(headingRad)

        // Perpendicular right vector
        val rightLat = kotlin.math.sin(headingRad)
        val rightLng = -kotlin.math.cos(headingRad)

        return listOf(
            // CAR 1: Ahead in same lane, within speed limit
            NearbyDriver(
                id = "car_lead_1",
                driverName = "Marcus T.",
                vehicleName = "Blue F-150",
                latitude = driverLat + (140.0 * forwardLat * latPerMeter) + (1.5 * rightLat * latPerMeter),
                longitude = driverLng + (140.0 * forwardLng * lngPerMeter) + (1.5 * rightLng * lngPerMeter),
                speedKmh = (roadSpeedLimit - 3).toDouble(),
                speedLimitKmh = roadSpeedLimit,
                heading = driverHeading,
                distanceMeters = 140.0,
                relativePosition = RelativePosition.AHEAD,
                relativeAngleDegrees = 2.0,
                laneOffset = LaneOffset.SAME_LANE,
                channelId = "ch_19",
                isInCall = true,
                isTalking = false,
                isMuted = false,
                isVerifiedCompanion = true,
                isSimulated = true
            ),

            // CAR 2: Ahead in left lane, speeding
            NearbyDriver(
                id = "car_lead_2",
                driverName = "Dave K.",
                vehicleName = "Red Model Y",
                latitude = driverLat + (420.0 * forwardLat * latPerMeter) - (4.0 * rightLat * latPerMeter),
                longitude = driverLng + (420.0 * forwardLng * lngPerMeter) - (4.0 * rightLng * lngPerMeter),
                speedKmh = (roadSpeedLimit + 14).toDouble(),
                speedLimitKmh = roadSpeedLimit,
                heading = driverHeading,
                distanceMeters = 420.0,
                relativePosition = RelativePosition.AHEAD,
                relativeAngleDegrees = -4.5,
                laneOffset = LaneOffset.LEFT_LANE,
                channelId = "ch_19",
                isInCall = true,
                isTalking = false,
                isMuted = false,
                isSimulated = true
            ),

            // CAR 3: Ahead far, slowing down significantly under limit
            NearbyDriver(
                id = "car_lead_3",
                driverName = "Sarah J.",
                vehicleName = "Green RAV4 Hybrid",
                latitude = driverLat + (850.0 * forwardLat * latPerMeter) + (2.0 * rightLat * latPerMeter),
                longitude = driverLng + (850.0 * forwardLng * lngPerMeter) + (2.0 * rightLng * lngPerMeter),
                speedKmh = (roadSpeedLimit - 18).toDouble().coerceAtLeast(20.0),
                speedLimitKmh = roadSpeedLimit,
                heading = driverHeading,
                distanceMeters = 850.0,
                relativePosition = RelativePosition.AHEAD,
                relativeAngleDegrees = 1.0,
                laneOffset = LaneOffset.SAME_LANE,
                channelId = "ch_19",
                isInCall = true,
                isTalking = false,
                isMuted = true,
                isSimulated = true
            ),

            // CAR 4: Behind close, speeding (tailgater warning)
            NearbyDriver(
                id = "car_rear_1",
                driverName = "Elena R.",
                vehicleName = "Silver Outback",
                latitude = driverLat - (85.0 * forwardLat * latPerMeter),
                longitude = driverLng - (85.0 * forwardLng * lngPerMeter),
                speedKmh = (roadSpeedLimit + 8).toDouble(),
                speedLimitKmh = roadSpeedLimit,
                heading = driverHeading,
                distanceMeters = 85.0,
                relativePosition = RelativePosition.BEHIND,
                relativeAngleDegrees = 178.0,
                laneOffset = LaneOffset.SAME_LANE,
                channelId = "ch_19",
                isInCall = true,
                isTalking = false,
                isMuted = false,
                isVerifiedCompanion = true,
                isSimulated = true
            ),

            // CAR 5: Behind farther, in speed limit
            NearbyDriver(
                id = "car_rear_2",
                driverName = "Carlos M.",
                vehicleName = "White Tacoma",
                latitude = driverLat - (310.0 * forwardLat * latPerMeter) + (3.5 * rightLat * latPerMeter),
                longitude = driverLng - (310.0 * forwardLng * lngPerMeter) + (3.5 * rightLng * lngPerMeter),
                speedKmh = roadSpeedLimit.toDouble(),
                speedLimitKmh = roadSpeedLimit,
                heading = driverHeading,
                distanceMeters = 310.0,
                relativePosition = RelativePosition.BEHIND,
                relativeAngleDegrees = 175.0,
                laneOffset = LaneOffset.RIGHT_LANE,
                channelId = "ch_19",
                isInCall = true,
                isTalking = false,
                isMuted = false,
                isSimulated = true
            ),

            // CAR 6: Adjacent / Opposite oncoming traffic
            NearbyDriver(
                id = "car_adj_1",
                driverName = "Road Cruiser",
                vehicleName = "Black Civic",
                latitude = driverLat + (45.0 * forwardLat * latPerMeter) - (7.0 * rightLat * latPerMeter),
                longitude = driverLng + (45.0 * forwardLng * lngPerMeter) - (7.0 * rightLng * lngPerMeter),
                speedKmh = roadSpeedLimit.toDouble(),
                speedLimitKmh = roadSpeedLimit,
                heading = (driverHeading + 180.0) % 360.0,
                distanceMeters = 46.0,
                relativePosition = RelativePosition.ADJACENT,
                relativeAngleDegrees = -85.0,
                laneOffset = LaneOffset.OPPOSITE_TRAFFIC,
                channelId = "ch_19",
                isInCall = false,
                isTalking = false,
                isMuted = true,
                isSimulated = true
            )
        )
    }

    /**
     * Spawns simulated traffic vehicles positioned directly along the active [RouteCorridor],
     * eliminating robotic fixed-angle rotation when turns occur.
     */
    fun createCorridorTrafficVehicles(
        totalMeters: Double,
        roadSpeedLimit: Int
    ): List<CorridorVehicleState> {
        if (totalMeters <= 50.0) return emptyList()
        val limit = roadSpeedLimit.coerceIn(25, 110)
        return listOf(
            CorridorVehicleState(
                id = "car_corridor_lead_1",
                driverName = "Marcus T.",
                vehicleName = "Blue F-150",
                distanceMeters = (260.0).coerceAtMost(totalMeters * 0.25),
                speedKmh = (limit - 4).coerceAtLeast(30).toDouble(),
                speedLimitKmh = limit,
                direction = 1,
                lateralOffsetMeters = 1.6,
                laneOffset = LaneOffset.SAME_LANE,
                isVerifiedCompanion = true
            ),
            CorridorVehicleState(
                id = "car_corridor_slow_1",
                driverName = "Sarah J.",
                vehicleName = "Green RAV4 Hybrid",
                distanceMeters = (640.0).coerceAtMost(totalMeters * 0.55),
                speedKmh = (limit - 26).coerceIn(18, 25).toDouble(),
                speedLimitKmh = limit,
                direction = 1,
                lateralOffsetMeters = 1.8,
                laneOffset = LaneOffset.SAME_LANE,
                isMuted = true
            ),
            CorridorVehicleState(
                id = "car_corridor_fast_1",
                driverName = "Elena R.",
                vehicleName = "Silver Outback",
                distanceMeters = (120.0).coerceAtMost(totalMeters * 0.15),
                speedKmh = (limit + 8).toDouble(),
                speedLimitKmh = limit,
                direction = 1,
                lateralOffsetMeters = -2.2,
                laneOffset = LaneOffset.LEFT_LANE,
                isVerifiedCompanion = true
            ),
            CorridorVehicleState(
                id = "car_corridor_oncoming_1",
                driverName = "Express Coach",
                vehicleName = "Highway Liner",
                distanceMeters = (1250.0).coerceAtMost(totalMeters * 0.85),
                speedKmh = limit.toDouble(),
                speedLimitKmh = limit,
                direction = -1,
                lateralOffsetMeters = -3.8,
                laneOffset = LaneOffset.OPPOSITE_TRAFFIC,
                isInCall = false,
                isMuted = true
            )
        )
    }

    /**
     * Advances simulated vehicles smoothly along the route corridor proportionally to the active step.
     */
    fun advanceCorridorVehicles(
        vehicles: List<CorridorVehicleState>,
        corridor: RouteCorridor,
        userDistanceMeters: Double,
        userCruiseSpeedKmh: Int,
        userStepMeters: Double,
        roadSpeedLimit: Int
    ): List<CorridorVehicleState> {
        if (corridor.totalMeters <= 10.0) return vehicles
        val baseSpeed = userCruiseSpeedKmh.coerceAtLeast(25).toDouble()
        return vehicles.map { v ->
            val speedRatio = (v.speedKmh / baseSpeed).coerceIn(0.30, 1.45)
            val delta = v.direction * userStepMeters * speedRatio
            var nextDist = v.distanceMeters + delta

            // Recycle vehicles cleanly ahead along long corridors once far out of radar range
            val maxLead = (userDistanceMeters + 1600.0).coerceAtMost(corridor.totalMeters)
            if (v.direction < 0 && nextDist < (userDistanceMeters - 700.0) && userDistanceMeters + 900.0 < corridor.totalMeters) {
                nextDist = maxLead
            } else if (v.direction > 0 && nextDist < (userDistanceMeters - 850.0) && userDistanceMeters + 900.0 < corridor.totalMeters) {
                nextDist = (userDistanceMeters + 950.0).coerceAtMost(corridor.totalMeters)
            }

            v.copy(
                distanceMeters = nextDist.coerceIn(0.0, corridor.totalMeters),
                speedLimitKmh = roadSpeedLimit
            )
        }
    }

    /**
     * Converts route-corridor vehicle states into geo-projected [NearbyDriver] telemetry entries.
     */
    fun projectCorridorVehicles(
        vehicles: List<CorridorVehicleState>,
        corridor: RouteCorridor,
        driverLat: Double,
        driverLng: Double,
        driverHeading: Double,
        maxVisibleRangeMeters: Double = 2400.0
    ): List<NearbyDriver> {
        return vehicles.mapNotNull { v ->
            val sample = corridor.sampleAt(v.distanceMeters)
            val vehicleHeading = if (v.direction >= 0) {
                sample.headingDegrees
            } else {
                (sample.headingDegrees + 180.0) % 360.0
            }
            val (lat, lng) = corridor.applyLaneLateralOffset(
                latitude = sample.latitude,
                longitude = sample.longitude,
                headingDegrees = sample.headingDegrees,
                lateralOffsetMeters = v.lateralOffsetMeters
            )
            val telemetry = NearbyDriver.calculateRelativeTelemetry(
                driverLat = driverLat,
                driverLng = driverLng,
                driverHeading = driverHeading,
                targetLat = lat,
                targetLng = lng,
                targetSpeed = v.speedKmh,
                targetSpeedLimit = v.speedLimitKmh,
                targetHeading = vehicleHeading,
                id = v.id,
                driverName = v.driverName,
                vehicleName = v.vehicleName,
                channelId = v.channelId,
                isMuted = v.isMuted,
                isVerifiedCompanion = v.isVerifiedCompanion,
                isSimulated = true
            ).copy(laneOffset = if (v.direction < 0) LaneOffset.OPPOSITE_TRAFFIC else v.laneOffset)

            if (telemetry.distanceMeters <= maxVisibleRangeMeters) telemetry else null
        }
    }
}
