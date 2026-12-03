package mx.tec.sonrisas.asistencia.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.RequestDto
import mx.tec.sonrisas.asistencia.data.remote.RequestInDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestHistoryItem
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestStatus
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestType
import retrofit2.HttpException

// Historial y envío de solicitudes del empleado sobre sí mismo (pantalla "Solicitudes").
object EmployeeRequestRepository {
    private val api get() = RetrofitClient.api

    suspend fun myRequests(): Result<List<RequestHistoryItem>> = withContext(Dispatchers.IO) {
        request {
            val user = UserPreferencesRepository.currentUser() ?: error("No se encontró la sesión del usuario.")
            AuthRepository.apiCall { api.getUserRequests(user.userId) }
                .map { AuthRepository.apiCall { api.getRequest(it.requestId) } }
                .sortedByDescending { it.requestDate }
                .map { it.toHistoryItem() }
        }
    }

    suspend fun submitRequest(type: RequestType, notes: String): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            val user = UserPreferencesRepository.currentUser() ?: error("No se encontró la sesión del usuario.")
            AuthRepository.apiCall {
                api.createRequest(
                    RequestInDto(
                        userId = user.userId,
                        type = type.toApiType(),
                        notes = notes.trim().ifBlank { null },
                    ),
                )
            }
        }.map {}
    }

    // El backend solo conoce Vacation/Sick Leave/Personal Leave: "Falta" y "Cambio de
    // turno" se mandan como el tipo mas cercano hasta que el backend soporte mas tipos.
    private fun RequestType.toApiType(): String = when (this) {
        RequestType.Permission -> "Personal Leave"
        RequestType.Absence -> "Sick Leave"
        RequestType.ShiftChange -> "Personal Leave"
    }

    private fun RequestDto.toHistoryItem(): RequestHistoryItem {
        val label = when (type) {
            "Vacation" -> "Vacaciones"
            "Sick Leave" -> "Permiso por enfermedad"
            "Personal Leave" -> "Permiso personal"
            else -> type
        }
        val dateLabel = runCatching {
            LocalDate.parse(requestDate.substringBefore('T'))
                .format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-MX")))
        }.getOrDefault(requestDate)
        val requestStatus = when (status.lowercase(Locale.ROOT)) {
            "approved" -> RequestStatus.Approved
            "rejected" -> RequestStatus.Rejected
            else -> RequestStatus.Pending
        }
        return RequestHistoryItem("$label · $dateLabel", requestStatus)
    }

    // Ver DireccionRepository.request(): CancellationException se relanza para no dejar
    // conexiones de OkHttp a medias cuando se navega fuera de la pantalla.
    private suspend fun <T> request(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: java.io.IOException) {
        Result.failure(e)
    } catch (e: HttpException) {
        Result.failure(e)
    } catch (e: AuthException) {
        Result.failure(e)
    } catch (e: IllegalStateException) {
        Result.failure(e)
    }
}
