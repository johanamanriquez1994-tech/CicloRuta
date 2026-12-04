package com.cicloruta.app.data.route

import android.util.Log
import com.cicloruta.app.data.model.PlannedRoute
import com.cicloruta.app.data.model.RouteInstruction
import com.cicloruta.app.util.GeoPoint
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ruteo gratuito y sin claves, con datos de OpenStreetMap.
 * 1) OSRM de FOSSGIS, instancia "routed-bike" (perfil bicicleta).
 * 2) BRouter, perfil "trekking" (bici mixta/urbana), como respaldo.
 * Ningun perfil de auto ni de running.
 */
object OsmRouting {

    private const val USER_AGENT = "CicloRuta/1.1.0 (com.cicloruta.app)"

    fun route(origin: GeoPoint, destination: GeoPoint): PlannedRoute {
        val errors = ArrayList<String>()

        try {
            return osrm(origin, destination)
        } catch (e: Exception) {
            Log.w("CicloRuta", "OSRM fallo: ${e.message}")
            errors.add("OSRM: ${e.message}")
        }
        try {
            return brouter(origin, destination)
        } catch (e: Exception) {
            Log.w("CicloRuta", "BRouter fallo: ${e.message}")
            errors.add("BRouter: ${e.message}")
        }
        throw IOException(errors.joinToString(" · "))
    }

    private fun osrm(origin: GeoPoint, destination: GeoPoint): PlannedRoute {
        val coords = "${origin.lon},${origin.lat};${destination.lon},${destination.lat}"
        val url = "https://routing.openstreetmap.de/routed-bike/route/v1/driving/$coords" +
            "?overview=full&geometries=geojson&steps=true&alternatives=false"
        val json = JSONObject(httpGet(url))

        val routes = json.optJSONArray("routes")
        if (routes == null || routes.length() == 0) {
            throw IOException("sin ruta en bicicleta (${json.optString("code")})")
        }
        val route = routes.getJSONObject(0)
        val distance = route.optDouble("distance", 0.0)
        val duration = route.optDouble("duration", 0.0)

        val coordinates = route.getJSONObject("geometry").getJSONArray("coordinates")
        val points = ArrayList<GeoPoint>(coordinates.length())
        for (i in 0 until coordinates.length()) {
            val pair = coordinates.getJSONArray(i)
            points.add(GeoPoint(pair.getDouble(1), pair.getDouble(0)))
        }
        if (points.size < 2 || distance <= 0.0) throw IOException("ruta vacia")

        val instructions = ArrayList<RouteInstruction>()
        var traveled = 0.0
        val legs = route.optJSONArray("legs")
        if (legs != null) {
            for (l in 0 until legs.length()) {
                val steps = legs.getJSONObject(l).optJSONArray("steps") ?: continue
                for (s in 0 until steps.length()) {
                    val step = steps.getJSONObject(s)
                    val maneuver = step.optJSONObject("maneuver") ?: JSONObject()
                    val type = maneuver.optString("type")
                    val text = OsmInstructions.describe(
                        type = type,
                        modifier = maneuver.optString("modifier"),
                        streetName = step.optString("name")
                    )
                    if (type != "depart" && text.isNotBlank()) {
                        instructions.add(RouteInstruction(text, traveled))
                    }
                    traveled += step.optDouble("distance", 0.0)
                }
            }
        }

        return PlannedRoute(
            points = points,
            distanceMeters = distance,
            durationSeconds = duration,
            provider = "OSRM bicicleta (OpenStreetMap)",
            instructions = instructions
        )
    }

    private fun brouter(origin: GeoPoint, destination: GeoPoint): PlannedRoute {
        val lonlats = "${origin.lon},${origin.lat}|${destination.lon},${destination.lat}"
        val url = "https://brouter.de/brouter?lonlats=$lonlats" +
            "&profile=trekking&alternativeidx=0&format=geojson"
        val json = JSONObject(httpGet(url))

        val features = json.optJSONArray("features")
        if (features == null || features.length() == 0) throw IOException("sin ruta")
        val feature = features.getJSONObject(0)
        val props = feature.optJSONObject("properties") ?: JSONObject()
        val distance = props.optString("track-length").toDoubleOrNull()
            ?: props.optDouble("track-length", 0.0)
        val duration = props.optString("total-time").toDoubleOrNull()
            ?: props.optDouble("total-time", 0.0)

        val coordinates = feature.getJSONObject("geometry").getJSONArray("coordinates")
        val points = ArrayList<GeoPoint>(coordinates.length())
        for (i in 0 until coordinates.length()) {
            val pair = coordinates.getJSONArray(i)
            points.add(GeoPoint(pair.getDouble(1), pair.getDouble(0)))
        }
        if (points.size < 2 || distance <= 0.0) throw IOException("ruta vacia")

        return PlannedRoute(
            points = points,
            distanceMeters = distance,
            durationSeconds = duration,
            provider = "BRouter (perfil trekking)",
            instructions = RouteTurnHints.build(points)
        )
    }


    private fun valhalla(origin: GeoPoint, destination: GeoPoint): PlannedRoute {
        val body = JSONObject().apply {
            put(
                "locations",
                JSONArray()
                    .put(JSONObject().put("lat", origin.lat).put("lon", origin.lon))
                    .put(JSONObject().put("lat", destination.lat).put("lon", destination.lon))
            )
            put("costing", "bicycle")
            put("directions_options", JSONObject().put("language", "es").put("units", "kilometers"))
        }.toString()

        val url = URL("https://valhalla1.openstreetmap.de/route")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        val text: String
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IOException("HTTP $code: ${text.take(140)}")
        } finally {
            connection.disconnect()
        }

        val json = JSONObject(text)
        val trip = json.optJSONObject("trip") ?: throw IOException("respuesta sin trip")
        val summary = trip.optJSONObject("summary") ?: JSONObject()
        val distance = summary.optDouble("length", 0.0) * 1000.0
        val duration = summary.optDouble("time", 0.0)

        val legs = trip.optJSONArray("legs") ?: throw IOException("sin legs")
        val points = ArrayList<GeoPoint>()
        val instructions = ArrayList<RouteInstruction>()
        var traveled = 0.0

        for (l in 0 until legs.length()) {
            val leg = legs.getJSONObject(l)
            val shape = PolylineCodec.decode(leg.optString("shape"), 1E6)
            if (points.isEmpty()) {
                points.addAll(shape)
            } else {
                shape.drop(1).forEach { points.add(it) }
            }

            val maneuvers = leg.optJSONArray("maneuvers") ?: continue
            for (m in 0 until maneuvers.length()) {
                val maneuver = maneuvers.getJSONObject(m)
                val lengthKm = maneuver.optDouble("length", 0.0)
                val instruction = maneuver.optString("instruction").trim()
                // La primera maniobra es "Vaya en bicicleta...", no es un giro.
                if (instruction.isNotEmpty() && !(traveled < 1.0 && instruction.startsWith("Vaya"))) {
                    instructions.add(RouteInstruction(instruction, traveled))
                }
                traveled += lengthKm * 1000.0
            }
        }

        if (points.size < 2 || distance <= 0.0) throw IOException("ruta vacia")

        return PlannedRoute(
            points = points,
            distanceMeters = distance,
            durationSeconds = duration,
            provider = "Valhalla bicicleta (OpenStreetMap)",
            instructions = instructions
        )
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                throw IOException("HTTP $code: ${text.take(140)}")
            }
            return text
        } finally {
            connection.disconnect()
        }
    }
}
