package mx.tec.sonrisas.asistencia.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale
import mx.tec.sonrisas.asistencia.data.local.CachedUser
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.StaffDto
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.ui.navigation.displayName

// Lecturas y conversiones que comparten los repositorios de la Responsable.

internal const val MAX_NOTES_LENGTH = 1000
internal val MonterreyZone: ZoneId = ZoneId.of("America/Monterrey")

private val api get() = RetrofitClient.api
private val nonAssignablePositions = setOf("director", "encargado", "responsable", "dirección", "direccion")

internal data class StaffRecord(val userId: String, val person: StaffDto)

internal fun today(): LocalDate = LocalDate.now(MonterreyZone)

// Usuario con sesion; falla si no hay sesion o si no tiene estancia.
internal suspend fun sessionUser(): CachedUser {
    val user = UserPreferencesRepository.currentUser() ?: error("No se encontró la sesión del usuario.")
    require(user.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }
    return user
}

internal suspend fun loadPersonnel(daycareId: String): List<StaffRecord> =
    apiCall { api.getDaycarePersonnel(daycareId) }.map { person ->
        StaffRecord(person.userId, apiCall { api.getUser(person.userId) })
    }

internal suspend fun loadRoleNames(): Map<String, String> =
    apiCall { api.getRoles() }.associate { it.roleId to it.description }

internal suspend fun loadPositionNames(): Map<String, String> =
    apiCall { api.getPositions() }.associate { it.positionId to it.description }

// Puestos que la Responsable puede asignar (sin los de direccion).
internal suspend fun loadAssignablePositions(): List<StaffPositionOption> =
    apiCall { api.getPositions() }
        .filterNot { it.description.trim().lowercase(Locale.ROOT) in nonAssignablePositions }
        .map { StaffPositionOption(it.positionId, it.description) }
        .sortedBy { it.description }

internal suspend fun loadDetails(userId: String): StaffDetails {
    require(userId.isNotBlank()) { "No se recibió el identificador del personal." }
    val person = apiCall { api.getUser(userId) }
    val role = person.roleId?.let { apiCall { api.getRole(it).description }.roleDisplayName() } ?: "Rol no asignado"
    val position = person.positionId?.let { apiCall { api.getPosition(it).description } } ?: "Puesto no asignado"
    val daycare = apiCall { api.getDaycare(person.daycareId) }
    return StaffDetails(
        name = "${person.name} ${person.lastname}".trim(),
        role = role,
        position = position,
        isActive = person.isActive,
        email = person.email,
        daycareName = daycare.name.displayName(),
        userId = userId,
        daycareId = person.daycareId,
        roleId = person.roleId.orEmpty(),
        positionId = person.positionId,
    )
}

internal suspend fun loadShifts(userId: String): List<StaffShift> =
    apiCall { api.getUserShifts(userId) }.map { id ->
        val shift = apiCall { api.getShift(id.shiftId) }
        StaffShift(
            id = id.shiftId,
            areaId = shift.areaId,
            entryHour = shift.entryHour,
            exitHour = shift.exitHour,
            workday = shift.workday,
            validFrom = shift.validFrom,
            validUntil = shift.validUntil,
            isActive = shift.isActive,
            requestId = shift.requestId,
        )
    }

// Roles del backend (staff, encargado, director) con el nombre que ve el usuario.
internal fun String.roleDisplayName(): String = when (trim().lowercase(Locale.ROOT)) {
    "staff" -> "Personal"
    "encargado" -> "Responsable"
    "director" -> "Dirección"
    else -> trim().replaceFirstChar { it.uppercase() }
}

// "Ana María López" -> ("Ana", "María López").
internal fun splitName(fullName: String): Pair<String, String> {
    val parts = fullName.trim().split(Regex("\\s+"), limit = 2)
    require(parts.size == 2 && parts.all(String::isNotBlank)) { "Escribe nombre y apellido." }
    return parts[0] to parts[1]
}

// "8:05" -> "08:05:00", como lo espera el backend.
internal fun formatTime(value: String): String {
    val time = parseTime(value)
    return "%02d:%02d:00".format(time.hour, time.minute)
}

// Fecha y hora de Monterrey (UTC-6 todo el año) como timestamp ISO.
internal fun toTimestamp(date: String, time: String): String = "${LocalDate.parse(date)}T${formatTime(time)}-06:00"

// "2026-12-02T19:55:00+00:00" (UTC) -> "13:55" en Monterrey; "08:00:00" (turno) -> "08:00".
internal fun String.toClockTime(): String {
    if ('T' !in this) return take(5)
    return runCatching {
        OffsetDateTime.parse(this).atZoneSameInstant(MonterreyZone).toLocalTime().toString().take(5)
    }.getOrElse { substringAfter('T').take(5) }
}

private fun parseTime(value: String): LocalTime {
    val parts = value.trim().split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull()
    val minute = parts.getOrNull(1)?.toIntOrNull()
    require(hour != null && minute != null) { "Escribe una hora válida." }
    return LocalTime.of(hour, minute)
}
