package com.cicloruta.app

import com.cicloruta.app.data.model.Destination
import com.cicloruta.app.data.place.PlaceQuery
import com.cicloruta.app.util.Geo
import com.cicloruta.app.util.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas del buscador que no dependen de Android ni de la red. */
class PlaceQueryTest {

    @Test
    fun `una comuna sin numero se trata como referencia amplia`() {
        assertTrue(PlaceQuery.looksLikeArea("San Bernardo"))
        assertTrue(PlaceQuery.looksLikeArea("Puente Alto"))
        assertTrue(PlaceQuery.looksLikeArea("La Cisterna"))
    }

    @Test
    fun `una direccion concreta no se expande`() {
        assertFalse(PlaceQuery.looksLikeArea("San Bernardo 1234"))
        assertFalse(PlaceQuery.looksLikeArea("Avenida Colón 500"))
        assertFalse(PlaceQuery.looksLikeArea("Pasaje Los Aromos"))
        assertFalse(PlaceQuery.looksLikeArea("Av. Bernardo O'Higgins 90"))
        assertFalse(PlaceQuery.looksLikeArea("ab"))
    }

    @Test
    fun `las sugerencias se ordenan por cercania y no se repiten`() {
        val user = GeoPoint(-33.5922, -70.7045)
        val plaza = Destination("Plaza de Armas, San Bernardo", GeoPoint(-33.5936, -70.7051))
        val lejos = Destination("Estadio Municipal, San Bernardo", GeoPoint(-33.6110, -70.7190))
        val repetida = Destination("PLAZA DE ARMAS, SAN BERNARDO", GeoPoint(-33.5936, -70.7051))

        val ranked = PlaceQuery.rankByDistance(listOf(lejos, plaza, repetida), user)

        assertEquals(2, ranked.size)
        assertEquals(plaza.label, ranked.first().label)
        assertTrue(Geo.distanceMeters(user, ranked.first().point) < Geo.distanceMeters(user, ranked.last().point))
    }

    @Test
    fun `las etiquetas largas de nominatim se recortan`() {
        val label = PlaceQuery.shortLabel(
            "Parque Ernesto Merino, San Bernardo, Provincia de Maipo, Región Metropolitana de Santiago, Chile"
        )
        assertEquals("Parque Ernesto Merino, San Bernardo, Provincia de Maipo", label)
    }

    @Test
    fun `mentions compara sin acentos ni mayusculas`() {
        assertTrue(PlaceQuery.mentions("Municipalidad de San Bernardo, Chile", "san bernardo"))
        assertFalse(PlaceQuery.mentions("Municipalidad de San Ramón, Chile", "San Bernardo"))
    }

    @Test
    fun `la distancia se muestra en metros o kilometros`() {
        assertEquals("450 m", PlaceQuery.distanceLabel(450.0))
        assertEquals("2.4 km", PlaceQuery.distanceLabel(2400.0))
    }

    @Test
    fun `la comuna buscada queda primera aunque otra sugerencia este mas cerca`() {
        val user = GeoPoint(-33.5922, -70.7045)
        val comuna = Destination("Valparaíso, Provincia de Valparaíso", GeoPoint(-33.0472, -71.6127))
        val cerca = Destination("Plaza de Armas San Bernardo", GeoPoint(-33.5936, -70.7051))

        val ranked = PlaceQuery.rankByDistance(
            listOf(cerca, comuna),
            user,
            pin = "Valparaíso, Provincia de Valparaíso"
        )

        assertEquals(comuna.label, ranked.first().label)
    }

    @Test
    fun `la caja de un area gigante se recorta alrededor del centro`() {
        val center = GeoPoint(-33.0472, -71.6127)
        // Caja de la region de Valparaiso: incluye islas y llega muy al norte.
        val huge = doubleArrayOf(-33.95, -26.27, -109.45, -69.98)

        val box = PlaceQuery.clampBox(center, huge, 0.12)

        assertEquals(-33.1672, box[0], 0.0001)
        assertEquals(-32.9272, box[1], 0.0001)
        assertEquals(-71.7327, box[2], 0.0001)
        assertEquals(-71.4927, box[3], 0.0001)
    }
}
