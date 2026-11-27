package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class Waypoint(
    val id: String = "",
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val orderIndex: Int = 0,
    val category: String = "Stop",
    val stopNotes: String = "",
    val stayMinutes: Int = 30
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "id" to id,
            "name" to name,
            "latitude" to latitude,
            "longitude" to longitude,
            "orderIndex" to orderIndex,
            "category" to category,
            "stopNotes" to stopNotes,
            "stayMinutes" to stayMinutes
        )
    }
}

@IgnoreExtraProperties
data class RoadTripItinerary(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val title: String = "",
    val description: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val waypoints: List<Map<String, Any?>> = emptyList(),
    val totalDistanceKm: Double = 0.0,
    val estimatedDurationHours: Double = 0.0,
    val sharedWithUserIds: List<String> = emptyList(),
    val shareCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun getTypedWaypoints(): List<Waypoint> {
        return waypoints.map { map ->
            Waypoint(
                id = map["id"] as? String ?: "",
                name = map["name"] as? String ?: "Waypoint",
                latitude = (map["latitude"] as? Number)?.toDouble() ?: 0.0,
                longitude = (map["longitude"] as? Number)?.toDouble() ?: 0.0,
                orderIndex = (map["orderIndex"] as? Number)?.toInt() ?: 0,
                category = map["category"] as? String ?: "Stop",
                stopNotes = map["stopNotes"] as? String ?: "",
                stayMinutes = (map["stayMinutes"] as? Number)?.toInt() ?: 30
            )
        }.sortedBy { it.orderIndex }
    }

    fun toMap(): Map<String, Any?> {
        return mapOf(
            "userId" to userId,
            "authorName" to authorName,
            "title" to title,
            "description" to description,
            "startDate" to startDate,
            "endDate" to endDate,
            "waypoints" to waypoints,
            "totalDistanceKm" to totalDistanceKm,
            "estimatedDurationHours" to estimatedDurationHours,
            "sharedWithUserIds" to sharedWithUserIds,
            "shareCode" to shareCode
        )
    }
}
