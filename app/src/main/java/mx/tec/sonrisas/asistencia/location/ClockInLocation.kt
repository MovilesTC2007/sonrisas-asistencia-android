package mx.tec.sonrisas.asistencia.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import mx.tec.sonrisas.asistencia.data.DaycareRepository

private const val LOCATION_TIMEOUT_MS = 10_000L

enum class LocationCheck {
    Inside,
    OutOfRange,

    // Sin permiso, sin GPS o sin datos de la estancia: no se puede confirmar donde esta.
    Unverified,

    // La estancia no tiene coordenadas cargadas: no hay contra que comparar.
    NotConfigured,
    ;

    // El registro se guarda igual, pero la responsable lo revisa (no se guardan coordenadas).
    val needsReview: Boolean get() = this == OutOfRange || this == Unverified
}

// Se llama solo al registrar entrada: la ubicacion no se lee en otro momento (RNFS-04).
suspend fun checkClockInLocation(context: Context): LocationCheck {
    val daycare = DaycareRepository.currentUserDaycare().getOrNull()
    val location = daycare?.let { currentLocation(context) }
    return when {
        daycare == null || location == null -> LocationCheck.Unverified
        else -> when (
            DaycareGeofence.isWithinRange(
                userLat = location.latitude,
                userLon = location.longitude,
                daycareLat = daycare.latitude,
                daycareLon = daycare.longitude,
                radiusMeters = daycare.geofenceRadiusMeters,
            )
        ) {
            true -> LocationCheck.Inside
            false -> LocationCheck.OutOfRange
            null -> LocationCheck.NotConfigured
        }
    }
}

fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

// Pide una lectura nueva; si tarda o falla usa la ultima conocida del sistema.
// null sin permiso de ubicacion o sin lectura. El permiso se revisa aqui mismo (y no con
// hasLocationPermission) porque Android lint solo reconoce la verificacion dentro de la funcion.
suspend fun currentLocation(context: Context): Location? {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        return null
    }
    val client = LocationServices.getFusedLocationProviderClient(context)
    val tokenSource = CancellationTokenSource()
    val fresh = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token).awaitOrNull()
    }
    tokenSource.cancel()
    return fresh ?: client.lastLocation.awaitOrNull()
}

private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resume(null) }
    addOnCanceledListener { continuation.resume(null) }
}
