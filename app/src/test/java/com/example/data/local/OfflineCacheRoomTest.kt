package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.RoadTripItinerary
import com.example.data.model.Waypoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineCacheRoomTest {

    private lateinit var db: TrailLocalDatabase
    private lateinit var dao: OfflineMapCacheDao
    private lateinit var repository: OfflineCacheRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TrailLocalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.offlineMapCacheDao()
        repository = OfflineCacheRepository(dao)
    }

    @After
    @Throws(IOException::class)
    fun tearDown() {
        db.close()
    }

    @Test
    fun cacheAndRestoreItineraryWithOrderedRouteCoordinates() = runBlocking {
        val waypoints = listOf(
            Waypoint(
                id = "wp_1",
                name = "Accra Independence Arch",
                latitude = 5.5484,
                longitude = -0.1924,
                orderIndex = 0,
                category = "Historic",
                stopNotes = "Start of coastal drive"
            ),
            Waypoint(
                id = "wp_2",
                name = "Cape Coast Castle",
                latitude = 5.1036,
                longitude = -1.2414,
                orderIndex = 1,
                category = "Historic",
                stopNotes = "Mid-route coastal stop"
            ),
            Waypoint(
                id = "wp_3",
                name = "Kakum Canopy Walkway",
                latitude = 5.3497,
                longitude = -1.3821,
                orderIndex = 2,
                category = "Hiking Trail",
                stopNotes = "Rainforest canopy hike"
            )
        )

        val itinerary = RoadTripItinerary(
            id = "trip_ghana_coast",
            userId = "user_123",
            authorName = "Kwame",
            title = "Accra to Kakum Coastal Run",
            description = "Offline scenic highway itinerary",
            startDate = "2026-11-20",
            endDate = "2026-11-22",
            waypoints = waypoints.map { it.toMap() },
            totalDistanceKm = 184.5,
            estimatedDurationHours = 3.2,
            shareCode = "TRIP-4421"
        )

        repository.cacheItinerary(itinerary)

        val cachedList = repository.cachedItinerariesWithCoordinates.first()
        assertEquals(1, cachedList.size)
        val cachedEntry = cachedList.first()
        assertEquals("Accra to Kakum Coastal Run", cachedEntry.itinerary.title)
        assertEquals(3, cachedEntry.coordinates.size)
        assertEquals("Accra Independence Arch", cachedEntry.coordinates[0].name)
        assertEquals("Kakum Canopy Walkway", cachedEntry.coordinates[2].name)

        val restored = repository.getCachedItinerary("trip_ghana_coast")
        assertNotNull(restored)
        val restoredWaypoints = restored!!.getTypedWaypoints()
        assertEquals(3, restoredWaypoints.size)
        assertEquals(5.5484, restoredWaypoints[0].latitude, 0.0001)
        assertEquals(-1.2414, restoredWaypoints[1].longitude, 0.0001)
        assertEquals("Kakum Canopy Walkway", restoredWaypoints[2].name)
    }

    @Test
    fun cacheAndReadMapTileBytesAndClearCache() = runBlocking {
        val sampleTileBytesA = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
        val sampleTileBytesB = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 5, 6, 7, 8, 9, 10)

        repository.saveTileBytes(
            tileKey = "OUTDOORS_10_512_384",
            layerName = "OUTDOORS",
            zoom = 10,
            x = 512,
            y = 384,
            bytes = sampleTileBytesA,
            itineraryId = null
        )
        repository.saveTileBytes(
            tileKey = "OUTDOORS_11_1024_768",
            layerName = "OUTDOORS",
            zoom = 11,
            x = 1024,
            y = 768,
            bytes = sampleTileBytesB,
            itineraryId = null
        )

        val retrievedA = repository.getTileBytes("OUTDOORS_10_512_384")
        assertNotNull(retrievedA)
        assertArrayEquals(sampleTileBytesA, retrievedA)

        val tileCount = repository.cachedTileCount.first()
        val totalBytes = repository.cachedTileBytes.first()
        assertEquals(2, tileCount)
        assertEquals((sampleTileBytesA.size + sampleTileBytesB.size).toLong(), totalBytes)

        repository.clearAllTiles()
        assertEquals(0, repository.cachedTileCount.first())
        assertEquals(0L, repository.cachedTileBytes.first())
        assertNull(repository.getTileBytes("OUTDOORS_10_512_384"))
    }

    @Test
    fun deleteCachedItineraryCascadesCoordinatesAndRemovesAssociatedTiles() = runBlocking {
        val itinerary = RoadTripItinerary(
            id = "trip_delete_test",
            title = "Temporary Offline Trip",
            waypoints = listOf(
                Waypoint(id = "w1", name = "Stop A", latitude = 36.2, longitude = -121.8, orderIndex = 0).toMap(),
                Waypoint(id = "w2", name = "Stop B", latitude = 36.4, longitude = -121.9, orderIndex = 1).toMap()
            )
        )

        repository.cacheItinerary(itinerary)
        repository.saveTileBytes(
            tileKey = "OUTDOORS_10_165_401",
            layerName = "OUTDOORS",
            zoom = 10,
            x = 165,
            y = 401,
            bytes = byteArrayOf(1, 2, 3, 4, 5),
            itineraryId = "trip_delete_test"
        )
        repository.updateItineraryTileCount("trip_delete_test", 1)

        val beforeDelete = dao.getCachedItinerary("trip_delete_test")
        assertNotNull(beforeDelete)
        assertEquals(2, beforeDelete!!.coordinates.size)
        assertEquals(1, beforeDelete.itinerary.tilesCachedCount)

        repository.deleteCachedItinerary("trip_delete_test")

        assertNull(dao.getCachedItinerary("trip_delete_test"))
        assertTrue(repository.cachedItinerariesWithCoordinates.first().isEmpty())
        assertEquals(0, repository.cachedTileCount.first())
    }

    @Test
    fun cacheAndDeleteMapRegionWithLinkedTilesAndBoundingBoxMath() = runBlocking {
        val box = com.example.ui.map.MapTileManager.boundingBoxFromCenter(
            centerLat = 5.6164,
            centerLng = -0.2339,
            radiusKm = 10.0
        )
        assertTrue(box.minLat < 5.6164 && box.maxLat > 5.6164)
        assertTrue(box.minLng < -0.2339 && box.maxLng > -0.2339)

        val coords = com.example.ui.map.MapTileManager.computeRegionTileCoords(
            minLat = box.minLat,
            maxLat = box.maxLat,
            minLng = box.minLng,
            maxLng = box.maxLng,
            minZoom = 9,
            maxZoom = 11,
            maxTiles = 180
        )
        assertTrue(coords.isNotEmpty())
        assertEquals(9, coords.first().z)

        val region = CachedMapRegionEntity(
            id = "region_accra_test",
            name = "Accra Safety Corridor",
            centerLat = 5.6164,
            centerLng = -0.2339,
            minLat = box.minLat,
            maxLat = box.maxLat,
            minLng = box.minLng,
            maxLng = box.maxLng,
            radiusKm = 10.0,
            minZoom = 9,
            maxZoom = 11,
            layerName = "SATELLITE_LIVE",
            tileCount = 0,
            sizeBytes = 0L,
            status = "DOWNLOADING"
        )
        assertTrue(region.containsCoordinate(5.6164, -0.2339))
        assertTrue(!region.containsCoordinate(37.7749, -122.4194))

        repository.saveRegion(region)
        val tileBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
        repository.saveTileBytes(
            tileKey = "SATELLITE_LIVE_10_511_495",
            layerName = "SATELLITE_LIVE",
            zoom = 10,
            x = 511,
            y = 495,
            bytes = tileBytes,
            regionId = "region_accra_test"
        )
        repository.updateRegionDownloadStats(
            regionId = "region_accra_test",
            tileCount = 1,
            sizeBytes = tileBytes.size.toLong(),
            status = "READY"
        )

        val regions = repository.cachedRegions.first()
        assertEquals(1, regions.size)
        assertEquals("READY", regions.first().status)
        assertEquals(1, repository.countTilesForRegion("region_accra_test"))
        assertEquals(tileBytes.size.toLong(), repository.sumTileBytesForRegion("region_accra_test"))

        repository.deleteCachedRegion("region_accra_test")
        assertNull(repository.getRegion("region_accra_test"))
        assertEquals(0, repository.countTilesForRegion("region_accra_test"))
        assertTrue(repository.cachedRegions.first().isEmpty())
    }
}
