package mx.tec.sonrisas.asistencia.ui.navigation

import java.time.LocalDate
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.ReportPeriod
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.StatsPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Rangos de fechas de Estadisticas y Exportar reporte (Direccion).
class ReportWindowsTest {
    // Viernes
    private val today = LocalDate.of(2026, 12, 4)
    private val noCustom = today to today

    @Test
    fun weeklyExportGoesFromMondayToSunday() {
        val window = exportWindow(ReportPeriod.Week, today, noCustom, today)

        assertEquals(LocalDate.of(2026, 11, 30), window.from)
        assertEquals(LocalDate.of(2026, 12, 6), window.to)
    }

    @Test
    fun currentWeekHasNoNextPeriod() {
        assertNull(exportWindow(ReportPeriod.Week, today, noCustom, today).nextRef)
        assertNull(statsWindow(StatsPeriod.Week, today, today).nextRef)
    }

    @Test
    fun pastWeekCanMoveForward() {
        val window = statsWindow(StatsPeriod.Week, today.minusWeeks(2), today)

        assertEquals(LocalDate.of(2026, 11, 23), window.nextRef)
        assertEquals(LocalDate.of(2026, 11, 9), window.previousRef)
    }

    @Test
    fun monthlyExportCoversTheWholeMonth() {
        val window = exportWindow(ReportPeriod.Month, LocalDate.of(2026, 11, 18), noCustom, today)

        assertEquals(LocalDate.of(2026, 11, 1), window.from)
        assertEquals(LocalDate.of(2026, 11, 30), window.to)
    }

    @Test
    fun customExportKeepsTheChosenDates() {
        val chosen = LocalDate.of(2026, 10, 5) to LocalDate.of(2026, 10, 20)

        val window = exportWindow(ReportPeriod.Custom, today, chosen, today)

        assertEquals(chosen, window.from to window.to)
    }

    @Test
    fun todayStatisticsDoNotNavigate() {
        val window = statsWindow(StatsPeriod.Today, today, today)

        assertNull(window.apiRef)
        assertNull(window.previousRef)
        assertNull(window.nextRef)
    }
}
