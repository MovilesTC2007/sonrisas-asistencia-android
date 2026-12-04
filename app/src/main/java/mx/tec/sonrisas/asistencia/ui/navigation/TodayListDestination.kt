package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.DaycareAttendanceEntry
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.TodayAttendanceEntry
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.TodayAttendanceScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.TodayListFilter

// Lista de hoy del responsable: registros reales de su estancia en el dia actual.
@Composable
internal fun TodayListDestination(onBack: () -> Unit) {
    val repository = remember { AttendanceRepository() }
    var filter by remember { mutableStateOf(TodayListFilter.Attendance) }
    var entries by remember { mutableStateOf<List<TodayAttendanceEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }
    val today = remember { LocalDate.now() }

    LaunchedEffect(reloadTick) {
        isLoading = true
        hasError = false
        repository.daycareAttendance(today)
            .onSuccess { list -> entries = list.map { it.toTodayEntry() } }
            .onFailure { hasError = true }
        isLoading = false
    }

    TodayAttendanceScreen(
        dateLabel = spanishDateLabel(today),
        facilityName = "",
        entries = entries,
        selectedFilter = filter,
        onFilterSelected = { filter = it },
        onBackClick = onBack,
        isLoading = isLoading,
        hasError = hasError,
        onRetry = { reloadTick++ },
    )
}

private fun spanishDateLabel(date: LocalDate): String {
    val locale = Locale.forLanguageTag("es-MX")
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.uppercase() }
    val month = date.month.getDisplayName(TextStyle.FULL, locale)
    return "$weekday ${date.dayOfMonth} de $month"
}

private fun DaycareAttendanceEntry.toTodayEntry(): TodayAttendanceEntry {
    val uiStatus = when (status) {
        AttendanceApiStatus.Late -> AttendanceStatus.MinorDelay
        AttendanceApiStatus.Absent, null -> AttendanceStatus.Absent
        AttendanceApiStatus.Attended, AttendanceApiStatus.LeftEarly -> AttendanceStatus.OnTime
    }
    return TodayAttendanceEntry(
        name = "$name $lastname",
        area = areaName,
        clockInTime = checkIn?.let { "%d:%02d".format(it.hour, it.minute) },
        status = uiStatus,
        registeredBy = registeredByName.ifBlank { null },
        locationReview = locationReview,
    )
}
