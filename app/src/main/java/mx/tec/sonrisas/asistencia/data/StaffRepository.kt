package mx.tec.sonrisas.asistencia.data

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.AttendanceUpdateDto
import mx.tec.sonrisas.asistencia.data.remote.InvitationRequestDto
import mx.tec.sonrisas.asistencia.data.remote.PersonnelHistoryRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.ShiftRequestDto
import mx.tec.sonrisas.asistencia.data.remote.StaffDto
import mx.tec.sonrisas.asistencia.data.remote.TransferRequestDto
import mx.tec.sonrisas.asistencia.data.remote.UserProfileUpdateDto

data class StaffPositionOption(val id: String, val description: String)

data class NewStaffOptions(
    val daycareId: String,
    val daycareName: String,
    val staffRoleId: String,
    val positions: List<StaffPositionOption>,
)

data class StaffDirectoryEntry(
    val userId: String,
    val name: String,
    val position: String,
)

data class StaffDetails(
    val name: String,
    val role: String,
    val position: String,
    val isActive: Boolean,
    val email: String,
    val daycareName: String,
    val userId: String = "",
    val daycareId: String = "",
    val roleId: String = "",
    val positionId: String? = null,
)

data class StaffAreaOption(val id: String, val name: String)

data class StaffDaycareOption(val id: String, val name: String)

data class StaffShift(
    val id: String,
    val areaId: String,
    val entryHour: String,
    val exitHour: String,
    val workday: Int,
    val validFrom: String?,
    val validUntil: String?,
    val isActive: Boolean,
    val requestId: String?,
)

data class StaffEditOptions(
    val profile: StaffDetails,
    val positions: List<StaffPositionOption>,
    val areas: List<StaffAreaOption>,
    val shifts: List<StaffShift>,
)

data class StaffTransferOptions(
    val profile: StaffDetails,
    val daycares: List<StaffDaycareOption>,
)

data class StaffAttendanceCorrection(
    val profile: StaffDetails,
    val attendanceId: String,
    val attendanceDate: String,
    val checkIn: String?,
    val checkOut: String?,
    val status: String?,
    val notes: String?,
    val scheduledEntry: String,
    val scheduledExit: String,
)

object StaffRepository {
    private val api get() = RetrofitClient.api
    private val nonAssignablePositions = setOf("director", "encargado", "responsable", "dirección", "direccion")

    suspend fun getNewStaffOptions(): Result<NewStaffOptions> = withContext(Dispatchers.IO) {
        request {
            val currentUser = UserPreferencesRepository.currentUser()
                ?: error("No se encontró la sesión del usuario.")
            require(currentUser.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }

            val people = loadPersonnel(currentUser.daycareId)
            val roleIds = people.mapNotNull { it.person.roleId }.distinct()
            var staffRoleId: String? = null
            for (roleId in roleIds) {
                val roleDescription = AuthRepository.apiCall { api.getRole(roleId).description }
                if (roleDescription.equals("staff", ignoreCase = true)) {
                    staffRoleId = roleId
                    break
                }
            }
            val resolvedStaffRoleId = staffRoleId
                ?: error("No se encontró el rol de personal en esta estancia.")

            val positions = loadAssignablePositions()
            require(positions.isNotEmpty()) { "No hay puestos disponibles para el personal de esta estancia." }

            val daycare = AuthRepository.apiCall { api.getDaycare(currentUser.daycareId) }
            NewStaffOptions(
                daycareId = currentUser.daycareId,
                daycareName = daycare.name,
                staffRoleId = resolvedStaffRoleId,
                positions = positions,
            )
        }
    }

    suspend fun createInvitation(
        options: NewStaffOptions,
        fullName: String,
        positionId: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        request {
            val nameParts = fullName.trim().split(Regex("\\s+"), limit = 2)
            require(nameParts.size == 2 && nameParts.all(String::isNotBlank)) {
                "Escribe nombre y apellido."
            }
            require(options.positions.any { it.id == positionId }) { "Selecciona un puesto válido." }

            AuthRepository.apiCall {
                api.createInvitation(
                    InvitationRequestDto(
                        daycareId = options.daycareId,
                        roleId = options.staffRoleId,
                        positionId = positionId,
                        name = nameParts[0],
                        lastname = nameParts[1],
                        isActive = false,
                    ),
                )
            }.code
        }
    }

    suspend fun getDirectory(): Result<List<StaffDirectoryEntry>> = withContext(Dispatchers.IO) {
        request {
            val currentUser = UserPreferencesRepository.currentUser()
                ?: error("No se encontró la sesión del usuario.")
            require(currentUser.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }

            val people = loadPersonnel(currentUser.daycareId)
            val roles = mutableMapOf<String, String>()
            people.mapNotNull { it.person.roleId?.takeIf(String::isNotBlank) }
                .distinct()
                .forEach { roleId ->
                    roles[roleId] = AuthRepository.apiCall { api.getRole(roleId) }.description
                }
            val positions = mutableMapOf<String, String>()
            people.mapNotNull { it.person.positionId?.takeIf(String::isNotBlank) }
                .distinct()
                .forEach { positionId ->
                    positions[positionId] = AuthRepository.apiCall {
                        api.getPosition(positionId)
                    }.description
                }

            val excludedRoles = setOf("director", "dirección", "direccion", "encargado", "responsable")
            people.filterNot { person ->
                val role = person.person.roleId?.let(roles::get)?.trim()?.lowercase()
                val position = person.person.positionId?.let(positions::get)?.trim()?.lowercase()
                role in excludedRoles || position in setOf("director", "dirección", "direccion")
            }
                .map { person ->
                    StaffDirectoryEntry(
                        userId = person.userId,
                        name = "${person.person.name} ${person.person.lastname}".trim(),
                        position = person.person.positionId
                            ?.let(positions::get)
                            ?: "Puesto no asignado",
                    )
                }
                .sortedBy { it.name }
        }
    }

    suspend fun getDetails(userId: String): Result<StaffDetails> = withContext(Dispatchers.IO) {
        request {
            loadDetails(userId)
        }
    }

    suspend fun getEditOptions(userId: String): Result<StaffEditOptions> = withContext(Dispatchers.IO) {
        request {
            val profile = loadDetails(userId)
            val positions = loadAssignablePositions()
            val areas = AuthRepository.apiCall { api.getDaycareAreas(profile.daycareId) }
                .map { StaffAreaOption(it.areaId, it.name) }
                .sortedBy { it.name }
            val shifts = loadShifts(userId)
            require(positions.isNotEmpty()) { "No hay puestos disponibles." }
            require(areas.isNotEmpty()) { "No hay áreas disponibles para esta estancia." }
            StaffEditOptions(profile, positions, areas, shifts)
        }
    }

    suspend fun getTransferOptions(userId: String): Result<StaffTransferOptions> = withContext(Dispatchers.IO) {
        request {
            val profile = loadDetails(userId)
            val daycares = AuthRepository.apiCall { api.getDaycares() }
                .filterNot { it.daycareId == profile.daycareId }
                .map { StaffDaycareOption(it.daycareId, it.name) }
                .sortedBy { it.name }
            require(daycares.isNotEmpty()) { "No hay otras estancias disponibles para el traslado." }
            StaffTransferOptions(profile, daycares)
        }
    }

    suspend fun getAreas(daycareId: String): Result<List<StaffAreaOption>> = withContext(Dispatchers.IO) {
        request {
            require(daycareId.isNotBlank()) { "Selecciona una estancia destino." }
            AuthRepository.apiCall { api.getDaycareAreas(daycareId) }
                .map { StaffAreaOption(it.areaId, it.name) }
                .sortedBy { it.name }
        }
    }

    suspend fun saveStaffEdits(
        userId: String,
        fullName: String,
        positionId: String,
        areaId: String,
        workdays: Set<Int>,
        entryHour: String,
        exitHour: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            require(workdays.isNotEmpty()) { "Selecciona al menos un día de trabajo." }
            val nameParts = splitName(fullName)
            val person = AuthRepository.apiCall { api.getUser(userId) }
            val positions = loadAssignablePositions()
            require(positions.any { it.id == positionId }) { "Selecciona un puesto válido." }
            val areas = AuthRepository.apiCall { api.getDaycareAreas(person.daycareId) }
            require(areas.any { it.areaId == areaId }) { "Selecciona un área válida." }
            val shifts = loadShifts(userId)
            val formattedEntry = formatTime(entryHour)
            val formattedExit = formatTime(exitHour)
            require(LocalTime.parse(formattedExit).isAfter(LocalTime.parse(formattedEntry))) {
                "La hora de salida debe ser posterior a la de entrada."
            }

            AuthRepository.apiCall {
                api.updateUser(
                    userId,
                    UserProfileUpdateDto(
                        name = nameParts.first,
                        lastname = nameParts.second,
                        email = person.email,
                        positionId = positionId,
                        isActive = person.isActive,
                    ),
                )
            }

            val byDay = shifts.groupBy { it.workday }
            for (workday in 0..6) {
                val existing = byDay[workday].orEmpty()
                if (workday in workdays) {
                    val retained = existing.firstOrNull()
                    if (retained == null) {
                        AuthRepository.apiCall {
                            api.createShift(
                                ShiftRequestDto(
                                    userId = userId,
                                    areaId = areaId,
                                    entryHour = formattedEntry,
                                    exitHour = formattedExit,
                                    workday = workday,
                                    validFrom = LocalDate.now().toString(),
                                    validUntil = null,
                                    isActive = true,
                                    requestId = null,
                                ),
                            )
                        }
                    } else {
                        AuthRepository.apiCall {
                            api.updateShift(
                                retained.id,
                                retained.toRequest(
                                    userId = userId,
                                    areaId = areaId,
                                    entryHour = formattedEntry,
                                    exitHour = formattedExit,
                                    isActive = true,
                                ),
                            )
                        }
                        existing.drop(1).forEach { duplicate ->
                            AuthRepository.apiCall {
                                api.updateShift(
                                    duplicate.id,
                                    duplicate.toRequest(userId, isActive = false),
                                )
                            }
                        }
                    }
                } else {
                    existing.forEach { shift ->
                        AuthRepository.apiCall {
                            api.updateShift(shift.id, shift.toRequest(userId, isActive = false))
                        }
                    }
                }
            }

            AuthRepository.apiCall {
                api.createPersonnelHistory(
                    PersonnelHistoryRequestDto(
                        userId = userId,
                        action = "Actualización de personal",
                        actionDate = LocalDate.now().toString(),
                        notes = "Se actualizaron puesto, área y horario.",
                    ),
                )
            }
            Unit
        }
    }

    suspend fun transferStaff(
        userId: String,
        destinationDaycareId: String,
        areaId: String,
        effectiveDate: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            val date = LocalDate.parse(effectiveDate)
            require(date == LocalDate.now()) {
                "El traslado se aplica al confirmar; selecciona la fecha de hoy."
            }
            val transfer = AuthRepository.apiCall {
                api.transferPersonnel(
                    TransferRequestDto(
                        userId = userId,
                        destinationDaycareId = destinationDaycareId,
                        destinationAreaId = areaId,
                    ),
                )
            }
            require(transfer.userId == userId && transfer.daycareId == destinationDaycareId) {
                "El backend devolvió un resultado de traslado inesperado."
            }
            Unit
        }
    }

    suspend fun getAttendanceCorrection(userId: String): Result<StaffAttendanceCorrection> =
        withContext(Dispatchers.IO) {
            request {
                val profile = loadDetails(userId)
                val attendanceId = AuthRepository.apiCall { api.getUserAttendance(userId) }
                    .firstOrNull()?.attendanceId
                    ?: error("No hay registros de asistencia para corregir.")
                val attendance = AuthRepository.apiCall { api.getAttendance(attendanceId) }
                val shift = AuthRepository.apiCall { api.getShift(attendance.shiftId) }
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
        }

    suspend fun correctAttendance(
        correction: StaffAttendanceCorrection,
        checkIn: String,
        checkOut: String,
        reason: String,
        note: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            require(reason.isNotBlank()) { "Selecciona el motivo de la corrección." }
            val notes = listOf(reason, note.takeUnless { it == "Sin nota" || it.isBlank() })
                .filterNotNull()
                .joinToString(" · ")
            AuthRepository.apiCall {
                api.updateAttendance(
                    correction.attendanceId,
                    AttendanceUpdateDto(
                        checkIn = toTimestamp(correction.attendanceDate, checkIn),
                        checkOut = checkOut.takeIf(String::isNotBlank)
                            ?.let { toTimestamp(correction.attendanceDate, it) },
                        status = correction.status ?: "Attended",
                        notes = notes,
                    ),
                )
            }
            AuthRepository.apiCall {
                api.createPersonnelHistory(
                    PersonnelHistoryRequestDto(
                        userId = correction.profile.userId,
                        action = "Corrección de asistencia",
                        actionDate = LocalDate.now().toString(),
                        notes = "Motivo: $notes. Fecha de asistencia: ${correction.attendanceDate}.",
                    ),
                )
            }
            Unit
        }
    }

    suspend fun deactivateStaff(userId: String, reason: String, lastDay: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            request {
                require(reason.isNotBlank()) { "Selecciona un motivo para la baja." }
                val date = LocalDate.parse(lastDay)
                require(!date.isAfter(LocalDate.now())) {
                    "La fecha del último día no puede estar en el futuro."
                }
                val person = AuthRepository.apiCall { api.getUser(userId) }
                AuthRepository.apiCall {
                    api.updateUser(
                        userId,
                        UserProfileUpdateDto(
                            name = person.name,
                            lastname = person.lastname,
                            email = person.email,
                            positionId = person.positionId,
                            isActive = false,
                        ),
                    )
                }
                AuthRepository.apiCall {
                    api.createPersonnelHistory(
                        PersonnelHistoryRequestDto(
                            userId = userId,
                            action = "Baja",
                            actionDate = date.toString(),
                            notes = reason,
                        ),
                    )
                }
                Unit
            }
        }

    private suspend fun loadPersonnel(daycareId: String): List<StaffRecord> {
        val ids = AuthRepository.apiCall { api.getDaycarePersonnel(daycareId) }
        val people = mutableListOf<StaffRecord>()
        for (person in ids) {
            val details = AuthRepository.apiCall { api.getUser(person.userId) }
            people += StaffRecord(person.userId, details)
        }
        return people
    }

    private suspend fun loadAssignablePositions(): List<StaffPositionOption> =
        AuthRepository.apiCall { api.getPositions() }
            .filterNot { it.description.trim().lowercase(Locale.ROOT) in nonAssignablePositions }
            .map { StaffPositionOption(it.positionId, it.description) }
            .sortedBy { it.description }

    private suspend fun loadDetails(userId: String): StaffDetails {
        require(userId.isNotBlank()) { "No se recibió el identificador del personal." }
        val person = AuthRepository.apiCall { api.getUser(userId) }
        val role = person.roleId?.let {
            AuthRepository.apiCall { api.getRole(it).description }
        } ?: "Rol no asignado"
        val position = person.positionId?.let {
            AuthRepository.apiCall { api.getPosition(it).description }
        } ?: "Puesto no asignado"
        val daycare = AuthRepository.apiCall { api.getDaycare(person.daycareId) }

        return StaffDetails(
            name = "${person.name} ${person.lastname}".trim(),
            role = role,
            position = position,
            isActive = person.isActive,
            email = person.email,
            daycareName = daycare.name,
            userId = userId,
            daycareId = person.daycareId,
            roleId = person.roleId.orEmpty(),
            positionId = person.positionId,
        )
    }

    private suspend fun loadShifts(userId: String): List<StaffShift> {
        val ids = AuthRepository.apiCall { api.getUserShifts(userId) }
        return ids.map { id ->
            val shift = AuthRepository.apiCall { api.getShift(id.shiftId) }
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
    }

    private fun StaffShift.toRequest(
        userId: String,
        areaId: String = this.areaId,
        entryHour: String = this.entryHour,
        exitHour: String = this.exitHour,
        isActive: Boolean = this.isActive,
        validFrom: String? = this.validFrom,
        validUntil: String? = this.validUntil,
    ) = ShiftRequestDto(
        userId = userId,
        areaId = areaId,
        entryHour = entryHour,
        exitHour = exitHour,
        workday = workday,
        validFrom = validFrom,
        validUntil = validUntil,
        isActive = isActive,
        requestId = requestId,
    )

    private fun splitName(fullName: String): Pair<String, String> {
        val parts = fullName.trim().split(Regex("\\s+"), limit = 2)
        require(parts.size == 2 && parts.all(String::isNotBlank)) { "Escribe nombre y apellido." }
        return parts[0] to parts[1]
    }

    private fun formatTime(value: String): String {
        val time = parseTime(value)
        return "%02d:%02d:00".format(time.hour, time.minute)
    }

    private fun toTimestamp(date: String, time: String): String {
        val parsed = parseTime(time)
        return "${LocalDate.parse(date)}T${"%02d:%02d:00".format(parsed.hour, parsed.minute)}-06:00"
    }

    private fun parseTime(value: String): LocalTime {
        val parts = value.trim().split(":")
        require(parts.size >= 2) { "Escribe una hora válida." }
        val hour = parts[0].toIntOrNull() ?: error("Escribe una hora válida.")
        val minute = parts[1].toIntOrNull() ?: error("Escribe una hora válida.")
        return LocalTime.of(hour, minute)
    }

    private suspend fun <T> request(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: java.io.IOException) {
        Result.failure(e)
    } catch (e: retrofit2.HttpException) {
        Result.failure(e)
    } catch (e: AuthException) {
        Result.failure(e)
    } catch (e: DateTimeException) {
        Result.failure(e)
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    } catch (e: IllegalStateException) {
        Result.failure(e)
    }

    private data class StaffRecord(val userId: String, val person: StaffDto)
}
