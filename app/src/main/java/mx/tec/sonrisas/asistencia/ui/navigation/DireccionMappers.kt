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
