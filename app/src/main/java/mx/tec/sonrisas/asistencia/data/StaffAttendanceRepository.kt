package mx.tec.sonrisas.asistencia.data

import java.time.Duration
import java.time.LocalTime
import java.util.UUID
import mx.tec.sonrisas.asistencia.data.remote.AttendanceRequestDto
import mx.tec.sonrisas.asistencia.data.remote.AttendanceUpdateDto
import mx.tec.sonrisas.asistencia.data.remote.IncidenceRequestDto
import mx.tec.sonrisas.asistencia.data.remote.PersonnelHistoryRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiAction
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.data.remote.errorDetail

// Asistencia que la Responsable registra o corrige por otras personas.
object StaffAttendanceRepository {
    private val api get() = RetrofitClient.api
    private const val HTTP_CONFLICT = 409

    // Ultimo registro de la persona, con el horario de ese turno.
    suspend fun getAttendanceCorrection(userId: String): Result<StaffAttendanceCorrection> = apiRequest {
        val profile = loadDetails(userId)
        val attendanceId = apiCall { api.getUserAttendance(userId) }.firstOrNull()?.attendanceId
            ?: error("No hay registros de asistencia para corregir.")
        val attendance = apiCall { api.getAttendance(attendanceId) }
        val shift = apiCall { api.getShift(attendance.shiftId) }
        StaffAttendanceCorrection(
            profile = profile,
            attendanceId = attendanceId,
            attendanceDate = attendance.attendanceDate,
            checkIn = attendance.checkIn,
            checkOut = attendance.checkOut,
            status = attendance.status,
            notes = attendance.notes,
            scheduledEntry = shift.entryHour,
            scheduledExit = shift.exitHour,
        )
    }

    // Sin estado: el backend lo recalcula con la nueva hora de entrada. El historial guarda
    // quien hizo la correccion (RF-09).
    suspend fun correctAttendance(
        correction: StaffAttendanceCorrection,
        checkIn: String,
        checkOut: String,
        reason: String,
        note: String,
    ): Result<Unit> = apiAction {
        require(reason.isNotBlank()) { "Selecciona el motivo de la corrección." }
        val notes = listOfNotNull(reason, note.takeUnless { it == "Sin nota" || it.isBlank() }).joinToString(" · ")
        val date = correction.attendanceDate
        apiCall {
            api.updateAttendance(
                correction.attendanceId,
                AttendanceUpdateDto(
                    checkIn = toTimestamp(date, checkIn),
                    checkOut = checkOut.takeIf(String::isNotBlank)?.let { toTimestamp(date, it) },
                    status = null,
                    notes = notes,
                ),
            )
        }
        apiCall {
            api.createPersonnelHistory(
                PersonnelHistoryRequestDto(
                    userId = correction.profile.userId,
                    action = "Corrección de asistencia",
                    actionDate = today().toString(),
                    notes = "Motivo: $notes. Fecha de asistencia: $date.",
                ),
            )
        }
    }

    // Entrada de hoy de otra persona (registro masivo). Turno, fecha y hora los pone el servidor
    // (RF-03). La Responsable confirma que la persona esta presente: "Attended" dentro de la
    // tolerancia y "Late" despues, nunca Falta. Un 409 = ya tenia entrada hoy, no es error.
    suspend fun registerAttendance(userId: String, entryHour: String?, lowDelay: Int): Result<Unit> = apiAction {
        val response = apiCall {
            api.createAttendance(
                AttendanceRequestDto(
                    userId = userId,
                    shiftId = null,
                    attendanceDate = null,
                    checkIn = null,
                    status = arrivalStatus(entryHour, lowDelay),
                    notes = null,
                    uuid = UUID.randomUUID().toString(),
                ),
            )
        }
        check(response.isSuccessful || response.code() == HTTP_CONFLICT) {
            response.errorDetail() ?: "Error del servidor (${response.code()})"
        }
    }

    private fun arrivalStatus(entryHour: String?, lowDelay: Int): String {
        val entry = entryHour?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return "Attended"
        val minutesLate = Duration.between(entry, LocalTime.now(MonterreyZone)).toMinutes()
        return if (minutesLate < lowDelay) "Attended" else "Late"
    }

    // type: absence | delay | incident. Falta y retardo cambian la asistencia de hoy.
    suspend fun registerIncidence(
        userId: String,
        type: String,
        arrivalTime: String?,
        category: String?,
        reason: String,
    ): Result<Unit> = apiAction {
        require(reason.isNotBlank()) { "Describe la incidencia." }
        apiCall {
            api.registerIncidence(
                IncidenceRequestDto(
                    userId,
                    type,
                    arrivalTime?.let(::formatTime),
                    category,
                    reason.take(MAX_NOTES_LENGTH),
                ),
            )
        }
    }
}
