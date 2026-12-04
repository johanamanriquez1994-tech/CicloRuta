package com.cicloruta.app

import com.cicloruta.app.data.route.RouteTurnHints
import com.cicloruta.app.util.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTurnHintsTest {

    @Test
    fun detectsRightAngleTurn() {
        // Norte ~111 m y luego Este ~111 m: giro a la derecha.
        val points = listOf(
            GeoPoint(0.0, 0.0),
            GeoPoint(0.001, 0.0),
            GeoPoint(0.001, 0.001)
        )
        val hints = RouteTurnHints.build(points)
        assertEquals(1, hints.size)
        assertEquals("Gira a la derecha", hints[0].text)
        assertTrue(hints[0].distanceFromStartMeters in 90.0..130.0)
    }

    @Test
    fun straightRouteHasNoTurns() {
        val points = (0..5).map { GeoPoint(0.0, it * 0.001) }
        assertTrue(RouteTurnHints.build(points).isEmpty())
    }

    @Test
    fun describesSmallAndSharpTurns() {
        assertEquals("Gira levemente a la izquierda", com.cicloruta.app.data.route.OsmInstructions.describeDelta(-35.0))
        assertEquals("Gira cerrado a la derecha", com.cicloruta.app.data.route.OsmInstructions.describeDelta(130.0))
        assertEquals("Da la vuelta en U", com.cicloruta.app.data.route.OsmInstructions.describeDelta(175.0))
    }
}
