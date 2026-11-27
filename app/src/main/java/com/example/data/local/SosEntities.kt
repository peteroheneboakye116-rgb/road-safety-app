package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Trusted emergency contact stored locally in Room SQLite so SOS dispatch works even offline.
 */
@Entity(tableName = "emergency_contacts")
data class EmergencyContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteId: String = "",
    val name: String,
    val phoneNumber: String,
    val relationship: String = "Family",
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Persisted SOS emergency event with live GPS coordinates, contact sharing summary,
 * and local audio recording path for incident documentation.
 */
@Entity(tableName = "sos_incidents")
data class SosIncidentEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Int = 0,
    val audioFilePath: String? = null,
    val durationSeconds: Int = 0,
    val sharedContactsSummary: String = "",
    val sharedContactsCount: Int = 0,
    val mapsShareUrl: String = "",
    val status: String = "ACTIVE" // ACTIVE, COMPLETED
)
