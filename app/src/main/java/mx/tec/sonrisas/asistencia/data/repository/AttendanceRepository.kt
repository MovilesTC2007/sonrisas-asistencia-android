package mx.tec.sonrisas.asistencia.data.repository

import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import mx.tec.sonrisas.asistencia.data.local.AttendanceDao
import mx.tec.sonrisas.asistencia.data.local.AttendanceLocal
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.local.toEntity
import mx.tec.sonrisas.asistencia.data.local.toModel
import mx.tec.sonrisas.asistencia.data.model.Attendance
import mx.tec.sonrisas.asistencia.data.model.SyncState
import mx.tec.sonrisas.asistencia.data.remote.AttendanceRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.SonrisasApiService
import retrofit2.HttpException

private const val HTTP_CONFLICT = 409
private const val HTTP_UNAUTHORIZED = 401

class AttendanceRepository(
    private val api: SonrisasApiService = RetrofitClient.api,
    private val dao: AttendanceDao = AttendanceLocal.dao,
) {

    // Registra la entrada de hoy del usuario con sesión.
    // capturedByUserId indica qué usuario realizó la captura (ej. el mismo empleado o una responsable/coordinadora).
    // No se manda status: el backend decide Late/Attended con la hora de entrada y la tolerancia.
    suspend fun clockIn(capturedByUserId: String? = null): Attendance {
        val user = UserPreferencesRepository.currentUser()
        val userId = user?.userId ?: "local_user"
        val shiftId = firstShiftId(userId, user?.shiftId)

        val attendance = Attendance(
            userId = userId,
            shiftId = shiftId,
            attendanceDate = LocalDate.now().toString(),
            checkIn = Instant.now().toString(),
            capturedBy = capturedByUserId ?: user?.userId ?: "local_user",
        )
        // Se guarda primero en el telefono: si no hay internet queda Pending y se reintenta despues.
        dao.upsert(attendance.toEntity())
        return sync(attendance, conflictMeansSynced = false).also { dao.upsert(it.toEntity()) }
    }

    // Obtiene los registros de asistencia del usuario actual desde la API y Room (Offline-first).
    suspend fun getMyAttendanceRecords(): List<Attendance> {
        val user = UserPreferencesRepository.currentUser()
        val userId = user?.userId ?: "local_user"
        try {
            val remoteList = api.getUserAttendance(userId)
            remoteList.forEach { remote ->
                val status = remote.status?.let { s ->
                    mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus.entries.find {
                        it.apiValue.equals(s, ignoreCase = true)
                    }
                }
                val attendance = Attendance(
                    userId = remote.userId,
                    shiftId = remote.shiftId,
                    attendanceDate = remote.attendanceDate,
                    uuid = remote.uuid,
                    checkIn = remote.checkIn,
                    status = status,
                    notes = remote.notes,
                    syncState = SyncState.Synced,
                    capturedBy = remote.registeredBy,
                )
                dao.upsert(attendance.toEntity())
            }
        } catch (ignored: IOException) {
            // Sin conexion -> usar cache local de Room
        } catch (ignored: HttpException) {
            // Error de servidor -> usar cache local de Room
        }
        return dao.getForUser(userId).map { it.toModel() }
    }

    // Obtiene todos los registros de asistencia almacenados localmente.
    suspend fun getAllAttendanceRecords(): List<Attendance> {
        return dao.getAll().map { it.toModel() }
    }

    // Reintenta los registros Pending guardados en el telefono. Aqui un 409 cuenta como Synced:
    // lo mas probable es que el servidor ya lo tenga de un intento cuya respuesta se perdio.
    suspend fun syncPending() {
        dao.pending().forEach { dao.upsert(sync(it.toModel()).toEntity()) }
    }

    // Synced = el servidor lo guardo (o ya tenia ese uuid: 409, solo si conflictMeansSynced)
    // Pending = no hubo internet, se reintenta despues
    // Failed = el servidor lo rechazo
    // El backend responde 409 tanto por uuid repetido como por turno+fecha ya ocupados;
    // clockIn() pide conflictMeansSynced = false porque ahi un 409 significa que ya hay entrada hoy.
    suspend fun sync(attendance: Attendance, conflictMeansSynced: Boolean = true): Attendance {
        val body = AttendanceRequestDto(
            userId = attendance.userId,
            shiftId = attendance.shiftId,
            attendanceDate = attendance.attendanceDate,
            checkIn = attendance.checkIn,
            status = attendance.status?.apiValue,
            notes = attendance.notes,
            uuid = attendance.uuid,
            capturedBy = attendance.capturedBy,
        )
        return try {
            val response = api.createAttendance(body)
            when {
                response.isSuccessful || conflictMeansSynced && response.code() == HTTP_CONFLICT ->
                    attendance.copy(syncState = SyncState.Synced)
                // Token vencido o sin sesion: no es culpa del registro, se reintenta despues
                response.code() == HTTP_UNAUTHORIZED -> attendance.copy(syncState = SyncState.Pending)
                else -> attendance.copy(syncState = SyncState.Failed)
            }
        } catch (ignored: IOException) {
            attendance.copy(syncState = SyncState.Pending)
        }
    }

    private suspend fun firstShiftId(userId: String, cachedShiftId: String?): String = try {
        val remoteShift = api.getUserShifts(userId).firstOrNull()?.shiftId
        if (remoteShift != null) {
            UserPreferencesRepository.saveShiftId(remoteShift)
            remoteShift
        } else {
            cachedShiftId ?: dao.lastShiftId(userId) ?: "local_shift"
        }
    } catch (ignored: IOException) {
        cachedShiftId ?: dao.lastShiftId(userId) ?: "local_shift"
    } catch (ignored: HttpException) {
        cachedShiftId ?: dao.lastShiftId(userId) ?: "local_shift"
    }
}
