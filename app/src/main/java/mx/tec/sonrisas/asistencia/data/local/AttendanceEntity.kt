package mx.tec.sonrisas.asistencia.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import mx.tec.sonrisas.asistencia.data.model.Attendance
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.SyncState

// Solo ids y horas: no se guarda nombre ni correo (ver #23).
// Los enums se guardan como texto para no necesitar TypeConverters.
@Entity(tableName = "attendance")
data class AttendanceEntity(
    @PrimaryKey val uuid: String,
    val userId: String,
    val shiftId: String,
    val attendanceDate: String,
    val checkIn: String?,
    val status: String?,
    val notes: String?,
    val syncState: String,
    val registeredBy: String?,
)

fun Attendance.toEntity() = AttendanceEntity(
    uuid = uuid,
    userId = userId,
    shiftId = shiftId,
    attendanceDate = attendanceDate,
    checkIn = checkIn,
    status = status?.name,
    notes = notes,
    syncState = syncState.name,
    registeredBy = registeredBy,
)

fun AttendanceEntity.toModel() = Attendance(
    userId = userId,
    shiftId = shiftId,
    attendanceDate = attendanceDate,
    uuid = uuid,
    checkIn = checkIn,
    status = status?.let { AttendanceApiStatus.valueOf(it) },
    notes = notes,
    syncState = SyncState.valueOf(syncState),
    registeredBy = registeredBy,
)
