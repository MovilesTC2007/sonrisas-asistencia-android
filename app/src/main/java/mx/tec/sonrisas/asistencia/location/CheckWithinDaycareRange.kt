package mx.tec.sonrisas.asistencia.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import mx.tec.sonrisas.asistencia.data.DaycareRepository
import mx.tec.sonrisas.asistencia.data.remote.ApiException
import mx.tec.sonrisas.asistencia.ui.components.LocationIssue

// Valida la ubicacion del telefono contra la estancia del usuario con sesion (issue #30).
// El permiso de ubicacion ya se pidio antes de llamar esta funcion (LocationRequestScreen).
@SuppressLint("MissingPermission")
suspend fun checkWithinDaycareRange(context: Context): LocationIssue? {
    val daycare = DaycareRepository.currentUserDaycare()
        .getOrElse { error -> return LocationIssue.fromApiError((error as? ApiException)?.error) }

    val location = suspendCancellableCoroutine<Location?> { continuation ->
        LocationServices.getFusedLocationProviderClient(context)
            .lastLocation
            .addOnSuccessListener { continuation.resume(it) }
            .addOnFailureListener { continuation.resume(null) }
    } ?: return LocationIssue.Error

    return when (
        DaycareGeofence.isWithinRange(
            userLat = location.latitude,
            userLon = location.longitude,
            daycareLat = daycare.latitude,
            daycareLon = daycare.longitude,
            radiusMeters = daycare.geofenceRadiusMeters,
        )
    ) {
        // null = la estancia no tiene coordenadas cargadas: no se puede validar, se deja pasar.
        true, null -> null
        false -> LocationIssue.OutOfRange
    }
}
