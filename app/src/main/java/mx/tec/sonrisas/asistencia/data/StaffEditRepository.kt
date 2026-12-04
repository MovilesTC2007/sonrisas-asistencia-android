package mx.tec.sonrisas.asistencia.data

import java.time.LocalTime
import mx.tec.sonrisas.asistencia.data.remote.PersonnelHistoryRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.ShiftRequestDto
import mx.tec.sonrisas.asistencia.data.remote.UserProfileUpdateDto
import mx.tec.sonrisas.asistencia.data.remote.apiAction
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest

// Lo que la Responsable cambia en "Editar personal". workdays: 0 = domingo ... 6 = sabado.
data class StaffEdits(
    val fullName: String,
    val positionId: String,
    val areaId: String,
    val workdays: Set<Int>,
    val entryHour: String,
    val exitHour: String,
)

// Puesto, area y horario semanal de una persona.
object StaffEditRepository {
    private val api get() = RetrofitClient.api
    private val week = 0..6

    suspend fun getEditOptions(userId: String): Result<StaffEditOptions> = apiRequest {
        val profile = loadDetails(userId)
        val positions = loadAssignablePositions()
        val areas = apiCall { api.getDaycareAreas(profile.daycareId) }
            .map { StaffAreaOption(it.areaId, it.name) }
            .sortedBy { it.name }
        require(positions.isNotEmpty()) { "No hay puestos disponibles." }
        require(areas.isNotEmpty()) { "No hay áreas disponibles para esta estancia." }
        StaffEditOptions(profile, positions, areas, loadShifts(userId))
    }

    suspend fun saveStaffEdits(userId: String, edits: StaffEdits): Result<Unit> = apiAction {
        require(edits.workdays.isNotEmpty()) { "Selecciona al menos un día de trabajo." }
        val (name, lastname) = splitName(edits.fullName)
        val person = apiCall { api.getUser(userId) }
        require(loadAssignablePositions().any { it.id == edits.positionId }) { "Selecciona un puesto válido." }
        require(apiCall { api.getDaycareAreas(person.daycareId) }.any { it.areaId == edits.areaId }) {
            "Selecciona un área válida."
        }
        val entry = formatTime(edits.entryHour)
        val exit = formatTime(edits.exitHour)
        require(LocalTime.parse(exit).isAfter(LocalTime.parse(entry))) {
            "La hora de salida debe ser posterior a la de entrada."
        }

        apiCall { api.updateUser(userId, UserProfileUpdateDto(name, lastname, person.email, edits.positionId)) }
        syncShifts(userId, edits.copy(entryHour = entry, exitHour = exit))
        apiCall {
            api.createPersonnelHistory(
                PersonnelHistoryRequestDto(
                    userId = userId,
                    action = "Actualización de personal",
                    actionDate = today().toString(),
                    notes = "Se actualizaron puesto, área y horario.",
                ),
            )
        }
    }

    // Un turno activo por dia elegido (se reutiliza el que ya exista); los demas se desactivan.
    private suspend fun syncShifts(userId: String, edits: StaffEdits) {
        val byDay = loadShifts(userId).groupBy { it.workday }
        for (workday in week) {
            val existing = byDay[workday].orEmpty()
            val kept = existing.firstOrNull().takeIf { workday in edits.workdays }
            when {
                kept != null -> apiCall { api.updateShift(kept.id, kept.toRequest(userId, edits, isActive = true)) }
                workday in edits.workdays -> apiCall { api.createShift(newShift(userId, workday, edits)) }
            }
            existing.filter { it != kept }.forEach { shift ->
                apiCall { api.updateShift(shift.id, shift.toRequest(userId, edits = null, isActive = false)) }
            }
        }
    }

    private fun newShift(userId: String, workday: Int, edits: StaffEdits) = ShiftRequestDto(
        userId = userId,
        areaId = edits.areaId,
        entryHour = edits.entryHour,
        exitHour = edits.exitHour,
        workday = workday,
        validFrom = today().toString(),
        validUntil = null,
        isActive = true,
        requestId = null,
    )

    // edits = null conserva area y horario (al desactivar un turno).
    private fun StaffShift.toRequest(userId: String, edits: StaffEdits?, isActive: Boolean) = ShiftRequestDto(
        userId = userId,
        areaId = edits?.areaId ?: areaId,
        entryHour = edits?.entryHour ?: entryHour,
        exitHour = edits?.exitHour ?: exitHour,
        workday = workday,
        validFrom = validFrom,
        validUntil = validUntil,
        isActive = isActive,
        requestId = requestId,
    )
}
