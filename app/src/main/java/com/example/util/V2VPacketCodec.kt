package com.example.util

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Compact 20-byte vehicle telemetry payload (21 bytes on air with message-type byte).
 * Coordinates use fixed-point 1e7 scaling (~1.1 cm resolution).
 */
data class VehiclePacket(
    val vehicleId: Int,
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float,
    val bearingDeg: Float,
    val timestampSec: Int = (System.currentTimeMillis() / 1000L).toInt()
) {
    fun toBytes(): ByteArray = ByteBuffer.allocate(PAYLOAD_BYTES)
        .order(ByteOrder.BIG_ENDIAN)
        .apply {
            putInt(vehicleId)
            putInt((latitude.coerceIn(-90.0, 90.0) * COORD_SCALE).roundToInt())
            putInt((longitude.coerceIn(-180.0, 180.0) * COORD_SCALE).roundToInt())
            putShort((speedMps.coerceIn(0f, MAX_SPEED_MPS) * FIXED_POINT_SCALE).roundToInt().toShort())
            val normalizedBearing = ((bearingDeg % 360f) + 360f) % 360f
            putShort((normalizedBearing * FIXED_POINT_SCALE).roundToInt().toShort())
            putInt(timestampSec)
        }
        .array()

    companion object {
        const val PAYLOAD_BYTES = 20
        private const val COORD_SCALE = 1e7
        private const val FIXED_POINT_SCALE = 100f
        private const val MAX_SPEED_MPS = 650f

        fun fromBytes(bytes: ByteArray, offset: Int = 0): VehiclePacket? {
            if (bytes.size - offset < PAYLOAD_BYTES) return null
            val buffer = ByteBuffer.wrap(bytes, offset, PAYLOAD_BYTES).order(ByteOrder.BIG_ENDIAN)
            val vehicleId = buffer.int
            val lat = buffer.int / COORD_SCALE
            val lon = buffer.int / COORD_SCALE
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
            val speedMps = (buffer.short.toInt() and 0xFFFF) / FIXED_POINT_SCALE
            val bearingDeg = (buffer.short.toInt() and 0xFFFF) / FIXED_POINT_SCALE
            val timestampSec = buffer.int
            return VehiclePacket(
                vehicleId = vehicleId,
                latitude = lat,
                longitude = lon,
                speedMps = speedMps,
                bearingDeg = bearingDeg,
                timestampSec = timestampSec
            )
        }
    }
}

/**
 * Compact 15-byte road hazard mesh payload (16 bytes on air with message-type byte).
 */
data class HazardMeshPacket(
    val hazardHashId: Int,
    val hazardTypeCode: Byte,
    val latitude: Double,
    val longitude: Double,
    val reportedAgeMinutes: Int = 0
) {
    val hazardLabel: String
        get() = V2VPacketCodec.codeToType(hazardTypeCode)
}

sealed class V2VRadioMessage {
    data class LiveVehicle(val packet: VehiclePacket) : V2VRadioMessage()
    data class SharedHazard(val packet: HazardMeshPacket) : V2VRadioMessage()
}

/**
 * Binary encoder/decoder for connectionless BLE V2V advertising frames:
 * - Vehicle telemetry frame: 21 bytes (fit within 31-byte Legacy BLE & Extended Advertising)
 * - Hazard mesh relay frame: 16 bytes
 */
object V2VPacketCodec {
    const val MANUFACTURER_ID = 0xFFFF
    const val VEHICLE_FRAME_BYTES = 21
    const val HAZARD_FRAME_BYTES = 16

    private const val TYPE_VEHICLE: Byte = 0x01
    private const val TYPE_HAZARD: Byte = 0x02
    private const val COORD_SCALE = 1e7

    fun encodeVehicle(packet: VehiclePacket): ByteArray =
        ByteBuffer.allocate(VEHICLE_FRAME_BYTES)
            .order(ByteOrder.BIG_ENDIAN)
            .put(TYPE_VEHICLE)
            .put(packet.toBytes())
            .array()

    fun encodeHazard(packet: HazardMeshPacket): ByteArray =
        ByteBuffer.allocate(HAZARD_FRAME_BYTES)
            .order(ByteOrder.BIG_ENDIAN)
            .apply {
                put(TYPE_HAZARD)
                putInt(packet.hazardHashId)
                put(packet.hazardTypeCode)
                putInt((packet.latitude.coerceIn(-90.0, 90.0) * COORD_SCALE).roundToInt())
                putInt((packet.longitude.coerceIn(-180.0, 180.0) * COORD_SCALE).roundToInt())
                putShort(packet.reportedAgeMinutes.coerceIn(0, 65535).toShort())
            }
            .array()

    fun encodeHazard(
        hazardId: String,
        hazardType: String,
        latitude: Double,
        longitude: Double,
        reportedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): ByteArray {
        val ageMinutes = (((nowMs - reportedAtMs).coerceAtLeast(0L)) / 60_000L).toInt().coerceIn(0, 65535)
        return encodeHazard(
            HazardMeshPacket(
                hazardHashId = hazardId.hashCode(),
                hazardTypeCode = typeToCode(hazardType),
                latitude = latitude,
                longitude = longitude,
                reportedAgeMinutes = ageMinutes
            )
        )
    }

    fun decode(bytes: ByteArray): V2VRadioMessage? {
        if (bytes.isEmpty()) return null
        return when (bytes[0]) {
            TYPE_VEHICLE -> {
                if (bytes.size < VEHICLE_FRAME_BYTES) return null
                VehiclePacket.fromBytes(bytes, offset = 1)?.let { V2VRadioMessage.LiveVehicle(it) }
            }
            TYPE_HAZARD -> {
                if (bytes.size < HAZARD_FRAME_BYTES) return null
                val buffer = ByteBuffer.wrap(bytes, 1, HazardMeshPacket_PAYLOAD_BYTES).order(ByteOrder.BIG_ENDIAN)
                val hashId = buffer.int
                val typeCode = buffer.get()
                val lat = buffer.int / COORD_SCALE
                val lon = buffer.int / COORD_SCALE
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
                val ageMins = buffer.short.toInt() and 0xFFFF
                V2VRadioMessage.SharedHazard(
                    HazardMeshPacket(
                        hazardHashId = hashId,
                        hazardTypeCode = typeCode,
                        latitude = lat,
                        longitude = lon,
                        reportedAgeMinutes = ageMins
                    )
                )
            }
            else -> null
        }
    }

    fun typeToCode(hazardType: String): Byte = when {
        hazardType.contains("Pothole", ignoreCase = true) -> 1
        hazardType.contains("Accident", ignoreCase = true) -> 2
        hazardType.contains("Broken", ignoreCase = true) -> 3
        hazardType.contains("Roadblock", ignoreCase = true) -> 4
        hazardType.contains("Police", ignoreCase = true) || hazardType.contains("Checkpoint", ignoreCase = true) -> 5
        hazardType.contains("Flood", ignoreCase = true) -> 6
        hazardType.contains("Curve", ignoreCase = true) -> 7
        hazardType.contains("Bump", ignoreCase = true) || hazardType.contains("Ramp", ignoreCase = true) -> 8
        else -> 0
    }

    fun codeToType(code: Byte): String = when (code.toInt()) {
        1 -> "Pothole"
        2 -> "Accident"
        3 -> "Broken-Down Vehicle"
        4 -> "Roadblock"
        5 -> "Police Checkpoint"
        6 -> "Flooded Road"
        7 -> "Sharp Curve"
        8 -> "Speed Bump"
        else -> "Road Hazard"
    }

    private const val HazardMeshPacket_PAYLOAD_BYTES = 15
}
