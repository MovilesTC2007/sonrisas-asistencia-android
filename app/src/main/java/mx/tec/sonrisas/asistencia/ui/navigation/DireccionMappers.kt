package mx.tec.sonrisas.asistencia.ui.navigation

import java.time.YearMonth
import kotlin.math.roundToInt
import mx.tec.sonrisas.asistencia.data.remote.AreaCoverageDto
import mx.tec.sonrisas.asistencia.data.remote.CoverageItemDto
import mx.tec.sonrisas.asistencia.data.remote.DaycarePersonDto
import mx.tec.sonrisas.asistencia.data.remote.DireccionDaycareSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.RecordDto
import mx.tec.sonrisas.asistencia.data.remote.UserSummaryDto
import mx.tec.sonrisas.asistencia.data.remote.WeekdayAbsenceDto
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.components.CoverageLevel
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaAreaCoverage
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaDetail
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaListItem
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaPerson
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.MonthMetric
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.PersonDetail
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.PersonRecord
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.WeekdayAbsenteeism

// Traduce el JSON del backend a los modelos de las pantallas de Direccion (estancias y personas).
// Solo renombra campos y da formato a textos: las cuentas vienen del backend.

private val SMALL_WORDS = setOf("de", "del", "la", "las", "el", "los", "y", "e", "en", "a", "al", "para", "por", "con")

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

internal fun String.capitalized(): String = replaceFirstChar { it.uppercase() }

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
