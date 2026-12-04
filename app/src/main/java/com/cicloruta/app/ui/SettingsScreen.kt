package com.cicloruta.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cicloruta.app.BuildConfig
import com.cicloruta.app.util.Format
import java.util.Locale

private val Bg = Color(0xFF0B0F12)
private val CardBg = Color(0xFF12181D)
private val Accent = Color(0xFF00E676)
private val Muted = Color(0xFFB0BEC5)

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    var weightText by remember {
        mutableStateOf(
            if (vm.profile.weightKg > 0.0) trimNumber(vm.profile.weightKg) else "75"
        )
    }
    val scroll = rememberScrollState()

    LaunchedEffect(Unit) { vm.refreshHistory() }

    fun adjust(delta: Double) {
        val current = weightText.replace(',', '.').toDoubleOrNull() ?: 75.0
        val next = (current + delta).coerceIn(30.0, 250.0)
        weightText = trimNumber(next)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(scroll)
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) { Text("← Volver al mapa", fontSize = 18.sp) }
        Text("Ajustes", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White)
        Spacer(Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardBg),
            border = BorderStroke(1.dp, Color(0x26FFFFFF)),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Peso del ciclista",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Se usa para calcular las calorías (MET).",
                    fontSize = 16.sp,
                    color = Muted,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StepButton(
                        symbol = "−",
                        enabled = (weightText.replace(',', '.').toDoubleOrNull() ?: 0.0) > 30.0,
                        onClick = { adjust(-1.0) }
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { input ->
                            weightText = input.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                        },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            color = Color.White
                        ),
                        suffix = { Text("kg", fontSize = 18.sp, color = Muted) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    StepButton(
                        symbol = "+",
                        enabled = (weightText.replace(',', '.').toDoubleOrNull() ?: 0.0) < 250.0,
                        onClick = { adjust(1.0) }
                    )
                }

                Spacer(Modifier.height(16.dp))

                val parsed = weightText.replace(',', '.').toDoubleOrNull()
                val valid = parsed != null && parsed in 30.0..250.0

                Button(
                    onClick = { parsed?.let { vm.saveWeight(it) } },
                    enabled = valid,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Color(0xFF00220E),
                        disabledContainerColor = Color(0xFF2A3A31),
                        disabledContentColor = Color(0xFF7F8C85)
                    ),
                    modifier = Modifier.fillMaxWidth().height(60.dp)
                ) {
                    Text("GUARDAR PESO", fontSize = 20.sp, fontWeight = FontWeight.Black)
                }

                if (!valid && weightText.isNotEmpty()) {
                    Text(
                        "Ingresa un peso entre 30 y 250 kg",
                        fontSize = 16.sp,
                        color = Color(0xFFFF6E6E),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    vm.syncStatus,
                    fontSize = 16.sp,
                    color = Muted,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(26.dp))
        HorizontalDivider(color = Color(0x33FFFFFF))
        Spacer(Modifier.height(16.dp))

        Text("Mapas y rutas (100% gratis, sin claves)", fontSize = 20.sp, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text("Mapa: OpenStreetMap con osmdroid.", fontSize = 18.sp, color = Muted)
        Text(
            "Ruteo: OSRM/Valhalla bicicleta (FOSSGIS) con respaldo BRouter (trekking).",
            fontSize = 18.sp,
            color = Muted
        )
        Text(
            "Búsqueda: Geocoder del sistema y OpenStreetMap Nominatim.",
            fontSize = 18.sp,
            color = Muted
        )
        Text(
            "Datos © colaboradores de OpenStreetMap. Ruteo © OSRM/FOSSGIS y BRouter.",
            fontSize = 16.sp,
            color = Muted
        )

        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = Color(0x33FFFFFF))
        Spacer(Modifier.height(16.dp))

        Text("Historial (Firestore)", fontSize = 20.sp, color = Color.White)
        Spacer(Modifier.height(8.dp))
        if (vm.history.isEmpty()) {
            Text("Aun no hay rutas guardadas.", fontSize = 18.sp, color = Muted)
        } else {
            vm.history.forEach { ride ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${Format.km(ride.distanceMeters)} km · ${Format.time(ride.durationMillis)}",
                            fontSize = 18.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${Format.kcal(ride.calories)} kcal · ${Format.speed(ride.avgSpeedKmh)} km/h promedio",
                            fontSize = 16.sp,
                            color = Muted
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        HorizontalDivider(color = Color(0x33FFFFFF))
        Spacer(Modifier.height(16.dp))

        Text("Créditos", fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Creado por J.M. - Johana Manriquez",
            fontSize = 18.sp,
            color = Color.White
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "CicloRuta v${BuildConfig.VERSION_NAME}",
            fontSize = 16.sp,
            color = Muted
        )

        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun StepButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.5.dp, if (enabled) Accent else Color(0xFF33413A)),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(60.dp)
    ) {
        Text(
            symbol,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            color = if (enabled) Accent else Color(0xFF5A6B62)
        )
    }
}

private fun trimNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.1f", value)
