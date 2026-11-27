package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class TravelPin(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Scenic View",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val rating: Double = 5.0,
    val tags: List<String> = emptyList(),
    val photoUrl: String = "",
    val shared: Boolean = true,
    val shareCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>(
            "userId" to userId,
            "authorName" to authorName,
            "title" to title,
            "description" to description,
            "category" to category,
            "latitude" to latitude,
            "longitude" to longitude,
            "rating" to rating,
            "tags" to tags,
            "shared" to shared,
            "shareCode" to shareCode
        )
        if (photoUrl.isNotBlank()) {
            map["photoUrl"] = photoUrl
        }
        return map
    }
}
