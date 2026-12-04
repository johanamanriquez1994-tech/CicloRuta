package com.cicloruta.app.data.remote

import android.content.Context
import android.provider.Settings
import com.cicloruta.app.data.local.LocalStore
import com.cicloruta.app.data.model.RideSummary
import com.cicloruta.app.data.model.UserProfile
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Firestore es la fuente principal de verdad.
 * - Perfil: users/{deviceId}  { weightKg, orsProfile, updatedAt }
 * - Rutas:  users/{deviceId}/rides/{rideId}
 * Sin red, Firestore usa su cache y dejamos copia en LocalStore.
 */
class FirestoreRepository(context: Context) {

    private val appContext = context.applicationContext
    private val local = LocalStore(appContext)
    private val deviceId: String =
        Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
            ?: "dispositivo-local"

    private val firestore: FirebaseFirestore? by lazy {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            if (FirebaseApp.getApps(appContext).isEmpty()) null else FirebaseFirestore.getInstance()
        }.getOrNull()
    }

    val isConfigured: Boolean
        get() = firestore != null

    private fun userDoc() = firestore?.collection("users")?.document(deviceId)

    suspend fun loadProfile(): UserProfile? = withContext(Dispatchers.IO) {
        val ref = userDoc() ?: return@withContext null
        runCatching {
            val doc = ref.get().await()
            if (!doc.exists()) null else UserProfile(
                weightKg = doc.getDouble("weightKg") ?: 0.0,
                orsProfile = doc.getString("orsProfile") ?: "cycling-regular",
                updatedAt = doc.getLong("updatedAt") ?: 0L
            )
        }.getOrNull()
    }

    suspend fun saveProfile(profile: UserProfile): Boolean = withContext(Dispatchers.IO) {
        local.weightKg = profile.weightKg
        val ref = userDoc() ?: return@withContext false
        runCatching {
            ref.set(
                mapOf(
                    "weightKg" to profile.weightKg,
                    "orsProfile" to profile.orsProfile,
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
            true
        }.getOrDefault(false)
    }

    suspend fun saveRide(summary: RideSummary): Boolean = withContext(Dispatchers.IO) {
        local.enqueueRide(summary)
        val ref = userDoc() ?: return@withContext false
        runCatching {
            ref.collection("rides").document(summary.id).set(summary.toMap()).await()
            local.dequeueRide(summary.id)
            true
        }.getOrDefault(false)
    }

    /** Reintenta subir rutas guardadas cuando no habia red. */
    suspend fun flushPendingRides(): Int = withContext(Dispatchers.IO) {
        val ref = userDoc() ?: return@withContext 0
        val pending = local.pendingRides()
        if (pending.isEmpty()) return@withContext 0
        var uploaded = 0
        pending.forEach { summary ->
            runCatching {
                ref.collection("rides").document(summary.id).set(summary.toMap()).await()
                local.dequeueRide(summary.id)
                uploaded++
            }
        }
        uploaded
    }

    suspend fun loadRides(limit: Long = 8): List<RideSummary> = withContext(Dispatchers.IO) {
        val ref = userDoc() ?: return@withContext local.pendingRides()
        runCatching {
            ref.collection("rides")
                .orderBy("startedAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    doc.data?.let { RideSummary.fromMap(doc.id, it) }
                }
        }.getOrElse { local.pendingRides() }
    }
}
