package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.StaffAttendanceCorrection
import mx.tec.sonrisas.asistencia.data.StaffAttendanceRepository
import mx.tec.sonrisas.asistencia.data.StaffEditOptions
import mx.tec.sonrisas.asistencia.data.StaffEditRepository
import mx.tec.sonrisas.asistencia.data.StaffEdits
import mx.tec.sonrisas.asistencia.data.StaffRepository
import mx.tec.sonrisas.asistencia.data.StaffTransferOptions
import mx.tec.sonrisas.asistencia.data.toClockTime
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDatePickerDialog
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTimePickerDialog
import mx.tec.sonrisas.asistencia.ui.components.WeekDay
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.AssignShiftScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.CorrectRecordScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.DeactivateStaffScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.TransferStaffScreen

// Acciones de la Responsable sobre una persona: horario, traslado, baja y correccion de registro.

@Composable
internal fun AssignShiftDestination(staffId: String, onBack: () -> Unit) {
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
        StaffEditRepository.getEditOptions(staffId)
            .onSuccess { loaded ->
                options = loaded
                val form = loaded.initialShiftForm()
                staffName = form.name
                positionId = form.positionId
                areaId = form.areaId
                days = form.days
                entryTime = form.entryTime
                exitTime = form.exitTime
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
                    StaffEditRepository.saveStaffEdits(
                        userId = staffId,
                        edits = StaffEdits(
                            fullName = staffName,
                            positionId = selectedPositionId,
                            areaId = selectedAreaId,
                            workdays = days.mapNotNull { it.toDatabaseDay() }.toSet(),
                            entryHour = entryTime,
                            exitHour = exitTime,
                        ),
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
        ShiftTimePicker(
            field = field,
            current = if (field == ShiftTimeField.Entry) entryTime else exitTime,
            onDismiss = { picking = null },
            onPicked = { time ->
                if (field == ShiftTimeField.Entry) entryTime = time else exitTime = time
                picking = null
            },
        )
    }
}

// Valores iniciales del formulario: lo que ya tiene la persona, o el primer puesto/area y 8:00-16:00.
private data class ShiftForm(
    val name: String,
    val positionId: String?,
    val areaId: String?,
    val days: Set<WeekDay>,
    val entryTime: String,
    val exitTime: String,
)

private fun StaffEditOptions.initialShiftForm(): ShiftForm {
    val shift = shifts.firstOrNull()
    return ShiftForm(
        name = profile.name,
        positionId = profile.positionId ?: positions.firstOrNull()?.id,
        areaId = shift?.areaId ?: areas.firstOrNull()?.id,
        days = shifts.mapNotNull { it.workday.toWeekDay() }.toSet(),
        entryTime = shift?.entryHour.toUiTime("08:00"),
        exitTime = shift?.exitHour.toUiTime("16:00"),
    )
}

private enum class ShiftTimeField(val title: String) {
    Entry("Hora de entrada"),
    Exit("Hora de salida"),
}

@Composable
private fun ShiftTimePicker(field: ShiftTimeField, current: String, onDismiss: () -> Unit, onPicked: (String) -> Unit) {
    val minutes = timeToMinutes(current)
    SonrisasTimePickerDialog(
        title = field.title,
        initialHour = minutes / MINUTES_PER_HOUR,
        initialMinute = minutes % MINUTES_PER_HOUR,
        onDismiss = onDismiss,
        onConfirm = { hour, minute -> onPicked(formatTime(hour, minute)) },
    )
}

@Composable
internal fun TransferStaffDestination(staffId: String, onBack: () -> Unit) {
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
internal fun DeactivateStaffDestination(staffId: String, onBack: () -> Unit, onDeactivated: () -> Unit) {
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
                            onDeactivated()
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
internal fun CorrectRecordDestination(staffId: String, onBack: () -> Unit) {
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
        StaffAttendanceRepository.getAttendanceCorrection(staffId)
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
                    StaffAttendanceRepository.correctAttendance(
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
    this?.toClockTime()?.takeIf { ':' in it } ?: fallback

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
