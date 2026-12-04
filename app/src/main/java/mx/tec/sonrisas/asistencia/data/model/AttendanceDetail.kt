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
    val locationReview: Boolean = false,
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
    val locationReview: Boolean = false,
)

// Turno de la semana en curso. workday: 0 = domingo ... 6 = sabado (como el backend).
data class WeekShift(
    val workday: Int,
    val entry: LocalTime,
    val exit: LocalTime,
    val areaName: String?,
)
