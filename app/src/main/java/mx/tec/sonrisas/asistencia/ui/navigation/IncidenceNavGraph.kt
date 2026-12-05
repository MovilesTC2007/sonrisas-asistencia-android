package mx.tec.sonrisas.asistencia.ui.navigation

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.DaycareRepository
import mx.tec.sonrisas.asistencia.data.IncidenceCandidateRecord
import mx.tec.sonrisas.asistencia.data.ManagerHomeRepository
import mx.tec.sonrisas.asistencia.data.StaffAttendanceRepository
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.components.DelayThresholds
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTimePickerDialog
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.IncidenceCandidate
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.IncidenceStaffListScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.IncidenceType
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.RegisterIncidenceScreen

// Registrar incidencia: primero se elige a la persona y después se captura la incidencia.
// Candidatos y guardado usan datos reales de StaffRepository (turno de hoy / historial de personal).

private val IncidentCategories = listOf("Accidente", "Salud", "Conducta", "Otro")

internal fun NavGraphBuilder.incidenceRoutes(navController: NavHostController) {
    pushComposable(ManagementRoutes.INCIDENCE_LIST) { entry ->
        IncidenceStaffListDestination(
            onBack = { entry.ifResumed { navController.popBackStack() } },
            onPersonClick = { id ->
                entry.ifResumed { navController.navigate(ManagementRoutes.registerIncidence(id)) }
            },
        )
    }

    pushComposable(
        route = ManagementRoutes.REGISTER_INCIDENCE,
        arguments = listOf(navArgument(ManagementRoutes.PERSON_ID_ARG) { type = NavType.StringType }),
    ) { entry ->
        val personId = entry.arguments?.getString(ManagementRoutes.PERSON_ID_ARG)
        if (personId == null) {
            LaunchedEffect(Unit) { navController.popBackStack() }
        } else {
            RegisterIncidenceDestination(
                userId = personId,
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
    }
}

@Composable
private fun IncidenceStaffListDestination(onBack: () -> Unit, onPersonClick: (String) -> Unit) {
    var candidates by remember { mutableStateOf<List<IncidenceCandidate>>(emptyList()) }

    LaunchedEffect(Unit) {
        val thresholds = DaycareRepository.currentUserDaycare().getOrNull()
            ?.let { DelayThresholds(it.lowDelay, it.mediumDelay, it.absence) }
            ?: DelayThresholds.Default
        ManagerHomeRepository.getIncidenceCandidates()
            .onSuccess { records -> candidates = records.map { it.toCandidate(thresholds) } }
    }

    IncidenceStaffListScreen(
        candidates = candidates,
        onBack = onBack,
        onPersonClick = onPersonClick,
    )
}

// Retardo menor o mayor segun las tolerancias de la estancia (RF-06).
private fun IncidenceCandidateRecord.toCandidate(thresholds: DelayThresholds) = IncidenceCandidate(
    id = userId,
    name = name,
    detail = detail,
    assignedTime = assignedTime,
    status = when (status?.trim()?.lowercase()) {
        "late" -> {
            val late = arrivalTime?.let { timeToMinutes(it) - timeToMinutes(assignedTime) } ?: 0
            if (late >= thresholds.mediumDelay) AttendanceStatus.MajorDelay else AttendanceStatus.MinorDelay
        }
        "absent", null -> AttendanceStatus.Absent
        else -> AttendanceStatus.OnTime
    },
    arrivalTime = arrivalTime,
)

@Composable
private fun RegisterIncidenceDestination(
    userId: String,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Incidencia registrada")
    val showLoadError = rememberSonrisasToast("No se pudo cargar a la persona")
    val context = LocalContext.current
    var candidate by remember(userId) { mutableStateOf<IncidenceCandidateRecord?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var type by rememberSaveable(userId) { mutableStateOf(IncidenceType.Incident) }
    var arrival by rememberSaveable(userId) { mutableStateOf("") }
    var reason by rememberSaveable(userId) { mutableStateOf("") }
    var category by rememberSaveable(userId) { mutableStateOf<String?>(null) }
    var showTimePicker by rememberSaveable(userId) { mutableStateOf(false) }
    var thresholds by remember { mutableStateOf(DelayThresholds.Default) }

    LaunchedEffect(userId) {
        DaycareRepository.currentUserDaycare()
            .onSuccess { thresholds = DelayThresholds(it.lowDelay, it.mediumDelay, it.absence) }
        ManagerHomeRepository.getIncidenceCandidates()
            .onSuccess { records ->
                val found = records.firstOrNull { it.userId == userId }
                candidate = found
                if (found != null) {
                    type = initialType(found.status)
                    arrival = found.arrivalTime ?: found.assignedTime
                }
            }
            .onFailure { showLoadError() }
    }

    val loadedCandidate = candidate
    RegisterIncidenceScreen(
        personName = loadedCandidate?.name.orEmpty(),
        personDetail = loadedCandidate?.let { "${it.detail} · hoy" }.orEmpty(),
        selectedType = type,
        onTypeSelected = { type = it },
        assignedTime = loadedCandidate?.assignedTime.orEmpty(),
        arrivalTime = arrival,
        minutesLate = loadedCandidate?.let {
            (timeToMinutes(arrival) - timeToMinutes(it.assignedTime)).coerceAtLeast(0)
        } ?: 0,
        reason = reason,
        onReasonChange = { reason = it },
        onArrivalTimeClick = { showTimePicker = true },
        onSaveClick = {
            if (!isSaving && loadedCandidate != null) {
                scope.launch {
                    isSaving = true
                    StaffAttendanceRepository.registerIncidence(
                        userId = userId,
                        type = type.apiValue,
                        arrivalTime = arrival.takeIf { type == IncidenceType.Delay },
                        category = category.takeIf { type == IncidenceType.Incident },
                        reason = reason.ifBlank { "Sin descripción adicional." },
                    )
                        .onSuccess {
                            showSaved()
                            onBack()
                        }
                        .onFailure { error ->
                            val message = error.message ?: "No se pudo registrar la incidencia"
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    isSaving = false
                }
            }
        },
        onBackClick = onBack,
        incidentCategories = IncidentCategories,
        selectedIncidentCategory = category,
        onIncidentCategorySelected = { category = it },
        thresholds = thresholds,
    )

    if (showTimePicker) {
        val minutes = timeToMinutes(arrival)
        SonrisasTimePickerDialog(
            title = "Hora de llegada",
            initialHour = minutes / MINUTES_PER_HOUR,
            initialMinute = minutes % MINUTES_PER_HOUR,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                arrival = formatTime(hour, minute)
                showTimePicker = false
            },
        )
    }
}

private fun initialType(status: String?): IncidenceType = when (status?.trim()?.lowercase()) {
    "absent", null -> IncidenceType.Absence
    "late" -> IncidenceType.Delay
    else -> IncidenceType.Incident
}
