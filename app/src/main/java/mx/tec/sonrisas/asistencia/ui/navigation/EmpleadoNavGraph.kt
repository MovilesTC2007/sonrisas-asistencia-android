package mx.tec.sonrisas.asistencia.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.DaycareRepository
import mx.tec.sonrisas.asistencia.data.model.AttendanceDetail
import mx.tec.sonrisas.asistencia.data.model.WeekShift
import mx.tec.sonrisas.asistencia.data.repository.AttendanceRepository
import mx.tec.sonrisas.asistencia.data.repository.ClockResult
import mx.tec.sonrisas.asistencia.data.repository.PendingToday
import mx.tec.sonrisas.asistencia.location.checkClockInLocation
import mx.tec.sonrisas.asistencia.network.NetworkMonitor
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceConfirmationScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceRecord
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.LocationUnderReviewScreen
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.ShiftStatus

private const val RECENT_RECORDS_DAYS = 7L
private const val DAYS_IN_WEEK = 7
private val MonterreyZone: ZoneId = ZoneId.of("America/Monterrey")

// Lo que pinta el Inicio del empleado. shifts = null mientras no se han leido.
private data class EmpleadoHomeData(
    val shifts: List<WeekShift>? = null,
    val position: String? = null,
    val daycareName: String? = null,
    val mediumDelay: Int? = null,
    val todayRecord: AttendanceDetail? = null,
    val recentRecords: List<AttendanceRecord> = emptyList(),
    val pendingToday: PendingToday = PendingToday(entry = false, checkOut = false),
    val pendingCount: Int = 0,
) {
    val todayShift: WeekShift? get() = shifts?.today()

    val shiftStatus: ShiftStatus
        get() = when {
            todayRecord?.checkOut != null || pendingToday.checkOut -> ShiftStatus.Finished
            todayRecord?.checkIn != null || pendingToday.entry -> ShiftStatus.OnShift
            shifts != null && todayShift == null -> ShiftStatus.NoShiftToday
            else -> ShiftStatus.NotClockedIn
        }
}

// Inicio del rol Empleado: turno de hoy, puesto y registros vienen de la API.
// La ubicacion se lee solo al tocar "Registrar entrada" (RNFS-04).
@Composable
internal fun EmpleadoHomeDestination(
    navController: NavHostController,
    entry: NavBackStackEntry,
    attendanceRepository: AttendanceRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionUser = rememberSessionUser()
    // Al volver la conexion se envia lo pendiente.
    val isOnline by NetworkMonitor.online.collectAsState()
    var data by remember { mutableStateOf(EmpleadoHomeData()) }
    var isBusy by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    LaunchedEffect(reloadKey, isOnline) {
        if (isOnline) attendanceRepository.syncPending()
        data = attendanceRepository.loadHome(data)
    }

    val todayShift = data.todayShift
    AttendanceScreen(
        userName = sessionUser?.name.orEmpty(),
        shiftSchedule = todayShift?.hoursLabel() ?: if (data.shifts == null) "…" else "Sin turno hoy",
        shiftRole = roleLabel(data.position, todayShift?.areaName),
        shiftStatus = data.shiftStatus,
        recentRecords = data.recentRecords,
        isOnline = isOnline,
        pendingRecordsCount = data.pendingCount,
        todayLocationReview = data.todayRecord?.takeIf { it.checkIn != null }?.locationReview,
        isBusy = isBusy,
        onClockActionClick = onClick@{
            if (isBusy) return@onClick
            isBusy = true
            scope.launch {
                if (data.shiftStatus == ShiftStatus.OnShift) {
                    toast(clockOutMessage(attendanceRepository.clockOut()))
                } else {
                    val location = checkClockInLocation(context)
                    when (val result = attendanceRepository.clockIn(locationReview = location.needsReview)) {
                        is ClockResult.Saved -> entry.ifResumed {
                            navController.navigate(
                                afterClockInRoute(result.record, location.needsReview, todayShift, data),
                            )
                        }
                        ClockResult.Queued -> toast("Sin conexión: tu entrada se enviará al reconectar")
                        is ClockResult.Rejected -> toast(result.message)
                    }
                }
                isBusy = false
                reloadKey++
            }
        },
    )
}

// Confirmacion de entrada y aviso de ubicacion en revision (sin barra inferior).
internal fun NavGraphBuilder.empleadoRoutes(navController: NavHostController) {
    val backToHome: () -> Unit = { navController.popBackStack(SonrisasTab.Inicio.route, inclusive = false) }

    pushComposable(
        route = SonrisasRoutes.ATTENDANCE_CONFIRMATION,
        arguments = textArguments(
            SonrisasRoutes.TIME_ARG,
            SonrisasRoutes.STATUS_ARG,
            SonrisasRoutes.PLACE_ARG,
            SonrisasRoutes.SHIFT_ARG,
        ),
    ) { entry ->
        val args = entry.arguments
        AttendanceConfirmationScreen(
            status = args?.getString(SonrisasRoutes.STATUS_ARG)
                ?.let { name -> AttendanceStatus.entries.firstOrNull { it.name == name } }
                ?: AttendanceStatus.OnTime,
            time = args?.getString(SonrisasRoutes.TIME_ARG).orEmpty(),
            date = longSpanishDate(LocalDate.now(MonterreyZone)),
            estancia = args?.getString(SonrisasRoutes.PLACE_ARG).orEmpty(),
            shift = args?.getString(SonrisasRoutes.SHIFT_ARG).orEmpty(),
            onBackToHome = { entry.ifResumed(backToHome) },
        )
    }
    pushComposable(
        route = SonrisasRoutes.LOCATION_REVIEW,
        arguments = textArguments(SonrisasRoutes.TIME_ARG),
    ) { entry ->
        LocationUnderReviewScreen(
            recordedTime = entry.arguments?.getString(SonrisasRoutes.TIME_ARG).orEmpty(),
            onBackToHomeClick = { entry.ifResumed(backToHome) },
        )
    }
}

private suspend fun AttendanceRepository.loadHome(previous: EmpleadoHomeData): EmpleadoHomeData {
    val today = LocalDate.now(MonterreyZone)
    val shifts = myWeekShifts().getOrNull() ?: previous.shifts
    val daycare = if (previous.mediumDelay == null) DaycareRepository.currentUserDaycare().getOrNull() else null
    val mediumDelay = previous.mediumDelay ?: daycare?.mediumDelay
    val records = myAttendance(today.minusDays(RECENT_RECORDS_DAYS), today).getOrNull()
    return previous.copy(
        shifts = shifts,
        position = previous.position ?: myPositionName(),
        daycareName = previous.daycareName ?: daycare?.name?.displayName(),
        mediumDelay = mediumDelay,
        todayRecord = records?.firstOrNull { it.date == today } ?: previous.todayRecord,
        recentRecords = records
            ?.filterNot { it.date == today }
            ?.sortedByDescending { it.date }
            ?.map { record ->
                val entryHour = shifts?.forWorkday(record.date.dayOfWeek.value % DAYS_IN_WEEK)?.entry
                record.toAttendanceRecord(entryHour, mediumDelay)
            }
            ?: previous.recentRecords,
        pendingToday = pendingToday(),
        pendingCount = pendingCount(),
    )
}

private fun clockOutMessage(result: ClockResult): String = when (result) {
    is ClockResult.Saved ->
        result.record?.checkOut?.let { "Salida registrada a las ${clockLabel(it)}" } ?: "Salida registrada"
    ClockResult.Queued -> "Sin conexión: tu salida se enviará al reconectar"
    is ClockResult.Rejected -> result.message
}

// Con la ubicacion en revision se avisa al empleado; si no, se confirma con la hora del servidor.
private fun afterClockInRoute(
    record: AttendanceDetail?,
    locationReview: Boolean,
    todayShift: WeekShift?,
    data: EmpleadoHomeData,
): String {
    val time = Uri.encode(record?.checkIn?.let(::clockLabel).orEmpty())
    if (locationReview) return "ubicacion-revision?hora=$time"
    val status = Uri.encode(record?.uiStatus(todayShift?.entry, data.mediumDelay)?.name.orEmpty())
    val place = Uri.encode(listOfNotNull(data.daycareName, todayShift?.areaName).joinToString(" · "))
    val shift = Uri.encode(todayShift?.let { "Turno de hoy: ${it.hoursLabel()}" }.orEmpty())
    return "confirmacion-registro?hora=$time&estado=$status&lugar=$place&turno=$shift"
}

// Argumentos de texto opcionales (query) con "" por defecto.
private fun textArguments(vararg names: String): List<NamedNavArgument> = names.map { name ->
    navArgument(name) {
        type = NavType.StringType
        defaultValue = ""
    }
}

private fun AttendanceDetail.toAttendanceRecord(shiftEntry: LocalTime?, mediumDelay: Int?): AttendanceRecord {
    val detail = when {
        checkIn == null -> "Sin registro"
        checkOut == null -> "Entrada ${clockLabel(checkIn)}"
        else -> "${clockLabel(checkIn)} – ${clockLabel(checkOut)}"
    }
    val reviewNote = if (locationReview) " · ubicación en revisión" else ""
    return AttendanceRecord(
        title = shortSpanishDate(date),
        detail = detail + reviewNote,
        status = uiStatus(shiftEntry, mediumDelay),
    )
}

private fun shortSpanishDate(date: LocalDate): String {
    val locale = Locale.forLanguageTag("es-MX")
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).replace(".", "")
    val month = date.month.getDisplayName(TextStyle.SHORT, locale).replace(".", "")
    return "$weekday ${date.dayOfMonth} $month"
}
