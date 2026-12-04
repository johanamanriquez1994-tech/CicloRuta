package com.cicloruta.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cicloruta.app.util.GeoPoint
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Mapa libre con osmdroid y tiles de OpenStreetMap. Sin claves ni facturacion.
 * Dibuja la ruta con contorno, marcadores A (inicio) y B (destino) y la posicion.
 */
@Composable
fun OsmMapView(
    userPosition: GeoPoint?,
    route: List<GeoPoint>,
    destination: GeoPoint?,
    follow: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        MapView(context).apply {
            setBackgroundColor(AndroidColor.BLACK)
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setBuiltInZoomControls(false)
            setTilesScaledToDpi(true)
            setUseDataConnection(true)
            minZoomLevel = 3.0
            maxZoomLevel = 20.0
            controller.setZoom(12.0)
            controller.setCenter(OsmGeoPoint(-33.4489, -70.6693))
        }
    }

    // Contorno oscuro debajo de la linea cian: mejora el contraste sobre cualquier tile.
    val routeCasing = remember {
        Polyline().apply {
            outlinePaint.color = 0xFF0B0F12.toInt()
            outlinePaint.strokeWidth = 20f
            outlinePaint.isAntiAlias = true
            setGeodesic(true)
            isEnabled = false
        }
    }

    val routeLine = remember {
        Polyline().apply {
            outlinePaint.color = 0xFF00E5FF.toInt()
            outlinePaint.strokeWidth = 12f
            outlinePaint.isAntiAlias = true
            setGeodesic(true)
            isEnabled = false
        }
    }

    val startMarker = remember {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = labelDrawable(context, 0xFF00E676.toInt(), "A")
            title = "Inicio"
            setOnMarkerClickListener { _, _ -> true }
            isEnabled = false
        }
    }

    val destinationMarker = remember {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = labelDrawable(context, 0xFF00E5FF.toInt(), "B")
            title = "Destino"
            setOnMarkerClickListener { _, _ -> true }
            isEnabled = false
        }
    }

    val userMarker = remember {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = dotDrawable(context, 0xFF00E676.toInt(), 22)
            title = "Tu posicion"
            setOnMarkerClickListener { _, _ -> true }
            isEnabled = false
        }
    }

    AndroidView(
        factory = {
            mapView.overlays.add(routeCasing)
            mapView.overlays.add(routeLine)
            mapView.overlays.add(userMarker)
            mapView.overlays.add(startMarker)
            mapView.overlays.add(destinationMarker)
            mapView.overlays.add(CopyrightOverlay(context))
            mapView
        },
        modifier = modifier,
        update = { map ->
            if (route.size > 1) {
                val points = route.map { OsmGeoPoint(it.lat, it.lon) }
                routeCasing.setPoints(points)
                routeLine.setPoints(points)
                routeCasing.isEnabled = true
                routeLine.isEnabled = true

                startMarker.position = points.first()
                startMarker.isEnabled = true

                val end = destination?.let { OsmGeoPoint(it.lat, it.lon) } ?: points.last()
                destinationMarker.position = end
                destinationMarker.isEnabled = true
            } else {
                routeCasing.isEnabled = false
                routeLine.isEnabled = false
                startMarker.isEnabled = false
                destinationMarker.isEnabled = false
            }

            val user = userPosition
            if (user != null) {
                userMarker.position = OsmGeoPoint(user.lat, user.lon)
                userMarker.isEnabled = true
            } else {
                userMarker.isEnabled = false
            }

            map.invalidate()
        }
    )

    var centeredOnce by remember { mutableStateOf(false) }

    LaunchedEffect(userPosition?.lat, userPosition?.lon, follow) {
        val point = userPosition ?: return@LaunchedEffect
        val target = OsmGeoPoint(point.lat, point.lon)
        if (!centeredOnce) {
            // Sin ruta: centrar en el ciclista. Con ruta: dejar el encuadre A-B.
            if (route.size < 2) {
                mapView.controller.setCenter(target)
                mapView.controller.setZoom(16.0)
            }
            centeredOnce = true
        } else if (follow && route.size < 2) {
            // Con una ruta planificada no recentramos: se perderia el destino B.
            mapView.controller.animateTo(target)
        }
    }

    LaunchedEffect(route.size, route.firstOrNull(), route.lastOrNull()) {
        if (route.size > 1) {
            mapView.post {
                runCatching {
                    val box = BoundingBox.fromGeoPoints(route.map { OsmGeoPoint(it.lat, it.lon) })
                    mapView.zoomToBoundingBox(box, true, 90)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
            (mapView.parent as? ViewGroup)?.removeView(mapView)
        }
    }
}

private fun dotDrawable(context: Context, color: Int, sizeDp: Int): GradientDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (sizeDp * density).toInt()
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke((2 * density).toInt(), AndroidColor.WHITE)
        setSize(sizePx, sizePx)
    }
}

private fun labelDrawable(context: Context, fillColor: Int, letter: String, sizeDp: Int = 34): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = AndroidColor.WHITE
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - density, paint)
    paint.color = fillColor
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4 * density, paint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = size * 0.52f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val baseline = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(letter, size / 2f, baseline, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}
