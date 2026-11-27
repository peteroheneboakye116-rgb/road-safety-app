package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiAppCommandEngineTest {

    private val engine = AiAppCommandEngine()

    @Test
    fun parseDirectiveJson_parsesNavigateTabCommand() {
        val json = """
            {
              "action": "NAVIGATE_TAB",
              "targetTab": 1,
              "identifiedEntity": "Radar & Convoy Screen",
              "spokenResponse": "Opening the Convoy Radar dashboard now."
            }
        """.trimIndent()

        val directive = engine.parseDirectiveJson(json)
        assertEquals(AiAppAction.NAVIGATE_TAB, directive.action)
        assertEquals(1, directive.targetTab)
        assertEquals("Radar & Convoy Screen", directive.identifiedEntity)
        assertEquals("Opening the Convoy Radar dashboard now.", directive.spokenResponse)
    }

    @Test
    fun parseDirectiveJson_parsesReportRoadSignAndMapLayerCommands() {
        val reportJson = """
            {
              "action": "REPORT_ROAD_SIGN",
              "signType": "SPEED_RAMP",
              "targetName": "Legon Junction Ramp",
              "speedLimitKmh": 30,
              "identifiedEntity": "Speed Bump Sign",
              "spokenResponse": "Reported a 30 km/h speed ramp ahead."
            }
        """.trimIndent()
        val reportDirective = engine.parseDirectiveJson(reportJson)
        assertEquals(AiAppAction.REPORT_ROAD_SIGN, reportDirective.action)
        assertEquals("SPEED_RAMP", reportDirective.signType)
        assertEquals("Legon Junction Ramp", reportDirective.targetName)
        assertEquals(30, reportDirective.speedLimitKmh)

        val layerJson = """
            {
              "action": "SWITCH_MAP_LAYER",
              "mapLayer": "SATELLITE_LIVE",
              "identifiedEntity": "Satellite Live Layer",
              "spokenResponse": "Switched map to Satellite Live view."
            }
        """.trimIndent()
        val layerDirective = engine.parseDirectiveJson(layerJson)
        assertEquals(AiAppAction.SWITCH_MAP_LAYER, layerDirective.action)
        assertEquals("SATELLITE_LIVE", layerDirective.mapLayer)

        val cacheRegionJson = """
            {
              "action": "CACHE_MAP_REGION",
              "targetName": "Accra – Aburi Highway",
              "identifiedEntity": "Offline Map Region Cache",
              "spokenResponse": "Downloading this map region for offline safety navigation."
            }
        """.trimIndent()
        val cacheDirective = engine.parseDirectiveJson(cacheRegionJson)
        assertEquals(AiAppAction.CACHE_MAP_REGION, cacheDirective.action)
        assertEquals("Accra – Aburi Highway", cacheDirective.targetName)
    }

    @Test
    fun parseDirectiveJson_unknownActionFallsBackToNone() {
        val json = """
            {
              "action": "UNSUPPORTED_ACTION",
              "identifiedEntity": "Road Safety App",
              "spokenResponse": "Here is what is on your screen."
            }
        """.trimIndent()
        val directive = engine.parseDirectiveJson(json)
        assertEquals(AiAppAction.NONE, directive.action)
        assertEquals("Here is what is on your screen.", directive.spokenResponse)
    }

    @Test
    fun appContextSnapshot_includesAllAppStateSections() {
        val snapshot = AppContextSnapshot(
            activeTabIndex = 0,
            activeTabName = "Map",
            mapEngineName = "Google Maps Compose",
            mapLayerName = "Satellite Live",
            centerLat = 5.6164,
            centerLng = -0.2339,
            zoom = 14.0,
            userLat = 5.6164,
            userLng = -0.2339,
            currentSpeedKmh = 42,
            speedLimitKmh = 50,
            isCoPilotActive = true,
            isDriveSimulatorActive = true,
            selectedVoiceLanguage = VoiceLanguage.TWI,
            activeItineraryTitle = "Accra – Aburi & Nsawam Safety Route",
            activeItinerarySummary = "36.5 km, 4 stops",
            availableItinerariesSummary = "Accra – Aburi & Nsawam Safety Route",
            roadSignsSummary = "Achimota Forest Speed Ramps [Speed Bump/Ramp, 40 km/h]",
            routeCorridorSignsSummary = "Achimota Forest Speed Ramps (40m from GPS)",
            pinsSummary = "Aburi Botanical Gardens",
            favoritesSummary = "Legon Gate",
            offlineCacheSummary = "1 cached trips, 24 cached map tiles",
            radarSummary = "2 cars ahead, 1 cars behind"
        )

        val promptContext = snapshot.toPromptContext()
        assertTrue(promptContext.contains("APP: Road Safety App"))
        assertTrue(promptContext.contains("Satellite Live"))
        assertTrue(promptContext.contains("Accra – Aburi & Nsawam Safety Route"))
        assertTrue(promptContext.contains("Achimota Forest Speed Ramps"))
        assertTrue(promptContext.contains("24 cached map tiles"))
        assertTrue(promptContext.contains("Twi"))
    }
}
