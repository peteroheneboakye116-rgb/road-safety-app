package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val totalPins: Long = 0L,
    val totalTrips: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "userId" to userId,
            "displayName" to displayName,
            "avatarUrl" to avatarUrl,
            "bio" to bio,
            "totalPins" to totalPins,
            "totalTrips" to totalTrips
        )
    }
}

@IgnoreExtraProperties
data class CompanionLocation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val itineraryId: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedKmh: Double = 0.0,
    val heading: Double = 0.0,
    val speedLimitKmh: Int = 60,
    val vehicleName: String = "Vehicle",
    val channelId: String = "Channel 19",
    val isTalking: Boolean = false,
    val isMuted: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "userId" to userId,
            "userName" to userName,
            "itineraryId" to itineraryId,
            "latitude" to latitude,
            "longitude" to longitude,
            "speedKmh" to speedKmh,
            "heading" to heading,
            "speedLimitKmh" to speedLimitKmh,
            "vehicleName" to vehicleName,
            "channelId" to channelId,
            "isTalking" to isTalking,
            "isMuted" to isMuted
        )
    }
}
