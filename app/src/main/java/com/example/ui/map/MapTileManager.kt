package com.example.ui.map

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.collection.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.local.CachedMapRegionEntity
import com.example.data.local.OfflineCacheRepository
import com.example.data.local.TrailLocalDatabase
import com.example.data.model.Waypoint
import com.example.ui.components.MapLayerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.cos

data class OfflineBoundingBox(
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
)

data class RegionTileCoord(
    val z: Int,
    val x: Int,
    val y: Int
)

data class OfflineRegionDownloadResult(
    val regionId: String,
    val tilesPersisted: Int,
    val totalPlannedTiles: Int,
    val totalBytes: Long,
    val status: String
)

/**
 * High-performance, real live Slippy Map tile manager.
 * Fetches OpenStreetMap / CartoDB / ArcGIS Satellite raster tiles with three-tier caching:
 * 1) In-memory LRU cache
 * 2) Persistent Room SQLite BLOB storage (for offline itinerary & region navigation)
 * 3) Live CDN HTTP fetch
 */
class MapTileManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val offlineCacheRepository = OfflineCacheRepository(
        TrailLocalDatabase.getInstance(context).offlineMapCacheDao()
    )
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    // 200 tiles in memory for fast offline panning & parent-zoom fallback
    private val memoryCache = object : LruCache<String, ImageBitmap>(200) {}
    private val pendingRequests = ConcurrentHashMap<String, Boolean>()

    private val tileCacheDir = File(context.cacheDir, "real_map_tiles").apply {
        if (!exists()) mkdirs()
    }

    var onTileLoaded: (() -> Unit)? = null

    /**
     * Retrieves a tile bitmap from memory cache.
     * If missing, launches an asynchronous background fetch from Room DB / disk / network.
     */
    fun getTile(layer: MapLayerType, z: Int, x: Int, y: Int): ImageBitmap? {
        val key = tileKey(layer, z, x, y)
        val cached = memoryCache.get(key)
        if (cached != null) return cached

        // Trigger fetch if not already in flight
        if (pendingRequests.putIfAbsent(key, true) == null) {
            scope.launch {
                try {
                    val bitmap = loadTileFromRoomDiskOrNetwork(layer, z, x, y, key)
                    if (bitmap != null) {
                        memoryCache.put(key, bitmap)
                        withContext(Dispatchers.Main) {
                            onTileLoaded?.invoke()
                        }
                    }
                } catch (e: Exception) {
                    Log.d("MapTileManager", "Failed to fetch tile $key: ${e.message}")
                } finally {
                    pendingRequests.remove(key)
                }
            }
        }

        return null
    }

    /**
     * Synchronous memory-only lookup used by parent-zoom crop fallback when zoomed beyond cached levels offline.
     */
    fun getMemoryTileIfCached(layer: MapLayerType, z: Int, x: Int, y: Int): ImageBitmap? {
        return memoryCache.get(tileKey(layer, z, x, y))
    }

    /**
     * Prefetches all map tiles inside a geographic region across [minZoom..maxZoom]
     * into Room SQLite so the entire area works safely without an internet connection.
     */
    suspend fun prefetchMapRegionTiles(
        region: CachedMapRegionEntity,
        layer: MapLayerType,
        maxTiles: Int = 180,
        onProgress: (downloaded: Int, total: Int, bytesSoFar: Long) -> Unit = { _, _, _ -> }
    ): OfflineRegionDownloadResult = withContext(Dispatchers.IO) {
        val plannedCoords = computeRegionTileCoords(
            minLat = region.minLat,
            maxLat = region.maxLat,
            minLng = region.minLng,
            maxLng = region.maxLng,
            minZoom = region.minZoom,
            maxZoom = region.maxZoom,
            maxTiles = maxTiles
        )
        val totalPlanned = plannedCoords.size
        if (totalPlanned == 0) {
            offlineCacheRepository.updateRegionDownloadStats(region.id, 0, 0L, "FAILED")
            return@withContext OfflineRegionDownloadResult(region.id, 0, 0, 0L, "FAILED")
        }

        var persistedCount = 0
        var totalBytes = 0L

        plannedCoords.forEachIndexed { index, coord ->
            val key = tileKey(layer, coord.z, coord.x, coord.y)
            val existingBytes = offlineCacheRepository.getTileBytes(key)
            val bytes = if (existingBytes != null && existingBytes.isNotEmpty()) {
                existingBytes
            } else {
                fetchTileBytesOverHttp(layer, coord.z, coord.x, coord.y)?.also { fetched ->
                    try {
                        FileOutputStream(File(tileCacheDir, "$key.png")).use { it.write(fetched) }
                    } catch (_: Exception) {
                    }
                }
            }

            if (bytes != null && bytes.isNotEmpty()) {
                offlineCacheRepository.saveTileBytes(
                    tileKey = key,
                    layerName = layer.name,
                    zoom = coord.z,
                    x = coord.x,
                    y = coord.y,
                    bytes = bytes,
                    regionId = region.id
                )
                try {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.let { bmp ->
                        memoryCache.put(key, bmp)
                    }
                } catch (_: Exception) {
                }
                persistedCount++
                totalBytes += bytes.size
            }

            if (index % 3 == 0 || index == plannedCoords.lastIndex) {
                withContext(Dispatchers.Main) {
                    onProgress(index + 1, totalPlanned, totalBytes)
                }
            }
        }

        val status = when {
            persistedCount == 0 -> "FAILED"
            persistedCount < totalPlanned -> "PARTIAL"
            else -> "READY"
        }
        offlineCacheRepository.updateRegionDownloadStats(region.id, persistedCount, totalBytes, status)
        withContext(Dispatchers.Main) {
            onTileLoaded?.invoke()
        }

        OfflineRegionDownloadResult(
            regionId = region.id,
            tilesPersisted = persistedCount,
            totalPlannedTiles = totalPlanned,
            totalBytes = totalBytes,
            status = status
        )
    }

    /**
     * Prefetches map tiles along an itinerary's route corridor (zooms 10..12) and saves them
     * into Room SQLite and memory cache so the itinerary renders smoothly even offline.
     */
    suspend fun prefetchRouteCorridorTiles(
        waypoints: List<Waypoint>,
        layer: MapLayerType,
        itineraryId: String,
        maxTiles: Int = 48
    ): Int = withContext(Dispatchers.IO) {
        if (waypoints.isEmpty()) return@withContext 0

        val corridorPoints = mutableListOf<Pair<Double, Double>>()
        waypoints.forEachIndexed { idx, wp ->
            corridorPoints.add(wp.latitude to wp.longitude)
            val next = waypoints.getOrNull(idx + 1)
            if (next != null) {
                for (step in 1..3) {
                    val f = step / 4.0
                    corridorPoints.add(
                        (wp.latitude + (next.latitude - wp.latitude) * f) to
                            (wp.longitude + (next.longitude - wp.longitude) * f)
                    )
                }
            }
        }

        val uniqueCoords = linkedSetOf<RegionTileCoord>()

        for (z in listOf(11, 12, 10)) {
            val n = 1 shl z
            for ((lat, lng) in corridorPoints) {
                val centerX = MapProjection.lon2tile(lng, z)
                val centerY = MapProjection.lat2tile(lat, z)
                uniqueCoords.add(RegionTileCoord(z, centerX, centerY))
                if (z <= 11) {
                    for (dx in -1..1) {
                        for (dy in -1..1) {
                            val nx = ((centerX + dx) % n + n) % n
                            val ny = (centerY + dy).coerceIn(0, n - 1)
                            uniqueCoords.add(RegionTileCoord(z, nx, ny))
                        }
                    }
                }
                if (uniqueCoords.size >= maxTiles) break
            }
            if (uniqueCoords.size >= maxTiles) break
        }

        var persistedCount = 0
        for (coord in uniqueCoords.take(maxTiles)) {
            val key = tileKey(layer, coord.z, coord.x, coord.y)
            val existingBytes = offlineCacheRepository.getTileBytes(key)
            val bytes = if (existingBytes != null && existingBytes.isNotEmpty()) {
                existingBytes
            } else {
                fetchTileBytesOverHttp(layer, coord.z, coord.x, coord.y)
            }

            if (bytes != null && bytes.isNotEmpty()) {
                offlineCacheRepository.saveTileBytes(
                    tileKey = key,
                    layerName = layer.name,
                    zoom = coord.z,
                    x = coord.x,
                    y = coord.y,
                    bytes = bytes,
                    itineraryId = itineraryId
                )
                try {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.let { bmp ->
                        memoryCache.put(key, bmp)
                    }
                } catch (_: Exception) {
                }
                persistedCount++
            }
        }

        offlineCacheRepository.updateItineraryTileCount(itineraryId, persistedCount)
        withContext(Dispatchers.Main) {
            onTileLoaded?.invoke()
        }
        persistedCount
    }

    private suspend fun loadTileFromRoomDiskOrNetwork(
        layer: MapLayerType,
        z: Int,
        x: Int,
        y: Int,
        key: String
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        // 1. Try persistent Room SQLite BLOB store (offline-first)
        try {
            val roomBytes = offlineCacheRepository.getTileBytes(key)
            if (roomBytes != null && roomBytes.isNotEmpty()) {
                val bmp = BitmapFactory.decodeByteArray(roomBytes, 0, roomBytes.size)
                if (bmp != null) {
                    return@withContext bmp.asImageBitmap()
                }
            }
        } catch (e: Exception) {
            Log.d("MapTileManager", "Room tile decode fallback for $key: ${e.message}")
        }

        // 2. Try local file cache fallback
        val diskFile = File(tileCacheDir, "$key.png")
        if (diskFile.exists() && diskFile.length() > 0) {
            try {
                val bytes = diskFile.readBytes()
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    offlineCacheRepository.saveTileBytes(key, layer.name, z, x, y, bytes)
                    return@withContext bmp.asImageBitmap()
                }
            } catch (e: Exception) {
                diskFile.delete()
            }
        }

        // 3. Fetch from Live Map CDN and persist to Room + disk cache
        val bytes = fetchTileBytesOverHttp(layer, z, x, y)
        if (bytes != null && bytes.isNotEmpty()) {
            try {
                offlineCacheRepository.saveTileBytes(key, layer.name, z, x, y, bytes)
            } catch (e: Exception) {
                Log.d("MapTileManager", "Room tile save skipped for $key: ${e.message}")
            }
            try {
                FileOutputStream(diskFile).use { it.write(bytes) }
            } catch (_: Exception) {
            }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
                return@withContext bmp.asImageBitmap()
            }
        }

        return@withContext null
    }

    private fun fetchTileBytesOverHttp(layer: MapLayerType, z: Int, x: Int, y: Int): ByteArray? {
        val url = getTileUrl(layer, z, x, y)
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "RoadSafetyApp/1.0 (Android; offline-region-navigation; ohenepee416@gmail.com)")
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.body?.bytes()
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun tileKey(layer: MapLayerType, z: Int, x: Int, y: Int): String =
        "${layer.name}_${z}_${x}_${y}"

    private fun getTileUrl(layer: MapLayerType, z: Int, x: Int, y: Int): String {
        return when (layer) {
            MapLayerType.SATELLITE_LIVE -> {
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
            }
            MapLayerType.OUTDOORS -> {
                val subdomain = listOf("a", "b", "c", "d").random()
                "https://$subdomain.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
            }
            MapLayerType.TOPOGRAPHIC -> {
                "https://tile.openstreetmap.org/$z/$x/$y.png"
            }
            MapLayerType.SATELLITE_DARK -> {
                val subdomain = listOf("a", "b", "c", "d").random()
                "https://$subdomain.basemaps.cartocdn.com/dark_all/$z/$x/$y.png"
            }
        }
    }

    fun clearCache() {
        memoryCache.evictAll()
    }

    companion object {
        private const val AVG_TILE_SIZE_BYTES = 24_000L

        /**
         * Computes a geographic bounding box (minLat..maxLat, minLng..maxLng) around a center
         * coordinate for a given radius in kilometers.
         */
        fun boundingBoxFromCenter(
            centerLat: Double,
            centerLng: Double,
            radiusKm: Double
        ): OfflineBoundingBox {
            val safeRadius = radiusKm.coerceIn(1.0, 120.0)
            val latDelta = safeRadius / 111.0
            val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.15)
            val lngDelta = safeRadius / (111.320 * cosLat)
            return OfflineBoundingBox(
                minLat = (centerLat - latDelta).coerceIn(-85.0, 85.0),
                maxLat = (centerLat + latDelta).coerceIn(-85.0, 85.0),
                minLng = (centerLng - lngDelta).coerceIn(-180.0, 180.0),
                maxLng = (centerLng + lngDelta).coerceIn(-180.0, 180.0)
            )
        }

        /**
         * Computes all Slippy Map tiles covering the given geographic bounding box across
         * [minZoom..maxZoom], prioritizing overview zoom levels first up to [maxTiles].
         */
        fun computeRegionTileCoords(
            minLat: Double,
            maxLat: Double,
            minLng: Double,
            maxLng: Double,
            minZoom: Int,
            maxZoom: Int,
            maxTiles: Int = 180
        ): List<RegionTileCoord> {
            val safeMinZ = minZoom.coerceIn(4, 17)
            val safeMaxZ = maxZoom.coerceIn(safeMinZ, 17)
            val coords = linkedSetOf<RegionTileCoord>()

            for (z in safeMinZ..safeMaxZ) {
                val xMin = MapProjection.lon2tile(minLng, z)
                val xMax = MapProjection.lon2tile(maxLng, z)
                // Note: higher latitude -> smaller Slippy tile Y
                val yMin = MapProjection.lat2tile(maxLat, z)
                val yMax = MapProjection.lat2tile(minLat, z)

                val lowX = minOf(xMin, xMax)
                val highX = maxOf(xMin, xMax)
                val lowY = minOf(yMin, yMax)
                val highY = maxOf(yMin, yMax)

                for (x in lowX..highX) {
                    for (y in lowY..highY) {
                        coords.add(RegionTileCoord(z, x, y))
                        if (coords.size >= maxTiles) return coords.toList()
                    }
                }
            }
            return coords.toList()
        }

        fun estimateRegionBytes(tileCount: Int): Long = tileCount.toLong() * AVG_TILE_SIZE_BYTES
    }
}
