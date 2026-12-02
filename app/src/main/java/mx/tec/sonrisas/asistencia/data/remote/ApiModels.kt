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

data class DaycareResponseDto(val name: String)

// Las funciones SQL escalares del backend se devuelven como {"<nombre_funcion>": valor}.
data class RoleResponseDto(@SerializedName("get_roles_description") val description: String)
data class PositionResponseDto(@SerializedName("get_position_description") val description: String)

data class InvitationRequestDto(
    @SerializedName("daycare_id") val daycareId: String,
    @SerializedName("role_id") val roleId: String,
    @SerializedName("position_id") val positionId: String,
    val name: String,
    val lastname: String,
    @SerializedName("is_active") val isActive: Boolean,
)

data class InvitationResponseDto(
    @SerializedName("generate_invitation_code") val code: String,
)

data class ErrorResponseDto(val detail: String?)

data class AttendanceRequestDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("shift_id") val shiftId: String,
    @SerializedName("attendance_date") val attendanceDate: String,
    @SerializedName("check_in") val checkIn: String?,
    val status: String?,
    val notes: String?,
    val uuid: String,
)

data class ShiftDto(@SerializedName("shift_id") val shiftId: String)

// GET /users/{id}/attendance/details
data class AttendanceDetailDto(
    @SerializedName("attendance_id") val attendanceId: String,
    @SerializedName("attendance_date") val attendanceDate: String,
    @SerializedName("check_in") val checkIn: String?,
    @SerializedName("check_out") val checkOut: String?,
    val status: String?,
    val notes: String?,
    @SerializedName("registered_by_name") val registeredByName: String?,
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
)

// GET /daycares -> una fila por estancia (get_all_daycares). latitude/longitude
// pueden venir null si la estancia aun no tiene coordenadas cargadas.
data class DaycareSummaryDto(
    @SerializedName("daycare_id") val daycareId: String,
    val name: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    @SerializedName("geofence_radius_meters") val geofenceRadiusMeters: Int,
    @SerializedName("required_staff") val requiredStaff: Int,
    @SerializedName("active_personnel") val activePersonnel: Int,
)

// GET /daycares/{id} -> get_daycare_by_id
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
