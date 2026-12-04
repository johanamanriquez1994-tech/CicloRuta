package com.cicloruta.app.data.place

import com.cicloruta.app.data.model.Destination
import com.cicloruta.app.util.Geo
import com.cicloruta.app.util.GeoPoint
import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Reglas puras del buscador (sin Android, sin red) para poder probarlas en JVM:
 * cuando una consulta es una referencia amplia ("San Bernardo") y como ordenar
 * las sugerencias resultantes.
 */
object PlaceQuery {

    /** Palabras que indican una direccion concreta: si aparecen no se trata como comuna. */
    private val STREET_WORDS = setOf(
        "calle", "avenida", "av", "avda", "pasaje", "pje", "camino", "ruta",
        "pasillo", "autopista", "acceso", "villa", "poblacion", "block", "blocke"
    )

    /**
     * true cuando el texto parece solo el nombre de una comuna, ciudad o barrio
     * (sin numero ni tipo de via). En ese caso el buscador abre sugerencias dentro
     * del area en vez de responder con un error.
     */
    fun looksLikeArea(query: String): Boolean {
        val clean = query.trim()
        if (clean.length < 3) return false
        if (clean.any { it.isDigit() }) return false
        val words = clean.split(' ', ',', '.', '/')
            .filter { it.isNotBlank() }
            .map { normalize(it) }
        if (words.isEmpty() || words.size > 4) return false
        return words.none { it in STREET_WORDS }
    }

    /** Texto comparable: minusculas y sin acentos. */
    fun normalize(text: String): String {
        val plain = Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        return plain.lowercase(Locale.ROOT)
    }

    /** true si el display_name menciona el area buscada (misma comuna, barrio o ciudad). */
    fun mentions(displayName: String, areaName: String): Boolean {
        val haystack = normalize(displayName)
        val needle = normalize(areaName)
        if (needle.length < 3) return false
        return haystack.contains(needle)
    }

    /** Etiqueta corta: primeras [maxParts] partes del display_name de Nominatim. */
    fun shortLabel(displayName: String, maxParts: Int = 3): String =
        displayName.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(maxParts)
            .joinToString(", ")

    /** Quita la etiqueta duplicada y limita la lista; ordena por cercania si hay posicion. */
    fun rankByDistance(
        items: List<Destination>,
        near: GeoPoint?,
        limit: Int = 14,
        pin: String? = null
    ): List<Destination> {
        val unique = LinkedHashMap<String, Destination>()
        items.forEach { destination ->
            val label = destination.label.trim()
            if (label.isEmpty()) return@forEach
            unique.putIfAbsent(normalize(label), destination)
        }
        val list = unique.values.toList()
        val ordered = if (near != null) {
            list.sortedBy { Geo.distanceMeters(near, it.point) }
        } else {
            list
        }
        // La comuna o ciudad que el usuario escribio va primero: es su referencia.
        val pinned = pin?.let { key -> ordered.firstOrNull { normalize(it.label) == normalize(key) } }
        val result = if (pinned != null) listOf(pinned) + ordered.filter { it !== pinned } else ordered
        return result.take(limit)
    }

    /** Texto de distancia legible para la lista de sugerencias. */
    fun distanceLabel(meters: Double): String =
        if (meters < 1000.0) "${meters.roundToInt()} m" else String.format(Locale.US, "%.1f km", meters / 1000.0)

    /**
     * Recorta una caja [minLat, maxLat, minLon, maxLon] a un radio de [spanDeg] grados
     * alrededor del centro. Las areas administrativas de OSM pueden traer cajas
     * gigantes (una region, una ciudad con islas): sin recorte, las busquedas por
     * categoria devuelven lugares de comunas vecinas.
     */
    fun clampBox(center: GeoPoint, box: DoubleArray, spanDeg: Double): DoubleArray = doubleArrayOf(
        max(box[0], center.lat - spanDeg).coerceAtMost(center.lat),
        min(box[1], center.lat + spanDeg).coerceAtLeast(center.lat),
        max(box[2], center.lon - spanDeg).coerceAtMost(center.lon),
        min(box[3], center.lon + spanDeg).coerceAtLeast(center.lon)
    )
}
