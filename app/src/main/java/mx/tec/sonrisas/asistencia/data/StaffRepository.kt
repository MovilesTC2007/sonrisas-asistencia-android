package mx.tec.sonrisas.asistencia.data

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.remote.AreaCreateDto
import mx.tec.sonrisas.asistencia.data.remote.AreaUpdateDto
import mx.tec.sonrisas.asistencia.data.remote.AttendanceRequestDto
import mx.tec.sonrisas.asistencia.data.remote.AttendanceUpdateDto
import mx.tec.sonrisas.asistencia.data.remote.InvitationRequestDto
import mx.tec.sonrisas.asistencia.data.remote.PersonnelHistoryRequestDto
import mx.tec.sonrisas.asistencia.data.remote.RequestResolveDto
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

data class StaffDaycareOption(
    val id: String,
    val name: String,
    val selectionLabel: String = name,
)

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

data class ManagerProfileData(
    val fullName: String,
    val email: String,
    val daycareName: String,
    val staffCount: Int,
)

data class ManagerHomeAreaCoverage(
    val areaId: String,
    val areaName: String,
    val presentCount: Int,
    val requiredCount: Int,
)

data class ManagerHomeStaffingAlert(
    val areaName: String,
    val presentCount: Int,
    val requiredCount: Int,
    val missingPersonName: String?,
)

data class ManagerHomeData(
    val managerName: String,
    val daycareName: String,
    val presentCount: Int,
    val delayedCount: Int,
    val absentCount: Int,
    val coverage: List<ManagerHomeAreaCoverage>,
    val pendingRequestsCount: Int,
    val staffingAlert: ManagerHomeStaffingAlert?,
)

// status: "Attended" | "Late" | "Absent" | "Left Early" (igual que AttendanceApiStatus) o
// null si todavia no hay registro de hoy. La pantalla traduce esto a AttendanceStatus.
data class IncidenceCandidateRecord(
    val userId: String,
    val name: String,
    val detail: String,
    val assignedTime: String,
    val arrivalTime: String?,
    val status: String?,
)

data class DaycareAreaRecord(
    val id: String,
    val name: String,
    val minimumActiveStaff: Int,
)

data class ManagerRequestRecord(
    val id: String,
    val userId: String,
    val personName: String,
    val roleLabel: String,
    val type: String,
    val status: String,
    val requestDate: String,
    val notes: String,
)

// OptionalUnit: cada `Unit` final es necesario para que `request<T>` infiera
// Result<Unit> en vez de Result<del tipo que regresa la llamada al API>; quitarlo
// rompe la compilacion (probado). LargeClass/TooManyFunctions: un metodo por
// accion de personal/turnos/areas/traslados que pide esta pantalla de Responsable.
@Suppress("OptionalUnit", "LargeClass", "TooManyFunctions", "StringLiteralDuplication")
object StaffRepository {
    private val api get() = RetrofitClient.api
    private val nonAssignablePositions = setOf("director", "encargado", "responsable", "dirección", "direccion")
    private const val HTTP_CONFLICT = 409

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

    suspend fun getManagerProfile(): Result<ManagerProfileData> = withContext(Dispatchers.IO) {
        request {
            val user = AuthRepository.apiCall { RetrofitClient.api.getCurrentUser() }
            val daycare = AuthRepository.apiCall { RetrofitClient.api.getDaycare(user.daycareId) }
            val staffCount = getDirectory().getOrThrow().size

            ManagerProfileData(
                fullName = "${user.name} ${user.lastname}".trim(),
                email = user.email,
                daycareName = daycare.name,
                staffCount = staffCount,
            )
        }
    }

    suspend fun getManagerHomeData(): Result<ManagerHomeData> = withContext(Dispatchers.IO) {
        request {
            val user = AuthRepository.apiCall { api.getCurrentUser() }
            require(user.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }

            val zoneId = ZoneId.of("America/Monterrey")
            val today = LocalDate.now(zoneId)
            val now = LocalTime.now(zoneId)
            val (daycare, staffingRows, requests) = coroutineScope {
                val daycare = async { AuthRepository.apiCall { api.getDaycare(user.daycareId) } }
                val staffing = async {
                    AuthRepository.apiCall {
                        api.getDaycareDashboard(user.daycareId, today.toString())
                    }
                }
                val requests = async { getManagerRequests().getOrThrow() }
                Triple(daycare.await(), staffing.await(), requests.await())
            }

            val scheduledRows = staffingRows.filter { !it.userId.isNullOrBlank() }
            val presentRows = scheduledRows.filter { !it.checkIn.isNullOrBlank() }
            val absentRows = scheduledRows.filter { row ->
                row.checkIn.isNullOrBlank() &&
                    (
                        row.attendanceStatus.equals("Absent", ignoreCase = true) ||
                            row.entryHour?.let { !now.isBefore(LocalTime.parse(it)) } == true
                        )
            }.distinctBy { it.userId }

            val coverage = staffingRows
                .groupBy { it.areaId }
                .values
                .map { areaRows ->
                    val area = areaRows.first()
                    ManagerHomeAreaCoverage(
                        areaId = area.areaId,
                        areaName = area.areaName,
                        presentCount = areaRows
                            .filter { !it.userId.isNullOrBlank() && !it.checkIn.isNullOrBlank() }
                            .distinctBy { it.userId }
                            .size,
                        requiredCount = area.minimumActiveStaff,
                    )
                }
                .sortedBy { it.areaName }

            val alert = coverage.firstOrNull {
                it.requiredCount > 0 && it.presentCount < it.requiredCount
            }?.let { area ->
                val absentPerson = staffingRows.firstOrNull { row ->
                    row.areaId == area.areaId &&
                        !row.userId.isNullOrBlank() &&
                        row.checkIn.isNullOrBlank() &&
                        row.entryHour?.let { !now.isBefore(LocalTime.parse(it)) } == true
                }
                ManagerHomeStaffingAlert(
                    areaName = area.areaName,
                    presentCount = area.presentCount,
                    requiredCount = area.requiredCount,
                    missingPersonName = absentPerson?.let {
                        "${it.userName.orEmpty()} ${it.userLastname.orEmpty()}".trim()
                            .takeIf(String::isNotBlank)
                    },
                )
            }

            ManagerHomeData(
                managerName = "${user.name} ${user.lastname}".trim().also {
                    require(it.isNotBlank()) { "El perfil no tiene un nombre." }
                },
                daycareName = daycare.name,
                presentCount = presentRows.distinctBy { it.userId }.size,
                delayedCount = presentRows
                    .filter { it.attendanceStatus.equals("Late", ignoreCase = true) }
                    .distinctBy { it.userId }
                    .size,
                absentCount = absentRows.size,
                coverage = coverage,
                pendingRequestsCount = requests.count {
                    it.status.equals("Pending", ignoreCase = true)
                },
                staffingAlert = alert,
            )
        }
    }

    // Candidatos para "Registrar incidencia": todo el personal con turno hoy, con su
    // estado de asistencia actual. La pantalla decide como agruparlos (sin registro,
    // con retardo, al corriente).
    suspend fun getIncidenceCandidates(): Result<List<IncidenceCandidateRecord>> = withContext(Dispatchers.IO) {
        request {
            val user = AuthRepository.apiCall { api.getCurrentUser() }
            require(user.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }

            val today = LocalDate.now(ZoneId.of("America/Monterrey"))
            AuthRepository.apiCall { api.getDaycareDashboard(user.daycareId, today.toString()) }
                .filter { !it.userId.isNullOrBlank() }
                .map { row ->
                    IncidenceCandidateRecord(
                        userId = requireNotNull(row.userId),
                        name = "${row.userName.orEmpty()} ${row.userLastname.orEmpty()}".trim(),
                        detail = row.areaName,
                        assignedTime = row.entryHour?.toClockTime() ?: "8:00",
                        arrivalTime = row.checkIn?.toClockTime(),
                        status = row.attendanceStatus,
                    )
                }
                .sortedBy { it.name }
        }
    }

    suspend fun getDaycareAreas(): Result<List<DaycareAreaRecord>> = withContext(Dispatchers.IO) {
        request {
            val currentUser = UserPreferencesRepository.currentUser()
                ?: error("No se encontró la sesión del usuario.")
            AuthRepository.apiCall { RetrofitClient.api.getDaycareAreas(currentUser.daycareId) }
                .map { area -> DaycareAreaRecord(area.areaId, area.name, area.minimumActiveStaff) }
                .sortedBy { it.name }
        }
    }

    suspend fun createArea(name: String, minimumActiveStaff: Int): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            val currentUser = UserPreferencesRepository.currentUser()
                ?: error("No se encontró la sesión del usuario.")
            AuthRepository.apiCall {
                RetrofitClient.api.createArea(
                    AreaCreateDto(
                        daycareId = currentUser.daycareId,
                        name = name.trim(),
                        minimumActiveStaff = minimumActiveStaff,
                    ),
                )
            }
            Unit
        }
    }

    suspend fun updateArea(area: DaycareAreaRecord): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            AuthRepository.apiCall {
                RetrofitClient.api.updateArea(
                    area.id,
                    AreaUpdateDto(name = area.name, minimumActiveStaff = area.minimumActiveStaff),
                )
            }
            Unit
        }
    }

    suspend fun getManagerRequests(): Result<List<ManagerRequestRecord>> = withContext(Dispatchers.IO) {
        request {
            val currentUser = UserPreferencesRepository.currentUser()
                ?: error("No se encontró la sesión del usuario.")
            val people = loadPersonnel(currentUser.daycareId)
            val roles = people.mapNotNull { it.person.roleId?.takeIf(String::isNotBlank) }
                .distinct()
                .associateWith { roleId ->
                    AuthRepository.apiCall { RetrofitClient.api.getRole(roleId) }.description
                }

            people.filter { person ->
                person.person.roleId?.let(roles::get)?.trim()?.equals("staff", ignoreCase = true) == true
            }.flatMap { person ->
                AuthRepository.apiCall { RetrofitClient.api.getUserRequests(person.userId) }
                    .map { requestId ->
                        val request = AuthRepository.apiCall {
                            RetrofitClient.api.getRequest(requestId.requestId)
                        }
                        ManagerRequestRecord(
                            id = requestId.requestId,
                            userId = person.userId,
                            personName = "${person.person.name} ${person.person.lastname}".trim(),
                            roleLabel = person.person.roleId?.let(roles::get) ?: "Personal",
                            type = request.type,
                            status = request.status,
                            requestDate = request.requestDate,
                            notes = request.notes.orEmpty(),
                        )
                    }
            }.sortedWith(
                compareBy<ManagerRequestRecord> { it.status.equals("Pending", ignoreCase = true).not() }
                    .thenByDescending { it.requestDate },
            )
        }
    }

    suspend fun getManagerRequest(requestId: String): Result<ManagerRequestRecord> = withContext(Dispatchers.IO) {
        request {
            val request = AuthRepository.apiCall { RetrofitClient.api.getRequest(requestId) }
            val person = AuthRepository.apiCall { RetrofitClient.api.getUser(request.userId) }
            val roleLabel = person.roleId?.let { roleId ->
                AuthRepository.apiCall { RetrofitClient.api.getRole(roleId) }.description
            } ?: "Personal"

            ManagerRequestRecord(
                id = requestId,
                userId = request.userId,
                personName = "${person.name} ${person.lastname}".trim(),
                roleLabel = roleLabel,
                type = request.type,
                status = request.status,
                requestDate = request.requestDate,
                notes = request.notes.orEmpty(),
            )
        }
    }

    suspend fun resolveRequest(requestId: String, status: String, notes: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            request {
                AuthRepository.apiCall {
                    RetrofitClient.api.resolveRequest(
                        requestId,
                        RequestResolveDto(status = status, notes = notes.take(1000)),
                    )
                }
                Unit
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
            val daycares = AuthRepository.apiCall { api.getDaycareOptions() }
                .filterNot { it.daycareId == profile.daycareId }
                .map { StaffDaycareOption(it.daycareId, it.name) }
                .sortedWith(compareBy<StaffDaycareOption> { it.name.lowercase(Locale.ROOT) }.thenBy { it.id })
            require(daycares.isNotEmpty()) { "No hay otras estancias disponibles para el traslado." }

            val labelsById = daycares
                .groupBy { it.name.trim().lowercase(Locale.ROOT) }
                .values
                .flatMap { sameName ->
                    if (sameName.size == 1) {
                        sameName.map { it.id to it.name }
                    } else {
                        sameName.mapIndexed { index, daycare ->
                            daycare.id to "${daycare.name} (${index + 1})"
                        }
                    }
                }
                .toMap()

            StaffTransferOptions(
                profile,
                daycares.map { it.copy(selectionLabel = labelsById.getValue(it.id)) },
            )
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

    @Suppress("LongParameterList")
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
    ): Result<Unit> = withContext(Dispatchers.IO) {
        request {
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

    // Registra la entrada de hoy de otra persona (Responsable registrando varias a la vez).
    // Un 409 significa que esa persona ya tiene entrada hoy: no es error, se ignora.
    suspend fun registerAttendance(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            val shiftId = AuthRepository.apiCall { api.getUserShifts(userId) }.firstOrNull()?.shiftId
                ?: error("Esta persona no tiene un turno asignado hoy.")
            val response = AuthRepository.apiCall {
                api.createAttendance(
                    AttendanceRequestDto(
                        userId = userId,
                        shiftId = shiftId,
                        attendanceDate = LocalDate.now().toString(),
                        checkIn = Instant.now().toString(),
                        status = null,
                        notes = null,
                        uuid = UUID.randomUUID().toString(),
                    ),
                )
            }
            if (!response.isSuccessful && response.code() != HTTP_CONFLICT) {
                error("Error del servidor (${response.code()})")
            }
            Unit
        }
    }

    // Registra una incidencia (falta, retardo o incidente de salud/conducta) como nota de
    // historial, sin tocar el registro de asistencia del dia (eso lo hace correctAttendance).
    suspend fun registerIncidence(
        userId: String,
        typeLabel: String,
        category: String?,
        reason: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        request {
            require(reason.isNotBlank()) { "Describe la incidencia." }
            AuthRepository.apiCall {
                api.createPersonnelHistory(
                    PersonnelHistoryRequestDto(
                        userId = userId,
                        action = listOfNotNull(typeLabel, category).joinToString(" · "),
                        actionDate = LocalDate.now().toString(),
                        notes = reason,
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

    // "2026-12-02T13:55:00+00:00" / "08:00:00" -> "13:55" / "08:00".
    private fun String.toClockTime(): String = substringAfter('T', this).take(5)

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

    @Suppress("LongParameterList")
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
