package com.example.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.LaneOffset
import com.example.data.model.NearbyDriver
import com.example.data.model.RelativePosition
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OvertakingAndMotionTest {

    @Test
    fun computeLiveSpeedKmh_usesHardwareGpsSpeedAndSuppressesStationaryDrift() {
        // Hardware speed of 15 m/s == 54 km/h
        val hwSpeed = DeviceMotionTracker.computeLiveSpeedKmh(
            hasGpsSpeed = true,
            gpsSpeedMps = 15.0f,
            prevLat = null,
            prevLng = null,
            prevTimestampMs = null,
            curLat = 5.6037,
            curLng = -0.1870,
            curTimestampMs = 10_000L,
            isSensorMoving = true
        )
        assertEquals(54, hwSpeed)

        // Small < 3 km/h drift while device accelerometer reports stationary -> clamped to 0 km/h
        val stationaryJitter = DeviceMotionTracker.computeLiveSpeedKmh(
            hasGpsSpeed = true,
            gpsSpeedMps = 0.5f, // 1.8 km/h
            prevLat = null,
            prevLng = null,
            prevTimestampMs = null,
            curLat = 5.6037,
            curLng = -0.1870,
            curTimestampMs = 10_000L,
            isSensorMoving = false
        )
        assertEquals(0, stationaryJitter)
    }

    @Test
    fun computeLiveSpeedKmh_fallsBackToHaversineDisplacementWhenSpeedMissing() {
        // ~111 meters north over 5 seconds -> ~80 km/h
        val fallbackSpeed = DeviceMotionTracker.computeLiveSpeedKmh(
            hasGpsSpeed = false,
            gpsSpeedMps = 0f,
            prevLat = 5.6000,
            prevLng = -0.1870,
            prevTimestampMs = 10_000L,
            curLat = 5.6010,
            curLng = -0.1870,
            curTimestampMs = 15_000L,
            isSensorMoving = true
        )
        assertTrue("Expected displacement speed near 80 km/h, got $fallbackSpeed", fallbackSpeed in 72..88)
    }

    @Test
    fun computeHeadingDegrees_computesBearingNorthward() {
        val heading = DeviceMotionTracker.computeHeadingDegrees(
            hasBearing = false,
            gpsBearing = 0f,
            prevLat = 5.6000,
            prevLng = -0.1870,
            curLat = 5.6010,
            curLng = -0.1870,
            fallbackHeading = 180.0
        )
        assertTrue("Expected northward heading near 0/360, got $heading", heading < 5.0 || heading > 355.0)
    }

    @Test
    fun overtakingAdvisor_blocksWhenOncomingCarApproaching() {
        val leadCar = NearbyDriver(
            id = "car_ahead",
            driverName = "Kwame",
            vehicleName = "Cargo Truck",
            latitude = 5.605,
            longitude = -0.187,
            speedKmh = 35.0,
            speedLimitKmh = 80,
            heading = 0.0,
            distanceMeters = 60.0,
            relativePosition = RelativePosition.AHEAD,
            relativeAngleDegrees = 0.0,
            laneOffset = LaneOffset.SAME_LANE
        )
        val oncomingCar = NearbyDriver(
            id = "oncoming",
            driverName = "Ama",
            vehicleName = "Express Bus",
            latitude = 5.607,
            longitude = -0.187,
            speedKmh = 78.0,
            speedLimitKmh = 80,
            heading = 180.0,
            distanceMeters = 240.0,
            relativePosition = RelativePosition.AHEAD,
            relativeAngleDegrees = -6.0,
            laneOffset = LaneOffset.OPPOSITE_TRAFFIC
        )

        val assessment = OvertakingSafetyAdvisor.evaluate(
            userSpeedKmh = 68,
            speedLimitKmh = 80,
            userLat = 5.604,
            userLng = -0.187,
            nearbyDrivers = listOf(leadCar, oncomingCar)
        )

        assertEquals(OvertakingVerdict.DANGER_DO_NOT_PASS, assessment.verdict)
        assertEquals("car_ahead", assessment.leadVehicle?.id)
        assertEquals("oncoming", assessment.oncomingOrSideConflict?.id)
    }

    @Test
    fun overtakingAdvisor_blocksWhenRearCarClosingFast() {
        val rearSprinter = NearbyDriver(
            id = "car_behind",
            driverName = "Kojo",
            vehicleName = "Fast Sedan",
            latitude = 5.603,
            longitude = -0.187,
            speedKmh = 88.0,
            speedLimitKmh = 80,
            heading = 0.0,
            distanceMeters = 55.0,
            relativePosition = RelativePosition.BEHIND,
            relativeAngleDegrees = 178.0,
            laneOffset = LaneOffset.SAME_LANE
        )

        val assessment = OvertakingSafetyAdvisor.evaluate(
            userSpeedKmh = 58,
            speedLimitKmh = 80,
            userLat = 5.604,
            userLng = -0.187,
            nearbyDrivers = listOf(rearSprinter)
        )

        assertEquals(OvertakingVerdict.DANGER_DO_NOT_PASS, assessment.verdict)
        assertEquals("car_behind", assessment.rearVehicle?.id)
    }

    @Test
    fun overtakingAdvisor_detectsClearCorridorAndSlowTrafficCongestion() {
        val slowLead1 = NearbyDriver(
            id = "slow1",
            driverName = "Kofi",
            vehicleName = "Tipper Truck",
            latitude = 5.605,
            longitude = -0.187,
            speedKmh = 18.0,
            speedLimitKmh = 80,
            heading = 0.0,
            distanceMeters = 90.0,
            relativePosition = RelativePosition.AHEAD,
            relativeAngleDegrees = 0.0,
            laneOffset = LaneOffset.SAME_LANE
        )
        val slowLead2 = NearbyDriver(
            id = "slow2",
            driverName = "Esi",
            vehicleName = "Van",
            latitude = 5.606,
            longitude = -0.187,
            speedKmh = 22.0,
            speedLimitKmh = 80,
            heading = 0.0,
            distanceMeters = 180.0,
            relativePosition = RelativePosition.AHEAD,
            relativeAngleDegrees = 2.0,
            laneOffset = LaneOffset.SAME_LANE
        )
        val safeRear = NearbyDriver(
            id = "safe_rear",
            driverName = "Yaw",
            vehicleName = "SUV",
            latitude = 5.602,
            longitude = -0.187,
            speedKmh = 50.0,
            speedLimitKmh = 80,
            heading = 0.0,
            distanceMeters = 220.0,
            relativePosition = RelativePosition.BEHIND,
            relativeAngleDegrees = 180.0,
            laneOffset = LaneOffset.SAME_LANE
        )

        val assessment = OvertakingSafetyAdvisor.evaluate(
            userSpeedKmh = 54,
            speedLimitKmh = 80,
            userLat = 5.604,
            userLng = -0.187,
            nearbyDrivers = listOf(slowLead1, slowLead2, safeRear)
        )

        assertEquals(OvertakingVerdict.CLEAR_TO_PASS, assessment.verdict)
        assertNotNull(assessment.trafficSummary)
        assertEquals(2, assessment.trafficSummary!!.congestedCount)
        assertEquals(18, assessment.trafficSummary!!.slowestSpeedKmh)
        val spoken = OvertakingSafetyAdvisor.buildSpokenGuidance(assessment, userSpeedKmh = 54)
        assertTrue(spoken.contains("54 kilometers per hour"))
        assertTrue(spoken.contains("Tipper Truck"))
        assertTrue(spoken.contains("SUV"))
    }

    @Test
    fun overtakingAdvisor_returnsNoVehiclesNearbyWhenEmpty() {
        val assessment = OvertakingSafetyAdvisor.evaluate(
            userSpeedKmh = 0,
            speedLimitKmh = 50,
            userLat = 5.604,
            userLng = -0.187,
            nearbyDrivers = emptyList()
        )
        assertEquals(OvertakingVerdict.NO_VEHICLES_NEARBY, assessment.verdict)
        assertNull(assessment.leadVehicle)
        assertNull(assessment.rearVehicle)
    }

    @Test
    fun voiceCommandManager_parsesOvertakeAndTrafficCommands() {
        assertEquals(
            VoiceCommandResult.CheckOvertakeSafety,
            VoiceCommandManager.parseCommand("Can I overtake the car ahead?")
        )
        assertEquals(
            VoiceCommandResult.CheckOvertakeSafety,
            VoiceCommandManager.parseCommand("Check traffic to avoid congestion")
        )
    }
}
