package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.SampleScenicData
import com.example.data.model.RoadTripItinerary
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import com.example.ui.components.MapLayerType
import com.example.data.local.CachedItineraryWithCoordinates
import com.example.data.local.CachedMapRegionEntity
import com.example.data.local.CustomMarkerIcon
import com.example.data.local.FavoriteSpotEntity
import com.example.data.model.RoadColleague
import com.example.ui.components.ColleagueCallOverlay
import com.example.ui.components.GeminiLiveConversationSheet
import com.example.ui.components.OfflineRegionCard
import com.example.ui.components.OfflineStorageBanner
import com.example.ui.components.RegionDownloadProgress
import com.example.ui.components.RoadRadioSheet
import com.example.ui.components.RouteProgressOverlay
import com.example.ui.components.SosContactsAndIncidentsDialog
import com.example.ui.components.TripOfflineActionButton
import com.example.ui.components.TripOfflineBadge
import com.example.ui.dialogs.AddItineraryDialog
import com.example.ui.dialogs.AddPinDialog
import com.example.ui.dialogs.ExportRouteDialog
import com.example.ui.dialogs.JoinTripDialog
import com.example.ui.dialogs.OfflineRegionDialog
import com.example.ui.dialogs.ReportHazardDialog
import com.example.ui.dialogs.SaveFavoriteSpotDialog
import com.example.ui.theme.ForestGreenPrimary
import com.example.ui.viewmodel.TrailViewModel
import com.example.util.LiveConnectionState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: TrailViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allPins by viewModel.allPins.collectAsStateWithLifecycle()
    val userPins by viewModel.userPins.collectAsStateWithLifecycle()
    val localFavorites by viewModel.localFavorites.collectAsStateWithLifecycle()
    val allItineraries by viewModel.allItineraries.collectAsStateWithLifecycle()
    val companionLocations by viewModel.companionLocations.collectAsStateWithLifecycle()
    val cachedItineraries by viewModel.cachedItinerariesWithCoords.collectAsStateWithLifecycle()
    val cachedRegions by viewModel.cachedRegions.collectAsStateWithLifecycle()
    val regionDownloadProgress by viewModel.regionDownloadProgress.collectAsStateWithLifecycle()
    val cachedTileCount by viewModel.cachedTileCount.collectAsStateWithLifecycle()
    val cachedTileBytes by viewModel.cachedTileBytes.collectAsStateWithLifecycle()
    val liveVoiceState by viewModel.liveVoiceState.collectAsStateWithLifecycle()
    val emergencyContacts by viewModel.emergencyContacts.collectAsStateWithLifecycle()
    val sosIncidents by viewModel.sosIncidents.collectAsStateWithLifecycle()
    val playingIncidentId by viewModel.playingIncidentId.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val useGoogleMapsSdk = uiState.useGoogleMapsSdk
    var showLayerMenu by remember { mutableStateOf(false) }
    var showAddPinDialog by remember { mutableStateOf(false) }
    var showSaveFavoriteDialog by remember { mutableStateOf(false) }
    var showAddTripDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showJoinTripDialog by remember { mutableStateOf(false) }
    var showReportHazardDialog by remember { mutableStateOf(false) }
    var showGeminiLiveSheet by remember { mutableStateOf(false) }
    var showOfflineRegionDialog by remember { mutableStateOf(false) }
    var showSosContactsDialog by remember { mutableStateOf(false) }
    var showRoadRadioSheet by remember { mutableStateOf(false) }
    var radioSheetInitialTab by remember { mutableIntStateOf(0) }
    var isRouteProgressExpanded by remember { mutableStateOf(true) }

    var pendingCallActionAfterMic by remember { mutableStateOf<(() -> Unit)?>(null) }
    val callMicPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            pendingCallActionAfterMic?.invoke()
        } else {
            Toast.makeText(context, "Microphone permission required to talk on colleague call", Toast.LENGTH_SHORT).show()
        }
        pendingCallActionAfterMic = null
    }

    fun runWithMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingCallActionAfterMic = action
            callMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.toggleVoiceListening()
        } else {
            Toast.makeText(context, "Microphone permission needed for hands-free voice control", Toast.LENGTH_SHORT).show()
        }
    }

    val handsFreePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted) {
            viewModel.toggleHandsFreeDrivingService()
        } else {
            Toast.makeText(context, "Microphone permission needed for hands-free driving voice service", Toast.LENGTH_SHORT).show()
        }
    }

    var addPinLat by remember { mutableStateOf(uiState.centerLat) }
    var addPinLng by remember { mutableStateOf(uiState.centerLng) }

    // Display snackbar message from ViewModel
    LaunchedEffect(uiState.message) {
        uiState.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    // Open export dialog when triggered by AI Voice
    LaunchedEffect(uiState.triggerExportGpxRequested) {
        if (uiState.triggerExportGpxRequested) {
            showExportDialog = true
            viewModel.clearExportGpxRequest()
        }
    }

    // Sync navigation tab from ViewModel (e.g. voice command "open radar")
    LaunchedEffect(uiState.selectedNavigationTab) {
        if (selectedTab != uiState.selectedNavigationTab) {
            selectedTab = uiState.selectedNavigationTab
        }
    }

    // Secondary back press handling
    BackHandler(enabled = selectedTab != 0 || uiState.selectedPin != null) {
        if (uiState.selectedPin != null) {
            viewModel.selectPin(null)
        } else {
            selectedTab = 0
            viewModel.setSelectedNavigationTab(0)
        }
    }

    val categories = listOf("All", "Scenic View", "Campsite", "Food & Cafe", "Hiking Trail", "Historic", "Fuel & Rest")

    val filteredPins = remember(allPins, uiState.filterCategory) {
        if (uiState.filterCategory == "All") allPins
        else allPins.filter { it.category == uiState.filterCategory }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_trailpin_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = androidx.compose.ui.res.stringResource(R.string.app_name),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    // Driver Radar & Convoy Cockpit Toggle
                    IconButton(
                        onClick = {
                            val next = if (selectedTab == 1) 0 else 1
                            selectedTab = next
                            viewModel.setSelectedNavigationTab(next)
                        },
                        modifier = Modifier.testTag("top_radar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = "Radar & Convoy",
                            tint = if (selectedTab == 1) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Driver Co-Pilot HUD Toggle
                    IconButton(
                        onClick = { viewModel.toggleCoPilotMode() },
                        modifier = Modifier.testTag("toggle_copilot_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = "Driver Co-Pilot Mode",
                            tint = if (uiState.isCoPilotActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Gemini 3.8 Live Real-Time Voice Conversation
                    val isLiveConnected = liveVoiceState.connectionState is LiveConnectionState.Connected
                    IconButton(
                        onClick = { showGeminiLiveSheet = true },
                        modifier = Modifier.testTag("open_gemini_live_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Gemini Live Voice Conversation",
                            tint = if (isLiveConnected) Color(0xFF10B981) else Color(0xFF0EA5E9)
                        )
                    }

                    // Voice Mic Hands-Free Control
                    IconButton(
                        onClick = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        modifier = Modifier.testTag("top_voice_mic_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Control",
                            tint = if (uiState.isListeningForVoice) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
                        )
                    }

                    // Map Layer Selector
                    Box {
                        IconButton(
                            onClick = { showLayerMenu = true },
                            modifier = Modifier.testTag("layer_menu_button")
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = "Map Layers")
                        }
                        DropdownMenu(
                            expanded = showLayerMenu,
                            onDismissRequest = { showLayerMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (useGoogleMapsSdk) "🗺️ Google Maps SDK (Active)" else "🗺️ Switch to Google Maps SDK",
                                        fontWeight = if (useGoogleMapsSdk) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    viewModel.setUseGoogleMapsSdk(true)
                                    showLayerMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (!useGoogleMapsSdk) "🌐 Offline OSM Tiles (Active)" else "🌐 Switch to Offline OSM Tiles",
                                        fontWeight = if (!useGoogleMapsSdk) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    viewModel.setUseGoogleMapsSdk(false)
                                    showLayerMenu = false
                                }
                            )
                            MapLayerType.values().forEach { layer ->
                                DropdownMenuItem(
                                    text = { Text("Style: ${layer.label}") },
                                    onClick = {
                                        viewModel.setMapLayer(layer)
                                        showLayerMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Sign out
                    IconButton(
                        onClick = {
                            performSignOut(context, credentialManager, onSignOut, coroutineScope)
                        },
                        modifier = Modifier.testTag("signout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign Out")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = {
                        selectedTab = 0
                        viewModel.setSelectedNavigationTab(0)
                    },
                    icon = { Icon(Icons.Default.Map, contentDescription = "Map") },
                    label = { Text("Map") },
                    modifier = Modifier.testTag("tab_map")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.setSelectedNavigationTab(1)
                    },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.nearbyDrivers.isNotEmpty()) {
                                    Badge(containerColor = Color(0xFF0EA5E9)) { Text("${uiState.nearbyDrivers.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = "Radar")
                        }
                    },
                    label = { Text("Radar") },
                    modifier = Modifier.testTag("tab_radar")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        selectedTab = 2
                        viewModel.setSelectedNavigationTab(2)
                    },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (allPins.isNotEmpty()) {
                                    Badge { Text("${allPins.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.PinDrop, contentDescription = "Pins")
                        }
                    },
                    label = { Text("Pins") },
                    modifier = Modifier.testTag("tab_pins")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = {
                        selectedTab = 3
                        viewModel.setSelectedNavigationTab(3)
                    },
                    icon = { Icon(Icons.Default.Route, contentDescription = "Road Trips") },
                    label = { Text("Trips") },
                    modifier = Modifier.testTag("tab_trips")
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = {
                        selectedTab = 4
                        viewModel.setSelectedNavigationTab(4)
                    },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (companionLocations.isNotEmpty()) {
                                    Badge { Text("${companionLocations.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Group, contentDescription = "Friends")
                        }
                    },
                    label = { Text("Friends") },
                    modifier = Modifier.testTag("tab_friends")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> {
                    // TAB 0: GOOGLE MAPS COMPOSE INTERACTIVE MAP
                    MainMapScreen(
                        uiState = uiState,
                        filteredPins = filteredPins,
                        favoriteSpots = localFavorites,
                        companionLocations = companionLocations,
                        cachedRegions = cachedRegions,
                        regionDownloadProgress = regionDownloadProgress,
                        categories = categories,
                        useGoogleMapsSdk = useGoogleMapsSdk,
                        onToggleMapEngine = { viewModel.setUseGoogleMapsSdk(!useGoogleMapsSdk) },
                        onOpenCacheRegionDialog = { showOfflineRegionDialog = true },
                        onSelectCategory = { viewModel.setFilterCategory(it) },
                        onFlyTo = { lat, lng, zoom -> viewModel.flyTo(lat, lng, zoom) },
                        onPanZoom = { dx, dy, zoomFactor -> viewModel.onPanZoom(dx, dy, zoomFactor) },
                        onMapTap = { lat, lng ->
                            addPinLat = lat
                            addPinLng = lng
                            showSaveFavoriteDialog = true
                        },
                        onPinClick = { viewModel.selectPin(it) },
                        onFavoriteSpotClick = { viewModel.selectFavoriteSpot(it) },
                        onWaypointClick = { viewModel.selectWaypoint(it) },
                        onPinCurrentLocation = { lat, lng ->
                            viewModel.pinCurrentUserLocation(lat, lng)
                        },
                        onUserLocationResolved = { lat, lng, center, speedMps, hasSpeed, bearing, hasBearing ->
                            viewModel.updateUserLocation(lat, lng, center, speedMps, hasSpeed, bearing, hasBearing)
                        },
                        onSelectMapLayer = { layer -> viewModel.setMapLayer(layer) },
                        onHazardSignClick = { hazard -> viewModel.onHazardSignTapped(hazard) },
                        onScanRouteSigns = { viewModel.identifyAllRoadSignsOnRouteWithAi() },
                        onOpenGeminiLive = { showGeminiLiveSheet = true },
                        onClearAiFeedback = { viewModel.clearAiFeedback() },
                        onOpenAddPinDialog = { lat, lng ->
                            addPinLat = lat
                            addPinLng = lng
                            showAddPinDialog = true
                        },
                        onOpenFavoriteDialog = { lat, lng ->
                            addPinLat = lat
                            addPinLng = lng
                            showSaveFavoriteDialog = true
                        },
                        onOpenHazardDialog = { lat, lng ->
                            addPinLat = lat
                            addPinLng = lng
                            showReportHazardDialog = true
                        },
                        onToggleCoPilot = { viewModel.toggleCoPilotMode() },
                        onToggleDriveSimulator = { viewModel.toggleDriveSimulator() },
                        onToggleOvertakingGuard = { viewModel.toggleOvertakingGuard() },
                        onSpeakOvertakeCheck = { viewModel.speakOvertakingSafetyCheck() },
                        onNearbyDriverClick = { driver -> viewModel.speakNearbyDriverTelemetry(driver) },
                        onToggleVoiceListening = {
                            if (uiState.isHandsFreeServiceActive || uiState.isListeningForVoice) {
                                viewModel.toggleVoiceListening()
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onToggleHandsFreeService = {
                            if (uiState.isHandsFreeServiceActive) {
                                viewModel.stopHandsFreeDrivingService()
                            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                handsFreePermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.RECORD_AUDIO,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                )
                            } else {
                                handsFreePermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            }
                        },
                        onStopHandsFreeService = {
                            viewModel.stopHandsFreeDrivingService()
                        },
                        onToggleVoiceMute = { viewModel.toggleVoiceMute() },
                        onSelectVoiceLanguage = { lang -> viewModel.setVoiceLanguage(lang) },
                        onQuickVoiceCommand = { cmd ->
                            viewModel.processHandsFreeVoiceText(cmd)
                        },
                        onExportRouteClick = { showExportDialog = true },
                        onAddPinToTrip = { pin ->
                            viewModel.addWaypointToActiveItinerary(
                                name = pin.title,
                                category = pin.category,
                                lat = pin.latitude,
                                lng = pin.longitude,
                                notes = pin.description
                            )
                            Toast.makeText(context, "Added '${pin.title}' to route!", Toast.LENGTH_SHORT).show()
                        },
                        onDeletePin = { pinId -> viewModel.deletePin(pinId) },
                        onAddFavoriteToTrip = { spot ->
                            viewModel.addWaypointToActiveItinerary(
                                name = spot.title,
                                category = spot.category,
                                lat = spot.latitude,
                                lng = spot.longitude,
                                notes = spot.notes
                            )
                            Toast.makeText(context, "Added '${spot.title}' to route!", Toast.LENGTH_SHORT).show()
                        },
                        onDeleteFavorite = { spotId -> viewModel.deleteFavoriteSpot(spotId) },
                        emergencyContacts = emergencyContacts,
                        sosIncidents = sosIncidents,
                        onTriggerSos = { viewModel.triggerSosEmergency() },
                        onStopSos = { viewModel.stopSosEmergency() },
                        onOpenSosContacts = { showSosContactsDialog = true },
                        onSendSosSms = {
                            try {
                                context.startActivity(viewModel.buildCurrentSosSmsIntent())
                            } catch (_: Exception) {
                                Toast.makeText(context, "No SMS app available; try Share Link", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onShareSosLocation = {
                            try {
                                context.startActivity(viewModel.buildCurrentSosShareIntent())
                            } catch (_: Exception) {
                                Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenRoadRadio = {
                            viewModel.clearUnreadRadioCount()
                            radioSheetInitialTab = 0
                            showRoadRadioSheet = true
                        },
                        isRouteProgressExpanded = isRouteProgressExpanded,
                        onToggleRouteProgressExpanded = { isRouteProgressExpanded = !isRouteProgressExpanded }
                    )
                }

                1 -> {
                    // TAB 1: DRIVER RADAR & CONVOY CONFERENCE CALL
                    DriverRadarDashboard(
                        userSpeedKmh = uiState.currentSpeedKmh.toDouble(),
                        roadSpeedLimitKmh = uiState.activeSpeedLimitKmh,
                        nearbyDrivers = uiState.nearbyDrivers,
                        overtakingAssessment = uiState.overtakingAssessment,
                        isDriveSimulatorActive = uiState.isDriveSimulatorActive,
                        onSpeakOvertakeCheck = { viewModel.speakOvertakingSafetyCheck() },
                        selectedRadarRadiusMeters = uiState.radarRadiusMeters,
                        onRadiusSelected = { viewModel.setRadarRadius(it) },
                        isBroadcastingTelemetry = uiState.isBroadcastingTelemetry,
                        onToggleBroadcastTelemetry = { viewModel.toggleBroadcastTelemetry(it) },
                        activeChannel = uiState.activeChannel,
                        availableChannels = uiState.availableChannels,
                        onSelectChannel = { viewModel.selectConferenceChannel(it) },
                        isTalking = uiState.isConferenceTalking,
                        onToggleTalking = { viewModel.toggleConferenceTalking() },
                        isMuted = uiState.isConferenceMuted,
                        onToggleMute = { viewModel.toggleConferenceMute() },
                        recentTransmissions = uiState.recentTransmissions,
                        onSendQuickDispatch = { viewModel.sendQuickDispatch(it) },
                        playingClipId = uiState.playingRadioClipId,
                        onPlayTransmission = { viewModel.togglePlayRadioTransmission(it) },
                        onOpenFullRadioSheet = {
                            viewModel.clearUnreadRadioCount()
                            radioSheetInitialTab = 1
                            showRoadRadioSheet = true
                        },
                        onCallDriver = { driver ->
                            val target = uiState.roadColleagues.firstOrNull { it.userId == driver.id }
                                ?: RoadColleague(
                                    id = "app_${driver.id}",
                                    userId = driver.id,
                                    name = driver.driverName,
                                    vehicleName = driver.vehicleName,
                                    distanceLabel = driver.formattedDistance,
                                    isLiveAppUser = true,
                                    isOnlineOnRadio = !driver.isMuted,
                                    channelId = driver.channelId,
                                    speedKmh = driver.speedKmh.toInt()
                                )
                            viewModel.startColleagueCall(target)
                        }
                    )
                }

                2 -> {
                    // TAB 2: PINS & ROOM FAVORITES LIST
                    PinsListScreen(
                        pins = allPins,
                        favoriteSpots = localFavorites,
                        onPinSelected = { pin ->
                            viewModel.selectPin(pin)
                            selectedTab = 0
                            viewModel.setSelectedNavigationTab(0)
                        },
                        onFavoriteSelected = { spot ->
                            viewModel.selectFavoriteSpot(spot)
                            selectedTab = 0
                            viewModel.setSelectedNavigationTab(0)
                        },
                        onAddPinClicked = {
                            addPinLat = uiState.centerLat
                            addPinLng = uiState.centerLng
                            showAddPinDialog = true
                        },
                        onAddFavoriteClicked = {
                            addPinLat = uiState.centerLat
                            addPinLng = uiState.centerLng
                            showSaveFavoriteDialog = true
                        },
                        onDeletePin = { pin ->
                            viewModel.deletePin(pin.id)
                        },
                        onDeleteFavorite = { spot ->
                            viewModel.deleteFavoriteSpot(spot.id)
                        }
                    )
                }

                3 -> {
                    // TAB 3: ROAD TRIPS LIST
                    TripsListScreen(
                        itineraries = allItineraries,
                        activeItinerary = uiState.activeItinerary,
                        cachedItineraries = cachedItineraries,
                        cachedRegions = cachedRegions,
                        regionDownloadProgress = regionDownloadProgress,
                        cachedTileCount = cachedTileCount,
                        cachedTileBytes = cachedTileBytes,
                        isOnline = uiState.isOnline,
                        cachingItineraryId = uiState.cachingItineraryId,
                        onTripSelected = { trip ->
                            viewModel.selectItinerary(trip)
                            selectedTab = 0
                            viewModel.setSelectedNavigationTab(0)
                        },
                        onExportTrip = { trip ->
                            viewModel.selectItinerary(trip)
                            showExportDialog = true
                        },
                        onCacheTripOffline = { trip ->
                            viewModel.cacheItineraryOffline(trip)
                        },
                        onRemoveOfflineTrip = { tripId ->
                            viewModel.removeOfflineItinerary(tripId)
                        },
                        onCacheNewRegion = { showOfflineRegionDialog = true },
                        onOpenRegionOnMap = { region ->
                            viewModel.openCachedRegionOnMap(region)
                            selectedTab = 0
                        },
                        onRefreshRegion = { region ->
                            viewModel.refreshCachedRegion(region)
                        },
                        onDeleteRegion = { region ->
                            viewModel.deleteCachedRegion(region.id)
                        },
                        onClearTileCache = {
                            viewModel.clearOfflineTileCache()
                        },
                        onCreateTripClicked = {
                            showAddTripDialog = true
                        },
                        onJoinTripClicked = {
                            showJoinTripDialog = true
                        }
                    )
                }

                4 -> {
                    // TAB 4: LIVE FRIENDS & COMPANION SYNC
                    FriendsScreen(
                        activeItinerary = uiState.activeItinerary,
                        companionLocations = companionLocations,
                        onJoinTripClicked = {
                            showJoinTripDialog = true
                        },
                        onBroadcastLocation = { lat, lng ->
                            viewModel.updateLiveBeacon(lat, lng)
                            Toast.makeText(context, "Live location shared with companions", Toast.LENGTH_SHORT).show()
                        },
                        onCallCompanion = { comp ->
                            viewModel.startColleagueCall(
                                RoadColleague(
                                    id = "app_${comp.userId}",
                                    userId = comp.userId,
                                    name = comp.userName.ifBlank { "Road Colleague" },
                                    vehicleName = comp.vehicleName.ifBlank { "Companion Vehicle" },
                                    distanceLabel = "Trip Companion",
                                    isLiveAppUser = true,
                                    isOnlineOnRadio = !comp.isMuted,
                                    channelId = comp.channelId
                                )
                            )
                        },
                        onOpenRoadRadio = {
                            viewModel.clearUnreadRadioCount()
                            radioSheetInitialTab = 1
                            showRoadRadioSheet = true
                        }
                    )
                }
            }

            // Persistent Incoming / Active Colleague Road Call Banner across all tabs
            AnimatedVisibility(
                visible = uiState.activeRoadCall != null && !uiState.activeRoadCall!!.isTerminated(),
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val activeCall = uiState.activeRoadCall
                val myUid = Firebase.auth.currentUser?.uid
                if (activeCall != null && myUid != null) {
                    ColleagueCallOverlay(
                        call = activeCall,
                        currentUid = myUid,
                        durationSeconds = uiState.callDurationSeconds,
                        isTalkActive = uiState.isCallTalkActive,
                        isContinuousMic = uiState.isContinuousCallMic,
                        isSpeakerphoneOn = uiState.isSpeakerphoneOn,
                        audioAmplitude = uiState.radioAmplitude,
                        onAccept = { viewModel.acceptIncomingCall() },
                        onDecline = { viewModel.declineIncomingCall() },
                        onEndCall = { viewModel.endActiveCall() },
                        onToggleMute = { viewModel.toggleCallMute() },
                        onToggleSpeakerphone = { viewModel.toggleSpeakerphone() },
                        onToggleTalkTurn = { runWithMicPermission { viewModel.toggleCallTalkTurn() } },
                        onToggleContinuousMic = { runWithMicPermission { viewModel.toggleContinuousCallMic() } }
                    )
                }
            }

            // Persistent travel progress overlay visible when navigating other tabs
            AnimatedVisibility(
                visible = selectedTab != 0 && uiState.routeTravelProgress != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                uiState.routeTravelProgress?.let { travelProgress ->
                    RouteProgressOverlay(
                        progress = travelProgress,
                        isExpanded = isRouteProgressExpanded,
                        isDriveSimulatorActive = uiState.isDriveSimulatorActive,
                        showOpenMapButton = true,
                        onToggleExpanded = { isRouteProgressExpanded = !isRouteProgressExpanded },
                        onExportRouteClick = { showExportDialog = true },
                        onOpenMapClick = {
                            selectedTab = 0
                            viewModel.setSelectedNavigationTab(0)
                        }
                    )
                }
            }
        }
    }

    // --- MODAL DIALOGS ---

    if (showAddPinDialog) {
        AddPinDialog(
            initialLat = addPinLat,
            initialLng = addPinLng,
            onDismiss = { showAddPinDialog = false },
            onConfirm = { title, category, description, lat, lng, rating, tags, shared ->
                viewModel.createNewPin(title, category, description, lat, lng, rating, tags, shared)
                showAddPinDialog = false
            }
        )
    }

    if (showAddTripDialog) {
        AddItineraryDialog(
            initialPins = allPins,
            onDismiss = { showAddTripDialog = false },
            onConfirm = { title, description, startDate, endDate, waypoints ->
                viewModel.createNewItinerary(title, description, startDate, endDate, waypoints)
                showAddTripDialog = false
                selectedTab = 0
            }
        )
    }

    val exportTargetItinerary = uiState.activeItinerary ?: cachedItineraries.firstOrNull()?.toRoadTripItinerary()
    if (showExportDialog && exportTargetItinerary != null) {
        val localPointCount = cachedItineraries
            .firstOrNull { it.itinerary.id == exportTargetItinerary.id }
            ?.coordinates
            ?.size
            ?: exportTargetItinerary.getTypedWaypoints().size
        ExportRouteDialog(
            itinerary = exportTargetItinerary,
            pins = allPins.take(5),
            localCachedPointsCount = localPointCount,
            onExportFromLocalDb = { format, saveToDownloads ->
                viewModel.exportRouteFromLocalDb(
                    format = format,
                    saveToDownloads = saveToDownloads
                ) { result ->
                    result.onSuccess { exported ->
                        if (saveToDownloads) {
                            Toast.makeText(
                                context,
                                "Saved ${exported.fileName} (${exported.pointCount} points)",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            viewModel.shareExportedRouteFile(exported)
                        }
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Export failed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showJoinTripDialog) {
        JoinTripDialog(
            onDismiss = { showJoinTripDialog = false },
            onJoin = { code ->
                viewModel.joinTripByShareCode(code) { success, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    if (success) {
                        showJoinTripDialog = false
                        selectedTab = 0
                    }
                }
            }
        )
    }

    if (showReportHazardDialog) {
        ReportHazardDialog(
            initialLat = addPinLat,
            initialLng = addPinLng,
            onDismiss = { showReportHazardDialog = false },
            onConfirm = { type, speedLimit, title ->
                viewModel.reportRoadHazard(type, speedLimit, addPinLat, addPinLng, title)
                showReportHazardDialog = false
            }
        )
    }

    if (showSaveFavoriteDialog) {
        SaveFavoriteSpotDialog(
            latitude = addPinLat,
            longitude = addPinLng,
            onDismiss = { showSaveFavoriteDialog = false },
            onConfirm = { title, notes, category, icon, colorHex ->
                viewModel.saveFavoriteSpot(title, notes, category, addPinLat, addPinLng, icon, colorHex)
                showSaveFavoriteDialog = false
            }
        )
    }

    if (showGeminiLiveSheet) {
        GeminiLiveConversationSheet(
            liveState = liveVoiceState,
            onDismiss = { showGeminiLiveSheet = false },
            onStartConversation = { viewModel.startGeminiLiveConversation() },
            onStopConversation = { viewModel.stopGeminiLiveConversation() },
            onSendTextPrompt = { prompt -> viewModel.sendGeminiLiveTextPrompt(prompt) },
            onSelectVoice = { voice -> viewModel.selectGeminiLiveVoice(voice) },
            onToggleInterruptions = { enabled -> viewModel.toggleGeminiLiveInterruptions(enabled) },
            onClearTranscript = { viewModel.clearGeminiLiveTranscript() }
        )
    }

    if (showOfflineRegionDialog) {
        OfflineRegionDialog(
            initialCenterLat = uiState.centerLat,
            initialCenterLng = uiState.centerLng,
            userLocation = uiState.userLocation,
            initialLayer = uiState.mapLayer,
            onDismiss = { showOfflineRegionDialog = false },
            onConfirmDownload = { name, lat, lng, radiusKm, minZoom, maxZoom, layer ->
                viewModel.cacheMapRegion(
                    name = name,
                    centerLat = lat,
                    centerLng = lng,
                    radiusKm = radiusKm,
                    minZoom = minZoom,
                    maxZoom = maxZoom,
                    layer = layer
                )
                showOfflineRegionDialog = false
            }
        )
    }

    if (showSosContactsDialog) {
        SosContactsAndIncidentsDialog(
            contacts = emergencyContacts,
            incidents = sosIncidents,
            playingIncidentId = playingIncidentId,
            onAddContact = { name, phone, relation, isPrimary ->
                viewModel.addEmergencyContact(name, phone, relation, isPrimary)
            },
            onTogglePrimaryContact = { contact ->
                viewModel.togglePrimaryEmergencyContact(contact)
            },
            onDeleteContact = { contact ->
                viewModel.deleteEmergencyContact(contact)
            },
            onTogglePlayAudio = { incident ->
                viewModel.togglePlayIncidentAudio(incident)
            },
            onShareIncident = { incident ->
                try {
                    context.startActivity(viewModel.buildCurrentSosShareIntent(incident))
                } catch (_: Exception) {
                    Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
                }
            },
            onDeleteIncident = { incident ->
                viewModel.deleteSosIncident(incident)
            },
            onDismiss = { showSosContactsDialog = false }
        )
    }

    if (showRoadRadioSheet) {
        RoadRadioSheet(
            activeChannel = uiState.activeChannel,
            availableChannels = uiState.availableChannels,
            isTalking = uiState.isConferenceTalking,
            isMuted = uiState.isConferenceMuted,
            radioAmplitude = uiState.radioAmplitude,
            radioRecordingDurationMs = uiState.radioRecordingDurationMs,
            playingClipId = uiState.playingRadioClipId,
            radioProximityOnly = uiState.radioProximityOnly,
            radarRadiusMeters = uiState.radarRadiusMeters,
            recentTransmissions = uiState.recentTransmissions,
            colleagues = uiState.roadColleagues,
            activeCall = uiState.activeRoadCall,
            onSelectChannel = { viewModel.selectConferenceChannel(it) },
            onToggleTalking = { viewModel.toggleConferenceTalking() },
            onToggleMute = { viewModel.toggleConferenceMute() },
            onToggleProximityOnly = { viewModel.toggleRadioProximityOnly() },
            onSendQuickDispatch = { viewModel.sendQuickDispatch(it) },
            onSendCustomMessage = { msg -> viewModel.sendCustomRadioMessage(msg) },
            onPlayRadioTransmission = { tx -> viewModel.togglePlayRadioTransmission(tx) },
            onCallColleagueInApp = { colleague ->
                viewModel.startColleagueCall(colleague)
                showRoadRadioSheet = false
            },
            onDialPhoneNumber = { phone ->
                try {
                    context.startActivity(viewModel.buildDialPhoneIntent(phone))
                } catch (_: Exception) {
                    Toast.makeText(context, "No phone dialer app available", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showRoadRadioSheet = false },
            initialTab = radioSheetInitialTab
        )
    }
}


@Composable
private fun PinsListScreen(
    pins: List<TravelPin>,
    favoriteSpots: List<FavoriteSpotEntity>,
    onPinSelected: (TravelPin) -> Unit,
    onFavoriteSelected: (FavoriteSpotEntity) -> Unit,
    onAddPinClicked: () -> Unit,
    onAddFavoriteClicked: () -> Unit,
    onDeletePin: (TravelPin) -> Unit,
    onDeleteFavorite: (FavoriteSpotEntity) -> Unit
) {
    val currentUid = Firebase.auth.currentUser?.uid
    var viewSubTab by remember { mutableIntStateOf(0) } // 0: Room Favorites, 1: Cloud Pins

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Saved Spots & Pins", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "${favoriteSpots.size} Room favorites • ${pins.size} cloud pins",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onAddFavoriteClicked,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    modifier = Modifier.testTag("add_favorite_button")
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save Favorite", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onAddPinClicked,
                    modifier = Modifier.testTag("add_pin_list_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pin Spot", fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Sub-Tab Switcher between Room Local DB and Cloud Pins
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = viewSubTab == 0,
                onClick = { viewSubTab = 0 },
                label = { Text("Room SQLite Favorites (${favoriteSpots.size})", fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Text("⭐") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = viewSubTab == 1,
                onClick = { viewSubTab = 1 },
                label = { Text("Cloud Shared (${pins.size})", fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(Icons.Default.PinDrop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (viewSubTab == 0) {
            // ROOM OFFLINE FAVORITES LIST
            if (favoriteSpots.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = "⭐", fontSize = 36.sp)
                        Text(
                            text = "No Room Favorite Spots Saved Yet",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Tap anywhere on the live map to drop a pin, choose a custom icon and color, and save coordinates directly into your on-device Room SQLite database.",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Button(
                            onClick = onAddFavoriteClicked,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                        ) {
                            Text("Drop Favorite Spot Pin")
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(favoriteSpots) { spot ->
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

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFavoriteSelected(spot) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = spotColor,
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = iconEnum.emoji, fontSize = 20.sp)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(spot.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFF0284C7).copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = "ROOM DB",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF0284C7),
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${iconEnum.label} • ${String.format("%.4f", spot.latitude)}, ${String.format("%.4f", spot.longitude)}",
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                        if (spot.notes.isNotBlank()) {
                                            Text(
                                                text = spot.notes,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                IconButton(onClick = { onDeleteFavorite(spot) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete from Room",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // CLOUD SHARED PINS LIST
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(pins) { pin ->
                    val isOwner = pin.userId.isNotBlank() && pin.userId == currentUid
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPinSelected(pin) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.PinDrop, contentDescription = null, tint = ForestGreenPrimary)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(pin.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text("${pin.category} • ${String.format("%.3f", pin.latitude)}, ${String.format("%.3f", pin.longitude)}", fontSize = 12.sp, color = Color.Gray)
                                    if (pin.tags.isNotEmpty()) {
                                        Text(pin.tags.joinToString(" • ") { "#$it" }, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${pin.rating} ★", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFF59E0B))
                                if (isOwner) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(onClick = { onDeletePin(pin) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Gray, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripsListScreen(
    itineraries: List<RoadTripItinerary>,
    activeItinerary: RoadTripItinerary?,
    cachedItineraries: List<CachedItineraryWithCoordinates>,
    cachedRegions: List<CachedMapRegionEntity>,
    regionDownloadProgress: RegionDownloadProgress?,
    cachedTileCount: Int,
    cachedTileBytes: Long,
    isOnline: Boolean,
    cachingItineraryId: String?,
    onTripSelected: (RoadTripItinerary) -> Unit,
    onExportTrip: (RoadTripItinerary) -> Unit,
    onCacheTripOffline: (RoadTripItinerary) -> Unit,
    onRemoveOfflineTrip: (String) -> Unit,
    onCacheNewRegion: () -> Unit,
    onOpenRegionOnMap: (CachedMapRegionEntity) -> Unit,
    onRefreshRegion: (CachedMapRegionEntity) -> Unit,
    onDeleteRegion: (CachedMapRegionEntity) -> Unit,
    onClearTileCache: () -> Unit,
    onCreateTripClicked: () -> Unit,
    onJoinTripClicked: () -> Unit
) {
    val context = LocalContext.current
    val cachedById = remember(cachedItineraries) {
        cachedItineraries.associateBy { it.itinerary.id }
    }
    val totalCachedCoords = remember(cachedItineraries) {
        cachedItineraries.sumOf { it.coordinates.size }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Trips & Offline Maps", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Cache map regions, routes & GPX for offline safety", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onJoinTripClicked) {
                    Text("Join Code", fontSize = 12.sp)
                }
                Button(onClick = onCreateTripClicked) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Trip", fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OfflineStorageBanner(
            cachedTripsCount = cachedItineraries.size,
            totalRouteCoordsCount = totalCachedCoords,
            cachedRegionsCount = cachedRegions.size,
            cachedTileCount = cachedTileCount,
            cachedTileBytes = cachedTileBytes,
            isOnline = isOnline,
            onCacheNewRegion = onCacheNewRegion,
            onClearTiles = onClearTileCache
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (cachedRegions.isNotEmpty()) {
                item(key = "offline_regions_header") {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.offline_regions_title) + " (${cachedRegions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(cachedRegions, key = { "region_${it.id}" }) { region ->
                    OfflineRegionCard(
                        region = region,
                        downloadProgress = regionDownloadProgress,
                        onOpenOnMap = { onOpenRegionOnMap(region) },
                        onRefresh = { onRefreshRegion(region) },
                        onDelete = { onDeleteRegion(region) }
                    )
                }
                item(key = "itineraries_section_header") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Road Trip Itineraries (${itineraries.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            items(itineraries, key = { it.id }) { trip ->
                val isActive = activeItinerary?.id == trip.id
                val cachedEntry = cachedById[trip.id]
                val isCached = cachedEntry != null
                val cachedTilesForTrip = cachedEntry?.itinerary?.tilesCachedCount ?: 0

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTripSelected(trip) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Route, contentDescription = null, tint = ForestGreenPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = trip.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TripOfflineBadge(
                                    isCached = isCached,
                                    tilesCachedCount = cachedTilesForTrip
                                )
                                if (isActive) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            "ACTIVE",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (trip.description.isNotBlank()) {
                            Text(trip.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text("Distance: ${trip.totalDistanceKm} km", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text("Driving: ~${trip.estimatedDurationHours} hrs", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text("Stops: ${trip.waypoints.size}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }

                        // Waypoint preview pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            trip.getTypedWaypoints().forEachIndexed { idx, wp ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.LightGray)
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${wp.name}",
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Action Buttons: Save Offline, Export & Share
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TripOfflineActionButton(
                                tripId = trip.id,
                                isCached = isCached,
                                isDownloading = cachingItineraryId == trip.id,
                                onSaveOffline = { onCacheTripOffline(trip) },
                                onRemoveOffline = { onRemoveOfflineTrip(trip.id) }
                            )

                            Button(
                                onClick = { onExportTrip(trip) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export GPX", fontSize = 12.sp)
                            }

                            if (trip.shareCode.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val clip = ClipData.newPlainText("Trip Share Code", trip.shareCode)
                                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                                        Toast.makeText(context, "Copied code: ${trip.shareCode}", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(trip.shareCode, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsScreen(
    activeItinerary: RoadTripItinerary?,
    companionLocations: List<com.example.data.model.CompanionLocation>,
    onJoinTripClicked: () -> Unit,
    onBroadcastLocation: (Double, Double) -> Unit,
    onCallCompanion: (com.example.data.model.CompanionLocation) -> Unit = {},
    onOpenRoadRadio: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentUid = Firebase.auth.currentUser?.uid
    var isBroadcasting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("Real-Time Travel Companions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Share locations, talk over Road Radio, and call colleagues live.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }

        // Active Trip Sync Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Active Road Trip", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(activeItinerary?.title ?: "No active road trip selected", fontSize = 12.sp, color = Color.DarkGray)
                    }

                    if (activeItinerary != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                val clip = ClipData.newPlainText("Trip Invite Code", activeItinerary.shareCode)
                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                                Toast.makeText(context, "Copied trip code: ${activeItinerary.shareCode}", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(activeItinerary.shareCode, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Broadcast My GPS Beacon", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Let friends on this trip see your position on their map", fontSize = 11.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = isBroadcasting,
                        onCheckedChange = { checked ->
                            isBroadcasting = checked
                            if (checked && activeItinerary != null) {
                                val wps = activeItinerary.getTypedWaypoints()
                                val start = wps.firstOrNull()
                                onBroadcastLocation(start?.latitude ?: 36.3714, start?.longitude ?: -121.9018)
                            }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onJoinTripClicked,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Join Trip Code", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onOpenRoadRadio,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("friends_open_radio_button")
                    ) {
                        Icon(Icons.Default.Radio, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Road Radio", maxLines = 1)
                    }
                }
            }
        }

        // Companions on route
        Text("Companions on This Route (${companionLocations.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)

        if (companionLocations.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Group, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(40.dp))
                    Text("No friends currently broadcasting on this trip", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.Gray)
                    Text("Share the invite code above so friends can sync in real-time!", fontSize = 11.sp, color = Color.Gray)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(companionLocations) { comp ->
                    val isSelf = comp.userId == currentUid
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF0284C7),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(comp.userName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isSelf) "${comp.userName} (You)" else comp.userName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "${comp.vehicleName} • ${String.format("%.3f", comp.latitude)}, ${String.format("%.3f", comp.longitude)}",
                                        fontSize = 11.sp,
                                        color = Color.Gray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!isSelf && comp.userId.isNotBlank()) {
                                    Button(
                                        onClick = { onCallCompanion(comp) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("friends_call_companion_${comp.userId}")
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Call Colleague", modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Call", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE0F2FE)
                                ) {
                                    Text("LIVE", color = Color(0xFF0284C7), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
