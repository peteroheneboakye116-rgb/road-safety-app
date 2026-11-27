package com.example.util

import com.example.data.local.EmergencyContactEntity
import com.example.data.model.CompanionLocation
import com.example.data.model.RadioTransmission
import com.example.data.model.RemoteRadioTransmission
import com.example.data.model.RoadColleague
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure utility functions for proximity radio filtering, distance formatting,
 * and assembling the road colleague directory from live beacons and saved contacts.
 */
object RoadRadioHelper {

    fun calculateDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        if ((lat1 == 0.0 && lon1 == 0.0) || (lat2 == 0.0 && lon2 == 0.0)) return Double.MAX_VALUE
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }

    fun formatCompactDistance(distanceMeters: Double): String {
        if (distanceMeters == Double.MAX_VALUE || distanceMeters.isNaN()) return "Nearby"
        return if (distanceMeters < 1000.0) {
            "${distanceMeters.toInt()}m away"
        } else {
            String.format("%.1f km away", distanceMeters / 1000.0)
        }
    }

    fun mapAndFilterTransmissions(
        remoteList: List<RemoteRadioTransmission>,
        localFallback: List<RadioTransmission>,
        userLat: Double,
        userLng: Double,
        activeChannelId: String,
        maxRadiusMeters: Double,
        proximityOnly: Boolean
    ): List<RadioTransmission> {
        val remoteMapped = remoteList.mapNotNull { remote ->
            val dist = calculateDistanceMeters(userLat, userLng, remote.latitude, remote.longitude)
            if (proximityOnly && dist != Double.MAX_VALUE && dist > maxRadiusMeters) {
                return@mapNotNull null
            }
            val posLabel = if (remote.userId.isNotBlank() && dist < 35.0) {
                "My Vehicle"
            } else {
                formatCompactDistance(dist)
            }
            remote.toUiModel(relativePositionLabel = posLabel)
        }

        val combined = mutableListOf<RadioTransmission>()
        val seenIds = HashSet<String>()
        remoteMapped.forEach { tx ->
            if (seenIds.add(tx.id)) combined.add(tx)
        }
        localFallback.filter { it.channelId == activeChannelId || it.channelId.isBlank() }.forEach { tx ->
            if (seenIds.add(tx.id)) combined.add(tx)
        }
        return combined.sortedBy { it.timestamp }.takeLast(40)
    }

    fun buildRoadColleagues(
        currentUid: String?,
        userLat: Double,
        userLng: Double,
        companionLocations: List<CompanionLocation>,
        savedContacts: List<EmergencyContactEntity>
    ): List<RoadColleague> {
        val list = mutableListOf<RoadColleague>()
        val seenUids = HashSet<String>()

        // 1. Live signed-in app colleagues broadcasting location/radio beacons
        companionLocations
            .filter { it.userId.isNotBlank() && it.userId != currentUid }
            .forEach { comp ->
                if (seenUids.add(comp.userId)) {
                    val distMeters = calculateDistanceMeters(userLat, userLng, comp.latitude, comp.longitude)
                    list.add(
                        RoadColleague(
                            id = "app_${comp.userId}",
                            userId = comp.userId,
                            name = comp.userName.ifBlank { "App Colleague" },
                            vehicleName = comp.vehicleName.ifBlank { "Connected Vehicle" },
                            distanceLabel = formatCompactDistance(distMeters),
                            phoneNumber = null,
                            isLiveAppUser = true,
                            isOnlineOnRadio = !comp.isMuted,
                            channelId = comp.channelId.ifBlank { "Channel 19" },
                            speedKmh = comp.speedKmh.toInt().coerceAtLeast(0)
                        )
                    )
                }
            }

        // 2. Saved road contacts / colleagues (phone dial fallback available)
        savedContacts.forEach { contact ->
            val remoteUid = contact.remoteId?.takeIf { it.isNotBlank() && it != currentUid }
            val matchedLive = if (remoteUid != null) {
                list.indexOfFirst { it.userId == remoteUid }
            } else {
                list.indexOfFirst { it.name.equals(contact.name, ignoreCase = true) }
            }
            if (matchedLive >= 0) {
                val existing = list[matchedLive]
                list[matchedLive] = existing.copy(phoneNumber = contact.phoneNumber)
            } else {
                list.add(
                    RoadColleague(
                        id = "contact_${contact.id}",
                        userId = null,
                        name = contact.name,
                        vehicleName = contact.relationship.ifBlank { "Saved Colleague" },
                        distanceLabel = "Phone Contact",
                        phoneNumber = contact.phoneNumber,
                        isLiveAppUser = false,
                        isOnlineOnRadio = false,
                        channelId = "Phone Line"
                    )
                )
            }
        }

        return list
    }
}
