package mx.tec.sonrisas.asistencia.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.remote.DaycareDto
import mx.tec.sonrisas.asistencia.data.remote.DaycareSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiCall

// Acceso a las estancias del backend. Mismo patron que AuthRepository: object,
// IO dispatcher y Result (el fallo lleva un ApiException con su ApiError para
// que la UI muestre error / sin conexion / retardo).
object DaycareRepository {
    private val api get() = RetrofitClient.api

    // La navegacion usa ids Int (heredado de los datos mock), pero el backend
    // identifica cada estancia con un UUID. Guardamos la ultima lista cargada
    // para traducir el indice Int de la lista al UUID real al abrir el detalle.
    @Volatile
    private var cache: List<DaycareSummaryDto> = emptyList()

    suspend fun list(): Result<List<DaycareSummaryDto>> = withContext(Dispatchers.IO) {
        runCatching { apiCall { api.getDaycares() } }.onSuccess { cache = it }
    }

    // UUID de la estancia que ocupa esa posicion en la ultima lista cargada.
    fun daycareIdAt(index: Int): String? = cache.getOrNull(index)?.daycareId

    // Resumen (nombre, direccion, cobertura y coordenadas) de la estancia en esa
    // posicion de la ultima lista cargada. Lo usa el detalle para no recargar.
    fun summaryAt(index: Int): DaycareSummaryDto? = cache.getOrNull(index)

    // Datos (incluida la geolocalizacion) de una estancia por su UUID.
    suspend fun get(daycareId: String): Result<DaycareDto> = withContext(Dispatchers.IO) {
        runCatching { apiCall { api.getDaycare(daycareId) } }
    }

    // Estancia del usuario logueado (con sus coordenadas y radio), para el
    // chequeo de "fuera de rango" al registrar asistencia.
    suspend fun currentUserDaycare(): Result<DaycareDto> = withContext(Dispatchers.IO) {
        runCatching {
            val user = apiCall { api.getCurrentUser() }
            apiCall { api.getDaycare(user.daycareId) }
        }
    }
}
