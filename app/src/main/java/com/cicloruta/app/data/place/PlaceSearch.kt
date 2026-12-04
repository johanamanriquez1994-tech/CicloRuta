package com.cicloruta.app.data.place

import android.content.Context
import android.location.Geocoder
import com.cicloruta.app.data.model.Destination
import com.cicloruta.app.util.Geo
import com.cicloruta.app.util.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Buscador de destinos gratuito (Geocoder del sistema + Nominatim/OpenStreetMap).
 *
 * Cuando el texto es solo una referencia amplia ("San Bernardo") no se devuelve un
 * error: se resuelve la comuna y se listan plazas, parques, la municipalidad y otros
 * puntos dentro del area para que el usuario elija uno exacto.
 *
 * Devuelve un Flow que emite la lista parcial a medida que llegan los resultados:
 * primero lo que responde el Geocoder, luego Nominatim y despues las sugerencias
 * dentro de la comuna.
 */
object PlaceSearch {

    private const val USER_AGENT = "CicloRuta/1.4.0 (com.cicloruta.app)"
    private const val NOMINATIM = "https://nominatim.openstreetmap.org/search"

    /** Terminos que Nominatim si resuelve acotados a un area ("plaza" suelto no). */
    private val AREA_TERMS = listOf("plaza de armas", "parque", "municipalidad", "estadio")

    private val AREA_TYPES = setOf(
        "administrative", "municipality", "city", "town", "suburb", "quarter", "village", "borough"
    )

    /** Radio alrededor del centro de la comuna para aceptar una sugerencia. */
    private const val AREA_RADIUS_M = 7_000.0

    /** Nominatim pide como maximo una peticion por segundo. */
    private const val REQUEST_GAP_MS = 1_100L

    /** Tope de sugerencias que se muestran. */
    private const val MAX_RESULTS = 14

    /** Tope interno de candidatos recogidos antes de ordenar y recortar. */
    private const val MAX_COLLECTED = 40

    /** Un area acotada a este radio (grados, ~13 km) alcanza para las sugerencias utiles. */
    private const val AREA_SPAN_DEG = 0.12

    fun search(context: Context, query: String, near: GeoPoint? = null): Flow<List<Destination>> = flow {
        val clean = query.trim()
        if (clean.length < 2) {
            emit(emptyList())
            return@flow
        }

        val found = LinkedHashMap<String, Destination>()

        fun push(label: String, point: GeoPoint) {
            val text = label.trim()
            if (text.isEmpty()) return
            found.putIfAbsent(PlaceQuery.normalize(text), Destination(text, point))
        }

        var anchor: String? = null
        // Orden de las sugerencias: cerca del ciclista al principio; cuando hay una
        // comuna o ciudad buscada, cerca del centro de esa area (no del ciclista).
        var rankingCenter = near

        fun current(): List<Destination> =
            PlaceQuery.rankByDistance(found.values.toList(), rankingCenter, MAX_RESULTS, pin = anchor)

        // 1) Geocoder del sistema: rapido y sin limite de uso.
        geocoderHits(context, clean).forEach { push(it.label, it.point) }
        if (found.isNotEmpty()) emit(current())

        // 2) Nominatim: el usuario ve opciones aunque el Geocoder devuelva una sola.
        val hits = runCatching { nominatim(clean, limit = 10) }.getOrElse { emptyList() }
        hits.forEach { push(PlaceQuery.shortLabel(it.displayName), it.point) }
        if (found.isNotEmpty()) emit(current())

        // 3) Referencia amplia ("San Bernardo"): sugerencias dentro de la comuna.
        if (!PlaceQuery.looksLikeArea(clean)) return@flow
        val area = pickArea(hits, near) ?: return@flow
        anchor = area.label
        rankingCenter = area.center

        val alreadyThere = found.values.any { Geo.distanceMeters(it.point, area.center) < 900.0 }
        if (!alreadyThere) {
            push(area.label, area.center)
        }
        emit(current())

        val deadline = System.currentTimeMillis() + 9_000L
        for (term in AREA_TERMS) {
            if (found.size >= MAX_COLLECTED) break
            if (System.currentTimeMillis() > deadline) break
            delay(REQUEST_GAP_MS)
            val more = runCatching {
                nominatim(term, limit = 20, viewbox = area.viewbox, bounded = true)
            }.getOrElse { emptyList() }
            var added = 0
            more.forEach { hit ->
                if (insideArea(hit, area)) {
                    val before = found.size
                    push(PlaceQuery.shortLabel(hit.displayName), hit.point)
                    if (found.size > before) added++
                }
            }
            if (added > 0) emit(current())
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Comuna/ciudad/barrio al que se refiere la consulta.
     *
     * Se elige el candidato mas cercano al ciclista (a igualdad, el mas especifico
     * segun place_rank de Nominatim) y se acota su caja a un radio util: las areas
     * administrativas de OSM traen cajas enormes (una region o una ciudad con islas),
     * que arruinarian las busquedas por categoria.
     */
    private fun pickArea(hits: List<Hit>, near: GeoPoint?): Area? {
        val candidates = hits.filter { it.isArea && it.box != null }
        if (candidates.isEmpty()) return null
        val chosen = candidates.sortedWith(
            compareBy<Hit> { if (near != null) Geo.distanceMeters(near, it.point) else 0.0 }
                .thenByDescending { it.placeRank }
        ).firstOrNull() ?: return null
        val rawBox = chosen.box ?: return null
        val boxCenter = GeoPoint((rawBox[0] + rawBox[1]) / 2.0, (rawBox[2] + rawBox[3]) / 2.0)
        val center = areaCenter(chosen, boxCenter)
        val box = clampAround(center, rawBox)
        val viewbox = "${box[2]},${box[1]},${box[3]},${box[0]}"
        val name = chosen.displayName.split(',').firstOrNull()?.trim().orEmpty()
        if (name.length < 3) return null
        return Area(
            name = name,
            label = PlaceQuery.shortLabel(chosen.displayName),
            center = center,
            viewbox = viewbox
        )
    }

    /** Recorta la caja del area a +/-[AREA_SPAN_DEG] alrededor de su centro. */
    private fun clampAround(center: GeoPoint, box: DoubleArray): DoubleArray =
        PlaceQuery.clampBox(center, box, AREA_SPAN_DEG)

    private fun areaCenter(hit: Hit, boxCenter: GeoPoint): GeoPoint =
        if (hit.point.lat == 0.0 && hit.point.lon == 0.0) boxCenter else hit.point

    private fun insideArea(hit: Hit, area: Area): Boolean {
        if (PlaceQuery.mentions(hit.displayName, area.name)) return true
        return Geo.distanceMeters(area.center, hit.point) <= AREA_RADIUS_M
    }

    private fun geocoderHits(context: Context, query: String): List<Destination> = runCatching {
        val geocoder = Geocoder(context, Locale.getDefault())
        @Suppress("DEPRECATION")
        val addresses = geocoder.getFromLocationName(query, 8).orEmpty()
        addresses.mapNotNull { address ->
            val label = listOfNotNull(
                address.thoroughfare ?: address.featureName,
                address.locality,
                address.adminArea
            ).distinct().joinToString(", ")
            if (label.isBlank()) null else Destination(label, GeoPoint(address.latitude, address.longitude))
        }
    }.getOrElse { emptyList() }

    private fun nominatim(
        query: String,
        limit: Int = 10,
        viewbox: String? = null,
        bounded: Boolean = false
    ): List<Hit> {
        val url = buildString {
            append(NOMINATIM)
            append("?format=jsonv2&accept-language=es&addressdetails=1")
            append("&limit=").append(limit)
            append("&q=").append(URLEncoder.encode(query, "UTF-8"))
            if (viewbox != null) {
                append("&viewbox=").append(URLEncoder.encode(viewbox, "UTF-8"))
                if (bounded) append("&bounded=1")
            }
        }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode !in 200..299) return emptyList()
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            return parse(JSONArray(text))
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(array: JSONArray): List<Hit> {
        val out = ArrayList<Hit>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val label = item.optString("display_name").trim()
            val lat = item.optString("lat").toDoubleOrNull() ?: continue
            val lon = item.optString("lon").toDoubleOrNull() ?: continue
            if (label.isEmpty()) continue
            val boxArray = item.optJSONArray("boundingbox")
            val box = if (boxArray != null && boxArray.length() == 4) {
                DoubleArray(4) { index -> boxArray.optString(index).toDoubleOrNull() ?: 0.0 }
            } else {
                null
            }
            val category = item.optString("category")
            val type = item.optString("type")
            out.add(
                Hit(
                    displayName = label,
                    point = GeoPoint(lat, lon),
                    type = type,
                    placeRank = item.optInt("place_rank", 0),
                    box = box,
                    isArea = category == "boundary" || type in AREA_TYPES
                )
            )
        }
        return out
    }

    private class Hit(
        val displayName: String,
        val point: GeoPoint,
        val type: String,
        val placeRank: Int,
        val box: DoubleArray?,
        val isArea: Boolean
    )

    private class Area(
        val name: String,
        val label: String,
        val center: GeoPoint,
        val viewbox: String
    )
}
