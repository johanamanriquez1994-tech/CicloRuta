package com.cicloruta.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

/** Marca por proceso: el splash se muestra en cada arranque, no al rotar. */
private object SplashGate {
    var shown = false
}

fun hasFineLocation(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

@Composable
fun AppRoot(vm: MainViewModel) {
    val context = LocalContext.current
    var screen by rememberSaveable { mutableStateOf("ride") }
    var splashVisible by remember { mutableStateOf(!SplashGate.shown) }

    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (hasFineLocation(context)) {
            vm.startLocationUpdates()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val background = Manifest.permission.ACCESS_BACKGROUND_LOCATION
                if (ContextCompat.checkSelfPermission(context, background) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    backgroundLauncher.launch(background)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!SplashGate.shown) {
            delay(2000L)
            SplashGate.shown = true
            splashVisible = false
        }
    }

    LaunchedEffect(splashVisible) {
        if (splashVisible) return@LaunchedEffect
        vm.startLocationUpdates()
        if (!hasFineLocation(context)) {
            val permissions = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissionLauncher.launch(permissions.toTypedArray())
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    if (splashVisible) {
        SplashScreen()
    } else {
        when {
            !vm.loaded -> LoadingScreen()
            vm.needsWeight -> WeightSetupScreen(vm)
            screen == "settings" -> SettingsScreen(vm, onBack = { screen = "ride" })
            else -> RideScreen(vm, onSettings = { screen = "settings" })
        }
    }
}

@Composable
private fun SplashScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F12)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "J.M.",
            fontSize = 96.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF00E676),
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "CicloRuta",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 6.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Ciclismo · GPS · OpenStreetMap",
            fontSize = 16.sp,
            color = Color(0xFFB0BEC5)
        )
    }
}

@Composable
private fun LoadingScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("CicloRuta", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color(0xFF00E676))
        Spacer(Modifier.height(8.dp))
        Text("Preparando tu bici...", fontSize = 20.sp, color = Color.LightGray)
    }
}

@Composable
private fun WeightSetupScreen(vm: MainViewModel) {
    var weightText by remember {
        mutableStateOf(if (vm.profile.weightKg > 0.0) vm.profile.weightKg.toInt().toString() else "")
    }
    val parsed = weightText.replace(',', '.').toDoubleOrNull()
    val valid = parsed != null && parsed in 30.0..250.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Bienvenido", fontSize = 38.sp, fontWeight = FontWeight.Black, color = Color.White)
        Spacer(Modifier.height(10.dp))
        Text(
            "Tu peso se guarda en Firestore y se usa para calcular las calorias quemadas.",
            fontSize = 18.sp,
            color = Color(0xFFB0BEC5),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = weightText,
            onValueChange = { input ->
                weightText = input.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
            },
            label = { Text("Peso en kg", fontSize = 18.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineLarge.copy(fontSize = 40.sp),
            modifier = Modifier.fillMaxWidth()
        )
        if (weightText.isNotEmpty() && !valid) {
            Text(
                "Ingresa un peso entre 30 y 250 kg",
                color = MaterialTheme.colorScheme.error,
                fontSize = 18.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { parsed?.let { vm.saveWeight(it) } },
            enabled = valid,
            modifier = Modifier.fillMaxWidth().height(68.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF00E676),
                contentColor = Color(0xFF00220E)
            )
        ) {
            Text("CONTINUAR", fontSize = 24.sp, fontWeight = FontWeight.Black)
        }
    }
}
