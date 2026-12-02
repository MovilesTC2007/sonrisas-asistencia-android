package mx.tec.sonrisas.asistencia.ui.navigation

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import mx.tec.sonrisas.asistencia.data.remote.WeekdayAbsenceDto
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.WeekdayAbsenteeism
import mx.tec.sonrisas.asistencia.data.remote.CoverageItemDto
import mx.tec.sonrisas.asistencia.ui.components.CoverageLevel
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaListItem
import java.time.YearMonth
import kotlin.math.roundToInt
import mx.tec.sonrisas.asistencia.data.remote.AreaCoverageDto
import mx.tec.sonrisas.asistencia.data.remote.DaycarePersonDto
import mx.tec.sonrisas.asistencia.data.remote.DaycareSummaryDto
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaAreaCoverage
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaDetail
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaPerson
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.MonthMetric
import mx.tec.sonrisas.asistencia.data.remote.RecordDto
import mx.tec.sonrisas.asistencia.data.remote.UserSummaryDto
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.PersonDetail
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.PersonRecord
import mx.tec.sonrisas.asistencia.data.remote.StatisticsDto
import mx.tec.sonrisas.asistencia.data.remote.StayAlertDto
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatisticsSummary
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatsPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StayAlert

// Traduce el JSON del backend a los modelos de las pantallas. Solo renombra campos.

internal fun String.toCoverageLevel(): CoverageLevel = when (this) {
    "complete" -> CoverageLevel.Complete
    "critical" -> CoverageLevel.Critical
    else -> CoverageLevel.Partial
}

// La BD solo guarda la dirección (no hay ciudad): se muestra en el campo "city".
internal fun CoverageItemDto.toListItem() = EstanciaListItem(
    id = id,
    name = name,
    city = address,
    presentCount = present,
    requiredCount = required,
    level = level.toCoverageLevel(),
)
internal fun WeekdayAbsenceDto.toModel() = WeekdayAbsenteeism(dayLabel = day, absencePercent = absencePercent)

// Texto de fecha para el encabezado (presentación, no cálculo): "Miércoles 2 de diciembre".
private val SPANISH = Locale.forLanguageTag("es-MX")
private val BUSINESS_ZONE = ZoneId.of("America/Monterrey")

internal fun todayLabel(): String {
    val today = LocalDate.now(BUSINESS_ZONE)
    val dayName = today.dayOfWeek.getDisplayName(TextStyle.FULL, SPANISH).replaceFirstChar { it.uppercase() }
    return "$dayName ${today.dayOfMonth} de ${today.month.getDisplayName(TextStyle.FULL, SPANISH)}"
}

internal fun currentMonthName(): String = LocalDate.now(BUSINESS_ZONE).month.getDisplayName(TextStyle.FULL, SPANISH)

internal fun updatedLabel(): String =
    "Actualizado a las ${LocalTime.now(BUSINESS_ZONE).format(DateTimeFormatter.ofPattern("HH:mm"))}"


// Estados de asistencia que manda el backend -> estados de la app.
internal fun String.toAttendanceStatus(): AttendanceStatus = when (this) {
    "on_time" -> AttendanceStatus.OnTime
    "minor_delay" -> AttendanceStatus.MinorDelay
    "major_delay" -> AttendanceStatus.MajorDelay
    "absent" -> AttendanceStatus.Absent
    else -> AttendanceStatus.Pending
}

private fun monthLabel(yearMonth: String): String =
    YearMonth.parse(yearMonth).month.getDisplayName(TextStyle.FULL, SPANISH).replaceFirstChar { it.uppercase() }

private fun AreaCoverageDto.toModel() = EstanciaAreaCoverage(
    area = area,
    present = present,
    expected = required,
    level = level.toCoverageLevel(),
)

private fun DaycarePersonDto.toModel() = EstanciaPerson(
    id = id,
    name = name,
    area = area,
    clockIn = clockIn,
    status = status.toAttendanceStatus(),
)

internal fun DaycareSummaryDto.toDetail() = EstanciaDetail(
    id = id,
    name = name,
    present = present,
    total = required,
    manager = manager ?: "Sin asignar",
    city = address,
    areas = areas.map { it.toModel() },
    month = monthLabel(month),
    metrics = listOf(
        MonthMetric(hiresMonth.toString(), if (hiresMonth == 1) "Alta" else "Altas"),
        MonthMetric(departuresMonth.toString(), if (departuresMonth == 1) "Baja" else "Bajas"),
        MonthMetric("${absenteeismPercent.roundToInt()}%", "Ausentismo"),
    ),
    people = people.map { it.toModel() },
)

private fun timesLabel(clockIn: String?, clockOut: String?): String = when {
    clockIn == null -> "Sin registro"
    clockOut == null -> "Entrada $clockIn"
    else -> "Entrada $clockIn · Salida $clockOut"
}

// "2026-12-01" -> "Mar 1 dic"
private fun shortDateLabel(isoDate: String): String {
    val date = LocalDate.parse(isoDate)
    val day = date.dayOfWeek.getDisplayName(TextStyle.SHORT, SPANISH).replaceFirstChar { it.uppercase() }
    return "$day ${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, SPANISH).removeSuffix(".")}"
}

private fun RecordDto.toModel() = PersonRecord(
    dateLabel = shortDateLabel(date),
    detail = timesLabel(clockIn, clockOut),
    status = status.toAttendanceStatus(),
)

internal fun UserSummaryDto.toDetail() = PersonDetail(
    id = id,
    name = name,
    role = position?.replaceFirstChar { it.uppercase() } ?: "Sin puesto",
    estancia = daycare,
    area = area ?: "Sin área",
    todayStatus = today?.status?.toAttendanceStatus(),
    todayDetail = today?.let { timesLabel(it.clockIn, it.clockOut) } ?: "Sin turno",
    month = monthLabel(month),
    onTimeCount = onTime,
    delayCount = late,
    absenceCount = absent,
    records = records.map { it.toModel() },
)

// Periodo elegido en la pantalla -> valor que espera el backend (?period=).
internal fun StatsPeriod.apiValue(): String = when (this) {
    StatsPeriod.Today -> "today"
    StatsPeriod.Week -> "week"
    StatsPeriod.Month -> "month"
}

internal fun StatisticsDto.toSummary() = StatisticsSummary(
    presentCount = present,
    expectedCount = expected,
    onTimeCount = onTime,
    minorDelayCount = minorDelay,
    majorDelayCount = majorDelay,
    absentCount = absent,
)

internal fun StayAlertDto.toModel() = StayAlert(stayName = daycare, message = message)
