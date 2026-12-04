package com.cicloruta.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cicloruta.app.data.model.Destination
import com.cicloruta.app.data.place.PlaceQuery
import com.cicloruta.app.data.place.PlaceSearch
import com.cicloruta.app.util.Geo
import com.cicloruta.app.util.GeoPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

private val Cyan = Color(0xFF00E5FF)
private val Muted = Color(0xFF90A4AE)

@Composable
fun DestinationDialog(
    planning: Boolean,
    error: String?,
    near: GeoPoint?,
    onDismiss: () -> Unit,
    onFreeRide: () -> Unit,
    onPick: (Destination) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Destination>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    val search: () -> Unit = {
        val clean = query.trim()
        if (clean.length < 2) {
            searchError = "Escribe al menos 2 letras"
        } else if (!searching) {
            searchJob?.cancel()
            searchJob = scope.launch {
                searching = true
                searchError = null
                results = emptyList()
                var lastSize = 0
                runCatching {
                    // La lista se completa por etapas: comuna, plazas, parques, etc.
                    PlaceSearch.search(context, clean, near).collect { partial ->
                        results = partial
                        lastSize = partial.size
                    }
                }
                searching = false
                if (lastSize == 0) {
                    searchError = "Sin resultados. Revisa la conexion o agrega la comuna."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!planning) onDismiss() },
        title = { Text("¿A donde vas?", fontSize = 26.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Destino", fontSize = 18.sp) },
                    placeholder = { Text("Calle, plaza o comuna", fontSize = 18.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 20.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row {
                    Button(
                        onClick = search,
                        enabled = !searching && !planning,
                        modifier = Modifier.height(56.dp)
                    ) {
                        Text("BUSCAR", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onFreeRide,
                        enabled = !planning,
                        modifier = Modifier.height(56.dp)
                    ) {
                        Text("Sin destino", fontSize = 18.sp)
                    }
                }
                if (searching) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    )
                }
                (searchError ?: error)?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                if (results.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (results.size == 1) "1 sugerencia · toca para elegir"
                        else "${results.size} sugerencias · toca la que quieras",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Cyan
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        results.forEachIndexed { index, destination ->
                            SuggestionRow(
                                number = index + 1,
                                destination = destination,
                                near = near,
                                enabled = !planning,
                                onPick = { onPick(destination) }
                            )
                            if (index < results.lastIndex) {
                                HorizontalDivider(color = Color(0x1FFFFFFF))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !planning) {
                Text("Cancelar", fontSize = 18.sp)
            }
        }
    )
}

/** Fila numerada: el numero grande permite elegir rapido en la bicicleta. */
@Composable
private fun SuggestionRow(
    number: Int,
    destination: Destination,
    near: GeoPoint?,
    enabled: Boolean,
    onPick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onPick)
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = Color(0x2600E5FF), shape = CircleShape, modifier = Modifier.size(38.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "$number",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Cyan
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                destination.label,
                fontSize = 18.sp,
                color = Color.White,
                maxLines = 2
            )
            Text(
                if (near != null) {
                    "${PlaceQuery.distanceLabel(Geo.distanceMeters(near, destination.point))} de ti"
                } else {
                    String.format(
                        Locale.US,
                        "%.4f, %.4f",
                        destination.point.lat,
                        destination.point.lon
                    )
                },
                fontSize = 14.sp,
                color = Muted
            )
        }
        Text(
            "›",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Cyan
        )
    }
}
