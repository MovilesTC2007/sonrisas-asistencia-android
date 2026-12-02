package mx.tec.sonrisas.asistencia.data.model

import java.util.UUID

enum class SyncState { Pending, Synced, Failed }

enum class AttendanceApiStatus(val apiValue: String) {
    Attended("Attended"),
    Late("Late"),
    Absent("Absent"),
    LeftEarly("Left Early"),
}

data class Attendance(
    val userId: String,
    val shiftId: String,
    val attendanceDate: String,
    val uuid: String = UUID.randomUUID().toString(),
    val checkIn: String? = null,
    val status: AttendanceApiStatus? = null,
    val notes: String? = null,
    val syncState: SyncState = SyncState.Pending,
    // Quien capturo el registro (RF-09). El servidor lo toma del token; aqui solo se guarda local.
    val registeredBy: String? = null,
)
