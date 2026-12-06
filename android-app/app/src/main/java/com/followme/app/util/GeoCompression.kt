package com.followme.app.util

import com.followme.app.model.CompressionAction
import com.followme.app.model.Coordinate
import com.followme.app.model.DistanceUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object GeoCompression {
    const val DEFAULT_MAX_SAVED_WALKS = 7
    const val MIN_SAVED_WALKS = 1
    const val MAX_ALLOWED_WALKS = 99
    const val CAPTURE_INTERVAL_MS = 2_000L

    private const val EARTH_RADIUS_M = 6_371_000.0
    private const val METERS_PER_MILE = 1_609.344
    private const val MPS_TO_MPH = 2.23693629
    private const val MPS_TO_KMH = 3.6

    fun clampMaxSavedWalks(value: Int): Int =
        value.coerceIn(MIN_SAVED_WALKS, MAX_ALLOWED_WALKS)

    private fun toRad(deg: Double): Double = deg * PI / 180.0
    private fun toDeg(rad: Double): Double = rad * 180.0 / PI

    fun haversineDistanceMeters(a: Coordinate, b: Coordinate): Double {
        val dLat = toRad(b.lat - a.lat)
        val dLng = toRad(b.lng - a.lng)
        val lat1 = toRad(a.lat)
        val lat2 = toRad(b.lat)

        val sinDLat = sin(dLat / 2.0)
        val sinDLng = sin(dLng / 2.0)

        val h = sinDLat * sinDLat + cos(lat1) * cos(lat2) * sinDLng * sinDLng
        return 2.0 * EARTH_RADIUS_M * atan2(sqrt(h), sqrt(max(0.0, 1.0 - h)))
    }

    fun calculatePathDistanceMeters(coords: List<Coordinate>): Double {
        if (coords.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until coords.size) {
            total += haversineDistanceMeters(coords[i - 1], coords[i])
        }
        return total
    }

    private fun initialBearingDegrees(a: Coordinate, b: Coordinate): Double {
        val lat1 = toRad(a.lat)
        val lat2 = toRad(b.lat)
        val dLng = toRad(b.lng - a.lng)

        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return (toDeg(atan2(y, x)) + 360.0) % 360.0
    }

    private fun angularDifferenceDegrees(b1: Double, b2: Double): Double {
        val diff = abs(b1 - b2) % 360.0
        return if (diff > 180.0) 360.0 - diff else diff
    }

    private fun perpendicularDistanceMeters(
        point: Coordinate,
        segStart: Coordinate,
        segEnd: Coordinate
    ): Double {
        val cosLat = cos(toRad(segStart.lat))
        val metersPerDegLat = 111_320.0
        val metersPerDegLng = 111_320.0 * cosLat

        val px = (point.lng - segStart.lng) * metersPerDegLng
        val py = (point.lat - segStart.lat) * metersPerDegLat

        val ex = (segEnd.lng - segStart.lng) * metersPerDegLng
        val ey = (segEnd.lat - segStart.lat) * metersPerDegLat

        val segLenSq = ex * ex + ey * ey
        if (segLenSq < 1e-6) {
            return hypot(px, py)
        }

        val t = max(0.0, min(1.0, (px * ex + py * ey) / segLenSq))
        val projX = t * ex
        val projY = t * ey
        return hypot(px - projX, py - projY)
    }

    /**
     * Checks whether three sequential coordinates (first -> second -> third)
     * lie in a generally straight forward line.
     */
    fun isGenerallyStraightLine(
        first: Coordinate,
        second: Coordinate,
        third: Coordinate,
        angleToleranceDeg: Double = 12.0,
        maxCrossTrackMeters: Double = 3.0
    ): Boolean {
        val d12 = haversineDistanceMeters(first, second)
        val d23 = haversineDistanceMeters(second, third)
        val d13 = haversineDistanceMeters(first, third)

        if (d12 < 0.75 || d23 < 0.75) {
            return d13 + 0.5 >= d12
        }

        val bearing12 = initialBearingDegrees(first, second)
        val bearing23 = initialBearingDegrees(second, third)
        val turnAngle = angularDifferenceDegrees(bearing12, bearing23)

        if (turnAngle > 90.0) return false

        val crossTrack = perpendicularDistanceMeters(second, first, third)
        return turnAngle <= angleToleranceDeg ||
            (crossTrack <= maxCrossTrackMeters && turnAngle <= 35.0)
    }

    /**
     * 3-point straight-line compression algorithm:
     * - First two coordinates are added directly.
     * - Incoming 3rd coordinate overwrites the 2nd if generally straight;
     *   otherwise appends and restarts compression from the coordinate
     *   immediately prior to the latest one added.
     */
    fun appendCompressedCoordinate(
        existing: List<Coordinate>,
        incoming: Coordinate
    ): Pair<List<Coordinate>, CompressionAction> {
        if (existing.size < 2) {
            return Pair(existing + incoming, CompressionAction.ADDED)
        }

        val first = existing[existing.size - 2]
        val second = existing[existing.size - 1]

        return if (isGenerallyStraightLine(first, second, incoming)) {
            val next = existing.dropLast(1) + incoming
            Pair(next, CompressionAction.OVERWRITTEN)
        } else {
            Pair(existing + incoming, CompressionAction.ADDED)
        }
    }

    fun formatDistance(meters: Double, unit: DistanceUnit): Pair<String, String> {
        val safeMeters = if (meters.isFinite() && meters > 0.0) meters else 0.0
        return when (unit) {
            DistanceUnit.MILES -> {
                val miles = safeMeters / METERS_PER_MILE
                val text = if (miles < 10.0) {
                    String.format(Locale.US, "%.2f", miles)
                } else {
                    String.format(Locale.US, "%.1f", miles)
                }
                Pair(text, "mi")
            }
            DistanceUnit.KILOMETERS -> {
                val km = safeMeters / 1000.0
                val text = if (km < 10.0) {
                    String.format(Locale.US, "%.2f", km)
                } else {
                    String.format(Locale.US, "%.1f", km)
                }
                Pair(text, "km")
            }
        }
    }

    fun formatSpeed(mps: Double, unit: DistanceUnit): Pair<String, String> {
        val safeMps = if (mps.isFinite() && mps > 0.0) mps else 0.0
        return when (unit) {
            DistanceUnit.MILES -> Pair(
                String.format(Locale.US, "%.2f", safeMps * MPS_TO_MPH),
                "mph"
            )
            DistanceUnit.KILOMETERS -> Pair(
                String.format(Locale.US, "%.2f", safeMps * MPS_TO_KMH),
                "km/h"
            )
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = max(0L, durationMs / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatWalkDate(timestamp: Long): String {
        val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        return fmt.format(Date(timestamp))
    }

    fun calculateCompressionPercent(rawCount: Int, compressedCount: Int): Int {
        if (rawCount <= 0 || compressedCount >= rawCount) return 0
        return (((rawCount - compressedCount).toDouble() / rawCount.toDouble()) * 100.0).roundToInt()
    }
}
