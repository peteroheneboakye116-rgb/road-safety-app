package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransmissionType(val label: String, val iconEmoji: String) {
    GENERAL("General", "📻"),
    VOICE_PTT("Live Voice PTT", "🎙️"),
    HAZARD_ALERT("Hazard Alert", "⚠️"),
    SPEED_CHECK("Speed Check", "🚓"),
    TRAFFIC_SLOWDOWN("Traffic Slowdown", "🛑"),
    OVERTAKING("Overtaking", "⚡"),
    CONVOY_CHECKIN("Convoy Check-in", "🚗");

    companion object {
        fun fromRaw(raw: String?): TransmissionType {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GENERAL
        }
    }
}

enum class RoadCallStatus {
    RINGING,
    ACTIVE,
    ENDED,
    DECLINED,
    MISSED;

    companion object {
        fun fromRaw(raw: String?): RoadCallStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ENDED
        }
    }
}

data class ConferenceChannel(
    val id: String,
    val name: String,
    val frequencyLabel: String,
    val description: String,
    val activeParticipants: Int = 4
)

/**
 * UI & live-feed representation of a road radio broadcast (both live voice PTT and quick safety dispatch).
 */
data class RadioTransmission(
    val id: String,
    val senderId: String,
    val senderName: String,
    val vehicleName: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val type: TransmissionType = TransmissionType.GENERAL,
    val relativePositionText: String = "",
    val channelId: String = "ch_19",
    val channelName: String = "Channel 19 – Highway Convoy",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val hasAudio: Boolean = false,
    val audioBase64: String? = null,
    val audioDurationMs: Int = 0
)

/**
 * Firestore document schema for `/radio_transmissions/{transmissionId}`.
 */
@Keep
@IgnoreExtraProperties
data class RemoteRadioTransmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderName: String = "",
    val vehicleName: String = "",
    val channelId: String = "ch_19",
    val channelName: String = "Channel 19 – Highway Convoy",
    val text: String = "",
    val transmissionType: String = "GENERAL",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val hasAudio: Boolean = false,
    val audioBase64: String? = null,
    val audioDurationMs: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toUiModel(relativePositionLabel: String = ""): RadioTransmission {
        return RadioTransmission(
            id = id,
            senderId = userId,
            senderName = senderName.ifBlank { "Road User" },
            vehicleName = vehicleName.ifBlank { "App Vehicle" },
            text = text,
            timestamp = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            type = TransmissionType.fromRaw(transmissionType),
            relativePositionText = relativePositionLabel,
            channelId = channelId,
            channelName = channelName,
            latitude = latitude,
            longitude = longitude,
            hasAudio = hasAudio && !audioBase64.isNullOrBlank(),
            audioBase64 = audioBase64,
            audioDurationMs = audioDurationMs
        )
    }
}

/**
 * Firestore document schema for `/road_calls/{callId}`.
 */
@Keep
@IgnoreExtraProperties
data class RoadCallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val participantIds: List<String> = emptyList(),
    val callerName: String = "",
    val calleeName: String = "",
    val callerVehicle: String = "",
    val calleeVehicle: String = "",
    val channelLabel: String = "Direct Colleague Intercom",
    val status: String = "RINGING",
    val activeSpeakerId: String = "",
    val callerMuted: Boolean = false,
    val calleeMuted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun callStatus(): RoadCallStatus = RoadCallStatus.fromRaw(status)

    fun isTerminated(): Boolean {
        val st = callStatus()
        return st == RoadCallStatus.ENDED || st == RoadCallStatus.DECLINED || st == RoadCallStatus.MISSED
    }

    fun peerUid(myUid: String): String = if (callerId == myUid) calleeId else callerId

    fun peerName(myUid: String): String = if (callerId == myUid) calleeName else callerName

    fun peerVehicle(myUid: String): String = if (callerId == myUid) calleeVehicle else callerVehicle

    fun isLocalMuted(myUid: String): Boolean = if (callerId == myUid) callerMuted else calleeMuted

    fun isPeerMuted(myUid: String): Boolean = if (callerId == myUid) calleeMuted else callerMuted
}

/**
 * Firestore document schema for `/road_calls/{callId}/audio_chunks/{chunkId}`.
 */
@Keep
@IgnoreExtraProperties
data class CallAudioChunk(
    @DocumentId val id: String = "",
    val callId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val audioBase64: String = "",
    val durationMs: Int = 0,
    val sequenceNumber: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Unified colleague candidate shown in Road Radio & Direct Colleague Call sheets.
 * Can represent a live signed-in app user broadcasting telemetry or a saved phone contact.
 */
data class RoadColleague(
    val id: String,
    val userId: String?, // Non-null for authenticated app users who can receive in-app Firestore road calls
    val name: String,
    val vehicleName: String,
    val distanceLabel: String,
    val phoneNumber: String? = null,
    val isLiveAppUser: Boolean = false,
    val isOnlineOnRadio: Boolean = false,
    val channelId: String = "ch_19",
    val speedKmh: Int = 0
)

data class QuickDispatchPhrase(
    val text: String,
    val type: TransmissionType
)

object StandardDispatchPhrases {
    val list = listOf(
        QuickDispatchPhrase("Caution: Road hazard ahead", TransmissionType.HAZARD_ALERT),
        QuickDispatchPhrase("Speed ramp ahead, slowing down", TransmissionType.HAZARD_ALERT),
        QuickDispatchPhrase("Heavy traffic slowing down", TransmissionType.TRAFFIC_SLOWDOWN),
        QuickDispatchPhrase("Speed check / camera ahead", TransmissionType.SPEED_CHECK),
        QuickDispatchPhrase("Clear road ahead, safe to pass", TransmissionType.OVERTAKING),
        QuickDispatchPhrase("Copy that, convoy standing by", TransmissionType.CONVOY_CHECKIN)
    )
}
