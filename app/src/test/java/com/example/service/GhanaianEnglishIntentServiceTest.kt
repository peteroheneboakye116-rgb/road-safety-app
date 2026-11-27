package com.example.service

import android.Manifest
import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.util.GhanaianEnglishIntentEngine
import com.example.util.MapVoiceIntentType
import com.example.util.VoiceLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GhanaianEnglishIntentServiceTest {

    private lateinit var application: Application

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(application).grantPermissions(Manifest.permission.RECORD_AUDIO)
    }

    @After
    fun tearDown() {
        val stopController = Robolectric.buildService(
            HandsFreeVoiceCommandService::class.java,
            VoiceCommandServiceContract.buildStopIntent(application)
        )
        stopController.create().startCommand(0, 1)
    }

    @Test
    fun ghanaianEnglishEngine_normalizesPidginAndAccentHomophones() {
        val normalizedPin = GhanaianEnglishIntentEngine.normalizeGhanaianEnglish("Chale abeg bean dis place")
        assertTrue(normalizedPin.contains("pin this place"))

        val pinIntent = GhanaianEnglishIntentEngine.classify("Chale abeg bean dis place")
        assertEquals(MapVoiceIntentType.PIN_CURRENT_LOCATION, pinIntent.intentType)
        assertTrue(pinIntent.confidence >= 0.8f)

        val gallopIntent = GhanaianEnglishIntentEngine.classify("Gallop dey here")
        assertEquals(MapVoiceIntentType.REPORT_ROAD_HAZARD, gallopIntent.intentType)
        assertEquals("SPEED_RAMP", gallopIntent.slots["hazardType"])

        val frontIntent = GhanaianEnglishIntentEngine.classify("Wetin dey front boss?")
        assertEquals(MapVoiceIntentType.QUERY_HAZARDS_AHEAD, frontIntent.intentType)
    }

    @Test
    fun ghanaianEnglishEngine_extractsSlotsForPlacesSpeedPanAndFavorites() {
        val aburi = GhanaianEnglishIntentEngine.classify("Carry me to Aburi Hills")
        assertEquals(MapVoiceIntentType.FLY_TO_GHANA_PLACE, aburi.intentType)
        assertEquals("Aburi Hills", aburi.slots["placeName"])
        assertNotNull(aburi.slots["lat"]?.toDoubleOrNull())
        assertNotNull(aburi.slots["lng"]?.toDoubleOrNull())

        val panNorth = GhanaianEnglishIntentEngine.classify("Pan north")
        assertEquals(MapVoiceIntentType.PAN_DIRECTION, panNorth.intentType)
        assertEquals("NORTH", panNorth.slots["direction"])

        val speedLimit = GhanaianEnglishIntentEngine.classify("Report speed limit 60")
        assertEquals(MapVoiceIntentType.REPORT_ROAD_HAZARD, speedLimit.intentType)
        assertEquals("SPEED_LIMIT", speedLimit.slots["hazardType"])
        assertEquals("60", speedLimit.slots["speedLimit"])

        val fav = GhanaianEnglishIntentEngine.classify("Save favorite called Kintampo Falls")
        assertEquals(MapVoiceIntentType.SAVE_FAVORITE_SPOT, fav.intentType)
        assertEquals("Kintampo Falls", fav.slots["title"])
    }

    @Test
    fun ghanaianEnglishEngine_selectsBestActionableHypothesisAcrossAsrCandidates() {
        val hypotheses = listOf(
            "switch to sad light view",
            "switch to satelite live view"
        )
        val best = GhanaianEnglishIntentEngine.classifyBestHypothesis(
            hypotheses = hypotheses,
            confidenceScores = floatArrayOf(0.91f, 0.87f)
        )
        assertEquals(MapVoiceIntentType.SWITCH_MAP_LAYER, best.intentType)
        assertEquals("SATELLITE_LIVE", best.slots["layer"])
    }

    @Test
    fun broadcastIntentSerialization_preservesIntentAndSlots() {
        val original = GhanaianEnglishIntentEngine.classify("Move map to Circle")
        val broadcast = GhanaianEnglishIntentEngine.toBroadcastIntent(
            action = VoiceCommandServiceContract.ACTION_MAP_VOICE_INTENT,
            packageName = application.packageName,
            voiceIntent = original
        )

        val decoded = GhanaianEnglishIntentEngine.fromBroadcastIntent(broadcast)
        assertNotNull(decoded)
        assertEquals(original.intentId, decoded?.intentId)
        assertEquals(MapVoiceIntentType.FLY_TO_GHANA_PLACE, decoded?.intentType)
        assertEquals("Kwame Nkrumah Circle", decoded?.slots?.get("placeName"))
        assertEquals(application.packageName, broadcast.`package`)
    }

    @Test
    fun handsFreeService_startsHandlesProcessTextAndDispatchesMapIntentBroadcasts() {
        val startIntent = VoiceCommandServiceContract.buildStartHandsFreeIntent(
            context = application,
            languageTag = VoiceLanguage.GHANA_ENGLISH.bcp47Tag,
            continuousMode = true
        )
        val controller = Robolectric.buildService(HandsFreeVoiceCommandService::class.java, startIntent)
        val service = controller.create().startCommand(0, 1).get()

        assertTrue(HandsFreeVoiceCommandService.serviceState.value.isServiceRunning)
        assertEquals(VoiceLanguage.GHANA_ENGLISH, HandsFreeVoiceCommandService.serviceState.value.activeLanguage)

        // Dispatch a Ghanaian English map command via Service Intent
        val centerIntent = VoiceCommandServiceContract.buildProcessTextIntent(
            context = application,
            transcript = "Center my car",
            languageTag = VoiceLanguage.GHANA_ENGLISH.bcp47Tag
        )
        service.onStartCommand(centerIntent, 0, 2)

        val overpassIntent = VoiceCommandServiceContract.buildProcessTextIntent(
            context = application,
            transcript = "Can I pass dis car?",
            languageTag = VoiceLanguage.GHANA_ENGLISH.bcp47Tag
        )
        service.onStartCommand(overpassIntent, 0, 3)

        val stateAfterCommands = HandsFreeVoiceCommandService.serviceState.value
        assertEquals(2, stateAfterCommands.commandsExecutedCount)
        assertEquals(MapVoiceIntentType.CHECK_OVERTAKE_SAFETY, stateAfterCommands.lastIntent?.intentType)

        val broadcasts: List<Intent> = Shadows.shadowOf(application).broadcastIntents
            .filter { it.action == VoiceCommandServiceContract.ACTION_MAP_VOICE_INTENT }
        assertTrue("Expected at least 2 voice intent broadcasts", broadcasts.size >= 2)
        val firstDecoded = GhanaianEnglishIntentEngine.fromBroadcastIntent(broadcasts[0])
        val secondDecoded = GhanaianEnglishIntentEngine.fromBroadcastIntent(broadcasts[1])
        assertEquals(MapVoiceIntentType.CENTER_ON_USER, firstDecoded?.intentType)
        assertEquals(MapVoiceIntentType.CHECK_OVERTAKE_SAFETY, secondDecoded?.intentType)

        // Voice command to stop hands-free service
        val stopVoice = VoiceCommandServiceContract.buildProcessTextIntent(
            context = application,
            transcript = "Stop listening",
            languageTag = VoiceLanguage.GHANA_ENGLISH.bcp47Tag
        )
        service.onStartCommand(stopVoice, 0, 4)

        assertFalse(HandsFreeVoiceCommandService.serviceState.value.isServiceRunning)
    }

    @Test
    fun handsFreeService_withoutMicrophonePermissionRefusesStartSafely() {
        Shadows.shadowOf(application).denyPermissions(Manifest.permission.RECORD_AUDIO)

        val startIntent = VoiceCommandServiceContract.buildStartHandsFreeIntent(
            context = application,
            languageTag = VoiceLanguage.GHANA_ENGLISH.bcp47Tag,
            continuousMode = true
        )
        val controller = Robolectric.buildService(HandsFreeVoiceCommandService::class.java, startIntent)
        controller.create().startCommand(0, 1)

        assertFalse(HandsFreeVoiceCommandService.serviceState.value.isServiceRunning)
    }
}
