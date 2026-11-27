package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import android.util.Base64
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
import java.util.ArrayDeque

data class CapturedRadioAudio(
    val audioBase64: String,
    val durationMs: Int,
    val byteSize: Int
)

data class QueuedVoiceClip(
    val clipId: String,
    val audioBase64: String,
    val senderLabel: String,
    val isCallAudio: Boolean
)

/**
 * Hardware audio engine for Road Radio Push-To-Talk (PTT) and Direct Colleague Calls.
 * Captures compact AAC-LC `.m4a` clips (~24 kbps mono) encoded as Base64 for Firestore real-time relay,
 * plays incoming Base64 voice clips in an ordered speaker/earpiece queue, and emits crisp radio squelch tones.
 */
class RoadRadioAudioManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var mediaRecorder: MediaRecorder? = null
    private var mediaPlayer: MediaPlayer? = null
    private var telemetryJob: Job? = null
    private var ringtoneJob: Job? = null

    private var currentRecordFile: File? = null
    private var recordStartedAtMs: Long = 0L

    private val clipQueue = ArrayDeque<QueuedVoiceClip>()
    private var isQueuePlaying = false

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitudeLevel = MutableStateFlow(0)
    val amplitudeLevel: StateFlow<Int> = _amplitudeLevel.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0)
    val recordingDurationMs: StateFlow<Int> = _recordingDurationMs.asStateFlow()

    private val _playingClipId = MutableStateFlow<String?>(null)
    val playingClipId: StateFlow<String?> = _playingClipId.asStateFlow()

    private val _isSpeakerphoneOn = MutableStateFlow(true)
    val isSpeakerphoneOn: StateFlow<Boolean> = _isSpeakerphoneOn.asStateFlow()

    private val _audioError = MutableStateFlow<String?>(null)
    val audioError: StateFlow<String?> = _audioError.asStateFlow()

    fun startCapture(prefix: String = "ptt"): Boolean {
        if (_isRecording.value) return true
        val dir = File(context.cacheDir, "road_radio_audio").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.m4a")
        _audioError.value = null
        _amplitudeLevel.value = 0
        _recordingDurationMs.value = 0
        recordStartedAtMs = System.currentTimeMillis()

        return try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(24_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            currentRecordFile = file
            _isRecording.value = true
            playToneSafe(ToneGenerator.TONE_PROP_BEEP, 90)
            startTelemetryLoop()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Microphone capture unavailable: ${e.message}")
            releaseRecorderOnly()
            file.delete()
            currentRecordFile = null
            _isRecording.value = false
            _audioError.value = e.localizedMessage ?: "Microphone capture unavailable on this device"
            false
        }
    }

    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch {
            while (isActive && _isRecording.value) {
                _recordingDurationMs.value = (System.currentTimeMillis() - recordStartedAtMs).toInt().coerceAtLeast(0)
                val amp = try {
                    mediaRecorder?.maxAmplitude ?: 0
                } catch (_: Exception) {
                    0
                }
                _amplitudeLevel.value = amp
                delay(120L)
            }
        }
    }

    fun stopCaptureAndEncode(): CapturedRadioAudio? {
        telemetryJob?.cancel()
        telemetryJob = null
        val elapsedMs = if (recordStartedAtMs > 0L) {
            (System.currentTimeMillis() - recordStartedAtMs).toInt().coerceAtLeast(250)
        } else {
            _recordingDurationMs.value
        }

        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.d(TAG, "MediaRecorder stop completed: ${e.message}")
        }
        releaseRecorderOnly()
        _isRecording.value = false
        _amplitudeLevel.value = 0
        recordStartedAtMs = 0L
        playToneSafe(ToneGenerator.TONE_PROP_ACK, 85)

        val file = currentRecordFile
        currentRecordFile = null
        if (file == null || !file.exists() || file.length() <= 64L) {
            file?.delete()
            return null
        }

        return try {
            val rawBytes = file.readBytes()
            file.delete()
            val encoded = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
            if (encoded.length > MAX_BASE64_LENGTH) {
                _audioError.value = "Voice clip exceeded compact radio limit"
                null
            } else {
                CapturedRadioAudio(
                    audioBase64 = encoded,
                    durationMs = elapsedMs.coerceIn(250, 60_000),
                    byteSize = rawBytes.size
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed encoding recorded radio clip: ${e.message}")
            file.delete()
            null
        }
    }

    fun cancelCapture() {
        telemetryJob?.cancel()
        telemetryJob = null
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {
        }
        releaseRecorderOnly()
        currentRecordFile?.delete()
        currentRecordFile = null
        _isRecording.value = false
        _amplitudeLevel.value = 0
        _recordingDurationMs.value = 0
        recordStartedAtMs = 0L
    }

    fun enqueueVoiceClip(clip: QueuedVoiceClip) {
        if (clip.audioBase64.isBlank()) return
        synchronized(clipQueue) {
            if (clipQueue.size >= MAX_QUEUED_CLIPS) {
                clipQueue.pollFirst()
            }
            clipQueue.addLast(clip)
        }
        if (!isQueuePlaying) {
            playNextInQueue()
        }
    }

    fun togglePlayClip(clipId: String, audioBase64: String) {
        if (_playingClipId.value == clipId) {
            stopPlayback()
            return
        }
        stopPlayback()
        enqueueVoiceClip(
            QueuedVoiceClip(
                clipId = clipId,
                audioBase64 = audioBase64,
                senderLabel = "Replay",
                isCallAudio = false
            )
        )
    }

    private fun playNextInQueue() {
        val next = synchronized(clipQueue) { clipQueue.pollFirst() }
        if (next == null) {
            isQueuePlaying = false
            _playingClipId.value = null
            return
        }
        isQueuePlaying = true
        try {
            val bytes = Base64.decode(next.audioBase64, Base64.DEFAULT)
            val dir = File(context.cacheDir, "road_radio_rx").apply { mkdirs() }
            val tempFile = File(dir, "rx_${next.clipId.take(24)}_${System.currentTimeMillis()}.m4a")
            tempFile.writeBytes(bytes)

            applyAudioRouting(speakerphone = _isSpeakerphoneOn.value)

            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(
                            if (next.isCallAudio) AudioAttributes.USAGE_VOICE_COMMUNICATION
                            else AudioAttributes.USAGE_MEDIA
                        )
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(tempFile.absolutePath)
                setOnCompletionListener {
                    tempFile.delete()
                    releasePlayerOnly()
                    playNextInQueue()
                }
                setOnErrorListener { _, _, _ ->
                    tempFile.delete()
                    releasePlayerOnly()
                    playNextInQueue()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _playingClipId.value = next.clipId
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play voice clip: ${e.message}")
            releasePlayerOnly()
            playNextInQueue()
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        _isSpeakerphoneOn.value = enabled
        applyAudioRouting(speakerphone = enabled)
    }

    private fun applyAudioRouting(speakerphone: Boolean) {
        try {
            @Suppress("DEPRECATION")
            audioManager?.let { am ->
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                am.isSpeakerphoneOn = speakerphone
            }
        } catch (_: Exception) {
        }
    }

    fun startIncomingRingtone() {
        if (ringtoneJob?.isActive == true) return
        ringtoneJob = scope.launch {
            while (isActive) {
                playToneSafe(ToneGenerator.TONE_SUP_RINGTONE, 650)
                delay(1800L)
            }
        }
    }

    fun stopIncomingRingtone() {
        ringtoneJob?.cancel()
        ringtoneJob = null
    }

    fun playConnectedChime() {
        playToneSafe(ToneGenerator.TONE_PROP_BEEP2, 180)
    }

    fun playHangupChime() {
        playToneSafe(ToneGenerator.TONE_PROP_NACK, 200)
    }

    private fun playToneSafe(toneType: Int, durationMs: Int) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 65)
            tg.startTone(toneType, durationMs)
            scope.launch {
                delay(durationMs + 80L)
                try {
                    tg.release()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    fun stopPlayback() {
        synchronized(clipQueue) {
            clipQueue.clear()
        }
        isQueuePlaying = false
        releasePlayerOnly()
        _playingClipId.value = null
    }

    private fun releaseRecorderOnly() {
        try {
            mediaRecorder?.reset()
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
    }

    private fun releasePlayerOnly() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    fun release() {
        stopIncomingRingtone()
        cancelCapture()
        stopPlayback()
        try {
            audioManager?.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "RoadRadioAudioManager"
        private const val MAX_BASE64_LENGTH = 235_000
        private const val MAX_QUEUED_CLIPS = 12
    }
}
