package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.RoadTripItinerary
import com.example.data.model.Waypoint

/**
 * Room Entity for storing raw raster map tiles (PNG/JPEG bytes) for offline map rendering.
 * Keyed uniquely by "${layerName}_${zoom}_${x}_${y}".
 */
@Entity(
    tableName = "cached_map_tiles",
    indices = [
        Index(value = ["itineraryId"]),
        Index(value = ["regionId"]),
        Index(value = ["cachedAt"])
    ]
)
data class CachedMapTileEntity(
    @PrimaryKey
    val tileKey: String,
    val layerName: String,
    val zoom: Int,
    val x: Int,
    val y: Int,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB)
    val tileBytes: ByteArray,
    val sizeBytes: Int = tileBytes.size,
    val itineraryId: String? = null,
    val regionId: String? = null,
    val cachedAt: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as CachedMapTileEntity
        if (tileKey != other.tileKey) return false
        if (layerName != other.layerName) return false
        if (zoom != other.zoom) return false
        if (x != other.x) return false
        if (y != other.y) return false
        if (!tileBytes.contentEquals(other.tileBytes)) return false
        if (sizeBytes != other.sizeBytes) return false
        if (itineraryId != other.itineraryId) return false
        if (regionId != other.regionId) return false
        if (cachedAt != other.cachedAt) return false
        return true
    }

    override fun hashCode(): Int {
        var result = tileKey.hashCode()
        result = 31 * result + layerName.hashCode()
        result = 31 * result + zoom
        result = 31 * result + x
        result = 31 * result + y
        result = 31 * result + tileBytes.contentHashCode()
        result = 31 * result + sizeBytes
        result = 31 * result + (itineraryId?.hashCode() ?: 0)
        result = 31 * result + (regionId?.hashCode() ?: 0)
        result = 31 * result + cachedAt.hashCode()
        return result
    }
}

/**
 * Room Entity storing itinerary summary metadata so saved road trips remain accessible offline.
 */
@Entity(tableName = "cached_itineraries")
data class CachedItineraryEntity(
    @PrimaryKey
    val id: String,
    val userId: String = "",
    val title: String,
    val description: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val totalDistanceKm: Double = 0.0,
    val estimatedDurationHours: Double = 0.0,
    val shareCode: String = "",
    val authorName: String = "",
    val tilesCachedCount: Int = 0,
    val cachedAt: Long = System.currentTimeMillis()
)

/**
 * Room Entity storing ordered route coordinates / waypoints for an offline itinerary.
 * Cascades on parent itinerary deletion so orphaned route points are cleaned up automatically.
 */
@Entity(
    tableName = "cached_route_coordinates",
    foreignKeys = [
        ForeignKey(
            entity = CachedItineraryEntity::class,
            parentColumns = ["id"],
            childColumns = ["itineraryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["itineraryId"])]
)
data class CachedRouteCoordinateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val itineraryId: String,
    val waypointId: String,
    val orderIndex: Int,
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val stopNotes: String = "",
    val stayMinutes: Int = 30
)

/**
 * Joined Room projection pairing a cached itinerary with all of its ordered route coordinates.
 */
data class CachedItineraryWithCoordinates(
    @Embedded val itinerary: CachedItineraryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "itineraryId"
    )
    val coordinates: List<CachedRouteCoordinateEntity>
) {
    fun toRoadTripItinerary(): RoadTripItinerary {
        val sortedWaypoints = coordinates.sortedBy { it.orderIndex }.map { coord ->
            Waypoint(
                id = coord.waypointId,
                name = coord.name,
                latitude = coord.latitude,
                longitude = coord.longitude,
                orderIndex = coord.orderIndex,
                category = coord.category,
                stopNotes = coord.stopNotes,
                stayMinutes = coord.stayMinutes
            ).toMap()
        }
        return RoadTripItinerary(
            id = itinerary.id,
            userId = itinerary.userId,
            authorName = itinerary.authorName,
            title = itinerary.title,
            description = itinerary.description,
            startDate = itinerary.startDate,
            endDate = itinerary.endDate,
            waypoints = sortedWaypoints,
            totalDistanceKm = itinerary.totalDistanceKm,
            estimatedDurationHours = itinerary.estimatedDurationHours,
            shareCode = itinerary.shareCode
        )
    }
}

/**
 * Room Entity representing a geographic map region cached for offline navigation.
 */
@Entity(tableName = "cached_map_regions")
data class CachedMapRegionEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val centerLat: Double,
    val centerLng: Double,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double,
    val radiusKm: Double,
    val minZoom: Int,
    val maxZoom: Int,
    val layerName: String,
    val tileCount: Int = 0,
    val sizeBytes: Long = 0L,
    val status: String = "READY",
    val downloadedAt: Long = System.currentTimeMillis()
) {
    fun containsCoordinate(lat: Double, lng: Double): Boolean {
        return lat in minLat..maxLat && lng in minLng..maxLng
    }
}

data class PresetOfflineRegion(
    val id: String,
    val name: String,
    val subtitle: String,
    val centerLat: Double,
    val centerLng: Double,
    val defaultRadiusKm: Double
)

object OfflineRegionPresets {
    val PRESETS = listOf(
        PresetOfflineRegion(
            id = "preset_region_accra_aburi",
            name = "Greater Accra – Aburi Safety Zone",
            subtitle = "Accra Circle, Achimota, Legon & Aburi Escarpment",
            centerLat = 5.7100,
            centerLng = -0.2300,
            defaultRadiusKm = 18.0
        ),
        PresetOfflineRegion(
            id = "preset_region_accra_tema",
            name = "Accra – Tema Motorway Corridor",
            subtitle = "N1 Expressway, Spintex & Tema Port interchange",
            centerLat = 5.6492,
            centerLng = -0.0885,
            defaultRadiusKm = 15.0
        ),
        PresetOfflineRegion(
            id = "preset_region_pch_bigsur",
            name = "Big Sur Coastal Highway",
            subtitle = "Carmel Highlands to Pfeiffer State Park",
            centerLat = 36.3714,
            centerLng = -121.9018,
            defaultRadiusKm = 15.0
        ),
        PresetOfflineRegion(
            id = "preset_region_yosemite",
            name = "Yosemite Valley & High Pass",
            subtitle = "Valley floor, waterfalls & mountain approach",
            centerLat = 37.7420,
            centerLng = -119.5980,
            defaultRadiusKm = 15.0
        )
    )
}

