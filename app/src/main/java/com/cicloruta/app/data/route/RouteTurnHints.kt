package com.cicloruta.app.data.route

import com.cicloruta.app.data.model.RouteInstruction
import com.cicloruta.app.util.Geo
import com.cicloruta.app.util.GeoPoint
import kotlin.math.abs

/**
 * Genera indicaciones de giro a partir de la geometria, para proveedores que no
 * devuelven maniobras (BRouter). Detecta cambios de rumbo y los agrupa.
 */
object RouteTurnHints {

    fun build(
        points: List<GeoPoint>,
        thresholdDegrees: Double = 28.0,
        minGapMeters: Double = 45.0,
        edgeMarginMeters: Double = 40.0,
        maxInstructions: Int = 40
    ): List<RouteInstruction> {
        if (points.size < 3) return emptyList()

        var total = 0.0
        for (i in 1 until points.size) {
            total += Geo.distanceMeters(points[i - 1], points[i])
        }

        val out = ArrayList<RouteInstruction>()
        var traveled = 0.0
        var lastEmitted = Double.NEGATIVE_INFINITY

        for (i in 1 until points.size - 1) {
            val a = points[i - 1]
            val b = points[i]
            val c = points[i + 1]
            val step = Geo.distanceMeters(a, b)
            traveled += step
            if (step < 1.0) continue

            val inBearing = Geo.bearingDegrees(a, b)
            val outBearing = Geo.bearingDegrees(b, c)
            var delta = ((outBearing - inBearing + 540.0) % 360.0) - 180.0

            if (abs(delta) < thresholdDegrees) continue
            if (traveled < 25.0 || total - traveled < edgeMarginMeters) continue
            if (traveled - lastEmitted < minGapMeters) continue

            out.add(RouteInstruction(OsmInstructions.describeDelta(delta), traveled))
            lastEmitted = traveled
            if (out.size >= maxInstructions) break
        }
        return out
    }
}
