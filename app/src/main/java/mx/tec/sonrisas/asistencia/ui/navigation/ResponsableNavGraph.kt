@file:Suppress("TooManyFunctions") // un Destination/composable por pantalla de Responsable.

package mx.tec.sonrisas.asistencia.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.AuthRepository
import mx.tec.sonrisas.asistencia.data.ManagerRequestRecord
import mx.tec.sonrisas.asistencia.data.StaffAttendanceCorrection
import mx.tec.sonrisas.asistencia.data.StaffEditOptions
import mx.tec.sonrisas.asistencia.data.StaffRepository
import mx.tec.sonrisas.asistencia.data.StaffTransferOptions
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDatePickerDialog
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTimePickerDialog
import mx.tec.sonrisas.asistencia.ui.components.WeekDay
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.LocationUnderReviewScreen
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.AccountDetail
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.UserProfileScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.AssignShiftScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.CorrectRecordScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.DeactivateStaffScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.InviteCodeScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ManagerRequest
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ManagerRequestStatus
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ManagerRequestsListScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.NewStaffScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.RegisterStaffScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.RequestReviewScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ResponsableProfile
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ResponsableProfileScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.StaffMember
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.TransferStaffScreen

internal object ManagementRoutes {
    const val TODAY_LIST = "responsable/lista-hoy"
    const val NEW_AREA = "responsable/nueva-area"
    const val INCIDENCE_LIST = "responsable/incidencias"
    const val PERSON_ID_ARG = "personId"
    const val REGISTER_INCIDENCE = "responsable/incidencias/{personId}"
    const val STAFF_ACTION_ID_ARG = "staffId"
    const val CORRECT_RECORD = "responsable/corregir-registro/{$STAFF_ACTION_ID_ARG}"
    const val ASSIGN_SHIFT = "responsable/asignar-turno/{$STAFF_ACTION_ID_ARG}"
    const val NEW_STAFF = "responsable/alta-persona"
    const val INVITE_CODE = "responsable/codigo-invitacion"
    const val INVITE_NAME_ARG = "nombre"
    const val INVITE_DETAIL_ARG = "detalle"
    const val INVITE_CODE_ARG = "codigo"
    const val NEW_STAFF_INVITE =
        "responsable/alta-persona/codigo?nombre={nombre}&detalle={detalle}&codigo={codigo}"
    const val DEACTIVATE = "responsable/dar-de-baja/{$STAFF_ACTION_ID_ARG}"
    const val TRANSFER_STAFF = "responsable/trasladar/{$STAFF_ACTION_ID_ARG}"
    const val REQUESTS_LIST = "responsable/solicitudes"
    const val REQUEST_ID_ARG = "requestId"
    const val REQUEST_REVIEW = "responsable/solicitudes/{requestId}"
    const val LOCATION_REVIEW = "responsable/ubicacion-revision"

    fun registerIncidence(personId: String) = "responsable/incidencias/${Uri.encode(personId)}"

    fun correctRecord(staffId: String) = "responsable/corregir-registro/${Uri.encode(staffId)}"
    fun assignShift(staffId: String) = "responsable/asignar-turno/${Uri.encode(staffId)}"
    fun deactivate(staffId: String) = "responsable/dar-de-baja/${Uri.encode(staffId)}"
    fun transferStaff(staffId: String) = "responsable/trasladar/${Uri.encode(staffId)}"

    fun newStaffInvite(name: String, detail: String, code: String) =
        "responsable/alta-persona/codigo?nombre=${Uri.encode(name)}" +
            "&detalle=${Uri.encode(detail)}&codigo=${Uri.encode(code)}"

    fun requestReview(requestId: String) = "responsable/solicitudes/${Uri.encode(requestId)}"
}

private const val REQUESTS_REFRESH_KEY = "refresh_requests"

// Pestaña Perfil del rol Empleado.
@Composable
internal fun EmployeeProfileDestination(navController: NavHostController) {
    val scope = rememberCoroutineScope()
    val sessionUser = rememberSessionUser()
    UserProfileScreen(
        fullName = sessionUser.displayName(),
        roleSummary = MockData.SHIFT_ROLE,
        details = listOf(
            AccountDetail(label = "Correo", value = sessionUser?.email.orEmpty()),
            AccountDetail(label = "Horario", value = MockData.SHIFT_SCHEDULE),
        ),
        locationUsageText = "Solo al registrar",
        onLogoutClick = {
            scope.launch {
                AuthRepository.logout()
                navController.signOut()
            }
        },
    )
}

// Pestaña Perfil del rol Responsable.
@Composable
internal fun ManagerProfileDestination(navController: NavHostController) {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<ResponsableProfile?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(retryKey) {
        isLoading = true
        errorMessage = null
        StaffRepository.getManagerProfile()
            .onSuccess {
                profile = ResponsableProfile(it.fullName, it.email, it.daycareName, it.staffCount)
            }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar el perfil." }
        isLoading = false
    }

    ResponsableProfileScreen(
        profile = profile,
        isLoading = isLoading,
        errorMessage = errorMessage,
        onRetry = { retryKey++ },
        onLogoutClick = {
            scope.launch {
                AuthRepository.logout()
                navController.signOut()
            }
        },
    )
}

// Vuelve al login y cierra la sesión (misma salida que usa Dirección).
private fun NavHostController.signOut() {
    navigate(SonrisasRoutes.ACCESS_GRAPH) {
        popUpTo(SonrisasRoutes.MAIN_GRAPH) { inclusive = true }
    }
}

// Revisar una solicitud: aprobar o rechazar avisa con un toast y regresa a la lista.
@Composable
private fun RequestReviewDestination(
    requestId: String,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var response by rememberSaveable { mutableStateOf("") }
    var request by remember(requestId) { mutableStateOf<ManagerRequest?>(null) }
    var isLoading by remember(requestId) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable(requestId) { mutableIntStateOf(0) }
    val showApproved = rememberSonrisasToast("Solicitud aprobada")
    val showRejected = rememberSonrisasToast("Solicitud rechazada")

    LaunchedEffect(requestId, retryKey) {
        isLoading = true
        errorMessage = null
        StaffRepository.getManagerRequest(requestId)
            .onSuccess { request = it.toUiRequest() }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar la solicitud." }
        isLoading = false
    }

    fun resolve(status: String) {
        val selected = request ?: return
        scope.launch {
            isSaving = true
            errorMessage = null
            val responseNote = response.trim()
            val notes = when {
                responseNote.isEmpty() -> selected.reason
                selected.reason.isEmpty() -> "Respuesta responsable: $responseNote"
                else -> "${selected.reason}\nRespuesta responsable: $responseNote"
            }
            StaffRepository.resolveRequest(selected.id, status, notes)
                .onSuccess {
                    if (status == "Approved") showApproved() else showRejected()
                    onBack()
                }
                .onFailure { errorMessage = it.message ?: "No se pudo resolver la solicitud." }
            isSaving = false
        }
    }

    RequestReviewScreen(
        personName = request?.personName.orEmpty(),
        roleLabel = request?.roleLabel.orEmpty(),
        requestType = request?.requestType.orEmpty(),
        whenLabel = request?.whenLabel.orEmpty(),
        reason = request?.reason?.ifBlank { "Sin motivo especificado." }.orEmpty(),
        response = response,
        onResponseChange = { value ->
            val reasonLength = request?.reason?.length ?: 0
            val responsePrefixLength = if (reasonLength == 0) {
                "Respuesta responsable: ".length
            } else {
                "\nRespuesta responsable: ".length
            }
            response = value.take((1000 - reasonLength - responsePrefixLength).coerceAtLeast(0))
        },
        onApproveClick = { resolve("Approved") },
        onRejectClick = { resolve("Rejected") },
        status = request?.status ?: ManagerRequestStatus.Pending,
        isLoading = isLoading,
        isSaving = isSaving,
        canResolve = request?.status == ManagerRequestStatus.Pending,
        errorMessage = errorMessage,
        onRetry = { retryKey++ },
        onBackClick = onBack,
    )
}

// Registrar entrada de varias personas a la vez: candidatos = personal con turno hoy
// (mismo origen que Incidencia), filtrados a quienes aun no tienen registro de entrada.
@Composable
internal fun RegisterStaffDestination(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Entradas registradas")
    val showError = rememberSonrisasToast("No se pudieron registrar algunas entradas")
    var staff by remember { mutableStateOf<List<StaffMember>>(emptyList()) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        StaffRepository.getIncidenceCandidates().onSuccess { records ->
            staff = records
                .filter { it.arrivalTime == null }
                .map { StaffMember(id = it.userId, name = it.name, role = "", room = it.detail) }
        }
    }

    RegisterStaffScreen(
        staff = staff,
        initialSelectedIds = staff.map { it.id }.toSet(),
        onBack = onBack,
        onRegisterEntry = { selectedIds ->
            if (!isSaving) {
                isSaving = true
                scope.launch {
                    val failed = selectedIds.count { id -> StaffRepository.registerAttendance(id).isFailure }
                    isSaving = false
                    if (failed == 0) showSaved() else showError()
                    onBack()
                }
            }
        },
    )
}

internal fun NavGraphBuilder.responsableRoutes(navController: NavHostController) {
    val back: () -> Unit = { navController.popBackStack() }

    pushComposable(ManagementRoutes.TODAY_LIST) {
        TodayListDestination(onBack = back)
    }

    incidenceRoutes(navController)
    areaRoutes(navController)

    pushComposable(
        route = ManagementRoutes.CORRECT_RECORD,
        arguments = staffActionArguments(),
    ) { entry ->
        CorrectRecordDestination(
            staffId = entry.arguments?.getString(ManagementRoutes.STAFF_ACTION_ID_ARG).orEmpty(),
            onBack = back,
        )
    }

    pushComposable(
        route = ManagementRoutes.ASSIGN_SHIFT,
        arguments = staffActionArguments(),
    ) { entry ->
        AssignShiftDestination(
            staffId = entry.arguments?.getString(ManagementRoutes.STAFF_ACTION_ID_ARG).orEmpty(),
            onBack = back,
        )
    }

    pushComposable(ManagementRoutes.NEW_STAFF) { entry ->
        NewStaffScreen(
            onBack = back,
            onSaveClick = { name, detail, code ->
                entry.ifResumed {
                    navController.navigate(ManagementRoutes.newStaffInvite(name, detail, code))
                }
            },
        )
    }

    pushComposable(
        route = ManagementRoutes.NEW_STAFF_INVITE,
        arguments = listOf(
            navArgument(ManagementRoutes.INVITE_NAME_ARG) {
                type = NavType.StringType
                defaultValue = ""
            },
            navArgument(ManagementRoutes.INVITE_DETAIL_ARG) {
                type = NavType.StringType
                defaultValue = ""
            },
            navArgument(ManagementRoutes.INVITE_CODE_ARG) {
                type = NavType.StringType
                defaultValue = ""
            },
        ),
    ) { entry ->
        InviteCodeScreen(
            recipientName = entry.arguments?.getString(ManagementRoutes.INVITE_NAME_ARG).orEmpty(),
            recipientDetail = entry.arguments?.getString(ManagementRoutes.INVITE_DETAIL_ARG).orEmpty(),
            code = entry.arguments?.getString(ManagementRoutes.INVITE_CODE_ARG).orEmpty(),
            validity = "Un solo uso · vence en 3 días",
            // Ya se guardó: regresa a la lista de personal, no al formulario.
            onBack = {
                entry.ifResumed { navController.popBackStack(SonrisasTab.Personal.route, inclusive = false) }
            },
        )
    }
    pushComposable(ManagementRoutes.INVITE_CODE) { InviteCodeScreen(onBack = back) }
    pushComposable(
        route = ManagementRoutes.DEACTIVATE,
        arguments = staffActionArguments(),
    ) { entry ->
        DeactivateStaffDestination(
            staffId = entry.arguments?.getString(ManagementRoutes.STAFF_ACTION_ID_ARG).orEmpty(),
            onBack = back,
        )
    }
    pushComposable(
        route = ManagementRoutes.TRANSFER_STAFF,
        arguments = staffActionArguments(),
    ) { entry ->
        TransferStaffDestination(
            staffId = entry.arguments?.getString(ManagementRoutes.STAFF_ACTION_ID_ARG).orEmpty(),
            onBack = back,
        )
    }

    requestsRoutes(navController)

    pushComposable(ManagementRoutes.LOCATION_REVIEW) {
        LocationUnderReviewScreen(recordedTime = "7:51", onBackToHomeClick = back)
    }
}

// Lista de solicitudes y revisión de una solicitud.
private fun NavGraphBuilder.requestsRoutes(navController: NavHostController) {
    val back: () -> Unit = { navController.popBackStack() }

    pushComposable(ManagementRoutes.REQUESTS_LIST) { entry ->
        val shouldRefresh by entry.savedStateHandle
            .getStateFlow(REQUESTS_REFRESH_KEY, false)
            .collectAsState()
        var requests by remember { mutableStateOf(emptyList<ManagerRequest>()) }
        var isLoading by remember { mutableStateOf(true) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var retryKey by rememberSaveable { mutableIntStateOf(0) }

        LaunchedEffect(shouldRefresh) {
            if (shouldRefresh) {
                entry.savedStateHandle[REQUESTS_REFRESH_KEY] = false
                retryKey++
            }
        }

        LaunchedEffect(retryKey) {
            isLoading = true
            errorMessage = null
            StaffRepository.getManagerRequests()
                .onSuccess { requests = it.map(ManagerRequestRecord::toUiRequest) }
                .onFailure { errorMessage = it.message ?: "No se pudieron cargar las solicitudes." }
            isLoading = false
        }

        ManagerRequestsListScreen(
            requests = requests,
            onBack = back,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onRetry = { retryKey++ },
            onRequestClick = { id ->
                entry.ifResumed { navController.navigate(ManagementRoutes.requestReview(id)) }
            },
        )
    }

    pushComposable(
        route = ManagementRoutes.REQUEST_REVIEW,
        arguments = listOf(navArgument(ManagementRoutes.REQUEST_ID_ARG) { type = NavType.StringType }),
    ) { entry ->
        val requestId = entry.arguments?.getString(ManagementRoutes.REQUEST_ID_ARG)
        if (requestId.isNullOrBlank()) {
            LaunchedEffect(Unit) { navController.popBackStack() }
        } else {
            RequestReviewDestination(
                requestId = requestId,
                onBack = {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(REQUESTS_REFRESH_KEY, true)
                    entry.ifResumed { navController.popBackStack() }
                },
            )
        }
    }
}

private fun ManagerRequestRecord.toUiRequest(): ManagerRequest {
    val status = when (this.status.lowercase(Locale.ROOT)) {
        "pending" -> ManagerRequestStatus.Pending
        "approved" -> ManagerRequestStatus.Approved
        "rejected" -> ManagerRequestStatus.Rejected
        else -> error("Estado de solicitud desconocido: ${this.status}")
    }
    val type = when (this.type) {
        "Vacation" -> "Vacaciones"
        "Sick Leave" -> "Permiso por enfermedad"
        "Personal Leave" -> "Permiso personal"
        else -> this.type
    }
    val requestDate = LocalDate.parse(this.requestDate.substringBefore('T'))
        .format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("es-MX")))
    return ManagerRequest(
        id = id,
        personName = personName,
        roleLabel = roleLabel,
        requestType = type,
        whenLabel = requestDate,
        reason = notes,
        status = status,
    )
}

private fun staffActionArguments() = listOf(
    navArgument(ManagementRoutes.STAFF_ACTION_ID_ARG) { type = NavType.StringType },
)

private enum class ShiftTimeField(val title: String) {
    Entry("Hora de entrada"),
    Exit("Hora de salida"),
}

@Suppress("CyclomaticComplexMethod")
@Composable
private fun AssignShiftDestination(staffId: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Cambios guardados")
    var options by remember(staffId) { mutableStateOf<StaffEditOptions?>(null) }
    var isLoading by remember(staffId) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable(staffId) { mutableIntStateOf(0) }
    var staffName by rememberSaveable(staffId) { mutableStateOf("") }
    var positionId by rememberSaveable(staffId) { mutableStateOf<String?>(null) }
    var areaId by rememberSaveable(staffId) { mutableStateOf<String?>(null) }
    var entryTime by rememberSaveable(staffId) { mutableStateOf("08:00") }
    var exitTime by rememberSaveable(staffId) { mutableStateOf("16:00") }
    var days by remember(staffId) { mutableStateOf(emptySet<WeekDay>()) }
    var picking by rememberSaveable(staffId) { mutableStateOf<ShiftTimeField?>(null) }

    LaunchedEffect(staffId, retryKey) {
        isLoading = true
        errorMessage = null
        options = null
        StaffRepository.getEditOptions(staffId)
            .onSuccess { loaded ->
                options = loaded
                staffName = loaded.profile.name
                positionId = loaded.profile.positionId
                    ?: loaded.positions.firstOrNull()?.id
                areaId = loaded.shifts.firstOrNull()?.areaId
                    ?: loaded.areas.firstOrNull()?.id
                days = loaded.shifts.mapNotNull { it.workday.toWeekDay() }.toSet()
                loaded.shifts.firstOrNull()?.let { shift ->
                    entryTime = shift.entryHour.toUiTime("08:00")
                    exitTime = shift.exitHour.toUiTime("16:00")
                }
            }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar el horario." }
        isLoading = false
    }

    val loadedOptions = options
    val selectedPosition = loadedOptions?.positions?.firstOrNull { it.id == positionId }
    val selectedArea = loadedOptions?.areas?.firstOrNull { it.id == areaId }
    val timeError = if (timeToMinutes(exitTime) <= timeToMinutes(entryTime)) {
        "La hora de salida debe ser posterior a la de entrada."
    } else {
        null
    }

    AssignShiftScreen(
        staffName = staffName,
        onStaffNameChange = { staffName = it },
        roleName = selectedPosition?.description.orEmpty(),
        roleOptions = loadedOptions?.positions?.map { it.description }.orEmpty(),
        onRoleSelected = { value ->
            positionId = loadedOptions?.positions?.firstOrNull { it.description == value }?.id
        },
        selectedDays = days,
        onDayToggle = { day -> days = if (day in days) days - day else days + day },
        entryTime = entryTime,
        exitTime = exitTime,
        areaName = selectedArea?.name.orEmpty(),
        areaOptions = loadedOptions?.areas?.map { it.name }.orEmpty(),
        onAreaSelected = { value ->
            areaId = loadedOptions?.areas?.firstOrNull { it.name == value }?.id
        },
        timeError = timeError,
        onEntryTimeClick = { picking = ShiftTimeField.Entry },
        onExitTimeClick = { picking = ShiftTimeField.Exit },
        onBackClick = onBack,
        isLoading = isLoading,
        isSaving = isSaving,
        errorMessage = errorMessage,
        canSave = loadedOptions != null,
        onRetry = {
            if (loadedOptions == null) retryKey++ else errorMessage = null
        },
        onSaveClick = {
            val selectedPositionId = positionId
            val selectedAreaId = areaId
            if (loadedOptions != null && selectedPositionId != null && selectedAreaId != null) {
                scope.launch {
                    isSaving = true
                    errorMessage = null
                    StaffRepository.saveStaffEdits(
                        userId = staffId,
                        fullName = staffName,
                        positionId = selectedPositionId,
                        areaId = selectedAreaId,
                        workdays = days.mapNotNull { it.toDatabaseDay() }.toSet(),
                        entryHour = entryTime,
                        exitHour = exitTime,
                    )
                        .onSuccess {
                            showSaved()
                            onBack()
                        }
                        .onFailure { errorMessage = it.message ?: "No se pudieron guardar los cambios." }
                    isSaving = false
                }
            }
        },
    )

    picking?.let { field ->
        val minutes = timeToMinutes(if (field == ShiftTimeField.Entry) entryTime else exitTime)
        SonrisasTimePickerDialog(
            title = field.title,
            initialHour = minutes / MINUTES_PER_HOUR,
            initialMinute = minutes % MINUTES_PER_HOUR,
            onDismiss = { picking = null },
            onConfirm = { hour, minute ->
                val time = formatTime(hour, minute)
                if (field == ShiftTimeField.Entry) entryTime = time else exitTime = time
                picking = null
            },
        )
    }
}

@Composable
private fun TransferStaffDestination(staffId: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Traslado guardado")
    var options by remember(staffId) { mutableStateOf<StaffTransferOptions?>(null) }
    var areas by remember(staffId) { mutableStateOf(emptyList<mx.tec.sonrisas.asistencia.data.StaffAreaOption>()) }
    var isLoading by remember(staffId) { mutableStateOf(true) }
    var isLoadingAreas by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable(staffId) { mutableIntStateOf(0) }
    var destinationId by rememberSaveable(staffId) { mutableStateOf<String?>(null) }
    var areaId by rememberSaveable(staffId) { mutableStateOf<String?>(null) }

    LaunchedEffect(staffId, retryKey) {
        isLoading = true
        errorMessage = null
        options = null
        areas = emptyList()
        destinationId = null
        StaffRepository.getTransferOptions(staffId)
            .onSuccess { loaded ->
                options = loaded
                destinationId = loaded.daycares.firstOrNull()?.id
            }
            .onFailure { errorMessage = it.message ?: "No se pudieron cargar las estancias." }
        isLoading = false
    }

    LaunchedEffect(destinationId, retryKey) {
        val daycareId = destinationId ?: return@LaunchedEffect
        isLoadingAreas = true
        errorMessage = null
        areas = emptyList()
        areaId = null
        StaffRepository.getAreas(daycareId)
            .onSuccess { loadedAreas ->
                areas = loadedAreas
                areaId = loadedAreas.firstOrNull()?.id
            }
            .onFailure { errorMessage = it.message ?: "No se pudieron cargar las áreas destino." }
        isLoadingAreas = false
    }

    val loadedOptions = options
    val selectedDaycare = loadedOptions?.daycares?.firstOrNull { it.id == destinationId }
    val selectedArea = areas.firstOrNull { it.id == areaId }
    TransferStaffScreen(
        personName = loadedOptions?.profile?.name.orEmpty(),
        personDetail = loadedOptions?.profile?.let { "${it.position} · ${it.daycareName}" }.orEmpty(),
        originCenter = loadedOptions?.profile?.daycareName.orEmpty(),
        destinationCenter = selectedDaycare?.selectionLabel.orEmpty(),
        daycares = loadedOptions?.daycares.orEmpty(),
        selectedDaycareId = destinationId,
        areas = areas,
        selectedAreaId = areaId,
        onDaycareSelected = { selectedId -> destinationId = selectedId },
        onAreaSelected = { selectedId -> areaId = selectedId },
        onBack = onBack,
        isLoading = isLoading || isLoadingAreas,
        isSaving = isSaving,
        errorMessage = errorMessage,
        canSave = loadedOptions != null && selectedDaycare != null && selectedArea != null,
        onRetry = { if (loadedOptions == null) retryKey++ else errorMessage = null },
        onSaveClick = {
            val daycare = selectedDaycare
            val area = selectedArea
            if (daycare != null && area != null) {
                scope.launch {
                    isSaving = true
                    errorMessage = null
                    StaffRepository.transferStaff(
                        userId = staffId,
                        destinationDaycareId = daycare.id,
                        areaId = area.id,
                    )
                        .onSuccess {
                            showSaved()
                            onBack()
                        }
                        .onFailure { errorMessage = it.message ?: "No se pudo completar el traslado." }
                    isSaving = false
                }
            }
        },
    )
}

@Composable
private fun DeactivateStaffDestination(staffId: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Personal dado de baja")
    var profile by remember(staffId) { mutableStateOf<mx.tec.sonrisas.asistencia.data.StaffDetails?>(null) }
    var isLoading by remember(staffId) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable(staffId) { mutableIntStateOf(0) }
    var lastDay by rememberSaveable(staffId) { mutableStateOf(LocalDate.now().toString()) }
    var showDatePicker by rememberSaveable(staffId) { mutableStateOf(false) }

    LaunchedEffect(staffId, retryKey) {
        isLoading = true
        errorMessage = null
        StaffRepository.getDetails(staffId)
            .onSuccess { profile = it }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar el perfil." }
        isLoading = false
    }

    DeactivateStaffScreen(
        personName = profile?.name.orEmpty(),
        personDetail = profile?.let { "${it.position} · ${it.daycareName}" }.orEmpty(),
        lastDay = lastDay.toDisplayDate(),
        onLastDayClick = { showDatePicker = true },
        onBack = onBack,
        isLoading = isLoading,
        isSaving = isSaving,
        errorMessage = errorMessage,
        canSave = profile != null,
        onRetry = { if (profile == null) retryKey++ else errorMessage = null },
        onSaveClick = { reason ->
            if (profile != null) {
                scope.launch {
                    isSaving = true
                    errorMessage = null
                    StaffRepository.deactivateStaff(staffId, reason, lastDay)
                        .onSuccess {
                            showSaved()
                            onBack()
                        }
                        .onFailure { errorMessage = it.message ?: "No se pudo dar de baja al personal." }
                    isSaving = false
                }
            }
        },
    )

    if (showDatePicker) {
        SonrisasDatePickerDialog(
            title = "Último día",
            initialDate = LocalDate.parse(lastDay),
            maximumDate = LocalDate.now(),
            onDismiss = { showDatePicker = false },
            onConfirm = {
                lastDay = it.toString()
                showDatePicker = false
            },
        )
    }
}

@Composable
private fun CorrectRecordDestination(staffId: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Corrección guardada")
    var correction by remember(staffId) { mutableStateOf<StaffAttendanceCorrection?>(null) }
    var isLoading by remember(staffId) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable(staffId) { mutableIntStateOf(0) }
    var entryTime by rememberSaveable(staffId) { mutableStateOf("") }
    var exitTime by rememberSaveable(staffId) { mutableStateOf("") }
    var reason by rememberSaveable(staffId) { mutableStateOf<String?>("Olvidó registrar") }
    var note by rememberSaveable(staffId) { mutableStateOf<String?>("Sin nota") }
    var picking by rememberSaveable(staffId) { mutableStateOf<ShiftTimeField?>(null) }

    LaunchedEffect(staffId, retryKey) {
        isLoading = true
        errorMessage = null
        correction = null
        StaffRepository.getAttendanceCorrection(staffId)
            .onSuccess { loaded ->
                correction = loaded
                entryTime = loaded.checkIn.toUiTime(loaded.scheduledEntry.toUiTime("08:00"))
                exitTime = loaded.checkOut.toUiTime(loaded.scheduledExit.toUiTime("16:00"))
            }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar la asistencia." }
        isLoading = false
    }

    val loadedCorrection = correction
    CorrectRecordScreen(
        personName = loadedCorrection?.profile?.name.orEmpty(),
        personDetail = loadedCorrection?.let {
            "${it.profile.position} · ${it.attendanceDate.toDisplayDate()}"
        }.orEmpty(),
        entryTime = entryTime,
        exitTime = exitTime,
        reasonOptions = listOf("Olvidó registrar", "Falla de GPS", "Otro"),
        selectedReason = reason,
        onReasonSelected = { reason = it },
        noteOptions = listOf("Avisó por teléfono", "Lo confirmó su responsable", "Sin nota"),
        selectedNote = note,
        onNoteSelected = { note = it },
        onEntryClick = { picking = ShiftTimeField.Entry },
        onExitClick = { picking = ShiftTimeField.Exit },
        onSaveClick = {
            val record = loadedCorrection
            val selectedReason = reason
            if (record != null && selectedReason != null) {
                scope.launch {
                    isSaving = true
                    errorMessage = null
                    StaffRepository.correctAttendance(
                        correction = record,
                        checkIn = entryTime,
                        checkOut = exitTime,
                        reason = selectedReason,
                        note = note.orEmpty(),
                    )
                        .onSuccess {
                            showSaved()
                            onBack()
                        }
                        .onFailure { errorMessage = it.message ?: "No se pudo guardar la corrección." }
                    isSaving = false
                }
            }
        },
        exitHint = if (loadedCorrection?.checkOut == null) "La salida no estaba registrada." else null,
        onBackClick = onBack,
        isLoading = isLoading,
        isSaving = isSaving,
        errorMessage = errorMessage,
        canSave = loadedCorrection != null,
        onRetry = { if (loadedCorrection == null) retryKey++ else errorMessage = null },
    )

    picking?.let { field ->
        val current = if (field == ShiftTimeField.Entry) entryTime else exitTime
        val minutes = timeToMinutes(current)
        SonrisasTimePickerDialog(
            title = field.title,
            initialHour = minutes / MINUTES_PER_HOUR,
            initialMinute = minutes % MINUTES_PER_HOUR,
            onDismiss = { picking = null },
            onConfirm = { hour, minute ->
                val time = formatTime(hour, minute)
                if (field == ShiftTimeField.Entry) entryTime = time else exitTime = time
                picking = null
            },
        )
    }
}

private fun String.toDisplayDate(): String =
    LocalDate.parse(this).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-MX")))

private fun String?.toUiTime(fallback: String): String =
    this?.substringAfter('T', this)?.take(5)?.takeIf { ':' in it } ?: fallback

private fun Int.toWeekDay(): WeekDay? = when (this) {
    0 -> WeekDay.Sunday
    1 -> WeekDay.Monday
    2 -> WeekDay.Tuesday
    3 -> WeekDay.Wednesday
    4 -> WeekDay.Thursday
    5 -> WeekDay.Friday
    6 -> WeekDay.Saturday
    else -> null
}

private fun WeekDay.toDatabaseDay(): Int? = when (this) {
    WeekDay.Sunday -> 0
    WeekDay.Monday -> 1
    WeekDay.Tuesday -> 2
    WeekDay.Wednesday -> 3
    WeekDay.Thursday -> 4
    WeekDay.Friday -> 5
    WeekDay.Saturday -> 6
}
