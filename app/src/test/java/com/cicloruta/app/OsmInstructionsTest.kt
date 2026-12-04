package com.cicloruta.app

import com.cicloruta.app.data.route.OsmInstructions
import org.junit.Assert.assertEquals
import org.junit.Test

class OsmInstructionsTest {

    @Test
    fun translatesTurnsToSpanish() {
        assertEquals(
            "Gira a la derecha en Av. Providencia",
            OsmInstructions.describe("turn", "right", "Av. Providencia")
        )
        assertEquals(
            "Gira a la izquierda en Los Leones",
            OsmInstructions.describe("turn", "left", "Los Leones")
        )
        assertEquals(
            "Continúa recto por Alameda",
            OsmInstructions.describe("continue", "straight", "Alameda")
        )
    }

    @Test
    fun translatesRoundaboutAndArrival() {
        assertEquals(
            "Entra a la rotonda en Plaza Italia",
            OsmInstructions.describe("roundabout", "right", "Plaza Italia")
        )
        assertEquals(
            "Llegaste al destino",
            OsmInstructions.describe("arrive", "", "")
        )
    }

    @Test
    fun handlesMissingStreetName() {
        assertEquals("Gira a la derecha", OsmInstructions.describe("turn", "right", ""))
        assertEquals("Continúa", OsmInstructions.describe("new name", "", ""))
    }
}
