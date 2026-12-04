package com.cicloruta.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.cicloruta.app.R
import com.cicloruta.app.util.Motivation

object AppNotifications {

    const val CHANNEL_SERVICE = "ride_service"
    const val CHANNEL_MOTIVATION = "motivation"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SERVICE,
                "Ruta en curso",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Servicio de GPS para ciclismo" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MOTIVATION,
                "Mensajes de motivacion",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Avisos cada 5 km completados" }
        )
    }

    fun motivation(context: Context, milestoneKm: Int) {
        val message = Motivation.random()
        val notification = NotificationCompat.Builder(context, CHANNEL_MOTIVATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$milestoneKm km completados")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(3000 + milestoneKm, notification)
        } catch (_: SecurityException) {
            // Sin permiso POST_NOTIFICATIONS: el mensaje queda en log y la UI.
        }
    }
}
