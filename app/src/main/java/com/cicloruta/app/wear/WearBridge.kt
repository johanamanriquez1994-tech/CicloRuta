package com.cicloruta.app.wear

import android.content.Context
import android.os.SystemClock
import com.cicloruta.app.data.model.RideSnapshot
import com.google.android.gms.wearable.Wearable
import org.json.JSONObject

/** Envia metricas del telefono al reloj por Wearable Data Layer (MessageClient). */
object WearBridge {

    const val PATH_STATE = "/ride/state"
    const val PATH_COMMAND = "/ride/command"

    private var lastSentAt = 0L

    fun push(context: Context, snapshot: RideSnapshot, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastSentAt < 1000L) return
        lastSentAt = now

        val payload = JSONObject().apply {
            put("status", snapshot.status.name)
            put("distance", snapshot.distanceMeters)
            put("elapsed", snapshot.elapsedMillis)
            put("speed", snapshot.speedKmh)
            put("calories", snapshot.calories)
            put("remaining", snapshot.remainingMeters ?: -1.0)
        }.toString().toByteArray(Charsets.UTF_8)

        Wearable.getNodeClient(context).connectedNodes
            .addOnSuccessListener { nodes ->
                nodes.forEach { node ->
                    Wearable.getMessageClient(context)
                        .sendMessage(node.id, PATH_STATE, payload)
                }
            }
    }
}
