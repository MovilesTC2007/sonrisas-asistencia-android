package mx.tec.sonrisas.asistencia.data.model

import java.util.UUID

enum class SyncState { Pending, Synced, Failed }

enum class AttendanceApiStatus(val apiValue: String) {
    Attended("Attended"),
    Late("Late"),
    Absent("Absent"),
    LeftEarly("Left Early"),
}

// shiftId, attendanceDate y checkIn en null: el servidor usa el turno del dia y su propia hora (RF-03).
// Sin internet se guardan la fecha y la hora del telefono para no perder el momento real.
data class Attendance(
    val userId: String,
    val attendanceDate: String?,
    val shiftId: String? = null,
    val uuid: String = UUID.randomUUID().toString(),
    val checkIn: String? = null,
    val status: AttendanceApiStatus? = null,
    val notes: String? = null,
    val syncState: SyncState = SyncState.Pending,
    // Quien capturo el registro (RF-09). El servidor lo toma del token; aqui solo se guarda local.
    val registeredBy: String? = null,
    // Fuera del radio de la estancia o sin ubicacion verificable: la responsable lo revisa.
    val locationReview: Boolean = false,
)
