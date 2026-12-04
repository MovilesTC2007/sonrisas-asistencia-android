package mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import java.time.LocalDate
import java.time.LocalTime
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.AttendanceDetail
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus

// Pestaña "Mis asistencias": carga del backend el mes que se esta viendo.
@Composable
fun MyAttendanceScreen(modifier: Modifier = Modifier) {
    val repository = remember { AttendanceRepository() }
    var records by remember { mutableStateOf<Map<Int, DayRecord>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var shownMonth by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var reloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(shownMonth, reloadTick) {
        val (year, month) = shownMonth ?: return@LaunchedEffect
        isLoading = true
        hasError = false
        val first = LocalDate.of(year, month, 1)
        repository.myAttendance(first, first.withDayOfMonth(first.lengthOfMonth()))
            .onSuccess { list ->
                val loaded = list.associate { it.toDayRecord() }
                records = records.filterKeys { it / 100 != year * 100 + month } + loaded
            }
            .onFailure { hasError = true }
        isLoading = false
    }

    MyAttendanceContent(
        records = records,
        isLoading = isLoading,
        hasError = hasError,
        onMonthShown = { year, month -> shownMonth = year to month },
        onRetry = { reloadTick++ },
        modifier = modifier,
    )
}

private fun formatClock(time: LocalTime) = "%d:%02d".format(time.hour, time.minute)

private fun AttendanceDetail.toDayRecord(): Pair<Int, DayRecord> {
    val key = date.year * 10_000 + date.monthValue * 100 + date.dayOfMonth
    // "Late" no distingue retardo menor/mayor: se muestra como retardo menor.
    val uiStatus = when (status) {
        AttendanceApiStatus.Late -> AttendanceStatus.MinorDelay
        AttendanceApiStatus.Absent, null -> AttendanceStatus.Absent
        AttendanceApiStatus.Attended, AttendanceApiStatus.LeftEarly -> AttendanceStatus.OnTime
    }
    val inTime = checkIn
    val outTime = checkOut
    val detail = when {
        inTime == null -> "Sin registro de entrada"
        outTime == null ->
            "Entrada ${formatClock(inTime)} · " + if (date == LocalDate.now()) "En turno" else "Sin salida registrada"
        else -> "Entrada ${formatClock(inTime)} · Salida ${formatClock(outTime)}"
    }
    return key to DayRecord(uiStatus, detail, registeredByName.ifBlank { null })
}
