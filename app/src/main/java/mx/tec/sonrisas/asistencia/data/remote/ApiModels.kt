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
data class PositionResponseDto(@SerializedName("get_position_description") val description: String)
data class PositionCatalogDto(
    @SerializedName("position_id") val positionId: String,
    val description: String,
)

data class ShiftIdDto(@SerializedName("shift_id") val shiftId: String)

data class ShiftDto(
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

data class AttendanceDto(
    @SerializedName("user_id") val userId: String,
    @SerializedName("shift_id") val shiftId: String,
    @SerializedName("attendance_date") val attendanceDate: String,
    @SerializedName("check_in") val checkIn: String?,
    @SerializedName("check_out") val checkOut: String?,
    val status: String?,
    val notes: String?,
)

data class UserProfileUpdateDto(
    val name: String,
    val lastname: String,
    val email: String,
    @SerializedName("position_id") val positionId: String?,
    @SerializedName("is_active") val isActive: Boolean,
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
