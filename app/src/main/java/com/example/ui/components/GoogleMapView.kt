package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomMarkerIcon
import com.example.data.local.FavoriteSpotEntity
import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState

/**
 * Google Maps SDK Composable foundation for the map application.
 * Utilizes official Google Maps Compose components (GoogleMap, CameraPositionState, Marker, Polyline).
 */
@Composable
fun GoogleMapView(
    centerLat: Double,
    centerLng: Double,
    zoom: Double,
    mapLayer: MapLayerType,
    pins: List<TravelPin>,
    favoriteSpots: List<FavoriteSpotEntity> = emptyList(),
    waypoints: List<Waypoint>,
    roadHazards: List<RoadFurnitureHazard> = emptyList(),
    userLocation: Pair<Double, Double>?,
    userHeading: Double = 0.0,
    activeRouteTitle: String? = null,
    selectedPin: TravelPin?,
    selectedFavoriteSpot: FavoriteSpotEntity? = null,
    onMapTap: (lat: Double, lng: Double) -> Unit,
    onPinClick: (TravelPin) -> Unit,
    onFavoriteSpotClick: (FavoriteSpotEntity) -> Unit,
    onWaypointClick: (Waypoint) -> Unit,
    onFitRouteClick: (() -> Unit)? = null,
    isMyLocationEnabled: Boolean = false,
    onMapLongClick: ((lat: Double, lng: Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val initialPosition = remember(centerLat, centerLng) {
        LatLng(centerLat, centerLng)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialPosition, zoom.toFloat())
    }

    // Sync external coordinate updates (e.g. flyTo) to camera position
    LaunchedEffect(centerLat, centerLng, zoom) {
        val target = LatLng(centerLat, centerLng)
        val current = cameraPositionState.position.target
        val distThreshold = 0.0001
        if (kotlin.math.abs(current.latitude - target.latitude) > distThreshold ||
            kotlin.math.abs(current.longitude - target.longitude) > distThreshold ||
            kotlin.math.abs(cameraPositionState.position.zoom - zoom.toFloat()) > 0.5f
        ) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(target, zoom.toFloat()),
                durationMs = 600
            )
        }
    }

    val mapType = when (mapLayer) {
        MapLayerType.SATELLITE_LIVE -> MapType.HYBRID
        MapLayerType.SATELLITE_DARK -> MapType.SATELLITE
        MapLayerType.TOPOGRAPHIC -> MapType.TERRAIN
        MapLayerType.OUTDOORS -> MapType.NORMAL
    }

    val uiSettings = remember(isMyLocationEnabled) {
        MapUiSettings(
            zoomControlsEnabled = false,
            compassEnabled = true,
            myLocationButtonEnabled = false,
            rotationGesturesEnabled = true,
            scrollGesturesEnabled = true,
            tiltGesturesEnabled = true,
            zoomGesturesEnabled = true,
            mapToolbarEnabled = false
        )
    }

    val properties = remember(mapType, isMyLocationEnabled) {
        MapProperties(
            mapType = mapType,
            isMyLocationEnabled = isMyLocationEnabled,
            isTrafficEnabled = true,
            isBuildingEnabled = true
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .testTag("google_map_view"),
            cameraPositionState = cameraPositionState,
            properties = properties,
            uiSettings = uiSettings,
            onMapClick = { latLng ->
                onMapTap(latLng.latitude, latLng.longitude)
            },
            onMapLongClick = { latLng ->
                onMapLongClick?.invoke(latLng.latitude, latLng.longitude)
            }
        ) {
            // 1. Draw Active Route Polyline
            if (waypoints.size >= 2) {
                val polylinePoints = waypoints.map { LatLng(it.latitude, it.longitude) }
                Polyline(
                    points = polylinePoints,
                    color = Color(0xFF0284C7),
                    width = 14f,
                    geodesic = true
                )
            }

            // 2. Draw Waypoints along the Route
            waypoints.forEachIndexed { index, wp ->
                val isStart = index == 0
                val isEnd = index == waypoints.size - 1
                MarkerComposable(
                    keys = arrayOf<Any>(wp.id, wp.name, isStart, isEnd),
                    state = rememberUpdatedMarkerState(position = LatLng(wp.latitude, wp.longitude)),
                    onClick = {
                        onWaypointClick(wp)
                        true
                    }
                ) {
                    val badgeColor = when {
                        isStart -> Color(0xFF10B981)
                        isEnd -> Color(0xFFDC2626)
                        else -> Color(0xFF1E293B)
                    }
                    Surface(
                        shape = CircleShape,
                        color = badgeColor,
                        border = androidx.compose.foundation.BorderStroke(2.dp, Color.White),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when {
                                    isStart -> "S"
                                    isEnd -> "F"
                                    else -> "${index + 1}"
                                },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // 3. Draw Travel Pins (Cloud Shared)
            pins.forEach { pin ->
                val isSelected = selectedPin?.id == pin.id
                MarkerComposable(
                    keys = arrayOf<Any>(pin.id, pin.title, isSelected),
                    state = rememberUpdatedMarkerState(position = LatLng(pin.latitude, pin.longitude)),
                    onClick = {
                        onPinClick(pin)
                        true
                    }
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (isSelected) 2.5.dp else 1.5.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White
                        ),
                        shadowElevation = 6.dp,
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pin.title.take(16),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // 4. Draw Room SQLite Favorite Spots (with Custom Marker Icons)
            favoriteSpots.forEach { spot ->
                val isSelected = selectedFavoriteSpot?.id == spot.id
                val iconEnum = try {
                    CustomMarkerIcon.values().find { it.id == spot.customIcon } ?: CustomMarkerIcon.STAR
                } catch (e: Exception) {
                    CustomMarkerIcon.STAR
                }
                val spotColor = try {
                    Color(android.graphics.Color.parseColor(spot.markerColorHex))
                } catch (e: Exception) {
                    Color(0xFF0284C7)
                }

                MarkerComposable(
                    keys = arrayOf<Any>(spot.id, spot.title, spot.customIcon, isSelected),
                    state = rememberUpdatedMarkerState(position = LatLng(spot.latitude, spot.longitude)),
                    onClick = {
                        onFavoriteSpotClick(spot)
                        true
                    }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = CircleShape,
                            color = spotColor,
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected) 3.dp else 2.dp,
                                color = Color.White
                            ),
                            shadowElevation = 6.dp,
                            modifier = Modifier.size(if (isSelected) 38.dp else 32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = iconEnum.emoji,
                                    fontSize = if (isSelected) 18.sp else 15.sp
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color.Black.copy(alpha = 0.75f),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = spot.title.take(14),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // 5. Draw User Vehicle GPS Location Marker
            if (userLocation != null) {
                MarkerComposable(
                    keys = arrayOf<Any>(userLocation.first, userLocation.second, userHeading),
                    state = rememberUpdatedMarkerState(position = LatLng(userLocation.first, userLocation.second))
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0284C7),
                        border = androidx.compose.foundation.BorderStroke(2.5.dp, Color.White),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }
            }
        }

        // Top Route Navigation Guidance HUD
        if (waypoints.isNotEmpty() && activeRouteTitle != null) {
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
                    .testTag("google_maps_route_hud")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0284C7))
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
                                    color = Color(0xFF0284C7).copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = "GOOGLE MAPS SDK",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF0284C7),
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${waypoints.size} stops • Real-time traffic & 3D vector terrain",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
            }
        }
    }
}
