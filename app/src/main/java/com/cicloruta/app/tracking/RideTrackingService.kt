package com.cicloruta.app.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cicloruta.app.MainActivity
import com.cicloruta.app.R
import com.cicloruta.app.data.local.LocalStore
import com.cicloruta.app.data.model.RideSnapshot
import com.cicloruta.app.data.model.RideStatus
import com.cicloruta.app.data.model.RideSummary
import com.cicloruta.app.data.remote.FirestoreRepository
import com.cicloruta.app.data.route.RouteGeometry
import com.cicloruta.app.notifications.AppNotifications
import com.cicloruta.app.util.BackgroundWork
import com.cicloruta.app.util.Format
import com.cicloruta.app.util.GeoPoint
import com.cicloruta.app.wear.WearBridge
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground Service de ubicacion: mantiene el GPS activo con la pantalla
 * apagada o la app en segundo plano, acumula metricas y sincroniza con el reloj.
 */
class RideTrackingService : Service() {

    companion object {
        const val ACTION_START = "com.cicloruta.app.action.START"
        const val ACTION_STOP = "com.cicloruta.app.action.STOP"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, RideTrackingService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RideTrackingService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }
    }

    private lateinit var fused: FusedLocationProviderClient
    private lateinit var store: LocalStore
    private lateinit var firestore: FirestoreRepository

    private var tracker: RideTracker? = null
    private var geometry: RouteGeometry? = null
    private var lastPoint: GeoPoint? = null
    private var lastBearing: Float = 0f

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val ticker = object : Runnable {
        override fun run() {
            publish()
            handler.postDelayed(this, 1000L)
        }
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { onFix(it) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        store = LocalStore(this)
        firestore = FirestoreRepository(this)
        AppNotifications.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> beginRide()
            ACTION_STOP -> endRide()
            else -> if (tracker == null) stopSelf()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun beginRide() {
        if (tracker != null) return
        enterForeground()
        val weight = store.weightKg.takeIf { it > 0.0 } ?: 75.0
        tracker = RideTracker(weight).also { it.start(System.currentTimeMillis()) }
        geometry = RideSession.route.takeIf { it.size >= 2 }?.let {
            RouteGeometry(it, RideSession.instructions)
        }
        lastPoint = null
        startGps()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        publish(forceWear = true)
    }

    private fun startGps() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(1000L)
            .setMinUpdateDistanceMeters(0f)
            .setWaitForAccurateLocation(false)
            .build()
        try {
            fused.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        } catch (_: SecurityException) {
        }
    }

    private fun stopGps() {
        runCatching { fused.removeLocationUpdates(locationCallback) }
    }

    private fun onFix(location: Location) {
        val currentTracker = tracker ?: return
        val point = GeoPoint(location.latitude, location.longitude)
        lastPoint = point
        if (location.hasBearing()) lastBearing = location.bearing
        val milestone = currentTracker.onLocation(
            point = point,
            accuracyMeters = location.accuracy,
            timeMillis = System.currentTimeMillis(),
            reportedSpeedMps = if (location.hasSpeed()) location.speed else null
        )
        if (milestone != null) {
            AppNotifications.motivation(this, milestone * 5)
        }
        publish(forceWear = milestone != null)
    }

    private fun publish(forceWear: Boolean = false) {
        val currentTracker = tracker ?: return
        val current = lastPoint
        var remaining: Double? = null
        var progress: Float? = null
        var nextInstruction: String? = null
        var nextInstructionMeters: Double? = null
        if (geometry != null && current != null) {
            geometry?.locate(current)?.let { location ->
                remaining = location.remainingMeters
                progress = location.progress
                geometry?.nextInstruction(location.traveledMeters)?.let { (instruction, meters) ->
                    nextInstruction = instruction.text
                    nextInstructionMeters = meters
                }
            }
        }
        val snapshot = RideSnapshot(
            status = RideStatus.RUNNING,
            distanceMeters = currentTracker.distanceMeters,
            elapsedMillis = currentTracker.elapsedAt(System.currentTimeMillis()),
            speedKmh = currentTracker.speedKmh,
            calories = currentTracker.calories,
            current = current,
            route = RideSession.route,
            destinationLabel = RideSession.destination?.label,
            remainingMeters = remaining,
            routeProgress = progress,
            destination = RideSession.destination?.point,
            bearing = lastBearing,
            startedAt = currentTracker.startedAtMillis,
            nextInstruction = nextInstruction,
            nextInstructionMeters = nextInstructionMeters
        )
        RideSession.snapshot.value = snapshot
        WearBridge.push(this, snapshot, forceWear)
        updateNotification(snapshot)
    }

    private fun endRide() {
        val currentTracker = tracker ?: run {
            stopSelf()
            return
        }
        val elapsed = currentTracker.elapsedAt(System.currentTimeMillis()).coerceAtLeast(
            currentTracker.lastFixMillis - currentTracker.startedAtMillis
        )
        currentTracker.stop()
        val snapshot = RideSnapshot(
            status = RideStatus.IDLE,
            distanceMeters = currentTracker.distanceMeters,
            elapsedMillis = elapsed,
            speedKmh = 0.0,
            calories = currentTracker.calories,
            current = lastPoint,
            route = RideSession.route,
            destinationLabel = RideSession.destination?.label,
            remainingMeters = null,
            routeProgress = null,
            destination = RideSession.destination?.point,
            bearing = lastBearing,
            startedAt = currentTracker.startedAtMillis
        )
        RideSession.snapshot.value = snapshot
        WearBridge.push(this, snapshot, force = true)

        val endedAt = System.currentTimeMillis()
        val hours = snapshot.elapsedMillis / 3_600_000.0
        val summary = RideSummary(
            id = "ride_${currentTracker.startedAtMillis}",
            startedAt = currentTracker.startedAtMillis,
            endedAt = endedAt,
            distanceMeters = snapshot.distanceMeters,
            durationMillis = snapshot.elapsedMillis,
            calories = snapshot.calories,
            avgSpeedKmh = if (hours > 0.0) (snapshot.distanceMeters / 1000.0) / hours else 0.0,
            destinationLabel = RideSession.destination?.label
        )
        // Copia local sincrona: no se pierde aunque el proceso muera antes de subir.
        store.enqueueRide(summary)
        if (summary.distanceMeters >= 20.0) {
            BackgroundWork.scope.launch { firestore.saveRide(summary) }
        } else {
            store.dequeueRide(summary.id)
        }

        handler.removeCallbacks(ticker)
        stopGps()
        tracker = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun enterForeground() {
        val notification = buildNotification(null)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun updateNotification(snapshot: RideSnapshot) {
        val manager = getSystemService(NotificationManager::class.java)
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification(snapshot)) }
    }

    private fun buildNotification(snapshot: RideSnapshot?): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (snapshot == null) {
            "Adquiriendo GPS..."
        } else buildString {
            append(Format.km(snapshot.distanceMeters)).append(" km")
            append(" · ").append(Format.speed(snapshot.speedKmh)).append(" km/h")
            snapshot.remainingMeters?.let {
                append(" · faltan ").append(Format.km(it)).append(" km")
            }
        }
        return NotificationCompat.Builder(this, AppNotifications.CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("CicloRuta · Ruta en curso")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        stopGps()
        scope.cancel()
        super.onDestroy()
    }
}
