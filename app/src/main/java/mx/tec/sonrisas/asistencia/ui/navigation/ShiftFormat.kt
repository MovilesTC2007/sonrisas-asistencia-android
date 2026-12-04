package mx.tec.sonrisas.asistencia.ui.navigation

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import mx.tec.sonrisas.asistencia.data.model.AttendanceApiStatus
import mx.tec.sonrisas.asistencia.data.model.AttendanceDetail
import mx.tec.sonrisas.asistencia.data.model.WeekShift
import mx.tec.sonrisas.asistencia.data.repository.todayWorkday
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus

// Textos de turnos y estados para las pantallas del empleado.

private val SpanishMx: Locale = Locale.forLanguageTag("es-MX")
private val WeekdayInitials = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")

internal fun clockLabel(time: LocalTime): String = "%d:%02d".format(time.hour, time.minute)

internal fun WeekShift.hoursLabel(): String = "${clockLabel(entry)} – ${clockLabel(exit)}"

internal fun List<WeekShift>.forWorkday(workday: Int): WeekShift? =
    filter { it.workday == workday }.minByOrNull { it.entry }

internal fun List<WeekShift>.today(): WeekShift? = forWorkday(todayWorkday())

// "Lun a Vie · 8:00 – 16:00" si todos los dias tienen el mismo horario; si no, dia por dia.
internal fun List<WeekShift>.weekScheduleLabel(): String {
    if (isEmpty()) return "Sin turnos esta semana"
    val days = map { it.workday }.distinct().sorted()
    val hours = map { it.hoursLabel() }.distinct()
    return if (hours.size == 1) {
        val consecutive = days.zipWithNext().all { (a, b) -> b == a + 1 }
        val dayText = if (consecutive && days.size > 2) {
            "${WeekdayInitials[days.first()]} a ${WeekdayInitials[days.last()]}"
        } else {
            days.joinToString(", ") { WeekdayInitials[it] }
        }
        "$dayText · ${hours.single()}"
    } else {
        sortedBy { it.workday }.joinToString(", ") { "${WeekdayInitials[it.workday]} ${it.hoursLabel()}" }
    }
}

// "Maestra · Lactantes"; omite lo que no se conozca.
internal fun roleLabel(position: String?, area: String?): String =
    listOfNotNull(position, area).joinToString(" · ")

// "4 de diciembre de 2026"
internal fun spanishDate(date: LocalDate): String =
    "${date.dayOfMonth} de ${date.month.getDisplayName(TextStyle.FULL, SpanishMx)} de ${date.year}"

// "Viernes 4 de diciembre de 2026"
internal fun longSpanishDate(date: LocalDate): String {
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, SpanishMx).replaceFirstChar { it.uppercase() }
    return "$weekday ${spanishDate(date)}"
}

// El backend solo guarda "Late"; menor o mayor se decide con la hora de entrada del turno y la
// tolerancia de la estancia, igual que en los reportes. Sin esos datos se muestra como menor.
internal fun AttendanceDetail.uiStatus(shiftEntry: LocalTime?, mediumDelayMinutes: Int?): AttendanceStatus =
    when (status) {
        AttendanceApiStatus.Attended, AttendanceApiStatus.LeftEarly -> AttendanceStatus.OnTime
        AttendanceApiStatus.Absent -> AttendanceStatus.Absent
        null -> if (checkIn == null) AttendanceStatus.Absent else AttendanceStatus.Pending
        AttendanceApiStatus.Late -> {
            val late = checkIn?.let { arrival -> shiftEntry?.let { Duration.between(it, arrival).toMinutes() } }
            if (late != null && mediumDelayMinutes != null && late >= mediumDelayMinutes) {
                AttendanceStatus.MajorDelay
            } else {
                AttendanceStatus.MinorDelay
            }
        }
    }
