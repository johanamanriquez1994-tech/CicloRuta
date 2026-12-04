package com.cicloruta.app.data.local

import android.content.Context
import com.cicloruta.app.data.model.RideSummary
import org.json.JSONArray
import org.json.JSONObject

/**
 * Espejo local (cache) del perfil y cola de rutas pendientes de subir.
 * Firestore sigue siendo la fuente principal; esto permite arrancar y no
 * perder datos cuando no hay red.
 */
class LocalStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("cicloruta_local", Context.MODE_PRIVATE)

    var weightKg: Double
        get() = prefs.getString(KEY_WEIGHT, null)?.toDoubleOrNull() ?: 0.0
        set(value) = prefs.edit().putString(KEY_WEIGHT, value.toString()).apply()

    fun enqueueRide(summary: RideSummary) {
        val current = readPending()
        val next = JSONArray()
        for (i in 0 until current.length()) {
            val obj = current.optJSONObject(i) ?: continue
            if (obj.optString("id") != summary.id) next.put(obj)
        }
        next.put(
            JSONObject()
                .put("id", summary.id)
                .put("startedAt", summary.startedAt)
                .put("endedAt", summary.endedAt)
                .put("distanceMeters", summary.distanceMeters)
                .put("durationMillis", summary.durationMillis)
                .put("calories", summary.calories)
                .put("avgSpeedKmh", summary.avgSpeedKmh)
                .put("destinationLabel", summary.destinationLabel ?: "")
        )
        prefs.edit().putString(KEY_PENDING, next.toString()).apply()
    }

    fun dequeueRide(id: String) {
        val current = readPending()
        val next = JSONArray()
        for (i in 0 until current.length()) {
            val obj = current.optJSONObject(i) ?: continue
            if (obj.optString("id") != id) next.put(obj)
        }
        prefs.edit().putString(KEY_PENDING, next.toString()).apply()
    }

    fun pendingRides(): List<RideSummary> {
        val arr = readPending()
        val out = ArrayList<RideSummary>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                RideSummary(
                    id = obj.optString("id"),
                    startedAt = obj.optLong("startedAt"),
                    endedAt = obj.optLong("endedAt"),
                    distanceMeters = obj.optDouble("distanceMeters", 0.0),
                    durationMillis = obj.optLong("durationMillis"),
                    calories = obj.optDouble("calories", 0.0),
                    avgSpeedKmh = obj.optDouble("avgSpeedKmh", 0.0),
                    destinationLabel = obj.optString("destinationLabel").takeIf { it.isNotBlank() }
                )
            )
        }
        return out
    }

    fun pendingCount(): Int = readPending().length()

    private fun readPending(): JSONArray = runCatching {
        JSONArray(prefs.getString(KEY_PENDING, "[]") ?: "[]")
    }.getOrElse { JSONArray() }

    private companion object {
        const val KEY_WEIGHT = "weight_kg"
        const val KEY_PENDING = "pending_rides"
    }
}
