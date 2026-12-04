package com.cicloruta.app.wear

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cicloruta.app.MainActivity
import com.cicloruta.app.R
import com.cicloruta.app.data.model.RideStatus
import com.cicloruta.app.notifications.AppNotifications
import com.cicloruta.app.tracking.RideSession
import com.cicloruta.app.tracking.RideTrackingService
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/** Recibe Iniciar/Detener desde el reloj y responde con el estado actual. */
class WearCommandService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != WearBridge.PATH_COMMAND) return
        val command = String(messageEvent.data, Charsets.UTF_8).trim().uppercase()

        when (command) {
            "START" -> {
                if (RideSession.snapshot.value.status != RideStatus.RUNNING) {
                    try {
                        RideTrackingService.start(this)
                    } catch (_: Exception) {
                        // Android 12+ bloquea iniciar un FGS desde segundo plano.
                        askUserToOpenApp()
                    }
                }
                WearBridge.push(this, RideSession.snapshot.value, force = true)
            }
            "STOP" -> {
                RideTrackingService.stop(this)
            }
            "PING" -> {
                WearBridge.push(this, RideSession.snapshot.value, force = true)
            }
        }
    }

    private fun askUserToOpenApp() {
        AppNotifications.createChannels(this)
        val openApp = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, AppNotifications.CHANNEL_MOTIVATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Inicia la ruta desde el telefono")
            .setContentText("Android no permite arrancar el GPS en segundo plano. Abre CicloRuta y pulsa Iniciar.")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (canNotify) {
            runCatching { NotificationManagerCompat.from(this).notify(4100, notification) }
        }
    }
}
