package mx.tec.sonrisas.asistencia.data.model

import java.time.LocalDate
import java.time.LocalTime

// Horas ya convertidas a la zona de Monterrey (el backend las manda en UTC).
data class AttendanceDetail(
    val attendanceId: String,
    val date: LocalDate,
    val checkIn: LocalTime?,
    val checkOut: LocalTime?,
    val status: AttendanceApiStatus?,
    val notes: String?,
    val registeredByName: String,
)

data class DaycareAttendanceEntry(
    val attendanceId: String,
    val userId: String,
    val name: String,
    val lastname: String,
    val areaName: String,
    val checkIn: LocalTime?,
    val status: AttendanceApiStatus?,
    val registeredByName: String,
)
