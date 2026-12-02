package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.local.UserPreferencesRepository
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.AttendanceDetail
import mx.tec.sonrisas.asistencia.data.model.SyncState
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.network.NetworkMonitor
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceRecord
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.ShiftStatus

private const val RECENT_RECORDS_DAYS = 7L

// Inicio del rol Empleado: nombre y registros vienen de la API (mismos endpoints que
// "Mis asistencias"); horario y puesto siguen fijos porque el backend no los manda por turno.
@Composable
internal fun EmpleadoHomeDestination(
    navController: NavHostController,
    entry: NavBackStackEntry,
    attendanceRepository: AttendanceRepository,
    clockingIn: Boolean,
    onClockingInChange: (Boolean) -> Unit,
    showNoConnectionToast: () -> Unit,
    showClockInRejectedToast: () -> Unit,
    showNoShiftToast: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var userName by remember { mutableStateOf("") }
    var recentRecords by remember { mutableStateOf(emptyList<AttendanceRecord>()) }
    var shiftStatus by remember { mutableStateOf(ShiftStatus.NotClockedIn) }
    var pendingRecordsCount by remember { mutableStateOf(0) }
    val isOnline = NetworkMonitor.isOnline()

    LaunchedEffect(Unit) {
        userName = UserPreferencesRepository.currentUser()?.name.orEmpty()

        val today = LocalDate.now()
        attendanceRepository.myAttendance(today.minusDays(RECENT_RECORDS_DAYS), today).onSuccess { list ->
            shiftStatus = if (list.any { it.date == today && it.checkIn != null }) {
                ShiftStatus.OnShift
            } else {
                ShiftStatus.NotClockedIn
            }
            recentRecords = list
                .filterNot { it.date == today }
                .sortedByDescending { it.date }
                .map { it.toAttendanceRecord() }
        }

        pendingRecordsCount = attendanceRepository.pendingCount()
    }

    AttendanceScreen(
        userName = userName,
        shiftSchedule = MockData.SHIFT_SCHEDULE,
        shiftRole = MockData.SHIFT_ROLE,
        shiftStatus = shiftStatus,
        recentRecords = recentRecords,
        isOnline = isOnline,
        pendingRecordsCount = pendingRecordsCount,
        onClockActionClick = {
            if (!clockingIn) {
                onClockingInChange(true)
                scope.launch {
                    val result = attendanceRepository.clockIn()
                    onClockingInChange(false)
                    when (result?.syncState) {
                        SyncState.Synced -> entry.ifResumed {
                            navController.navigate(SonrisasRoutes.ATTENDANCE_CONFIRMATION)
                        }
                        SyncState.Pending -> showNoConnectionToast()
                        SyncState.Failed -> showClockInRejectedToast()
                        null -> showNoShiftToast()
                    }
                }
            }
        },
    )
}

private fun AttendanceDetail.toAttendanceRecord(): AttendanceRecord {
    val status = when (status) {
        AttendanceApiStatus.Late -> AttendanceStatus.MinorDelay
        AttendanceApiStatus.Absent, null -> AttendanceStatus.Absent
        AttendanceApiStatus.Attended, AttendanceApiStatus.LeftEarly -> AttendanceStatus.OnTime
    }
    val detail = checkIn?.let { "Entrada %d:%02d".format(it.hour, it.minute) } ?: "Sin registro"
    return AttendanceRecord(title = shortSpanishDate(date), detail = detail, status = status)
}

private fun shortSpanishDate(date: LocalDate): String {
    val locale = Locale.forLanguageTag("es-MX")
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).replace(".", "")
    val month = date.month.getDisplayName(TextStyle.SHORT, locale).replace(".", "")
    return "$weekday ${date.dayOfMonth} $month"
}
