package mx.tec.sonrisas.asistencia.data.repository

import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import mx.tec.sonrisas.asistencia.data.local.AttendanceDao
import mx.tec.sonrisas.asistencia.data.local.AttendanceLocal
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.local.toEntity
import mx.tec.sonrisas.asistencia.data.local.toModel
import mx.tec.sonrisas.asistencia.data.model.Attendance
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.AttendanceDetail
import mx.tec.sonrisas.asistencia.data.model.DaycareAttendanceEntry
import mx.tec.sonrisas.asistencia.data.model.SyncState
import mx.tec.sonrisas.asistencia.data.remote.AttendanceDetailDto
import mx.tec.sonrisas.asistencia.data.remote.AttendanceRequestDto
import mx.tec.sonrisas.asistencia.data.remote.DaycareAttendanceDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.SonrisasApiService
import retrofit2.HttpException

private const val HTTP_CONFLICT = 409
private const val HTTP_UNAUTHORIZED = 401
private val MonterreyZone: ZoneId = ZoneId.of("America/Monterrey")

class AttendanceRepository(
    private val api: SonrisasApiService = RetrofitClient.api,
    private val dao: AttendanceDao = AttendanceLocal.dao,
) {

    // Registra la entrada de hoy del usuario con sesion. Devuelve null si no hay usuario
    // o no se pudo obtener su turno (sin turno no hay shift_id y el backend rechaza el registro).
    // No se manda status: el backend decide Late/Attended con la hora de entrada y la tolerancia.
    suspend fun clockIn(): Attendance? {
        val user = UserPreferencesRepository.currentUser()
        val shiftId = user?.let { firstShiftId(it.userId) }
        return if (user != null && shiftId != null) {
            val attendance = Attendance(
                userId = user.userId,
                shiftId = shiftId,
                attendanceDate = LocalDate.now().toString(),
                checkIn = Instant.now().toString(),
                registeredBy = user.userId,
            )
            // Se guarda primero en el telefono: si no hay internet queda Pending y se reintenta despues.
            dao.upsert(attendance.toEntity())
            sync(attendance, conflictMeansSynced = false).also { dao.upsert(it.toEntity()) }
        } else {
            null
        }
    }

    // Reintenta los registros Pending guardados en el telefono. Aqui un 409 cuenta como Synced:
    // lo mas probable es que el servidor ya lo tenga de un intento cuya respuesta se perdio.
    suspend fun syncPending() {
        dao.pending().forEach { dao.upsert(sync(it.toModel()).toEntity()) }
    }

    // Cuantos registros locales siguen sin confirmarse con el servidor (sin internet).
    suspend fun pendingCount(): Int = dao.pendingCount()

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

    // Historial del usuario con sesion en un rango de fechas (ambas inclusive).
    suspend fun myAttendance(from: LocalDate, to: LocalDate): Result<List<AttendanceDetail>> {
        val user = UserPreferencesRepository.currentUser()
            ?: return Result.failure(IllegalStateException("Sin sesion"))
        return remote {
            api.getUserAttendanceDetails(user.userId, from.toString(), to.toString()).map { it.toModel() }
        }
    }

    // Registros de la estancia del usuario con sesion en un dia (solo responsable/direccion).
    suspend fun daycareAttendance(date: LocalDate): Result<List<DaycareAttendanceEntry>> {
        val user = UserPreferencesRepository.currentUser()
            ?: return Result.failure(IllegalStateException("Sin sesion"))
        return remote {
            api.getDaycareAttendanceDetails(user.daycareId, date.toString()).map { it.toModel() }
        }
    }

    // Un error al parsear la respuesta no debe tumbar la app, por eso se captura Exception.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun <T> remote(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: IOException) {
        Result.failure(e)
    } catch (e: HttpException) {
        Result.failure(e)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun firstShiftId(userId: String): String? = try {
        api.getUserShifts(userId).firstOrNull()?.shiftId
    } catch (ignored: IOException) {
        dao.lastShiftId(userId)
    } catch (ignored: HttpException) {
        null
    }
}

private fun parseApiStatus(value: String?): AttendanceApiStatus? =
    AttendanceApiStatus.values().firstOrNull { it.apiValue == value }

// El backend manda timestamps en UTC (+00:00); en pantalla se muestran en hora de Monterrey.
private fun localTime(iso: String?): LocalTime? =
    iso?.let { OffsetDateTime.parse(it).atZoneSameInstant(MonterreyZone).toLocalTime() }

private fun AttendanceDetailDto.toModel() = AttendanceDetail(
    attendanceId = attendanceId,
    date = LocalDate.parse(attendanceDate),
    checkIn = localTime(checkIn),
    checkOut = localTime(checkOut),
    status = parseApiStatus(status),
    notes = notes,
    registeredByName = registeredByName.orEmpty(),
)

private fun DaycareAttendanceDto.toModel() = DaycareAttendanceEntry(
    attendanceId = attendanceId,
    userId = userId,
    name = name,
    lastname = lastname,
    areaName = areaName,
    checkIn = localTime(checkIn),
    status = parseApiStatus(status),
    registeredByName = registeredByName.orEmpty(),
)
