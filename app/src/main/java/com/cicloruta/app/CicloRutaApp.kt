package com.cicloruta.app

import android.app.Application
import com.cicloruta.app.notifications.AppNotifications
import org.osmdroid.config.Configuration
import java.io.File

class CicloRutaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppNotifications.createChannels(this)

        // osmdroid: cache en almacenamiento privado (sin permisos de escritura)
        // y User-Agent identificable, como exige la politica de tiles OSM.
        val config = Configuration.getInstance()
        config.load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        config.userAgentValue = "CicloRuta/${BuildConfig.VERSION_NAME} (com.cicloruta.app)"
        val base = File(filesDir, "osmdroid").apply { mkdirs() }
        config.osmdroidBasePath = base
        config.osmdroidTileCache = File(base, "tiles").apply { mkdirs() }
    }
}
