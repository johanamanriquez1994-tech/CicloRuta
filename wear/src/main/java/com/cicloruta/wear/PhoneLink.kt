package com.cicloruta.wear

import android.content.Context
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

data class WearRide(
    val status: String = "IDLE",
    val distanceMeters: Double = 0.0,
    val elapsedMillis: Long = 0L,
    val speedKmh: Double = 0.0,
    val calories: Double = 0.0,
    val remainingMeters: Double? = null
)

/** Puente con el telefono usando Wearable Data Layer (MessageClient). */
object PhoneLink {

    const val PATH_COMMAND = "/ride/command"
    const val PATH_STATE = "/ride/state"

    val state = MutableStateFlow(WearRide())
    val connected = MutableStateFlow(false)

    fun send(context: Context, command: String) {
        val payload = command.toByteArray(Charsets.UTF_8)
        Wearable.getNodeClient(context).connectedNodes
            .addOnSuccessListener { nodes ->
                connected.value = nodes.isNotEmpty()
                nodes.forEach { node ->
                    Wearable.getMessageClient(context)
                        .sendMessage(node.id, PATH_COMMAND, payload)
                }
            }
            .addOnFailureListener { connected.value = false }
    }

    fun requestState(context: Context) = send(context, "PING")

    fun update(json: JSONObject) {
        val remaining = json.optDouble("remaining", -1.0)
        state.value = WearRide(
            status = json.optString("status", "IDLE"),
            distanceMeters = json.optDouble("distance", 0.0),
            elapsedMillis = json.optLong("elapsed", 0L),
            speedKmh = json.optDouble("speed", 0.0),
            calories = json.optDouble("calories", 0.0),
            remainingMeters = if (remaining >= 0.0) remaining else null
        )
        connected.value = true
    }
}
