package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for offline raster map tiles, cached itineraries, and ordered route coordinates.
 */
@Dao
interface OfflineMapCacheDao {

    // --- Map Tile Caching ---

    @Query("SELECT * FROM cached_map_tiles WHERE tileKey = :tileKey LIMIT 1")
    suspend fun getTileByKey(tileKey: String): CachedMapTileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTile(tile: CachedMapTileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTiles(tiles: List<CachedMapTileEntity>)

    @Query("SELECT COUNT(*) FROM cached_map_tiles")
    fun observeTileCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM cached_map_tiles")
    fun observeTotalTileBytes(): Flow<Long>

    @Query("SELECT COUNT(*) FROM cached_map_tiles")
    suspend fun getTileCountSync(): Int

    @Query("SELECT COUNT(*) FROM cached_map_tiles WHERE itineraryId = :itineraryId")
    suspend fun countTilesForItinerary(itineraryId: String): Int

    @Query("DELETE FROM cached_map_tiles WHERE itineraryId = :itineraryId")
    suspend fun deleteTilesForItinerary(itineraryId: String)

    @Query("DELETE FROM cached_map_tiles")
    suspend fun clearAllTiles()

    @Query(
        "DELETE FROM cached_map_tiles WHERE tileKey IN " +
            "(SELECT tileKey FROM cached_map_tiles ORDER BY cachedAt ASC LIMIT :excessCount)"
    )
    suspend fun deleteOldestTiles(excessCount: Int)

    // --- Offline Itinerary & Route Coordinate Caching ---

    @Transaction
    @Query("SELECT * FROM cached_itineraries ORDER BY cachedAt DESC")
    fun observeAllCachedItineraries(): Flow<List<CachedItineraryWithCoordinates>>

    @Transaction
    @Query("SELECT * FROM cached_itineraries ORDER BY cachedAt DESC")
    suspend fun getAllCachedItinerariesSync(): List<CachedItineraryWithCoordinates>

    @Query("SELECT * FROM cached_route_coordinates WHERE itineraryId = :itineraryId ORDER BY orderIndex ASC")
    suspend fun getRouteCoordinatesForItinerary(itineraryId: String): List<CachedRouteCoordinateEntity>

    @Query("SELECT * FROM cached_route_coordinates ORDER BY itineraryId ASC, orderIndex ASC")
    suspend fun getAllRouteCoordinatesSync(): List<CachedRouteCoordinateEntity>

    @Transaction
    @Query("SELECT * FROM cached_itineraries WHERE id = :itineraryId LIMIT 1")
    suspend fun getCachedItinerary(itineraryId: String): CachedItineraryWithCoordinates?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItinerary(itinerary: CachedItineraryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRouteCoordinates(coordinates: List<CachedRouteCoordinateEntity>)

    @Query("DELETE FROM cached_route_coordinates WHERE itineraryId = :itineraryId")
    suspend fun deleteCoordinatesForItinerary(itineraryId: String)

    @Query("DELETE FROM cached_itineraries WHERE id = :itineraryId")
    suspend fun deleteCachedItineraryById(itineraryId: String)

    @Query("UPDATE cached_itineraries SET tilesCachedCount = :count, cachedAt = :updatedAt WHERE id = :itineraryId")
    suspend fun updateItineraryTileCount(
        itineraryId: String,
        count: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Transaction
    suspend fun saveItineraryWithCoordinates(
        itinerary: CachedItineraryEntity,
        coordinates: List<CachedRouteCoordinateEntity>
    ) {
        upsertItinerary(itinerary)
        deleteCoordinatesForItinerary(itinerary.id)
        if (coordinates.isNotEmpty()) {
            insertRouteCoordinates(coordinates)
        }
    }

    // --- Offline Map Region Caching ---

    @Query("SELECT * FROM cached_map_regions ORDER BY downloadedAt DESC")
    fun observeAllCachedRegions(): Flow<List<CachedMapRegionEntity>>

    @Query("SELECT * FROM cached_map_regions WHERE id = :regionId LIMIT 1")
    suspend fun getCachedRegion(regionId: String): CachedMapRegionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRegion(region: CachedMapRegionEntity)

    @Query("DELETE FROM cached_map_regions WHERE id = :regionId")
    suspend fun deleteRegionById(regionId: String)

    @Query("DELETE FROM cached_map_tiles WHERE regionId = :regionId")
    suspend fun deleteTilesForRegion(regionId: String)

    @Query("SELECT COUNT(*) FROM cached_map_tiles WHERE regionId = :regionId")
    suspend fun countTilesForRegion(regionId: String): Int

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM cached_map_tiles WHERE regionId = :regionId")
    suspend fun sumTileBytesForRegion(regionId: String): Long

    @Query(
        "UPDATE cached_map_regions SET tileCount = :tileCount, sizeBytes = :sizeBytes, status = :status, downloadedAt = :downloadedAt WHERE id = :regionId"
    )
    suspend fun updateRegionDownloadStats(
        regionId: String,
        tileCount: Int,
        sizeBytes: Long,
        status: String,
        downloadedAt: Long = System.currentTimeMillis()
    )
}
