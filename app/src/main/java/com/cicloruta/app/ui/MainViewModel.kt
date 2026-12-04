package com.cicloruta.app.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cicloruta.app.data.local.LocalStore
import com.cicloruta.app.data.model.Destination
import com.cicloruta.app.data.model.PlannedRoute
import com.cicloruta.app.data.model.RideSnapshot
import com.cicloruta.app.data.model.RideSummary
import com.cicloruta.app.data.model.UserProfile
import com.cicloruta.app.data.place.PlaceSearch
import com.cicloruta.app.data.remote.FirestoreRepository
import com.cicloruta.app.data.route.RouteRepository
import com.cicloruta.app.tracking.RideSession
import com.cicloruta.app.util.GeoPoint
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = LocalStore(app)
    private val firestoreRepo = FirestoreRepository(app)
    private val routeRepo = RouteRepository(app)
    private val fused: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(app)

    private var locationCallback: LocationCallback? = null

    val snapshot: StateFlow<RideSnapshot> = RideSession.snapshot

    var profile by mutableStateOf(UserProfile())
        private set
    var loaded by mutableStateOf(false)
        private set
    var needsWeight by mutableStateOf(false)
        private set
    var syncStatus by mutableStateOf("Conectando con Firestore...")
        private set
    var current by mutableStateOf<GeoPoint?>(null)
        private set
    var history by mutableStateOf<List<RideSummary>>(emptyList())
        private set

    init {
        viewModelScope.launch {
            val localWeight = store.weightKg
            if (localWeight > 0.0) {
                profile = UserProfile(weightKg = localWeight)
            }
            needsWeight = localWeight <= 0.0
            loaded = true

            val remote = withTimeoutOrNull(5000L) { firestoreRepo.loadProfile() }
            if (remote != null && remote.weightKg > 0.0) {
                profile = remote
                store.weightKg = remote.weightKg
                needsWeight = false
                syncStatus = "Perfil sincronizado con Firestore"
            } else if (localWeight > 0.0) {
                syncStatus = "Sin conexion a Firestore · usando copia local"
            } else if (!firestoreRepo.isConfigured) {
                syncStatus = "Firestore sin configurar (revisa google-services.json)"
            }
            history = withTimeoutOrNull(4000L) { firestoreRepo.loadRides() } ?: emptyList()
            withTimeoutOrNull(8000L) { firestoreRepo.flushPendingRides() }
        }
    }

    fun saveWeight(weightKg: Double) {
        val clean = weightKg.coerceIn(30.0, 250.0)
        profile = profile.copy(weightKg = clean, updatedAt = System.currentTimeMillis())
        store.weightKg = clean
        needsWeight = false
        syncStatus = "Guardado local · sincronizando con Firestore..."
        viewModelScope.launch {
            val ok = withTimeoutOrNull(6000L) { firestoreRepo.saveProfile(profile) } ?: false
            syncStatus = if (ok) {
                "Perfil guardado en Firestore"
            } else {
                "Guardado local · Firestore no disponible"
            }
        }
    }

    fun refreshHistory() {
        viewModelScope.launch {
            history = withTimeoutOrNull(4000L) { firestoreRepo.loadRides() } ?: emptyList()
        }
    }

    fun startLocationUpdates() {
        if (locationCallback != null) return
        if (ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateDistanceMeters(2f)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { current = GeoPoint(it.latitude, it.longitude) }
            }
        }
        locationCallback = callback
        runCatching { fused.requestLocationUpdates(request, callback, Looper.getMainLooper()) }
    }

    fun stopLocationUpdates() {
        locationCallback?.let { runCatching { fused.removeLocationUpdates(it) } }
        locationCallback = null
    }

    fun planRoute(destination: Destination, onDone: (Result<PlannedRoute>) -> Unit) {
        val origin = current ?: snapshot.value.current
        if (origin == null) {
            onDone(Result.failure(IllegalStateException("Esperando senal GPS. Sal al exterior e intenta de nuevo.")))
            return
        }
        viewModelScope.launch {
            val result = routeRepo.plan(origin, destination.point)
            result.onSuccess { route ->
                RideSession.setRoute(destination, route.points, route.distanceMeters, route.instructions)
            }
            onDone(result)
        }
    }

    /** Sugerencias del buscador (Flow: la lista crece a medida que llegan resultados). */
    fun searchPlaces(query: String): Flow<List<Destination>> =
        PlaceSearch.search(getApplication(), query, current ?: snapshot.value.current)

    override fun onCleared() {
        stopLocationUpdates()
        super.onCleared()
    }
}
