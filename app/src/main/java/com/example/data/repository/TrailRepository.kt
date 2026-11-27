package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CallAudioChunk
import com.example.data.model.CompanionLocation
import com.example.data.model.RemoteEmergencyContact
import com.example.data.model.RemoteRadioTransmission
import com.example.data.model.RoadCallSession
import com.example.data.model.RoadCallStatus
import com.example.data.model.RoadTripItinerary
import com.example.data.model.SosEmergencyAlert
import com.example.data.model.TransmissionType
import com.example.data.model.TravelPin
import com.example.data.model.UserProfile
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TrailRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    fun getCurrentUserId(): String? = auth.currentUser?.uid

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- PINS ---

    fun observeUserPins(): Flow<List<TravelPin>> = flow {
        val uid = requireUserId()
        val path = "pins"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(TravelPin::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSharedPins(): Flow<List<TravelPin>> = flow {
        val path = "pins"
        emitAll(
            db.collection(path)
                .whereEqualTo("shared", true)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(TravelPin::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createPin(pin: TravelPin): Result<String> {
        val uid = requireUserId()
        val path = "pins"
        val docRef = db.collection(path).document()
        val payload = pin.toMap().toMutableMap().apply {
            put("userId", uid)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        return try {
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "${path}/${docRef.id}")
            Result.failure(e)
        }
    }

    suspend fun updatePin(pin: TravelPin): Result<Unit> {
        val uid = requireUserId()
        require(pin.id.isNotBlank()) { "Pin ID must not be blank" }
        val path = "pins/${pin.id}"
        val docRef = db.document(path)
        val payload = pin.toMap().toMutableMap().apply {
            put("userId", uid)
            put("updatedAt", FieldValue.serverTimestamp())
        }
        return try {
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePin(pinId: String): Result<Unit> {
        requireUserId()
        require(pinId.isNotBlank()) { "Pin ID must not be blank" }
        val path = "pins/$pinId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ITINERARIES ---

    fun observeUserItineraries(): Flow<List<RoadTripItinerary>> = flow {
        val uid = requireUserId()
        val path = "itineraries"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(RoadTripItinerary::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSharedItineraries(): Flow<List<RoadTripItinerary>> = flow {
        val uid = requireUserId()
        val path = "itineraries"
        emitAll(
            db.collection(path)
                .whereArrayContains("sharedWithUserIds", uid)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(RoadTripItinerary::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createItinerary(itinerary: RoadTripItinerary): Result<String> {
        val uid = requireUserId()
        val path = "itineraries"
        val docRef = db.collection(path).document()
        val payload = itinerary.toMap().toMutableMap().apply {
            put("userId", uid)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        return try {
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "${path}/${docRef.id}")
            Result.failure(e)
        }
    }

    suspend fun updateItinerary(itinerary: RoadTripItinerary): Result<Unit> {
        requireUserId()
        require(itinerary.id.isNotBlank()) { "Itinerary ID must not be blank" }
        val path = "itineraries/${itinerary.id}"
        val docRef = db.document(path)
        val payload = itinerary.toMap().toMutableMap().apply {
            put("updatedAt", FieldValue.serverTimestamp())
        }
        return try {
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteItinerary(itineraryId: String): Result<Unit> {
        requireUserId()
        require(itineraryId.isNotBlank()) { "Itinerary ID must not be blank" }
        val path = "itineraries/$itineraryId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun joinSharedTripByCode(code: String): Result<RoadTripItinerary?> {
        val uid = requireUserId()
        val trimmedCode = code.trim().uppercase()
        val path = "itineraries"
        return try {
            val querySnapshot = db.collection(path)
                .whereEqualTo("shareCode", trimmedCode)
                .limit(1)
                .get()
                .await()

            if (querySnapshot.isEmpty) {
                Result.success(null)
            } else {
                val doc = querySnapshot.documents[0]
                val itinerary = doc.toObject(RoadTripItinerary::class.java)
                if (itinerary != null && !itinerary.sharedWithUserIds.contains(uid)) {
                    val updatedMembers = itinerary.sharedWithUserIds + uid
                    doc.reference.update(
                        mapOf(
                            "sharedWithUserIds" to updatedMembers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    Result.success(itinerary.copy(sharedWithUserIds = updatedMembers))
                } else {
                    Result.success(itinerary)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- COMPANION LOCATIONS ---

    fun observeCompanionLocations(itineraryId: String): Flow<List<CompanionLocation>> = flow {
        val path = "companion_locations"
        emitAll(
            db.collection(path)
                .whereEqualTo("itineraryId", itineraryId)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(CompanionLocation::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllActiveDriverBeacons(): Flow<List<CompanionLocation>> = flow {
        val path = "companion_locations"
        emitAll(
            db.collection(path)
                .limit(50)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(CompanionLocation::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateCompanionLocation(
        itineraryId: String,
        latitude: Double,
        longitude: Double,
        userName: String,
        speedKmh: Double = 0.0,
        heading: Double = 0.0,
        speedLimitKmh: Int = 60,
        vehicleName: String = "Vehicle",
        channelId: String = "Channel 19",
        isTalking: Boolean = false,
        isMuted: Boolean = false
    ): Result<Unit> {
        val uid = requireUserId()
        val beaconId = "${itineraryId}_$uid"
        val path = "companion_locations/$beaconId"
        val docRef = db.document(path)
        val payload = mapOf(
            "userId" to uid,
            "userName" to userName,
            "itineraryId" to itineraryId,
            "latitude" to latitude,
            "longitude" to longitude,
            "speedKmh" to speedKmh,
            "heading" to heading,
            "speedLimitKmh" to speedLimitKmh,
            "vehicleName" to vehicleName,
            "channelId" to channelId,
            "isTalking" to isTalking,
            "isMuted" to isMuted,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- USER PROFILE ---

    suspend fun getOrCreateUserProfile(userName: String, email: String): Result<UserProfile> {
        val uid = requireUserId()
        val path = "users/$uid"
        val docRef = db.document(path)
        return try {
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val profile = snapshot.toObject(UserProfile::class.java) ?: UserProfile(id = uid, userId = uid, displayName = userName)
                Result.success(profile)
            } else {
                val newProfile = UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = userName.ifBlank { email.substringBefore("@") },
                    bio = "Outdoor explorer & road tripper"
                )
                val payload = newProfile.toMap().toMutableMap().apply {
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
                Result.success(newProfile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SOS EMERGENCY ALERTS & CONTACTS ---

    suspend fun publishSosAlert(
        alertId: String,
        driverName: String,
        latitude: Double,
        longitude: Double,
        speedKmh: Int,
        heading: Double,
        mapsUrl: String,
        sharedContactNames: List<String>,
        audioRecorded: Boolean
    ): Result<Unit> {
        val uid = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in; SOS saved locally."))
        require(alertId.isNotBlank()) { "Alert ID must not be blank" }
        val path = "sos_alerts/$alertId"
        val docRef = db.document(path)
        val payload = mapOf(
            "userId" to uid,
            "driverName" to driverName.ifBlank { "Driver" }.take(80),
            "latitude" to latitude.coerceIn(-90.0, 90.0),
            "longitude" to longitude.coerceIn(-180.0, 180.0),
            "speedKmh" to speedKmh.coerceIn(0, 350),
            "heading" to heading.coerceIn(0.0, 360.0),
            "mapsUrl" to mapsUrl.take(300),
            "status" to "ACTIVE",
            "audioRecorded" to audioRecorded,
            "durationSeconds" to 0,
            "sharedContactNames" to sharedContactNames.take(20),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSosLiveLocation(
        alertId: String,
        latitude: Double,
        longitude: Double,
        speedKmh: Int,
        heading: Double,
        mapsUrl: String,
        durationSeconds: Int
    ): Result<Unit> {
        getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        require(alertId.isNotBlank()) { "Alert ID must not be blank" }
        val path = "sos_alerts/$alertId"
        val docRef = db.document(path)
        val payload = mapOf(
            "latitude" to latitude.coerceIn(-90.0, 90.0),
            "longitude" to longitude.coerceIn(-180.0, 180.0),
            "speedKmh" to speedKmh.coerceIn(0, 350),
            "heading" to heading.coerceIn(0.0, 360.0),
            "mapsUrl" to mapsUrl.take(300),
            "durationSeconds" to durationSeconds.coerceIn(0, 86400),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveSosAlert(
        alertId: String,
        durationSeconds: Int,
        audioRecorded: Boolean
    ): Result<Unit> {
        getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        require(alertId.isNotBlank()) { "Alert ID must not be blank" }
        val path = "sos_alerts/$alertId"
        val docRef = db.document(path)
        val payload = mapOf(
            "status" to "COMPLETED",
            "durationSeconds" to durationSeconds.coerceIn(0, 86400),
            "audioRecorded" to audioRecorded,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncEmergencyContact(
        contactId: String,
        contact: RemoteEmergencyContact
    ): Result<Unit> {
        val uid = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }
        val path = "users/$uid/emergency_contacts/$contactId"
        val docRef = db.document(path)
        val payload = mapOf(
            "userId" to uid,
            "name" to contact.name.trim().ifBlank { "Emergency Contact" }.take(80),
            "phoneNumber" to contact.phoneNumber.trim().take(32),
            "relationship" to contact.relationship.trim().ifBlank { "Family" }.take(40),
            "primaryContact" to contact.primaryContact,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRemoteEmergencyContactPrimary(
        contactId: String,
        primaryContact: Boolean
    ): Result<Unit> {
        val uid = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        if (contactId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/emergency_contacts/$contactId"
        val payload = mapOf(
            "primaryContact" to primaryContact,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteEmergencyContact(contactId: String): Result<Unit> {
        val uid = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        if (contactId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/emergency_contacts/$contactId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeRemoteEmergencyContacts(): Flow<List<RemoteEmergencyContact>> = flow {
        val uid = getCurrentUserId()
        if (uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/emergency_contacts"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(RemoteEmergencyContact::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    @Suppress("unused")
    fun observeActiveSosAlerts(): Flow<List<SosEmergencyAlert>> = flow {
        val uid = getCurrentUserId()
        if (uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "sos_alerts"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "ACTIVE")
                .snapshots()
                .map { snapshot -> snapshot.toObjects(SosEmergencyAlert::class.java) }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    // --- NEARBY ROAD RADIO BROADCASTS ---

    fun observeRadioTransmissions(channelId: String): Flow<List<RemoteRadioTransmission>> = flow {
        val uid = getCurrentUserId()
        if (uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "radio_transmissions"
        val cleanChannel = channelId.trim().ifBlank { "ch_19" }.take(60)
        emitAll(
            db.collection(path)
                .whereEqualTo("channelId", cleanChannel)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                RemoteRadioTransmission::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun publishRadioTransmission(
        senderName: String,
        vehicleName: String,
        channelId: String,
        channelName: String,
        text: String,
        type: TransmissionType,
        latitude: Double,
        longitude: Double,
        audioBase64: String? = null,
        audioDurationMs: Int = 0
    ): Result<String> {
        val uid = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in; radio stayed local."))
        val path = "radio_transmissions"
        val docRef = db.collection(path).document()
        val hasAudio = !audioBase64.isNullOrBlank()
        val payload = buildMap<String, Any> {
            put("userId", uid)
            put("senderName", senderName.trim().ifBlank { "Driver" }.take(80))
            put("vehicleName", vehicleName.trim().ifBlank { "App Vehicle" }.take(80))
            put("channelId", channelId.trim().ifBlank { "ch_19" }.take(60))
            put("channelName", channelName.trim().ifBlank { "Channel 19" }.take(80))
            put("text", text.trim().take(500))
            put("transmissionType", type.name)
            put("latitude", latitude.coerceIn(-90.0, 90.0))
            put("longitude", longitude.coerceIn(-180.0, 180.0))
            put("hasAudio", hasAudio)
            put("audioDurationMs", audioDurationMs.coerceIn(0, 60_000))
            if (hasAudio && audioBase64 != null) {
                put("audioBase64", audioBase64.take(240_000))
            }
            put("createdAt", FieldValue.serverTimestamp())
        }
        return try {
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$path/${docRef.id}")
            Result.failure(e)
        }
    }

    // --- DIRECT COLLEAGUE ROAD CALLS ---

    fun observeMyRoadCalls(): Flow<List<RoadCallSession>> = flow {
        val uid = getCurrentUserId()
        if (uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "road_calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", uid)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                RoadCallSession::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun initiateColleagueCall(
        calleeId: String,
        callerName: String,
        calleeName: String,
        callerVehicle: String,
        calleeVehicle: String,
        channelLabel: String = "Direct Colleague Intercom"
    ): Result<RoadCallSession> {
        val uid = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to place road calls."))
        if (calleeId.isBlank() || calleeId == uid) {
            return Result.failure(IllegalArgumentException("Select a connected road colleague to call."))
        }
        val path = "road_calls"
        val docRef = db.collection(path).document()
        val participants = listOf(uid, calleeId)
        val cleanCallerName = callerName.trim().ifBlank { "Driver" }.take(80)
        val cleanCalleeName = calleeName.trim().ifBlank { "Colleague" }.take(80)
        val cleanCallerVehicle = callerVehicle.trim().ifBlank { "App Vehicle" }.take(80)
        val cleanCalleeVehicle = calleeVehicle.trim().ifBlank { "Colleague Vehicle" }.take(80)
        val cleanChannelLabel = channelLabel.trim().ifBlank { "Direct Colleague Intercom" }.take(80)

        val payload = mapOf(
            "callerId" to uid,
            "calleeId" to calleeId,
            "participantIds" to participants,
            "callerName" to cleanCallerName,
            "calleeName" to cleanCalleeName,
            "callerVehicle" to cleanCallerVehicle,
            "calleeVehicle" to cleanCalleeVehicle,
            "channelLabel" to cleanChannelLabel,
            "status" to RoadCallStatus.RINGING.name,
            "activeSpeakerId" to "",
            "callerMuted" to false,
            "calleeMuted" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            Result.success(
                RoadCallSession(
                    id = docRef.id,
                    callerId = uid,
                    calleeId = calleeId,
                    participantIds = participants,
                    callerName = cleanCallerName,
                    calleeName = cleanCalleeName,
                    callerVehicle = cleanCallerVehicle,
                    calleeVehicle = cleanCalleeVehicle,
                    channelLabel = cleanChannelLabel,
                    status = RoadCallStatus.RINGING.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$path/${docRef.id}")
            Result.failure(e)
        }
    }

    suspend fun updateColleagueCallStatus(
        callId: String,
        newStatus: RoadCallStatus,
        includeClearSpeaker: Boolean = false
    ): Result<Unit> {
        getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        if (callId.isBlank()) return Result.failure(IllegalArgumentException("Call ID required."))
        val path = "road_calls/$callId"
        val payload = buildMap<String, Any> {
            put("status", newStatus.name)
            if (includeClearSpeaker) {
                put("activeSpeakerId", "")
            }
            put("updatedAt", FieldValue.serverTimestamp())
        }
        return try {
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateColleagueCallAudioState(
        callId: String,
        callerMuted: Boolean,
        calleeMuted: Boolean,
        activeSpeakerId: String
    ): Result<Unit> {
        getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        if (callId.isBlank()) return Result.failure(IllegalArgumentException("Call ID required."))
        val path = "road_calls/$callId"
        val payload = mapOf(
            "activeSpeakerId" to activeSpeakerId.take(128),
            "callerMuted" to callerMuted,
            "calleeMuted" to calleeMuted,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCallAudioChunks(callId: String): Flow<List<CallAudioChunk>> = flow {
        val uid = getCurrentUserId()
        if (uid == null || callId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "road_calls/$callId/audio_chunks"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", uid)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                CallAudioChunk::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedBy { it.sequenceNumber }
                }
                .catch { error ->
                    if (error !is CancellationException) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun sendCallAudioChunk(
        callId: String,
        senderName: String,
        participantIds: List<String>,
        audioBase64: String,
        durationMs: Int,
        sequenceNumber: Int
    ): Result<Unit> {
        val uid = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("User not signed in."))
        if (callId.isBlank() || participantIds.size != 2 || audioBase64.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid call audio chunk payload."))
        }
        val path = "road_calls/$callId/audio_chunks"
        val docRef = db.collection(path).document()
        val payload = mapOf(
            "callId" to callId,
            "senderId" to uid,
            "senderName" to senderName.trim().ifBlank { "Driver" }.take(80),
            "participantIds" to participantIds,
            "audioBase64" to audioBase64.take(240_000),
            "durationMs" to durationMs.coerceIn(1, 30_000),
            "sequenceNumber" to sequenceNumber.coerceAtLeast(0),
            "createdAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$path/${docRef.id}")
            Result.failure(e)
        }
    }
}
