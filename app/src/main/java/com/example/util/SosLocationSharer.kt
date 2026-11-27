package com.example.util

import android.content.Intent
import android.net.Uri
import com.example.data.local.EmergencyContactEntity
import java.util.Locale

/**
 * Zero-permission emergency alert formatter and Android share/SMS intent builder.
 * Uses Android's `ACTION_SENDTO` (`smsto:`) and `ACTION_SEND` so no invasive `SEND_SMS`
 * or `READ_CONTACTS` permissions are required.
 */
object SosLocationSharer {

    fun buildGoogleMapsUrl(lat: Double, lng: Double): String {
        val latStr = String.format(Locale.US, "%.6f", lat)
        val lngStr = String.format(Locale.US, "%.6f", lng)
        return "https://maps.google.com/?q=$latStr,$lngStr"
    }

    fun buildEmergencyMessage(
        driverName: String,
        lat: Double,
        lng: Double,
        speedKmh: Int,
        activeRouteTitle: String? = null,
        isRecordingAudio: Boolean = true
    ): String {
        val who = driverName.ifBlank { "Driver" }
        val coords = String.format(Locale.US, "%.5f, %.5f", lat, lng)
        val mapUrl = buildGoogleMapsUrl(lat, lng)
        val routeLine = if (!activeRouteTitle.isNullOrBlank()) "\nRoute: $activeRouteTitle" else ""
        val audioLine = if (isRecordingAudio) "\nIncident audio recording is active on device." else ""

        return buildString {
            append("SOS EMERGENCY ALERT from $who (Road Safety App)\n")
            append("Live GPS Location: $coords\n")
            append("Current Speed: $speedKmh km/h$routeLine\n")
            append("Track live on map: $mapUrl")
            append(audioLine)
        }
    }

    fun buildSmsComposerIntent(
        contacts: List<EmergencyContactEntity>,
        message: String
    ): Intent {
        val phones = contacts
            .map { it.phoneNumber.trim() }
            .filter { it.isNotBlank() }
            .joinToString(";")
        val uri = if (phones.isNotBlank()) {
            Uri.parse("smsto:${Uri.encode(phones, "+;0123456789")}")
        } else {
            Uri.parse("smsto:")
        }
        return Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildShareLocationIntent(
        message: String,
        subject: String = "URGENT SOS Emergency Location"
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, message)
        }
        return Intent.createChooser(sendIntent, "Share Live SOS Location").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
