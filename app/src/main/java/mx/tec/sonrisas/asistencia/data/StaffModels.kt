package mx.tec.sonrisas.asistencia.data

// Modelos que usan las pantallas de la Responsable (personal, areas, solicitudes, inicio).

data class StaffPositionOption(val id: String, val description: String)

data class NewStaffOptions(
    val daycareId: String,
    val daycareName: String,
    val staffRoleId: String,
    val positions: List<StaffPositionOption>,
)

data class StaffDirectoryEntry(
    val userId: String,
    val name: String,
    val position: String,
)

data class StaffDetails(
    val name: String,
    val role: String,
    val position: String,
    val isActive: Boolean,
    val email: String,
    val daycareName: String,
    val userId: String = "",
    val daycareId: String = "",
    val roleId: String = "",
    val positionId: String? = null,
)

data class StaffAreaOption(val id: String, val name: String)

// Dias con entrada registrada en cada estancia donde ha estado la persona (RF-22).
data class DaycareWorkedDays(val daycareName: String, val days: Int)

data class StaffDaycareOption(
    val id: String,
    val name: String,
    val selectionLabel: String = name,
)

data class StaffShift(
    val id: String,
    val areaId: String,
    val entryHour: String,
    val exitHour: String,
    val workday: Int,
    val validFrom: String?,
    val validUntil: String?,
    val isActive: Boolean,
    val requestId: String?,
)

data class StaffEditOptions(
    val profile: StaffDetails,
    val positions: List<StaffPositionOption>,
    val areas: List<StaffAreaOption>,
    val shifts: List<StaffShift>,
)

data class StaffTransferOptions(
    val profile: StaffDetails,
    val daycares: List<StaffDaycareOption>,
)

data class StaffAttendanceCorrection(
    val profile: StaffDetails,
    val attendanceId: String,
    val attendanceDate: String,
    val checkIn: String?,
    val checkOut: String?,
    val status: String?,
    val notes: String?,
    val scheduledEntry: String,
    val scheduledExit: String,
)

data class ManagerProfileData(
    val fullName: String,
    val email: String,
    val daycareName: String,
    val staffCount: Int,
)

data class ManagerHomeAreaCoverage(
    val areaId: String,
    val areaName: String,
    val presentCount: Int,
    val requiredCount: Int,
)

data class ManagerHomeStaffingAlert(
    val areaName: String,
    val presentCount: Int,
    val requiredCount: Int,
    val missingPersonName: String?,
)

data class ManagerHomeData(
    val managerName: String,
    val daycareName: String,
    val presentCount: Int,
    val delayedCount: Int,
    val absentCount: Int,
    val coverage: List<ManagerHomeAreaCoverage>,
    val pendingRequestsCount: Int,
    val staffingAlert: ManagerHomeStaffingAlert?,
)

// status: "Attended" | "Late" | "Absent" | "Left Early" (igual que AttendanceApiStatus) o
// null si todavia no hay registro de hoy. La pantalla traduce esto a AttendanceStatus.
data class IncidenceCandidateRecord(
    val userId: String,
    val name: String,
    val detail: String,
    val assignedTime: String,
    val arrivalTime: String?,
    val status: String?,
)

data class DaycareAreaRecord(
    val id: String,
    val name: String,
    val minimumActiveStaff: Int,
)

data class ManagerRequestRecord(
    val id: String,
    val userId: String,
    val personName: String,
    val roleLabel: String,
    val type: String,
    val status: String,
    val requestDate: String,
    val notes: String,
)
