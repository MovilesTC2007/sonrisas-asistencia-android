package mx.tec.sonrisas.asistencia.data

import mx.tec.sonrisas.asistencia.data.remote.RequestResolveDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiAction
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest

// Solicitudes del personal que revisa la Responsable (RF-21).
object ManagerRequestRepository {
    private val api get() = RetrofitClient.api

    // Pendientes primero, luego las mas recientes.
    suspend fun getManagerRequests(): Result<List<ManagerRequestRecord>> = apiRequest {
        val roles = loadRoleNames()
        loadPersonnel(sessionUser().daycareId)
            .filter { record -> record.person.roleId?.let(roles::get)?.trim().equals("staff", ignoreCase = true) }
            .flatMap { record ->
                apiCall { api.getUserRequests(record.userId) }.map { summary ->
                    val request = apiCall { api.getRequest(summary.requestId) }
                    ManagerRequestRecord(
                        id = summary.requestId,
                        userId = record.userId,
                        personName = "${record.person.name} ${record.person.lastname}".trim(),
                        roleLabel = record.person.roleId?.let(roles::get)?.roleDisplayName() ?: "Personal",
                        type = request.type,
                        status = request.status,
                        requestDate = request.requestDate,
                        notes = request.notes.orEmpty(),
                    )
                }
            }
            .sortedWith(
                compareBy<ManagerRequestRecord> { !it.status.equals("Pending", ignoreCase = true) }
                    .thenByDescending { it.requestDate },
            )
    }

    suspend fun getManagerRequest(requestId: String): Result<ManagerRequestRecord> = apiRequest {
        val request = apiCall { api.getRequest(requestId) }
        val person = apiCall { api.getUser(request.userId) }
        ManagerRequestRecord(
            id = requestId,
            userId = request.userId,
            personName = "${person.name} ${person.lastname}".trim(),
            roleLabel = person.roleId?.let { apiCall { api.getRole(it) }.description.roleDisplayName() } ?: "Personal",
            type = request.type,
            status = request.status,
            requestDate = request.requestDate,
            notes = request.notes.orEmpty(),
        )
    }

    suspend fun resolveRequest(requestId: String, status: String, notes: String): Result<Unit> = apiAction {
        apiCall { api.resolveRequest(requestId, RequestResolveDto(status, notes.take(MAX_NOTES_LENGTH))) }
    }
}
