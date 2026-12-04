package mx.tec.sonrisas.asistencia.ui.navigation

import mx.tec.sonrisas.asistencia.data.remote.HistoryItemDto
import mx.tec.sonrisas.asistencia.data.remote.StatisticsDto
import mx.tec.sonrisas.asistencia.data.remote.StayAlertDto
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeEvent
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ChangeKind
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.HistoryPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportFormat
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportType
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatisticsSummary
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatsPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StayAlert

// Parametros y respuestas de reportes e historial de Direccion.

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

internal fun HistoryPeriod.apiValue(): String = when (this) {
    HistoryPeriod.Today -> "today"
    HistoryPeriod.Week -> "week"
    HistoryPeriod.Month -> "month"
}

internal fun HistoryItemDto.toChangeEvent() = ChangeEvent(
    id = id,
    kind = changeKind(kind),
    description = description,
    estancia = daycare?.displayName(),
    time = relativeDateLabel(date),
    actor = actor,
    newValue = when (changeKind(kind)) {
        ChangeKind.Addition -> "Alta"
        ChangeKind.Removal -> "Baja"
        ChangeKind.Transfer -> "Traslado"
        ChangeKind.Correction -> "Corrección"
        ChangeKind.Incident -> "Incidencia"
    },
    reason = notes,
)

private fun changeKind(apiKind: String): ChangeKind = when (apiKind) {
    "addition" -> ChangeKind.Addition
    "transfer" -> ChangeKind.Transfer
    "correction" -> ChangeKind.Correction
    "incident" -> ChangeKind.Incident
    else -> ChangeKind.Removal
}
