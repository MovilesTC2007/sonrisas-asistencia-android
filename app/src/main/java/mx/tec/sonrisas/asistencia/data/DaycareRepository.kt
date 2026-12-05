package mx.tec.sonrisas.asistencia.data

import mx.tec.sonrisas.asistencia.data.local.OfflineCache
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.DaycareDto
import mx.tec.sonrisas.asistencia.data.remote.DaycareUpdateDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiAction
import mx.tec.sonrisas.asistencia.data.remote.apiRequest

// Estancia del usuario con sesion.
object DaycareRepository {
    private val api get() = RetrofitClient.api

    // Ultima copia leida: permite validar la ubicacion al registrar aunque no haya internet.
    @Volatile
    private var ownDaycare: DaycareDto? = null

    // Coordenadas, radio y tolerancias de la estancia del usuario con sesion.
    suspend fun currentUserDaycare(): Result<DaycareDto> = apiRequest {
        val daycareId = UserPreferencesRepository.currentUser()?.daycareId ?: api.getCurrentUser().daycareId
        api.getDaycare(daycareId).also { remember(it) }
    }.recoverCatching { error -> ownDaycare ?: OfflineCache.daycare()?.also { ownDaycare = it } ?: throw error }

    private suspend fun remember(daycare: DaycareDto) {
        ownDaycare = daycare
        OfflineCache.save(OfflineCache.Entry.Daycare, daycare)
    }

    // Tolerancias de retardo (RF-06) y ubicacion de la estancia. Solo la responsable de esa
    // estancia puede cambiarlas (lo valida el backend).
    suspend fun update(daycare: DaycareDto): Result<Unit> = apiAction {
        api.updateDaycare(
            daycare.daycareId,
            DaycareUpdateDto(
                name = daycare.name,
                address = daycare.address,
                lowDelay = daycare.lowDelay,
                mediumDelay = daycare.mediumDelay,
                absence = daycare.absence,
                latitude = daycare.latitude,
                longitude = daycare.longitude,
                geofenceRadiusMeters = daycare.geofenceRadiusMeters,
            ),
        )
        remember(daycare)
    }
}
