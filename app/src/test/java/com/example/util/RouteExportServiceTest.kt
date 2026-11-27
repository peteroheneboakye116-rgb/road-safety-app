package com.example.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteExportServiceTest {

    private val sampleCoordinates = listOf(
        ExportCoordinatePoint(
            name = "Aburi Toll & Overlook",
            latitude = 5.8481,
            longitude = -0.1745,
            orderIndex = 1,
            category = "Scenic",
            notes = "Escarpment ridge & view"
        ),
        ExportCoordinatePoint(
            name = "Accra Circle",
            latitude = 5.5698,
            longitude = -0.2145,
            orderIndex = 0,
            category = "Start",
            notes = "Departure hub"
        ),
        ExportCoordinatePoint(
            name = "Nsawam \"Bypass\" Junction",
            latitude = 5.8089,
            longitude = -0.3514,
            orderIndex = 2,
            category = "Fuel",
            notes = "Rest stop\nCheck tires"
        )
    )

    @Test
    fun generateGpx_ordersCoordinatesAndEscapesXmlSpecialCharacters() {
        val gpx = RouteExportService.generateGpx(
            routeTitle = "Accra & Aburi Convoy",
            routeDescription = "High-speed <road> route",
            coordinates = sampleCoordinates
        )

        assertTrue(gpx.contains("""<gpx version="1.1""""))
        assertTrue(gpx.contains("<name>Accra &amp; Aburi Convoy</name>"))
        assertTrue(gpx.contains("<desc>High-speed &lt;road&gt; route</desc>"))
        assertTrue(gpx.contains("""<wpt lat="5.5698" lon="-0.2145">"""))
        assertTrue(gpx.contains("<name>Aburi Toll &amp; Overlook</name>"))
        assertTrue(gpx.contains("<rte>"))
        assertTrue(gpx.contains("<trkseg>"))

        // Order index 0 (Accra Circle) appears before order index 1 (Aburi Toll)
        val accraIdx = gpx.indexOf("Accra Circle")
        val aburiIdx = gpx.indexOf("Aburi Toll &amp; Overlook")
        assertTrue(accraIdx in 1 until aburiIdx)
    }

    @Test
    fun generateKml_includesPlacemarksAndLineStringCoordinates() {
        val kml = RouteExportService.generateKml(
            routeTitle = "Accra -> Nsawam",
            routeDescription = "Safe corridor",
            coordinates = sampleCoordinates
        )

        assertTrue(kml.contains("""<kml xmlns="http://www.opengis.net/kml/2.2">"""))
        assertTrue(kml.contains("<name>Accra -&gt; Nsawam</name>"))
        assertTrue(kml.contains("<Point>"))
        assertTrue(kml.contains("<coordinates>-0.2145,5.5698,0</coordinates>"))
        assertTrue(kml.contains("<LineString>"))
        assertTrue(kml.contains("-0.2145,5.5698,0 -0.1745,5.8481,0 -0.3514,5.8089,0"))
    }

    @Test
    fun generateGeoJson_producesValidRfc7946FeatureCollection() {
        val rawJson = RouteExportService.generateGeoJson(
            routeTitle = "Ghana \"Gold\" Corridor",
            routeDescription = "Line1\nLine2",
            coordinates = sampleCoordinates
        )

        val root = Json.parseToJsonElement(rawJson).jsonObject
        assertEquals("FeatureCollection", root["type"]?.jsonPrimitive?.content)
        val features = root["features"]!!.jsonArray
        // 3 ordered Point features + 1 LineString route feature
        assertEquals(4, features.size)

        val firstPoint = features[0].jsonObject
        assertEquals("Point", firstPoint["geometry"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        val firstCoords = firstPoint["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        assertEquals(-0.2145, firstCoords[0].jsonPrimitive.double, 1e-6)
        assertEquals(5.5698, firstCoords[1].jsonPrimitive.double, 1e-6)
        assertEquals("Accra Circle", firstPoint["properties"]!!.jsonObject["name"]!!.jsonPrimitive.content)

        val thirdPoint = features[2].jsonObject
        assertEquals("Nsawam \"Bypass\" Junction", thirdPoint["properties"]!!.jsonObject["name"]!!.jsonPrimitive.content)

        val lineFeature = features[3].jsonObject
        assertEquals("LineString", lineFeature["geometry"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals(3, lineFeature["geometry"]!!.jsonObject["coordinates"]!!.jsonArray.size)
        assertEquals("Ghana \"Gold\" Corridor", lineFeature["properties"]!!.jsonObject["routeTitle"]!!.jsonPrimitive.content)
        assertEquals(3, lineFeature["properties"]!!.jsonObject["pointCount"]!!.jsonPrimitive.int)
    }

    @Test
    fun sanitizeFileName_handlesSpacesSymbolsAndBlankInputs() {
        assertEquals("accra_aburi_route", RouteExportService.sanitizeFileName("Accra / Aburi Route!"))
        assertEquals("road_safety_route", RouteExportService.sanitizeFileName("   ***   "))
        assertFalse(RouteExportService.sanitizeFileName("A/B:C*D?").contains("/"))
    }
}
