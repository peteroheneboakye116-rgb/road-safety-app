package com.example.util

import com.example.data.model.RoadTripItinerary
import com.example.ui.map.MapProjection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

enum class ArrivalStatus(val label: String) {
    NOT_STARTED("Ready to Depart"),
    EN_ROUTE("En Route"),
    APPROACHING("Arriving Soon"),
    ARRIVED("Arrived")
}

data class RouteTravelProgress(
    val itineraryId: String,
    val routeTitle: String,
    val destinationName: String,
    val nextStopName: String?,
    val distanceTraveledKm: Double,
    val distanceRemainingKm: Double,
    val totalDistanceKm: Double,
    val progressFraction: Float,
    val estimatedMinutesRemaining: Int,
    val estimatedArrivalTimeFormatted: String,
    val arrivalStatus: ArrivalStatus,
    val currentSpeedKmh: Int,
    val isOffRoute: Boolean = false,
    val completedStopsCount: Int = 0,
    val totalStopsCount: Int = 0
)

object RouteProgressTracker {

    private const val DEFAULT_CRUISE_SPEED_KMH = 55.0
    private const val ARRIVED_DISTANCE_METERS = 250.0
    private const val APPROACHING_DISTANCE_METERS = 2000.0
    private const val OFF_ROUTE_THRESHOLD_METERS = 5000.0

    fun calculate(
        itinerary: RoadTripItinerary,
        corridor: RouteCorridor,
        userLat: Double?,
        userLng: Double?,
        currentSpeedKmh: Int,
        overrideCorridorDistanceMeters: Double? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): RouteTravelProgress {
        val waypoints = itinerary.getTypedWaypoints()
        val destinationName = waypoints.lastOrNull()?.name ?: itinerary.title
        val corridorTotalMeters = corridor.totalMeters.coerceAtLeast(0.0)
        val totalDistanceKm = if (corridorTotalMeters > 0.0) {
            corridorTotalMeters / 1000.0
        } else {
            itinerary.totalDistanceKm.coerceAtLeast(0.0)
        }

        val (corridorPosition, crossTrackMeters) = when {
            overrideCorridorDistanceMeters != null -> {
                corridor.sampleAt(overrideCorridorDistanceMeters.coerceIn(0.0, corridorTotalMeters)) to 0.0
            }
            userLat != null && userLng != null -> {
                val projection = corridor.projectLocation(userLat, userLng)
                projection.position to projection.crossTrackMeters
            }
            else -> {
                corridor.sampleAt(0.0) to 0.0
            }
        }

        val traveledMeters = corridorPosition.distanceMeters.coerceIn(0.0, corridorTotalMeters)
        val traveledKm = (traveledMeters / 1000.0).coerceIn(0.0, totalDistanceKm)
        val remainingKm = (totalDistanceKm - traveledKm).coerceAtLeast(0.0)
        val remainingMeters = remainingKm * 1000.0
        val progressFraction = if (totalDistanceKm > 0.0) {
            (traveledKm / totalDistanceKm).toFloat().coerceIn(0f, 1f)
        } else {
            if (waypoints.isNotEmpty()) 1f else 0f
        }

        val distToFinalWaypointMeters = if (userLat != null && userLng != null && waypoints.isNotEmpty()) {
            MapProjection.calculateDistanceKm(
                userLat,
                userLng,
                waypoints.last().latitude,
                waypoints.last().longitude
            ) * 1000.0
        } else {
            remainingMeters
        }

        val isOffRoute = overrideCorridorDistanceMeters == null &&
            userLat != null &&
            userLng != null &&
            waypoints.size >= 2 &&
            crossTrackMeters > OFF_ROUTE_THRESHOLD_METERS

        val arrivalStatus = when {
            waypoints.isEmpty() -> ArrivalStatus.NOT_STARTED
            remainingMeters <= ARRIVED_DISTANCE_METERS ||
                (progressFraction >= 0.995f && distToFinalWaypointMeters <= 500.0) -> ArrivalStatus.ARRIVED
            remainingMeters <= APPROACHING_DISTANCE_METERS ||
                (progressFraction >= 0.85f && totalDistanceKm > 0.5) -> ArrivalStatus.APPROACHING
            traveledMeters >= 50.0 || currentSpeedKmh >= 3 || overrideCorridorDistanceMeters != null -> ArrivalStatus.EN_ROUTE
            else -> ArrivalStatus.NOT_STARTED
        }

        val routeBaselineKmh = if (itinerary.totalDistanceKm > 0.0 && itinerary.estimatedDurationHours > 0.0) {
            (itinerary.totalDistanceKm / itinerary.estimatedDurationHours).coerceIn(25.0, 110.0)
        } else {
            DEFAULT_CRUISE_SPEED_KMH
        }
        val effectiveSpeedKmh = if (currentSpeedKmh >= 10) {
            (currentSpeedKmh * 0.65 + routeBaselineKmh * 0.35).coerceIn(15.0, 130.0)
        } else {
            routeBaselineKmh
        }

        val estimatedMinutesRemaining = if (arrivalStatus == ArrivalStatus.ARRIVED || remainingKm <= 0.01) {
            0
        } else {
            ceil((remainingKm / effectiveSpeedKmh) * 60.0).toInt().coerceAtLeast(1)
        }

        val etaText = if (arrivalStatus == ArrivalStatus.ARRIVED) {
            "Arrived"
        } else {
            val arrivalDate = Date(nowMillis + estimatedMinutesRemaining * 60_000L)
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(arrivalDate)
        }

        val completedStops = corridor.waypointDistancesMeters
            .count { it <= traveledMeters + 150.0 }
            .coerceIn(0, waypoints.size)

        return RouteTravelProgress(
            itineraryId = itinerary.id,
            routeTitle = itinerary.title,
            destinationName = destinationName,
            nextStopName = corridorPosition.nextWaypointName,
            distanceTraveledKm = traveledKm,
            distanceRemainingKm = remainingKm,
            totalDistanceKm = totalDistanceKm,
            progressFraction = progressFraction,
            estimatedMinutesRemaining = estimatedMinutesRemaining,
            estimatedArrivalTimeFormatted = etaText,
            arrivalStatus = arrivalStatus,
            currentSpeedKmh = currentSpeedKmh,
            isOffRoute = isOffRoute,
            completedStopsCount = completedStops,
            totalStopsCount = waypoints.size
        )
    }

    fun formatDistanceKm(km: Double): String {
        val safeKm = km.coerceAtLeast(0.0)
        return if (safeKm > 0.0 && safeKm < 1.0) {
            "${(safeKm * 1000.0).toInt()} m"
        } else {
            String.format(Locale.US, "%.1f km", safeKm)
        }
    }

    fun formatDurationMinutes(minutes: Int): String {
        val safeMin = minutes.coerceAtLeast(0)
        return when {
            safeMin == 0 -> "0 min"
            safeMin < 60 -> "$safeMin min"
            else -> {
                val hrs = safeMin / 60
                val rem = safeMin % 60
                if (rem == 0) "${hrs}h" else "${hrs}h ${rem}m"
            }
        }
    }
}
