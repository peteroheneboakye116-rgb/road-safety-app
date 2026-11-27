package com.example.util

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.SampleScenicData
import com.example.ui.viewmodel.TrailViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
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
class RouteProgressTrackerTest {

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
    fun calculateProgress_transitionsFromReadyToEnRouteApproachingAndArrived() {
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val waypoints = ghanaRoute.getTypedWaypoints()
        val corridor = RouteCorridorEngine.buildCorridor(waypoints, sampleSpacingMeters = 150.0)
        val totalKm = corridor.totalMeters / 1000.0
        val startWp = waypoints.first()
        val endWp = waypoints.last()

        // 1. At start while stationary -> Ready to Depart
        val ready = RouteProgressTracker.calculate(
            itinerary = ghanaRoute,
            corridor = corridor,
            userLat = startWp.latitude,
            userLng = startWp.longitude,
            currentSpeedKmh = 0
        )
        assertEquals(ArrivalStatus.NOT_STARTED, ready.arrivalStatus)
        assertEquals(0.0, ready.distanceTraveledKm, 0.2)
        assertTrue(ready.distanceRemainingKm > totalKm - 0.5)
        assertTrue(ready.estimatedMinutesRemaining > 0)
        assertFalse(ready.isOffRoute)

        // 2. Midway along route -> En Route
        val midPos = corridor.sampleAt(corridor.totalMeters * 0.5)
        val enRoute = RouteProgressTracker.calculate(
            itinerary = ghanaRoute,
            corridor = corridor,
            userLat = midPos.latitude,
            userLng = midPos.longitude,
            currentSpeedKmh = 60
        )
        assertEquals(ArrivalStatus.EN_ROUTE, enRoute.arrivalStatus)
        assertEquals(totalKm * 0.5, enRoute.distanceTraveledKm, 0.5)
        assertEquals(totalKm * 0.5, enRoute.distanceRemainingKm, 0.5)
        assertTrue(enRoute.estimatedMinutesRemaining in 1..200)
        assertFalse(enRoute.isOffRoute)

        // 3. Within final 1.2 km -> Arriving Soon
        val nearPos = corridor.sampleAt((corridor.totalMeters - 1200.0).coerceAtLeast(0.0))
        val approaching = RouteProgressTracker.calculate(
            itinerary = ghanaRoute,
            corridor = corridor,
            userLat = nearPos.latitude,
            userLng = nearPos.longitude,
            currentSpeedKmh = 40
        )
        assertEquals(ArrivalStatus.APPROACHING, approaching.arrivalStatus)
        assertTrue(approaching.distanceRemainingKm <= 1.5)
        assertTrue(approaching.estimatedMinutesRemaining >= 1)

        // 4. At final destination -> Arrived
        val arrived = RouteProgressTracker.calculate(
            itinerary = ghanaRoute,
            corridor = corridor,
            userLat = endWp.latitude,
            userLng = endWp.longitude,
            currentSpeedKmh = 0
        )
        assertEquals(ArrivalStatus.ARRIVED, arrived.arrivalStatus)
        assertEquals(0, arrived.estimatedMinutesRemaining)
        assertEquals("Arrived", arrived.estimatedArrivalTimeFormatted)
        assertTrue(arrived.distanceRemainingKm < 0.2)
    }

    @Test
    fun calculateProgress_detectsOffRouteLocationsAndFormatsUnits() {
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val corridor = RouteCorridorEngine.buildCorridor(ghanaRoute.getTypedWaypoints(), sampleSpacingMeters = 150.0)

        // ~150km north of corridor -> flagged off-route
        val offRoute = RouteProgressTracker.calculate(
            itinerary = ghanaRoute,
            corridor = corridor,
            userLat = 7.0,
            userLng = -0.2,
            currentSpeedKmh = 55
        )
        assertTrue(offRoute.isOffRoute)
        assertEquals("450 m", RouteProgressTracker.formatDistanceKm(0.45))
        assertEquals("12.4 km", RouteProgressTracker.formatDistanceKm(12.42))
        assertEquals("45 min", RouteProgressTracker.formatDurationMinutes(45))
        assertEquals("1h 25m", RouteProgressTracker.formatDurationMinutes(85))
    }

    @Test
    fun trailViewModel_updatesRouteTravelProgressAcrossLiveGpsUpdates() {
        val viewModel = TrailViewModel(application)
        val ghanaRoute = SampleScenicData.PRESET_ROAD_TRIPS.first { it.id == "preset_trip_ghana_safety" }
        val waypoints = ghanaRoute.getTypedWaypoints()
        viewModel.selectItinerary(ghanaRoute)

        val initialProgress = viewModel.uiState.value.routeTravelProgress
        assertNotNull(initialProgress)
        assertEquals(ghanaRoute.id, initialProgress!!.itineraryId)
        assertEquals(ArrivalStatus.NOT_STARTED, initialProgress.arrivalStatus)

        // Move real GPS coordinates halfway along the route corridor
        val corridor = RouteCorridorEngine.buildCorridor(waypoints)
        val halfway = corridor.sampleAt(corridor.totalMeters * 0.5)
        viewModel.updateUserLocation(
            lat = halfway.latitude,
            lng = halfway.longitude,
            speedMps = 16f, // ~58 km/h
            hasSpeed = true
        )

        val midProgress = viewModel.uiState.value.routeTravelProgress!!
        assertEquals(ArrivalStatus.EN_ROUTE, midProgress.arrivalStatus)
        assertTrue(midProgress.distanceTraveledKm > 10.0)
        assertTrue(midProgress.estimatedMinutesRemaining > 0)

        // Reach final waypoint
        val dest = waypoints.last()
        viewModel.updateUserLocation(
            lat = dest.latitude,
            lng = dest.longitude,
            speedMps = 0f,
            hasSpeed = true
        )
        val arrivedProgress = viewModel.uiState.value.routeTravelProgress!!
        assertEquals(ArrivalStatus.ARRIVED, arrivedProgress.arrivalStatus)
        assertEquals(0, arrivedProgress.estimatedMinutesRemaining)
    }
}
