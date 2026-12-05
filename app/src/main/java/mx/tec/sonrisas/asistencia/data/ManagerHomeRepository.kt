package mx.tec.sonrisas.asistencia.data

import java.time.LocalTime
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import mx.tec.sonrisas.asistencia.data.remote.DaycareDashboardRowDto
import mx.tec.sonrisas.asistencia.data.remote.RetrofitClient
import mx.tec.sonrisas.asistencia.data.remote.apiCall
import mx.tec.sonrisas.asistencia.data.remote.apiRequest
import mx.tec.sonrisas.asistencia.ui.navigation.displayName

// Inicio y perfil de la Responsable, y el personal con turno hoy para registrar incidencias.
object ManagerHomeRepository {
    private val api get() = RetrofitClient.api

    suspend fun getManagerProfile(): Result<ManagerProfileData> = apiRequest {
        val user = apiCall { api.getCurrentUser() }
        ManagerProfileData(
            fullName = "${user.name} ${user.lastname}".trim(),
            email = user.email,
            daycareName = apiCall { api.getDaycare(user.daycareId) }.name.displayName(),
            staffCount = StaffRepository.getDirectory().getOrThrow().size,
        )
    }

    suspend fun getManagerHomeData(): Result<ManagerHomeData> = apiRequest {
        val user = apiCall { api.getCurrentUser() }
        require(user.daycareId.isNotBlank()) { "La sesión no tiene una estancia asociada." }
        val managerName = "${user.name} ${user.lastname}".trim()
        require(managerName.isNotBlank()) { "El perfil no tiene un nombre." }

        val (daycare, rows, requests) = coroutineScope {
            val daycare = async { apiCall { api.getDaycare(user.daycareId) } }
            val rows = async { apiCall { api.getDaycareDashboard(user.daycareId, today().toString()) } }
            val requests = async { ManagerRequestRepository.getManagerRequests().getOrThrow() }
            Triple(daycare.await(), rows.await(), requests.await())
        }
        val now = LocalTime.now(MonterreyZone)
        val scheduled = rows.filter { !it.userId.isNullOrBlank() }
        // Igual que Direccion: una entrada marcada como Falta no cuenta como presente.
        val present = scheduled.filter { it.isPresent() }.distinctBy { it.userId }
        val coverage = coverageByArea(rows)

        ManagerHomeData(
            managerName = managerName,
            daycareName = daycare.name.displayName(),
            presentCount = present.size,
            delayedCount = present.count { it.attendanceStatus.equals("Late", ignoreCase = true) },
            absentCount = scheduled
                .filter { !it.isPresent() && (it.isMarkedAbsent() || it.shiftStarted(now)) }
                .distinctBy { it.userId }
                .size,
            coverage = coverage,
            pendingRequestsCount = requests.count { it.status.equals("Pending", ignoreCase = true) },
            staffingAlert = firstUncoveredArea(coverage, rows, now),
        )
    }

    // Todo el personal con turno hoy y su estado actual; la pantalla los agrupa.
    suspend fun getIncidenceCandidates(): Result<List<IncidenceCandidateRecord>> = apiRequest {
        apiCall { api.getDaycareDashboard(sessionUser().daycareId, today().toString()) }
            .mapNotNull { row ->
                val userId = row.userId ?: return@mapNotNull null
                IncidenceCandidateRecord(
                    userId = userId,
                    name = row.fullName(),
                    detail = row.areaName,
                    assignedTime = row.entryHour?.toClockTime() ?: "8:00",
                    arrivalTime = row.checkIn?.toClockTime(),
                    status = row.attendanceStatus,
                )
            }
            .sortedBy { it.name }
    }

    private fun coverageByArea(rows: List<DaycareDashboardRowDto>): List<ManagerHomeAreaCoverage> =
        rows.groupBy { it.areaId }.values
            .map { areaRows ->
                val area = areaRows.first()
                ManagerHomeAreaCoverage(
                    areaId = area.areaId,
                    areaName = area.areaName,
                    presentCount = areaRows
                        .filter { !it.userId.isNullOrBlank() && it.isPresent() }
                        .distinctBy { it.userId }
                        .size,
                    requiredCount = area.minimumActiveStaff,
                )
            }
            .sortedBy { it.areaName }

    // Primera area por debajo de su minimo, con alguien que ya debio haber llegado.
    private fun firstUncoveredArea(
        coverage: List<ManagerHomeAreaCoverage>,
        rows: List<DaycareDashboardRowDto>,
        now: LocalTime,
    ): ManagerHomeStaffingAlert? {
        val area = coverage.firstOrNull { it.requiredCount > 0 && it.presentCount < it.requiredCount } ?: return null
        // Solo se nombra a quien no tiene entrada.
        val missing = rows.firstOrNull { row ->
            row.areaId == area.areaId &&
                !row.userId.isNullOrBlank() &&
                row.checkIn.isNullOrBlank() &&
                !row.isMarkedAbsent() &&
                row.shiftStarted(now)
        }
        return ManagerHomeStaffingAlert(
            areaName = area.areaName,
            presentCount = area.presentCount,
            requiredCount = area.requiredCount,
            missingPersonName = missing?.fullName()?.takeIf(String::isNotBlank),
        )
    }

    private fun DaycareDashboardRowDto.isMarkedAbsent() = attendanceStatus.equals("Absent", ignoreCase = true)

    private fun DaycareDashboardRowDto.isPresent() = !checkIn.isNullOrBlank() && !isMarkedAbsent()

    private fun DaycareDashboardRowDto.shiftStarted(now: LocalTime) =
        entryHour?.let { !now.isBefore(LocalTime.parse(it)) } == true

    private fun DaycareDashboardRowDto.fullName() = "${userName.orEmpty()} ${userLastname.orEmpty()}".trim()
}
