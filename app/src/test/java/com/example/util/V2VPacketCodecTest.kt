package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V2VPacketCodecTest {

    @Test
    fun encodeAndDecodeVehiclePacket_preservesTelemetryWithin21Bytes() {
        val original = VehiclePacket(
            vehicleId = 987654,
            latitude = 5.6037123,
            longitude = -0.1870456,
            speedMps = 22.35f,
            bearingDeg = 315.42f,
            timestampSec = 1_730_000_123
        )

        val frame = V2VPacketCodec.encodeVehicle(original)
        assertEquals(V2VPacketCodec.VEHICLE_FRAME_BYTES, frame.size)

        val decoded = V2VPacketCodec.decode(frame) as? V2VRadioMessage.LiveVehicle
        assertNotNull(decoded)
        val packet = decoded!!.packet
        assertEquals(987654, packet.vehicleId)
        assertEquals(5.6037123, packet.latitude, 1e-6)
        assertEquals(-0.1870456, packet.longitude, 1e-6)
        assertEquals(22.35f, packet.speedMps, 0.02f)
        assertEquals(315.42f, packet.bearingDeg, 0.02f)
        assertEquals(1_730_000_123, packet.timestampSec)
    }

    @Test
    fun encodeAndDecodeHazardPacket_mapsTypesAndAgeWithin16Bytes() {
        val nowMs = 1_730_000_000_000L
        val tenMinsAgoMs = nowMs - (10 * 60_000L)

        val frame = V2VPacketCodec.encodeHazard(
            hazardId = "hz_nsawam_01",
            hazardType = "Police Checkpoint",
            latitude = 5.8051234,
            longitude = -0.3519876,
            reportedAtMs = tenMinsAgoMs,
            nowMs = nowMs
        )
        assertEquals(V2VPacketCodec.HAZARD_FRAME_BYTES, frame.size)

        val decoded = V2VPacketCodec.decode(frame) as? V2VRadioMessage.SharedHazard
        assertNotNull(decoded)
        val packet = decoded!!.packet
        assertEquals("hz_nsawam_01".hashCode(), packet.hazardHashId)
        assertEquals("Police Checkpoint", packet.hazardLabel)
        assertEquals(5.8051234, packet.latitude, 1e-6)
        assertEquals(-0.3519876, packet.longitude, 1e-6)
        assertEquals(10, packet.reportedAgeMinutes)
    }

    @Test
    fun decode_rejectsMalformedTruncatedOrUnknownPackets() {
        assertNull(V2VPacketCodec.decode(ByteArray(0)))
        assertNull(V2VPacketCodec.decode(byteArrayOf(0x01, 0x02, 0x03)))
        assertNull(V2VPacketCodec.decode(byteArrayOf(0x02, 0x01, 0x02)))
        assertNull(V2VPacketCodec.decode(ByteArray(21) { 0x7F }))
    }

    @Test
    fun typeMapping_roundTripsAllKnownRoadHazardLabels() {
        val types = listOf(
            "Pothole",
            "Accident",
            "Broken-Down Vehicle",
            "Roadblock",
            "Police Checkpoint",
            "Flooded Road",
            "Sharp Curve",
            "Speed Bump"
        )
        types.forEach { label ->
            val code = V2VPacketCodec.typeToCode(label)
            assertTrue(code > 0)
            assertEquals(label, V2VPacketCodec.codeToType(code))
        }
        assertEquals(0.toByte(), V2VPacketCodec.typeToCode("Unknown Hazard"))
        assertEquals("Road Hazard", V2VPacketCodec.codeToType(0))
    }

    @Test
    fun vehicleBearingWrapAndSpeedClamping_stayWithinProtocolBounds() {
        val packet = VehiclePacket(
            vehicleId = 42,
            latitude = 6.6885,
            longitude = -1.6244,
            speedMps = -5f,
            bearingDeg = 725.5f,
            timestampSec = 1000
        )
        val frame = V2VPacketCodec.encodeVehicle(packet)
        val decoded = (V2VPacketCodec.decode(frame) as V2VRadioMessage.LiveVehicle).packet
        assertEquals(0f, decoded.speedMps, 0.01f)
        assertEquals(5.5f, decoded.bearingDeg, 0.02f)
    }
}
