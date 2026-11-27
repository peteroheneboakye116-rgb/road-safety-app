package com.example.service

import android.content.Context
import android.content.Intent
import com.example.util.GhanaianVoiceIntent
import com.example.util.VoiceLanguage

/**
 * Android Intent contract for controlling and receiving events from [HandsFreeVoiceCommandService].
 */
object VoiceCommandServiceContract {

    const val ACTION_START_HANDS_FREE = "com.example.action.START_HANDS_FREE_VOICE"
    const val ACTION_STOP_HANDS_FREE = "com.example.action.STOP_HANDS_FREE_VOICE"
    const val ACTION_LISTEN_ONCE = "com.example.action.LISTEN_ONCE_VOICE"
    const val ACTION_PROCESS_TEXT = "com.example.action.PROCESS_VOICE_TEXT"
    const val ACTION_SET_LANGUAGE = "com.example.action.SET_VOICE_LANGUAGE"

    /** Scoped broadcast intent emitted whenever a driving voice command intent is resolved. */
    const val ACTION_MAP_VOICE_INTENT = "com.example.action.MAP_VOICE_INTENT"

    const val EXTRA_TRANSCRIPT = "com.example.extra.TRANSCRIPT"
    const val EXTRA_LANGUAGE_TAG = "com.example.extra.LANGUAGE_TAG"
    const val EXTRA_CONTINUOUS_MODE = "com.example.extra.CONTINUOUS_MODE"

    fun buildStartHandsFreeIntent(
        context: Context,
        languageTag: String = VoiceLanguage.GHANA_ENGLISH.bcp47Tag,
        continuousMode: Boolean = true
    ): Intent = Intent(context, HandsFreeVoiceCommandService::class.java).apply {
        action = ACTION_START_HANDS_FREE
        putExtra(EXTRA_LANGUAGE_TAG, languageTag)
        putExtra(EXTRA_CONTINUOUS_MODE, continuousMode)
    }

    fun buildStopIntent(context: Context): Intent =
        Intent(context, HandsFreeVoiceCommandService::class.java).apply {
            action = ACTION_STOP_HANDS_FREE
        }

    fun buildListenOnceIntent(
        context: Context,
        languageTag: String = VoiceLanguage.GHANA_ENGLISH.bcp47Tag
    ): Intent = Intent(context, HandsFreeVoiceCommandService::class.java).apply {
        action = ACTION_LISTEN_ONCE
        putExtra(EXTRA_LANGUAGE_TAG, languageTag)
    }

    fun buildProcessTextIntent(
        context: Context,
        transcript: String,
        languageTag: String = VoiceLanguage.GHANA_ENGLISH.bcp47Tag
    ): Intent = Intent(context, HandsFreeVoiceCommandService::class.java).apply {
        action = ACTION_PROCESS_TEXT
        putExtra(EXTRA_TRANSCRIPT, transcript)
        putExtra(EXTRA_LANGUAGE_TAG, languageTag)
    }

    fun buildSetLanguageIntent(
        context: Context,
        languageTag: String
    ): Intent = Intent(context, HandsFreeVoiceCommandService::class.java).apply {
        action = ACTION_SET_LANGUAGE
        putExtra(EXTRA_LANGUAGE_TAG, languageTag)
    }
}

data class HandsFreeServiceState(
    val isServiceRunning: Boolean = false,
    val isListening: Boolean = false,
    val isContinuousMode: Boolean = false,
    val activeLanguage: VoiceLanguage = VoiceLanguage.GHANA_ENGLISH,
    val audioRms: Float = 0f,
    val lastTranscript: String? = null,
    val lastIntent: GhanaianVoiceIntent? = null,
    val commandsExecutedCount: Int = 0,
    val statusNote: String? = null
)
