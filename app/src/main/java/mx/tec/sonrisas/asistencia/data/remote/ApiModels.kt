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

// Las funciones SQL escalares del backend se devuelven como {"<nombre_funcion>": valor}.
data class RoleResponseDto(@SerializedName("get_roles_description") val description: String)

data class ErrorResponseDto(val detail: String?)

// Direccion: reportes y datos de uso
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

data class DaycareSummaryDto(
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
    val kind: String, // "addition" | "removal"
    val description: String,
    val daycare: String?,
    val date: String,
    val actor: String,
    val notes: String?,
)

data class HistoryDto(val items: List<HistoryItemDto>)
