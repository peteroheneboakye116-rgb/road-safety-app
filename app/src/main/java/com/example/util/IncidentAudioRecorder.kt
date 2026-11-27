package com.example.util

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Hardware MediaRecorder wrapper for capturing `.m4a` AAC audio documentation
 * during an SOS emergency event, with elapsed timer and amplitude telemetry.
 */
class IncidentAudioRecorder(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var timerJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _amplitudeLevel = MutableStateFlow(0)
    val amplitudeLevel: StateFlow<Int> = _amplitudeLevel.asStateFlow()

    private val _currentFilePath = MutableStateFlow<String?>(null)
    val currentFilePath: StateFlow<String?> = _currentFilePath.asStateFlow()

    private val _recorderError = MutableStateFlow<String?>(null)
    val recorderError: StateFlow<String?> = _recorderError.asStateFlow()

    private var startTimeMs: Long = 0L

    fun startRecording(incidentId: String): String? {
        if (_isRecording.value) return _currentFilePath.value

        val dir = File(context.filesDir, "sos_incidents").apply { mkdirs() }
        val outputFile = File(dir, "${incidentId}.m4a")
        _recorderError.value = null
        _elapsedSeconds.value = 0
        _amplitudeLevel.value = 0
        startTimeMs = System.currentTimeMillis()

        return try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            _currentFilePath.value = outputFile.absolutePath
            _isRecording.value = true
            startTelemetryLoop()
            outputFile.absolutePath
        } catch (e: Exception) {
            Log.w(TAG, "Hardware MediaRecorder unavailable or failed: ${e.message}")
            releaseRecorderOnly()
            _recorderError.value = e.localizedMessage ?: "Microphone capture unavailable on this device"
            _currentFilePath.value = null
            _isRecording.value = false
            null
        }
    }

    private fun startTelemetryLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && _isRecording.value) {
                val secs = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(0)
                _elapsedSeconds.value = secs
                val amp = try {
                    mediaRecorder?.maxAmplitude ?: 0
                } catch (_: Exception) {
                    0
                }
                _amplitudeLevel.value = amp
                delay(250L)
            }
        }
    }

    fun stopRecording(): Pair<String?, Int> {
        timerJob?.cancel()
        timerJob = null
        val path = _currentFilePath.value
        val finalDuration = if (startTimeMs > 0L) {
            ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(_elapsedSeconds.value)
        } else {
            _elapsedSeconds.value
        }

        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.d(TAG, "MediaRecorder stop ignored cleanly: ${e.message}")
        }
        releaseRecorderOnly()
        _isRecording.value = false
        _amplitudeLevel.value = 0
        startTimeMs = 0L
        return Pair(path, finalDuration)
    }

    private fun releaseRecorderOnly() {
        try {
            mediaRecorder?.reset()
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
    }

    fun release() {
        stopRecording()
    }

    companion object {
        private const val TAG = "IncidentAudioRecorder"
    }
}

/**
 * Lightweight MediaPlayer wrapper for reviewing recorded SOS incident audio evidence.
 */
class IncidentAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null

    private val _playingIncidentId = MutableStateFlow<String?>(null)
    val playingIncidentId: StateFlow<String?> = _playingIncidentId.asStateFlow()

    fun togglePlay(incidentId: String, filePath: String?): Boolean {
        if (_playingIncidentId.value == incidentId) {
            stop()
            return false
        }
        stop()
        if (filePath.isNullOrBlank() || !File(filePath).exists()) return false

        return try {
            val player = MediaPlayer().apply {
                setDataSource(filePath)
                setOnCompletionListener {
                    stop()
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _playingIncidentId.value = incidentId
            true
        } catch (e: Exception) {
            Log.w("IncidentAudioPlayer", "Unable to play recording: ${e.message}")
            stop()
            false
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playingIncidentId.value = null
    }
}
