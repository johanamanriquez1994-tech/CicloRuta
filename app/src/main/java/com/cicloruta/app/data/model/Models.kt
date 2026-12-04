package com.cicloruta.app.data.model

import com.cicloruta.app.util.GeoPoint

enum class RideStatus { IDLE, RUNNING }

data class Destination(val label: String, val point: GeoPoint)

data class UserProfile(
    val weightKg: Double = 0.0,
    val orsProfile: String = "cycling-regular",
    val updatedAt: Long = 0L
)

data class RouteInstruction(
    val text: String,
    val distanceFromStartMeters: Double
)

data class PlannedRoute(
    val points: List<GeoPoint>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val provider: String,
    val instructions: List<RouteInstruction> = emptyList()
)

data class RideSnapshot(
    val status: RideStatus = RideStatus.IDLE,
    val distanceMeters: Double = 0.0,
    val elapsedMillis: Long = 0L,
    val speedKmh: Double = 0.0,
    val calories: Double = 0.0,
    val current: GeoPoint? = null,
    val route: List<GeoPoint> = emptyList(),
    val destinationLabel: String? = null,
    val remainingMeters: Double? = null,
    val routeProgress: Float? = null,
    val destination: GeoPoint? = null,
    val bearing: Float = 0f,
    val startedAt: Long? = null,
    val nextInstruction: String? = null,
    val nextInstructionMeters: Double? = null
)

data class RideSummary(
    val id: String,
    val startedAt: Long,
    val endedAt: Long,
    val distanceMeters: Double,
    val durationMillis: Long,
    val calories: Double,
    val avgSpeedKmh: Double,
    val destinationLabel: String?
) {
    fun toMap(): Map<String, Any> = mapOf(
        "startedAt" to startedAt,
        "endedAt" to endedAt,
        "distanceMeters" to distanceMeters,
        "durationMillis" to durationMillis,
        "calories" to calories,
        "avgSpeedKmh" to avgSpeedKmh,
        "destinationLabel" to (destinationLabel ?: "")
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): RideSummary = RideSummary(
            id = id,
            startedAt = (map["startedAt"] as? Number)?.toLong() ?: 0L,
            endedAt = (map["endedAt"] as? Number)?.toLong() ?: 0L,
            distanceMeters = (map["distanceMeters"] as? Number)?.toDouble() ?: 0.0,
            durationMillis = (map["durationMillis"] as? Number)?.toLong() ?: 0L,
            calories = (map["calories"] as? Number)?.toDouble() ?: 0.0,
            avgSpeedKmh = (map["avgSpeedKmh"] as? Number)?.toDouble() ?: 0.0,
            destinationLabel = (map["destinationLabel"] as? String)?.takeIf { it.isNotBlank() }
        )
    }
}
