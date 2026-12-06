package com.followme.app.data

import android.content.Context
import com.followme.app.model.ActiveWalkState
import com.followme.app.model.AppSettings
import com.followme.app.model.Coordinate
import com.followme.app.model.DistanceUnit
import com.followme.app.model.WalkRecord
import com.followme.app.util.GeoCompression
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Shared singleton repository bridging the Foreground Location Service and Compose UI.
 * Stores all walks strictly in metric (meters & m/s) in app-private storage, ordered latest -> oldest.
 */
object WalkRepository {
    private const val PREFS_NAME = "follow_me_settings"
    private const val KEY_UNIT = "display_unit"
    private const val KEY_MAX_WALKS = "max_saved_walks"
    private const val KEY_NEXT_WALK_NUMBER = "next_walk_number"
    private const val WALKS_FILENAME = "follow_me_walks.json"

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _walks = MutableStateFlow<List<WalkRecord>>(emptyList())
    val walks: StateFlow<List<WalkRecord>> = _walks.asStateFlow()

    private val _activeWalk = MutableStateFlow(ActiveWalkState())
    val activeWalk: StateFlow<ActiveWalkState> = _activeWalk.asStateFlow()

    private val _lastSavedWalkId = MutableStateFlow<String?>(null)
    val lastSavedWalkId: StateFlow<String?> = _lastSavedWalkId.asStateFlow()

    private val _overwroteNotice = MutableStateFlow<String?>(null)
    val overwroteNotice: StateFlow<String?> = _overwroteNotice.asStateFlow()

    private var nextWalkNumber = 1

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            loadSettingsFromPrefs()
            loadWalksFromDisk()
            initialized = true
        }
    }

    fun updateUnit(unit: DistanceUnit) {
        val updated = _settings.value.copy(unit = unit)
        _settings.value = updated
        persistSettings(updated)
    }

    fun updateMaxSavedWalks(limit: Int) {
        val clamped = GeoCompression.clampMaxSavedWalks(limit)
        val updated = _settings.value.copy(maxSavedWalks = clamped)
        _settings.value = updated
        persistSettings(updated)

        val current = _walks.value
        if (current.size > clamped) {
            val trimmed = sortLatestFirst(current).take(clamped)
            _walks.value = trimmed
            persistWalksToDisk(trimmed)
        }
    }

    fun dismissOverwroteNotice() {
        _overwroteNotice.value = null
    }

    fun clearLastSavedBanner() {
        _lastSavedWalkId.value = null
    }

    fun beginActiveWalk(startedAt: Long) {
        _lastSavedWalkId.value = null
        _overwroteNotice.value = null
        _activeWalk.value = ActiveWalkState(
            isRecording = true,
            startedAt = startedAt,
            elapsedMs = 0L,
            coordinates = emptyList(),
            rawPointCount = 0,
            distanceMeters = 0.0,
            averageSpeedMps = 0.0,
            currentAccuracyMeters = null,
            statusMessage = "Acquiring GPS signal…"
        )
    }

    fun onLocationCaptured(coord: Coordinate) {
        val current = _activeWalk.value
        if (!current.isRecording) return

        val (nextCoords, _) = GeoCompression.appendCompressedCoordinate(
            current.coordinates,
            coord
        )
        val distanceMeters = GeoCompression.calculatePathDistanceMeters(nextCoords)
        val startedAt = current.startedAt ?: coord.timestamp
        val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        val avgSpeed = if (elapsedMs > 0L) distanceMeters / (elapsedMs / 1000.0) else 0.0
        val accText = coord.accuracy?.let { "±${it.toInt()}m accuracy" } ?: "GPS locked"

        _activeWalk.value = current.copy(
            coordinates = nextCoords,
            rawPointCount = current.rawPointCount + 1,
            distanceMeters = distanceMeters,
            elapsedMs = elapsedMs,
            averageSpeedMps = avgSpeed,
            currentAccuracyMeters = coord.accuracy,
            statusMessage = "Recording every 2s · $accText"
        )
    }

    fun updateElapsedTick() {
        val current = _activeWalk.value
        if (!current.isRecording) return
        val startedAt = current.startedAt ?: return
        val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        val avgSpeed = if (elapsedMs > 0L) {
            current.distanceMeters / (elapsedMs / 1000.0)
        } else {
            0.0
        }
        _activeWalk.value = current.copy(
            elapsedMs = elapsedMs,
            averageSpeedMps = avgSpeed
        )
    }

    fun finishActiveWalk(): WalkRecord? {
        val current = _activeWalk.value
        if (!current.isRecording) return null

        val endedAt = System.currentTimeMillis()
        val startedAt = current.startedAt ?: endedAt
        val durationMs = (endedAt - startedAt).coerceAtLeast(1_000L)
        val distanceMeters = GeoCompression.calculatePathDistanceMeters(current.coordinates)
        val averageSpeedMps = distanceMeters / (durationMs / 1000.0)

        _activeWalk.value = ActiveWalkState(
            isRecording = false,
            startedAt = null,
            elapsedMs = durationMs,
            coordinates = current.coordinates,
            rawPointCount = current.rawPointCount,
            distanceMeters = distanceMeters,
            averageSpeedMps = averageSpeedMps,
            statusMessage = "Ready"
        )

        if (current.coordinates.isEmpty()) {
            return null
        }

        val limit = _settings.value.maxSavedWalks
        val walkNum = nextWalkNumber
        nextWalkNumber += 1

        val existingOrdered = sortLatestFirst(_walks.value)
        val evictedWalk = if (existingOrdered.size >= limit) existingOrdered.last() else null

        val saved = WalkRecord(
            id = "walk-$walkNum-$startedAt",
            walkNumber = walkNum,
            startedAt = startedAt,
            endedAt = endedAt,
            durationMs = durationMs,
            distanceMeters = distanceMeters,
            averageSpeedMps = averageSpeedMps,
            rawPointCount = current.rawPointCount,
            coordinates = current.coordinates
        )

        val updatedList = (listOf(saved) + existingOrdered).take(limit)
        _walks.value = updatedList
        _lastSavedWalkId.value = saved.id

        if (evictedWalk != null) {
            _overwroteNotice.value =
                "Rolling limit ($limit) reached: Walk #${saved.walkNumber} replaced oldest Walk #${evictedWalk.walkNumber}."
        }

        persistWalksToDisk(updatedList)
        persistNextWalkNumber(nextWalkNumber)
        return saved
    }

    fun deleteWalk(walkId: String) {
        val updated = _walks.value.filterNot { it.id == walkId }
        _walks.value = updated
        if (_lastSavedWalkId.value == walkId) {
            _lastSavedWalkId.value = null
        }
        persistWalksToDisk(updated)
    }

    private fun sortLatestFirst(list: List<WalkRecord>): List<WalkRecord> =
        list.sortedWith(
            compareByDescending<WalkRecord> { it.startedAt }
                .thenByDescending { it.walkNumber }
        )

    private fun prefs() = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun loadSettingsFromPrefs() {
        val p = prefs()
        val unit = DistanceUnit.fromCode(p.getString(KEY_UNIT, "mi"))
        val maxWalks = GeoCompression.clampMaxSavedWalks(
            p.getInt(KEY_MAX_WALKS, GeoCompression.DEFAULT_MAX_SAVED_WALKS)
        )
        nextWalkNumber = p.getInt(KEY_NEXT_WALK_NUMBER, 1).coerceAtLeast(1)
        _settings.value = AppSettings(unit = unit, maxSavedWalks = maxWalks)
    }

    private fun persistSettings(settings: AppSettings) {
        prefs().edit()
            .putString(KEY_UNIT, settings.unit.code)
            .putInt(KEY_MAX_WALKS, settings.maxSavedWalks)
            .apply()
    }

    private fun persistNextWalkNumber(num: Int) {
        prefs().edit().putInt(KEY_NEXT_WALK_NUMBER, num).apply()
    }

    private fun loadWalksFromDisk() {
        val file = File(appContext.filesDir, WALKS_FILENAME)
        if (!file.exists()) {
            _walks.value = emptyList()
            return
        }
        runCatching {
            val root = JSONArray(file.readText(Charsets.UTF_8))
            val parsed = mutableListOf<WalkRecord>()
            for (i in 0 until root.length()) {
                val obj = root.getJSONObject(i)
                val coordsArr = obj.getJSONArray("coordinates")
                val coords = mutableListOf<Coordinate>()
                for (j in 0 until coordsArr.length()) {
                    val c = coordsArr.getJSONObject(j)
                    coords.add(
                        Coordinate(
                            lat = c.getDouble("lat"),
                            lng = c.getDouble("lng"),
                            timestamp = c.getLong("timestamp"),
                            accuracy = if (c.has("accuracy") && !c.isNull("accuracy")) {
                                c.getDouble("accuracy").toFloat()
                            } else null,
                            altitude = if (c.has("altitude") && !c.isNull("altitude")) {
                                c.getDouble("altitude")
                            } else null
                        )
                    )
                }
                parsed.add(
                    WalkRecord(
                        id = obj.getString("id"),
                        walkNumber = obj.getInt("walkNumber"),
                        startedAt = obj.getLong("startedAt"),
                        endedAt = obj.getLong("endedAt"),
                        durationMs = obj.getLong("durationMs"),
                        distanceMeters = obj.getDouble("distanceMeters"),
                        averageSpeedMps = obj.getDouble("averageSpeedMps"),
                        rawPointCount = obj.getInt("rawPointCount"),
                        coordinates = coords
                    )
                )
            }
            val limit = _settings.value.maxSavedWalks
            val ordered = sortLatestFirst(parsed).take(limit)
            _walks.value = ordered
            val maxNum = ordered.maxOfOrNull { it.walkNumber } ?: 0
            if (nextWalkNumber <= maxNum) {
                nextWalkNumber = maxNum + 1
            }
        }.onFailure {
            _walks.value = emptyList()
        }
    }

    private fun persistWalksToDisk(walks: List<WalkRecord>) {
        runCatching {
            val root = JSONArray()
            walks.forEach { walk ->
                val obj = JSONObject()
                obj.put("id", walk.id)
                obj.put("walkNumber", walk.walkNumber)
                obj.put("startedAt", walk.startedAt)
                obj.put("endedAt", walk.endedAt)
                obj.put("durationMs", walk.durationMs)
                obj.put("distanceMeters", walk.distanceMeters)
                obj.put("averageSpeedMps", walk.averageSpeedMps)
                obj.put("rawPointCount", walk.rawPointCount)

                val coordsArr = JSONArray()
                walk.coordinates.forEach { c ->
                    val cObj = JSONObject()
                    cObj.put("lat", c.lat)
                    cObj.put("lng", c.lng)
                    cObj.put("timestamp", c.timestamp)
                    if (c.accuracy != null) cObj.put("accuracy", c.accuracy.toDouble())
                    if (c.altitude != null) cObj.put("altitude", c.altitude)
                    coordsArr.put(cObj)
                }
                obj.put("coordinates", coordsArr)
                root.put(obj)
            }
            val file = File(appContext.filesDir, WALKS_FILENAME)
            file.writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
