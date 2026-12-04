package mx.tec.sonrisas.asistencia.ui.navigation

import java.time.LocalDate
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatsPeriod

// Rango de fechas que muestran Estadisticas y Exportar segun el periodo elegido.
// ref es cualquier dia dentro de la semana o el mes. nextRef = null cuando el siguiente
// periodo ya caeria en el futuro.

internal data class StatsWindow(
    val apiRef: String?,
    val rangeLabel: String,
    val chartTitle: String,
    val previousRef: LocalDate?,
    val nextRef: LocalDate?,
)

internal data class ExportWindow(
    val from: LocalDate,
    val to: LocalDate,
    val rangeLabel: String,
    val previousRef: LocalDate,
    val nextRef: LocalDate?,
)

internal fun statsWindow(period: StatsPeriod, ref: LocalDate, today: LocalDate): StatsWindow {
    val monday = ref.mondayOfWeek()
    val month = ref.withDayOfMonth(1)
    return when (period) {
        StatsPeriod.Today -> StatsWindow(
            apiRef = null,
            rangeLabel = today.longLabel(),
            chartTitle = "Ausentismo por día · ${weekRangeLabel(today.mondayOfWeek())}",
            previousRef = null,
            nextRef = null,
        )
        StatsPeriod.Week -> StatsWindow(
            apiRef = monday.toString(),
            rangeLabel = weekRangeLabel(monday),
            chartTitle = "Ausentismo por día · ${weekRangeLabel(monday)}",
            previousRef = monday.minusWeeks(1),
            nextRef = monday.plusWeeks(1).notAfter(today),
        )
        StatsPeriod.Month -> StatsWindow(
            apiRef = month.toString(),
            rangeLabel = month.monthYearLabel(),
            chartTitle = "Ausentismo por semana · ${month.monthYearLabel()}",
            previousRef = month.minusMonths(1),
            nextRef = month.plusMonths(1).notAfter(today),
        )
    }
}

internal fun exportWindow(
    period: ReportPeriod,
    ref: LocalDate,
    custom: Pair<LocalDate, LocalDate>,
    today: LocalDate,
): ExportWindow {
    val monday = ref.mondayOfWeek()
    val month = ref.withDayOfMonth(1)
    return if (period == ReportPeriod.Week) {
        ExportWindow(
            from = monday,
            to = monday.plusDays(6),
            rangeLabel = weekRangeLabel(monday),
            previousRef = monday.minusWeeks(1),
            nextRef = monday.plusWeeks(1).notAfter(today),
        )
    } else {
        val (from, to) = if (period == ReportPeriod.Custom) custom else month to month.plusMonths(1).minusDays(1)
        ExportWindow(
            from = from,
            to = to,
            rangeLabel = month.monthYearLabel(),
            previousRef = month.minusMonths(1),
            nextRef = month.plusMonths(1).notAfter(today),
        )
    }
}

private fun LocalDate.notAfter(today: LocalDate): LocalDate? = takeIf { !it.isAfter(today) }
