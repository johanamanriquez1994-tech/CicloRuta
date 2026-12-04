package com.cicloruta.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

private val Muted = Color(0xFFB0BEC5)
private val Green = Color(0xFF00E676)
private val Cyan = Color(0xFF00E5FF)
private val Red = Color(0xFFFF3B30)

@Composable
fun WearApp() {
    val ride by PhoneLink.state.collectAsStateWithLifecycle()
    val connected by PhoneLink.connected.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val running = ride.status == "RUNNING"

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "DISTANCIA",
                fontSize = 10.sp,
                color = Muted,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                String.format(Locale.US, "%.2f km", ride.distanceMeters / 1000.0),
                fontSize = 27.sp,
                color = Color.White,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                formatTime(ride.elapsedMillis),
                fontSize = 19.sp,
                color = Cyan,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                String.format(Locale.US, "%.1f km/h", ride.speedKmh),
                fontSize = 17.sp,
                color = Muted,
                maxLines = 1
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (running) Red else Green)
                    .clickable { PhoneLink.send(context, if (running) "STOP" else "START") },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (running) "DETENER" else "INICIAR",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    color = if (running) Color.White else Color(0xFF00220E)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (connected) "Vinculado al telefono" else "Sin conexion",
                fontSize = 10.sp,
                color = if (connected) Green else Color(0xFFFFA726),
                maxLines = 1
            )
        }
    }
}

private fun formatTime(millis: Long): String {
    val total = (millis / 1000L).coerceAtLeast(0L)
    return String.format(
        Locale.US,
        "%d:%02d:%02d",
        total / 3600L,
        (total % 3600L) / 60L,
        total % 60L
    )
}
