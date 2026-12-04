package mx.tec.sonrisas.asistencia.data

import mx.tec.sonrisas.asistencia.data.remote.AreaCreateDto
import mx.tec.sonrisas.asistencia.data.remote.AreaUpdateDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiAction
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest

// Areas de la estancia de la Responsable y su personal minimo (RF-17).
object AreaRepository {
    private val api get() = RetrofitClient.api

    suspend fun getDaycareAreas(): Result<List<DaycareAreaRecord>> = apiRequest {
        apiCall { api.getDaycareAreas(sessionUser().daycareId) }
            .map { DaycareAreaRecord(it.areaId, it.name, it.minimumActiveStaff) }
            .sortedBy { it.name }
    }

    suspend fun createArea(name: String, minimumActiveStaff: Int): Result<Unit> = apiAction {
        apiCall { api.createArea(AreaCreateDto(sessionUser().daycareId, name.trim(), minimumActiveStaff)) }
    }

    suspend fun updateArea(area: DaycareAreaRecord): Result<Unit> = apiAction {
        apiCall { api.updateArea(area.id, AreaUpdateDto(area.name, area.minimumActiveStaff)) }
    }
}
