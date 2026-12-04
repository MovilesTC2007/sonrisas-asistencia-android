package mx.tec.sonrisas.asistencia.ui.navigation

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

// Fechas y horas en español, en la zona de Monterrey.

private val SPANISH = Locale.forLanguageTag("es-MX")
internal val BUSINESS_ZONE: ZoneId = ZoneId.of("America/Monterrey")

internal fun businessToday(): LocalDate = LocalDate.now(BUSINESS_ZONE)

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

internal fun monthLabel(yearMonth: String): String = YearMonth.parse(yearMonth).atDay(1).monthName().capitalized()

// "2026-12-01" -> "Mar 1 dic"
internal fun shortDateLabel(isoDate: String): String {
    val date = LocalDate.parse(isoDate)
    return "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, SPANISH).capitalized().removeSuffix(".")} " +
        "${date.dayOfMonth} ${date.shortMonth()}"
}

// "Hoy", "Ayer" o "Mar 1 dic"
internal fun relativeDateLabel(isoDate: String): String {
    val date = LocalDate.parse(isoDate)
    return when (ChronoUnit.DAYS.between(date, businessToday())) {
        0L -> "Hoy"
        1L -> "Ayer"
        else -> shortDateLabel(isoDate)
    }
}
