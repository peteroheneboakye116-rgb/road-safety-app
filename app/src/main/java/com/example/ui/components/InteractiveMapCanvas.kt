package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CachedMapRegionEntity
import com.example.data.local.CustomMarkerIcon
import com.example.data.local.FavoriteSpotEntity
import com.example.data.model.CompanionLocation
import com.example.data.model.LaneOffset
import com.example.data.model.NearbyDriver
import com.example.data.model.RelativePosition
import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.RoadFurnitureType
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import com.example.ui.map.MapProjection
import com.example.ui.map.MapTileManager
import com.example.ui.theme.CatCamp
import com.example.ui.theme.CatFood
import com.example.ui.theme.CatFuel
import com.example.ui.theme.CatHike
import com.example.ui.theme.CatHistoric
import com.example.ui.theme.CatScenic
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class MapLayerType(val label: String) {
    SATELLITE_LIVE("Satellite Live"),
    OUTDOORS("Outdoors"),
    TOPOGRAPHIC("Topo Terrain"),
    SATELLITE_DARK("Dark Nav");

    val isDarkOrSatellite: Boolean
        get() = this == SATELLITE_LIVE || this == SATELLITE_DARK
}

@Composable
fun InteractiveMapCanvas(
    centerLat: Double,
    centerLng: Double,
    zoom: Double,
    mapLayer: MapLayerType,
    pins: List<TravelPin>,
    favoriteSpots: List<FavoriteSpotEntity> = emptyList(),
    waypoints: List<Waypoint>,
    roadHazards: List<RoadFurnitureHazard> = emptyList(),
    cachedRegions: List<CachedMapRegionEntity> = emptyList(),
    companionLocations: List<CompanionLocation>,
    nearbyDrivers: List<NearbyDriver> = emptyList(),
    userLocation: Pair<Double, Double>?,
    userHeading: Double = 0.0,
    currentSpeedKmh: Int = 0,
    isDeviceMoving: Boolean = false,
    isDriveSimulatorActive: Boolean = false,
    routeProgressFraction: Float = 0f,
    activeRouteTitle: String? = null,
    selectedPin: TravelPin?,
    selectedFavoriteSpot: FavoriteSpotEntity? = null,
    onMapPanZoom: (dPanX: Float, dPanY: Float, zoomFactor: Float) -> Unit,
    onMapTap: (lat: Double, lng: Double) -> Unit,
    onPinClick: (TravelPin) -> Unit,
    onFavoriteSpotClick: ((FavoriteSpotEntity) -> Unit)? = null,
    onWaypointClick: (Waypoint) -> Unit,
    onHazardClick: ((RoadFurnitureHazard) -> Unit)? = null,
    onDriverClick: ((NearbyDriver) -> Unit)? = null,
    onFitRouteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tileManager = remember { MapTileManager(context) }
    var tileInvalidateTick by remember { mutableLongStateOf(0L) }

    DisposableEffect(tileManager) {
        tileManager.onTileLoaded = {
            tileInvalidateTick = System.currentTimeMillis()
        }
        onDispose {
            tileManager.onTileLoaded = null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "mapAnimations")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 8f,
        targetValue = 28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseRadius"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAlpha"
    )

    // Animated chevron wave along user route
    val routeDashOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 60f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800),
            repeatMode = RepeatMode.Restart
        ),
        label = "routeDashOffset"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Canvas rendering real live map tiles, user route polyline, and markers
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("interactive_map_canvas")
                .pointerInput(centerLat, centerLng, zoom) {
                    detectTransformGestures { _, pan, zoomFactor, _ ->
                        onMapPanZoom(pan.x, pan.y, zoomFactor)
                    }
                }
                .pointerInput(centerLat, centerLng, zoom, pins, favoriteSpots, waypoints, roadHazards, nearbyDrivers) {
                    detectTapGestures(
                        onTap = { offset ->
                            val width = size.width.toFloat()
                            val height = size.height.toFloat()

                            // Check if tapped near any live nearby vehicle
                            val hitDriver = nearbyDrivers.firstOrNull { driver ->
                                val dPos = MapProjection.project(
                                    driver.latitude, driver.longitude,
                                    centerLat, centerLng, zoom,
                                    width, height
                                )
                                (dPos - offset).getDistance() < 42f
                            }

                            if (hitDriver != null && onDriverClick != null) {
                                onDriverClick(hitDriver)
                                return@detectTapGestures
                            }

                            // Check if tapped near any road safety sign
                            val hitHazard = roadHazards.firstOrNull { hazard ->
                                val hPos = MapProjection.project(
                                    hazard.latitude, hazard.longitude,
                                    centerLat, centerLng, zoom,
                                    width, height
                                )
                                (hPos - offset).getDistance() < 40f
                            }

                            if (hitHazard != null) {
                                onHazardClick?.invoke(hitHazard)
                                return@detectTapGestures
                            }

                            // Check if tapped near any local Room favorite spot (hit box ~42dp)
                            val hitFavorite = favoriteSpots.firstOrNull { spot ->
                                val spotPos = MapProjection.project(
                                    spot.latitude, spot.longitude,
                                    centerLat, centerLng, zoom,
                                    width, height
                                )
                                (spotPos - offset).getDistance() < 42f
                            }

                            if (hitFavorite != null) {
                                onFavoriteSpotClick?.invoke(hitFavorite)
                                return@detectTapGestures
                            }

                            // Check if tapped near any pin (hit box ~42dp)
                            val hitPin = pins.firstOrNull { pin ->
                                val pinPos = MapProjection.project(
                                    pin.latitude, pin.longitude,
                                    centerLat, centerLng, zoom,
                                    width, height
                                )
                                (pinPos - offset).getDistance() < 42f
                            }

                            if (hitPin != null) {
                                onPinClick(hitPin)
                                return@detectTapGestures
                            }

                            // Check if tapped near any waypoint
                            val hitWp = waypoints.firstOrNull { wp ->
                                val wpPos = MapProjection.project(
                                    wp.latitude, wp.longitude,
                                    centerLat, centerLng, zoom,
                                    width, height
                                )
                                (wpPos - offset).getDistance() < 36f
                            }

                            if (hitWp != null) {
                                onWaypointClick(hitWp)
                                return@detectTapGestures
                            }

                            // Otherwise, tap on map coordinate
                            val (tapLat, tapLng) = MapProjection.unproject(
                                offset.x, offset.y,
                                centerLat, centerLng, zoom,
                                width, height
                            )
                            onMapTap(tapLat, tapLng)
                        }
                    )
                }
        ) {
            val width = size.width
            val height = size.height

            // 1. Draw Real Live OpenStreetMap / CartoDB Raster Tiles
            drawRealMapTiles(
                tileManager = tileManager,
                mapLayer = mapLayer,
                centerLat = centerLat,
                centerLng = centerLng,
                zoom = zoom,
                width = width,
                height = height,
                tick = tileInvalidateTick
            )

            // 2. Draw Geo Graticule Grid Lines (subtle overlay)
            drawCoordinateGrid(mapLayer, centerLat, centerLng, zoom, width, height)

            // 2.5 Draw Cached Offline Map Region Boundaries
            if (cachedRegions.isNotEmpty()) {
                drawCachedRegionsOverlay(cachedRegions, centerLat, centerLng, zoom, width, height)
            }

            // 3. Draw User Route Polyline with Illuminated Highway Casing and Directional Arrows
            if (waypoints.isNotEmpty()) {
                drawRoutePolyline(
                    waypoints = waypoints,
                    centerLat = centerLat,
                    centerLng = centerLng,
                    zoom = zoom,
                    width = width,
                    height = height,
                    mapLayer = mapLayer,
                    dashOffset = routeDashOffset,
                    userLocation = userLocation
                )
            }

            // 4. Draw Waypoint Route Stop Badges
            waypoints.forEachIndexed { index, wp ->
                val pos = MapProjection.project(
                    wp.latitude, wp.longitude,
                    centerLat, centerLng, zoom,
                    width, height
                )
                if (pos.x in -100f..(width + 100f) && pos.y in -100f..(height + 100f)) {
                    val isStart = index == 0
                    val isEnd = index == waypoints.size - 1
                    drawWaypointMarker(pos, index + 1, wp.name, mapLayer, isStart, isEnd)
                }
            }

            // 5. Draw Travel Pins
            pins.forEach { pin ->
                val pos = MapProjection.project(
                    pin.latitude, pin.longitude,
                    centerLat, centerLng, zoom,
                    width, height
                )
                if (pos.x in -100f..(width + 100f) && pos.y in -100f..(height + 100f)) {
                    val isSelected = selectedPin?.id == pin.id
                    drawTravelPinMarker(pos, pin, isSelected, mapLayer)
                }
            }

            // 5.5 Draw Local Favorite Spots (Room SQLite Database pins with custom marker icons)
            favoriteSpots.forEach { spot ->
                val pos = MapProjection.project(
                    spot.latitude, spot.longitude,
                    centerLat, centerLng, zoom,
                    width, height
                )
                if (pos.x in -100f..(width + 100f) && pos.y in -100f..(height + 100f)) {
                    val isSelected = selectedFavoriteSpot?.id == spot.id
                    drawFavoriteSpotMarker(pos, spot, isSelected, mapLayer)
                }
            }

            // 6. Draw Road Furniture & Driver Hazards (Speed Ramps, Zebra Crossings, Speed Limits)
            roadHazards.forEach { hazard ->
                val pos = MapProjection.project(
                    hazard.latitude, hazard.longitude,
                    centerLat, centerLng, zoom,
                    width, height
                )
                if (pos.x in -80f..(width + 80f) && pos.y in -80f..(height + 80f)) {
                    drawRoadHazardMarker(pos, hazard, mapLayer)
                }
            }

            // 7. Draw Real-Time Nearby App Vehicles (Speed, Distance & Slow-Traffic Indicators)
            nearbyDrivers.forEach { driver ->
                val pos = MapProjection.project(
                    driver.latitude, driver.longitude,
                    centerLat, centerLng, zoom,
                    width, height
                )
                if (pos.x in -100f..(width + 100f) && pos.y in -100f..(height + 100f)) {
                    drawNearbyVehicleMarker(pos, driver, pulseRadius, pulseAlpha)
                }
            }

            // 7.5 Draw any remaining Companion Beacons not already plotted as NearbyDrivers
            companionLocations.forEach { companion ->
                val alreadyPlotted = nearbyDrivers.any {
                    it.id == companion.userId || it.id == companion.id || it.driverName == companion.userName
                }
                if (!alreadyPlotted) {
                    val pos = MapProjection.project(
                        companion.latitude, companion.longitude,
                        centerLat, centerLng, zoom,
                        width, height
                    )
                    if (pos.x in -50f..(width + 50f) && pos.y in -50f..(height + 50f)) {
                        drawCompanionBeacon(pos, companion.userName, companion.isTalking, pulseRadius, pulseAlpha)
                    }
                }
            }

            // 8. Draw Real User GPS Location / Moving Navigation Car with Live Speed Badge
            if (userLocation != null) {
                val userPos = MapProjection.project(
                    userLocation.first, userLocation.second,
                    centerLat, centerLng, zoom,
                    width, height
                )
                drawUserVehicleChevron(
                    pos = userPos,
                    heading = userHeading,
                    currentSpeedKmh = currentSpeedKmh,
                    isDeviceMoving = isDeviceMoving,
                    pulseRadius = pulseRadius,
                    pulseAlpha = pulseAlpha
                )
            }

            // 9. Draw Map Scale & Navigation HUD
            drawMapHud(width, height, zoom, centerLat, mapLayer)
        }

        // TOP ROUTE NAVIGATION GUIDANCE HUD OVERLAY
        if (waypoints.isNotEmpty() && activeRouteTitle != null) {
            val nextWaypoint = userLocation?.let { loc ->
                waypoints.minByOrNull { wp ->
                    MapProjection.calculateDistanceKm(loc.first, loc.second, wp.latitude, wp.longitude)
                }
            } ?: waypoints.firstOrNull()

            val distNextKm = if (userLocation != null && nextWaypoint != null) {
                MapProjection.calculateDistanceKm(userLocation.first, userLocation.second, nextWaypoint.latitude, nextWaypoint.longitude)
            } else 0.0

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                ),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .align(Alignment.TopCenter)
                    .testTag("route_guidance_hud")
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            // Live Map Pulse Indicator
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (isDriveSimulatorActive) Color(0xFFF59E0B) else Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = activeRouteTitle,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (isDriveSimulatorActive) {
                                            Color(0xFFF59E0B).copy(alpha = 0.2f)
                                        } else {
                                            Color(0xFF0284C7).copy(alpha = 0.15f)
                                        }
                                    ) {
                                        Text(
                                            text = if (isDriveSimulatorActive) "CORRIDOR SIM" else "OFFLINE MAP",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isDriveSimulatorActive) Color(0xFFD97706) else Color(0xFF0284C7),
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (nextWaypoint != null) {
                                    Text(
                                        text = if (isDriveSimulatorActive) {
                                            "Next: ${nextWaypoint.name} • ${String.format("%.1f", distNextKm)} km • ${(routeProgressFraction * 100).toInt()}%"
                                        } else {
                                            "Next: ${nextWaypoint.name} • ${String.format("%.1f", distNextKm)} km"
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (onFitRouteClick != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clickable { onFitRouteClick() }
                                    .padding(4.dp)
                            ) {
                            Icon(
                                imageVector = Icons.Default.CropFree,
                                contentDescription = "Fit Route",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                    }
                    if (isDriveSimulatorActive) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { routeProgressFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            color = Color(0xFF00F5D4),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }

        // BOTTOM RIGHT MAP ATTRIBUTION (Required by OpenStreetMap / CartoDB)
        Surface(
            shape = RoundedCornerShape(topStart = 8.dp),
            color = Color.Black.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.BottomEnd)
        ) {
            Text(
                text = "© OpenStreetMap contributors, CartoDB",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 9.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

// -------------------------------------------------------------
// REAL MAP TILES & RENDERING FUNCTIONS
// -------------------------------------------------------------

private fun DrawScope.drawRealMapTiles(
    tileManager: MapTileManager,
    mapLayer: MapLayerType,
    centerLat: Double,
    centerLng: Double,
    zoom: Double,
    width: Float,
    height: Float,
    tick: Long
) {
    // 1. Base terrain underlay in case tile is fetching
    drawMapBackground(mapLayer, width, height)

    // 2. Determine integer zoom level
    val z = zoom.toInt().coerceIn(2, 18)

    // Compute geographic bounding box visible on screen with 1-tile buffer
    val (nwLat, nwLng) = MapProjection.unproject(-64f, -64f, centerLat, centerLng, zoom, width, height)
    val (seLat, seLng) = MapProjection.unproject(width + 64f, height + 64f, centerLat, centerLng, zoom, width, height)

    val minTileX = MapProjection.lon2tile(nwLng, z)
    val maxTileX = MapProjection.lon2tile(seLng, z)
    val minTileY = MapProjection.lat2tile(nwLat, z)
    val maxTileY = MapProjection.lat2tile(seLat, z)

    val xRange = (minTileX..maxTileX).take(16)
    val yRange = (minTileY..maxTileY).take(16)

    for (x in xRange) {
        for (y in yRange) {
            val tileNwLat = MapProjection.tile2lat(y, z)
            val tileNwLng = MapProjection.tile2lon(x, z)
            val tileSeLat = MapProjection.tile2lat(y + 1, z)
            val tileSeLng = MapProjection.tile2lon(x + 1, z)

            val pNw = MapProjection.project(tileNwLat, tileNwLng, centerLat, centerLng, zoom, width, height)
            val pSe = MapProjection.project(tileSeLat, tileSeLng, centerLat, centerLng, zoom, width, height)

            val tileWidth = (pSe.x - pNw.x)
            val tileHeight = (pSe.y - pNw.y)

            if (tileWidth > 1f && tileHeight > 1f) {
                val tileBmp = tileManager.getTile(mapLayer, z, x, y)
                if (tileBmp != null) {
                    drawImage(
                        image = tileBmp,
                        dstOffset = IntOffset(pNw.x.toInt(), pNw.y.toInt()),
                        dstSize = IntSize(
                            tileWidth.toInt() + 1,
                            tileHeight.toInt() + 1
                        )
                    )
                } else {
                    // Offline parent-zoom tile fallback when zoomed beyond cached zoom depth
                    var fallbackDrawn = false
                    for (shift in 1..3) {
                        val pz = z - shift
                        if (pz < 4) break
                        val px = x shr shift
                        val py = y shr shift
                        val parentBmp = tileManager.getMemoryTileIfCached(mapLayer, pz, px, py)
                            ?: tileManager.getTile(mapLayer, pz, px, py)
                        if (parentBmp != null) {
                            val cells = 1 shl shift
                            val subX = x and (cells - 1)
                            val subY = y and (cells - 1)
                            val srcW = (parentBmp.width / cells).coerceAtLeast(1)
                            val srcH = (parentBmp.height / cells).coerceAtLeast(1)
                            drawImage(
                                image = parentBmp,
                                srcOffset = IntOffset(subX * srcW, subY * srcH),
                                srcSize = IntSize(srcW, srcH),
                                dstOffset = IntOffset(pNw.x.toInt(), pNw.y.toInt()),
                                dstSize = IntSize(
                                    tileWidth.toInt() + 1,
                                    tileHeight.toInt() + 1
                                )
                            )
                            fallbackDrawn = true
                            break
                        }
                    }
                    if (!fallbackDrawn && z > 10) {
                        // Trigger background warm-up at overview zoom 10 if uncached
                        tileManager.getTile(mapLayer, 10, x shr (z - 10).coerceAtLeast(0), y shr (z - 10).coerceAtLeast(0))
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCachedRegionsOverlay(
    cachedRegions: List<CachedMapRegionEntity>,
    centerLat: Double,
    centerLng: Double,
    zoom: Double,
    width: Float,
    height: Float
) {
    cachedRegions.forEach { region ->
        val nw = MapProjection.project(region.maxLat, region.minLng, centerLat, centerLng, zoom, width, height)
        val se = MapProjection.project(region.minLat, region.maxLng, centerLat, centerLng, zoom, width, height)
        val left = minOf(nw.x, se.x)
        val top = minOf(nw.y, se.y)
        val boxW = kotlin.math.abs(se.x - nw.x)
        val boxH = kotlin.math.abs(se.y - nw.y)
        if (boxW < 12f || boxH < 12f) return@forEach
        if (left > width || top > height || left + boxW < 0f || top + boxH < 0f) return@forEach

        drawRect(
            color = Color(0xFF10B981).copy(alpha = 0.08f),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(boxW, boxH)
        )
        drawRect(
            color = Color(0xFF10B981).copy(alpha = 0.72f),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(boxW, boxH),
            style = Stroke(
                width = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        )
    }
}

private fun DrawScope.drawMapBackground(mapLayer: MapLayerType, width: Float, height: Float) {
    when (mapLayer) {
        MapLayerType.OUTDOORS -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE8F4EC), Color(0xFFDDEEE3), Color(0xFFE4F0E8))
                ),
                size = size
            )
        }
        MapLayerType.TOPOGRAPHIC -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF3ECE0), Color(0xFFE9DEC9), Color(0xFFEFE6D6))
                ),
                size = size
            )
        }
        MapLayerType.SATELLITE_LIVE, MapLayerType.SATELLITE_DARK -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F172A), Color(0xFF0B132B), Color(0xFF0A0F1D))
                ),
                size = size
            )
        }
    }
}

private fun DrawScope.drawCoordinateGrid(
    mapLayer: MapLayerType,
    centerLat: Double,
    centerLng: Double,
    zoom: Double,
    width: Float,
    height: Float
) {
    val gridColor = when (mapLayer) {
        MapLayerType.SATELLITE_LIVE, MapLayerType.SATELLITE_DARK -> Color.White.copy(alpha = 0.04f)
        MapLayerType.TOPOGRAPHIC -> Color(0xFF8B6B4A).copy(alpha = 0.05f)
        MapLayerType.OUTDOORS -> Color(0xFF2D6A4F).copy(alpha = 0.04f)
    }

    val gridStepDeg = when {
        zoom >= 14.0 -> 0.02
        zoom >= 11.0 -> 0.1
        zoom >= 8.0 -> 0.5
        zoom >= 5.0 -> 2.0
        else -> 5.0
    }

    val (nwLat, nwLng) = MapProjection.unproject(0f, 0f, centerLat, centerLng, zoom, width, height)
    val (seLat, seLng) = MapProjection.unproject(width, height, centerLat, centerLng, zoom, width, height)

    val minLng = nwLng.coerceAtMost(seLng)
    val maxLng = nwLng.coerceAtLeast(seLng)
    val minLat = nwLat.coerceAtMost(seLat)
    val maxLat = nwLat.coerceAtLeast(seLat)

    var curLng = (minLng / gridStepDeg).toInt() * gridStepDeg
    while (curLng <= maxLng) {
        val p1 = MapProjection.project(centerLat + 5.0, curLng, centerLat, centerLng, zoom, width, height)
        drawLine(
            color = gridColor,
            start = Offset(p1.x, 0f),
            end = Offset(p1.x, height),
            strokeWidth = 1f
        )
        curLng += gridStepDeg
    }

    var curLat = (minLat / gridStepDeg).toInt() * gridStepDeg
    while (curLat <= maxLat) {
        val p = MapProjection.project(curLat, centerLng, centerLat, centerLng, zoom, width, height)
        drawLine(
            color = gridColor,
            start = Offset(0f, p.y),
            end = Offset(width, p.y),
            strokeWidth = 1f
        )
        curLat += gridStepDeg
    }
}

/**
 * Draws the user route polyline with illuminated highway casing, vibrant navigation core,
 * and directional chevron arrows indicating the direction of travel.
 */
private fun DrawScope.drawRoutePolyline(
    waypoints: List<Waypoint>,
    centerLat: Double,
    centerLng: Double,
    zoom: Double,
    width: Float,
    height: Float,
    mapLayer: MapLayerType,
    dashOffset: Float,
    userLocation: Pair<Double, Double>?
) {
    if (waypoints.size < 2) return

    val points = waypoints.map { wp ->
        MapProjection.project(wp.latitude, wp.longitude, centerLat, centerLng, zoom, width, height)
    }

    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            lineTo(points[i].x, points[i].y)
        }
    }

    val polylineGlowColor = when (mapLayer) {
        MapLayerType.SATELLITE_LIVE, MapLayerType.SATELLITE_DARK -> Color(0xFF00F5D4).copy(alpha = 0.45f)
        MapLayerType.TOPOGRAPHIC -> Color(0xFF2563EB).copy(alpha = 0.35f)
        MapLayerType.OUTDOORS -> Color(0xFF0284C7).copy(alpha = 0.35f)
    }

    val polylineMainColor = when (mapLayer) {
        MapLayerType.SATELLITE_LIVE, MapLayerType.SATELLITE_DARK -> Color(0xFF00F5D4)
        MapLayerType.TOPOGRAPHIC -> Color(0xFF2563EB)
        MapLayerType.OUTDOORS -> Color(0xFF0284C7)
    }

    // 1. Outer Highway Glow / Casing
    drawPath(
        path = path,
        color = polylineGlowColor,
        style = Stroke(
            width = 16f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // 2. Dark contrast boundary
    drawPath(
        path = path,
        color = if (mapLayer.isDarkOrSatellite) Color.Black else Color.White,
        style = Stroke(
            width = 10f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // 3. Inner Vivid Highway Navigation Ribbon
    drawPath(
        path = path,
        color = polylineMainColor,
        style = Stroke(
            width = 6.5f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // 4. Directional Route Chevrons (Draw animated travel arrows only within visible bounds)
    for (i in 0 until points.size - 1) {
        val p1 = points[i]
        val p2 = points[i + 1]
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        val segDist = sqrt(dx * dx + dy * dy)

        if (segDist > 40f) {
            val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
            val step = 70f
            val minScreenFracX = if (kotlin.math.abs(dx) > 1f) {
                val f0 = (-80f - p1.x) / dx
                val f1 = (width + 80f - p1.x) / dx
                minOf(f0, f1) to maxOf(f0, f1)
            } else {
                if (p1.x in -80f..(width + 80f)) 0f to 1f else 2f to -1f
            }
            val minScreenFracY = if (kotlin.math.abs(dy) > 1f) {
                val f0 = (-80f - p1.y) / dy
                val f1 = (height + 80f - p1.y) / dy
                minOf(f0, f1) to maxOf(f0, f1)
            } else {
                if (p1.y in -80f..(height + 80f)) 0f to 1f else 2f to -1f
            }
            val startFrac = maxOf(0f, maxOf(minScreenFracX.first, minScreenFracY.first))
            val endFrac = minOf(1f, minOf(minScreenFracX.second, minScreenFracY.second))
            if (startFrac < endFrac) {
                val startDist = startFrac * segDist
                val endDist = endFrac * segDist
                val firstMultiple = ((startDist / step).toInt() * step) + ((step / 2f + dashOffset) % step)
                var d = if (firstMultiple < startDist) firstMultiple + step else firstMultiple
                var drawn = 0
                while (d <= endDist && drawn < 64) {
                    val fraction = d / segDist
                    val arrowX = p1.x + dx * fraction
                    val arrowY = p1.y + dy * fraction
                    if (arrowX in -40f..(width + 40f) && arrowY in -40f..(height + 40f)) {
                        rotate(degrees = angle, pivot = Offset(arrowX, arrowY)) {
                            val arrowPath = Path().apply {
                                moveTo(arrowX - 5f, arrowY - 4f)
                                lineTo(arrowX + 3f, arrowY)
                                lineTo(arrowX - 5f, arrowY + 4f)
                            }
                            drawPath(
                                path = arrowPath,
                                color = Color.White,
                                style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        drawn++
                    }
                    d += step
                }
            }
        }
    }
}

private fun DrawScope.drawWaypointMarker(
    pos: Offset,
    number: Int,
    name: String,
    mapLayer: MapLayerType,
    isStart: Boolean = false,
    isEnd: Boolean = false
) {
    val badgeBg = when {
        isStart -> Color(0xFF10B981) // Green start
        isEnd -> Color(0xFFDC2626)   // Red finish
        else -> Color(0xFF1E293B)
    }
    val badgeBorder = Color.White

    // Drop shadow
    drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = 16f, center = Offset(pos.x, pos.y + 3f))
    // Outer border
    drawCircle(color = badgeBorder, radius = 15f, center = pos)
    // Core pill
    drawCircle(color = badgeBg, radius = 12f, center = pos)

    // Number or flag
    val labelText = when {
        isStart -> "S"
        isEnd -> "F"
        else -> "$number"
    }

    val paint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = 24f
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(labelText, pos.x, pos.y + 8f, paint)

    // Name badge next to marker
    if (name.isNotBlank()) {
        val namePaint = android.graphics.Paint().apply {
            color = if (mapLayer.isDarkOrSatellite) android.graphics.Color.WHITE else android.graphics.Color.DKGRAY
            textSize = 24f
            isFakeBoldText = true
            isAntiAlias = true
        }
        drawContext.canvas.nativeCanvas.drawText(name.take(20), pos.x + 20f, pos.y + 7f, namePaint)
    }
}

private fun DrawScope.drawTravelPinMarker(
    pos: Offset,
    pin: TravelPin,
    isSelected: Boolean,
    mapLayer: MapLayerType
) {
    val categoryColor = when (pin.category) {
        "Scenic View" -> CatScenic
        "Campsite" -> CatCamp
        "Hiking Trail" -> CatHike
        "Historic" -> CatHistoric
        "Food & Cafe" -> CatFood
        "Fuel & Rest" -> CatFuel
        else -> Color(0xFF10B981)
    }

    val pinRadius = if (isSelected) 18f else 14f
    val pinHeight = if (isSelected) 36f else 28f

    // Pin shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(pos.x - pinRadius * 0.8f, pos.y - 4f),
        size = androidx.compose.ui.geometry.Size(pinRadius * 1.6f, 10f)
    )

    // Teardrop pin path
    val pinPath = Path().apply {
        moveTo(pos.x, pos.y)
        cubicTo(
            pos.x - pinRadius * 1.3f, pos.y - pinHeight * 0.4f,
            pos.x - pinRadius, pos.y - pinHeight,
            pos.x, pos.y - pinHeight
        )
        cubicTo(
            pos.x + pinRadius, pos.y - pinHeight,
            pos.x + pinRadius * 1.3f, pos.y - pinHeight * 0.4f,
            pos.x, pos.y
        )
        close()
    }

    // Pin Body & White border
    drawPath(pinPath, color = categoryColor)
    drawPath(pinPath, color = Color.White, style = Stroke(width = 2.5f))

    // Inner White Dot
    drawCircle(
        color = Color.White,
        radius = pinRadius * 0.28f,
        center = Offset(pos.x, pos.y - pinHeight * 0.68f)
    )

    // Pin label
    if (isSelected || pin.rating >= 4.9) {
        val label = pin.title.take(16)
        val textPaint = android.graphics.Paint().apply {
            color = if (mapLayer.isDarkOrSatellite) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            textSize = 24f
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
        }
        drawContext.canvas.nativeCanvas.drawText(label, pos.x, pos.y - pinHeight - 10f, textPaint)
    }
}

/**
 * Renders a local favorite spot saved in the Room database, featuring the user's chosen custom marker
 * icon (e.g. Star, Heart, Camp, Camera, Coffee, Mountain, Beach, Gas) and custom accent color.
 */
private fun DrawScope.drawFavoriteSpotMarker(
    pos: Offset,
    spot: FavoriteSpotEntity,
    isSelected: Boolean,
    mapLayer: MapLayerType
) {
    val pinColor = try {
        Color(android.graphics.Color.parseColor(spot.markerColorHex))
    } catch (e: Exception) {
        Color(0xFF0284C7)
    }

    val pinRadius = if (isSelected) 20f else 16f
    val pinHeight = if (isSelected) 42f else 34f

    // 1. Drop shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(pos.x - pinRadius * 0.9f, pos.y - 4f),
        size = androidx.compose.ui.geometry.Size(pinRadius * 1.8f, 11f)
    )

    // 2. Custom Teardrop Pin Path
    val pinPath = Path().apply {
        moveTo(pos.x, pos.y)
        cubicTo(
            pos.x - pinRadius * 1.35f, pos.y - pinHeight * 0.4f,
            pos.x - pinRadius, pos.y - pinHeight,
            pos.x, pos.y - pinHeight
        )
        cubicTo(
            pos.x + pinRadius, pos.y - pinHeight,
            pos.x + pinRadius * 1.35f, pos.y - pinHeight * 0.4f,
            pos.x, pos.y
        )
        close()
    }

    // 3. Pin Body & Crisp White Border
    drawPath(pinPath, color = pinColor)
    drawPath(pinPath, color = Color.White, style = Stroke(width = if (isSelected) 3.5f else 2.5f))

    // 4. White Center Circle for Icon Contrast
    val headCenter = Offset(pos.x, pos.y - pinHeight * 0.64f)
    drawCircle(
        color = Color.White,
        radius = pinRadius * 0.65f,
        center = headCenter
    )

    // 5. Draw Custom Marker Icon Glyph
    val iconEnum = try {
        CustomMarkerIcon.values().find { it.id == spot.customIcon } ?: CustomMarkerIcon.STAR
    } catch (e: Exception) {
        CustomMarkerIcon.STAR
    }

    val emojiPaint = android.graphics.Paint().apply {
        textSize = if (isSelected) 26f else 20f
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(
        iconEnum.emoji,
        headCenter.x,
        headCenter.y + (if (isSelected) 8f else 6f),
        emojiPaint
    )

    // 6. Title and Room DB Pill
    val titleText = spot.title.take(18)
    val textPaint = android.graphics.Paint().apply {
        color = if (mapLayer.isDarkOrSatellite) android.graphics.Color.WHITE else android.graphics.Color.BLACK
        textSize = 22f
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    val badgeY = pos.y - pinHeight - 10f
    drawContext.canvas.nativeCanvas.drawText(titleText, pos.x, badgeY, textPaint)
}

/**
 * Renders the app user's moving car oriented to vehicle heading, with motion wake rings,
 * forward headlight illumination cone, and an upright live km/h badge.
 */
private fun DrawScope.drawUserVehicleChevron(
    pos: Offset,
    heading: Double,
    currentSpeedKmh: Int,
    isDeviceMoving: Boolean,
    pulseRadius: Float,
    pulseAlpha: Float
) {
    val moving = isDeviceMoving || currentSpeedKmh >= 3
    val wakeColor = if (moving) Color(0xFF10B981) else Color(0xFF0284C7)

    // 1. Pulsing GPS / moving wake ring
    drawCircle(
        color = wakeColor.copy(alpha = pulseAlpha * if (moving) 0.8f else 0.5f),
        radius = pulseRadius * if (moving) 1.55f else 1.25f,
        center = pos,
        style = if (moving) Stroke(width = 3f) else androidx.compose.ui.graphics.drawscope.Fill
    )

    // 2. Forward Headlight Illumination Cone & Oriented Car Chassis
    rotate(degrees = heading.toFloat(), pivot = pos) {
        val conePath = Path().apply {
            moveTo(pos.x, pos.y)
            lineTo(pos.x - 24f, pos.y - 72f)
            lineTo(pos.x + 24f, pos.y - 72f)
            close()
        }
        drawPath(
            path = conePath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF38BDF8).copy(alpha = if (moving) 0.42f else 0.25f), Color.Transparent),
                center = pos,
                radius = 72f
            )
        )

        // Drop shadow
        drawCircle(color = Color.Black.copy(alpha = 0.4f), radius = 19f, center = Offset(pos.x, pos.y + 2f))

        // Sleek top-down user car body
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(pos.x - 12f, pos.y - 20f),
            size = androidx.compose.ui.geometry.Size(24f, 40f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = if (moving) Color(0xFF0284C7) else Color(0xFF0369A1),
            topLeft = Offset(pos.x - 10f, pos.y - 18f),
            size = androidx.compose.ui.geometry.Size(20f, 36f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f, 7f)
        )
        // Windshield
        drawRoundRect(
            color = Color(0xFFE0F2FE),
            topLeft = Offset(pos.x - 7.5f, pos.y - 12f),
            size = androidx.compose.ui.geometry.Size(15f, 9f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
        )
        // Rear window
        drawRoundRect(
            color = Color(0xFFBAE6FD).copy(alpha = 0.75f),
            topLeft = Offset(pos.x - 6.5f, pos.y + 6f),
            size = androidx.compose.ui.geometry.Size(13f, 6f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
        )
        // Forward direction tip
        val nose = Path().apply {
            moveTo(pos.x, pos.y - 25f)
            lineTo(pos.x + 6f, pos.y - 18f)
            lineTo(pos.x - 6f, pos.y - 18f)
            close()
        }
        drawPath(nose, color = if (moving) Color(0xFF10B981) else Color(0xFF38BDF8))
    }

    // 3. Upright live km/h badge beneath user vehicle
    val speedText = "$currentSpeedKmh km/h"
    val badgeW = 92f
    val badgeH = 30f
    drawRoundRect(
        color = Color(0xFF0F172A).copy(alpha = 0.92f),
        topLeft = Offset(pos.x - badgeW / 2f, pos.y + 24f),
        size = androidx.compose.ui.geometry.Size(badgeW, badgeH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = if (moving) Color(0xFF10B981) else Color(0xFF38BDF8),
        topLeft = Offset(pos.x - badgeW / 2f, pos.y + 24f),
        size = androidx.compose.ui.geometry.Size(badgeW, badgeH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
        style = Stroke(width = 2f)
    )
    val speedPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = 20f
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(speedText, pos.x, pos.y + 46f, speedPaint)
}

/**
 * Draws a nearby app user's vehicle oriented to its live heading with a crisp speed & distance
 * badge and amber pulse ring if moving slowly (congestion avoidance).
 */
private fun DrawScope.drawNearbyVehicleMarker(
    pos: Offset,
    driver: NearbyDriver,
    pulseRadius: Float,
    pulseAlpha: Float
) {
    val isSlowTraffic = driver.relativePosition == RelativePosition.AHEAD && driver.speedKmh <= 25.0
    val vehicleColor = when {
        driver.laneOffset == LaneOffset.OPPOSITE_TRAFFIC || driver.isSpeeding -> Color(0xFFEF4444)
        isSlowTraffic -> Color(0xFFF59E0B)
        driver.relativePosition == RelativePosition.AHEAD -> Color(0xFF0EA5E9)
        driver.relativePosition == RelativePosition.BEHIND -> Color(0xFFF43F5E)
        else -> Color(0xFF10B981)
    }

    if (isSlowTraffic || driver.laneOffset == LaneOffset.OPPOSITE_TRAFFIC) {
        drawCircle(
            color = vehicleColor.copy(alpha = pulseAlpha * 0.7f),
            radius = pulseRadius * 1.15f,
            center = pos,
            style = Stroke(width = 2.5f)
        )
    }

    rotate(degrees = driver.heading.toFloat(), pivot = pos) {
        drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = 16f, center = Offset(pos.x, pos.y + 2f))
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(pos.x - 10.5f, pos.y - 17f),
            size = androidx.compose.ui.geometry.Size(21f, 34f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f, 7f)
        )
        drawRoundRect(
            color = vehicleColor,
            topLeft = Offset(pos.x - 8.5f, pos.y - 15f),
            size = androidx.compose.ui.geometry.Size(17f, 30f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = Color(0xFF0F172A).copy(alpha = 0.85f),
            topLeft = Offset(pos.x - 6f, pos.y - 10f),
            size = androidx.compose.ui.geometry.Size(12f, 7f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
        )
    }

    val tagText = "${driver.speedKmh.toInt()} km/h • ${driver.formattedDistance}" +
        if (isSlowTraffic) " SLOW" else ""
    val badgeWidth = (tagText.length * 11f).coerceIn(110f, 230f)
    drawRoundRect(
        color = Color(0xFF0F172A).copy(alpha = 0.90f),
        topLeft = Offset(pos.x - badgeWidth / 2f, pos.y + 18f),
        size = androidx.compose.ui.geometry.Size(badgeWidth, 30f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
    )
    drawRoundRect(
        color = vehicleColor,
        topLeft = Offset(pos.x - badgeWidth / 2f, pos.y + 18f),
        size = androidx.compose.ui.geometry.Size(badgeWidth, 30f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
        style = Stroke(width = 1.8f)
    )
    val textPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = 18f
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(tagText, pos.x, pos.y + 39f, textPaint)
}

private fun DrawScope.drawCompanionBeacon(
    pos: Offset,
    userName: String,
    isTalking: Boolean,
    pulseRadius: Float,
    pulseAlpha: Float
) {
    val ringColor = if (isTalking) Color(0xFF22C55E) else Color(0xFF38BDF8)

    // Pulse ring
    drawCircle(
        color = ringColor.copy(alpha = pulseAlpha),
        radius = pulseRadius,
        center = pos,
        style = Stroke(width = 3f)
    )

    // Core point
    drawCircle(color = Color.White, radius = 9f, center = pos)
    drawCircle(color = ringColor, radius = 6f, center = pos)

    // User name badge
    val textPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = 22f
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    val badgeWidth = (userName.length * 14f).coerceIn(60f, 180f)
    drawRoundRect(
        color = Color(0xFF0F172A).copy(alpha = 0.85f),
        topLeft = Offset(pos.x - badgeWidth / 2f, pos.y + 12f),
        size = androidx.compose.ui.geometry.Size(badgeWidth, 32f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
    )
    drawContext.canvas.nativeCanvas.drawText(userName.take(12), pos.x, pos.y + 36f, textPaint)
}

private fun DrawScope.drawRoadHazardMarker(
    pos: Offset,
    hazard: RoadFurnitureHazard,
    mapLayer: MapLayerType
) {
    when (hazard.type) {
        RoadFurnitureType.SPEED_RAMP -> {
            val s = 16f
            val path = Path().apply {
                moveTo(pos.x, pos.y - s)
                lineTo(pos.x + s, pos.y)
                lineTo(pos.x, pos.y + s)
                lineTo(pos.x - s, pos.y)
                close()
            }
            drawPath(path, color = Color(0xFFF59E0B))
            drawPath(path, color = Color.Black, style = Stroke(width = 2f))
            val bump = Path().apply {
                moveTo(pos.x - 9f, pos.y + 2f)
                cubicTo(pos.x - 7f, pos.y - 5f, pos.x - 4f, pos.y - 5f, pos.x - 1f, pos.y + 2f)
                cubicTo(pos.x + 1f, pos.y - 5f, pos.x + 4f, pos.y - 5f, pos.x + 7f, pos.y + 2f)
            }
            drawPath(bump, color = Color.Black, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
        }
        RoadFurnitureType.ZEBRA_CROSSING -> {
            val s = 15f
            drawRoundRect(
                color = Color(0xFF0284C7),
                topLeft = Offset(pos.x - s, pos.y - s),
                size = androidx.compose.ui.geometry.Size(s * 2, s * 2),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(pos.x - s, pos.y - s),
                size = androidx.compose.ui.geometry.Size(s * 2, s * 2),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                style = Stroke(width = 1.8f)
            )
            for (i in -1..1) {
                val stripeX = pos.x + (i * 6f)
                drawLine(
                    color = Color.White,
                    start = Offset(stripeX, pos.y - 8f),
                    end = Offset(stripeX, pos.y + 8f),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }
        }
        RoadFurnitureType.SPEED_LIMIT -> {
            val r = 16f
            drawCircle(color = Color.White, radius = r, center = pos)
            drawCircle(color = Color(0xFFDC2626), radius = r, center = pos, style = Stroke(width = 3.5f))
            val textPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 18f
                isFakeBoldText = true
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
            }
            drawContext.canvas.nativeCanvas.drawText("${hazard.speedLimitKmh}", pos.x, pos.y + 6f, textPaint)
        }
        RoadFurnitureType.SHARP_CURVE -> {
            val s = 15f
            val path = Path().apply {
                moveTo(pos.x, pos.y - s)
                lineTo(pos.x + s, pos.y)
                lineTo(pos.x, pos.y + s)
                lineTo(pos.x - s, pos.y)
                close()
            }
            drawPath(path, color = Color(0xFFEAB308))
            drawPath(path, color = Color.Black, style = Stroke(width = 2f))
            val arrow = Path().apply {
                moveTo(pos.x - 5f, pos.y + 6f)
                lineTo(pos.x - 5f, pos.y)
                cubicTo(pos.x - 5f, pos.y - 6f, pos.x + 5f, pos.y - 6f, pos.x + 5f, pos.y)
            }
            drawPath(arrow, color = Color.Black, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        }
        else -> {
            drawCircle(color = Color(0xFFF97316), radius = 13f, center = pos)
            drawCircle(color = Color.White, radius = 13f, center = pos, style = Stroke(width = 2f))
        }
    }
}

private fun DrawScope.drawMapHud(
    width: Float,
    height: Float,
    zoom: Double,
    centerLat: Double,
    mapLayer: MapLayerType
) {
    // Map Scale Bar
    val scaleKm = (40000.0 / (2.0.pow(zoom) * 8.0) * cos(Math.toRadians(centerLat))).coerceAtLeast(1.0)
    val scaleText = if (scaleKm >= 10.0) "${scaleKm.toInt()} km" else String.format("%.1f km", scaleKm)
    val barColor = if (mapLayer.isDarkOrSatellite) Color.White.copy(alpha = 0.7f) else Color.DarkGray.copy(alpha = 0.7f)

    drawLine(
        color = barColor,
        start = Offset(24f, height - 28f),
        end = Offset(140f, height - 28f),
        strokeWidth = 3f
    )
    drawLine(
        color = barColor,
        start = Offset(24f, height - 36f),
        end = Offset(24f, height - 20f),
        strokeWidth = 3f
    )
    drawLine(
        color = barColor,
        start = Offset(140f, height - 36f),
        end = Offset(140f, height - 20f),
        strokeWidth = 3f
    )

    val paint = android.graphics.Paint().apply {
        color = if (mapLayer.isDarkOrSatellite) android.graphics.Color.WHITE else android.graphics.Color.DKGRAY
        textSize = 22f
        isFakeBoldText = true
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(scaleText, 150f, height - 22f, paint)
}
