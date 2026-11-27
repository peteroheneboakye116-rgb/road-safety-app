package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SampleRoadFurnitureData
import com.example.data.SampleScenicData
import com.example.data.model.CompanionLocation
import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.RoadFurnitureType
import com.example.data.model.RoadTripItinerary
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import com.example.data.local.CachedItineraryWithCoordinates
import com.example.data.local.CachedMapRegionEntity
import com.example.data.local.CustomMarkerIcon
import com.example.data.local.EmergencyContactEntity
import com.example.data.local.FavoriteSpotEntity
import com.example.data.local.LocalFavoritesRepository
import com.example.data.local.OfflineCacheRepository
import com.example.data.local.SosIncidentEntity
import com.example.data.local.SosLocalRepository
import com.example.data.local.TrailLocalDatabase
import com.example.data.model.RemoteEmergencyContact
import com.example.data.repository.TrailRepository
import com.example.ui.components.MapLayerType
import com.example.ui.components.RegionDownloadProgress
import com.example.ui.map.MapProjection
import com.example.ui.map.MapTileManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.example.service.HandsFreeVoiceCommandService
import com.example.service.VoiceCommandServiceContract
import com.example.util.ActiveHazardAlert
import com.example.util.DeviceMotionTracker
import com.example.util.IncidentAudioPlayer
import com.example.util.IncidentAudioRecorder
import com.example.util.NetworkMonitor
import com.example.util.OvertakingAssessment
import com.example.util.OvertakingSafetyAdvisor
import com.example.util.OvertakingVerdict
import com.example.util.GeminiLiveVoice
import com.example.util.GeminiLiveVoiceManager
import com.example.util.GhanaianEnglishIntentEngine
import com.example.util.GhanaianVoiceIntent
import com.example.util.GhanaianVoiceStrings
import com.example.util.LiveVoiceUiState
import com.example.util.MapVoiceIntentType
import com.example.util.CorridorVehicleState
import com.example.util.RoadAwarenessEngine
import com.example.util.RouteCorridor
import com.example.util.RouteCorridorEngine
import com.example.util.RouteProgressTracker
import com.example.util.RouteTravelProgress
import com.example.util.SosLocationSharer
import com.example.util.VoiceCommandManager
import com.example.util.VoiceCommandResult
import com.example.util.VoiceLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import android.net.Uri
import com.example.data.SampleNearbyVehiclesData
import com.example.data.model.ConferenceChannel
import com.example.data.model.NearbyDriver
import com.example.data.model.QuickDispatchPhrase
import com.example.data.model.RadioTransmission
import com.example.data.model.RelativePosition
import com.example.data.model.RemoteRadioTransmission
import com.example.data.model.RoadCallSession
import com.example.data.model.RoadCallStatus
import com.example.data.model.RoadColleague
import com.example.data.model.TransmissionType
import com.example.util.ExportedRouteFile
import com.example.util.QueuedVoiceClip
import com.example.util.RoadRadioAudioManager
import com.example.util.RoadRadioHelper
import com.example.util.RouteExportFormat
import com.example.util.RouteExportService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class TrailUiState(
    val centerLat: Double = 36.3714,
    val centerLng: Double = -121.9018, // Default Big Sur / California Coast
    val zoom: Double = 14.0,
    val mapLayer: MapLayerType = MapLayerType.SATELLITE_LIVE,
    val selectedPin: TravelPin? = null,
    val selectedWaypoint: Waypoint? = null,
    val selectedFavoriteSpot: FavoriteSpotEntity? = null,
    val activeItinerary: RoadTripItinerary? = null,
    val filterCategory: String = "All",
    val searchQuery: String = "",
    val userLocation: Pair<Double, Double>? = Pair(36.3714, -121.9018),
    val isLoading: Boolean = false,
    val message: String? = null,
    // Voice & Road Furniture Driver Awareness
    val isCoPilotActive: Boolean = false,
    val isDriveSimulatorActive: Boolean = false,
    val routeProgressFraction: Float = 0f,
    val activeCorridorLegName: String? = null,
    val routeTravelProgress: RouteTravelProgress? = null,
    val isDeviceMoving: Boolean = false,
    val currentSpeedKmh: Int = 0,
    val activeSpeedLimitKmh: Int = 50,
    val isListeningForVoice: Boolean = false,
    val isHandsFreeServiceActive: Boolean = false,
    val voiceTranscript: String? = null,
    val lastVoiceIntent: GhanaianVoiceIntent? = null,
    val handsFreeCommandCount: Int = 0,
    val voiceAudioRms: Float = 0f,
    val isVoiceMuted: Boolean = false,
    val selectedVoiceLanguage: VoiceLanguage = VoiceLanguage.GHANA_ENGLISH,
    val activeAlert: ActiveHazardAlert? = null,
    val roadHazards: List<RoadFurnitureHazard> = SampleRoadFurnitureData.PRESET_ROAD_HAZARDS,
    // Driver Radar & Overtaking Clash Prevention Telemetry
    val nearbyDrivers: List<NearbyDriver> = emptyList(),
    val showOvertakingGuard: Boolean = true,
    val overtakingAssessment: OvertakingAssessment? = null,
    val radarRadiusMeters: Double = 1000.0,
    val isBroadcastingTelemetry: Boolean = true,
    val activeChannel: ConferenceChannel = SampleNearbyVehiclesData.defaultChannels[0],
    val availableChannels: List<ConferenceChannel> = SampleNearbyVehiclesData.defaultChannels,
    val isConferenceTalking: Boolean = false,
    val isConferenceMuted: Boolean = false,
    val recentTransmissions: List<RadioTransmission> = SampleNearbyVehiclesData.sampleTransmissions,
    val vehicleHeading: Double = 175.0, // Southbound
    val vehicleCallsign: String = "My Vehicle (Pilot)",
    val selectedNavigationTab: Int = 0, // 0: Map, 1: Radar, 2: Pins, 3: Trips, 4: Friends
    val cachingItineraryId: String? = null,
    val useGoogleMapsSdk: Boolean = true,
    val isAiProcessing: Boolean = false,
    val aiIdentifiedTitle: String? = null,
    val aiVoiceAnswer: String? = null,
    val aiError: String? = null,
    val triggerExportGpxRequested: Boolean = false,
    val isOnline: Boolean = true,
    // SOS Emergency Alert & Incident Audio Documentation
    val isSosActive: Boolean = false,
    val activeSosIncidentId: String? = null,
    val sosRecordingSeconds: Int = 0,
    val sosAudioAmplitude: Int = 0,
    val isSosRecordingAudio: Boolean = false,
    val sosRecorderError: String? = null,
    val sosLastSharedSummary: String? = null,
    val sosPlayIncidentId: String? = null,
    // Real-Time Road Radio PTT & Direct Colleague Calls
    val radioAmplitude: Int = 0,
    val radioRecordingDurationMs: Int = 0,
    val playingRadioClipId: String? = null,
    val radioAudioError: String? = null,
    val radioProximityOnly: Boolean = false,
    val isSpeakerphoneOn: Boolean = true,
    val unreadRadioCount: Int = 0,
    val roadColleagues: List<RoadColleague> = emptyList(),
    val activeRoadCall: RoadCallSession? = null,
    val callDurationSeconds: Int = 0,
    val isCallTalkActive: Boolean = false,
    val isContinuousCallMic: Boolean = false
)

class TrailViewModel(application: Application) : AndroidViewModel(application), com.example.util.LiveAppToolExecutor {

    private val repository = TrailRepository(application)
    private val localFavoritesRepository = LocalFavoritesRepository(
        TrailLocalDatabase.getInstance(application).favoriteSpotDao()
    )
    private val offlineCacheRepository = OfflineCacheRepository(
        TrailLocalDatabase.getInstance(application).offlineMapCacheDao()
    )
    private val sosRepository = SosLocalRepository(
        TrailLocalDatabase.getInstance(application).sosDao()
    )
    private val incidentAudioRecorder = IncidentAudioRecorder(application)
    private val incidentAudioPlayer = IncidentAudioPlayer()
    private val roadRadioAudioManager = RoadRadioAudioManager(application)
    private val tileManager = MapTileManager(application)
    private val routeExportService = RouteExportService(application)
    private val networkMonitor = NetworkMonitor(application)
    private val motionTracker = DeviceMotionTracker(application)
    private val voicePrefs = application.getSharedPreferences("trailpin_voice_prefs", Context.MODE_PRIVATE)
    val awarenessEngine = RoadAwarenessEngine(application)
    val voiceCommandManager = VoiceCommandManager(application, awarenessEngine)
    private val aiAppCommandEngine = com.example.util.AiAppCommandEngine()
    private val geminiLiveVoiceManager = GeminiLiveVoiceManager(toolExecutor = this)
    val liveVoiceState: StateFlow<LiveVoiceUiState> = geminiLiveVoiceManager.state

    private val _uiState = MutableStateFlow(TrailUiState())
    val uiState: StateFlow<TrailUiState> = _uiState.asStateFlow()

    private var prevGpsLat: Double? = null
    private var prevGpsLng: Double? = null
    private var prevGpsTimeMs: Long? = null
    private var lastBroadcastTimeMs: Long = 0L
    private var lastBroadcastLat: Double? = null
    private var lastBroadcastLng: Double? = null
    private var lastOvertakeWarningMs: Long = 0L
    private var activeSosStartedAtMs: Long = 0L
    private var activeSosAudioPath: String? = null
    private var lastSosRemoteUpdateMs: Long = 0L
    private var activeRouteCorridor: RouteCorridor? = null
    private var corridorTrafficStates: List<CorridorVehicleState> = emptyList()
    private var cachedProgressCorridor: RouteCorridor? = null
    private var cachedProgressItineraryKey: String? = null
    private val handledVoiceIntentIds = LinkedHashSet<String>()

    // Real-time radio & colleague call runtime state
    private val _remoteRadioTransmissions = MutableStateFlow<List<RemoteRadioTransmission>>(emptyList())
    private val _localRadioDispatches = MutableStateFlow<List<RadioTransmission>>(emptyList())
    private val seenRemoteRadioIds = HashSet<String>()
    private var hasSeededInitialRadioFeed = false
    private var radioSafetyCapJob: Job? = null
    private var callTimerJob: Job? = null
    private var callChunksJob: Job? = null
    private var continuousCallMicJob: Job? = null
    private var observedCallId: String? = null
    private val seenCallChunkIds = HashSet<String>()
    private var hasSeededCallChunks = false
    private var callAudioSequence = 0
    private var lastAnnouncedRingingCallId: String? = null

    private val voiceIntentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == VoiceCommandServiceContract.ACTION_MAP_VOICE_INTENT) {
                val parsed = GhanaianEnglishIntentEngine.fromBroadcastIntent(intent) ?: return
                executeGhanaianVoiceIntent(parsed)
            }
        }
    }

    private val _regionDownloadProgress = MutableStateFlow<RegionDownloadProgress?>(null)
    val regionDownloadProgress: StateFlow<RegionDownloadProgress?> = _regionDownloadProgress.asStateFlow()

    // Local Room Database favorite spots stream
    val localFavorites: StateFlow<List<FavoriteSpotEntity>> = localFavoritesRepository.allFavorites
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Offline Room cached itineraries + route coordinates & tile telemetry
    val cachedItinerariesWithCoords: StateFlow<List<CachedItineraryWithCoordinates>> =
        offlineCacheRepository.cachedItinerariesWithCoordinates
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Offline Room cached map regions stream
    val cachedRegions: StateFlow<List<CachedMapRegionEntity>> =
        offlineCacheRepository.cachedRegions
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cachedTileCount: StateFlow<Int> =
        offlineCacheRepository.cachedTileCount
            .catch { emit(0) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val cachedTileBytes: StateFlow<Long> =
        offlineCacheRepository.cachedTileBytes
            .catch { emit(0L) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    // SOS Trusted Emergency Contacts & Incident Documentation Logs (Room SQLite)
    val emergencyContacts: StateFlow<List<EmergencyContactEntity>> = sosRepository.emergencyContacts
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sosIncidents: StateFlow<List<SosIncidentEntity>> = sosRepository.sosIncidents
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playingIncidentId: StateFlow<String?> = incidentAudioPlayer.playingIncidentId

    // Real-time Firestore user pins stream
    val userPins: StateFlow<List<TravelPin>> = repository.observeUserPins()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Real-time Firestore shared pins stream + preset pins
    val allPins: StateFlow<List<TravelPin>> = combine(
        repository.observeSharedPins().catch { emit(emptyList()) },
        userPins
    ) { shared, user ->
        val map = mutableMapOf<String, TravelPin>()
        SampleScenicData.SCENIC_LOCATIONS.forEach { map[it.id] = it }
        shared.forEach { map[it.id] = it }
        user.forEach { map[it.id] = it }
        map.values.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SampleScenicData.SCENIC_LOCATIONS)

    // User itineraries stream
    val userItineraries: StateFlow<List<RoadTripItinerary>> = repository.observeUserItineraries()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All itineraries stream (presets + Room offline cache + Firestore user + shared)
    val allItineraries: StateFlow<List<RoadTripItinerary>> = combine(
        userItineraries,
        repository.observeSharedItineraries().catch { emit(emptyList()) },
        offlineCacheRepository.cachedItineraries.catch { emit(emptyList()) }
    ) { userTrips, sharedTrips, cachedTrips ->
        val map = mutableMapOf<String, RoadTripItinerary>()
        SampleScenicData.PRESET_ROAD_TRIPS.forEach { map[it.id] = it }
        cachedTrips.forEach { map[it.id] = it }
        sharedTrips.forEach { map[it.id] = it }
        userTrips.forEach { map[it.id] = it }
        map.values.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SampleScenicData.PRESET_ROAD_TRIPS)

    // Companion locations for active trip
    private val _companionLocations = MutableStateFlow<List<CompanionLocation>>(emptyList())
    val companionLocations: StateFlow<List<CompanionLocation>> = _companionLocations.asStateFlow()

    private var simulatorJob: Job? = null

    init {
        // Set initial active itinerary to PCH and ensure route coordinates are cached in Room
        val initialTrip = SampleScenicData.PRESET_ROAD_TRIPS.firstOrNull()
        _uiState.value = _uiState.value.copy(
            activeItinerary = initialTrip
        )
        if (initialTrip != null) {
            updateTravelProgress()
            viewModelScope.launch {
                offlineCacheRepository.cacheItinerary(initialTrip)
            }
        }

        // Wire voice command callback
        voiceCommandManager.onCommandParsed = { command ->
            handleVoiceCommandResult(command)
        }

        // Collect voice recognition listening state
        viewModelScope.launch {
            voiceCommandManager.isListening.collect { listening ->
                _uiState.value = _uiState.value.copy(isListeningForVoice = listening)
            }
        }

        // Collect voice transcript
        viewModelScope.launch {
            voiceCommandManager.lastTranscript.collect { transcript ->
                _uiState.value = _uiState.value.copy(voiceTranscript = transcript)
            }
        }

        // Restore saved Ghanaian voice language preference (defaults to Ghanaian English en-GH)
        val savedTag = voicePrefs.getString("voice_language_tag", VoiceLanguage.GHANA_ENGLISH.bcp47Tag)
        val initialLang = VoiceLanguage.values().find { it.bcp47Tag == savedTag } ?: VoiceLanguage.GHANA_ENGLISH
        voiceCommandManager.setVoiceLanguage(initialLang)
        _uiState.value = _uiState.value.copy(selectedVoiceLanguage = initialLang)

        // Register scoped BroadcastReceiver for HandsFreeVoiceCommandService Intents
        ContextCompat.registerReceiver(
            application,
            voiceIntentReceiver,
            IntentFilter(VoiceCommandServiceContract.ACTION_MAP_VOICE_INTENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        // Observe HandsFreeVoiceCommandService live state & intent events
        viewModelScope.launch {
            HandsFreeVoiceCommandService.serviceState.collect { svc ->
                val cur = _uiState.value
                _uiState.value = cur.copy(
                    isHandsFreeServiceActive = svc.isServiceRunning,
                    isListeningForVoice = svc.isListening || voiceCommandManager.isListening.value,
                    voiceAudioRms = svc.audioRms,
                    handsFreeCommandCount = svc.commandsExecutedCount,
                    lastVoiceIntent = svc.lastIntent ?: cur.lastVoiceIntent,
                    voiceTranscript = svc.lastTranscript ?: cur.voiceTranscript
                )
            }
        }
        viewModelScope.launch {
            HandsFreeVoiceCommandService.intentEvents.collect { voiceIntent ->
                executeGhanaianVoiceIntent(voiceIntent)
            }
        }

        // Collect selected voice language
        viewModelScope.launch {
            voiceCommandManager.selectedLanguage.collect { lang ->
                _uiState.value = _uiState.value.copy(selectedVoiceLanguage = lang)
            }
        }

        // Collect awareness mute state
        viewModelScope.launch {
            awarenessEngine.isMuted.collect { muted ->
                _uiState.value = _uiState.value.copy(isVoiceMuted = muted)
            }
        }

        // Real-time connectivity observation: switch to Offline Tile Canvas cleanly when internet drops
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                val cur = _uiState.value
                val hasOfflineMaps = cachedRegions.value.isNotEmpty() || cachedTileCount.value > 0
                val autoSwitchToOfflineCanvas = !online && cur.useGoogleMapsSdk && hasOfflineMaps
                _uiState.value = cur.copy(
                    isOnline = online,
                    useGoogleMapsSdk = if (autoSwitchToOfflineCanvas) false else cur.useGoogleMapsSdk,
                    message = if (autoSwitchToOfflineCanvas) {
                        "No internet detected — switched to cached offline map tiles"
                    } else cur.message
                )
            }
        }

        // Hardware accelerometer motion detection for live speedometer responsiveness
        motionTracker.start()
        viewModelScope.launch {
            motionTracker.isDeviceMoving.collect { moving ->
                val cur = _uiState.value
                if (!cur.isDriveSimulatorActive) {
                    _uiState.value = cur.copy(
                        isDeviceMoving = moving,
                        currentSpeedKmh = if (!moving && cur.currentSpeedKmh < 3) 0 else cur.currentSpeedKmh
                    )
                }
            }
        }

        // Real-time observation of all driver beacons for radar & overtaking clash prevention
        viewModelScope.launch {
            repository.observeAllActiveDriverBeacons().collect { beacons ->
                _companionLocations.value = beacons
                refreshNearbyDrivers()
            }
        }

        // Observe SOS incident audio recorder telemetry
        viewModelScope.launch {
            incidentAudioRecorder.isRecording.collect { recording ->
                _uiState.value = _uiState.value.copy(isSosRecordingAudio = recording)
            }
        }
        viewModelScope.launch {
            incidentAudioRecorder.elapsedSeconds.collect { secs ->
                _uiState.value = _uiState.value.copy(sosRecordingSeconds = secs)
            }
        }
        viewModelScope.launch {
            incidentAudioRecorder.amplitudeLevel.collect { amp ->
                _uiState.value = _uiState.value.copy(sosAudioAmplitude = amp)
            }
        }
        viewModelScope.launch {
            incidentAudioRecorder.recorderError.collect { err ->
                _uiState.value = _uiState.value.copy(sosRecorderError = err)
            }
        }
        viewModelScope.launch {
            incidentAudioPlayer.playingIncidentId.collect { playingId ->
                _uiState.value = _uiState.value.copy(sosPlayIncidentId = playingId)
            }
        }

        // Sync remote trusted emergency contacts from Firestore into local Room DB
        viewModelScope.launch {
            repository.observeRemoteEmergencyContacts().collect { remoteList ->
                if (remoteList.isEmpty()) return@collect
                val localSnapshot = sosRepository.getContactsSnapshot()
                remoteList.forEach { remote ->
                    val exists = localSnapshot.any {
                        (remote.id.isNotBlank() && it.remoteId == remote.id) ||
                            it.phoneNumber == remote.phoneNumber
                    }
                    if (!exists && remote.phoneNumber.isNotBlank()) {
                        sosRepository.saveContact(
                            EmergencyContactEntity(
                                remoteId = remote.id,
                                name = remote.name,
                                phoneNumber = remote.phoneNumber,
                                relationship = remote.relationship,
                                isPrimary = remote.primaryContact
                            )
                        )
                    }
                }
            }
        }

        // Observe Road Radio hardware audio manager telemetry
        viewModelScope.launch {
            roadRadioAudioManager.amplitudeLevel.collect { amp ->
                _uiState.value = _uiState.value.copy(radioAmplitude = amp)
            }
        }
        viewModelScope.launch {
            roadRadioAudioManager.recordingDurationMs.collect { ms ->
                _uiState.value = _uiState.value.copy(radioRecordingDurationMs = ms)
            }
        }
        viewModelScope.launch {
            roadRadioAudioManager.playingClipId.collect { clipId ->
                _uiState.value = _uiState.value.copy(playingRadioClipId = clipId)
            }
        }
        viewModelScope.launch {
            roadRadioAudioManager.isSpeakerphoneOn.collect { speaker ->
                _uiState.value = _uiState.value.copy(isSpeakerphoneOn = speaker)
            }
        }
        viewModelScope.launch {
            roadRadioAudioManager.audioError.collect { err ->
                _uiState.value = _uiState.value.copy(radioAudioError = err)
            }
        }

        // Rebuild Colleague Directory whenever beacons or saved contacts update
        viewModelScope.launch {
            combine(_companionLocations, emergencyContacts) { beacons, contacts ->
                Pair(beacons, contacts)
            }.collect { (beacons, contacts) ->
                val state = _uiState.value
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                val colleagues = RoadRadioHelper.buildRoadColleagues(
                    currentUid = Firebase.auth.currentUser?.uid,
                    userLat = loc.first,
                    userLng = loc.second,
                    companionLocations = beacons,
                    savedContacts = contacts
                )
                _uiState.value = _uiState.value.copy(roadColleagues = colleagues)
            }
        }

        // Real-time Firestore Road Radio Channel Listener & Auto-Playback
        @OptIn(ExperimentalCoroutinesApi::class)
        viewModelScope.launch {
            _uiState
                .map { it.activeChannel.id }
                .distinctUntilChanged()
                .flatMapLatest { channelId ->
                    hasSeededInitialRadioFeed = false
                    seenRemoteRadioIds.clear()
                    repository.observeRadioTransmissions(channelId)
                }
                .collect { remoteList ->
                    _remoteRadioTransmissions.value = remoteList
                    handleIncomingRadioTransmissions(remoteList)
                    rebuildRadioFeed()
                }
        }

        // Real-time Firestore Direct Colleague Call Signaling Observer
        viewModelScope.launch {
            repository.observeMyRoadCalls().collect { calls ->
                val currentUid = Firebase.auth.currentUser?.uid
                val currentCallId = _uiState.value.activeRoadCall?.id
                val liveCall = calls.firstOrNull { !it.isTerminated() }
                val matchedExisting = currentCallId?.let { id -> calls.firstOrNull { it.id == id } }
                handleRoadCallStateUpdate(liveCall ?: matchedExisting, currentUid)
            }
        }

        refreshNearbyDrivers()
    }

    private fun handleVoiceCommandResult(command: VoiceCommandResult) {
        val lang = _uiState.value.selectedVoiceLanguage
        when (command) {
            is VoiceCommandResult.AnnounceHazardsAhead -> {
                val state = _uiState.value
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                val alert = awarenessEngine.evaluateVehiclePosition(
                    loc.first, loc.second, state.currentSpeedKmh, state.roadHazards
                )
                if (alert != null) {
                    _uiState.value = state.copy(activeAlert = alert)
                    val msg = GhanaianVoiceStrings.hazardWarning(lang, alert.hazard, alert.distanceMeters)
                    awarenessEngine.speak(msg)
                } else {
                    awarenessEngine.speak(GhanaianVoiceStrings.roadClear(lang))
                }
            }
            is VoiceCommandResult.AnnounceNextWaypoint -> {
                val active = _uiState.value.activeItinerary
                if (active != null) {
                    val wps = active.getTypedWaypoints()
                    val nextWp = wps.firstOrNull()
                    if (nextWp != null) {
                        val loc = _uiState.value.userLocation ?: Pair(_uiState.value.centerLat, _uiState.value.centerLng)
                        val distKm = MapProjection.calculateDistanceKm(loc.first, loc.second, nextWp.latitude, nextWp.longitude)
                        val speech = GhanaianVoiceStrings.nextWaypoint(lang, nextWp.name, distKm)
                        awarenessEngine.speak(speech)
                    } else {
                        awarenessEngine.speak("No waypoints configured on this route.")
                    }
                } else {
                    awarenessEngine.speak("No active road trip selected.")
                }
            }
            is VoiceCommandResult.AnnounceSpeed -> {
                val state = _uiState.value
                val speech = GhanaianVoiceStrings.speedStatus(lang, state.currentSpeedKmh, state.activeSpeedLimitKmh)
                awarenessEngine.speak(speech)
            }
            is VoiceCommandResult.ReportHazard -> {
                val state = _uiState.value
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                val type = try {
                    RoadFurnitureType.valueOf(command.type)
                } catch (e: Exception) {
                    RoadFurnitureType.SPEED_RAMP
                }
                reportRoadHazard(
                    type = type,
                    speedLimit = if (command.speedLimit > 0) command.speedLimit else type.defaultSpeedKmh,
                    lat = loc.first,
                    lng = loc.second,
                    title = "Driver Reported ${type.displayName}"
                )
            }
            is VoiceCommandResult.PinCurrentLocation -> {
                val state = _uiState.value
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                pinCurrentUserLocation(
                    lat = loc.first,
                    lng = loc.second,
                    title = command.title
                )
            }
            is VoiceCommandResult.ChangeMapLayer -> {
                val layer = when (command.layerName) {
                    "SATELLITE_LIVE" -> MapLayerType.SATELLITE_LIVE
                    "TOPOGRAPHIC" -> MapLayerType.TOPOGRAPHIC
                    "SATELLITE_DARK" -> MapLayerType.SATELLITE_DARK
                    else -> MapLayerType.OUTDOORS
                }
                setMapLayer(layer)
            }
            is VoiceCommandResult.ZoomMap -> {
                val current = _uiState.value
                val newZoom = if (command.zoomIn) current.zoom + 1.5 else current.zoom - 1.5
                flyTo(current.centerLat, current.centerLng, newZoom)
            }
            is VoiceCommandResult.TriggerExportGpx -> {
                _uiState.value = _uiState.value.copy(
                    triggerExportGpxRequested = true,
                    message = "Ready to export route"
                )
            }
            is VoiceCommandResult.ActionExecuted -> {
                if (command.commandType != "MUTE" && command.commandType != "UNMUTE") {
                    awarenessEngine.speak(command.feedbackSpoken)
                }
            }
            is VoiceCommandResult.IdentifyRouteSigns -> {
                identifyAllRoadSignsOnRouteWithAi()
            }
            is VoiceCommandResult.CacheCurrentRegionOffline -> {
                val cur = _uiState.value
                val loc = cur.userLocation ?: Pair(cur.centerLat, cur.centerLng)
                cacheMapRegion(
                    name = "Voice Cached Region",
                    centerLat = loc.first,
                    centerLng = loc.second,
                    radiusKm = 10.0,
                    minZoom = 9,
                    maxZoom = 12,
                    layer = cur.mapLayer
                )
                awarenessEngine.speak("Downloading current map region into offline storage.")
            }
            is VoiceCommandResult.CheckOvertakeSafety -> {
                speakOvertakingSafetyCheck()
            }
            is VoiceCommandResult.AskAiAssistant -> {
                askAiCommand(command.query)
            }
            is VoiceCommandResult.Unrecognized -> {
                askAiCommand(command.rawText)
            }
            is VoiceCommandResult.AnnounceCarsAhead -> {
                val state = _uiState.value
                val ahead = state.nearbyDrivers.filter { it.relativePosition == RelativePosition.AHEAD }
                    .sortedBy { it.distanceMeters }
                val closest = ahead.firstOrNull()
                if (closest != null) {
                    val speech = GhanaianVoiceStrings.carAhead(
                        language = lang,
                        vehicleName = closest.vehicleName,
                        distance = closest.formattedDistance,
                        speed = closest.speedKmh.toInt(),
                        limit = closest.speedLimitKmh,
                        isSpeeding = closest.isSpeeding
                    )
                    awarenessEngine.speak(speech)
                } else {
                    awarenessEngine.speak(GhanaianVoiceStrings.roadClear(lang))
                }
            }
            is VoiceCommandResult.AnnounceCarsBehind -> {
                val state = _uiState.value
                val behind = state.nearbyDrivers.filter { it.relativePosition == RelativePosition.BEHIND }
                    .sortedBy { it.distanceMeters }
                val closest = behind.firstOrNull()
                if (closest != null) {
                    val speech = GhanaianVoiceStrings.carBehind(
                        language = lang,
                        vehicleName = closest.vehicleName,
                        distance = closest.formattedDistance,
                        speed = closest.speedKmh.toInt()
                    )
                    awarenessEngine.speak(speech)
                } else {
                    awarenessEngine.speak("No vehicles detected behind within your radar range.")
                }
            }
            is VoiceCommandResult.OpenRadarDashboard -> {
                _uiState.value = _uiState.value.copy(selectedNavigationTab = 1)
            }
            is VoiceCommandResult.TransmitRadioMessage -> {
                sendQuickDispatch(QuickDispatchPhrase(command.message, TransmissionType.HAZARD_ALERT))
            }
        }
    }

    private fun speakWithEchoGuard(text: String, flush: Boolean = false) {
        if (text.isBlank()) return
        val estimatedDurationMs = (1100L + text.length * 48L).coerceIn(1400L, 6200L)
        HandsFreeVoiceCommandService.notifySpeechOutputWindow(estimatedDurationMs)
        awarenessEngine.speak(text, flush = flush)
    }

    fun setVoiceLanguage(language: VoiceLanguage) {
        voicePrefs.edit().putString("voice_language_tag", language.bcp47Tag).apply()
        voiceCommandManager.setVoiceLanguage(language)
        if (_uiState.value.isHandsFreeServiceActive) {
            val app = getApplication<Application>()
            try {
                app.startService(
                    VoiceCommandServiceContract.buildSetLanguageIntent(app, language.bcp47Tag)
                )
            } catch (_: Exception) {
            }
        }
        val confirmation = GhanaianVoiceStrings.languageSwitched(language)
        _uiState.value = _uiState.value.copy(
            selectedVoiceLanguage = language,
            message = "Voice language: ${language.displayName} (${language.bcp47Tag})"
        )
        speakWithEchoGuard(confirmation, flush = true)
    }

    fun startHandsFreeDrivingService() {
        val app = getApplication<Application>()
        val lang = _uiState.value.selectedVoiceLanguage
        val startIntent = VoiceCommandServiceContract.buildStartHandsFreeIntent(
            context = app,
            languageTag = lang.bcp47Tag,
            continuousMode = true
        )
        try {
            ContextCompat.startForegroundService(app, startIntent)
        } catch (_: Exception) {
            try {
                app.startService(startIntent)
            } catch (_: Exception) {
            }
        }
        _uiState.value = _uiState.value.copy(
            isHandsFreeServiceActive = true,
            message = "Hands-free ${lang.shortBadge} driving voice started"
        )
        speakWithEchoGuard(
            "Hands-free ${lang.displayName} active. Command the map anytime.",
            flush = true
        )
    }

    fun stopHandsFreeDrivingService() {
        val app = getApplication<Application>()
        try {
            app.startService(VoiceCommandServiceContract.buildStopIntent(app))
        } catch (_: Exception) {
        }
        _uiState.value = _uiState.value.copy(
            isHandsFreeServiceActive = false,
            isListeningForVoice = false,
            message = "Hands-free driving voice stopped"
        )
    }

    fun toggleHandsFreeDrivingService() {
        if (_uiState.value.isHandsFreeServiceActive) {
            stopHandsFreeDrivingService()
        } else {
            startHandsFreeDrivingService()
        }
    }

    fun processHandsFreeVoiceText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val lang = _uiState.value.selectedVoiceLanguage
        val app = getApplication<Application>()

        if (lang != VoiceLanguage.GHANA_ENGLISH && lang != VoiceLanguage.US_ENGLISH && !_uiState.value.isHandsFreeServiceActive) {
            voiceCommandManager.processVoiceText(trimmed)
            return
        }

        val intent = VoiceCommandServiceContract.buildProcessTextIntent(
            context = app,
            transcript = trimmed,
            languageTag = lang.bcp47Tag
        )
        try {
            app.startService(intent)
        } catch (_: Exception) {
            val fallbackIntent = GhanaianEnglishIntentEngine.classify(trimmed)
            executeGhanaianVoiceIntent(fallbackIntent)
        }
    }

    fun executeGhanaianVoiceIntent(intent: GhanaianVoiceIntent) {
        synchronized(handledVoiceIntentIds) {
            if (!handledVoiceIntentIds.add(intent.intentId)) return
            if (handledVoiceIntentIds.size > 64) {
                val oldest = handledVoiceIntentIds.firstOrNull()
                if (oldest != null) handledVoiceIntentIds.remove(oldest)
            }
        }

        val state = _uiState.value
        val lang = state.selectedVoiceLanguage
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)

        _uiState.value = state.copy(
            lastVoiceIntent = intent,
            voiceTranscript = intent.rawTranscript
        )

        when (intent.intentType) {
            MapVoiceIntentType.PIN_CURRENT_LOCATION -> {
                val title = intent.slots["title"] ?: "Pinned Spot"
                pinCurrentUserLocation(loc.first, loc.second, title)
                speakWithEchoGuard(intent.spokenConfirmation, flush = true)
            }
            MapVoiceIntentType.SAVE_FAVORITE_SPOT -> {
                val title = intent.slots["title"] ?: "Saved Spot"
                saveFavoriteSpot(
                    title = title,
                    notes = "Saved hands-free via ${lang.displayName}",
                    category = "Scenic View",
                    lat = loc.first,
                    lng = loc.second,
                    icon = CustomMarkerIcon.STAR,
                    colorHex = "#0284C7"
                )
                speakWithEchoGuard(intent.spokenConfirmation, flush = true)
            }
            MapVoiceIntentType.CENTER_ON_USER -> {
                flyTo(loc.first, loc.second, 16.0)
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.ZOOM_IN -> {
                flyTo(state.centerLat, state.centerLng, (state.zoom + 1.5).coerceAtMost(18.0))
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.ZOOM_OUT -> {
                flyTo(state.centerLat, state.centerLng, (state.zoom - 1.5).coerceAtLeast(3.0))
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.FIT_ACTIVE_ROUTE -> {
                val wps = state.activeItinerary?.getTypedWaypoints().orEmpty()
                if (wps.isNotEmpty()) {
                    val avgLat = wps.map { it.latitude }.average()
                    val avgLng = wps.map { it.longitude }.average()
                    flyTo(avgLat, avgLng, 8.2)
                } else {
                    flyTo(state.centerLat, state.centerLng, 9.5)
                }
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.PAN_DIRECTION -> {
                val stepDeg = (12.0 / Math.pow(2.0, state.zoom.coerceIn(3.0, 18.0))).coerceIn(0.002, 2.0)
                val (dLat, dLng) = when (intent.slots["direction"]?.uppercase()) {
                    "NORTH" -> stepDeg to 0.0
                    "SOUTH" -> -stepDeg to 0.0
                    "EAST" -> 0.0 to stepDeg
                    "WEST" -> 0.0 to -stepDeg
                    else -> 0.0 to 0.0
                }
                flyTo(
                    lat = (state.centerLat + dLat).coerceIn(-85.0, 85.0),
                    lng = (state.centerLng + dLng).coerceIn(-180.0, 180.0),
                    zoom = state.zoom
                )
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.SWITCH_MAP_LAYER -> {
                val layer = when (intent.slots["layer"]?.uppercase()) {
                    "SATELLITE_LIVE" -> MapLayerType.SATELLITE_LIVE
                    "SATELLITE_DARK" -> MapLayerType.SATELLITE_DARK
                    "TOPOGRAPHIC" -> MapLayerType.TOPOGRAPHIC
                    else -> MapLayerType.OUTDOORS
                }
                setMapLayer(layer)
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.TOGGLE_MAP_ENGINE -> {
                val targetSdk = intent.slots["useGoogleMapsSdk"]?.toBooleanStrictOrNull() ?: !state.useGoogleMapsSdk
                setUseGoogleMapsSdk(targetSdk)
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.FLY_TO_GHANA_PLACE -> {
                val targetLat = intent.slots["lat"]?.toDoubleOrNull()
                val targetLng = intent.slots["lng"]?.toDoubleOrNull()
                val targetZoom = intent.slots["zoom"]?.toDoubleOrNull() ?: 13.5
                if (targetLat != null && targetLng != null) {
                    setSelectedNavigationTab(0)
                    flyTo(targetLat, targetLng, targetZoom)
                }
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.REPORT_ROAD_HAZARD -> {
                val type = try {
                    RoadFurnitureType.valueOf((intent.slots["hazardType"] ?: "SPEED_RAMP").uppercase())
                } catch (_: Exception) {
                    RoadFurnitureType.SPEED_RAMP
                }
                val limit = intent.slots["speedLimit"]?.toIntOrNull()?.takeIf { it > 0 } ?: type.defaultSpeedKmh
                val title = intent.slots["title"] ?: "Driver Reported ${type.displayName}"
                reportRoadHazard(type, limit, loc.first, loc.second, title)
                speakWithEchoGuard(intent.spokenConfirmation, flush = true)
            }
            MapVoiceIntentType.QUERY_HAZARDS_AHEAD -> {
                val alert = awarenessEngine.evaluateVehiclePosition(
                    loc.first, loc.second, state.currentSpeedKmh, state.roadHazards
                )
                if (alert != null) {
                    _uiState.value = _uiState.value.copy(activeAlert = alert)
                    speakWithEchoGuard(GhanaianVoiceStrings.hazardWarning(lang, alert.hazard, alert.distanceMeters), flush = true)
                } else {
                    speakWithEchoGuard(GhanaianVoiceStrings.roadClear(lang))
                }
            }
            MapVoiceIntentType.QUERY_SPEED -> {
                speakWithEchoGuard(GhanaianVoiceStrings.speedStatus(lang, state.currentSpeedKmh, state.activeSpeedLimitKmh))
            }
            MapVoiceIntentType.QUERY_NEXT_STOP -> {
                val nextWp = state.activeItinerary?.getTypedWaypoints()?.firstOrNull()
                if (nextWp != null) {
                    val distKm = MapProjection.calculateDistanceKm(loc.first, loc.second, nextWp.latitude, nextWp.longitude)
                    speakWithEchoGuard(GhanaianVoiceStrings.nextWaypoint(lang, nextWp.name, distKm))
                } else {
                    speakWithEchoGuard("No active route waypoint selected.")
                }
            }
            MapVoiceIntentType.CHECK_OVERTAKE_SAFETY -> {
                speakOvertakingSafetyCheck()
            }
            MapVoiceIntentType.ANNOUNCE_CARS_AHEAD -> {
                val closest = state.nearbyDrivers
                    .filter { it.relativePosition == RelativePosition.AHEAD }
                    .minByOrNull { it.distanceMeters }
                if (closest != null) {
                    speakWithEchoGuard(
                        GhanaianVoiceStrings.carAhead(
                            lang, closest.vehicleName, closest.formattedDistance,
                            closest.speedKmh.toInt(), closest.speedLimitKmh, closest.isSpeeding
                        ),
                        flush = true
                    )
                } else {
                    speakWithEchoGuard(GhanaianVoiceStrings.roadClear(lang))
                }
            }
            MapVoiceIntentType.ANNOUNCE_CARS_BEHIND -> {
                val closest = state.nearbyDrivers
                    .filter { it.relativePosition == RelativePosition.BEHIND }
                    .minByOrNull { it.distanceMeters }
                if (closest != null) {
                    speakWithEchoGuard(
                        GhanaianVoiceStrings.carBehind(
                            lang, closest.vehicleName, closest.formattedDistance, closest.speedKmh.toInt()
                        ),
                        flush = true
                    )
                } else {
                    speakWithEchoGuard("No vehicles detected behind within radar range.")
                }
            }
            MapVoiceIntentType.SCAN_ROUTE_SIGNS -> {
                identifyAllRoadSignsOnRouteWithAi()
            }
            MapVoiceIntentType.CACHE_REGION_OFFLINE -> {
                cacheMapRegion(
                    name = "Voice Offline Region",
                    centerLat = loc.first,
                    centerLng = loc.second,
                    radiusKm = 10.0,
                    minZoom = 9,
                    maxZoom = 12,
                    layer = state.mapLayer
                )
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.OPEN_RADAR -> {
                setSelectedNavigationTab(1)
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.OPEN_MAP -> {
                setSelectedNavigationTab(0)
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.OPEN_PINS -> {
                setSelectedNavigationTab(2)
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.OPEN_TRIPS -> {
                setSelectedNavigationTab(3)
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.EXPORT_ROUTE -> {
                _uiState.value = _uiState.value.copy(
                    triggerExportGpxRequested = true,
                    message = "Ready to export route"
                )
                speakWithEchoGuard(intent.spokenConfirmation)
            }
            MapVoiceIntentType.MUTE_VOICE -> {
                awarenessEngine.setMuted(true)
                _uiState.value = _uiState.value.copy(isVoiceMuted = true)
            }
            MapVoiceIntentType.UNMUTE_VOICE -> {
                awarenessEngine.setMuted(false)
                _uiState.value = _uiState.value.copy(isVoiceMuted = false)
                speakWithEchoGuard(intent.spokenConfirmation, flush = true)
            }
            MapVoiceIntentType.STOP_HANDS_FREE -> {
                _uiState.value = _uiState.value.copy(isHandsFreeServiceActive = false, isListeningForVoice = false)
                speakWithEchoGuard(intent.spokenConfirmation, flush = true)
            }
            MapVoiceIntentType.ASK_AI_ASSISTANT -> {
                askAiCommand(intent.slots["query"] ?: intent.rawTranscript)
            }
            MapVoiceIntentType.UNKNOWN -> {
                if (intent.rawTranscript.isNotBlank()) {
                    askAiCommand(intent.rawTranscript)
                }
            }
        }
    }

    // --- DRIVER ROAD AWARENESS & HAZARD REPORTING ---

    fun reportRoadHazard(
        type: RoadFurnitureType,
        speedLimit: Int,
        lat: Double,
        lng: Double,
        title: String
    ) {
        val newHazard = RoadFurnitureHazard(
            id = "rf_user_${UUID.randomUUID().toString().take(6)}",
            type = type,
            title = title,
            description = "Reported by active driver co-pilot",
            latitude = lat,
            longitude = lng,
            speedLimitKmh = speedLimit,
            warningDistanceMeters = type.defaultDistanceMeters,
            reportedBy = Firebase.auth.currentUser?.displayName ?: "Driver"
        )
        val updatedList = _uiState.value.roadHazards + newHazard
        _uiState.value = _uiState.value.copy(
            roadHazards = updatedList,
            message = "Reported ${type.displayName} ahead!"
        )
    }

    fun toggleVoiceListening() {
        if (_uiState.value.isHandsFreeServiceActive) {
            stopHandsFreeDrivingService()
            return
        }
        val lang = _uiState.value.selectedVoiceLanguage
        if (lang == VoiceLanguage.GHANA_ENGLISH || lang == VoiceLanguage.US_ENGLISH) {
            startHandsFreeDrivingService()
        } else if (_uiState.value.isListeningForVoice) {
            voiceCommandManager.stopListening()
        } else {
            voiceCommandManager.startListening()
        }
    }

    fun toggleVoiceMute() {
        val next = !_uiState.value.isVoiceMuted
        awarenessEngine.setMuted(next)
        _uiState.value = _uiState.value.copy(isVoiceMuted = next)
    }

    fun toggleCoPilotMode() {
        val next = !_uiState.value.isCoPilotActive
        _uiState.value = _uiState.value.copy(isCoPilotActive = next)
        if (next) {
            awarenessEngine.speak("Driver Co-Pilot active. Speed limit and road furniture awareness enabled.")
            evaluateCurrentPosition()
        } else {
            awarenessEngine.speak("Co-Pilot deactivated.")
            stopDriveSimulator()
        }
    }

    fun toggleDriveSimulator() {
        if (_uiState.value.isDriveSimulatorActive) {
            stopDriveSimulator()
        } else {
            startDriveSimulator()
        }
    }

    private fun startDriveSimulator() {
        val active = _uiState.value.activeItinerary ?: return
        val waypoints = active.getTypedWaypoints()
        if (waypoints.isEmpty()) return

        stopDriveSimulator()

        val corridor = RouteCorridorEngine.buildCorridor(waypoints, sampleSpacingMeters = 150.0)
        val startSample = corridor.sampleAt(0.0)
        activeRouteCorridor = corridor
        corridorTrafficStates = SampleNearbyVehiclesData.createCorridorTrafficVehicles(
            totalMeters = corridor.totalMeters,
            roadSpeedLimit = _uiState.value.activeSpeedLimitKmh
        )

        val startZoom = if (_uiState.value.zoom in 12.0..15.0) _uiState.value.zoom else 13.5

        // Render Drive Simulator on the Offline/OSM Tile Canvas so map tiles & route corridor render smoothly
        _uiState.value = _uiState.value.copy(
            isDriveSimulatorActive = true,
            isCoPilotActive = true,
            useGoogleMapsSdk = false,
            userLocation = Pair(startSample.latitude, startSample.longitude),
            centerLat = startSample.latitude,
            centerLng = startSample.longitude,
            zoom = startZoom,
            vehicleHeading = startSample.headingDegrees,
            routeProgressFraction = 0f,
            activeCorridorLegName = startSample.legName,
            message = "Route corridor simulation active on offline-ready map"
        )
        awarenessEngine.speak("Drive simulation started along ${active.title}. Following route corridor.")

        // Warm corridor tiles in background into Room + memory cache
        val prefetchLayer = _uiState.value.mapLayer
        viewModelScope.launch {
            tileManager.prefetchRouteCorridorTiles(
                waypoints = waypoints,
                layer = prefetchLayer,
                itineraryId = active.id,
                maxTiles = 48
            )
        }

        simulatorJob = viewModelScope.launch {
            var distanceMeters = 0.0
            val tickMs = 420L

            while (_uiState.value.isDriveSimulatorActive) {
                val sample = corridor.sampleAt(distanceMeters)

                val (alert, newlyReached) = awarenessEngine.evaluateRouteAndProximity(
                    vehLat = sample.latitude,
                    vehLng = sample.longitude,
                    currentSpeedKmh = _uiState.value.currentSpeedKmh,
                    hazards = _uiState.value.roadHazards,
                    waypoints = waypoints,
                    speakFallbackOnArrival = false
                )

                val targetSpeed = when {
                    alert?.hazard?.type == RoadFurnitureType.SPEED_RAMP -> 20
                    alert?.hazard?.type == RoadFurnitureType.ZEBRA_CROSSING -> 25
                    alert?.hazard?.type == RoadFurnitureType.SCHOOL_ZONE -> 30
                    alert?.hazard?.type == RoadFurnitureType.SHARP_CURVE -> 35
                    alert?.hazard?.type == RoadFurnitureType.SPEED_LIMIT -> alert.hazard.speedLimitKmh
                    else -> 54
                }

                val stepMeters = ((targetSpeed / 54.0).coerceIn(0.45, 1.35) * 85.0)

                _uiState.value = _uiState.value.copy(
                    userLocation = Pair(sample.latitude, sample.longitude),
                    centerLat = sample.latitude,
                    centerLng = sample.longitude,
                    currentSpeedKmh = targetSpeed,
                    vehicleHeading = sample.headingDegrees,
                    activeAlert = alert,
                    activeSpeedLimitKmh = alert?.hazard?.speedLimitKmh ?: 50,
                    routeProgressFraction = sample.progressFraction,
                    activeCorridorLegName = sample.legName
                )
                if (newlyReached && alert != null) {
                    onRoadSafetySignReached(alert.hazard, alert.distanceMeters)
                }
                updateTravelProgress(overrideDistanceMeters = distanceMeters)
                refreshNearbyDrivers()
                broadcastMyTelemetry()

                if (corridor.totalMeters <= 0.0 || distanceMeters >= corridor.totalMeters) {
                    break
                }

                corridorTrafficStates = SampleNearbyVehiclesData.advanceCorridorVehicles(
                    vehicles = corridorTrafficStates,
                    corridor = corridor,
                    userDistanceMeters = distanceMeters,
                    userCruiseSpeedKmh = targetSpeed,
                    userStepMeters = stepMeters,
                    roadSpeedLimit = _uiState.value.activeSpeedLimitKmh
                )
                distanceMeters = (distanceMeters + stepMeters).coerceAtMost(corridor.totalMeters)
                delay(tickMs)
            }

            if (_uiState.value.isDriveSimulatorActive) {
                stopDriveSimulator()
                awarenessEngine.speak("Destination reached. Drive simulation completed.")
            }
        }
    }

    private fun stopDriveSimulator() {
        simulatorJob?.cancel()
        simulatorJob = null
        activeRouteCorridor = null
        corridorTrafficStates = emptyList()
        _uiState.value = _uiState.value.copy(
            isDriveSimulatorActive = false,
            currentSpeedKmh = 0,
            activeAlert = null,
            routeProgressFraction = 0f,
            activeCorridorLegName = null
        )
        refreshNearbyDrivers()
        updateTravelProgress()
    }

    private fun evaluateCurrentPosition() {
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val waypoints = state.activeItinerary?.getTypedWaypoints().orEmpty()
        val (alert, newlyReached) = awarenessEngine.evaluateRouteAndProximity(
            vehLat = loc.first,
            vehLng = loc.second,
            currentSpeedKmh = state.currentSpeedKmh,
            hazards = state.roadHazards,
            waypoints = waypoints,
            speakFallbackOnArrival = false
        )
        _uiState.value = state.copy(activeAlert = alert)
        if (newlyReached && alert != null) {
            onRoadSafetySignReached(alert.hazard, alert.distanceMeters)
        }
        updateTravelProgress()
        refreshNearbyDrivers()
    }

    private fun updateTravelProgress(overrideDistanceMeters: Double? = null) {
        val state = _uiState.value
        val itinerary = state.activeItinerary
        if (itinerary == null) {
            cachedProgressCorridor = null
            cachedProgressItineraryKey = null
            if (state.routeTravelProgress != null) {
                _uiState.value = state.copy(routeTravelProgress = null)
            }
            return
        }

        val corridor = activeRouteCorridor?.takeIf { overrideDistanceMeters != null } ?: run {
            val key = "${itinerary.id}_${itinerary.waypoints.size}"
            if (cachedProgressItineraryKey != key || cachedProgressCorridor == null) {
                cachedProgressCorridor = RouteCorridorEngine.buildCorridor(
                    waypoints = itinerary.getTypedWaypoints(),
                    sampleSpacingMeters = 180.0
                )
                cachedProgressItineraryKey = key
            }
            cachedProgressCorridor!!
        }

        val loc = state.userLocation
        val progress = RouteProgressTracker.calculate(
            itinerary = itinerary,
            corridor = corridor,
            userLat = loc?.first,
            userLng = loc?.second,
            currentSpeedKmh = state.currentSpeedKmh,
            overrideCorridorDistanceMeters = overrideDistanceMeters
        )
        _uiState.value = _uiState.value.copy(
            routeTravelProgress = progress,
            routeProgressFraction = progress.progressFraction
        )
    }

    // --- DRIVER RADAR & CONVOY CONFERENCE CALL ---

    fun setRadarRadius(radiusMeters: Double) {
        _uiState.value = _uiState.value.copy(radarRadiusMeters = radiusMeters)
    }

    fun toggleBroadcastTelemetry(enable: Boolean) {
        _uiState.value = _uiState.value.copy(isBroadcastingTelemetry = enable)
        if (enable) {
            broadcastMyTelemetry()
        }
    }

    fun selectConferenceChannel(channel: ConferenceChannel) {
        _uiState.value = _uiState.value.copy(
            activeChannel = channel,
            unreadRadioCount = 0
        )
        rebuildRadioFeed()
        awarenessEngine.speak("Joined radio net: ${channel.name}")
        broadcastMyTelemetry()
    }

    fun toggleRadioProximityOnly() {
        val next = !_uiState.value.radioProximityOnly
        _uiState.value = _uiState.value.copy(radioProximityOnly = next)
        rebuildRadioFeed()
    }

    fun clearUnreadRadioCount() {
        if (_uiState.value.unreadRadioCount > 0) {
            _uiState.value = _uiState.value.copy(unreadRadioCount = 0)
        }
    }

    fun startRadioPtt() {
        val cur = _uiState.value
        if (cur.isConferenceTalking) return
        if (cur.isSosRecordingAudio) {
            _uiState.value = cur.copy(message = "Microphone in use by active SOS recording")
            return
        }
        val started = roadRadioAudioManager.startCapture("radio_ptt")
        _uiState.value = _uiState.value.copy(
            isConferenceTalking = true,
            radioAudioError = if (started) null else "Mic unavailable — quick dispatches remain active"
        )
        broadcastMyTelemetry()

        radioSafetyCapJob?.cancel()
        radioSafetyCapJob = viewModelScope.launch {
            delay(12_000L)
            if (_uiState.value.isConferenceTalking) {
                stopRadioPttAndSend()
            }
        }
    }

    fun stopRadioPttAndSend(customCaption: String? = null) {
        radioSafetyCapJob?.cancel()
        radioSafetyCapJob = null
        val cur = _uiState.value
        if (!cur.isConferenceTalking) return

        val captured = roadRadioAudioManager.stopCaptureAndEncode()
        _uiState.value = cur.copy(isConferenceTalking = false)
        broadcastMyTelemetry()

        val user = Firebase.auth.currentUser
        val loc = cur.userLocation ?: Pair(cur.centerLat, cur.centerLng)
        val durationSec = ((captured?.durationMs ?: 0) / 1000.0)
        val caption = customCaption?.trim()?.takeIf { it.isNotBlank() }
            ?: if (captured != null) {
                "Voice PTT (${String.format("%.1fs", durationSec)}) on ${cur.activeChannel.name}"
            } else {
                "Radio check-in on ${cur.activeChannel.name}"
            }

        val localTx = RadioTransmission(
            id = "tx_${UUID.randomUUID().toString().take(8)}",
            senderId = user?.uid ?: "driver_self",
            senderName = user?.displayName ?: "Driver",
            vehicleName = cur.vehicleCallsign,
            text = caption,
            type = TransmissionType.VOICE_PTT,
            relativePositionText = "My Vehicle",
            channelId = cur.activeChannel.id,
            channelName = cur.activeChannel.name,
            latitude = loc.first,
            longitude = loc.second,
            hasAudio = captured != null,
            audioBase64 = captured?.audioBase64,
            audioDurationMs = captured?.durationMs ?: 0
        )
        appendLocalDispatch(localTx)

        viewModelScope.launch {
            val res = repository.publishRadioTransmission(
                senderName = user?.displayName ?: "Driver",
                vehicleName = cur.vehicleCallsign,
                channelId = cur.activeChannel.id,
                channelName = cur.activeChannel.name,
                text = caption,
                type = TransmissionType.VOICE_PTT,
                latitude = loc.first,
                longitude = loc.second,
                audioBase64 = captured?.audioBase64,
                audioDurationMs = captured?.durationMs ?: 0
            )
            _uiState.value = _uiState.value.copy(
                message = if (res.isSuccess) {
                    if (captured != null) "Voice radio broadcast sent" else "Radio check-in sent"
                } else {
                    "Radio saved locally (${res.exceptionOrNull()?.localizedMessage ?: "offline"})"
                }
            )
        }
    }

    fun toggleConferenceTalking() {
        if (_uiState.value.isConferenceTalking) {
            stopRadioPttAndSend()
        } else {
            startRadioPtt()
        }
    }

    fun toggleConferenceMute() {
        val next = !_uiState.value.isConferenceMuted
        if (next) {
            roadRadioAudioManager.stopPlayback()
        }
        _uiState.value = _uiState.value.copy(isConferenceMuted = next)
        awarenessEngine.speak(if (next) "Radio audio muted" else "Radio audio live")
        broadcastMyTelemetry()
    }

    fun sendQuickDispatch(phrase: QuickDispatchPhrase) {
        sendCustomRadioMessage(phrase.text, phrase.type)
    }

    fun sendCustomRadioMessage(
        rawText: String,
        type: TransmissionType = TransmissionType.GENERAL
    ) {
        val text = rawText.trim()
        if (text.isBlank()) return
        val state = _uiState.value
        val user = Firebase.auth.currentUser
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val localTx = RadioTransmission(
            id = "tx_${UUID.randomUUID().toString().take(8)}",
            senderId = user?.uid ?: "driver_self",
            senderName = user?.displayName ?: "Driver",
            vehicleName = state.vehicleCallsign,
            text = text,
            type = type,
            relativePositionText = "My Vehicle",
            channelId = state.activeChannel.id,
            channelName = state.activeChannel.name,
            latitude = loc.first,
            longitude = loc.second,
            hasAudio = false
        )
        appendLocalDispatch(localTx)
        _uiState.value = _uiState.value.copy(message = "Radio sent: \"$text\"")
        awarenessEngine.speak("Radio sent: $text")
        broadcastMyTelemetry()

        viewModelScope.launch {
            repository.publishRadioTransmission(
                senderName = user?.displayName ?: "Driver",
                vehicleName = state.vehicleCallsign,
                channelId = state.activeChannel.id,
                channelName = state.activeChannel.name,
                text = text,
                type = type,
                latitude = loc.first,
                longitude = loc.second
            )
        }
    }

    fun togglePlayRadioTransmission(tx: RadioTransmission) {
        val b64 = tx.audioBase64
        if (tx.hasAudio && !b64.isNullOrBlank()) {
            roadRadioAudioManager.togglePlayClip(tx.id, b64)
        } else {
            awarenessEngine.speak("${tx.senderName} says: ${tx.text}", flush = true)
        }
    }

    private fun appendLocalDispatch(tx: RadioTransmission) {
        _localRadioDispatches.value = (_localRadioDispatches.value + tx).takeLast(25)
        rebuildRadioFeed()
    }

    private fun handleIncomingRadioTransmissions(remoteList: List<RemoteRadioTransmission>) {
        val currentUid = Firebase.auth.currentUser?.uid
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)

        if (!hasSeededInitialRadioFeed) {
            remoteList.forEach { seenRemoteRadioIds.add(it.id) }
            hasSeededInitialRadioFeed = true
            return
        }

        var newlyReceived = 0
        remoteList.forEach { remote ->
            if (remote.id.isNotBlank() && seenRemoteRadioIds.add(remote.id)) {
                if (remote.userId != currentUid) {
                    val dist = RoadRadioHelper.calculateDistanceMeters(
                        loc.first, loc.second, remote.latitude, remote.longitude
                    )
                    val inRange = !state.radioProximityOnly || dist == Double.MAX_VALUE || dist <= state.radarRadiusMeters
                    if (inRange) {
                        newlyReceived++
                        if (!state.isConferenceMuted) {
                            val b64 = remote.audioBase64
                            if (remote.hasAudio && !b64.isNullOrBlank()) {
                                roadRadioAudioManager.enqueueVoiceClip(
                                    QueuedVoiceClip(
                                        clipId = remote.id,
                                        audioBase64 = b64,
                                        senderLabel = remote.senderName,
                                        isCallAudio = false
                                    )
                                )
                            } else if (remote.text.isNotBlank()) {
                                awarenessEngine.speak("${remote.senderName} on radio: ${remote.text}")
                            }
                        }
                    }
                }
            }
        }
        if (newlyReceived > 0) {
            _uiState.value = _uiState.value.copy(
                unreadRadioCount = _uiState.value.unreadRadioCount + newlyReceived
            )
        }
    }

    private fun rebuildRadioFeed() {
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val merged = RoadRadioHelper.mapAndFilterTransmissions(
            remoteList = _remoteRadioTransmissions.value,
            localFallback = _localRadioDispatches.value,
            userLat = loc.first,
            userLng = loc.second,
            activeChannelId = state.activeChannel.id,
            maxRadiusMeters = state.radarRadiusMeters,
            proximityOnly = state.radioProximityOnly
        )
        val displayFeed = if (merged.isEmpty()) SampleNearbyVehiclesData.sampleTransmissions else merged
        _uiState.value = _uiState.value.copy(recentTransmissions = displayFeed)
    }

    // --- DIRECT COLLEAGUE ROAD CALLING (FIRESTORE INTERCOM + PHONE FALLBACK) ---

    fun startColleagueCall(colleague: RoadColleague) {
        val targetUid = colleague.userId
        val user = Firebase.auth.currentUser
        if (targetUid == null || user == null) {
            _uiState.value = _uiState.value.copy(
                message = "In-app intercom requires an authenticated live app user on the road."
            )
            return
        }
        val currentCall = _uiState.value.activeRoadCall
        if (currentCall != null && !currentCall.isTerminated()) {
            _uiState.value = _uiState.value.copy(message = "Finish your active road call before starting another.")
            return
        }

        val state = _uiState.value
        viewModelScope.launch {
            val result = repository.initiateColleagueCall(
                calleeId = targetUid,
                callerName = user.displayName ?: "Driver",
                calleeName = colleague.name,
                callerVehicle = state.vehicleCallsign,
                calleeVehicle = colleague.vehicleName,
                channelLabel = "Direct Colleague Call (${colleague.distanceLabel})"
            )
            result.onSuccess { session ->
                _uiState.value = _uiState.value.copy(
                    activeRoadCall = session,
                    message = "Calling ${colleague.name} (${colleague.vehicleName})…"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    message = err.localizedMessage ?: "Unable to place road call"
                )
            }
        }
    }

    fun acceptIncomingCall() {
        val call = _uiState.value.activeRoadCall ?: return
        roadRadioAudioManager.stopIncomingRingtone()
        viewModelScope.launch {
            repository.updateColleagueCallStatus(call.id, RoadCallStatus.ACTIVE)
        }
    }

    fun declineIncomingCall() {
        val call = _uiState.value.activeRoadCall ?: return
        roadRadioAudioManager.stopIncomingRingtone()
        roadRadioAudioManager.playHangupChime()
        viewModelScope.launch {
            repository.updateColleagueCallStatus(call.id, RoadCallStatus.DECLINED)
            _uiState.value = _uiState.value.copy(
                activeRoadCall = null,
                isCallTalkActive = false,
                isContinuousCallMic = false,
                callDurationSeconds = 0
            )
        }
    }

    fun endActiveCall() {
        val call = _uiState.value.activeRoadCall ?: return
        stopCallMediaLoops()
        roadRadioAudioManager.playHangupChime()
        viewModelScope.launch {
            val nextStatus = if (call.callStatus() == RoadCallStatus.RINGING && call.calleeId == Firebase.auth.currentUser?.uid) {
                RoadCallStatus.DECLINED
            } else {
                RoadCallStatus.ENDED
            }
            repository.updateColleagueCallStatus(
                callId = call.id,
                newStatus = nextStatus,
                includeClearSpeaker = call.callStatus() == RoadCallStatus.ACTIVE
            )
            _uiState.value = _uiState.value.copy(
                activeRoadCall = null,
                isCallTalkActive = false,
                isContinuousCallMic = false,
                callDurationSeconds = 0,
                message = "Colleague call ended"
            )
        }
    }

    fun toggleCallMute() {
        val call = _uiState.value.activeRoadCall ?: return
        val uid = Firebase.auth.currentUser?.uid ?: return
        val isCaller = call.callerId == uid
        val newCallerMuted = if (isCaller) !call.callerMuted else call.callerMuted
        val newCalleeMuted = if (!isCaller) !call.calleeMuted else call.calleeMuted
        val nowMuted = if (isCaller) newCallerMuted else newCalleeMuted
        if (nowMuted) {
            continuousCallMicJob?.cancel()
            roadRadioAudioManager.cancelCapture()
            _uiState.value = _uiState.value.copy(isCallTalkActive = false, isContinuousCallMic = false)
        }
        viewModelScope.launch {
            repository.updateColleagueCallAudioState(
                callId = call.id,
                callerMuted = newCallerMuted,
                calleeMuted = newCalleeMuted,
                activeSpeakerId = if (nowMuted && call.activeSpeakerId == uid) "" else call.activeSpeakerId
            )
        }
    }

    fun toggleSpeakerphone() {
        roadRadioAudioManager.setSpeakerphone(!_uiState.value.isSpeakerphoneOn)
    }

    fun toggleCallTalkTurn() {
        val call = _uiState.value.activeRoadCall ?: return
        if (call.callStatus() != RoadCallStatus.ACTIVE) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (call.isLocalMuted(uid)) {
            _uiState.value = _uiState.value.copy(message = "Unmute your mic before talking")
            return
        }

        if (_uiState.value.isCallTalkActive) {
            val captured = roadRadioAudioManager.stopCaptureAndEncode()
            _uiState.value = _uiState.value.copy(isCallTalkActive = false)
            viewModelScope.launch {
                if (captured != null) {
                    val seq = ++callAudioSequence
                    repository.sendCallAudioChunk(
                        callId = call.id,
                        senderName = Firebase.auth.currentUser?.displayName ?: "Driver",
                        participantIds = call.participantIds,
                        audioBase64 = captured.audioBase64,
                        durationMs = captured.durationMs,
                        sequenceNumber = seq
                    )
                }
                repository.updateColleagueCallAudioState(
                    callId = call.id,
                    callerMuted = call.callerMuted,
                    calleeMuted = call.calleeMuted,
                    activeSpeakerId = ""
                )
            }
        } else {
            val started = roadRadioAudioManager.startCapture("call_turn")
            if (!started) {
                _uiState.value = _uiState.value.copy(message = "Microphone unavailable on this device")
                return
            }
            _uiState.value = _uiState.value.copy(isCallTalkActive = true)
            viewModelScope.launch {
                repository.updateColleagueCallAudioState(
                    callId = call.id,
                    callerMuted = call.callerMuted,
                    calleeMuted = call.calleeMuted,
                    activeSpeakerId = uid
                )
            }
        }
    }

    fun toggleContinuousCallMic() {
        val call = _uiState.value.activeRoadCall ?: return
        if (call.callStatus() != RoadCallStatus.ACTIVE) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (_uiState.value.isContinuousCallMic) {
            continuousCallMicJob?.cancel()
            continuousCallMicJob = null
            roadRadioAudioManager.cancelCapture()
            _uiState.value = _uiState.value.copy(isContinuousCallMic = false, isCallTalkActive = false)
            viewModelScope.launch {
                repository.updateColleagueCallAudioState(call.id, call.callerMuted, call.calleeMuted, "")
            }
            return
        }
        if (call.isLocalMuted(uid)) {
            _uiState.value = _uiState.value.copy(message = "Unmute your mic for hands-free call audio")
            return
        }
        _uiState.value = _uiState.value.copy(isContinuousCallMic = true, isCallTalkActive = true)
        continuousCallMicJob?.cancel()
        continuousCallMicJob = viewModelScope.launch {
            repository.updateColleagueCallAudioState(call.id, call.callerMuted, call.calleeMuted, uid)
            while (isActive) {
                val latestCall = _uiState.value.activeRoadCall ?: break
                if (latestCall.callStatus() != RoadCallStatus.ACTIVE || latestCall.isLocalMuted(uid)) break
                val started = roadRadioAudioManager.startCapture("call_stream")
                if (!started) {
                    _uiState.value = _uiState.value.copy(
                        isContinuousCallMic = false,
                        isCallTalkActive = false,
                        message = "Microphone capture unavailable"
                    )
                    break
                }
                delay(2200L)
                val captured = roadRadioAudioManager.stopCaptureAndEncode() ?: continue
                val seq = ++callAudioSequence
                repository.sendCallAudioChunk(
                    callId = latestCall.id,
                    senderName = Firebase.auth.currentUser?.displayName ?: "Driver",
                    participantIds = latestCall.participantIds,
                    audioBase64 = captured.audioBase64,
                    durationMs = captured.durationMs,
                    sequenceNumber = seq
                )
            }
        }
    }

    fun buildDialPhoneIntent(phoneNumber: String): Intent {
        val clean = phoneNumber.trim()
        return Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
    }

    private fun handleRoadCallStateUpdate(call: RoadCallSession?, currentUid: String?) {
        if (call == null || call.isTerminated()) {
            if (_uiState.value.activeRoadCall != null) {
                stopCallMediaLoops()
                roadRadioAudioManager.playHangupChime()
                val reason = when (call?.callStatus()) {
                    RoadCallStatus.DECLINED -> "Colleague declined the call"
                    RoadCallStatus.MISSED -> "Call missed"
                    else -> "Colleague call ended"
                }
                _uiState.value = _uiState.value.copy(
                    activeRoadCall = null,
                    isCallTalkActive = false,
                    isContinuousCallMic = false,
                    callDurationSeconds = 0,
                    message = reason
                )
            }
            observedCallId = null
            return
        }

        val previousStatus = _uiState.value.activeRoadCall?.takeIf { it.id == call.id }?.callStatus()
        val newStatus = call.callStatus()
        _uiState.value = _uiState.value.copy(activeRoadCall = call)

        if (newStatus == RoadCallStatus.RINGING && call.calleeId == currentUid) {
            roadRadioAudioManager.startIncomingRingtone()
            if (lastAnnouncedRingingCallId != call.id) {
                lastAnnouncedRingingCallId = call.id
                awarenessEngine.speak("Incoming road call from ${call.callerName}", flush = true)
            }
        } else {
            roadRadioAudioManager.stopIncomingRingtone()
        }

        if (newStatus == RoadCallStatus.ACTIVE) {
            if (previousStatus != RoadCallStatus.ACTIVE) {
                roadRadioAudioManager.playConnectedChime()
                callAudioSequence = 0
                startCallTimerLoop()
            }
            if (observedCallId != call.id) {
                observedCallId = call.id
                startObservingCallAudioChunks(call.id, currentUid)
            }
        }
    }

    private fun startCallTimerLoop() {
        callTimerJob?.cancel()
        val startedMs = System.currentTimeMillis()
        callTimerJob = viewModelScope.launch {
            while (isActive && _uiState.value.activeRoadCall?.callStatus() == RoadCallStatus.ACTIVE) {
                val secs = ((System.currentTimeMillis() - startedMs) / 1000L).toInt().coerceAtLeast(0)
                _uiState.value = _uiState.value.copy(callDurationSeconds = secs)
                delay(1000L)
            }
        }
    }

    private fun startObservingCallAudioChunks(callId: String, currentUid: String?) {
        callChunksJob?.cancel()
        seenCallChunkIds.clear()
        hasSeededCallChunks = false
        callChunksJob = viewModelScope.launch {
            repository.observeCallAudioChunks(callId).collect { chunks ->
                if (!hasSeededCallChunks) {
                    chunks.forEach { seenCallChunkIds.add(it.id) }
                    hasSeededCallChunks = true
                    return@collect
                }
                chunks.forEach { chunk ->
                    if (chunk.id.isNotBlank() && seenCallChunkIds.add(chunk.id)) {
                        if (chunk.senderId != currentUid && chunk.audioBase64.isNotBlank()) {
                            roadRadioAudioManager.enqueueVoiceClip(
                                QueuedVoiceClip(
                                    clipId = chunk.id,
                                    audioBase64 = chunk.audioBase64,
                                    senderLabel = chunk.senderName,
                                    isCallAudio = true
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun stopCallMediaLoops() {
        roadRadioAudioManager.stopIncomingRingtone()
        continuousCallMicJob?.cancel()
        continuousCallMicJob = null
        callChunksJob?.cancel()
        callChunksJob = null
        callTimerJob?.cancel()
        callTimerJob = null
        observedCallId = null
        if (_uiState.value.isCallTalkActive) {
            roadRadioAudioManager.cancelCapture()
        }
    }

    fun setSelectedNavigationTab(tab: Int) {
        _uiState.value = _uiState.value.copy(selectedNavigationTab = tab)
    }

    fun toggleOvertakingGuard() {
        _uiState.value = _uiState.value.copy(showOvertakingGuard = !_uiState.value.showOvertakingGuard)
    }

    fun speakOvertakingSafetyCheck() {
        refreshNearbyDrivers()
        val state = _uiState.value
        val assessment = state.overtakingAssessment ?: return
        val spoken = OvertakingSafetyAdvisor.buildSpokenGuidance(assessment, state.currentSpeedKmh)
        _uiState.value = state.copy(showOvertakingGuard = true)
        awarenessEngine.speak(spoken, flush = true)
    }

    fun speakNearbyDriverTelemetry(driver: NearbyDriver) {
        val posLabel = driver.relativePosition.label.lowercase()
        val slowWarning = if (driver.relativePosition == RelativePosition.AHEAD && driver.speedKmh <= 25.0) {
            " Slow moving traffic ahead."
        } else ""
        val summary = "${driver.vehicleName} driven by ${driver.driverName} is ${driver.formattedDistance} $posLabel moving at ${driver.speedKmh.toInt()} kilometers per hour.$slowWarning"
        _uiState.value = _uiState.value.copy(
            showOvertakingGuard = true,
            message = "${driver.vehicleName}: ${driver.speedKmh.toInt()} km/h • ${driver.formattedDistance} ${driver.relativePosition.label}"
        )
        awarenessEngine.speak(summary, flush = true)
    }

    fun refreshNearbyDrivers() {
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val mergedList = mutableListOf<NearbyDriver>()

        // In Drive Simulation Mode, project simulated traffic along the active route corridor
        val activeCorridor = activeRouteCorridor
        if (state.isDriveSimulatorActive && activeCorridor != null && corridorTrafficStates.isNotEmpty()) {
            mergedList.addAll(
                SampleNearbyVehiclesData.projectCorridorVehicles(
                    vehicles = corridorTrafficStates,
                    corridor = activeCorridor,
                    driverLat = loc.first,
                    driverLng = loc.second,
                    driverHeading = state.vehicleHeading
                )
            )
        } else if (state.isDriveSimulatorActive) {
            mergedList.addAll(
                SampleNearbyVehiclesData.generateNearbyFleet(
                    driverLat = loc.first,
                    driverLng = loc.second,
                    driverHeading = state.vehicleHeading,
                    roadSpeedLimit = state.activeSpeedLimitKmh
                )
            )
        }

        // Always merge live connected app user beacons from Firestore
        val companionList = _companionLocations.value
        val currentUid = Firebase.auth.currentUser?.uid ?: ""
        companionList.filter { it.userId != currentUid && (it.latitude != 0.0 || it.longitude != 0.0) }.forEach { beacon ->
            val nearby = NearbyDriver.calculateRelativeTelemetry(
                driverLat = loc.first,
                driverLng = loc.second,
                driverHeading = state.vehicleHeading,
                targetLat = beacon.latitude,
                targetLng = beacon.longitude,
                targetSpeed = beacon.speedKmh.coerceAtLeast(0.0),
                targetSpeedLimit = if (beacon.speedLimitKmh > 0) beacon.speedLimitKmh else state.activeSpeedLimitKmh,
                targetHeading = beacon.heading,
                id = beacon.userId,
                driverName = beacon.userName.ifBlank { "Road User" },
                vehicleName = beacon.vehicleName.ifBlank { "App Vehicle" },
                channelId = beacon.channelId.ifBlank { "Channel 19" },
                isTalking = beacon.isTalking,
                isMuted = beacon.isMuted,
                isVerifiedCompanion = true
            )
            mergedList.removeAll { it.id == nearby.id }
            mergedList.add(nearby)
        }

        val assessment = OvertakingSafetyAdvisor.evaluate(
            userSpeedKmh = state.currentSpeedKmh,
            speedLimitKmh = state.activeSpeedLimitKmh,
            userLat = loc.first,
            userLng = loc.second,
            nearbyDrivers = mergedList,
            roadHazards = state.roadHazards,
            maxRangeMeters = state.radarRadiusMeters
        )

        val now = System.currentTimeMillis()
        if ((state.isDeviceMoving || state.currentSpeedKmh >= 15) &&
            assessment.verdict == OvertakingVerdict.DANGER_DO_NOT_PASS &&
            assessment.oncomingOrSideConflict != null &&
            (now - lastOvertakeWarningMs) > 12000L
        ) {
            lastOvertakeWarningMs = now
            awarenessEngine.speak(assessment.headline + ". " + assessment.detail, flush = true)
        }

        _uiState.value = _uiState.value.copy(
            nearbyDrivers = mergedList,
            overtakingAssessment = assessment
        )
    }

    fun broadcastMyTelemetry() {
        if (!_uiState.value.isBroadcastingTelemetry) return
        val user = Firebase.auth.currentUser ?: return
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        lastBroadcastTimeMs = System.currentTimeMillis()
        lastBroadcastLat = loc.first
        lastBroadcastLng = loc.second
        viewModelScope.launch {
            repository.updateCompanionLocation(
                itineraryId = state.activeItinerary?.id ?: "global_convoy",
                latitude = loc.first,
                longitude = loc.second,
                userName = user.displayName ?: "Driver",
                speedKmh = state.currentSpeedKmh.toDouble(),
                heading = state.vehicleHeading,
                speedLimitKmh = state.activeSpeedLimitKmh,
                vehicleName = state.vehicleCallsign,
                channelId = state.activeChannel.name,
                isTalking = state.isConferenceTalking,
                isMuted = state.isConferenceMuted
            )
        }
    }

    // --- MAP & PINS ---

    fun onPanZoom(dx: Float, dy: Float, zoomFactor: Float) {
        val current = _uiState.value
        val newZoom = (current.zoom + (zoomFactor - 1f) * 1.5).coerceIn(3.0, 18.0)

        val (newCenterLat, newCenterLng) = MapProjection.unproject(
            (500f - dx), (500f - dy),
            current.centerLat, current.centerLng,
            current.zoom, 1000f, 1000f
        )

        _uiState.value = current.copy(
            centerLat = newCenterLat,
            centerLng = newCenterLng,
            zoom = newZoom
        )
    }

    fun flyTo(lat: Double, lng: Double, zoom: Double = 10.5) {
        _uiState.value = _uiState.value.copy(
            centerLat = lat,
            centerLng = lng,
            zoom = zoom
        )
        evaluateCurrentPosition()
    }

    fun updateUserLocation(
        lat: Double,
        lng: Double,
        centerMap: Boolean = false,
        speedMps: Float? = null,
        hasSpeed: Boolean = false,
        bearingDeg: Float? = null,
        hasBearing: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        val cur = _uiState.value
        val isSensorMoving = motionTracker.isDeviceMoving.value

        val liveSpeedKmh = DeviceMotionTracker.computeLiveSpeedKmh(
            hasGpsSpeed = hasSpeed && speedMps != null,
            gpsSpeedMps = speedMps ?: 0f,
            prevLat = prevGpsLat,
            prevLng = prevGpsLng,
            prevTimestampMs = prevGpsTimeMs,
            curLat = lat,
            curLng = lng,
            curTimestampMs = now,
            isSensorMoving = isSensorMoving
        )

        val liveHeading = DeviceMotionTracker.computeHeadingDegrees(
            hasBearing = hasBearing && bearingDeg != null,
            gpsBearing = bearingDeg ?: 0f,
            prevLat = prevGpsLat,
            prevLng = prevGpsLng,
            curLat = lat,
            curLng = lng,
            fallbackHeading = cur.vehicleHeading
        )

        val movedFromBroadcastM = if (lastBroadcastLat != null && lastBroadcastLng != null) {
            DeviceMotionTracker.haversineMeters(lastBroadcastLat!!, lastBroadcastLng!!, lat, lng)
        } else {
            Double.MAX_VALUE
        }

        prevGpsLat = lat
        prevGpsLng = lng
        prevGpsTimeMs = now

        val movingNow = isSensorMoving || liveSpeedKmh >= 3

        _uiState.value = cur.copy(
            userLocation = Pair(lat, lng),
            centerLat = if (centerMap || movingNow) lat else cur.centerLat,
            centerLng = if (centerMap || movingNow) lng else cur.centerLng,
            zoom = if (centerMap) 15.5 else cur.zoom,
            currentSpeedKmh = if (cur.isDriveSimulatorActive) cur.currentSpeedKmh else liveSpeedKmh,
            vehicleHeading = if (cur.isDriveSimulatorActive) cur.vehicleHeading else liveHeading,
            isDeviceMoving = movingNow
        )

        evaluateCurrentPosition()

        if (cur.isBroadcastingTelemetry &&
            (now - lastBroadcastTimeMs >= 2500L || movedFromBroadcastM >= 10.0)
        ) {
            broadcastMyTelemetry()
        }

        if (cur.isSosActive && cur.activeSosIncidentId != null) {
            val alertId = cur.activeSosIncidentId
            val mapsUrl = SosLocationSharer.buildGoogleMapsUrl(lat, lng)
            val updatedSpeed = if (cur.isDriveSimulatorActive) cur.currentSpeedKmh else liveSpeedKmh
            val elapsed = _uiState.value.sosRecordingSeconds
            val contacts = emergencyContacts.value
            val summary = if (contacts.isEmpty()) "Cloud & Convoy Responders" else contacts.joinToString(", ") { it.name }
            viewModelScope.launch {
                sosRepository.saveOrUpdateIncident(
                    SosIncidentEntity(
                        id = alertId,
                        startedAt = activeSosStartedAtMs.takeIf { it > 0L } ?: now,
                        endedAt = null,
                        latitude = lat,
                        longitude = lng,
                        speedKmh = updatedSpeed,
                        audioFilePath = activeSosAudioPath,
                        durationSeconds = elapsed,
                        sharedContactsSummary = summary,
                        sharedContactsCount = contacts.size,
                        mapsShareUrl = mapsUrl,
                        status = "ACTIVE"
                    )
                )
                if (now - lastSosRemoteUpdateMs >= 3000L) {
                    lastSosRemoteUpdateMs = now
                    repository.updateSosLiveLocation(
                        alertId = alertId,
                        latitude = lat,
                        longitude = lng,
                        speedKmh = updatedSpeed,
                        heading = liveHeading,
                        mapsUrl = mapsUrl,
                        durationSeconds = elapsed
                    )
                }
            }
        }
    }

    // --- SOS EMERGENCY BUTTON, LIVE LOCATION SHARING & INCIDENT AUDIO DOCUMENTATION ---

    fun triggerSosEmergency() {
        val currentState = _uiState.value
        if (currentState.isSosActive) return

        // Release mic from speech recognition before starting MediaRecorder
        if (currentState.isHandsFreeServiceActive) {
            stopHandsFreeDrivingService()
        }
        if (currentState.isListeningForVoice || voiceCommandManager.isListening.value) {
            voiceCommandManager.stopListening()
        }

        val stateAfterMicRelease = _uiState.value
        val alertId = "sos_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val loc = stateAfterMicRelease.userLocation ?: Pair(stateAfterMicRelease.centerLat, stateAfterMicRelease.centerLng)
        val mapsUrl = SosLocationSharer.buildGoogleMapsUrl(loc.first, loc.second)
        val now = System.currentTimeMillis()
        val contacts = emergencyContacts.value
        val contactsSummary = if (contacts.isEmpty()) {
            "Cloud & Convoy Responders"
        } else {
            contacts.joinToString(", ") { it.name }
        }
        val driverName = Firebase.auth.currentUser?.displayName ?: stateAfterMicRelease.vehicleCallsign

        val audioPath = incidentAudioRecorder.startRecording(alertId)
        activeSosStartedAtMs = now
        activeSosAudioPath = audioPath
        lastSosRemoteUpdateMs = now

        val sosRadioTx = RadioTransmission(
            id = "tx_${UUID.randomUUID().toString().take(6)}",
            senderId = Firebase.auth.currentUser?.uid ?: "driver_self",
            senderName = driverName,
            vehicleName = stateAfterMicRelease.vehicleCallsign,
            text = "[SOS EMERGENCY] Live location shared: $mapsUrl",
            type = TransmissionType.HAZARD_ALERT,
            relativePositionText = "My Vehicle"
        )

        _uiState.value = stateAfterMicRelease.copy(
            isSosActive = true,
            activeSosIncidentId = alertId,
            sosRecordingSeconds = 0,
            isSosRecordingAudio = audioPath != null,
            sosLastSharedSummary = contactsSummary,
            recentTransmissions = stateAfterMicRelease.recentTransmissions + sosRadioTx,
            message = "SOS active — sharing live location & recording incident audio"
        )

        viewModelScope.launch {
            sosRepository.saveOrUpdateIncident(
                SosIncidentEntity(
                    id = alertId,
                    startedAt = now,
                    endedAt = null,
                    latitude = loc.first,
                    longitude = loc.second,
                    speedKmh = stateAfterMicRelease.currentSpeedKmh,
                    audioFilePath = audioPath,
                    durationSeconds = 0,
                    sharedContactsSummary = contactsSummary,
                    sharedContactsCount = contacts.size,
                    mapsShareUrl = mapsUrl,
                    status = "ACTIVE"
                )
            )
            repository.publishSosAlert(
                alertId = alertId,
                driverName = driverName,
                latitude = loc.first,
                longitude = loc.second,
                speedKmh = stateAfterMicRelease.currentSpeedKmh,
                heading = stateAfterMicRelease.vehicleHeading,
                mapsUrl = mapsUrl,
                sharedContactNames = contacts.map { it.name },
                audioRecorded = audioPath != null
            )
        }
        broadcastMyTelemetry()
    }

    fun stopSosEmergency() {
        val state = _uiState.value
        val alertId = state.activeSosIncidentId ?: return
        val (recordedPath, durationSec) = incidentAudioRecorder.stopRecording()
        val finalAudioPath = recordedPath ?: activeSosAudioPath
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val mapsUrl = SosLocationSharer.buildGoogleMapsUrl(loc.first, loc.second)
        val contacts = emergencyContacts.value
        val contactsSummary = if (contacts.isEmpty()) {
            "Cloud & Convoy Responders"
        } else {
            contacts.joinToString(", ") { it.name }
        }
        val startedAt = activeSosStartedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
        val endedAt = System.currentTimeMillis()

        activeSosStartedAtMs = 0L
        activeSosAudioPath = null

        _uiState.value = state.copy(
            isSosActive = false,
            activeSosIncidentId = null,
            isSosRecordingAudio = false,
            sosRecordingSeconds = durationSec,
            sosAudioAmplitude = 0,
            message = "SOS incident saved (${SosLocationSharer.formatDuration(durationSec)})"
        )

        viewModelScope.launch {
            sosRepository.saveOrUpdateIncident(
                SosIncidentEntity(
                    id = alertId,
                    startedAt = startedAt,
                    endedAt = endedAt,
                    latitude = loc.first,
                    longitude = loc.second,
                    speedKmh = state.currentSpeedKmh,
                    audioFilePath = finalAudioPath,
                    durationSeconds = durationSec,
                    sharedContactsSummary = contactsSummary,
                    sharedContactsCount = contacts.size,
                    mapsShareUrl = mapsUrl,
                    status = "COMPLETED"
                )
            )
            repository.resolveSosAlert(
                alertId = alertId,
                durationSeconds = durationSec,
                audioRecorded = finalAudioPath != null
            )
        }
    }

    fun addEmergencyContact(
        name: String,
        phoneNumber: String,
        relationship: String = "Family",
        isPrimary: Boolean = false
    ) {
        val cleanName = name.trim()
        val cleanPhone = phoneNumber.trim()
        if (cleanName.isBlank() || cleanPhone.length < 3) return
        val remoteId = "ec_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        viewModelScope.launch {
            val entity = EmergencyContactEntity(
                remoteId = remoteId,
                name = cleanName,
                phoneNumber = cleanPhone,
                relationship = relationship.trim().ifBlank { "Family" },
                isPrimary = isPrimary
            )
            sosRepository.saveContact(entity)
            repository.syncEmergencyContact(
                contactId = remoteId,
                contact = RemoteEmergencyContact(
                    id = remoteId,
                    name = entity.name,
                    phoneNumber = entity.phoneNumber,
                    relationship = entity.relationship,
                    primaryContact = entity.isPrimary
                )
            )
            _uiState.value = _uiState.value.copy(
                message = "Saved SOS emergency contact: ${entity.name}"
            )
        }
    }

    fun togglePrimaryEmergencyContact(contact: EmergencyContactEntity) {
        val nextPrimary = !contact.isPrimary
        viewModelScope.launch {
            sosRepository.updateContact(contact.copy(isPrimary = nextPrimary))
            if (contact.remoteId.isNotBlank()) {
                repository.updateRemoteEmergencyContactPrimary(contact.remoteId, nextPrimary)
            }
        }
    }

    fun deleteEmergencyContact(contact: EmergencyContactEntity) {
        viewModelScope.launch {
            sosRepository.deleteContact(contact.id)
            if (contact.remoteId.isNotBlank()) {
                repository.deleteRemoteEmergencyContact(contact.remoteId)
            }
            _uiState.value = _uiState.value.copy(
                message = "Removed ${contact.name} from emergency contacts"
            )
        }
    }

    fun togglePlayIncidentAudio(incident: SosIncidentEntity) {
        val started = incidentAudioPlayer.togglePlay(incident.id, incident.audioFilePath)
        if (!started && incidentAudioPlayer.playingIncidentId.value == null && incident.audioFilePath != null) {
            _uiState.value = _uiState.value.copy(message = "Stopped or unavailable audio playback")
        }
    }

    fun deleteSosIncident(incident: SosIncidentEntity) {
        if (incidentAudioPlayer.playingIncidentId.value == incident.id) {
            incidentAudioPlayer.stop()
        }
        viewModelScope.launch {
            incident.audioFilePath?.let { path ->
                try {
                    java.io.File(path).delete()
                } catch (_: Exception) {
                }
            }
            sosRepository.deleteIncident(incident.id)
            _uiState.value = _uiState.value.copy(message = "Deleted SOS incident log")
        }
    }

    fun buildCurrentSosSmsIntent(): Intent {
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val driverName = Firebase.auth.currentUser?.displayName ?: state.vehicleCallsign
        val msg = SosLocationSharer.buildEmergencyMessage(
            driverName = driverName,
            lat = loc.first,
            lng = loc.second,
            speedKmh = state.currentSpeedKmh,
            activeRouteTitle = state.activeItinerary?.title,
            isRecordingAudio = state.isSosRecordingAudio || state.isSosActive
        )
        return SosLocationSharer.buildSmsComposerIntent(emergencyContacts.value, msg)
    }

    fun buildCurrentSosShareIntent(incident: SosIncidentEntity? = null): Intent {
        val state = _uiState.value
        val driverName = Firebase.auth.currentUser?.displayName ?: state.vehicleCallsign
        val lat = incident?.latitude ?: state.userLocation?.first ?: state.centerLat
        val lng = incident?.longitude ?: state.userLocation?.second ?: state.centerLng
        val speed = incident?.speedKmh ?: state.currentSpeedKmh
        val msg = SosLocationSharer.buildEmergencyMessage(
            driverName = driverName,
            lat = lat,
            lng = lng,
            speedKmh = speed,
            activeRouteTitle = state.activeItinerary?.title,
            isRecordingAudio = incident?.audioFilePath != null || state.isSosRecordingAudio
        )
        return SosLocationSharer.buildShareLocationIntent(msg)
    }

    fun pinCurrentUserLocation(
        lat: Double,
        lng: Double,
        title: String = "My Pinned Location"
    ) {
        viewModelScope.launch {
            val formattedCoords = "${String.format("%.4f", lat)}, ${String.format("%.4f", lng)}"
            val spot = FavoriteSpotEntity(
                title = title,
                notes = "Pinned from current user location ($formattedCoords)",
                category = "Current Location",
                latitude = lat,
                longitude = lng,
                customIcon = CustomMarkerIcon.STAR.id,
                markerColorHex = "#1B4D3E"
            )
            val newId = localFavoritesRepository.saveFavorite(spot)
            val savedSpot = spot.copy(id = newId)
            _uiState.value = _uiState.value.copy(
                userLocation = Pair(lat, lng),
                centerLat = lat,
                centerLng = lng,
                zoom = 14.5,
                selectedFavoriteSpot = savedSpot,
                selectedPin = null,
                message = "Pinned current location ($formattedCoords)"
            )
        }
    }

    fun setMapLayer(layer: MapLayerType) {
        _uiState.value = _uiState.value.copy(mapLayer = layer)
    }

    fun setFilterCategory(category: String) {
        _uiState.value = _uiState.value.copy(filterCategory = category)
    }

    fun selectPin(pin: TravelPin?) {
        _uiState.value = _uiState.value.copy(
            selectedPin = pin,
            selectedWaypoint = null,
            selectedFavoriteSpot = null
        )
        if (pin != null) {
            flyTo(pin.latitude, pin.longitude, 12.0)
        }
    }

    fun selectFavoriteSpot(spot: FavoriteSpotEntity?) {
        _uiState.value = _uiState.value.copy(
            selectedFavoriteSpot = spot,
            selectedPin = null,
            selectedWaypoint = null
        )
        if (spot != null) {
            flyTo(spot.latitude, spot.longitude, 12.5)
        }
    }

    fun saveFavoriteSpot(
        title: String,
        notes: String,
        category: String,
        lat: Double,
        lng: Double,
        icon: CustomMarkerIcon,
        colorHex: String
    ) {
        viewModelScope.launch {
            val spot = FavoriteSpotEntity(
                title = title,
                notes = notes,
                category = category,
                latitude = lat,
                longitude = lng,
                customIcon = icon.id,
                markerColorHex = colorHex
            )
            val newId = localFavoritesRepository.saveFavorite(spot)
            val savedSpot = spot.copy(id = newId)
            _uiState.value = _uiState.value.copy(
                selectedFavoriteSpot = savedSpot,
                message = "Saved \"$title\" to local Room database!"
            )
        }
    }

    fun deleteFavoriteSpot(id: Long) {
        viewModelScope.launch {
            localFavoritesRepository.deleteFavoriteById(id)
            if (_uiState.value.selectedFavoriteSpot?.id == id) {
                _uiState.value = _uiState.value.copy(selectedFavoriteSpot = null)
            }
            _uiState.value = _uiState.value.copy(message = "Removed favorite spot from Room database")
        }
    }

    fun selectWaypoint(waypoint: Waypoint?) {
        _uiState.value = _uiState.value.copy(selectedWaypoint = waypoint, selectedPin = null)
        if (waypoint != null) {
            flyTo(waypoint.latitude, waypoint.longitude, 12.0)
        }
    }

    fun selectItinerary(itinerary: RoadTripItinerary?) {
        if (_uiState.value.isDriveSimulatorActive) {
            stopDriveSimulator()
        }
        _uiState.value = _uiState.value.copy(activeItinerary = itinerary)
        if (itinerary != null) {
            val waypoints = itinerary.getTypedWaypoints()
            if (waypoints.isNotEmpty()) {
                val first = waypoints.first()
                _uiState.value = _uiState.value.copy(
                    userLocation = Pair(first.latitude, first.longitude)
                )
                flyTo(first.latitude, first.longitude, 10.5)
            }
            observeCompanionsForTrip(itinerary.id)
            updateTravelProgress()
            viewModelScope.launch {
                offlineCacheRepository.cacheItinerary(itinerary)
            }
        } else {
            updateTravelProgress()
        }
    }

    private fun observeCompanionsForTrip(itineraryId: String) {
        viewModelScope.launch {
            repository.observeCompanionLocations(itineraryId).collect {
                _companionLocations.value = it
            }
        }
    }

    fun createNewPin(
        title: String,
        category: String,
        description: String,
        lat: Double,
        lng: Double,
        rating: Double,
        tags: List<String>,
        shared: Boolean
    ) {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            val author = user?.displayName?.ifBlank { "Explorer" } ?: "Explorer"
            val shareCode = "PIN-${(1000..9999).random()}"

            val newPin = TravelPin(
                title = title,
                category = category,
                description = description,
                latitude = lat,
                longitude = lng,
                rating = rating,
                tags = tags,
                shared = shared,
                authorName = author,
                shareCode = shareCode
            )

            val result = repository.createPin(newPin)
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(
                    message = "Pin added successfully!",
                    selectedPin = newPin.copy(id = result.getOrNull() ?: "")
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    message = "Failed to create pin: ${result.exceptionOrNull()?.localizedMessage}"
                )
            }
        }
    }

    fun deletePin(pinId: String) {
        viewModelScope.launch {
            val result = repository.deletePin(pinId)
            if (result.isSuccess) {
                _uiState.value = _uiState.value.copy(
                    selectedPin = null,
                    message = "Pin deleted"
                )
            }
        }
    }

    fun createNewItinerary(
        title: String,
        description: String,
        startDate: String,
        endDate: String,
        waypoints: List<Waypoint>
    ) {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            val author = user?.displayName ?: "RoadTripper"
            val shareCode = "TRIP-${(1000..9999).random()}"

            var totalKm = 0.0
            for (i in 0 until waypoints.size - 1) {
                val p1 = waypoints[i]
                val p2 = waypoints[i + 1]
                totalKm += MapProjection.calculateDistanceKm(p1.latitude, p1.longitude, p2.latitude, p2.longitude)
            }
            val estHours = totalKm / 65.0

            val itinerary = RoadTripItinerary(
                title = title,
                description = description,
                startDate = startDate,
                endDate = endDate,
                waypoints = waypoints.map { it.toMap() },
                totalDistanceKm = Math.round(totalKm * 10.0) / 10.0,
                estimatedDurationHours = Math.round(estHours * 10.0) / 10.0,
                sharedWithUserIds = listOf(user?.uid ?: ""),
                shareCode = shareCode,
                authorName = author
            )

            val result = repository.createItinerary(itinerary)
            if (result.isSuccess) {
                val created = itinerary.copy(id = result.getOrNull() ?: "local_${UUID.randomUUID()}")
                offlineCacheRepository.cacheItinerary(created)
                _uiState.value = _uiState.value.copy(
                    activeItinerary = created,
                    message = "Road trip '$title' created & cached offline!"
                )
            } else {
                val localTrip = itinerary.copy(id = "offline_${UUID.randomUUID()}")
                offlineCacheRepository.cacheItinerary(localTrip)
                _uiState.value = _uiState.value.copy(
                    activeItinerary = localTrip,
                    message = "Saved '$title' locally in Room for offline use!"
                )
            }
        }
    }

    fun addWaypointToActiveItinerary(name: String, category: String, lat: Double, lng: Double, notes: String) {
        val active = _uiState.value.activeItinerary ?: return
        viewModelScope.launch {
            val currentWps = active.getTypedWaypoints()
            val newWp = Waypoint(
                id = UUID.randomUUID().toString(),
                name = name,
                category = category,
                latitude = lat,
                longitude = lng,
                orderIndex = currentWps.size,
                stopNotes = notes
            )
            val updatedList = currentWps + newWp

            var totalKm = 0.0
            for (i in 0 until updatedList.size - 1) {
                val p1 = updatedList[i]
                val p2 = updatedList[i + 1]
                totalKm += MapProjection.calculateDistanceKm(p1.latitude, p1.longitude, p2.latitude, p2.longitude)
            }
            val estHours = totalKm / 65.0

            val updatedItinerary = active.copy(
                waypoints = updatedList.map { it.toMap() },
                totalDistanceKm = Math.round(totalKm * 10.0) / 10.0,
                estimatedDurationHours = Math.round(estHours * 10.0) / 10.0
            )

            _uiState.value = _uiState.value.copy(activeItinerary = updatedItinerary)
            updateTravelProgress()
            offlineCacheRepository.cacheItinerary(updatedItinerary)
            if (active.id.isNotBlank() && !active.id.startsWith("preset_") && !active.id.startsWith("offline_")) {
                repository.updateItinerary(updatedItinerary)
            }
        }
    }

    fun joinTripByShareCode(code: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = repository.joinSharedTripByCode(code)
            if (result.isSuccess) {
                val trip = result.getOrNull()
                if (trip != null) {
                    selectItinerary(trip)
                    onDone(true, "Joined trip: ${trip.title}")
                } else {
                    onDone(false, "No road trip found matching code '$code'")
                }
            } else {
                onDone(false, result.exceptionOrNull()?.localizedMessage ?: "Failed to join trip")
            }
        }
    }

    fun updateLiveBeacon(lat: Double, lng: Double) {
        val active = _uiState.value.activeItinerary ?: return
        val user = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            repository.updateCompanionLocation(
                itineraryId = active.id,
                latitude = lat,
                longitude = lng,
                userName = user.displayName ?: "Traveler"
            )
        }
    }

    fun cacheItineraryOffline(itinerary: RoadTripItinerary) {
        if (itinerary.id.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(cachingItineraryId = itinerary.id)
            try {
                offlineCacheRepository.cacheItinerary(itinerary)
                val waypoints = itinerary.getTypedWaypoints()
                val tilesCount = tileManager.prefetchRouteCorridorTiles(
                    waypoints = waypoints,
                    layer = _uiState.value.mapLayer,
                    itineraryId = itinerary.id
                )
                _uiState.value = _uiState.value.copy(
                    cachingItineraryId = null,
                    message = "Cached '${itinerary.title}' (${waypoints.size} coords, $tilesCount map tiles) in Room"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    cachingItineraryId = null,
                    message = "Saved '${itinerary.title}' route coordinates offline"
                )
            }
        }
    }

    fun removeOfflineItinerary(itineraryId: String) {
        viewModelScope.launch {
            offlineCacheRepository.deleteCachedItinerary(itineraryId)
            tileManager.clearCache()
            _uiState.value = _uiState.value.copy(
                message = "Removed itinerary from offline Room cache"
            )
        }
    }

    fun clearOfflineTileCache() {
        viewModelScope.launch {
            offlineCacheRepository.clearAllTiles()
            tileManager.clearCache()
            _uiState.value = _uiState.value.copy(
                message = "Cleared cached map tiles from Room database"
            )
        }
    }

    // --- OFFLINE MAP REGION CACHING ---

    fun cacheMapRegion(
        name: String,
        centerLat: Double,
        centerLng: Double,
        radiusKm: Double = 10.0,
        minZoom: Int = 9,
        maxZoom: Int = 12,
        layer: MapLayerType = _uiState.value.mapLayer,
        existingRegionId: String? = null
    ) {
        val regionId = existingRegionId ?: "region_${UUID.randomUUID().toString().take(8)}"
        val box = MapTileManager.boundingBoxFromCenter(centerLat, centerLng, radiusKm)
        val regionEntity = CachedMapRegionEntity(
            id = regionId,
            name = name.trim().ifBlank { "Offline Safety Region" },
            centerLat = centerLat,
            centerLng = centerLng,
            minLat = box.minLat,
            maxLat = box.maxLat,
            minLng = box.minLng,
            maxLng = box.maxLng,
            radiusKm = radiusKm,
            minZoom = minZoom,
            maxZoom = maxZoom,
            layerName = layer.name,
            tileCount = 0,
            sizeBytes = 0L,
            status = "DOWNLOADING",
            downloadedAt = System.currentTimeMillis()
        )

        viewModelScope.launch {
            offlineCacheRepository.saveRegion(regionEntity)
            _regionDownloadProgress.value = RegionDownloadProgress(
                regionId = regionId,
                regionName = regionEntity.name,
                downloadedTiles = 0,
                totalTiles = 1,
                bytesSoFar = 0L
            )
            val result = tileManager.prefetchMapRegionTiles(
                region = regionEntity,
                layer = layer,
                onProgress = { done, total, bytes ->
                    _regionDownloadProgress.value = RegionDownloadProgress(
                        regionId = regionId,
                        regionName = regionEntity.name,
                        downloadedTiles = done,
                        totalTiles = total,
                        bytesSoFar = bytes
                    )
                }
            )
            _regionDownloadProgress.value = null
            _uiState.value = _uiState.value.copy(
                message = when (result.status) {
                    "READY" -> "Cached '${regionEntity.name}' (${result.tilesPersisted} tiles) for offline navigation!"
                    "PARTIAL" -> "Partially cached '${regionEntity.name}' (${result.tilesPersisted}/${result.totalPlannedTiles} tiles)."
                    else -> "Could not download tiles for '${regionEntity.name}'. Check connection and tap Refresh."
                }
            )
        }
    }

    fun refreshCachedRegion(region: CachedMapRegionEntity) {
        val layer = MapLayerType.values().firstOrNull { it.name == region.layerName } ?: _uiState.value.mapLayer
        cacheMapRegion(
            name = region.name,
            centerLat = region.centerLat,
            centerLng = region.centerLng,
            radiusKm = region.radiusKm,
            minZoom = region.minZoom,
            maxZoom = region.maxZoom,
            layer = layer,
            existingRegionId = region.id
        )
    }

    fun deleteCachedRegion(regionId: String) {
        viewModelScope.launch {
            offlineCacheRepository.deleteCachedRegion(regionId)
            _uiState.value = _uiState.value.copy(
                message = "Removed cached map region from Room storage"
            )
        }
    }

    fun openCachedRegionOnMap(region: CachedMapRegionEntity) {
        val layer = MapLayerType.values().firstOrNull { it.name == region.layerName } ?: _uiState.value.mapLayer
        _uiState.value = _uiState.value.copy(
            centerLat = region.centerLat,
            centerLng = region.centerLng,
            zoom = region.minZoom.toDouble().coerceAtLeast(10.5),
            mapLayer = layer,
            selectedNavigationTab = 0,
            useGoogleMapsSdk = if (_uiState.value.isOnline) _uiState.value.useGoogleMapsSdk else false,
            message = "Viewing cached region: ${region.name}"
        )
    }

    // --- GEMINI 3.8 LIVE REAL-TIME VOICE & AI APP COMMAND CONTROLLER ---

    fun setUseGoogleMapsSdk(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(useGoogleMapsSdk = enabled)
    }

    fun clearExportGpxRequest() {
        _uiState.value = _uiState.value.copy(triggerExportGpxRequested = false)
    }

    fun clearAiFeedback() {
        _uiState.value = _uiState.value.copy(
            aiIdentifiedTitle = null,
            aiVoiceAnswer = null,
            aiError = null
        )
    }

    fun onHazardSignTapped(hazard: RoadFurnitureHazard) {
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val distMeters = (MapProjection.calculateDistanceKm(
            loc.first, loc.second, hazard.latitude, hazard.longitude
        ) * 1000.0).toInt()
        val alert = ActiveHazardAlert(hazard, distMeters, distMeters <= 120)
        _uiState.value = state.copy(
            centerLat = hazard.latitude,
            centerLng = hazard.longitude,
            zoom = state.zoom.coerceAtLeast(15.0),
            activeAlert = alert
        )
        onRoadSafetySignReached(hazard, distMeters)
    }

    private fun onRoadSafetySignReached(hazard: RoadFurnitureHazard, distanceMeters: Int) {
        val state = _uiState.value
        val lang = state.selectedVoiceLanguage

        if (geminiLiveVoiceManager.isConnected()) {
            geminiLiveVoiceManager.notifyRoadSignReached(
                scope = viewModelScope,
                hazard = hazard,
                distanceMeters = distanceMeters,
                language = lang
            )
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isAiProcessing = true,
                aiError = null,
                aiIdentifiedTitle = "Road Safety Sign: ${hazard.title} (${distanceMeters}m)"
            )
            val result = aiAppCommandEngine.identifyRoadSignOnArrival(
                hazard = hazard,
                distanceMeters = distanceMeters,
                routeTitle = _uiState.value.activeItinerary?.title,
                currentSpeedKmh = _uiState.value.currentSpeedKmh,
                language = lang
            )
            result.onSuccess { aiSpeech ->
                _uiState.value = _uiState.value.copy(
                    isAiProcessing = false,
                    aiIdentifiedTitle = "${hazard.type.displayName} • ${hazard.title} (${distanceMeters}m)",
                    aiVoiceAnswer = aiSpeech
                )
                if (!geminiLiveVoiceManager.isConnected()) {
                    awarenessEngine.speak(aiSpeech, flush = distanceMeters <= 120)
                }
            }.onFailure { err ->
                val fallbackMsg = GhanaianVoiceStrings.hazardWarning(lang, hazard, distanceMeters)
                _uiState.value = _uiState.value.copy(
                    isAiProcessing = false,
                    aiIdentifiedTitle = "${hazard.type.displayName} • ${hazard.title} (${distanceMeters}m)",
                    aiVoiceAnswer = fallbackMsg,
                    aiError = err.localizedMessage
                )
                if (!geminiLiveVoiceManager.isConnected()) {
                    awarenessEngine.speak(fallbackMsg, flush = distanceMeters <= 120)
                }
            }
        }
    }

    fun identifyAllRoadSignsOnRouteWithAi() {
        askAiCommand(
            "Identify every road safety sign on my current active route or nearby on the map, including distance and speed safety advice."
        )
    }

    fun askAiCommand(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isAiProcessing = true,
                aiError = null,
                aiIdentifiedTitle = "AI Voice Assistant"
            )
            val directive = aiAppCommandEngine.interpretAndCommand(trimmed, buildAppContextSnapshot())
            if (directive.errorMessage != null) {
                _uiState.value = _uiState.value.copy(
                    isAiProcessing = false,
                    aiError = directive.errorMessage,
                    message = directive.errorMessage
                )
            } else {
                executeAiDirective(directive)
            }
        }
    }

    private fun executeAiDirective(directive: com.example.util.AiCommandDirective) {
        val state = _uiState.value
        when (directive.action) {
            com.example.util.AiAppAction.NAVIGATE_TAB -> {
                if (directive.targetTab in 0..4) {
                    setSelectedNavigationTab(directive.targetTab)
                }
            }
            com.example.util.AiAppAction.SWITCH_MAP_LAYER -> {
                val layer = when (directive.mapLayer.uppercase()) {
                    "SATELLITE_LIVE" -> MapLayerType.SATELLITE_LIVE
                    "SATELLITE_DARK" -> MapLayerType.SATELLITE_DARK
                    "TOPOGRAPHIC" -> MapLayerType.TOPOGRAPHIC
                    else -> MapLayerType.OUTDOORS
                }
                setMapLayer(layer)
            }
            com.example.util.AiAppAction.TOGGLE_MAP_ENGINE -> {
                _uiState.value = _uiState.value.copy(useGoogleMapsSdk = !state.useGoogleMapsSdk)
            }
            com.example.util.AiAppAction.ZOOM_MAP -> {
                val delta = if (directive.zoomDelta != 0.0) directive.zoomDelta else 1.5
                flyTo(state.centerLat, state.centerLng, (state.zoom + delta).coerceIn(3.0, 18.0))
            }
            com.example.util.AiAppAction.FLY_TO_LOCATION -> {
                if (directive.latitude != 0.0 || directive.longitude != 0.0) {
                    flyTo(directive.latitude, directive.longitude, 14.5)
                }
            }
            com.example.util.AiAppAction.CENTER_ON_USER -> {
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                flyTo(loc.first, loc.second, 16.0)
            }
            com.example.util.AiAppAction.PIN_CURRENT_LOCATION -> {
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                pinCurrentUserLocation(
                    lat = loc.first,
                    lng = loc.second,
                    title = directive.targetName.ifBlank { "AI Pinned Spot" }
                )
            }
            com.example.util.AiAppAction.REPORT_ROAD_SIGN -> {
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                val type = try {
                    RoadFurnitureType.valueOf(directive.signType.uppercase())
                } catch (_: Exception) {
                    RoadFurnitureType.SPEED_RAMP
                }
                reportRoadHazard(
                    type = type,
                    speedLimit = if (directive.speedLimitKmh > 0) directive.speedLimitKmh else type.defaultSpeedKmh,
                    lat = loc.first,
                    lng = loc.second,
                    title = directive.targetName.ifBlank { type.displayName }
                )
            }
            com.example.util.AiAppAction.START_DRIVE_SIMULATOR -> {
                if (!_uiState.value.isDriveSimulatorActive) startDriveSimulator()
            }
            com.example.util.AiAppAction.STOP_DRIVE_SIMULATOR -> {
                if (_uiState.value.isDriveSimulatorActive) stopDriveSimulator()
            }
            com.example.util.AiAppAction.TOGGLE_COPILOT -> {
                if (_uiState.value.isCoPilotActive != directive.enableFlag) toggleCoPilotMode()
            }
            com.example.util.AiAppAction.SELECT_ITINERARY -> {
                val query = directive.targetName.lowercase()
                val match = allItineraries.value.firstOrNull {
                    it.title.lowercase().contains(query) || it.id.lowercase().contains(query)
                }
                if (match != null) selectItinerary(match)
            }
            com.example.util.AiAppAction.CACHE_ACTIVE_ROUTE_OFFLINE -> {
                _uiState.value.activeItinerary?.let { cacheItineraryOffline(it) }
            }
            com.example.util.AiAppAction.CACHE_MAP_REGION -> {
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                cacheMapRegion(
                    name = directive.targetName.ifBlank { "AI Offline Region" },
                    centerLat = loc.first,
                    centerLng = loc.second,
                    radiusKm = 10.0,
                    minZoom = 9,
                    maxZoom = 12,
                    layer = state.mapLayer
                )
            }
            com.example.util.AiAppAction.EXPORT_GPX -> {
                _uiState.value = _uiState.value.copy(triggerExportGpxRequested = true)
            }
            com.example.util.AiAppAction.IDENTIFY_ROUTE_SIGNS,
            com.example.util.AiAppAction.IDENTIFY_NEAREST_SIGN -> {
                val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
                val wps = state.activeItinerary?.getTypedWaypoints().orEmpty()
                val closest = awarenessEngine.findRouteCorridorHazards(wps, state.roadHazards, loc.first, loc.second).firstOrNull()
                if (closest != null) {
                    _uiState.value = _uiState.value.copy(
                        activeAlert = ActiveHazardAlert(closest.hazard, closest.distanceToUserMeters, closest.distanceToUserMeters <= 120)
                    )
                }
            }
            com.example.util.AiAppAction.BROADCAST_RADIO -> {
                val msg = directive.radioMessage.ifBlank { directive.spokenResponse }
                sendQuickDispatch(QuickDispatchPhrase(msg, TransmissionType.HAZARD_ALERT))
            }
            com.example.util.AiAppAction.SWITCH_VOICE_LANGUAGE -> {
                val lang = VoiceLanguage.values().firstOrNull {
                    it.name.equals(directive.voiceLanguage, ignoreCase = true)
                }
                if (lang != null) setVoiceLanguage(lang)
            }
            com.example.util.AiAppAction.NONE -> Unit
        }

        val answer = directive.spokenResponse.ifBlank { directive.identifiedEntity }
        _uiState.value = _uiState.value.copy(
            isAiProcessing = false,
            aiIdentifiedTitle = directive.identifiedEntity.ifBlank { "AI Voice Command" },
            aiVoiceAnswer = answer
        )
        if (answer.isNotBlank()) {
            awarenessEngine.speak(answer, flush = true)
        }
    }

    // --- LiveAppToolExecutor (Gemini 3.8 Live Real-Time Function Calling) ---

    override fun getFullAppStateJson(): Map<String, String> {
        val snap = buildAppContextSnapshot()
        return mapOf(
            "status" to "ok",
            "app_name" to "Road Safety App",
            "active_screen" to snap.activeTabName,
            "map_state" to "${snap.mapEngineName} | ${snap.mapLayerName} | zoom=${snap.zoom}",
            "gps_and_speed" to "lat=${snap.userLat}, lng=${snap.userLng}, speed=${snap.currentSpeedKmh}km/h, limit=${snap.speedLimitKmh}km/h, coPilot=${snap.isCoPilotActive}, routingSim=${snap.isDriveSimulatorActive}",
            "active_route" to "${snap.activeItineraryTitle}: ${snap.activeItinerarySummary}",
            "route_road_safety_signs" to snap.routeCorridorSignsSummary,
            "all_road_signs" to snap.roadSignsSummary,
            "pins_and_favorites" to "Pins: ${snap.pinsSummary} | Favorites: ${snap.favoritesSummary}",
            "offline_cache" to snap.offlineCacheSummary,
            "radar_traffic" to snap.radarSummary
        )
    }

    override fun navigateToScreen(tabName: String): Map<String, String> {
        val targetIndex = when (tabName.uppercase()) {
            "MAP" -> 0
            "RADAR" -> 1
            "PINS" -> 2
            "TRIPS" -> 3
            "FRIENDS" -> 4
            else -> 0
        }
        viewModelScope.launch {
            setSelectedNavigationTab(targetIndex)
        }
        return mapOf("status" to "Switched to $tabName screen (tab $targetIndex)")
    }

    override fun switchMapControl(
        layerName: String?,
        zoomAction: String?,
        centerOnUser: Boolean,
        toggleEngine: Boolean
    ): Map<String, String> {
        viewModelScope.launch {
            if (toggleEngine) {
                setUseGoogleMapsSdk(!_uiState.value.useGoogleMapsSdk)
            }
            if (!layerName.isNullOrBlank()) {
                val layer = when (layerName.uppercase()) {
                    "SATELLITE_LIVE" -> MapLayerType.SATELLITE_LIVE
                    "SATELLITE_DARK" -> MapLayerType.SATELLITE_DARK
                    "TOPOGRAPHIC" -> MapLayerType.TOPOGRAPHIC
                    "OUTDOORS" -> MapLayerType.OUTDOORS
                    else -> _uiState.value.mapLayer
                }
                setMapLayer(layer)
            }
            if (centerOnUser) {
                val loc = _uiState.value.userLocation ?: Pair(_uiState.value.centerLat, _uiState.value.centerLng)
                flyTo(loc.first, loc.second, 16.0)
            } else if (!zoomAction.isNullOrBlank()) {
                val cur = _uiState.value
                val newZoom = if (zoomAction.equals("IN", ignoreCase = true)) cur.zoom + 1.5 else cur.zoom - 1.5
                flyTo(cur.centerLat, cur.centerLng, newZoom.coerceIn(3.0, 18.0))
            }
        }
        return mapOf("status" to "Map control updated (layer=$layerName, zoom=$zoomAction, center=$centerOnUser)")
    }

    override fun identifyRoadSignsOnRoute(): Map<String, String> {
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val wps = state.activeItinerary?.getTypedWaypoints().orEmpty()
        val matches = awarenessEngine.findRouteCorridorHazards(wps, state.roadHazards, loc.first, loc.second)
        val summary = if (matches.isEmpty()) {
            "No preset road safety signs within 5km of active route. ${state.roadHazards.size} total road safety signs exist on the map."
        } else {
            matches.joinToString("; ") { m ->
                "${m.hazard.title} (${m.hazard.type.displayName}, limit ${m.hazard.speedLimitKmh} km/h, ${m.distanceToUserMeters}m away${m.nearestWaypointName?.let { ", near $it" } ?: ""})"
            }
        }
        return mapOf(
            "status" to "Found ${matches.size} road safety signs on route corridor",
            "route_title" to (state.activeItinerary?.title ?: "Live GPS Map"),
            "signs" to summary
        )
    }

    override fun pinOrReportRoadSign(
        mode: String,
        title: String,
        signType: String?,
        speedLimitKmh: Int?
    ): Map<String, String> {
        val state = _uiState.value
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        viewModelScope.launch {
            if (mode.equals("REPORT_SIGN", ignoreCase = true)) {
                val type = try {
                    RoadFurnitureType.valueOf((signType ?: "SPEED_RAMP").uppercase())
                } catch (_: Exception) {
                    RoadFurnitureType.SPEED_RAMP
                }
                reportRoadHazard(
                    type = type,
                    speedLimit = speedLimitKmh ?: type.defaultSpeedKmh,
                    lat = loc.first,
                    lng = loc.second,
                    title = title
                )
            } else {
                pinCurrentUserLocation(loc.first, loc.second, title)
            }
        }
        return mapOf("status" to "Executed $mode for '$title' at ${String.format("%.4f", loc.first)}, ${String.format("%.4f", loc.second)}")
    }

    override fun controlRoutingAndCoPilot(command: String, itineraryQuery: String?): Map<String, String> {
        viewModelScope.launch {
            when (command.uppercase()) {
                "START_ROUTING" -> if (!_uiState.value.isDriveSimulatorActive) startDriveSimulator()
                "STOP_ROUTING" -> if (_uiState.value.isDriveSimulatorActive) stopDriveSimulator()
                "ENABLE_COPILOT" -> if (!_uiState.value.isCoPilotActive) toggleCoPilotMode()
                "DISABLE_COPILOT" -> if (_uiState.value.isCoPilotActive) toggleCoPilotMode()
                "SELECT_ROUTE" -> {
                    val q = itineraryQuery.orEmpty().lowercase()
                    val match = allItineraries.value.firstOrNull {
                        it.title.lowercase().contains(q) || it.description.lowercase().contains(q)
                    }
                    if (match != null) selectItinerary(match)
                }
                "CACHE_OFFLINE" -> _uiState.value.activeItinerary?.let { cacheItineraryOffline(it) }
                "CACHE_REGION" -> {
                    val cur = _uiState.value
                    val loc = cur.userLocation ?: Pair(cur.centerLat, cur.centerLng)
                    cacheMapRegion(
                        name = itineraryQuery?.takeIf { it.isNotBlank() } ?: "Live Voice Offline Region",
                        centerLat = loc.first,
                        centerLng = loc.second,
                        radiusKm = 10.0,
                        minZoom = 9,
                        maxZoom = 12,
                        layer = cur.mapLayer
                    )
                }
                "EXPORT_GPX" -> _uiState.value = _uiState.value.copy(triggerExportGpxRequested = true)
            }
        }
        return mapOf("status" to "Executed routing command $command")
    }

    override fun switchVoiceLanguage(languageCode: String): Map<String, String> {
        val lang = VoiceLanguage.values().firstOrNull {
            it.name.equals(languageCode, ignoreCase = true)
        } ?: VoiceLanguage.TWI
        viewModelScope.launch {
            setVoiceLanguage(lang)
        }
        return mapOf("status" to "Switched voice language to ${lang.displayName}")
    }

    fun startGeminiLiveConversation() {
        geminiLiveVoiceManager.startConversation(
            scope = viewModelScope,
            routeContextSummary = buildLiveContextSummary()
        )
    }

    fun stopGeminiLiveConversation() {
        geminiLiveVoiceManager.stopConversation(viewModelScope)
    }

    fun sendGeminiLiveTextPrompt(prompt: String) {
        geminiLiveVoiceManager.sendTextPrompt(viewModelScope, prompt)
    }

    fun selectGeminiLiveVoice(voice: GeminiLiveVoice) {
        geminiLiveVoiceManager.selectVoice(voice)
    }

    fun toggleGeminiLiveInterruptions(enabled: Boolean) {
        geminiLiveVoiceManager.setInterruptionsEnabled(enabled)
    }

    fun clearGeminiLiveTranscript() {
        geminiLiveVoiceManager.clearTranscript()
    }

    private fun buildAppContextSnapshot(): com.example.util.AppContextSnapshot {
        val state = _uiState.value
        val activeTrip = state.activeItinerary
        val waypoints = activeTrip?.getTypedWaypoints().orEmpty()
        val loc = state.userLocation ?: Pair(state.centerLat, state.centerLng)
        val tabNames = listOf("Map", "Radar & Convoy", "Pins & Room Favorites", "Trips & Offline Cache", "Friends")
        val routeMatches = awarenessEngine.findRouteCorridorHazards(
            waypoints, state.roadHazards, loc.first, loc.second
        )

        val aheadDrivers = state.nearbyDrivers.filter { it.relativePosition == RelativePosition.AHEAD }
        val behindDrivers = state.nearbyDrivers.filter { it.relativePosition == RelativePosition.BEHIND }

        return com.example.util.AppContextSnapshot(
            activeTabIndex = state.selectedNavigationTab,
            activeTabName = tabNames.getOrElse(state.selectedNavigationTab) { "Map" },
            mapEngineName = if (state.useGoogleMapsSdk) "Google Maps Compose" else "Offline OSM Tile Canvas",
            mapLayerName = state.mapLayer.label,
            centerLat = state.centerLat,
            centerLng = state.centerLng,
            zoom = state.zoom,
            userLat = state.userLocation?.first,
            userLng = state.userLocation?.second,
            currentSpeedKmh = state.currentSpeedKmh,
            speedLimitKmh = state.activeSpeedLimitKmh,
            isCoPilotActive = state.isCoPilotActive,
            isDriveSimulatorActive = state.isDriveSimulatorActive,
            selectedVoiceLanguage = state.selectedVoiceLanguage,
            activeItineraryTitle = activeTrip?.title,
            activeItinerarySummary = if (activeTrip != null) {
                "${activeTrip.totalDistanceKm} km, ${waypoints.size} stops: ${waypoints.joinToString(", ") { it.name }}"
            } else {
                "No active trip selected"
            },
            availableItinerariesSummary = allItineraries.value.joinToString("; ") { "${it.title} (${it.totalDistanceKm} km)" },
            roadSignsSummary = state.roadHazards.take(20).joinToString("; ") { h ->
                val d = (MapProjection.calculateDistanceKm(loc.first, loc.second, h.latitude, h.longitude) * 1000.0).toInt()
                "${h.title} [${h.type.displayName}, ${h.speedLimitKmh} km/h, ${d}m away]"
            },
            routeCorridorSignsSummary = if (routeMatches.isEmpty()) {
                "No signs within 5km of active route waypoints"
            } else {
                routeMatches.joinToString("; ") { m ->
                    "${m.hazard.title} (${m.hazard.type.displayName}, limit ${m.hazard.speedLimitKmh} km/h, ${m.distanceToUserMeters}m from GPS)"
                }
            },
            pinsSummary = allPins.value.take(10).joinToString(", ") { "${it.title} (${it.category})" },
            favoritesSummary = if (localFavorites.value.isEmpty()) "None saved yet" else localFavorites.value.take(10).joinToString(", ") { it.title },
            offlineCacheSummary = "${cachedRegions.value.size} cached map regions (${cachedRegions.value.joinToString(", ") { "${it.name} [${it.status}]" }}), ${cachedItinerariesWithCoords.value.size} cached trips, ${cachedTileCount.value} cached tiles, online=${state.isOnline}",
            radarSummary = "${aheadDrivers.size} cars ahead, ${behindDrivers.size} cars behind, active radio: ${state.activeChannel.name}"
        )
    }

    private fun buildLiveContextSummary(): String {
        return buildAppContextSnapshot().toPromptContext()
    }

    fun exportRouteFromLocalDb(
        format: RouteExportFormat,
        saveToDownloads: Boolean = false,
        onResult: (Result<ExportedRouteFile>) -> Unit
    ) {
        viewModelScope.launch {
            val active = _uiState.value.activeItinerary
            if (active != null && active.id.isNotBlank()) {
                offlineCacheRepository.cacheItinerary(active)
            }
            val result = routeExportService.exportFromLocalDatabase(
                itineraryId = active?.id,
                format = format,
                saveToDownloads = saveToDownloads,
                fallbackItinerary = active
            )
            result.onSuccess { exported ->
                _uiState.value = _uiState.value.copy(
                    message = if (exported.downloadUri != null) {
                        "Saved ${exported.fileName} (${exported.pointCount} points) to Downloads"
                    } else {
                        "Prepared ${exported.fileName} (${exported.pointCount} points) for sharing"
                    }
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    message = err.localizedMessage ?: "No cached route coordinates available to export"
                )
            }
            onResult(result)
        }
    }

    fun shareExportedRouteFile(exported: ExportedRouteFile) {
        routeExportService.shareExportedFile(exported)
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    override fun onCleared() {
        super.onCleared()
        try {
            getApplication<Application>().unregisterReceiver(voiceIntentReceiver)
        } catch (_: Exception) {
        }
        stopDriveSimulator()
        motionTracker.stop()
        networkMonitor.unregister()
        voiceCommandManager.destroy()
        awarenessEngine.shutdown()
        geminiLiveVoiceManager.stopConversation()
        incidentAudioRecorder.release()
        incidentAudioPlayer.stop()
        radioSafetyCapJob?.cancel()
        stopCallMediaLoops()
        roadRadioAudioManager.release()
    }
}
