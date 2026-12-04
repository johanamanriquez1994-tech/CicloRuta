package com.cicloruta.app.data.route

/** Traduce las maniobras de OSRM a indicaciones cortas en espanol. */
object OsmInstructions {

    /** delta > 0 = giro a la derecha (rumbo horario). */
    fun describeDelta(deltaDegrees: Double): String {
        val magnitude = kotlin.math.abs(deltaDegrees)
        val right = deltaDegrees > 0
        return when {
            magnitude < 28.0 -> "Continúa recto"
            magnitude > 160.0 -> "Da la vuelta en U"
            magnitude > 115.0 -> if (right) "Gira cerrado a la derecha" else "Gira cerrado a la izquierda"
            magnitude > 50.0 -> if (right) "Gira a la derecha" else "Gira a la izquierda"
            else -> if (right) "Gira levemente a la derecha" else "Gira levemente a la izquierda"
        }
    }

    fun describe(type: String, modifier: String, streetName: String): String {
        val street = streetName.trim()
        val where = if (street.isEmpty()) "" else " en $street"
        val along = if (street.isEmpty()) "" else " por $street"

        return when (type) {
            "depart" -> if (street.isEmpty()) "Comienza la ruta" else "Comienza en $street"
            "arrive" -> "Llegaste al destino"
            "roundabout", "rotary" -> "Entra a la rotonda$where"
            "merge" -> if (street.isEmpty()) "Incorpórate al tránsito" else "Incorpórate a $street"
            "on ramp" -> "Toma la incorporación$where"
            "off ramp" -> "Toma la salida$where"
            "fork" -> when (modifier) {
                "left", "slight left" -> "Mantente a la izquierda$where"
                "right", "slight right" -> "Mantente a la derecha$where"
                else -> "Sigue el ramal$where"
            }
            "end of road" -> when (modifier) {
                "left" -> "Al final de la calle, gira a la izquierda$where"
                "right" -> "Al final de la calle, gira a la derecha$where"
                else -> "Al final de la calle, continúa$along"
            }
            else -> when (modifier) {
                "left" -> "Gira a la izquierda$where"
                "right" -> "Gira a la derecha$where"
                "slight left" -> "Gira levemente a la izquierda$where"
                "slight right" -> "Gira levemente a la derecha$where"
                "sharp left" -> "Gira cerrado a la izquierda$where"
                "sharp right" -> "Gira cerrado a la derecha$where"
                "uturn" -> "Da la vuelta en U$where"
                "straight" -> "Continúa recto$along"
                else -> "Continúa$along"
            }
        }
    }
}
