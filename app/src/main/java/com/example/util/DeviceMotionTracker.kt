package com.example.util

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Monitors physical device acceleration / motion using Android hardware sensors
 * (`TYPE_LINEAR_ACCELERATION` with fallback to high-pass filtered `TYPE_ACCELEROMETER`)
 * combined with GPS speed/displacement telemetry to distinguish true vehicle motion from
 * stationary GPS jitter.
 */
class DeviceMotionTracker(context: Context) : SensorEventListener {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val linearAccelSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val accelSensor: Sensor? =
        if (linearAccelSensor == null) sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null

    private val _isDeviceMoving = MutableStateFlow(false)
    val isDeviceMoving: StateFlow<Boolean> = _isDeviceMoving.asStateFlow()

    private val _motionMagnitudeMps2 = MutableStateFlow(0f)
    val motionMagnitudeMps2: StateFlow<Float> = _motionMagnitudeMps2.asStateFlow()

    private val gravity = FloatArray(3)
    private var lastMotionDetectedAtMs: Long = 0L
    private var isRegistered = false

    fun start() {
        if (isRegistered) return
        val sensor = linearAccelSensor ?: accelSensor ?: return
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        sensorManager?.unregisterListener(this)
        isRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val now = System.currentTimeMillis()
        val magnitude = when (event.sensor.type) {
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                sqrt(x * x + y * y + z * z)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val alpha = 0.8f
                gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                val lx = event.values[0] - gravity[0]
                val ly = event.values[1] - gravity[1]
                val lz = event.values[2] - gravity[2]
                sqrt(lx * lx + ly * ly + lz * lz)
            }
            else -> 0f
        }

        _motionMagnitudeMps2.value = magnitude
        if (magnitude >= MOTION_THRESHOLD_MPS2) {
            lastMotionDetectedAtMs = now
            if (!_isDeviceMoving.value) {
                _isDeviceMoving.value = true
            }
        } else if (_isDeviceMoving.value && (now - lastMotionDetectedAtMs) > MOTION_HOLD_MS) {
            _isDeviceMoving.value = false
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        const val MOTION_THRESHOLD_MPS2 = 0.45f
        const val MOTION_HOLD_MS = 3000L

        /**
         * Resolves live vehicle speed in km/h from GPS hardware `speed` (m/s), consecutive
         * coordinate displacement, and physical device motion state.
         */
        fun computeLiveSpeedKmh(
            hasGpsSpeed: Boolean,
            gpsSpeedMps: Float,
            prevLat: Double?,
            prevLng: Double?,
            prevTimestampMs: Long?,
            curLat: Double,
            curLng: Double,
            curTimestampMs: Long,
            isSensorMoving: Boolean
        ): Int {
            val rawKmh = when {
                hasGpsSpeed && gpsSpeedMps >= 0f -> (gpsSpeedMps * 3.6).toInt()
                prevLat != null && prevLng != null && prevTimestampMs != null -> {
                    val dtSec = (curTimestampMs - prevTimestampMs) / 1000.0
                    if (dtSec in 0.4..30.0) {
                        val distM = haversineMeters(prevLat, prevLng, curLat, curLng)
                        if (distM >= 1.5) ((distM / dtSec) * 3.6).toInt() else 0
                    } else 0
                }
                else -> 0
            }.coerceIn(0, 260)

            // Suppress tiny stationary GPS drift when device accelerometer reports still
            return if (!isSensorMoving && rawKmh < 3) 0 else rawKmh
        }

        /**
         * Resolves compass heading (0..360) from GPS bearing or displacement between consecutive fixes.
         */
        fun computeHeadingDegrees(
            hasBearing: Boolean,
            gpsBearing: Float,
            prevLat: Double?,
            prevLng: Double?,
            curLat: Double,
            curLng: Double,
            fallbackHeading: Double
        ): Double {
            if (hasBearing && gpsBearing in 0f..360f) {
                return gpsBearing.toDouble()
            }
            if (prevLat != null && prevLng != null) {
                val distM = haversineMeters(prevLat, prevLng, curLat, curLng)
                if (distM >= 2.0) {
                    val phi1 = Math.toRadians(prevLat)
                    val phi2 = Math.toRadians(curLat)
                    val dLon = Math.toRadians(curLng - prevLng)
                    val y = sin(dLon) * cos(phi2)
                    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
                    val deg = (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
                    if (!deg.isNaN()) return deg
                }
            }
            return fallbackHeading
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadius = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(abs(a)), sqrt(abs(1 - a)))
            return earthRadius * c
        }
    }
}
