package com.example.util

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EmergencyContactEntity
import com.example.data.local.SosIncidentEntity
import com.example.data.local.SosLocalRepository
import com.example.data.local.TrailLocalDatabase
import com.example.ui.viewmodel.TrailViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SosEmergencyTest {

    private lateinit var application: Application
    private lateinit var db: TrailLocalDatabase
    private lateinit var sosRepo: SosLocalRepository

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(application).isEmpty()) {
            FirebaseApp.initializeApp(
                application,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("test-api-key")
                    .setProjectId("test-project-id")
                    .build()
            )
        }
        db = Room.inMemoryDatabaseBuilder(application, TrailLocalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sosRepo = SosLocalRepository(db.sosDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun roomSosContactsAndIncidents_crudWorksReliably() = runBlocking {
        val contactId = sosRepo.saveContact(
            EmergencyContactEntity(
                remoteId = "ec_1",
                name = "Ama Mensah",
                phoneNumber = "+233244123456",
                relationship = "Family",
                isPrimary = true
            )
        )
        assertTrue(contactId > 0)
        val contacts = sosRepo.emergencyContacts.first()
        assertEquals(1, contacts.size)
        assertEquals("Ama Mensah", contacts.first().name)
        assertTrue(contacts.first().isPrimary)

        sosRepo.updateContact(contacts.first().copy(isPrimary = false))
        assertFalse(sosRepo.getContactsSnapshot().first().isPrimary)

        val incident = SosIncidentEntity(
            id = "sos_test_1",
            startedAt = 1_700_000_000_000L,
            latitude = 5.6037,
            longitude = -0.1870,
            speedKmh = 64,
            audioFilePath = "/tmp/sos_test_1.m4a",
            durationSeconds = 0,
            sharedContactsSummary = "Ama Mensah",
            sharedContactsCount = 1,
            mapsShareUrl = "https://maps.google.com/?q=5.603700,-0.187000",
            status = "ACTIVE"
        )
        sosRepo.saveOrUpdateIncident(incident)

        val activeList = sosRepo.sosIncidents.first()
        assertEquals(1, activeList.size)
        assertEquals("ACTIVE", activeList.first().status)

        sosRepo.saveOrUpdateIncident(
            incident.copy(
                endedAt = 1_700_000_035_000L,
                durationSeconds = 35,
                status = "COMPLETED"
            )
        )
        val completedList = sosRepo.sosIncidents.first()
        assertEquals("COMPLETED", completedList.first().status)
        assertEquals(35, completedList.first().durationSeconds)

        sosRepo.deleteContact(contactId)
        assertTrue(sosRepo.emergencyContacts.first().isEmpty())
    }

    @Test
    fun sosLocationSharer_formatsMapsUrlSmsComposerAndShareIntentCorrectly() {
        val url = SosLocationSharer.buildGoogleMapsUrl(5.6037123, -0.1870456)
        assertEquals("https://maps.google.com/?q=5.603712,-0.187046", url)

        val message = SosLocationSharer.buildEmergencyMessage(
            driverName = "Kwame",
            lat = 5.6037123,
            lng = -0.1870456,
            speedKmh = 72,
            activeRouteTitle = "Accra - Aburi Highway",
            isRecordingAudio = true
        )
        assertTrue(message.contains("Kwame"))
        assertTrue(message.contains("72 km/h"))
        assertTrue(message.contains("Accra - Aburi Highway"))
        assertTrue(message.contains(url))
        assertTrue(message.contains("audio recording is active"))

        val contacts = listOf(
            EmergencyContactEntity(id = 1, name = "Ama", phoneNumber = "+233244111222"),
            EmergencyContactEntity(id = 2, name = "Kofi", phoneNumber = "+233200333444")
        )
        val smsIntent = SosLocationSharer.buildSmsComposerIntent(contacts, message)
        assertEquals(Intent.ACTION_SENDTO, smsIntent.action)
        assertTrue(smsIntent.dataString.orEmpty().startsWith("smsto:"))
        assertTrue(smsIntent.dataString.orEmpty().contains("233244111222"))
        assertEquals(message, smsIntent.getStringExtra("sms_body"))

        val shareIntent = SosLocationSharer.buildShareLocationIntent(message)
        assertEquals(Intent.ACTION_CHOOSER, shareIntent.action)
        @Suppress("DEPRECATION")
        val targetIntent = shareIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull(targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent?.action)
        assertEquals(message, targetIntent?.getStringExtra(Intent.EXTRA_TEXT))

        assertEquals("00:00", SosLocationSharer.formatDuration(0))
        assertEquals("01:05", SosLocationSharer.formatDuration(65))
    }

    @Test
    fun incidentAudioRecorder_handlesUnavailableHardwareWithoutCrashing() {
        val recorder = IncidentAudioRecorder(application)
        recorder.startRecording("sos_robo_test")
        val (_, duration) = recorder.stopRecording()
        assertFalse(recorder.isRecording.value)
        assertTrue(duration >= 0)
        recorder.release()
    }

    @Test
    fun viewModel_triggerAndStopSosUpdatesStatePausesVoiceAndLogsConvoyDispatch() = runBlocking {
        val viewModel = TrailViewModel(application)
        viewModel.startHandsFreeDrivingService()
        assertTrue(viewModel.uiState.value.isHandsFreeServiceActive)

        viewModel.updateUserLocation(
            lat = 5.6164,
            lng = -0.2339,
            centerMap = false,
            speedMps = 20.0f,
            hasSpeed = true
        )

        viewModel.triggerSosEmergency()
        val activeState = viewModel.uiState.value
        assertTrue(activeState.isSosActive)
        assertNotNull(activeState.activeSosIncidentId)
        assertFalse(activeState.isHandsFreeServiceActive)
        assertTrue(
            activeState.recentTransmissions.any { it.text.contains("[SOS EMERGENCY]") && it.text.contains("5.616400") }
        )

        val smsIntent = viewModel.buildCurrentSosSmsIntent()
        assertEquals(Intent.ACTION_SENDTO, smsIntent.action)
        assertTrue(smsIntent.getStringExtra("sms_body").orEmpty().contains("5.61640"))

        delay(100L)
        viewModel.stopSosEmergency()
        val stoppedState = viewModel.uiState.value
        assertFalse(stoppedState.isSosActive)
        assertNull(stoppedState.activeSosIncidentId)
    }
}
