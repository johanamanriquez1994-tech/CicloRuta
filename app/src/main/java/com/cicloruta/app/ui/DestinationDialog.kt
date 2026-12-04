package com.cicloruta.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import com.cicloruta.app.data.place.PlaceSearch
import kotlinx.coroutines.launch
import java.util.Locale

private val Cyan = Color(0xFF00E5FF)

@Composable
fun DestinationDialog(
    planning: Boolean,
    error: String?,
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

    val search: () -> Unit = {
        val clean = query.trim()
        if (clean.length < 2) {
            searchError = "Escribe al menos 2 letras"
        } else if (!searching) {
            scope.launch {
                searching = true
                searchError = null
                val found = runCatching { PlaceSearch.search(context, clean) }
                    .getOrElse { emptyList() }
                results = found
                searching = false
                if (found.isEmpty()) {
                    searchError = "Sin resultados. Prueba con calle y ciudad."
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
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "${results.size} resultados · elige el destino exacto",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Cyan
                    )
                    Spacer(Modifier.height(4.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        results.forEachIndexed { index, destination ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !planning) { onPick(destination) }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        destination.label,
                                        fontSize = 18.sp,
                                        color = Color.White,
                                        maxLines = 2
                                    )
                                    Text(
                                        String.format(
                                            Locale.US,
                                            "%.4f, %.4f",
                                            destination.point.lat,
                                            destination.point.lon
                                        ),
                                        fontSize = 14.sp,
                                        color = Color(0xFF90A4AE)
                                    )
                                }
                                Text(
                                    "›",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Cyan
                                )
                            }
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
