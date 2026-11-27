package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GhanaianVoiceCommandTest {

    @Test
    fun twiCommands_parseCorrectlyWithAndWithoutDiacritics() {
        assertEquals(
            VoiceCommandResult.AnnounceHazardsAhead,
            VoiceCommandManager.parseCommand("Dɛn na ɛwɔ anim?")
        )
        assertEquals(
            VoiceCommandResult.AnnounceHazardsAhead,
            VoiceCommandManager.parseCommand("den na ewo anim")
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Bɔ pin wɔ ha") is VoiceCommandResult.PinCurrentLocation
        )
        assertTrue(
            VoiceCommandManager.parseCommand("bo pin wo ha") is VoiceCommandResult.PinCurrentLocation
        )
        assertEquals(
            VoiceCommandResult.ReportHazard("SPEED_RAMP"),
            VoiceCommandManager.parseCommand("Speed ramp wɔ ha")
        )
        assertEquals(
            VoiceCommandResult.ReportHazard("ZEBRA_CROSSING"),
            VoiceCommandManager.parseCommand("Nnipa twam")
        )
        assertEquals(
            VoiceCommandResult.AnnounceCarsAhead,
            VoiceCommandManager.parseCommand("Kaa wɔ anim?")
        )
        assertEquals(
            VoiceCommandResult.AnnounceCarsBehind,
            VoiceCommandManager.parseCommand("Kaa wɔ akyi?")
        )
        assertEquals(
            VoiceCommandResult.AnnounceSpeed,
            VoiceCommandManager.parseCommand("Me kɔ ntɛm sɛn?")
        )
        assertEquals(
            VoiceCommandResult.AnnounceNextWaypoint,
            VoiceCommandManager.parseCommand("Baabi a yɛrekɔ")
        )
        assertEquals(
            VoiceCommandResult.OpenRadarDashboard,
            VoiceCommandManager.parseCommand("Bue radar")
        )
    }

    @Test
    fun gaEweDagbaniHausaPidginCommands_parseCorrectly() {
        // Ga
        assertEquals(
            VoiceCommandResult.AnnounceHazardsAhead,
            VoiceCommandManager.parseCommand("Mɛni yɔ hiɛ?")
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Kɛ he nɛɛ") is VoiceCommandResult.PinCurrentLocation
        )
        assertEquals(
            VoiceCommandResult.AnnounceCarsAhead,
            VoiceCommandManager.parseCommand("Tsɔne yɛ hiɛ")
        )

        // Ewe
        assertEquals(
            VoiceCommandResult.AnnounceHazardsAhead,
            VoiceCommandManager.parseCommand("Nuka le ngɔgbe?")
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Dzra afisia") is VoiceCommandResult.PinCurrentLocation
        )
        assertEquals(
            VoiceCommandResult.ReportHazard("SPEED_RAMP"),
            VoiceCommandManager.parseCommand("Mɔdzi kpo")
        )
        assertEquals(
            VoiceCommandResult.AnnounceCarsAhead,
            VoiceCommandManager.parseCommand("Ʋu le ngɔgbe?")
        )

        // Dagbani
        assertEquals(
            VoiceCommandResult.AnnounceHazardsAhead,
            VoiceCommandManager.parseCommand("Bo n-be tooni?")
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Gbaagi kpe") is VoiceCommandResult.PinCurrentLocation
        )

        // Hausa (Ghana)
        assertEquals(
            VoiceCommandResult.AnnounceHazardsAhead,
            VoiceCommandManager.parseCommand("Me ke gaba?")
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Ajiye nan") is VoiceCommandResult.PinCurrentLocation
        )

        // Ghanaian Pidgin / English
        assertEquals(
            VoiceCommandResult.AnnounceHazardsAhead,
            VoiceCommandManager.parseCommand("Wetin dey front?")
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Pin dis place") is VoiceCommandResult.PinCurrentLocation
        )
        assertEquals(
            VoiceCommandResult.ReportHazard("SPEED_RAMP"),
            VoiceCommandManager.parseCommand("Speed ramp dey here")
        )
    }

    @Test
    fun ghanaianLocalizedFeedback_returnsNonEmptyTextForAllLanguages() {
        VoiceLanguage.values().forEach { lang ->
            assertTrue(GhanaianVoiceStrings.roadClear(lang).isNotBlank())
            assertTrue(GhanaianVoiceStrings.pinSaved(lang, "Accra Spot").isNotBlank())
            assertTrue(GhanaianVoiceStrings.speedStatus(lang, 45, 50).isNotBlank())
            assertTrue(GhanaianVoiceStrings.languageSwitched(lang).isNotBlank())
            assertTrue(lang.sampleCommands().isNotEmpty())
        }
    }

    @Test
    fun satelliteLiveLayer_isDefaultAndVoiceCommandSwitchesToSatelliteLive() {
        val defaultState = com.example.ui.viewmodel.TrailUiState()
        assertEquals(com.example.ui.components.MapLayerType.SATELLITE_LIVE, defaultState.mapLayer)
        assertEquals(
            VoiceCommandResult.ChangeMapLayer("SATELLITE_LIVE"),
            VoiceCommandManager.parseCommand("Switch to satellite")
        )
        assertEquals(
            VoiceCommandResult.ChangeMapLayer("SATELLITE_LIVE"),
            VoiceCommandManager.parseCommand("Soro mfoni")
        )
    }

    @Test
    fun aiVoiceAppCommandAndRoadSignIdentification_parseCorrectly() {
        assertEquals(
            VoiceCommandResult.IdentifyRouteSigns,
            VoiceCommandManager.parseCommand("Identify road safety signs ahead")
        )
        assertEquals(
            VoiceCommandResult.IdentifyRouteSigns,
            VoiceCommandManager.parseCommand("Scan route signs")
        )
        assertEquals(
            VoiceCommandResult.IdentifyRouteSigns,
            VoiceCommandManager.parseCommand("Kyere kwan so ahyensode")
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Identify everything on radar") is VoiceCommandResult.AskAiAssistant
        )
        assertTrue(
            VoiceCommandManager.parseCommand("Identify everything on this screen") is VoiceCommandResult.AskAiAssistant
        )
        assertEquals(
            VoiceCommandResult.CacheCurrentRegionOffline,
            VoiceCommandManager.parseCommand("Cache this map region")
        )
        assertEquals(
            VoiceCommandResult.CacheCurrentRegionOffline,
            VoiceCommandManager.parseCommand("Download map offline")
        )
    }
}
