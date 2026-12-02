package mx.tec.sonrisas.asistencia.data.repository

import java.io.IOException
import mx.tec.sonrisas.asistencia.data.model.Attendance
import mx.tec.sonrisas.asistencia.data.model.SyncState
import mx.tec.sonrisas.asistencia.data.remote.AttendanceRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.SonrisasApiService

private const val HTTP_CONFLICT = 409

class AttendanceRepository(private val api: SonrisasApiService = RetrofitClient.api) {

    // Synced = el servidor lo guardo (o ya lo tenia, 409)
    // Pending = no hubo internet, se reintenta despues
    // Failed = el servidor lo rechazo
    suspend fun sync(attendance: Attendance): Attendance {
        val body = AttendanceRequestDto(
            userId = attendance.userId,
            shiftId = attendance.shiftId,
            attendanceDate = attendance.attendanceDate,
            checkIn = attendance.checkIn,
            status = attendance.status?.apiValue,
            notes = attendance.notes,
            uuid = attendance.uuid,
        )
        return try {
            val response = api.createAttendance(body)
            if (response.isSuccessful || response.code() == HTTP_CONFLICT) {
                attendance.copy(syncState = SyncState.Synced)
            } else {
                attendance.copy(syncState = SyncState.Failed)
            }
        } catch (ignored: IOException) {
            attendance.copy(syncState = SyncState.Pending)
        }
    }
}
