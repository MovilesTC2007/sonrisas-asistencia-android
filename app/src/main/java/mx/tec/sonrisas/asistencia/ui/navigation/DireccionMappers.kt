@file:Suppress("TooManyFunctions") // puros mappers DTO -> modelo de UI, uno por tipo.

package mx.tec.sonrisas.asistencia.ui.navigation

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt
import mx.tec.sonrisas.asistencia.data.remote.AreaCoverageDto
import mx.tec.sonrisas.asistencia.data.remote.CoverageItemDto
import mx.tec.sonrisas.asistencia.data.remote.DaycarePersonDto
import mx.tec.sonrisas.asistencia.data.remote.DireccionDaycareSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.HistoryItemDto
import mx.tec.sonrisas.asistencia.data.remote.RecordDto
import mx.tec.sonrisas.asistencia.data.remote.StatisticsDto
import mx.tec.sonrisas.asistencia.data.remote.StayAlertDto
import mx.tec.sonrisas.asistencia.data.remote.UserSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.WeekdayAbsenceDto
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.components.CoverageLevel
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeEvent
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeKind
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaAreaCoverage
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaDetail
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaListItem
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaPerson
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.HistoryPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.MonthMetric
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.PersonDetail
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.PersonRecord
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportFormat
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportType
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatisticsSummary
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatsPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StayAlert
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.WeekdayAbsenteeism

// Traduce el JSON del backend a los modelos de las pantallas.
// Solo renombra campos y da formato a textos (fechas, nombres, horas): las cuentas vienen del backend.

private val SPANISH = Locale.forLanguageTag("es-MX")
internal val BUSINESS_ZONE: ZoneId = ZoneId.of("America/Monterrey")
private val SMALL_WORDS = setOf("de", "del", "la", "las", "el", "los", "y", "e", "en", "a", "al", "para", "por", "con")

internal fun businessToday(): LocalDate = LocalDate.now(BUSINESS_ZONE)

// ---------------------------------------------------------------- formato de textos

// "ESTANCIA INFANTIL LA CASA AMARILLA" -> "Estancia Infantil la Casa Amarilla".
// Solo toca nombres escritos todo en mayúsculas; las siglas cortas (CAI, AC, DIF) se respetan.
internal fun String.displayName(): String {
    if (this != uppercase()) return this
    return split(" ").mapIndexed { index, word ->
        val lower = word.lowercase()
        when {
            index > 0 && lower in SMALL_WORDS -> lower
            word.length <= 3 && word.all { it.isLetter() } -> word
            else -> lower.replaceFirstChar { it.uppercase() }
        }
    }.joinToString(" ")
}

// "Nuevo León (dirección no registrada)" -> "Nuevo León · sin dirección registrada"
internal fun String.displayAddress(): String {
    val marker = "(dirección no registrada)"
    return if (contains(marker)) "${substringBefore(marker).trim()} · sin dirección registrada" else this
}

// "08:03" -> "8:03"
internal fun String.shortTime(): String = if (length == 5 && startsWith("0")) substring(1) else this

private fun String.capitalized(): String = replaceFirstChar { it.uppercase() }

private fun LocalDate.monthName(): String = month.getDisplayName(TextStyle.FULL, SPANISH)

private fun LocalDate.shortMonth(): String = month.getDisplayName(TextStyle.SHORT, SPANISH).removeSuffix(".")

// "Miércoles 2 de diciembre"
internal fun LocalDate.longLabel(): String =
    "${dayOfWeek.getDisplayName(TextStyle.FULL, SPANISH).capitalized()} $dayOfMonth de ${monthName()}"

// "2 dic 2026"
internal fun LocalDate.mediumLabel(): String = "$dayOfMonth ${shortMonth()} $year"

// "Noviembre 2026"
internal fun LocalDate.monthYearLabel(): String = "${monthName().capitalized()} $year"

// "30 nov – 6 dic" (o "1 – 7 dic" si es el mismo mes)
internal fun weekRangeLabel(monday: LocalDate): String {
    val sunday = monday.plusDays(6)
    return if (monday.month == sunday.month) {
        "${monday.dayOfMonth} – ${sunday.dayOfMonth} ${sunday.shortMonth()}"
    } else {
        "${monday.dayOfMonth} ${monday.shortMonth()} – ${sunday.dayOfMonth} ${sunday.shortMonth()}"
    }
}

internal fun LocalDate.mondayOfWeek(): LocalDate = minusDays((dayOfWeek.value - 1).toLong())

internal fun todayLabel(): String = businessToday().longLabel()

internal fun currentMonthName(): String = businessToday().monthName()

internal fun updatedLabel(): String =
    "Actualizado a las ${LocalTime.now(BUSINESS_ZONE).format(DateTimeFormatter.ofPattern("H:mm"))}"

private fun monthLabel(yearMonth: String): String = YearMonth.parse(yearMonth).atDay(1).monthName().capitalized()

// "2026-12-01" -> "Mar 1 dic"
private fun shortDateLabel(isoDate: String): String {
    val date = LocalDate.parse(isoDate)
    return "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, SPANISH).capitalized().removeSuffix(".")} " +
        "${date.dayOfMonth} ${date.shortMonth()}"
}

// "Hoy", "Ayer" o "Mar 1 dic"
private fun relativeDateLabel(isoDate: String): String {
    val date = LocalDate.parse(isoDate)
    return when (ChronoUnit.DAYS.between(date, businessToday())) {
        0L -> "Hoy"
        1L -> "Ayer"
        else -> shortDateLabel(isoDate)
    }
}

// ---------------------------------------------------------------- estados

internal fun String.toCoverageLevel(): CoverageLevel = when (this) {
    "complete" -> CoverageLevel.Complete
    "critical" -> CoverageLevel.Critical
    else -> CoverageLevel.Partial
}

internal fun String.toAttendanceStatus(): AttendanceStatus = when (this) {
    "on_time" -> AttendanceStatus.OnTime
    "minor_delay" -> AttendanceStatus.MinorDelay
    "major_delay" -> AttendanceStatus.MajorDelay
    "absent" -> AttendanceStatus.Absent
    else -> AttendanceStatus.Pending
}

// ---------------------------------------------------------------- estancias

// La BD solo guarda la dirección (no hay ciudad): se muestra en el campo "city".
internal fun CoverageItemDto.toListItem() = EstanciaListItem(
    id = id,
    name = name.displayName(),
    city = address.displayAddress(),
    presentCount = present,
    requiredCount = required,
    level = level.toCoverageLevel(),
    percent = percent,
)

internal fun WeekdayAbsenceDto.toModel() = WeekdayAbsenteeism(dayLabel = day, absencePercent = absencePercent)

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
    clockIn = clockIn?.shortTime(),
    status = status.toAttendanceStatus(),
)

internal fun DireccionDaycareSummaryDto.toDetail() = EstanciaDetail(
    id = id,
    name = name.displayName(),
    present = present,
    total = required,
    manager = manager ?: "Sin asignar",
    city = address.displayAddress(),
    areas = areas.map { it.toModel() },
    month = "Resumen de ${monthLabel(month).lowercase()}",
    metrics = listOf(
        MonthMetric(hiresMonth.toString(), if (hiresMonth == 1) "Alta" else "Altas"),
        MonthMetric(departuresMonth.toString(), if (departuresMonth == 1) "Baja" else "Bajas"),
        MonthMetric("${absenteeismPercent.roundToInt()}%", "Ausentismo"),
    ),
    people = people.map { it.toModel() },
)

// ---------------------------------------------------------------- personas

private fun timesLabel(clockIn: String?, clockOut: String?): String = when {
    clockIn == null -> "Sin registro"
    clockOut == null -> "Entrada ${clockIn.shortTime()}"
    else -> "Entrada ${clockIn.shortTime()} · Salida ${clockOut.shortTime()}"
}

private fun RecordDto.toModel() = PersonRecord(
    dateLabel = shortDateLabel(date),
    detail = timesLabel(clockIn, clockOut),
    status = status.toAttendanceStatus(),
)

internal fun UserSummaryDto.toDetail() = PersonDetail(
    id = id,
    name = name,
    role = position?.capitalized() ?: "Sin puesto",
    estancia = daycare.displayName(),
    area = area ?: "Sin área",
    todayStatus = today?.status?.toAttendanceStatus(),
    todayDetail = today?.let { timesLabel(it.clockIn, it.clockOut) } ?: "Sin turno",
    month = YearMonth.parse(month).atDay(1).monthYearLabel(),
    onTimeCount = onTime,
    delayCount = late,
    absenceCount = absent,
    records = records.map { it.toModel() },
)

// ---------------------------------------------------------------- reportes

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
    coveragePercent = coveragePercent,
    avgPresent = avgPresent,
    avgExpected = avgExpected,
    days = days,
)

internal fun StayAlertDto.toModel() = StayAlert(stayName = daycare.displayName(), message = message)

internal fun ReportType.apiValue(): String = when (this) {
    ReportType.Attendance -> "attendance"
    ReportType.Incidents -> "incidents"
    ReportType.Coverage -> "coverage"
    ReportType.Turnover -> "turnover"
    ReportType.StaffMovements -> "movements"
}

internal fun ReportFormat.apiValue(): String = if (this == ReportFormat.Pdf) "pdf" else "xlsx"

// ---------------------------------------------------------------- historial

internal fun HistoryPeriod.apiValue(): String = when (this) {
    HistoryPeriod.Today -> "today"
    HistoryPeriod.Week -> "week"
    HistoryPeriod.Month -> "month"
}

internal fun HistoryItemDto.toChangeEvent() = ChangeEvent(
    id = id,
    kind = if (kind == "addition") ChangeKind.Addition else ChangeKind.Removal,
    description = description,
    estancia = daycare?.displayName(),
    time = relativeDateLabel(date),
    actor = actor,
    newValue = if (kind == "addition") "Alta" else "Baja",
    reason = notes,
)
