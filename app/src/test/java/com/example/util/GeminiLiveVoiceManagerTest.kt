package com.example.util

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiLiveVoiceManagerTest {

    @Test
    fun initialStateUsesGemini38LiveAndAoedeVoice() {
        val manager = GeminiLiveVoiceManager()
        val state = manager.state.value

        assertEquals("gemini-3.8-live", state.modelName)
        assertEquals(LiveConnectionState.Disconnected, state.connectionState)
        assertEquals(GeminiLiveVoice.AOEDE, state.selectedVoice)
        assertTrue(state.interruptionsEnabled)
        assertTrue(state.turns.isEmpty())
    }

    @Test
    fun voiceSelectionAndInterruptionsUpdateState() {
        val manager = GeminiLiveVoiceManager()

        manager.selectVoice(GeminiLiveVoice.CHARON)
        manager.setInterruptionsEnabled(false)

        val state = manager.state.value
        assertEquals(GeminiLiveVoice.CHARON, state.selectedVoice)
        assertFalse(state.interruptionsEnabled)
    }

    @Test
    fun streamingTranscriptChunksMergeBySpeakerAndClearCleanly() {
        val manager = GeminiLiveVoiceManager()

        manager.appendTranscriptChunk(LiveSpeaker.USER, "How is")
        manager.appendTranscriptChunk(LiveSpeaker.USER, "traffic ahead?")
        manager.appendTranscriptChunk(LiveSpeaker.MODEL, "Clear highway")
        manager.appendTranscriptChunk(LiveSpeaker.MODEL, "for 3 kilometers.")

        val turns = manager.state.value.turns
        assertEquals(2, turns.size)
        assertEquals(LiveSpeaker.USER, turns[0].speaker)
        assertEquals("How is traffic ahead?", turns[0].text)
        assertEquals(LiveSpeaker.MODEL, turns[1].speaker)
        assertEquals("Clear highway for 3 kilometers.", turns[1].text)

        manager.clearTranscript()
        assertTrue(manager.state.value.turns.isEmpty())
    }

    @Test
    fun sendTextPromptWithoutActiveSessionSurfacesRealError() = runTest {
        val manager = GeminiLiveVoiceManager()
        manager.sendTextPrompt(this, "Any speed bumps ahead?")

        assertTrue(manager.state.value.connectionState is LiveConnectionState.Error)
    }

    @Test
    fun disconnectedLiveManagerDoesNotThrowWhenNotifyingRoadSign() = runTest {
        val executor = object : LiveAppToolExecutor {
            override fun getFullAppStateJson() = mapOf("status" to "ok")
            override fun navigateToScreen(tabName: String) = mapOf("status" to tabName)
            override fun switchMapControl(layerName: String?, zoomAction: String?, centerOnUser: Boolean, toggleEngine: Boolean) = mapOf("status" to "ok")
            override fun identifyRoadSignsOnRoute() = mapOf("status" to "ok")
            override fun pinOrReportRoadSign(mode: String, title: String, signType: String?, speedLimitKmh: Int?) = mapOf("status" to "ok")
            override fun controlRoutingAndCoPilot(command: String, itineraryQuery: String?) = mapOf("status" to "ok")
            override fun switchVoiceLanguage(languageCode: String) = mapOf("status" to languageCode)
        }
        val manager = GeminiLiveVoiceManager(toolExecutor = executor)
        assertFalse(manager.isConnected())

        val sign = com.example.data.model.RoadFurnitureHazard(
            id = "gh_achimota",
            type = com.example.data.model.RoadFurnitureType.SPEED_RAMP,
            title = "Achimota Forest Speed Ramps",
            latitude = 5.6164,
            longitude = -0.2339,
            speedLimitKmh = 40
        )
        manager.notifyRoadSignReached(this, sign, 90, VoiceLanguage.TWI)
        assertEquals(LiveConnectionState.Disconnected, manager.state.value.connectionState)
    }
}
