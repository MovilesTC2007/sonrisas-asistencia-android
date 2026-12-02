package mx.tec.sonrisas.asistencia.location

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Logica pura (sin dependencias de Android) para el estado "fuera de rango" del
// issue #30: calcula la distancia entre la posicion del telefono y la estancia y
// decide si el registro cae dentro del radio permitido.
//
// El GPS en si (leer la ubicacion del dispositivo) se obtiene aparte con
// FusedLocationProviderClient; aqui solo va la comparacion, para poder probarla
// con pruebas unitarias sin emulador.
object DaycareGeofence {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    // Distancia en metros entre dos coordenadas (formula de Haversine).
    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return EARTH_RADIUS_METERS * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    // True si el punto del usuario cae dentro del radio de la estancia. Si la
    // estancia no tiene coordenadas cargadas, no se puede validar y regresa null
    // (la UI decide si lo deja pasar o lo marca para revision).
    fun isWithinRange(
        userLat: Double,
        userLon: Double,
        daycareLat: Double?,
        daycareLon: Double?,
        radiusMeters: Int,
    ): Boolean? {
        if (daycareLat == null || daycareLon == null) return null
        return distanceMeters(userLat, userLon, daycareLat, daycareLon) <= radiusMeters
    }
}
