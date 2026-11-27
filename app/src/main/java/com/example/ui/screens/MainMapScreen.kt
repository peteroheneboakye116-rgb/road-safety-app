package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.CachedMapRegionEntity
import com.example.data.local.CustomMarkerIcon
import com.example.data.local.EmergencyContactEntity
import com.example.data.local.FavoriteSpotEntity
import com.example.data.local.SosIncidentEntity
import com.example.data.model.CompanionLocation
import com.example.data.model.LaneOffset
import com.example.data.model.NearbyDriver
import com.example.data.model.RelativePosition
import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.RoadFurnitureType
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import com.example.ui.components.DriverCoPilotCard
import com.example.ui.components.FavoriteSpotDetailCard
import com.example.ui.components.InteractiveMapCanvas
import com.example.ui.components.LiveSpeedometerPod
import com.example.ui.components.MapLayerType
import com.example.ui.components.OvertakingSafetyCard
import com.example.ui.components.PinDetailCard
import com.example.ui.components.RegionDownloadProgress
import com.example.ui.components.RouteProgressOverlay
import com.example.ui.components.ScenicFlyPill
import com.example.ui.components.SosActiveIncidentHud
import com.example.ui.components.SosEmergencyButton
import com.example.ui.components.formatByteSize
import com.example.ui.theme.ForestGreenPrimary
import com.example.ui.viewmodel.TrailUiState
import com.example.util.ActiveHazardAlert
import com.example.util.OvertakingVerdict
import com.example.util.VoiceLanguage
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polygon
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState

/**
 * Primary interactive map screen built with the Google Maps Compose library.
 * Displays the live GoogleMap view, active route polylines, custom travel & favorite markers,
 * driver awareness HUD, and a floating action button to pin the current user location.
 */
@Composable
fun MainMapScreen(
    uiState: TrailUiState,
    filteredPins: List<TravelPin>,
    favoriteSpots: List<FavoriteSpotEntity>,
    companionLocations: List<CompanionLocation>,
    cachedRegions: List<CachedMapRegionEntity> = emptyList(),
    regionDownloadProgress: RegionDownloadProgress? = null,
    categories: List<String>,
    useGoogleMapsSdk: Boolean,
    onToggleMapEngine: () -> Unit,
    onOpenCacheRegionDialog: () -> Unit = {},
    onSelectCategory: (String) -> Unit,
    onFlyTo: (lat: Double, lng: Double, zoom: Double) -> Unit,
    onPanZoom: (dx: Float, dy: Float, zoomFactor: Float) -> Unit,
    onMapTap: (lat: Double, lng: Double) -> Unit,
    onPinClick: (TravelPin?) -> Unit,
    onFavoriteSpotClick: (FavoriteSpotEntity?) -> Unit,
    onWaypointClick: (Waypoint) -> Unit,
    onPinCurrentLocation: (lat: Double, lng: Double) -> Unit,
    onUserLocationResolved: (
        lat: Double,
        lng: Double,
        centerMap: Boolean,
        speedMps: Float?,
        hasSpeed: Boolean,
        bearingDeg: Float?,
        hasBearing: Boolean
    ) -> Unit,
    onSelectMapLayer: (MapLayerType) -> Unit = {},
    onHazardSignClick: (RoadFurnitureHazard) -> Unit = {},
    onScanRouteSigns: () -> Unit = {},
    onOpenGeminiLive: () -> Unit = {},
    onClearAiFeedback: () -> Unit = {},
    onOpenAddPinDialog: (lat: Double, lng: Double) -> Unit,
    onOpenFavoriteDialog: (lat: Double, lng: Double) -> Unit,
    onOpenHazardDialog: (lat: Double, lng: Double) -> Unit,
    onToggleCoPilot: () -> Unit,
    onToggleDriveSimulator: () -> Unit,
    onToggleOvertakingGuard: () -> Unit = {},
    onSpeakOvertakeCheck: () -> Unit = {},
    onNearbyDriverClick: (NearbyDriver) -> Unit = {},
    onToggleVoiceListening: () -> Unit,
    onToggleHandsFreeService: () -> Unit = {},
    onStopHandsFreeService: () -> Unit = {},
    onToggleVoiceMute: () -> Unit,
    onSelectVoiceLanguage: (VoiceLanguage) -> Unit = {},
    onQuickVoiceCommand: (String) -> Unit,
    onExportRouteClick: () -> Unit,
    onAddPinToTrip: (TravelPin) -> Unit,
    onDeletePin: (String) -> Unit,
    onAddFavoriteToTrip: (FavoriteSpotEntity) -> Unit,
    onDeleteFavorite: (Long) -> Unit,
    emergencyContacts: List<EmergencyContactEntity> = emptyList(),
    sosIncidents: List<SosIncidentEntity> = emptyList(),
    onTriggerSos: () -> Unit = {},
    onStopSos: () -> Unit = {},
    onOpenSosContacts: () -> Unit = {},
    onSendSosSms: () -> Unit = {},
    onShareSosLocation: () -> Unit = {},
    onOpenRoadRadio: () -> Unit = {},
    isRouteProgressExpanded: Boolean = true,
    onToggleRouteProgressExpanded: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fusedLocationClient = remember(context) {
        LocationServices.getFusedLocationProviderClient(context)
    }

    var hasLocationPermission by remember {
        mutableStateOf(hasAnyLocationPermission(context))
    }
    var showVoiceLanguageMenu by remember { mutableStateOf(false) }
    var showMapLayerMenu by remember { mutableStateOf(false) }
    var isLocatingForPin by remember { mutableStateOf(false) }
    var pendingActionAfterPermission by remember { mutableStateOf<String?>(null) }
    var hasCenteredInitialGpsFix by remember { mutableStateOf(false) }
    var hasRequestedInitialPermission by remember { mutableStateOf(false) }
    val currentIsDriveSim by rememberUpdatedState(uiState.isDriveSimulatorActive)

    val fallbackLocation = uiState.userLocation ?: Pair(uiState.centerLat, uiState.centerLng)

    @SuppressLint("MissingPermission")
    fun resolveCurrentCoordinates(
        centerMap: Boolean = false,
        onResolved: (Double, Double) -> Unit
    ) {
        if (!hasAnyLocationPermission(context)) {
            onResolved(fallbackLocation.first, fallbackLocation.second)
            return
        }
        isLocatingForPin = true
        try {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { location ->
                    isLocatingForPin = false
                    if (location != null) {
                        if (centerMap) hasCenteredInitialGpsFix = true
                        onUserLocationResolved(
                            location.latitude,
                            location.longitude,
                            centerMap,
                            if (location.hasSpeed()) location.speed else null,
                            location.hasSpeed(),
                            if (location.hasBearing()) location.bearing else null,
                            location.hasBearing()
                        )
                        onResolved(location.latitude, location.longitude)
                    } else {
                        fusedLocationClient.lastLocation
                            .addOnSuccessListener { lastLoc ->
                                if (lastLoc != null) {
                                    if (centerMap) hasCenteredInitialGpsFix = true
                                    onUserLocationResolved(
                                        lastLoc.latitude,
                                        lastLoc.longitude,
                                        centerMap,
                                        if (lastLoc.hasSpeed()) lastLoc.speed else null,
                                        lastLoc.hasSpeed(),
                                        if (lastLoc.hasBearing()) lastLoc.bearing else null,
                                        lastLoc.hasBearing()
                                    )
                                    onResolved(lastLoc.latitude, lastLoc.longitude)
                                } else {
                                    onResolved(fallbackLocation.first, fallbackLocation.second)
                                }
                            }
                            .addOnFailureListener {
                                onResolved(fallbackLocation.first, fallbackLocation.second)
                            }
                    }
                }
                .addOnFailureListener {
                    isLocatingForPin = false
                    onResolved(fallbackLocation.first, fallbackLocation.second)
                }
        } catch (_: SecurityException) {
            isLocatingForPin = false
            onResolved(fallbackLocation.first, fallbackLocation.second)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        val action = pendingActionAfterPermission
        pendingActionAfterPermission = null

        when (action) {
            "pin" -> {
                if (granted) {
                    resolveCurrentCoordinates(centerMap = true) { lat, lng -> onPinCurrentLocation(lat, lng) }
                } else {
                    onPinCurrentLocation(fallbackLocation.first, fallbackLocation.second)
                }
            }
            "center" -> {
                if (granted) {
                    resolveCurrentCoordinates(centerMap = true) { lat, lng -> onFlyTo(lat, lng, 16.0) }
                } else {
                    onFlyTo(fallbackLocation.first, fallbackLocation.second, 14.0)
                }
            }
            else -> {
                if (granted) {
                    resolveCurrentCoordinates(centerMap = true) { _, _ -> }
                }
            }
        }
    }

    // Automatically request location permission on first entry so Satellite Live shows current GPS location
    LaunchedEffect(Unit) {
        if (!hasLocationPermission && !hasRequestedInitialPermission) {
            hasRequestedInitialPermission = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Continuously stream current GPS coordinates while permission is granted
    DisposableEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            onDispose { }
        } else {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
                .setMinUpdateIntervalMillis(1000L)
                .build()

            val locationCallback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val location = result.lastLocation ?: return
                    if (currentIsDriveSim) return
                    val shouldCenter = !hasCenteredInitialGpsFix
                    if (shouldCenter) hasCenteredInitialGpsFix = true
                    onUserLocationResolved(
                        location.latitude,
                        location.longitude,
                        shouldCenter,
                        if (location.hasSpeed()) location.speed else null,
                        location.hasSpeed(),
                        if (location.hasBearing()) location.bearing else null,
                        location.hasBearing()
                    )
                }
            }

            try {
                @SuppressLint("MissingPermission")
                fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                    if (lastLoc != null && !currentIsDriveSim && !hasCenteredInitialGpsFix) {
                        hasCenteredInitialGpsFix = true
                        onUserLocationResolved(
                            lastLoc.latitude,
                            lastLoc.longitude,
                            true,
                            if (lastLoc.hasSpeed()) lastLoc.speed else null,
                            lastLoc.hasSpeed(),
                            if (lastLoc.hasBearing()) lastLoc.bearing else null,
                            lastLoc.hasBearing()
                        )
                    }
                }
                @SuppressLint("MissingPermission")
                fusedLocationClient.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    Looper.getMainLooper()
                )
            } catch (_: SecurityException) {
                // Handled gracefully if permission is revoked concurrently
            }

            onDispose {
                fusedLocationClient.removeLocationUpdates(locationCallback)
            }
        }
    }

    fun triggerPinCurrentLocation() {
        if (hasLocationPermission) {
            resolveCurrentCoordinates(centerMap = true) { lat, lng ->
                onPinCurrentLocation(lat, lng)
            }
        } else {
            pendingActionAfterPermission = "pin"
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    fun triggerCenterOnMyLocation() {
        if (hasLocationPermission) {
            resolveCurrentCoordinates(centerMap = true) { lat, lng ->
                onFlyTo(lat, lng, 16.0)
            }
        } else {
            pendingActionAfterPermission = "center"
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val sosPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val locGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locGranted) {
            hasLocationPermission = true
            resolveCurrentCoordinates(centerMap = true) { _, _ -> }
        }
        // Trigger SOS immediately with or without mic permission so live location sharing always activates
        onTriggerSos()
    }

    fun handleSosButtonClick() {
        if (uiState.isSosActive) {
            onStopSos()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic && hasLocationPermission) {
            onTriggerSos()
            resolveCurrentCoordinates(centerMap = true) { _, _ -> }
        } else {
            val needed = buildList {
                if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
                if (!hasLocationPermission) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }.toTypedArray()
            sosPermissionLauncher.launch(needed)
        }
    }

    val activeWaypoints = uiState.activeItinerary?.getTypedWaypoints() ?: emptyList()

    Box(modifier = modifier.fillMaxSize()) {
        if (useGoogleMapsSdk) {
            GoogleMapsComposeView(
                centerLat = uiState.centerLat,
                centerLng = uiState.centerLng,
                zoom = uiState.zoom,
                mapLayer = uiState.mapLayer,
                isMyLocationEnabled = hasLocationPermission,
                pins = filteredPins,
                favoriteSpots = favoriteSpots,
                waypoints = activeWaypoints,
                roadHazards = uiState.roadHazards,
                cachedRegions = cachedRegions,
                nearbyDrivers = uiState.nearbyDrivers,
                activeAlert = uiState.activeAlert,
                userLocation = uiState.userLocation,
                currentSpeedKmh = uiState.currentSpeedKmh,
                vehicleHeading = uiState.vehicleHeading,
                isDeviceMoving = uiState.isDeviceMoving,
                activeRouteTitle = uiState.activeItinerary?.title,
                selectedPin = uiState.selectedPin,
                selectedFavoriteSpot = uiState.selectedFavoriteSpot,
                onMapTap = onMapTap,
                onMapLongClick = onOpenAddPinDialog,
                onPinClick = { onPinClick(it) },
                onFavoriteSpotClick = { onFavoriteSpotClick(it) },
                onWaypointClick = onWaypointClick,
                onHazardClick = onHazardSignClick,
                onNearbyDriverClick = onNearbyDriverClick,
                onFitRouteClick = {
                    if (activeWaypoints.isNotEmpty()) {
                        val avgLat = activeWaypoints.map { it.latitude }.average()
                        val avgLng = activeWaypoints.map { it.longitude }.average()
                        onFlyTo(avgLat, avgLng, 7.8)
                    }
                }
            )
        } else {
            InteractiveMapCanvas(
                centerLat = uiState.centerLat,
                centerLng = uiState.centerLng,
                zoom = uiState.zoom,
                mapLayer = uiState.mapLayer,
                pins = filteredPins,
                favoriteSpots = favoriteSpots,
                waypoints = activeWaypoints,
                roadHazards = uiState.roadHazards,
                companionLocations = companionLocations,
                nearbyDrivers = uiState.nearbyDrivers,
                cachedRegions = cachedRegions,
                userLocation = uiState.userLocation,
                userHeading = uiState.vehicleHeading,
                currentSpeedKmh = uiState.currentSpeedKmh,
                isDeviceMoving = uiState.isDeviceMoving,
                isDriveSimulatorActive = uiState.isDriveSimulatorActive,
                routeProgressFraction = uiState.routeProgressFraction,
                activeRouteTitle = uiState.activeItinerary?.title,
                selectedPin = uiState.selectedPin,
                selectedFavoriteSpot = uiState.selectedFavoriteSpot,
                onMapPanZoom = onPanZoom,
                onMapTap = onMapTap,
                onPinClick = { onPinClick(it) },
                onFavoriteSpotClick = { onFavoriteSpotClick(it) },
                onWaypointClick = onWaypointClick,
                onHazardClick = onHazardSignClick,
                onDriverClick = onNearbyDriverClick,
                onFitRouteClick = {
                    if (activeWaypoints.isNotEmpty()) {
                        val avgLat = activeWaypoints.map { it.latitude }.average()
                        val avgLng = activeWaypoints.map { it.longitude }.average()
                        onFlyTo(avgLat, avgLng, 7.8)
                    }
                }
            )
        }

        // Top Overlay: Driver Co-Pilot HUD + Category Filter Chips + Quick-Fly Pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = uiState.isCoPilotActive,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                DriverCoPilotCard(
                    isCoPilotActive = uiState.isCoPilotActive,
                    isDriveSimulatorActive = uiState.isDriveSimulatorActive,
                    currentSpeedKmh = uiState.currentSpeedKmh,
                    activeSpeedLimitKmh = uiState.activeSpeedLimitKmh,
                    isListeningForVoice = uiState.isListeningForVoice,
                    voiceTranscript = uiState.voiceTranscript,
                    isVoiceMuted = uiState.isVoiceMuted,
                    selectedVoiceLanguage = uiState.selectedVoiceLanguage,
                    activeAlert = uiState.activeAlert,
                    onToggleCoPilot = onToggleCoPilot,
                    onToggleDriveSimulator = onToggleDriveSimulator,
                    onToggleVoiceListening = onToggleVoiceListening,
                    onToggleVoiceMute = onToggleVoiceMute,
                    onSelectVoiceLanguage = onSelectVoiceLanguage,
                    onQuickVoiceCommand = onQuickVoiceCommand
                )
            }

            AnimatedVisibility(
                visible = !uiState.isCoPilotActive && (uiState.isHandsFreeServiceActive || uiState.isListeningForVoice),
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0F172A).copy(alpha = 0.95f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isListeningForVoice) Color(0xFF10B981) else Color(0xFFF59E0B)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hands_free_voice_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = stringResource(R.string.hands_free_en_gh_cd),
                                tint = if (uiState.isListeningForVoice) Color(0xFF10B981) else Color(0xFFF59E0B),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${stringResource(R.string.hands_free_voice_banner_title)} • ${uiState.selectedVoiceLanguage.shortBadge}",
                                    color = if (uiState.isListeningForVoice) Color(0xFF34D399) else Color(0xFFFCD34D),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = uiState.voiceTranscript ?: uiState.selectedVoiceLanguage.promptHint(),
                                    color = Color.LightGray,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            uiState.lastVoiceIntent?.takeIf { it.isActionable }?.let { resolved ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF065F46),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Text(
                                        text = "${resolved.intentType.displayLabel} ${(resolved.confidence * 100).toInt()}%",
                                        color = Color(0xFFA7F3D0),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onStopHandsFreeService,
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stop_hands_free_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.stop_hands_free_cd),
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.stop_hands_free),
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.selectedVoiceLanguage.sampleCommands().take(6).forEach { (label, cmd) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .clickable { onQuickVoiceCommand(cmd) }
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = uiState.filterCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat, fontSize = 11.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1B4D3E),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .clickable { showVoiceLanguageMenu = true }
                            .minimumInteractiveComponentSize()
                            .testTag("voice_language_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Select Voice Language",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Voice: ${uiState.selectedVoiceLanguage.shortBadge}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showVoiceLanguageMenu,
                        onDismissRequest = { showVoiceLanguageMenu = false }
                    ) {
                        VoiceLanguage.values().forEach { lang ->
                            val isSelected = lang == uiState.selectedVoiceLanguage
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = "${lang.shortBadge}  ${lang.displayName}" + if (isSelected) " ✓" else "",
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "${lang.regionLabel} • ${lang.bcp47Tag}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectVoiceLanguage(lang)
                                    showVoiceLanguageMenu = false
                                }
                            )
                        }
                    }
                }

                // Continuous Hands-Free Driving Voice Intent Service Pill (EN-GH)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (uiState.isHandsFreeServiceActive) Color(0xFFDC2626) else Color(0xFF0F172A).copy(alpha = 0.92f),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isHandsFreeServiceActive) Color(0xFFFCA5A5) else Color(0xFFF59E0B)
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { onToggleHandsFreeService() }
                        .minimumInteractiveComponentSize()
                        .testTag("hands_free_driving_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.isHandsFreeServiceActive) Color(0xFF34D399) else Color(0xFFF59E0B)
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isHandsFreeServiceActive) {
                                stringResource(R.string.hands_free_en_gh_active)
                            } else {
                                stringResource(R.string.hands_free_en_gh)
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Live GPS Status Chip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (hasLocationPermission) Color(0xFF0F172A).copy(alpha = 0.90f) else Color(0xFF92400E),
                    border = BorderStroke(
                        1.dp,
                        if (hasLocationPermission) Color(0xFF10B981).copy(alpha = 0.65f) else Color(0xFFF59E0B)
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { triggerCenterOnMyLocation() }
                        .minimumInteractiveComponentSize()
                        .testTag("live_gps_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasLocationPermission && uiState.userLocation != null) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Live GPS: %.4f, %.4f".format(
                                    uiState.userLocation.first,
                                    uiState.userLocation.second
                                ),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = stringResource(R.string.live_gps_cd),
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.enable_live_gps),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Quick Satellite / Map Layer Switcher Pill
                Box {
                    val isSatellite = uiState.mapLayer == MapLayerType.SATELLITE_LIVE ||
                        uiState.mapLayer == MapLayerType.SATELLITE_DARK
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSatellite) Color(0xFF0369A1) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .clickable { showMapLayerMenu = true }
                            .minimumInteractiveComponentSize()
                            .testTag("map_layer_quick_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = stringResource(R.string.select_map_layer_cd),
                                tint = if (isSatellite) Color.White else ForestGreenPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = uiState.mapLayer.label,
                                color = if (isSatellite) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showMapLayerMenu,
                        onDismissRequest = { showMapLayerMenu = false }
                    ) {
                        MapLayerType.values().forEach { layer ->
                            val isSelected = layer == uiState.mapLayer
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = layer.label + if (isSelected) " ✓" else "",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = {
                                    onSelectMapLayer(layer)
                                    showMapLayerMenu = false
                                }
                            )
                        }
                    }
                }

                // Road Radio & Colleague Call Pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        uiState.isConferenceTalking -> Color(0xFFDC2626)
                        uiState.activeRoadCall != null && !uiState.activeRoadCall.isTerminated() -> Color(0xFF10B981)
                        else -> Color(0xFF0284C7)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (uiState.unreadRadioCount > 0) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.25f)
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { onOpenRoadRadio() }
                        .minimumInteractiveComponentSize()
                        .testTag("road_radio_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radio,
                            contentDescription = stringResource(R.string.road_radio_pill_cd),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                uiState.isConferenceTalking -> "TX Live…"
                                uiState.unreadRadioCount > 0 -> "${stringResource(R.string.road_radio_pill)} (${uiState.unreadRadioCount})"
                                else -> stringResource(R.string.road_radio_pill)
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // AI Live Voice Command Pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF047857),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { onOpenGeminiLive() }
                        .minimumInteractiveComponentSize()
                        .testTag("ai_voice_command_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = stringResource(R.string.ai_voice_identify_cd),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AI Live Voice",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Overtake Clash & Traffic Avoidance Guard Pill
                val overtakePillColor = when {
                    !uiState.showOvertakingGuard -> MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    uiState.overtakingAssessment?.verdict == OvertakingVerdict.DANGER_DO_NOT_PASS -> Color(0xFFDC2626)
                    uiState.overtakingAssessment?.verdict == OvertakingVerdict.CAUTION_MONITOR -> Color(0xFFD97706)
                    else -> Color(0xFF0F766E)
                }
                val overtakePillTextColor = if (uiState.showOvertakingGuard) Color.White else MaterialTheme.colorScheme.onSurface
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = overtakePillColor,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { onToggleOvertakingGuard() }
                        .minimumInteractiveComponentSize()
                        .testTag("overtake_guard_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = stringResource(R.string.overtake_guard_cd),
                            tint = overtakePillTextColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.nearbyDrivers.isNotEmpty()) {
                                "${stringResource(R.string.overtake_guard_pill)} (${uiState.nearbyDrivers.size})"
                            } else {
                                stringResource(R.string.overtake_guard_pill)
                            },
                            color = overtakePillTextColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Scan Road Safety Signs on Active Route Pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFB45309),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { onScanRouteSigns() }
                        .minimumInteractiveComponentSize()
                        .testTag("scan_route_signs_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Traffic,
                            contentDescription = stringResource(R.string.ai_scan_route_signs),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.ai_scan_route_signs),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (cachedRegions.isNotEmpty()) Color(0xFF047857) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { onOpenCacheRegionDialog() }
                        .minimumInteractiveComponentSize()
                        .testTag("offline_regions_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = stringResource(R.string.cache_map_region_cd),
                            tint = if (cachedRegions.isNotEmpty()) Color.White else ForestGreenPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (cachedRegions.isNotEmpty()) {
                                "Offline (${cachedRegions.size})"
                            } else {
                                stringResource(R.string.cache_map_region)
                            },
                            color = if (cachedRegions.isNotEmpty()) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (useGoogleMapsSdk) Color(0xFF0284C7) else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clickable { onToggleMapEngine() }
                        .minimumInteractiveComponentSize()
                        .testTag("map_engine_toggle_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = null,
                            tint = if (useGoogleMapsSdk) Color.White else ForestGreenPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (useGoogleMapsSdk) {
                                stringResource(R.string.map_google_maps_sdk)
                            } else {
                                stringResource(R.string.map_osm_tiles)
                            },
                            color = if (useGoogleMapsSdk) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                ScenicFlyPill("Accra – Aburi Route", 5.6164, -0.2339) { lat, lng -> onFlyTo(lat, lng, 12.5) }
                ScenicFlyPill("Big Sur (PCH)", 36.3714, -121.9018) { lat, lng -> onFlyTo(lat, lng, 10.0) }
                ScenicFlyPill("Yosemite Valley", 37.7340, -119.6370) { lat, lng -> onFlyTo(lat, lng, 11.0) }
                ScenicFlyPill("Zion National Park", 37.2691, -112.9479) { lat, lng -> onFlyTo(lat, lng, 11.0) }
                ScenicFlyPill("Sedona Red Rocks", 34.8697, -111.7610) { lat, lng -> onFlyTo(lat, lng, 11.0) }
                ScenicFlyPill("Blue Ridge Parkway", 35.8979, -81.9365) { lat, lng -> onFlyTo(lat, lng, 10.0) }
            }

            // Overtaking Clash Prevention & Traffic Slowdown Telemetry Card
            AnimatedVisibility(
                visible = uiState.showOvertakingGuard && uiState.overtakingAssessment != null &&
                    (uiState.nearbyDrivers.isNotEmpty() || uiState.isDeviceMoving || uiState.currentSpeedKmh > 0 || uiState.isDriveSimulatorActive),
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                uiState.overtakingAssessment?.let { assessment ->
                    OvertakingSafetyCard(
                        assessment = assessment,
                        userSpeedKmh = uiState.currentSpeedKmh,
                        nearbyDevicesCount = uiState.nearbyDrivers.size,
                        isDriveSimulatorActive = uiState.isDriveSimulatorActive,
                        onSpeakCheck = onSpeakOvertakeCheck,
                        onDismiss = onToggleOvertakingGuard
                    )
                }
            }

            // Offline Navigation Safety & Region Download Status Card
            AnimatedVisibility(
                visible = !uiState.isOnline || regionDownloadProgress != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                val isAreaCoveredOffline = remember(cachedRegions, uiState.centerLat, uiState.centerLng, uiState.userLocation) {
                    cachedRegions.any { region ->
                        region.containsCoordinate(uiState.centerLat, uiState.centerLng) ||
                            (uiState.userLocation != null && region.containsCoordinate(uiState.userLocation.first, uiState.userLocation.second))
                    }
                }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (regionDownloadProgress != null) {
                            Color(0xFF0C4A6E).copy(alpha = 0.94f)
                        } else if (isAreaCoveredOffline) {
                            Color(0xFF064E3B).copy(alpha = 0.94f)
                        } else {
                            Color(0xFF7C2D12).copy(alpha = 0.94f)
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        when {
                            regionDownloadProgress != null -> Color(0xFF38BDF8)
                            isAreaCoveredOffline -> Color(0xFF10B981)
                            else -> Color(0xFFF59E0B)
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_navigation_status_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (regionDownloadProgress != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    contentDescription = stringResource(R.string.cache_map_region_cd),
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Caching '${regionDownloadProgress.regionName}' (${regionDownloadProgress.downloadedTiles}/${regionDownloadProgress.totalTiles} tiles • ${formatByteSize(regionDownloadProgress.bytesSoFar)})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LinearProgressIndicator(
                                progress = { regionDownloadProgress.fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = Color(0xFF38BDF8),
                                trackColor = Color.White.copy(alpha = 0.25f)
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (isAreaCoveredOffline) Icons.Default.OfflinePin else Icons.Default.CloudOff,
                                        contentDescription = stringResource(R.string.offline_mode_active),
                                        tint = if (isAreaCoveredOffline) Color(0xFF34D399) else Color(0xFFFBBF24),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = if (isAreaCoveredOffline) {
                                                stringResource(R.string.offline_mode_active)
                                            } else {
                                                "No Internet • Using Local Safety Data"
                                            },
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = if (isAreaCoveredOffline) {
                                                "Area cached in Room • Road signs & voice co-pilot active"
                                            } else {
                                                "${cachedRegions.size} offline regions saved on device"
                                            },
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                if (useGoogleMapsSdk) {
                                    OutlinedButton(
                                        onClick = onToggleMapEngine,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = stringResource(R.string.offline_mode_switch_tiles),
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // AI Voice Identification & Command Response Banner
            AnimatedVisibility(
                visible = uiState.isAiProcessing || uiState.aiVoiceAnswer != null || uiState.aiError != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (uiState.aiError != null && uiState.aiVoiceAnswer == null) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            Color(0xFF0F172A).copy(alpha = 0.94f)
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.aiError != null && uiState.aiVoiceAnswer == null) Color(0xFFEF4444) else Color(0xFF38BDF8)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_voice_identification_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.isAiProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF38BDF8)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = stringResource(R.string.ai_voice_identify_cd),
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.aiIdentifiedTitle ?: if (uiState.isAiProcessing) stringResource(R.string.ai_voice_thinking) else "AI Road Safety Voice",
                                color = if (uiState.aiError != null && uiState.aiVoiceAnswer == null) MaterialTheme.colorScheme.onErrorContainer else Color(0xFF38BDF8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    uiState.isAiProcessing && uiState.aiVoiceAnswer == null -> stringResource(R.string.ai_voice_thinking)
                                    uiState.aiVoiceAnswer != null -> uiState.aiVoiceAnswer
                                    else -> uiState.aiError.orEmpty()
                                },
                                color = if (uiState.aiError != null && uiState.aiVoiceAnswer == null) MaterialTheme.colorScheme.onErrorContainer else Color.White,
                                fontSize = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onClearAiFeedback,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dismiss_ai_identification_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss AI response",
                                tint = if (uiState.aiError != null && uiState.aiVoiceAnswer == null) MaterialTheme.colorScheme.onErrorContainer else Color.LightGray
                            )
                        }
                    }
                }
            }
        }

        // Right-Side Map Utility Controls (48dp+ accessible touch targets)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            FloatingActionButton(
                onClick = onToggleVoiceListening,
                containerColor = if (uiState.isListeningForVoice) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("voice_control_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Voice Control",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = {
                    val loc = uiState.userLocation ?: Pair(uiState.centerLat, uiState.centerLng)
                    onOpenHazardDialog(loc.first, loc.second)
                },
                containerColor = Color(0xFFF59E0B),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("report_hazard_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Report Road Furniture",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = { triggerCenterOnMyLocation() },
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("center_location_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = stringResource(R.string.center_my_location_cd),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = { onFlyTo(uiState.centerLat, uiState.centerLng, (uiState.zoom + 1.2).coerceAtMost(18.0)) },
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("zoom_in_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Zoom In",
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = { onOpenFavoriteDialog(uiState.centerLat, uiState.centerLng) },
                containerColor = Color(0xFF0284C7),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("drop_favorite_spot_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Pin Favorite Spot",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            FloatingActionButton(
                onClick = { onOpenAddPinDialog(uiState.centerLat, uiState.centerLng) },
                containerColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("drop_pin_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.AddLocationAlt,
                    contentDescription = "Add Cloud Travel Pin",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Bottom Overlay: Active SOS HUD + SOS Trigger + Speedometer / Pin Location FAB + Active Trip Banner
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = uiState.isSosActive,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                val activeIncident = remember(sosIncidents, uiState.activeSosIncidentId) {
                    sosIncidents.firstOrNull { it.id == uiState.activeSosIncidentId }
                        ?: sosIncidents.firstOrNull { it.status == "ACTIVE" }
                }
                SosActiveIncidentHud(
                    incident = activeIncident,
                    recordingSeconds = uiState.sosRecordingSeconds,
                    audioAmplitude = uiState.sosAudioAmplitude,
                    isRecordingAudio = uiState.isSosRecordingAudio,
                    recorderError = uiState.sosRecorderError,
                    contacts = emergencyContacts,
                    onSendSms = onSendSosSms,
                    onShareLocation = onShareSosLocation,
                    onOpenContacts = onOpenSosContacts,
                    onStopSos = onStopSos
                )
            }

            SosEmergencyButton(
                isSosActive = uiState.isSosActive,
                recordingSeconds = uiState.sosRecordingSeconds,
                contactsCount = emergencyContacts.size,
                onTriggerOrToggleSos = { handleSosButtonClick() },
                onOpenContactsSheet = onOpenSosContacts
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                LiveSpeedometerPod(
                    currentSpeedKmh = uiState.currentSpeedKmh,
                    speedLimitKmh = uiState.activeSpeedLimitKmh,
                    isDeviceMoving = uiState.isDeviceMoving,
                    isDriveSimulatorActive = uiState.isDriveSimulatorActive,
                    onClick = onToggleOvertakingGuard
                )

                ExtendedFloatingActionButton(
                    onClick = { triggerPinCurrentLocation() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pin_current_location_fab"),
                    icon = {
                        if (isLocatingForPin) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.PinDrop,
                                contentDescription = stringResource(R.string.pin_current_location_cd)
                            )
                        }
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.pin_current_location),
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }

            if (!uiState.isSosActive) {
                uiState.routeTravelProgress?.let { travelProgress ->
                    RouteProgressOverlay(
                        progress = travelProgress,
                        isExpanded = isRouteProgressExpanded,
                        isDriveSimulatorActive = uiState.isDriveSimulatorActive,
                        showOpenMapButton = false,
                        onToggleExpanded = onToggleRouteProgressExpanded,
                        onExportRouteClick = onExportRouteClick,
                        onFitRouteClick = if (activeWaypoints.isNotEmpty()) {
                            {
                                val avgLat = activeWaypoints.map { it.latitude }.average()
                                val avgLng = activeWaypoints.map { it.longitude }.average()
                                onFlyTo(avgLat, avgLng, 7.8)
                            }
                        } else null
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.selectedPin != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                uiState.selectedPin?.let { pin ->
                    PinDetailCard(
                        pin = pin,
                        onClose = { onPinClick(null) },
                        onAddToTrip = { onAddPinToTrip(pin) },
                        onDelete = { onDeletePin(pin.id) }
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.selectedFavoriteSpot != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                uiState.selectedFavoriteSpot?.let { spot ->
                    FavoriteSpotDetailCard(
                        spot = spot,
                        onClose = { onFavoriteSpotClick(null) },
                        onAddToTrip = { onAddFavoriteToTrip(spot) },
                        onDelete = { onDeleteFavorite(spot.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GoogleMapsComposeView(
    centerLat: Double,
    centerLng: Double,
    zoom: Double,
    mapLayer: MapLayerType,
    isMyLocationEnabled: Boolean,
    pins: List<TravelPin>,
    favoriteSpots: List<FavoriteSpotEntity>,
    waypoints: List<Waypoint>,
    roadHazards: List<RoadFurnitureHazard>,
    cachedRegions: List<CachedMapRegionEntity>,
    nearbyDrivers: List<NearbyDriver>,
    activeAlert: ActiveHazardAlert?,
    userLocation: Pair<Double, Double>?,
    currentSpeedKmh: Int,
    vehicleHeading: Double,
    isDeviceMoving: Boolean,
    activeRouteTitle: String?,
    selectedPin: TravelPin?,
    selectedFavoriteSpot: FavoriteSpotEntity?,
    onMapTap: (lat: Double, lng: Double) -> Unit,
    onMapLongClick: (lat: Double, lng: Double) -> Unit,
    onPinClick: (TravelPin) -> Unit,
    onFavoriteSpotClick: (FavoriteSpotEntity) -> Unit,
    onWaypointClick: (Waypoint) -> Unit,
    onHazardClick: (RoadFurnitureHazard) -> Unit,
    onNearbyDriverClick: (NearbyDriver) -> Unit,
    onFitRouteClick: () -> Unit
) {
    val initialPosition = remember(centerLat, centerLng) {
        LatLng(centerLat, centerLng)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialPosition, zoom.toFloat())
    }

    LaunchedEffect(centerLat, centerLng, zoom) {
        val target = LatLng(centerLat, centerLng)
        val current = cameraPositionState.position.target
        val latDelta = kotlin.math.abs(current.latitude - target.latitude)
        val lngDelta = kotlin.math.abs(current.longitude - target.longitude)
        val zoomDelta = kotlin.math.abs(cameraPositionState.position.zoom - zoom.toFloat())
        if (latDelta > 0.02 || lngDelta > 0.02 || zoomDelta > 0.5f) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(target, zoom.toFloat()),
                durationMs = 300
            )
        } else if (latDelta > 0.0001 || lngDelta > 0.0001) {
            cameraPositionState.move(
                CameraUpdateFactory.newLatLngZoom(target, zoom.toFloat())
            )
        }
    }

    val mapType = when (mapLayer) {
        MapLayerType.SATELLITE_LIVE -> MapType.HYBRID
        MapLayerType.SATELLITE_DARK -> MapType.SATELLITE
        MapLayerType.TOPOGRAPHIC -> MapType.TERRAIN
        MapLayerType.OUTDOORS -> MapType.NORMAL
    }

    val uiSettings = remember {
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

    Box(modifier = Modifier.fillMaxSize()) {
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
                onMapLongClick(latLng.latitude, latLng.longitude)
            }
        ) {
            cachedRegions.forEach { region ->
                Polygon(
                    points = listOf(
                        LatLng(region.minLat, region.minLng),
                        LatLng(region.minLat, region.maxLng),
                        LatLng(region.maxLat, region.maxLng),
                        LatLng(region.maxLat, region.minLng)
                    ),
                    fillColor = Color(0xFF10B981).copy(alpha = 0.08f),
                    strokeColor = Color(0xFF10B981).copy(alpha = 0.75f),
                    strokeWidth = 4f
                )
            }

            if (waypoints.size >= 2) {
                Polyline(
                    points = waypoints.map { LatLng(it.latitude, it.longitude) },
                    color = Color(0xFF0284C7),
                    width = 14f,
                    geodesic = true
                )
            }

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
                        border = BorderStroke(2.dp, Color.White),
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
                        border = BorderStroke(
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

            favoriteSpots.forEach { spot ->
                val isSelected = selectedFavoriteSpot?.id == spot.id
                val iconEnum = CustomMarkerIcon.values().find { it.id == spot.customIcon } ?: CustomMarkerIcon.STAR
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
                            border = BorderStroke(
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

            roadHazards.forEach { hazard ->
                val isActiveSign = activeAlert?.hazard?.id == hazard.id
                val (bgColor, fgColor, badgeLabel) = when (hazard.type) {
                    RoadFurnitureType.SPEED_LIMIT -> Triple(Color.White, Color(0xFFDC2626), "${hazard.speedLimitKmh}")
                    RoadFurnitureType.SPEED_RAMP -> Triple(Color(0xFFF59E0B), Color.Black, "BUMP")
                    RoadFurnitureType.ZEBRA_CROSSING -> Triple(Color(0xFF0284C7), Color.White, "ZEBRA")
                    RoadFurnitureType.SHARP_CURVE -> Triple(Color(0xFFEAB308), Color.Black, "CURVE")
                    RoadFurnitureType.SCHOOL_ZONE -> Triple(Color(0xFFF97316), Color.White, "SCHOOL")
                    RoadFurnitureType.STEEP_GRADE -> Triple(Color(0xFFD97706), Color.White, "HILL")
                    RoadFurnitureType.TRAFFIC_LIGHT -> Triple(Color(0xFF1E293B), Color(0xFF10B981), "SIGNAL")
                    RoadFurnitureType.ROAD_WORK -> Triple(Color(0xFFEA580C), Color.White, "WORK")
                }

                MarkerComposable(
                    keys = arrayOf<Any>(hazard.id, hazard.type, hazard.speedLimitKmh, isActiveSign),
                    state = rememberUpdatedMarkerState(position = LatLng(hazard.latitude, hazard.longitude)),
                    onClick = {
                        onHazardClick(hazard)
                        true
                    }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = if (hazard.type == RoadFurnitureType.SPEED_LIMIT) CircleShape else RoundedCornerShape(8.dp),
                            color = bgColor,
                            border = BorderStroke(
                                width = if (isActiveSign) 3.dp else 2.dp,
                                color = if (hazard.type == RoadFurnitureType.SPEED_LIMIT) Color(0xFFDC2626) else Color.White
                            ),
                            shadowElevation = if (isActiveSign) 8.dp else 4.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    color = fgColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        if (isActiveSign) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFF0F172A).copy(alpha = 0.88f),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = hazard.title.take(18),
                                    color = Color(0xFFFDE047),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Moving Vehicles of Other App Users (Speed, Distance & Slow-Traffic Badges)
            nearbyDrivers.forEach { driver ->
                val isSlowTraffic = driver.relativePosition == RelativePosition.AHEAD && driver.speedKmh <= 25.0
                val carColor = when {
                    driver.laneOffset == LaneOffset.OPPOSITE_TRAFFIC || driver.isSpeeding -> Color(0xFFEF4444)
                    isSlowTraffic -> Color(0xFFF59E0B)
                    driver.relativePosition == RelativePosition.AHEAD -> Color(0xFF0EA5E9)
                    driver.relativePosition == RelativePosition.BEHIND -> Color(0xFFF43F5E)
                    else -> Color(0xFF10B981)
                }

                MarkerComposable(
                    keys = arrayOf<Any>(
                        driver.id,
                        driver.latitude,
                        driver.longitude,
                        driver.speedKmh.toInt(),
                        driver.heading.toInt(),
                        driver.distanceMeters.toInt()
                    ),
                    state = rememberUpdatedMarkerState(position = LatLng(driver.latitude, driver.longitude)),
                    onClick = {
                        onNearbyDriverClick(driver)
                        true
                    }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .graphicsLayer { rotationZ = driver.heading.toFloat() },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = Offset(cx - 8.dp.toPx(), cy - 13.dp.toPx()),
                                    size = Size(16.dp.toPx(), 26.dp.toPx()),
                                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                                )
                                drawRoundRect(
                                    color = carColor,
                                    topLeft = Offset(cx - 6.5.dp.toPx(), cy - 11.dp.toPx()),
                                    size = Size(13.dp.toPx(), 22.dp.toPx()),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                                drawRoundRect(
                                    color = Color(0xFF0F172A),
                                    topLeft = Offset(cx - 4.5.dp.toPx(), cy - 7.dp.toPx()),
                                    size = Size(9.dp.toPx(), 5.dp.toPx()),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0F172A).copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, carColor),
                            shadowElevation = 4.dp,
                            modifier = Modifier.padding(top = 1.dp)
                        ) {
                            Text(
                                text = "${driver.speedKmh.toInt()} km/h • ${driver.formattedDistance}" +
                                    if (isSlowTraffic) " SLOW" else "",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Moving App User Car Marker with Live km/h Badge
            if (userLocation != null) {
                val userMoving = isDeviceMoving || currentSpeedKmh >= 3
                val userAccent = if (userMoving) Color(0xFF10B981) else Color(0xFF0284C7)
                MarkerComposable(
                    keys = arrayOf<Any>(
                        userLocation.first,
                        userLocation.second,
                        currentSpeedKmh,
                        vehicleHeading.toInt(),
                        userMoving
                    ),
                    state = rememberUpdatedMarkerState(position = LatLng(userLocation.first, userLocation.second))
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .graphicsLayer { rotationZ = vehicleHeading.toFloat() },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = Offset(cx - 9.dp.toPx(), cy - 14.dp.toPx()),
                                    size = Size(18.dp.toPx(), 28.dp.toPx()),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                                drawRoundRect(
                                    color = Color(0xFF0284C7),
                                    topLeft = Offset(cx - 7.5.dp.toPx(), cy - 12.5.dp.toPx()),
                                    size = Size(15.dp.toPx(), 25.dp.toPx()),
                                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                                )
                                drawRoundRect(
                                    color = Color(0xFFE0F2FE),
                                    topLeft = Offset(cx - 5.5.dp.toPx(), cy - 8.dp.toPx()),
                                    size = Size(11.dp.toPx(), 6.dp.toPx()),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                                val nose = Path().apply {
                                    moveTo(cx, cy - 16.dp.toPx())
                                    lineTo(cx + 4.dp.toPx(), cy - 12.dp.toPx())
                                    lineTo(cx - 4.dp.toPx(), cy - 12.dp.toPx())
                                    close()
                                }
                                drawPath(nose, color = userAccent)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0F172A).copy(alpha = 0.94f),
                            border = BorderStroke(1.2.dp, userAccent),
                            shadowElevation = 4.dp,
                            modifier = Modifier.padding(top = 1.dp)
                        ) {
                            Text(
                                text = "$currentSpeedKmh km/h",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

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
                            Text(
                                text = activeRouteTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${waypoints.size} stops • Google Maps Compose",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clickable { onFitRouteClick() }
                            .minimumInteractiveComponentSize()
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

private fun hasAnyLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
}
