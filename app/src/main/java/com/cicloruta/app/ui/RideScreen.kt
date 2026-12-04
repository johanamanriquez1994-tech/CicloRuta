package com.cicloruta.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cicloruta.app.data.model.RideStatus
import com.cicloruta.app.tracking.RideSession
import com.cicloruta.app.tracking.RideTrackingService
import com.cicloruta.app.util.Format

private val Bg = Color(0xFF0B0F12)
private val PanelBg = Color(0xF20B0F12)
private val Accent = Color(0xFF00E676)
private val Info = Color(0xFF00E5FF)
private val Muted = Color(0xFFB0BEC5)

@Composable
fun RideScreen(vm: MainViewModel, onSettings: () -> Unit) {
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val running = snapshot.status == RideStatus.RUNNING

    var showSearch by remember { mutableStateOf(false) }
    var planning by remember { mutableStateOf(false) }
    var routeError by remember { mutableStateOf<String?>(null) }
    // Aumenta al iniciar la ruta: el mapa vuelve a centrarse en la posicion actual.
    var centerTick by remember { mutableStateOf(0) }

    val userPosition = snapshot.current ?: vm.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showSearch = true
    }

    fun startService() {
        try {
            RideTrackingService.start(context)
            centerTick++
        } catch (e: Exception) {
            routeError = "No se pudo iniciar el GPS: ${e.message}"
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Bg)) {
        OsmMapView(
            userPosition = userPosition,
            route = snapshot.route,
            destination = snapshot.destination,
            follow = running,
            speedKmh = if (running) snapshot.speedKmh else 0.0,
            centerSignal = centerTick,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = PanelBg) {
                    IconButton(onClick = onSettings, modifier = Modifier.size(56.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Ajustes",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (running) {
                    Surface(color = Accent, shape = RoundedCornerShape(20.dp)) {
                        Text(
                            "EN RUTA",
                            color = Color(0xFF00220E),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            if (userPosition == null) {
                Spacer(Modifier.height(8.dp))
                Surface(color = PanelBg, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        "Buscando senal GPS...",
                        color = Muted,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            snapshot.nextInstruction?.let { instruction ->
                Surface(
                    color = Info,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "→",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF00232B)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                instruction,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00232B),
                                maxLines = 2
                            )
                            snapshot.nextInstructionMeters?.let { meters ->
                                Text(
                                    if (meters < 1000.0) {
                                        "en ${meters.toInt()} m"
                                    } else {
                                        "en ${Format.km(meters)} km"
                                    },
                                    fontSize = 18.sp,
                                    color = Color(0xFF004D5A)
                                )
                            }
                        }
                    }
                }
            }
            Surface(
                color = PanelBg,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        StatBlock(
                            label = "DISTANCIA",
                            value = Format.km(snapshot.distanceMeters),
                            unit = "km",
                            valueSize = 42,
                            modifier = Modifier.weight(1.1f)
                        )
                        StatBlock(
                            label = "TIEMPO",
                            value = Format.time(snapshot.elapsedMillis),
                            unit = "",
                            valueSize = 32,
                            modifier = Modifier.weight(1f)
                        )
                        StatBlock(
                            label = "VELOCIDAD",
                            value = Format.speed(snapshot.speedKmh),
                            unit = "km/h",
                            valueSize = 32,
                            modifier = Modifier.weight(0.9f),
                            alignEnd = true
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    val progress = snapshot.routeProgress
                    if (progress != null && snapshot.remainingMeters != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(10.dp),
                            color = Info,
                            trackColor = Color(0x33FFFFFF)
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "CALORIAS ${Format.kcal(snapshot.calories)} kcal",
                            fontSize = 18.sp,
                            color = Muted,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.weight(1f))
                        val remaining = snapshot.remainingMeters
                        when {
                            remaining != null -> Text(
                                "Faltan ${Format.km(remaining)} km",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Info
                            )
                            running && snapshot.destinationLabel == null -> Text(
                                "Ruta libre",
                                fontSize = 18.sp,
                                color = Muted
                            )
                            else -> Unit
                        }
                    }
                }
            }

            Button(
                onClick = {
                    when {
                        running -> RideTrackingService.stop(context)
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) != PackageManager.PERMISSION_GRANTED -> permissionLauncher.launch(
                            Manifest.permission.ACCESS_FINE_LOCATION
                        )
                        else -> showSearch = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .height(80.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (running) Color(0xFFFF3B30) else Accent,
                    contentColor = if (running) Color.White else Color(0xFF00220E)
                )
            ) {
                Text(
                    if (running) "DETENER" else "INICIAR RUTA",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }
        }

        if (planning) {
            Surface(color = Color(0xCC000000), modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = Info)
                    Spacer(Modifier.height(16.dp))
                    Text("Calculando ruta para bici...", color = Color.White, fontSize = 20.sp)
                }
            }
        }
    }

    if (showSearch) {
        DestinationDialog(
            planning = planning,
            error = routeError,
            near = userPosition,
            onDismiss = {
                showSearch = false
                routeError = null
            },
            onFreeRide = {
                RideSession.clearRoute()
                showSearch = false
                startService()
            },
            onPick = { destination ->
                planning = true
                routeError = null
                vm.planRoute(destination) { result ->
                    planning = false
                    result.onSuccess {
                        showSearch = false
                        startService()
                    }.onFailure {
                        routeError = it.message ?: "No se pudo calcular la ruta"
                    }
                }
            }
        )
    }
}

@Composable
private fun StatBlock(
    label: String,
    value: String,
    unit: String,
    valueSize: Int,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    Column(modifier = modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Muted,
            letterSpacing = 0.5.sp,
            maxLines = 1
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                fontSize = valueSize.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                maxLines = 1
            )
            if (unit.isNotEmpty()) {
                Text(
                    " $unit",
                    fontSize = 18.sp,
                    color = Muted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
    }
}
