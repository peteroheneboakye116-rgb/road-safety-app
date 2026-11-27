package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.RoadTripItinerary
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.UUID

class TrailRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun createPin_validPayload_createsDocumentAndReturnsId() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = TrailRepository(firestore)

        val pin = TravelPin(
            title = "Half Dome Trailhead",
            category = "Hiking Trail",
            latitude = 37.745,
            longitude = -119.533,
            rating = 4.8,
            tags = listOf("hiking", "permits"),
            shared = true,
            authorName = "Alice",
            shareCode = "HD-${UUID.randomUUID().toString().take(4)}"
        )

        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createPin(pin)
        }
        assertTrue(result.isSuccess)
        val pinId = result.getOrThrow()
        assertTrue(pinId.isNotEmpty())
    }

    @Test
    fun getUserPins_authenticatedOwner_returnsMatchingPins() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = TrailRepository(firestore)

        val pin = TravelPin(
            title = "Tunnel View",
            category = "Scenic View",
            latitude = 37.715,
            longitude = -119.677,
            rating = 5.0,
            shared = true,
            authorName = "Alice",
            shareCode = "TV-${UUID.randomUUID().toString().take(4)}"
        )
        val pinId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createPin(pin).getOrThrow()
        }

        val emittedPins = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeUserPins().first { list -> list.any { it.id == pinId } }
        }
        assertTrue(emittedPins.any { it.id == pinId })
    }

    @Test
    fun createItinerary_validPayload_createsDocumentAndReturnsId() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = TrailRepository(firestore)

        val wp1 = Waypoint(id = "wp_1", name = "San Francisco", latitude = 37.77, longitude = -122.41, orderIndex = 0)
        val wp2 = Waypoint(id = "wp_2", name = "Big Sur", latitude = 36.27, longitude = -121.80, orderIndex = 1)

        val itinerary = RoadTripItinerary(
            title = "California Highway 1 Explorer",
            waypoints = listOf(wp1.toMap(), wp2.toMap()),
            totalDistanceKm = 240.0,
            estimatedDurationHours = 4.5,
            sharedWithUserIds = listOf(uid),
            shareCode = "CA1-TEST"
        )

        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createItinerary(itinerary)
        }
        assertTrue(result.isSuccess)
        val tripId = result.getOrThrow()
        assertTrue(tripId.isNotEmpty())
    }

    @Test
    fun unauthenticatedCall_throwsIllegalStateException() = runBlocking {
        auth.signOut()
        val repository = TrailRepository(firestore)

        val pin = TravelPin(
            title = "Unauthenticated Spot",
            category = "Scenic View",
            latitude = 35.0,
            longitude = -115.0
        )

        try {
            repository.createPin(pin)
            fail("Expected IllegalStateException for unauthenticated caller")
        } catch (e: IllegalStateException) {
            assertTrue(e.message?.contains("User must be signed in with Google") == true)
        }
    }

    private companion object {
        const val ALICE_EMAIL = "alice@trailpin.test"
        const val DEFAULT_TIMEOUT_MS = 6000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
