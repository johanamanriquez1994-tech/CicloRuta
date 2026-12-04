package com.cicloruta.app.data.route

import android.content.Context
import com.cicloruta.app.data.model.PlannedRoute
import com.cicloruta.app.util.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RouteRepository(private val context: Context) {

    suspend fun plan(origin: GeoPoint, destination: GeoPoint): Result<PlannedRoute> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(OsmRouting.route(origin, destination))
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        "No se pudo calcular la ruta en bicicleta. ${e.message ?: ""}".trim()
                    )
                )
            }
        }
}
