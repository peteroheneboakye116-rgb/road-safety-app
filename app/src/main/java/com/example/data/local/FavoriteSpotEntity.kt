package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Custom marker icon types available for favorite spots.
 */
enum class CustomMarkerIcon(val id: String, val label: String, val emoji: String) {
    STAR("STAR", "Star View", "⭐"),
    HEART("HEART", "Favorite", "❤️"),
    CAMP("CAMP", "Campsite", "🏕️"),
    CAMERA("CAMERA", "Photo Point", "📸"),
    COFFEE("COFFEE", "Cafe", "☕"),
    MOUNTAIN("MOUNTAIN", "Mountain", "⛰️"),
    BEACH("BEACH", "Beach & Cove", "🏖️"),
    GAS("GAS", "Fuel & EV", "⛽")
}

/**
 * Entity representing a favorite location saved directly in the on-device local Room SQLite database.
 */
@Entity(tableName = "favorite_spots")
data class FavoriteSpotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val category: String = "Favorite Spot",
    val latitude: Double,
    val longitude: Double,
    val customIcon: String = CustomMarkerIcon.STAR.id,
    val markerColorHex: String = "#0284C7",
    val createdAt: Long = System.currentTimeMillis()
)
