package mx.tec.sonrisas.asistencia.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import mx.tec.sonrisas.asistencia.data.model.Attendance
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.SyncState

// Solo ids y horas: no se guarda nombre, correo ni coordenadas (ver #23).
// Los enums se guardan como texto para no necesitar TypeConverters.
// shiftId vacio = sin turno fijo (lo decide el servidor); la columna sigue NOT NULL desde la v1.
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
    @ColumnInfo(defaultValue = "0") val locationReview: Boolean,
)

// Salida registrada sin internet; se envia despues de la entrada del mismo dia.
@Entity(tableName = "checkout", primaryKeys = ["userId", "attendanceDate"])
data class CheckOutEntity(
    val userId: String,
    val attendanceDate: String,
    val checkOut: String,
    val syncState: String,
)

fun Attendance.toEntity() = AttendanceEntity(
    uuid = uuid,
    userId = userId,
    shiftId = shiftId.orEmpty(),
    attendanceDate = attendanceDate.orEmpty(),
    checkIn = checkIn,
    status = status?.name,
    notes = notes,
    syncState = syncState.name,
    registeredBy = registeredBy,
    locationReview = locationReview,
)

fun AttendanceEntity.toModel() = Attendance(
    userId = userId,
    shiftId = shiftId.ifEmpty { null },
    attendanceDate = attendanceDate.ifEmpty { null },
    uuid = uuid,
    checkIn = checkIn,
    status = status?.let { AttendanceApiStatus.valueOf(it) },
    notes = notes,
    syncState = SyncState.valueOf(syncState),
    registeredBy = registeredBy,
    locationReview = locationReview,
)
