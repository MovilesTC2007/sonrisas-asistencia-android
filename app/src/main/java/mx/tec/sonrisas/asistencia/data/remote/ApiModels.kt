package mx.tec.sonrisas.asistencia.data.remote

import com.google.gson.annotations.SerializedName

// El backend usa snake_case; @SerializedName traduce a los nombres de campo en Kotlin.

data class LoginRequestDto(val email: String, val password: String)

data class LoginResponseDto(
    @SerializedName("access_token") val accessToken: String,
    val user: UserDto,
)

data class UserDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("daycare_id") val daycareId: String,
    val name: String,
    val lastname: String,
    val email: String,
    @SerializedName("role_id") val roleId: String,
    @SerializedName("position_id") val positionId: String?,
    @SerializedName("is_active") val isActive: Boolean,
)

data class StaffIdDto(
    @SerializedName("user_id") val userId: String,
)

data class StaffDto(
    @SerializedName("daycare_id") val daycareId: String,
    val name: String,
    val lastname: String,
    val email: String,
    @SerializedName("role_id") val roleId: String?,
    @SerializedName("position_id") val positionId: String?,
    @SerializedName("is_active") val isActive: Boolean,
)

// GET /daycares/{id}/dashboard -> personal con turno hoy, por area (responsable).
data class DaycareDashboardRowDto(
    @SerializedName("area_id") val areaId: String,
    @SerializedName("area_name") val areaName: String,
    @SerializedName("minimum_active_staff") val minimumActiveStaff: Int,
    @SerializedName("user_id") val userId: String?,
    @SerializedName("user_name") val userName: String?,
    @SerializedName("user_lastname") val userLastname: String?,
    @SerializedName("entry_hour") val entryHour: String?,
    @SerializedName("check_in") val checkIn: String?,
    @SerializedName("attendance_status") val attendanceStatus: String?,
)

// GET /daycares visto por un encargado -> catalogo liviano para elegir destino de traslado
// (get_transfer_daycares). Visto por un director devuelve otra forma (get_all_daycares).
data class DaycareOptionDto(
    @SerializedName("daycare_id") val daycareId: String,
    val name: String,
)

data class AreaCreateDto(
    @SerializedName("daycare_id") val daycareId: String,
    val name: String,
    @SerializedName("minimum_active_staff") val minimumActiveStaff: Int,
)

data class AreaUpdateDto(
    val name: String,
    @SerializedName("minimum_active_staff") val minimumActiveStaff: Int,
)

data class AreaDto(
    @SerializedName("area_id") val areaId: String,
    val name: String,
    @SerializedName("minimum_active_staff") val minimumActiveStaff: Int,
)

// Las funciones SQL escalares del backend se devuelven como {"<nombre_funcion>": valor}.
data class RoleResponseDto(@SerializedName("get_roles_description") val description: String)
data class RoleDto(
    @SerializedName("role_id") val roleId: String,
    val description: String,
)
data class PositionResponseDto(@SerializedName("get_position_description") val description: String)
data class PositionCatalogDto(
    @SerializedName("position_id") val positionId: String,
    val description: String,
)

// GET /shifts/{id} -> turno completo. GET /users/{id}/shifts devuelve ShiftDto (mas abajo).
data class ShiftDetailDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("area_id") val areaId: String,
    @SerializedName("entry_hour") val entryHour: String,
    @SerializedName("exit_hour") val exitHour: String,
    @SerializedName("workday") val workday: Int,
    @SerializedName("valid_from") val validFrom: String?,
    @SerializedName("valid_until") val validUntil: String?,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("request_id") val requestId: String?,
)

data class AttendanceIdDto(@SerializedName("attendance_id") val attendanceId: String)

data class RequestIdDto(@SerializedName("request_id") val requestId: String)

data class RequestDto(
    @SerializedName("user_id") val userId: String,
    val type: String,
    val status: String,
    @SerializedName("request_date") val requestDate: String,
    val notes: String?,
)

data class RequestResolveDto(
    val status: String,
    val notes: String?,
)

data class RequestInDto(
    @SerializedName("user_id") val userId: String,
    val type: String,
    val notes: String?,
)

data class AttendanceDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("shift_id") val shiftId: String,
    @SerializedName("attendance_date") val attendanceDate: String,
    @SerializedName("check_in") val checkIn: String?,
    @SerializedName("check_out") val checkOut: String?,
    val status: String?,
    val notes: String?,
)

// La baja no va aqui: tiene su propio endpoint (DeactivateRequestDto).
data class UserProfileUpdateDto(
    val name: String,
    val lastname: String,
    val email: String,
    @SerializedName("position_id") val positionId: String?,
)

// POST /users/{id}/deactivate
data class DeactivateRequestDto(
    @SerializedName("last_day") val lastDay: String,
    val reason: String,
)

data class TransferRequestDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("destination_daycare_id") val destinationDaycareId: String,
    @SerializedName("destination_area_id") val destinationAreaId: String,
)

data class TransferResponseDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("daycare_id") val daycareId: String,
)

data class ShiftRequestDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("area_id") val areaId: String,
    @SerializedName("entry_hour") val entryHour: String,
    @SerializedName("exit_hour") val exitHour: String,
    @SerializedName("workday") val workday: Int,
    @SerializedName("valid_from") val validFrom: String?,
    @SerializedName("valid_until") val validUntil: String?,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("request_id") val requestId: String?,
)

data class AttendanceUpdateDto(
    @SerializedName("check_in") val checkIn: String?,
    @SerializedName("check_out") val checkOut: String?,
    val status: String?,
    val notes: String?,
)

data class PersonnelHistoryRequestDto(
    @SerializedName("user_id") val userId: String,
    val action: String,
    @SerializedName("action_date") val actionDate: String,
    val notes: String?,
)

// GET /users/{id}/history -> ids; GET /personnel-history/{id} -> el movimiento.
data class PersonnelHistoryIdDto(@SerializedName("personnel_history_id") val historyId: String)

data class PersonnelHistoryDto(
    val action: String,
    @SerializedName("action_date") val actionDate: String,
    val notes: String?,
)

data class InvitationRequestDto(
    @SerializedName("daycare_id") val daycareId: String,
    @SerializedName("role_id") val roleId: String,
    @SerializedName("position_id") val positionId: String?,
    val name: String,
    val lastname: String,
)

data class InvitationResponseDto(
    @SerializedName("generate_invitation_code") val code: String,
)

// POST /invitations/redeem: crea la cuenta con el codigo (RF-19).
data class RedeemRequestDto(
    val code: String,
    val email: String,
    val password: String,
    @SerializedName("privacy_accepted") val privacyAccepted: Boolean,
)

data class ErrorResponseDto(val detail: String?)

// Sin turno, fecha u hora el servidor usa el turno del dia y su propia hora (RF-03).
// Gson omite los null, asi que no se mandan.
data class AttendanceRequestDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("shift_id") val shiftId: String?,
    @SerializedName("attendance_date") val attendanceDate: String?,
    @SerializedName("check_in") val checkIn: String?,
    val status: String?,
    val notes: String?,
    val uuid: String,
    @SerializedName("location_review") val locationReview: Boolean = false,
)

// POST /attendance/checkout
data class CheckOutRequestDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("attendance_date") val attendanceDate: String?,
    @SerializedName("check_out") val checkOut: String?,
)

// POST /attendance/incidence: type = absence | delay | incident
data class IncidenceRequestDto(
    @SerializedName("user_id") val userId: String,
    val type: String,
    @SerializedName("arrival_time") val arrivalTime: String?,
    val category: String?,
    val notes: String?,
)

// workday: 0 = domingo ... 6 = sabado; horas "08:00:00"
data class ShiftDto(
    @SerializedName("shift_id") val shiftId: String,
    val workday: Int,
    @SerializedName("entry_hour") val entryHour: String,
    @SerializedName("exit_hour") val exitHour: String,
    @SerializedName("area_name") val areaName: String?,
)

// GET /users/{id}/attendance/details
data class AttendanceDetailDto(
    @SerializedName("attendance_id") val attendanceId: String,
    @SerializedName("attendance_date") val attendanceDate: String,
    @SerializedName("check_in") val checkIn: String?,
    @SerializedName("check_out") val checkOut: String?,
    val status: String?,
    val notes: String?,
    @SerializedName("registered_by_name") val registeredByName: String?,
    @SerializedName("location_review") val locationReview: Boolean,
)

// GET /daycares/{id}/attendance/details
data class DaycareAttendanceDto(
    @SerializedName("attendance_id") val attendanceId: String,
    @SerializedName("user_id") val userId: String,
    val name: String,
    val lastname: String,
    @SerializedName("area_name") val areaName: String,
    @SerializedName("check_in") val checkIn: String?,
    @SerializedName("check_out") val checkOut: String?,
    val status: String?,
    @SerializedName("registered_by_name") val registeredByName: String?,
    @SerializedName("location_review") val locationReview: Boolean,
)

// GET /daycares/{id} -> get_daycare_by_id. latitude/longitude vienen null si la estancia
// aun no tiene coordenadas cargadas.
data class DaycareDto(
    @SerializedName("daycare_id") val daycareId: String,
    val name: String,
    val address: String,
    @SerializedName("low_delay") val lowDelay: Int,
    @SerializedName("medium_delay") val mediumDelay: Int,
    val absence: Int,
    val latitude: Double?,
    val longitude: Double?,
    @SerializedName("geofence_radius_meters") val geofenceRadiusMeters: Int,
)

// PUT /daycares/{id}: la responsable ajusta tolerancias (RF-06) y ubicacion de su estancia.
data class DaycareUpdateDto(
    val name: String,
    val address: String,
    @SerializedName("low_delay") val lowDelay: Int,
    @SerializedName("medium_delay") val mediumDelay: Int,
    val absence: Int,
    val latitude: Double?,
    val longitude: Double?,
    @SerializedName("geofence_radius_meters") val geofenceRadiusMeters: Int?,
)

// Direccion: dashboard y reportes (/reports/*, report_daycare_summary).
data class CoverageItemDto(
    val id: String,
    val name: String,
    val address: String,
    val present: Int,
    val required: Int,
    val level: String, // "complete" | "partial" | "critical"
    val percent: Int? = null, // solo en el ranking: % de asistencia ya calculado (tope 100)
)

data class DaycareListDto(val total: Int, val items: List<CoverageItemDto>)

data class WeekdayAbsenceDto(
    val day: String,
    @SerializedName("absence_percent") val absencePercent: Float?,
)

data class OverviewDto(
    @SerializedName("total_staff") val totalStaff: Int,
    @SerializedName("present_today") val presentToday: Int,
    @SerializedName("hires_month") val hiresMonth: Int,
    @SerializedName("departures_month") val departuresMonth: Int,
    @SerializedName("total_daycares") val totalDaycares: Int,
    @SerializedName("alert_count") val alertCount: Int,
    @SerializedName("worst_coverage") val worstCoverage: List<CoverageItemDto>,
    @SerializedName("weekly_absenteeism") val weeklyAbsenteeism: List<WeekdayAbsenceDto>,
)

data class StayAlertDto(val id: String, val daycare: String, val level: String, val message: String)

// present/expected y los conteos son personas-dia del periodo (en "today" = personas).
// avg_* = promedio por dia con turnos; chart = Lun-Vie (today/week) o Sem 1..N (month).
data class StatisticsDto(
    val period: String,
    val from: String, // "2026-11-30"
    val to: String,
    val days: Int,
    @SerializedName("avg_present") val avgPresent: Int,
    @SerializedName("avg_expected") val avgExpected: Int,
    @SerializedName("coverage_percent") val coveragePercent: Int,
    val present: Int,
    val expected: Int,
    @SerializedName("on_time") val onTime: Int,
    @SerializedName("minor_delay") val minorDelay: Int,
    @SerializedName("major_delay") val majorDelay: Int,
    val absent: Int,
    val pending: Int,
    val ranking: List<CoverageItemDto>,
    val alerts: List<StayAlertDto>,
    val chart: List<WeekdayAbsenceDto>,
)

data class AreaCoverageDto(val area: String, val present: Int, val required: Int, val level: String)

data class DaycarePersonDto(
    val id: String,
    val name: String,
    val area: String,
    @SerializedName("clock_in") val clockIn: String?,
    val status: String, // on_time | minor_delay | major_delay | absent | pending
)

// GET /daycares/{id}/summary -> report_daycare_summary (dashboard de Direccion).
data class DireccionDaycareSummaryDto(
    val id: String,
    val name: String,
    val address: String,
    val manager: String?,
    val present: Int,
    val required: Int,
    val level: String,
    val areas: List<AreaCoverageDto>,
    val month: String, // "2026-12"
    @SerializedName("hires_month") val hiresMonth: Int,
    @SerializedName("departures_month") val departuresMonth: Int,
    @SerializedName("absenteeism_percent") val absenteeismPercent: Float,
    val people: List<DaycarePersonDto>,
)

data class TodayDto(
    val status: String,
    @SerializedName("clock_in") val clockIn: String?,
    @SerializedName("clock_out") val clockOut: String?,
)

data class RecordDto(
    val date: String, // "2026-12-01"
    @SerializedName("clock_in") val clockIn: String?,
    @SerializedName("clock_out") val clockOut: String?,
    val status: String,
)

data class UserSummaryDto(
    val id: String,
    val name: String,
    val position: String?,
    val daycare: String,
    val area: String?,
    val today: TodayDto?, // null si hoy no tiene turno
    val month: String,
    @SerializedName("on_time") val onTime: Int,
    val late: Int,
    val absent: Int,
    val records: List<RecordDto>,
)

data class HistoryItemDto(
    val id: String,
    val kind: String, // addition | removal | transfer | correction | incident | update
    val description: String,
    val daycare: String?,
    val date: String,
    val actor: String,
    val notes: String?,
)

data class HistoryDto(val items: List<HistoryItemDto>)
