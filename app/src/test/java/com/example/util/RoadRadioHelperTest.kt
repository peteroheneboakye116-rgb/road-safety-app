package com.example.util

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EmergencyContactEntity
import com.example.data.model.CompanionLocation
import com.example.data.model.RadioTransmission
import com.example.data.model.RemoteRadioTransmission
import com.example.data.model.RoadCallSession
import com.example.data.model.RoadCallStatus
import com.example.data.model.TransmissionType
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoadRadioHelperTest {

    @Test
    fun distanceAndFormatting_workForMetersKilometersAndInvalidCoords() {
        assertEquals(Double.MAX_VALUE, RoadRadioHelper.calculateDistanceMeters(0.0, 0.0, 5.60, -0.18), 0.0)
        assertEquals("Nearby", RoadRadioHelper.formatCompactDistance(Double.MAX_VALUE))

        val dist = RoadRadioHelper.calculateDistanceMeters(5.6037, -0.1870, 5.6100, -0.1870)
        assertTrue(dist in 650.0..750.0)
        assertTrue(RoadRadioHelper.formatCompactDistance(dist).endsWith("m away"))
        assertEquals("2.4 km away", RoadRadioHelper.formatCompactDistance(2400.0))
    }

    @Test
    fun mapAndFilterTransmissions_filtersByProximityAndMergesLocalFallback() {
        val remoteList = listOf(
            RemoteRadioTransmission(
                id = "tx_near",
                userId = "driver_1",
                senderName = "Kofi",
                vehicleName = "Sprinter 202",
                channelId = "ch_19",
                channelName = "Channel 19 – Highway Convoy",
                text = "Clear ahead at Nsawam",
                transmissionType = "VOICE_PTT",
                latitude = 5.6050,
                longitude = -0.1870,
                hasAudio = true,
                audioBase64 = "ZmFrZWF1ZGlv",
                audioDurationMs = 2400,
                createdAt = Timestamp(1_700_000_010L, 0)
            ),
            RemoteRadioTransmission(
                id = "tx_far",
                userId = "driver_2",
                senderName = "Ama",
                vehicleName = "Pickup 4x4",
                channelId = "ch_19",
                channelName = "Channel 19 – Highway Convoy",
                text = "Kumasi toll heavy",
                transmissionType = "TRAFFIC_SLOWDOWN",
                latitude = 6.6885,
                longitude = -1.6244,
                hasAudio = false,
                audioDurationMs = 0,
                createdAt = Timestamp(1_700_000_020L, 0)
            )
        )
        val localFallback = listOf(
            RadioTransmission(
                id = "tx_local",
                senderId = "me",
                senderName = "Kwame",
                vehicleName = "My Car",
                text = "Local phrase",
                timestamp = 1_700_000_030_000L,
                type = TransmissionType.CONVOY_CHECKIN,
                channelId = "ch_19"
            )
        )

        val proximityFiltered = RoadRadioHelper.mapAndFilterTransmissions(
            remoteList = remoteList,
            localFallback = localFallback,
            userLat = 5.6037,
            userLng = -0.1870,
            activeChannelId = "ch_19",
            maxRadiusMeters = 5000.0,
            proximityOnly = true
        )
        assertEquals(2, proximityFiltered.size)
        assertEquals("tx_near", proximityFiltered[0].id)
        assertTrue(proximityFiltered[0].hasAudio)
        assertEquals(TransmissionType.VOICE_PTT, proximityFiltered[0].type)
        assertEquals("tx_local", proximityFiltered[1].id)

        val allChannel = RoadRadioHelper.mapAndFilterTransmissions(
            remoteList = remoteList,
            localFallback = localFallback,
            userLat = 5.6037,
            userLng = -0.1870,
            activeChannelId = "ch_19",
            maxRadiusMeters = 5000.0,
            proximityOnly = false
        )
        assertEquals(3, allChannel.size)
    }

    @Test
    fun buildRoadColleagues_excludesSelfMergesPhoneAndIncludesContacts() {
        val companions = listOf(
            CompanionLocation(
                userId = "my_uid",
                userName = "Me",
                latitude = 5.6037,
                longitude = -0.1870,
                vehicleName = "My SUV",
                channelId = "Channel 19"
            ),
            CompanionLocation(
                userId = "colleague_uid",
                userName = "Kofi Boateng",
                latitude = 5.6060,
                longitude = -0.1870,
                speedKmh = 68.0,
                vehicleName = "Ford Ranger",
                channelId = "Channel 19",
                isMuted = false
            )
        )
        val contacts = listOf(
            EmergencyContactEntity(
                id = 1,
                remoteId = "colleague_uid",
                name = "Kofi Boateng",
                phoneNumber = "+233244556677",
                relationship = "Convoy Lead"
            ),
            EmergencyContactEntity(
                id = 2,
                name = "Yaw Mensah",
                phoneNumber = "+233200998877",
                relationship = "Dispatch"
            )
        )

        val result = RoadRadioHelper.buildRoadColleagues(
            currentUid = "my_uid",
            userLat = 5.6037,
            userLng = -0.1870,
            companionLocations = companions,
            savedContacts = contacts
        )

        assertEquals(2, result.size)
        val liveColleague = result.first { it.userId == "colleague_uid" }
        assertTrue(liveColleague.isLiveAppUser)
        assertTrue(liveColleague.isOnlineOnRadio)
        assertEquals("+233244556677", liveColleague.phoneNumber)
        assertEquals(68, liveColleague.speedKmh)

        val phoneContact = result.first { it.userId == null }
        assertEquals("Yaw Mensah", phoneContact.name)
        assertFalse(phoneContact.isLiveAppUser)
        assertEquals("+233200998877", phoneContact.phoneNumber)
    }

    @Test
    fun roadCallSession_peerAndMuteHelpersWorkForBothParticipants() {
        val session = RoadCallSession(
            id = "call_1",
            callerId = "uid_a",
            calleeId = "uid_b",
            participantIds = listOf("uid_a", "uid_b"),
            callerName = "Kwame",
            calleeName = "Esi",
            callerVehicle = "Hilux",
            calleeVehicle = "RAV4",
            status = "ACTIVE",
            callerMuted = true,
            calleeMuted = false
        )

        assertEquals(RoadCallStatus.ACTIVE, session.callStatus())
        assertFalse(session.isTerminated())
        assertEquals("uid_b", session.peerUid("uid_a"))
        assertEquals("Esi", session.peerName("uid_a"))
        assertEquals("RAV4", session.peerVehicle("uid_a"))
        assertTrue(session.isLocalMuted("uid_a"))
        assertFalse(session.isPeerMuted("uid_a"))

        assertEquals("uid_a", session.peerUid("uid_b"))
        assertEquals("Kwame", session.peerName("uid_b"))
        assertFalse(session.isLocalMuted("uid_b"))
        assertTrue(session.isPeerMuted("uid_b"))

        assertTrue(session.copy(status = "ENDED").isTerminated())
        assertTrue(session.copy(status = "DECLINED").isTerminated())
        assertTrue(session.copy(status = "MISSED").isTerminated())
    }

    @Test
    fun roadRadioAudioManager_handlesMissingHardwareGracefully() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = RoadRadioAudioManager(app)
        assertFalse(manager.isRecording.value)
        assertNull(manager.playingClipId.value)
        assertTrue(manager.isSpeakerphoneOn.value)

        // Attempt capture/stop under Robolectric where hardware mic may be stubbed
        manager.startCapture("test_ptt")
        val clip = manager.stopCaptureAndEncode()
        assertNotNull(manager)
        assertFalse(manager.isRecording.value)
        // Either null (short/no mic hardware) or a valid clip
        if (clip != null) {
            assertTrue(clip.durationMs >= 0)
        }
        manager.release()
    }
}
