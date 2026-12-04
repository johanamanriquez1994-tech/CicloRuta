package com.cicloruta.app.tracking

import com.cicloruta.app.util.Geo
import com.cicloruta.app.util.GeoPoint

/**
 * Nucleo de calculo del ciclocomputador, sin dependencias de Android para poder
 * probarlo en la JVM. Acumula distancia, tiempo, velocidad y calorias (MET).
 */
class RideTracker(private val weightKg: Double) {

    var distanceMeters: Double = 0.0
        private set
    var calories: Double = 0.0
        private set
    var speedKmh: Double = 0.0
        private set
    var startedAtMillis: Long = 0L
        private set
    var lastFixMillis: Long = 0L
        private set

    private var lastPoint: GeoPoint? = null
    private var lastMilestone: Int = 0
    private var running = false

    fun start(nowMillis: Long) {
        running = true
        startedAtMillis = nowMillis
        lastFixMillis = nowMillis
        distanceMeters = 0.0
        calories = 0.0
        speedKmh = 0.0
        lastPoint = null
        lastMilestone = 0
    }

    fun stop() {
        running = false
    }

    fun elapsedAt(nowMillis: Long): Long =
        if (!running) 0L else (nowMillis - startedAtMillis).coerceAtLeast(0L)

    /**
     * Procesa una lectura GPS. Devuelve el multiplo de 5 km recien cruzado
     * (1 = 5 km, 2 = 10 km, ...) o null si no se cruzo ninguno.
     */
    fun onLocation(
        point: GeoPoint,
        accuracyMeters: Float,
        timeMillis: Long,
        reportedSpeedMps: Float?
    ): Int? {
        if (!running) return null
        val dtSeconds = ((timeMillis - lastFixMillis).coerceIn(0L, 10_000L)) / 1000.0
        lastFixMillis = timeMillis

        val previous = lastPoint
        val segmentMeters = if (previous != null) Geo.distanceMeters(previous, point) else 0.0
        val accurate = accuracyMeters <= 60f

        if (previous != null && accurate && segmentMeters >= 1.0) {
            distanceMeters += segmentMeters
        }

        var instantSpeed = reportedSpeedMps?.toDouble()?.takeIf { it >= 0f } ?: 0.0
        val computedSpeed = if (dtSeconds > 0.0) segmentMeters / dtSeconds else 0.0
        if ((reportedSpeedMps == null || reportedSpeedMps < 0f || instantSpeed < 0.5) &&
            computedSpeed > 0.8
        ) {
            instantSpeed = computedSpeed
        }
        if (accurate) speedKmh = instantSpeed * 3.6

        // MET 8.0 ciclismo moderado, MET 10.0 vigoroso (>= 20 km/h).
        val met = if (speedKmh >= 20.0) 10.0 else 8.0
        calories += met * weightKg * (dtSeconds / 3600.0)

        lastPoint = point

        val milestone = (distanceMeters / 5000.0).toInt()
        return if (milestone > lastMilestone) {
            lastMilestone = milestone
            milestone
        } else null
    }
}
