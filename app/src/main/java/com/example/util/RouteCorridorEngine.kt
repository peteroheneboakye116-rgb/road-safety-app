package com.example.util

import com.example.data.model.LaneOffset
import com.example.data.model.Waypoint
import com.example.ui.map.MapProjection
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

data class CorridorSample(
    val latitude: Double,
    val longitude: Double,
    val cumulativeMeters: Double,
    val headingDegrees: Double,
    val legIndex: Int,
    val legName: String
)

data class CorridorPosition(
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val headingDegrees: Double,
    val progressFraction: Float,
    val legIndex: Int,
    val legName: String,
    val nextWaypointName: String?,
    val remainingMetersToNextWaypoint: Double
)

data class CorridorProjection(
    val position: CorridorPosition,
    val crossTrackMeters: Double
)

data class CorridorVehicleState(
    val id: String,
    val driverName: String,
    val vehicleName: String,
    val distanceMeters: Double,
    val speedKmh: Double,
    val speedLimitKmh: Int,
    val direction: Int, // +1 same direction along corridor, -1 oncoming opposite direction
    val lateralOffsetMeters: Double, // + right of travel vector, - left of travel vector
    val laneOffset: LaneOffset,
    val channelId: String = "ch_19",
    val isInCall: Boolean = true,
    val isMuted: Boolean = false,
    val isVerifiedCompanion: Boolean = false
)

class RouteCorridor(
    val waypoints: List<Waypoint>,
    val samples: List<CorridorSample>,
    val waypointDistancesMeters: List<Double>,
    val totalMeters: Double
) {
    fun sampleAt(distanceMeters: Double): CorridorPosition {
        if (samples.isEmpty()) {
            val fallback = waypoints.firstOrNull()
            return CorridorPosition(
                latitude = fallback?.latitude ?: 0.0,
                longitude = fallback?.longitude ?: 0.0,
                distanceMeters = 0.0,
                headingDegrees = 0.0,
                progressFraction = 0f,
                legIndex = 0,
                legName = fallback?.name ?: "",
                nextWaypointName = waypoints.getOrNull(1)?.name ?: fallback?.name,
                remainingMetersToNextWaypoint = 0.0
            )
        }
        if (samples.size == 1 || totalMeters <= 0.0) {
            val only = samples.first()
            return CorridorPosition(
                latitude = only.latitude,
                longitude = only.longitude,
                distanceMeters = 0.0,
                headingDegrees = only.headingDegrees,
                progressFraction = 1f,
                legIndex = 0,
                legName = only.legName,
                nextWaypointName = waypoints.lastOrNull()?.name,
                remainingMetersToNextWaypoint = 0.0
            )
        }

        val clamped = distanceMeters.coerceIn(0.0, totalMeters)

        // Binary search for bracketing sample index
        var low = 0
        var high = samples.lastIndex
        while (low < high - 1) {
            val mid = (low + high) ushr 1
            if (samples[mid].cumulativeMeters <= clamped) {
                low = mid
            } else {
                high = mid
            }
        }

        val a = samples[low]
        val b = samples[high]
        val span = (b.cumulativeMeters - a.cumulativeMeters).coerceAtLeast(1e-6)
        val fraction = ((clamped - a.cumulativeMeters) / span).coerceIn(0.0, 1.0)

        val lat = a.latitude + (b.latitude - a.latitude) * fraction
        val lng = a.longitude + (b.longitude - a.longitude) * fraction
        val heading = RouteCorridorEngine.lerpHeadingDegrees(a.headingDegrees, b.headingDegrees, fraction)
        val progress = (clamped / totalMeters).toFloat().coerceIn(0f, 1f)

        val nextWpIdx = waypointDistancesMeters.indexOfFirst { it > clamped + 1.0 }
            .let { idx -> if (idx >= 0) idx else waypoints.lastIndex }
        val nextWp = waypoints.getOrNull(nextWpIdx)
        val nextDist = (waypointDistancesMeters.getOrNull(nextWpIdx) ?: totalMeters) - clamped

        return CorridorPosition(
            latitude = lat,
            longitude = lng,
            distanceMeters = clamped,
            headingDegrees = heading,
            progressFraction = progress,
            legIndex = a.legIndex,
            legName = a.legName,
            nextWaypointName = nextWp?.name,
            remainingMetersToNextWaypoint = nextDist.coerceAtLeast(0.0)
        )
    }

    /**
     * Projects any geographic coordinate onto the closest segment along this corridor.
     */
    fun projectLocation(latitude: Double, longitude: Double): CorridorProjection {
        if (samples.isEmpty()) {
            return CorridorProjection(sampleAt(0.0), Double.MAX_VALUE)
        }
        if (samples.size == 1) {
            val only = samples.first()
            val distM = MapProjection.calculateDistanceKm(latitude, longitude, only.latitude, only.longitude) * 1000.0
            return CorridorProjection(sampleAt(0.0), distM)
        }

        var bestSegIdx = 0
        var bestT = 0.0
        var bestDistMeters = Double.MAX_VALUE

        for (i in 0 until samples.lastIndex) {
            val a = samples[i]
            val b = samples[i + 1]
            val cosLat = cos(Math.toRadians(a.latitude)).coerceAtLeast(0.15)
            val bx = (b.longitude - a.longitude) * 111320.0 * cosLat
            val by = (b.latitude - a.latitude) * 111320.0
            val px = (longitude - a.longitude) * 111320.0 * cosLat
            val py = (latitude - a.latitude) * 111320.0
            val lenSq = bx * bx + by * by
            val t = if (lenSq > 1e-6) ((px * bx + py * by) / lenSq).coerceIn(0.0, 1.0) else 0.0
            val projLat = a.latitude + (b.latitude - a.latitude) * t
            val projLng = a.longitude + (b.longitude - a.longitude) * t
            val distM = MapProjection.calculateDistanceKm(latitude, longitude, projLat, projLng) * 1000.0
            if (distM < bestDistMeters) {
                bestDistMeters = distM
                bestSegIdx = i
                bestT = t
            }
        }

        val segA = samples[bestSegIdx]
        val segB = samples[bestSegIdx + 1]
        val projectedDistMeters = segA.cumulativeMeters + (segB.cumulativeMeters - segA.cumulativeMeters) * bestT
        return CorridorProjection(
            position = sampleAt(projectedDistMeters),
            crossTrackMeters = bestDistMeters
        )
    }

    /**
     * Offsets a corridor coordinate perpendicularly in road lanes (positive = right lane, negative = opposite/left lane).
     */
    fun applyLaneLateralOffset(
        latitude: Double,
        longitude: Double,
        headingDegrees: Double,
        lateralOffsetMeters: Double
    ): Pair<Double, Double> {
        if (kotlin.math.abs(lateralOffsetMeters) < 0.05) return latitude to longitude
        val headingRad = Math.toRadians(headingDegrees)
        val rightLatVec = -sin(headingRad)
        val rightLngVec = cos(headingRad)
        val latPerMeter = 1.0 / 111320.0
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.15)
        val lngPerMeter = 1.0 / (111320.0 * cosLat)

        val newLat = (latitude + lateralOffsetMeters * rightLatVec * latPerMeter).coerceIn(-85.0, 85.0)
        val newLng = (longitude + lateralOffsetMeters * rightLngVec * lngPerMeter).coerceIn(-180.0, 180.0)
        return newLat to newLng
    }
}

object RouteCorridorEngine {

    fun buildCorridor(
        waypoints: List<Waypoint>,
        sampleSpacingMeters: Double = 180.0
    ): RouteCorridor {
        if (waypoints.isEmpty()) {
            return RouteCorridor(emptyList(), emptyList(), emptyList(), 0.0)
        }
        if (waypoints.size == 1) {
            val wp = waypoints.first()
            return RouteCorridor(
                waypoints = waypoints,
                samples = listOf(CorridorSample(wp.latitude, wp.longitude, 0.0, 0.0, 0, wp.name)),
                waypointDistancesMeters = listOf(0.0),
                totalMeters = 0.0
            )
        }

        val samples = mutableListOf<CorridorSample>()
        val waypointDistances = MutableList(waypoints.size) { 0.0 }
        var cumulativeMeters = 0.0
        val safeSpacing = sampleSpacingMeters.coerceAtLeast(25.0)

        for (i in 0 until waypoints.lastIndex) {
            val from = waypoints[i]
            val to = waypoints[i + 1]
            val legMeters = (MapProjection.calculateDistanceKm(
                from.latitude, from.longitude,
                to.latitude, to.longitude
            ) * 1000.0).coerceAtLeast(1.0)
            val heading = bearingDegrees(from.latitude, from.longitude, to.latitude, to.longitude)
            val legName = "${from.name} -> ${to.name}"
            val subSteps = ceil(legMeters / safeSpacing).toInt().coerceIn(8, 360)

            waypointDistances[i] = cumulativeMeters

            for (s in 0 until subSteps) {
                val frac = s.toDouble() / subSteps.toDouble()
                val lat = from.latitude + (to.latitude - from.latitude) * frac
                val lng = from.longitude + (to.longitude - from.longitude) * frac
                val dist = cumulativeMeters + legMeters * frac
                samples.add(
                    CorridorSample(
                        latitude = lat,
                        longitude = lng,
                        cumulativeMeters = dist,
                        headingDegrees = heading,
                        legIndex = i,
                        legName = legName
                    )
                )
            }
            cumulativeMeters += legMeters
        }

        val lastWp = waypoints.last()
        waypointDistances[waypoints.lastIndex] = cumulativeMeters
        val lastHeading = samples.lastOrNull()?.headingDegrees ?: 0.0
        val lastLegName = samples.lastOrNull()?.legName ?: lastWp.name
        samples.add(
            CorridorSample(
                latitude = lastWp.latitude,
                longitude = lastWp.longitude,
                cumulativeMeters = cumulativeMeters,
                headingDegrees = lastHeading,
                legIndex = (waypoints.lastIndex - 1).coerceAtLeast(0),
                legName = lastLegName
            )
        )

        return RouteCorridor(
            waypoints = waypoints,
            samples = samples,
            waypointDistancesMeters = waypointDistances,
            totalMeters = cumulativeMeters
        )
    }

    fun bearingDegrees(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): Double {
        if (kotlin.math.abs(fromLat - toLat) < 1e-8 && kotlin.math.abs(fromLng - toLng) < 1e-8) {
            return 0.0
        }
        val dLng = Math.toRadians(toLng - fromLng)
        val lat1 = Math.toRadians(fromLat)
        val lat2 = Math.toRadians(toLat)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun lerpHeadingDegrees(fromDeg: Double, toDeg: Double, fraction: Double): Double {
        val f = fraction.coerceIn(0.0, 1.0)
        val delta = ((toDeg - fromDeg + 540.0) % 360.0) - 180.0
        return (fromDeg + delta * f + 360.0) % 360.0
    }
}
