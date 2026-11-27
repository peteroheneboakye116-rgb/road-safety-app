package com.example.data.model

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Relative spatial position of a vehicle in relation to the driver's vehicle heading.
 */
enum class RelativePosition(val label: String) {
    AHEAD("Ahead"),
    BEHIND("Behind"),
    ADJACENT("Adjacent")
}

/**
 * Estimated lane or lateral offset relative to the current vehicle.
 */
enum class LaneOffset(val label: String) {
    SAME_LANE("Same Path"),
    LEFT_LANE("Left Lane"),
    RIGHT_LANE("Right Lane"),
    OPPOSITE_TRAFFIC("Opposite Traffic")
}

/**
 * Represents a nearby vehicle tracked via vehicle-to-vehicle telemetry.
 */
data class NearbyDriver(
    val id: String,
    val driverName: String,
    val vehicleName: String,
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val speedLimitKmh: Int,
    val heading: Double,
    val distanceMeters: Double,
    val relativePosition: RelativePosition,
    val relativeAngleDegrees: Double,
    val laneOffset: LaneOffset = LaneOffset.SAME_LANE,
    val channelId: String = "Channel 19",
    val isInCall: Boolean = true,
    val isTalking: Boolean = false,
    val isMuted: Boolean = false,
    val isVerifiedCompanion: Boolean = false,
    val isSimulated: Boolean = false
) {
    val speedDeltaKmh: Double
        get() = speedKmh - speedLimitKmh

    val isSpeeding: Boolean
        get() = speedKmh > (speedLimitKmh + 5)

    val isSignificantlyUnderLimit: Boolean
        get() = speedKmh < (speedLimitKmh - 15) && speedKmh > 5

    val formattedDistance: String
        get() = if (distanceMeters < 1000) {
            "${distanceMeters.toInt()} m"
        } else {
            String.format("%.1f km", distanceMeters / 1000.0)
        }

    val statusDescription: String
        get() = when {
            isSpeeding -> "+${speedDeltaKmh.toInt()} km/h over limit"
            isSignificantlyUnderLimit -> "${abs(speedDeltaKmh).toInt()} km/h under limit"
            else -> "In speed limit"
        }

    fun relativeSpeedLabel(userSpeedKmh: Int): String {
        val diff = speedKmh.toInt() - userSpeedKmh
        return when {
            diff >= 3 -> "+$diff km/h faster"
            diff <= -3 -> "${abs(diff)} km/h slower"
            else -> "Matching speed"
        }
    }

    companion object {
        /**
         * Calculates relative position, bearing, and distance between driver and another vehicle.
         */
        fun calculateRelativeTelemetry(
            driverLat: Double,
            driverLng: Double,
            driverHeading: Double,
            targetLat: Double,
            targetLng: Double,
            targetSpeed: Double,
            targetSpeedLimit: Int,
            targetHeading: Double,
            id: String,
            driverName: String,
            vehicleName: String,
            channelId: String = "Channel 19",
            isTalking: Boolean = false,
            isMuted: Boolean = false,
            isVerifiedCompanion: Boolean = false,
            isSimulated: Boolean = false
        ): NearbyDriver {
            val distMeters = computeHaversineDistanceMeters(driverLat, driverLng, targetLat, targetLng)
            val trueBearing = computeInitialBearingDegrees(driverLat, driverLng, targetLat, targetLng)

            // Normalize relative angle from -180 to +180 relative to driver's heading
            var relAngle = (trueBearing - driverHeading) % 360.0
            if (relAngle > 180.0) relAngle -= 360.0
            if (relAngle < -180.0) relAngle += 360.0

            val position = when {
                abs(relAngle) <= 65.0 -> RelativePosition.AHEAD
                abs(relAngle) >= 115.0 -> RelativePosition.BEHIND
                else -> RelativePosition.ADJACENT
            }

            // Estimate lane offset based on heading alignment and cross angle
            val headingDiff = abs((targetHeading - driverHeading + 360.0) % 360.0)
            val lane = when {
                headingDiff in 135.0..225.0 -> LaneOffset.OPPOSITE_TRAFFIC
                relAngle < -12.0 -> LaneOffset.LEFT_LANE
                relAngle > 12.0 -> LaneOffset.RIGHT_LANE
                else -> LaneOffset.SAME_LANE
            }

            return NearbyDriver(
                id = id,
                driverName = driverName,
                vehicleName = vehicleName,
                latitude = targetLat,
                longitude = targetLng,
                speedKmh = targetSpeed,
                speedLimitKmh = targetSpeedLimit,
                heading = targetHeading,
                distanceMeters = distMeters,
                relativePosition = position,
                relativeAngleDegrees = relAngle,
                laneOffset = lane,
                channelId = channelId,
                isInCall = true,
                isTalking = isTalking,
                isMuted = isMuted,
                isVerifiedCompanion = isVerifiedCompanion,
                isSimulated = isSimulated
            )
        }

        private fun computeHaversineDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadius = 6371000.0 // meters
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                    cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                    sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
            return earthRadius * c
        }

        private fun computeInitialBearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val phi1 = Math.toRadians(lat1)
            val phi2 = Math.toRadians(lat2)
            val deltaLambda = Math.toRadians(lon2 - lon1)
            val y = sin(deltaLambda) * cos(phi2)
            val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
            val bearingRad = atan2(y, x)
            return (Math.toDegrees(bearingRad) + 360.0) % 360.0
        }
    }
}
