package mx.tec.sonrisas.asistencia.data

import org.junit.Assert.assertEquals
import org.junit.Test

// Horas que llegan del backend y etiquetas de rol que ve la Responsable.
class StaffSupportTest {
    @Test
    fun utcTimestampIsShownInMonterreyTime() {
        assertEquals("15:16", "2026-12-04T21:16:39.237035+00:00".toClockTime())
        assertEquals("15:16", "2026-12-04T21:16:39Z".toClockTime())
    }

    @Test
    fun timestampAfterMidnightUtcStaysOnPreviousLocalDay() {
        assertEquals("18:30", "2026-12-05T00:30:00+00:00".toClockTime())
    }

    @Test
    fun shiftHoursAreAlreadyLocal() {
        assertEquals("08:00", "08:00:00".toClockTime())
    }

    @Test
    fun backendRolesUseSpanishLabels() {
        assertEquals("Personal", "staff".roleDisplayName())
        assertEquals("Responsable", "encargado".roleDisplayName())
        assertEquals("Dirección", " Director ".roleDisplayName())
    }
}
