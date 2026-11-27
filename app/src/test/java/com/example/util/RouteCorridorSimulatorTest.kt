package com.example.util

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.SampleNearbyVehiclesData
import com.example.data.SampleScenicData
import com.example.data.model.LaneOffset
import com.example.ui.map.MapProjection
import com.example.ui.viewmodel.TrailViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RouteCorridorSimulatorTest {

    private lateinit var application: Application

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(application).isEmpty()) {
            FirebaseApp.initializeApp(
                application,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("test-api-key")
                    .setProjectId("test-project-id")
                    .build()
            )
        }
    }

    @Test
    fun buildCorridor_interpolatesMonotonicallyAndClampsAtFinalWaypoint() {
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val waypoints = ghanaRoute.getTypedWaypoints()
        val corridor = RouteCorridorEngine.buildCorridor(waypoints, sampleSpacingMeters = 150.0)

        assertTrue("Corridor must densify waypoints smoothly", corridor.samples.size > waypoints.size * 5)
        assertTrue(corridor.totalMeters > 10_000.0)

        val startPos = corridor.sampleAt(0.0)
        assertEquals(waypoints.first().latitude, startPos.latitude, 1e-5)
        assertEquals(waypoints.first().longitude, startPos.longitude, 1e-5)
        assertEquals(0f, startPos.progressFraction, 1e-4f)

        val midPos = corridor.sampleAt(corridor.totalMeters * 0.5)
        assertTrue(midPos.progressFraction in 0.45f..0.55f)

        // Requesting past the end must park cleanly at the final waypoint instead of wrapping to start
        val endPos = corridor.sampleAt(corridor.totalMeters + 5000.0)
        assertEquals(waypoints.last().latitude, endPos.latitude, 1e-5)
        assertEquals(waypoints.last().longitude, endPos.longitude, 1e-5)
        assertEquals(1f, endPos.progressFraction, 1e-4f)
    }

    @Test
    fun corridorTrafficVehicles_stayAlignedOnRouteCorridorAndAdvanceSmoothly() {
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val corridor = RouteCorridorEngine.buildCorridor(ghanaRoute.getTypedWaypoints(), sampleSpacingMeters = 150.0)

        val initialTraffic = SampleNearbyVehiclesData.createCorridorTrafficVehicles(
            totalMeters = corridor.totalMeters,
            roadSpeedLimit = 50
        )
        assertEquals(4, initialTraffic.size)

        val userStart = corridor.sampleAt(0.0)
        val initialNearby = SampleNearbyVehiclesData.projectCorridorVehicles(
            vehicles = initialTraffic,
            corridor = corridor,
            driverLat = userStart.latitude,
            driverLng = userStart.longitude,
            driverHeading = userStart.headingDegrees
        )
        assertTrue(initialNearby.isNotEmpty())
        assertTrue(initialNearby.any { it.laneOffset == LaneOffset.OPPOSITE_TRAFFIC })

        // Advance simulation 10 ticks; vehicles stay closely aligned to the route corridor (< 25m lateral drift)
        var traffic = initialTraffic
        var userMeters = 0.0
        repeat(10) {
            userMeters += 85.0
            traffic = SampleNearbyVehiclesData.advanceCorridorVehicles(
                vehicles = traffic,
                corridor = corridor,
                userDistanceMeters = userMeters,
                userCruiseSpeedKmh = 54,
                userStepMeters = 85.0,
                roadSpeedLimit = 50
            )
        }

        val userPos = corridor.sampleAt(userMeters)
        val movedNearby = SampleNearbyVehiclesData.projectCorridorVehicles(
            vehicles = traffic,
            corridor = corridor,
            driverLat = userPos.latitude,
            driverLng = userPos.longitude,
            driverHeading = userPos.headingDegrees
        )

        traffic.forEach { state ->
            val onCorridor = corridor.sampleAt(state.distanceMeters)
            val projected = movedNearby.firstOrNull { it.id == state.id }
            if (projected != null) {
                val offsetMeters = MapProjection.calculateDistanceKm(
                    onCorridor.latitude, onCorridor.longitude,
                    projected.latitude, projected.longitude
                ) * 1000.0
                assertTrue("Vehicle ${state.id} drifted too far from corridor: $offsetMeters m", offsetMeters < 15.0)
            }
        }
    }

    @Test
    fun trailViewModel_startDriveSimulatorSwitchesToOfflineTileCanvasAndMovesAlongCorridor() = runBlocking {
        val viewModel = TrailViewModel(application)
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val startWp = ghanaRoute.getTypedWaypoints().first()
        viewModel.selectItinerary(ghanaRoute)

        // Ensure simulator starts cleanly from Google Maps SDK = true and switches to Offline OSM/Raster Tile Canvas
        viewModel.setUseGoogleMapsSdk(true)
        assertTrue(viewModel.uiState.value.useGoogleMapsSdk)

        viewModel.toggleDriveSimulator()
        delay(650L)

        val running = viewModel.uiState.value
        assertTrue("Expected Drive Simulator active", running.isDriveSimulatorActive)
        assertFalse("Drive Simulator should switch to reliable Offline Tile Canvas", running.useGoogleMapsSdk)
        assertTrue("Expected balanced driving zoom 12..15, was ${running.zoom}", running.zoom in 12.0..15.0)
        assertTrue("Expected speed > 0 km/h while simulating", running.currentSpeedKmh > 0)
        val distFromStartKm = MapProjection.calculateDistanceKm(
            startWp.latitude, startWp.longitude,
            running.userLocation!!.first, running.userLocation!!.second
        )
        assertTrue("Simulated vehicle should start & stay near active route corridor (< 2 km in 650ms), was $distFromStartKm km", distFromStartKm < 2.0)

        viewModel.toggleDriveSimulator()
        delay(100L)

        val stopped = viewModel.uiState.value
        assertFalse(stopped.isDriveSimulatorActive)
        assertEquals(0, stopped.currentSpeedKmh)
        assertTrue("Stopping simulator should clear simulated vehicles", stopped.nearbyDrivers.none { it.isSimulated })
    }
}
