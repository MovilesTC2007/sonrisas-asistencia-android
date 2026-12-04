package mx.tec.sonrisas.asistencia.data

import java.time.LocalDate
import java.util.Locale
import mx.tec.sonrisas.asistencia.data.remote.DeactivateRequestDto
import mx.tec.sonrisas.asistencia.data.remote.InvitationRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.TransferRequestDto
import mx.tec.sonrisas.asistencia.data.remote.apiAction
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.ui.navigation.displayName

// Personal de la estancia de la Responsable: directorio, invitaciones, traslados y bajas.
object StaffRepository {
    private val api get() = RetrofitClient.api
    private val directionRoles = setOf("director", "dirección", "direccion", "encargado", "responsable")
    private val directionPositions = setOf("director", "dirección", "direccion")

    suspend fun getNewStaffOptions(): Result<NewStaffOptions> = apiRequest {
        val user = sessionUser()
        val staffRoleId = apiCall { api.getRoles() }
            .firstOrNull { it.description.equals("staff", ignoreCase = true) }?.roleId
            ?: error("No se encontró el rol de personal.")
        val positions = loadAssignablePositions()
        require(positions.isNotEmpty()) { "No hay puestos disponibles para el personal de esta estancia." }
        NewStaffOptions(
            daycareId = user.daycareId,
            daycareName = apiCall { api.getDaycare(user.daycareId) }.name,
            staffRoleId = staffRoleId,
            positions = positions,
        )
    }

    // Devuelve el codigo de invitacion (un solo uso, vence en 3 dias).
    suspend fun createInvitation(options: NewStaffOptions, fullName: String, positionId: String): Result<String> =
        apiRequest {
            val (name, lastname) = splitName(fullName)
            require(options.positions.any { it.id == positionId }) { "Selecciona un puesto válido." }
            apiCall {
                api.createInvitation(
                    InvitationRequestDto(options.daycareId, options.staffRoleId, positionId, name, lastname),
                )
            }.code
        }

    // Personal de la estancia sin la direccion ni la propia Responsable, ordenado por nombre.
    suspend fun getDirectory(): Result<List<StaffDirectoryEntry>> = apiRequest {
        val people = loadPersonnel(sessionUser().daycareId)
        val roles = loadRoleNames()
        val positions = loadPositionNames()
        people
            .filterNot { record ->
                val role = record.person.roleId?.let(roles::get)?.trim()?.lowercase()
                val position = record.person.positionId?.let(positions::get)?.trim()?.lowercase()
                role in directionRoles || position in directionPositions
            }
            .map { record ->
                StaffDirectoryEntry(
                    userId = record.userId,
                    name = "${record.person.name} ${record.person.lastname}".trim(),
                    position = record.person.positionId?.let(positions::get) ?: "Puesto no asignado",
                )
            }
            .sortedBy { it.name }
    }

    suspend fun getDetails(userId: String): Result<StaffDetails> = apiRequest { loadDetails(userId) }

    // Estancias destino. Si dos se llaman igual se numeran para poder distinguirlas.
    suspend fun getTransferOptions(userId: String): Result<StaffTransferOptions> = apiRequest {
        val profile = loadDetails(userId)
        val daycares = apiCall { api.getDaycareOptions() }
            .filterNot { it.daycareId == profile.daycareId }
            .map { StaffDaycareOption(it.daycareId, it.name.displayName()) }
            .sortedWith(compareBy<StaffDaycareOption> { it.name.lowercase(Locale.ROOT) }.thenBy { it.id })
        require(daycares.isNotEmpty()) { "No hay otras estancias disponibles para el traslado." }
        StaffTransferOptions(profile, numberRepeatedNames(daycares))
    }

    suspend fun getAreas(daycareId: String): Result<List<StaffAreaOption>> = apiRequest {
        require(daycareId.isNotBlank()) { "Selecciona una estancia destino." }
        apiCall { api.getDaycareAreas(daycareId) }
            .map { StaffAreaOption(it.areaId, it.name) }
            .sortedBy { it.name }
    }

    suspend fun transferStaff(userId: String, destinationDaycareId: String, areaId: String): Result<Unit> =
        apiAction {
            val transfer = apiCall {
                api.transferPersonnel(TransferRequestDto(userId, destinationDaycareId, areaId))
            }
            check(transfer.userId == userId && transfer.daycareId == destinationDaycareId) {
                "El backend devolvió un resultado de traslado inesperado."
            }
        }

    // La baja cierra los turnos y deja el registro "Terminated" que usan los reportes (RF-23).
    suspend fun deactivateStaff(userId: String, reason: String, lastDay: String): Result<Unit> = apiAction {
        require(reason.isNotBlank()) { "Selecciona un motivo para la baja." }
        require(!LocalDate.parse(lastDay).isAfter(today())) { "La fecha del último día no puede estar en el futuro." }
        apiCall { api.deactivateUser(userId, DeactivateRequestDto(lastDay, reason)) }
    }

    private fun numberRepeatedNames(daycares: List<StaffDaycareOption>): List<StaffDaycareOption> {
        val labels = daycares
            .groupBy { it.name.trim().lowercase(Locale.ROOT) }
            .values
            .flatMap { sameName ->
                if (sameName.size == 1) {
                    sameName.map { it.id to it.name }
                } else {
                    sameName.mapIndexed { index, daycare -> daycare.id to "${daycare.name} (${index + 1})" }
                }
            }
            .toMap()
        return daycares.map { it.copy(selectionLabel = labels.getValue(it.id)) }
    }
}
