package mx.tec.sonrisas.asistencia.ui.navigation

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import mx.tec.sonrisas.asistencia.data.DaycareRepository
import mx.tec.sonrisas.asistencia.data.IncidenceCandidateRecord
import mx.tec.sonrisas.asistencia.data.ManagerHomeRepository
import mx.tec.sonrisas.asistencia.data.ManagerRequestRecord
import mx.tec.sonrisas.asistencia.data.ManagerRequestRepository
import mx.tec.sonrisas.asistencia.data.StaffAttendanceRepository
import mx.tec.sonrisas.asistencia.data.model.WeekShift
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.ui.components.DelayThresholds
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.AccountDetail
import mx.tec.sonrisas.asistencia.ui.screens.generalScreens.UserProfileScreen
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
    const val DAYCARE_SETTINGS = "responsable/estancia/tolerancias"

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

// Pestaña Perfil del rol Empleado: puesto y horario de la semana vienen de la API.
@Composable
internal fun EmployeeProfileDestination(navController: NavHostController) {
    val scope = rememberCoroutineScope()
    val sessionUser = rememberSessionUser()
    val repository = remember { AttendanceRepository() }
    var shifts by remember { mutableStateOf<List<WeekShift>?>(null) }
    var position by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        position = repository.myPositionName()
        repository.myWeekShifts().onSuccess { shifts = it }
    }
    UserProfileScreen(
        fullName = sessionUser.displayName(),
        roleSummary = roleLabel(position, shifts?.firstOrNull()?.areaName),
        details = listOf(
            AccountDetail(label = "Correo", value = sessionUser?.email.orEmpty()),
            AccountDetail(label = "Horario", value = shifts?.weekScheduleLabel() ?: "…"),
        ),
        locationUsageText = "Solo al registrar",
        onPrivacyNoticeClick = { navController.navigate(SonrisasRoutes.PRIVACY_NOTICE) },
        onLogoutClick = {
            scope.launch {
                AuthRepository.logout()
                navController.goToLogin()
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
        ManagerHomeRepository.getManagerProfile()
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
        onDaycareSettingsClick = { navController.navigate(ManagementRoutes.DAYCARE_SETTINGS) },
        onPrivacyNoticeClick = { navController.navigate(SonrisasRoutes.PRIVACY_NOTICE) },
        onLogoutClick = {
            scope.launch {
                AuthRepository.logout()
                navController.goToLogin()
            }
        },
    )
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
        ManagerRequestRepository.getManagerRequest(requestId)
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
            ManagerRequestRepository.resolveRequest(selected.id, status, notes)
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
// (mismo origen que Incidencia) que aun no tiene entrada ni falta marcada.
@Composable
internal fun RegisterStaffDestination(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Entradas registradas")
    val showError = rememberSonrisasToast("No se pudieron registrar algunas entradas")
    var candidates by remember { mutableStateOf<List<IncidenceCandidateRecord>>(emptyList()) }
    var lowDelay by remember { mutableIntStateOf(DelayThresholds.Default.lowDelay) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        DaycareRepository.currentUserDaycare().onSuccess { lowDelay = it.lowDelay }
        ManagerHomeRepository.getIncidenceCandidates().onSuccess { records ->
            candidates = records.filter { it.arrivalTime == null && !it.status.equals("Absent", ignoreCase = true) }
        }
    }
    val staff = candidates.map {
        StaffMember(id = it.userId, name = it.name, role = "Entrada ${it.assignedTime}", room = it.detail)
    }

    RegisterStaffScreen(
        staff = staff,
        initialSelectedIds = staff.map { it.id }.toSet(),
        onBack = onBack,
        onRegisterEntry = { selectedIds ->
            if (!isSaving) {
                isSaving = true
                scope.launch {
                    val failed = candidates.filter { it.userId in selectedIds }.count { person ->
                        StaffAttendanceRepository.registerAttendance(person.userId, person.assignedTime, lowDelay)
                            .isFailure
                    }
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
        // Ya se guardó: regresa a la lista de personal, no al formulario.
        val backToStaff = {
            entry.ifResumed { navController.popBackStack(SonrisasTab.Personal.route, inclusive = false) }
        }
        BackHandler(onBack = backToStaff)
        InviteCodeScreen(
            recipientName = entry.arguments?.getString(ManagementRoutes.INVITE_NAME_ARG).orEmpty(),
            recipientDetail = entry.arguments?.getString(ManagementRoutes.INVITE_DETAIL_ARG).orEmpty(),
            code = entry.arguments?.getString(ManagementRoutes.INVITE_CODE_ARG).orEmpty(),
            validity = "Un solo uso · vence en 3 días",
            onBack = backToStaff,
        )
    }
    pushComposable(
        route = ManagementRoutes.DEACTIVATE,
        arguments = staffActionArguments(),
    ) { entry ->
        DeactivateStaffDestination(
            staffId = entry.arguments?.getString(ManagementRoutes.STAFF_ACTION_ID_ARG).orEmpty(),
            onBack = back,
            // El detalle de alguien dado de baja ya no carga.
            onDeactivated = {
                entry.ifResumed { navController.popBackStack(SonrisasTab.Personal.route, inclusive = false) }
            },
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

    pushComposable(ManagementRoutes.DAYCARE_SETTINGS) { DaycareSettingsDestination(onBack = back) }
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
            ManagerRequestRepository.getManagerRequests()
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
