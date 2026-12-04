package com.cicloruta.app

import com.cicloruta.app.data.model.RouteInstruction
import com.cicloruta.app.data.route.RouteGeometry
import com.cicloruta.app.util.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RouteGeometryTest {

    private val route = listOf(
        GeoPoint(0.0, 0.0),
        GeoPoint(0.0, 0.01),
        GeoPoint(0.0, 0.02)
    )

    @Test
    fun totalDistanceIsSumOfSegments() {
        val geometry = RouteGeometry(route)
        // 0.02 grados de longitud en el ecuador ~= 2226 m
        assertEquals(2226.0, geometry.totalMeters, 30.0)
    }

    @Test
    fun remainingDistanceDecreasesAlongRoute() {
        val geometry = RouteGeometry(route)
        val start = geometry.locate(GeoPoint(0.0, 0.0))
        assertNotNull(start)
        assertEquals(geometry.totalMeters, start!!.remainingMeters, 5.0)
        assertEquals(0f, start.progress, 0.02f)

        val middle = geometry.locate(GeoPoint(0.0, 0.01))
        assertNotNull(middle)
        assertEquals(geometry.totalMeters / 2, middle!!.remainingMeters, 15.0)
        assertEquals(0.5f, middle.progress, 0.02f)

        val end = geometry.locate(GeoPoint(0.0, 0.02))
        assertNotNull(end)
        assertEquals(0.0, end!!.remainingMeters, 2.0)
    }

    @Test
    fun nextInstructionIsSelectedAhead() {
        val instructions = listOf(
            RouteInstruction("Gira a la derecha", 200.0),
            RouteInstruction("Llega a destino", 900.0)
        )
        val geometry = RouteGeometry(route, instructions)

        val next = geometry.nextInstruction(100.0)
        assertNotNull(next)
        assertEquals("Gira a la derecha", next!!.first.text)
        assertEquals(100.0, next.second, 1.0)

        assertNull(geometry.nextInstruction(950.0))
    }

    @Test
    fun offRouteDistanceIsReported() {
        val geometry = RouteGeometry(route)
        val location = geometry.locate(GeoPoint(0.002, 0.01))
        assertNotNull(location)
        // ~222 m al norte de la ruta
        assertEquals(222.0, location!!.offRouteMeters, 25.0)
    }
}
