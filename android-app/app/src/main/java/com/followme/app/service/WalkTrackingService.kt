package com.followme.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.followme.app.MainActivity
import com.followme.app.data.WalkRepository
import com.followme.app.model.Coordinate
import com.followme.app.util.GeoCompression
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Native Android Foreground Location Service.
 * Keeps GPS recording every 2 seconds reliably even when the screen is turned off
 * and the Pixel phone is locked in a pocket.
 */
class WalkTrackingService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            // Filter out very poor cell-tower fixes once we have a lock
            val currentPoints = WalkRepository.activeWalk.value.rawPointCount
            val maxAllowedAccuracy = if (currentPoints == 0) 75f else 50f
            if (loc.hasAccuracy() && loc.accuracy > maxAllowedAccuracy) {
                return
            }

            val coord = Coordinate(
                lat = loc.latitude,
                lng = loc.longitude,
                timestamp = if (loc.time > 0L) loc.time else System.currentTimeMillis(),
                accuracy = if (loc.hasAccuracy()) loc.accuracy else null,
                altitude = if (loc.hasAltitude()) loc.altitude else null
            )
            WalkRepository.onLocationCaptured(coord)
            refreshNotification()
        }
    }

    override fun onCreate() {
        super.onCreate()
        WalkRepository.init(applicationContext)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startTracking()
            ACTION_STOP -> stopTracking()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        timerJob?.cancel()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startTracking() {
        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            stopSelf()
            return
        }

        WalkRepository.beginActiveWalk(System.currentTimeMillis())

        val notification = buildNotification()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                0
            }
        )

        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            GeoCompression.CAPTURE_INTERVAL_MS
        )
            .setMinUpdateIntervalMillis(GeoCompression.CAPTURE_INTERVAL_MS)
            .setMaxUpdateDelayMillis(GeoCompression.CAPTURE_INTERVAL_MS)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (_: SecurityException) {
            stopTracking()
            return
        }

        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && WalkRepository.activeWalk.value.isRecording) {
                WalkRepository.updateElapsedTick()
                refreshNotification()
                delay(1_000L)
            }
        }
    }

    private fun stopTracking() {
        timerJob?.cancel()
        timerJob = null
        fusedLocationClient.removeLocationUpdates(locationCallback)
        WalkRepository.finishActiveWalk()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Walk Tracking",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps Follow Me GPS tracking active with the screen off"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val active = WalkRepository.activeWalk.value
        val unit = WalkRepository.settings.value.unit
        val (distVal, distUnit) = GeoCompression.formatDistance(active.distanceMeters, unit)
        val elapsed = GeoCompression.formatDuration(active.elapsedMs)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WalkTrackingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Follow Me · Recording Walk")
            .setContentText("$distVal $distUnit · $elapsed · ${active.coordinates.size} pts")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopPending)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun refreshNotification() {
        if (!WalkRepository.activeWalk.value.isRecording) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    companion object {
        private const val CHANNEL_ID = "follow_me_walk_tracking"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.followme.app.action.START_WALK"
        const val ACTION_STOP = "com.followme.app.action.STOP_WALK"

        fun start(context: Context) {
            val intent = Intent(context, WalkTrackingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WalkTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
