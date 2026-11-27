package com.example.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SampleRoadFurnitureData
import com.example.data.SampleScenicData
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoadAwarenessRouteTest {

    private lateinit var engine: RoadAwarenessEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        engine = RoadAwarenessEngine(context)
    }

    @After
    fun tearDown() {
        engine.shutdown()
    }

    @Test
    fun findRouteCorridorHazards_findsGhanaRoadSignsAlongAccraAburiRoute() {
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val waypoints = ghanaRoute.getTypedWaypoints()
        val firstWp = waypoints.first()

        val matches = engine.findRouteCorridorHazards(
            waypoints = waypoints,
            hazards = SampleRoadFurnitureData.PRESET_ROAD_HAZARDS,
            userLat = firstWp.latitude,
            userLng = firstWp.longitude,
            corridorMeters = 5000.0
        )

        assertTrue("Expected road safety signs on Accra-Aburi corridor", matches.isNotEmpty())
        assertTrue(matches.all { it.isOnRouteCorridor })
        val sortedDistances = matches.map { it.distanceToUserMeters }
        assertEquals(sortedDistances.sorted(), sortedDistances)
    }

    @Test
    fun evaluateRouteAndProximity_triggersNewlyReachedFlagOnceUntilCooldown() {
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val waypoints = ghanaRoute.getTypedWaypoints()
        val firstHazard = SampleRoadFurnitureData.PRESET_ROAD_HAZARDS.first { it.id == "rf_gh_achimota_zebra" }

        // First arrival at road safety sign coordinate should trigger newlyReached = true
        val (alert1, newlyReached1) = engine.evaluateRouteAndProximity(
            vehLat = firstHazard.latitude,
            vehLng = firstHazard.longitude,
            currentSpeedKmh = 45,
            hazards = SampleRoadFurnitureData.PRESET_ROAD_HAZARDS,
            waypoints = waypoints,
            speakFallbackOnArrival = false
        )
        assertNotNull(alert1)
        assertEquals(firstHazard.id, alert1!!.hazard.id)
        assertTrue(newlyReached1)

        // Immediate second tick while still near sign stays under cooldown (newlyReached = false)
        val (alert2, newlyReached2) = engine.evaluateRouteAndProximity(
            vehLat = firstHazard.latitude,
            vehLng = firstHazard.longitude,
            currentSpeedKmh = 45,
            hazards = SampleRoadFurnitureData.PRESET_ROAD_HAZARDS,
            waypoints = waypoints,
            speakFallbackOnArrival = false
        )
        assertNotNull(alert2)
        assertFalse(newlyReached2)
    }
}
