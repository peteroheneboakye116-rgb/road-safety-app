package com.example.data.local

import com.example.data.model.RoadTripItinerary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Repository wrapping [OfflineMapCacheDao] for reactive offline itinerary access
 * and bounded SQLite raster map tile storage.
 */
class OfflineCacheRepository(
    private val dao: OfflineMapCacheDao
) {
    companion object {
        const val MAX_CACHED_TILES = 2500
    }

    val cachedItinerariesWithCoordinates: Flow<List<CachedItineraryWithCoordinates>> =
        dao.observeAllCachedItineraries()

    val cachedItineraries: Flow<List<RoadTripItinerary>> =
        dao.observeAllCachedItineraries().map { items ->
            items.map { it.toRoadTripItinerary() }
        }

    val cachedRegions: Flow<List<CachedMapRegionEntity>> =
        dao.observeAllCachedRegions()

    val cachedTileCount: Flow<Int> = dao.observeTileCount()

    val cachedTileBytes: Flow<Long> = dao.observeTotalTileBytes()

    suspend fun cacheItinerary(itinerary: RoadTripItinerary) = withContext(Dispatchers.IO) {
        if (itinerary.id.isBlank()) return@withContext
        val existing = dao.getCachedItinerary(itinerary.id)
        val preservedTilesCount = existing?.itinerary?.tilesCachedCount ?: 0

        val entity = CachedItineraryEntity(
            id = itinerary.id,
            userId = itinerary.userId,
            title = itinerary.title,
            description = itinerary.description,
            startDate = itinerary.startDate,
            endDate = itinerary.endDate,
            totalDistanceKm = itinerary.totalDistanceKm,
            estimatedDurationHours = itinerary.estimatedDurationHours,
            shareCode = itinerary.shareCode,
            authorName = itinerary.authorName,
            tilesCachedCount = preservedTilesCount,
            cachedAt = System.currentTimeMillis()
        )

        val coords = itinerary.getTypedWaypoints().mapIndexed { idx, wp ->
            CachedRouteCoordinateEntity(
                itineraryId = itinerary.id,
                waypointId = wp.id.ifBlank { "${itinerary.id}_wp_$idx" },
                orderIndex = idx,
                name = wp.name,
                category = wp.category,
                latitude = wp.latitude,
                longitude = wp.longitude,
                stopNotes = wp.stopNotes,
                stayMinutes = wp.stayMinutes
            )
        }

        dao.saveItineraryWithCoordinates(entity, coords)
    }

    suspend fun getCachedItinerary(itineraryId: String): RoadTripItinerary? =
        withContext(Dispatchers.IO) {
            dao.getCachedItinerary(itineraryId)?.toRoadTripItinerary()
        }

    suspend fun getRouteCoordinates(itineraryId: String): List<CachedRouteCoordinateEntity> =
        withContext(Dispatchers.IO) {
            dao.getRouteCoordinatesForItinerary(itineraryId)
        }

    suspend fun getLatestCachedItineraryWithCoordinates(): CachedItineraryWithCoordinates? =
        withContext(Dispatchers.IO) {
            dao.getAllCachedItinerariesSync().firstOrNull()
        }

    suspend fun deleteCachedItinerary(itineraryId: String) = withContext(Dispatchers.IO) {
        dao.deleteTilesForItinerary(itineraryId)
        dao.deleteCachedItineraryById(itineraryId)
    }

    suspend fun saveRegion(region: CachedMapRegionEntity) = withContext(Dispatchers.IO) {
        dao.upsertRegion(region)
    }

    suspend fun getRegion(regionId: String): CachedMapRegionEntity? = withContext(Dispatchers.IO) {
        dao.getCachedRegion(regionId)
    }

    suspend fun updateRegionDownloadStats(
        regionId: String,
        tileCount: Int,
        sizeBytes: Long,
        status: String
    ) = withContext(Dispatchers.IO) {
        dao.updateRegionDownloadStats(regionId, tileCount, sizeBytes, status)
    }

    suspend fun deleteCachedRegion(regionId: String) = withContext(Dispatchers.IO) {
        dao.deleteTilesForRegion(regionId)
        dao.deleteRegionById(regionId)
    }

    suspend fun countTilesForRegion(regionId: String): Int = withContext(Dispatchers.IO) {
        dao.countTilesForRegion(regionId)
    }

    suspend fun sumTileBytesForRegion(regionId: String): Long = withContext(Dispatchers.IO) {
        dao.sumTileBytesForRegion(regionId)
    }

    suspend fun getTileBytes(tileKey: String): ByteArray? = withContext(Dispatchers.IO) {
        dao.getTileByKey(tileKey)?.tileBytes
    }

    suspend fun saveTileBytes(
        tileKey: String,
        layerName: String,
        zoom: Int,
        x: Int,
        y: Int,
        bytes: ByteArray,
        itineraryId: String? = null,
        regionId: String? = null
    ) = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext
        dao.upsertTile(
            CachedMapTileEntity(
                tileKey = tileKey,
                layerName = layerName,
                zoom = zoom,
                x = x,
                y = y,
                tileBytes = bytes,
                sizeBytes = bytes.size,
                itineraryId = itineraryId,
                regionId = regionId,
                cachedAt = System.currentTimeMillis()
            )
        )
        val total = dao.getTileCountSync()
        if (total > MAX_CACHED_TILES) {
            dao.deleteOldestTiles(total - MAX_CACHED_TILES)
        }
    }

    suspend fun updateItineraryTileCount(itineraryId: String, count: Int) =
        withContext(Dispatchers.IO) {
            dao.updateItineraryTileCount(itineraryId, count)
        }

    suspend fun clearAllTiles() = withContext(Dispatchers.IO) {
        dao.clearAllTiles()
    }
}
