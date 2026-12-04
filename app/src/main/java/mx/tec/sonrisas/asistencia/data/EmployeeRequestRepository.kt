package mx.tec.sonrisas.asistencia.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import mx.tec.sonrisas.asistencia.data.remote.RequestDto
import mx.tec.sonrisas.asistencia.data.remote.RequestInDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiAction
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestHistoryItem
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestStatus
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestType

// Historial y envío de solicitudes del empleado sobre sí mismo (pantalla "Solicitudes").
object EmployeeRequestRepository {
    private const val REPLY_PREFIX = "Respuesta responsable:"
    private val api get() = RetrofitClient.api

    suspend fun myRequests(): Result<List<RequestHistoryItem>> = apiRequest {
        apiCall { api.getUserRequests(sessionUser().userId) }
            .map { apiCall { api.getRequest(it.requestId) } }
            .sortedByDescending { it.requestDate }
            .map { it.toHistoryItem() }
    }

    suspend fun submitRequest(type: RequestType, notes: String): Result<Unit> = apiAction {
        apiCall {
            api.createRequest(RequestInDto(sessionUser().userId, type.toApiType(), notes.trim().ifBlank { null }))
        }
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
        return RequestHistoryItem("$label · $dateLabel", requestStatus, reply = notes?.responsableReply())
    }

    // La respuesta va en las notas de la solicitud (ver RequestReviewDestination).
    private fun String.responsableReply(): String? =
        substringAfter(REPLY_PREFIX, "").trim().ifBlank { null }
}
