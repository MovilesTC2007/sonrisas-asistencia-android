package mx.tec.sonrisas.asistencia.data.model

import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus

fun AttendanceStatus.toApiStatus(): AttendanceApiStatus = when (this) {
    AttendanceStatus.OnTime -> AttendanceApiStatus.Attended
    AttendanceStatus.MinorDelay, AttendanceStatus.MajorDelay -> AttendanceApiStatus.Late
    AttendanceStatus.Absent -> AttendanceApiStatus.Absent
}
