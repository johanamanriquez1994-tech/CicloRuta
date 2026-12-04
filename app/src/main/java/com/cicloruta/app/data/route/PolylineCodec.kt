package com.cicloruta.app.data.route

import com.cicloruta.app.util.GeoPoint

/** Decodifica el formato "encoded polyline" (precision 1e5) y su variante 1e6 de Valhalla. */
object PolylineCodec {
    fun decode(encoded: String, precision: Double = 1E5): List<GeoPoint> {
        val points = ArrayList<GeoPoint>()
        var index = 0
        var lat = 0
        var lng = 0
        while (index < encoded.length) {
            var shift = 0
            var result = 0
            var b: Int
            do {
                if (index >= encoded.length) return points
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            lat += if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)

            shift = 0
            result = 0
            do {
                if (index >= encoded.length) return points
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            lng += if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)

            points.add(GeoPoint(lat / precision, lng / precision))
        }
        return points
    }
}
