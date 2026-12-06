package com.followme.app.model

enum class DistanceUnit(val code: String) {
    MILES("mi"),
    KILOMETERS("km");

    companion object {
        fun fromCode(code: String?): DistanceUnit =
            if (code == "km") KILOMETERS else MILES
    }
}

enum class CompressionAction {
    ADDED,
    OVERWRITTEN
}

data class Coordinate(
    val lat: Double,
    val lng: Double,
    val timestamp: Long,
    val accuracy: Float? = null,
    val altitude: Double? = null
)

data class AppSettings(
    val unit: DistanceUnit = DistanceUnit.MILES,
    val maxSavedWalks: Int = 7
)

/**
 * Persisted walk record. All distance and speed values are strictly stored in metric
 * (meters and meters/second) and converted on display when Miles is selected.
 */
data class WalkRecord(
    val id: String,
    val walkNumber: Int,
    val startedAt: Long,
    val endedAt: Long,
    val durationMs: Long,
    val distanceMeters: Double,
    val averageSpeedMps: Double,
    val rawPointCount: Int,
    val coordinates: List<Coordinate>
)

data class ActiveWalkState(
    val isRecording: Boolean = false,
    val startedAt: Long? = null,
    val elapsedMs: Long = 0L,
    val coordinates: List<Coordinate> = emptyList(),
    val rawPointCount: Int = 0,
    val distanceMeters: Double = 0.0,
    val averageSpeedMps: Double = 0.0,
    val currentAccuracyMeters: Float? = null,
    val statusMessage: String = "Ready"
)
