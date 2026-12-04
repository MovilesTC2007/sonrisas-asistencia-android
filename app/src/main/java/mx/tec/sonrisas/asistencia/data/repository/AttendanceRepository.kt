package mx.tec.sonrisas.asistencia.data.repository

import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import mx.tec.sonrisas.asistencia.data.local.AttendanceDao
import mx.tec.sonrisas.asistencia.data.local.AttendanceLocal
import mx.tec.sonrisas.asistencia.data.local.CheckOutEntity
import mx.tec.sonrisas.asistencia.data.local.OfflineCache
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.local.toEntity
import mx.tec.sonrisas.asistencia.data.local.toModel
import mx.tec.sonrisas.asistencia.data.model.Attendance
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.AttendanceDetail
import mx.tec.sonrisas.asistencia.data.model.DaycareAttendanceEntry
import mx.tec.sonrisas.asistencia.data.model.SyncState
import mx.tec.sonrisas.asistencia.data.model.WeekShift
import mx.tec.sonrisas.asistencia.data.remote.AttendanceDetailDto
import mx.tec.sonrisas.asistencia.data.remote.AttendanceRequestDto
import mx.tec.sonrisas.asistencia.data.remote.CheckOutRequestDto
import mx.tec.sonrisas.asistencia.data.remote.DaycareAttendanceDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.SonrisasApiService
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.data.remote.errorDetail

private const val HTTP_CONFLICT = 409
private const val HTTP_UNAUTHORIZED = 401
private const val DAYS_IN_WEEK = 7
private const val NO_SESSION = "Sin sesión"
private val MonterreyZone: ZoneId = ZoneId.of("America/Monterrey")

// Resultado de registrar entrada o salida desde el telefono del empleado.
sealed interface ClockResult {
    // El servidor lo guardo. record = como quedo el dia (hora del servidor y estado), si se pudo leer.
    data class Saved(val record: AttendanceDetail?) : ClockResult

    // Sin internet: quedo en el telefono y se envia al reconectar.
    data object Queued : ClockResult

    data class Rejected(val message: String) : ClockResult
}

// Lo que sigue en el telefono para hoy, para pintar el boton aunque el servidor no lo tenga aun.
data class PendingToday(val entry: Boolean, val checkOut: Boolean)

class AttendanceRepository(
    private val api: SonrisasApiService = RetrofitClient.api,
    private val dao: AttendanceDao = AttendanceLocal.dao,
) {

    // Entrada del usuario con sesion. No se manda turno ni estado: el backend toma el turno de hoy
    // y calcula a tiempo/retardo con las tolerancias de la estancia (RF-05, RF-06).
    suspend fun clockIn(locationReview: Boolean): ClockResult {
        val user = UserPreferencesRepository.currentUser() ?: return ClockResult.Rejected(NO_SESSION)
        val now = ZonedDateTime.now(MonterreyZone)
        // Se guarda primero con la fecha y hora del telefono: si no hay internet, esas se envian despues.
        val local = Attendance(
            userId = user.userId,
            attendanceDate = now.toLocalDate().toString(),
            checkIn = now.toOffsetDateTime().toString(),
            registeredBy = user.userId,
            locationReview = locationReview,
        )
        dao.upsert(local.toEntity())
        // Con internet va sin fecha ni hora: cuenta la del servidor (RF-03).
        val outcome = send(local.copy(attendanceDate = null, checkIn = null), conflictMeansSynced = false)
        dao.upsert(local.copy(syncState = outcome.state).toEntity())
        return when (outcome.state) {
            SyncState.Synced -> ClockResult.Saved(todayRecord(user.userId))
            SyncState.Pending -> ClockResult.Queued
            SyncState.Failed -> ClockResult.Rejected(outcome.message)
        }
    }

    // Salida del usuario con sesion. Si la entrada de hoy no se ha enviado, la salida espera en el telefono.
    suspend fun clockOut(): ClockResult {
        val user = UserPreferencesRepository.currentUser() ?: return ClockResult.Rejected(NO_SESSION)
        val now = ZonedDateTime.now(MonterreyZone)
        val today = now.toLocalDate().toString()
        val queued = CheckOutEntity(user.userId, today, now.toOffsetDateTime().toString(), SyncState.Pending.name)
        if (dao.pendingEntryCount(user.userId, today) > 0) {
            dao.upsertCheckOut(queued)
            return ClockResult.Queued
        }
        return try {
            val response = api.checkOut(CheckOutRequestDto(user.userId, attendanceDate = null, checkOut = null))
            when {
                response.isSuccessful -> ClockResult.Saved(todayRecord(user.userId))
                response.code() == HTTP_UNAUTHORIZED -> ClockResult.Queued.also { dao.upsertCheckOut(queued) }
                else -> ClockResult.Rejected(response.errorDetail() ?: "No se pudo registrar tu salida")
            }
        } catch (ignored: IOException) {
            dao.upsertCheckOut(queued)
            ClockResult.Queued
        }
    }

    // Reintenta lo que quedo en el telefono: primero entradas, luego salidas (necesitan la entrada).
    // En las entradas un 409 cuenta como Synced: lo mas probable es que el servidor ya la tenga
    // de un intento cuya respuesta se perdio.
    suspend fun syncPending() {
        dao.pending().forEach { entity ->
            dao.upsert(entity.copy(syncState = send(entity.toModel(), conflictMeansSynced = true).state.name))
        }
        dao.pendingCheckOuts()
            .filter { dao.pendingEntryCount(it.userId, it.attendanceDate) == 0 }
            .forEach { checkOut -> dao.upsertCheckOut(checkOut.copy(syncState = sendCheckOut(checkOut).name)) }
    }

    suspend fun pendingCount(): Int = dao.pendingCount()

    suspend fun pendingToday(): PendingToday {
        val user = UserPreferencesRepository.currentUser() ?: return PendingToday(entry = false, checkOut = false)
        val today = LocalDate.now(MonterreyZone).toString()
        return PendingToday(
            entry = dao.pendingEntryCount(user.userId, today) > 0,
            checkOut = dao.pendingCheckOutCount(user.userId, today) > 0,
        )
    }

    // Turnos vigentes del usuario con sesion en la semana.
    suspend fun myWeekShifts(): Result<List<WeekShift>> {
        val user = UserPreferencesRepository.currentUser()
            ?: return Result.failure(IllegalStateException(NO_SESSION))
        // Sin conexion se usa la ultima copia guardada.
        return apiRequest { api.getUserShifts(user.userId).also { OfflineCache.save(OfflineCache.Entry.Shifts, it) } }
            .recoverCatching { error -> OfflineCache.shifts() ?: throw error }
            .map { shifts ->
                shifts.map {
                    WeekShift(it.workday, LocalTime.parse(it.entryHour), LocalTime.parse(it.exitHour), it.areaName)
                }
            }
    }

    // Puesto del usuario con sesion (ej. "Maestra"); null si no tiene o no se pudo leer.
    suspend fun myPositionName(): String? {
        val positionId = UserPreferencesRepository.currentUser()?.positionId ?: return null
        return apiRequest { api.getPosition(positionId).description }.getOrNull()
    }

    // Historial del usuario con sesion en un rango de fechas (ambas inclusive).
    suspend fun myAttendance(from: LocalDate, to: LocalDate): Result<List<AttendanceDetail>> {
        val user = UserPreferencesRepository.currentUser()
            ?: return Result.failure(IllegalStateException(NO_SESSION))
        // Sin conexion se usa la ultima copia: el Inicio sabe si ya hubo entrada hoy.
        return apiRequest {
            api.getUserAttendanceDetails(user.userId, from.toString(), to.toString())
                .also { OfflineCache.save(OfflineCache.Entry.Attendance, it) }
        }
            .recoverCatching { error ->
                OfflineCache.attendance()
                    ?.filter { LocalDate.parse(it.attendanceDate) in from..to }
                    ?: throw error
            }
            .map { records -> records.map { it.toModel() } }
    }

    // Registros de la estancia del usuario con sesion en un dia (solo responsable/direccion).
    suspend fun daycareAttendance(date: LocalDate): Result<List<DaycareAttendanceEntry>> {
        val user = UserPreferencesRepository.currentUser()
            ?: return Result.failure(IllegalStateException(NO_SESSION))
        return apiRequest {
            api.getDaycareAttendanceDetails(user.daycareId, date.toString()).map { it.toModel() }
        }
    }

    // Synced = el servidor lo guardo (o ya tenia ese uuid: 409, solo si conflictMeansSynced)
    // Pending = no hubo internet o la sesion vencio, se reintenta despues
    // Failed = el servidor lo rechazo; message trae su motivo
    private suspend fun send(attendance: Attendance, conflictMeansSynced: Boolean): SendOutcome {
        val body = AttendanceRequestDto(
            userId = attendance.userId,
            shiftId = attendance.shiftId,
            attendanceDate = attendance.attendanceDate,
            checkIn = attendance.checkIn,
            status = attendance.status?.apiValue,
            notes = attendance.notes,
            uuid = attendance.uuid,
            locationReview = attendance.locationReview,
        )
        return try {
            val response = api.createAttendance(body)
            when {
                response.isSuccessful -> SendOutcome(SyncState.Synced)
                response.code() == HTTP_CONFLICT && conflictMeansSynced -> SendOutcome(SyncState.Synced)
                response.code() == HTTP_CONFLICT -> SendOutcome(
                    SyncState.Failed,
                    "Ya tienes una entrada registrada hoy",
                )
                response.code() == HTTP_UNAUTHORIZED -> SendOutcome(SyncState.Pending)
                else -> SendOutcome(SyncState.Failed, response.errorDetail() ?: "No se pudo registrar tu entrada")
            }
        } catch (ignored: IOException) {
            SendOutcome(SyncState.Pending)
        }
    }

    private suspend fun sendCheckOut(checkOut: CheckOutEntity): SyncState = try {
        val response = api.checkOut(CheckOutRequestDto(checkOut.userId, checkOut.attendanceDate, checkOut.checkOut))
        when {
            response.isSuccessful -> SyncState.Synced
            response.code() == HTTP_UNAUTHORIZED -> SyncState.Pending
            else -> SyncState.Failed
        }
    } catch (ignored: IOException) {
        SyncState.Pending
    }

    private suspend fun todayRecord(userId: String): AttendanceDetail? {
        val today = LocalDate.now(MonterreyZone).toString()
        return apiRequest { api.getUserAttendanceDetails(userId, today, today) }.getOrNull()?.firstOrNull()?.toModel()
    }
}

private data class SendOutcome(val state: SyncState, val message: String = "")

// Hoy segun el backend: 0 = domingo ... 6 = sabado.
fun todayWorkday(): Int = LocalDate.now(MonterreyZone).dayOfWeek.value % DAYS_IN_WEEK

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
    locationReview = locationReview,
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
    locationReview = locationReview,
)
