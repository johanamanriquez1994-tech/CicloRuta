package com.cicloruta.app.tracking

import com.cicloruta.app.data.model.Destination
import com.cicloruta.app.data.model.RideSnapshot
import com.cicloruta.app.data.model.RouteInstruction
import com.cicloruta.app.util.GeoPoint
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Estado compartido en memoria entre la UI, el servicio de tracking y el puente
 * con Wear OS. La fuente principal de persistencia es Firestore; esto es el
 * estado vivo de la sesion.
 */
object RideSession {

    val snapshot = MutableStateFlow(RideSnapshot())

    @Volatile
    var destination: Destination? = null
        private set

    @Volatile
    var route: List<GeoPoint> = emptyList()
        private set

    @Volatile
    var routeDistanceMeters: Double = 0.0
        private set

    @Volatile
    var instructions: List<RouteInstruction> = emptyList()
        private set

    fun setRoute(
        destination: Destination,
        points: List<GeoPoint>,
        distanceMeters: Double,
        routeInstructions: List<RouteInstruction> = emptyList()
    ) {
        this.destination = destination
        this.route = points
        this.routeDistanceMeters = distanceMeters
        this.instructions = routeInstructions
        val current = snapshot.value
        snapshot.value = current.copy(
            route = points,
            destination = destination.point,
            destinationLabel = destination.label
        )
    }

    fun clearRoute() {
        destination = null
        route = emptyList()
        routeDistanceMeters = 0.0
        instructions = emptyList()
        snapshot.value = snapshot.value.copy(
            route = emptyList(),
            destination = null,
            destinationLabel = null,
            remainingMeters = null,
            routeProgress = null
        )
    }
}
