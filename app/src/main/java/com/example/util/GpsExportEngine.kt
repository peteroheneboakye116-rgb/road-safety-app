package com.example.util

import android.content.Context
import android.content.Intent
import com.example.data.model.RoadTripItinerary
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class GpsExportFormat(val extension: String, val mimeType: String, val displayName: String) {
    GPX("gpx", "application/gpx+xml", "GPX (Garmin / External GPS)"),
    KML("kml", "application/vnd.google-earth.kml+xml", "KML (Google Earth / Maps)"),
    GEOJSON("geojson", "application/geo+json", "GeoJSON (GIS & Navigation)"),
    CSV("csv", "text/csv", "CSV (Spreadsheet & Waypoints)")
}

object GpsExportEngine {

    private fun escapeXml(str: String): String {
        return str.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun getIsoTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    /**
     * Generates a valid GPX 1.1 XML string compatible with Garmin devices,
     * handheld GPS, OsmAnd, and Outdoor navigation tools.
     */
    fun exportToGpx(itinerary: RoadTripItinerary, pins: List<TravelPin> = emptyList()): String {
        val waypoints = itinerary.getTypedWaypoints()
        val isoTime = getIsoTimestamp()
        val safeTitle = escapeXml(itinerary.title.ifBlank { "TrailPin Route" })
        val safeDesc = escapeXml(itinerary.description.ifBlank { "Exported from TrailPin Android" })

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<gpx version="1.1" creator="TrailPin Navigation System" """)
        sb.appendLine("""     xmlns="http://www.topografix.com/GPX/1/1" """)
        sb.appendLine("""     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" """)
        sb.appendLine("""     xsi:schemaLocation="http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd">""")
        sb.appendLine("""  <metadata>""")
        sb.appendLine("""    <name>$safeTitle</name>""")
        sb.appendLine("""    <desc>$safeDesc</desc>""")
        sb.appendLine("""    <time>$isoTime</time>""")
        sb.appendLine("""  </metadata>""")

        // Individual waypoints (wpt)
        waypoints.forEach { wp ->
            val name = escapeXml(wp.name)
            val desc = escapeXml("${wp.category} - ${wp.stopNotes}".trim().removePrefix("-").trim())
            sb.appendLine("""  <wpt lat="${wp.latitude}" lon="${wp.longitude}">""")
            sb.appendLine("""    <name>$name</name>""")
            sb.appendLine("""    <desc>$desc</desc>""")
            sb.appendLine("""    <sym>Flag, Blue</sym>""")
            sb.appendLine("""    <type>${escapeXml(wp.category)}</type>""")
            sb.appendLine("""  </wpt>""")
        }

        // Additional attached pins
        pins.forEach { pin ->
            sb.appendLine("""  <wpt lat="${pin.latitude}" lon="${pin.longitude}">""")
            sb.appendLine("""    <name>${escapeXml(pin.title)}</name>""")
            sb.appendLine("""    <desc>${escapeXml(pin.description)}</desc>""")
            sb.appendLine("""    <sym>Scenic Area</sym>""")
            sb.appendLine("""    <type>${escapeXml(pin.category)}</type>""")
            sb.appendLine("""  </wpt>""")
        }

        // Navigation Route (rte)
        if (waypoints.isNotEmpty()) {
            sb.appendLine("""  <rte>""")
            sb.appendLine("""    <name>$safeTitle</name>""")
            sb.appendLine("""    <desc>Turn-by-turn route plan</desc>""")
            waypoints.forEach { wp ->
                sb.appendLine("""    <rtept lat="${wp.latitude}" lon="${wp.longitude}">""")
                sb.appendLine("""      <name>${escapeXml(wp.name)}</name>""")
                sb.appendLine("""    </rtept>""")
            }
            sb.appendLine("""  </rte>""")

            // Track (trk) with trkseg
            sb.appendLine("""  <trk>""")
            sb.appendLine("""    <name>$safeTitle Track</name>""")
            sb.appendLine("""    <trkseg>""")
            waypoints.forEach { wp ->
                sb.appendLine("""      <trkpt lat="${wp.latitude}" lon="${wp.longitude}">""")
                sb.appendLine("""        <name>${escapeXml(wp.name)}</name>""")
                sb.appendLine("""      </trkpt>""")
            }
            sb.appendLine("""    </trkseg>""")
            sb.appendLine("""  </trk>""")
        }

        sb.appendLine("""</gpx>""")
        return sb.toString()
    }

    /**
     * Generates a valid KML 2.2 XML file for Google Earth, Maps.me, Organic Maps.
     */
    fun exportToKml(itinerary: RoadTripItinerary, pins: List<TravelPin> = emptyList()): String {
        val waypoints = itinerary.getTypedWaypoints()
        val safeTitle = escapeXml(itinerary.title.ifBlank { "TrailPin Route" })
        val safeDesc = escapeXml(itinerary.description.ifBlank { "Exported from TrailPin" })

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
        sb.appendLine("""  <Document>""")
        sb.appendLine("""    <name>$safeTitle</name>""")
        sb.appendLine("""    <description>$safeDesc</description>""")
        sb.appendLine("""    <Style id="routeLine">""")
        sb.appendLine("""      <LineStyle>""")
        sb.appendLine("""        <color>ff1496e6</color>""")
        sb.appendLine("""        <width>5</width>""")
        sb.appendLine("""      </LineStyle>""")
        sb.appendLine("""    </Style>""")

        // Placemarks for Waypoints
        waypoints.forEachIndexed { index, wp ->
            sb.appendLine("""    <Placemark>""")
            sb.appendLine("""      <name>${index + 1}. ${escapeXml(wp.name)}</name>""")
            sb.appendLine("""      <description>${escapeXml(wp.stopNotes)}</description>""")
            sb.appendLine("""      <Point>""")
            sb.appendLine("""        <coordinates>${wp.longitude},${wp.latitude},0</coordinates>""")
            sb.appendLine("""      </Point>""")
            sb.appendLine("""    </Placemark>""")
        }

        // Placemarks for extra pins
        pins.forEach { pin ->
            sb.appendLine("""    <Placemark>""")
            sb.appendLine("""      <name>${escapeXml(pin.title)}</name>""")
            sb.appendLine("""      <description>${escapeXml(pin.description)} (${pin.category})</description>""")
            sb.appendLine("""      <Point>""")
            sb.appendLine("""        <coordinates>${pin.longitude},${pin.latitude},0</coordinates>""")
            sb.appendLine("""      </Point>""")
            sb.appendLine("""    </Placemark>""")
        }

        // LineString connecting all waypoints
        if (waypoints.size >= 2) {
            val coordsString = waypoints.joinToString(" ") { "${it.longitude},${it.latitude},0" }
            sb.appendLine("""    <Placemark>""")
            sb.appendLine("""      <name>$safeTitle Driving Path</name>""")
            sb.appendLine("""      <styleUrl>#routeLine</styleUrl>""")
            sb.appendLine("""      <LineString>""")
            sb.appendLine("""        <tessellate>1</tessellate>""")
            sb.appendLine("""        <coordinates>$coordsString</coordinates>""")
            sb.appendLine("""      </LineString>""")
            sb.appendLine("""    </Placemark>""")
        }

        sb.appendLine("""  </Document>""")
        sb.appendLine("""</kml>""")
        return sb.toString()
    }

    /**
     * Generates a standard RFC 7946 GeoJSON FeatureCollection.
     */
    fun exportToGeoJson(itinerary: RoadTripItinerary, pins: List<TravelPin> = emptyList()): String {
        val waypoints = itinerary.getTypedWaypoints()
        val features = mutableListOf<String>()

        // Point features
        waypoints.forEachIndexed { index, wp ->
            features.add(
                """    {
      "type": "Feature",
      "geometry": {
        "type": "Point",
        "coordinates": [${wp.longitude}, ${wp.latitude}]
      },
      "properties": {
        "order": ${index + 1},
        "name": "${wp.name.replace("\"", "\\\"")}",
        "category": "${wp.category.replace("\"", "\\\"")}",
        "stopNotes": "${wp.stopNotes.replace("\"", "\\\"")}",
        "stayMinutes": ${wp.stayMinutes}
      }
    }"""
            )
        }

        // Extra pins
        pins.forEach { pin ->
            features.add(
                """    {
      "type": "Feature",
      "geometry": {
        "type": "Point",
        "coordinates": [${pin.longitude}, ${pin.latitude}]
      },
      "properties": {
        "name": "${pin.title.replace("\"", "\\\"")}",
        "category": "${pin.category.replace("\"", "\\\"")}",
        "rating": ${pin.rating},
        "description": "${pin.description.replace("\"", "\\\"")}"
      }
    }"""
            )
        }

        // Route LineString feature
        if (waypoints.size >= 2) {
            val coordPairs = waypoints.joinToString(",\n          ") { "[${it.longitude}, ${it.latitude}]" }
            features.add(
                """    {
      "type": "Feature",
      "geometry": {
        "type": "LineString",
        "coordinates": [
          $coordPairs
        ]
      },
      "properties": {
        "routeTitle": "${itinerary.title.replace("\"", "\\\"")}",
        "totalDistanceKm": ${itinerary.totalDistanceKm},
        "estimatedDurationHours": ${itinerary.estimatedDurationHours}
      }
    }"""
            )
        }

        return """{
  "type": "FeatureCollection",
  "features": [
${features.joinToString(",\n")}
  ]
}"""
    }

    /**
     * Generates standard comma-separated values (CSV) for spreadsheet or simple GPS input.
     */
    fun exportToCsv(itinerary: RoadTripItinerary, pins: List<TravelPin> = emptyList()): String {
        val sb = StringBuilder()
        sb.appendLine("Name,Latitude,Longitude,Order,Category,Notes,StayDurationMinutes")

        itinerary.getTypedWaypoints().forEachIndexed { index, wp ->
            val safeName = "\"${wp.name.replace("\"", "\"\"")}\""
            val safeCat = "\"${wp.category.replace("\"", "\"\"")}\""
            val safeNotes = "\"${wp.stopNotes.replace("\"", "\"\"")}\""
            sb.appendLine("$safeName,${wp.latitude},${wp.longitude},${index + 1},$safeCat,$safeNotes,${wp.stayMinutes}")
        }

        pins.forEach { pin ->
            val safeName = "\"${pin.title.replace("\"", "\"\"")}\""
            val safeCat = "\"${pin.category.replace("\"", "\"\"")}\""
            val safeNotes = "\"${pin.description.replace("\"", "\"\"")}\""
            sb.appendLine("$safeName,${pin.latitude},${pin.longitude},0,$safeCat,$safeNotes,0")
        }

        return sb.toString()
    }

    /**
     * Writes an actual route export file in cache and shares it via FileProvider (`EXTRA_STREAM`)
     * so external GPS/navigation/messaging apps receive a downloadable `.gpx`, `.kml`, `.geojson`, or `.csv` file.
     */
    fun shareRoute(
        context: Context,
        content: String,
        format: GpsExportFormat,
        title: String
    ) {
        val fileName = "${RouteExportService.sanitizeFileName(title)}.${format.extension}"
        val sendIntent = try {
            val exportDir = java.io.File(context.cacheDir, "route_exports").apply { mkdirs() }
            val file = java.io.File(exportDir, fileName)
            file.writeText(content, Charsets.UTF_8)
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_SUBJECT, "$title ($fileName)")
                putExtra(Intent.EXTRA_TITLE, fileName)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newUri(context.contentResolver, fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_SUBJECT, "$title ($fileName)")
                putExtra(Intent.EXTRA_TEXT, content)
                putExtra(Intent.EXTRA_TITLE, fileName)
            }
        }
        val chooser = Intent.createChooser(sendIntent, "Export to GPS or Navigation App ($fileName)").apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }
}
