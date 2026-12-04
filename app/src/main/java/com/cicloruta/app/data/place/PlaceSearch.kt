package com.cicloruta.app.data.place

import android.content.Context
import android.location.Geocoder
import com.cicloruta.app.data.model.Destination
import com.cicloruta.app.util.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

object PlaceSearch {

    private const val USER_AGENT = "CicloRuta/1.1.0 (com.cicloruta.app)"

    suspend fun search(context: Context, query: String): List<Destination> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.length < 2) return@withContext emptyList()

            val results = LinkedHashMap<String, Destination>()

            // 1) Geocoder del sistema (rapido, sin limite de uso).
            runCatching {
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(clean, 8).orEmpty()
                addresses.forEach { address ->
                    val label = listOfNotNull(
                        address.thoroughfare ?: address.featureName,
                        address.locality,
                        address.adminArea
                    ).distinct().joinToString(", ")
                    if (label.isNotBlank()) {
                        results[label] = Destination(label, GeoPoint(address.latitude, address.longitude))
                    }
                }
            }

            // 2) Nominatim (OpenStreetMap), gratuito y sin clave. Se consulta siempre
            //    para que el usuario tenga varias opciones aunque el Geocoder devuelva una.
            runCatching { nominatim(clean) }.getOrElse { emptyList() }.forEach { destination ->
                if (results.size < 10) {
                    results.putIfAbsent(destination.label, destination)
                }
            }

            results.values.toList()
        }

    private fun nominatim(query: String): List<Destination> {
        val url = URL(
            "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=8" +
                "&accept-language=es&q=" + URLEncoder.encode(query, "UTF-8")
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 18_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) return emptyList()
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(text)
            val out = ArrayList<Destination>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val label = item.optString("display_name").trim()
                val lat = item.optString("lat").toDoubleOrNull() ?: continue
                val lon = item.optString("lon").toDoubleOrNull() ?: continue
                if (label.isNotEmpty()) {
                    out.add(Destination(label, GeoPoint(lat, lon)))
                }
            }
            return out
        } finally {
            connection.disconnect()
        }
    }
}
