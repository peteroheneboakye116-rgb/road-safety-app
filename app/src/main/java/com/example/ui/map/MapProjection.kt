package com.example.ui.map

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh

object MapProjection {

    /**
     * Projects spherical latitude/longitude into 2D screen coordinates
     * using the standard Web Mercator EPSG:3857 projection formula.
     */
    fun project(
        lat: Double,
        lng: Double,
        centerLat: Double,
        centerLng: Double,
        zoom: Double,
        canvasWidth: Float,
        canvasHeight: Float
    ): Offset {
        val scale = 256.0 * 2.0.pow(zoom)

        val x = (lng + 180.0) / 360.0 * scale
        val sinLat = sin(Math.toRadians(lat)).coerceIn(-0.9999, 0.9999)
        val y = (0.5 - ln((1.0 + sinLat) / (1.0 - sinLat)) / (4.0 * PI)) * scale

        val centerX = (centerLng + 180.0) / 360.0 * scale
        val sinCenterLat = sin(Math.toRadians(centerLat)).coerceIn(-0.9999, 0.9999)
        val centerY = (0.5 - ln((1.0 + sinCenterLat) / (1.0 - sinCenterLat)) / (4.0 * PI)) * scale

        val screenX = (canvasWidth / 2f + (x - centerX)).toFloat()
        val screenY = (canvasHeight / 2f + (y - centerY)).toFloat()

        return Offset(screenX, screenY)
    }

    /**
     * Converts screen touch coordinate (x, y) back into real-world (lat, lng).
     */
    fun unproject(
        screenX: Float,
        screenY: Float,
        centerLat: Double,
        centerLng: Double,
        zoom: Double,
        canvasWidth: Float,
        canvasHeight: Float
    ): Pair<Double, Double> {
        val scale = 256.0 * 2.0.pow(zoom)

        val centerX = (centerLng + 180.0) / 360.0 * scale
        val sinCenterLat = sin(Math.toRadians(centerLat)).coerceIn(-0.9999, 0.9999)
        val centerY = (0.5 - ln((1.0 + sinCenterLat) / (1.0 - sinCenterLat)) / (4.0 * PI)) * scale

        val targetX = centerX + (screenX - canvasWidth / 2f)
        val targetY = centerY + (screenY - canvasHeight / 2f)

        val targetLng = (targetX / scale * 360.0) - 180.0
        val n = PI - 2.0 * PI * targetY / scale
        val targetLat = Math.toDegrees(atan(sinh(n)))

        return Pair(
            targetLat.coerceIn(-85.0, 85.0),
            targetLng.coerceIn(-180.0, 180.0)
        )
    }

    /**
     * Haversine formula to compute distance in kilometers between two points.
     */
    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0 // Earth radius in km
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan(kotlin.math.sqrt(a) / kotlin.math.sqrt(1 - a))
        return r * c
    }

    fun lon2tile(lon: Double, z: Int): Int {
        val n = 1 shl z
        return (((lon + 180.0) / 360.0) * n).toInt().coerceIn(0, n - 1)
    }

    fun lat2tile(lat: Double, z: Int): Int {
        val latRad = Math.toRadians(lat).coerceIn(-1.4844222, 1.4844222)
        val n = 1 shl z
        val yVal = ((1.0 - kotlin.math.ln(kotlin.math.tan(latRad) + 1.0 / kotlin.math.cos(latRad)) / Math.PI) / 2.0) * n
        return yVal.toInt().coerceIn(0, n - 1)
    }

    fun tile2lon(x: Int, z: Int): Double {
        val n = 1 shl z
        return (x.toDouble() / n * 360.0) - 180.0
    }

    fun tile2lat(y: Int, z: Int): Double {
        val n = 1 shl z
        val n2 = Math.PI - (2.0 * Math.PI * y.toDouble() / n)
        return Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(n2)))
    }
}
