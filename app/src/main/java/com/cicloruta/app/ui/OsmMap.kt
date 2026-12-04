package com.cicloruta.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cicloruta.app.util.GeoPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.concurrent.atomic.AtomicLong

/** Zoom de trabajo: vista cercana al ciclista (no una vista general de la ciudad). */
private const val ZOOM_CLOSE = 16.0

/** Si el usuario aleja el mapa, al recentrar se vuelve a una vista util. */
private const val ZOOM_MIN_FOLLOW = 14.0

/** Sin avanzar durante este tiempo, el mapa se recentra solo. */
private const val STILL_RECENTER_MS = 4_000L

/** Tras mover el mapa con el dedo, se recentra pasado este tiempo. */
private const val PAN_RECENTER_MS = 5_000L

/** Margen que separa un gesto del usuario de un movimiento programatico de la camara. */
private const val PROGRAMMATIC_GRACE_MS = 1_800L

/**
 * Mapa libre con osmdroid y tiles de OpenStreetMap. Sin claves ni facturacion.
 * Dibuja la ruta con contorno, marcadores A (inicio) y B (destino) y la posicion.
 *
 * Camara:
 *  - al primer fix de GPS centra en la posicion del ciclista con zoom 16;
 *  - mientras la ruta esta en curso sigue la posicion;
 *  - si el ciclista se detiene unos segundos, o mueve el mapa con el dedo,
 *    vuelve a centrarse solo en su ubicacion actual.
 */
@Composable
fun OsmMapView(
    userPosition: GeoPoint?,
    route: List<GeoPoint>,
    destination: GeoPoint?,
    follow: Boolean,
    speedKmh: Double,
    centerSignal: Int,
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
            // Vista general solo mientras llega el primer fix; luego se centra en el ciclista
            // con zoom cercano (ver el efecto del primer fix mas abajo).
            controller.setZoom(12.0)
            controller.setCenter(OsmGeoPoint(-33.4489, -70.6693))
        }
    }

    // Tiempos de interaccion: permiten distinguir un gesto del usuario de un
    // desplazamiento que hace la propia app.
    val lastTouchAt = remember { AtomicLong(0L) }
    val lastPanAt = remember { AtomicLong(0L) }
    val ignoreUntil = remember { AtomicLong(0L) }

    val positionState = rememberUpdatedState(userPosition)
    val speedState = rememberUpdatedState(speedKmh)
    val followState = rememberUpdatedState(follow)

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

    val mapListener = remember(mapView) {
        object : MapListener {
            /** Un scroll cuenta como gesto del usuario solo si venia de un toque. */
            override fun onScroll(event: ScrollEvent?): Boolean {
                val now = SystemClock.elapsedRealtime()
                if (now < ignoreUntil.get()) return false
                if (now - lastTouchAt.get() < PROGRAMMATIC_GRACE_MS) {
                    lastPanAt.set(now)
                }
                return false
            }

            override fun onZoom(event: ZoomEvent?): Boolean {
                val now = SystemClock.elapsedRealtime()
                if (now < ignoreUntil.get()) return false
                if (now - lastTouchAt.get() < PROGRAMMATIC_GRACE_MS) {
                    lastPanAt.set(now)
                }
                return false
            }
        }
    }

    AndroidView(
        factory = {
            mapView.setOnTouchListener { _, event ->
                val action = event.actionMasked
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    lastTouchAt.set(SystemClock.elapsedRealtime())
                }
                false
            }
            mapView.addMapListener(mapListener)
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

    // 1) Primer fix de GPS: vista cercana sobre el ciclista, no una vista general.
    LaunchedEffect(userPosition?.lat, userPosition?.lon, follow) {
        val point = userPosition ?: return@LaunchedEffect
        val target = OsmGeoPoint(point.lat, point.lon)
        if (!centeredOnce) {
            ignoreUntil.set(SystemClock.elapsedRealtime() + PROGRAMMATIC_GRACE_MS)
            mapView.controller.setZoom(ZOOM_CLOSE)
            mapView.controller.setCenter(target)
            centeredOnce = true
        } else if (follow && SystemClock.elapsedRealtime() - lastTouchAt.get() > STILL_RECENTER_MS) {
            // En ruta se sigue al ciclista; si acaba de mover el mapa, se respeta su vista.
            if (mapView.zoomLevelDouble < ZOOM_MIN_FOLLOW) mapView.controller.setZoom(ZOOM_CLOSE)
            mapView.controller.animateTo(target)
        }
    }

    // 2) "Iniciar Ruta": volver a la posicion actual con zoom cercano.
    LaunchedEffect(centerSignal) {
        if (centerSignal <= 0) return@LaunchedEffect
        val point = positionState.value ?: return@LaunchedEffect
        ignoreUntil.set(SystemClock.elapsedRealtime() + PROGRAMMATIC_GRACE_MS)
        mapView.controller.setZoom(ZOOM_CLOSE)
        mapView.controller.animateTo(OsmGeoPoint(point.lat, point.lon))
    }

    // 3) Recentrado automatico: tras detenerse o tras mover el mapa con el dedo.
    LaunchedEffect(mapView) {
        var stillSince = 0L
        var centeredForStop = false
        while (isActive) {
            delay(700L)
            val point = positionState.value ?: continue
            val now = SystemClock.elapsedRealtime()
            val speed = speedState.value
            if (speed < 1.0) {
                if (stillSince == 0L) stillSince = now
            } else {
                stillSince = 0L
                centeredForStop = false
            }
            if (!followState.value) continue

            val target = OsmGeoPoint(point.lat, point.lon)
            val zoomedOut = mapView.zoomLevelDouble < ZOOM_MIN_FOLLOW
            val panAt = lastPanAt.get()
            val sincePan = if (panAt > 0L) now - panAt else -1L
            val panElapsed = sincePan in 0..Long.MAX_VALUE && sincePan >= PAN_RECENTER_MS
            val stopElapsed = stillSince > 0L && now - stillSince >= STILL_RECENTER_MS

            when {
                panElapsed -> {
                    recenter(mapView, target, zoomedOut, ignoreUntil)
                    lastPanAt.set(0L)
                }
                stopElapsed && !centeredForStop -> {
                    recenter(mapView, target, zoomedOut, ignoreUntil)
                    centeredForStop = true
                }
            }
        }
    }

    // Encuadre A-B mientras la ruta esta planificada pero aun no se inicia.
    LaunchedEffect(route.size, route.firstOrNull(), route.lastOrNull(), follow) {
        if (route.size > 1 && !follow) {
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

private fun recenter(mapView: MapView, target: OsmGeoPoint, zoom: Boolean, ignoreUntil: AtomicLong) {
    ignoreUntil.set(SystemClock.elapsedRealtime() + PROGRAMMATIC_GRACE_MS)
    if (zoom) mapView.controller.setZoom(ZOOM_CLOSE)
    mapView.controller.animateTo(target)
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
