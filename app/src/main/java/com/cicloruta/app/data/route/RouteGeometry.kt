package com.cicloruta.app.data.route

import com.cicloruta.app.data.model.RouteInstruction
import com.cicloruta.app.util.Geo
import com.cicloruta.app.util.GeoPoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

data class RouteLocation(
    val remainingMeters: Double,
    val progress: Float,
    val offRouteMeters: Double,
    val snapped: GeoPoint,
    val segmentIndex: Int,
    val traveledMeters: Double
)

/**
 * Geometria de la ruta planificada. Calcula, para una posicion GPS, el punto
 * proyectado sobre la polyline y la distancia que aun falta hasta el destino.
 */
class RouteGeometry(
    val points: List<GeoPoint>,
    private val instructions: List<RouteInstruction> = emptyList()
) {

    private val cumulative: DoubleArray
    val totalMeters: Double

    init {
        val acc = DoubleArray(points.size)
        var sum = 0.0
        for (i in 1 until points.size) {
            sum += Geo.distanceMeters(points[i - 1], points[i])
            acc[i] = sum
        }
        cumulative = acc
        totalMeters = sum
    }

    fun locate(position: GeoPoint): RouteLocation? {
        if (points.size < 2) return null
        var bestDist = Double.MAX_VALUE
        var bestIndex = 0
        var bestAlong = 0.0
        var bestSnap = points[0]

        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            val metersPerDegLon = 111320.0 * cos(a.lat * PI / 180.0)
            val metersPerDegLat = 110540.0
            val bx = (b.lon - a.lon) * metersPerDegLon
            val by = (b.lat - a.lat) * metersPerDegLat
            val px = (position.lon - a.lon) * metersPerDegLon
            val py = (position.lat - a.lat) * metersPerDegLat
            val len2 = bx * bx + by * by
            var t = if (len2 <= 0.0) 0.0 else (px * bx + py * by) / len2
            t = t.coerceIn(0.0, 1.0)
            val dx = px - t * bx
            val dy = py - t * by
            val dist = hypot(dx, dy)
            if (dist < bestDist) {
                bestDist = dist
                bestIndex = i
                bestAlong = cumulative[i] + t * Geo.distanceMeters(a, b)
                bestSnap = GeoPoint(
                    a.lat + (b.lat - a.lat) * t,
                    a.lon + (b.lon - a.lon) * t
                )
            }
        }

        val remaining = (totalMeters - bestAlong).coerceAtLeast(0.0)
        val progress = if (totalMeters <= 0.0) 0f else (bestAlong / totalMeters).toFloat().coerceIn(0f, 1f)
        return RouteLocation(remaining, progress, bestDist, bestSnap, bestIndex, bestAlong)
    }

    /** Siguiente indicacion por delante y metros hasta ella. */
    fun nextInstruction(traveledMeters: Double): Pair<RouteInstruction, Double>? {
        if (instructions.isEmpty()) return null
        val next = instructions.firstOrNull {
            it.distanceFromStartMeters > traveledMeters + 5.0
        } ?: return null
        return next to (next.distanceFromStartMeters - traveledMeters).coerceAtLeast(0.0)
    }
}
