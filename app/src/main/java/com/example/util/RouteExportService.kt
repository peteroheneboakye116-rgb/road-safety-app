package com.example.util

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.local.CachedRouteCoordinateEntity
import com.example.data.local.OfflineMapCacheDao
import com.example.data.local.TrailLocalDatabase
import com.example.data.model.RoadTripItinerary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class RouteExportFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String
) {
    GPX("gpx", "application/gpx+xml", "GPX 1.1 (Garmin / OsmAnd / GPS)"),
    KML("kml", "application/vnd.google-earth.kml+xml", "KML 2.2 (Google Earth / Maps)"),
    GEOJSON("geojson", "application/geo+json", "GeoJSON (RFC 7946 GIS / Web)");

    companion object {
        fun fromGpsFormat(format: GpsExportFormat): RouteExportFormat = when (format) {
            GpsExportFormat.GPX -> GPX
            GpsExportFormat.KML -> KML
            GpsExportFormat.GEOJSON -> GEOJSON
            GpsExportFormat.CSV -> GPX
        }
    }
}

data class ExportCoordinatePoint(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val orderIndex: Int = 0,
    val category: String = "Waypoint",
    val notes: String = "",
    val stayMinutes: Int = 0
)

data class ExportedRouteFile(
    val fileName: String,
    val routeTitle: String,
    val format: RouteExportFormat,
    val content: String,
    val localFile: File,
    val shareUri: Uri,
    val downloadUri: Uri? = null,
    val pointCount: Int,
    val byteSize: Int
)

/**
 * Service that reads route coordinates from the local Room database (or an explicit coordinate list),
 * formats standards-compliant GPX, KML, and GeoJSON documents, writes downloadable files,
 * and exposes FileProvider + MediaStore Downloads URIs for sharing and offline export.
 */
class RouteExportService(
    private val context: Context,
    private val offlineCacheDao: OfflineMapCacheDao = TrailLocalDatabase.getInstance(context).offlineMapCacheDao()
) {

    /**
     * Loads coordinates from the local Room database (`cached_route_coordinates` / `cached_itineraries`)
     * and generates a downloadable, FileProvider-shareable GPX, KML, or GeoJSON file.
     *
     * @param itineraryId Optional specific cached itinerary ID; defaults to the most recently cached route.
     * @param fallbackItinerary Optional in-memory itinerary used if no Room coordinates exist yet.
     */
    suspend fun exportFromLocalDatabase(
        itineraryId: String? = null,
        format: RouteExportFormat,
        saveToDownloads: Boolean = false,
        fallbackItinerary: RoadTripItinerary? = null
    ): Result<ExportedRouteFile> = withContext(Dispatchers.IO) {
        runCatching {
            val cachedWithCoords = when {
                !itineraryId.isNullOrBlank() -> offlineCacheDao.getCachedItinerary(itineraryId)
                else -> offlineCacheDao.getAllCachedItinerariesSync().firstOrNull()
            }

            val directCoordinates = if (!itineraryId.isNullOrBlank()) {
                offlineCacheDao.getRouteCoordinatesForItinerary(itineraryId)
            } else {
                cachedWithCoords?.coordinates ?: offlineCacheDao.getAllRouteCoordinatesSync()
            }

            val resolvedPoints: List<ExportCoordinatePoint> = when {
                directCoordinates.isNotEmpty() -> directCoordinates
                    .sortedBy { it.orderIndex }
                    .map { it.toExportPoint() }
                fallbackItinerary != null -> fallbackItinerary.getTypedWaypoints()
                    .sortedBy { it.orderIndex }
                    .mapIndexed { idx, wp ->
                        ExportCoordinatePoint(
                            name = wp.name,
                            latitude = wp.latitude,
                            longitude = wp.longitude,
                            orderIndex = idx,
                            category = wp.category,
                            notes = wp.stopNotes,
                            stayMinutes = wp.stayMinutes
                        )
                    }
                else -> emptyList()
            }

            require(resolvedPoints.isNotEmpty()) {
                "No route coordinates found in the local database."
            }

            val title = cachedWithCoords?.itinerary?.title
                ?: fallbackItinerary?.title
                ?: "Road Safety Route"
            val description = cachedWithCoords?.itinerary?.description
                ?: fallbackItinerary?.description
                ?: "Exported offline route from local database"

            exportCoordinatesInternal(
                routeTitle = title,
                routeDescription = description,
                coordinates = resolvedPoints,
                format = format,
                saveToDownloads = saveToDownloads
            )
        }
    }

    /**
     * Generates a downloadable GPX, KML, or GeoJSON file from a Room [CachedRouteCoordinateEntity] list.
     */
    suspend fun exportCachedCoordinates(
        routeTitle: String,
        routeDescription: String = "Exported route coordinates",
        coordinates: List<CachedRouteCoordinateEntity>,
        format: RouteExportFormat,
        saveToDownloads: Boolean = false
    ): Result<ExportedRouteFile> = withContext(Dispatchers.IO) {
        runCatching {
            val points = coordinates.sortedBy { it.orderIndex }.map { it.toExportPoint() }
            require(points.isNotEmpty()) { "Coordinate list cannot be empty." }
            exportCoordinatesInternal(routeTitle, routeDescription, points, format, saveToDownloads)
        }
    }

    /**
     * Generates a downloadable GPX, KML, or GeoJSON file from any [ExportCoordinatePoint] list.
     */
    suspend fun exportCoordinatePoints(
        routeTitle: String,
        routeDescription: String = "Exported route coordinates",
        coordinates: List<ExportCoordinatePoint>,
        format: RouteExportFormat,
        saveToDownloads: Boolean = false
    ): Result<ExportedRouteFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(coordinates.isNotEmpty()) { "Coordinate list cannot be empty." }
            exportCoordinatesInternal(routeTitle, routeDescription, coordinates, format, saveToDownloads)
        }
    }

    private fun exportCoordinatesInternal(
        routeTitle: String,
        routeDescription: String,
        coordinates: List<ExportCoordinatePoint>,
        format: RouteExportFormat,
        saveToDownloads: Boolean
    ): ExportedRouteFile {
        val cleanTitle = routeTitle.trim().ifBlank { "Road_Safety_Route" }
        val fileName = "${sanitizeFileName(cleanTitle)}.${format.extension}"
        val content = generateContent(cleanTitle, routeDescription, coordinates, format)

        val exportDir = File(context.cacheDir, EXPORT_SUBDIR).apply { mkdirs() }
        val localFile = File(exportDir, fileName)
        localFile.writeText(content, Charsets.UTF_8)

        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            localFile
        )

        val downloadUri = if (saveToDownloads) {
            saveFileToDownloads(fileName, format.mimeType, content)
        } else {
            null
        }

        return ExportedRouteFile(
            fileName = fileName,
            routeTitle = cleanTitle,
            format = format,
            content = content,
            localFile = localFile,
            shareUri = shareUri,
            downloadUri = downloadUri,
            pointCount = coordinates.size,
            byteSize = content.toByteArray(Charsets.UTF_8).size
        )
    }

    private fun saveFileToDownloads(fileName: String, mimeType: String, content: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/RoadSafetyExports")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                val downloadsDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "RoadSafetyExports")
                    .apply { mkdirs() }
                val target = File(downloadsDir, fileName)
                target.writeText(content, Charsets.UTF_8)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun buildShareFileIntent(exported: ExportedRouteFile): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = exported.format.mimeType
            putExtra(Intent.EXTRA_SUBJECT, "${exported.routeTitle} (${exported.fileName})")
            putExtra(Intent.EXTRA_TITLE, exported.fileName)
            putExtra(Intent.EXTRA_STREAM, exported.shareUri)
            clipData = ClipData.newUri(context.contentResolver, exported.fileName, exported.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share ${exported.format.name} Route (${exported.fileName})")
    }

    fun shareExportedFile(exported: ExportedRouteFile) {
        val chooser = buildShareFileIntent(exported).apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    companion object {
        private const val EXPORT_SUBDIR = "route_exports"

        private fun CachedRouteCoordinateEntity.toExportPoint() = ExportCoordinatePoint(
            name = name,
            latitude = latitude,
            longitude = longitude,
            orderIndex = orderIndex,
            category = category,
            notes = stopNotes,
            stayMinutes = stayMinutes
        )

        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim()
                .lowercase(Locale.US)
                .replace("[^a-z0-9_\\-]+".toRegex(), "_")
                .trim('_')
            return cleaned.ifBlank { "road_safety_route" }.take(64)
        }

        fun generateContent(
            routeTitle: String,
            routeDescription: String = "Exported route",
            coordinates: List<ExportCoordinatePoint>,
            format: RouteExportFormat
        ): String {
            return when (format) {
                RouteExportFormat.GPX -> generateGpx(routeTitle, routeDescription, coordinates)
                RouteExportFormat.KML -> generateKml(routeTitle, routeDescription, coordinates)
                RouteExportFormat.GEOJSON -> generateGeoJson(routeTitle, routeDescription, coordinates)
            }
        }

        fun generateGpx(
            routeTitle: String,
            routeDescription: String,
            coordinates: List<ExportCoordinatePoint>
        ): String {
            val safeTitle = escapeXml(routeTitle.ifBlank { "Road Safety Route" })
            val safeDesc = escapeXml(routeDescription.ifBlank { "Offline route export" })
            val isoTime = currentIsoUtcTimestamp()
            val sorted = coordinates.sortedBy { it.orderIndex }

            return buildString {
                appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
                appendLine("""<gpx version="1.1" creator="Road Safety RouteExportService"""")
                appendLine("""     xmlns="http://www.topografix.com/GPX/1/1"""")
                appendLine("""     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"""")
                appendLine("""     xsi:schemaLocation="http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd">""")
                appendLine("""  <metadata>""")
                appendLine("""    <name>$safeTitle</name>""")
                appendLine("""    <desc>$safeDesc</desc>""")
                appendLine("""    <time>$isoTime</time>""")
                appendLine("""  </metadata>""")

                sorted.forEachIndexed { idx, pt ->
                    val label = escapeXml(pt.name.ifBlank { "Point ${idx + 1}" })
                    val desc = escapeXml(listOf(pt.category, pt.notes).filter { it.isNotBlank() }.joinToString(" - "))
                    appendLine("""  <wpt lat="${pt.latitude}" lon="${pt.longitude}">""")
                    appendLine("""    <name>$label</name>""")
                    if (desc.isNotBlank()) appendLine("""    <desc>$desc</desc>""")
                    appendLine("""    <type>${escapeXml(pt.category)}</type>""")
                    appendLine("""  </wpt>""")
                }

                if (sorted.isNotEmpty()) {
                    appendLine("""  <rte>""")
                    appendLine("""    <name>$safeTitle</name>""")
                    sorted.forEachIndexed { idx, pt ->
                        appendLine("""    <rtept lat="${pt.latitude}" lon="${pt.longitude}">""")
                        appendLine("""      <name>${escapeXml(pt.name.ifBlank { "Point ${idx + 1}" })}</name>""")
                        appendLine("""    </rtept>""")
                    }
                    appendLine("""  </rte>""")

                    appendLine("""  <trk>""")
                    appendLine("""    <name>$safeTitle Track</name>""")
                    appendLine("""    <trkseg>""")
                    sorted.forEach { pt ->
                        appendLine("""      <trkpt lat="${pt.latitude}" lon="${pt.longitude}" />""")
                    }
                    appendLine("""    </trkseg>""")
                    appendLine("""  </trk>""")
                }
                appendLine("""</gpx>""")
            }
        }

        fun generateKml(
            routeTitle: String,
            routeDescription: String,
            coordinates: List<ExportCoordinatePoint>
        ): String {
            val safeTitle = escapeXml(routeTitle.ifBlank { "Road Safety Route" })
            val safeDesc = escapeXml(routeDescription.ifBlank { "Offline route export" })
            val sorted = coordinates.sortedBy { it.orderIndex }

            return buildString {
                appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
                appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
                appendLine("""  <Document>""")
                appendLine("""    <name>$safeTitle</name>""")
                appendLine("""    <description>$safeDesc</description>""")
                appendLine("""    <Style id="routePathStyle">""")
                appendLine("""      <LineStyle>""")
                appendLine("""        <color>ff0ea5e9</color>""")
                appendLine("""        <width>4</width>""")
                appendLine("""      </LineStyle>""")
                appendLine("""    </Style>""")

                sorted.forEachIndexed { idx, pt ->
                    val label = escapeXml(pt.name.ifBlank { "Point ${idx + 1}" })
                    val desc = escapeXml(listOf(pt.category, pt.notes).filter { it.isNotBlank() }.joinToString(" - "))
                    appendLine("""    <Placemark>""")
                    appendLine("""      <name>${idx + 1}. $label</name>""")
                    if (desc.isNotBlank()) appendLine("""      <description>$desc</description>""")
                    appendLine("""      <Point>""")
                    appendLine("""        <coordinates>${pt.longitude},${pt.latitude},0</coordinates>""")
                    appendLine("""      </Point>""")
                    appendLine("""    </Placemark>""")
                }

                if (sorted.size >= 2) {
                    val lineCoords = sorted.joinToString(" ") { "${it.longitude},${it.latitude},0" }
                    appendLine("""    <Placemark>""")
                    appendLine("""      <name>$safeTitle Path</name>""")
                    appendLine("""      <styleUrl>#routePathStyle</styleUrl>""")
                    appendLine("""      <LineString>""")
                    appendLine("""        <tessellate>1</tessellate>""")
                    appendLine("""        <coordinates>$lineCoords</coordinates>""")
                    appendLine("""      </LineString>""")
                    appendLine("""    </Placemark>""")
                }
                appendLine("""  </Document>""")
                appendLine("""</kml>""")
            }
        }

        fun generateGeoJson(
            routeTitle: String,
            routeDescription: String,
            coordinates: List<ExportCoordinatePoint>
        ): String {
            val sorted = coordinates.sortedBy { it.orderIndex }
            val features = mutableListOf<String>()

            sorted.forEachIndexed { idx, pt ->
                features.add(
                    """    {
      "type": "Feature",
      "geometry": {
        "type": "Point",
        "coordinates": [${pt.longitude}, ${pt.latitude}]
      },
      "properties": {
        "order": ${idx + 1},
        "name": "${escapeJson(pt.name.ifBlank { "Point ${idx + 1}" })}",
        "category": "${escapeJson(pt.category)}",
        "notes": "${escapeJson(pt.notes)}",
        "stayMinutes": ${pt.stayMinutes}
      }
    }"""
                )
            }

            if (sorted.size >= 2) {
                val coordList = sorted.joinToString(",\n          ") { "[${it.longitude}, ${it.latitude}]" }
                features.add(
                    """    {
      "type": "Feature",
      "geometry": {
        "type": "LineString",
        "coordinates": [
          $coordList
        ]
      },
      "properties": {
        "routeTitle": "${escapeJson(routeTitle)}",
        "description": "${escapeJson(routeDescription)}",
        "pointCount": ${sorted.size}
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

        private fun escapeXml(str: String): String =
            str.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")

        private fun escapeJson(str: String): String =
            str.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")

        private fun currentIsoUtcTimestamp(): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date())
        }
    }
}
